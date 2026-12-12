package net.xoticstudioz.omnitech.nexus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.blockentity.XoticComputerBlockEntity;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import net.xoticstudioz.omnitech.data.XoticAccountsData;
import net.xoticstudioz.omnitech.item.XoticRemoteItem;
import net.xoticstudioz.omnitech.menu.XoticNexusSlotMenu;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.ClientToastPacket;
import net.xoticstudioz.omnitech.network.packet.NexusActionPacket;
import net.xoticstudioz.omnitech.network.packet.SyncAccountStatePacket;
import net.xoticstudioz.omnitech.network.packet.SyncNexusOpenPacket;

/**
 * Dual-Mode Nexus Connect server engine (20-block total cap per Xotic Account):
 * - Option 1 (Virtual Machine UI Slot): Drops any BlockItem into XoticNexusSlotMenu;
 *   server physically places and ticks that block in the chunk-loaded hidden
 *   xotic_omnitech:nexus_chamber void dimension.
 * - Option 2 (Remote World Link): Shift+Right-Click any world block with The Remote,
 *   then Right-Click a Xotic Computer to link externally wired/multiblock machines.
 */
public final class NexusConnectManager {
    private NexusConnectManager() {}

    public static void registerHandlers() {
        ModNetwork.nexusHandler = NexusConnectManager::handleNexusPacket;
        XoticNexusSlotMenu.onSlotChangedServerHook = NexusConnectManager::handleVirtualSlotChanged;
        ClientScreenHooks.onRemoteWorldLink = NexusConnectManager::handleRemoteLinkToComputer;
    }

