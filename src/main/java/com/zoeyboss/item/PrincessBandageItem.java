package com.zoeyboss.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 『縫合姫の包帯』v2.0.0: オフハンド装備で毎秒+6HP回復＋常時耐性I＋致死ダメージ時HP50%＆耐性IIIで蘇生（90秒CT）。
 */
public class PrincessBandageItem extends Item {
    public PrincessBandageItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.zoey_boss.princess_bandage.1").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.zoey_boss.princess_bandage.2").withStyle(ChatFormatting.GRAY));
    }
}
