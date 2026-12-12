package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.client.camera.SmartphoneCameraController;
import net.xoticstudioz.omnitech.client.smartphone.GuidebookContent;
import net.xoticstudioz.omnitech.client.smartphone.SmartphoneAppRegistry;
import net.xoticstudioz.omnitech.client.smartphone.SmartphoneAppsHelper;
import net.xoticstudioz.omnitech.client.smartphone.SmartphoneMediaManager;
import net.xoticstudioz.omnitech.compat.patchouli.PatchouliCompatBridge;
import net.xoticstudioz.omnitech.data.XoticAccountsData;
import net.xoticstudioz.omnitech.data.XoticEconomyData;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.item.XoticSmartphoneItem;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.AccountActionPacket;
import net.xoticstudioz.omnitech.network.packet.DeliveryActionPacket;
import net.xoticstudioz.omnitech.network.packet.EconomyActionPacket;
import net.xoticstudioz.omnitech.network.packet.NexusActionPacket;
import net.xoticstudioz.omnitech.network.packet.SmartphoneActionPacket;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;
import net.xoticstudioz.omnitech.smartphone.SmartphoneHardwareManager;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Xotic Smartphone OS Screen:
 * - Standard Minecraft cursor (no custom small desktop cursor)
 * - Esc closes GUI preserving active app for last-app resume
 * - Shift + Backspace navigates Back one step (sub-page -> app -> Home)
 * - 5-icon Bottom Core Dock: Camera, GPS, Settings (Center), XHub, XoticBay
 * - 3 Customizable Home Slots above the dock (assignable from App Drawer)
 * - Slide-Up App Drawer with Search Bar listing all installed apps
 * - Interactive views for all 28 Smartphone Apps + Patchouli/Fallback Guidebook
 */
public class XoticSmartphoneScreen extends Screen {
    private final InteractionHand hand;

    // Phone bezel bounds (portrait aspect matching xotic_smartphone.bbmodel)
    private int pX1, pY1, pX2, pY2;
    private int sX1, sY1, sX2, sY2;
    private int dockY;

    // Navigation & resume stack
    private String currentView = "login"; // login, home, drawer, or any of the 28 app IDs
    private final Deque<String> backStack = new ArrayDeque<>();
    private int listScroll = 0;

    // Shared input boxes (instantiated per active view)
    private EditBox inputA;
    private EditBox inputB;
    private EditBox inputC;
    private EditBox addrXBox, addrYBox, addrZBox;

    // App-specific client UI states
    private String xhubCategory = "All";
    private String bayCategory = "all";
    private boolean baySortAsc = true;
    private String bayTab = "shop"; // shop, wishlist, orders
    private final Map<String, Integer> bayCart = new LinkedHashMap<>();

    private boolean gps3DMode = true;
    private float gps3DYaw = 35.0F;
    private boolean gpsDragging = false;
    private double gpsLastX = 0.0;

    private List<SmartphoneMediaManager.MediaItem> galleryItems = new ArrayList<>();
    private int gallerySelectedIdx = -1;

    private String calcDisplay = "0";
    private double calcAcc = 0.0;
    private String calcOp = "";
    private boolean calcClearNext = true;
    private boolean calcStack16 = false;

    private boolean swRunning = false;
    private long swStartMs = 0L;
    private long swAccumMs = 0L;
    private int alarmHour = 6;
    private int countdownSec = 60;
    private long countdownEndMs = 0L;

    private int guideChapterIdx = 0;
    private String bioScanOutput = "Aim at a mob or crop & tap Scan.";
    private List<String> mobDexResults = new ArrayList<>();
    private List<File> musicTracks = new ArrayList<>();
    private int musicIdx = 0;
    private boolean musicPlaying = false;
    private String craftTab = "xp"; // xp, potion, redstone
    private int craftXpLevel = 30;
    private final SmartphoneAppsHelper.ArcadeState arcade = new SmartphoneAppsHelper.ArcadeState();
    private boolean vaultUnlocked = false;
    private String buildShape = "Circle";
    private int buildRadius = 6;
    private int buildLayer = 0;
    private int cctvChannel = 0;
    private boolean xguardLocked = false;
    private int assignHomeSlotTarget = -1; // 0..2 when assigning from App Drawer

    public XoticSmartphoneScreen(InteractionHand hand) {
        super(Component.literal("Xotic Smartphone"));
        this.hand = hand != null ? hand : InteractionHand.MAIN_HAND;
        restoreInitialState();
    }