    /** Handles Right-Clicking an Xotic Computer while holding a primed The Remote (xotic_remote). */
    public static void handleRemoteLinkToComputer(Player player, BlockPos computerPos) {
        if (!(player instanceof ServerPlayer sp) || sp.getServer() == null) return;
        ServerLevel level = sp.serverLevel();
        ItemStack stack = findPrimedRemote(sp);
        if (stack.isEmpty() || !stack.hasTag()) return;

        BlockEntity be = level.getBlockEntity(computerPos);
        if (!(be instanceof XoticComputerBlockEntity comp)) return;
        String accountUser = comp.getLoggedInUser();
        if (accountUser.isEmpty()) {
            sp.displayClientMessage(Component.literal("Log into an Xotic Account on this Computer first before linking with The Remote.")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        XoticAccountsData accounts = XoticAccountsData.get(sp.getServer());
        XoticAccountsData.XoticAccount acc = accounts.getAccount(accountUser);
        if (acc == null) return;

        if (acc.nexusEntries.size() >= XoticAccountsData.MAX_NEXUS_BLOCKS) {
            sp.displayClientMessage(Component.literal("Nexus Connect limit reached (" + XoticAccountsData.MAX_NEXUS_BLOCKS + "/20 blocks).")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        CompoundTag tag = stack.getTag();
        BlockPos linkedPos = BlockPos.of(tag.getLong(XoticRemoteItem.TAG_LINKED_POS));
        String linkedDim = tag.getString(XoticRemoteItem.TAG_LINKED_DIM);
        String linkedName = tag.getString(XoticRemoteItem.TAG_LINKED_NAME);

        // Prevent duplicate link of the exact same world block
        boolean duplicate = acc.nexusEntries.stream().anyMatch(e ->
                e.mode == XoticAccountsData.NexusMode.WORLD_LINK
                        && e.dimension.equals(linkedDim)
                        && e.pos.equals(linkedPos));
        if (duplicate) {
            sp.displayClientMessage(Component.literal(linkedName + " is already linked in Nexus Connect.").withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        XoticAccountsData.NexusEntry entry = new XoticAccountsData.NexusEntry();
        entry.label = linkedName.isEmpty() ? "World Machine" : linkedName;
        entry.iconId = "world_link";
        entry.mode = XoticAccountsData.NexusMode.WORLD_LINK;
        entry.dimension = linkedDim;
        entry.pos = linkedPos;
        acc.addNexusEntry(entry);
        accounts.setDirty();

        // Clear stored link from Remote after successful binding
        tag.remove(XoticRemoteItem.TAG_LINKED_POS);
        tag.remove(XoticRemoteItem.TAG_LINKED_DIM);
        tag.remove(XoticRemoteItem.TAG_LINKED_NAME);

        ModNetwork.sendToPlayer(sp, new SyncAccountStatePacket(acc.toClientSafeNbt()));
        ModNetwork.sendToPlayer(sp, new ClientToastPacket("Nexus World Linked",
                entry.label + " added (" + acc.nexusEntries.size() + "/20)."));
        sp.displayClientMessage(Component.literal("Linked " + entry.label + " to " + acc.displayUsername
                + " (" + acc.nexusEntries.size() + "/20).").withStyle(ChatFormatting.AQUA), true);
    }

    private static ItemStack findPrimedRemote(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof XoticRemoteItem && main.hasTag() && main.getTag().contains(XoticRemoteItem.TAG_LINKED_POS)) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof XoticRemoteItem && off.hasTag() && off.getTag().contains(XoticRemoteItem.TAG_LINKED_POS)) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    /** Handles NexusActionPacket requests from Desktop Computer & Smartphone Nexus Mobile. */
    public static void handleNexusPacket(ServerPlayer player, NexusActionPacket msg) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        CompoundTag p = msg.payload;
        String username = p.getString("Account");
        XoticAccountsData store = XoticAccountsData.get(server);
        XoticAccountsData.XoticAccount acc = store.getAccount(username);

        switch (msg.action) {
            case OPEN_MACHINE_UI -> {
                if (acc == null) return;
                String entryId = p.getString("EntryId");
                BlockPos computerPos = p.contains("ComputerPos") ? BlockPos.of(p.getLong("ComputerPos")) : BlockPos.ZERO;
                boolean fromMobile = p.getBoolean("Mobile");

                if (fromMobile && !acc.mobileNexusIds.contains(entryId)) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Not Paired", "Assign this block to Mobile Nexus from a Computer."));
                    return;
                }

                XoticAccountsData.NexusEntry entry = acc.nexusEntries.stream()
                        .filter(e -> e.id.equals(entryId)).findFirst().orElse(null);
                if (entry == null) return;
                openRemoteBlockUi(player, server, entry, computerPos);
            }
            case OPEN_VIRTUAL_SLOT_BUILDER -> {
                if (acc == null) return;
                BlockPos computerPos = BlockPos.of(p.getLong("ComputerPos"));
                String entryId = p.getString("EntryId");
                String label = p.getString("Label");

                XoticAccountsData.NexusEntry entry = null;
                if (!entryId.isEmpty()) {
                    entry = acc.nexusEntries.stream().filter(e -> e.id.equals(entryId)).findFirst().orElse(null);
                }
                if (entry == null) {
                    if (acc.nexusEntries.size() >= XoticAccountsData.MAX_NEXUS_BLOCKS) {
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Nexus Cap Reached", "Maximum 20 connected blocks per account."));
                        return;
                    }
                    int slotIdx = store.allocateNextChamberSlot();
                    entry = new XoticAccountsData.NexusEntry();
                    entry.label = (label == null || label.isBlank()) ? "Virtual Machine #" + (acc.nexusEntries.size() + 1) : label.trim();
                    entry.iconId = "virtual";
                    entry.mode = XoticAccountsData.NexusMode.VIRTUAL_CHAMBER;
                    entry.dimension = NexusChamberDimension.NEXUS_CHAMBER.location().toString();
                    entry.chamberSlotIndex = slotIdx;
                    entry.pos = NexusChamberDimension.getCellPos(slotIdx);
                    acc.addNexusEntry(entry);
                    store.setDirty();
                    ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
                }

                final XoticAccountsData.NexusEntry targetEntry = entry;
                NetworkHooks.openScreen(player, new SimpleMenuProvider(
                        (id, inv, pl) -> {
                            XoticNexusSlotMenu menu = new XoticNexusSlotMenu(id, inv, computerPos, acc.displayUsername, targetEntry.id);
                            if (!targetEntry.blockItemId.isEmpty()) {
                                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(targetEntry.blockItemId));
                                if (item != null && item != Items.AIR) {
                                    ItemStack existing = new ItemStack(item, 1);
                                    if (!targetEntry.blockItemNbt.isEmpty()) existing.setTag(targetEntry.blockItemNbt.copy());
                                    menu.getMachineSlotContainer().setItem(0, existing);
                                }
                            }
                            return menu;
                        },
                        Component.literal("Nexus Virtual Slot: " + targetEntry.label)
                ), buf -> {
                    buf.writeBlockPos(computerPos);
                    buf.writeUtf(acc.displayUsername, 64);
                    buf.writeUtf(targetEntry.id, 64);
                });
            }
            case REMOVE_ENTRY -> {
                if (acc == null) return;
                String entryId = p.getString("EntryId");
                XoticAccountsData.NexusEntry entry = acc.nexusEntries.stream()
                        .filter(e -> e.id.equals(entryId)).findFirst().orElse(null);
                if (entry == null) return;

                if (entry.mode == XoticAccountsData.NexusMode.VIRTUAL_CHAMBER) {
                    reclaimVirtualChamberBlock(player, server, entry);
                }
                acc.removeNexusEntry(entryId);
                store.setDirty();
                ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Nexus Removed", "Removed " + entry.label + " from Nexus Connect."));
            }
            case TOGGLE_MOBILE_ASSIGNMENT -> {
                if (acc == null) return;
                String entryId = p.getString("EntryId");
                boolean ok = acc.toggleMobileNexus(entryId);
                if (!ok) {
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Mobile Cap (5/5)",
                            "Nexus Connect Mobile supports up to 5 selected blocks."));
                    return;
                }
                store.setDirty();
                ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
            }
            case RETURN_TO_DESKTOP -> {
                NexusSessionTracker.endSession(player.getUUID());
                ModNetwork.sendToPlayer(player, new SyncNexusOpenPacket(false, "", BlockPos.ZERO));
            }
        }
    }

