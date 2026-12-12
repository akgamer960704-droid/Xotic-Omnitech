package net.xoticstudioz.omnitech.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks Village ATM Kiosk origins and permanently bans thieves from trading
 * with villagers belonging ONLY to the robbed village (other villages stay unaffected).
 */
public class VillageAtmLockdownData extends SavedData {
    public static final String DATA_NAME = "xotic_omnitech_village_lockdowns";
    public static final double VILLAGE_RADIUS_SQR = 96.0 * 96.0;

    private final Map<UUID, VillageLockdownRecord> records = new HashMap<>();

    public static VillageAtmLockdownData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                VillageAtmLockdownData::load, VillageAtmLockdownData::new, DATA_NAME);
    }

    public UUID registerVillageAtm(String dimension, BlockPos pos) {
        UUID id = UUID.randomUUID();
        records.put(id, new VillageLockdownRecord(id, dimension, pos));
        setDirty();
        return id;
    }

    public void flagRobbery(UUID villageId, String dimension, BlockPos atmPos, UUID thiefUuid) {
        VillageLockdownRecord rec = records.computeIfAbsent(
                villageId, k -> new VillageLockdownRecord(villageId, dimension, atmPos));
        if (rec.bannedThieves.add(thiefUuid)) {
            setDirty();
        }
    }

    public boolean isBannedInVillage(UUID villageId, UUID playerUuid) {
        VillageLockdownRecord rec = records.get(villageId);
        return rec != null && rec.bannedThieves.contains(playerUuid);
    }

    public boolean isBannedNearPosition(String dimension, BlockPos pos, UUID playerUuid) {
        for (VillageLockdownRecord rec : records.values()) {
            if (!rec.dimension.equals(dimension)) continue;
            if (!rec.bannedThieves.contains(playerUuid)) continue;
            if (rec.originPos.distSqr(pos) <= VILLAGE_RADIUS_SQR) {
                return true;
            }
        }
        return false;
    }

    public static VillageAtmLockdownData load(CompoundTag tag) {
        VillageAtmLockdownData data = new VillageAtmLockdownData();
        ListTag list = tag.getList("Villages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            VillageLockdownRecord rec = VillageLockdownRecord.fromNbt(list.getCompound(i));
            data.records.put(rec.villageId, rec);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (VillageLockdownRecord rec : records.values()) {
            list.add(rec.toNbt());
        }
        tag.put("Villages", list);
        return tag;
    }

    public static class VillageLockdownRecord {
        public final UUID villageId;
        public final String dimension;
        public final BlockPos originPos;
        public final Set<UUID> bannedThieves = new HashSet<>();

        public VillageLockdownRecord(UUID villageId, String dimension, BlockPos originPos) {
            this.villageId = villageId;
            this.dimension = dimension;
            this.originPos = originPos;
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", villageId);
            t.putString("Dim", dimension);
            t.putLong("Origin", originPos.asLong());
            ListTag thieves = new ListTag();
            for (UUID u : bannedThieves) {
                CompoundTag ut = new CompoundTag();
                ut.putUUID("U", u);
                thieves.add(ut);
            }
            t.put("Thieves", thieves);
            return t;
        }

        public static VillageLockdownRecord fromNbt(CompoundTag t) {
            UUID id = t.hasUUID("Id") ? t.getUUID("Id") : UUID.randomUUID();
            VillageLockdownRecord r = new VillageLockdownRecord(id, t.getString("Dim"), BlockPos.of(t.getLong("Origin")));
            ListTag thieves = t.getList("Thieves", Tag.TAG_COMPOUND);
            for (int i = 0; i < thieves.size(); i++) {
                CompoundTag ut = thieves.getCompound(i);
                if (ut.hasUUID("U")) r.bannedThieves.add(ut.getUUID("U"));
            }
            return r;
        }
    }
}
