package net.xoticstudioz.omnitech.economy;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.data.NaturalCropTrackerData;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.item.XoticAtmCardItem;
import net.xoticstudioz.omnitech.item.XoticSmartphoneItem;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.ClientToastPacket;
import net.xoticstudioz.omnitech.network.packet.EconomyActionPacket;
import net.xoticstudioz.omnitech.network.packet.SyncCatalogPacket;
import net.xoticstudioz.omnitech.network.packet.SyncEconomyStatePacket;
import net.xoticstudioz.omnitech.registry.ModItems;
import net.xoticstudioz.omnitech.registry.ModSounds;
import top.theillusivec4.curios.api.event.CurioChangeEvent;
import top.theillusivec4.curios.api.event.CurioEquipEvent;

import java.util.UUID;

/**
 * Core XZ Coins economy engine:
 * - Mob Kill Bounties: Neutral +5, Passive +20, Hostile +50, Boss +1,000
 * - 100% Natural Mature Crop Harvest: +1 XZ Coin
 * - Single ATM Card enforcement & active serial revocation
 * - Player-to-Player Gifts, Loan Contracts, Verification & Strict Default Enforcement
 * - Guaranteed Wandering Trader Smartphone offer (64 Emeralds + 1,000 XZ Coins)
 */
public class EconomyEngine {
    public static final long PAYOUT_NEUTRAL = 5L;
    public static final long PAYOUT_PASSIVE = 20L;
    public static final long PAYOUT_HOSTILE = 50L;
    public static final long PAYOUT_BOSS = 1000L;
    public static final long PAYOUT_NATURAL_CROP = 1L;
    public static final long SMARTPHONE_TRADER_XZ_COST = 1000L;

