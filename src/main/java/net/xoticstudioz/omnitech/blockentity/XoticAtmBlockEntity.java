package net.xoticstudioz.omnitech.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.xoticstudioz.omnitech.registry.ModBlockEntities;

import java.util.UUID;

public class XoticAtmBlockEntity extends BlockEntity {
    private boolean villageGenerated = false;
    private UUID villageId = null;

    public XoticAtmBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.XOTIC_ATM.get(), pos, state);
    }

    public boolean isVillageGenerated() { return villageGenerated; }
    public UUID getVillageId() { return villageId; }

    public void setVillageGenerated(UUID villageId) {
        this.villageGenerated = true;
        this.villageId = villageId;
        setChanged();
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).expandTowards(0.0, 1.3, 0.0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("VillageGenerated", villageGenerated);
        if (villageId != null) {
            tag.putUUID("VillageId", villageId);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.villageGenerated = tag.getBoolean("VillageGenerated");
        this.villageId = tag.hasUUID("VillageId") ? tag.getUUID("VillageId") : null;
    }
}
