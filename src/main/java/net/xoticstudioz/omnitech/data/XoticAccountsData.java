package net.xoticstudioz.omnitech.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shared multi-account Xotic Account registry stored globally per world.
 * Any player can create multiple accounts; any device (Computer or Smartphone)
 * knowing the username + password can sign in.
 */
public class XoticAccountsData extends SavedData {
    public static final String DATA_NAME = "xotic_omnitech_accounts";
    public static final int MAX_NEXUS_BLOCKS = 20;
    public static final int MAX_MOBILE_NEXUS = 5;
    public static final int MAX_MOBILE_CCTV = 5;

    private final Map<String, XoticAccount> accounts = new LinkedHashMap<>();

    public static XoticAccountsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                XoticAccountsData::load, XoticAccountsData::new, DATA_NAME);
    }

    public static String hashPassword(String rawPassword) {
        if (rawPassword == null) rawPassword = "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(("xotic_salt_v1:" + rawPassword).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(rawPassword.hashCode());
        }
    }

    public boolean accountExists(String username) {
        return username != null && accounts.containsKey(normalize(username));
    }

    public XoticAccount getAccount(String username) {
        if (username == null) return null;
        return accounts.get(normalize(username));
    }

    public XoticAccount createAccount(String username, String rawPassword, UUID creatorUuid) {
        String key = normalize(username);
        if (key.isEmpty() || accounts.containsKey(key)) return null;
        XoticAccount acc = new XoticAccount(username.trim(), hashPassword(rawPassword), creatorUuid);
        accounts.put(key, acc);
        setDirty();
        return acc;
    }

    public boolean verifyCredentials(String username, String rawPassword) {
        XoticAccount acc = getAccount(username);
        return acc != null && acc.passwordHash.equals(hashPassword(rawPassword));
    }

    public boolean verifyPasswordHash(String username, String passwordHash) {
        XoticAccount acc = getAccount(username);
        return acc != null && acc.passwordHash.equals(passwordHash);
    }

    public boolean changePassword(String username, String oldRaw, String newRaw) {
        XoticAccount acc = getAccount(username);
        if (acc == null || !acc.passwordHash.equals(hashPassword(oldRaw))) return false;
        acc.passwordHash = hashPassword(newRaw);
        setDirty();
        return true;
    }

    public List<String> getAllUsernames() {
        List<String> list = new ArrayList<>();
        for (XoticAccount acc : accounts.values()) {
            list.add(acc.displayUsername);
        }
        return list;
    }

    public int allocateNextChamberSlot() {
        Set<Integer> used = new HashSet<>();
        for (XoticAccount acc : accounts.values()) {
            for (NexusEntry e : acc.nexusEntries) {
                if (e.mode == NexusMode.VIRTUAL_CHAMBER && e.chamberSlotIndex >= 0) {
                    used.add(e.chamberSlotIndex);
                }
            }
        }
        int idx = 0;
        while (used.contains(idx)) idx++;
        return idx;
    }

    private static String normalize(String u) {
        return u == null ? "" : u.trim().toLowerCase(Locale.ROOT);
    }

    public static XoticAccountsData load(CompoundTag tag) {
        XoticAccountsData data = new XoticAccountsData();
        ListTag list = tag.getList("Accounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            XoticAccount acc = XoticAccount.fromNbt(list.getCompound(i));
            if (!acc.displayUsername.isEmpty()) {
                data.accounts.put(normalize(acc.displayUsername), acc);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (XoticAccount acc : accounts.values()) {
            list.add(acc.toNbt());
        }
        tag.put("Accounts", list);
        return tag;
    }

    public enum NexusMode {
        VIRTUAL_CHAMBER,
        WORLD_LINK
    }

    public static class NexusEntry {
        public String id;
        public String label;
        public String iconId;
        public NexusMode mode;
        public String dimension;
        public BlockPos pos;
        public String blockItemId;
        public CompoundTag blockItemNbt;
        public int chamberSlotIndex = -1;

        public NexusEntry() {
            this.id = UUID.randomUUID().toString();
            this.label = "Machine";
            this.iconId = "nexus";
            this.mode = NexusMode.VIRTUAL_CHAMBER;
            this.dimension = "xotic_omnitech:nexus_chamber";
            this.pos = BlockPos.ZERO;
            this.blockItemId = "";
            this.blockItemNbt = new CompoundTag();
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", id);
            t.putString("Label", label);
            t.putString("IconId", iconId);
            t.putString("Mode", mode.name());
            t.putString("Dimension", dimension);
            t.putLong("Pos", pos.asLong());
            t.putString("BlockItemId", blockItemId);
            if (blockItemNbt != null && !blockItemNbt.isEmpty()) {
                t.put("BlockItemNbt", blockItemNbt.copy());
            }
            t.putInt("ChamberSlot", chamberSlotIndex);
            return t;
        }

        public static NexusEntry fromNbt(CompoundTag t) {
            NexusEntry e = new NexusEntry();
            e.id = t.getString("Id");
            e.label = t.getString("Label");
            e.iconId = t.getString("IconId");
            try {
                e.mode = NexusMode.valueOf(t.getString("Mode"));
            } catch (Exception ex) {
                e.mode = NexusMode.WORLD_LINK;
            }
            e.dimension = t.getString("Dimension");
            e.pos = BlockPos.of(t.getLong("Pos"));
            e.blockItemId = t.getString("BlockItemId");
            e.blockItemNbt = t.contains("BlockItemNbt", Tag.TAG_COMPOUND) ? t.getCompound("BlockItemNbt").copy() : new CompoundTag();
            e.chamberSlotIndex = t.getInt("ChamberSlot");
            return e;
        }
    }

    public static class Waypoint {
        public String name;
        public String dimension;
        public int x, y, z;
        public int color;

        public Waypoint(String name, String dimension, int x, int y, int z, int color) {
            this.name = name;
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.color = color;
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("Name", name);
            t.putString("Dim", dimension);
            t.putInt("X", x);
            t.putInt("Y", y);
            t.putInt("Z", z);
            t.putInt("Color", color);
            return t;
        }

        public static Waypoint fromNbt(CompoundTag t) {
            return new Waypoint(t.getString("Name"), t.getString("Dim"),
                    t.getInt("X"), t.getInt("Y"), t.getInt("Z"), t.getInt("Color"));
        }
    }

    public static class ChatMessage {
        public String senderAccount;
        public String targetAccount;
        public String text;
        public long timestamp;

        public ChatMessage(String senderAccount, String targetAccount, String text, long timestamp) {
            this.senderAccount = senderAccount;
            this.targetAccount = targetAccount;
            this.text = text;
            this.timestamp = timestamp;
        }

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("From", senderAccount);
            t.putString("To", targetAccount);
            t.putString("Text", text);
            t.putLong("Time", timestamp);
            return t;
        }

        public static ChatMessage fromNbt(CompoundTag t) {
            return new ChatMessage(t.getString("From"), t.getString("To"), t.getString("Text"), t.getLong("Time"));
        }
    }

    public static class OrderRecord {
        public String orderId;
        public String summary;
        public long totalCost;
        public String deliveryType;
        public String status;
        public long gameDay;
        public BlockPos targetPos;

        public CompoundTag toNbt() {
            CompoundTag t = new CompoundTag();
            t.putString("Id", orderId);
            t.putString("Summary", summary);
            t.putLong("Cost", totalCost);
            t.putString("Type", deliveryType);
            t.putString("Status", status);
            t.putLong("Day", gameDay);
            t.putLong("Pos", targetPos.asLong());
            return t;
        }

        public static OrderRecord fromNbt(CompoundTag t) {
            OrderRecord r = new OrderRecord();
            r.orderId = t.getString("Id");
            r.summary = t.getString("Summary");
            r.totalCost = t.getLong("Cost");
            r.deliveryType = t.getString("Type");
            r.status = t.getString("Status");
            r.gameDay = t.getLong("Day");
            r.targetPos = BlockPos.of(t.getLong("Pos"));
            return r;
        }
    }

    public static class XoticAccount {
        public String displayUsername;
        public String passwordHash;
        public UUID creatorUuid;
        public String wallpaperId = "cyan_grid";
        public int accentColor = 0xFF38D9F5;
        public String vaultPinHash = "";

        public final List<String> installedXHubApps = new ArrayList<>();
        public final String[] customHomeSlots = new String[]{"", "", ""};
        public final List<NexusEntry> nexusEntries = new ArrayList<>();
        public final List<String> mobileNexusIds = new ArrayList<>();
        public final List<String> mobileCctvIds = new ArrayList<>();
        public final Map<String, String> notes = new LinkedHashMap<>();
        public final Map<String, String> vaultNotes = new LinkedHashMap<>();
        public final List<Waypoint> waypoints = new ArrayList<>();
        public final List<String> contacts = new ArrayList<>();
        public final List<ChatMessage> inbox = new ArrayList<>();
        public final List<String> bioScanMobs = new ArrayList<>();
        public final Map<Long, String> calendarNotes = new HashMap<>();
        public final Map<String, Integer> arcadeHighScores = new HashMap<>();
        public final List<OrderRecord> orderHistory = new ArrayList<>();
        public final List<String> wishlist = new ArrayList<>();

        public XoticAccount(String displayUsername, String passwordHash, UUID creatorUuid) {
            this.displayUsername = displayUsername;
            this.passwordHash = passwordHash;
            this.creatorUuid = creatorUuid != null ? creatorUuid : new UUID(0L, 0L);
        }

        public boolean addNexusEntry(NexusEntry entry) {
            if (nexusEntries.size() >= MAX_NEXUS_BLOCKS) return false;
            nexusEntries.add(entry);
            return true;
        }

        public boolean removeNexusEntry(String entryId) {
            mobileNexusIds.remove(entryId);
            return nexusEntries.removeIf(e -> e.id.equals(entryId));
        }

        public boolean toggleMobileNexus(String entryId) {
            if (mobileNexusIds.contains(entryId)) {
                mobileNexusIds.remove(entryId);
                return true;
            }
            if (mobileNexusIds.size() >= MAX_MOBILE_NEXUS) return false;
            mobileNexusIds.add(entryId);
            return true;
        }

        public CompoundTag toNbt() {
            return toNbt(true);
        }

        public CompoundTag toClientSafeNbt() {
            return toNbt(false);
        }

        private CompoundTag toNbt(boolean includeSecrets) {
            CompoundTag tag = new CompoundTag();
            tag.putString("Username", displayUsername);
            if (includeSecrets) {
                tag.putString("PasswordHash", passwordHash);
                tag.putString("VaultPinHash", vaultPinHash);
            } else {
                tag.putBoolean("HasVaultPin", !vaultPinHash.isEmpty());
            }
            tag.putUUID("Creator", creatorUuid);
            tag.putString("Wallpaper", wallpaperId);
            tag.putInt("Accent", accentColor);

            ListTag apps = new ListTag();
            for (String a : installedXHubApps) apps.add(StringTag.valueOf(a));
            tag.put("XHubApps", apps);

            ListTag slots = new ListTag();
            for (int i = 0; i < 3; i++) slots.add(StringTag.valueOf(customHomeSlots[i] == null ? "" : customHomeSlots[i]));
            tag.put("HomeSlots", slots);

            ListTag nexus = new ListTag();
            for (NexusEntry e : nexusEntries) nexus.add(e.toNbt());
            tag.put("NexusEntries", nexus);

            ListTag mobNex = new ListTag();
            for (String id : mobileNexusIds) mobNex.add(StringTag.valueOf(id));
            tag.put("MobileNexus", mobNex);

            ListTag mobCctv = new ListTag();
            for (String id : mobileCctvIds) mobCctv.add(StringTag.valueOf(id));
            tag.put("MobileCctv", mobCctv);

            CompoundTag notesTag = new CompoundTag();
            notes.forEach(notesTag::putString);
            tag.put("Notes", notesTag);

            CompoundTag vNotesTag = new CompoundTag();
            vaultNotes.forEach(vNotesTag::putString);
            tag.put("VaultNotes", vNotesTag);

            ListTag wpList = new ListTag();
            for (Waypoint w : waypoints) wpList.add(w.toNbt());
            tag.put("Waypoints", wpList);

            ListTag contactsList = new ListTag();
            for (String c : contacts) contactsList.add(StringTag.valueOf(c));
            tag.put("Contacts", contactsList);

            ListTag inboxList = new ListTag();
            for (ChatMessage m : inbox) inboxList.add(m.toNbt());
            tag.put("Inbox", inboxList);

            ListTag bioList = new ListTag();
            for (String b : bioScanMobs) bioList.add(StringTag.valueOf(b));
            tag.put("BioScan", bioList);

            CompoundTag calTag = new CompoundTag();
            calendarNotes.forEach((day, txt) -> calTag.putString(String.valueOf(day), txt));
            tag.put("Calendar", calTag);

            CompoundTag scoreTag = new CompoundTag();
            arcadeHighScores.forEach(scoreTag::putInt);
            tag.put("Scores", scoreTag);

            ListTag ordersList = new ListTag();
            for (OrderRecord r : orderHistory) ordersList.add(r.toNbt());
            tag.put("Orders", ordersList);

            ListTag wishList = new ListTag();
            for (String w : wishlist) wishList.add(StringTag.valueOf(w));
            tag.put("Wishlist", wishList);

            return tag;
        }

        public static XoticAccount fromNbt(CompoundTag tag) {
            UUID creator = tag.hasUUID("Creator") ? tag.getUUID("Creator") : new UUID(0L, 0L);
            XoticAccount acc = new XoticAccount(tag.getString("Username"), tag.getString("PasswordHash"), creator);
            acc.vaultPinHash = tag.getString("VaultPinHash");
            if (tag.contains("Wallpaper")) acc.wallpaperId = tag.getString("Wallpaper");
            if (tag.contains("Accent")) acc.accentColor = tag.getInt("Accent");

            ListTag apps = tag.getList("XHubApps", Tag.TAG_STRING);
            for (int i = 0; i < apps.size(); i++) acc.installedXHubApps.add(apps.getString(i));

            ListTag slots = tag.getList("HomeSlots", Tag.TAG_STRING);
            for (int i = 0; i < Math.min(3, slots.size()); i++) acc.customHomeSlots[i] = slots.getString(i);

            ListTag nexus = tag.getList("NexusEntries", Tag.TAG_COMPOUND);
            for (int i = 0; i < nexus.size(); i++) acc.nexusEntries.add(NexusEntry.fromNbt(nexus.getCompound(i)));

            ListTag mobNex = tag.getList("MobileNexus", Tag.TAG_STRING);
            for (int i = 0; i < mobNex.size(); i++) acc.mobileNexusIds.add(mobNex.getString(i));

            ListTag mobCctv = tag.getList("MobileCctv", Tag.TAG_STRING);
            for (int i = 0; i < mobCctv.size(); i++) acc.mobileCctvIds.add(mobCctv.getString(i));

            CompoundTag notesTag = tag.getCompound("Notes");
            for (String k : notesTag.getAllKeys()) acc.notes.put(k, notesTag.getString(k));

            CompoundTag vNotesTag = tag.getCompound("VaultNotes");
            for (String k : vNotesTag.getAllKeys()) acc.vaultNotes.put(k, vNotesTag.getString(k));

            ListTag wpList = tag.getList("Waypoints", Tag.TAG_COMPOUND);
            for (int i = 0; i < wpList.size(); i++) acc.waypoints.add(Waypoint.fromNbt(wpList.getCompound(i)));

            ListTag contactsList = tag.getList("Contacts", Tag.TAG_STRING);
            for (int i = 0; i < contactsList.size(); i++) acc.contacts.add(contactsList.getString(i));

            ListTag inboxList = tag.getList("Inbox", Tag.TAG_COMPOUND);
            for (int i = 0; i < inboxList.size(); i++) acc.inbox.add(ChatMessage.fromNbt(inboxList.getCompound(i)));

            ListTag bioList = tag.getList("BioScan", Tag.TAG_STRING);
            for (int i = 0; i < bioList.size(); i++) acc.bioScanMobs.add(bioList.getString(i));

            CompoundTag calTag = tag.getCompound("Calendar");
            for (String k : calTag.getAllKeys()) {
                try {
                    acc.calendarNotes.put(Long.parseLong(k), calTag.getString(k));
                } catch (NumberFormatException ignored) {}
            }

            CompoundTag scoreTag = tag.getCompound("Scores");
            for (String k : scoreTag.getAllKeys()) acc.arcadeHighScores.put(k, scoreTag.getInt(k));

            ListTag ordersList = tag.getList("Orders", Tag.TAG_COMPOUND);
            for (int i = 0; i < ordersList.size(); i++) acc.orderHistory.add(OrderRecord.fromNbt(ordersList.getCompound(i)));

            ListTag wishList = tag.getList("Wishlist", Tag.TAG_STRING);
            for (int i = 0; i < wishList.size(); i++) acc.wishlist.add(wishList.getString(i));

            return acc;
        }
    }
}
