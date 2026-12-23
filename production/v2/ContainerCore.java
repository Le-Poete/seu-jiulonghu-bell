package seu.v2;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import seu.TokenCurve;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import seu.v2.ItemCatalog.ItemDef;
import seu.v2.ItemCatalog.Provenance;

/**
 * Unified container runtime:
 * - T0..T3 weighted loot generation matching sim31.py
 * - Single SearchSession state machine (INSTANT / STREAM / LOCKED_THEN_REVEAL)
 * - Per-slot progressive inspection (逐格转圈鉴宝) with interrupt breakpoint preservation
 * - 10 locked Keycard Rooms unlock & durability consumption
 * - Generalized 3x3 sealed crate carry-out & extract unsealing
 */
public final class ContainerCore {
    public record FamilyDef(
        String id,
        String name,
        String tierClass,
        String openMode,
        int lockTicks,
        int alertTick,
        int alertRadius,
        boolean allowPack3x3,
        int[] rolls,
        int guaranteedMinTier,
        String guaranteedItem,
        double keycardBonusChance,
        double keycardRoomRedBoost,
        Map<String, Double> tierWeights,
        Map<String, Double> domainWeights
    ) {}

    public record KeycardRoomDef(
        int roomIndex,
        String roomId,
        String roomName,
        int[] center,
        String keycardKey,
        String cardTier,
        int maxUses,
        String peekWindowHint,
        List<String> guaranteedContainers,
        double redBoostMultiplier
    ) {}

    public static final class SlotItem {
        public final String itemKey;
        public final int usesLeft;
        public final Provenance provenance;
        public boolean revealed;
        public boolean taken;

        public SlotItem(String itemKey, int usesLeft, Provenance provenance, boolean revealed) {
            this.itemKey = itemKey;
            this.usesLeft = usesLeft;
            this.provenance = provenance;
            this.revealed = revealed;
        }
    }

    public static final class ContainerInstance {
        public final String siteId;
        public final String familyId;
        public final String roomId;
        public final String roomName;
        public final boolean lockedRoom;
        public final List<SlotItem> slots;
        public boolean lockOpened;
        public boolean alerted;
        public boolean packed;
        public final String crateSerial;

        public ContainerInstance(
            String siteId, String familyId, String roomId, String roomName,
            boolean lockedRoom, List<SlotItem> slots, boolean lockOpened
        ) {
            this.crateSerial = UUID.randomUUID().toString();
            this.siteId = siteId;
            this.familyId = familyId;
            this.roomId = roomId;
            this.roomName = roomName;
            this.lockedRoom = lockedRoom;
            this.slots = slots;
            this.lockOpened = lockOpened;
        }

        public int nextUnrevealedIndex() {
            for (int i = 0; i < slots.size(); i++) {
                if (!slots.get(i).taken && !slots.get(i).revealed) return i;
            }
            return -1;
        }
    }

    public record RevealEvent(
        String siteId,
        int slotIndex,
        String itemKey,
        int tier,
        boolean isGold,
        boolean isRegularRed,
        boolean isPrestigeRed
    ) {}

    public static final class SearchSession {
        public final String siteId;
        public int lockTicksRemaining;
        public int lockTicksElapsed;
        public int currentRevealSlot = -1;
        public int revealElapsedMs;
        public int revealTargetMs;

        public SearchSession(String siteId, int lockTicks) {
            this.siteId = siteId;
            this.lockTicksRemaining = lockTicks;
        }

        public boolean isLocking() { return lockTicksRemaining > 0; }
    }

    private record RawContainers(int schema, Map<String, Integer> revealTimingsMs, List<FamilyDef> families) {}
    private record RawKeycardRooms(int schema, List<KeycardRoomDef> rooms) {}

