package net.xoticstudioz.omnitech.network;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.network.packet.*;

import java.util.function.BiConsumer;

public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    // Modular hooks registered by Parts 3, 4, and 5
    public static BiConsumer<ServerPlayer, EconomyActionPacket> economyHandler = null;
    public static BiConsumer<ServerPlayer, DeliveryActionPacket> deliveryHandler = null;
    public static BiConsumer<ServerPlayer, NexusActionPacket> nexusHandler = null;

    private static int packetId = 0;

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(SyncEconomyStatePacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncEconomyStatePacket::encode)
                .decoder(SyncEconomyStatePacket::decode)
                .consumerMainThread(SyncEconomyStatePacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncAccountStatePacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncAccountStatePacket::encode)
                .decoder(SyncAccountStatePacket::decode)
                .consumerMainThread(SyncAccountStatePacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncCatalogPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncCatalogPacket::encode)
                .decoder(SyncCatalogPacket::decode)
                .consumerMainThread(SyncCatalogPacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncComputerScreenPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncComputerScreenPacket::encode)
                .decoder(SyncComputerScreenPacket::decode)
                .consumerMainThread(SyncComputerScreenPacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncApexStatePacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncApexStatePacket::encode)
                .decoder(SyncApexStatePacket::decode)
                .consumerMainThread(SyncApexStatePacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncNexusOpenPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncNexusOpenPacket::encode)
                .decoder(SyncNexusOpenPacket::decode)
                .consumerMainThread(SyncNexusOpenPacket::handle)
                .add();

        CHANNEL.messageBuilder(ClientToastPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ClientToastPacket::encode)
                .decoder(ClientToastPacket::decode)
                .consumerMainThread(ClientToastPacket::handle)
                .add();

        CHANNEL.messageBuilder(ComputerSessionActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ComputerSessionActionPacket::encode)
                .decoder(ComputerSessionActionPacket::decode)
                .consumerMainThread(ComputerSessionActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(AccountActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AccountActionPacket::encode)
                .decoder(AccountActionPacket::decode)
                .consumerMainThread(AccountActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(EconomyActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(EconomyActionPacket::encode)
                .decoder(EconomyActionPacket::decode)
                .consumerMainThread(EconomyActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(ServerShopEditPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ServerShopEditPacket::encode)
                .decoder(ServerShopEditPacket::decode)
                .consumerMainThread(ServerShopEditPacket::handle)
                .add();

        CHANNEL.messageBuilder(DeliveryActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(DeliveryActionPacket::encode)
                .decoder(DeliveryActionPacket::decode)
                .consumerMainThread(DeliveryActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(NexusActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(NexusActionPacket::encode)
                .decoder(NexusActionPacket::decode)
                .consumerMainThread(NexusActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(SmartphoneActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SmartphoneActionPacket::encode)
                .decoder(SmartphoneActionPacket::decode)
                .consumerMainThread(SmartphoneActionPacket::handle)
                .add();
    }

    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }

    public static void sendToPlayer(ServerPlayer player, Object msg) {
        if (player != null) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
        }
    }

    public static void sendToAll(Object msg) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), msg);
    }

    public static void sendToTrackingChunk(ServerLevel level, BlockPos pos, Object msg) {
        if (level == null || pos == null) return;
        LevelChunk chunk = level.getChunkAt(pos);
        CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), msg);
    }
}
