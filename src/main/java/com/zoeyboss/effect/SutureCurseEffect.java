package com.zoeyboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 『縫合の呪い』: プレイヤーのHP回復効果（ポーション・再生・金リンゴ・自然回復等）を50%に半減（ZoeyModEvents で適用）。
 */
public class SutureCurseEffect extends MobEffect {
    public SutureCurseEffect() {
        super(MobEffectCategory.HARMFUL, 0xA61638);
    }
}
