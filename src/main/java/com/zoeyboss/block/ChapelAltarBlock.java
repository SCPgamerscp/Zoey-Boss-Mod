package com.zoeyboss.block;

import com.zoeyboss.entity.ZoeyEntity;
import com.zoeyboss.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.joml.Vector3f;

import java.util.List;

/**
 * 『朽ちた聖堂の祭壇』ブロック。
 * 自然生成される廃礼拝堂の中央に配置され、右クリックで『朽ちた聖堂の屍姫 ゾーイ』を召喚する。
 */
public class ChapelAltarBlock extends Block {

    public ChapelAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel sl) {
            // Prevent accidental double-summon while Zoey is already active nearby
            List<ZoeyEntity> existing = sl.getEntitiesOfClass(ZoeyEntity.class,
                    new AABB(pos).inflate(48.0), LivingEntity::isAlive);
            if (!existing.isEmpty()) {
                player.displayClientMessage(
                        Component.translatable("message.zoey_boss.altar_already_active").withStyle(ChatFormatting.RED),
                        true);
                sl.playSound(null, pos, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, 1.0F, 0.7F);
                return InteractionResult.CONSUME;
            }

            ZoeyEntity zoey = ModEntities.ZOEY.get().create(sl);
            if (zoey != null) {
                double sx = pos.getX() + 0.5;
                double sy = pos.getY() + 1.15;
                double sz = pos.getZ() + 0.5;
                zoey.moveTo(sx, sy, sz, player.getYRot() + 180.0F, 0.0F);
                zoey.finalizeSpawn(sl, sl.getCurrentDifficultyAt(pos), MobSpawnType.TRIGGERED, null, null);
                sl.addFreshEntity(zoey);

                // Dramatic soul-flame & crimson thread summoning burst
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sx, sy + 0.8, sz, 65, 1.1, 1.2, 1.1, 0.12);
                sl.sendParticles(new DustParticleOptions(new Vector3f(0.95F, 0.1F, 0.25F), 1.6F),
                        sx, sy + 1.0, sz, 45, 1.0, 1.0, 1.0, 0.08);
                sl.sendParticles(ParticleTypes.END_ROD, sx, sy + 1.2, sz, 24, 0.7, 1.2, 0.7, 0.08);

                sl.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.65F);
                sl.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.85F, 1.25F);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.75;
            double y = pos.getY() + 1.05;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.75;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0.0, 0.025, 0.0);
        }
        if (random.nextInt(5) == 0) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.9;
            double y = pos.getY() + 0.6 + random.nextDouble() * 0.5;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.9;
            level.addParticle(new DustParticleOptions(new Vector3f(0.92F, 0.12F, 0.25F), 1.0F),
                    x, y, z, 0.0, 0.01, 0.0);
        }
    }
}
