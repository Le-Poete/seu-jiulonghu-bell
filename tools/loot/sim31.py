"""Offline replay of SEU Bell v2 tables. Run python -B tools/loot/sim31.py."""
from __future__ import annotations

import json
import math
import random
from bisect import bisect_right
from collections import Counter, defaultdict
from functools import cache
from itertools import accumulate
from pathlib import Path
from statistics import mean, median

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "res"
REPORT = ROOT / "docs/redesign/sim31_report.md"
SEED = 20261221
BAGS = {"布包": (3, 3), "铜包": (6, 3), "铁包": (9, 3),
        "金包": (9, 4), "钻石包": (9, 5), "下界合金包": (9, 6)}
MILESTONES = (1, 5, 15, 30, 60, 100)
CARD_TIERS = {"purple": "紫卡", "gold": "金卡", "red": "红卡"}

# Fixed choices of *opened* containers. Check each choice against the campus sites.
CASUAL = {"r15": ["wardrobe", "wardrobe", "suitcase"], "r16": ["drawer", "drawer"],
          "r49": ["express", "express", "loose_hi"]}
NORMAL = {"r05": ["wardrobe", "wardrobe", "express", "loose_hi"], "r03": ["drawer", "drawer"],
          "r35": ["toolbox", "server", "flight"], "r02": ["strongbox"], "r50": ["med_case"]}
RED_OUTER = {"r05": ["wardrobe"], "r03": ["drawer"], "r58": ["med_case"], "r24": ["instrument"]}


def token_cdf() -> list[float]:
    """Same Hermite tangents and midpoint integration as production/TokenCurve.java."""
    weights = [.215, .310, .470, .670, .860, .972, 1., .935, .847, .757, .685,
               .612, .530, .440, .360, .273, .208, .175, .168, .170, .226]
    deltas = [b - a for a, b in zip(weights, weights[1:])]
    slopes = [deltas[0]]
    for a, b in zip(deltas, deltas[1:]):
        slopes.append(0 if a * b <= 0 else 2 * a * b / (a + b))
    slopes.append(deltas[-1])
    result = [0.0]
    for j in range(10_000):
        x = (j + .5) / 10_000 * len(deltas)
        i = int(x)
        t = x - i
        b = 1 - t
        w = (weights[i] * (1 + 2*t) * b*b + t*b*b*slopes[i]
             + weights[i+1] * (3 - 2*t) * t*t - b*t*t*slopes[i+1])
        result.append(result[-1] + w)
    return [v / result[-1] for v in result]


CDF = token_cdf()


def tokens_at(q: float) -> int:
    if not 0 <= q <= 1:
        raise ValueError("Invalid quantile")
    j = min(len(CDF) - 2, bisect_right(CDF, q) - 1)
    u = (j + (q - CDF[j]) / (CDF[j+1] - CDF[j])) / (len(CDF) - 1)
    rise = (2_000_000 - 10_000) / .30
    v = max(0, (u - .30) / .70)
    return math.floor(10_000 + rise * u + (100_000_000 - 10_000 - rise) * v**3 + .5)


def load(name: str) -> dict | list:
    return json.loads((RES / f"{name}.json").read_bytes())


