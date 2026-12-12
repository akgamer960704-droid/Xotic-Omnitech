package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.economy.CuriosAtmHelper;
import net.xoticstudioz.omnitech.menu.XoticAtmMenu;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.EconomyActionPacket;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/**
 * ATM Machine GUI mirroring the unaltered xotic_atm block silhouette and
 * exact screen_hud_glass / marquee_glow aqua-cyan color palette.
 * Trade/Sell list stays locked until player equips their active ATM Card in Curios.
 */
public class XoticAtmScreen extends AbstractContainerScreen<XoticAtmMenu> {
    private static final int ROWS_VISIBLE = 5;
    private int scrollOffset = 0;

    public XoticAtmScreen(XoticAtmMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 276;
        this.imageHeight = 224;
    }

    @Override
    protected void init() {
        super.init();
        boolean hasSerial = !ClientXoticState.getActiveCardSerial().isEmpty();
        String cardBtnLabel = hasSerial ? "Replace Lost ATM Card" : "Create ATM Card";

        this.addRenderableWidget(Button.builder(Component.literal(cardBtnLabel), b ->
                ModNetwork.sendToServer(new EconomyActionPacket(EconomyActionPacket.Action.ISSUE_OR_REPLACE_CARD, new CompoundTag())))
                .bounds(this.leftPos + 22, this.topPos + 46, 132, 18)
                .build());

        this.addRenderableWidget(Button.builder(Component.literal("^"), b -> {
            if (scrollOffset > 0) scrollOffset--;
        }).bounds(this.leftPos + 240, this.topPos + 74, 16, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("v"), b -> {
            int max = Math.max(0, ClientXoticState.getCachedCatalog().getSellEntries().size() - ROWS_VISIBLE);
            if (scrollOffset < max) scrollOffset++;
        }).bounds(this.leftPos + 240, this.topPos + 178, 16, 16).build());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.imageWidth;
        int h = this.imageHeight;

        // Angled brushed-gunmetal outer ATM chassis (#545D67 / #3B434C)
        g.fill(x - 6, y + 8, x + w + 6, y + h - 4, 0xFF3B434C);
        g.fill(x - 3, y + 4, x + w + 3, y + h - 2, 0xFF545D67);
        g.fill(x, y, x + w, y + h, 0xFF2B323A);

        // Top Marquee Header (#101A20) with center security camera lens & #5CD7E6 glow
        g.fill(x + 8, y + 6, x + w - 8, y + 32, 0xFF101A20);
        g.fill(x + 8, y + 6, x + w - 8, y + 8, 0xFF5CD7E6);
        g.fill(x + 8, y + 30, x + w - 8, y + 32, 0xFF195A69);
        // Center security camera lens bezel
        int camX = x + w / 2;
        g.fill(camX - 7, y + 8, camX + 7, y + 17, 0xFF2B323A);
        g.fill(camX - 3, y + 10, camX + 3, y + 15, 0xFF0A0E12);
        g.fill(camX - 1, y + 11, camX + 1, y + 13, 0xFFD7FDFF);
        g.drawCenteredString(this.font, "XOTIC ATM TERMINAL", camX, y + 20, 0xFFD7FDFF);

        // Recessed Aqua-Cyan Screen Interior (#1D6179 -> #2985A2 -> #2D90AD)
        int sx1 = x + 14;
        int sy1 = y + 38;
        int sx2 = x + w - 14;
        int sy2 = y + h - 22;
        g.fill(sx1 - 2, sy1 - 2, sx2 + 2, sy2 + 2, 0xFF77E9FA);
        g.fill(sx1, sy1, sx2, sy2, 0xFF1D6179);
        g.fill(sx1 + 2, sy1 + 2, sx2 - 2, sy1 + 32, 0xFF247691);
        g.fill(sx1 + 2, sy1 + 34, sx2 - 2, sy2 - 2, 0xFF2985A2);

        // Balance readout inside top screen bar
        String balStr = NumberFormat.getNumberInstance(Locale.US).format(ClientXoticState.getBalance()) + " XZ";
        g.drawString(this.font, "BALANCE:", x + 162, y + 44, 0xFFB0F5FE, false);
        g.drawString(this.font, balStr, x + 162, y + 55, 0xFFD7FDFF, true);

        // Card-Gated Item Exchange Area
        Player player = Minecraft.getInstance().player;
        boolean cardUnlocked = player != null && CuriosAtmHelper.hasValidEquippedCard(player);

        if (!cardUnlocked) {
            g.fill(x + 22, y + 80, x + w - 22, y + 188, 0xCC101A20);
            g.fill(x + 22, y + 80, x + w - 22, y + 82, 0xFF5CD7E6);
            g.drawCenteredString(this.font, "ITEM EXCHANGE LOCKED", camX, y + 108, 0xFF77E9FA);
            g.drawCenteredString(this.font, "Equip your active ATM Card in the", camX, y + 126, 0xFFB0F5FE);
            g.drawCenteredString(this.font, "Curios [ATM Card] slot to sell items.", camX, y + 139, 0xFFB0F5FE);
        } else {
            g.drawString(this.font, "ITEM EXCHANGE (SELL FOR XZ COINS)", x + 22, y + 74, 0xFFD7FDFF, false);
            List<XoticServerCatalogData.CatalogItemEntry> sells = ClientXoticState.getCachedCatalog().getSellEntries();
            if (sells.isEmpty()) {
                g.drawCenteredString(this.font, "No sell listings configured on Server Block.", camX, y + 128, 0xFFB0F5FE);
            } else {
                for (int i = 0; i < ROWS_VISIBLE; i++) {
                    int idx = scrollOffset + i;
                    if (idx >= sells.size()) break;
                    XoticServerCatalogData.CatalogItemEntry e = sells.get(idx);
                    int ry = y + 86 + i * 22;
                    boolean hovered = mouseX >= x + 20 && mouseX <= x + 236 && mouseY >= ry && mouseY <= ry + 20;
                    g.fill(x + 20, ry, x + 236, ry + 20, hovered ? 0xFF36A5C4 : 0xFF3199B8);
                    g.fill(x + 20, ry, x + 236, ry + 1, 0xFF77E9FA);

                    Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(e.itemId));
                    ItemStack icon = (item != null && item != Items.AIR) ? new ItemStack(item, e.quantity) : new ItemStack(Items.BARRIER);
                    g.renderItem(icon, x + 23, ry + 2);
                    String name = icon.getHoverName().getString();
                    if (name.length() > 16) name = name.substring(0, 15) + ".";
                    g.drawString(this.font, e.quantity + "x " + name, x + 43, ry + 6, 0xFFFFFFFF, false);
                    g.drawString(this.font, "+" + e.price + " XZ", x + 150, ry + 6, 0xFFD7FDFF, false);

                    // [SELL] inline button
                    int bx = x + 198;
                    boolean btnHover = mouseX >= bx && mouseX <= bx + 35 && mouseY >= ry + 3 && mouseY <= ry + 17;
                    g.fill(bx, ry + 3, bx + 35, ry + 17, btnHover ? 0xFF77E9FA : 0xFF101A20);
                    g.drawCenteredString(this.font, "SELL", bx + 18, ry + 6, btnHover ? 0xFF101A20 : 0xFFD7FDFF);
                }
            }
        }

