package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.network.ModNetwork;

import java.util.function.Supplier;

public class EconomyActionPacket {
    public enum Action {
        ISSUE_OR_REPLACE_CARD,
        ATM_SELL_ITEM,
        SEND_GIFT,
        PROPOSE_LOAN,
        CONFIRM_LOAN,
        DECLINE_LOAN,
        REPAY_LOAN,
        XTRADE_LIST_HELD,
        XTRADE_BUY
    }

    public final Action action;
    public final CompoundTag payload;

    public EconomyActionPacket(Action action, CompoundTag payload) {
        this.action = action;
        this.payload = payload != null ? payload : new CompoundTag();
    }

    public static void encode(EconomyActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeNbt(msg.payload);
    }

    public static EconomyActionPacket decode(FriendlyByteBuf buf) {
        Action a = buf.readEnum(Action.class);
        CompoundTag p = buf.readNbt();
        return new EconomyActionPacket(a, p != null ? p : new CompoundTag());
    }

    public static void handle(EconomyActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && ModNetwork.economyHandler != null) {
                ModNetwork.economyHandler.accept(player, msg);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
