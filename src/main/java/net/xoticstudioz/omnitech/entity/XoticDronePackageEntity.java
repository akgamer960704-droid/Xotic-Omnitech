package net.xoticstudioz.omnitech.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import java.util.function.Consumer;

public class XoticDronePackageEntity extends Entity {
    public static Consumer<XoticDronePackageEntity> serverTickHook = null;

    private static final EntityDataAccessor<Boolean> DATA_OPENING =
            SynchedEntityData.defineId(XoticDronePackageEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_LID_TICKS =
            SynchedEntityData.defineId(XoticDronePackageEntity.class, EntityDataSerializers.INT);

    public String accountUsername = "";
    public String passcodeHash = "";
    public final List<ItemStack> cargoItems = new ArrayList<>();

    public XoticDronePackageEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OPENING, false);
        this.entityData.define(DATA_LID_TICKS, 0);
    }

    public boolean isOpening() { return this.entityData.get(DATA_OPENING); }
    public void setOpening(boolean v) { this.entityData.set(DATA_OPENING, v); }
    public int getLidTicks() { return this.entityData.get(DATA_LID_TICKS); }
    public void setLidTicks(int t) { this.entityData.set(DATA_LID_TICKS, t); }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && serverTickHook != null) {
            serverTickHook.accept(this);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isOpening()) return InteractionResult.PASS;
        if (this.level().isClientSide && ClientScreenHooks.openPasscodeScreen != null) {
            ClientScreenHooks.openPasscodeScreen.accept(this.getId(), "Drone Package (" + accountUsername + ")");
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false; // Tamper-proof while locked
    }

    @Override
    public boolean isPickable() { return true; }

    @Override
    public boolean canBeCollidedWith() { return true; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.accountUsername = tag.getString("Account");
        this.passcodeHash = tag.getString("PassHash");
        setOpening(tag.getBoolean("Opening"));
        setLidTicks(tag.getInt("LidTicks"));
        cargoItems.clear();
        ListTag list = tag.getList("Cargo", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) cargoItems.add(ItemStack.of(list.getCompound(i)));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Account", accountUsername);
        tag.putString("PassHash", passcodeHash);
        tag.putBoolean("Opening", isOpening());
        tag.putInt("LidTicks", getLidTicks());
        ListTag list = new ListTag();
        for (ItemStack s : cargoItems) list.add(s.save(new CompoundTag()));
        tag.put("Cargo", list);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
