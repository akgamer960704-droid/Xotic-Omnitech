package net.xoticstudioz.omnitech.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.Locale;

/**
 * Renders the full-screen 3D Xotic Smartphone bezel overlay (spyglass style)
 * while SmartphoneCameraController.isActive() is true.
 */
public class SmartphoneCameraOverlay implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        if (!SmartphoneCameraController.isActive()) return;
        Minecraft mc = Minecraft.getInstance();

        int bezelX = Math.max(18, (int) (w * 0.06F));
        int bezelY = Math.max(12, (int) (h * 0.05F));
        int vx1 = bezelX;
        int vy1 = bezelY;
        int vx2 = w - bezelX;
        int vy2 = h - bezelY;

        // 1. Live Filter & Brightness Tint inside viewport
        int tint = SmartphoneCameraController.getFilterTint();
        if (tint != 0) {
            g.fill(vx1, vy1, vx2, vy2, tint);
        }
        int bright = SmartphoneCameraController.getBrightnessStep();
        if (bright > 0) {
            g.fill(vx1, vy1, vx2, vy2, (bright * 22 << 24) | 0xFFFFFF);
        } else if (bright < 0) {
            g.fill(vx1, vy1, vx2, vy2, ((-bright) * 35 << 24));
        }

        // 2. Rule-of-Thirds Grid & Center Focus Reticle
        if (SmartphoneCameraController.isGridEnabled()) {
            int vw = vx2 - vx1;
            int vh = vy2 - vy1;
            g.fill(vx1 + vw / 3, vy1, vx1 + vw / 3 + 1, vy2, 0x33D7FDFF);
            g.fill(vx1 + (2 * vw) / 3, vy1, vx1 + (2 * vw) / 3 + 1, vy2, 0x33D7FDFF);
            g.fill(vx1, vy1 + vh / 3, vx2, vy1 + vh / 3 + 1, 0x33D7FDFF);
            g.fill(vx1, vy1 + (2 * vh) / 3, vx2, vy1 + (2 * vh) / 3 + 1, 0x33D7FDFF);
        }

        // Center cyan focus brackets
        int cx = w / 2;
        int cy = h / 2;
        g.fill(cx - 14, cy - 10, cx - 8, cy - 9, 0xCC77E9FA);
        g.fill(cx - 14, cy - 10, cx - 13, cy - 4, 0xCC77E9FA);
        g.fill(cx + 8, cy - 10, cx + 14, cy - 9, 0xCC77E9FA);
        g.fill(cx + 13, cy - 10, cx + 14, cy - 4, 0xCC77E9FA);
        g.fill(cx - 14, cy + 9, cx - 8, cy + 10, 0xCC77E9FA);
        g.fill(cx - 14, cy + 4, cx - 13, cy + 10, 0xCC77E9FA);
        g.fill(cx + 8, cy + 9, cx + 14, cy + 10, 0xCC77E9FA);
        g.fill(cx + 13, cy + 4, cx + 14, cy + 10, 0xCC77E9FA);

        // Selfie Fun Mode AR frame sticker
        if (SmartphoneCameraController.getMode() == SmartphoneCameraController.CameraMode.SELFIE_FUN) {
            g.fill(vx1 + 8, vy1 + 8, vx2 - 8, vy1 + 10, 0xAAFF77D8);
            g.fill(vx1 + 8, vy2 - 10, vx2 - 8, vy2 - 8, 0xAA56E4F8);
            g.drawCenteredString(mc.font, "[FUN AR: " + SmartphoneCameraController.getFunSticker() + "] (V: Switch)", cx, vy1 + 26, 0xFFFFD166);
        }

        // 3. Outer 3D Ceramic Smartphone Frame (Spyglass-Style Fullscreen Bezel)
        int cream = 0xFFDCD9CF;
        int darkCore = 0xFF262A30;
        int cyanLed = 0xFF85EDF9;

        // Top, Bottom, Left, Right frame borders
        g.fill(0, 0, w, vy1, darkCore);
        g.fill(0, vy2, w, h, darkCore);
        g.fill(0, vy1, vx1, vy2, darkCore);
        g.fill(vx2, vy1, w, vy2, darkCore);

        // Warm ceramic outer trim & glowing cyan accent rails matching xotic_smartphone.bbmodel
        g.fill(vx1 - 4, vy1 - 4, vx2 + 4, vy1, cream);
        g.fill(vx1 - 4, vy2, vx2 + 4, vy2 + 4, cream);
        g.fill(vx1 - 4, vy1, vx1, vy2, cream);
        g.fill(vx2, vy1, vx2 + 4, vy2, cream);

        g.fill(vx1 - 6, cy - 30, vx1 - 4, cy + 30, cyanLed);
        g.fill(vx2 + 4, cy - 30, vx2 + 6, cy + 30, cyanLed);

        // Top Viewfinder Status Strip
        String modeName = SmartphoneCameraController.getMode().name().replace("_", " ");
        String topLeft = "MODE: " + modeName + "  |  ZOOM: " + String.format(Locale.US, "%.2fx", SmartphoneCameraController.getZoom());
        String topRight = "FILTER: " + SmartphoneCameraController.getFilterName()
                + "  |  " + (SmartphoneCameraController.is4K() ? "4K" : "HD")
                + "  |  BRI: " + (SmartphoneCameraController.getBrightnessStep() >= 0 ? "+" : "") + SmartphoneCameraController.getBrightnessStep();
        g.drawString(mc.font, topLeft, vx1 + 8, vy1 + 8, 0xFFD7FDFF, true);
        g.drawString(mc.font, topRight, vx2 - mc.font.width(topRight) - 8, vy1 + 8, 0xFF77E9FA, true);

        if (SmartphoneCameraController.isRecordingVideo()) {
            long sec = (System.currentTimeMillis() - SmartphoneCameraController.getRecordStartMs()) / 1000L;
            g.drawCenteredString(mc.font, String.format("REC %02d:%02d", sec / 60, sec % 60), cx, vy1 + 18, 0xFFFF4444);
        }

        // Bottom Controls Hint Strip
        String controls = "[L-Click / Enter] Capture   |   [Scroll / +-] Zoom   |   [M] Mode   [F] Filter   [G] Grid   [B] Bright   [Q] 4K/HD   |   [Shift+Backspace] Back to Phone";
        g.drawCenteredString(mc.font, controls, cx, vy2 - 14, 0xFFEAFBFF);

        // Shutter flash pulse (180ms)
        long flashElapsed = System.currentTimeMillis() - SmartphoneCameraController.getShutterFlashMs();
        if (flashElapsed >= 0 && flashElapsed < 180L) {
            int alpha = (int) ((1.0F - flashElapsed / 180.0F) * 180.0F);
            g.fill(vx1, vy1, vx2, vy2, (alpha << 24) | 0xFFFFFF);
        }
    }
}