    private final ItemCatalog catalog;
    private final Map<Integer, Integer> revealTimingsMs = new HashMap<>();
    private final Map<String, FamilyDef> families = new LinkedHashMap<>();
    private final Map<String, KeycardRoomDef> keycardRooms = new LinkedHashMap<>();
    private final Set<String> unlockedRooms = new HashSet<>();
    private final Map<String, ContainerInstance> activeContainers = new LinkedHashMap<>();
    private final Map<String, ContainerInstance> packedCrates = new LinkedHashMap<>();
    private SearchSession activeSession;

    // Indexed item pools
    private final Map<String, List<ItemDef>> byPoolDomTier = new HashMap<>();
    private final Map<String, List<ItemDef>> byPoolTier = new HashMap<>();
    private final Map<Integer, List<ItemDef>> byTier = new HashMap<>();
    private final Map<Integer, List<ItemDef>> keycardsByTier = new HashMap<>();

    public ContainerCore(ItemCatalog catalog, Path containersJson, Path keycardRoomsJson) throws IOException {
        this(catalog, new StringReader(Files.readString(containersJson)), new StringReader(Files.readString(keycardRoomsJson)));
    }

    public ContainerCore(ItemCatalog catalog, Reader familiesReader, Reader roomsReader) {
        this.catalog = catalog;
        {
            Reader r = familiesReader;
            RawContainers raw = ItemCatalog.GSON.fromJson(r, RawContainers.class);
            for (var e : raw.revealTimingsMs.entrySet()) {
                revealTimingsMs.put(Integer.parseInt(e.getKey()), e.getValue());
            }
            for (FamilyDef f : raw.families) families.put(f.id(), f);
        }
        {
            Reader r = roomsReader;
            RawKeycardRooms raw = ItemCatalog.GSON.fromJson(r, RawKeycardRooms.class);
            for (KeycardRoomDef kr : raw.rooms) keycardRooms.put(kr.roomId(), kr);
        }
        indexPools();
    }

    private void indexPools() {
        for (ItemDef it : catalog.items) {
            if (it.hasFlag("milestone_only") || it.pools() == null || it.pools().isEmpty()) continue;
            byTier.computeIfAbsent(it.tier(), k -> new ArrayList<>()).add(it);
            if (it.isKeycard() && it.maxUses() > 0) {
                keycardsByTier.computeIfAbsent(it.tier(), k -> new ArrayList<>()).add(it);
            }
            if (it.pools() != null) {
                for (String pool : it.pools()) {
                    byPoolDomTier.computeIfAbsent(pool + "|" + it.domain() + "|" + it.tier(), k -> new ArrayList<>()).add(it);
                    byPoolTier.computeIfAbsent(pool + "|" + it.tier(), k -> new ArrayList<>()).add(it);
                }
            }
        }
    }

    public FamilyDef family(String id) { return families.get(id); }
    public KeycardRoomDef keycardRoom(String roomId) { return keycardRooms.get(roomId); }
    public boolean isRoomUnlocked(String roomId) { return !keycardRooms.containsKey(roomId) || unlockedRooms.contains(roomId); }
    public ContainerInstance container(String siteId) { return activeContainers.get(siteId); }
    public SearchSession session() { return activeSession; }
    public int revealTimeMs(int tier) { return revealTimingsMs.getOrDefault(tier, 350); }

    // Only materialised sites are saved. An interrupted inspection resumes at the first unknown slot.
    public record RaidState(Set<String> opened, List<ContainerInstance> sites) {}
    public RaidState snapshot() {
        return new RaidState(new LinkedHashSet<>(unlockedRooms), List.copyOf(activeContainers.values()));
    }
    public void restore(RaidState state) {
        resetRaid();
        if (state == null) return;
        unlockedRooms.addAll(state.opened());
        for (ContainerInstance v : state.sites()) {
            activeContainers.put(v.siteId, v);
            if (v.packed) packedCrates.put(v.crateSerial, v);
        }
    }

    public void resetRaid() {
        unlockedRooms.clear();
        activeContainers.clear();
        packedCrates.clear();
        activeSession = null;
    }