    private ItemStack getHeldPhone() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return ItemStack.EMPTY;
        ItemStack st = mc.player.getItemInHand(hand);
        if (st.getItem() instanceof XoticSmartphoneItem) return st;
        ItemStack alt = mc.player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        return alt.getItem() instanceof XoticSmartphoneItem ? alt : ItemStack.EMPTY;
    }

    private String getActiveAccountName() {
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        if (acc != null) return acc.displayUsername;
        return XoticSmartphoneItem.getActiveAccount(getHeldPhone());
    }

    private void restoreInitialState() {
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        ItemStack phone = getHeldPhone();
        String lastApp = XoticSmartphoneItem.getLastApp(phone);
        if (acc == null) {
            currentView = "login";
        } else if (lastApp != null && !lastApp.isEmpty() && !"camera".equals(lastApp) && !"login".equals(lastApp)) {
            currentView = lastApp;
        } else {
            currentView = "home";
        }
    }

    private void computeBounds() {
        int phoneH = Math.min(this.height - 16, 256);
        int phoneW = Math.max(156, (int) (phoneH * 0.62F));
        pX1 = (this.width - phoneW) / 2;
        pY1 = (this.height - phoneH) / 2;
        pX2 = pX1 + phoneW;
        pY2 = pY1 + phoneH;

        sX1 = pX1 + 7;
        sY1 = pY1 + 14;
        sX2 = pX2 - 7;
        sY2 = pY2 - 12;
        dockY = sY2 - 28;
    }

    private void navigateTo(String view) {
        if ("camera".equals(view)) {
            // Exits GUI to full-screen 3D Spyglass-Style Camera Mode
            SmartphoneCameraController.enterCamera(hand, getActiveAccountName());
            return;
        }
        if ("guidebook".equals(view)) {
            if (PatchouliCompatBridge.tryOpenPatchouliBook()) {
                return;
            }
        }
        if (!view.equals(currentView) && !"login".equals(currentView)) {
            backStack.push(currentView);
        }
        currentView = view;
        listScroll = 0;
        gallerySelectedIdx = -1;
        if ("gallery".equals(view)) {
            galleryItems = SmartphoneMediaManager.listGalleryMedia(getActiveAccountName());
        } else if ("xmusic".equals(view)) {
            musicTracks = SmartphoneMediaManager.listXMusicTracks();
        } else if ("mob_dex".equals(view)) {
            mobDexResults = SmartphoneAppsHelper.searchMobDex("", 40);
        }
        saveLastAppToServer(view);
        init();
    }

    private void navigateBack() {
        if ("gallery".equals(currentView) && gallerySelectedIdx >= 0) {
            gallerySelectedIdx = -1;
            init();
            return;
        }
        if ("drawer".equals(currentView)) {
            currentView = "home";
            assignHomeSlotTarget = -1;
            init();
            return;
        }
        if (!backStack.isEmpty()) {
            currentView = backStack.pop();
        } else if (!"home".equals(currentView) && !"login".equals(currentView)) {
            currentView = "home";
        }
        listScroll = 0;
        saveLastAppToServer(currentView);
        init();
    }

    private void saveLastAppToServer(String appId) {
        if (!"login".equals(appId) && !"camera".equals(appId)) {
            ModNetwork.sendToServer(new SmartphoneActionPacket(SmartphoneActionPacket.Action.SAVE_LAST_APP, appId));
        }
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        computeBounds();

        if ("login".equals(currentView) && ClientXoticState.getActiveAccount() != null) {
            currentView = "home";
        }

        int sw = sX2 - sX1;
        int top = sY1 + 16; // Below top status bar

        switch (currentView) {
            case "login" -> {
                inputA = new EditBox(this.font, sX1 + 12, top + 44, sw - 24, 16, Component.literal("User"));
                inputA.setHint(Component.literal("Username"));
                this.addRenderableWidget(inputA);

                inputB = new EditBox(this.font, sX1 + 12, top + 66, sw - 24, 16, Component.literal("Pass"));
                inputB.setHint(Component.literal("Password"));
                inputB.setFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
                this.addRenderableWidget(inputB);

                this.addRenderableWidget(Button.builder(Component.literal("Sign In"), b -> submitAuth(false))
                        .bounds(sX1 + 12, top + 90, (sw - 28) / 2, 18).build());
                this.addRenderableWidget(Button.builder(Component.literal("Create"), b -> submitAuth(true))
                        .bounds(sX1 + 16 + (sw - 28) / 2, top + 90, (sw - 28) / 2, 18).build());
            }
            case "home" -> {
                // Slide-Up App Drawer trigger bar right above the 5-icon Core Dock
                this.addRenderableWidget(Button.builder(Component.literal("^ App Drawer ^"), b -> navigateTo("drawer"))
                        .bounds(sX1 + 24, dockY - 18, sw - 48, 14).build());
            }
            case "drawer" -> {
                inputA = new EditBox(this.font, sX1 + 6, top + 2, sw - 12, 15, Component.literal("Search"));
                inputA.setHint(Component.literal("Search apps..."));
                this.addRenderableWidget(inputA);
            }
            case "settings" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Beta: Recharge 100%"), b ->
                        ModNetwork.sendToServer(new SmartphoneActionPacket(SmartphoneActionPacket.Action.BETA_DEV_RECHARGE, "")))
                        .bounds(sX1 + 8, top + 34, sw - 16, 16).build());

                this.addRenderableWidget(Button.builder(Component.literal("Cycle Accent Theme"), b -> {
                    int[] colors = {0xFF38D9F5, 0xFF42E39B, 0xFFFF77A8, 0xFFF5B841, 0xFF8C7BFF};
                    XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
                    int cur = acc != null ? acc.accentColor : colors[0];
                    int next = colors[0];
                    for (int i = 0; i < colors.length; i++) if (colors[i] == cur) next = colors[(i + 1) % colors.length];
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Wallpaper", "mobile_theme");
                    tag.putInt("Accent", next);
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SET_THEME, getActiveAccountName(), tag));
                }).bounds(sX1 + 8, top + 54, sw - 16, 16).build());

                inputA = new EditBox(this.font, sX1 + 8, top + 84, sw - 16, 15, Component.literal("Old Pass"));
                inputA.setHint(Component.literal("Current Password"));
                inputA.setFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
                this.addRenderableWidget(inputA);

                inputB = new EditBox(this.font, sX1 + 8, top + 102, sw - 16, 15, Component.literal("New Pass"));
                inputB.setHint(Component.literal("New Password"));
                inputB.setFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
                this.addRenderableWidget(inputB);

                this.addRenderableWidget(Button.builder(Component.literal("Change Password"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Old", inputA.getValue());
                    tag.putString("New", inputB.getValue());
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.CHANGE_PASSWORD, getActiveAccountName(), tag));
                }).bounds(sX1 + 8, top + 122, sw - 16, 16).build());

                this.addRenderableWidget(Button.builder(Component.literal("Switch / Sign Out"), b -> {
                    ClientXoticState.applyAccountSync(new CompoundTag());
                    currentView = "login";
                    backStack.clear();
                    init();
                }).bounds(sX1 + 8, top + 146, sw - 16, 16).build());
            }
            case "gps" -> {
                this.addRenderableWidget(Button.builder(Component.literal(gps3DMode ? "3D View" : "2D Map"), b -> {
                    gps3DMode = !gps3DMode;
                    b.setMessage(Component.literal(gps3DMode ? "3D View" : "2D Map"));
                }).bounds(sX1 + 6, top + 2, 54, 14).build());

                inputA = new EditBox(this.font, sX1 + 6, top + 132, sw - 54, 15, Component.literal("WP"));
                inputA.setHint(Component.literal("Waypoint name"));
                this.addRenderableWidget(inputA);

                this.addRenderableWidget(Button.builder(Component.literal("+Save"), b -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null && mc.level != null) {
                        BlockPos bp = mc.player.blockPosition();
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Name", inputA.getValue().isBlank() ? "Base" : inputA.getValue().trim());
                        tag.putString("Dim", mc.level.dimension().location().toString());
                        tag.putInt("X", bp.getX());
                        tag.putInt("Y", bp.getY());
                        tag.putInt("Z", bp.getZ());
                        tag.putInt("Color", 0xFF56E4F8);
                        ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.ADD_WAYPOINT, getActiveAccountName(), tag));
                        inputA.setValue("");
                    }
                }).bounds(sX2 - 44, top + 132, 38, 15).build());
            }
            case "xhub" -> {
                inputA = new EditBox(this.font, sX1 + 6, top + 2, sw - 12, 15, Component.literal("Search XHub"));
                inputA.setHint(Component.literal("Search 12 XHub apps..."));
                this.addRenderableWidget(inputA);
            }
            case "xoticbay" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Shop"), b -> { bayTab = "shop"; init(); })
                        .bounds(sX1 + 4, top + 2, 40, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("Wish"), b -> { bayTab = "wishlist"; init(); })
                        .bounds(sX1 + 46, top + 2, 40, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("Orders"), b -> { bayTab = "orders"; init(); })
                        .bounds(sX1 + 88, top + 2, 48, 14).build());

                if ("shop".equals(bayTab)) {
                    inputA = new EditBox(this.font, sX1 + 4, top + 18, sw - 50, 14, Component.literal("Search"));
                    inputA.setHint(Component.literal("Search XoticBay..."));
                    this.addRenderableWidget(inputA);

                    this.addRenderableWidget(Button.builder(Component.literal(bayCategory.equals("all") ? "All" : (bayCategory.equals("xotic_omnitech") ? "Mod" : "Srv")), b -> {
                        bayCategory = bayCategory.equals("all") ? "xotic_omnitech" : (bayCategory.equals("xotic_omnitech") ? "server_market" : "all");
                        b.setMessage(Component.literal(bayCategory.equals("all") ? "All" : (bayCategory.equals("xotic_omnitech") ? "Mod" : "Srv")));
                    }).bounds(sX2 - 44, top + 18, 40, 14).build());

                    Minecraft mc = Minecraft.getInstance();
                    int px = mc.player != null ? mc.player.blockPosition().getX() : 0;
                    int py = mc.player != null ? mc.player.blockPosition().getY() : 64;
                    int pz = mc.player != null ? mc.player.blockPosition().getZ() : 0;
                    addrXBox = new EditBox(this.font, sX1 + 4, sY2 - 36, 36, 14, Component.literal("X"));
                    addrXBox.setValue(String.valueOf(px));
                    addrYBox = new EditBox(this.font, sX1 + 42, sY2 - 36, 28, 14, Component.literal("Y"));
                    addrYBox.setValue(String.valueOf(py));
                    addrZBox = new EditBox(this.font, sX1 + 72, sY2 - 36, 36, 14, Component.literal("Z"));
                    addrZBox.setValue(String.valueOf(pz));
                    this.addRenderableWidget(addrXBox);
                    this.addRenderableWidget(addrYBox);
                    this.addRenderableWidget(addrZBox);

                    this.addRenderableWidget(Button.builder(Component.literal("Buy(" + bayCart.size() + ")"), b -> submitBayCheckout())
                            .bounds(sX1 + 4, sY2 - 19, sw - 8, 15).build());
                }
            }
            case "gallery" -> {
                this.addRenderableWidget(Button.builder(Component.literal("+ Import"), b -> {
                    SmartphoneMediaManager.openGalleryImportFolder(getActiveAccountName());
                    ClientXoticState.pushToast("Gallery Import", "Drop PNG/JPG/MP4/GIF files into folder & tap Refresh.");
                }).bounds(sX1 + 6, top + 2, 58, 14).build());

                this.addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> {
                    galleryItems = SmartphoneMediaManager.listGalleryMedia(getActiveAccountName());
                }).bounds(sX1 + 68, top + 2, 54, 14).build());

                if (gallerySelectedIdx >= 0 && gallerySelectedIdx < galleryItems.size()) {
                    this.addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
                        SmartphoneMediaManager.deleteGalleryFile(galleryItems.get(gallerySelectedIdx).file());
                        galleryItems = SmartphoneMediaManager.listGalleryMedia(getActiveAccountName());
                        gallerySelectedIdx = -1;
                        init();
                    }).bounds(sX1 + 6, sY2 - 20, 56, 15).build());
                }
            }
            case "calculator" -> {
                this.addRenderableWidget(Button.builder(Component.literal(calcStack16 ? "Stack: 16" : "Stack: 64"), b -> {
                    calcStack16 = !calcStack16;
                    b.setMessage(Component.literal(calcStack16 ? "Stack: 16" : "Stack: 64"));
                }).bounds(sX2 - 60, top + 2, 56, 14).build());
            }
            case "clock" -> {
                this.addRenderableWidget(Button.builder(Component.literal(swRunning ? "Stop" : "Start"), b -> {
                    if (swRunning) { swAccumMs += System.currentTimeMillis() - swStartMs; swRunning = false; }
                    else { swStartMs = System.currentTimeMillis(); swRunning = true; }
                    b.setMessage(Component.literal(swRunning ? "Stop" : "Start"));
                }).bounds(sX1 + 8, top + 72, 56, 15).build());

                this.addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
                    swRunning = false; swAccumMs = 0L; init();
                }).bounds(sX1 + 68, top + 72, 50, 15).build());

                this.addRenderableWidget(Button.builder(Component.literal("Alarm +1h"), b -> alarmHour = (alarmHour + 1) % 24)
                        .bounds(sX1 + 8, top + 114, 62, 15).build());

                this.addRenderableWidget(Button.builder(Component.literal("Timer 60s"), b ->
                        countdownEndMs = System.currentTimeMillis() + countdownSec * 1000L)
                        .bounds(sX1 + 74, top + 114, 60, 15).build());
            }
            case "calendar" -> {
                inputA = new EditBox(this.font, sX1 + 6, sY2 - 36, sw - 54, 15, Component.literal("Reminder"));
                inputA.setHint(Component.literal("Day reminder..."));
                this.addRenderableWidget(inputA);

                this.addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
                    Minecraft mc = Minecraft.getInstance();
                    long day = mc.level != null ? mc.level.getDayTime() / 24000L : 0L;
                    CompoundTag tag = new CompoundTag();
                    tag.putLong("Day", day);
                    tag.putString("Text", inputA.getValue());
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SAVE_CALENDAR, getActiveAccountName(), tag));
                    inputA.setValue("");
                }).bounds(sX2 - 44, sY2 - 36, 38, 15).build());
            }
            case "notepad" -> {
                inputA = new EditBox(this.font, sX1 + 6, top + 2, sw - 12, 15, Component.literal("Title"));
                inputA.setValue("Quick Note");
                this.addRenderableWidget(inputA);

                inputB = new EditBox(this.font, sX1 + 6, top + 21, sw - 12, 15, Component.literal("Body"));
                inputB.setMaxLength(200);
                this.addRenderableWidget(inputB);

                this.addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Title", inputA.getValue());
                    tag.putString("Body", inputB.getValue());
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SAVE_NOTE, getActiveAccountName(), tag));
                }).bounds(sX1 + 6, top + 40, 44, 14).build());

                this.addRenderableWidget(Button.builder(Component.literal("+Coords"), b -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null) {
                        BlockPos bp = mc.player.blockPosition();
                        inputB.setValue((inputB.getValue() + " [" + bp.getX() + "," + bp.getY() + "," + bp.getZ() + "]").trim());
                    }
                }).bounds(sX1 + 54, top + 40, 56, 14).build());
            }
            case "guidebook" -> {
                this.addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> {
                    guideChapterIdx = (guideChapterIdx - 1 + GuidebookContent.CHAPTERS.size()) % GuidebookContent.CHAPTERS.size();
                }).bounds(sX1 + 6, sY2 - 20, 54, 15).build());

                this.addRenderableWidget(Button.builder(Component.literal("Next >"), b -> {
                    guideChapterIdx = (guideChapterIdx + 1) % GuidebookContent.CHAPTERS.size();
                }).bounds(sX2 - 60, sY2 - 20, 54, 15).build());
            }
            case "contacts" -> {
                inputA = new EditBox(this.font, sX1 + 6, top + 2, sw - 48, 15, Component.literal("Account"));
                inputA.setHint(Component.literal("Add Xotic username"));
                this.addRenderableWidget(inputA);

                this.addRenderableWidget(Button.builder(Component.literal("+Add"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Target", inputA.getValue().trim());
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.ADD_CONTACT, getActiveAccountName(), tag));
                    inputA.setValue("");
                }).bounds(sX2 - 38, top + 2, 34, 15).build());
            }
            case "bioscan" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Scan Looked-At Target"), b ->
                        bioScanOutput = SmartphoneAppsHelper.runBioScanProbe(getActiveAccountName()))
                        .bounds(sX1 + 8, top + 4, sw - 16, 16).build());
            }
            case "torch_pro" -> {
                String[] modes = {"NORMAL", "LOW_POWER", "SOS"};
                String[] labels = {"Normal (Bright 14)", "Low-Power (50% Drain)", "SOS Strobe"};
                for (int i = 0; i < modes.length; i++) {
                    final String m = modes[i];
                    this.addRenderableWidget(Button.builder(Component.literal(labels[i]), b ->
                            ModNetwork.sendToServer(new SmartphoneActionPacket(SmartphoneActionPacket.Action.SET_TORCH_MODE, m)))
                            .bounds(sX1 + 8, top + 34 + i * 24, sw - 16, 18).build());
                }
            }
            case "xguard" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Trigger Loud Ring"), b ->
                        ModNetwork.sendToServer(new SmartphoneActionPacket(SmartphoneActionPacket.Action.XGUARD_RING, "")))
                        .bounds(sX1 + 8, top + 58, sw - 16, 18).build());

                this.addRenderableWidget(Button.builder(Component.literal(xguardLocked ? "Remote Lock: ON" : "Remote Lock: OFF"), b -> {
                    xguardLocked = !xguardLocked;
                    b.setMessage(Component.literal(xguardLocked ? "Remote Lock: ON" : "Remote Lock: OFF"));
                }).bounds(sX1 + 8, top + 82, sw - 16, 18).build());
            }
            case "xchat" -> {
                inputA = new EditBox(this.font, sX1 + 6, sY2 - 54, sw - 12, 14, Component.literal("To"));
                inputA.setHint(Component.literal("Recipient account"));
                this.addRenderableWidget(inputA);

                inputB = new EditBox(this.font, sX1 + 6, sY2 - 37, sw - 50, 14, Component.literal("Msg"));
                inputB.setHint(Component.literal("Message..."));
                this.addRenderableWidget(inputB);

                this.addRenderableWidget(Button.builder(Component.literal("Send"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Target", inputA.getValue().trim());
                    tag.putString("Text", inputB.getValue());
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SEND_CHAT, getActiveAccountName(), tag));
                    inputB.setValue("");
                }).bounds(sX2 - 42, sY2 - 37, 36, 14).build());

                this.addRenderableWidget(Button.builder(Component.literal("Send My Coords"), b -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null && !inputA.getValue().isBlank()) {
                        BlockPos bp = mc.player.blockPosition();
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Target", inputA.getValue().trim());
                        tag.putString("Text", "My Coords: " + bp.getX() + ", " + bp.getY() + ", " + bp.getZ());
                        ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SEND_CHAT, getActiveAccountName(), tag));
                    }
                }).bounds(sX1 + 6, sY2 - 19, sw - 12, 14).build());
            }
            case "xtrade" -> {
                inputA = new EditBox(this.font, sX1 + 6, top + 2, 56, 15, Component.literal("Price"));
                inputA.setValue("250");
                this.addRenderableWidget(inputA);

                this.addRenderableWidget(Button.builder(Component.literal("List Held Item"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putLong("Price", Math.max(1L, parseLong(inputA.getValue(), 100L)));
                    ModNetwork.sendToServer(new EconomyActionPacket(EconomyActionPacket.Action.XTRADE_LIST_HELD, tag));
                }).bounds(sX1 + 66, top + 2, sw - 72, 15).build());
            }
            case "mob_dex" -> {
                inputA = new EditBox(this.font, sX1 + 6, top + 2, sw - 12, 15, Component.literal("Filter"));
                inputA.setHint(Component.literal("Search vanilla/modded mobs"));
                inputA.setResponder(q -> mobDexResults = SmartphoneAppsHelper.searchMobDex(q, 40));
                this.addRenderableWidget(inputA);
            }
            case "xmusic" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Open MP3 Folder"), b -> {
                    SmartphoneMediaManager.openXMusicFolder();
                    musicTracks = SmartphoneMediaManager.listXMusicTracks();
                }).bounds(sX1 + 6, top + 2, sw - 12, 15).build());

                this.addRenderableWidget(Button.builder(Component.literal("<<"), b -> {
                    if (!musicTracks.isEmpty()) musicIdx = (musicIdx - 1 + musicTracks.size()) % musicTracks.size();
                }).bounds(sX1 + 12, sY2 - 24, 32, 16).build());

                this.addRenderableWidget(Button.builder(Component.literal(musicPlaying ? "Pause" : "Play"), b -> {
                    if (!musicTracks.isEmpty()) musicPlaying = !musicPlaying;
                    b.setMessage(Component.literal(musicPlaying ? "Pause" : "Play"));
                }).bounds(sX1 + 48, sY2 - 24, 48, 16).build());

                this.addRenderableWidget(Button.builder(Component.literal(">>"), b -> {
                    if (!musicTracks.isEmpty()) musicIdx = (musicIdx + 1) % musicTracks.size();
                }).bounds(sX1 + 100, sY2 - 24, 32, 16).build());
            }
            case "craft_companion" -> {
                this.addRenderableWidget(Button.builder(Component.literal("XP"), b -> { craftTab = "xp"; init(); })
                        .bounds(sX1 + 4, top + 2, 34, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("Potions"), b -> { craftTab = "potion"; init(); })
                        .bounds(sX1 + 40, top + 2, 48, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("Redstone"), b -> { craftTab = "redstone"; init(); })
                        .bounds(sX1 + 90, top + 2, 50, 14).build());
                if ("xp".equals(craftTab)) {
                    this.addRenderableWidget(Button.builder(Component.literal("-5 Lvl"), b -> craftXpLevel = Math.max(1, craftXpLevel - 5))
                            .bounds(sX1 + 8, top + 56, 52, 15).build());
                    this.addRenderableWidget(Button.builder(Component.literal("+5 Lvl"), b -> craftXpLevel = Math.min(100, craftXpLevel + 5))
                            .bounds(sX1 + 66, top + 56, 52, 15).build());
                }
            }
            case "xplay" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Snake"), b -> { arcade.game = "snake"; arcade.resetSnake(); init(); })
                        .bounds(sX1 + 4, top + 2, 42, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("2048"), b -> { arcade.game = "2048"; arcade.reset2048(); init(); })
                        .bounds(sX1 + 48, top + 2, 38, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("Mines"), b -> { arcade.game = "minesweeper"; arcade.resetMines(); init(); })
                        .bounds(sX1 + 88, top + 2, 46, 14).build());
            }
            case "xoticvault" -> {
                if (!vaultUnlocked) {
                    inputA = new EditBox(this.font, sX1 + 14, top + 46, sw - 28, 16, Component.literal("PIN"));
                    inputA.setHint(Component.literal("4-Digit Vault PIN"));
                    inputA.setFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
                    this.addRenderableWidget(inputA);

                    this.addRenderableWidget(Button.builder(Component.literal("Unlock / Set PIN"), b -> {
                        if (!inputA.getValue().isBlank()) {
                            CompoundTag tag = new CompoundTag();
                            tag.putString("Pin", inputA.getValue());
                            ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SET_VAULT_PIN, getActiveAccountName(), tag));
                            vaultUnlocked = true;
                            init();
                        }
                    }).bounds(sX1 + 14, top + 68, sw - 28, 16).build());
                } else {
                    inputA = new EditBox(this.font, sX1 + 6, top + 2, sw - 12, 15, Component.literal("Secret Title"));
                    inputA.setHint(Component.literal("Secret label"));
                    this.addRenderableWidget(inputA);
                    inputB = new EditBox(this.font, sX1 + 6, top + 20, sw - 12, 15, Component.literal("Secret Data"));
                    inputB.setHint(Component.literal("Base coords / vault note"));
                    this.addRenderableWidget(inputB);
                    this.addRenderableWidget(Button.builder(Component.literal("Store in Vault"), b -> {
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Title", inputA.getValue());
                        tag.putString("Body", inputB.getValue());
                        ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SAVE_VAULT_NOTE, getActiveAccountName(), tag));
                        inputB.setValue("");
                    }).bounds(sX1 + 6, top + 38, sw - 12, 15).build());
                }
            }
            case "cctv_viewer" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Prev Cam"), b -> cctvChannel = (cctvChannel + 4) % 5)
                        .bounds(sX1 + 6, sY2 - 22, 60, 15).build());
                this.addRenderableWidget(Button.builder(Component.literal("Next Cam"), b -> cctvChannel = (cctvChannel + 1) % 5)
                        .bounds(sX2 - 66, sY2 - 22, 60, 15).build());
            }
            case "buildcalc" -> {
                String[] shapes = {"Circle", "Sphere", "Dome", "Arch", "Spiral"};
                this.addRenderableWidget(Button.builder(Component.literal("Shape: " + buildShape), b -> {
                    for (int i = 0; i < shapes.length; i++) {
                        if (shapes[i].equals(buildShape)) { buildShape = shapes[(i + 1) % shapes.length]; break; }
                    }
                    b.setMessage(Component.literal("Shape: " + buildShape));
                }).bounds(sX1 + 6, top + 2, 76, 14).build());

                this.addRenderableWidget(Button.builder(Component.literal("R-"), b -> buildRadius = Math.max(2, buildRadius - 1))
                        .bounds(sX1 + 84, top + 2, 24, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("R+"), b -> buildRadius = Math.min(14, buildRadius + 1))
                        .bounds(sX1 + 110, top + 2, 24, 14).build());

                this.addRenderableWidget(Button.builder(Component.literal("Layer-"), b -> buildLayer = Math.max(-buildRadius, buildLayer - 1))
                        .bounds(sX1 + 6, sY2 - 20, 52, 14).build());
                this.addRenderableWidget(Button.builder(Component.literal("Layer+"), b -> buildLayer = Math.min(buildRadius, buildLayer + 1))
                        .bounds(sX2 - 58, sY2 - 20, 52, 14).build());
            }
            default -> {}
        }
    }

    private void submitAuth(boolean register) {
        if (inputA == null || inputB == null) return;
        String u = inputA.getValue().trim();
        String p = inputB.getValue();
        if (u.isEmpty()) return;
        CompoundTag tag = new CompoundTag();
        tag.putString("Password", p);
        ModNetwork.sendToServer(new AccountActionPacket(
                register ? AccountActionPacket.Action.REGISTER : AccountActionPacket.Action.LOGIN, u, tag));
        ModNetwork.sendToServer(new SmartphoneActionPacket(SmartphoneActionPacket.Action.SET_ACTIVE_ACCOUNT, u));
    }

    private void submitBayCheckout() {
        if (bayCart.isEmpty()) return;
        CompoundTag tag = new CompoundTag();
        tag.putString("Account", getActiveAccountName());
        tag.putInt("X", (int) parseLong(addrXBox != null ? addrXBox.getValue() : "0", 0L));
        tag.putInt("Y", (int) parseLong(addrYBox != null ? addrYBox.getValue() : "64", 64L));
        tag.putInt("Z", (int) parseLong(addrZBox != null ? addrZBox.getValue() : "0", 0L));
        ListTag cart = new ListTag();
        bayCart.forEach((id, cnt) -> {
            CompoundTag row = new CompoundTag();
            row.putString("EntryId", id);
            row.putInt("Count", cnt);
            cart.add(row);
        });
        tag.put("Cart", cart);
        ModNetwork.sendToServer(new DeliveryActionPacket(DeliveryActionPacket.Action.CHECKOUT_XOTICBAY, tag));
        bayCart.clear();
        init();
    }

    private static long parseLong(String s, long def) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }

    @Override
    public void tick() {
        super.tick();
        if ("login".equals(currentView) && ClientXoticState.getActiveAccount() != null) {
            currentView = "home";
            init();
        }
        if ("xplay".equals(currentView)) {
            arcade.tickSnake(getActiveAccountName());
        }
    }

    @Override
    public void onClose() {
        // Esc closes phone while preserving currentView for last-app resume
        saveLastAppToServer(currentView);
        super.onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Shift + Backspace = Back navigation inside Smartphone OS
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && Screen.hasShiftDown()) {
            navigateBack();
            return true;
        }
        // XPlay arrow / WASD controls
        if ("xplay".equals(currentView)) {
            if ("snake".equals(arcade.game)) {
                if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_W) { arcade.sDx = 0; arcade.sDy = -1; return true; }
                if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_S) { arcade.sDx = 0; arcade.sDy = 1; return true; }
                if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) { arcade.sDx = -1; arcade.sDy = 0; return true; }
                if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) { arcade.sDx = 1; arcade.sDy = 0; return true; }
            } else if ("2048".equals(arcade.game)) {
                if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A) { arcade.move2048(0, getActiveAccountName()); return true; }
                if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D) { arcade.move2048(1, getActiveAccountName()); return true; }
                if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_W) { arcade.move2048(2, getActiveAccountName()); return true; }
                if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_S) { arcade.move2048(3, getActiveAccountName()); return true; }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        computeBounds();

        // 1. Unaltered Ceramic Smartphone Bezel Silhouette (#DCD9CF frame, #262A30 core, #85EDF9 cyan side LEDs)
        g.fill(pX1 - 2, pY1 - 2, pX2 + 2, pY2 + 2, 0xFF262A30);
        g.fill(pX1, pY1, pX2, pY2, 0xFFDCD9CF);
        // Side cyan LED strips
        int midY = (pY1 + pY2) / 2;
        g.fill(pX1 - 2, midY - 22, pX1, midY + 22, 0xFF85EDF9);
        g.fill(pX2, midY - 22, pX2 + 2, midY + 22, 0xFF85EDF9);
        // Top camera notch & bottom home pill
        g.fill((pX1 + pX2) / 2 - 14, pY1 + 4, (pX1 + pX2) / 2 + 14, pY1 + 9, 0xFF1A1E24);
        g.fill((pX1 + pX2) / 2 - 18, pY2 - 7, (pX1 + pX2) / 2 + 18, pY2 - 4, 0xFF56E4F8);

        // 2. Screen Glass Backdrop
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        int accent = acc != null ? acc.accentColor : 0xFF38D9F5;
        g.fill(sX1 - 1, sY1 - 1, sX2 + 1, sY2 + 1, 0xFF1A252B);
        g.fillGradient(sX1, sY1, sX2, sY2, (accent & 0x00FFFFFF) | 0x33000000, 0xFF0C1620);

        // 3. Top Status Bar (Time, Date, Active Account, Battery %)
        renderTopStatusBar(g);

        // 4. Active Screen Content
        int top = sY1 + 16;
        if ("login".equals(currentView)) {
            g.drawCenteredString(this.font, "XOTIC SMARTPHONE", (sX1 + sX2) / 2, top + 12, 0xFF77E9FA);
            g.drawCenteredString(this.font, "Sign in or create account", (sX1 + sX2) / 2, top + 25, 0xFFB0F5FE);
            g.drawCenteredString(this.font, "Shared with Desktop PC", (sX1 + sX2) / 2, top + 120, 0xFF7F9BA8);
        } else if ("home".equals(currentView)) {
            renderHomeScreen(g, mouseX, mouseY);
        } else if ("drawer".equals(currentView)) {
            renderAppDrawer(g, mouseX, mouseY);
        } else {
            renderAppHeader(g);
            renderAppBody(g, top, mouseX, mouseY);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderTopStatusBar(GuiGraphics g) {
        g.fill(sX1, sY1, sX2, sY1 + 14, 0xDD0B151E);
        Minecraft mc = Minecraft.getInstance();
        long dayTime = mc.level != null ? mc.level.getDayTime() : 0L;
        long day = dayTime / 24000L;
        long tod = dayTime % 24000L;
        int hr = (int) ((tod / 1000L + 6) % 24);
        int mn = (int) ((tod % 1000L) * 60 / 1000L);
        String timeStr = String.format("%02d:%02d D%d", hr, mn, day);
        g.drawString(this.font, timeStr, sX1 + 4, sY1 + 3, 0xFFD7FDFF, false);

        int bat = XoticSmartphoneItem.getBatteryPercent(getHeldPhone());
        String right = bat + "%";
        g.drawString(this.font, right, sX2 - this.font.width(right) - 4, sY1 + 3, bat > 20 ? 0xFF52E5A8 : 0xFFFF5555, false);
    }

    private void renderAppHeader(GuiGraphics g) {
        SmartphoneAppRegistry.AppInfo info = SmartphoneAppRegistry.get(currentView);
        String title = info != null ? info.name() : currentView;
        g.fill(sX1, sY1 + 14, sX2, sY1 + 25, 0xCC132635);
        g.drawString(this.font, "<", sX1 + 4, sY1 + 16, 0xFF77E9FA, false);
        g.drawCenteredString(this.font, title, (sX1 + sX2) / 2, sY1 + 16, 0xFFFFFFFF);
    }

    private void renderHomeScreen(GuiGraphics g, int mouseX, int mouseY) {
        int cx = (sX1 + sX2) / 2;
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();

        // Large Clock & Date Widget
        Minecraft mc = Minecraft.getInstance();
        long dayTime = mc.level != null ? mc.level.getDayTime() : 0L;
        long day = dayTime / 24000L;
        long tod = dayTime % 24000L;
        int hr = (int) ((tod / 1000L + 6) % 24);
        int mn = (int) ((tod % 1000L) * 60 / 1000L);
        g.drawCenteredString(this.font, String.format("%02d:%02d", hr, mn), cx, sY1 + 28, 0xFFEAFBFF);
        g.drawCenteredString(this.font, "Day " + day + " | " + getActiveAccountName(), cx, sY1 + 41, 0xFF77E9FA);
        g.drawCenteredString(this.font, NumberFormat.getNumberInstance(Locale.US).format(ClientXoticState.getBalance()) + " XZ", cx, sY1 + 54, 0xFF52E5A8);

        // 3 Custom Home Screen Slots above the dock (tap empty slot to assign from App Drawer)
        int slotY = dockY - 56;
        int slotW = 36;
        int gap = 8;
        int startX = cx - (slotW * 3 + gap * 2) / 2;
        g.drawCenteredString(this.font, "Pinned Slots (Tap to open/pin)", cx, slotY - 11, 0xFF8AA8B8);

        for (int i = 0; i < 3; i++) {
            int sx = startX + i * (slotW + gap);
            String appId = (acc != null && acc.customHomeSlots[i] != null) ? acc.customHomeSlots[i] : "";
            SmartphoneAppRegistry.AppInfo info = SmartphoneAppRegistry.get(appId);
            boolean hov = mouseX >= sx && mouseX <= sx + slotW && mouseY >= slotY && mouseY <= slotY + 30;
            g.fill(sx, slotY, sx + slotW, slotY + 30, hov ? 0x6656E4F8 : 0x5510202C);
            if (info != null) {
                drawAppTile(g, info, sx + 9, slotY + 2, 18);
                g.drawCenteredString(this.font, trim(info.shortLabel(), 6), sx + slotW / 2, slotY + 21, 0xFFEAFBFF);
            } else {
                g.drawCenteredString(this.font, "+", sx + slotW / 2, slotY + 10, 0xFF77E9FA);
            }
        }

        // Fixed 5-Icon Bottom Core Dock: Camera | GPS | Settings (Center) | XHub | XoticBay
        g.fill(sX1 + 2, dockY, sX2 - 2, sY2 - 1, 0xCC0D1B26);
        g.fill(sX1 + 2, dockY, sX2 - 2, dockY + 1, 0xFF56E4F8);
        List<SmartphoneAppRegistry.AppInfo> dock = SmartphoneAppRegistry.getDockApps();
        int cellW = (sX2 - sX1 - 4) / 5;
        for (int i = 0; i < dock.size(); i++) {
            SmartphoneAppRegistry.AppInfo app = dock.get(i);
            int ix = sX1 + 2 + i * cellW + (cellW - 18) / 2;
            int iy = dockY + 3;
            boolean hov = mouseX >= sX1 + 2 + i * cellW && mouseX <= sX1 + 2 + (i + 1) * cellW && mouseY >= dockY && mouseY <= sY2;
            if (hov) g.fill(ix - 2, iy - 1, ix + 20, iy + 23, 0x4456E4F8);
            drawAppTile(g, app, ix, iy, 18);
            g.drawCenteredString(this.font, trim(app.shortLabel(), 5), ix + 9, iy + 18, 0xFFD7FDFF);
        }
    }

    private void renderAppDrawer(GuiGraphics g, int mouseX, int mouseY) {
        int top = sY1 + 36;
        if (assignHomeSlotTarget >= 0) {
            g.drawCenteredString(this.font, "Tap any app to pin -> Slot #" + (assignHomeSlotTarget + 1), (sX1 + sX2) / 2, top - 2, 0xFFFFD166);
            top += 10;
        }
        List<SmartphoneAppRegistry.AppInfo> apps = getFilteredDrawerApps();
        int cols = 4;
        int cellW = (sX2 - sX1 - 8) / cols;
        int rowH = 34;
        int visibleRows = Math.max(3, (sY2 - top - 4) / rowH);

        for (int i = 0; i < visibleRows * cols; i++) {
            int idx = listScroll * cols + i;
            if (idx >= apps.size()) break;
            SmartphoneAppRegistry.AppInfo app = apps.get(idx);
            int ax = sX1 + 4 + (i % cols) * cellW;
            int ay = top + (i / cols) * rowH;
            boolean hov = mouseX >= ax && mouseX <= ax + cellW - 2 && mouseY >= ay && mouseY <= ay + rowH - 2;
            if (hov) g.fill(ax, ay, ax + cellW - 2, ay + rowH - 2, 0x4456E4F8);
            drawAppTile(g, app, ax + (cellW - 18) / 2, ay + 2, 18);
            g.drawCenteredString(this.font, trim(app.shortLabel(), 6), ax + cellW / 2, ay + 22, 0xFFEAFBFF);
        }
    }

    private void drawAppTile(GuiGraphics g, SmartphoneAppRegistry.AppInfo app, int x, int y, int size) {
        // Draws custom PNG app icon when resource pack texture is present, with crisp color badge fallback
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF1A252B);
        g.fill(x, y, x + size, y + size, app.accentColor());
        if (Minecraft.getInstance().getResourceManager().getResource(app.icon()).isPresent()) {
            g.blit(app.icon(), x, y, 0, 0, size, size, size, size);
        } else {
            String initials = app.shortLabel().substring(0, Math.min(2, app.shortLabel().length())).toUpperCase(Locale.ROOT);
            g.drawCenteredString(this.font, initials, x + size / 2, y + (size - 8) / 2, 0xFF0A141D);
        }
    }

    private void renderAppBody(GuiGraphics g, int top, int mouseX, int mouseY) {
        int y = top + 12;
        int sw = sX2 - sX1;
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        Minecraft mc = Minecraft.getInstance();

        switch (currentView) {
            case "settings" -> {
                g.drawString(this.font, "Account: " + getActiveAccountName(), sX1 + 8, y, 0xFF77E9FA, false);
                g.drawString(this.font, "Battery: " + XoticSmartphoneItem.getBatteryPercent(getHeldPhone()) + "% (7d max)", sX1 + 8, y + 11, 0xFF52E5A8, false);
            }
            case "gps" -> {
                if (mc.player != null && mc.level != null) {
                    BlockPos bp = mc.player.blockPosition();
                    g.drawString(this.font, bp.getX() + ", " + bp.getY() + ", " + bp.getZ(), sX1 + 64, top + 5, 0xFFEAFBFF, false);
                    SmartphoneAppsHelper.renderGpsTerrainMap(g, this.font, sX1 + 6, top + 20, sw - 12, 82, gps3DMode, gps3DYaw);

                    // Nether/Overworld Portal Calculator (x8 / /8)
                    boolean inNether = mc.level.dimension().location().getPath().contains("nether");
                    int px = inNether ? bp.getX() * 8 : bp.getX() / 8;
                    int pz = inNether ? bp.getZ() * 8 : bp.getZ() / 8;
                    g.drawString(this.font, (inNether ? "Overworld: " : "Nether: ") + px + ", " + pz, sX1 + 6, top + 106, 0xFFFFB347, false);

                    BlockPos death = SmartphoneHardwareManager.getLastDeathPos(mc.player.getUUID());
                    if (death != null) {
                        g.drawString(this.font, "Death: " + death.getX() + "," + death.getY() + "," + death.getZ(), sX1 + 6, top + 118, 0xFFFF6B6B, false);
                    }
                    if (acc != null) {
                        int wy = top + 152;
                        for (int i = 0; i < Math.min(3, acc.waypoints.size()); i++) {
                            XoticAccountsData.Waypoint wp = acc.waypoints.get(i);
                            g.drawString(this.font, "* " + trim(wp.name, 10) + " (" + wp.x + "," + wp.z + ")", sX1 + 6, wy + i * 11, 0xFF77E9FA, false);
                        }
                    }
                }
            }
            case "xhub" -> {
                List<SmartphoneAppRegistry.AppInfo> xhub = getFilteredXHubApps();
                int rowY = top + 22;
                int vis = Math.max(4, (sY2 - rowY - 4) / 24);
                for (int i = 0; i < vis; i++) {
                    int idx = listScroll + i;
                    if (idx >= xhub.size()) break;
                    SmartphoneAppRegistry.AppInfo app = xhub.get(idx);
                    int ry = rowY + i * 24;
                    boolean installed = acc != null && acc.installedXHubApps.contains(app.id());
                    g.fill(sX1 + 4, ry, sX2 - 4, ry + 22, 0xFF152836);
                    drawAppTile(g, app, sX1 + 6, ry + 2, 16);
                    g.drawString(this.font, trim(app.name(), 12), sX1 + 26, ry + 3, 0xFFFFFFFF, false);
                    g.drawString(this.font, app.category(), sX1 + 26, ry + 12, 0xFF77E9FA, false);

                    int bx = sX2 - 44;
                    g.fill(bx, ry + 4, bx + 38, ry + 18, installed ? 0xFFA8323B : 0xFF24966C);
                    g.drawCenteredString(this.font, installed ? "Del" : "Get", bx + 19, ry + 7, 0xFFFFFFFF);
                }
            }
            case "xoticbay" -> {
                if ("shop".equals(bayTab)) {
                    List<XoticServerCatalogData.CatalogItemEntry> list = getFilteredBayEntries();
                    int rowY = top + 36;
                    int vis = Math.max(3, (sY2 - 42 - rowY) / 22);
                    for (int i = 0; i < vis; i++) {
                        int idx = listScroll + i;
                        if (idx >= list.size()) break;
                        XoticServerCatalogData.CatalogItemEntry e = list.get(idx);
                        int ry = rowY + i * 22;
                        g.fill(sX1 + 4, ry, sX2 - 4, ry + 20, 0xFF172B3A);
                        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(e.itemId));
                        ItemStack st = (item != null && item != Items.AIR) ? new ItemStack(item, e.quantity) : new ItemStack(Items.BARRIER);
                        g.renderItem(st, sX1 + 5, ry + 2);
                        g.drawString(this.font, trim(st.getHoverName().getString(), 11), sX1 + 23, ry + 2, 0xFFFFFFFF, false);
                        g.drawString(this.font, e.price + " XZ", sX1 + 23, ry + 11, 0xFF77E9FA, false);

                        int bx = sX2 - 32;
                        g.fill(bx, ry + 3, bx + 26, ry + 17, 0xFF248C68);
                        g.drawCenteredString(this.font, "+", bx + 13, ry + 6, 0xFFFFFFFF);
                    }
                } else if ("orders".equals(bayTab) && acc != null) {
                    int rowY = top + 22;
                    for (int i = 0; i < Math.min(7, acc.orderHistory.size()); i++) {
                        XoticAccountsData.OrderRecord r = acc.orderHistory.get(i);
                        int ry = rowY + i * 22;
                        g.fill(sX1 + 4, ry, sX2 - 4, ry + 20, 0xFF152533);
                        g.drawString(this.font, trim(r.summary, 20), sX1 + 7, ry + 2, 0xFFFFFFFF, false);
                        g.drawString(this.font, r.status + " | " + r.totalCost + "XZ", sX1 + 7, ry + 11, 0xFF77E9FA, false);
                    }
                } else if (acc != null) {
                    g.drawCenteredString(this.font, "Wishlist (" + acc.wishlist.size() + " saved)", (sX1 + sX2) / 2, top + 40, 0xFF77E9FA);
                }
            }
            case "gallery" -> {
                if (gallerySelectedIdx >= 0 && gallerySelectedIdx < galleryItems.size()) {
                    SmartphoneMediaManager.MediaItem item = galleryItems.get(gallerySelectedIdx);
                    g.drawCenteredString(this.font, trim(item.name(), 22), (sX1 + sX2) / 2, top + 22, 0xFFFFFFFF);
                    ResourceLocation tex = SmartphoneMediaManager.getOrLoadPngTexture(item.file());
                    if (tex != null) {
                        g.blit(tex, sX1 + 8, top + 36, 0, 0, sw - 16, 110, sw - 16, 110);
                    } else {
                        g.fill(sX1 + 8, top + 36, sX2 - 8, top + 146, 0xFF10202C);
                        g.drawCenteredString(this.font, item.isVideo() ? "[VIDEO FILE]" : "[IMAGE FILE]", (sX1 + sX2) / 2, top + 84, 0xFF77E9FA);
                        g.drawCenteredString(this.font, item.sizeKb() + " KB", (sX1 + sX2) / 2, top + 98, 0xFFB0F5FE);
                    }
                } else if (galleryItems.isEmpty()) {
                    g.drawCenteredString(this.font, "No photos or videos yet.", (sX1 + sX2) / 2, top + 64, 0xFFB0F5FE);
                    g.drawCenteredString(this.font, "Use Camera or + Import!", (sX1 + sX2) / 2, top + 78, 0xFF77E9FA);
                } else {
                    for (int i = 0; i < Math.min(7, galleryItems.size()); i++) {
                        int idx = listScroll + i;
                        if (idx >= galleryItems.size()) break;
                        SmartphoneMediaManager.MediaItem it = galleryItems.get(idx);
                        int ry = top + 22 + i * 20;
                        g.fill(sX1 + 6, ry, sX2 - 6, ry + 18, 0xFF172B3A);
                        String tag = it.isVideo() ? "[VID] " : "[IMG] ";
                        g.drawString(this.font, trim(tag + it.name(), 22), sX1 + 9, ry + 5, 0xFFEAFBFF, false);
                    }
                }
            }
            case "calculator" -> {
                g.fill(sX1 + 6, top + 20, sX2 - 6, top + 40, 0xFF0A141C);
                g.drawString(this.font, calcDisplay, sX1 + 10, top + 26, 0xFF77E9FA, false);
                try {
                    long v = (long) Double.parseDouble(calcDisplay);
                    int st = calcStack16 ? 16 : 64;
                    if (v >= 0) {
                        g.drawString(this.font, (v / st) + "x" + st + " + " + (v % st), sX1 + 8, top + 44, 0xFF52E5A8, false);
                    }
                } catch (Exception ignored) {}

                String[] keys = {"7","8","9","/","4","5","6","*","1","2","3","-","C","0","=","+"};
                int kw = (sw - 20) / 4;
                for (int i = 0; i < keys.length; i++) {
                    int kx = sX1 + 6 + (i % 4) * (kw + 2);
                    int ky = top + 58 + (i / 4) * 24;
                    g.fill(kx, ky, kx + kw, ky + 21, 0xFF1B3345);
                    g.drawCenteredString(this.font, keys[i], kx + kw / 2, ky + 7, 0xFFFFFFFF);
                }
            }
            case "clock" -> {
                long dt = mc.level != null ? mc.level.getDayTime() : 0L;
                long tod = dt % 24000L;
                g.drawString(this.font, String.format("World: %02d:%02d (Day %d)", (int) ((tod / 1000L + 6) % 24), (int) ((tod % 1000L) * 60 / 1000L), dt / 24000L), sX1 + 8, top + 16, 0xFF77E9FA, false);
                g.drawString(this.font, "PC Time: " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")), sX1 + 8, top + 30, 0xFFEAFBFF, false);
                long swMs = swAccumMs + (swRunning ? System.currentTimeMillis() - swStartMs : 0L);
                g.drawString(this.font, String.format("Stopwatch: %02d:%02d.%d", swMs / 60000, (swMs / 1000) % 60, (swMs / 100) % 10), sX1 + 8, top + 54, 0xFFFFD166, false);
                g.drawString(this.font, String.format("Alarm Set: %02d:00", alarmHour), sX1 + 8, top + 98, 0xFF52E5A8, false);
                if (countdownEndMs > System.currentTimeMillis()) {
                    long rem = (countdownEndMs - System.currentTimeMillis()) / 1000L;
                    g.drawString(this.font, "Countdown: " + rem + "s", sX1 + 8, top + 136, 0xFFFF8C69, false);
                }
            }
            case "calendar" -> {
                long day = mc.level != null ? mc.level.getDayTime() / 24000L : 0L;
                String[] moons = {"Full Moon", "Waning Gibbous", "Last Quarter", "Waning Crescent", "New Moon", "Waxing Crescent", "First Quarter", "Waxing Gibbous"};
                g.drawString(this.font, "Day " + day + " (Week " + ((day / 7) + 1) + ")", sX1 + 6, top + 14, 0xFF77E9FA, false);
                g.drawString(this.font, "Moon: " + moons[(int) (day % 8)], sX1 + 6, top + 26, 0xFFEAFBFF, false);

                // Highlight ATM Loan Due Dates in red
                int ly = top + 44;
                g.drawString(this.font, "Loan Due Dates:", sX1 + 6, ly, 0xFFFF6B6B, false);
                ly += 12;
                for (XoticEconomyData.LoanContract l : ClientXoticState.getLoans()) {
                    if (l.status == XoticEconomyData.LoanStatus.ACTIVE || l.status == XoticEconomyData.LoanStatus.DEFAULTED) {
                        g.drawString(this.font, "Day " + l.dueGameDay + ": " + l.totalDue + "XZ (" + l.status + ")", sX1 + 6, ly, 0xFFFF5555, false);
                        ly += 11;
                    }
                }
                if (acc != null && !acc.calendarNotes.isEmpty()) {
                    ly += 6;
                    g.drawString(this.font, "Notes:", sX1 + 6, ly, 0xFF52E5A8, false);
                    ly += 11;
                    for (var entry : acc.calendarNotes.entrySet()) {
                        if (ly > sY2 - 48) break;
                        g.drawString(this.font, "D" + entry.getKey() + ": " + trim(entry.getValue(), 17), sX1 + 6, ly, 0xFFEAFBFF, false);
                        ly += 11;
                    }
                }
            }
            case "notepad" -> {
                if (acc != null) {
                    int ny = top + 60;
                    for (var entry : acc.notes.entrySet()) {
                        if (ny > sY2 - 14) break;
                        g.fill(sX1 + 6, ny, sX2 - 6, ny + 14, 0xFF162A38);
                        g.drawString(this.font, trim(entry.getKey() + ": " + entry.getValue(), 22), sX1 + 8, ny + 3, 0xFFEAFBFF, false);
                        ny += 16;
                    }
                }
            }
            case "guidebook" -> {
                GuidebookContent.Chapter ch = GuidebookContent.CHAPTERS.get(guideChapterIdx);
                g.drawString(this.font, trim(ch.title(), 23), sX1 + 6, top + 14, 0xFF77E9FA, false);
                g.drawString(this.font, trim(ch.subtitle(), 24), sX1 + 6, top + 25, 0xFFFFD166, false);
                int py = top + 39;
                for (String para : ch.paragraphs()) {
                    for (FormattedCharSequence line : this.font.split(Component.literal(para), sw - 12)) {
                        if (py > sY2 - 30) break;
                        g.drawString(this.font, line, sX1 + 6, py, 0xFFEAFBFF, false);
                        py += 9;
                    }
                    py += 4;
                }
            }
            case "contacts" -> {
                if (acc != null) {
                    int cy = top + 24;
                    for (int i = 0; i < Math.min(8, acc.contacts.size()); i++) {
                        g.fill(sX1 + 6, cy + i * 18, sX2 - 6, cy + i * 18 + 16, 0xFF162B3A);
                        g.drawString(this.font, acc.contacts.get(i), sX1 + 10, cy + i * 18 + 4, 0xFFFFFFFF, false);
                    }
                }
            }
            case "weather_radar" -> {
                int wy = top + 18;
                for (FormattedCharSequence line : this.font.split(Component.literal(SmartphoneAppsHelper.getWeatherLightSummary()), sw - 12)) {
                    g.drawString(this.font, line, sX1 + 6, wy, 0xFF77E9FA, false);
                    wy += 11;
                }
                if (mc.player != null) {
                    int cx = mc.player.chunkPosition().x;
                    int cz = mc.player.chunkPosition().z;
                    boolean slime = SmartphoneAppsHelper.isSlimeChunk(0L, cx, cz);
                    g.drawString(this.font, "Chunk: [" + cx + ", " + cz + "]", sX1 + 6, wy + 12, 0xFFEAFBFF, false);
                    g.drawString(this.font, slime ? "SLIME CHUNK SIGNAL!" : "Standard Chunk", sX1 + 6, wy + 24, slime ? 0xFF52E5A8 : 0xFF9EB4C2, false);
                }
            }
            case "bioscan" -> {
                int by = top + 26;
                for (FormattedCharSequence line : this.font.split(Component.literal(bioScanOutput), sw - 12)) {
                    g.drawString(this.font, line, sX1 + 6, by, 0xFF52E5A8, false);
                    by += 10;
                }
                g.drawString(this.font, "Scanned Database (" + (acc != null ? acc.bioScanMobs.size() : 0) + "):", sX1 + 6, by + 10, 0xFF77E9FA, false);
                if (acc != null) {
                    int ry = by + 22;
                    for (int i = 0; i < Math.min(6, acc.bioScanMobs.size()); i++) {
                        g.drawString(this.font, "- " + trim(acc.bioScanMobs.get(i), 21), sX1 + 6, ry + i * 11, 0xFFEAFBFF, false);
                    }
                }
            }
            case "torch_pro" -> {
                g.drawCenteredString(this.font, "Mode: " + XoticSmartphoneItem.getTorchMode(getHeldPhone()), (sX1 + sX2) / 2, top + 16, 0xFFFFE066);
                g.drawCenteredString(this.font, "Hold phone in Off-Hand", (sX1 + sX2) / 2, top + 114, 0xFFB0F5FE);
            }
            case "xguard" -> {
                if (mc.player != null) {
                    BlockPos bp = mc.player.blockPosition();
                    g.drawString(this.font, "Tracked GPS: " + bp.getX() + "," + bp.getY() + "," + bp.getZ(), sX1 + 8, top + 18, 0xFF77E9FA, false);
                }
                g.drawString(this.font, "Status: " + (xguardLocked ? "LOCKED" : "PROTECTED"), sX1 + 8, top + 34, xguardLocked ? 0xFFFF5555 : 0xFF52E5A8, false);
            }
            case "xoticbank" -> {
                g.drawString(this.font, "Balance: " + ClientXoticState.getBalance() + " XZ", sX1 + 6, top + 14, 0xFF52E5A8, false);
                int ly = top + 30;
                g.drawString(this.font, "Active Loans (Click to Repay):", sX1 + 6, ly, 0xFFFFD166, false);
                ly += 12;
                for (XoticEconomyData.LoanContract l : ClientXoticState.getLoans()) {
                    if (ly > sY2 - 64) break;
                    g.fill(sX1 + 4, ly, sX2 - 4, ly + 15, 0xFF1B2B3A);
                    g.drawString(this.font, trim(l.totalDue + "XZ D" + l.dueGameDay + " " + l.status, 22), sX1 + 6, ly + 4, 0xFFFFFFFF, false);
                    ly += 17;
                }
                g.drawString(this.font, "Recent Transactions:", sX1 + 6, ly + 4, 0xFF77E9FA, false);
                ly += 15;
                for (int i = 0; i < Math.min(4, ClientXoticState.getTransactions().size()); i++) {
                    var tx = ClientXoticState.getTransactions().get(i);
                    String sign = tx.delta >= 0 ? "+" : "";
                    g.drawString(this.font, trim(sign + tx.delta + " " + tx.description, 22), sX1 + 6, ly + i * 10, tx.delta >= 0 ? 0xFF52E5A8 : 0xFFFF8888, false);
                }
            }
            case "xchat" -> {
                if (acc != null) {
                    int cy = top + 14;
                    int start = Math.max(0, acc.inbox.size() - 6);
                    for (int i = start; i < acc.inbox.size(); i++) {
                        XoticAccountsData.ChatMessage m = acc.inbox.get(i);
                        g.drawString(this.font, trim(m.senderAccount + ": " + m.text, 22), sX1 + 6, cy + (i - start) * 14, 0xFFEAFBFF, false);
                    }
                }
            }
            case "nexus_mobile" -> {
                g.drawString(this.font, "Paired Blocks (Max 5 via PC):", sX1 + 6, top + 14, 0xFF77E9FA, false);
                if (acc != null) {
                    int ry = top + 28;
                    int shown = 0;
                    for (XoticAccountsData.NexusEntry e : acc.nexusEntries) {
                        if (!acc.mobileNexusIds.contains(e.id)) continue;
                        g.fill(sX1 + 6, ry, sX2 - 6, ry + 20, 0xFF163244);
                        g.drawString(this.font, trim(e.label, 15), sX1 + 10, ry + 6, 0xFFFFFFFF, false);
                        g.fill(sX2 - 38, ry + 3, sX2 - 8, ry + 17, 0xFF2288A8);
                        g.drawCenteredString(this.font, "Open", sX2 - 23, ry + 6, 0xFFFFFFFF);
                        ry += 24;
                        shown++;
                    }
                    if (shown == 0) {
                        g.drawCenteredString(this.font, "No blocks paired yet.", (sX1 + sX2) / 2, top + 64, 0xFFB0F5FE);
                        g.drawCenteredString(this.font, "Toggle [Mob] in PC Nexus.", (sX1 + sX2) / 2, top + 78, 0xFF77E9FA);
                    }
                }
            }
            case "xtrade" -> {
                List<XoticEconomyData.XTradeListing> list = ClientXoticState.getXTradeListings();
                int ry = top + 22;
                for (int i = 0; i < Math.min(6, list.size()); i++) {
                    XoticEconomyData.XTradeListing x = list.get(i);
                    int rY = ry + i * 22;
                    g.fill(sX1 + 4, rY, sX2 - 4, rY + 20, 0xFF172B3B);
                    g.renderItem(x.stack, sX1 + 6, rY + 2);
                    g.drawString(this.font, trim(x.stack.getHoverName().getString(), 11), sX1 + 24, rY + 2, 0xFFFFFFFF, false);
                    g.drawString(this.font, x.price + " XZ", sX1 + 24, rY + 11, 0xFFFFD166, false);
                    g.fill(sX2 - 34, rY + 3, sX2 - 6, rY + 17, 0xFF24966C);
                    g.drawCenteredString(this.font, "Buy", sX2 - 20, rY + 6, 0xFFFFFFFF);
                }
            }
            case "mob_dex" -> {
                int ry = top + 22;
                for (int i = 0; i < Math.min(9, mobDexResults.size()); i++) {
                    int idx = listScroll + i;
                    if (idx >= mobDexResults.size()) break;
                    g.drawString(this.font, trim(mobDexResults.get(idx), 23), sX1 + 6, ry + i * 14, 0xFFEAFBFF, false);
                }
            }
            case "bounty_tracker" -> {
                List<XoticEconomyData.BountyStat> list = ClientXoticState.getBounties();
                g.drawString(this.font, "Mob Kill Bounties:", sX1 + 6, top + 14, 0xFFFF6E54, false);
                for (int i = 0; i < Math.min(8, list.size()); i++) {
                    var b = list.get(i);
                    g.drawString(this.font, trim(b.entityId.replace("minecraft:", ""), 11) + " x" + b.kills + " (" + b.totalCoins + "XZ)", sX1 + 6, top + 28 + i * 14, 0xFFEAFBFF, false);
                }
            }
            case "xmusic" -> {
                g.drawString(this.font, "Local MP3s (" + musicTracks.size() + "/10, 0 inbuilt):", sX1 + 6, top + 22, 0xFF1ED760, false);
                if (musicTracks.isEmpty()) {
                    g.drawCenteredString(this.font, "Drop .mp3 files into", (sX1 + sX2) / 2, top + 64, 0xFFB0F5FE);
                    g.drawCenteredString(this.font, "config/xotic_omnitech/xmusic", (sX1 + sX2) / 2, top + 76, 0xFF1ED760);
                } else {
                    for (int i = 0; i < Math.min(6, musicTracks.size()); i++) {
                        boolean sel = (i == musicIdx);
                        g.fill(sX1 + 6, top + 36 + i * 16, sX2 - 6, top + 50 + i * 16, sel ? 0xFF184D33 : 0xFF14222D);
                        g.drawString(this.font, trim((sel && musicPlaying ? "> " : "") + musicTracks.get(i).getName(), 21), sX1 + 9, top + 39 + i * 16, 0xFFFFFFFF, false);
                    }
                }
            }
            case "craft_companion" -> {
                if ("xp".equals(craftTab)) {
                    g.drawString(this.font, "Target XP Level: " + craftXpLevel, sX1 + 8, top + 24, 0xFF77E9FA, false);
                    g.drawString(this.font, "Total XP: " + SmartphoneAppsHelper.xpForLevel(craftXpLevel), sX1 + 8, top + 38, 0xFF52E5A8, false);
                    g.drawString(this.font, "Enchant Bookshelves: 15 (Lvl 30)", sX1 + 8, top + 82, 0xFFEAFBFF, false);
                } else if ("potion".equals(craftTab)) {
                    String[] p = {"Awkward = Nether Wart", "Speed = Sugar", "Strength = Blaze Powder", "Healing = Glistening Melon", "NightVis = Golden Carrot", "FireRes = Magma Cream", "Extend = Redstone | II = Glow"};
                    for (int i = 0; i < p.length; i++) g.drawString(this.font, p[i], sX1 + 6, top + 22 + i * 14, 0xFFEAFBFF, false);
                } else {
                    String[] r = {"Redstone Dust max: 15 blocks", "Repeater delay: 1-4 redstone ticks", "Comparator Sub: Back - Side", "Observer pulse: 2 game ticks", "Hopper transfer: 2.5 items/sec"};
                    for (int i = 0; i < r.length; i++) g.drawString(this.font, r[i], sX1 + 6, top + 22 + i * 14, 0xFFFF8888, false);
                }
            }
            case "xplay" -> renderXPlayCanvas(g, top + 20);
            case "xoticvault" -> {
                if (!vaultUnlocked) {
                    g.drawCenteredString(this.font, "PIN-Protected Privacy Vault", (sX1 + sX2) / 2, top + 26, 0xFF77E9FA);
                } else if (acc != null) {
                    int vy = top + 58;
                    for (var entry : acc.vaultNotes.entrySet()) {
                        if (vy > sY2 - 14) break;
                        g.fill(sX1 + 6, vy, sX2 - 6, vy + 14, 0xFF152938);
                        g.drawString(this.font, trim(entry.getKey() + ": " + entry.getValue(), 22), sX1 + 8, vy + 3, 0xFFFFD166, false);
                        vy += 16;
                    }
                }
            }
            case "cctv_viewer" -> {
                g.fill(sX1 + 6, top + 20, sX2 - 6, top + 128, 0xFF0A141C);
                g.drawCenteredString(this.font, "CCTV CHANNEL " + (cctvChannel + 1) + " / 5", (sX1 + sX2) / 2, top + 58, 0xFF77E9FA);
                g.drawCenteredString(this.font, "Pair cameras via Desktop PC", (sX1 + sX2) / 2, top + 74, 0xFF8AA8B8);
                g.drawCenteredString(this.font, "(No signal in Beta v0.1)", (sX1 + sX2) / 2, top + 88, 0xFFFF8888);
            }
            case "buildcalc" -> {
                int box = Math.min(sw - 14, 134);
                SmartphoneAppsHelper.renderBuildCalcBlueprint(g, this.font, sX1 + (sw - box) / 2, top + 22, box, buildShape, buildRadius, buildLayer);
            }
            default -> {}
        }
    }

    private void renderXPlayCanvas(GuiGraphics g, int y0) {
        int cx = (sX1 + sX2) / 2;
        if ("snake".equals(arcade.game)) {
            g.drawCenteredString(this.font, "Snake Score: " + arcade.snakeScore + (arcade.snakeOver ? " [OVER]" : ""), cx, y0, 0xFF52E5A8);
            int cell = 11;
            int ox = cx - 55;
            int oy = y0 + 14;
            g.fill(ox, oy, ox + 110, oy + 110, 0xFF0A141C);
            g.fill(ox + arcade.foodX * cell, oy + arcade.foodY * cell, ox + (arcade.foodX + 1) * cell - 1, oy + (arcade.foodY + 1) * cell - 1, 0xFFFF5555);
            for (int[] seg : arcade.snake) {
                g.fill(ox + seg[0] * cell, oy + seg[1] * cell, ox + (seg[0] + 1) * cell - 1, oy + (seg[1] + 1) * cell - 1, 0xFF56E4F8);
            }
            g.drawCenteredString(this.font, "Use WASD / Arrows", cx, oy + 114, 0xFF8AA8B8);
        } else if ("2048".equals(arcade.game)) {
            g.drawCenteredString(this.font, "2048 Score: " + arcade.score2048, cx, y0, 0xFFFFD166);
            int cell = 26;
            int ox = cx - 52;
            int oy = y0 + 14;
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 4; c++) {
                    int v = arcade.board2048[r][c];
                    g.fill(ox + c * cell, oy + r * cell, ox + (c + 1) * cell - 2, oy + (r + 1) * cell - 2, v == 0 ? 0xFF142430 : 0xFF287D9C);
                    if (v > 0) g.drawCenteredString(this.font, String.valueOf(v), ox + c * cell + 12, oy + r * cell + 8, 0xFFFFFFFF);
                }
            }
        } else {
            g.drawCenteredString(this.font, "Mines Score: " + arcade.mineScore + (arcade.mineOver ? " [BOOM]" : ""), cx, y0, 0xFFFF8C69);
            int cell = 18;
            int ox = cx - 54;
            int oy = y0 + 14;
            for (int r = 0; r < 6; r++) {
                for (int c = 0; c < 6; c++) {
                    int bx = ox + c * cell;
                    int by = oy + r * cell;
                    if (!arcade.revealed[r][c]) {
                        g.fill(bx, by, bx + cell - 2, by + cell - 2, 0xFF264052);
                    } else if (arcade.mines[r][c]) {
                        g.fill(bx, by, bx + cell - 2, by + cell - 2, 0xFFD0303B);
                        g.drawCenteredString(this.font, "*", bx + 8, by + 4, 0xFFFFFFFF);
                    } else {
                        g.fill(bx, by, bx + cell - 2, by + cell - 2, 0xFF10202C);
                        int adj = arcade.adjacentMines(r, c);
                        if (adj > 0) g.drawCenteredString(this.font, String.valueOf(adj), bx + 8, by + 4, 0xFF77E9FA);
                    }
                }
            }
        }
    }

    private List<SmartphoneAppRegistry.AppInfo> getFilteredDrawerApps() {
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        List<SmartphoneAppRegistry.AppInfo> all = SmartphoneAppRegistry.getInstalledApps(acc != null ? acc.installedXHubApps : List.of());
        String q = (inputA != null && "drawer".equals(currentView)) ? inputA.getValue().trim().toLowerCase(Locale.ROOT) : "";
        if (q.isEmpty()) return all;
        return all.stream().filter(a -> a.name().toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private List<SmartphoneAppRegistry.AppInfo> getFilteredXHubApps() {
        String q = (inputA != null && "xhub".equals(currentView)) ? inputA.getValue().trim().toLowerCase(Locale.ROOT) : "";
        List<SmartphoneAppRegistry.AppInfo> out = new ArrayList<>();
        for (SmartphoneAppRegistry.AppInfo a : SmartphoneAppRegistry.getXHubApps()) {
            if (q.isEmpty() || a.name().toLowerCase(Locale.ROOT).contains(q) || a.category().toLowerCase(Locale.ROOT).contains(q)) {
                out.add(a);
            }
        }
        return out;
    }

    private List<XoticServerCatalogData.CatalogItemEntry> getFilteredBayEntries() {
        String q = (inputA != null && "xoticbay".equals(currentView)) ? inputA.getValue().trim().toLowerCase(Locale.ROOT) : "";
        List<XoticServerCatalogData.CatalogItemEntry> out = new ArrayList<>();
        for (XoticServerCatalogData.CatalogItemEntry e : ClientXoticState.getCachedCatalog().getBuyEntries()) {
            if (!"all".equals(bayCategory) && !bayCategory.equals(e.category)) continue;
            if (!q.isEmpty() && !e.itemId.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(e);
        }
        out.sort(baySortAsc ? Comparator.comparingLong(e -> e.price) : Comparator.comparingLong((XoticServerCatalogData.CatalogItemEntry e) -> e.price).reversed());
        return out;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        int top = sY1 + 16;
        int sw = sX2 - sX1;
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();

        // Top-left "<" Back button on any app screen
        if (!"login".equals(currentView) && !"home".equals(currentView) && !"drawer".equals(currentView)) {
            if (mx >= sX1 && mx <= sX1 + 22 && my >= sY1 + 14 && my <= sY1 + 26) {
                navigateBack();
                return true;
            }
        }

        if ("home".equals(currentView)) {
            // 1. 3 Custom Home Slots
            int cx = (sX1 + sX2) / 2;
            int slotY = dockY - 56;
            int slotW = 36;
            int gap = 8;
            int startX = cx - (slotW * 3 + gap * 2) / 2;
            for (int i = 0; i < 3; i++) {
                int sx = startX + i * (slotW + gap);
                if (mx >= sx && mx <= sx + slotW && my >= slotY && my <= slotY + 30) {
                    String appId = (acc != null && acc.customHomeSlots[i] != null) ? acc.customHomeSlots[i] : "";
                    if (!appId.isEmpty() && !Screen.hasShiftDown()) {
                        navigateTo(appId);
                    } else {
                        assignHomeSlotTarget = i;
                        navigateTo("drawer");
                    }
                    return true;
                }
            }
            // 2. 5-Icon Bottom Core Dock
            List<SmartphoneAppRegistry.AppInfo> dock = SmartphoneAppRegistry.getDockApps();
            int cellW = (sX2 - sX1 - 4) / 5;
            if (my >= dockY && my <= sY2) {
                for (int i = 0; i < dock.size(); i++) {
                    if (mx >= sX1 + 2 + i * cellW && mx <= sX1 + 2 + (i + 1) * cellW) {
                        navigateTo(dock.get(i).id());
                        return true;
                    }
                }
            }
        } else if ("drawer".equals(currentView)) {
            int dTop = sY1 + 36 + (assignHomeSlotTarget >= 0 ? 10 : 0);
            List<SmartphoneAppRegistry.AppInfo> apps = getFilteredDrawerApps();
            int cols = 4;
            int cellW = (sX2 - sX1 - 8) / cols;
            int rowH = 34;
            int visibleRows = Math.max(3, (sY2 - dTop - 4) / rowH);
            for (int i = 0; i < visibleRows * cols; i++) {
                int idx = listScroll * cols + i;
                if (idx >= apps.size()) break;
                int ax = sX1 + 4 + (i % cols) * cellW;
                int ay = dTop + (i / cols) * rowH;
                if (mx >= ax && mx <= ax + cellW - 2 && my >= ay && my <= ay + rowH - 2) {
                    String chosen = apps.get(idx).id();
                    if (assignHomeSlotTarget >= 0) {
                        CompoundTag tag = new CompoundTag();
                        tag.putInt("Slot", assignHomeSlotTarget);
                        tag.putString("AppId", chosen);
                        ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SET_HOME_SLOT, getActiveAccountName(), tag));
                        assignHomeSlotTarget = -1;
                        currentView = "home";
                        init();
                    } else {
                        navigateTo(chosen);
                    }
                    return true;
                }
            }
        } else if ("xhub".equals(currentView)) {
            List<SmartphoneAppRegistry.AppInfo> xhub = getFilteredXHubApps();
            int rowY = top + 22;
            int vis = Math.max(4, (sY2 - rowY - 4) / 24);
            for (int i = 0; i < vis; i++) {
                int idx = listScroll + i;
                if (idx >= xhub.size()) break;
                int ry = rowY + i * 24;
                int bx = sX2 - 44;
                if (mx >= bx && mx <= bx + 38 && my >= ry + 4 && my <= ry + 18) {
                    SmartphoneAppRegistry.AppInfo app = xhub.get(idx);
                    boolean installed = acc != null && acc.installedXHubApps.contains(app.id());
                    CompoundTag tag = new CompoundTag();
                    tag.putString("AppId", app.id());
                    ModNetwork.sendToServer(new AccountActionPacket(
                            installed ? AccountActionPacket.Action.UNINSTALL_XHUB_APP : AccountActionPacket.Action.INSTALL_XHUB_APP,
                            getActiveAccountName(), tag));
                    return true;
                }
            }
        } else if ("xoticbay".equals(currentView) && "shop".equals(bayTab)) {
            List<XoticServerCatalogData.CatalogItemEntry> list = getFilteredBayEntries();
            int rowY = top + 36;
            int vis = Math.max(3, (sY2 - 42 - rowY) / 22);
            for (int i = 0; i < vis; i++) {
                int idx = listScroll + i;
                if (idx >= list.size()) break;
                int ry = rowY + i * 22;
                int bx = sX2 - 32;
                if (mx >= bx && mx <= bx + 26 && my >= ry + 3 && my <= ry + 17) {
                    bayCart.merge(list.get(idx).id, 1, Integer::sum);
                    init();
                    return true;
                }
            }
        } else if ("gallery".equals(currentView) && gallerySelectedIdx < 0) {
            for (int i = 0; i < Math.min(7, galleryItems.size()); i++) {
                int idx = listScroll + i;
                if (idx >= galleryItems.size()) break;
                int ry = top + 22 + i * 20;
                if (mx >= sX1 + 6 && mx <= sX2 - 6 && my >= ry && my <= ry + 18) {
                    gallerySelectedIdx = idx;
                    init();
                    return true;
                }
            }
        } else if ("calculator".equals(currentView)) {
            String[] keys = {"7","8","9","/","4","5","6","*","1","2","3","-","C","0","=","+"};
            int kw = (sw - 20) / 4;
            for (int i = 0; i < keys.length; i++) {
                int kx = sX1 + 6 + (i % 4) * (kw + 2);
                int ky = top + 58 + (i / 4) * 24;
                if (mx >= kx && mx <= kx + kw && my >= ky && my <= ky + 21) {
                    pressCalcKey(keys[i]);
                    return true;
                }
            }
        } else if ("gps".equals(currentView) && gps3DMode) {
            if (mx >= sX1 + 6 && mx <= sX2 - 6 && my >= top + 20 && my <= top + 102) {
                gpsDragging = true;
                gpsLastX = mx;
                return true;
            }
        } else if ("xoticbank".equals(currentView)) {
            int ly = top + 42;
            for (XoticEconomyData.LoanContract l : ClientXoticState.getLoans()) {
                if (my >= ly && my <= ly + 15 && mx >= sX1 + 4 && mx <= sX2 - 4) {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("LoanId", l.loanId);
                    ModNetwork.sendToServer(new EconomyActionPacket(EconomyActionPacket.Action.REPAY_LOAN, tag));
                    return true;
                }
                ly += 17;
            }
        } else if ("nexus_mobile".equals(currentView) && acc != null) {
            int ry = top + 28;
            for (XoticAccountsData.NexusEntry e : acc.nexusEntries) {
                if (!acc.mobileNexusIds.contains(e.id)) continue;
                if (mx >= sX2 - 38 && mx <= sX2 - 8 && my >= ry + 3 && my <= ry + 17) {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Account", getActiveAccountName());
                    tag.putString("EntryId", e.id);
                    tag.putLong("ComputerPos", BlockPos.ZERO.asLong());
                    tag.putBoolean("Mobile", true);
                    ModNetwork.sendToServer(new NexusActionPacket(NexusActionPacket.Action.OPEN_MACHINE_UI, tag));
                    return true;
                }
                ry += 24;
            }
        } else if ("xtrade".equals(currentView)) {
            List<XoticEconomyData.XTradeListing> list = ClientXoticState.getXTradeListings();
            int ry = top + 22;
            for (int i = 0; i < Math.min(6, list.size()); i++) {
                int rY = ry + i * 22;
                if (mx >= sX2 - 34 && mx <= sX2 - 6 && my >= rY + 3 && my <= rY + 17) {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("ListingId", list.get(i).listingId);
                    ModNetwork.sendToServer(new EconomyActionPacket(EconomyActionPacket.Action.XTRADE_BUY, tag));
                    return true;
                }
            }
        } else if ("xplay".equals(currentView) && "minesweeper".equals(arcade.game)) {
            int cx = (sX1 + sX2) / 2;
            int ox = cx - 54;
            int oy = top + 34;
            int c = (int) ((mx - ox) / 18);
            int r = (int) ((my - oy) / 18);
            if (r >= 0 && r < 6 && c >= 0 && c < 6) {
                arcade.clickMine(r, c, getActiveAccountName());
                return true;
            }
        }

        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if ("gps".equals(currentView) && gpsDragging) {
            gps3DYaw = (gps3DYaw + (float) (mx - gpsLastX) * 1.1F) % 360.0F;
            gpsLastX = mx;
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        gpsDragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (delta < 0) listScroll++;
        else if (delta > 0 && listScroll > 0) listScroll--;
        return true;
    }

    private void pressCalcKey(String k) {
        if ("C".equals(k)) { calcDisplay = "0"; calcAcc = 0; calcOp = ""; calcClearNext = true; return; }
        if ("+-*/".contains(k)) { calcAcc = parseDouble(calcDisplay); calcOp = k; calcClearNext = true; return; }
        if ("=".equals(k)) {
            double rhs = parseDouble(calcDisplay);
            double res = switch (calcOp) {
                case "+" -> calcAcc + rhs;
                case "-" -> calcAcc - rhs;
                case "*" -> calcAcc * rhs;
                case "/" -> rhs == 0 ? 0 : calcAcc / rhs;
                default -> rhs;
            };
            calcDisplay = (res == Math.floor(res)) ? String.valueOf((long) res) : String.format(Locale.US, "%.2f", res);
            calcOp = "";
            calcClearNext = true;
            return;
        }
        if (calcClearNext || "0".equals(calcDisplay)) { calcDisplay = k; calcClearNext = false; }
        else if (calcDisplay.length() < 12) calcDisplay += k;
    }

    private static double parseDouble(String s) {
        try { return Double.parseDouble(s); } catch (Exception e) { return 0.0; }
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, Math.max(1, max - 1)) + ".";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