    private static final TagKey<EntityType<?>> FORGE_BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("forge", "bosses"));

    private int serverTickCounter = 0;

    public static void registerHandlers() {
        ModNetwork.economyHandler = EconomyEngine::handleEconomyPacket;
    }

    public static void syncPlayerEconomy(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        XoticEconomyData eco = XoticEconomyData.get(player.getServer());
        ModNetwork.sendToPlayer(player, new SyncEconomyStatePacket(eco.buildPlayerSyncTag(player.getUUID())));
    }

    /** Classifies any vanilla or modded living entity into XZ Coin bounty tiers. */
    public static long classifyMobBounty(LivingEntity entity) {
        if (entity == null || entity instanceof Player) return 0L;
        if (entity.getPersistentData().getBoolean("xotic_atm_enforcer")) return 0L;
        if (entity.getPersistentData().getBoolean("xotic_container_apex")) return 0L;

        // 1. Bosses (+1,000 XZ)
        if (entity instanceof EnderDragon
                || entity instanceof WitherBoss
                || entity instanceof ElderGuardian
                || entity instanceof Warden
                || entity.getType().is(FORGE_BOSSES)) {
            return PAYOUT_BOSS;
        }
        // 2. Neutral Mobs (+5 XZ)
        if (entity instanceof NeutralMob
                || entity instanceof Spider
                || entity instanceof AbstractPiglin) {
            return PAYOUT_NEUTRAL;
        }
        // 3. Hostile Mobs (+50 XZ)
        if (entity instanceof Enemy) {
            return PAYOUT_HOSTILE;
        }
        // 4. Passive Mobs (+20 XZ)
        if (entity instanceof Animal
                || entity instanceof WaterAnimal
                || entity instanceof AmbientCreature
                || entity instanceof AbstractVillager) {
            return PAYOUT_PASSIVE;
        }
        return PAYOUT_NEUTRAL;
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        if (killer.getServer() == null) return;

        LivingEntity victim = event.getEntity();
        long payout = classifyMobBounty(victim);
        if (payout <= 0L) return;

        XoticEconomyData eco = XoticEconomyData.get(killer.getServer());
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(victim.getType());
        String entityId = key != null ? key.toString() : "unknown";
        String mobName = victim.getType().getDescription().getString();

        eco.addCoins(killer.getUUID(), payout, "Bounty: " + mobName);
        eco.recordBounty(killer.getUUID(), entityId, payout);
        checkAndSettleDefaultedLoans(killer.getServer(), killer.getUUID());
        syncPlayerEconomy(killer);
    }

    @SubscribeEvent
    public void onCropBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;

        BlockState state = event.getState();
        if (!(state.getBlock() instanceof CropBlock crop)) return;

        NaturalCropTrackerData tracker = NaturalCropTrackerData.get(sl);
        boolean boosted = tracker.isArtificiallyBoosted(sl, event.getPos());
        tracker.clearPosition(sl, event.getPos());

        if (!boosted && crop.isMaxAge(state) && !player.isCreative()) {
            XoticEconomyData eco = XoticEconomyData.get(sl.getServer());
            eco.addCoins(player.getUUID(), PAYOUT_NATURAL_CROP, "Natural Harvest: " + crop.getName().getString());
            checkAndSettleDefaultedLoans(sl.getServer(), player.getUUID());
            syncPlayerEconomy(player);
        }
    }

    @SubscribeEvent
    public void onItemPickup(EntityItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) return;
        ItemStack incoming = event.getItem().getItem();

        // Enforce 1 ATM Card per player limit across inventory + Curios
        if (incoming.getItem() instanceof XoticAtmCardItem) {
            if (CuriosAtmHelper.countTotalAtmCards(player) >= 1) {
                event.setCanceled(true);
                return;
            }
        }

        // Enforce Loan Default Slot Lock (only Hotbar Slot 1 / index 0 can receive items)
        XoticEconomyData eco = XoticEconomyData.get(player.getServer());
        if (!player.isCreative() && eco.isDefaultSlotLocked(player.getUUID())) {
            ItemStack slot0 = player.getInventory().getItem(0);
            boolean fitsSlot0 = slot0.isEmpty()
                    || (ItemStack.isSameItemSameTags(slot0, incoming) && slot0.getCount() < slot0.getMaxStackSize());
            if (!fitsSlot0) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onCurioEquip(CurioEquipEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) return;
        if (!player.isCreative() && XoticEconomyData.get(player.getServer()).isDefaultSlotLocked(player.getUUID())) {
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public void onCurioChange(CurioChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncPlayerEconomy(player);
        }
    }

    /** Injects guaranteed Xotic Smartphone trade (64 Emeralds + 1,000 XZ Coins) into every Wandering Trader. */
    @SubscribeEvent
    public void onWanderingTraderSpawn(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof WanderingTrader trader)) return;
        if (trader.getPersistentData().getBoolean("xotic_phone_offer_added")) return;

        ItemStack phone = new ItemStack(ModItems.XOTIC_SMARTPHONE.get());
        XoticSmartphoneItem.setBatteryTicks(phone, XoticSmartphoneItem.MAX_BATTERY_TICKS);
        phone.getOrCreateTag().putBoolean("TraderOffer", true);

        MerchantOffer offer = new MerchantOffer(
                new ItemStack(Items.EMERALD, 64),
                ItemStack.EMPTY,
                phone,
                1,
                25,
                0.0F
        );
        trader.getOffers().add(0, offer);
        trader.getPersistentData().putBoolean("xotic_phone_offer_added", true);
    }

    /** Validates Curios ATM Card + 1,000 XZ Coins when buying a Smartphone from a Wandering Trader. */
    @SubscribeEvent
    public void onWanderingTraderPurchase(TradeWithVillagerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) return;
        if (!(event.getAbstractVillager() instanceof WanderingTrader)) return;

        ItemStack result = event.getMerchantOffer().getResult();
        if (!(result.getItem() instanceof XoticSmartphoneItem)) return;

        XoticEconomyData eco = XoticEconomyData.get(player.getServer());
        boolean hasCard = CuriosAtmHelper.hasValidEquippedCard(player);
        boolean canAfford = eco.getBalance(player.getUUID()) >= SMARTPHONE_TRADER_XZ_COST;

        if (!hasCard || !canAfford) {
            // Undo the smartphone and refund the 64 emeralds cleanly
            removeOneSmartphone(player);
            ItemStack refund = new ItemStack(Items.EMERALD, 64);
            if (!player.getInventory().add(refund)) {
                player.drop(refund, false);
            }
            String msg = !hasCard
                    ? "Equip your ATM Card in the Curios slot to purchase the Xotic Smartphone (+1,000 XZ)."
                    : "Need 1,000 XZ Coins (plus 64 Emeralds) to purchase the Xotic Smartphone.";
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Purchase Blocked", msg));
            player.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.RED), false);
            return;
        }

        eco.deductCoins(player.getUUID(), SMARTPHONE_TRADER_XZ_COST, "Wandering Trader: Xotic Smartphone");
        syncPlayerEconomy(player);
        ModNetwork.sendToPlayer(player, new ClientToastPacket("Smartphone Purchased", "Paid 64 Emeralds + 1,000 XZ Coins."));
    }

    private static void removeOneSmartphone(ServerPlayer player) {
        if (player.containerMenu != null && player.containerMenu.getCarried().getItem() instanceof XoticSmartphoneItem) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            return;
        }
        for (int i = player.getInventory().getContainerSize() - 1; i >= 0; i--) {
            if (player.getInventory().getItem(i).getItem() instanceof XoticSmartphoneItem) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
                return;
            }
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncPlayerEconomy(player);
            if (player.getServer() != null
                    && XoticEconomyData.get(player.getServer()).isDefaultSlotLocked(player.getUUID())) {
                player.getInventory().selected = 0;
                player.displayClientMessage(
                        Component.literal("LOAN DEFAULT ACTIVE: All slots except Hotbar Slot 1 are locked until your debt + penalty is repaid.")
                                .withStyle(ChatFormatting.RED), false);
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        serverTickCounter++;
        if (serverTickCounter % 20 != 0) return;

        MinecraftServer server = event.getServer();
        if (server == null || server.overworld() == null) return;
        long currentDay = server.overworld().getDayTime() / 24000L;
        XoticEconomyData eco = XoticEconomyData.get(server);
        boolean changed = false;

        for (XoticEconomyData.LoanContract loan : eco.getLoans()) {
            if (loan.status == XoticEconomyData.LoanStatus.ACTIVE && currentDay >= loan.dueGameDay) {
                if (eco.deductCoins(loan.borrowerUuid, loan.totalDue, "Loan Auto-Repayment to " + loan.lenderName)) {
                    eco.addCoins(loan.lenderUuid, loan.totalDue, "Loan Repaid by " + loan.borrowerName);
                    loan.status = XoticEconomyData.LoanStatus.PAID;
                    notifyPlayer(server, loan.borrowerUuid, "Loan Settled",
                            "Auto-deducted " + loan.totalDue + " XZ to repay " + loan.lenderName + ".");
                    notifyPlayer(server, loan.lenderUuid, "Loan Repaid",
                            loan.borrowerName + " repaid " + loan.totalDue + " XZ.");
                    changed = true;
                } else {
                    loan.status = XoticEconomyData.LoanStatus.DEFAULTED;
                    changed = true;
                    if (loan.strictEnforcement) {
                        eco.setDefaultSlotLocked(loan.borrowerUuid, true);
                        ServerPlayer borrower = server.getPlayerList().getPlayer(loan.borrowerUuid);
                        if (borrower != null && borrower.isAlive()) {
                            borrower.displayClientMessage(
                                    Component.literal("LOAN DEFAULTED! Balance short of " + loan.totalDue
                                            + " XZ. Strict Enforcement triggered!").withStyle(ChatFormatting.DARK_RED), false);
                            borrower.kill();
                        }
                    }
                    notifyPlayer(server, loan.lenderUuid, "Loan Defaulted",
                            loan.borrowerName + " defaulted on " + loan.totalDue + " XZ.");
                }
            }
        }

        if (changed) {
            eco.setDirty();
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                syncPlayerEconomy(sp);
            }
        }
    }

    /** Automatically collects defaulted loan + penalty once borrower earns enough XZ Coins and unlocks slots. */
    public static void checkAndSettleDefaultedLoans(MinecraftServer server, UUID borrowerId) {
        if (server == null) return;
        XoticEconomyData eco = XoticEconomyData.get(server);
        boolean settledAny = false;

        for (XoticEconomyData.LoanContract loan : eco.getLoans()) {
            if (loan.status == XoticEconomyData.LoanStatus.DEFAULTED && loan.borrowerUuid.equals(borrowerId)) {
                long owedWithPenalty = loan.getDefaultTotalWithPenalty();
                if (eco.deductCoins(borrowerId, owedWithPenalty, "Default Loan + Penalty to " + loan.lenderName)) {
                    eco.addCoins(loan.lenderUuid, owedWithPenalty, "Default Loan Recovered from " + loan.borrowerName);
                    loan.status = XoticEconomyData.LoanStatus.PAID;
                    settledAny = true;
                    notifyPlayer(server, borrowerId, "Debt Cleared!",
                            "Collected " + owedWithPenalty + " XZ. Your slots are now unlocked.");
                    notifyPlayer(server, loan.lenderUuid, "Default Recovered",
                            "Collected " + owedWithPenalty + " XZ (incl. penalty) from " + loan.borrowerName + ".");
                }
            }
        }

        if (settledAny) {
            boolean stillLocked = eco.getLoans().stream().anyMatch(l ->
                    l.borrowerUuid.equals(borrowerId)
                            && l.status == XoticEconomyData.LoanStatus.DEFAULTED
                            && l.strictEnforcement);
            eco.setDefaultSlotLocked(borrowerId, stillLocked);
            eco.setDirty();
            ServerPlayer sp = server.getPlayerList().getPlayer(borrowerId);
            if (sp != null) syncPlayerEconomy(sp);
        }
    }

    private static void notifyPlayer(MinecraftServer server, UUID id, String title, String msg) {
        ServerPlayer sp = server.getPlayerList().getPlayer(id);
        if (sp != null) {
            ModNetwork.sendToPlayer(sp, new ClientToastPacket(title, msg));
            sp.displayClientMessage(Component.literal("[" + title + "] " + msg).withStyle(ChatFormatting.AQUA), false);
            syncPlayerEconomy(sp);
        }
    }

    /** Central handler for all EconomyActionPacket requests from ATM, Card Menu, XoticBank, and XTrade. */
    public static void handleEconomyPacket(ServerPlayer player, EconomyActionPacket msg) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        XoticEconomyData eco = XoticEconomyData.get(server);
        CompoundTag p = msg.payload;

        switch (msg.action) {
            case ISSUE_OR_REPLACE_CARD -> {
                // Revoke previous serial and remove any old card copies owned by this player
                CuriosAtmHelper.removeOwnedCardsFromPlayer(player);
                String newSerial = eco.issueNewCardSerial(player.getUUID());
                ItemStack card = new ItemStack(ModItems.XOTIC_ATM_CARD.get());
                XoticAtmCardItem.bindToPlayer(card, player.getUUID(), player.getGameProfile().getName(), newSerial);
                if (!player.getInventory().add(card)) {
                    player.drop(card, false);
                }
                player.serverLevel().playSound(null, player.blockPosition(), ModSounds.ATM_BEEP.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
                ModNetwork.sendToPlayer(player, new ClientToastPacket("ATM Card Issued",
                        "Registered atm_card(" + player.getGameProfile().getName() + ") #" + newSerial));
                syncPlayerEconomy(player);
            }
            case ATM_SELL_ITEM -> {
                if (!CuriosAtmHelper.hasValidEquippedCard(player)) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("ATM Card Required",
                            "Equip your active ATM Card in the Curios slot to sell items."));
                    return;
                }
                String entryId = p.getString("EntryId");
                XoticServerCatalogData cat = XoticServerCatalogData.get(server);
                XoticServerCatalogData.CatalogItemEntry entry = cat.getSellEntries().stream()
                        .filter(e -> e.id.equals(entryId)).findFirst().orElse(null);
                if (entry == null) return;

                Item targetItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(entry.itemId));
                if (targetItem == null || targetItem == Items.AIR) return;

                int available = countItemInInventory(player, targetItem);
                if (available < entry.quantity) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Insufficient Items",
                            "Need " + entry.quantity + "x " + new ItemStack(targetItem).getHoverName().getString()));
                    return;
                }
                consumeItemFromInventory(player, targetItem, entry.quantity);
                eco.addCoins(player.getUUID(), entry.price, "ATM Sale: " + entry.quantity + "x " + entry.itemId);
                checkAndSettleDefaultedLoans(server, player.getUUID());
                player.serverLevel().playSound(null, player.blockPosition(), ModSounds.ATM_BEEP.get(), SoundSource.BLOCKS, 0.7F, 1.25F);
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Sold!", "+" + entry.price + " XZ Coins credited."));
                syncPlayerEconomy(player);
            }
            case SEND_GIFT -> {
                // Must be holding own active ATM Card in hand
                ItemStack held = findValidHeldCard(player);
                if (held.isEmpty()) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Card Required",
                            "Hold your active ATM Card in hand to send a Gift."));
                    return;
                }
                if (!p.hasUUID("Target")) return;
                UUID targetId = p.getUUID("Target");
                long amount = p.getLong("Amount");
                if (amount <= 0 || targetId.equals(player.getUUID())) return;

                ServerPlayer target = server.getPlayerList().getPlayer(targetId);
                if (target == null) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Gift Failed", "Target player is offline."));
                    return;
                }
                if (!eco.deductCoins(player.getUUID(), amount, "Gift to " + target.getGameProfile().getName())) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Insufficient Balance", "You do not have " + amount + " XZ Coins."));
                    return;
                }
                eco.addCoins(targetId, amount, "Gift from " + player.getGameProfile().getName());
                checkAndSettleDefaultedLoans(server, targetId);
                notifyPlayer(server, player.getUUID(), "Gift Sent", "Sent " + amount + " XZ to " + target.getGameProfile().getName());
                notifyPlayer(server, targetId, "Gift Received", player.getGameProfile().getName() + " gifted you " + amount + " XZ!");
            }
            case PROPOSE_LOAN -> {
                ItemStack held = findValidHeldCard(player);
                if (held.isEmpty()) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Card Required",
                            "Hold your active ATM Card in hand to issue a Loan."));
                    return;
                }
                if (!p.hasUUID("Target")) return;
                UUID targetId = p.getUUID("Target");
                ServerPlayer borrower = server.getPlayerList().getPlayer(targetId);
                if (borrower == null || targetId.equals(player.getUUID())) return;

                long principal = Math.max(1L, p.getLong("Principal"));
                int days = Math.max(1, Math.min(365, p.getInt("Days")));
                int interest = Math.max(0, Math.min(200, p.getInt("Interest")));
                int penalty = Math.max(0, Math.min(200, p.getInt("Penalty")));
                boolean strict = p.getBoolean("Strict");

                if (eco.getBalance(player.getUUID()) < principal) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Insufficient Funds", "Not enough XZ Coins to lend " + principal + " XZ."));
                    return;
                }

                XoticEconomyData.LoanContract loan = new XoticEconomyData.LoanContract();
                loan.lenderUuid = player.getUUID();
                loan.lenderName = player.getGameProfile().getName();
                loan.borrowerUuid = borrower.getUUID();
                loan.borrowerName = borrower.getGameProfile().getName();
                loan.principal = principal;
                loan.interestPct = interest;
                loan.penaltyPct = penalty;
                loan.durationDays = days;
                loan.totalDue = principal + Math.round(principal * (interest / 100.0));
                loan.dueGameDay = (server.overworld().getDayTime() / 24000L) + days;
                loan.strictEnforcement = strict;
                loan.status = XoticEconomyData.LoanStatus.PENDING_APPROVAL;
                eco.addLoan(loan);

                // Send clear readable contract breakdown with clickable [CONFIRM] / [DECLINE] buttons
                borrower.displayClientMessage(Component.literal("======== XOTIC LOAN OFFER ========").withStyle(ChatFormatting.AQUA), false);
                borrower.displayClientMessage(Component.literal("Lender: " + loan.lenderName
                        + " | Principal: " + loan.principal + " XZ").withStyle(ChatFormatting.WHITE), false);
                borrower.displayClientMessage(Component.literal("Interest: " + loan.interestPct + "% -> Total Due: " + loan.totalDue + " XZ"
                        + " (Due Day " + loan.dueGameDay + " / +" + days + " days)").withStyle(ChatFormatting.YELLOW), false);
                borrower.displayClientMessage(Component.literal("Default Penalty: +" + loan.penaltyPct + "% (" + loan.getDefaultTotalWithPenalty() + " XZ)"
                        + " | Strict Enforcement: " + (loan.strictEnforcement ? "ON (Death + Slot Lock)" : "OFF")).withStyle(ChatFormatting.RED), false);

                MutableComponent confirmBtn = Component.literal(" [CONFIRM LOAN] ")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xoticloan accept " + loan.loanId)));
                MutableComponent declineBtn = Component.literal(" [DECLINE] ")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.RED).withBold(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/xoticloan decline " + loan.loanId)));
                borrower.displayClientMessage(confirmBtn.append(Component.literal("  ")).append(declineBtn), false);

                syncPlayerEconomy(player);
                syncPlayerEconomy(borrower);
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Loan Sent", "Awaiting confirmation from " + loan.borrowerName));
            }
            case CONFIRM_LOAN -> confirmLoan(player, p.getString("LoanId"));
            case DECLINE_LOAN -> declineLoan(player, p.getString("LoanId"));
            case REPAY_LOAN -> {
                XoticEconomyData.LoanContract loan = eco.findLoan(p.getString("LoanId"));
                if (loan == null || !loan.borrowerUuid.equals(player.getUUID())) return;
                if (loan.status != XoticEconomyData.LoanStatus.ACTIVE && loan.status != XoticEconomyData.LoanStatus.DEFAULTED) return;

                long amountDue = loan.status == XoticEconomyData.LoanStatus.DEFAULTED
                        ? loan.getDefaultTotalWithPenalty() : loan.totalDue;
                if (!eco.deductCoins(player.getUUID(), amountDue, "Early Loan Repayment to " + loan.lenderName)) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Repayment Failed", "Need " + amountDue + " XZ Coins."));
                    return;
                }
                eco.addCoins(loan.lenderUuid, amountDue, "Loan Repaid by " + loan.borrowerName);
                loan.status = XoticEconomyData.LoanStatus.PAID;
                boolean stillLocked = eco.getLoans().stream().anyMatch(l ->
                        l.borrowerUuid.equals(player.getUUID())
                                && l.status == XoticEconomyData.LoanStatus.DEFAULTED
                                && l.strictEnforcement);
                eco.setDefaultSlotLocked(player.getUUID(), stillLocked);
                eco.setDirty();
                notifyPlayer(server, player.getUUID(), "Loan Repaid", "Paid " + amountDue + " XZ to " + loan.lenderName + ".");
                notifyPlayer(server, loan.lenderUuid, "Loan Repaid", loan.borrowerName + " repaid " + amountDue + " XZ.");
            }
            case XTRADE_LIST_HELD -> {
                ItemStack held = player.getMainHandItem();
                long price = Math.max(1L, p.getLong("Price"));
                if (held.isEmpty() || held.getItem() instanceof XoticAtmCardItem) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("XTrade", "Hold an item to list on XTrade."));
                    return;
                }
                XoticEconomyData.XTradeListing listing = new XoticEconomyData.XTradeListing();
                listing.sellerUuid = player.getUUID();
                listing.sellerName = player.getGameProfile().getName();
                listing.stack = held.copy();
                listing.price = price;
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                eco.addXTradeListing(listing);
                ModNetwork.sendToAll(new SyncCatalogPacket(XoticServerCatalogData.get(server).toSyncTag(), eco.getXTradeListings()));
                ModNetwork.sendToPlayer(player, new ClientToastPacket("XTrade Listed", "Listed item for " + price + " XZ."));
            }
            case XTRADE_BUY -> {
                if (!CuriosAtmHelper.hasValidEquippedCard(player)) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("ATM Card Required", "Equip ATM Card in Curios to buy on XTrade."));
                    return;
                }
                String listingId = p.getString("ListingId");
                XoticEconomyData.XTradeListing target = eco.getXTradeListings().stream()
                        .filter(x -> x.listingId.equals(listingId)).findFirst().orElse(null);
                if (target == null) return;
                if (!eco.deductCoins(player.getUUID(), target.price, "XTrade Purchase from " + target.sellerName)) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Insufficient XZ", "Need " + target.price + " XZ."));
                    return;
                }
                eco.removeXTradeListing(listingId);
                eco.addCoins(target.sellerUuid, target.price, "XTrade Sale to " + player.getGameProfile().getName());
                if (!player.getInventory().add(target.stack.copy())) {
                    player.drop(target.stack.copy(), false);
                }
                ModNetwork.sendToAll(new SyncCatalogPacket(XoticServerCatalogData.get(server).toSyncTag(), eco.getXTradeListings()));
                syncPlayerEconomy(player);
                notifyPlayer(server, target.sellerUuid, "XTrade Sold!", player.getGameProfile().getName() + " bought your item for " + target.price + " XZ.");
            }
        }
    }

    public static boolean confirmLoan(ServerPlayer borrower, String loanId) {
        if (borrower == null || borrower.getServer() == null) return false;
        MinecraftServer server = borrower.getServer();
        XoticEconomyData eco = XoticEconomyData.get(server);
        XoticEconomyData.LoanContract loan = eco.findLoan(loanId);
        if (loan == null || !loan.borrowerUuid.equals(borrower.getUUID())
                || loan.status != XoticEconomyData.LoanStatus.PENDING_APPROVAL) {
            return false;
        }
        if (!eco.deductCoins(loan.lenderUuid, loan.principal, "Loan Issued to " + loan.borrowerName)) {
            loan.status = XoticEconomyData.LoanStatus.PAID;
            eco.removeLoan(loan.loanId);
            notifyPlayer(server, borrower.getUUID(), "Loan Cancelled", "Lender no longer has sufficient XZ Coins.");
            return false;
        }
        eco.addCoins(borrower.getUUID(), loan.principal, "Loan Received from " + loan.lenderName);
        loan.dueGameDay = (server.overworld().getDayTime() / 24000L) + loan.durationDays;
        loan.status = XoticEconomyData.LoanStatus.ACTIVE;
        eco.setDirty();
        notifyPlayer(server, borrower.getUUID(), "Loan Activated",
                "Received " + loan.principal + " XZ. Total due: " + loan.totalDue + " XZ on Day " + loan.dueGameDay + ".");
        notifyPlayer(server, loan.lenderUuid, "Loan Accepted",
                loan.borrowerName + " accepted your " + loan.principal + " XZ loan.");
        return true;
    }

    public static boolean declineLoan(ServerPlayer borrower, String loanId) {
        if (borrower == null || borrower.getServer() == null) return false;
        MinecraftServer server = borrower.getServer();
        XoticEconomyData eco = XoticEconomyData.get(server);
        XoticEconomyData.LoanContract loan = eco.findLoan(loanId);
        if (loan == null || !loan.borrowerUuid.equals(borrower.getUUID())
                || loan.status != XoticEconomyData.LoanStatus.PENDING_APPROVAL) {
            return false;
        }
        eco.removeLoan(loanId);
        notifyPlayer(server, borrower.getUUID(), "Loan Declined", "Declined loan offer from " + loan.lenderName + ".");
        notifyPlayer(server, loan.lenderUuid, "Loan Declined", loan.borrowerName + " declined your loan offer.");
        return true;
    }

    private static ItemStack findValidHeldCard(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (CuriosAtmHelper.isValidActiveCard(player, main)) return main;
        ItemStack off = player.getOffhandItem();
        if (CuriosAtmHelper.isValidActiveCard(player, off)) return off;
        return ItemStack.EMPTY;
    }

    private static int countItemInInventory(Player player, Item item) {
        int count = 0;
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            ItemStack s = player.getInventory().items.get(i);
            if (s.is(item)) count += s.getCount();
        }
        return count;
    }

    private static void consumeItemFromInventory(Player player, Item item, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().items.size() && remaining > 0; i++) {
            ItemStack s = player.getInventory().items.get(i);
            if (s.is(item)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
    }
}
