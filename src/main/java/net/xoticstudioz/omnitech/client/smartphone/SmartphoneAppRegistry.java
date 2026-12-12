package net.xoticstudioz.omnitech.client.smartphone;

import net.minecraft.resources.ResourceLocation;
import net.xoticstudioz.omnitech.XoticOmnitechMod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Canonical registry of all 28 Xotic Smartphone Apps for Beta v0.1:
 * - 5 Core Home Dock Apps (Camera, GPS, Settings [Center], XHub, XoticBay)
 * - 6 Prebuilt Utilities (Gallery, Calculator, Clock, Calendar, Notepad, Guidebook)
 * - 5 Added Inbuilt Apps (Contacts, Weather & Radar, BioScan, Torch Pro, XGuard)
 * - 12 XHub Downloadable Apps (XoticBank, XChat, Nexus Connect Mobile, XTrade, Mob Dex,
 *   Bounty Tracker, XMusic, Craft Companion, XPlay, XoticVault, CCTV Viewer, BuildCalc)
 */
public final class SmartphoneAppRegistry {
    public enum Tier { DOCK, PREBUILT, INBUILT, XHUB }

    public record AppInfo(String id, String name, String shortLabel, Tier tier,
                          String category, String description, int accentColor, ResourceLocation icon) {}

    private static final Map<String, AppInfo> APPS = new LinkedHashMap<>();

