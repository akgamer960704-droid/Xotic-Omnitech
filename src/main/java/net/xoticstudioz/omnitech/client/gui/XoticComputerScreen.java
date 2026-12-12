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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.registries.ForgeRegistries;
import net.xoticstudioz.omnitech.blockentity.XoticComputerBlockEntity;
import net.xoticstudioz.omnitech.compat.jei.JeiCompatBridge;
import net.xoticstudioz.omnitech.data.XoticAccountsData;
import net.xoticstudioz.omnitech.data.XoticServerCatalogData;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.AccountActionPacket;
import net.xoticstudioz.omnitech.network.packet.ComputerSessionActionPacket;
import net.xoticstudioz.omnitech.network.packet.DeliveryActionPacket;
import net.xoticstudioz.omnitech.network.packet.NexusActionPacket;
import net.xoticstudioz.omnitech.nexus.ClientNexusBridge;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Xotic Desktop Computer OS GUI:
 * - Near-fullscreen (~94%) ceramic octagonal CRT monitor frame with cyan LED accents & X chin badge.
 * - Full Power / Login / Stay-Awake / Shut-Down lifecycle synced with BlockEntity & live in-world CRT renderer.
 * - Custom Xotic OS cursor.
 * - Desktop Apps: My Computer, Nexus Connect (20-block cap), Notepad, Xotic Paint, Calculator,
 *   Clock, Personalize, XoticBay Desktop, Creature Marketplace (Computer-Exclusive),
 *   and conditional Optional JEI Side App (completely hidden if JEI is not installed).
 */
public class XoticComputerScreen extends Screen {
    private static final int PAINT_COLS = 20;
    private static final int PAINT_ROWS = 14;
    private static final int[] PAINT_PALETTE = {
            0xFF38D9F5, 0xFFEAFBFF, 0xFF101922, 0xFF52E5A8,
            0xFFF5C242, 0xFFFF5C6C, 0xFF8C7BFF, 0xFFFF9F43
    };
    private static final int[] WALLPAPER_ACCENTS = {
            0xFF1E88A8, 0xFF287D6B, 0xFF3E4E88, 0xFF7D3C5C, 0xFF6B5A28, 0xFF2B3E4F
    };
    private static final String[] WALLPAPER_NAMES = {
            "Cyan Grid", "Bio-Synth Teal", "Deep Orbit", "Crimson Core", "Amber Lab", "Slate Steel"
    };

    private final BlockPos computerPos;
    private String activeApp = "login"; // login, desktop, my_computer, nexus, notepad, paint, calculator, clock, personalize, xoticbay, creatures
    private boolean startMenuOpen = false;
    private boolean jeiPaneOpen = false;

    // Monitor viewport bounds
    private int mX1, mY1, mX2, mY2;
    private int sX1, sY1, sX2, sY2; // Usable desktop screen inside CRT bezel
    private int taskbarY;

    // Login widgets
    private EditBox userBox;
    private EditBox passBox;

    // Nexus widgets
    private EditBox newMachineLabelBox;
    private int nexusScroll = 0;

    // Notepad widgets
    private EditBox noteTitleBox;
    private EditBox noteBodyBox;

    // Paint state
    private final int[][] paintGrid = new int[PAINT_ROWS][PAINT_COLS];
    private int selectedPaintColor = PAINT_PALETTE[0];
    private boolean paintingDrag = false;

    // Calculator state
    private String calcDisplay = "0";
    private double calcAcc = 0.0;
    private String calcOp = "";
    private boolean calcClearNext = true;

    // Clock stopwatch state
    private boolean stopwatchRunning = false;
    private long stopwatchStartMs = 0L;
    private long stopwatchAccumMs = 0L;

    // XoticBay Desktop state
    private String bayCategory = "all"; // all, xotic_omnitech, server_market
    private boolean baySortAsc = true;
    private int bayScroll = 0;
    private EditBox baySearchBox;
    private EditBox addrXBox, addrYBox, addrZBox;
    private final Map<String, Integer> bayCart = new LinkedHashMap<>();

    // Creature Marketplace state
    private int creatureScroll = 0;
    private int creatureCount = 1;

    // Conditional JEI side pane state
    private EditBox jeiSearchBox;
    private final List<ItemStack> jeiResults = new ArrayList<>();

    public XoticComputerScreen(BlockPos computerPos) {
        super(Component.literal("Xotic OS Desktop"));
        this.computerPos = computerPos;
        for (int r = 0; r < PAINT_ROWS; r++) {
            for (int c = 0; c < PAINT_COLS; c++) {
                paintGrid[r][c] = 0xFF0E1720;
            }
        }
        restoreAwakeSessionFromBlockEntity();
    }

