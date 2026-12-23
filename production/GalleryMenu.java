package seu;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import seu.v2.ContactEconomy.ContactDef;
import seu.v2.ItemCatalog.ItemDef;
import seu.v2.MuseumVault;
import seu.v2.MuseumVault.StoredRelic;

import static seu.Bell.*;
import static seu.Collections31.catalog;

/** Native six-row menus. Only the visible page has item stacks. */
final class GalleryMenu {
    private static final com.google.gson.JsonObject LETTERS = data("gallery_letters", com.google.gson.JsonObject.class);
    private static final int PAGE = 28;
    private static final int[] TABS = {10, 11, 12, 14, 15, 16};
    private static final String[] SERIES = {"cherry_sapling", "note_block", "comparator",
        "writable_book", "echo_shard", "chest"};
    private static final String[] SETS = {"pink_petals", "cod", "music_disc_cat", "jukebox",
        "map", "soul_lantern", "ender_chest", "nether_star"};
    private final Collections31 g;
    private final Bell b;

    GalleryMenu(Collections31 g) {
        this.g = g;
        b = g.b;
    }

    private final class Page {
        final SimpleContainer inv = new SimpleContainer(54);
        final Runnable[] actions = new Runnable[54];

        void put(int slot, ItemStack stack, Runnable click) {
            inv.setItem(slot, stack);
            actions[slot] = click;
        }

        <T> void grid(List<T> items, int page, IntConsumer turn, BiConsumer<Integer,T> draw) {
            int last = Math.max(0, (items.size() - 1) / PAGE);
            int current = Math.clamp(page, 0, last);
            int start = current * PAGE;
            for (int i = 0; i < PAGE && start + i < items.size(); i++)
                draw.accept(10 + i / 7 * 9 + i % 7, items.get(start + i));
            if (current > 0) put(47, icon("arrow", "上一页", BLUE), () -> turn.accept(current - 1));
            if (current < last) put(51, icon("arrow", "下一页", BLUE), () -> turn.accept(current + 1));
            if (last > 0) put(49, icon("paper", (current + 1) + " / " + (last + 1), WHITE), null);
        }

        void show(String title, Runnable back) {
            actions[45] = back;
            b.board(title, inv, (slot, btn) -> {
                Runnable action = actions[slot];
                if (action != null && (btn == 0 || btn == 1)) action.run();
            });
        }
    }

    void open() {
        var p = new Page();
        var all = catalog.collectibles();
        var m = g.museum;
        String total = m.museumCount() + " / " + all.size();
        p.put(4, icon("enchanted_book", "全部藏品   " + total, GOLD, "带出校园即可点亮图鉴"),
            () -> browse("全部藏品", all, 0, 0, this::open));
        for (var entry : catalog.series.entrySet()) {
            var series = entry.getValue();
            int i = series.order() - 1;
            var progress = m.seriesProgress(entry.getKey());
            String count = progress.found() + " / " + progress.total();
            p.put(TABS[i], icon(SERIES[i], series.name(), progress.found() == progress.total() ? GOLD : BLUE, count),
                () -> browse(shortName(entry.getKey()), catalog.inSeries(entry.getKey()), 0, 0, this::open));
        }
        p.put(28, icon("nether_star", "套系   " + m.completedSets().size() + " / " + catalog.sets.size(), GOLD), this::sets);
        p.put(30, icon("book", "校园物资年鉴", BLUE, "口粮与医疗 · 门禁与通行 · 工贸零件"), () -> almanac(0, 0));
        p.put(32, icon("name_tag", "八方联系人", GREEN, "赠送多余藏品，兑换门禁卡和补给"), this::contacts);
        p.put(34, icon("glow_item_frame", "公寓陈列   " + b.homeStage() + " / 4 间", GOLD,
            "每间 8 个手账位、4 座玻璃展台"), () -> room(Math.max(0, b.aptRoom()), null, this::open));
        p.put(49, icon("ender_chest", "典藏库   " + m.allRelics().size() + " 件", BLUE, "查看每件实物的出处与展位"),
            () -> browse("全部藏品", all, 2, 0, this::open));
        if (!b.s.active) {
            p.put(47, icon("bundle", "旧物捐赠", GOLD), g::donateMenu);
            p.put(51, icon("chest_minecart", "随身藏品入库", GREEN,
                "一键收存全部随身藏品与七星奖章", "可陈列、赠送副本，不能取回出售"), () ->
                confirm("确认将随身藏品转入典藏库", icon("bundle","入库后不可取回出售",GOLD,
                    "保护格与旧物维持原状"), "确认入藏", g::depositBag, this::open));
        }
        p.show("九龙湖典藏馆   " + total, () -> b.queue = 0);
    }

