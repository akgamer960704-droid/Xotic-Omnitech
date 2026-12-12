package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SyncCatalogPacket {
    private final CompoundTag catalogTag;
    private final List<XoticEconomyData.XTradeListing> xTrade;

    public SyncCatalogPacket(CompoundTag catalogTag, List<XoticEconomyData.XTradeListing> xTrade) {
        this.catalogTag = catalogTag != null ? catalogTag : new CompoundTag();
        this.xTrade = xTrade != null ? xTrade : List.of();
    }

    public static void encode(SyncCatalogPacket msg, FriendlyByteBuf buf) {
        buf.writeNbt(msg.catalogTag);
        CompoundTag wrap = new CompoundTag();
        ListTag list = new ListTag();
        for (XoticEconomyData.XTradeListing l : msg.xTrade) list.add(l.toNbt());
        wrap.put("List", list);
        buf.writeNbt(wrap);
    }

    public static SyncCatalogPacket decode(FriendlyByteBuf buf) {
        CompoundTag cat = buf.readNbt();
        CompoundTag wrap = buf.readNbt();
        List<XoticEconomyData.XTradeListing> list = new ArrayList<>();
        if (wrap != null) {
            ListTag lt = wrap.getList("List", Tag.TAG_COMPOUND);
            for (int i = 0; i < lt.size(); i++) {
                list.add(XoticEconomyData.XTradeListing.fromNbt(lt.getCompound(i)));
            }
        }
        return new SyncCatalogPacket(cat != null ? cat : new CompoundTag(), list);
    }

    public static void handle(SyncCatalogPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> ClientXoticState.applyCatalogSync(msg.catalogTag, msg.xTrade));
        ctx.get().setPacketHandled(true);
    }
}
