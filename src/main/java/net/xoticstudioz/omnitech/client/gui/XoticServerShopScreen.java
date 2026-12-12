package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.menu.XoticServerShopMenu;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.ServerShopEditPacket;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Creative-only Server Container Shop GUI managing the single global world catalog:
 * - Tabs: Buy Catalog, Sell Catalog, Creature Marketplace
 * - Built-in live registry search picker (all vanilla & modded items / entities)
 * - Public JEI Ghost Ingredient drop slot hook (acceptJeiGhostStack)
 */
public class XoticServerShopScreen extends AbstractContainerScreen<XoticServerShopMenu> {
    private enum Tab { BUY, SELL, CREATURES }

    private Tab activeTab = Tab.BUY;
    private int listScroll = 0;

    private EditBox searchBox;
    private EditBox qtyBox;
    private EditBox priceBox;
    private String selectedId = "minecraft:diamond";
    private String selectedDisplayName = "Diamond";
    private String buyCategory = "server_market";
    private String buyDeliveryTier = "DRONE_PACKAGE";

    private final List<SearchMatch> searchResults = new ArrayList<>();

    private record SearchMatch(String registryId, String displayName, ItemStack preview) {}

    public XoticServerShopScreen(XoticServerShopMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 340;
        this.imageHeight = 230;
    }

    /** Public drop-target bounds used by Part 5's optional JEI IGhostIngredientHandler. */
    public Rect2i getJeiDropSlotRect() {
        return new Rect2i(this.leftPos + 190, this.topPos + 46, 20, 20);
    }

    /** Accepts dragged items directly from JEI when JEI is installed. */
    public void acceptJeiGhostStack(ItemStack stack) {
        if (stack == null || stack.isEmpty() || activeTab == Tab.CREATURES) return;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key != null) {
            this.selectedId = key.toString();
            this.selectedDisplayName = stack.getHoverName().getString();
            if (this.qtyBox != null) this.qtyBox.setValue(String.valueOf(Math.max(1, stack.getCount())));
        }
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        int x = this.leftPos;
        int y = this.topPos;

        this.addRenderableWidget(Button.builder(Component.literal("Buy"), b -> switchTab(Tab.BUY))
                .bounds(x + 8, y + 20, 56, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("Sell"), b -> switchTab(Tab.SELL))
                .bounds(x + 68, y + 20, 56, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("Creatures"), b -> switchTab(Tab.CREATURES))
                .bounds(x + 128, y + 20, 74, 16).build());

        // Right-side Entry Builder controls
        searchBox = new EditBox(this.font, x + 190, y + 72, 140, 16, Component.literal("Search"));
        searchBox.setHint(Component.literal(activeTab == Tab.CREATURES ? "Search mob ID..." : "Search item / mod..."));
        searchBox.setResponder(this::refreshSearch);
        this.addRenderableWidget(searchBox);

        qtyBox = new EditBox(this.font, x + 230, y + 150, 42, 16, Component.literal("Qty"));
        qtyBox.setValue("1");
        if (activeTab != Tab.CREATURES) this.addRenderableWidget(qtyBox);

        priceBox = new EditBox(this.font, x + 230, y + 170, 96, 16, Component.literal("XZ"));
        priceBox.setValue("100");
        this.addRenderableWidget(priceBox);

        if (activeTab == Tab.BUY) {
            this.addRenderableWidget(Button.builder(Component.literal("Cat: " + (buyCategory.equals("xotic_omnitech") ? "Mod" : "Server")), b -> {
                buyCategory = buyCategory.equals("xotic_omnitech") ? "server_market" : "xotic_omnitech";
                b.setMessage(Component.literal("Cat: " + (buyCategory.equals("xotic_omnitech") ? "Mod" : "Server")));
            }).bounds(x + 190, y + 190, 72, 16).build());

            this.addRenderableWidget(Button.builder(Component.literal(buyDeliveryTier.equals("DRONE_PACKAGE") ? "Drone" : "Heli"), b -> {
                buyDeliveryTier = buyDeliveryTier.equals("DRONE_PACKAGE") ? "HELICOPTER_ITEM" : "DRONE_PACKAGE";
                b.setMessage(Component.literal(buyDeliveryTier.equals("DRONE_PACKAGE") ? "Drone" : "Heli"));
            }).bounds(x + 266, y + 190, 64, 16).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("+ Add Entry"), b -> submitAddEntry())
                .bounds(x + 190, y + 208, 140, 16).build());

