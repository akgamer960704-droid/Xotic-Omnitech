package net.xoticstudioz.omnitech.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class XoticDroneEntity extends Entity {
    public static Consumer<XoticDroneEntity> serverTickHook = null;

    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
            SynchedEntityData.defineId(XoticDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> DATA_TARGET =
            SynchedEntityData.defineId(XoticDroneEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(XoticDroneEntity.class, EntityDataSerializers.INT);

    public String orderId = "";
    public String accountUsername = "";
    public String passcodeHash = "";
    public int flightTicksRemaining = 6000;
    public int totalFlightTicks = 6000;
    public BlockPos startPos = BlockPos.ZERO;
    public final List<ItemStack> cargoItems = new ArrayList<>();
    public float rotorAngle = 0.0F;

    public XoticDroneEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_CARRYING, true);
        this.entityData.define(DATA_TARGET, BlockPos.ZERO);
        this.entityData.define(DATA_PHASE, 0); // 0=Approach, 1=Descend, 2=Release, 3=Depart
    }

    public boolean isCarryingPackage() { return this.entityData.get(DATA_CARRYING); }
    public void setCarryingPackage(boolean v) { this.entityData.set(DATA_CARRYING, v); }
    public BlockPos getTargetPos() { return this.entityData.get(DATA_TARGET); }
    public void setTargetPos(BlockPos p) { this.entityData.set(DATA_TARGET, p); }
    public int getPhase() { return this.entityData.get(DATA_PHASE); }
    public void setPhase(int p) { this.entityData.set(DATA_PHASE, p); }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.rotorAngle = (this.rotorAngle + 48.0F) % 360.0F;
        } else if (serverTickHook != null) {
            serverTickHook.accept(this);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.orderId = tag.getString("OrderId");
        this.accountUsername = tag.getString("Account");
        this.passcodeHash = tag.getString("PassHash");
        this.flightTicksRemaining = tag.getInt("TicksRem");
        this.totalFlightTicks = Math.max(1, tag.getInt("TotalTicks"));
        this.startPos = BlockPos.of(tag.getLong("StartPos"));
        setTargetPos(BlockPos.of(tag.getLong("TargetPos")));
        setCarryingPackage(tag.getBoolean("Carrying"));
        setPhase(tag.getInt("Phase"));
        cargoItems.clear();
        ListTag list = tag.getList("Cargo", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) cargoItems.add(ItemStack.of(list.getCompound(i)));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("OrderId", orderId);
        tag.putString("Account", accountUsername);
        tag.putString("PassHash", passcodeHash);
        tag.putInt("TicksRem", flightTicksRemaining);
        tag.putInt("TotalTicks", totalFlightTicks);
        tag.putLong("StartPos", startPos.asLong());
        tag.putLong("TargetPos", getTargetPos().asLong());
        tag.putBoolean("Carrying", isCarryingPackage());
        tag.putInt("Phase", getPhase());
        ListTag list = new ListTag();
        for (ItemStack s : cargoItems) list.add(s.save(new CompoundTag()));
        tag.put("Cargo", list);
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
