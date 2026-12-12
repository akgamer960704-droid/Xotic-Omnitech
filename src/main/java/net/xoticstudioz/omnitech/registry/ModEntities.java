package net.xoticstudioz.omnitech.registry;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.entity.XoticDroneEntity;
import net.xoticstudioz.omnitech.entity.XoticDronePackageEntity;
import net.xoticstudioz.omnitech.entity.XoticHelicopterCageEntity;
import net.xoticstudioz.omnitech.entity.XoticHelicopterContainerEntity;
import net.xoticstudioz.omnitech.entity.XoticHelicopterEntity;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, XoticOmnitechMod.MOD_ID);

    public static final RegistryObject<EntityType<XoticDroneEntity>> XOTIC_DRONE =
            ENTITIES.register("xotic_drone",
                    () -> EntityType.Builder.<XoticDroneEntity>of(XoticDroneEntity::new, MobCategory.MISC)
                            .sized(1.8F, 0.9F)
                            .clientTrackingRange(24)
                            .updateInterval(2)
                            .fireImmune()
                            .build("xotic_drone"));

    public static final RegistryObject<EntityType<XoticDronePackageEntity>> XOTIC_DRONE_PACKAGE =
            ENTITIES.register("xotic_drone_package",
                    () -> EntityType.Builder.<XoticDronePackageEntity>of(XoticDronePackageEntity::new, MobCategory.MISC)
                            .sized(0.75F, 0.55F)
                            .clientTrackingRange(12)
                            .updateInterval(4)
                            .fireImmune()
                            .build("xotic_drone_package"));

    public static final RegistryObject<EntityType<XoticHelicopterEntity>> XOTIC_HELICOPTER =
            ENTITIES.register("xotic_helicopter",
                    () -> EntityType.Builder.<XoticHelicopterEntity>of(XoticHelicopterEntity::new, MobCategory.MISC)
                            .sized(4.5F, 2.5F)
                            .clientTrackingRange(32)
                            .updateInterval(2)
                            .fireImmune()
                            .build("xotic_helicopter"));

    public static final RegistryObject<EntityType<XoticHelicopterContainerEntity>> XOTIC_HELICOPTER_CONTAINER =
            ENTITIES.register("xotic_helicopter_container",
                    () -> EntityType.Builder.<XoticHelicopterContainerEntity>of(XoticHelicopterContainerEntity::new, MobCategory.MISC)
                            .sized(2.2F, 1.8F)
                            .clientTrackingRange(20)
                            .updateInterval(4)
                            .fireImmune()
                            .build("xotic_helicopter_container"));

    public static final RegistryObject<EntityType<XoticHelicopterCageEntity>> XOTIC_HELICOPTER_CAGE_LARGE =
            ENTITIES.register("xotic_helicopter_cage_large",
                    () -> EntityType.Builder.<XoticHelicopterCageEntity>of(XoticHelicopterCageEntity::new, MobCategory.MISC)
                            .sized(2.6F, 2.4F)
                            .clientTrackingRange(20)
                            .updateInterval(4)
                            .fireImmune()
                            .build("xotic_helicopter_cage_large"));
}
