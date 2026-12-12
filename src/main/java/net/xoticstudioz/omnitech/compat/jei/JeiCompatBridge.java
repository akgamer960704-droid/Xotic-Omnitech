package net.xoticstudioz.omnitech.compat.jei;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Safe soft-dependency bridge for optional JEI integration.
 * Never imports mezz.jei.* so Xotic Omnitech runs with zero errors when JEI is absent.
 * If JEI is not installed, isJeiLoaded() returns false and the Computer JEI app is completely hidden.
 */
public final class JeiCompatBridge {
    private static BiFunction<String, Integer, List<ItemStack>> ingredientSearcher = null;
    private static Consumer<ItemStack> recipeOpener = null;
    private static Consumer<ItemStack> usesOpener = null;

    private JeiCompatBridge() {}

    public static boolean isJeiLoaded() {
        return ModList.get().isLoaded("jei");
    }

    public static boolean isRuntimeReady() {
        return isJeiLoaded() && ingredientSearcher != null;
    }

    public static void bindRuntime(BiFunction<String, Integer, List<ItemStack>> searcher,
                                   Consumer<ItemStack> showRecipes,
                                   Consumer<ItemStack> showUses) {
        ingredientSearcher = searcher;
        recipeOpener = showRecipes;
        usesOpener = showUses;
    }

    public static List<ItemStack> searchItems(String query, int limit) {
        if (ingredientSearcher == null) return Collections.emptyList();
        return ingredientSearcher.apply(query == null ? "" : query, limit);
    }

    public static void openRecipes(ItemStack stack) {
        if (recipeOpener != null && stack != null && !stack.isEmpty()) {
            recipeOpener.accept(stack);
        }
    }

    public static void openUses(ItemStack stack) {
        if (usesOpener != null && stack != null && !stack.isEmpty()) {
            usesOpener.accept(stack);
        }
    }
}
