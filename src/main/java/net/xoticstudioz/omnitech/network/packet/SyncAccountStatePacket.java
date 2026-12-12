package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.function.Supplier;

public class SyncAccountStatePacket {
    private final CompoundTag accountData;

    public SyncAccountStatePacket(CompoundTag accountData) {
        this.accountData = accountData != null ? accountData : new CompoundTag();
    }

    public static void encode(SyncAccountStatePacket msg, FriendlyByteBuf buf) {
        buf.writeNbt(msg.accountData);
    }

    public static SyncAccountStatePacket decode(FriendlyByteBuf buf) {
        CompoundTag nbt = buf.readNbt();
        return new SyncAccountStatePacket(nbt != null ? nbt : new CompoundTag());
    }

    public static void handle(SyncAccountStatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> ClientXoticState.applyAccountSync(msg.accountData));
        ctx.get().setPacketHandled(true);
    }
}
