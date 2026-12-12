package net.xoticstudioz.omnitech.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudioz.omnitech.XoticOmnitechMod;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, XoticOmnitechMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> XOTIC_OMNITECH_TAB = CREATIVE_TABS.register("xotic_omnitech_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.xotic_omnitech"))
                    .icon(() -> new ItemStack(ModItems.XOTIC_COMPUTER.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.XOTIC_COMPUTER.get());
                        output.accept(ModItems.XOTIC_SMARTPHONE.get());
                        output.accept(ModItems.XOTIC_REMOTE.get());
                        output.accept(ModItems.XOTIC_ATM.get());
                        output.accept(ModItems.XOTIC_ATM_CARD.get());
                        output.accept(ModItems.XOTIC_SERVER_CONTAINER_SHOP.get());
                        output.accept(ModItems.DNA_BOTTLE.get());
                    })
                    .build());
}
