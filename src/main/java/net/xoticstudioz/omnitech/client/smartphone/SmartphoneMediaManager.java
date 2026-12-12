package net.xoticstudioz.omnitech.client.smartphone;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import net.xoticstudioz.omnitech.XoticOmnitechMod;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Manages local disk media folders for Gallery (images & videos) and XMusic (max 10 .mp3 files):
 * - config/xotic_omnitech/gallery/<account>/
 * - config/xotic_omnitech/xmusic/
 */
public final class SmartphoneMediaManager {
    public static final int MAX_XMUSIC_TRACKS = 10;
    private static final Map<String, ResourceLocation> THUMB_CACHE = new HashMap<>();

    public record MediaItem(File file, String name, boolean isVideo, long sizeKb) {}

    private SmartphoneMediaManager() {}

    public static Path getGalleryDir(String accountName) {
        String safe = (accountName == null || accountName.isBlank()) ? "default"
                : accountName.replaceAll("[^a-zA-Z0-9_-]", "_");
        Path dir = FMLPaths.CONFIGDIR.get().resolve("xotic_omnitech").resolve("gallery").resolve(safe);
        try { Files.createDirectories(dir); } catch (Exception ignored) {}
        return dir;
    }

    public static Path getXMusicDir() {
        Path dir = FMLPaths.CONFIGDIR.get().resolve("xotic_omnitech").resolve("xmusic");
        try { Files.createDirectories(dir); } catch (Exception ignored) {}
        return dir;
    }

    public static List<MediaItem> listGalleryMedia(String accountName) {
        List<MediaItem> out = new ArrayList<>();
        File dir = getGalleryDir(accountName).toFile();
        File[] files = dir.listFiles();
        if (files == null) return out;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        for (File f : files) {
            if (!f.isFile()) continue;
            String low = f.getName().toLowerCase(Locale.ROOT);
            boolean isImg = low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg");
            boolean isVid = low.endsWith(".mp4") || low.endsWith(".webm") || low.endsWith(".gif");
            if (isImg || isVid) {
                out.add(new MediaItem(f, f.getName(), isVid, Math.max(1L, f.length() / 1024L)));
            }
        }
        return out;
    }

    /** Opens the account's local Gallery folder so players can drop or import PNG/JPG/MP4/WEBM/GIF files immediately. */
    public static void openGalleryImportFolder(String accountName) {
        Util.getPlatform().openFile(getGalleryDir(accountName).toFile());
    }

    public static boolean copyFileToGallery(String accountName, File source) {
        if (source == null || !source.isFile()) return false;
        try {
            Path dest = getGalleryDir(accountName).resolve(source.getName());
            Files.copy(source.toPath(), dest, StandardCopyOption.REPLACE_EXISTING);
            THUMB_CACHE.remove(dest.toAbsolutePath().toString());
            return true;
        } catch (Exception e) {
            XoticOmnitechMod.LOGGER.warn("Gallery import failed: {}", e.getMessage());
            return false;
        }
    }

    public static boolean deleteGalleryFile(File file) {
        if (file == null || !file.exists()) return false;
        THUMB_CACHE.remove(file.getAbsolutePath());
        return file.delete();
    }

    /** Loads a PNG file into a cached DynamicTexture for in-phone Gallery viewing. */
    public static ResourceLocation getOrLoadPngTexture(File pngFile) {
        if (pngFile == null || !pngFile.isFile()) return null;
        String key = pngFile.getAbsolutePath();
        if (THUMB_CACHE.containsKey(key)) return THUMB_CACHE.get(key);
        if (!pngFile.getName().toLowerCase(Locale.ROOT).endsWith(".png")) return null;

        try (InputStream is = new FileInputStream(pngFile)) {
            NativeImage img = NativeImage.read(is);
            DynamicTexture dyn = new DynamicTexture(img);
            ResourceLocation loc = Minecraft.getInstance().getTextureManager()
                    .register("xotic_gallery_" + Math.abs(key.hashCode()), dyn);
            THUMB_CACHE.put(key, loc);
            return loc;
        } catch (Exception e) {
            return null;
        }
    }

    /** Lists up to 10 local .mp3 files for XMusic (ships with zero inbuilt tracks). */
    public static List<File> listXMusicTracks() {
        List<File> out = new ArrayList<>();
        File dir = getXMusicDir().toFile();
        File[] files = dir.listFiles();
        if (files == null) return out;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".mp3")) {
                out.add(f);
                if (out.size() >= MAX_XMUSIC_TRACKS) break;
            }
        }
        return out;
    }

    public static void openXMusicFolder() {
        Util.getPlatform().openFile(getXMusicDir().toFile());
    }
}