    static {
        // 5 Core Home Dock Apps (exact bottom dock order with Settings in center)
        reg("camera", "Camera", "Cam", Tier.DOCK, "Core", "Full-screen 3D spyglass viewfinder: Photo, Video, Panorama & Selfie Fun Mode.", 0xFF38D9F5);
        reg("gps", "GPS", "GPS", Tier.DOCK, "Core", "Live coords, compass, Portal Calc, Waypoints, Last Death & 2D/3D terrain map.", 0xFF42E39B);
        reg("settings", "Settings", "Settings", Tier.DOCK, "Core", "Xotic Accounts, wallpaper/accent, battery health & Beta dev recharge.", 0xFF6BA6C4);
        reg("xhub", "XHub", "XHub", Tier.DOCK, "Core", "Official Xotic App Store to browse, install & manage 12 downloadable apps.", 0xFF56C2FF);
        reg("xoticbay", "XoticBay", "XoticBay", Tier.DOCK, "Core", "Amazon-style store for Xotic Omnitech & Server Market with Drone/Heli delivery.", 0xFFF5B841);

        // 6 Prebuilt Utilities
        reg("gallery", "Gallery", "Gallery", Tier.PREBUILT, "Utility", "View Camera photos, import local images/videos from disk & set wallpaper.", 0xFFFF8C69);
        reg("calculator", "Calculator", "Calc", Tier.PREBUILT, "Utility", "Arithmetic calculator with 64/16 Minecraft Stack Converter.", 0xFF5CE1E6);
        reg("clock", "Clock", "Clock", Tier.PREBUILT, "Utility", "World & local time, alarms, stopwatch and countdown timer.", 0xFF8AA8FF);
        reg("calendar", "Calendar", "Cal", Tier.PREBUILT, "Utility", "In-game days, weeks, moon phases, ATM Loan due dates & reminders.", 0xFFFF6B8B);
        reg("notepad", "Notepad", "Notes", Tier.PREBUILT, "Utility", "Account-synced notes with one-tap Insert Current Coords.", 0xFFF7D560);
        reg("guidebook", "Guidebook", "Guide", Tier.PREBUILT, "Utility", "Complete Beta v0.1 manual (Patchouli integration + built-in reader).", 0xFF64E8B6);

        // 5 Added Inbuilt Apps
        reg("contacts", "Contacts", "Contacts", Tier.INBUILT, "Social", "Save Xotic Account usernames with quick XChat shortcuts.", 0xFF6BCBFF);
        reg("weather_radar", "Weather & Radar", "Weather", Tier.INBUILT, "Tools", "Weather forecast, storm alerts, light level meter & Slime Chunk detector.", 0xFF4DB8FF);
        reg("bioscan", "BioScan", "BioScan", Tier.INBUILT, "Science", "Scan vanilla/modded creatures & inspect natural +1 XZ crop eligibility.", 0xFF3EF0A5);
        reg("torch_pro", "Torch Pro", "Torch", Tier.INBUILT, "Tools", "Control off-hand rear flashlight: Normal, Low-Power & SOS Strobe.", 0xFFFFE066);
        reg("xguard", "XGuard", "XGuard", Tier.INBUILT, "Security", "Find My Phone GPS tracker, loud ring alert & remote lock toggle.", 0xFFFF5964);

        // 12 XHub Downloadable Apps
        reg("xoticbank", "XoticBank", "Bank", Tier.XHUB, "Finance", "XZ Coin balance, transaction ledger, active loans & early repayment.", 0xFF36D9A0);
        reg("xchat", "XChat", "XChat", Tier.XHUB, "Social", "Cross-dimension account messaging with offline inbox & coord sharing.", 0xFF4CA8FF);
        reg("nexus_mobile", "Nexus Mobile", "Nexus", Tier.XHUB, "Tech", "Open up to 5 Computer-paired Nexus Connect block UIs on the go.", 0xFF56E4F8);
        reg("xtrade", "XTrade", "XTrade", Tier.XHUB, "Finance", "Player-to-player auction house separate from XoticBay.", 0xFFF2A93B);
        reg("mob_dex", "Mob Dex", "MobDex", Tier.XHUB, "Science", "Dynamic encyclopedia of all vanilla & modded entities in your modpack.", 0xFFA67CFF);
        reg("bounty_tracker", "Bounty Tracker", "Bounty", Tier.XHUB, "Combat", "Kill counts & lifetime XZ Coins earned per defeated mob type.", 0xFFFF6E54);
        reg("xmusic", "XMusic", "XMusic", Tier.XHUB, "Media", "Spotify-style player for up to 10 local .mp3 files (0 inbuilt tracks).", 0xFF1ED760);
        reg("craft_companion", "Craft Companion", "Craft", Tier.XHUB, "Tools", "Enchanting/Anvil XP math, Potion brewing trees & Redstone guide.", 0xFFC58AFF);
        reg("xplay", "XPlay", "XPlay", Tier.XHUB, "Games", "Built-in Snake, 2048 & Minesweeper with account high scores.", 0xFFFF5E9C);
        reg("xoticvault", "XoticVault", "Vault", Tier.XHUB, "Security", "PIN-protected privacy vault for secret base coords & private notes.", 0xFF4F89A8);
        reg("cctv_viewer", "CCTV Viewer", "CCTV", Tier.XHUB, "Security", "Mobile camera feed viewer (capped at 5 Computer-paired cameras).", 0xFF77C9D4);
        reg("buildcalc", "BuildCalc", "Build", Tier.XHUB, "Tools", "Layer blueprints & block counts for circles, spheres, domes & arches.", 0xFFFFB347);
    }

    private static void reg(String id, String name, String shortLabel, Tier tier,
                            String category, String description, int accentColor) {
        ResourceLocation icon = new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/gui/app_icons/" + id + ".png");
        APPS.put(id, new AppInfo(id, name, shortLabel, tier, category, description, accentColor, icon));
    }

    private SmartphoneAppRegistry() {}

    public static AppInfo get(String id) {
        return APPS.get(id);
    }

    public static List<AppInfo> getAll() {
        return new ArrayList<>(APPS.values());
    }

    public static List<AppInfo> getDockApps() {
        return APPS.values().stream().filter(a -> a.tier == Tier.DOCK).toList();
    }

    public static List<AppInfo> getXHubApps() {
        return APPS.values().stream().filter(a -> a.tier == Tier.XHUB).toList();
    }

    public static List<AppInfo> getInstalledApps(List<String> installedXHubIds) {
        List<AppInfo> out = new ArrayList<>();
        for (AppInfo info : APPS.values()) {
            if (info.tier != Tier.XHUB || (installedXHubIds != null && installedXHubIds.contains(info.id))) {
                out.add(info);
            }
        }
        return out;
    }
}
