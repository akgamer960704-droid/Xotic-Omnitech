package net.xoticstudioz.omnitech.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;

import java.util.ArrayList;
import java.util.List;

public class XoticHelicopterContainerEntity extends Entity {
    public String accountUsername = "";
    public String passcodeHash = "";
    public final List<ItemStack> cargoItems = new ArrayList<>();

    public XoticHelicopterContainerEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide && ClientScreenHooks.openPasscodeScreen != null) {
            ClientScreenHooks.openPasscodeScreen.accept(this.getId(), "Heavy Item Container (" + accountUsername + ")");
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
        cargoItems.clear();
        ListTag list = tag.getList("Cargo", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) cargoItems.add(ItemStack.of(list.getCompound(i)));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Account", accountUsername);
        tag.putString("PassHash", passcodeHash);
        ListTag list = new ListTag();
        for (ItemStack s : cargoItems) list.add(s.save(new CompoundTag()));
        tag.put("Cargo", list);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
