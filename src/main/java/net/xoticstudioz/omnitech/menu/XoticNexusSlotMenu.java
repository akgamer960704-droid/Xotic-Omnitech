package net.xoticstudioz.omnitech.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.xoticstudioz.omnitech.registry.ModMenus;

import java.util.function.BiConsumer;

/**
 * 1-slot Virtual Machine UI Builder menu for Nexus Connect Settings.
 * Dropping any BlockItem into slot 0 hosts and ticks that block inside
 * the hidden, chunk-loaded xotic_omnitech:nexus_chamber dimension.
 */
public class XoticNexusSlotMenu extends AbstractContainerMenu {
    public static BiConsumer<XoticNexusSlotMenu, Player> onSlotChangedServerHook = null;

    private final BlockPos computerPos;
    private final String accountUsername;
    private final String entryId;
    private final SimpleContainer machineSlot = new SimpleContainer(1);

    public XoticNexusSlotMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(containerId, playerInv,
                buf != null ? buf.readBlockPos() : BlockPos.ZERO,
                buf != null ? buf.readUtf(64) : "",
                buf != null ? buf.readUtf(64) : "");
    }

    public XoticNexusSlotMenu(int containerId, Inventory playerInv, BlockPos computerPos,
                              String accountUsername, String entryId) {
        super(ModMenus.NEXUS_SLOT_MENU.get(), containerId);
        this.computerPos = computerPos;
        this.accountUsername = accountUsername == null ? "" : accountUsername;
        this.entryId = entryId == null ? "" : entryId;

        // Slot 0: accepts any single BlockItem
        this.addSlot(new Slot(machineSlot, 0, 80, 32) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof BlockItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                if (!playerInv.player.level().isClientSide && onSlotChangedServerHook != null) {
                    onSlotChangedServerHook.accept(XoticNexusSlotMenu.this, playerInv.player);
                }
            }
        });

        // Player Inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        // Hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
        }
    }

    public BlockPos getComputerPos() { return computerPos; }
    public String getAccountUsername() { return accountUsername; }
    public String getEntryId() { return entryId; }
    public SimpleContainer getMachineSlotContainer() { return machineSlot; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index == 0) {
                if (!this.moveItemStackTo(stack, 1, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.getItem() instanceof BlockItem) {
                if (!this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
