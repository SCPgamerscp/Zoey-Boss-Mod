package com.zoeyboss.entity;

import com.zoeyboss.registry.ModDamageTypes;
import com.zoeyboss.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

/**
 * 砕けた彩硝子弾（ステンド・シャッター / ステンド・カテドラル / スパイラル用）。
 * 紫・青・赤の高速結晶弾（盾ガード可能な物理投射物＋無敵フレーム貫通で連弾ヒット）。
 */
public class StainedShardProjectileEntity extends Projectile {
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(StainedShardProjectileEntity.class, EntityDataSerializers.INT);

    private float damage = 18.0F;
    private int life = 0;

    public StainedShardProjectileEntity(EntityType<? extends StainedShardProjectileEntity> type, Level level) {
        super(type, level);
    }

    public StainedShardProjectileEntity(Level level, LivingEntity owner, Vec3 velocity, int colorVariant, float damage) {
        this(ModEntities.STAINED_SHARD.get(), level);
        this.setOwner(owner);
        this.setDeltaMovement(velocity);
        this.entityData.set(DATA_COLOR, Math.floorMod(colorVariant, 3));
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_COLOR, 0);
    }

    public int getColorVariant() {
        return this.entityData.get(DATA_COLOR);
    }

    public Vector3f getRgb() {
        return switch (getColorVariant()) {
            case 1 -> new Vector3f(0.25F, 0.58F, 1.0F);  // Sapphire Blue
            case 2 -> new Vector3f(0.98F, 0.16F, 0.28F); // Crimson Red
            default -> new Vector3f(0.72F, 0.24F, 0.96F);// Amethyst Purple
        };
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > 65) {
            this.discard();
            return;
        }

        // Throttled dust trail for 90-shard volleys (high FPS)
        if (this.level().isClientSide && this.life % 4 == 0) {
            this.level().addParticle(new DustParticleOptions(getRgb(), 0.85F),
                    this.getX(), this.getY() + 0.15, this.getZ(), 0, 0, 0);
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            this.onHit(hit);
            return;
        }
        Vec3 mov = this.getDeltaMovement();
        this.setPos(this.getX() + mov.x, this.getY() + mov.y, this.getZ() + mov.z);
        this.updateRotation();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity)) return false;
        return ZoeyEntity.canDamageEntity(this.getOwner(), entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide && result.getEntity() instanceof LivingEntity target) {
            Entity owner = this.getOwner();
            // Shield-blockable projectile with dedicated death message & i-frame bypass
            ModDamageTypes.hurtBypassIFrames(target, ModDamageTypes.stainedShard(this.level(), this, owner), this.damage);
            this.playSound(SoundEvents.GLASS_BREAK, 0.55F, 1.45F);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(new DustParticleOptions(getRgb(), 1.1F),
                        this.getX(), this.getY() + 0.2, this.getZ(), 5, 0.2, 0.2, 0.2, 0.04);
            }
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            this.playSound(SoundEvents.GLASS_BREAK, 0.45F, 1.55F);
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Color", getColorVariant());
        tag.putFloat("Damage", this.damage);
        tag.putInt("Life", this.life);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_COLOR, tag.getInt("Color"));
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        this.life = tag.getInt("Life");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
