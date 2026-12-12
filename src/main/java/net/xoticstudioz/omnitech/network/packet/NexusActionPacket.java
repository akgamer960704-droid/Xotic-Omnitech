package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.network.ModNetwork;

import java.util.function.Supplier;

public class NexusActionPacket {
    public enum Action {
        OPEN_MACHINE_UI,
        OPEN_VIRTUAL_SLOT_BUILDER,
        REMOVE_ENTRY,
        TOGGLE_MOBILE_ASSIGNMENT,
        RETURN_TO_DESKTOP
    }

    public final Action action;
    public final CompoundTag payload;

    public NexusActionPacket(Action action, CompoundTag payload) {
        this.action = action;
        this.payload = payload != null ? payload : new CompoundTag();
    }

    public static void encode(NexusActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeNbt(msg.payload);
    }

    public static NexusActionPacket decode(FriendlyByteBuf buf) {
        Action a = buf.readEnum(Action.class);
        CompoundTag p = buf.readNbt();
        return new NexusActionPacket(a, p != null ? p : new CompoundTag());
    }

    public static void handle(NexusActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && ModNetwork.nexusHandler != null) {
                ModNetwork.nexusHandler.accept(player, msg);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
