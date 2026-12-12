package net.xoticstudioz.omnitech.delivery;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.item.MobDnaBottleItem;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.SyncApexStatePacket;
import net.xoticstudioz.omnitech.registry.ModItems;
import net.xoticstudioz.omnitech.registry.ModSounds;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Full lifecycle manager for creatures released from xotic_helicopter_cage_large:
 * 1. 10-second Spawn Stun (200 ticks) so player can gain distance.
 * 2. Active Combat: 2x max HP, 2x attack strength, hyper-hostile to players & all mobs,
 *    zero block breaking (no mob griefing / explosion terrain damage), zero drops & zero XP.
 * 3. 0 HP Knockout Stun (30 seconds / 600 ticks): death canceled, locked at 1 HP,
 *    invulnerable & frozen with spinning golden stars above head.
 * 4. Universal Mob DNA Bottle extraction via Glass Bottle (works with any vanilla or modded mob):
 *    despawns upon 15 bottles extracted or timer expiry; strict atomic hard cap of 16.
 */
public class ApexCreatureManager {
    public static final String TAG_APEX = "xotic_container_apex";
    public static final String TAG_SPAWN_STUN = "xotic_apex_spawn_stun";
    public static final String TAG_KNOCKED_OUT = "xotic_apex_knocked_out";
    public static final String TAG_KO_TICKS = "xotic_apex_ko_ticks";
    public static final String TAG_DNA_COUNT = "xotic_apex_dna_count";

    public static final int SPAWN_STUN_TICKS = 200; // 10 seconds
    public static final int KNOCKOUT_TICKS = 600;   // 30 seconds
    public static final int DNA_DESPAWN_THRESHOLD = 15;
    public static final int DNA_HARD_CAP = 16;

    private static final UUID APEX_HP_MOD = UUID.fromString("f1e4c920-7b22-4a91-9a10-3c82b10a0001");
    private static final UUID APEX_ATK_MOD = UUID.fromString("f1e4c920-7b22-4a91-9a10-3c82b10a0002");
    private static final UUID APEX_FOLLOW_MOD = UUID.fromString("f1e4c920-7b22-4a91-9a10-3c82b10a0003");

