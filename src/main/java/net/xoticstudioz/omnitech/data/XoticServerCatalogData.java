package net.xoticstudioz.omnitech.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One global world-level catalog shared across all ATM Blocks, Computers, Smartphones,
 * and Creative-only Server Container Shop blocks.
 */
public class XoticServerCatalogData extends SavedData {
    public static final String DATA_NAME = "xotic_omnitech_server_catalog";

    private final List<CatalogItemEntry> buyEntries = new ArrayList<>();
    private final List<CatalogItemEntry> sellEntries = new ArrayList<>();
    private final List<CreatureCatalogEntry> creatureEntries = new ArrayList<>();
    private boolean defaultsSeeded = false;

    public static XoticServerCatalogData get(MinecraftServer server) {
        XoticServerCatalogData data = server.overworld().getDataStorage().computeIfAbsent(
                XoticServerCatalogData::load, XoticServerCatalogData::new, DATA_NAME);
        if (!data.defaultsSeeded) {
            data.seedDefaults();
        }
        return data;
    }

    private void seedDefaults() {
        defaultsSeeded = true;
        // Starter Mod & Server Market items for Beta v0.1 testing
        buyEntries.add(new CatalogItemEntry("xotic_omnitech:xotic_computer", 1, 2500L, "xotic_omnitech", "HELICOPTER_ITEM"));
        buyEntries.add(new CatalogItemEntry("xotic_omnitech:xotic_smartphone", 1, 1200L, "xotic_omnitech", "DRONE_PACKAGE"));
        buyEntries.add(new CatalogItemEntry("xotic_omnitech:xotic_remote", 1, 650L, "xotic_omnitech", "DRONE_PACKAGE"));
        buyEntries.add(new CatalogItemEntry("minecraft:iron_ingot", 16, 120L, "server_market", "DRONE_PACKAGE"));
        buyEntries.add(new CatalogItemEntry("minecraft:diamond", 1, 250L, "server_market", "DRONE_PACKAGE"));
        buyEntries.add(new CatalogItemEntry("minecraft:ender_pearl", 4, 180L, "server_market", "DRONE_PACKAGE"));

        // Starter ATM Sell entries
        sellEntries.add(new CatalogItemEntry("minecraft:wheat", 16, 20L, "sell", "DRONE_PACKAGE"));
        sellEntries.add(new CatalogItemEntry("minecraft:iron_ingot", 8, 45L, "sell", "DRONE_PACKAGE"));
        sellEntries.add(new CatalogItemEntry("minecraft:gold_ingot", 8, 70L, "sell", "DRONE_PACKAGE"));
        sellEntries.add(new CatalogItemEntry("minecraft:diamond", 1, 160L, "sell", "DRONE_PACKAGE"));
        sellEntries.add(new CatalogItemEntry("minecraft:emerald", 4, 90L, "sell", "DRONE_PACKAGE"));

        // Starter Computer-Exclusive Creature Marketplace listings
        creatureEntries.add(new CreatureCatalogEntry("minecraft:zombie", "Apex Zombie", 450L));
        creatureEntries.add(new CreatureCatalogEntry("minecraft:skeleton", "Apex Skeleton", 500L));
        creatureEntries.add(new CreatureCatalogEntry("minecraft:creeper", "Apex Creeper", 650L));
        creatureEntries.add(new CreatureCatalogEntry("minecraft:enderman", "Apex Enderman", 950L));
        creatureEntries.add(new CreatureCatalogEntry("minecraft:blaze", "Apex Blaze", 1100L));
        creatureEntries.add(new CreatureCatalogEntry("minecraft:ravager", "Apex Ravager", 2200L));
        setDirty();
    }

    public List<CatalogItemEntry> getBuyEntries() { return buyEntries; }
    public List<CatalogItemEntry> getSellEntries() { return sellEntries; }
    public List<CreatureCatalogEntry> getCreatureEntries() { return creatureEntries; }

    public void addBuyEntry(CatalogItemEntry entry) { buyEntries.add(entry); setDirty(); }
    public void addSellEntry(CatalogItemEntry entry) { sellEntries.add(entry); setDirty(); }
    public void addCreatureEntry(CreatureCatalogEntry entry) { creatureEntries.add(entry); setDirty(); }

