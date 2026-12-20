"""Remap existing campus loot, vault, laptop, and loose sites into res/container_sites.json
following Deliverable B's 4-tier 10-container ecosystem and 10 locked keycard rooms.

Run:
    python -B tools/loot/remap60.py
    python -B tools/loot/remap60.py --check
"""
from __future__ import annotations

import argparse
import json
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "res"

# Old CampusCase model index (0..11) -> new container family fallback
# 0:satchel, 1:first_aid, 2:folio, 3:parcel, 4:cooler, 5:toolbox,
# 6:duffel, 7:relic, 8:drawer, 9:locker, 10:flight, 11:crate
LEGACY_MODEL_TO_FAMILY = {
    0: "wardrobe",
    1: "med_case",
    2: "drawer",
    3: "express",
    4: "loose_std",  # cooler retired -> tabletop supply
    5: "toolbox",
    6: "wardrobe",
    7: "flight",     # relic + flight merged into obsidian flight case
    8: "drawer",
    9: "wardrobe",
    10: "flight",
    11: "express",
}

# Room-specific preferred container palette (matching Deliverable B)
ROOM_PROFILES: dict[int, tuple[str, list[str]]] = {
    # Library & Wenzheng (7)
    0: ("红卡密室", ["strongbox", "flight", "drawer", "drawer", "loose_hi", "loose_hi"]),
    35: ("专业文化工贸房", ["flight", "flight", "drawer", "drawer", "toolbox", "server"]),
    1: ("速摸电脑房", ["drawer", "drawer", "drawer", "wardrobe", "wardrobe", "server", "server"]),
    36: ("速摸过道房", ["express", "express", "wardrobe", "wardrobe", "loose_std"]),
    2: ("公开交战区", ["strongbox", "drawer", "drawer", "server", "server"]),
    33: ("情怀航空箱房", ["flight", "flight", "loose_hi", "wardrobe", "wardrobe"]),
    34: ("静谧文献房", ["strongbox", "drawer", "drawer", "drawer", "loose_hi"]),
    # Jizhong, J1, J8 (9)
    3: ("考场怪谈核心", ["drawer", "drawer", "wardrobe", "wardrobe", "server", "server"]),
    4: ("红卡密室", ["strongbox", "drawer", "drawer", "flight"]),
    5: ("房卡盲盒宝藏屋", ["express", "express", "express", "express", "wardrobe", "wardrobe", "wardrobe", "loose_hi"]),
    37: ("轻工科文书房", ["toolbox", "drawer", "drawer", "server"]),
    38: ("异常速摸房", ["drawer", "drawer", "express", "loose_hi"]),
    26: ("大型多主机房", ["server", "server", "server", "server", "wardrobe", "wardrobe", "wardrobe", "drawer"]),
    54: ("速摸文献点", ["drawer", "drawer", "drawer", "drawer", "server"]),
    27: ("电子速摸盲盒", ["server", "server", "express", "express", "drawer", "drawer"]),
    55: ("工科图纸房", ["toolbox", "drawer", "drawer", "server", "server"]),
    # CS, Info, Software, Eng (8)
    23: ("高产服务器大厅", ["server", "server", "server", "server", "server", "strongbox"]),
    52: ("科研运输箱专房", ["instrument", "instrument", "server", "server", "toolbox"]),
    24: ("电脑生活彩蛋房", ["server", "server", "server", "instrument", "wardrobe", "wardrobe"]),
    25: ("工具仪器大厅", ["toolbox", "toolbox", "toolbox", "instrument", "strongbox"]),
    53: ("金卡密室", ["instrument", "toolbox", "toolbox", "server"]),
    28: ("沙盘模型展区", ["flight", "toolbox", "toolbox", "loose_hi"]),
    32: ("红卡密室", ["server", "server", "instrument", "strongbox"]),
    59: ("开放高值实验房", ["server", "server", "toolbox", "toolbox", "loose_hi"]),
    # Four Gardens Living Area (19)
    6: ("补给工具房", ["loose_std", "loose_std", "toolbox", "wardrobe"]),
    7: ("快速补给站", ["loose_std", "loose_std", "loose_std", "express", "wardrobe"]),
    39: ("烟火特色收集点", ["loose_std", "loose_std", "flight", "wardrobe"]),
    8: ("毕业生情怀点", ["suitcase", "wardrobe", "wardrobe", "wardrobe", "server", "server"]),
    40: ("高密集挂衣房", ["wardrobe", "wardrobe", "wardrobe", "suitcase", "suitcase", "express"]),
    9: ("快速补给站点", ["loose_std", "loose_std", "loose_std", "strongbox", "wardrobe"]),
    41: ("补给快递箱", ["loose_std", "loose_std", "express", "express", "wardrobe"]),
    10: ("情怀机械小件", ["suitcase", "wardrobe", "wardrobe", "toolbox", "server", "server"]),
    11: ("外围工贸天堂", ["toolbox", "toolbox", "toolbox", "strongbox", "server"]),
    42: ("机械速摸点", ["toolbox", "toolbox", "express", "express", "server"]),
    12: ("综合盲盒仓库", ["express", "express", "express", "express", "loose_std", "loose_std", "strongbox"]),
    43: ("速摸周转区", ["express", "express", "express", "wardrobe", "wardrobe"]),
    13: ("紫卡密室", ["flight", "loose_hi", "loose_std", "loose_std"]),
    14: ("宿舍情怀点", ["suitcase", "wardrobe", "wardrobe", "wardrobe", "server"]),
    44: ("失物杂货奇点", ["express", "express", "wardrobe", "wardrobe", "drawer"]),
    15: ("房卡高产衣架房", ["wardrobe", "wardrobe", "wardrobe", "wardrobe", "suitcase", "express"]),
    45: ("室外挂衣房", ["wardrobe", "wardrobe", "wardrobe", "wardrobe", "loose_std"]),
    16: ("自习电脑点", ["drawer", "drawer", "drawer", "server", "server", "strongbox"]),
    46: ("速摸自习点", ["drawer", "drawer", "server", "server", "wardrobe"]),
    # Culture, Sports, Clinic, Parcel, Zhongshan (17)
    17: ("红卡密室", ["flight", "flight", "strongbox", "loose_hi"]),
    47: ("开放音像专业房", ["flight", "server", "server", "wardrobe"]),
    18: ("综合社团重箱区", ["flight", "flight", "strongbox", "wardrobe", "wardrobe", "wardrobe"]),
    48: ("紫卡密室", ["flight", "flight", "wardrobe", "wardrobe", "express"]),
    19: ("盲盒总站", ["express", "express", "express", "express", "express", "strongbox"]),
    49: ("小件盲盒异常", ["express", "express", "express", "drawer", "loose_hi"]),
    20: ("高密集挂衣房", ["wardrobe", "wardrobe", "wardrobe", "wardrobe", "wardrobe", "strongbox"]),
    21: ("金卡密室", ["strongbox", "flight", "flight", "loose_hi"]),
    22: ("运动航空箱区", ["flight", "wardrobe", "wardrobe", "toolbox"]),
    51: ("公开视野高值点", ["strongbox", "flight", "loose_std"]),
    50: ("外围医疗补给站", ["med_case", "med_case", "wardrobe"]),
    31: ("金卡密室", ["med_case", "med_case", "strongbox", "loose_hi"]),
    58: ("开放医疗档案房", ["med_case", "med_case", "drawer", "drawer", "loose_std"]),
    29: ("媒体电脑房", ["drawer", "drawer", "server", "server", "flight"]),
    56: ("静谧档案异常", ["drawer", "drawer", "flight", "server"]),
    30: ("开放文物厅", ["flight", "flight", "drawer", "drawer", "strongbox"]),
    57: ("金卡密室", ["strongbox", "drawer", "drawer", "loose_hi"]),
}


