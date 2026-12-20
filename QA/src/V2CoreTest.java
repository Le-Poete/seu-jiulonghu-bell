package seu.v2;

import java.nio.file.Path;
import java.util.*;
import seu.v2.ContainerCore.*;
import seu.v2.ContactEconomy.*;
import seu.v2.ItemCatalog.*;
import seu.v2.MuseumVault.*;

/**
 * Standalone Java 25 + Gson regression suite for the v2/3.1 container, museum,
 * and 8-contact economy kernel.
 *
 * Compile & run (from repo root, with gson on classpath):
 *   javac -encoding utf8 -cp gson.jar -d build production/v2/*.java QA/src/V2CoreTest.java
 *   java -cp build;gson.jar seu.v2.V2CoreTest
 */
public final class V2CoreTest {
    private static int checks;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError("FAILED: " + label);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        Path res = Path.of("res");
        ItemCatalog catalog = ItemCatalog.load(res.resolve("catalog.json"));
        ContainerCore containers = new ContainerCore(
            catalog, res.resolve("containers.json"), res.resolve("keycard_rooms.json")
        );
        ContactEconomy economy = new ContactEconomy(catalog, res.resolve("contacts_economy.json"));

        // 1. Catalog integrity & legacy migration (0..317)
        check(catalog.collectibles().size() == 126, "126 collectibles");
        for (int oldId = 0; oldId <= 317; oldId++) {
            MigrationOutcome m = catalog.migrateLegacy(oldId, null);
            check(m != null && m.action() != null, "legacy id " + oldId + " covered");
            if (!"COMPENSATE_CASH".equals(m.action())) {
                check(catalog.get(m.targetKey()) != null, "valid target for legacy " + oldId);
            } else {
                check(m.compensateCash() >= 30, "positive cash comp for legacy " + oldId);
            }
        }
        // Check legacy readMark erasure bug is permanently fixed
        Provenance studioMark = Provenance.create("工坊任务点", 7, 1, 420, 0);
        Provenance kept = catalog.ensureProvenance("c001_plum_badge", studioMark, "其他房间", 8, 1, 0);
        check(studioMark.serial().equals(kept.serial()), "low-tier existing provenance NEVER erased");
        check(!catalog.require("food_riceball").isCollectible(), "riceball excluded from museum");
        check(!catalog.require("pass_campus_card").canSafeProtect(), "campus card cannot enter safe");
        check(catalog.require("key_closed_stack_red").canSafeProtect(), "red keycard CAN enter safe");

        // 2. GridInventory Tetris packing, rotation, safe resize, keycard durability
        GridInventory bag = new GridInventory(catalog, 6, 3); // 18-slot copper bag
        var zeroBell = bag.autoPlace("c117_zero_bell", 0, Provenance.create("保险柜", 12, 2, 18, 0));
        check(zeroBell != null, "2x3 zero bell fits 6x3 bag");
        check(bag.move(zeroBell.uid(), 0, 0, 1), "2x3 rotates to 3x2 inside 6x3 bag");
        GridInventory safe = new GridInventory(catalog, 2, 2); // 2x2 safe
        var redCard = safe.autoPlace("key_closed_stack_red", 3, Provenance.create("衣柜", 5, 1, 0, 0));
        check(redCard != null && redCard.usesLeft() == 3, "red card stored in 2x2 safe with 3 uses");
        check(safe.resize(3, 3).isEmpty(), "safe upgrades cleanly 2x2 -> 3x3 with no overflow");

        // 3. Keycard room lock -> swipe -> unlock + durability decrement
        Random rng = new Random(20261221);
        containers.resetRaid();
        ContainerInstance vaultBox = containers.spawn(
            "r00_strongbox_0", "strongbox", "r00", "李文正 · 闭架书库", true, 12, 2, rng
        );
        check(containers.beginSearch("r00_strongbox_0") == null, "cannot search locked room before swipe");
        check(containers.unlockRoom("r00", bag, safe), "red keycard in safe unlocks r00");
        check(safe.findByUid(redCard.uid()).usesLeft() == 2, "keycard durability 3 -> 2");

        // 4. T3 lock countdown -> alert tick -> progressive slot-by-slot reveal -> interrupt & resume
        SearchSession sess = containers.beginSearch("r00_strongbox_0");
        check(sess != null && sess.isLocking(), "T3 strongbox starts in locking phase");
        boolean alerted = false;
        while (sess.isLocking()) {
            if (containers.tickLock()) alerted = true;
        }
        check(alerted && vaultBox.alerted && vaultBox.lockOpened, "alert fired and lock opened");

