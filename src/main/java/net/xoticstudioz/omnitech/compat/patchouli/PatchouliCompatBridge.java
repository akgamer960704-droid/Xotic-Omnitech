package net.xoticstudioz.omnitech.compat.patchouli;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.xoticstudioz.omnitech.XoticOmnitechMod;

import java.lang.reflect.Method;

/**
 * Optional soft-compat Patchouli bridge.
 * If Patchouli is installed, tapping the Smartphone Guidebook app opens
 * PatchouliAPI.get().openBookGUI(xotic_omnitech:xotic_guidebook) directly.
 * If Patchouli is absent, returns false so the built-in 6-chapter Guidebook reader opens cleanly.
 */
public final class PatchouliCompatBridge {
    public static final ResourceLocation GUIDEBOOK_ID =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "xotic_guidebook");

    private PatchouliCompatBridge() {}

    public static boolean isPatchouliLoaded() {
        return ModList.get().isLoaded("patchouli");
    }

    public static boolean tryOpenPatchouliBook() {
        if (!isPatchouliLoaded()) return false;
        try {
            Class<?> apiClass = Class.forName("vazkii.patchouli.api.PatchouliAPI");
            Method getMethod = apiClass.getMethod("get");
            Object apiInstance = getMethod.invoke(null);
            Method openMethod = apiInstance.getClass().getMethod("openBookGUI", ResourceLocation.class);
            openMethod.invoke(apiInstance, GUIDEBOOK_ID);
            return true;
        } catch (Throwable t) {
            XoticOmnitechMod.LOGGER.warn("Patchouli detected but openBookGUI fallback triggered: {}", t.getMessage());
            return false;
        }
    }
}