def nearest_room(x: int, y: int, z: int, rooms: list[dict], max_dist: float = 20.0) -> int:
    best, best_d = -1, max_dist * max_dist
    for i, r in enumerate(rooms):
        if abs(y - r["y"]) > 6:
            continue
        d2 = (x - r["x"]) ** 2 + (z - r["z"]) ** 2
        if d2 <= best_d:
            best, best_d = i, d2
    return best


def build_sites() -> dict:
    jiulong = json.loads((RES / "jiulong.json").read_text(encoding="utf-8"))
    vaults = json.loads((RES / "vault_sites.json").read_text(encoding="utf-8"))
    laptops = json.loads((RES / "laptop_sites.json").read_text(encoding="utf-8"))
    keyrooms = json.loads((RES / "keycard_rooms.json").read_text(encoding="utf-8"))

    rooms = jiulong["rooms"]
    assert len(rooms) == 60 == len(ROOM_PROFILES)
    locked_map = {r["roomIndex"]: r for r in keyrooms["rooms"]}

    # Collect physical anchor spots grouped by room or corridor, deduplicating by (x,y,z)
    occupied: set[tuple[int, int, int]] = set()
    room_anchors: dict[int, list[dict]] = defaultdict(list)
    corridor_sites: list[dict] = []

    def add_anchor(x: int, y: int, z: int, face: str, legacy_fam: str, source: str, name_hint: str = ""):
        pos = (x, y, z)
        if pos in occupied:
            return
        occupied.add(pos)
        ri = nearest_room(x, y, z, rooms, 18.0)
        rec = {
            "x": x, "y": y, "z": z, "face": face,
            "legacyFamily": legacy_fam, "source": source, "hint": name_hint,
        }
        if ri >= 0:
            room_anchors[ri].append(rec)
        else:
            corridor_sites.append(rec)

    # 1. Vault sites first (highest spatial fidelity, keep locker13/instrument/suitcase/strongbox)
    for idx, v in enumerate(vaults):
        fam = "drawer" if v["kind"] == "dispatch" else v["kind"]
        add_anchor(v["x"], v["y"], v["z"], v["face"], fam, f"vault:{idx}", v["name"])

    # 2. Laptop sites -> server/host
    for idx, lp in enumerate(laptops):
        add_anchor(lp["x"], lp["y"], lp["z"], lp["face"], "server", f"laptop:{idx}", lp["name"])

    # 3. Regular loot sites (850)
    for idx, b in enumerate(jiulong["loot"]):
        fam = LEGACY_MODEL_TO_FAMILY[jiulong["models"][idx]]
        add_anchor(b["x"], b["y"], b["z"], "south", fam, f"loot:{idx}", b["name"] or b["kind"])

    # 4. Loose spots (750) — keep start spots mandatory, use room desk/room spots as T0 loose anchors
    loose_sites: list[dict] = []
    for idx, ls in enumerate(jiulong["loose"]):
        pos = (ls["x"], ls["y"], ls["z"])
        if pos in occupied:
            continue
        ri = nearest_room(ls["x"], ls["y"], ls["z"], rooms, 18.0)
        if ls["name"] == "start":
            occupied.add(pos)
            loose_sites.append({
                "id": f"loose_start_{idx}",
                "x": ls["x"], "y": ls["y"], "z": ls["z"], "face": "south",
                "family": "loose_std", "roomId": "corridor", "roomName": "出发点补给",
                "lockedRoom": False, "mandatory": True, "source": f"loose:{idx}",
            })
        elif ri >= 0 and ls["name"] in ("desk", "room", "stage"):
            add_anchor(ls["x"], ls["y"], ls["z"], "south", "loose_std", f"loose:{idx}", ls["name"])
        else:
            # Keep ~40% of open corridor loose spots as tabletop supplies/high-glint spots
            if idx % 5 in (0, 2):
                occupied.add(pos)
                fam = "loose_hi" if ls["name"] in ("stage", "shelter") else "loose_std"
                loose_sites.append({
                    "id": f"loose_open_{idx}",
                    "x": ls["x"], "y": ls["y"], "z": ls["z"], "face": "south",
                    "family": fam, "roomId": "corridor", "roomName": ls["kind"],
                    "lockedRoom": False, "mandatory": False, "source": f"loose:{idx}",
                })

    sites: list[dict] = []
    room_summary = []

    # Assign tailored containers inside each of the 60 rooms
    for ri in range(60):
        role, desired = ROOM_PROFILES[ri]
        anchors = room_anchors[ri]
        r = rooms[ri]
        rid = f"r{ri:02d}"
        locked = ri in locked_map
        # Preserve any locker13 anchor explicitly
        locker_anchors = [a for a in anchors if a["legacyFamily"] == "locker13"]
        other_anchors = [a for a in anchors if a["legacyFamily"] != "locker13"]

        assigned = []
        for idx_l, a in enumerate(locker_anchors):
            assigned.append({
                "id": f"{rid}_locker13_{idx_l}",
                "x": a["x"], "y": a["y"], "z": a["z"], "face": a["face"],
                "family": "locker13", "roomId": rid, "roomName": r["name"],
                "lockedRoom": locked, "mandatory": False, "source": a["source"],
            })

        # Match desired families greedily onto real room coordinates
        used = set()
        for slot_i, fam in enumerate(desired):
            pick = None
            for ai, a in enumerate(other_anchors):
                if ai not in used and a["legacyFamily"] == fam:
                    pick = ai
                    break
            if pick is None:
                for ai, a in enumerate(other_anchors):
                    if ai not in used:
                        pick = ai
                        break
            if pick is None:
                # Fallback anchor slightly offset around room center if room had fewer legacy anchors
                ox = (slot_i % 3) * 2 - 2
                oz = (slot_i // 3) * 2 - 1
                assigned.append({
                    "id": f"{rid}_{fam}_{slot_i}",
                    "x": r["x"] + ox, "y": r["y"], "z": r["z"] + oz, "face": "south",
                    "family": fam, "roomId": rid, "roomName": r["name"],
                    "lockedRoom": locked, "mandatory": locked, "source": "synthesized_room_slot",
                })
            else:
                used.add(pick)
                a = other_anchors[pick]
                assigned.append({
                    "id": f"{rid}_{fam}_{slot_i}",
                    "x": a["x"], "y": a["y"], "z": a["z"], "face": a["face"],
                    "family": fam, "roomId": rid, "roomName": r["name"],
                    "lockedRoom": locked, "mandatory": locked, "source": a["source"],
                })

        sites.extend(assigned)
        room_summary.append({
            "roomId": rid,
            "name": r["name"],
            "role": role,
            "locked": locked,
            "keycard": locked_map[ri]["keycardKey"] if locked else "",
            "containers": dict(Counter(s["family"] for s in assigned)),
        })

    # Keep curated corridor containers (deduplicated, avoiding bloated duplicates)
    # Keep all corridor vaults/laptops + every 2nd regular corridor loot box so open campus stays lively without spam
    for ci, a in enumerate(corridor_sites):
        is_special = a["source"].startswith(("vault:", "laptop:"))
        if not is_special and ci % 2 == 1:
            continue
        sites.append({
            "id": f"corr_{ci}",
            "x": a["x"], "y": a["y"], "z": a["z"], "face": a["face"],
            "family": a["legacyFamily"], "roomId": "corridor", "roomName": a["hint"] or "校区沿线",
            "lockedRoom": False, "mandatory": False, "source": a["source"],
        })

    sites.extend(loose_sites)

    # Verify every quest room has >=2 containers and every start end has a nearby loose_std
    for rs in room_summary:
        assert sum(rs["containers"].values()) >= 3, f"Too few containers in {rs['roomId']}"
    for end in jiulong["ends"]:
        near_start = [
            s for s in sites
            if s["family"] == "loose_std" and abs(s["x"] - end["x"]) <= 40 and abs(s["z"] - end["z"]) <= 40
        ]
        assert near_start, f"Start end missing nearby loose_std: {end['name']}"

    return {
        "schema": 21,
        "summary": {
            "totalSites": len(sites),
            "byFamily": dict(Counter(s["family"] for s in sites)),
            "lockedRoomSites": sum(1 for s in sites if s["lockedRoom"]),
            "roomsCovered": len(room_summary),
        },
        "rooms": room_summary,
        "sites": sites,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()

    out = build_sites()
    path = RES / "container_sites.json"
    rendered = json.dumps(out, ensure_ascii=False, indent=2) + "\n"
    if args.check:
        assert path.exists(), f"Missing {path}"
        assert path.read_text(encoding="utf-8") == rendered, f"Out of sync: {path}"
    else:
        path.write_text(rendered, encoding="utf-8")
    print("OK container_sites v21:", out["summary"])


if __name__ == "__main__":
    main()
