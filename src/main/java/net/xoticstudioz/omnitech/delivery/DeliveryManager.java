package net.xoticstudioz.omnitech.delivery;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.data.XoticAccountsData;
import net.xoticstudioz.omnitech.data.XoticDeliveryData;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.economy.CuriosAtmHelper;
import net.xoticstudioz.omnitech.economy.EconomyEngine;
import net.xoticstudioz.omnitech.entity.XoticDroneEntity;
import net.xoticstudioz.omnitech.entity.XoticDronePackageEntity;
import net.xoticstudioz.omnitech.entity.XoticHelicopterCageEntity;
import net.xoticstudioz.omnitech.entity.XoticHelicopterContainerEntity;
import net.xoticstudioz.omnitech.entity.XoticHelicopterEntity;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.ClientToastPacket;
import net.xoticstudioz.omnitech.network.packet.DeliveryActionPacket;
import net.xoticstudioz.omnitech.network.packet.SyncAccountStatePacket;
import net.xoticstudioz.omnitech.registry.ModEntities;
import net.xoticstudioz.omnitech.registry.ModSounds;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Manages Overworld open-sky Drone & Heavy-Lift Helicopter deliveries:
 * - Overworld-only & open-sky validation at checkout
 * - 5-minute (6,000 ticks) visible horizon approach with chunk-unload SavedData persistence
 * - Helicopter build-height cruise (Y = 316) + winch-chain drop & retract
 * - Account-passcode unlock for Drone Package, Item Container (ground placement + Diamond+ pickaxe gate),
 *   and Apex Creature Cage (spawns 2x hyper-hostile Apex creatures via ApexCreatureManager).
 */
public class DeliveryManager {
    public static final double HELI_CRUISE_Y = 316.0;
    public static final double DRONE_HORIZON_DIST = 144.0;
    public static final double HELI_HORIZON_DIST = 176.0;

    public static void registerHandlers() {
        ModNetwork.deliveryHandler = DeliveryManager::handleDeliveryPacket;
        XoticDroneEntity.serverTickHook = DeliveryManager::tickDrone;
        XoticDronePackageEntity.serverTickHook = DeliveryManager::tickDronePackage;
        XoticHelicopterEntity.serverTickHook = DeliveryManager::tickHelicopter;
    }

    public static void handleDeliveryPacket(ServerPlayer player, DeliveryActionPacket msg) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        CompoundTag p = msg.payload;