    private void restoreAwakeSessionFromBlockEntity() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            BlockEntity be = mc.level.getBlockEntity(computerPos);
            if (be instanceof XoticComputerBlockEntity comp) {
                if (!comp.getLoggedInUser().isEmpty()) {
                    this.activeApp = comp.getActiveAppId().isEmpty() ? "desktop" : comp.getActiveAppId();
                    if ("login".equals(this.activeApp)) this.activeApp = "desktop";
                    return;
                }
            }
        }
        ClientXoticState.ComputerPreviewSnapshot snap = ClientXoticState.getComputerPreview(computerPos);
        if (snap != null && snap.powered() && !snap.loggedInUser().isEmpty()) {
            this.activeApp = snap.activeAppId().isEmpty() ? "desktop" : snap.activeAppId();
            if ("login".equals(this.activeApp)) this.activeApp = "desktop";
        } else {
            this.activeApp = "login";
        }
    }

    private String getLoggedInUsername() {
        ClientXoticState.ComputerPreviewSnapshot snap = ClientXoticState.getComputerPreview(computerPos);
        if (snap != null && !snap.loggedInUser().isEmpty()) return snap.loggedInUser();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(computerPos) instanceof XoticComputerBlockEntity comp) {
            if (!comp.getLoggedInUser().isEmpty()) return comp.getLoggedInUser();
        }
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        return acc != null ? acc.displayUsername : "";
    }

    private void computeBounds() {
        int padX = Math.max(8, (int) (this.width * 0.03F));
        int padY = Math.max(6, (int) (this.height * 0.03F));
        mX1 = padX;
        mY1 = padY;
        mX2 = this.width - padX;
        mY2 = this.height - padY;

        sX1 = mX1 + 7;
        sY1 = mY1 + 7;
        sX2 = mX2 - 7;
        sY2 = mY2 - 18;
        taskbarY = sY2 - 18;
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        computeBounds();

        // Automatically transition from login -> desktop once server sync confirms login
        if ("login".equals(activeApp) && !getLoggedInUsername().isEmpty() && ClientXoticState.getActiveAccount() != null) {
            activeApp = "desktop";
        }

        if ("login".equals(activeApp)) {
            int cx = (sX1 + sX2) / 2;
            int cy = (sY1 + sY2) / 2;
            userBox = new EditBox(this.font, cx - 80, cy - 22, 160, 18, Component.literal("Username"));
            userBox.setHint(Component.literal("Xotic Account Username"));
            this.addRenderableWidget(userBox);

            passBox = new EditBox(this.font, cx - 80, cy + 4, 160, 18, Component.literal("Password"));
            passBox.setHint(Component.literal("Password"));
            passBox.setFormatter((str, i) -> FormattedCharSequence.forward("*".repeat(str.length()), Style.EMPTY));
            this.addRenderableWidget(passBox);

            this.addRenderableWidget(Button.builder(Component.literal("Sign In"), b -> submitLogin(false))
                    .bounds(cx - 80, cy + 28, 76, 18).build());
            this.addRenderableWidget(Button.builder(Component.literal("Create"), b -> submitLogin(true))
                    .bounds(cx + 4, cy + 28, 76, 18).build());
            this.addRenderableWidget(Button.builder(Component.literal("Shut Down"), b -> triggerShutDown())
                    .bounds(cx - 46, cy + 54, 92, 16).build());
            return;
        }

        int workRight = (JeiCompatBridge.isJeiLoaded() && jeiPaneOpen) ? (sX2 - 134) : sX2;
        int wX1 = sX1 + 88;
        int wY1 = sY1 + 12;
        int wX2 = Math.max(wX1 + 210, workRight - 10);
        int wY2 = taskbarY - 8;

        // App-specific interactive widgets
        switch (activeApp) {
            case "nexus" -> {
                newMachineLabelBox = new EditBox(this.font, wX1 + 8, wY1 + 24, 130, 16, Component.literal("Machine Name"));
                newMachineLabelBox.setHint(Component.literal("New Machine Label..."));
                this.addRenderableWidget(newMachineLabelBox);

                this.addRenderableWidget(Button.builder(Component.literal("+ New Machine UI"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Account", getLoggedInUsername());
                    tag.putLong("ComputerPos", computerPos.asLong());
                    tag.putString("Label", newMachineLabelBox.getValue());
                    ModNetwork.sendToServer(new NexusActionPacket(NexusActionPacket.Action.OPEN_VIRTUAL_SLOT_BUILDER, tag));
                }).bounds(wX1 + 144, wY1 + 24, 114, 16).build());
            }
            case "notepad" -> {
                noteTitleBox = new EditBox(this.font, wX1 + 10, wY1 + 24, 140, 16, Component.literal("Title"));
                noteTitleBox.setValue("Base Plan");
                this.addRenderableWidget(noteTitleBox);

                noteBodyBox = new EditBox(this.font, wX1 + 10, wY1 + 46, Math.max(150, wX2 - wX1 - 24), 18, Component.literal("Note text"));
                noteBodyBox.setMaxLength(240);
                XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
                if (acc != null && !acc.notes.isEmpty()) {
                    var first = acc.notes.entrySet().iterator().next();
                    noteTitleBox.setValue(first.getKey());
                    noteBodyBox.setValue(first.getValue());
                }
                this.addRenderableWidget(noteBodyBox);

                this.addRenderableWidget(Button.builder(Component.literal("Save Note"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Title", noteTitleBox.getValue());
                    tag.putString("Body", noteBodyBox.getValue());
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SAVE_NOTE, getLoggedInUsername(), tag));
                    pushAwakeState();
                }).bounds(wX1 + 156, wY1 + 24, 70, 16).build());

                this.addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Title", noteTitleBox.getValue());
                    ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.DELETE_NOTE, getLoggedInUsername(), tag));
                }).bounds(wX1 + 230, wY1 + 24, 54, 16).build());
            }
            case "paint" -> {
                this.addRenderableWidget(Button.builder(Component.literal("Clear Canvas"), b -> {
                    for (int r = 0; r < PAINT_ROWS; r++) {
                        for (int c = 0; c < PAINT_COLS; c++) {
                            paintGrid[r][c] = 0xFF0E1720;
                        }
                    }
                }).bounds(wX2 - 86, wY1 + 22, 78, 16).build());
            }
            case "clock" -> {
                this.addRenderableWidget(Button.builder(Component.literal(stopwatchRunning ? "Stop" : "Start"), b -> {
                    if (stopwatchRunning) {
                        stopwatchAccumMs += System.currentTimeMillis() - stopwatchStartMs;
                        stopwatchRunning = false;
                    } else {
                        stopwatchStartMs = System.currentTimeMillis();
                        stopwatchRunning = true;
                    }
                    b.setMessage(Component.literal(stopwatchRunning ? "Stop" : "Start"));
                }).bounds(wX1 + 16, wY1 + 106, 62, 18).build());

                this.addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
                    stopwatchRunning = false;
                    stopwatchAccumMs = 0L;
                    init();
                }).bounds(wX1 + 84, wY1 + 106, 56, 18).build());
            }
            case "personalize" -> {
                for (int i = 0; i < WALLPAPER_ACCENTS.length; i++) {
                    final int idx = i;
                    int bx = wX1 + 14 + (i % 3) * 102;
                    int by = wY1 + 38 + (i / 3) * 26;
                    this.addRenderableWidget(Button.builder(Component.literal(WALLPAPER_NAMES[i]), b -> {
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Wallpaper", WALLPAPER_NAMES[idx].toLowerCase(Locale.ROOT).replace(" ", "_"));
                        tag.putInt("Accent", WALLPAPER_ACCENTS[idx]);
                        ModNetwork.sendToServer(new AccountActionPacket(AccountActionPacket.Action.SET_THEME, getLoggedInUsername(), tag));
                        pushAwakeState();
                    }).bounds(bx, by, 96, 20).build());
                }
            }
            case "xoticbay" -> {
                baySearchBox = new EditBox(this.font, wX1 + 8, wY1 + 22, 110, 16, Component.literal("Search"));
                baySearchBox.setHint(Component.literal("Search XoticBay..."));
                this.addRenderableWidget(baySearchBox);

                this.addRenderableWidget(Button.builder(Component.literal("All"), b -> { bayCategory = "all"; bayScroll = 0; })
                        .bounds(wX1 + 122, wY1 + 22, 30, 16).build());
                this.addRenderableWidget(Button.builder(Component.literal("Mod"), b -> { bayCategory = "xotic_omnitech"; bayScroll = 0; })
                        .bounds(wX1 + 154, wY1 + 22, 34, 16).build());
                this.addRenderableWidget(Button.builder(Component.literal("Server"), b -> { bayCategory = "server_market"; bayScroll = 0; })
                        .bounds(wX1 + 190, wY1 + 22, 46, 16).build());
                this.addRenderableWidget(Button.builder(Component.literal(baySortAsc ? "XZ^" : "XZv"), b -> {
                    baySortAsc = !baySortAsc;
                    b.setMessage(Component.literal(baySortAsc ? "XZ^" : "XZv"));
                }).bounds(wX1 + 238, wY1 + 22, 32, 16).build());

                initAddressBar(wX1 + 8, wY2 - 22);
                this.addRenderableWidget(Button.builder(Component.literal("Checkout (" + bayCart.size() + ")"), b -> submitXoticBayCheckout())
                        .bounds(wX2 - 90, wY2 - 22, 82, 16).build());
            }
            case "creatures" -> {
                initAddressBar(wX1 + 8, wY2 - 22);
                this.addRenderableWidget(Button.builder(Component.literal("Qty: " + creatureCount), b -> {
                    creatureCount = (creatureCount % 3) + 1;
                    b.setMessage(Component.literal("Qty: " + creatureCount));
                }).bounds(wX2 - 64, wY2 - 22, 56, 16).build());
            }
            default -> {}
        }

        // Conditional Optional JEI Side App pane (ONLY created when JEI is actually installed)
        if (JeiCompatBridge.isJeiLoaded() && jeiPaneOpen) {
            jeiSearchBox = new EditBox(this.font, sX2 - 126, sY1 + 22, 118, 16, Component.literal("JEI Search"));
            jeiSearchBox.setHint(Component.literal("Search JEI..."));
            jeiSearchBox.setResponder(this::refreshJeiResults);
            this.addRenderableWidget(jeiSearchBox);
            refreshJeiResults("");
        }
    }

    private void initAddressBar(int ax, int ay) {
        Minecraft mc = Minecraft.getInstance();
        int px = mc.player != null ? mc.player.blockPosition().getX() : 0;
        int py = mc.player != null ? mc.player.blockPosition().getY() : 64;
        int pz = mc.player != null ? mc.player.blockPosition().getZ() : 0;

        addrXBox = new EditBox(this.font, ax, ay, 42, 16, Component.literal("X"));
        addrXBox.setValue(String.valueOf(px));
        addrYBox = new EditBox(this.font, ax + 46, ay, 36, 16, Component.literal("Y"));
        addrYBox.setValue(String.valueOf(py));
        addrZBox = new EditBox(this.font, ax + 86, ay, 42, 16, Component.literal("Z"));
        addrZBox.setValue(String.valueOf(pz));
        this.addRenderableWidget(addrXBox);
        this.addRenderableWidget(addrYBox);
        this.addRenderableWidget(addrZBox);

        this.addRenderableWidget(Button.builder(Component.literal("Here"), b -> {
            if (mc.player != null) {
                addrXBox.setValue(String.valueOf(mc.player.blockPosition().getX()));
                addrYBox.setValue(String.valueOf(mc.player.blockPosition().getY()));
                addrZBox.setValue(String.valueOf(mc.player.blockPosition().getZ()));
            }
        }).bounds(ax + 132, ay, 36, 16).build());
    }

    private void refreshJeiResults(String q) {
        jeiResults.clear();
        if (JeiCompatBridge.isRuntimeReady()) {
            jeiResults.addAll(JeiCompatBridge.searchItems(q, 36));
        }
    }

    private void submitLogin(boolean register) {
        if (userBox == null || passBox == null) return;
        String u = userBox.getValue().trim();
        String p = passBox.getValue();
        if (u.isEmpty()) return;
        ModNetwork.sendToServer(new ComputerSessionActionPacket(
                computerPos,
                register ? ComputerSessionActionPacket.Action.REGISTER_AND_LOGIN : ComputerSessionActionPacket.Action.LOGIN,
                u, p, "desktop", "Xotic OS Desktop", "Signed in as " + u, 0xFF1E88A8
        ));
    }

    private void triggerShutDown() {
        ModNetwork.sendToServer(new ComputerSessionActionPacket(
                computerPos, ComputerSessionActionPacket.Action.SHUT_DOWN,
                "", "", "login", "Powered Off", "", 0xFF0A1016
        ));
        super.onClose();
    }

    private void pushAwakeState() {
        if ("login".equals(activeApp) || getLoggedInUsername().isEmpty()) return;
        String title = getActiveWindowTitle();
        String snippet = buildLivePreviewSnippet();
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        int accent = acc != null ? acc.accentColor : 0xFF1E88A8;
        ModNetwork.sendToServer(new ComputerSessionActionPacket(
                computerPos, ComputerSessionActionPacket.Action.SAVE_AWAKE_STATE,
                getLoggedInUsername(), "", activeApp, title, snippet, accent
        ));
    }

    private String getActiveWindowTitle() {
        return switch (activeApp) {
            case "my_computer" -> "My Computer";
            case "nexus" -> "Nexus Connect";
            case "notepad" -> "Notepad";
            case "paint" -> "Xotic Paint";
            case "calculator" -> "Calculator";
            case "clock" -> "Clock";
            case "personalize" -> "Personalize";
            case "xoticbay" -> "XoticBay Desktop";
            case "creatures" -> "Creature Market";
            default -> "Xotic OS Desktop";
        };
    }

    private String buildLivePreviewSnippet() {
        return switch (activeApp) {
            case "notepad" -> (noteTitleBox != null ? noteTitleBox.getValue() : "Note") + "\n"
                    + (noteBodyBox != null ? noteBodyBox.getValue() : "");
            case "calculator" -> "Result: " + calcDisplay + "\n64-Stack calc ready";
            case "nexus" -> {
                XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
                int cnt = acc != null ? acc.nexusEntries.size() : 0;
                yield "Linked: " + cnt + "/20\nVirtual & World UI";
            }
            case "paint" -> "Xotic Paint Studio\n20x14 Pixel Canvas";
            case "xoticbay" -> "XoticBay Storefront\nCart: " + bayCart.size() + " items";
            case "creatures" -> "Apex Creature Market\nHelicopter Cage Drop";
            case "clock" -> "World Clock\n" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            default -> "User: " + getLoggedInUsername() + "\nXZ: " + ClientXoticState.getBalance();
        };
    }

    private void submitXoticBayCheckout() {
        if (bayCart.isEmpty()) return;
        CompoundTag tag = new CompoundTag();
        tag.putString("Account", getLoggedInUsername());
        tag.putInt("X", parseInt(addrXBox != null ? addrXBox.getValue() : "0", 0));
        tag.putInt("Y", parseInt(addrYBox != null ? addrYBox.getValue() : "64", 64));
        tag.putInt("Z", parseInt(addrZBox != null ? addrZBox.getValue() : "0", 0));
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

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    @Override
    public void tick() {
        super.tick();
        if ("login".equals(activeApp) && !getLoggedInUsername().isEmpty() && ClientXoticState.getActiveAccount() != null) {
            activeApp = "desktop";
            init();
        }
    }

    @Override
    public void onClose() {
        // Closing with Esc leaves the computer AWAKE on the last screen & syncs in-world CRT preview
        pushAwakeState();
        super.onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        computeBounds();

        // 1. Near-fullscreen Ceramic Octagonal CRT Chassis
        g.fill(mX1 - 3, mY1 - 3, mX2 + 3, mY2 + 3, 0xFF313840);
        g.fill(mX1, mY1, mX2, mY2, 0xFFE4E0D4); // Warm ceramic chassis
        // Chamfered corner accents
        g.fill(mX1, mY1, mX1 + 6, mY1 + 6, 0xFF313840);
        g.fill(mX2 - 6, mY1, mX2, mY1 + 6, 0xFF313840);
        g.fill(mX1, mY2 - 6, mX1 + 6, mY2, 0xFF313840);
        g.fill(mX2 - 6, mY2 - 6, mX2, mY2, 0xFF313840);

        // Lower CRT chin Xotic badge & glowing cyan LED strips
        g.fill(mX1 + 16, mY2 - 11, mX1 + 64, mY2 - 8, 0xFF56E4F8);
        g.fill(mX2 - 64, mY2 - 11, mX2 - 16, mY2 - 8, 0xFF56E4F8);
        g.drawCenteredString(this.font, "XOTIC  [X]  OMNITECH", (mX1 + mX2) / 2, mY2 - 13, 0xFF28313A);

        // 2. CRT Viewport Backdrop
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        int accent = acc != null ? acc.accentColor : 0xFF1E88A8;
        int bgDark = 0xFF0D1721;
        g.fill(sX1 - 1, sY1 - 1, sX2 + 1, sY2 + 1, 0xFF232C34);
        g.fill(sX1, sY1, sX2, sY2, bgDark);
        // Subtle gradient band from account wallpaper accent
        g.fillGradient(sX1, sY1, sX2, sY2, (accent & 0x00FFFFFF) | 0x44000000, 0xFF0A121A);

        if ("login".equals(activeApp)) {
            int cx = (sX1 + sX2) / 2;
            int cy = (sY1 + sY2) / 2;
            g.fill(cx - 106, cy - 66, cx + 106, cy + 78, 0xEE101C27);
            g.fill(cx - 106, cy - 66, cx + 106, cy - 63, 0xFF56E4F8);
            g.drawCenteredString(this.font, "XOTIC OS  //  ACCOUNT LOGIN", cx, cy - 52, 0xFF77E9FA);
            g.drawCenteredString(this.font, "Shared with Xotic Smartphone", cx, cy - 39, 0xFF9ECAD6);
            super.render(g, mouseX, mouseY, partialTick);
            drawCustomOsCursor(g, mouseX, mouseY);
            return;
        }

        // 3. Desktop Left-Hand App Icon Column
        renderDesktopIcons(g, mouseX, mouseY);

        // 4. Active Desktop Window
        int workRight = (JeiCompatBridge.isJeiLoaded() && jeiPaneOpen) ? (sX2 - 134) : sX2;
        if (!"desktop".equals(activeApp)) {
            int wX1 = sX1 + 88;
            int wY1 = sY1 + 12;
            int wX2 = Math.max(wX1 + 210, workRight - 10);
            int wY2 = taskbarY - 8;
            renderWindowFrame(g, wX1, wY1, wX2, wY2, getActiveWindowTitle(), accent);
            renderAppContent(g, wX1, wY1, wX2, wY2, mouseX, mouseY);
        }

        // 5. Optional JEI Side Pane (strictly hidden if JEI is not installed)
        if (JeiCompatBridge.isJeiLoaded() && jeiPaneOpen) {
            renderJeiSidePane(g, sX2 - 130, sY1 + 6, sX2 - 4, taskbarY - 6, mouseX, mouseY);
        }

        // 6. Taskbar & Start Menu
        renderTaskbar(g, mouseX, mouseY, accent);
        if (startMenuOpen) {
            renderStartMenu(g, mouseX, mouseY);
        }

        super.render(g, mouseX, mouseY, partialTick);
        drawCustomOsCursor(g, mouseX, mouseY);
    }

    private List<String[]> getDesktopIconList() {
        List<String[]> list = new ArrayList<>();
        list.add(new String[]{"my_computer", "My PC"});
        list.add(new String[]{"nexus", "Nexus"});
        list.add(new String[]{"xoticbay", "XoticBay"});
        list.add(new String[]{"creatures", "Creatures"});
        list.add(new String[]{"notepad", "Notepad"});
        list.add(new String[]{"paint", "Paint"});
        list.add(new String[]{"calculator", "Calc"});
        list.add(new String[]{"clock", "Clock"});
        list.add(new String[]{"personalize", "Theme"});
        if (JeiCompatBridge.isJeiLoaded()) {
            list.add(new String[]{"jei", "JEI"});
        }
        return list;
    }

    private void renderDesktopIcons(GuiGraphics g, int mouseX, int mouseY) {
        List<String[]> icons = getDesktopIconList();
        for (int i = 0; i < icons.size(); i++) {
            int col = i / 5;
            int row = i % 5;
            int ix = sX1 + 8 + col * 40;
            int iy = sY1 + 10 + row * 34;
            boolean hov = mouseX >= ix && mouseX <= ix + 36 && mouseY >= iy && mouseY <= iy + 30;
            boolean active = icons.get(i)[0].equals(activeApp) || ("jei".equals(icons.get(i)[0]) && jeiPaneOpen);
            if (hov || active) {
                g.fill(ix - 1, iy - 1, ix + 37, iy + 31, active ? 0x6656E4F8 : 0x44FFFFFF);
            }
            g.fill(ix + 7, iy + 2, ix + 29, iy + 18, 0xFF193242);
            g.fill(ix + 7, iy + 2, ix + 29, iy + 4, 0xFF56E4F8);
            String badge = icons.get(i)[1].substring(0, Math.min(2, icons.get(i)[1].length())).toUpperCase(Locale.ROOT);
            g.drawCenteredString(this.font, badge, ix + 18, iy + 7, 0xFFD7FDFF);
            g.drawCenteredString(this.font, icons.get(i)[1], ix + 18, iy + 20, 0xFFEAFBFF);
        }
    }

    private void renderWindowFrame(GuiGraphics g, int x1, int y1, int x2, int y2, String title, int accent) {
        g.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF56E4F8);
        g.fill(x1, y1, x2, y2, 0xEE101C26);
        g.fill(x1, y1, x2, y1 + 16, (accent & 0x00FFFFFF) | 0xDD000000);
        g.drawString(this.font, title, x1 + 6, y1 + 4, 0xFFFFFFFF, false);
        // [x] Window Close Button
        g.fill(x2 - 15, y1 + 2, x2 - 3, y1 + 14, 0xFFD0404B);
        g.drawCenteredString(this.font, "x", x2 - 9, y1 + 4, 0xFFFFFFFF);
    }

    private void renderAppContent(GuiGraphics g, int x1, int y1, int x2, int y2, int mouseX, int mouseY) {
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();
        switch (activeApp) {
            case "my_computer" -> {
                g.drawString(this.font, "Xotic Omnitech Workstation  //  Beta v0.1", x1 + 12, y1 + 26, 0xFF77E9FA, false);
                g.drawString(this.font, "Logged-In Account: " + getLoggedInUsername(), x1 + 12, y1 + 42, 0xFFEAFBFF, false);
                g.drawString(this.font, "XZ Coins Balance: " + NumberFormat.getNumberInstance(Locale.US).format(ClientXoticState.getBalance()) + " XZ", x1 + 12, y1 + 56, 0xFF52E5A8, false);
                g.drawString(this.font, "Active ATM Serial: " + (ClientXoticState.getActiveCardSerial().isEmpty() ? "None" : "#" + ClientXoticState.getActiveCardSerial()), x1 + 12, y1 + 70, 0xFFB0F5FE, false);
                int nexCnt = acc != null ? acc.nexusEntries.size() : 0;
                int mobCnt = acc != null ? acc.mobileNexusIds.size() : 0;
                g.drawString(this.font, "Nexus Connect Blocks: " + nexCnt + " / 20  (Mobile Paired: " + mobCnt + " / 5)", x1 + 12, y1 + 86, 0xFFFFD166, false);
                g.drawString(this.font, "Power Lifecycle: Esc = Stay Awake (Live CRT)  |  Start -> Shut Down = Lock", x1 + 12, y1 + 104, 0xFF9ECAD6, false);
                g.drawString(this.font, "The Remote: Shift+Right-Click any block -> Right-Click Computer to World Link.", x1 + 12, y1 + 118, 0xFF9ECAD6, false);
            }
            case "nexus" -> {
                int count = acc != null ? acc.nexusEntries.size() : 0;
                int mobCount = acc != null ? acc.mobileNexusIds.size() : 0;
                g.drawString(this.font, "Blocks: " + count + "/20 | Mobile: " + mobCount + "/5", x1 + 264, y1 + 28, 0xFF77E9FA, false);
                if (acc == null || acc.nexusEntries.isEmpty()) {
                    g.drawCenteredString(this.font, "No linked blocks yet.", (x1 + x2) / 2, y1 + 78, 0xFFB0F5FE);
                    g.drawCenteredString(this.font, "Click '+ New Machine UI' for Virtual Slot or use The Remote for World Links.", (x1 + x2) / 2, y1 + 92, 0xFF8AA8B8);
                    return;
                }
                int visible = Math.max(3, (y2 - y1 - 54) / 22);
                for (int i = 0; i < visible; i++) {
                    int idx = nexusScroll + i;
                    if (idx >= acc.nexusEntries.size()) break;
                    XoticAccountsData.NexusEntry e = acc.nexusEntries.get(idx);
                    int ry = y1 + 48 + i * 22;
                    g.fill(x1 + 8, ry, x2 - 8, ry + 20, 0xFF172B3B);
                    String modeTag = e.mode == XoticAccountsData.NexusMode.VIRTUAL_CHAMBER ? "[V]" : "[W]";
                    g.drawString(this.font, modeTag + " " + e.label, x1 + 14, ry + 6, 0xFFFFFFFF, false);

                    // [Open]
                    int ox = x2 - 144;
                    g.fill(ox, ry + 3, ox + 38, ry + 17, 0xFF2288A8);
                    g.drawCenteredString(this.font, "Open", ox + 19, ry + 6, 0xFFFFFFFF);

                    // [Slot] for Virtual Chamber entries
                    if (e.mode == XoticAccountsData.NexusMode.VIRTUAL_CHAMBER) {
                        int sx = x2 - 102;
                        g.fill(sx, ry + 3, sx + 32, ry + 17, 0xFF335568);
                        g.drawCenteredString(this.font, "Slot", sx + 16, ry + 6, 0xFFEAFBFF);
                    }

                    // [Mob] Mobile 5-slot pairing toggle
                    boolean paired = acc.mobileNexusIds.contains(e.id);
                    int mx = x2 - 66;
                    g.fill(mx, ry + 3, mx + 36, ry + 17, paired ? 0xFF2FA86B : 0xFF283A47);
                    g.drawCenteredString(this.font, paired ? "Mob*" : "Mob", mx + 18, ry + 6, 0xFFFFFFFF);

                    // [x] Remove
                    int rx = x2 - 26;
                    g.fill(rx, ry + 3, rx + 16, ry + 17, 0xFFB0303B);
                    g.drawCenteredString(this.font, "x", rx + 8, ry + 6, 0xFFFFFFFF);
                }
            }
            case "notepad" -> {
                g.drawString(this.font, "Saved Notes (Account Synced):", x1 + 10, y1 + 72, 0xFF77E9FA, false);
                if (acc != null) {
                    int row = 0;
                    for (Map.Entry<String, String> entry : acc.notes.entrySet()) {
                        int ny = y1 + 86 + row * 16;
                        if (ny + 14 > y2 - 6) break;
                        g.fill(x1 + 10, ny, x2 - 10, ny + 14, 0xFF172B3B);
                        String preview = entry.getKey() + ": " + entry.getValue();
                        if (preview.length() > 48) preview = preview.substring(0, 47) + ".";
                        g.drawString(this.font, preview, x1 + 14, ny + 3, 0xFFEAFBFF, false);
                        row++;
                    }
                }
            }
            case "paint" -> {
                // Palette swatches
                for (int i = 0; i < PAINT_PALETTE.length; i++) {
                    int px = x1 + 10 + i * 20;
                    int py = y1 + 22;
                    if (PAINT_PALETTE[i] == selectedPaintColor) {
                        g.fill(px - 1, py - 1, px + 17, py + 17, 0xFFFFFFFF);
                    }
                    g.fill(px, py, px + 16, py + 16, PAINT_PALETTE[i]);
                }
                // 20x14 Pixel Canvas
                int cell = Math.max(6, Math.min(11, (y2 - y1 - 52) / PAINT_ROWS));
                int cx0 = x1 + 14;
                int cy0 = y1 + 44;
                for (int r = 0; r < PAINT_ROWS; r++) {
                    for (int c = 0; c < PAINT_COLS; c++) {
                        g.fill(cx0 + c * cell, cy0 + r * cell, cx0 + (c + 1) * cell - 1, cy0 + (r + 1) * cell - 1, paintGrid[r][c]);
                    }
                }
            }
            case "calculator" -> {
                g.fill(x1 + 16, y1 + 24, x1 + 196, y1 + 46, 0xFF0A1219);
                g.drawString(this.font, calcDisplay, x1 + 22, y1 + 31, 0xFF77E9FA, false);
                // Stack breakdown
                try {
                    long val = (long) Double.parseDouble(calcDisplay);
                    if (val >= 0) {
                        g.drawString(this.font, "Stacks(64): " + (val / 64) + "x64 + " + (val % 64), x1 + 206, y1 + 31, 0xFF52E5A8, false);
                    }
                } catch (Exception ignored) {}

                String[] keys = {"7","8","9","/","4","5","6","*","1","2","3","-","C","0","=","+"};
                for (int i = 0; i < keys.length; i++) {
                    int kx = x1 + 16 + (i % 4) * 44;
                    int ky = y1 + 54 + (i / 4) * 24;
                    boolean hov = mouseX >= kx && mouseX <= kx + 40 && mouseY >= ky && mouseY <= ky + 20;
                    g.fill(kx, ky, kx + 40, ky + 20, hov ? 0xFF2985A2 : 0xFF1A3142);
                    g.drawCenteredString(this.font, keys[i], kx + 20, ky + 6, 0xFFFFFFFF);
                }
            }
            case "clock" -> {
                Minecraft mc = Minecraft.getInstance();
                long dayTime = mc.level != null ? mc.level.getDayTime() : 0L;
                long dayNum = dayTime / 24000L;
                long tod = dayTime % 24000L;
                int hour = (int) ((tod / 1000L + 6) % 24);
                int min = (int) ((tod % 1000L) * 60 / 1000L);
                String phase = tod < 5000 ? "Morning / Day" : (tod < 9000 ? "Noon" : (tod < 13000 ? "Evening" : "Night"));
                g.drawString(this.font, String.format("World Time: %02d:%02d  (%s)", hour, min, phase), x1 + 16, y1 + 28, 0xFF77E9FA, false);
                g.drawString(this.font, "In-Game Day: Day " + dayNum, x1 + 16, y1 + 44, 0xFFEAFBFF, false);
                g.drawString(this.font, "Local PC Time: " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")), x1 + 16, y1 + 60, 0xFFB0F5FE, false);
                long sw = stopwatchAccumMs + (stopwatchRunning ? System.currentTimeMillis() - stopwatchStartMs : 0L);
                g.drawString(this.font, String.format("Stopwatch: %02d:%02d.%d", (sw / 60000), (sw / 1000) % 60, (sw / 100) % 10), x1 + 16, y1 + 86, 0xFFFFD166, false);
            }
            case "personalize" -> {
                g.drawString(this.font, "Select Desktop Wallpaper & CRT Accent Color:", x1 + 14, y1 + 24, 0xFF77E9FA, false);
            }
            case "xoticbay" -> {
                List<XoticServerCatalogData.CatalogItemEntry> list = getFilteredBayEntries();
                int visible = Math.max(3, (y2 - y1 - 72) / 22);
                for (int i = 0; i < visible; i++) {
                    int idx = bayScroll + i;
                    if (idx >= list.size()) break;
                    XoticServerCatalogData.CatalogItemEntry e = list.get(idx);
                    int ry = y1 + 44 + i * 22;
                    g.fill(x1 + 8, ry, x2 - 8, ry + 20, 0xFF172B3B);
                    Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(e.itemId));
                    ItemStack st = (item != null && item != Items.AIR) ? new ItemStack(item, e.quantity) : new ItemStack(Items.BARRIER);
                    g.renderItem(st, x1 + 10, ry + 2);
                    String tier = "HELICOPTER_ITEM".equals(e.deliveryTier) ? "[Heli]" : "[Drone]";
                    g.drawString(this.font, e.quantity + "x " + st.getHoverName().getString() + " " + tier, x1 + 30, ry + 6, 0xFFFFFFFF, false);
                    g.drawString(this.font, e.price + " XZ", x2 - 108, ry + 6, 0xFF77E9FA, false);

                    int bx = x2 - 54;
                    g.fill(bx, ry + 3, bx + 42, ry + 17, 0xFF248C68);
                    g.drawCenteredString(this.font, "+ Cart", bx + 21, ry + 6, 0xFFFFFFFF);
                }
            }
            case "creatures" -> {
                g.drawString(this.font, "Computer-Exclusive Apex Creature Marketplace (Helicopter Cage Drop)", x1 + 8, y1 + 22, 0xFFFFD166, false);
                List<XoticServerCatalogData.CreatureCatalogEntry> list = ClientXoticState.getCachedCatalog().getCreatureEntries();
                int visible = Math.max(3, (y2 - y1 - 68) / 22);
                for (int i = 0; i < visible; i++) {
                    int idx = creatureScroll + i;
                    if (idx >= list.size()) break;
                    XoticServerCatalogData.CreatureCatalogEntry e = list.get(idx);
                    int ry = y1 + 38 + i * 22;
                    g.fill(x1 + 8, ry, x2 - 8, ry + 20, 0xFF241B29);
                    g.drawString(this.font, e.displayName + " (" + e.entityTypeId + ")", x1 + 14, ry + 6, 0xFFFFFFFF, false);
                    g.drawString(this.font, (e.price * creatureCount) + " XZ", x2 - 118, ry + 6, 0xFFFFD166, false);

                    int bx = x2 - 64;
                    g.fill(bx, ry + 3, bx + 52, ry + 17, 0xFFC0452B);
                    g.drawCenteredString(this.font, "Order", bx + 26, ry + 6, 0xFFFFFFFF);
                }
            }
            default -> {}
        }
    }

    private List<XoticServerCatalogData.CatalogItemEntry> getFilteredBayEntries() {
        String q = baySearchBox != null ? baySearchBox.getValue().trim().toLowerCase(Locale.ROOT) : "";
        List<XoticServerCatalogData.CatalogItemEntry> out = new ArrayList<>();
        for (XoticServerCatalogData.CatalogItemEntry e : ClientXoticState.getCachedCatalog().getBuyEntries()) {
            if (!"all".equals(bayCategory) && !bayCategory.equals(e.category)) continue;
            if (!q.isEmpty() && !e.itemId.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(e);
        }
        out.sort(baySortAsc ? Comparator.comparingLong(e -> e.price) : Comparator.comparingLong((XoticServerCatalogData.CatalogItemEntry e) -> e.price).reversed());
        return out;
    }

    private void renderJeiSidePane(GuiGraphics g, int x1, int y1, int x2, int y2, int mouseX, int mouseY) {
        g.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF56E4F8);
        g.fill(x1, y1, x2, y2, 0xEE0D1720);
        g.fill(x1, y1, x2, y1 + 14, 0xFF1F6E88);
        g.drawString(this.font, "JEI Browser (L:R / R:U)", x1 + 4, y1 + 3, 0xFFEAFBFF, false);

        int cols = 6;
        for (int i = 0; i < jeiResults.size(); i++) {
            int ix = x1 + 6 + (i % cols) * 19;
            int iy = y1 + 38 + (i / cols) * 19;
            if (iy + 18 > y2 - 4) break;
            boolean hov = mouseX >= ix && mouseX <= ix + 18 && mouseY >= iy && mouseY <= iy + 18;
            if (hov) g.fill(ix, iy, ix + 18, iy + 18, 0x6656E4F8);
            g.renderItem(jeiResults.get(i), ix + 1, iy + 1);
        }
    }

    private void renderTaskbar(GuiGraphics g, int mouseX, int mouseY, int accent) {
        g.fill(sX1, taskbarY, sX2, sY2, 0xEE0C1620);
        g.fill(sX1, taskbarY, sX2, taskbarY + 1, 0xFF56E4F8);
        // [Start] button
        g.fill(sX1 + 3, taskbarY + 2, sX1 + 52, sY2 - 2, startMenuOpen ? 0xFF56E4F8 : 0xFF1E6E88);
        g.drawCenteredString(this.font, "Start", sX1 + 27, taskbarY + 5, startMenuOpen ? 0xFF0C1620 : 0xFFFFFFFF);

        // Conditional JEI toggle button in taskbar (ONLY if JEI is installed)
        if (JeiCompatBridge.isJeiLoaded()) {
            int jx = sX1 + 56;
            g.fill(jx, taskbarY + 2, jx + 34, sY2 - 2, jeiPaneOpen ? 0xFF2FA86B : 0xFF243A4A);
            g.drawCenteredString(this.font, "JEI", jx + 17, taskbarY + 5, 0xFFFFFFFF);
        }

        // Right-side Account & Live Clock
        String rightInfo = getLoggedInUsername() + "  |  " + ClientXoticState.getBalance() + " XZ  |  "
                + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        int rw = this.font.width(rightInfo);
        g.drawString(this.font, rightInfo, sX2 - rw - 6, taskbarY + 5, 0xFFD7FDFF, false);
    }

    private void renderStartMenu(GuiGraphics g, int mouseX, int mouseY) {
        int sx = sX1 + 3;
        int sy = taskbarY - 96;
        g.fill(sx - 1, sy - 1, sx + 116, taskbarY, 0xFF56E4F8);
        g.fill(sx, sy, sx + 115, taskbarY, 0xF5101B26);
        g.drawString(this.font, "XOTIC OS MENU", sx + 8, sy + 6, 0xFF77E9FA, false);

        String[] items = {"Desktop", "Nexus Connect", "Lock / Switch User", "Shut Down"};
        for (int i = 0; i < items.length; i++) {
            int iy = sy + 20 + i * 18;
            boolean hov = mouseX >= sx + 4 && mouseX <= sx + 111 && mouseY >= iy && mouseY <= iy + 16;
            int bg = (i == 3) ? (hov ? 0xFFE04550 : 0xFF8B1E28) : (hov ? 0xFF245E78 : 0xFF172A38);
            g.fill(sx + 4, iy, sx + 111, iy + 16, bg);
            g.drawString(this.font, items[i], sx + 9, iy + 4, 0xFFFFFFFF, false);
        }
    }

    private void drawCustomOsCursor(GuiGraphics g, int mx, int my) {
        // Sleek cyan-rimmed Xotic OS pointer
        g.fill(mx, my, mx + 2, my + 10, 0xFF0A1016);
        g.fill(mx, my, mx + 8, my + 2, 0xFF0A1016);
        g.fill(mx + 1, my + 1, mx + 3, my + 8, 0xFF77E9FA);
        g.fill(mx + 1, my + 1, mx + 7, my + 3, 0xFF77E9FA);
        g.fill(mx + 3, my + 3, mx + 6, my + 6, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ("login".equals(activeApp)) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        // 1. Start Menu clicks
        if (startMenuOpen) {
            int sx = sX1 + 3;
            int sy = taskbarY - 96;
            for (int i = 0; i < 4; i++) {
                int iy = sy + 20 + i * 18;
                if (mouseX >= sx + 4 && mouseX <= sx + 111 && mouseY >= iy && mouseY <= iy + 16) {
                    startMenuOpen = false;
                    if (i == 0) { activeApp = "desktop"; init(); }
                    else if (i == 1) { activeApp = "nexus"; init(); }
                    else if (i == 2) { activeApp = "login"; init(); }
                    else if (i == 3) { triggerShutDown(); }
                    return true;
                }
            }
            startMenuOpen = false;
        }

        // 2. Taskbar Start & JEI toggle
        if (mouseY >= taskbarY && mouseY <= sY2) {
            if (mouseX >= sX1 + 3 && mouseX <= sX1 + 52) {
                startMenuOpen = !startMenuOpen;
                return true;
            }
            if (JeiCompatBridge.isJeiLoaded() && mouseX >= sX1 + 56 && mouseX <= sX1 + 90) {
                jeiPaneOpen = !jeiPaneOpen;
                ClientNexusBridge.setJeiSidePanelOpen(jeiPaneOpen);
                init();
                return true;
            }
        }

        // 3. Desktop icons
        List<String[]> icons = getDesktopIconList();
        for (int i = 0; i < icons.size(); i++) {
            int col = i / 5;
            int row = i % 5;
            int ix = sX1 + 8 + col * 40;
            int iy = sY1 + 10 + row * 34;
            if (mouseX >= ix && mouseX <= ix + 36 && mouseY >= iy && mouseY <= iy + 30) {
                String id = icons.get(i)[0];
                if ("jei".equals(id)) {
                    jeiPaneOpen = !jeiPaneOpen;
                    ClientNexusBridge.setJeiSidePanelOpen(jeiPaneOpen);
                } else {
                    activeApp = id;
                    pushAwakeState();
                }
                init();
                return true;
            }
        }

        // 4. JEI side pane item clicks (Left-Click: Recipes, Right-Click: Uses)
        if (JeiCompatBridge.isJeiLoaded() && jeiPaneOpen && mouseX >= sX2 - 130) {
            int x1 = sX2 - 130;
            int y1 = sY1 + 6;
            for (int i = 0; i < jeiResults.size(); i++) {
                int ix = x1 + 6 + (i % 6) * 19;
                int iy = y1 + 38 + (i / 6) * 19;
                if (mouseX >= ix && mouseX <= ix + 18 && mouseY >= iy && mouseY <= iy + 18) {
                    if (button == 1) JeiCompatBridge.openUses(jeiResults.get(i));
                    else JeiCompatBridge.openRecipes(jeiResults.get(i));
                    return true;
                }
            }
        }

        // 5. Active Window close & interactive controls
        int workRight = (JeiCompatBridge.isJeiLoaded() && jeiPaneOpen) ? (sX2 - 134) : sX2;
        if (!"desktop".equals(activeApp)) {
            int wX1 = sX1 + 88;
            int wY1 = sY1 + 12;
            int wX2 = Math.max(wX1 + 210, workRight - 10);
            int wY2 = taskbarY - 8;

            // [x] close window
            if (mouseX >= wX2 - 15 && mouseX <= wX2 - 3 && mouseY >= wY1 + 2 && mouseY <= wY1 + 14) {
                activeApp = "desktop";
                pushAwakeState();
                init();
                return true;
            }

            if (handleAppClick(wX1, wY1, wX2, wY2, mouseX, mouseY, button)) {
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleAppClick(int x1, int y1, int x2, int y2, double mx, double my, int button) {
        if (button != 0) return false;
        XoticAccountsData.XoticAccount acc = ClientXoticState.getActiveAccount();

        switch (activeApp) {
            case "nexus" -> {
                if (acc == null) return false;
                int visible = Math.max(3, (y2 - y1 - 54) / 22);
                for (int i = 0; i < visible; i++) {
                    int idx = nexusScroll + i;
                    if (idx >= acc.nexusEntries.size()) break;
                    XoticAccountsData.NexusEntry e = acc.nexusEntries.get(idx);
                    int ry = y1 + 48 + i * 22;
                    if (my < ry + 3 || my > ry + 17) continue;

                    if (mx >= x2 - 144 && mx <= x2 - 106) {
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Account", getLoggedInUsername());
                        tag.putString("EntryId", e.id);
                        tag.putLong("ComputerPos", computerPos.asLong());
                        tag.putBoolean("Mobile", false);
                        pushAwakeState();
                        ModNetwork.sendToServer(new NexusActionPacket(NexusActionPacket.Action.OPEN_MACHINE_UI, tag));
                        return true;
                    }
                    if (e.mode == XoticAccountsData.NexusMode.VIRTUAL_CHAMBER && mx >= x2 - 102 && mx <= x2 - 70) {
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Account", getLoggedInUsername());
                        tag.putString("EntryId", e.id);
                        tag.putLong("ComputerPos", computerPos.asLong());
                        ModNetwork.sendToServer(new NexusActionPacket(NexusActionPacket.Action.OPEN_VIRTUAL_SLOT_BUILDER, tag));
                        return true;
                    }
                    if (mx >= x2 - 66 && mx <= x2 - 30) {
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Account", getLoggedInUsername());
                        tag.putString("EntryId", e.id);
                        ModNetwork.sendToServer(new NexusActionPacket(NexusActionPacket.Action.TOGGLE_MOBILE_ASSIGNMENT, tag));
                        return true;
                    }
                    if (mx >= x2 - 26 && mx <= x2 - 10) {
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Account", getLoggedInUsername());
                        tag.putString("EntryId", e.id);
                        ModNetwork.sendToServer(new NexusActionPacket(NexusActionPacket.Action.REMOVE_ENTRY, tag));
                        return true;
                    }
                }
            }
            case "paint" -> {
                for (int i = 0; i < PAINT_PALETTE.length; i++) {
                    int px = x1 + 10 + i * 20;
                    int py = y1 + 22;
                    if (mx >= px && mx <= px + 16 && my >= py && my <= py + 16) {
                        selectedPaintColor = PAINT_PALETTE[i];
                        return true;
                    }
                }
                if (paintAt(x1, y1, y2, mx, my)) {
                    paintingDrag = true;
                    return true;
                }
            }
            case "calculator" -> {
                String[] keys = {"7","8","9","/","4","5","6","*","1","2","3","-","C","0","=","+"};
                for (int i = 0; i < keys.length; i++) {
                    int kx = x1 + 16 + (i % 4) * 44;
                    int ky = y1 + 54 + (i / 4) * 24;
                    if (mx >= kx && mx <= kx + 40 && my >= ky && my <= ky + 20) {
                        pressCalcKey(keys[i]);
                        return true;
                    }
                }
            }
            case "xoticbay" -> {
                List<XoticServerCatalogData.CatalogItemEntry> list = getFilteredBayEntries();
                int visible = Math.max(3, (y2 - y1 - 72) / 22);
                for (int i = 0; i < visible; i++) {
                    int idx = bayScroll + i;
                    if (idx >= list.size()) break;
                    int ry = y1 + 44 + i * 22;
                    int bx = x2 - 54;
                    if (mx >= bx && mx <= bx + 42 && my >= ry + 3 && my <= ry + 17) {
                        String id = list.get(idx).id;
                        bayCart.merge(id, 1, Integer::sum);
                        init();
                        return true;
                    }
                }
            }
            case "creatures" -> {
                List<XoticServerCatalogData.CreatureCatalogEntry> list = ClientXoticState.getCachedCatalog().getCreatureEntries();
                int visible = Math.max(3, (y2 - y1 - 68) / 22);
                for (int i = 0; i < visible; i++) {
                    int idx = creatureScroll + i;
                    if (idx >= list.size()) break;
                    int ry = y1 + 38 + i * 22;
                    int bx = x2 - 64;
                    if (mx >= bx && mx <= bx + 52 && my >= ry + 3 && my <= ry + 17) {
                        CompoundTag tag = new CompoundTag();
                        tag.putString("Account", getLoggedInUsername());
                        tag.putString("EntryId", list.get(idx).id);
                        tag.putInt("Count", creatureCount);
                        tag.putInt("X", parseInt(addrXBox != null ? addrXBox.getValue() : "0", 0));
                        tag.putInt("Y", parseInt(addrYBox != null ? addrYBox.getValue() : "64", 64));
                        tag.putInt("Z", parseInt(addrZBox != null ? addrZBox.getValue() : "0", 0));
                        ModNetwork.sendToServer(new DeliveryActionPacket(DeliveryActionPacket.Action.CHECKOUT_CREATURE, tag));
                        return true;
                    }
                }
            }
            default -> {}
        }
        return false;
    }

    private boolean paintAt(int x1, int y1, int y2, double mx, double my) {
        int cell = Math.max(6, Math.min(11, (y2 - y1 - 52) / PAINT_ROWS));
        int c = (int) ((mx - (x1 + 14)) / cell);
        int r = (int) ((my - (y1 + 44)) / cell);
        if (r >= 0 && r < PAINT_ROWS && c >= 0 && c < PAINT_COLS) {
            paintGrid[r][c] = selectedPaintColor;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if ("paint".equals(activeApp) && paintingDrag) {
            int workRight = (JeiCompatBridge.isJeiLoaded() && jeiPaneOpen) ? (sX2 - 134) : sX2;
            paintAt(sX1 + 88, sY1 + 12, taskbarY - 8, mouseX, mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        paintingDrag = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if ("nexus".equals(activeApp)) {
            if (delta < 0) nexusScroll++;
            else if (delta > 0 && nexusScroll > 0) nexusScroll--;
            return true;
        }
        if ("xoticbay".equals(activeApp)) {
            if (delta < 0) bayScroll++;
            else if (delta > 0 && bayScroll > 0) bayScroll--;
            return true;
        }
        if ("creatures".equals(activeApp)) {
            if (delta < 0) creatureScroll++;
            else if (delta > 0 && creatureScroll > 0) creatureScroll--;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private void pressCalcKey(String k) {
        if ("C".equals(k)) {
            calcDisplay = "0";
            calcAcc = 0.0;
            calcOp = "";
            calcClearNext = true;
            return;
        }
        if ("+-*/".contains(k)) {
            calcAcc = parseDoubleSafe(calcDisplay);
            calcOp = k;
            calcClearNext = true;
            return;
        }
        if ("=".equals(k)) {
            double rhs = parseDoubleSafe(calcDisplay);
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
        if (calcClearNext || "0".equals(calcDisplay)) {
            calcDisplay = k;
            calcClearNext = false;
        } else if (calcDisplay.length() < 12) {
            calcDisplay += k;
        }
    }

    private static double parseDoubleSafe(String s) {
        try { return Double.parseDouble(s); } catch (Exception e) { return 0.0; }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
