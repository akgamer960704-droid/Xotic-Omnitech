package net.xoticstudioz.omnitech.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent XZ Coins ledger, single-card serial validation, player-to-player
 * loans & strict default slot-locking, bounty stats, transaction history, and XTrade auctions.
 */
public class XoticEconomyData extends SavedData {
    public static final String DATA_NAME = "xotic_omnitech_economy";

    private final Map<UUID, Long> balances = new HashMap<>();
    private final Map<UUID, String> activeCardSerials = new HashMap<>();
    private final Set<UUID> defaultLockedPlayers = new HashSet<>();
    private final List<LoanContract> loans = new ArrayList<>();
    private final Map<UUID, List<TransactionEntry>> transactions = new HashMap<>();
    private final Map<UUID, Map<String, BountyStat>> bountyStats = new HashMap<>();
    private final List<XTradeListing> xTradeListings = new ArrayList<>();

    public static XoticEconomyData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                XoticEconomyData::load, XoticEconomyData::new, DATA_NAME);
    }

    public long getBalance(UUID playerId) {
        return balances.getOrDefault(playerId, 0L);
    }

    public void addCoins(UUID playerId, long amount, String reason) {
        if (amount <= 0) return;
        long next = Math.max(0L, getBalance(playerId) + amount);
        balances.put(playerId, next);
        recordTransaction(playerId, amount, reason);
        setDirty();
    }

    public boolean deductCoins(UUID playerId, long amount, String reason) {
        if (amount < 0) return false;
        long cur = getBalance(playerId);
        if (cur < amount) return false;
        balances.put(playerId, cur - amount);
        recordTransaction(playerId, -amount, reason);
        setDirty();
        return true;
    }

    public String issueNewCardSerial(UUID playerId) {
        String serial = UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        activeCardSerials.put(playerId, serial);
        setDirty();
        return serial;
    }

    public String getActiveCardSerial(UUID playerId) {
        return activeCardSerials.getOrDefault(playerId, "");
    }

    public boolean isValidCardSerial(UUID playerId, String serial) {
        if (playerId == null || serial == null || serial.isEmpty()) return false;
        return serial.equals(activeCardSerials.get(playerId));
    }

    public boolean isDefaultSlotLocked(UUID playerId) {
        return defaultLockedPlayers.contains(playerId);
    }

    public void setDefaultSlotLocked(UUID playerId, boolean locked) {
        if (locked) {
            defaultLockedPlayers.add(playerId);
        } else {
            defaultLockedPlayers.remove(playerId);
        }
        setDirty();
    }

    public List<LoanContract> getLoans() {
        return loans;
    }

    public List<LoanContract> getLoansForPlayer(UUID playerId) {
        List<LoanContract> out = new ArrayList<>();
        for (LoanContract l : loans) {
            if (l.lenderUuid.equals(playerId) || l.borrowerUuid.equals(playerId)) {
                out.add(l);
            }
        }
        return out;
    }

    public LoanContract findLoan(String loanId) {
        for (LoanContract l : loans) {
            if (l.loanId.equals(loanId)) return l;
        }
        return null;
    }

    public void addLoan(LoanContract loan) {
        loans.add(loan);
        setDirty();
    }

    public void removeLoan(String loanId) {
        loans.removeIf(l -> l.loanId.equals(loanId));
        setDirty();
    }

    public void recordTransaction(UUID playerId, long delta, String description) {
        List<TransactionEntry> list = transactions.computeIfAbsent(playerId, k -> new ArrayList<>());
        list.add(0, new TransactionEntry(System.currentTimeMillis(), delta, description));
        if (list.size() > 50) {
            list.subList(50, list.size()).clear();
        }
        setDirty();
    }

    public List<TransactionEntry> getTransactions(UUID playerId) {
        return transactions.getOrDefault(playerId, List.of());
    }

    public void recordBounty(UUID playerId, String entityId, long payout) {
        Map<String, BountyStat> map = bountyStats.computeIfAbsent(playerId, k -> new HashMap<>());
        BountyStat stat = map.computeIfAbsent(entityId, k -> new BountyStat(entityId, 0, 0L));
        stat.kills++;
        stat.totalCoins += payout;
        setDirty();
    }

    public Map<String, BountyStat> getBountyStats(UUID playerId) {
        return bountyStats.getOrDefault(playerId, Map.of());
    }

    public List<XTradeListing> getXTradeListings() {
        return xTradeListings;
    }

    public void addXTradeListing(XTradeListing listing) {
        xTradeListings.add(listing);
        setDirty();
    }

    public XTradeListing removeXTradeListing(String listingId) {
        for (int i = 0; i < xTradeListings.size(); i++) {
            if (xTradeListings.get(i).listingId.equals(listingId)) {
                setDirty();
                return xTradeListings.remove(i);
            }
        }
        return null;
    }

    public CompoundTag buildPlayerSyncTag(UUID playerId) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Balance", getBalance(playerId));
        tag.putString("CardSerial", getActiveCardSerial(playerId));
        tag.putBoolean("SlotLocked", isDefaultSlotLocked(playerId));

        ListTag loanList = new ListTag();
        for (LoanContract l : getLoansForPlayer(playerId)) {
            loanList.add(l.toNbt());
        }
        tag.put("Loans", loanList);

        ListTag txList = new ListTag();
        for (TransactionEntry t : getTransactions(playerId)) {
            txList.add(t.toNbt());
        }
        tag.put("Transactions", txList);

        ListTag bList = new ListTag();
        for (BountyStat b : getBountyStats(playerId).values()) {
            bList.add(b.toNbt());
        }
        tag.put("Bounties", bList);
        return tag;
    }

    public static XoticEconomyData load(CompoundTag tag) {
        XoticEconomyData data = new XoticEconomyData();

        ListTag balList = tag.getList("Balances", Tag.TAG_COMPOUND);
        for (int i = 0; i < balList.size(); i++) {
            CompoundTag e = balList.getCompound(i);
            if (e.hasUUID("Id")) data.balances.put(e.getUUID("Id"), e.getLong("Coins"));
        }

        ListTag serialList = tag.getList("CardSerials", Tag.TAG_COMPOUND);
        for (int i = 0; i < serialList.size(); i++) {
            CompoundTag e = serialList.getCompound(i);
            if (e.hasUUID("Id")) data.activeCardSerials.put(e.getUUID("Id"), e.getString("Serial"));
        }

        ListTag lockList = tag.getList("LockedPlayers", Tag.TAG_COMPOUND);
        for (int i = 0; i < lockList.size(); i++) {
            CompoundTag e = lockList.getCompound(i);
            if (e.hasUUID("Id")) data.defaultLockedPlayers.add(e.getUUID("Id"));
        }

        ListTag loanList = tag.getList("Loans", Tag.TAG_COMPOUND);
        for (int i = 0; i < loanList.size(); i++) {
            data.loans.add(LoanContract.fromNbt(loanList.getCompound(i)));
        }

        ListTag txPlayers = tag.getList("Transactions", Tag.TAG_COMPOUND);
        for (int i = 0; i < txPlayers.size(); i++) {
            CompoundTag pTag = txPlayers.getCompound(i);
            if (!pTag.hasUUID("Id")) continue;
            UUID pid = pTag.getUUID("Id");
            ListTag entries = pTag.getList("List", Tag.TAG_COMPOUND);
            List<TransactionEntry> list = new ArrayList<>();
            for (int j = 0; j < entries.size(); j++) {
                list.add(TransactionEntry.fromNbt(entries.getCompound(j)));
            }
            data.transactions.put(pid, list);
        }

        ListTag bPlayers = tag.getList("Bounties", Tag.TAG_COMPOUND);
        for (int i = 0; i < bPlayers.size(); i++) {
            CompoundTag pTag = bPlayers.getCompound(i);
            if (!pTag.hasUUID("Id")) continue;
            UUID pid = pTag.getUUID("Id");
            Map<String, BountyStat> map = new HashMap<>();
            ListTag entries = pTag.getList("List", Tag.TAG_COMPOUND);
            for (int j = 0; j < entries.size(); j++) {
                BountyStat bs = BountyStat.fromNbt(entries.getCompound(j));
                map.put(bs.entityId, bs);
            }
            data.bountyStats.put(pid, map);
        }

        ListTag xList = tag.getList("XTrade", Tag.TAG_COMPOUND);
        for (int i = 0; i < xList.size(); i++) {
            data.xTradeListings.add(XTradeListing.fromNbt(xList.getCompound(i)));
        }

        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag balList = new ListTag();
        balances.forEach((id, coins) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Id", id);
            e.putLong("Coins", coins);
            balList.add(e);
        });
        tag.put("Balances", balList);

        ListTag serialList = new ListTag();
        activeCardSerials.forEach((id, serial) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Id", id);
            e.putString("Serial", serial);
            serialList.add(e);
        });
        tag.put("CardSerials", serialList);

        ListTag lockList = new ListTag();
        for (UUID id : defaultLockedPlayers) {
            CompoundTag e = new CompoundTag();
            e.putUUID("Id", id);
            lockList.add(e);
        }
        tag.put("LockedPlayers", lockList);

        ListTag loanList = new ListTag();
        for (LoanContract l : loans) loanList.add(l.toNbt());
        tag.put("Loans", loanList);

        ListTag txPlayers = new ListTag();
        transactions.forEach((id, list) -> {
            CompoundTag pTag = new CompoundTag();
            pTag.putUUID("Id", id);
            ListTag entries = new ListTag();
            for (TransactionEntry t : list) entries.add(t.toNbt());
            pTag.put("List", entries);
            txPlayers.add(pTag);
        });
        tag.put("Transactions", txPlayers);

        ListTag bPlayers = new ListTag();
        bountyStats.forEach((id, map) -> {
            CompoundTag pTag = new CompoundTag();
            pTag.putUUID("Id", id);
            ListTag entries = new ListTag();
            for (BountyStat bs : map.values()) entries.add(bs.toNbt());
            pTag.put("List", entries);
            bPlayers.add(pTag);
        });
        tag.put("Bounties", bPlayers);

        ListTag xList = new ListTag();
        for (XTradeListing x : xTradeListings) xList.add(x.toNbt());
        tag.put("XTrade", xList);

        return tag;
    }

    public enum LoanStatus {
        PENDING_APPROVAL,
        ACTIVE,
        DEFAULTED,
        PAID
    }

    public static class LoanContract {
        public String loanId = UUID.randomUUID().toString();
        public UUID lenderUuid = new UUID(0L, 0L);
        public String lenderName = "";
        public UUID borrowerUuid = new UUID(0L, 0L);
        public String borrowerName = "";
        public long principal;
        public int interestPct;
        public int penaltyPct;
        public long totalDue;
        public long dueGameDay;
        public int durationDays;
        public boolean strictEnforcement = true;
        public LoanStatus status = LoanStatus.PENDING_APPROVAL;

        public long getDefaultTotalWithPenalty() {
            return totalDue + Math.round(totalDue * (penaltyPct / 100.0));
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("LoanId", loanId);
            t.putUUID("Lender", lenderUuid);
            t.putString("LenderName", lenderName);
            t.putUUID("Borrower", borrowerUuid);
            t.putString("BorrowerName", borrowerName);
            t.putLong("Principal", principal);
            t.putInt("Interest", interestPct);
            t.putInt("Penalty", penaltyPct);
            t.putLong("TotalDue", totalDue);
            t.putLong("DueDay", dueGameDay);
            t.putInt("DurationDays", durationDays);
            t.putBoolean("Strict", strictEnforcement);
            t.putString("Status", status.name());
            return t;
        }

        public static LoanContract fromNbt(CompoundTag t) {
            LoanContract l = new LoanContract();
            l.loanId = t.getString("LoanId");
            if (t.hasUUID("Lender")) l.lenderUuid = t.getUUID("Lender");
            l.lenderName = t.getString("LenderName");
            if (t.hasUUID("Borrower")) l.borrowerUuid = t.getUUID("Borrower");
            l.borrowerName = t.getString("BorrowerName");
            l.principal = t.getLong("Principal");
            l.interestPct = t.getInt("Interest");
            l.penaltyPct = t.getInt("Penalty");
            l.totalDue = t.getLong("TotalDue");
            l.dueGameDay = t.getLong("DueDay");
            l.durationDays = t.getInt("DurationDays");
            l.strictEnforcement = t.getBoolean("Strict");
            try {
                l.status = LoanStatus.valueOf(t.getString("Status"));
            } catch (Exception e) {
                l.status = LoanStatus.ACTIVE;
            }
            return l;
        }
    }

    public static class TransactionEntry {
        public long timestamp;
        public long delta;
        public String description;

        public TransactionEntry(long timestamp, long delta, String description) {
            this.timestamp = timestamp;
            this.delta = delta;
            this.description = description;
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putLong("Ts", timestamp);
            t.putLong("Delta", delta);
            t.putString("Desc", description);
            return t;
        }

        public static TransactionEntry fromNbt(CompoundTag t) {
            return new TransactionEntry(t.getLong("Ts"), t.getLong("Delta"), t.getString("Desc"));
        }
    }

    public static class BountyStat {
        public String entityId;
        public int kills;
        public long totalCoins;

        public BountyStat(String entityId, int kills, long totalCoins) {
            this.entityId = entityId;
            this.kills = kills;
            this.totalCoins = totalCoins;
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("Entity", entityId);
            t.putInt("Kills", kills);
            t.putLong("Coins", totalCoins);
            return t;
        }

        public static BountyStat fromNbt(CompoundTag t) {
            return new BountyStat(t.getString("Entity"), t.getInt("Kills"), t.getLong("Coins"));
        }
    }

    public static class XTradeListing {
        public String listingId = UUID.randomUUID().toString();
        public UUID sellerUuid = new UUID(0L, 0L);
        public String sellerName = "";
        public ItemStack stack = ItemStack.EMPTY;
        public long price;

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", listingId);
            t.putUUID("Seller", sellerUuid);
            t.putString("SellerName", sellerName);
            t.put("Item", stack.save(new CompoundTag()));
            t.putLong("Price", price);
            return t;
        }

        public static XTradeListing fromNbt(CompoundTag t) {
            XTradeListing x = new XTradeListing();
            x.listingId = t.getString("Id");
            if (t.hasUUID("Seller")) x.sellerUuid = t.getUUID("Seller");
            x.sellerName = t.getString("SellerName");
            x.stack = ItemStack.of(t.getCompound("Item"));
            x.price = t.getLong("Price");
            return x;
        }
    }
}
