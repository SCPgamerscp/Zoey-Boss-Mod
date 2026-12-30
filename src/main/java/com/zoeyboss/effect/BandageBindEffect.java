package com.zoeyboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 『包帯の呪縛』: 移動速度大幅低下(-85%) ＋ ジャンプ不可（ZoeyModEvents 側でジャンプ抑止）。
 */
public class BandageBindEffect extends MobEffect {
    public BandageBindEffect() {
        super(MobEffectCategory.HARMFUL, 0xD8C79E);
        this.addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                "8a5d0c41-91f2-4a2b-b8a7-1d7f5f72e101",
                -0.85D,
                AttributeModifier.Operation.MULTIPLY_TOTAL
        );
    }
}