    /** Attempts to swipe a matching keycard from bag or safe to unlock one of the 10 keycard rooms. */
    public boolean unlockRoom(String roomId, GridInventory bag, GridInventory safe) {
        KeycardRoomDef def = keycardRooms.get(roomId);
        if (def == null) return true;
        if (unlockedRooms.contains(roomId)) return true;
        for (GridInventory inv : new GridInventory[]{bag, safe}) {
            if (inv == null) continue;
            for (GridInventory.Piece p : inv.pieces()) {
                if (def.keycardKey().equals(p.itemKey()) && p.usesLeft() > 0) {
                    inv.consumeUse(p.uid());
                    unlockedRooms.add(roomId);
                    return true;
                }
            }
        }
        return false;
    }

    /** Generates and registers a live container instance for the current raid. */
    public ContainerInstance spawn(
        String siteId, String familyId, String roomId, String roomName,
        boolean lockedRoom, int round, int mode, Random rng
    ) {
        ContainerInstance prior = activeContainers.get(siteId);
        if (prior != null) return prior;
        FamilyDef fam = families.get(familyId);
        if (fam == null) throw new IllegalArgumentException("Unknown family: " + familyId);
        double boost = 1.0;
        if (lockedRoom && keycardRooms.containsKey(roomId)) {
            boost = keycardRooms.get(roomId).redBoostMultiplier();
        }
        List<ItemDef> rolled = rollItems(fam, boost, rng);
        boolean instant = "INSTANT".equals(fam.openMode());
        List<SlotItem> slots = new ArrayList<>(rolled.size());
        for (ItemDef d : rolled) {
            Provenance prov;
            if (d.hasFlag("apiToken")) {
                int tokens = TokenCurve.roll(rng.nextDouble());
                d = catalog.require(switch (TokenCurve.tier(tokens)) {
                    case 280 -> "api_trial";
                    case 281 -> "api_standard";
                    case 282 -> "api_research";
                    default -> "api_cluster";
                });
                prov = Provenance.create(roomName, round, mode, 0, tokens);
            } else {
                prov = catalog.ensureProvenance(d.key(), null, roomName, round, mode, 0);
            }
            slots.add(new SlotItem(d.key(), d.maxUses(), prov, instant));
        }
        ContainerInstance inst = new ContainerInstance(
            siteId, familyId, roomId, roomName, lockedRoom, slots, !"LOCKED_THEN_REVEAL".equals(fam.openMode())
        );
        activeContainers.put(siteId, inst);
        return inst;
    }

    public List<ItemDef> rollItems(FamilyDef fam, double lockedBoost, Random rng) {
        int lo = fam.rolls()[0], hi = fam.rolls()[1];
        int count = lo + (hi > lo ? rng.nextInt(hi - lo + 1) : 0);
        List<ItemDef> out = new ArrayList<>(count);
        Set<String> seen = new HashSet<>();

        if (fam.guaranteedItem() != null && !fam.guaranteedItem().isEmpty()) {
            ItemDef g = catalog.require(fam.guaranteedItem());
            out.add(g);
            seen.add(g.key());
        }

        Map<String, Double> tw = new LinkedHashMap<>(fam.tierWeights());
        if (lockedBoost > 1.0) {
            tw.computeIfPresent("5", (k, v) -> v * lockedBoost);
            tw.computeIfPresent("6", (k, v) -> v * Math.min(1.35, lockedBoost));
        }

        if (fam.keycardBonusChance() > 0 && rng.nextDouble() < fam.keycardBonusChance() && out.size() < count) {
            int q = rng.nextInt(100);
            int kt = q < 62 ? 3 : q < 90 ? 4 : 5;
            List<ItemDef> klist = keycardsByTier.getOrDefault(kt, List.of());
            if (!klist.isEmpty()) {
                ItemDef kc = klist.get(rng.nextInt(klist.size()));
                out.add(kc);
                seen.add(kc.key());
            }
        }

        while (out.size() < count) {
            int tier = Integer.parseInt(weightedPick(tw, rng));
            if (out.isEmpty() && tier < fam.guaranteedMinTier()) tier = fam.guaranteedMinTier();
            String dom = weightedPick(fam.domainWeights(), rng);
            List<ItemDef> cands = findCandidates(fam.id(), dom, tier);
            ItemDef pick = cands.get(rng.nextInt(cands.size()));
            if (seen.contains(pick.key()) && cands.size() > 1) {
                for (int tries = 0; tries < 4; tries++) {
                    ItemDef alt = cands.get(rng.nextInt(cands.size()));
                    if (!seen.contains(alt.key())) { pick = alt; break; }
                }
            }
            out.add(pick);
            seen.add(pick.key());
        }
        return out;
    }

