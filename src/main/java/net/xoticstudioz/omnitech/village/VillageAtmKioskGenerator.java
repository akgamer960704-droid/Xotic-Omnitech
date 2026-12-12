package net.xoticstudioz.omnitech.village;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.xoticstudioz.omnitech.block.XoticAtmBlock;
import net.xoticstudioz.omnitech.blockentity.XoticAtmBlockEntity;
import net.xoticstudioz.omnitech.data.VillageAtmLockdownData;
import net.xoticstudioz.omnitech.registry.ModBlocks;

import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Generates one minimal Village ATM Kiosk (smallest house footprint: 5x5 exterior,
 * 3x3 empty interior, 4 solid biome-matched walls, 1 door, 0 windows, 1 ATM block)
 * per Overworld village (Plains, Desert, Savanna, Snowy, Taiga).
 */
public class VillageAtmKioskGenerator {
    private static final Queue<QueuedVillage> PENDING = new ConcurrentLinkedQueue<>();
    private static final Set<Long> PROCESSED_ORIGINS = new HashSet<>();

    private record QueuedVillage(ServerLevel level, BlockPos centerPos) {}

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!sl.dimension().equals(Level.OVERWORLD)) return;
        if (!(event.getChunk() instanceof LevelChunk chunk)) return;

        Map<Structure, StructureStart> starts = chunk.getAllStarts();
        if (starts.isEmpty()) return;

        var structureRegistry = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Map.Entry<Structure, StructureStart> entry : starts.entrySet()) {
            StructureStart start = entry.getValue();
            if (start == null || !start.isValid()) continue;

            var keyOpt = structureRegistry.getResourceKey(entry.getKey());
            if (keyOpt.isEmpty()) continue;
            var holderOpt = structureRegistry.getHolder(keyOpt.get());
            if (holderOpt.isEmpty() || !holderOpt.get().is(StructureTags.VILLAGE)) continue;

            BoundingBox bb = start.getBoundingBox();
            BlockPos origin = new BlockPos(bb.getCenter().getX(), bb.minY(), bb.getCenter().getZ());
            long packed = new BlockPos(origin.getX() >> 4, 0, origin.getZ() >> 4).asLong();
            if (PROCESSED_ORIGINS.add(packed)) {
                PENDING.add(new QueuedVillage(sl, origin));
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        int processed = 0;
        while (!PENDING.isEmpty() && processed < 2) {
            QueuedVillage q = PENDING.poll();
            if (q != null) {
                tryPlaceVillageKiosk(q.level, q.centerPos);
                processed++;
            }
        }
    }

    private static void tryPlaceVillageKiosk(ServerLevel level, BlockPos villageCenter) {
        if (level.getServer() == null) return;
        if (!level.isLoaded(villageCenter)) return;

        // Avoid duplicate kiosks if an ATM already exists in this village
        for (int dx = -40; dx <= 40; dx += 4) {
            for (int dz = -40; dz <= 40; dz += 4) {
                BlockPos probe = villageCenter.offset(dx, 0, dz);
                if (!level.isLoaded(probe)) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, probe.getX(), probe.getZ());
                for (int dy = -3; dy <= 4; dy++) {
                    if (level.getBlockState(new BlockPos(probe.getX(), y + dy, probe.getZ())).is(ModBlocks.XOTIC_ATM.get())) {
                        return;
                    }
                }
            }
        }

        // Find a clean flat 5x5 plot near the village perimeter/center
        BlockPos site = findFlatKioskPlot(level, villageCenter);
        if (site == null) return;

        Holder<Biome> biome = level.getBiome(site);
        KioskPalette pal = paletteForBiome(biome);
        buildMinimalAtmKiosk(level, site, pal);
    }

    private static BlockPos findFlatKioskPlot(ServerLevel level, BlockPos center) {
        int[][] offsets = new int[][]{
                {10, 0}, {-10, 0}, {0, 10}, {0, -10},
                {14, 14}, {-14, 14}, {14, -14}, {-14, -14},
                {20, 0}, {-20, 0}, {0, 20}, {0, -20}
        };
        for (int[] off : offsets) {
            int cx = center.getX() + off[0];
            int cz = center.getZ() + off[1];
            BlockPos check = new BlockPos(cx, 64, cz);
            if (!level.isLoaded(check)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
            if (y <= level.getMinBuildHeight() + 5 || y >= level.getMaxBuildHeight() - 10) continue;
            BlockState ground = level.getBlockState(new BlockPos(cx, y - 1, cz));
            if (!ground.getFluidState().isEmpty() || !ground.isSolid()) continue;
            return new BlockPos(cx, y, cz);
        }
        return null;
    }

    /**
     * Builds the minimal ATM Kiosk:
     * - 5x5 exterior footprint (X: -2..+2, Z: -2..+2), height 4 (Y: 0..3)
     * - Solid foundation underneath so it never floats on slopes
     * - 4 solid walls with ZERO windows
     * - 1 wooden door at South face (0, 0..1, +2)
     * - Completely empty 3x3 interior except 1 Xotic ATM block at back wall (0, 0, -1) facing South
     */
    private static void buildMinimalAtmKiosk(ServerLevel level, BlockPos origin, KioskPalette pal) {
        // 1. Foundation & floor (Y = -2..0 -> floor at Y = -1, interior starts at Y = 0)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int fy = -3; fy <= -1; fy++) {
                    BlockPos fp = origin.offset(dx, fy, dz);
                    if (fy == -1 || level.getBlockState(fp).canBeReplaced()) {
                        level.setBlock(fp, pal.floor.defaultBlockState(), 2);
                    }
                }
            }
        }

        // 2. Clear interior & build 4 windowless walls (Y = 0..2) + solid roof (Y = 3)
        for (int dy = 0; dy <= 3; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    boolean isEdge = (Math.abs(dx) == 2 || Math.abs(dz) == 2);
                    boolean isCorner = (Math.abs(dx) == 2 && Math.abs(dz) == 2);

                    if (dy == 3) {
                        level.setBlock(p, pal.roof.defaultBlockState(), 2);
                    } else if (isEdge) {
                        // Single door cutout on South face (dx == 0, dz == 2, dy == 0..1)
                        if (dx == 0 && dz == 2 && (dy == 0 || dy == 1)) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        } else {
                            Block wallBlock = isCorner ? pal.pillar : pal.wall;
                            level.setBlock(p, wallBlock.defaultBlockState(), 2);
                        }
                    } else {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }

        // Clear 2-block-tall entryway directly in front of the door
        level.setBlock(origin.offset(0, 0, 3), Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(origin.offset(0, 1, 3), Blocks.AIR.defaultBlockState(), 2);

        // 3. Place the single door (South entrance)
        BlockPos doorLower = origin.offset(0, 0, 2);
        BlockPos doorUpper = origin.offset(0, 1, 2);
        BlockState lowerDoor = pal.door.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upperDoor = pal.door.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        level.setBlock(doorLower, lowerDoor, 2);
        level.setBlock(doorUpper, upperDoor, 2);

        // 4. Place the single ATM Machine block inside against the back wall facing the door
        BlockPos atmPos = origin.offset(0, 0, -1);
        level.setBlock(atmPos, ModBlocks.XOTIC_ATM.get().defaultBlockState()
                .setValue(XoticAtmBlock.FACING, Direction.SOUTH), 3);

        UUID villageId = VillageAtmLockdownData.get(level.getServer())
                .registerVillageAtm(level.dimension().location().toString(), atmPos);
        BlockEntity be = level.getBlockEntity(atmPos);
        if (be instanceof XoticAtmBlockEntity atmBe) {
            atmBe.setVillageGenerated(villageId);
        }
    }

    private record KioskPalette(Block floor, Block wall, Block pillar, Block roof, Block door) {}

    private static KioskPalette paletteForBiome(Holder<Biome> biome) {
        ResourceLocation id = biome.unwrapKey().map(k -> k.location()).orElse(new ResourceLocation("minecraft:plains"));
        String path = id.getPath();
        if (path.contains("desert") || biome.is(BiomeTags.HAS_VILLAGE_DESERT)) {
            return new KioskPalette(Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.OAK_DOOR);
        }
        if (path.contains("savanna") || biome.is(BiomeTags.HAS_VILLAGE_SAVANNA)) {
            return new KioskPalette(Blocks.COBBLESTONE, Blocks.ACACIA_PLANKS, Blocks.ACACIA_LOG, Blocks.ACACIA_PLANKS, Blocks.ACACIA_DOOR);
        }
        if (path.contains("snow") || path.contains("ice") || path.contains("frozen") || biome.is(BiomeTags.HAS_VILLAGE_SNOWY)) {
            return new KioskPalette(Blocks.COBBLESTONE, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.SNOW_BLOCK, Blocks.SPRUCE_DOOR);
        }
        if (path.contains("taiga") || biome.is(BiomeTags.HAS_VILLAGE_TAIGA)) {
            return new KioskPalette(Blocks.COBBLESTONE, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_DOOR);
        }
        // Default Plains style
        return new KioskPalette(Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.COBBLESTONE, Blocks.OAK_DOOR);
    }
}
