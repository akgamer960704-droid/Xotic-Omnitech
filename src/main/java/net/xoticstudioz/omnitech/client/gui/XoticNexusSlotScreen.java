package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import net.xoticstudioz.omnitech.menu.XoticNexusSlotMenu;

public class XoticNexusSlotScreen extends AbstractContainerScreen<XoticNexusSlotMenu> {
    public XoticNexusSlotScreen(XoticNexusSlotMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(Button.builder(Component.literal("<- Computer"), b -> {
            this.onClose();
            if (ClientScreenHooks.openComputerScreen != null) {
                ClientScreenHooks.openComputerScreen.accept(this.menu.getComputerPos());
            }
        }).bounds(this.leftPos + 6, this.topPos + 56, 72, 16).build());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // Ceramic & cyan Xotic OS window styling
        g.fill(x - 2, y - 2, x + this.imageWidth + 2, y + this.imageHeight + 2, 0xFF56E4F8);
        g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF13202B);
        g.fill(x, y, x + this.imageWidth, y + 18, 0xFF1E5F78);
        g.drawCenteredString(this.font, "NEXUS VIRTUAL MACHINE SLOT", x + this.imageWidth / 2, y + 5, 0xFFEAFBFF);

        // Highlighted single BlockItem host slot at (80, 32)
        g.fill(x + 78, y + 30, x + 98, y + 50, 0xFF56E4F8);
        g.fill(x + 79, y + 31, x + 97, y + 49, 0xFF0C151D);
        g.drawCenteredString(this.font, "Drop any BlockItem to host in Nexus Chamber", x + this.imageWidth / 2, y + 21, 0xFF9EEBF8);

        // Player inventory grid background (3x9 + 1x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int sx = x + 7 + col * 18;
                int sy = y + 83 + row * 18;
                g.fill(sx, sy, sx + 18, sy + 18, 0xFF213444);
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF0E171F);
            }
        }
        for (int col = 0; col < 9; col++) {
            int sx = x + 7 + col * 18;
            int sy = y + 141;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF284255);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF0E171F);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
