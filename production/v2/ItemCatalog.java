package seu.v2;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Data-driven item catalog for SEU Bell v2/3.1 (schema 21).
 * Replaces hardcoded numeric ID ranges and guarantees lossless provenance preservation.
 */
public final class ItemCatalog {
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public record Provenance(
        String serial,
        String source,
        int round,
        int mode,
        int remainingSec,
        int tokens,
        String plaqueNote
    ) {
        public Provenance {
            serial = serial == null ? "" : serial;
            source = source == null ? "候车厅" : source;
            plaqueNote = plaqueNote == null ? "" : plaqueNote;
        }

        public static Provenance create(String source, int round, int mode, int remainingSec, int tokens) {
            return new Provenance(UUID.randomUUID().toString(), source, round, mode, remainingSec, tokens, "");
        }

        public Provenance withPlaque(String note) {
            String clean = note == null ? "" : note.strip();
            if (clean.codePointCount(0, clean.length()) > 24) {
                clean = clean.substring(0, clean.offsetByCodePoints(0, 24));
            }
            return new Provenance(serial, source, round, mode, remainingSec, tokens, clean);
        }
    }

    public record ItemDef(
        String key,
        Integer legacyId,
        String name,
        String domain,
        String series,
        String setId,
        int tier,
        String tierName,
        String color,
        int[] size,
        int price,
        double pricePerCell,
        String displayMode,
        List<String> questGroups,
        List<Integer> favContacts,
        List<String> pools,
        List<String> flags,
        Map<String, Object> extra,
        String story
    ) {
        public int width() { return size[0]; }
        public int height() { return size[1]; }
        public int area() { return size[0] * size[1]; }
        public boolean isCollectible() { return "COLLECTIBLE".equals(domain); }
        public boolean isKeycard() { return "KEYCARD".equals(domain); }
        public boolean isConsumable() { return "CONSUMABLE".equals(domain); }
        public boolean isTradePart() { return "TRADE_PART".equals(domain); }
        public boolean hasFlag(String flag) { return flags != null && flags.contains(flag); }
        public boolean canSafeProtect() { return !hasFlag("no_safe") && !hasFlag("noSafe") && !hasFlag("raid_only") && !hasFlag("raidOnly") && !hasFlag("sealedBox"); }
        public boolean isPrestigeRed() { return tier >= 6 || hasFlag("prestige_red"); }
        public boolean isRegularRed() { return tier == 5; }
        public boolean isGold() { return tier == 4; }

        public int maxUses() {
            if (extra == null || !extra.containsKey("maxUses")) return 0;
            Object v = extra.get("maxUses");
            return v instanceof Number n ? n.intValue() : 0;
        }

        public String targetRoomId() {
            if (extra == null || !extra.containsKey("roomId")) return "";
            Object v = extra.get("roomId");
            return v == null ? "" : v.toString();
        }
    }

    public record SeriesDef(String name, int order, int favContact) {}
    public record SetDef(String id, String name, String series, String reward) {}

    public record LegacyRule(
        int legacyId,
        String legacyName,
        String action,
        String targetKey,
        Integer compensateCash
    ) {}

    public record MigrationOutcome(
        String action,
        String targetKey,
        int compensateCash,
        Provenance provenance
    ) {}

    private record RawCatalog(
        int schema,
        Map<String, SeriesDef> series,
        List<SetDef> sets,
        List<ItemDef> items,
        List<LegacyRule> legacyMigration
    ) {}

    public final int schema;
    public final Map<String, SeriesDef> series;
    public final List<SetDef> sets;
    public final List<ItemDef> items;
    private final Map<String, ItemDef> byKey = new LinkedHashMap<>();
    private final Map<Integer, LegacyRule> legacyRules = new HashMap<>();
    private final Map<String, List<ItemDef>> bySeries = new LinkedHashMap<>();
    private final Map<String, List<ItemDef>> bySet = new LinkedHashMap<>();

    private ItemCatalog(RawCatalog raw) {
        this.schema = raw.schema;
        this.series = Collections.unmodifiableMap(new LinkedHashMap<>(raw.series));
        this.sets = List.copyOf(raw.sets);
        this.items = List.copyOf(raw.items);
        for (ItemDef item : this.items) {
            if (byKey.put(item.key(), item) != null) {
                throw new IllegalStateException("Duplicate catalog item key: " + item.key());
            }
            if (item.isCollectible()) {
                bySeries.computeIfAbsent(item.series(), k -> new ArrayList<>()).add(item);
                if (item.setId() != null && !item.setId().isEmpty()) {
                    bySet.computeIfAbsent(item.setId(), k -> new ArrayList<>()).add(item);
                }
            }
        }
        for (LegacyRule r : raw.legacyMigration) {
            legacyRules.put(r.legacyId(), r);
        }
    }

    public static ItemCatalog load(Path jsonFile) throws IOException {
        try (Reader r = Files.newBufferedReader(jsonFile, StandardCharsets.UTF_8)) {
            return load(r);
        }
    }

    public static ItemCatalog load(Reader r) {
        return new ItemCatalog(GSON.fromJson(r, RawCatalog.class));
    }

    public ItemDef get(String key) {
        return byKey.get(key);
    }

    public ItemDef require(String key) {
        ItemDef d = byKey.get(key);
        if (d == null) throw new IllegalArgumentException("Unknown catalog item: " + key);
        return d;
    }

    public List<ItemDef> collectibles() {
        return items.stream().filter(ItemDef::isCollectible).toList();
    }

    public List<ItemDef> inSeries(String seriesId) {
        return Collections.unmodifiableList(bySeries.getOrDefault(seriesId, List.of()));
    }

    public List<ItemDef> inSet(String setId) {
        return Collections.unmodifiableList(bySet.getOrDefault(setId, List.of()));
    }

    public boolean matchesQuestGroup(String key, String group) {
        ItemDef d = byKey.get(key);
        return d != null && d.questGroups() != null && d.questGroups().contains(group);
    }

    /**
     * Fixes the legacy readMark() erasure bug:
     * Any existing provenance is ALWAYS preserved regardless of item tier.
     * Newly generated items receive provenance if collectible, keycard, or tier >= 2.
     */
    public Provenance ensureProvenance(String key, Provenance existing, String source, int round, int mode, int remSec) {
        if (existing != null && !existing.serial().isBlank()) {
            return existing;
        }
        ItemDef d = byKey.get(key);
        if (d == null) return null;
        if (d.isCollectible() || d.isKeycard() || d.tier() >= 2) {
            return Provenance.create(source, round, mode, remSec, 0);
        }
        return null;
    }

    /** Migrates a schema-20 numeric item ID (0..317) to v21 semantics without losing provenance. */
    public MigrationOutcome migrateLegacy(int legacyId, Provenance existing) {
        LegacyRule r = legacyRules.get(legacyId);
        if (r == null) {
            return new MigrationOutcome("COMPENSATE_CASH", null, 50, null);
        }
        if ("COMPENSATE_CASH".equals(r.action())) {
            int cash = r.compensateCash() == null ? 30 : r.compensateCash();
            return new MigrationOutcome("COMPENSATE_CASH", null, cash, null);
        }
        Provenance kept = existing != null && !existing.serial().isBlank() ? existing : null;
        return new MigrationOutcome(r.action(), r.targetKey(), 0, kept);
    }
}
