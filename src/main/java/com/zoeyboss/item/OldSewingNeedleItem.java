package com.zoeyboss.item;

import com.zoeyboss.entity.ZoeyEntity;
import com.zoeyboss.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 『古びた縫い針』: 地面または祭壇に右クリックでボス『朽ちた聖堂の屍姫 ゾーイ』を召喚する。
 */
public class OldSewingNeedleItem extends Item {
    public OldSewingNeedleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel sl) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            ZoeyEntity zoey = ModEntities.ZOEY.get().create(sl);
            if (zoey != null) {
                zoey.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                        context.getPlayer() != null ? context.getPlayer().getYRot() + 180.0F : 0.0F, 0.0F);
                zoey.finalizeSpawn(sl, sl.getCurrentDifficultyAt(pos), MobSpawnType.TRIGGERED, null, null);
                sl.addFreshEntity(zoey);

                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        45, 0.8, 1.0, 0.8, 0.1);
                zoey.playSound(SoundEvents.BELL_RESONATE, 1.6F, 0.7F);

                if (context.getPlayer() != null && !context.getPlayer().getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.zoey_boss.old_sewing_needle").withStyle(ChatFormatting.GRAY));
    }
}