    public static LivingEntity spawnApexCreature(ServerLevel level, BlockPos pos, String entityTypeId) {
        ResourceLocation rl = ResourceLocation.tryParse(entityTypeId);
        if (rl == null) return null;
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(rl);
        if (type == null) return null;

        Entity raw = type.create(level);
        if (!(raw instanceof LivingEntity living)) return null;

        living.moveTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        CompoundTag data = living.getPersistentData();
        data.putBoolean(TAG_APEX, true);
        data.putInt(TAG_SPAWN_STUN, SPAWN_STUN_TICKS);
        data.putBoolean(TAG_KNOCKED_OUT, false);
        data.putInt(TAG_KO_TICKS, 0);
        data.putInt(TAG_DNA_COUNT, 0);

        String baseName = type.getDescription().getString();
        living.setCustomName(Component.literal("Apex " + baseName).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        living.setCustomNameVisible(true);

        applyApexAttributes(living, true);
        applyHyperHostileAI(living);

        if (living instanceof Mob mob) {
            mob.setPersistenceRequired();
            mob.setNoAi(true); // Frozen during 10-second spawn stun
        }

        level.addFreshEntity(living);
        ModNetwork.sendToTrackingChunk(level, pos,
                new SyncApexStatePacket(living.getId(), SyncApexStatePacket.STATE_SPAWN_STUN, SPAWN_STUN_TICKS, 0));
        return living;
    }

    private static void applyApexAttributes(LivingEntity living, boolean healToMax) {
        AttributeInstance maxHp = living.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null && maxHp.getModifier(APEX_HP_MOD) == null) {
            maxHp.addPermanentModifier(new AttributeModifier(APEX_HP_MOD, "Xotic Apex 2x HP", 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        if (healToMax) {
            living.setHealth(living.getMaxHealth());
        }

        AttributeInstance atk = living.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && atk.getModifier(APEX_ATK_MOD) == null) {
            atk.addPermanentModifier(new AttributeModifier(APEX_ATK_MOD, "Xotic Apex 2x ATK", 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }

        AttributeInstance follow = living.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null && follow.getModifier(APEX_FOLLOW_MOD) == null) {
            follow.addPermanentModifier(new AttributeModifier(APEX_FOLLOW_MOD, "Xotic Apex Follow", 28.0, AttributeModifier.Operation.ADDITION));
        }
    }

    private static void applyHyperHostileAI(LivingEntity living) {
        if (!(living instanceof Mob mob)) return;

        // Strip fleeing & panic behaviors so even passive mobs fight aggressively
        List<WrappedGoal> toRemove = new ArrayList<>();
        for (WrappedGoal wg : mob.goalSelector.getAvailableGoals()) {
            if (wg.getGoal() instanceof PanicGoal || wg.getGoal() instanceof AvoidEntityGoal<?>) {
                toRemove.add(wg);
            }
        }
        for (WrappedGoal wg : toRemove) {
            mob.goalSelector.removeGoal(wg.getGoal());
        }

        // Ensure passive mobs get an active melee attack goal
        if (mob instanceof PathfinderMob pm) {
            boolean hasMelee = pm.goalSelector.getAvailableGoals().stream()
                    .anyMatch(wg -> wg.getGoal() instanceof MeleeAttackGoal);
            if (!hasMelee) {
                pm.goalSelector.addGoal(1, new MeleeAttackGoal(pm, 1.35D, true));
            }
        }

        // Hyper-hostile targeting toward both players and ALL other living entities
        mob.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(mob, Player.class, false));
        mob.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(mob, LivingEntity.class, 10, true, false,
                target -> target != mob && !(target instanceof Player)));
    }

    /** Re-applies hyper-hostile AI & attributes after world/chunk reload. */
    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof LivingEntity living)) return;
        if (!living.getPersistentData().getBoolean(TAG_APEX)) return;

        applyApexAttributes(living, false);
        applyHyperHostileAI(living);
    }

    /** Drives 10-second spawn stun, passive-mob melee bite fallback, and 30-second knockout timer. */
    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity living = event.getEntity();
        if (living.level().isClientSide || !living.getPersistentData().getBoolean(TAG_APEX)) return;
        if (!(living.level() instanceof ServerLevel sl)) return;

        CompoundTag data = living.getPersistentData();

        // Phase 1: 10-second Spawn Stun
        int spawnStun = data.getInt(TAG_SPAWN_STUN);
        if (spawnStun > 0) {
            spawnStun--;
            data.putInt(TAG_SPAWN_STUN, spawnStun);
            living.setDeltaMovement(0, Math.min(0, living.getDeltaMovement().y), 0);
            if (living instanceof Mob mob) {
                mob.setNoAi(true);
                mob.setTarget(null);
            }
            if (spawnStun % 10 == 0) {
                ModNetwork.sendToTrackingChunk(sl, living.blockPosition(),
                        new SyncApexStatePacket(living.getId(), SyncApexStatePacket.STATE_SPAWN_STUN, spawnStun, 0));
            }
            if (spawnStun == 0) {
                if (living instanceof Mob mob) {
                    mob.setNoAi(false);
                }
                sl.playSound(null, living.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.9F, 1.2F);
                ModNetwork.sendToTrackingChunk(sl, living.blockPosition(),
                        new SyncApexStatePacket(living.getId(), SyncApexStatePacket.STATE_NONE, 0, 0));
            }
            return;
        }

        // Phase 3: 30-second Knockout Stun
        if (data.getBoolean(TAG_KNOCKED_OUT)) {
            int ko = data.getInt(TAG_KO_TICKS);
            int extracted = data.getInt(TAG_DNA_COUNT);
            ko--;
            data.putInt(TAG_KO_TICKS, ko);
            living.setHealth(1.0F);
            living.setDeltaMovement(0, Math.min(0, living.getDeltaMovement().y), 0);
            if (living instanceof Mob mob) {
                mob.setNoAi(true);
                mob.setTarget(null);
            }
            living.setInvulnerable(true);

            if (ko % 10 == 0) {
                ModNetwork.sendToTrackingChunk(sl, living.blockPosition(),
                        new SyncApexStatePacket(living.getId(), SyncApexStatePacket.STATE_KNOCKOUT, ko, extracted));
                // Server-side sparkle accent complementing client 3D spinning star halo
                double topY = living.getY() + living.getBbHeight() + 0.35;
                sl.sendParticles(ParticleTypes.WAX_ON, living.getX(), topY, living.getZ(), 2, 0.25, 0.05, 0.25, 0.01);
            }

            if (ko <= 0 || extracted >= DNA_DESPAWN_THRESHOLD) {
                despawnApexCleanly(sl, living);
            }
            return;
        }

        // Phase 2: Passive-mob melee fallback if the mob lacks ATTACK_DAMAGE attribute
        if (living instanceof Mob mob && mob.getAttribute(Attributes.ATTACK_DAMAGE) == null && mob.tickCount % 20 == 0) {
            LivingEntity tgt = mob.getTarget();
            if (tgt != null && tgt.isAlive() && mob.distanceToSqr(tgt) <= 4.5) {
                tgt.hurt(sl.damageSources().mobAttack(mob), 8.0F); // 2x baseline melee bite
            }
        }
    }

    /** Prevents damage/attacks during knockout & spawn stun; ensures 2x strength even on custom/ranged attacks. */
    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.getPersistentData().getBoolean(TAG_APEX)) {
            if (victim.getPersistentData().getBoolean(TAG_KNOCKED_OUT)) {
                event.setCanceled(true);
                return;
            }
            // Prevent knockback during 10s spawn stun
            if (victim.getPersistentData().getInt(TAG_SPAWN_STUN) > 0) {
                victim.setDeltaMovement(0, Math.min(0, victim.getDeltaMovement().y), 0);
            }
        }

        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof LivingEntity atkLiving && atkLiving.getPersistentData().getBoolean(TAG_APEX)) {
            if (atkLiving.getPersistentData().getInt(TAG_SPAWN_STUN) > 0
                    || atkLiving.getPersistentData().getBoolean(TAG_KNOCKED_OUT)) {
                event.setCanceled(true);
                return;
            }
            // If attacker lacks ATTACK_DAMAGE (e.g., projectile/passive mob), double its outgoing damage here
            if (atkLiving.getAttribute(Attributes.ATTACK_DAMAGE) == null) {
                event.setAmount(event.getAmount() * 2.0F);
            }
        }
    }

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity().getPersistentData().getBoolean(TAG_APEX)
                && event.getEntity().getPersistentData().getBoolean(TAG_KNOCKED_OUT)) {
            event.setCanceled(true);
        }
    }

    /** Reaching 0 HP cancels death and enters 30-second Knockout Stun for DNA extraction. */
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity living = event.getEntity();
        if (living.level().isClientSide || !living.getPersistentData().getBoolean(TAG_APEX)) return;

        CompoundTag data = living.getPersistentData();
        if (!data.getBoolean(TAG_KNOCKED_OUT)) {
            event.setCanceled(true);
            data.putBoolean(TAG_KNOCKED_OUT, true);
            data.putInt(TAG_KO_TICKS, KNOCKOUT_TICKS);
            living.setHealth(1.0F);
            living.setInvulnerable(true);
            if (living instanceof Mob mob) {
                mob.setNoAi(true);
                mob.setTarget(null);
            }
            if (living.level() instanceof ServerLevel sl) {
                sl.playSound(null, living.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.0F, 0.7F);
                ModNetwork.sendToTrackingChunk(sl, living.blockPosition(),
                        new SyncApexStatePacket(living.getId(), SyncApexStatePacket.STATE_KNOCKOUT, KNOCKOUT_TICKS, data.getInt(TAG_DNA_COUNT)));
            }
        }
    }

    /** Universal Glass Bottle DNA extraction on knocked-out Apex creatures (despawns at 15, hard cap 16). */
    @SubscribeEvent
    public void onInteractKnockout(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getTarget() instanceof LivingEntity living)) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        CompoundTag data = living.getPersistentData();
        if (!data.getBoolean(TAG_APEX) || !data.getBoolean(TAG_KNOCKED_OUT)) return;

        ItemStack held = player.getItemInHand(event.getHand());
        if (!held.is(Items.GLASS_BOTTLE)) return;

        event.setCanceled(true);

        synchronized (living) {
            int count = data.getInt(TAG_DNA_COUNT);
            // Atomic server-side hard cap of 16 bottles maximum
            if (count >= DNA_HARD_CAP || !living.isAlive()) {
                return;
            }
            count++;
            data.putInt(TAG_DNA_COUNT, count);

            if (!player.isCreative()) {
                held.shrink(1);
            }

            ItemStack dna = MobDnaBottleItem.createForEntity(new ItemStack(ModItems.DNA_BOTTLE.get()), living);
            if (!player.getInventory().add(dna)) {
                player.drop(dna, false);
            }

            ServerLevel sl = player.serverLevel();
            sl.playSound(null, living.blockPosition(), ModSounds.DNA_EXTRACT.get(), SoundSource.PLAYERS, 0.9F, 1.15F);
            sl.sendParticles(ParticleTypes.GLOW, living.getX(), living.getY() + living.getBbHeight() * 0.6, living.getZ(),
                    8, 0.3, 0.3, 0.3, 0.03);
            player.displayClientMessage(Component.literal("Extracted Mob DNA (" + count + "/" + DNA_DESPAWN_THRESHOLD + ")")
                    .withStyle(ChatFormatting.AQUA), true);

            if (count >= DNA_DESPAWN_THRESHOLD) {
                despawnApexCleanly(sl, living);
            } else {
                ModNetwork.sendToTrackingChunk(sl, living.blockPosition(),
                        new SyncApexStatePacket(living.getId(), SyncApexStatePacket.STATE_KNOCKOUT, data.getInt(TAG_KO_TICKS), count));
            }
        }
    }

    /** Apex creatures NEVER break blocks (mob griefing or explosions). */
    @SubscribeEvent
    public void onMobGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity() != null && event.getEntity().getPersistentData().getBoolean(TAG_APEX)) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public void onExplosionDetonate(ExplosionEvent.Detonate event) {
        Entity src = event.getExplosion().getDirectSourceEntity();
        LivingEntity indirect = event.getExplosion().getIndirectSourceEntity();
        if ((src != null && src.getPersistentData().getBoolean(TAG_APEX))
                || (indirect != null && indirect.getPersistentData().getBoolean(TAG_APEX))) {
            event.getAffectedBlocks().clear();
        }
    }

    /** Apex creatures NEVER drop items or XP. */
    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().getPersistentData().getBoolean(TAG_APEX)) {
            event.getDrops().clear();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onXpDrop(LivingExperienceDropEvent event) {
        if (event.getEntity().getPersistentData().getBoolean(TAG_APEX)) {
            event.setDroppedExperience(0);
            event.setCanceled(true);
        }
    }

    private static void despawnApexCleanly(ServerLevel level, LivingEntity living) {
        ModNetwork.sendToTrackingChunk(level, living.blockPosition(),
                new SyncApexStatePacket(living.getId(), SyncApexStatePacket.STATE_NONE, 0, 0));
        level.sendParticles(ParticleTypes.END_ROD, living.getX(), living.getY() + living.getBbHeight() * 0.5, living.getZ(),
                20, 0.5, 0.5, 0.5, 0.06);
        level.playSound(null, living.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.8F, 1.3F);
        living.discard();
    }
}
