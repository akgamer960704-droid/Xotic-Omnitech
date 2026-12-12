package net.xoticstudioz.omnitech.village;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.xoticstudioz.omnitech.block.XoticAtmBlock;
import net.xoticstudioz.omnitech.block.XoticComputerBlock;
import net.xoticstudioz.omnitech.block.XoticServerShopBlock;
import net.xoticstudioz.omnitech.blockentity.XoticAtmBlockEntity;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import net.xoticstudioz.omnitech.data.VillageAtmLockdownData;

import java.util.List;
import java.util.UUID;

/**
 * Handles ATM theft security:
 * - Spawns 2 hostile Enforcer Iron Golems (2x HP, 2x attack, 2x defense, 0 drops,
 *   teleport pursuit, and obsidian-breaking block breach AI) outside the kiosk.
 * - Turns natural Iron Golems in that village hostile (vanilla stats only).
 * - Permanently bans the thief from trading with villagers in that village only
 *   (angry particles, no villager melee attacks; other villages stay unaffected).
 */
public class VillageAtmSecurityManager {
    public static final String TAG_ENFORCER = "xotic_atm_enforcer";
    public static final String TAG_TARGET_THIEF = "xotic_target_thief";
    public static final String TAG_STUCK_TICKS = "xotic_enforcer_stuck";
    public static final String TAG_VILLAGE_ID = "xotic_village_id";

    private static final UUID ENFORCER_HP_MOD = UUID.fromString("a2d59d11-94b1-4b4e-83f4-7c90e21b0001");
    private static final UUID ENFORCER_ATK_MOD = UUID.fromString("a2d59d11-94b1-4b4e-83f4-7c90e21b0002");
    private static final UUID ENFORCER_FOLLOW_MOD = UUID.fromString("a2d59d11-94b1-4b4e-83f4-7c90e21b0003");

    public static void registerHooks() {
        ClientScreenHooks.onAtmBrokenByPlayer = VillageAtmSecurityManager::handleAtmBroken;
    }

    public static void handleAtmBroken(Player player, BlockPos atmPos) {
        if (player == null || player.isCreative() || player.isSpectator()) return;
        if (!(player.level() instanceof ServerLevel sl) || sl.getServer() == null) return;

        BlockEntity be = sl.getBlockEntity(atmPos);
        UUID villageId = null;
        if (be instanceof XoticAtmBlockEntity atmBe && atmBe.getVillageId() != null) {
            villageId = atmBe.getVillageId();
        }
        String dim = sl.dimension().location().toString();
        VillageAtmLockdownData lockdown = VillageAtmLockdownData.get(sl.getServer());
        if (villageId == null) {
            villageId = lockdown.registerVillageAtm(dim, atmPos);
        }
        lockdown.flagRobbery(villageId, dim, atmPos, player.getUUID());

        // Spawn 2 Enforcer Iron Golems right outside the ATM booth
        for (int i = 0; i < 2; i++) {
            BlockPos spawnPos = findExteriorSpawnPos(sl, atmPos, i);
            spawnEnforcerGolem(sl, spawnPos, player);
        }

        // Aggro natural village Iron Golems (standard vanilla stats) & tag local Villagers
        AABB villageBox = new AABB(atmPos).inflate(96.0);
        List<IronGolem> naturalGolems = sl.getEntitiesOfClass(IronGolem.class, villageBox,
                g -> !g.getPersistentData().getBoolean(TAG_ENFORCER));
        for (IronGolem g : naturalGolems) {
            g.setPersistentAngerTarget(player.getUUID());
            g.setRemainingPersistentAngerTime(24000);
            g.setTarget(player);
        }

        List<Villager> villagers = sl.getEntitiesOfClass(Villager.class, villageBox);
        for (Villager v : villagers) {
            if (!v.getPersistentData().hasUUID(TAG_VILLAGE_ID)) {
                v.getPersistentData().putUUID(TAG_VILLAGE_ID, villageId);
            }
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, v.getX(), v.getY() + 1.8, v.getZ(), 5, 0.3, 0.3, 0.3, 0.02);
        }

        sl.playSound(null, atmPos, SoundEvents.RAID_HORN.get(), SoundSource.HOSTILE, 1.5F, 0.85F);
        player.displayClientMessage(
                Component.literal("ATM SECURITY BREACH! 2 Enforcer Iron Golems deployed — this village has permanently banned you!")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
    }