        RevealEvent firstRev = null;
        for (int ms = 0; ms < 5000 && firstRev == null; ms += 50) {
            firstRev = containers.tickReveal(50);
        }
        check(firstRev != null && firstRev.slotIndex() == 0, "first slot revealed progressively");
        check(vaultBox.slots.get(0).revealed && !vaultBox.slots.get(1).revealed, "second slot still spinning");

        // Interrupt mid-search and resume: slot 0 must stay revealed!
        containers.interruptSearch();
        SearchSession resumed = containers.beginSearch("r00_strongbox_0");
        check(resumed != null && !resumed.isLocking(), "resumed session skips already-opened lock");
        check(resumed.currentRevealSlot == 1, "resumes cleanly from slot 1 without re-rolling slot 0");
        check(containers.takeSlot("r00_strongbox_0", 1, bag, false) == null, "cannot take unrevealed slot 1");
        check(containers.takeSlot("r00_strongbox_0", 0, bag, false) != null, "can take revealed slot 0");

        // 5. Generalized 3x3 sealed crate pack & extract unseal
        GridInventory bigBag = new GridInventory(catalog, 9, 4);
        ContainerInstance instBox = containers.spawn(
            "r52_inst_0", "instrument", "r52", "计算机楼 · 存储实验室", false, 12, 1, rng
        );
        var packed = containers.packCrate("r52_inst_0", bigBag, 12, 1);
        check(packed != null && instBox.packed, "3x3 sealed crate packed into 9x4 bag");
        List<SlotItem> unsealed = containers.unsealAllOnExtract(bigBag);
        check(unsealed.size() >= 3 && bigBag.pieces().isEmpty(), "crate unseals on extraction");

        // 6. MuseumVault: 126 discovery, 32 corkboard vs 16 pedestals, 24-char plaque, set completion, last-copy lock
        MuseumVault museum = new MuseumVault(catalog);
        var r1 = museum.deposit("c001_plum_badge", Provenance.create("梅园", 1, 1, 300, 0), 1);
        museum.deposit("c002_peach_badge", Provenance.create("桃园", 2, 1, 200, 0), 2);
        museum.deposit("c003_orange_badge", Provenance.create("橘园", 3, 1, 180, 0), 3);
        museum.deposit("c004_orchid_badge", Provenance.create("兰园", 4, 1, 150, 0), 4);
        check(museum.completedSets().stream().anyMatch(s -> "four_gardens_badges".equals(s.id())), "four gardens set completed");
        check(museum.mountCorkboard(0, r1.relicUid), "2d badge mounts on corkboard");
        var bellRelic = museum.deposit("c117_zero_bell", Provenance.create("闭架书库", 12, 2, 18, 0), 12);
        check(!museum.mountCorkboard(1, bellRelic.relicUid), "3d pedestal relic rejected on corkboard");
        check(museum.mountPedestal(0, bellRelic.relicUid), "3d zero bell mounts on pedestal 0");
        museum.setPlaqueNote(bellRelic.relicUid, "差点被巡夜人拍死在二楼，死保带出来的镇馆之宝超长截断测试");
        check(bellRelic.provenance.plaqueNote().codePointCount(0, bellRelic.provenance.plaqueNote().length()) == 24, "plaque truncated cleanly to 24 chars");

        // 7. Eight-Contact Economy: last-copy lock, 2.0x favorite gifting, Rank 3 story unlock, cash fallback Red Card exchange
        GiftQuote blocked = economy.previewGift(3, "c001_plum_badge", museum, false);
        check(!blocked.allowed(), "last museum copy protected from accidental gifting");
        // Deposit spares for Shen Wei (contact 5, favorite: century_hist)
        for (int i = 0; i < 8; i++) {
            museum.deposit("c084_rare_book", Provenance.create("图书馆", 10 + i, 1, 120, 0), 10 + i);
        }
        boolean storyUnlocked = false;
        for (int i = 0; i < 6; i++) {
            GiftResult gr = economy.commitGiftFromVault(5, "c084_rare_book", museum, false);
            check(gr.success(), "spare book gifted to Shen Wei #" + i);
            if (gr.unlockedStoryNow() != null) storyUnlocked = true;
        }
        check(museum.countCopies("c084_rare_book") == 2, "spares consumed while museum copies preserved");
        check(economy.rank(5) >= 3 && storyUnlocked, "Shen Wei reached Rank 3 and unlocked story");
        ExchangeResult ex = economy.exchange(5, "key_closed_stack_red", 5000);
        check(ex.success() && "key_closed_stack_red".equals(ex.mintedItemKey()) && ex.mintedUses() == 3, "exchanged Red Keycard cleanly");

        System.out.println("PASS V2CoreTest: " + checks + " checks passed!");
    }
}