    private static String shortName(String series) {
        return Collections31.LABELS[catalog.series.get(series).order() - 1];
    }

    private String progress(List<ItemDef> items) {
        return items.stream().filter(d -> g.museum.isDiscovered(d.key())).count() + " / " + items.size();
    }

    private void sets() {
        var p = new Page();
        for (int i = 0; i < catalog.sets.size(); i++) {
            var set = catalog.sets.get(i);
            var members = catalog.inSet(set.id());
            boolean done = members.stream().allMatch(d -> g.museum.isDiscovered(d.key()));
            p.put(10 + i / 4 * 18 + i % 4 * 2, icon(SETS[i], set.name(), done ? GOLD : BLUE,
                progress(members), done ? "已达成套系成就" : "集齐可解锁套系成就"),
                () -> browse(set.name(), members, 0, 0, this::sets));
        }
        p.show("套系   " + g.museum.completedSets().size() + " / " + catalog.sets.size(), this::open);
    }

    private static final String[] FILTER = {"全部", "未收集", "在库", "精选至珍藏", "传说", "至宝与秘宝"};
    private static final String[] FILTER_ICON = {"book", "gray_dye", "ender_chest", "amethyst_shard", "gold_ingot", "redstone"};

    private void browse(String title, List<ItemDef> items, int filter, int page, Runnable back) {
        var p = new Page();
        var m = g.museum;
        var counts = new HashMap<String,Integer>();
        for (var r : m.allRelics()) counts.merge(r.itemKey, 1, Integer::sum);
        for (int i = 0; i < FILTER.length; i++) {
            int f = i;
            p.put(i < 3 ? i + 1 : i + 2, icon(FILTER_ICON[i], (filter == i ? "◆  " : "") + FILTER[i],
                filter == i ? GOLD : BLUE), () -> browse(title, items, f, 0, back));
        }
        var visible = items.stream().filter(d -> switch (filter) {
            case 1 -> !m.isDiscovered(d.key());
            case 2 -> counts.containsKey(d.key());
            case 3 -> d.tier() <= 3;
            case 4 -> d.tier() == 4;
            case 5 -> d.tier() >= 5;
            default -> true;
        }).toList();
        if (visible.isEmpty()) p.put(22, icon("paper", filter == 1 ? "本页藏品已集齐" :
            filter == 2 ? "暂无馆藏实物" : "该分类暂无藏品", GRAY), null);
        p.grid(visible, page, next -> browse(title, items, filter, next, back), (slot, d) -> {
            int count = counts.getOrDefault(d.key(), 0);
            var lore = new ArrayList<String>();
            lore.add(d.tierName() + "  ·  " + d.width() + "×" + d.height() + "  ·  " + stand(d));
            lore.add("线索  " + source(d));
            if (!d.setId().isEmpty()) for (var set : catalog.sets)
                if (set.id().equals(d.setId())) lore.add(set.name() + "   " + progress(catalog.inSet(set.id())));
            Integer first = m.firstDiscoveredRound(d.key());
            if (first == null) {
                p.put(slot, icon("gray_dye", d.name(), GRAY, lore.toArray(String[]::new)), null);
                return;
            }
            lore.add(d.story());
            lore.add((first > 0 ? "第 " + first + " 局点亮" : "已点亮") + "  ·  " + value(d));
            lore.add(count > 0 ? "查看馆藏实物  ×" + count : "馆内尚无实物");
            ItemStack stack = art(d, lore);
            if (count > 1) stack.setCount(Math.min(count, stack.getMaxStackSize()));
            p.put(slot, stack, count == 0 ? null : () -> copies(d, null, 0, () -> browse(title, items, filter, page, back)));
        });
        p.show(filter == 2 && items.size() == catalog.collectibles().size()
            ? "典藏库   " + visible.size() + " 种" : title + "   " + progress(items), back);
    }

    private static ItemStack art(ItemDef d, List<String> lore) {
        int id = Collections31.itemId(d.key());
        var stack = id >= 0 && id < prizes.length ? prize(id, 1) : raw("paper");
        return named(stack, d.name(), Integer.parseInt(d.color().substring(1), 16), lore.toArray(String[]::new));
    }

    private static String value(ItemDef d) {
        if (d.hasFlag("apiToken")) return "按实际额度估价";
        int value = prizes[Collections31.itemId(d.key())].price();
        return value > 0 ? value + " 校园币" : "不可出售";
    }

