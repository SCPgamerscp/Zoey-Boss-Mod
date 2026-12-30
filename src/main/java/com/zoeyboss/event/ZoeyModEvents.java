package com.zoeyboss.event;

import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.ZoeyEntity;
import com.zoeyboss.item.GoldenRottenFleshItem;
import com.zoeyboss.registry.ModEffects;
import com.zoeyboss.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid = ZoeyBossMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ZoeyModEvents {

    /** 『金の腐った肉』を手懐けたオオカミへ与えた際、同じ9種バフ(Lv.4・1分30秒)＋最大HP50%回復を付与 */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Wolf wolf) || !wolf.isTame() || !wolf.isAlive()) return;
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.GOLDEN_ROTTEN_FLESH.get())) return;

        Player player = event.getEntity();
        if (player.isShiftKeyDown()) return; // Shift+right-click lets vanilla sit/interact work

        if (!event.getLevel().isClientSide) {
            GoldenRottenFleshItem.applyEffectsAndHeal(wolf);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    /** モブバトル対策：ゾーイのしもべが自身の召喚主・兄弟しもべ・同チーム味方をターゲットにしないよう保護 */
    @SubscribeEvent
    public static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity mob = event.getEntity();
        LivingEntity newTarget = event.getNewTarget();
        if (newTarget == null) return;

        if (mob.getTags().contains(ZoeyEntity.MINION_TAG)) {
            if (ZoeyEntity.isOwnedMinion(newTarget, mob)
                    || ZoeyEntity.isSameZoeyMinion(mob, newTarget)
                    || mob.isAlliedTo(newTarget)) {
                event.setCanceled(true);
            }
        }
    }

    /** モブバトル対策：しもべの誤射矢などが自身の召喚主ゾーイや兄弟しもべに当たらないよう保護 */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || attacker == victim) return;

        if (attacker.getTags().contains(ZoeyEntity.MINION_TAG)) {
            if (ZoeyEntity.isOwnedMinion(victim, attacker)
                    || ZoeyEntity.isSameZoeyMinion(attacker, victim)
                    || attacker.isAlliedTo(victim)) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * 『葬る者の加護』攻撃強化：
     * - 近接・弓・魔法・MOD武器を含む全攻撃のダメージを3倍化
     * - 命中した対象へ1分間(1200 ticks)の『葬送の刻印（再生阻害95%＋防御力100%減少）』を付与
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;

        Entity rawAttacker = event.getSource().getEntity();
        if (rawAttacker == null) {
            rawAttacker = event.getSource().getDirectEntity();
        }
        if (rawAttacker instanceof LivingEntity attacker
                && attacker != victim
                && attacker.hasEffect(ModEffects.UNDERTAKER_BLESSING.get())) {
            event.setAmount(event.getAmount() * 3.0F);
            victim.addEffect(new MobEffectInstance(ModEffects.BURIAL_MARK.get(), 1200, 0)); // 1 minute
        }
    }

    /**
     * 『葬る者の加護』被ダメージ95%軽減：
     * 通常・魔法・防御貫通・魂の腐蝕・奈落・/kill を含むあらゆるダメージソースを95%軽減（×0.05）。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.hasEffect(ModEffects.UNDERTAKER_BLESSING.get())) {
            event.setAmount(event.getAmount() * 0.05F);
        }
    }

    /** 『葬る者の加護』ノックバック完全無効（100%） */
    @SubscribeEvent
    public static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity().hasEffect(ModEffects.UNDERTAKER_BLESSING.get())) {
            event.setCanceled(true);
        }
    }

    /** 『縫合の呪い』(50%阻害) および 『葬送の刻印』(95%阻害) の回復量減少処理 */
    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        float amount = event.getAmount();
        if (entity.hasEffect(ModEffects.SUTURE_CURSE.get())) {
            amount *= 0.5F;
        }
        if (entity.hasEffect(ModEffects.BURIAL_MARK.get())) {
            amount *= 0.05F;
        }
        event.setAmount(amount);
    }

    /** 『包帯の呪縛』: ジャンプ不可 */
    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.hasEffect(ModEffects.BANDAGE_BIND.get())) {
            Vec3 vel = entity.getDeltaMovement();
            entity.setDeltaMovement(vel.x * 0.3, Math.min(vel.y, 0.0D), vel.z * 0.3);
        }
    }

    /** 『縫合姫の包帯』オフハンド装備時: 毎秒+6HP (+0.3F/tick) 継続回復 ＋ 常時 耐性I */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.isAlive()) return;
        ItemStack offhand = entity.getOffhandItem();
        if (offhand.is(ModItems.PRINCESS_BANDAGE.get())) {
            if (entity.getHealth() < entity.getMaxHealth()) {
                entity.heal(0.3F); // +6.0 HP/sec
            }
            if (entity.tickCount % 20 == 0) {
                MobEffectInstance existing = entity.getEffect(MobEffects.DAMAGE_RESISTANCE);
                if (existing == null || (existing.getAmplifier() == 0 && existing.getDuration() <= 25)) {
                    entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 45, 0, true, false, true));
                }
            }
        }
    }

    /** 『縫合姫の包帯』オフハンド装備時: 致死ダメージ時に1度だけ50%HPで蘇生（90秒クールタイム） */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.is(ModItems.PRINCESS_BANDAGE.get())) return;
        if (player.getCooldowns().isOnCooldown(ModItems.PRINCESS_BANDAGE.get())) return;

        event.setCanceled(true);
        player.setHealth(Math.max(10.0F, player.getMaxHealth() * 0.50F));
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 2)); // Resistance III (5s)
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 2));      // Regeneration III (6s)
        player.getCooldowns().addCooldown(ModItems.PRINCESS_BANDAGE.get(), 1800);       // 90s CT

        player.playSound(SoundEvents.TOTEM_USE, 1.0F, 1.15F);
        if (player.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.0, player.getZ(),
                    36, 0.7, 0.8, 0.7, 0.12);
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.12F, 0.25F), 1.4F),
                    player.getX(), player.getY() + 1.0, player.getZ(), 28, 0.6, 0.8, 0.6, 0.08);
        }
        player.displayClientMessage(Component.translatable("message.zoey_boss.bandage_revive").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    private ZoeyModEvents() {}
}
