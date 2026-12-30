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
 * 『葬送の朽眼』: 蜘蛛の目を腐肉8個で囲んで作るオリジナル醸造素材。
 * 醸造台で『奇妙なポーション』と調合することで『葬る者のポーション』を作成できる。
 */
public class DecayedBurialEyeItem extends Item {
    public DecayedBurialEyeItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.zoey_boss.decayed_burial_eye.1").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("tooltip.zoey_boss.decayed_burial_eye.2").withStyle(ChatFormatting.GRAY));
    }
}
