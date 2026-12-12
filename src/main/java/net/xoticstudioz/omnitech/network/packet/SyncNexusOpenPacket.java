package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import net.xoticstudioz.omnitech.nexus.ClientNexusBridge;

import java.util.function.Supplier;

public class SyncNexusOpenPacket {
    private final boolean active;
    private final String windowTitle;
    private final BlockPos computerPos;

    public SyncNexusOpenPacket(boolean active, String windowTitle, BlockPos computerPos) {
        this.active = active;
        this.windowTitle = windowTitle == null ? "Nexus Machine" : windowTitle;
        this.computerPos = computerPos != null ? computerPos : BlockPos.ZERO;
    }

    public static void encode(SyncNexusOpenPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.active);
        buf.writeUtf(msg.windowTitle, 96);
        buf.writeBlockPos(msg.computerPos);
    }

    public static SyncNexusOpenPacket decode(FriendlyByteBuf buf) {
        return new SyncNexusOpenPacket(buf.readBoolean(), buf.readUtf(96), buf.readBlockPos());
    }

    public static void handle(SyncNexusOpenPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            if (msg.active) {
                BlockPos cPos = msg.computerPos;
                ClientNexusBridge.activate(msg.windowTitle, cPos, () -> {
                    if (ClientScreenHooks.openComputerScreen != null && !cPos.equals(BlockPos.ZERO)) {
                        ClientScreenHooks.openComputerScreen.accept(cPos);
                    }
                });
            } else {
                ClientNexusBridge.deactivate();
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
