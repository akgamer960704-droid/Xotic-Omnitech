package net.xoticstudioz.omnitech.registry;

import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.menu.XoticAtmMenu;
import net.xoticstudioz.omnitech.menu.XoticNexusSlotMenu;
import net.xoticstudioz.omnitech.menu.XoticServerShopMenu;

public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, XoticOmnitechMod.MOD_ID);

    public static final RegistryObject<MenuType<XoticNexusSlotMenu>> NEXUS_SLOT_MENU =
            MENUS.register("nexus_slot_menu", () -> IForgeMenuType.create(XoticNexusSlotMenu::new));

    public static final RegistryObject<MenuType<XoticServerShopMenu>> SERVER_SHOP_MENU =
            MENUS.register("server_shop_menu", () -> IForgeMenuType.create(XoticServerShopMenu::new));

    public static final RegistryObject<MenuType<XoticAtmMenu>> ATM_MENU =
            MENUS.register("atm_menu", () -> IForgeMenuType.create(XoticAtmMenu::new));
}
