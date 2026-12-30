package com.zoeyboss.item;

import com.zoeyboss.entity.SoulWispProjectileEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/**
 * 『蒼炎の銀針』v2.0.0: 高火力環境向けボスドロップ細剣。
 * - 攻撃力18 / 攻撃速度2.4 の超高速レイピア
 * - アンデッド以外の敵に命中時、HP吸収(+6.0 HP)
 * - 右クリックで追尾する蒼い鬼火を5連射（18 dmg×5、無敵貫通多段ヒット、1.2秒クールタイム）
 */
public class SoulflameSilverNeedleItem extends SwordItem {
    public SoulflameSilverNeedleItem(Properties properties) {
        // Base(1) + Netherite(4) + Bonus(13) = 18 attack damage; Speed 4.0 - 1.6 = 2.4
        super(Tiers.NETHERITE, 13, -1.6F, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (target.getMobType() != MobType.UNDEAD && attacker.isAlive()) {
            attacker.heal(6.0F);
            if (attacker.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        10, 0.3, 0.3, 0.3, 0.05);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);
            right = right.normalize();

            AABB search = player.getBoundingBox().inflate(28.0);
            LivingEntity bestTarget = level.getEntitiesOfClass(LivingEntity.class, search,
                            e -> e != player && e.isAlive() && !e.isAlliedTo(player)
                                    && e.position().subtract(eye).normalize().dot(look) > 0.25)
                    .stream()
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                    .orElse(null);

            // Launch 5 curving homing wisps (18 dmg each, bypassing i-frames)
            for (int i = 0; i < 5; i++) {
                double spread = (i - 2) * 0.55;
                double curve = (i % 2 == 0) ? 1.0 : -1.0;
                SoulWispProjectileEntity wisp = new SoulWispProjectileEntity(
                        level, player, bestTarget, 18.0F, i * 2, curve);
                Vec3 spawn = eye.add(look.scale(1.1)).add(right.scale(spread)).add(0, 0.15 + (i % 2) * 0.25, 0);
                wisp.setPos(spawn.x, spawn.y, spawn.z);
                wisp.setDeltaMovement(look.scale(0.8));
                level.addFreshEntity(wisp);
            }

            player.playSound(SoundEvents.SOUL_ESCAPE, 1.25F, 1.35F);
            player.getCooldowns().addCooldown(this, 24); // 1.2s CT
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.zoey_boss.soulflame_silver_needle.1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.zoey_boss.soulflame_silver_needle.2").withStyle(ChatFormatting.GRAY));
    }
}
