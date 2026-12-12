package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.data.XoticAccountsData;
import net.xoticstudioz.omnitech.network.ModNetwork;

import java.util.function.Supplier;

public class AccountActionPacket {
    public enum Action {
        REGISTER,
        LOGIN,
        CHANGE_PASSWORD,
        SET_THEME,
        INSTALL_XHUB_APP,
        UNINSTALL_XHUB_APP,
        SET_HOME_SLOT,
        SAVE_NOTE,
        DELETE_NOTE,
        ADD_WAYPOINT,
        DELETE_WAYPOINT,
        ADD_CONTACT,
        SEND_CHAT,
        SAVE_CALENDAR,
        SET_VAULT_PIN,
        SAVE_VAULT_NOTE,
        SAVE_HIGHSCORE,
        TOGGLE_WISHLIST,
        ADD_BIOSCAN
    }

    private final Action action;
    private final String username;
    private final CompoundTag payload;

    public AccountActionPacket(Action action, String username, CompoundTag payload) {
        this.action = action;
        this.username = username == null ? "" : username;
        this.payload = payload != null ? payload : new CompoundTag();
    }

    public static void encode(AccountActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeUtf(msg.username, 64);
        buf.writeNbt(msg.payload);
    }

    public static AccountActionPacket decode(FriendlyByteBuf buf) {
        Action a = buf.readEnum(Action.class);
        String u = buf.readUtf(64);
        CompoundTag p = buf.readNbt();
        return new AccountActionPacket(a, u, p != null ? p : new CompoundTag());
    }

    public static void handle(AccountActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.getServer() == null) return;

            XoticAccountsData store = XoticAccountsData.get(player.getServer());
            switch (msg.action) {
                case REGISTER -> {
                    String pass = msg.payload.getString("Password");
                    XoticAccountsData.XoticAccount created = store.createAccount(msg.username, pass, player.getUUID());
                    if (created != null) {
                        ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(created.toClientSafeNbt()));
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Xotic Account", "Created & signed into " + created.displayUsername));
                    } else {
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Xotic Account", "Username already exists or invalid."));
                    }
                    return;
                }
                case LOGIN -> {
                    String pass = msg.payload.getString("Password");
                    if (store.verifyCredentials(msg.username, pass)) {
                        XoticAccountsData.XoticAccount acc = store.getAccount(msg.username);
                        ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Xotic Account", "Signed in as " + acc.displayUsername));
                    } else {
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Login Denied", "Incorrect username or password."));
                    }
                    return;
                }
                default -> {}
            }

            XoticAccountsData.XoticAccount acc = store.getAccount(msg.username);
            if (acc == null) return;

            switch (msg.action) {
                case CHANGE_PASSWORD -> {
                    boolean ok = store.changePassword(msg.username, msg.payload.getString("Old"), msg.payload.getString("New"));
                    ModNetwork.sendToPlayer(player, new ClientToastPacket("Security", ok ? "Password updated." : "Current password mismatch."));
                }
                case SET_THEME -> {
                    acc.wallpaperId = msg.payload.getString("Wallpaper");
                    acc.accentColor = msg.payload.getInt("Accent");
                    store.setDirty();
                }
                case INSTALL_XHUB_APP -> {
                    String app = msg.payload.getString("AppId");
                    if (!app.isEmpty() && !acc.installedXHubApps.contains(app)) {
                        acc.installedXHubApps.add(app);
                        store.setDirty();
                    }
                }
                case UNINSTALL_XHUB_APP -> {
                    String app = msg.payload.getString("AppId");
                    if (acc.installedXHubApps.remove(app)) {
                        for (int i = 0; i < 3; i++) {
                            if (app.equals(acc.customHomeSlots[i])) acc.customHomeSlots[i] = "";
                        }
                        store.setDirty();
                    }
                }
                case SET_HOME_SLOT -> {
                    int idx = msg.payload.getInt("Slot");
                    if (idx >= 0 && idx < 3) {
                        acc.customHomeSlots[idx] = msg.payload.getString("AppId");
                        store.setDirty();
                    }
                }
                case SAVE_NOTE -> {
                    String title = msg.payload.getString("Title");
                    if (!title.isEmpty()) {
                        acc.notes.put(title, msg.payload.getString("Body"));
                        store.setDirty();
                    }
                }
                case DELETE_NOTE -> {
                    acc.notes.remove(msg.payload.getString("Title"));
                    store.setDirty();
                }
                case ADD_WAYPOINT -> {
                    acc.waypoints.add(new XoticAccountsData.Waypoint(
                            msg.payload.getString("Name"),
                            msg.payload.getString("Dim"),
                            msg.payload.getInt("X"),
                            msg.payload.getInt("Y"),
                            msg.payload.getInt("Z"),
                            msg.payload.getInt("Color")
                    ));
                    store.setDirty();
                }
                case DELETE_WAYPOINT -> {
                    int idx = msg.payload.getInt("Index");
                    if (idx >= 0 && idx < acc.waypoints.size()) {
                        acc.waypoints.remove(idx);
                        store.setDirty();
                    }
                }
                case ADD_CONTACT -> {
                    String c = msg.payload.getString("Target");
                    if (!c.isEmpty() && !acc.contacts.contains(c)) {
                        acc.contacts.add(c);
                        store.setDirty();
                    }
                }
                case SEND_CHAT -> {
                    String target = msg.payload.getString("Target");
                    String text = msg.payload.getString("Text");
                    XoticAccountsData.XoticAccount dest = store.getAccount(target);
                    if (dest != null && !text.isEmpty()) {
                        XoticAccountsData.ChatMessage cm = new XoticAccountsData.ChatMessage(
                                acc.displayUsername, dest.displayUsername, text, System.currentTimeMillis());
                        acc.inbox.add(cm);
                        if (dest != acc) dest.inbox.add(cm);
                        store.setDirty();
                    }
                }
                case SAVE_CALENDAR -> {
                    acc.calendarNotes.put(msg.payload.getLong("Day"), msg.payload.getString("Text"));
                    store.setDirty();
                }
                case SET_VAULT_PIN -> {
                    acc.vaultPinHash = XoticAccountsData.hashPassword(msg.payload.getString("Pin"));
                    store.setDirty();
                }
                case SAVE_VAULT_NOTE -> {
                    String title = msg.payload.getString("Title");
                    if (!title.isEmpty()) {
                        acc.vaultNotes.put(title, msg.payload.getString("Body"));
                        store.setDirty();
                    }
                }
                case SAVE_HIGHSCORE -> {
                    String game = msg.payload.getString("Game");
                    int score = msg.payload.getInt("Score");
                    if (score > acc.arcadeHighScores.getOrDefault(game, 0)) {
                        acc.arcadeHighScores.put(game, score);
                        store.setDirty();
                    }
                }
                case TOGGLE_WISHLIST -> {
                    String entryId = msg.payload.getString("EntryId");
                    if (acc.wishlist.contains(entryId)) acc.wishlist.remove(entryId);
                    else acc.wishlist.add(entryId);
                    store.setDirty();
                }
                case ADD_BIOSCAN -> {
                    String mobId = msg.payload.getString("MobId");
                    if (!mobId.isEmpty() && !acc.bioScanMobs.contains(mobId)) {
                        acc.bioScanMobs.add(mobId);
                        store.setDirty();
                    }
                }
                default -> {}
            }

            ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
        });
        ctx.get().setPacketHandled(true);
    }
}