    public boolean removeBuyEntry(String id) {
        boolean removed = buyEntries.removeIf(e -> e.id.equals(id));
        if (removed) setDirty();
        return removed;
    }

    public boolean removeSellEntry(String id) {
        boolean removed = sellEntries.removeIf(e -> e.id.equals(id));
        if (removed) setDirty();
        return removed;
    }

    public boolean removeCreatureEntry(String id) {
        boolean removed = creatureEntries.removeIf(e -> e.id.equals(id));
        if (removed) setDirty();
        return removed;
    }

    public CompoundTag toSyncTag() {
        return save(new CompoundTag());
    }

    public static XoticServerCatalogData load(CompoundTag tag) {
        XoticServerCatalogData data = new XoticServerCatalogData();
        data.defaultsSeeded = tag.getBoolean("Seeded");

        ListTag buys = tag.getList("Buy", Tag.TAG_COMPOUND);
        for (int i = 0; i < buys.size(); i++) data.buyEntries.add(CatalogItemEntry.fromNbt(buys.getCompound(i)));

        ListTag sells = tag.getList("Sell", Tag.TAG_COMPOUND);
        for (int i = 0; i < sells.size(); i++) data.sellEntries.add(CatalogItemEntry.fromNbt(sells.getCompound(i)));

        ListTag mobs = tag.getList("Creatures", Tag.TAG_COMPOUND);
        for (int i = 0; i < mobs.size(); i++) data.creatureEntries.add(CreatureCatalogEntry.fromNbt(mobs.getCompound(i)));

        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Seeded", defaultsSeeded);

        ListTag buys = new ListTag();
        for (CatalogItemEntry e : buyEntries) buys.add(e.toNbt());
        tag.put("Buy", buys);

        ListTag sells = new ListTag();
        for (CatalogItemEntry e : sellEntries) sells.add(e.toNbt());
        tag.put("Sell", sells);

        ListTag mobs = new ListTag();
        for (CreatureCatalogEntry e : creatureEntries) mobs.add(e.toNbt());
        tag.put("Creatures", mobs);
        return tag;
    }

    public static class CatalogItemEntry {
        public String id;
        public String itemId;
        public int quantity;
        public long price;
        public String category;     // "xotic_omnitech", "server_market", or "sell"
        public String deliveryTier; // "DRONE_PACKAGE" or "HELICOPTER_ITEM"
        public CompoundTag itemNbt = new CompoundTag();

        public CatalogItemEntry(String itemId, int quantity, long price, String category, String deliveryTier) {
            this.id = UUID.randomUUID().toString();
            this.itemId = itemId;
            this.quantity = Math.max(1, quantity);
            this.price = Math.max(1L, price);
            this.category = category;
            this.deliveryTier = deliveryTier;
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", id);
            t.putString("Item", itemId);
            t.putInt("Qty", quantity);
            t.putLong("Price", price);
            t.putString("Category", category);
            t.putString("Tier", deliveryTier);
            if (!itemNbt.isEmpty()) t.put("ItemNbt", itemNbt.copy());
            return t;
        }

        public static CatalogItemEntry fromNbt(CompoundTag t) {
            CatalogItemEntry e = new CatalogItemEntry(
                    t.getString("Item"), t.getInt("Qty"), t.getLong("Price"),
                    t.getString("Category"), t.getString("Tier"));
            if (t.contains("Id")) e.id = t.getString("Id");
            if (t.contains("ItemNbt", Tag.TAG_COMPOUND)) e.itemNbt = t.getCompound("ItemNbt").copy();
            return e;
        }
    }

    public static class CreatureCatalogEntry {
        public String id;
        public String entityTypeId;
        public String displayName;
        public long price;

        public CreatureCatalogEntry(String entityTypeId, String displayName, long price) {
            this.id = UUID.randomUUID().toString();
            this.entityTypeId = entityTypeId;
            this.displayName = displayName;
            this.price = Math.max(1L, price);
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", id);
            t.putString("Entity", entityTypeId);
            t.putString("Name", displayName);
            t.putLong("Price", price);
            return t;
        }

        public static CreatureCatalogEntry fromNbt(CompoundTag t) {
            CreatureCatalogEntry e = new CreatureCatalogEntry(
                    t.getString("Entity"), t.getString("Name"), t.getLong("Price"));
            if (t.contains("Id")) e.id = t.getString("Id");
            return e;
        }
    }
}
