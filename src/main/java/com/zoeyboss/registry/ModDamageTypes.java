package com.zoeyboss.registry;

import com.zoeyboss.ZoeyBossMod;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Zoey Boss Mod v2.0.1 専用ダメージタイプ＆専用死亡メッセージヘルパー（全8系統）。
 * - soul_corrosion : 魂の腐蝕（防御・盾・無敵時間を貫通、防護エンチャントは有効）
 * - zoey_danmaku   : 蒼炎の鬼火・包帯鞭・火柱・ラメント等の弾幕全般
 * - stained_shard  : 彩硝子弾（盾ガード可・飛び道具耐性有効・無敵時間貫通）
 * - crimson_stitch : 赤い糸レーザー・深紅の巨大針・クリムゾンステッチ魔法陣
 * - stone_coffin   : 墜ちる石棺（着弾圧殺・崩壊爆発）
 * - requiem        : レクイエム・チャペル（流星群・蒼炎爆轟）
 * - death_bell     : デス・ベル（終焉の鐘・衝撃波リング）
 * - soul_siphon    : ソウル・サイフォン（赤い糸による生命吸収）
 */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> SOUL_CORROSION = key("soul_corrosion");
    public static final ResourceKey<DamageType> ZOEY_DANMAKU   = key("zoey_danmaku");
    public static final ResourceKey<DamageType> STAINED_SHARD  = key("stained_shard");
    public static final ResourceKey<DamageType> CRIMSON_STITCH = key("crimson_stitch");
    public static final ResourceKey<DamageType> STONE_COFFIN   = key("stone_coffin");
    public static final ResourceKey<DamageType> REQUIEM        = key("requiem");
    public static final ResourceKey<DamageType> DEATH_BELL     = key("death_bell");
    public static final ResourceKey<DamageType> SOUL_SIPHON    = key("soul_siphon");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(ZoeyBossMod.MOD_ID, name));
    }

    private static Holder<DamageType> holder(Level level, ResourceKey<DamageType> key) {
        return level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key);
    }

    public static DamageSource soulCorrosion(Level level) {
        return new DamageSource(holder(level, SOUL_CORROSION));
    }

    public static DamageSource danmaku(Level level, @Nullable Entity direct, @Nullable Entity attacker) {
        return new DamageSource(holder(level, ZOEY_DANMAKU), direct, attacker);
    }

    public static DamageSource stainedShard(Level level, @Nullable Entity direct, @Nullable Entity attacker) {
        return new DamageSource(holder(level, STAINED_SHARD), direct, attacker);
    }

    public static DamageSource crimsonStitch(Level level, @Nullable Entity direct, @Nullable Entity attacker) {
        return new DamageSource(holder(level, CRIMSON_STITCH), direct, attacker);
    }

    public static DamageSource stoneCoffin(Level level, @Nullable Entity direct, @Nullable Entity attacker) {
        return new DamageSource(holder(level, STONE_COFFIN), direct, attacker);
    }

    public static DamageSource requiem(Level level, @Nullable Entity direct, @Nullable Entity attacker) {
        return new DamageSource(holder(level, REQUIEM), direct, attacker);
    }

    public static DamageSource deathBell(Level level, @Nullable Entity direct, @Nullable Entity attacker) {
        return new DamageSource(holder(level, DEATH_BELL), direct, attacker);
    }

    public static DamageSource soulSiphon(Level level, @Nullable Entity direct, @Nullable Entity attacker) {
        return new DamageSource(holder(level, SOUL_SIPHON), direct, attacker);
    }

    /**
     * 無敵フレーム(invulnerableTime)をリセットしてからダメージを適用する。
     */
    public static boolean hurtBypassIFrames(LivingEntity target, DamageSource source, float amount) {
        target.invulnerableTime = 0;
        return target.hurt(source, amount);
    }

    private ModDamageTypes() {}
}
