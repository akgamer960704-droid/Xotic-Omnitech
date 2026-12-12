package net.xoticstudioz.omnitech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Single-card ATM Card item (32x32 matte-black card, no 3D Curios skin model).
 * Hover display: atm_card(<PlayerName>).
 * Right-click another player while held in hand to open the 2-button Gift / Loan menu.
 */
public class XoticAtmCardItem extends Item {
    public static final String TAG_OWNER_UUID = "OwnerUuid";
    public static final String TAG_OWNER_NAME = "OwnerName";
    public static final String TAG_SERIAL = "CardSerial";

    public XoticAtmCardItem(Properties properties) {
        super(properties);
    }

    public static void bindToPlayer(ItemStack stack, UUID ownerUuid, String ownerName, String serial) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putUUID(TAG_OWNER_UUID, ownerUuid);
        tag.putString(TAG_OWNER_NAME, ownerName == null ? "Unknown" : ownerName);
        tag.putString(TAG_SERIAL, serial == null ? "" : serial);
    }

    @Nullable
    public static UUID getOwnerUuid(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return (tag != null && tag.hasUUID(TAG_OWNER_UUID)) ? tag.getUUID(TAG_OWNER_UUID) : null;
    }

    public static String getOwnerName(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return (tag != null && tag.contains(TAG_OWNER_NAME)) ? tag.getString(TAG_OWNER_NAME) : "";
    }

    public static String getSerial(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return (tag != null && tag.contains(TAG_SERIAL)) ? tag.getString(TAG_SERIAL) : "";
    }

    @Override
    public Component getName(ItemStack stack) {
        String owner = getOwnerName(stack);
        if (!owner.isEmpty()) {
            return Component.literal("atm_card(" + owner + ")").withStyle(ChatFormatting.AQUA);
        }
        return Component.literal("atm_card(Unregistered)").withStyle(ChatFormatting.GRAY);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target instanceof Player targetPlayer) {
            UUID owner = getOwnerUuid(stack);
            if (owner == null || !owner.equals(player.getUUID())) {
                if (!player.level().isClientSide) {
                    player.displayClientMessage(Component.literal("Only the card's registered owner can initiate Gift/Loan transfers."), true);
                }
                return InteractionResult.FAIL;
            }
            if (player.level().isClientSide && ClientScreenHooks.openAtmCardPlayerMenu != null) {
                ClientScreenHooks.openAtmCardPlayerMenu.accept(targetPlayer.getUUID(), targetPlayer.getGameProfile().getName());
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        return super.interactLivingEntity(stack, player, target, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String owner = getOwnerName(stack);
        String serial = getSerial(stack);
        if (owner.isEmpty()) {
            tooltip.add(Component.literal("Visit an ATM Machine to register this card.").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.literal("Holder: " + owner).withStyle(ChatFormatting.GRAY));
            if (!serial.isEmpty()) {
                tooltip.add(Component.literal("Serial: #" + serial).withStyle(ChatFormatting.DARK_AQUA));
            }
            tooltip.add(Component.literal("Equip in Curios [ATM Card] slot to spend XZ Coins.").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal("Hold in hand & Right-Click a player to Gift / Loan.").withStyle(ChatFormatting.YELLOW));
        }
    }
}
