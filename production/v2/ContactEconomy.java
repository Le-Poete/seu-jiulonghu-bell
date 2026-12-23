package seu.v2;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import seu.v2.ItemCatalog.ItemDef;
import seu.v2.ItemCatalog.Provenance;

/**
 * Eight-Contact Gifting, Reputation & Keycard Exchange economy (Zero Player Trading Market).
 * Eliminates anti-fun bottlenecks:
 * - Surplus collectibles gift cleanly to 8 contacts (2.0x favorite series bonus)
 * - Last copy locked in MuseumVault by default to prevent accidental loss
 * - Multi-use Keycards unlock via Reputation + Credit Points with seamless Cash fallback
 */
public final class ContactEconomy {
    public record StoryUnlock(int rank, String id, String title) {}
    public record ExchangeOffer(String itemKey, int rankReq, int valuePoints, int cashFallback) {}

    public record ContactDef(
        int id,
        String faction,
        String resident,
        String greeting,
        List<String> favSeries,
        double favBonusMultiplier,
        double generalMultiplier,
        StoryUnlock storyUnlock,
        List<ExchangeOffer> exchanges
    ) {}

    public record GiftQuote(
        boolean allowed,
        String reason,
        boolean favorite,
        int affinityGain,
        int creditPointsGain
    ) {}

    public record GiftResult(
        boolean success,
        String message,
        int newRep,
        int newRank,
        int newCredits,
        StoryUnlock unlockedStoryNow
    ) {}

    public record ExchangeResult(
        boolean success,
        String message,
        String mintedItemKey,
        int mintedUses,
        int creditsSpent,
        int cashSpent,
        int remainingCash
    ) {}

    private record RawEconomy(
        int schema,
        int[] rankThresholds,
        String[] rankLabels,
        int affinityPerPriceDivisor,
        int minAffinityPerGift,
        int maxAffinityPerGift,
        boolean lockLastMuseumCopyByDefault,
        List<ContactDef> contacts
    ) {}

    private final ItemCatalog catalog;
    private final int[] rankThresholds;
    private final String[] rankLabels;
    private final int divisor;
    private final int minAff;
    private final int maxAff;
    private final List<ContactDef> contacts;

    // Player mutable progression state
    private final int[] rep = new int[8];
    private final int[] credits = new int[8];
    private final Set<String> unlockedStories = new LinkedHashSet<>();

    public ContactEconomy(ItemCatalog catalog, Path contactsJson) throws IOException {
        this(catalog, new java.io.StringReader(Files.readString(contactsJson)));
    }
    public ContactEconomy(ItemCatalog catalog, Reader r) {
        this.catalog = catalog;
        {
            RawEconomy raw = ItemCatalog.GSON.fromJson(r, RawEconomy.class);
            this.rankThresholds = raw.rankThresholds;
            this.rankLabels = raw.rankLabels;
            this.divisor = raw.affinityPerPriceDivisor;
            this.minAff = raw.minAffinityPerGift;
            this.maxAff = raw.maxAffinityPerGift;
            this.contacts = List.copyOf(raw.contacts);
        }
    }

    public record State(int[] rep, int[] credits, Set<String> stories) {}
    public State snapshot() { return new State(rep.clone(), credits.clone(), new LinkedHashSet<>(unlockedStories)); }
    public void restore(State s) {
        Arrays.fill(rep,0);
        Arrays.fill(credits,0);
        unlockedStories.clear();
        if (s == null) return;
        System.arraycopy(s.rep(),0,rep,0,rep.length);
        System.arraycopy(s.credits(),0,credits,0,credits.length);
        unlockedStories.addAll(s.stories());
    }

    public ContactDef contact(int id) { return contacts.get(id); }
    public List<ContactDef> contacts() { return contacts; }
    public int rep(int id) { return rep[id]; }
    public int credits(int id) { return credits[id]; }
    public Set<String> unlockedStories() { return Collections.unmodifiableSet(unlockedStories); }

    public int rank(int id) {
        int r = rep[id];
        int level = 0;
        for (int i = 0; i < rankThresholds.length; i++) {
            if (r >= rankThresholds[i]) level = i;
        }
        return level;
    }

    public String rankLabel(int id) {
        return rankLabels[Math.min(rank(id), rankLabels.length - 1)];
    }

    public boolean isFavorite(int contactId, ItemDef item) {
        ContactDef c = contacts.get(contactId);
        if (item.favContacts() != null && item.favContacts().contains(contactId)) return true;
        return item.series() != null && c.favSeries() != null && c.favSeries().contains(item.series());
    }

