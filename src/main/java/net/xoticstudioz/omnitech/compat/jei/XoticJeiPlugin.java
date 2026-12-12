package net.xoticstudioz.omnitech.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.client.gui.XoticServerShopScreen;
import net.xoticstudioz.omnitech.nexus.ClientNexusBridge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Optional JEI Plugin for Forge 1.20.1 (JEI 15.x):
 * 1. Exposes IJeiRuntime to JeiCompatBridge for the Computer's Desktop JEI side app.
 * 2. Enables JEI drag-and-drop into Creative Server Container Shop (IGhostIngredientHandler).
 * 3. Reports CRT monitor bezel exclusion areas (IGuiContainerHandler) when a Nexus block UI is open.
 */
@JeiPlugin
public class XoticJeiPlugin implements IModPlugin {
    private static final ResourceLocation PLUGIN_UID =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        JeiCompatBridge.bindRuntime(
                (query, limit) -> {
                    String q = query.trim().toLowerCase(Locale.ROOT);
                    Collection<ItemStack> all = runtime.getIngredientManager().getAllIngredients(VanillaTypes.ITEM_STACK);
                    List<ItemStack> results = new ArrayList<>();
                    for (ItemStack stack : all) {
                        if (stack.isEmpty()) continue;
                        if (q.isEmpty() || stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) {
                            results.add(stack);
                            if (results.size() >= limit) break;
                        }
                    }
                    return results;
                },
                stack -> runtime.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, stack)
                        .ifPresent(typed -> {
                            IFocus<ItemStack> focus = runtime.getJeiHelpers().getFocusFactory()
                                    .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, typed.getIngredient());
                            runtime.getRecipesGui().show(focus);
                        }),
                stack -> runtime.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, stack)
                        .ifPresent(typed -> {
                            IFocus<ItemStack> focus = runtime.getJeiHelpers().getFocusFactory()
                                    .createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, typed.getIngredient());
                            runtime.getRecipesGui().show(focus);
                        })
        );
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // 1. Direct JEI Ghost Drag-and-Drop onto Creative Server Container Shop item slot
        registration.addGhostIngredientHandler(XoticServerShopScreen.class, new IGhostIngredientHandler<>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(XoticServerShopScreen gui, ITypedIngredient<I> ingredient, boolean doStart) {
                if (ingredient.getIngredient() instanceof ItemStack) {
                    Rect2i area = gui.getJeiDropSlotRect();
                    return List.of(new Target<>() {
                        @Override
                        public Rect2i getArea() {
                            return area;
                        }

                        @Override
                        public void accept(I ing) {
                            if (ing instanceof ItemStack stack) {
                                gui.acceptJeiGhostStack(stack);
                            }
                        }
                    });
                }
                return Collections.emptyList();
            }

            @Override
            public void onComplete() {}
        });

        // 2. CRT bezel / chin exclusion zones while any vanilla or modded block GUI is wrapped by Nexus Connect
        Class<AbstractContainerScreen<?>> screenCls = (Class<AbstractContainerScreen<?>>) (Class<?>) AbstractContainerScreen.class;
        registration.addGenericGuiContainerHandler(screenCls, new IGuiContainerHandler<AbstractContainerScreen<?>>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(AbstractContainerScreen<?> screen) {
                if (!ClientNexusBridge.isActive()) {
                    return Collections.emptyList();
                }
                List<Rect2i> areas = new ArrayList<>();
                int padY = Math.max(6, (int) (screen.height * 0.03F));
                areas.add(new Rect2i(0, 0, screen.width, padY + 8));
                areas.add(new Rect2i(0, screen.height - padY - 20, screen.width, padY + 20));
                return areas;
            }
        });
    }
}
