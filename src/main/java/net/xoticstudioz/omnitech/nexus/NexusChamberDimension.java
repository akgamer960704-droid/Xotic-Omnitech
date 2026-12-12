package net.xoticstudioz.omnitech.nexus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.xoticstudioz.omnitech.XoticOmnitechMod;

/**
 * Hidden, unreachable pocket void dimension (xotic_omnitech:nexus_chamber)
 * that physically hosts and ticks self-contained Virtual Machine UI blocks
 * placed inside Nexus Connect Settings slots.
 */
public final class NexusChamberDimension {
    public static final ResourceKey<Level> NEXUS_CHAMBER = ResourceKey.create(
            Registries.DIMENSION,
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "nexus_chamber"));

    private NexusChamberDimension() {}

    public static ServerLevel getChamberLevel(MinecraftServer server) {
        if (server == null) return null;
        return server.getLevel(NEXUS_CHAMBER);
    }

    /** Computes an isolated 32-block-spaced cell coordinate for a virtual machine slot. */
    public static BlockPos getCellPos(int slotIndex) {
        int safeIndex = Math.max(0, slotIndex);
        int x = (safeIndex % 64) * 32;
        int z = (safeIndex / 64) * 32;
        return new BlockPos(x, 64, z);
    }

    /** Keeps the virtual machine's chunk force-loaded so Furnaces/Brewing Stands tick reliably. */
    public static void setCellChunkForced(ServerLevel chamber, BlockPos pos, boolean forced) {
        if (chamber == null) return;
        ChunkPos cp = new ChunkPos(pos);
        chamber.setChunkForced(cp.x, cp.z, forced);
    }
}
