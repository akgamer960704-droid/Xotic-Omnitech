package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.function.Supplier;

public class ClientToastPacket {
    private final String title;
    private final String body;

    public ClientToastPacket(String title, String body) {
        this.title = title == null ? "" : title;
        this.body = body == null ? "" : body;
    }

    public static void encode(ClientToastPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.title, 96);
        buf.writeUtf(msg.body, 256);
    }

    public static ClientToastPacket decode(FriendlyByteBuf buf) {
        return new ClientToastPacket(buf.readUtf(96), buf.readUtf(256));
    }

    public static void handle(ClientToastPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> ClientXoticState.pushToast(msg.title, msg.body));
        ctx.get().setPacketHandled(true);
    }
}
