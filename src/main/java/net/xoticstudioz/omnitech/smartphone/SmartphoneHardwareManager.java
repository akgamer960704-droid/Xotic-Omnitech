package net.xoticstudioz.omnitech.smartphone;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.xoticstudioz.omnitech.block.XoticTorchLightBlock;
import net.xoticstudioz.omnitech.item.XoticSmartphoneItem;
import net.xoticstudioz.omnitech.registry.ModBlocks;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles server-side Xotic Smartphone hardware simulation:
 * - Battery drain (7 MC days = 168,000 ticks per full charge)
 * - Off-hand rear Torch Pro dynamic light source (Normal=14, Low-Power=9, SOS Strobe)
 *   using zero-collision invisible XoticTorchLightBlock, auto-cleaned on move/unequip/logout
 * - Tracks last death position per player for GPS
 */
public class SmartphoneHardwareManager {
    private record ActiveLight(ResourceKey<Level> dim, BlockPos pos) {}

    private static final Map<UUID, ActiveLight> ACTIVE_LIGHTS = new ConcurrentHashMap<>();
    private static final Map<UUID, BlockPos> LAST_DEATH_POS = new ConcurrentHashMap<>();

    public static BlockPos getLastDeathPos(UUID playerId) {
        return LAST_DEATH_POS.get(playerId);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;

        ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);
        ItemStack mainhand = player.getItemInHand(InteractionHand.MAIN_HAND);

        // Passive screen-on drain while actively held in main hand (every 20 ticks = 1 sec)
        if (mainhand.getItem() instanceof XoticSmartphoneItem && !player.isCreative()) {
            if (player.tickCount % 20 == 0) {
                int bat = XoticSmartphoneItem.getBatteryTicks(mainhand);
                if (bat > 0) {
                    XoticSmartphoneItem.setBatteryTicks(mainhand, bat - 20);
                }
            }
        }

        // Off-hand rear Torch Pro flashlight
        if (offhand.getItem() instanceof XoticSmartphoneItem) {
            int bat = XoticSmartphoneItem.getBatteryTicks(offhand);
            if (bat > 0) {
                String mode = XoticSmartphoneItem.getTorchMode(offhand);
                if (!player.isCreative() && player.tickCount % 20 == 0) {
                    int drain = "LOW_POWER".equals(mode) ? 10 : 20;
                    XoticSmartphoneItem.setBatteryTicks(offhand, Math.max(0, bat - drain));
                }

                int lightLevel;
                if ("SOS".equals(mode)) {
                    // SOS rhythmic strobe pulse
                    int step = (player.tickCount / 4) % 12;
                    boolean on = (step == 0 || step == 2 || step == 4 || step == 7 || step == 8 || step == 10);
                    lightLevel = on ? 14 : 0;
                } else if ("LOW_POWER".equals(mode)) {
                    lightLevel = 9;
                } else {
                    lightLevel = 14;
                }

                if (lightLevel > 0) {
                    placeOrMoveLight(player, lightLevel);
                } else {
                    clearPlayerLight(player);
                }
                return;
            }
        }

        clearPlayerLight(player);
    }

    private static void placeOrMoveLight(ServerPlayer player, int lightLevel) {
        ServerLevel level = player.serverLevel();
        BlockPos desired = player.blockPosition().above();
        if (!level.getBlockState(desired).isAir() && !level.getBlockState(desired).is(ModBlocks.XOTIC_TORCH_LIGHT.get())) {
            desired = player.blockPosition();
        }
        BlockState existing = level.getBlockState(desired);
        if (!existing.isAir() && !existing.is(ModBlocks.XOTIC_TORCH_LIGHT.get())) {
            clearPlayerLight(player);
            return;
        }

        ActiveLight prev = ACTIVE_LIGHTS.get(player.getUUID());
        if (prev != null && (!prev.dim.equals(level.dimension()) || !prev.pos.equals(desired))) {
            removeLightAt(player.getServer().getLevel(prev.dim), prev.pos);
        }

        BlockState desiredState = ModBlocks.XOTIC_TORCH_LIGHT.get().defaultBlockState()
                .setValue(XoticTorchLightBlock.LEVEL, lightLevel);
        if (!existing.equals(desiredState)) {
            level.setBlock(desired, desiredState, 2);
        }
        ACTIVE_LIGHTS.put(player.getUUID(), new ActiveLight(level.dimension(), desired));
    }

    private static void clearPlayerLight(ServerPlayer player) {
        ActiveLight prev = ACTIVE_LIGHTS.remove(player.getUUID());
        if (prev != null && player.getServer() != null) {
            removeLightAt(player.getServer().getLevel(prev.dim), prev.pos);
        }
    }

    private static void removeLightAt(ServerLevel level, BlockPos pos) {
        if (level != null && level.isLoaded(pos) && level.getBlockState(pos).is(ModBlocks.XOTIC_TORCH_LIGHT.get())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            clearPlayerLight(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerDimChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            clearPlayerLight(sp);
        }
    }

    @SubscribeEvent
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            clearPlayerLight(sp);
            LAST_DEATH_POS.put(sp.getUUID(), sp.blockPosition().immutable());
        }
    }
}
