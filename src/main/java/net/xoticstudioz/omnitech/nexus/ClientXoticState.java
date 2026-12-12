package net.xoticstudioz.omnitech.nexus;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.xoticstudioz.omnitech.data.XoticAccountsData;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side synchronized cache populated by SimpleChannel S2C packets.
 * Safe to reference from both common and client-only UI/Mixin classes.
 */
public final class ClientXoticState {
    private static long balance = 0L;
    private static String activeCardSerial = "";
    private static boolean defaultSlotLocked = false;
    private static final List<XoticEconomyData.LoanContract> loans = new ArrayList<>();
    private static final List<XoticEconomyData.TransactionEntry> transactions = new ArrayList<>();
    private static final List<XoticEconomyData.BountyStat> bounties = new ArrayList<>();

    private static XoticAccountsData.XoticAccount activeAccount = null;
    private static XoticServerCatalogData cachedCatalog = new XoticServerCatalogData();
    private static final List<XoticEconomyData.XTradeListing> xTradeListings = new ArrayList<>();

    private static final Map<BlockPos, ComputerPreviewSnapshot> computerPreviews = new ConcurrentHashMap<>();
    private static final Map<Integer, ApexVisualState> apexVisualStates = new ConcurrentHashMap<>();
    private static String lastToastTitle = "";
    private static String lastToastBody = "";
    private static long lastToastTimeMs = 0L;

    private ClientXoticState() {}

    public static void applyEconomySync(CompoundTag tag) {
        balance = tag.getLong("Balance");
        activeCardSerial = tag.getString("CardSerial");
        defaultSlotLocked = tag.getBoolean("SlotLocked");

        loans.clear();
        ListTag lList = tag.getList("Loans", Tag.TAG_COMPOUND);
        for (int i = 0; i < lList.size(); i++) loans.add(XoticEconomyData.LoanContract.fromNbt(lList.getCompound(i)));

        transactions.clear();
        ListTag txList = tag.getList("Transactions", Tag.TAG_COMPOUND);
        for (int i = 0; i < txList.size(); i++) transactions.add(XoticEconomyData.TransactionEntry.fromNbt(txList.getCompound(i)));

        bounties.clear();
        ListTag bList = tag.getList("Bounties", Tag.TAG_COMPOUND);
        for (int i = 0; i < bList.size(); i++) bounties.add(XoticEconomyData.BountyStat.fromNbt(bList.getCompound(i)));
    }

    public static void applyAccountSync(CompoundTag accountTag) {
        if (accountTag == null || accountTag.isEmpty() || !accountTag.contains("Username")) {
            activeAccount = null;
        } else {
            activeAccount = XoticAccountsData.XoticAccount.fromNbt(accountTag);
        }
    }

    public static void applyCatalogSync(CompoundTag catalogTag, List<XoticEconomyData.XTradeListing> listings) {
        cachedCatalog = XoticServerCatalogData.load(catalogTag);
        xTradeListings.clear();
        if (listings != null) xTradeListings.addAll(listings);
    }

    public static void updateComputerPreview(BlockPos pos, ComputerPreviewSnapshot snapshot) {
        if (snapshot == null || !snapshot.powered) {
            computerPreviews.remove(pos);
        } else {
            computerPreviews.put(pos, snapshot);
        }
    }

    public static void pushToast(String title, String body) {
        lastToastTitle = title == null ? "" : title;
        lastToastBody = body == null ? "" : body;
        lastToastTimeMs = System.currentTimeMillis();
    }

    public static long getBalance() { return balance; }
    public static String getActiveCardSerial() { return activeCardSerial; }
    public static boolean isDefaultSlotLocked() { return defaultSlotLocked; }
    public static List<XoticEconomyData.LoanContract> getLoans() { return loans; }
    public static List<XoticEconomyData.TransactionEntry> getTransactions() { return transactions; }
    public static List<XoticEconomyData.BountyStat> getBounties() { return bounties; }
    public static XoticAccountsData.XoticAccount getActiveAccount() { return activeAccount; }
    public static XoticServerCatalogData getCachedCatalog() { return cachedCatalog; }
    public static List<XoticEconomyData.XTradeListing> getXTradeListings() { return xTradeListings; }
    public static ComputerPreviewSnapshot getComputerPreview(BlockPos pos) { return computerPreviews.get(pos); }
    public static String getLastToastTitle() { return lastToastTitle; }
    public static String getLastToastBody() { return lastToastBody; }
    public static long getLastToastTimeMs() { return lastToastTimeMs; }

    public static void updateApexVisualState(int entityId, int state, int ticksRemaining, int dnaExtracted) {
        if (state <= 0) {
            apexVisualStates.remove(entityId);
        } else {
            apexVisualStates.put(entityId, new ApexVisualState(state, ticksRemaining, dnaExtracted, System.currentTimeMillis()));
        }
    }

    public static ApexVisualState getApexVisualState(int entityId) {
        ApexVisualState st = apexVisualStates.get(entityId);
        if (st != null && System.currentTimeMillis() - st.updatedMs() > 3000L) {
            apexVisualStates.remove(entityId);
            return null;
        }
        return st;
    }

    public record ApexVisualState(int state, int ticksRemaining, int dnaExtracted, long updatedMs) {}

    public record ComputerPreviewSnapshot(boolean powered, String loggedInUser, String activeAppId,
                                          String windowTitle, String previewSnippet, int wallpaperColor) {}
}