    private static String source(ItemDef d) {
        if (d.hasFlag("milestone_only")) return "攻克算力工作站的七道难题";
        return d.pools().stream().map(key -> switch (key) {
            case "loose_std" -> "桌面补给";
            case "loose_hi" -> "展台";
            case "wardrobe" -> "个人储物格";
            case "express" -> "东门快递箱";
            case "drawer" -> "档案抽屉";
            case "med_case" -> "校医急救箱";
            case "toolbox" -> "工科工具柜";
            case "server" -> "服务器机柜";
            case "flight" -> "巡演航空箱";
            case "strongbox" -> "密码保险柜";
            case "instrument" -> "科研运输箱";
            case "locker13" -> "第十三号柜";
            case "suitcase" -> "毕业生行李箱";
            default -> key;
        }).collect(Collectors.joining("、"));
    }

    private void almanac(int tab, int page) {
        var p = new Page();
        String[] labels = {"口粮与医疗", "门禁与通行", "工贸零件"};
        String[] icons = {"bread", "tripwire_hook", "repeater"};
        for (int i = 0; i < labels.length; i++) {
            int j = i;
            p.put(2 + i * 2, icon(icons[i], labels[i], i == tab ? GOLD : BLUE), () -> almanac(j, 0));
        }
        var items = catalog.items.stream().filter(d -> switch (tab) {
            case 0 -> d.isConsumable();
            case 1 -> d.isKeycard();
            default -> d.isTradePart();
        }).toList();
        p.grid(items, page, next -> almanac(tab, next), (slot, d) -> {
            var lines = new ArrayList<String>();
            lines.add(d.tierName() + "  ·  " + d.width() + "×" + d.height() + "  ·  " + value(d));
            lines.add(d.story());
            if (!d.pools().isEmpty()) lines.add(source(d));
            for (var c : g.economy.contacts()) if (c.exchanges().stream().anyMatch(x -> x.itemKey().equals(d.key())))
                lines.add(c.resident() + "可兑换");
            p.put(slot, art(d, lines), null);
        });
        p.show("校园物资年鉴   " + labels[tab], this::open);
    }

    private ItemStack card(ContactDef c) {
        int id = c.id();
        var e = g.economy;
        var lines = new ArrayList<String>();
        lines.add("“" + c.greeting() + "”");
        lines.add(e.rankLabel(id) + "  ·  好感 " + e.rep(id) + "  ·  " + e.credits(id) + " 点");
        for (String fav : c.favSeries()) lines.add("偏爱  " + shortName(fav) + "   ×" + c.favBonusMultiplier());
        var story = c.storyUnlock();
        if (story != null && e.unlockedStories().contains(story.id())) lines.add("已解锁《" + story.title() + "》");
        return icon(roles[id], c.resident() + "  ·  " + c.faction(), GOLD, lines.toArray(String[]::new));
    }

    private void contacts() {
        var p = new Page();
        for (var c : g.economy.contacts()) {
            int id = c.id();
            p.put(10 + id / 4 * 18 + id % 4 * 2, card(c), () -> contact(id, 0));
        }
        p.show("八方联系人", this::open);
    }

    private void confirm(String title, ItemStack stack, String action, Runnable apply, Runnable back) {
        var p = new Page();
        p.put(13, stack, null);
        p.put(30, icon("lime_dye", action, GREEN), () -> {
            if (!b.s.active) apply.run();
            back.run();
        });
        p.put(32, icon("red_dye", "取消", RED), back);
        p.show(title, back);
    }

