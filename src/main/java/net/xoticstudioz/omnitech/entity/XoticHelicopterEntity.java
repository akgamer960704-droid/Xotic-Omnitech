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

public class XoticHelicopterEntity extends Entity {
    public static Consumer<XoticHelicopterEntity> serverTickHook = null;

    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
            SynchedEntityData.defineId(XoticHelicopterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_IS_CREATURE_CAGE =
            SynchedEntityData.defineId(XoticHelicopterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_WINCH_LENGTH =
            SynchedEntityData.defineId(XoticHelicopterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(XoticHelicopterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> DATA_TARGET =
            SynchedEntityData.defineId(XoticHelicopterEntity.class, EntityDataSerializers.BLOCK_POS);

    public String orderId = "";
    public String accountUsername = "";
    public String passcodeHash = "";
    public int flightTicksRemaining = 6000;
    public int totalFlightTicks = 6000;
    public BlockPos startPos = BlockPos.ZERO;
    public final List<ItemStack> cargoItems = new ArrayList<>();
    public String creatureEntityId = "";
    public int creatureCount = 1;
    public float mainRotorAngle = 0.0F;
    public float tailRotorAngle = 0.0F;

    public XoticHelicopterEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_CARRYING, true);
        this.entityData.define(DATA_IS_CREATURE_CAGE, false);
        this.entityData.define(DATA_WINCH_LENGTH, 2.5F);
        this.entityData.define(DATA_PHASE, 0); // 0=Approach@Y316, 1=WinchDown, 2=WinchUp, 3=Depart
        this.entityData.define(DATA_TARGET, BlockPos.ZERO);
    }

    public boolean isCarryingCargo() { return this.entityData.get(DATA_CARRYING); }
    public void setCarryingCargo(boolean v) { this.entityData.set(DATA_CARRYING, v); }
    public boolean isCreatureCage() { return this.entityData.get(DATA_IS_CREATURE_CAGE); }
    public void setCreatureCage(boolean v) { this.entityData.set(DATA_IS_CREATURE_CAGE, v); }
    public float getWinchLength() { return this.entityData.get(DATA_WINCH_LENGTH); }
    public void setWinchLength(float len) { this.entityData.set(DATA_WINCH_LENGTH, Math.max(0.0F, len)); }
    public int getPhase() { return this.entityData.get(DATA_PHASE); }
    public void setPhase(int p) { this.entityData.set(DATA_PHASE, p); }
    public BlockPos getTargetPos() { return this.entityData.get(DATA_TARGET); }
    public void setTargetPos(BlockPos p) { this.entityData.set(DATA_TARGET, p); }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.mainRotorAngle = (this.mainRotorAngle + 34.0F) % 360.0F;
            this.tailRotorAngle = (this.tailRotorAngle + 62.0F) % 360.0F;
        } else if (serverTickHook != null) {
            serverTickHook.accept(this);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0 * 512.0;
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
        setCarryingCargo(tag.getBoolean("Carrying"));
        setCreatureCage(tag.getBoolean("IsCage"));
        setWinchLength(tag.getFloat("WinchLen"));
        setPhase(tag.getInt("Phase"));
        this.creatureEntityId = tag.getString("CreatureId");
        this.creatureCount = Math.max(1, tag.getInt("CreatureCount"));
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
        tag.putBoolean("Carrying", isCarryingCargo());
        tag.putBoolean("IsCage", isCreatureCage());
        tag.putFloat("WinchLen", getWinchLength());
        tag.putInt("Phase", getPhase());
        tag.putString("CreatureId", creatureEntityId);
        tag.putInt("CreatureCount", creatureCount);
        ListTag list = new ListTag();
        for (ItemStack s : cargoItems) list.add(s.save(new CompoundTag()));
        tag.put("Cargo", list);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
