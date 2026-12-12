package net.xoticstudioz.omnitech.registry;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.block.XoticAtmBlock;
import net.xoticstudioz.omnitech.block.XoticComputerBlock;
import net.xoticstudioz.omnitech.block.XoticServerShopBlock;
import net.xoticstudioz.omnitech.block.XoticTorchLightBlock;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, XoticOmnitechMod.MOD_ID);

    public static final RegistryObject<Block> XOTIC_COMPUTER = BLOCKS.register("xotic_computer",
            () -> new XoticComputerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(XoticComputerBlock.POWERED) ? 7 : 0)));

    public static final RegistryObject<Block> XOTIC_ATM = BLOCKS.register("xotic_atm",
            () -> new XoticAtmBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(25.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
                    .lightLevel(state -> 6)));

    public static final RegistryObject<Block> XOTIC_SERVER_CONTAINER_SHOP = BLOCKS.register("xotic_server_container_shop",
            () -> new XoticServerShopBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 8)));

    public static final RegistryObject<Block> XOTIC_TORCH_LIGHT = BLOCKS.register("xotic_torch_light",
            () -> new XoticTorchLightBlock(BlockBehaviour.Properties.of()
                    .replaceable()
                    .noCollission()
                    .noLootTable()
                    .air()
                    .lightLevel(state -> state.getValue(XoticTorchLightBlock.LEVEL))));
}