        // Lower front ATM desk lip with glowing cyan status LEDs
        g.fill(x - 2, y + h - 18, x + w + 2, y + h - 2, 0xFF3B434C);
        g.fill(x + 14, y + h - 12, x + 52, y + h - 9, 0xFF77E9FA);
        g.fill(x + w - 52, y + h - 12, x + w - 14, y + h - 9, 0xFF77E9FA);
        g.drawCenteredString(this.font, "CARD SERIAL: " + (ClientXoticState.getActiveCardSerial().isEmpty()
                ? "NONE" : "#" + ClientXoticState.getActiveCardSerial()), camX, y + h - 14, 0xFFB0F5FE);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // Custom themed headers rendered in renderBg
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Player player = Minecraft.getInstance().player;
        if (button == 0 && player != null && CuriosAtmHelper.hasValidEquippedCard(player)) {
            List<XoticServerCatalogData.CatalogItemEntry> sells = ClientXoticState.getCachedCatalog().getSellEntries();
            for (int i = 0; i < ROWS_VISIBLE; i++) {
                int idx = scrollOffset + i;
                if (idx >= sells.size()) break;
                int ry = this.topPos + 86 + i * 22;
                int bx = this.leftPos + 198;
                if (mouseX >= bx && mouseX <= bx + 35 && mouseY >= ry + 3 && mouseY <= ry + 17) {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("EntryId", sells.get(idx).id);
                    ModNetwork.sendToServer(new EconomyActionPacket(EconomyActionPacket.Action.ATM_SELL_ITEM, tag));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int max = Math.max(0, ClientXoticState.getCachedCatalog().getSellEntries().size() - ROWS_VISIBLE);
        if (delta < 0 && scrollOffset < max) scrollOffset++;
        if (delta > 0 && scrollOffset > 0) scrollOffset--;
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
