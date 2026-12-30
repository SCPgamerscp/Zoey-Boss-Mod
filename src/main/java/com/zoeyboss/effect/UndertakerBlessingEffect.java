package com.zoeyboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 『葬る者の加護』:
 * - あらゆる被ダメージ（魔法・防御貫通・魂の腐蝕・奈落・/kill含む）を95%軽減（ZoeyModEventsで適用）
 * - ノックバック完全耐性（属性+1.0＋LivingKnockBackEvent＆強制ノックバック無効化）
 * - すべての攻撃力（近接・弓・魔法・MOD武器含む）を3倍化（ZoeyModEventsで適用）
 * - 攻撃命中時、対象に1分間の『葬送の刻印（再生阻害95%＋防御力100%減少）』を付与
 */
public class UndertakerBlessingEffect extends MobEffect {
    private static final String KB_RES_UUID = "9b2a47c1-63f4-4c68-9e12-8471f23c1001";

    public UndertakerBlessingEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x2B193D);
        this.addAttributeModifier(
                Attributes.KNOCKBACK_RESISTANCE,
                KB_RES_UUID,
                1.0D,
                AttributeModifier.Operation.ADDITION);
    }
}
