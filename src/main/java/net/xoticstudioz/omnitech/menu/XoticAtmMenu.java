package net.xoticstudioz.omnitech.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.xoticstudioz.omnitech.registry.ModMenus;

public class XoticAtmMenu extends AbstractContainerMenu {
    private final BlockPos atmPos;

    public XoticAtmMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData != null ? extraData.readBlockPos() : BlockPos.ZERO);
    }

    public XoticAtmMenu(int containerId, Inventory playerInv, BlockPos atmPos) {
        super(ModMenus.ATM_MENU.get(), containerId);
        this.atmPos = atmPos;
    }

    public BlockPos getAtmPos() { return atmPos; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(atmPos.getX() + 0.5, atmPos.getY() + 0.5, atmPos.getZ() + 0.5) <= 64.0;
    }
}
