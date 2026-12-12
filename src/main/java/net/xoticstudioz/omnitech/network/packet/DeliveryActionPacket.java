package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.network.ModNetwork;

import java.util.function.Supplier;

public class DeliveryActionPacket {
    public enum Action {
        CHECKOUT_XOTICBAY,
        CHECKOUT_CREATURE,
        UNLOCK_PASSCODE_ENTITY
    }

    public final Action action;
    public final CompoundTag payload;

    public DeliveryActionPacket(Action action, CompoundTag payload) {
        this.action = action;
        this.payload = payload != null ? payload : new CompoundTag();
    }

    public static void encode(DeliveryActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeNbt(msg.payload);
    }

    public static DeliveryActionPacket decode(FriendlyByteBuf buf) {
        Action a = buf.readEnum(Action.class);
        CompoundTag p = buf.readNbt();
        return new DeliveryActionPacket(a, p != null ? p : new CompoundTag());
    }

    public static void handle(DeliveryActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && ModNetwork.deliveryHandler != null) {
                ModNetwork.deliveryHandler.accept(player, msg);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
