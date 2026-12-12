package net.xoticstudioz.omnitech.registry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudioz.omnitech.XoticOmnitechMod;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, XoticOmnitechMod.MOD_ID);

    public static final RegistryObject<SoundEvent> COMPUTER_POWER_ON = register("computer_power_on");
    public static final RegistryObject<SoundEvent> COMPUTER_POWER_OFF = register("computer_power_off");
    public static final RegistryObject<SoundEvent> ATM_BEEP = register("atm_beep");
    public static final RegistryObject<SoundEvent> DRONE_HUM = register("drone_hum");
    public static final RegistryObject<SoundEvent> HELICOPTER_ROTOR = register("helicopter_rotor");
    public static final RegistryObject<SoundEvent> PACKAGE_UNLOCK = register("package_unlock");
    public static final RegistryObject<SoundEvent> PHONE_RING = register("phone_ring");
    public static final RegistryObject<SoundEvent> CAMERA_SHUTTER = register("camera_shutter");
    public static final RegistryObject<SoundEvent> DNA_EXTRACT = register("dna_extract");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(XoticOmnitechMod.MOD_ID, name)));
    }
}
