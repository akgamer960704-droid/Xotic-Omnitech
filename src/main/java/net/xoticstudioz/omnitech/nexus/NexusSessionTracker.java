package net.xoticstudioz.omnitech.nexus;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.BonemealEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.xoticstudioz.omnitech.data.NaturalCropTrackerData;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.SyncCatalogPacket;
import net.xoticstudioz.omnitech.network.packet.SyncEconomyStatePacket;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks active server-side Nexus Connect remote UI sessions and enforces
 * loan-default slot locking & natural-crop growth auditing.
 */
public final class NexusSessionTracker {
    private static final Map<UUID, ActiveSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();

    private NexusSessionTracker() {}

    public static void startSession(ServerPlayer player, ResourceKey<Level> targetDim, BlockPos targetPos,
                                    BlockPos computerPos, String machineLabel) {
        ACTIVE_SESSIONS.put(player.getUUID(), new ActiveSession(targetDim, targetPos, computerPos, machineLabel));
    }

    public static void endSession(UUID playerId) {
        ACTIVE_SESSIONS.remove(playerId);
    }

    public static boolean isInNexusSession(Player player) {
        return player != null && ACTIVE_SESSIONS.containsKey(player.getUUID());
    }

    public static ActiveSession getSession(UUID playerId) {
        return ACTIVE_SESSIONS.get(playerId);
    }

    /**
     * Checks whether a player is currently under Loan Default strict slot-lock.
     * When locked, ONLY hotbar slot 0 (Slot 1 in-game) may be used.
     */
    public static boolean isPlayerSlotLocked(Player player) {
        if (player == null || player.isCreative() || player.isSpectator()) return false;
        if (player instanceof ServerPlayer sp && sp.getServer() != null) {
            return XoticEconomyData.get(sp.getServer()).isDefaultSlotLocked(sp.getUUID());
        }
        return ClientXoticState.isDefaultSlotLocked();
    }

    /** Returns true if a specific container Slot should be blocked under Loan Default lock. */
    public static boolean isSlotBlockedForLockedPlayer(Player player, Slot slot) {
        if (!isPlayerSlotLocked(player) || slot == null) return false;
        if (slot.container == player.getInventory()) {
            // Only hotbar index 0 (Slot 1) stays unlocked!
            return slot.getContainerSlot() != 0;
        }
        return false;
    }

    public record ActiveSession(ResourceKey<Level> targetDim, BlockPos targetPos,
                                BlockPos computerPos, String machineLabel) {}

    public static class ForgeEvents {
        @SubscribeEvent
        public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer sp) || sp.getServer() == null) return;
            XoticEconomyData eco = XoticEconomyData.get(sp.getServer());
            XoticServerCatalogData cat = XoticServerCatalogData.get(sp.getServer());
            ModNetwork.sendToPlayer(sp, new SyncEconomyStatePacket(eco.buildPlayerSyncTag(sp.getUUID())));
            ModNetwork.sendToPlayer(sp, new SyncCatalogPacket(cat.toSyncTag(), eco.getXTradeListings()));
        }

        @SubscribeEvent
        public void onPlayerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            if (!(event.player instanceof ServerPlayer sp)) return;
            if (isPlayerSlotLocked(sp) && sp.getInventory().selected != 0) {
                sp.getInventory().selected = 0;
            }
        }

        @SubscribeEvent
        public void onBonemeal(BonemealEvent event) {
            if (event.getLevel() instanceof ServerLevel sl) {
                if (event.getBlock().getBlock() instanceof CropBlock) {
                    NaturalCropTrackerData.get(sl).markBoosted(sl, event.getPos());
                }
            }
        }

        @SubscribeEvent
        public void onCropGrowPre(BlockEvent.CropGrowEvent.Pre event) {
            if (event.getLevel() instanceof ServerLevel sl) {
                if (event.getState().getBlock() instanceof CropBlock) {
                    if (!Boolean.TRUE.equals(NaturalCropTrackerData.IS_NATURAL_RANDOM_TICK.get())) {
                        NaturalCropTrackerData.get(sl).markBoosted(sl, event.getPos());
                    }
                }
            }
        }

        @SubscribeEvent
        public void onCropPlaced(BlockEvent.EntityPlaceEvent event) {
            if (event.getLevel() instanceof ServerLevel sl) {
                if (event.getPlacedBlock().getBlock() instanceof CropBlock) {
                    NaturalCropTrackerData.get(sl).clearPosition(sl, event.getPos());
                }
            }
        }
    }
}
