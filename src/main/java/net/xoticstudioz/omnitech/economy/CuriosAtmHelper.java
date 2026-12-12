package net.xoticstudioz.omnitech.economy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.item.XoticAtmCardItem;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.Optional;
import java.util.UUID;

/**
 * Curios API (5.14.1+1.20.1) helper for the dedicated 'atm_card' slot.
 * Enforces single-card inventory limits, serial validation, HUD visibility,
 * and spending gate (card must be equipped in the Curios 'atm_card' slot).
 */
public final class CuriosAtmHelper {
    public static final String ATM_CARD_SLOT = "atm_card";

    private CuriosAtmHelper() {}

    /** Returns the ItemStack currently equipped in the player's Curios atm_card slot, or EMPTY. */
    public static ItemStack getEquippedAtmCard(Player player) {
        if (player == null) return ItemStack.EMPTY;
        return CuriosApi.getCuriosInventory(player)
                .map(handler -> {
                    Optional<SlotResult> found = handler.findFirstCurio(
                            stack -> stack.getItem() instanceof XoticAtmCardItem);
                    return found.map(SlotResult::stack).orElse(ItemStack.EMPTY);
                })
                .orElse(ItemStack.EMPTY);
    }

    /** True if the card belongs to this player AND matches their active non-revoked serial. */
    public static boolean isValidActiveCard(Player player, ItemStack stack) {
        if (player == null || stack.isEmpty() || !(stack.getItem() instanceof XoticAtmCardItem)) {
            return false;
        }
        UUID owner = XoticAtmCardItem.getOwnerUuid(stack);
        if (owner == null || !owner.equals(player.getUUID())) {
            return false;
        }
        String serial = XoticAtmCardItem.getSerial(stack);
        if (serial.isEmpty()) return false;

        if (player instanceof ServerPlayer sp && sp.getServer() != null) {
            return XoticEconomyData.get(sp.getServer()).isValidCardSerial(player.getUUID(), serial);
        }
        String clientSerial = ClientXoticState.getActiveCardSerial();
        return clientSerial.isEmpty() || clientSerial.equals(serial);
    }

    /** Required for spending XZ Coins or accessing ATM Item Exchange. */
    public static boolean hasValidEquippedCard(Player player) {
        return isValidActiveCard(player, getEquippedAtmCard(player));
    }

    /** Triggers the corner XZ Coins HUD whenever an ATM Card is in hand OR in the Curios slot. */
    public static boolean hasCardInHandOrCurios(Player player) {
        if (player == null) return false;
        if (player.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof XoticAtmCardItem) return true;
        if (player.getItemInHand(InteractionHand.OFF_HAND).getItem() instanceof XoticAtmCardItem) return true;
        return !getEquippedAtmCard(player).isEmpty();
    }

    /** Counts ALL ATM Cards held across inventory, offhand, armor, and Curios slots. */
    public static int countTotalAtmCards(Player player) {
        if (player == null) return 0;
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() instanceof XoticAtmCardItem) {
                total += s.getCount();
            }
        }
        ItemStack equipped = getEquippedAtmCard(player);
        if (!equipped.isEmpty()) {
            total += equipped.getCount();
        }
        return total;
    }

    /** Removes any old/revoked ATM cards owned by this player before issuing a replacement. */
    public static void removeOwnedCardsFromPlayer(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() instanceof XoticAtmCardItem) {
                UUID owner = XoticAtmCardItem.getOwnerUuid(s);
                if (owner == null || owner.equals(player.getUUID())) {
                    player.getInventory().setItem(i, ItemStack.EMPTY);
                }
            }
        }
        CuriosApi.getCuriosInventory(player).ifPresent(inv -> inv.getStacksHandler(ATM_CARD_SLOT).ifPresent(sh -> {
            for (int i = 0; i < sh.getSlots(); i++) {
                ItemStack s = sh.getStacks().getStackInSlot(i);
                if (s.getItem() instanceof XoticAtmCardItem) {
                    UUID owner = XoticAtmCardItem.getOwnerUuid(s);
                    if (owner == null || owner.equals(player.getUUID())) {
                        sh.getStacks().setStackInSlot(i, ItemStack.EMPTY);
                    }
                }
            }
        }));
    }
}
