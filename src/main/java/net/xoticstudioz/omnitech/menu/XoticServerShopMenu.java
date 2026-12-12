package net.xoticstudioz.omnitech.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.xoticstudioz.omnitech.registry.ModMenus;

public class XoticServerShopMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;

    public XoticServerShopMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData != null ? extraData.readBlockPos() : BlockPos.ZERO);
    }

    public XoticServerShopMenu(int containerId, Inventory playerInv, BlockPos blockPos) {
        super(ModMenus.SERVER_SHOP_MENU.get(), containerId);
        this.blockPos = blockPos;
    }

    public BlockPos getBlockPos() { return blockPos; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isCreative()
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }
}