        switch (msg.action) {
            case CHECKOUT_XOTICBAY -> handleXoticBayCheckout(player, server, p);
            case CHECKOUT_CREATURE -> handleCreatureCheckout(player, server, p);
            case UNLOCK_PASSCODE_ENTITY -> handlePasscodeUnlock(player, p);
        }
    }

    private static void handleXoticBayCheckout(ServerPlayer player, MinecraftServer server, CompoundTag p) {
        if (!player.level().dimension().equals(Level.OVERWORLD)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Overworld Only", "Drone & Helicopter deliveries only work in the Overworld."));
            return;
        }
        if (!CuriosAtmHelper.hasValidEquippedCard(player)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("ATM Card Required", "Equip your active ATM Card in Curios to checkout."));
            return;
        }

        String accountUser = p.getString("Account");
        XoticAccountsData accounts = XoticAccountsData.get(server);
        XoticAccountsData.XoticAccount acc = accounts.getAccount(accountUser);
        if (acc == null) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Sign In Required", "Sign into an Xotic Account before ordering."));
            return;
        }

        BlockPos targetPos = new BlockPos(p.getInt("X"), p.getInt("Y"), p.getInt("Z"));
        ServerLevel overworld = server.overworld();
        if (!hasOpenSky(overworld, targetPos)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Blocked Sky", "Target coordinates must have an unobstructed open sky."));
            return;
        }

        XoticServerCatalogData cat = XoticServerCatalogData.get(server);
        ListTag cartTag = p.getList("Cart", Tag.TAG_COMPOUND);
        if (cartTag.isEmpty()) return;

        List<ItemStack> droneItems = new ArrayList<>();
        List<ItemStack> heliItems = new ArrayList<>();
        long totalCost = 0L;
        StringBuilder summary = new StringBuilder();

        for (int i = 0; i < cartTag.size(); i++) {
            CompoundTag row = cartTag.getCompound(i);
            String entryId = row.getString("EntryId");
            int mult = Math.max(1, Math.min(64, row.getInt("Count")));
            XoticServerCatalogData.CatalogItemEntry entry = cat.getBuyEntries().stream()
                    .filter(e -> e.id.equals(entryId)).findFirst().orElse(null);
            if (entry == null) continue;

            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(entry.itemId));
            if (item == null || item == Items.AIR) continue;

            totalCost += entry.price * mult;
            int totalQty = entry.quantity * mult;
            List<ItemStack> bucket = "HELICOPTER_ITEM".equals(entry.deliveryTier) ? heliItems : droneItems;
            while (totalQty > 0) {
                int stackSize = Math.min(totalQty, item.getMaxStackSize());
                ItemStack st = new ItemStack(item, stackSize);
                if (!entry.itemNbt.isEmpty()) st.setTag(entry.itemNbt.copy());
                bucket.add(st);
                totalQty -= stackSize;
            }
            if (summary.length() > 0) summary.append(", ");
            summary.append(entry.quantity * mult).append("x ").append(new ItemStack(item).getHoverName().getString());
        }

        if (totalCost <= 0L || (droneItems.isEmpty() && heliItems.isEmpty())) return;

        XoticEconomyData eco = XoticEconomyData.get(server);
        if (!eco.deductCoins(player.getUUID(), totalCost, "XoticBay Order")) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Insufficient XZ", "Order requires " + totalCost + " XZ Coins."));
            return;
        }

        XoticDeliveryData deliveries = XoticDeliveryData.get(server);
        long gameDay = overworld.getDayTime() / 24000L;

        if (!droneItems.isEmpty()) {
            XoticDeliveryData.PendingDelivery d = new XoticDeliveryData.PendingDelivery();
            d.type = XoticDeliveryData.DeliveryType.DRONE_PACKAGE;
            d.buyerUuid = player.getUUID();
            d.accountUsername = acc.displayUsername;
            d.passcodeHash = acc.passwordHash;
            d.targetPos = targetPos;
            d.ticksRemaining = XoticDeliveryData.DEFAULT_FLIGHT_TICKS;
            d.items.addAll(droneItems);
            deliveries.addDelivery(d);
            spawnDeliveryDrone(overworld, d);
            recordAccountOrder(acc, d, summary.toString(), totalCost, gameDay);
        }

        if (!heliItems.isEmpty()) {
            XoticDeliveryData.PendingDelivery d = new XoticDeliveryData.PendingDelivery();
            d.type = XoticDeliveryData.DeliveryType.HELICOPTER_ITEM;
            d.buyerUuid = player.getUUID();
            d.accountUsername = acc.displayUsername;
            d.passcodeHash = acc.passwordHash;
            d.targetPos = targetPos;
            d.ticksRemaining = XoticDeliveryData.DEFAULT_FLIGHT_TICKS;
            d.items.addAll(heliItems);
            deliveries.addDelivery(d);
            spawnDeliveryHelicopter(overworld, d);
            recordAccountOrder(acc, d, summary.toString(), totalCost, gameDay);
        }

        accounts.setDirty();
        EconomyEngine.syncPlayerEconomy(player);
        ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
        ModNetwork.sendToPlayer(player, new ClientToastPacket("Order Dispatched!",
                "ETA 5:00 to [" + targetPos.getX() + ", " + targetPos.getY() + ", " + targetPos.getZ() + "]"));
    }

    private static void handleCreatureCheckout(ServerPlayer player, MinecraftServer server, CompoundTag p) {
        if (!player.level().dimension().equals(Level.OVERWORLD)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Overworld Only", "Creature Helicopter delivery works in the Overworld only."));
            return;
        }
        if (!CuriosAtmHelper.hasValidEquippedCard(player)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("ATM Card Required", "Equip your active ATM Card in Curios to buy creatures."));
            return;
        }

        String accountUser = p.getString("Account");
        XoticAccountsData accounts = XoticAccountsData.get(server);
        XoticAccountsData.XoticAccount acc = accounts.getAccount(accountUser);
        if (acc == null) return;

        BlockPos targetPos = new BlockPos(p.getInt("X"), p.getInt("Y"), p.getInt("Z"));
        ServerLevel overworld = server.overworld();
        if (!hasOpenSky(overworld, targetPos)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Blocked Sky", "Drop zone must have a clear open sky above."));
            return;
        }

        String entryId = p.getString("EntryId");
        int count = Math.max(1, Math.min(3, p.getInt("Count")));
        XoticServerCatalogData cat = XoticServerCatalogData.get(server);
        XoticServerCatalogData.CreatureCatalogEntry entry = cat.getCreatureEntries().stream()
                .filter(c -> c.id.equals(entryId)).findFirst().orElse(null);
        if (entry == null) return;

        long totalCost = entry.price * count;
        XoticEconomyData eco = XoticEconomyData.get(server);
        if (!eco.deductCoins(player.getUUID(), totalCost, "Creature Marketplace: " + entry.displayName)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Insufficient XZ", "Requires " + totalCost + " XZ Coins."));
            return;
        }

        XoticDeliveryData deliveries = XoticDeliveryData.get(server);
        XoticDeliveryData.PendingDelivery d = new XoticDeliveryData.PendingDelivery();
        d.type = XoticDeliveryData.DeliveryType.HELICOPTER_CREATURE;
        d.buyerUuid = player.getUUID();
        d.accountUsername = acc.displayUsername;
        d.passcodeHash = acc.passwordHash;
        d.targetPos = targetPos;
        d.ticksRemaining = XoticDeliveryData.DEFAULT_FLIGHT_TICKS;
        d.creatureEntityId = entry.entityTypeId;
        d.creatureCount = count;
        deliveries.addDelivery(d);
        spawnDeliveryHelicopter(overworld, d);

        recordAccountOrder(acc, d, count + "x " + entry.displayName, totalCost, overworld.getDayTime() / 24000L);
        accounts.setDirty();
        EconomyEngine.syncPlayerEconomy(player);
        ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
        ModNetwork.sendToPlayer(player, new ClientToastPacket("Helicopter Dispatched",
                "Apex Cage ETA 5:00 at [" + targetPos.getX() + ", " + targetPos.getY() + ", " + targetPos.getZ() + "]"));
    }

    private static void recordAccountOrder(XoticAccountsData.XoticAccount acc, XoticDeliveryData.PendingDelivery d,
                                           String summary, long cost, long day) {
        XoticAccountsData.OrderRecord rec = new XoticAccountsData.OrderRecord();
        rec.orderId = d.orderId;
        rec.summary = summary.length() > 72 ? summary.substring(0, 69) + "..." : summary;
        rec.totalCost = cost;
        rec.deliveryType = d.type.name();
        rec.status = "En Route (5:00)";
        rec.gameDay = day;
        rec.targetPos = d.targetPos;
        acc.orderHistory.add(0, rec);
        if (acc.orderHistory.size() > 30) {
            acc.orderHistory.subList(30, acc.orderHistory.size()).clear();
        }
    }

    public static boolean hasOpenSky(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(Level.OVERWORLD)) return false;
        BlockPos probe = new BlockPos(pos.getX(), Math.max(pos.getY(), level.getMinBuildHeight() + 1), pos.getZ());
        if (level.canSeeSky(probe) || level.canSeeSky(probe.above())) return true;
        int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
        return pos.getY() >= topY - 1;
    }

    private static void spawnDeliveryDrone(ServerLevel level, XoticDeliveryData.PendingDelivery d) {
        XoticDroneEntity drone = ModEntities.XOTIC_DRONE.get().create(level);
        if (drone == null) return;

        double angle = level.random.nextDouble() * Math.PI * 2.0;
        double sx = d.targetPos.getX() + 0.5 + Math.cos(angle) * DRONE_HORIZON_DIST;
        double sz = d.targetPos.getZ() + 0.5 + Math.sin(angle) * DRONE_HORIZON_DIST;
        double sy = Math.min(310.0, Math.max(d.targetPos.getY() + 55.0, 140.0));

        drone.orderId = d.orderId;
        drone.accountUsername = d.accountUsername;
        drone.passcodeHash = d.passcodeHash;
        drone.flightTicksRemaining = d.ticksRemaining;
        drone.totalFlightTicks = Math.max(1, d.ticksRemaining);
        drone.startPos = BlockPos.containing(sx, sy, sz);
        drone.setTargetPos(d.targetPos);
        drone.setCarryingPackage(true);
        drone.setPhase(0);
        drone.cargoItems.addAll(d.items);

        drone.moveTo(sx, sy, sz, (float) Math.toDegrees(Math.atan2(d.targetPos.getZ() - sz, d.targetPos.getX() - sx)) - 90.0F, 0.0F);
        level.addFreshEntity(drone);
        d.vehicleSpawned = true;
    }

    private static void spawnDeliveryHelicopter(ServerLevel level, XoticDeliveryData.PendingDelivery d) {
        XoticHelicopterEntity heli = ModEntities.XOTIC_HELICOPTER.get().create(level);
        if (heli == null) return;

        double angle = level.random.nextDouble() * Math.PI * 2.0;
        double sx = d.targetPos.getX() + 0.5 + Math.cos(angle) * HELI_HORIZON_DIST;
        double sz = d.targetPos.getZ() + 0.5 + Math.sin(angle) * HELI_HORIZON_DIST;

        heli.orderId = d.orderId;
        heli.accountUsername = d.accountUsername;
        heli.passcodeHash = d.passcodeHash;
        heli.flightTicksRemaining = d.ticksRemaining;
        heli.totalFlightTicks = Math.max(1, d.ticksRemaining);
        heli.startPos = BlockPos.containing(sx, HELI_CRUISE_Y, sz);
        heli.setTargetPos(d.targetPos);
        heli.setCarryingCargo(true);
        heli.setCreatureCage(d.type == XoticDeliveryData.DeliveryType.HELICOPTER_CREATURE);
        heli.setWinchLength(2.4F);
        heli.setPhase(0);
        heli.cargoItems.addAll(d.items);
        heli.creatureEntityId = d.creatureEntityId;
        heli.creatureCount = d.creatureCount;

        heli.moveTo(sx, HELI_CRUISE_Y, sz, (float) Math.toDegrees(Math.atan2(d.targetPos.getZ() - sz, d.targetPos.getX() - sx)) - 90.0F, 0.0F);
        level.addFreshEntity(heli);
        d.vehicleSpawned = true;
    }

    /** Chunk-unload-safe server ticker ensuring paid orders ALWAYS arrive even after relog/unload. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null || server.overworld() == null) return;

        ServerLevel overworld = server.overworld();
        XoticDeliveryData data = XoticDeliveryData.get(server);
        if (data.getPendingDeliveries().isEmpty()) return;

        boolean dirty = false;
        Iterator<XoticDeliveryData.PendingDelivery> it = data.getPendingDeliveries().iterator();
        while (it.hasNext()) {
            XoticDeliveryData.PendingDelivery d = it.next();
            if (d.ticksRemaining > 0) {
                d.ticksRemaining--;
                if (d.ticksRemaining % 100 == 0) dirty = true;
            } else if (overworld.isLoaded(d.targetPos)) {
                // Fallback direct completion if the flying vehicle was unloaded when timer hit 0
                BlockPos dropSpot = resolveSafeSurfaceSpot(overworld, d.targetPos);
                if (d.type == XoticDeliveryData.DeliveryType.DRONE_PACKAGE) {
                    spawnLandedPackage(overworld, dropSpot, d.accountUsername, d.passcodeHash, d.items);
                } else if (d.type == XoticDeliveryData.DeliveryType.HELICOPTER_ITEM) {
                    spawnLandedItemContainer(overworld, dropSpot, d.accountUsername, d.passcodeHash, d.items);
                } else {
                    spawnLandedCreatureCage(overworld, dropSpot, d.accountUsername, d.passcodeHash, d.creatureEntityId, d.creatureCount);
                }
                markOrderDelivered(server, d.accountUsername, d.orderId);
                it.remove();
                dirty = true;
            }
        }
        if (dirty) data.setDirty();
    }

    /** Drone flight sequence: 5-min Horizon Approach -> Descend -> Release Package -> Depart. */
    private static void tickDrone(XoticDroneEntity drone) {
        if (!(drone.level() instanceof ServerLevel sl) || sl.getServer() == null) return;
        BlockPos target = drone.getTargetPos();
        int phase = drone.getPhase();

        if (phase == 0) {
            drone.flightTicksRemaining = Math.max(0, drone.flightTicksRemaining - 1);
            double progress = 1.0 - (drone.flightTicksRemaining / (double) Math.max(1, drone.totalFlightTicks));
            progress = Mth.clamp(progress, 0.0, 1.0);
            double tx = Mth.lerp(progress, drone.startPos.getX() + 0.5, target.getX() + 0.5);
            double tz = Mth.lerp(progress, drone.startPos.getZ() + 0.5, target.getZ() + 0.5);
            double hoverY = Math.min(312.0, resolveSafeSurfaceSpot(sl, target).getY() + 14.0);
            double ty = Mth.lerp(progress, drone.startPos.getY(), hoverY);
            drone.setPos(tx, ty, tz);

            if (drone.tickCount % 6 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, drone.getX(), drone.getY() + 0.3, drone.getZ(), 2, 0.3, 0.1, 0.3, 0.01);
            }
            if (drone.flightTicksRemaining <= 0) {
                drone.setPhase(1);
            }
        } else if (phase == 1) {
            BlockPos surface = resolveSafeSurfaceSpot(sl, target);
            double desiredY = surface.getY() + 0.05;
            double nextY = Math.max(desiredY, drone.getY() - 0.16);
            drone.setPos(surface.getX() + 0.5, nextY, surface.getZ() + 0.5);
            sl.sendParticles(ParticleTypes.CLOUD, drone.getX(), drone.getY(), drone.getZ(), 1, 0.25, 0.05, 0.25, 0.01);
            if (nextY <= desiredY + 0.05) {
                drone.setCarryingPackage(false);
                spawnLandedPackage(sl, surface, drone.accountUsername, drone.passcodeHash, drone.cargoItems);
                XoticDeliveryData.get(sl.getServer()).removeDelivery(drone.orderId);
                markOrderDelivered(sl.getServer(), drone.accountUsername, drone.orderId);
                drone.setPhase(3);
            }
        } else {
            // Phase 3: Ascend & depart toward horizon
            drone.setPos(drone.getX() + 0.35, drone.getY() + 0.28, drone.getZ() + 0.25);
            if (drone.getY() > 315.0 || drone.distanceToSqr(target.getX(), target.getY(), target.getZ()) > 160.0 * 160.0) {
                drone.discard();
            }
        }
    }

    /** Drone Package hinged lid swing -> pop items -> vanish in cyan particles. */
    private static void tickDronePackage(XoticDronePackageEntity pkg) {
        if (!pkg.isOpening() || !(pkg.level() instanceof ServerLevel sl)) return;
        int t = pkg.getLidTicks() + 1;
        pkg.setLidTicks(t);
        if (t >= 18) {
            for (ItemStack stack : pkg.cargoItems) {
                ItemEntity ie = new ItemEntity(sl, pkg.getX(), pkg.getY() + 0.45, pkg.getZ(), stack.copy());
                ie.setDeltaMovement((sl.random.nextDouble() - 0.5) * 0.22, 0.28, (sl.random.nextDouble() - 0.5) * 0.22);
                sl.addFreshEntity(ie);
            }
            sl.sendParticles(ParticleTypes.GLOW, pkg.getX(), pkg.getY() + 0.4, pkg.getZ(), 24, 0.4, 0.4, 0.4, 0.06);
            sl.sendParticles(ParticleTypes.END_ROD, pkg.getX(), pkg.getY() + 0.4, pkg.getZ(), 12, 0.3, 0.3, 0.3, 0.05);
            pkg.discard();
        }
    }

    /** Heavy-Lift Helicopter sequence: Cruise strictly at Y = 316 -> Winch Chains Down -> Drop -> Winch Up -> Depart. */
    private static void tickHelicopter(XoticHelicopterEntity heli) {
        if (!(heli.level() instanceof ServerLevel sl) || sl.getServer() == null) return;
        BlockPos target = heli.getTargetPos();
        int phase = heli.getPhase();

        if (phase == 0) {
            heli.flightTicksRemaining = Math.max(0, heli.flightTicksRemaining - 1);
            double progress = 1.0 - (heli.flightTicksRemaining / (double) Math.max(1, heli.totalFlightTicks));
            progress = Mth.clamp(progress, 0.0, 1.0);
            double tx = Mth.lerp(progress, heli.startPos.getX() + 0.5, target.getX() + 0.5);
            double tz = Mth.lerp(progress, heli.startPos.getZ() + 0.5, target.getZ() + 0.5);
            heli.setPos(tx, HELI_CRUISE_Y, tz);

            if (heli.tickCount % 30 == 0) {
                sl.playSound(null, heli.blockPosition(), ModSounds.HELICOPTER_ROTOR.get(), SoundSource.AMBIENT, 1.6F, 1.0F);
            }
            if (heli.flightTicksRemaining <= 0) {
                heli.setPhase(1);
            }
        } else if (phase == 1) {
            // Hover strictly at build height Y = 316 and lower winch chains all the way to ground surface
            BlockPos surface = resolveSafeSurfaceSpot(sl, target);
            heli.setPos(surface.getX() + 0.5, HELI_CRUISE_Y, surface.getZ() + 0.5);
            float cargoHeight = heli.isCreatureCage() ? 1.52F : 0.58F;
            float neededLen = (float) Math.max(2.0, (HELI_CRUISE_Y + 0.6) - (surface.getY() + cargoHeight));
            float cur = heli.getWinchLength();
            float next = Math.min(neededLen, cur + 0.85F);
            heli.setWinchLength(next);

            if (next >= neededLen - 0.05F) {
                heli.setCarryingCargo(false);
                if (heli.isCreatureCage()) {
                    spawnLandedCreatureCage(sl, surface, heli.accountUsername, heli.passcodeHash, heli.creatureEntityId, heli.creatureCount);
                } else {
                    spawnLandedItemContainer(sl, surface, heli.accountUsername, heli.passcodeHash, heli.cargoItems);
                }
                XoticDeliveryData.get(sl.getServer()).removeDelivery(heli.orderId);
                markOrderDelivered(sl.getServer(), heli.accountUsername, heli.orderId);
                heli.setPhase(2);
            }
        } else if (phase == 2) {
            // Retract steel winch chains back up to the belly clamps
            float next = Math.max(0.0F, heli.getWinchLength() - 1.35F);
            heli.setWinchLength(next);
            if (next <= 0.05F) {
                heli.setPhase(3);
            }
        } else {
            // Depart at build height Y = 316 toward horizon
            heli.setPos(heli.getX() + 0.55, HELI_CRUISE_Y, heli.getZ() + 0.45);
            if (heli.distanceToSqr(target.getX(), HELI_CRUISE_Y, target.getZ()) > 200.0 * 200.0) {
                heli.discard();
            }
        }
    }

    private static BlockPos resolveSafeSurfaceSpot(ServerLevel level, BlockPos target) {
        int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.getX(), target.getZ());
        return new BlockPos(target.getX(), Math.max(target.getY(), topY), target.getZ());
    }

    private static void spawnLandedPackage(ServerLevel level, BlockPos pos, String account, String passHash, List<ItemStack> items) {
        XoticDronePackageEntity pkg = ModEntities.XOTIC_DRONE_PACKAGE.get().create(level);
        if (pkg == null) return;
        pkg.accountUsername = account;
        pkg.passcodeHash = passHash;
        for (ItemStack s : items) pkg.cargoItems.add(s.copy());
        pkg.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        level.addFreshEntity(pkg);
    }

    private static void spawnLandedItemContainer(ServerLevel level, BlockPos pos, String account, String passHash, List<ItemStack> items) {
        XoticHelicopterContainerEntity cont = ModEntities.XOTIC_HELICOPTER_CONTAINER.get().create(level);
        if (cont == null) return;
        cont.accountUsername = account;
        cont.passcodeHash = passHash;
        for (ItemStack s : items) cont.cargoItems.add(s.copy());
        cont.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        level.addFreshEntity(cont);
    }

    private static void spawnLandedCreatureCage(ServerLevel level, BlockPos pos, String account, String passHash,
                                                String creatureId, int count) {
        XoticHelicopterCageEntity cage = ModEntities.XOTIC_HELICOPTER_CAGE_LARGE.get().create(level);
        if (cage == null) return;
        cage.accountUsername = account;
        cage.passcodeHash = passHash;
        cage.creatureEntityId = creatureId;
        cage.creatureCount = Math.max(1, count);
        cage.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        level.addFreshEntity(cage);
    }

    private static void markOrderDelivered(MinecraftServer server, String accountUsername, String orderId) {
        XoticAccountsData accounts = XoticAccountsData.get(server);
        XoticAccountsData.XoticAccount acc = accounts.getAccount(accountUsername);
        if (acc == null) return;
        for (XoticAccountsData.OrderRecord rec : acc.orderHistory) {
            if (rec.orderId.equals(orderId)) {
                rec.status = "Delivered";
                accounts.setDirty();
                break;
            }
        }
    }

    /** Validates account passcode on Package, Item Container, or Creature Cage. */
    private static void handlePasscodeUnlock(ServerPlayer player, CompoundTag p) {
        int entityId = p.getInt("EntityId");
        String typed = p.getString("Passcode");
        String typedHash = XoticAccountsData.hashPassword(typed);

        ServerLevel level = player.serverLevel();
        Entity ent = level.getEntity(entityId);
        if (ent == null || player.distanceToSqr(ent) > 64.0) return;

        if (ent instanceof XoticDronePackageEntity pkg) {
            if (!typedHash.equals(pkg.passcodeHash)) {
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Access Denied", "Incorrect account passcode."));
                return;
            }
            pkg.setOpening(true);
            level.playSound(null, pkg.blockPosition(), ModSounds.PACKAGE_UNLOCK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Package Unlocked", "Opening delivery crate..."));
        } else if (ent instanceof XoticHelicopterContainerEntity cont) {
            if (!typedHash.equals(cont.passcodeHash)) {
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Access Denied", "Incorrect account passcode."));
                return;
            }
            deployItemContainerCargo(level, cont.blockPosition(), cont.cargoItems);
            level.playSound(null, cont.blockPosition(), ModSounds.PACKAGE_UNLOCK.get(), SoundSource.BLOCKS, 1.1F, 0.9F);
            level.sendParticles(ParticleTypes.GLOW, cont.getX(), cont.getY() + 0.8, cont.getZ(), 32, 0.8, 0.6, 0.8, 0.05);
            cont.discard();
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Container Deployed",
                    "Placeable blocks set on ground (mine with Diamond Pickaxe+)."));
        } else if (ent instanceof XoticHelicopterCageEntity cage) {
            if (!typedHash.equals(cage.passcodeHash)) {
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Access Denied", "Incorrect account passcode."));
                return;
            }
            BlockPos spawnOrigin = cage.blockPosition();
            level.playSound(null, spawnOrigin, ModSounds.PACKAGE_UNLOCK.get(), SoundSource.HOSTILE, 1.1F, 0.75F);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cage.getX(), cage.getY() + 1.0, cage.getZ(), 28, 0.9, 0.8, 0.9, 0.03);
            cage.discard();

            for (int i = 0; i < cage.creatureCount; i++) {
                ApexCreatureManager.spawnApexCreature(level, spawnOrigin.offset(i % 2, 0, i / 2), cage.creatureEntityId);
            }
            ModNetwork.sendToPlayer(player, new ClientToastPacket("APEX RELEASED!",
                    "10-second stun active — step back before combat begins!"));
        }
    }

    /**
     * Places any BlockItem stacks from a Heavy Item Container directly onto the ground
     * without overwriting existing structures, registering every placed block for Diamond+ harvest.
     */
    private static void deployItemContainerCargo(ServerLevel level, BlockPos origin, List<ItemStack> cargo) {
        XoticDeliveryData data = XoticDeliveryData.get(level.getServer());
        List<BlockPos> candidates = buildSpiralCandidates(origin, 4);
        int cursor = 0;

        for (ItemStack stack : cargo) {
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof BlockItem blockItem) {
                int remaining = stack.getCount();
                BlockState state = blockItem.getBlock().defaultBlockState();
                while (remaining > 0 && cursor < candidates.size()) {
                    BlockPos pos = findValidGroundPlacement(level, candidates.get(cursor++));
                    if (pos != null) {
                        level.setBlock(pos, state, 3);
                        data.markDiamondHarvestBlock(level, pos);
                        remaining--;
                    }
                }
                if (remaining > 0) {
                    ItemStack leftover = stack.copy();
                    leftover.setCount(remaining);
                    level.addFreshEntity(new ItemEntity(level, origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5, leftover));
                }
            } else {
                level.addFreshEntity(new ItemEntity(level, origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5, stack.copy()));
            }
        }
    }

    private static List<BlockPos> buildSpiralCandidates(BlockPos center, int radius) {
        List<BlockPos> list = new ArrayList<>();
        list.add(center);
        for (int r = 1; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r || Math.abs(dz) == r) {
                        list.add(center.offset(dx, 0, dz));
                    }
                }
            }
        }
        return list;
    }

    private static BlockPos findValidGroundPlacement(ServerLevel level, BlockPos probe) {
        for (int dy = -2; dy <= 3; dy++) {
            BlockPos p = probe.offset(0, dy, 0);
            BlockState at = level.getBlockState(p);
            BlockState below = level.getBlockState(p.below());
            if ((at.isAir() || at.canBeReplaced()) && at.getFluidState().isEmpty() && below.isSolid()) {
                return p;
            }
        }
        return null;
    }

    /** Diamond Pickaxe or higher verification (accepts Diamond, Netherite, and modded tiers >= Diamond). */
    public static boolean isDiamondOrHigherPickaxe(ItemStack stack) {
        if (stack.isEmpty()) return false;
        boolean isPickaxe = stack.canPerformAction(ToolActions.PICKAXE_DIG) || stack.is(ItemTags.PICKAXES);
        if (!isPickaxe) return false;
        if (stack.getItem() instanceof DiggerItem digger) {
            Tier tier = digger.getTier();
            if (tier == Tiers.DIAMOND || tier == Tiers.NETHERITE) return true;
            return !TierSortingRegistry.getTiersLowerThan(Tiers.DIAMOND).contains(tier);
        }
        return false;
    }

    @SubscribeEvent
    public void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!(event.getEntity().level() instanceof ServerLevel sl)) return;
        if (event.getEntity().isCreative()) return;
        BlockPos pos = event.getPosition().orElse(null);
        if (pos == null) return;

        if (XoticDeliveryData.get(sl.getServer()).isDiamondHarvestBlock(sl, pos)) {
            if (!isDiamondOrHigherPickaxe(event.getEntity().getMainHandItem())) {
                event.setNewSpeed(0.0F);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        BlockPos pos = event.getPos();
        XoticDeliveryData data = XoticDeliveryData.get(sl.getServer());
        if (!data.isDiamondHarvestBlock(sl, pos)) return;

        if (!event.getPlayer().isCreative() && !isDiamondOrHigherPickaxe(event.getPlayer().getMainHandItem())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(
                    Component.literal("Requires a Diamond Pickaxe or higher to collect container-deployed blocks.")
                            .withStyle(ChatFormatting.RED), true);
            return;
        }
        data.clearDiamondHarvestBlock(sl, pos);
    }
}
