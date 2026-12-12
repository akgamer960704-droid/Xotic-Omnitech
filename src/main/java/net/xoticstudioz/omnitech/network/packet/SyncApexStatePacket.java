package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.function.Supplier;

public class SyncApexStatePacket {
    public static final int STATE_NONE = 0;
    public static final int STATE_SPAWN_STUN = 1;
    public static final int STATE_KNOCKOUT = 2;

    private final int entityId;
    private final int state;
    private final int ticksRemaining;
    private final int dnaExtracted;

    public SyncApexStatePacket(int entityId, int state, int ticksRemaining, int dnaExtracted) {
        this.entityId = entityId;
        this.state = state;
        this.ticksRemaining = ticksRemaining;
        this.dnaExtracted = dnaExtracted;
    }

    public static void encode(SyncApexStatePacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.entityId);
        buf.writeByte(msg.state);
        buf.writeInt(msg.ticksRemaining);
        buf.writeByte(msg.dnaExtracted);
    }

    public static SyncApexStatePacket decode(FriendlyByteBuf buf) {
        return new SyncApexStatePacket(buf.readInt(), buf.readByte(), buf.readInt(), buf.readByte());
    }

    public static void handle(SyncApexStatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> ClientXoticState.updateApexVisualState(
                msg.entityId, msg.state, msg.ticksRemaining, msg.dnaExtracted));
        ctx.get().setPacketHandled(true);
    }
}
