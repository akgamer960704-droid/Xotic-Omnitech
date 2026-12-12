package net.xoticstudioz.omnitech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.client.camera.SmartphoneCameraController;
import net.xoticstudioz.omnitech.client.camera.SmartphoneCameraOverlay;
import net.xoticstudioz.omnitech.client.gui.AtmCardPlayerMenuScreen;
import net.xoticstudioz.omnitech.client.gui.PasscodeKeypadScreen;
import net.xoticstudioz.omnitech.client.gui.SmartphoneLockHudOverlay;
import net.xoticstudioz.omnitech.client.gui.XoticAtmScreen;
import net.xoticstudioz.omnitech.client.gui.XoticComputerScreen;
import net.xoticstudioz.omnitech.client.gui.XoticNexusSlotScreen;
import net.xoticstudioz.omnitech.client.gui.XoticServerShopScreen;
import net.xoticstudioz.omnitech.client.gui.XoticSmartphoneScreen;
import net.xoticstudioz.omnitech.client.gui.XzCoinsHudOverlay;
import net.xoticstudioz.omnitech.client.render.ApexStarHaloRenderer;
import net.xoticstudioz.omnitech.client.render.XoticComputerRenderer;
import net.xoticstudioz.omnitech.client.render.XoticDronePackageRenderer;
import net.xoticstudioz.omnitech.client.render.XoticDroneRenderer;
import net.xoticstudioz.omnitech.client.render.XoticHelicopterCageRenderer;
import net.xoticstudioz.omnitech.client.render.XoticHelicopterContainerRenderer;
import net.xoticstudioz.omnitech.client.render.XoticHelicopterRenderer;
import net.xoticstudioz.omnitech.item.MobDnaBottleItem;
import net.xoticstudioz.omnitech.registry.ModBlockEntities;
import net.xoticstudioz.omnitech.registry.ModEntities;
import net.xoticstudioz.omnitech.registry.ModItems;
import net.xoticstudioz.omnitech.registry.ModMenus;

@Mod.EventBusSubscriber(modid = XoticOmnitechMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class XoticClientSetup {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenus.ATM_MENU.get(), XoticAtmScreen::new);
            MenuScreens.register(ModMenus.SERVER_SHOP_MENU.get(), XoticServerShopScreen::new);
            MenuScreens.register(ModMenus.NEXUS_SLOT_MENU.get(), XoticNexusSlotScreen::new);

            ClientScreenHooks.openAtmCardPlayerMenu = (targetUuid, targetName) ->
                    Minecraft.getInstance().setScreen(new AtmCardPlayerMenuScreen(targetUuid, targetName));
            ClientScreenHooks.openPasscodeScreen = (entityId, label) ->
                    Minecraft.getInstance().setScreen(new PasscodeKeypadScreen(entityId, label));
            ClientScreenHooks.openComputerScreen = pos ->
                    Minecraft.getInstance().setScreen(new XoticComputerScreen(pos));
            ClientScreenHooks.openSmartphoneScreen = hand ->
                    Minecraft.getInstance().setScreen(new XoticSmartphoneScreen(hand));

            MinecraftForge.EVENT_BUS.register(new ApexStarHaloRenderer());
            MinecraftForge.EVENT_BUS.register(new SmartphoneCameraController());
        });
    }

    @SubscribeEvent
    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.XOTIC_DRONE.get(), XoticDroneRenderer::new);
        event.registerEntityRenderer(ModEntities.XOTIC_DRONE_PACKAGE.get(), XoticDronePackageRenderer::new);
        event.registerEntityRenderer(ModEntities.XOTIC_HELICOPTER.get(), XoticHelicopterRenderer::new);
        event.registerEntityRenderer(ModEntities.XOTIC_HELICOPTER_CONTAINER.get(), XoticHelicopterContainerRenderer::new);
        event.registerEntityRenderer(ModEntities.XOTIC_HELICOPTER_CAGE_LARGE.get(), XoticHelicopterCageRenderer::new);

        event.registerBlockEntityRenderer(ModBlockEntities.XOTIC_COMPUTER.get(), XoticComputerRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "xz_coins_hud", new XzCoinsHudOverlay());
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "smartphone_lock_hud", new SmartphoneLockHudOverlay());
        event.registerAboveAll("smartphone_camera_overlay", new SmartphoneCameraOverlay());
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> tintIndex == 1 ? MobDnaBottleItem.getTintColor(stack) : 0xFFFFFF,
                ModItems.DNA_BOTTLE.get());
    }
}
