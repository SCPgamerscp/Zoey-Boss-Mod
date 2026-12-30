package com.zoeyboss.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 『葬送の刻印』:
 * 『葬る者の加護』状態の攻撃が命中した敵へ1分間付与される強力なデバフ。
 * - HP回復量（自然回復・ポーション・再生・ボスの直接回復含む）を95%阻害（ZoeyModEventsで適用）
 * - 防御力(ARMOR)と防具強度(ARMOR_TOUGHNESS)を100%減少（MULTIPLY_TOTAL -1.0）
 */
public class BurialMarkEffect extends MobEffect {
    private static final String ARMOR_SHRED_UUID     = "c7a81e24-9530-4f42-b1a9-5c6230d42001";
    private static final String TOUGHNESS_SHRED_UUID = "c7a81e24-9530-4f42-b1a9-5c6230d42002";

    public BurialMarkEffect() {
        super(MobEffectCategory.HARMFUL, 0x5C0E28);
        this.addAttributeModifier(
                Attributes.ARMOR,
                ARMOR_SHRED_UUID,
                -1.0D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(
                Attributes.ARMOR_TOUGHNESS,
                TOUGHNESS_SHRED_UUID,
                -1.0D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
}
