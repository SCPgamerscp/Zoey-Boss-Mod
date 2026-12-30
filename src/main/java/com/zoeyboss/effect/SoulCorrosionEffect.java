package com.zoeyboss.effect;

import com.zoeyboss.registry.ModDamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 『魂の腐蝕』v2.1.3:
 * 防御力・盾・無敵フレームを貫通（防護エンチャントによる軽減は有効）し、
 * 20秒間(400 tick)で毎秒15ダメージ × 20回 ＝ 計300ダメージを与える継続ダメージ。
 */
public class SoulCorrosionEffect extends MobEffect {
    public SoulCorrosionEffect() {
        super(MobEffectCategory.HARMFUL, 0x3AAEE0);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) return;
        float dmg = 15.0F + amplifier * 5.0F;
        ModDamageTypes.hurtBypassIFrames(entity, ModDamageTypes.soulCorrosion(entity.level()), dmg);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        // 400 ticks (20s) -> triggers at 381, 361, ..., 21, 1 = exactly 20 hits x 15 dmg = 300 total damage!
        return duration > 0 && duration % 20 == 1;
    }
}