class LootEngine:
    def __init__(self):
        self.catalog = load("catalog")
        self.contacts = load("contacts_economy")
        self.items_by_key = {x["key"]: x for x in self.catalog["items"]}
        self.api = {x["legacyId"]: x for x in self.catalog["items"] if "apiToken" in x["flags"]}
        self.families = {f["id"]: f for f in load("containers")["families"]}
        self.by_pool_dom_tier = defaultdict(list)
        self.by_pool_tier = defaultdict(list)
        self.by_tier = defaultdict(list)
        self.keycards_by_tier = defaultdict(list)
        for it in self.catalog["items"]:
            # Empty pools include the contact-only beacon. Exclude from ALL fallbacks.
            if not it["pools"] or "milestone_only" in it["flags"]:
                continue
            self.by_tier[it["tier"]].append(it)
            if it["domain"] == "KEYCARD" and it["extra"].get("maxUses"):
                self.keycards_by_tier[it["tier"]].append(it)
            for pool in it["pools"]:
                self.by_pool_dom_tier[pool, it["domain"], it["tier"]].append(it)
                self.by_pool_tier[pool, it["tier"]].append(it)

        # Collections31.expand leaves items without a new gallery ID at the old price.
        # Apply the override at spawn only. Gifts and exchanges still read the v2 tables.
        fresh = set(load("gallery_ids"))
        legacy = {p["id"]: p["price"] for p in load("prizes")}
        self.legacy_prices = {k: legacy[x["legacyId"]] for k, x in self.items_by_key.items()
                              if k not in fresh and "apiToken" not in x["flags"]
                              and legacy[x["legacyId"]] != x["price"]}
        self.rooms = load("keycard_rooms")["rooms"]
        sites = load("container_sites")["sites"]
        self.public = Counter((s["roomId"], s["family"]) for s in sites if not s["lockedRoom"])
        self.red_routes = {}
        for room in self.rooms:
            rid = room["roomId"]
            if room["cardTier"] != "red":
                continue
            inside = [s["family"] for s in sites
                      if s["roomId"] == rid and s["lockedRoom"] and s["mandatory"]]
            card = self.items_by_key[room["keycardKey"]]
            if (Counter(room["guaranteedContainers"]) - Counter(inside)
                    or card["extra"]["roomId"] != rid or card["extra"]["cardTier"] != room["cardTier"]):
                raise ValueError(f"Room, site and card tables disagree for {rid}")
            self.red_routes[rid] = [(family, room["redBoostMultiplier"]) for family in inside]
        if not self.red_routes:
            raise ValueError("No red card rooms")

    def open_sites(self, plan):
        needed = Counter((room, family) for room, families in plan.items() for family in families)
        if missing := needed - self.public:
            raise ValueError(f"Missing public sites: {missing}")
        return [(family, 1.0) for families in plan.values() for family in families]

    @cache
    def weights(self, family: str, boost: float):
        fam = self.families[family]
        tiers = {int(k): v for k, v in fam["tierWeights"].items() if v > 0}
        if boost > 1:
            for tier, factor in [(5, boost), (6, min(1.35, boost))]:
                if tier in tiers:
                    tiers[tier] *= factor
        domains = {k: v for k, v in fam["domainWeights"].items() if v > 0}
        return (list(tiers), list(accumulate(tiers.values())),
                list(domains), list(accumulate(domains.values())))

    @cache
    def candidates(self, family: str, domain: str, tier: int):
        exact = self.by_pool_dom_tier.get((family, domain, tier))
        if exact:
            return exact
        for level in range(tier, -1, -1):
            pool = self.by_pool_tier.get((family, level)) or self.by_tier.get(level)
            if pool:
                return pool
        raise ValueError(f"Empty pool for {family}/{domain}/{tier}")

    def roll_container(self, rng, family_id: str, locked_boost: float = 1.0):
        fam = self.families[family_id]
        count = rng.randint(*fam["rolls"])
        out = []
        if fam.get("guaranteedItem"):
            out.append(self.items_by_key[fam["guaranteedItem"]])
        chance = fam.get("keycardBonusChance", 0.0)
        if chance and rng.random() < chance and len(out) < count:
            k = rng.randrange(100)
            cards = self.keycards_by_tier[3 if k < 62 else 4 if k < 90 else 5]
            if cards:
                out.append(rng.choice(cards))
        seen = {x["key"] for x in out}
        tiers, tw, domains, dw = self.weights(family_id, locked_boost)
        while len(out) < count:
            tier = tiers[bisect_right(tw, rng.random() * tw[-1])]
            if not out:
                tier = max(tier, fam["guaranteedMinTier"])
            dom = domains[bisect_right(dw, rng.random() * dw[-1])]
            cands = self.candidates(family_id, dom, tier)
            item = rng.choice(cands)
            if item["key"] in seen and len(cands) > 1:
                for _ in range(4):
                    alt = rng.choice(cands)
                    if alt["key"] not in seen:
                        item = alt
                        break
            out.append(item)
            seen.add(item["key"])
        # Materialize API amounts only after the whole container's duplicate checks.
        for i, item in enumerate(out):
            if "apiToken" in item["flags"]:
                n = tokens_at(rng.random())
                tier = 280 + bisect_right((9_000_000, 20_000_000, 45_000_000), n)
                out[i] = dict(self.api[tier], tokens=n, price=max(1, (65*n + 2_000_000)//4_000_000))
            elif item["key"] in self.legacy_prices:
                out[i] = dict(item, price=self.legacy_prices[item["key"]])
        return out

    def search(self, rng, route):
        return [x for family, boost in route for x in self.roll_container(rng, family, boost)]


@cache
def masks(w, h, cols, rows):
    positions = []
    for rw, rh in dict.fromkeys(((w, h), (h, w))):
        block = sum(((1 << rw) - 1) << (dy*cols) for dy in range(rh))
        for y in range(rows-rh+1):
            for x in range(cols-rw+1):
                positions.append(block << (x + y*cols))
    return positions


def ordered_loot(found):
    def priority(it):
        w, h = it["size"]
        return it["tier"] >= 5, it["price"] / (w*h), it["price"]
    return sorted((x for x in found if not x.get("extra", {}).get("raidOnly")), key=priority, reverse=True)


def fit_ordered(ordered, cols, rows):
    """First fit with rotation. Reuse the same priority ordering for all six bags."""
    occupied = 0
    kept = []
    for item in ordered:
        w, h = item["size"]
        for mask in masks(w, h, cols, rows):
            if not (occupied & mask):
                occupied |= mask
                kept.append(item)
                break
        if occupied.bit_count() == cols * rows:
            break
    return kept


def pack_grid(items, cols, rows):
    """Keep the standalone helper's original interface."""
    packed = fit_ordered(ordered_loot(items), cols, rows)
    return packed, sum(item["price"] for item in packed)


class Progress:
    """One independent player. Only spare low-tier collectibles are gifted."""
    def __init__(self, eng):
        self.rules = eng.contacts
        self.contacts = {c["id"]: c for c in self.rules["contacts"]}
        self.copies = Counter()
        self.rep = Counter()
        self.credit = Counter()
        self.first_card = {}
        self.offers = defaultdict(list)
        rooms = {r["keycardKey"]: r["cardTier"] for r in eng.rooms}
        for cid, contact in self.contacts.items():
            for offer in contact["exchanges"]:
                key = offer["itemKey"]
                if key in rooms:
                    threshold = self.rules["rankThresholds"][offer["rankReq"]]
                    self.offers[rooms[key]].append((offer["valuePoints"], cid, threshold))
        for offers in self.offers.values():
            offers.sort()

    def deposit(self, item):
        if item["domain"] != "COLLECTIBLE":
            return
        key = item["key"]
        self.copies[key] += 1
        if (self.copies[key] < 2 or item["tier"] > 3 or "unsellable" in item["flags"]
                or item["price"] <= 0):
            return
        cid = item["favContacts"][0] if item["favContacts"] else 6
        c = self.contacts[cid]
        fav = cid in item["favContacts"] or item["series"] in c["favSeries"]
        value = item["price"] * (c["favBonusMultiplier"] if fav else c["generalMultiplier"])
        gain = math.floor(value / self.rules["affinityPerPriceDivisor"] + .5)
        gain = max(self.rules["minAffinityPerGift"], min(self.rules["maxAffinityPerGift"], gain))
        self.rep[cid] = min(150, self.rep[cid] + gain)
        self.credit[cid] += math.floor(value + .5)
        self.copies[key] -= 1

    def exchange(self, raid):
        # No cash allowance. Spend only the seller's own credits, once per card tier.
        for tier in CARD_TIERS:
            if tier in self.first_card:
                continue
            for cost, cid, rep in self.offers[tier]:
                if self.rep[cid] >= rep and self.credit[cid] >= cost:
                    self.credit[cid] -= cost
                    self.first_card[tier] = raid
                    break


def progression(eng, players):
    counts = defaultdict(list)
    first = defaultdict(list)
    route = eng.open_sites(NORMAL)
    for i in range(players):
        rng = random.Random(SEED + 1000 + i)
        player = Progress(eng)
        for raid in range(1, MILESTONES[-1]+1):
            kept, _ = pack_grid(eng.search(rng, route), *BAGS["金包"])
            for item in kept:
                player.deposit(item)
            player.exchange(raid)
            if raid in MILESTONES:
                counts[raid].append(len(player.copies))
        for tier in CARD_TIERS:
            first[tier].append(player.first_card.get(tier, math.inf))
    return counts, first


def sample(eng, plan, n, rng, *, red=False):
    route = eng.open_sites(plan)
    room_ids = list(eng.red_routes)
    golds, reds, prestige, cards = [], [], [], []
    packed, room_reds = defaultdict(list), defaultdict(list)
    for _ in range(n):
        found = eng.search(rng, route)
        if red:
            rid = rng.choice(room_ids)
            inside = eng.search(rng, eng.red_routes[rid])
            room_reds[rid].append(sum(i["tier"] == 5 for i in inside))
            found.extend(inside)
        golds.append(sum(i["tier"] == 4 for i in found))
        reds.append(sum(i["tier"] == 5 for i in found))
        prestige.append(any(i["tier"] == 6 for i in found))
        cards.append(sum(i["domain"] == "KEYCARD" and i["extra"].get("maxUses", 0) > 0 for i in found))
        ordered = ordered_loot(found)
        for name, size in BAGS.items():
            packed[name].append(sum(it["price"] for it in fit_ordered(ordered, *size)))
    return dict(gold=mean(golds), red=mean(reds), red_hit=100*mean(x > 0 for x in reds),
                prestige_hit=100*mean(prestige), cards=mean(cards), room_reds=room_reds,
                packed={name: median(values) for name, values in packed.items()})


def quantiles(values):
    ordered = sorted(values)
    def fmt(n):
        return f">{MILESTONES[-1]}" if math.isinf(n) else f"{n:g}"
    return " | ".join(fmt(n) for n in (ordered[math.ceil(.1*len(values))-1], median(ordered),
                                      ordered[math.ceil(.9*len(values))-1]))


def assess(value, lo, hi):
    return "低于目标" if value < lo else "高于目标" if value > hi else "落在目标内"


def wilson95(percent, n):
    p, z = percent / 100, 1.96
    middle = p + z*z/(2*n)
    width = z * math.sqrt((p*(1-p) + z*z/(4*n))/n)
    return tuple(100 * bound / (1 + z*z/n) for bound in (middle-width, middle+width))


def report(n, players):
    if n < 1 or players < 1:
        raise ValueError("Expected positive sample sizes")
    eng = LootEngine()
    results = {
        "休闲搜集": sample(eng, CASUAL, n, random.Random(SEED)),
        "常规穿校": sample(eng, NORMAL, n, random.Random(SEED + 1)),
        "红卡密室": sample(eng, RED_OUTER, n, random.Random(SEED + 2), red=True),
    }
    counts, first = progression(eng, players)
    total = sum(it["domain"] == "COLLECTIBLE" for it in eng.catalog["items"])
    previous = "、".join(f"{eng.items_by_key[k]['name']} {price:,} 币" for k, price in eng.legacy_prices.items())
    lines = [
        "# 九龙湖 · 铃响之前 ｜ 3.1 掉落与成长仿真",
        "",
        f"三种搜刮方案各抽取 {n:,} 局，共 {n*3:,} 局。另用 {players:,} 份独立新档各模拟 {MILESTONES[-1]} 局成长。"
        f"用 `python -B tools/loot/sim31.py` 复算，起始种子为 {SEED}。",
        "",
        "## 开箱结果",
        "",
        "| 方案 | 金 / 局 | 常规红 / 局 | 至少一件常规红 | 至少一件秘宝红 | 多耐久房卡 / 局 |",
        "| --- | ---: | ---: | ---: | ---: | ---: |",
    ]
    for name, r in results.items():
        lines.append(f"| {name} | {r['gold']:.2f} | {r['red']:.2f} | {r['red_hit']:.2f}% "
                     f"| {r['prestige_hit']:.2f}% | {r['cards']:.2f} |")
    lines += [
        "",
        "品质按开箱所得的所有物品统计，包含房卡和零件。空掉落池、里程碑藏品和封箱道具不参与随机抽取。"
        "API 卡先抽额度，再按实际 Token 确定档位与估值。",
        "",
        "## 常规穿校目标",
        "",
        "| 指标 | 设计目标 | 样本值 | 对照 |",
        "| --- | ---: | ---: | --- |",
    ]
    for label, field, lo, hi, unit in [
            ("金 / 局", "gold", 5, 8, ""), ("常规红 / 局", "red", 1.2, 1.8, ""),
            ("秘宝红命中率", "prestige_hit", 5, 8, "%")]:
        v = results["常规穿校"][field]
        lines.append(f"| {label} | {lo}{unit}–{hi}{unit} | {v:.2f}{unit} | {assess(v, lo, hi)} |")
    lower, upper = wilson95(results["常规穿校"]["prestige_hit"], n)
    lines += [
        "",
        f"常规穿校的秘宝红命中率 95% 置信区间为 {lower:.2f}%–{upper:.2f}%（Wilson 法）。"
        "表中对照只用样本均值，不含玩家选择路线产生的差异。",
        "",
        "## 红卡密室",
        "",
        "每局等概率选一间红卡房，按点位表开启该房的全部必刷容器，只有房内掉落享受对应倍率。"
        "下表单列房内常规红，剔除外围搜刮。倍率作用于常规红权重，秘宝红权重倍率上限为 1.35。",
        "",
        "| 密室 | 必刷容器 | 倍率 | 样本局数 | 房内常规红 / 局 |",
        "| --- | --- | ---: | ---: | ---: |",
    ]
    for room in eng.rooms:
        rid = room["roomId"]
        if rid not in eng.red_routes:
            continue
        samples = results["红卡密室"]["room_reds"][rid]
        families = Counter(f for f, _ in eng.red_routes[rid])
        names = "、".join(eng.families[f]["name"].split(" / ")[0] + (f"×{k}" if k > 1 else "")
                         for f, k in families.items())
        red_text = f"{mean(samples):.2f}" if samples else "—"
        lines.append(f"| {room['roomName']} | {names} | {room['redBoostMultiplier']} "
                     f"| {len(samples):,} | {red_text} |")
    lines += [
        "",
        "## 装包估值中位数（校园币）",
        "",
        "| 方案 | " + " | ".join(f"{name} {w*h}格" for name, (w, h) in BAGS.items()) + " |",
        "| --- |" + " ---: |" * len(BAGS),
    ]
    for name, r in results.items():
        values = " | ".join(f"{r['packed'][bag]:,}".removesuffix(".0") for bag in BAGS)
        lines.append(f"| {name} | {values} |")
    lines += [
        "",
        "各档空包使用同一局的物品，先排红色品质，再按每格价值排序，可转向，跳过当局限定物。"
        "估值采用物品表标价和 API 动态价格，假设全部成功撤离。未计算出售折扣、死亡、起装、任务上交、"
        "房卡消耗与安全箱收益。实际可支配收入和起装回本速度仍需实测。",
        "",
        f"沿用 3.0 标价的物品包括{previous}。" if previous else "",
        "",
        f"## 图鉴进度（共 {total} 件）",
        "",
        "| 已撤离局数 | P10 | 中位数 | P90 |",
        "| ---: | ---: | ---: | ---: |",
    ]
    for raid in MILESTONES:
        lines.append(f"| {raid} | {quantiles(counts[raid])} |")
    lines += [
        "",
        "## 首次成功兑换房卡的局数",
        "",
        f"| 卡种 | P10 | 中位数 | P90 | {MILESTONES[-1]} 局内已兑换 |",
        "| --- | ---: | ---: | ---: | ---: |",
    ]
    for tier, label in CARD_TIERS.items():
        rates = first[tier]
        reached = sum(math.isfinite(x) for x in rates)
        lines.append(f"| {label} | {quantiles(rates)} | {reached}/{players} |")
    lines += [
        "",
        "每份新档只跑常规穿校，金包起步，保留每种藏品最后一件，绿蓝紫多余副本赠给第一偏爱联系人，"
        "未列偏爱时送给阿秤。按联系人偏好、好感和兑换表计算，逐局按紫、金、红顺序为各档首卡择最低可支付报价，"
        "扣除该联系人积分，不用校园币补差。捡到的房卡不计入首次兑换。"
        f"超过 {MILESTONES[-1]} 局仍未达成的新档也进入分位数计算。",
        "",
        "## 取样范围",
        "",
        "公开点按下列已开启组合抽样，启动时核对点位表。"
        "本次不抽额外的第十三号柜，未模拟跑图路线、刷新空缺、时间或战斗。",
        "",
    ]
    for label, plan in [("休闲搜集", CASUAL), ("常规穿校", NORMAL), ("红卡房外围", RED_OUTER)]:
        sites = "、".join(f"{room}×{len(families)}" for room, families in plan.items())
        lines.append(f"- {label}共 {sum(map(len, plan.values()))} 处（{sites}）。")
    return "\n".join(lines) + "\n"


def simulate(n_raids=10000, players=256):
    content = report(n_raids, players)
    REPORT.parent.mkdir(parents=True, exist_ok=True)
    REPORT.write_text(content, encoding="utf-8", newline="\n")
    print(content, end="")


if __name__ == "__main__":
    simulate()