    private void contact(int id, int page) {
        var e = g.economy;
        var c = e.contact(id);
        var p = new Page();
        Runnable refresh = () -> contact(id, page);
        p.put(0, card(c), this::contacts);
        var letter = c.storyUnlock();
        if (letter != null && e.unlockedStories().contains(letter.id())) {
            List<String> paragraphs = new ArrayList<>();
            for (var line : LETTERS.getAsJsonArray(letter.id())) {
                String text = line.getAsString();
                for (int j=0; j<text.length(); j+=19) paragraphs.add(text.substring(j, Math.min(j+19, text.length())));
                paragraphs.add("");
            }
            paragraphs.add("—— " + c.resident());
            p.put(1, icon("writable_book", letter.title(), GOLD, paragraphs.toArray(String[]::new)), null);
        }
        for (int i = 0; i < c.exchanges().size(); i++) {
            var offer = c.exchanges().get(i);
            var d = catalog.require(offer.itemKey());
            var q = e.quote(id, d.key(), b.s.cash);
            var lines = new ArrayList<String>();
            lines.add(d.story());
            if (q.success()) lines.add("兑换   " + q.creditsSpent() + " 点  +  " + q.cashSpent() + " 校园币");
            else {
                lines.add("兑换   " + offer.valuePoints() + " 点");
                lines.add(q.message());
            }
            if (b.s.active) lines.add("回候车厅后可兑换");
            var stack = art(d, lines);
            p.put(3 + i * 2, stack, !q.success() || b.s.active ? null : () ->
                confirm("支付 " + q.creditsSpent() + " 点 + " + q.cashSpent() + " 币", stack,
                    "向" + c.resident() + "兑换", () -> g.buy(id, d.key()), refresh));
        }
        // The vault withdraws the first unmounted copy in insertion order.
        var gifts = new LinkedHashMap<String,StoredRelic>();
        for (var r : g.museum.allRelics())
            if (!g.museum.isMounted(r.relicUid)) gifts.putIfAbsent(r.itemKey, r);
        var available = gifts.values().stream()
            .filter(r -> e.previewGift(id, r.itemKey, g.museum, false).allowed())
            .sorted(Comparator.comparing(r -> !e.isFavorite(id, catalog.require(r.itemKey)))).toList();
        if (available.isEmpty()) p.put(22, icon("paper", "暂无可赠副本", GRAY, "每种留一件，展品不送出"), null);
        p.grid(available, page, next -> contact(id, next), (slot, r) -> {
            var d = catalog.require(r.itemKey);
            var q = e.previewGift(id, r.itemKey, g.museum, false);
            var lines = provenance(r);
            lines.add((q.favorite() ? "偏爱 ×" + c.favBonusMultiplier() : "赠礼") + "   好感 +" +
                Math.min(150 - e.rep(id), q.affinityGain()) + "   点数 +" + q.creditPointsGain());
            lines.add(b.s.active ? "回候车厅后可赠送" : "赠送后保留 " + (g.museum.countCopies(r.itemKey) - 1) + " 件");
            var stack = art(d, lines);
            p.put(slot, stack, b.s.active ? null : () ->
                confirm("赠给" + c.resident(), stack, "送出一件", () -> g.gift(id, d.key()), refresh));
        });
        p.show(c.resident() + "   " + e.credits(id) + " 点   " + b.s.cash + " 币", this::contacts);
    }

    private static ArrayList<String> provenance(StoredRelic r) {
        var lines = new ArrayList<String>();
        var mark = r.provenance;
        if (mark != null) {
            lines.add(mark.source());
            if (mark.round() > 0) {
                String mode = mark.mode() >= 0 && mark.mode() < modes.length ? "  ·  " + modes[mark.mode()] : "";
                int sec = mark.remainingSec();
                String time = sec > 0 ? String.format(Locale.ROOT, "  ·  剩余 %02d:%02d", sec / 60, sec % 60) : "";
                lines.add("第 " + mark.round() + " 局" + mode + time);
            }
            if (!mark.plaqueNote().isBlank()) lines.add("「" + mark.plaqueNote() + "」");
        }
        return lines;
    }

    private static String stand(ItemDef d) {
        return "3d_pedestal".equals(d.displayMode()) ? "玻璃展台" : "手账墙";
    }

    private record Spot(int room, int pos) {
        boolean large() { return pos >= 8; }
        int local() { return large() ? pos - 8 : pos; }
        int index() { return room * (large() ? 4 : 8) + local(); }
        String name() {
            if (!large()) return APT_DESK[index() / 2] + " · 手账墙 " + (local() + 1);
            return switch (local()) {
                case 0 -> "西北玻璃展台";
                case 1 -> "东北玻璃展台";
                case 2 -> "西南玻璃展台";
                default -> "东南玻璃展台";
            };
        }
        boolean fits(ItemDef d) { return (large() ? "3d_pedestal" : "2d_corkboard").equals(d.displayMode()); }
        String uid(MuseumVault m) { return large() ? m.pedestalAt(index()) : m.corkboardAt(index()); }
    }

    private void change(Spot spot, StoredRelic relic) {
        var m = g.museum;
        if (b.s.active || spot.room() >= b.homeStage()) return;
        if (relic != null && (spot.uid(m) != null || m.isMounted(relic.relicUid))) return;
        String uid = relic == null ? null : relic.relicUid;
        if (spot.large() ? m.mountPedestal(spot.index(), uid) : m.mountCorkboard(spot.index(), uid)) {
            b.aptRefresh();
            b.save();
        }
    }