    private List<ItemDef> findCandidates(String pool, String domain, int tier) {
        List<ItemDef> list = byPoolDomTier.get(pool + "|" + domain + "|" + tier);
        if (list != null && !list.isEmpty()) return list;
        list = byPoolTier.get(pool + "|" + tier);
        if (list != null && !list.isEmpty()) return list;
        list = byTier.get(tier);
        if (list != null && !list.isEmpty()) return list;
        for (int t = tier - 1; t >= 0; t--) {
            list = byPoolTier.get(pool + "|" + t);
            if (list != null && !list.isEmpty()) return list;
            list = byTier.get(t);
            if (list != null && !list.isEmpty()) return list;
        }
        throw new IllegalStateException("Empty loot pool for " + pool + " tier " + tier);
    }

    private static String weightedPick(Map<String, Double> weights, Random rng) {
        double total = 0;
        for (double v : weights.values()) total += Math.max(0, v);
        double roll = rng.nextDouble() * total;
        String last = null;
        for (var e : weights.entrySet()) {
            last = e.getKey();
            roll -= Math.max(0, e.getValue());
            if (roll <= 0) return last;
        }
        return last;
    }

    /**
     * Begins or resumes searching a container. Respects room keycard locks and breakpoint preservation.
     */
    public SearchSession beginSearch(String siteId) {
        ContainerInstance inst = activeContainers.get(siteId);
        if (inst == null || inst.packed) return null;
        if (inst.lockedRoom && !isRoomUnlocked(inst.roomId)) return null;
        FamilyDef fam = families.get(inst.familyId);
        int lockTicks = inst.lockOpened ? 0 : ("LOCKED_THEN_REVEAL".equals(fam.openMode()) ? fam.lockTicks() : 0);
        activeSession = new SearchSession(siteId, lockTicks);
        if (lockTicks == 0) {
            prepareNextReveal(inst, activeSession);
        }
        return activeSession;
    }

    /** Cancels active search cleanly; any already-revealed slots STAY revealed. */
    public void interruptSearch() {
        activeSession = null;
    }

    /** Advances lock timer by 1 tick (50ms). Returns true on the exact tick that triggers alert! */
    public boolean tickLock() {
        if (activeSession == null) return false;
        ContainerInstance inst = activeContainers.get(activeSession.siteId);
        FamilyDef fam = families.get(inst.familyId);
        boolean locking = activeSession.isLocking();
        if (!locking && (!"STREAM".equals(fam.openMode()) || inst.nextUnrevealedIndex() < 0)) return false;
        activeSession.lockTicksElapsed++;
        if (locking) activeSession.lockTicksRemaining--;
        boolean alertNow = false;
        if (!inst.alerted && fam.alertTick() > 0 && activeSession.lockTicksElapsed == fam.alertTick()) {
            inst.alerted = true;
            alertNow = true;
        }
        if (locking && activeSession.lockTicksRemaining <= 0) {
            inst.lockOpened = true;
            prepareNextReveal(inst, activeSession);
        }
        return alertNow;
    }

