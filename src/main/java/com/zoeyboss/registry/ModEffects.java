package com.zoeyboss.registry;

import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.effect.BandageBindEffect;
import com.zoeyboss.effect.BurialMarkEffect;
import com.zoeyboss.effect.SoulCorrosionEffect;
import com.zoeyboss.effect.SutureCurseEffect;
import com.zoeyboss.effect.UndertakerBlessingEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ZoeyBossMod.MOD_ID);

    public static final RegistryObject<MobEffect> SOUL_CORROSION =
            MOB_EFFECTS.register("soul_corrosion", SoulCorrosionEffect::new);

    public static final RegistryObject<MobEffect> BANDAGE_BIND =
            MOB_EFFECTS.register("bandage_bind", BandageBindEffect::new);

    public static final RegistryObject<MobEffect> SUTURE_CURSE =
            MOB_EFFECTS.register("suture_curse", SutureCurseEffect::new);

    public static final RegistryObject<MobEffect> UNDERTAKER_BLESSING =
            MOB_EFFECTS.register("undertaker_blessing", UndertakerBlessingEffect::new);

    public static final RegistryObject<MobEffect> BURIAL_MARK =
            MOB_EFFECTS.register("burial_mark", BurialMarkEffect::new);

    private ModEffects() {}
}
