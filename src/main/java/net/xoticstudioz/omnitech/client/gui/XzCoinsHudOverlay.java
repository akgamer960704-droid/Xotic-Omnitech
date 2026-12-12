package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.economy.CuriosAtmHelper;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Corner XZ Coins HUD overlay:
 * Visible whenever the player holds an ATM Card in hand OR equips it in the Curios slot.
 * Also displays Loan Default lock alerts and Xotic OS toast notifications.
 */
public class XzCoinsHudOverlay implements IGuiOverlay {
    public static final ResourceLocation COIN_ICON =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/gui/xz_coins_icon.png");

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        // 1. Corner XZ Coins HUD (top-right) when ATM Card is in hand or Curios slot
        if (CuriosAtmHelper.hasCardInHandOrCurios(mc.player)) {
            long bal = ClientXoticState.getBalance();
            String text = NumberFormat.getNumberInstance(Locale.US).format(bal) + " XZ";
            int textW = mc.font.width(text);
            int boxW = Math.max(82, textW + 30);
            int boxH = 22;
            int x = screenWidth - boxW - 8;
            int y = 8;

            g.fill(x - 1, y - 1, x + boxW + 1, y + boxH + 1, 0xCC5CD7E6);
            g.fill(x, y, x + boxW, y + boxH, 0xD8101A20);
            g.fill(x, y, x + 2, y + boxH, 0xFF77E9FA);

            // Render 16x16 glowing XZ Coins icon
            g.blit(COIN_ICON, x + 5, y + 3, 0, 0, 16, 16, 16, 16);
            g.drawString(mc.font, text, x + 25, y + 7, 0xFFD7FDFF, true);

            if (!CuriosAtmHelper.hasValidEquippedCard(mc.player)) {
                String hint = "Equip in Curios to spend";
                int hw = mc.font.width(hint);
                g.drawString(mc.font, hint, screenWidth - hw - 10, y + boxH + 3, 0xFFFFD166, true);
            }
        }

        // 2. Loan Default Active Warning Badge (top-center)
        if (ClientXoticState.isDefaultSlotLocked()) {
            String warn = "LOAN DEFAULT: SLOTS LOCKED (SLOT 1 ONLY)";
            int w = mc.font.width(warn) + 12;
            int wx = (screenWidth - w) / 2;
            int wy = 6;
            g.fill(wx - 1, wy - 1, wx + w + 1, wy + 15, 0xFFFF4444);
            g.fill(wx, wy, wx + w, wy + 14, 0xDD40080C);
            g.drawCenteredString(mc.font, warn, screenWidth / 2, wy + 3, 0xFFFFCCCC);
        }

        // 3. Xotic Toast Notification (bottom-right, fades out after 4.5s)
        long elapsed = System.currentTimeMillis() - ClientXoticState.getLastToastTimeMs();
        if (elapsed >= 0 && elapsed < 4500L && !ClientXoticState.getLastToastTitle().isEmpty()) {
            String title = ClientXoticState.getLastToastTitle();
            String body = ClientXoticState.getLastToastBody();
            int tw = Math.max(mc.font.width(title), mc.font.width(body)) + 16;
            int bx = screenWidth - tw - 10;
            int by = screenHeight - 42;
            g.fill(bx - 1, by - 1, bx + tw + 1, by + 30, 0xFF5CD7E6);
            g.fill(bx, by, bx + tw, by + 29, 0xE6101A20);
            g.drawString(mc.font, title, bx + 7, by + 5, 0xFF77E9FA, false);
            g.drawString(mc.font, body, bx + 7, by + 16, 0xFFEAFBFF, false);
        }
    }
}
