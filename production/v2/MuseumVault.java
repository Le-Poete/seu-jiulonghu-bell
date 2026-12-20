package seu.v2;

import java.util.*;
import seu.v2.ItemCatalog.ItemDef;
import seu.v2.ItemCatalog.Provenance;
import seu.v2.ItemCatalog.SetDef;

/**
 * Dual-layer Museum & Apartment Showcase model:
 * - Almanac (functional encyclopedia for consumables/keycards/parts)
 * - Jiulonghu Museum (126 collectibles discovered + first round + set progress)
 * - Unlimited CollectionVault storing real physical relics with full Provenance
 * - 32 Corkboard/Desk light slots (2d_corkboard) + 16 Glass Pedestals (3d_pedestal)
 * - 24-char player custom exhibition plaques & last-copy protection against accidental gifting
 */
public final class MuseumVault {
    public static final int CORKBOARD_SLOTS = 32;
    public static final int PEDESTAL_SLOTS = 16;

    public static final class StoredRelic {
        public final String relicUid;
        public final String itemKey;
        public Provenance provenance;

        public StoredRelic(String relicUid, String itemKey, Provenance provenance) {
            this.relicUid = relicUid;
            this.itemKey = itemKey;
            this.provenance = provenance;
        }
    }

    public record SeriesProgress(String seriesId, String name, int found, int total) {}

    private final ItemCatalog catalog;
    private final Set<String> almanacSeen = new LinkedHashSet<>();
    private final Set<String> museumDiscovered = new LinkedHashSet<>();
    private final Map<String, Integer> firstRound = new HashMap<>();
    private final Map<String, StoredRelic> vault = new LinkedHashMap<>();
    private final String[] corkboard = new String[CORKBOARD_SLOTS];
    private final String[] pedestals = new String[PEDESTAL_SLOTS];

    public record State(Set<String> seen, Map<String,Integer> firsts, List<StoredRelic> relics,
                        String[] board, String[] stands) {}
    public State snapshot() {
        return new State(new LinkedHashSet<>(almanacSeen), new LinkedHashMap<>(firstRound),
            List.copyOf(vault.values()), corkboard.clone(), pedestals.clone());
    }
    public void restore(State state) {
        almanacSeen.clear(); museumDiscovered.clear(); firstRound.clear(); vault.clear();
        Arrays.fill(corkboard,null); Arrays.fill(pedestals,null);
        if (state == null) return;
        almanacSeen.addAll(state.seen());
        firstRound.putAll(state.firsts());
        museumDiscovered.addAll(firstRound.keySet());
        for (StoredRelic v : state.relics()) vault.put(v.relicUid,v);
        for (int i=0; i<state.board().length; i++) mountCorkboard(i,state.board()[i]);
        for (int i=0; i<state.stands().length; i++) mountPedestal(i,state.stands()[i]);
    }