    /** Places or reclaims the physical ticking block inside xotic_omnitech:nexus_chamber when slot 0 changes. */
    private static void handleVirtualSlotChanged(XoticNexusSlotMenu menu, Player player) {
        if (!(player instanceof ServerPlayer sp) || sp.getServer() == null) return;
        MinecraftServer server = sp.getServer();
        XoticAccountsData store = XoticAccountsData.get(server);
        XoticAccountsData.XoticAccount acc = store.getAccount(menu.getAccountUsername());
        if (acc == null) return;

        XoticAccountsData.NexusEntry entry = acc.nexusEntries.stream()
                .filter(e -> e.id.equals(menu.getEntryId())).findFirst().orElse(null);
        if (entry == null || entry.mode != XoticAccountsData.NexusMode.VIRTUAL_CHAMBER) return;

        ServerLevel chamber = NexusChamberDimension.getChamberLevel(server);
        if (chamber == null) {
            ModNetwork.sendToPlayer(sp, new ClientToastPacket("Chamber Offline", "xotic_omnitech:nexus_chamber dimension not loaded."));
            return;
        }

        ItemStack stack = menu.getMachineSlotContainer().getItem(0);
        BlockPos cellPos = entry.pos;

        if (stack.isEmpty()) {
            // Player removed the BlockItem from the slot: reclaim contents & clear chamber block
            clearVirtualChamberBlockOnly(sp, chamber, cellPos);
            entry.blockItemId = "";
            entry.blockItemNbt = new CompoundTag();
            NexusChamberDimension.setCellChunkForced(chamber, cellPos, false);
        } else if (stack.getItem() instanceof BlockItem blockItem) {
            // Host & tick the exact block inside the hidden chunk-loaded void cell
            NexusChamberDimension.setCellChunkForced(chamber, cellPos, true);
            Block block = blockItem.getBlock();
            chamber.setBlock(cellPos.below(), Blocks.BARRIER.defaultBlockState(), 2);
            chamber.setBlock(cellPos, block.defaultBlockState(), 3);

            // Restore BlockEntityTag NBT if present (Shulker Boxes / modded machines)
            if (stack.hasTag() && stack.getTag().contains("BlockEntityTag", 10)) {
                BlockEntity be = chamber.getBlockEntity(cellPos);
                if (be != null) {
                    be.load(stack.getTag().getCompound("BlockEntityTag"));
                    be.setChanged();
                }
            }

            ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(blockItem);
            entry.blockItemId = itemKey != null ? itemKey.toString() : "";
            entry.blockItemNbt = stack.hasTag() ? stack.getTag().copy() : new CompoundTag();
            entry.label = stack.getHoverName().getString();
        }

        store.setDirty();
        ModNetwork.sendToPlayer(sp, new SyncAccountStatePacket(acc.toClientSafeNbt()));
    }