        refreshSearch("");
    }

    private void switchTab(Tab tab) {
        this.activeTab = tab;
        this.listScroll = 0;
        if (tab == Tab.CREATURES) {
            this.selectedId = "minecraft:zombie";
            this.selectedDisplayName = "Zombie";
        } else {
            this.selectedId = "minecraft:diamond";
            this.selectedDisplayName = "Diamond";
        }
        init();
    }

    private void refreshSearch(String raw) {
        searchResults.clear();
        String q = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (activeTab == Tab.CREATURES) {
            for (EntityType<?> et : ForgeRegistries.ENTITY_TYPES.getValues()) {
                ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(et);
                if (key == null) continue;
                String name = et.getDescription().getString();
                if (q.isEmpty() || key.toString().toLowerCase(Locale.ROOT).contains(q)
                        || name.toLowerCase(Locale.ROOT).contains(q)) {
                    searchResults.add(new SearchMatch(key.toString(), name, ItemStack.EMPTY));
                    if (searchResults.size() >= 4) break;
                }
            }
        } else {
            for (Item item : ForgeRegistries.ITEMS.getValues()) {
                if (item == Items.AIR) continue;
                ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
                if (key == null) continue;
                ItemStack stack = new ItemStack(item);
                String name = stack.getHoverName().getString();
                if (q.isEmpty() || key.toString().toLowerCase(Locale.ROOT).contains(q)
                        || name.toLowerCase(Locale.ROOT).contains(q)) {
                    searchResults.add(new SearchMatch(key.toString(), name, stack));
                    if (searchResults.size() >= 4) break;
                }
            }
        }
    }

    private void submitAddEntry() {
        long price = parseLong(priceBox != null ? priceBox.getValue() : "100", 100L);
        int qty = (int) Math.max(1L, parseLong(qtyBox != null ? qtyBox.getValue() : "1", 1L));
        CompoundTag tag = new CompoundTag();
        tag.putLong("Price", Math.max(1L, price));

        if (activeTab == Tab.BUY) {
            tag.putString("Item", selectedId);
            tag.putInt("Qty", qty);
            tag.putString("Category", buyCategory);
            tag.putString("Tier", buyDeliveryTier);
            ModNetwork.sendToServer(new ServerShopEditPacket(ServerShopEditPacket.Action.ADD_BUY, tag));
        } else if (activeTab == Tab.SELL) {
            tag.putString("Item", selectedId);
            tag.putInt("Qty", qty);
            ModNetwork.sendToServer(new ServerShopEditPacket(ServerShopEditPacket.Action.ADD_SELL, tag));
        } else {
            tag.putString("Entity", selectedId);
            tag.putString("Name", "Apex " + selectedDisplayName);
            ModNetwork.sendToServer(new ServerShopEditPacket(ServerShopEditPacket.Action.ADD_CREATURE, tag));
        }
    }

    private static long parseLong(String s, long def) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.imageWidth;
        int h = this.imageHeight;

        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF38D9F5);
        g.fill(x, y, x + w, y + h, 0xFF101820);
        g.fill(x, y, x + w, y + 16, 0xFF1A2A38);
        g.drawString(this.font, "SERVER CONTAINER SHOP [CREATIVE GLOBAL CATALOG]", x + 8, y + 4, 0xFF77E9FA, false);

        // Left Catalog Pane
        g.fill(x + 8, y + 40, x + 182, y + h - 8, 0xFF15222E);
        renderCatalogRows(g, x + 10, y + 44, mouseX, mouseY);

        // Right Add-Entry Pane
        g.fill(x + 186, y + 40, x + w - 8, y + h - 8, 0xFF15222E);
        g.fill(x + 190, y + 46, x + 210, y + 66, 0xFF243B4E);
        g.fill(x + 190, y + 46, x + 210, y + 47, 0xFF77E9FA);

        if (activeTab != Tab.CREATURES) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(selectedId));
            if (item != null && item != Items.AIR) {
                g.renderItem(new ItemStack(item), x + 192, y + 48);
            }
        }
        String shortSel = selectedDisplayName.length() > 16 ? selectedDisplayName.substring(0, 15) + "." : selectedDisplayName;
        g.drawString(this.font, shortSel, x + 215, y + 48, 0xFFFFFFFF, false);
        g.drawString(this.font, activeTab == Tab.CREATURES ? "Mob Target" : "Drop JEI / Pick", x + 215, y + 58, 0xFF77E9FA, false);

        // Search results list (4 clickable picks)
        for (int i = 0; i < searchResults.size(); i++) {
            SearchMatch m = searchResults.get(i);
            int ry = y + 92 + i * 14;
            boolean hov = mouseX >= x + 190 && mouseX <= x + 330 && mouseY >= ry && mouseY <= ry + 13;
            g.fill(x + 190, ry, x + 330, ry + 13, hov ? 0xFF285870 : 0xFF1D3040);
            String label = m.displayName.length() > 21 ? m.displayName.substring(0, 20) + "." : m.displayName;
            g.drawString(this.font, label, x + 193, ry + 3, 0xFFEAFBFF, false);
        }

        if (activeTab != Tab.CREATURES) {
            g.drawString(this.font, "Qty:", x + 190, y + 154, 0xFFB0F5FE, false);
        }
        g.drawString(this.font, "Price:", x + 190, y + 174, 0xFFB0F5FE, false);
    }

    private void renderCatalogRows(GuiGraphics g, int rx, int ry, int mouseX, int mouseY) {
        XoticServerCatalogData cat = ClientXoticState.getCachedCatalog();
        int visible = 8;
        if (activeTab == Tab.CREATURES) {
            List<XoticServerCatalogData.CreatureCatalogEntry> list = cat.getCreatureEntries();
            for (int i = 0; i < visible; i++) {
                int idx = listScroll + i;
                if (idx >= list.size()) break;
                XoticServerCatalogData.CreatureCatalogEntry e = list.get(idx);
                int rowY = ry + i * 22;
                g.fill(rx, rowY, rx + 168, rowY + 20, 0xFF1F384A);
                g.drawString(this.font, e.displayName, rx + 4, rowY + 3, 0xFFFFFFFF, false);
                g.drawString(this.font, e.price + " XZ", rx + 4, rowY + 11, 0xFF77E9FA, false);
                drawDeleteButton(g, rx + 152, rowY + 3, mouseX, mouseY);
            }
        } else {
            List<XoticServerCatalogData.CatalogItemEntry> list = activeTab == Tab.BUY ? cat.getBuyEntries() : cat.getSellEntries();
            for (int i = 0; i < visible; i++) {
                int idx = listScroll + i;
                if (idx >= list.size()) break;
                XoticServerCatalogData.CatalogItemEntry e = list.get(idx);
                int rowY = ry + i * 22;
                g.fill(rx, rowY, rx + 168, rowY + 20, 0xFF1F384A);
                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(e.itemId));
                ItemStack icon = (item != null && item != Items.AIR) ? new ItemStack(item, e.quantity) : new ItemStack(Items.BARRIER);
                g.renderItem(icon, rx + 2, rowY + 2);
                String lbl = icon.getHoverName().getString();
                if (lbl.length() > 14) lbl = lbl.substring(0, 13) + ".";
                g.drawString(this.font, e.quantity + "x " + lbl, rx + 21, rowY + 2, 0xFFFFFFFF, false);
                g.drawString(this.font, e.price + " XZ", rx + 21, rowY + 11, 0xFF77E9FA, false);
                drawDeleteButton(g, rx + 152, rowY + 3, mouseX, mouseY);
            }
        }
    }

    private void drawDeleteButton(GuiGraphics g, int bx, int by, int mouseX, int mouseY) {
        boolean hov = mouseX >= bx && mouseX <= bx + 13 && mouseY >= by && mouseY <= by + 13;
        g.fill(bx, by, bx + 13, by + 13, hov ? 0xFFFF5555 : 0xFFA8202B);
        g.drawCenteredString(this.font, "x", bx + 7, by + 3, 0xFFFFFFFF);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int x = this.leftPos;
            int y = this.topPos;
            // Click search pick
            for (int i = 0; i < searchResults.size(); i++) {
                int ry = y + 92 + i * 14;
                if (mouseX >= x + 190 && mouseX <= x + 330 && mouseY >= ry && mouseY <= ry + 13) {
                    SearchMatch m = searchResults.get(i);
                    this.selectedId = m.registryId;
                    this.selectedDisplayName = m.displayName;
                    return true;
                }
            }
            // Click delete entry
            int rx = x + 10;
            int ry = y + 44;
            XoticServerCatalogData cat = ClientXoticState.getCachedCatalog();
            for (int i = 0; i < 8; i++) {
                int rowY = ry + i * 22;
                int bx = rx + 152;
                if (mouseX >= bx && mouseX <= bx + 13 && mouseY >= rowY + 3 && mouseY <= rowY + 16) {
                    int idx = listScroll + i;
                    CompoundTag tag = new CompoundTag();
                    if (activeTab == Tab.BUY && idx < cat.getBuyEntries().size()) {
                        tag.putString("Id", cat.getBuyEntries().get(idx).id);
                        ModNetwork.sendToServer(new ServerShopEditPacket(ServerShopEditPacket.Action.REMOVE_BUY, tag));
                        return true;
                    } else if (activeTab == Tab.SELL && idx < cat.getSellEntries().size()) {
                        tag.putString("Id", cat.getSellEntries().get(idx).id);
                        ModNetwork.sendToServer(new ServerShopEditPacket(ServerShopEditPacket.Action.REMOVE_SELL, tag));
                        return true;
                    } else if (activeTab == Tab.CREATURES && idx < cat.getCreatureEntries().size()) {
                        tag.putString("Id", cat.getCreatureEntries().get(idx).id);
                        ModNetwork.sendToServer(new ServerShopEditPacket(ServerShopEditPacket.Action.REMOVE_CREATURE, tag));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        XoticServerCatalogData cat = ClientXoticState.getCachedCatalog();
        int size = activeTab == Tab.BUY ? cat.getBuyEntries().size()
                : activeTab == Tab.SELL ? cat.getSellEntries().size()
                : cat.getCreatureEntries().size();
        int max = Math.max(0, size - 8);
        if (delta < 0 && listScroll < max) listScroll++;
        if (delta > 0 && listScroll > 0) listScroll--;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((searchBox != null && searchBox.isFocused())
                || (qtyBox != null && qtyBox.isFocused())
                || (priceBox != null && priceBox.isFocused())) {
            if (keyCode != 256) { // Let EditBox handle 'E' and letters without closing screen
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
