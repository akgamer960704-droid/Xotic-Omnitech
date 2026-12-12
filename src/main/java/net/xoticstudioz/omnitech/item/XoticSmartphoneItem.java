package net.xoticstudioz.omnitech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Unaltered 3D Xotic Smartphone item (not placeable).
 * Battery ratio: 1 full in-game week (7 MC days = 168,000 ticks) per full charge.
 * Starts at 100% battery for Beta v0.1 testing.
 */
public class XoticSmartphoneItem extends Item {
    public static final int MAX_BATTERY_TICKS = 168_000; // 7 Minecraft days (140 real-time minutes)
    public static final String TAG_BATTERY = "BatteryTicks";
    public static final String TAG_LAST_APP = "LastApp";
    public static final String TAG_TORCH_MODE = "TorchMode";
    public static final String TAG_ACCOUNT = "ActiveAccount";
    public static final String TAG_LOCKED = "RemoteLocked";

    public XoticSmartphoneItem(Properties properties) {
        super(properties);
    }

    public static int getBatteryTicks(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_BATTERY)) {
            return MAX_BATTERY_TICKS;
        }
        return Math.max(0, Math.min(MAX_BATTERY_TICKS, tag.getInt(TAG_BATTERY)));
    }

    public static void setBatteryTicks(ItemStack stack, int ticks) {
        stack.getOrCreateTag().putInt(TAG_BATTERY, Math.max(0, Math.min(MAX_BATTERY_TICKS, ticks)));
    }

    public static int getBatteryPercent(ItemStack stack) {
        return (int) Math.round((getBatteryTicks(stack) * 100.0) / MAX_BATTERY_TICKS);
    }

    public static String getLastApp(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? tag.getString(TAG_LAST_APP) : "";
    }

    public static String getTorchMode(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        String m = tag != null ? tag.getString(TAG_TORCH_MODE) : "";
        return m.isEmpty() ? "NORMAL" : m;
    }

    public static String getActiveAccount(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? tag.getString(TAG_ACCOUNT) : "";
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (getBatteryTicks(stack) <= 0) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.literal("Smartphone battery depleted (0%)."), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide && ClientScreenHooks.openSmartphoneScreen != null) {
            ClientScreenHooks.openSmartphoneScreen.accept(hand);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getBatteryTicks(stack) / (float) MAX_BATTERY_TICKS);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int pct = getBatteryPercent(stack);
        if (pct > 50) return 0x38D9F5;
        if (pct > 20) return 0xF5C242;
        return 0xF04444;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int pct = getBatteryPercent(stack);
        String acc = getActiveAccount(stack);
        tooltip.add(Component.literal("Battery: " + pct + "%").withStyle(pct > 20 ? ChatFormatting.AQUA : ChatFormatting.RED));
        tooltip.add(Component.literal("Account: " + (acc.isEmpty() ? "Not Signed In" : acc)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Hold in Off-Hand for rear flashlight (" + getTorchMode(stack) + ").").withStyle(ChatFormatting.DARK_GRAY));
    }
}