    private static void spawnEnforcerGolem(ServerLevel level, BlockPos pos, Player thief) {
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        if (golem == null) return;

        golem.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        golem.setPlayerCreated(false);
        golem.setPersistenceRequired();
        golem.setCustomName(Component.literal("ATM Enforcer Golem").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        golem.setCustomNameVisible(true);

        golem.getPersistentData().putBoolean(TAG_ENFORCER, true);
        golem.getPersistentData().putUUID(TAG_TARGET_THIEF, thief.getUUID());

        // 2x Max Health (200 HP)
        AttributeInstance maxHp = golem.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            maxHp.addPermanentModifier(new AttributeModifier(ENFORCER_HP_MOD, "Xotic Enforcer 2x HP", 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        golem.setHealth(golem.getMaxHealth());

        // 2x Attack Damage
        AttributeInstance atk = golem.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null) {
            atk.addPermanentModifier(new AttributeModifier(ENFORCER_ATK_MOD, "Xotic Enforcer 2x ATK", 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }

        // Extended Follow Range
        AttributeInstance follow = golem.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.addPermanentModifier(new AttributeModifier(ENFORCER_FOLLOW_MOD, "Xotic Enforcer Follow", 48.0, AttributeModifier.Operation.ADDITION));
        }

        golem.setPersistentAngerTarget(thief.getUUID());
        golem.setRemainingPersistentAngerTime(Integer.MAX_VALUE / 2);
        golem.setTarget(thief);
        level.addFreshEntity(golem);
    }

    private static BlockPos findExteriorSpawnPos(ServerLevel level, BlockPos atmPos, int index) {
        int[][] offsets = new int[][]{
                {0, 3}, {0, -3}, {3, 0}, {-3, 0},
                {3, 3}, {-3, 3}, {3, -3}, {-3, -3},
                {0, 4}, {4, 0}, {-4, 0}, {0, -4}
        };
        for (int attempt = 0; attempt < offsets.length; attempt++) {
            int[] off = offsets[(attempt + index * 3) % offsets.length];
            BlockPos cand = atmPos.offset(off[0], 0, off[1]);
            for (int dy = -2; dy <= 3; dy++) {
                BlockPos p = cand.offset(0, dy, 0);
                if (level.getBlockState(p).isAir()
                        && level.getBlockState(p.above()).isAir()
                        && level.getBlockState(p.above(2)).isAir()
                        && !level.getBlockState(p.below()).isAir()) {
                    return p;
                }
            }
        }
        return atmPos.above(4);
    }

    /** Enforcer 2x Defense: halves all incoming damage. */
    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof IronGolem golem && golem.getPersistentData().getBoolean(TAG_ENFORCER)) {
            event.setAmount(event.getAmount() * 0.5F);
        }
    }

    /** Enforcer Zero Drops: no iron ingots, poppies, or XP. */
    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof IronGolem golem && golem.getPersistentData().getBoolean(TAG_ENFORCER)) {
            event.getDrops().clear();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onExperienceDrop(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof IronGolem golem && golem.getPersistentData().getBoolean(TAG_ENFORCER)) {
            event.setDroppedExperience(0);
            event.setCanceled(true);
        }
    }

