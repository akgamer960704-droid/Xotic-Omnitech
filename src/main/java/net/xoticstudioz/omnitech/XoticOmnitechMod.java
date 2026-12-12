package net.xoticstudioz.omnitech;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.xoticstudioz.omnitech.data.XoticWorldDataManager;
import net.xoticstudioz.omnitech.delivery.ApexCreatureManager;
import net.xoticstudioz.omnitech.delivery.DeliveryManager;
import net.xoticstudioz.omnitech.economy.EconomyEngine;
import net.xoticstudioz.omnitech.economy.XoticLoanCommand;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.nexus.NexusConnectManager;
import net.xoticstudioz.omnitech.nexus.NexusSessionTracker;
import net.xoticstudioz.omnitech.registry.ModBlockEntities;
import net.xoticstudioz.omnitech.registry.ModBlocks;
import net.xoticstudioz.omnitech.registry.ModCreativeTabs;
import net.xoticstudioz.omnitech.registry.ModEntities;
import net.xoticstudioz.omnitech.registry.ModItems;
import net.xoticstudioz.omnitech.registry.ModMenus;
import net.xoticstudioz.omnitech.registry.ModSounds;
import net.xoticstudioz.omnitech.smartphone.SmartphoneHardwareManager;
import net.xoticstudioz.omnitech.village.VillageAtmKioskGenerator;
import net.xoticstudioz.omnitech.village.VillageAtmSecurityManager;
import org.slf4j.Logger;

@Mod(XoticOmnitechMod.MOD_ID)
public class XoticOmnitechMod {
    public static final String MOD_ID = "xotic_omnitech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public XoticOmnitechMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModCreativeTabs.CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new NexusSessionTracker.ForgeEvents());
        MinecraftForge.EVENT_BUS.register(new EconomyEngine());
        MinecraftForge.EVENT_BUS.register(new XoticLoanCommand());
        MinecraftForge.EVENT_BUS.register(new VillageAtmSecurityManager());
        MinecraftForge.EVENT_BUS.register(new VillageAtmKioskGenerator());
        MinecraftForge.EVENT_BUS.register(new DeliveryManager());
        MinecraftForge.EVENT_BUS.register(new ApexCreatureManager());
        MinecraftForge.EVENT_BUS.register(new SmartphoneHardwareManager());
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            EconomyEngine.registerHandlers();
            VillageAtmSecurityManager.registerHooks();
            DeliveryManager.registerHandlers();
            NexusConnectManager.registerHandlers();
            LOGGER.info("Xotic Omnitech Beta v0.1 initialized (All systems active).");
        });
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        XoticWorldDataManager.ensureInitialized(event.getServer());
        LOGGER.info("Xotic Omnitech world SavedData initialized.");
    }
}