    public MuseumVault(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    /** Records an item extracted from a raid into either Museum (if collectible) or Almanac. */
    public boolean recordDiscovery(String itemKey, int round) {
        ItemDef d = catalog.require(itemKey);
        if (d.isCollectible()) {
            boolean fresh = museumDiscovered.add(itemKey);
            if (fresh) firstRound.putIfAbsent(itemKey, round);
            return fresh;
        }
        return almanacSeen.add(itemKey);
    }

    /** Stores a physical collectible into the unlimited CollectionVault. */
    public StoredRelic deposit(String itemKey, Provenance prov, int round) {
        ItemDef d = catalog.require(itemKey);
        if (!d.isCollectible()) {
            throw new IllegalArgumentException("Only collectibles may enter CollectionVault: " + itemKey);
        }
        recordDiscovery(itemKey, round);
        String uid = UUID.randomUUID().toString();
        StoredRelic relic = new StoredRelic(uid, itemKey, prov);
        vault.put(uid, relic);
        return relic;
    }

    public StoredRelic getRelic(String relicUid) {
        return vault.get(relicUid);
    }

    public Collection<StoredRelic> allRelics() {
        return Collections.unmodifiableCollection(vault.values());
    }

    public int countCopies(String itemKey) {
        int n = 0;
        for (StoredRelic r : vault.values()) if (r.itemKey.equals(itemKey)) n++;
        return n;
    }

    public boolean isMounted(String relicUid) {
        for (String id : corkboard) if (relicUid.equals(id)) return true;
        for (String id : pedestals) if (relicUid.equals(id)) return true;
        return false;
    }

    public boolean hasSpareCopy(String itemKey) {
        return countCopies(itemKey) >= 2 && vault.values().stream()
                .anyMatch(v -> v.itemKey.equals(itemKey) && !isMounted(v.relicUid));
    }

    /**
     * Withdraws one unmounted copy of itemKey for gifting or selling.
     * By default (allowLastCopy=false), refuses to surrender the player's last remaining copy.
     */
    public StoredRelic withdrawForGift(String itemKey, boolean allowLastCopy) {
        int total = countCopies(itemKey);
        if (total == 0) return null;
        if (!allowLastCopy && total <= 1) return null;
        StoredRelic candidate = null;
        for (StoredRelic r : vault.values()) {
            if (!r.itemKey.equals(itemKey)) continue;
            if (!isMounted(r.relicUid)) { candidate = r; break; }
        }
        if (candidate == null && allowLastCopy) {
            for (StoredRelic r : vault.values()) {
                if (r.itemKey.equals(itemKey)) { candidate = r; break; }
            }
            if (candidate != null) unmountEverywhere(candidate.relicUid);
        }
        if (candidate != null) vault.remove(candidate.relicUid);
        return candidate;
    }

    public boolean mountCorkboard(int slot, String relicUid) {
        if (slot < 0 || slot >= CORKBOARD_SLOTS) return false;
        if (relicUid == null) { corkboard[slot] = null; return true; }
        StoredRelic r = vault.get(relicUid);
        if (r == null) return false;
        ItemDef d = catalog.require(r.itemKey);
        if (!"2d_corkboard".equals(d.displayMode())) return false;
        unmountEverywhere(relicUid);
        corkboard[slot] = relicUid;
        return true;
    }

    public boolean mountPedestal(int slot, String relicUid) {
        if (slot < 0 || slot >= PEDESTAL_SLOTS) return false;
        if (relicUid == null) { pedestals[slot] = null; return true; }
        StoredRelic r = vault.get(relicUid);
        if (r == null || !"3d_pedestal".equals(catalog.require(r.itemKey).displayMode())) return false;
        unmountEverywhere(relicUid);
        pedestals[slot] = relicUid;
        return true;
    }

    private void unmountEverywhere(String relicUid) {
        for (int i = 0; i < corkboard.length; i++) if (relicUid.equals(corkboard[i])) corkboard[i] = null;
        for (int i = 0; i < pedestals.length; i++) if (relicUid.equals(pedestals[i])) pedestals[i] = null;
    }

    public String corkboardAt(int slot) { return corkboard[slot]; }
    public String pedestalAt(int slot) { return pedestals[slot]; }

    public boolean setPlaqueNote(String relicUid, String note) {
        StoredRelic r = vault.get(relicUid);
        if (r == null) return false;
        Provenance base = r.provenance == null ? Provenance.create("候车厅", 0, 1, 0, 0) : r.provenance;
        r.provenance = base.withPlaque(note);
        return true;
    }

    public int museumCount() { return museumDiscovered.size(); }
    public int almanacCount() { return almanacSeen.size(); }
    public boolean isDiscovered(String itemKey) { return museumDiscovered.contains(itemKey); }
    public Integer firstDiscoveredRound(String itemKey) { return firstRound.get(itemKey); }

    public SeriesProgress seriesProgress(String seriesId) {
        List<ItemDef> all = catalog.inSeries(seriesId);
        int found = 0;
        for (ItemDef d : all) if (museumDiscovered.contains(d.key())) found++;
        String name = catalog.series.containsKey(seriesId) ? catalog.series.get(seriesId).name() : seriesId;
        return new SeriesProgress(seriesId, name, found, all.size());
    }

    public List<SetDef> completedSets() {
        List<SetDef> done = new ArrayList<>();
        for (SetDef set : catalog.sets) {
            List<ItemDef> members = catalog.inSet(set.id());
            if (!members.isEmpty() && members.stream().allMatch(m -> museumDiscovered.contains(m.key()))) {
                done.add(set);
            }
        }
        return done;
    }
}
