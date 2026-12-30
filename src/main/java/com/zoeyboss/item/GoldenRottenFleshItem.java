package com.zoeyboss.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 『金の腐った肉』: 満腹時でも食べられるボス戦向け超強化食料（デメリットなし・通常速度1.6秒・肉属性）。
 * - 9種のバニラバフ（再生/衝撃吸収/耐性/火炎耐性/攻撃力上昇/移動速度上昇/採掘速度上昇/体力増強/満腹度回復）をすべて Lv.4・1分30秒(1800t)付与
 * - 体力増強IV適用後、最大HPの50%を通常heal()経由で即時回復
 * - 手懐けたオオカミへ与えた際も同一バフ＋最大HP50%回復を適用
 */
public class GoldenRottenFleshItem extends Item {
    public static final int BUFF_DURATION_TICKS = 1800; // 1 min 30 sec
    public static final int BUFF_AMPLIFIER = 3;         // Level IV

    public static final FoodProperties FOOD = new FoodProperties.Builder()
            .nutrition(8)
            .saturationMod(1.2F)
            .alwaysEat()
            .meat()
            .build();

    public GoldenRottenFleshItem(Properties properties) {
        super(properties.food(FOOD));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide) {
            applyEffectsAndHeal(entity);
        }
        return result;
    }

    /**
     * 9種バフ(Lv.4・1分30秒)＋最大HP50%即時回復＋金色パーティクル＆神聖SEを適用する。
     * プレイヤー喫食時および手懐けたオオカミへの餌やり時の双方で共通利用する。
     */
    public static void applyEffectsAndHeal(LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.REGENERATION,      BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,        BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,   BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,      BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,    BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,         BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST,      BUFF_DURATION_TICKS, BUFF_AMPLIFIER));
        target.addEffect(new MobEffectInstance(MobEffects.SATURATION,        BUFF_DURATION_TICKS, BUFF_AMPLIFIER));

        // Heal 50% of (newly boosted!) Max Health via standard heal() so anti-heal debuffs apply normally
        target.heal(target.getMaxHealth() * 0.50F);

        Level level = target.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.3F, 1.25F);
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.45F);

        if (level instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.18F), 1.35F),
                    target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
                    28, 0.55, 0.6, 0.55, 0.06);
            sl.sendParticles(ParticleTypes.END_ROD,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                    16, 0.45, 0.55, 0.45, 0.08);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.zoey_boss.golden_rotten_flesh.1").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.zoey_boss.golden_rotten_flesh.2").withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.translatable("tooltip.zoey_boss.golden_rotten_flesh.3").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.zoey_boss.golden_rotten_flesh.4").withStyle(ChatFormatting.GRAY));
    }
}
