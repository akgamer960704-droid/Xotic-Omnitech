package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.network.ModNetwork;

import java.util.function.Supplier;

public class ServerShopEditPacket {
    public enum Action {
        ADD_BUY,
        REMOVE_BUY,
        ADD_SELL,
        REMOVE_SELL,
        ADD_CREATURE,
        REMOVE_CREATURE
    }

    private final Action action;
    private final CompoundTag payload;

    public ServerShopEditPacket(Action action, CompoundTag payload) {
        this.action = action;
        this.payload = payload != null ? payload : new CompoundTag();
    }

    public static void encode(ServerShopEditPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeNbt(msg.payload);
    }

    public static ServerShopEditPacket decode(FriendlyByteBuf buf) {
        Action a = buf.readEnum(Action.class);
        CompoundTag p = buf.readNbt();
        return new ServerShopEditPacket(a, p != null ? p : new CompoundTag());
    }

    public static void handle(ServerShopEditPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.getServer() == null) return;
            // Strict Creative-mode gate for Server Container Shop edits
            if (!player.isCreative()) {
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Access Denied", "Server Shop edits require Creative Mode."));
                return;
            }
            XoticServerCatalogData cat = XoticServerCatalogData.get(player.getServer());
            switch (msg.action) {
                case ADD_BUY -> cat.addBuyEntry(new XoticServerCatalogData.CatalogItemEntry(
                        msg.payload.getString("Item"),
                        msg.payload.getInt("Qty"),
                        msg.payload.getLong("Price"),
                        msg.payload.getString("Category"),
                        msg.payload.getString("Tier")));
                case REMOVE_BUY -> cat.removeBuyEntry(msg.payload.getString("Id"));
                case ADD_SELL -> cat.addSellEntry(new XoticServerCatalogData.CatalogItemEntry(
                        msg.payload.getString("Item"),
                        msg.payload.getInt("Qty"),
                        msg.payload.getLong("Price"),
                        "sell",
                        "DRONE_PACKAGE"));
                case REMOVE_SELL -> cat.removeSellEntry(msg.payload.getString("Id"));
                case ADD_CREATURE -> cat.addCreatureEntry(new XoticServerCatalogData.CreatureCatalogEntry(
                        msg.payload.getString("Entity"),
                        msg.payload.getString("Name"),
                        msg.payload.getLong("Price")));
                case REMOVE_CREATURE -> cat.removeCreatureEntry(msg.payload.getString("Id"));
            }
            XoticEconomyData eco = XoticEconomyData.get(player.getServer());
            ModNetwork.sendToAll(new SyncCatalogPacket(cat.toSyncTag(), eco.getXTradeListings()));
        });
        ctx.get().setPacketHandled(true);
    }
}
