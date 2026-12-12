package net.xoticstudioz.omnitech.registry;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.blockentity.XoticAtmBlockEntity;
import net.xoticstudioz.omnitech.blockentity.XoticComputerBlockEntity;
import net.xoticstudioz.omnitech.blockentity.XoticServerShopBlockEntity;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, XoticOmnitechMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<XoticComputerBlockEntity>> XOTIC_COMPUTER =
            BLOCK_ENTITIES.register("xotic_computer",
                    () -> BlockEntityType.Builder.of(XoticComputerBlockEntity::new, ModBlocks.XOTIC_COMPUTER.get()).build(null));

    public static final RegistryObject<BlockEntityType<XoticAtmBlockEntity>> XOTIC_ATM =
            BLOCK_ENTITIES.register("xotic_atm",
                    () -> BlockEntityType.Builder.of(XoticAtmBlockEntity::new, ModBlocks.XOTIC_ATM.get()).build(null));

    public static final RegistryObject<BlockEntityType<XoticServerShopBlockEntity>> XOTIC_SERVER_CONTAINER_SHOP =
            BLOCK_ENTITIES.register("xotic_server_container_shop",
                    () -> BlockEntityType.Builder.of(XoticServerShopBlockEntity::new, ModBlocks.XOTIC_SERVER_CONTAINER_SHOP.get()).build(null));
}
