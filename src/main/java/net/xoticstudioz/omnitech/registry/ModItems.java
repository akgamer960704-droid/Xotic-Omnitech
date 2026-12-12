package net.xoticstudioz.omnitech.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.item.MobDnaBottleItem;
import net.xoticstudioz.omnitech.item.XoticAtmCardItem;
import net.xoticstudioz.omnitech.item.XoticRemoteItem;
import net.xoticstudioz.omnitech.item.XoticSmartphoneItem;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, XoticOmnitechMod.MOD_ID);

    public static final RegistryObject<Item> XOTIC_COMPUTER = ITEMS.register("xotic_computer",
            () -> new BlockItem(ModBlocks.XOTIC_COMPUTER.get(), new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> XOTIC_ATM = ITEMS.register("xotic_atm",
            () -> new BlockItem(ModBlocks.XOTIC_ATM.get(), new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> XOTIC_SERVER_CONTAINER_SHOP = ITEMS.register("xotic_server_container_shop",
            () -> new BlockItem(ModBlocks.XOTIC_SERVER_CONTAINER_SHOP.get(),
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> XOTIC_ATM_CARD = ITEMS.register("xotic_atm_card",
            () -> new XoticAtmCardItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> XOTIC_SMARTPHONE = ITEMS.register("xotic_smartphone",
            () -> new XoticSmartphoneItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    public static final RegistryObject<Item> XOTIC_REMOTE = ITEMS.register("xotic_remote",
            () -> new XoticRemoteItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> DNA_BOTTLE = ITEMS.register("dna_bottle",
            () -> new MobDnaBottleItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
}
