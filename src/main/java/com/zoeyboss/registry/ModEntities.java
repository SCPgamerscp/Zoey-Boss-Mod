package com.zoeyboss.registry;

import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.BloodNeedleEntity;
import com.zoeyboss.entity.CrimsonStitchZoneEntity;
import com.zoeyboss.entity.CrimsonThreadEntity;
import com.zoeyboss.entity.RequiemMeteorEntity;
import com.zoeyboss.entity.SoulPillarEntity;
import com.zoeyboss.entity.SoulWispProjectileEntity;
import com.zoeyboss.entity.StainedShardProjectileEntity;
import com.zoeyboss.entity.StoneCoffinEntity;
import com.zoeyboss.entity.ZoeyAfterimageEntity;
import com.zoeyboss.entity.ZoeyEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ZoeyBossMod.MOD_ID);

    public static final RegistryObject<EntityType<ZoeyEntity>> ZOEY = ENTITY_TYPES.register(
            "zoey_undead_princess",
            () -> EntityType.Builder.of(ZoeyEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 2.0F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("zoey_undead_princess"));

    public static final RegistryObject<EntityType<SoulWispProjectileEntity>> SOUL_WISP = ENTITY_TYPES.register(
            "soul_wisp_projectile",
            () -> EntityType.Builder.<SoulWispProjectileEntity>of(SoulWispProjectileEntity::new, MobCategory.MISC)
                    .sized(0.45F, 0.45F)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("soul_wisp_projectile"));

    public static final RegistryObject<EntityType<StainedShardProjectileEntity>> STAINED_SHARD = ENTITY_TYPES.register(
            "stained_shard_projectile",
            () -> EntityType.Builder.<StainedShardProjectileEntity>of(StainedShardProjectileEntity::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("stained_shard_projectile"));

    public static final RegistryObject<EntityType<StoneCoffinEntity>> STONE_COFFIN = ENTITY_TYPES.register(
            "stone_coffin",
            () -> EntityType.Builder.<StoneCoffinEntity>of(StoneCoffinEntity::new, MobCategory.MISC)
                    .sized(1.6F, 2.3F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("stone_coffin"));

    public static final RegistryObject<EntityType<CrimsonStitchZoneEntity>> CRIMSON_STITCH_ZONE = ENTITY_TYPES.register(
            "crimson_stitch_zone",
            () -> EntityType.Builder.<CrimsonStitchZoneEntity>of(CrimsonStitchZoneEntity::new, MobCategory.MISC)
                    .sized(3.6F, 0.3F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build("crimson_stitch_zone"));

    public static final RegistryObject<EntityType<RequiemMeteorEntity>> REQUIEM_METEOR = ENTITY_TYPES.register(
            "requiem_meteor",
            () -> EntityType.Builder.<RequiemMeteorEntity>of(RequiemMeteorEntity::new, MobCategory.MISC)
                    .sized(0.75F, 0.75F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("requiem_meteor"));

    public static final RegistryObject<EntityType<BloodNeedleEntity>> BLOOD_NEEDLE = ENTITY_TYPES.register(
            "blood_needle",
            () -> EntityType.Builder.<BloodNeedleEntity>of(BloodNeedleEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("blood_needle"));

    public static final RegistryObject<EntityType<CrimsonThreadEntity>> CRIMSON_THREAD = ENTITY_TYPES.register(
            "crimson_thread",
            () -> EntityType.Builder.<CrimsonThreadEntity>of(CrimsonThreadEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build("crimson_thread"));

    public static final RegistryObject<EntityType<SoulPillarEntity>> SOUL_PILLAR = ENTITY_TYPES.register(
            "soul_pillar",
            () -> EntityType.Builder.<SoulPillarEntity>of(SoulPillarEntity::new, MobCategory.MISC)
                    .sized(3.6F, 0.5F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("soul_pillar"));

    public static final RegistryObject<EntityType<ZoeyAfterimageEntity>> ZOEY_AFTERIMAGE = ENTITY_TYPES.register(
            "zoey_afterimage",
            () -> EntityType.Builder.<ZoeyAfterimageEntity>of(ZoeyAfterimageEntity::new, MobCategory.MISC)
                    .sized(0.75F, 2.0F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("zoey_afterimage"));

    private ModEntities() {}
}
