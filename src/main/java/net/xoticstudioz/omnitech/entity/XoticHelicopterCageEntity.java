package net.xoticstudioz.omnitech.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;

public class XoticHelicopterCageEntity extends Entity {
    public String accountUsername = "";
    public String passcodeHash = "";
    public String creatureEntityId = "minecraft:zombie";
    public int creatureCount = 1;

    public XoticHelicopterCageEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide && ClientScreenHooks.openPasscodeScreen != null) {
            ClientScreenHooks.openPasscodeScreen.accept(this.getId(), "Apex Creature Cage (" + accountUsername + ")");
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) { return false; }

    @Override
    public boolean isPickable() { return true; }

    @Override
    public boolean canBeCollidedWith() { return true; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.accountUsername = tag.getString("Account");
        this.passcodeHash = tag.getString("PassHash");
        this.creatureEntityId = tag.getString("CreatureId");
        this.creatureCount = Math.max(1, tag.getInt("CreatureCount"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Account", accountUsername);
        tag.putString("PassHash", passcodeHash);
        tag.putString("CreatureId", creatureEntityId);
        tag.putInt("CreatureCount", creatureCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