    public GiftQuote previewGift(int contactId, String itemKey, MuseumVault vault, boolean allowLastCopy) {
        ItemDef d = catalog.get(itemKey);
        if (d == null || !d.isCollectible() || d.hasFlag("unsellable") || d.price() <= 0) {
            return new GiftQuote(false, "该物品不可作为联系人赠礼。", false, 0, 0);
        }
        if (vault != null) {
            int copies = vault.countCopies(itemKey);
            if (!allowLastCopy && copies > 1 && !vault.hasSpareCopy(itemKey))
                return new GiftQuote(false, "副本都在展出，请先撤下一件。", false, 0, 0);
            if (copies <= 0) return new GiftQuote(false, "典藏库中没有该藏品。", false, 0, 0);
            if (!allowLastCopy && copies <= 1) {
                return new GiftQuote(false, "已自动锁留最后 1 件孤品，防止手滑误送。", false, 0, 0);
            }
        }
        ContactDef c = contacts.get(contactId);
        boolean fav = isFavorite(contactId, d);
        double mult = fav ? c.favBonusMultiplier() : c.generalMultiplier();
        int pts = (int) Math.round(d.price() * mult);
        int rawAff = (int) Math.round(d.price() * mult / (double) divisor);
        int aff = Math.max(minAff, Math.min(maxAff, rawAff));
        return new GiftQuote(true, fav ? "对方偏爱此谱系（双倍好感！）" : "可作为常规赠礼", fav, aff, pts);
    }

    public GiftResult commitGiftFromVault(int contactId, String itemKey, MuseumVault vault, boolean allowLastCopy) {
        GiftQuote quote = previewGift(contactId, itemKey, vault, allowLastCopy);
        if (!quote.allowed()) {
            return new GiftResult(false, quote.reason(), rep[contactId], rank(contactId), credits[contactId], null);
        }
        if (vault.withdrawForGift(itemKey, allowLastCopy) == null) {
            return new GiftResult(false, "未能取出可赠副本。", rep[contactId], rank(contactId), credits[contactId], null);
        }
        rep[contactId] = Math.min(150, rep[contactId] + quote.affinityGain());
        credits[contactId] += quote.creditPointsGain();
        int newRank = rank(contactId);
        ContactDef c = contacts.get(contactId);
        StoryUnlock unlockedNow = null;
        if (c.storyUnlock() != null && newRank >= c.storyUnlock().rank() && unlockedStories.add(c.storyUnlock().id())) {
            unlockedNow = c.storyUnlock();
        }
        return new GiftResult(
            true,
            quote.favorite() ? "偏爱赠礼生效！好感 +" + quote.affinityGain() : "已送出，好感 +" + quote.affinityGain(),
            rep[contactId], newRank, credits[contactId], unlockedNow
        );
    }

    /**
     * Exchanges a contact offer (e.g. Purple/Gold/Red multi-use Keycard).
     * Uses accrued contact creditPoints first, and seamlessly pays any remaining gap with playerCash.
     */
    public ExchangeResult quote(int contactId, String itemKey, int playerCash) {
        ContactDef c = contacts.get(contactId);
        ExchangeOffer offer = null;
        for (ExchangeOffer ex : c.exchanges()) {
            if (ex.itemKey().equals(itemKey)) { offer = ex; break; }
        }
        if (offer == null) {
            return new ExchangeResult(false, "该联系人不提供此项兑换。", null, 0, 0, 0, playerCash);
        }
        if (rank(contactId) < offer.rankReq()) {
            return new ExchangeResult(false, "需好感达到「" + rankLabels[offer.rankReq()] + "」解锁。", null, 0, 0, 0, playerCash);
        }
        int spendCredits = Math.min(credits[contactId], offer.valuePoints());
        int shortfall = offer.valuePoints() - spendCredits;
        int cashNeeded = shortfall == 0 ? 0 : (int) Math.ceil(shortfall * (offer.cashFallback() / (double) offer.valuePoints()));
        if (playerCash < cashNeeded) {
            return new ExchangeResult(false, "好感点数与校园币不足，还差 " + (cashNeeded - playerCash) + " 币。", null, 0, 0, 0, playerCash);
        }
        int remCash = playerCash - cashNeeded;
        ItemDef minted = catalog.require(offer.itemKey());
        return new ExchangeResult(
            true,
            "已兑换「" + minted.name() + "」",
            minted.key(),
            minted.maxUses(),
            spendCredits,
            cashNeeded,
            remCash
        );
    }

    /** Charge the wallet only after the item actually fits. A quote carries no item. */
    public ExchangeResult exchangeIntoGrid(int contactId, String itemKey, int playerCash, GridInventory grid, int round) {
        ExchangeResult deal = quote(contactId, itemKey, playerCash);
        if (!deal.success()) return deal;
        Provenance prov = catalog.ensureProvenance(itemKey, null, "联系人兑换", round, 1, 0);
        if (grid.autoPlace(itemKey, deal.mintedUses(), prov) == null)
            return new ExchangeResult(false, "请先腾出足够的连续空间。", null, 0, 0, 0, playerCash);
        credits[contactId] -= deal.creditsSpent();
        return deal;
    }
}
