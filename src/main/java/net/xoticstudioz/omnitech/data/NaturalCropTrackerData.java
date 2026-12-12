package net.xoticstudioz.omnitech.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Tracks crop coordinates that received any artificial growth boost (bonemeal,
 * watering cans, growth spells, modded tick accelerators, or non-randomTick growth).
 * Only crops NOT in this set pay +1 XZ Coin on mature harvest.
 */
public class NaturalCropTrackerData extends SavedData {
    public static final String DATA_NAME = "xotic_omnitech_natural_crops";

    /** Set to true strictly while vanilla CropBlock.randomTick executes. */
    public static final ThreadLocal<Boolean> IS_NATURAL_RANDOM_TICK = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final Map<String, Set<Long>> boostedPositions = new HashMap<>();

    public static NaturalCropTrackerData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                NaturalCropTrackerData::load, NaturalCropTrackerData::new, DATA_NAME);
    }

    public void markBoosted(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        Set<Long> set = boostedPositions.computeIfAbsent(dim, k -> new HashSet<>());
        if (set.add(pos.asLong())) {
            setDirty();
        }
    }

    public boolean isArtificiallyBoosted(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        Set<Long> set = boostedPositions.get(dim);
        return set != null && set.contains(pos.asLong());
    }

    public void clearPosition(ServerLevel level, BlockPos pos) {
        String dim = level.dimension().location().toString();
        Set<Long> set = boostedPositions.get(dim);
        if (set != null && set.remove(pos.asLong())) {
            setDirty();
        }
    }

    public static NaturalCropTrackerData load(CompoundTag tag) {
        NaturalCropTrackerData data = new NaturalCropTrackerData();
        CompoundTag dims = tag.getCompound("Dims");
        for (String key : dims.getAllKeys()) {
            long[] arr = dims.getLongArray(key);
            Set<Long> set = new HashSet<>();
            for (long v : arr) set.add(v);
            data.boostedPositions.put(key, set);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag dims = new CompoundTag();
        boostedPositions.forEach((dim, set) -> {
            long[] arr = new long[set.size()];
            int i = 0;
            for (Long v : set) arr[i++] = v;
            dims.put(dim, new LongArrayTag(arr));
        });
        tag.put("Dims", dims);
        return tag;
    }
}
