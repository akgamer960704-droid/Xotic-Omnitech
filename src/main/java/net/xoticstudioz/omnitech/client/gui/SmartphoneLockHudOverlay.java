package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.xoticstudioz.omnitech.client.camera.SmartphoneCameraController;
import net.xoticstudioz.omnitech.item.XoticSmartphoneItem;

/**
 * Displays the waking live lock-screen readout (Time, Day/Noon/Night phase, Days Passed,
 * Battery %, and Off-Hand Torch Pro indicator) whenever the player selects xotic_smartphone
 * in their active hand without opening the GUI.
 */
public class SmartphoneLockHudOverlay implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null) return;
        if (SmartphoneCameraController.isActive()) return;

        ItemStack main = mc.player.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack off = mc.player.getItemInHand(InteractionHand.OFF_HAND);
        boolean mainPhone = main.getItem() instanceof XoticSmartphoneItem;
        boolean offPhone = off.getItem() instanceof XoticSmartphoneItem;
        if (!mainPhone && !offPhone) return;

        ItemStack phone = mainPhone ? main : off;
        int batPct = XoticSmartphoneItem.getBatteryPercent(phone);
        if (batPct <= 0) return;

        long dayTime = mc.level.getDayTime();
        long daysPassed = dayTime / 24000L;
        long tod = dayTime % 24000L;
        int hour = (int) ((tod / 1000L + 6) % 24);
        int min = (int) ((tod % 1000L) * 60 / 1000L);
        String phase = tod < 5000 ? "Day" : (tod < 9000 ? "Noon" : (tod < 13000 ? "Day" : "Night"));

        int boxW = 104;
        int boxH = offPhone ? 52 : 42;
        int x = w - boxW - 10;
        int y = h - boxH - 46;

        // Glowing cyan lock-screen bezel matching screen_glass (#123C4D / #72D4E7 / #85EDF9)
        g.fill(x - 1, y - 1, x + boxW + 1, y + boxH + 1, 0xCC85EDF9);
        g.fill(x, y, x + boxW, y + boxH, 0xDD123C4D);
        g.fill(x, y, x + boxW, y + 11, 0xEE0D2835);

        g.drawString(mc.font, "XOTIC PHONE", x + 4, y + 2, 0xFF85EDF9, false);
        String batStr = batPct + "%";
        g.drawString(mc.font, batStr, x + boxW - mc.font.width(batStr) - 4, y + 2, batPct > 20 ? 0xFF52E5A8 : 0xFFFF5555, false);

        g.drawCenteredString(mc.font, String.format("%02d:%02d  (%s)", hour, min, phase), x + boxW / 2, y + 16, 0xFFEAFBFF);
        g.drawCenteredString(mc.font, "Day " + daysPassed, x + boxW / 2, y + 28, 0xFF72D4E7);

        if (offPhone) {
            String torch = "TORCH: " + XoticSmartphoneItem.getTorchMode(off);
            g.drawCenteredString(mc.font, torch, x + boxW / 2, y + 40, 0xFFFFF4CA);
        }
    }
}