    /** Enforcer relentless pursuit, teleportation, and Obsidian-breaking breach AI. */
    @SubscribeEvent
    public void onEnforcerTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof IronGolem golem)) return;
        if (golem.level().isClientSide || !golem.getPersistentData().getBoolean(TAG_ENFORCER)) return;
        if (!(golem.level() instanceof ServerLevel sl) || sl.getServer() == null) return;
        if (golem.tickCount % 10 != 0) return;

        if (!golem.getPersistentData().hasUUID(TAG_TARGET_THIEF)) return;
        UUID thiefUuid = golem.getPersistentData().getUUID(TAG_TARGET_THIEF);
        ServerPlayer thief = sl.getServer().getPlayerList().getPlayer(thiefUuid);
        if (thief == null || !thief.isAlive() || thief.isCreative() || thief.isSpectator()) return;
        if (thief.level() != sl) return;

        golem.setTarget(thief);
        golem.setPersistentAngerTarget(thiefUuid);
        golem.setRemainingPersistentAngerTime(24000);

        double distSqr = golem.distanceToSqr(thief);

        // 1. Teleport closer if thief flees far away or pillars/hides out of reach
        int stuck = golem.getPersistentData().getInt(TAG_STUCK_TICKS);
        if (distSqr > 20.0 * 20.0 || (distSqr > 5.0 * 5.0 && golem.getNavigation().isDone())) {
            stuck += 10;
        } else {
            stuck = Math.max(0, stuck - 5);
        }
        golem.getPersistentData().putInt(TAG_STUCK_TICKS, stuck);

        if (distSqr > 28.0 * 28.0 || stuck >= 80) {
            BlockPos tp = findTeleportSpotNear(sl, thief.blockPosition());
            if (tp != null) {
                golem.teleportTo(tp.getX() + 0.5, tp.getY(), tp.getZ() + 0.5);
                sl.playSound(null, tp, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.9F, 0.7F);
                sl.sendParticles(ParticleTypes.PORTAL, tp.getX() + 0.5, tp.getY() + 1.2, tp.getZ() + 0.5, 16, 0.5, 0.8, 0.5, 0.05);
                golem.getPersistentData().putInt(TAG_STUCK_TICKS, 0);
            }
        }

        // 2. Active Obsidian-Breaking Breach AI whenever blocks stand between golem & thief
        if (distSqr > 2.2 * 2.2 && distSqr < 22.0 * 22.0) {
            breachObstructionsToward(sl, golem, thief);
        }
    }

    private static void breachObstructionsToward(ServerLevel level, IronGolem golem, ServerPlayer thief) {
        Vec3 dir = thief.position().subtract(golem.position());
        double horizLen = Math.hypot(dir.x, dir.z);
        if (horizLen < 0.01) return;

        int stepX = (int) Math.round(dir.x / horizLen);
        int stepZ = (int) Math.round(dir.z / horizLen);
        BlockPos base = golem.blockPosition();
        int dyHint = dir.y > 1.5 ? 1 : (dir.y < -1.5 ? -1 : 0);

        boolean brokeAny = false;
        for (int dy = Math.min(0, dyHint); dy <= 2 + Math.max(0, dyHint); dy++) {
            BlockPos targetPos = base.offset(stepX, dy, stepZ);
            if (tryEnforcerBreakBlock(level, targetPos)) {
                brokeAny = true;
            }
        }
        // Also clear ceiling/floor directly above or below if player barricaded vertically
        if (!brokeAny && Math.abs(dir.y) > 2.0) {
            BlockPos vert = dir.y > 0 ? base.above(3) : base.below();
            tryEnforcerBreakBlock(level, vert);
        }
    }

    private static boolean tryEnforcerBreakBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getFluidState().isSource()) return false;
        // Respect truly unbreakable blocks (Bedrock, Barriers, End Portal Frames: destroySpeed < 0)
        if (state.getDestroySpeed(level, pos) < 0.0F) return false;
        // Protect Xotic system blocks so enforcers never smash the ATM/Computer/Server Shop
        Block b = state.getBlock();
        if (b instanceof XoticAtmBlock || b instanceof XoticServerShopBlock || b instanceof XoticComputerBlock) {
            return false;
        }

        // Smashes through ANY breakable fortification including Obsidian & Crying Obsidian
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0.12);
        level.playSound(null, pos, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 0.85F, 0.75F);
        level.destroyBlock(pos, true);
        return true;
    }

    private static BlockPos findTeleportSpotNear(ServerLevel level, BlockPos center) {
        for (int r = 3; r <= 6; r++) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos cand = center.relative(dir, r);
                for (int dy = -2; dy <= 2; dy++) {
                    BlockPos p = cand.offset(0, dy, 0);
                    if (level.getBlockState(p).isAir()
                            && level.getBlockState(p.above()).isAir()
                            && level.getBlockState(p.above(2)).isAir()
                            && !level.getBlockState(p.below()).isAir()) {
                        return p;
                    }
                }
            }
        }
        return center.above(1);
    }

    /** Permanently blocks trading with villagers in a robbed village (angry particles, no attacks). */
    @SubscribeEvent
    public void onVillagerInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide) return;
        if (!(event.getTarget() instanceof Villager villager)) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) return;
        if (player.isCreative()) return;

        ServerLevel sl = player.serverLevel();
        VillageAtmLockdownData lockdown = VillageAtmLockdownData.get(player.getServer());
        boolean banned = false;

        if (villager.getPersistentData().hasUUID(TAG_VILLAGE_ID)) {
            UUID vid = villager.getPersistentData().getUUID(TAG_VILLAGE_ID);
            banned = lockdown.isBannedInVillage(vid, player.getUUID());
        } else {
            banned = lockdown.isBannedNearPosition(sl.dimension().location().toString(), villager.blockPosition(), player.getUUID());
        }

        if (banned) {
            event.setCanceled(true);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    villager.getX(), villager.getY() + 1.85, villager.getZ(), 6, 0.3, 0.25, 0.3, 0.02);
            sl.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 1.0F);
            player.displayClientMessage(
                    Component.literal("This village refuses to trade with you after your ATM heist!")
                            .withStyle(ChatFormatting.RED), true);
        }
    }
}
