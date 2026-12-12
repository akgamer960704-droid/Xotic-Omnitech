package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.function.Supplier;

public class SyncComputerScreenPacket {
    private final BlockPos pos;
    private final boolean powered;
    private final String loggedInUser;
    private final String activeAppId;
    private final String windowTitle;
    private final String previewSnippet;
    private final int wallpaperColor;

    public SyncComputerScreenPacket(BlockPos pos, boolean powered, String loggedInUser, String activeAppId,
                                    String windowTitle, String previewSnippet, int wallpaperColor) {
        this.pos = pos;
        this.powered = powered;
        this.loggedInUser = loggedInUser == null ? "" : loggedInUser;
        this.activeAppId = activeAppId == null ? "" : activeAppId;
        this.windowTitle = windowTitle == null ? "" : windowTitle;
        this.previewSnippet = previewSnippet == null ? "" : previewSnippet;
        this.wallpaperColor = wallpaperColor;
    }

    public static void encode(SyncComputerScreenPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeBoolean(msg.powered);
        buf.writeUtf(msg.loggedInUser, 64);
        buf.writeUtf(msg.activeAppId, 64);
        buf.writeUtf(msg.windowTitle, 96);
        buf.writeUtf(msg.previewSnippet, 256);
        buf.writeInt(msg.wallpaperColor);
    }

    public static SyncComputerScreenPacket decode(FriendlyByteBuf buf) {
        return new SyncComputerScreenPacket(
                buf.readBlockPos(),
                buf.readBoolean(),
                buf.readUtf(64),
                buf.readUtf(64),
                buf.readUtf(96),
                buf.readUtf(256),
                buf.readInt()
        );
    }

    public static void handle(SyncComputerScreenPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> ClientXoticState.updateComputerPreview(
                msg.pos,
                new ClientXoticState.ComputerPreviewSnapshot(
                        msg.powered, msg.loggedInUser, msg.activeAppId,
                        msg.windowTitle, msg.previewSnippet, msg.wallpaperColor
                )
        ));
        ctx.get().setPacketHandled(true);
    }
}
