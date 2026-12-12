package net.xoticstudioz.omnitech.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Decoupled client-screen hook callbacks so common Block/Item/Entity classes
 * never directly reference net.minecraft.client.gui.screens.* on a dedicated server.
 */
public final class ClientScreenHooks {
    public static Consumer<BlockPos> openComputerScreen = null;
    public static Consumer<InteractionHand> openSmartphoneScreen = null;
    public static BiConsumer<UUID, String> openAtmCardPlayerMenu = null;
    public static BiConsumer<Integer, String> openPasscodeScreen = null;

    // Server-side gameplay hooks populated by Parts 3, 4, and 5
    public static BiConsumer<Player, BlockPos> onAtmBrokenByPlayer = null;
    public static BiConsumer<Player, BlockPos> onRemoteWorldLink = null;

    private ClientScreenHooks() {}
}