    private void room(int room, StoredRelic selected, Runnable back) {
        var p = new Page();
        int stage = b.homeStage();
        for (int i = 0; i < APT_ROOM.length; i++) {
            int j = i;
            if (i < stage) p.put(1 + i * 2, icon(APT_ICON[i], (room == i ? "◆  " : "") + APT_ROOM[i],
                room == i ? GOLD : BLUE), () -> room(j, selected, back));
            else p.put(1 + i * 2, icon("gray_stained_glass", APT_ROOM[i], GRAY,
                "完成主线第 " + APT_TASK[i] + " 项后，在公寓营造册中施工"), null);
        }
        if (room >= stage) {
            p.show("公寓陈列   等待入住", back);
            return;
        }
        int occupied = 0;
        for (int i = 0; i < 12; i++) {
            var spot = new Spot(room, i);
            // Each column represents one corner, with two pins above its pedestal.
            int slot = spot.large() ? 37 + spot.local() * 2 : 10 + i / 2 * 2 + i % 2 * 9;
            var relic = g.museum.getRelic(spot.uid(g.museum));
            if (relic != null) {
                occupied++;
                var lines = provenance(relic);
                boolean canRemove = selected == null && !b.s.active;
                lines.add(spot.name() + (canRemove ? "  ·  点击撤回典藏库" : ""));
                p.put(slot, art(catalog.require(relic.itemKey), lines), canRemove ? () -> {
                    change(spot, null);
                    room(room, null, back);
                } : null);
            } else {
                boolean fits = selected == null || spot.fits(catalog.require(selected.itemKey));
                String action = b.s.active ? "回候车厅后可陈列" : selected == null ? "挑选藏品" :
                    fits ? "陈列" + catalog.require(selected.itemKey).name() : "需使用" + stand(catalog.require(selected.itemKey));
                p.put(slot, icon(spot.large() ? "glass" : "item_frame", spot.name(), fits ? BLUE : GRAY, action),
                    !fits || b.s.active ? null : () -> {
                        if (selected == null) copies(null, spot, 0, () -> room(room, null, back));
                        else { change(spot, selected); back.run(); }
                    });
            }
        }
        p.show(APT_ROOM[room] + "   " + occupied + " / 12", back);
    }

    /** Exactly one of kind (from the catalog) and target (from a vacant slot) is set. */
    private void copies(ItemDef kind, Spot target, int page, Runnable back) {
        var p = new Page();
        var m = g.museum;
        var items = m.allRelics().stream().filter(r -> kind != null ? kind.key().equals(r.itemKey)
            : target.fits(catalog.require(r.itemKey)) && !m.isMounted(r.relicUid)).toList();
        if (items.isEmpty()) p.put(22, icon("paper", "暂无可上架的藏品", GRAY, "先将随身藏品存入典藏库"), null);
        if (kind != null) {
            int number = catalog.collectibles().indexOf(kind) + 1;
            p.put(4, icon("oak_sign", "展签   " + number, GOLD, "在公寓内输入 /jl label " + number + " 文字",
                "最多 24 字，优先为已展出的实物题签"), null);
        }
        Runnable refresh = () -> copies(kind, target, page, back);
        p.grid(items, page, next -> copies(kind, target, next, back), (slot, r) -> {
            var d = catalog.require(r.itemKey);
            var lines = provenance(r);
            Runnable act = null;
            if (target != null) {
                lines.add("上架至" + APT_ROOM[target.room()] + "  ·  " + target.name());
                act = () -> { change(target, r); back.run(); };
            } else if (m.isMounted(r.relicUid)) {
                for (int i = 0; i < b.homeStage() * 12; i++) {
                    var spot = new Spot(i / 12, i % 12);
                    if (!r.relicUid.equals(spot.uid(m))) continue;
                    lines.add(APT_ROOM[spot.room()] + "  ·  " + spot.name());
                    if (!b.s.active) lines.add("点击撤回典藏库");
                    act = () -> { change(spot, null); refresh.run(); };
                    break;
                }
            } else {
                lines.add(b.s.active ? "在库" : "选择" + stand(d) + "展位");
                act = () -> room(Math.max(0, b.aptRoom()), r, refresh);
            }
            p.put(slot, art(d, lines), b.s.active ? null : act);
        });
        p.show(kind == null ? "选择展品   " + target.name() : kind.name(), back);
    }
}
