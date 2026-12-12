package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.item.XoticSmartphoneItem;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.registry.ModSounds;

import java.util.function.Supplier;

public class SmartphoneActionPacket {
    public enum Action {
        SAVE_LAST_APP,
        SET_TORCH_MODE,
        BETA_DEV_RECHARGE,
        XGUARD_RING,
        SET_ACTIVE_ACCOUNT
    }

    private final Action action;
    private final String value;

    public SmartphoneActionPacket(Action action, String value) {
        this.action = action;
        this.value = value == null ? "" : value;
    }

    public static void encode(SmartphoneActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeUtf(msg.value, 128);
    }

    public static SmartphoneActionPacket decode(FriendlyByteBuf buf) {
        return new SmartphoneActionPacket(buf.readEnum(Action.class), buf.readUtf(128));
    }

    public static void handle(SmartphoneActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            ItemStack phone = findHeldPhone(player);
            if (phone.isEmpty()) return;
            CompoundTag tag = phone.getOrCreateTag();

            switch (msg.action) {
                case SAVE_LAST_APP -> tag.putString(XoticSmartphoneItem.TAG_LAST_APP, msg.value);
                case SET_TORCH_MODE -> tag.putString(XoticSmartphoneItem.TAG_TORCH_MODE, msg.value);
                case SET_ACTIVE_ACCOUNT -> tag.putString(XoticSmartphoneItem.TAG_ACCOUNT, msg.value);
                case BETA_DEV_RECHARGE -> {
                    XoticSmartphoneItem.setBatteryTicks(phone, XoticSmartphoneItem.MAX_BATTERY_TICKS);
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Beta Recharge", "Smartphone battery restored to 100%."));
                }
                case XGUARD_RING -> {
                    player.serverLevel().playSound(null, player.blockPosition(),
                            ModSounds.PHONE_RING.get(), SoundSource.PLAYERS, 1.4F, 1.0F);
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("XGuard Alert", "Phone ring alert triggered!"));
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private static ItemStack findHeldPhone(ServerPlayer player) {
        ItemStack main = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (main.getItem() instanceof XoticSmartphoneItem) return main;
        ItemStack off = player.getItemInHand(InteractionHand.OFF_HAND);
        if (off.getItem() instanceof XoticSmartphoneItem) return off;
        return ItemStack.EMPTY;
    }
}