    /** Advances progressive slot-by-slot inspection by deltaMs. Emits RevealEvent when a slot finishes spinning. */
    public RevealEvent tickReveal(int deltaMs) {
        if (activeSession == null || activeSession.isLocking()) return null;
        ContainerInstance inst = activeContainers.get(activeSession.siteId);
        if (inst == null) return null;
        if (activeSession.currentRevealSlot < 0) {
            prepareNextReveal(inst, activeSession);
            if (activeSession.currentRevealSlot < 0) return null;
        }
        activeSession.revealElapsedMs += deltaMs;
        if (activeSession.revealElapsedMs < activeSession.revealTargetMs) return null;

        int idx = activeSession.currentRevealSlot;
        SlotItem slot = inst.slots.get(idx);
        slot.revealed = true;
        ItemDef def = catalog.require(slot.itemKey);
        RevealEvent ev = new RevealEvent(
            inst.siteId, idx, slot.itemKey, def.tier(),
            def.isGold(), def.isRegularRed(), def.isPrestigeRed()
        );
        prepareNextReveal(inst, activeSession);
        return ev;
    }

    private void prepareNextReveal(ContainerInstance inst, SearchSession sess) {
        int next = inst.nextUnrevealedIndex();
        sess.currentRevealSlot = next;
        sess.revealElapsedMs = 0;
        if (next >= 0) {
            ItemDef def = catalog.require(inst.slots.get(next).itemKey);
            sess.revealTargetMs = revealTimeMs(def.tier());
        } else {
            sess.revealTargetMs = 0;
        }
    }

    /** Takes a revealed item directly into bag or safe (shift-click fast safe). */
    public GridInventory.Piece takeSlot(String siteId, int slotIndex, GridInventory target, boolean isSafe) {
        ContainerInstance inst = activeContainers.get(siteId);
        if (inst == null || slotIndex < 0 || slotIndex >= inst.slots.size()) return null;
        if (inst.packed || !inst.lockOpened || (inst.lockedRoom && !isRoomUnlocked(inst.roomId))) return null;
        SlotItem slot = inst.slots.get(slotIndex);
        if (slot.taken || !slot.revealed) return null;
        ItemDef def = catalog.require(slot.itemKey);
        if (isSafe && !def.canSafeProtect()) return null;
        GridInventory.Piece placed = target.autoPlace(slot.itemKey, slot.usesLeft, slot.provenance);
        if (placed != null) slot.taken = true;
        return placed;
    }

    /** Packs an unopened 3x3 sealed transport crate into the backpack. */
    public GridInventory.Piece packCrate(String siteId, GridInventory bag, int round, int mode) {
        ContainerInstance inst = activeContainers.get(siteId);
        if (inst == null || inst.packed || inst.lockOpened) return null;
        if (inst.lockedRoom && !isRoomUnlocked(inst.roomId)) return null;
        FamilyDef fam = families.get(inst.familyId);
        if (!fam.allowPack3x3()) return null;
        Provenance crateMark = new Provenance(inst.crateSerial, inst.roomName, round, mode, 0, 0, "");
        GridInventory.Piece piece = bag.autoPlace("part_sealed_crate", 0, crateMark);
        if (piece == null) return null;
        if (activeSession != null && siteId.equals(activeSession.siteId)) interruptSearch();
        inst.packed = true;
        packedCrates.put(inst.crateSerial, inst);
        return piece;
    }

    /** Automatically unseals all packed 3x3 crates carried in bag upon successful extraction. */
    public List<SlotItem> unsealAllOnExtract(GridInventory bag) {
        List<SlotItem> delivered = new ArrayList<>();
        for (GridInventory.Piece p : new ArrayList<>(bag.pieces())) {
            if (!"part_sealed_crate".equals(p.itemKey()) || p.provenance() == null) continue;
            ContainerInstance crate = packedCrates.remove(p.provenance().serial());
            if (crate == null) continue;
            bag.remove(p.uid());
            for (SlotItem slot : crate.slots) {
                if (!slot.taken) {
                    slot.revealed = true;
                    slot.taken = true;
                    delivered.add(slot);
                }
            }
        }
        return delivered;
    }
}
