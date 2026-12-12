package net.xoticstudioz.omnitech.nexus;

import net.minecraft.core.BlockPos;

/**
 * Client-side coordinator for wrapping remotely opened vanilla & modded
 * AbstractContainerScreens inside the Xotic Computer's near-fullscreen ceramic
 * CRT bezel with draggable OS titlebar and optional JEI side panel.
 */
public final class ClientNexusBridge {
    private static boolean nexusOverlayActive = false;
    private static String windowTitle = "Nexus Machine";
    private static BlockPos sourceComputerPos = null;
    private static int dragOffsetX = 0;
    private static int dragOffsetY = 0;
    private static boolean jeiSidePanelOpen = false;
    private static Runnable returnToDesktopCallback = null;

    private ClientNexusBridge() {}

    public static void activate(String title, BlockPos computerPos, Runnable returnCallback) {
        nexusOverlayActive = true;
        windowTitle = (title == null || title.isEmpty()) ? "Nexus Machine" : title;
        sourceComputerPos = computerPos;
        dragOffsetX = 0;
        dragOffsetY = 0;
        returnToDesktopCallback = returnCallback;
    }

    public static void deactivate() {
        nexusOverlayActive = false;
        dragOffsetX = 0;
        dragOffsetY = 0;
    }

    public static void triggerReturnToDesktop() {
        Runnable cb = returnToDesktopCallback;
        deactivate();
        if (cb != null) {
            cb.run();
        }
    }

    public static boolean isActive() { return nexusOverlayActive; }
    public static String getWindowTitle() { return windowTitle; }
    public static BlockPos getSourceComputerPos() { return sourceComputerPos; }
    public static int getDragOffsetX() { return dragOffsetX; }
    public static int getDragOffsetY() { return dragOffsetY; }

    public static void setDragOffset(int x, int y) {
        dragOffsetX = x;
        dragOffsetY = y;
    }

    public static boolean isJeiSidePanelOpen() { return jeiSidePanelOpen; }
    public static void toggleJeiSidePanel() { jeiSidePanelOpen = !jeiSidePanelOpen; }
    public static void setJeiSidePanelOpen(boolean open) { jeiSidePanelOpen = open; }
}
