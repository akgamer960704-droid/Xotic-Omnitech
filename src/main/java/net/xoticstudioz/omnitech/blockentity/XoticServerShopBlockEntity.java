package net.xoticstudioz.omnitech.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.xoticstudioz.omnitech.registry.ModBlockEntities;

public class XoticServerShopBlockEntity extends BlockEntity {
    public XoticServerShopBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.XOTIC_SERVER_CONTAINER_SHOP.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).expandTowards(0.0, 1.3, 0.0);
    }
}
