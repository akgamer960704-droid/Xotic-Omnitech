package net.xoticstudioz.omnitech.client.camera;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import net.xoticstudioz.omnitech.client.smartphone.SmartphoneMediaManager;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;
import net.xoticstudioz.omnitech.registry.ModSounds;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Controls the 3D Spyglass-Style Smartphone Camera Mode:
 * - Closes modal GUI so player can freely walk, look around, and frame shots in 3D
 * - Modes: PHOTO, VIDEO, PANORAMA, SELFIE_FUN
 * - Zoom (1.0x - 4.0x via scroll wheel or +/-), Filters, Brightness, Quality (HD/4K), Rule-of-Thirds Grid
 * - Real PNG capture into config/xotic_omnitech/gallery/<account>/
 * - Shift + Backspace (or Esc) exits 3D Camera and returns directly to the Smartphone GUI
 */
public class SmartphoneCameraController {
    public enum CameraMode { PHOTO, VIDEO, PANORAMA, SELFIE_FUN }

    public static final String[] FILTERS = {"Normal", "Cyan Lab", "Warm Retro", "Noir", "Night Vision"};
    public static final int[] FILTER_TINTS = {0x00000000, 0x2638D9F5, 0x28F5B041, 0x44101015, 0x3022FF88};
    public static final String[] FUN_STICKERS = {"XOTIC STAR", "CYBER VISOR", "APEX HUNTER"};

    private static boolean active = false;
    private static InteractionHand returnHand = InteractionHand.MAIN_HAND;
    private static String activeAccount = "default";
    private static CameraType savedCameraType = CameraType.FIRST_PERSON;

    private static CameraMode mode = CameraMode.PHOTO;
    private static float zoom = 1.0F;
    private static int filterIdx = 0;
    private static int brightnessStep = 0; // -2..+2
    private static boolean highQuality4K = true;
    private static boolean gridEnabled = true;
    private static int stickerIdx = 0;
    private static boolean recordingVideo = false;
    private static long recordStartMs = 0L;
    private static long shutterFlashMs = 0L;

    public static boolean isActive() { return active; }
    public static CameraMode getMode() { return mode; }
    public static float getZoom() { return zoom; }
    public static String getFilterName() { return FILTERS[filterIdx]; }
    public static int getFilterTint() { return FILTER_TINTS[filterIdx]; }
    public static int getBrightnessStep() { return brightnessStep; }
    public static boolean is4K() { return highQuality4K; }
    public static boolean isGridEnabled() { return gridEnabled; }
    public static String getFunSticker() { return FUN_STICKERS[stickerIdx]; }
    public static boolean isRecordingVideo() { return recordingVideo; }
    public static long getRecordStartMs() { return recordStartMs; }
    public static long getShutterFlashMs() { return shutterFlashMs; }

    public static void enterCamera(InteractionHand hand, String accountName) {
        Minecraft mc = Minecraft.getInstance();
        returnHand = hand != null ? hand : InteractionHand.MAIN_HAND;
        activeAccount = (accountName == null || accountName.isBlank()) ? "default" : accountName;
        savedCameraType = mc.options.getCameraType();
        active = true;
        recordingVideo = false;
        zoom = 1.0F;
        applyCameraPerspective();
        mc.setScreen(null);
        ClientXoticState.pushToast("3D Camera Ready", "L-Click/Enter: Shoot | M: Mode | F: Filter | Shift+Bksp: Back");
    }

    public static void exitCameraToPhone() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        active = false;
        recordingVideo = false;
        mc.options.setCameraType(savedCameraType);
        if (ClientScreenHooks.openSmartphoneScreen != null) {
            ClientScreenHooks.openSmartphoneScreen.accept(returnHand);
        }
    }

    private static void applyCameraPerspective() {
        Minecraft mc = Minecraft.getInstance();
        if (mode == CameraMode.SELFIE_FUN) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        } else {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    public static void triggerShutter() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        if (mode == CameraMode.VIDEO) {
            recordingVideo = !recordingVideo;
            if (recordingVideo) {
                recordStartMs = System.currentTimeMillis();
                ClientXoticState.pushToast("Recording Video", "Press Shutter again to save clip keyframe.");
            } else {
                saveCapturedFrame("video_clip");
                ClientXoticState.pushToast("Video Saved", "Saved clip preview to Gallery.");
            }
            return;
        }

        shutterFlashMs = System.currentTimeMillis();
        mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                ModSounds.CAMERA_SHUTTER.get(), SoundSource.PLAYERS, 0.85F, 1.0F, false);

        String prefix = switch (mode) {
            case PANORAMA -> "pano";
            case SELFIE_FUN -> "selfie";
            default -> "photo";
        };
        saveCapturedFrame(prefix);
    }

    private static void saveCapturedFrame(String prefix) {
        Minecraft mc = Minecraft.getInstance();
        try {
            Path dir = SmartphoneMediaManager.getGalleryDir(activeAccount);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            File outFile = dir.resolve(prefix + "_" + stamp + ".png").toFile();
            NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            image.writeToFile(outFile);
            image.close();
            ClientXoticState.pushToast("Saved to Gallery", outFile.getName());
        } catch (Exception e) {
            ClientXoticState.pushToast("Capture Error", "Could not write PNG to Gallery folder.");
        }
    }

    @SubscribeEvent
    public void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!active) return;
        event.setFOV(event.getFOV() / zoom);
    }

    @SubscribeEvent
    public void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!active || Minecraft.getInstance().screen != null) return;
        double delta = event.getScrollDelta();
        if (delta > 0) zoom = Math.min(4.0F, zoom + 0.25F);
        else if (delta < 0) zoom = Math.max(1.0F, zoom - 0.25F);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!active || Minecraft.getInstance().screen != null) return;
        if (event.getAction() == GLFW.GLFW_PRESS && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            triggerShutter();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.Key event) {
        if (!active || Minecraft.getInstance().screen != null) return;
        if (event.getAction() != GLFW.GLFW_PRESS) return;

        int key = event.getKey();
        // Shift + Backspace (or Esc) returns directly back to Smartphone GUI
        if ((key == GLFW.GLFW_KEY_BACKSPACE && Screen.hasShiftDown()) || key == GLFW.GLFW_KEY_ESCAPE) {
            exitCameraToPhone();
            return;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            triggerShutter();
        } else if (key == GLFW.GLFW_KEY_M) {
            CameraMode[] vals = CameraMode.values();
            mode = vals[(mode.ordinal() + 1) % vals.length];
            recordingVideo = false;
            applyCameraPerspective();
        } else if (key == GLFW.GLFW_KEY_F) {
            filterIdx = (filterIdx + 1) % FILTERS.length;
        } else if (key == GLFW.GLFW_KEY_G) {
            gridEnabled = !gridEnabled;
        } else if (key == GLFW.GLFW_KEY_Q) {
            highQuality4K = !highQuality4K;
        } else if (key == GLFW.GLFW_KEY_B) {
            brightnessStep = brightnessStep >= 2 ? -2 : brightnessStep + 1;
        } else if (key == GLFW.GLFW_KEY_V && mode == CameraMode.SELFIE_FUN) {
            stickerIdx = (stickerIdx + 1) % FUN_STICKERS.length;
        } else if (key == GLFW.GLFW_KEY_EQUAL || key == GLFW.GLFW_KEY_KP_ADD) {
            zoom = Math.min(4.0F, zoom + 0.25F);
        } else if (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_KP_SUBTRACT) {
            zoom = Math.max(1.0F, zoom - 0.25F);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            active = false;
        }
    }
}
