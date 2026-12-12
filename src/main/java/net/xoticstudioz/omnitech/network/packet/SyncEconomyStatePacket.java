package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.function.Supplier;

public class SyncEconomyStatePacket {
    private final CompoundTag data;

    public SyncEconomyStatePacket(CompoundTag data) {
        this.data = data != null ? data : new CompoundTag();
    }

    public static void encode(SyncEconomyStatePacket msg, FriendlyByteBuf buf) {
        buf.writeNbt(msg.data);
    }

    public static SyncEconomyStatePacket decode(FriendlyByteBuf buf) {
        CompoundTag nbt = buf.readNbt();
        return new SyncEconomyStatePacket(nbt != null ? nbt : new CompoundTag());
    }

    public static void handle(SyncEconomyStatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> ClientXoticState.applyEconomySync(msg.data));
        ctx.get().setPacketHandled(true);
    }
}
