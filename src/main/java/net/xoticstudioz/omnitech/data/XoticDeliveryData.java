package net.xoticstudioz.omnitech.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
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
 * Stores active Drone & Helicopter deliveries (chunk-unload safe 5-minute timers)
 * and world coordinates of blocks placed by Large Item Containers that require a
 * Diamond Pickaxe or higher to harvest.
 */
public class XoticDeliveryData extends SavedData {
    public static final String DATA_NAME = "xotic_omnitech_deliveries";
    public static final int DEFAULT_FLIGHT_TICKS = 6000; // 5 real-time minutes

    private final List<PendingDelivery> pendingDeliveries = new ArrayList<>();
    private final Map<String, Set<Long>> diamondLockedBlocks = new HashMap<>();

    public static XoticDeliveryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                XoticDeliveryData::load, XoticDeliveryData::new, DATA_NAME);
    }

    public List<PendingDelivery> getPendingDeliveries() {
        return pendingDeliveries;
    }

    public void addDelivery(PendingDelivery delivery) {
        pendingDeliveries.add(delivery);
        setDirty();
    }

    public void removeDelivery(String orderId) {
        if (pendingDeliveries.removeIf(d -> d.orderId.equals(orderId))) {
            setDirty();
        }
    }

    public void markDiamondHarvestBlock(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        if (diamondLockedBlocks.computeIfAbsent(dim, k -> new HashSet<>()).add(pos.asLong())) {
            setDirty();
        }
    }

    public boolean isDiamondHarvestBlock(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        Set<Long> set = diamondLockedBlocks.get(dim);
        return set != null && set.contains(pos.asLong());
    }

    public void clearDiamondHarvestBlock(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        Set<Long> set = diamondLockedBlocks.get(dim);
        if (set != null && set.remove(pos.asLong())) {
            setDirty();
        }
    }

    public static XoticDeliveryData load(CompoundTag tag) {
        XoticDeliveryData data = new XoticDeliveryData();
        ListTag list = tag.getList("Deliveries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            data.pendingDeliveries.add(PendingDelivery.fromNbt(list.getCompound(i)));
        }

        CompoundTag dims = tag.getCompound("DiamondBlocks");
        for (String key : dims.getAllKeys()) {
            long[] arr = dims.getLongArray(key);
            Set<Long> set = new HashSet<>();
            for (long v : arr) set.add(v);
            data.diamondLockedBlocks.put(key, set);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (PendingDelivery d : pendingDeliveries) list.add(d.toNbt());
        tag.put("Deliveries", list);

        CompoundTag dims = new CompoundTag();
        diamondLockedBlocks.forEach((dim, set) -> {
            long[] arr = new long[set.size()];
            int i = 0;
            for (Long v : set) arr[i++] = v;
            dims.put(dim, new LongArrayTag(arr));
        });
        tag.put("DiamondBlocks", dims);
        return tag;
    }

    public enum DeliveryType {
        DRONE_PACKAGE,
        HELICOPTER_ITEM,
        HELICOPTER_CREATURE
    }

    public static class PendingDelivery {
        public String orderId = UUID.randomUUID().toString();
        public DeliveryType type = DeliveryType.DRONE_PACKAGE;
        public UUID buyerUuid = new UUID(0L, 0L);
        public String accountUsername = "";
        public String passcodeHash = "";
        public BlockPos targetPos = BlockPos.ZERO;
        public int ticksRemaining = DEFAULT_FLIGHT_TICKS;
        public boolean vehicleSpawned = false;
        public final List<ItemStack> items = new ArrayList<>();
        public String creatureEntityId = "";
        public int creatureCount = 1;

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("OrderId", orderId);
            t.putString("Type", type.name());
            t.putUUID("Buyer", buyerUuid);
            t.putString("Account", accountUsername);
            t.putString("PassHash", passcodeHash);
            t.putLong("Target", targetPos.asLong());
            t.putInt("Ticks", ticksRemaining);
            t.putBoolean("Spawned", vehicleSpawned);
            ListTag itemList = new ListTag();
            for (ItemStack s : items) itemList.add(s.save(new CompoundTag()));
            t.put("Items", itemList);
            t.putString("CreatureId", creatureEntityId);
            t.putInt("CreatureCount", creatureCount);
            return t;
        }

        public static PendingDelivery fromNbt(CompoundTag t) {
            PendingDelivery d = new PendingDelivery();
            d.orderId = t.getString("OrderId");
            try {
                d.type = DeliveryType.valueOf(t.getString("Type"));
            } catch (Exception e) {
                d.type = DeliveryType.DRONE_PACKAGE;
            }
            if (t.hasUUID("Buyer")) d.buyerUuid = t.getUUID("Buyer");
            d.accountUsername = t.getString("Account");
            d.passcodeHash = t.getString("PassHash");
            d.targetPos = BlockPos.of(t.getLong("Target"));
            d.ticksRemaining = t.getInt("Ticks");
            d.vehicleSpawned = t.getBoolean("Spawned");
            ListTag itemList = t.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < itemList.size(); i++) d.items.add(ItemStack.of(itemList.getCompound(i)));
            d.creatureEntityId = t.getString("CreatureId");
            d.creatureCount = Math.max(1, t.getInt("CreatureCount"));
            return d;
        }
    }
}