    private static void reclaimVirtualChamberBlock(ServerPlayer player, MinecraftServer server, XoticAccountsData.NexusEntry entry) {
        ServerLevel chamber = NexusChamberDimension.getChamberLevel(server);
        if (chamber != null) {
            clearVirtualChamberBlockOnly(player, chamber, entry.pos);
            NexusChamberDimension.setCellChunkForced(chamber, entry.pos, false);
        }
        if (!entry.blockItemId.isEmpty()) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(entry.blockItemId));
            if (item != null && item != Items.AIR) {
                ItemStack ret = new ItemStack(item, 1);
                if (!entry.blockItemNbt.isEmpty()) ret.setTag(entry.blockItemNbt.copy());
                if (!player.getInventory().add(ret)) {
                    player.drop(ret, false);
                }
            }
        }
    }

    private static void clearVirtualChamberBlockOnly(ServerPlayer player, ServerLevel chamber, BlockPos cellPos) {
        BlockEntity be = chamber.getBlockEntity(cellPos);
        if (be instanceof net.minecraft.world.Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack inside = container.getItem(i);
                if (!inside.isEmpty()) {
                    if (!player.getInventory().add(inside.copy())) {
                        player.drop(inside.copy(), false);
                    }
                    container.setItem(i, ItemStack.EMPTY);
                }
            }
        }
        chamber.removeBlockEntity(cellPos);
        chamber.setBlock(cellPos, Blocks.AIR.defaultBlockState(), 3);
    }

    /** Opens the real vanilla or modded AbstractContainerMenu for either a Virtual Chamber or World-Linked block. */
    private static void openRemoteBlockUi(ServerPlayer player, MinecraftServer server,
                                          XoticAccountsData.NexusEntry entry, BlockPos computerPos) {
        ResourceLocation dimLoc = ResourceLocation.tryParse(entry.dimension);
        if (dimLoc == null) return;
        ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, dimLoc);
        ServerLevel targetLevel = server.getLevel(dimKey);
        if (targetLevel == null) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Dimension Unavailable", "Cannot reach " + entry.dimension));
            return;
        }

        if (entry.mode == XoticAccountsData.NexusMode.VIRTUAL_CHAMBER) {
            if (entry.blockItemId.isEmpty()) {
                ModNetwork.sendToPlayer(player, new ClientToastPacket("Empty Slot", "Drop a BlockItem into this Nexus slot first."));
                return;
            }
            NexusChamberDimension.setCellChunkForced(targetLevel, entry.pos, true);
        } else if (!targetLevel.isLoaded(entry.pos)) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Chunk Unloaded",
                    "Target world block at " + entry.pos.toShortString() + " must be in a loaded chunk."));
            return;
        }

        BlockState state = targetLevel.getBlockState(entry.pos);
        if (state.isAir()) {
            ModNetwork.sendToPlayer(player, new ClientToastPacket("Block Missing", "The linked block no longer exists."));
            return;
        }

        // Activate Nexus keep-alive session BEFORE opening the container menu
        NexusSessionTracker.startSession(player, dimKey, entry.pos, computerPos, entry.label);
        if (!computerPos.equals(BlockPos.ZERO)) {
            ModNetwork.sendToPlayer(player, new SyncNexusOpenPacket(true, entry.label, computerPos));
        }

        // 1. Try MenuProvider directly (works cleanly across dimensions for Chests, Furnaces, Brewing Stands, Modded Machines)
        MenuProvider provider = state.getMenuProvider(targetLevel, entry.pos);
        if (provider != null) {
            player.openMenu(provider);
            return;
        }

        // 2. Fallback to BlockState.use() for blocks with custom use() menu routing (Anvils, Enchanting Tables, Modded blocks)
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(entry.pos), Direction.UP, entry.pos, false);
        InteractionResult res = state.use(targetLevel, player, InteractionHand.MAIN_HAND, hit);
        if (!res.consumesAction()) {
            NexusSessionTracker.endSession(player.getUUID());
            ModNetwork.sendToPlayer(player, new SyncNexusOpenPacket(false, "", BlockPos.ZERO));
            ModNetwork.sendToPlayer(player, new ClientToastPacket("No Interface", entry.label + " does not have a container UI."));
        }
    }
}
