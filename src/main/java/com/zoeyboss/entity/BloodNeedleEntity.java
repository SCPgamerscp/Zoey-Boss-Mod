package com.zoeyboss.entity;

import com.zoeyboss.registry.ModDamageTypes;
import com.zoeyboss.registry.ModEffects;
import com.zoeyboss.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 巨大な深紅の縫い針（ブラッドニードル・レイン / ファントム・リープ用）。
 * 頭上に滞空してターゲットへ照準を合わせた後、高速急降下して深紅の十字斬撃爆発を起こし、
 * 20秒の『魂の腐蝕』を付与する。
 */
public class BloodNeedleEntity extends Projectile {
    private static final EntityDataAccessor<Float> DATA_AIM_X =
            SynchedEntityData.defineId(BloodNeedleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AIM_Y =
            SynchedEntityData.defineId(BloodNeedleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AIM_Z =
            SynchedEntityData.defineId(BloodNeedleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LAUNCHED =
            SynchedEntityData.defineId(BloodNeedleEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID targetUuid;
    private float damage = 26.0F;
    private int hoverTicks = 14;
    private int life = 0;

    public BloodNeedleEntity(EntityType<? extends BloodNeedleEntity> type, Level level) {
        super(type, level);
    }

    public BloodNeedleEntity(Level level, LivingEntity owner, @Nullable LivingEntity target,
                             double x, double y, double z, float damage, int hoverTicks) {
        this(ModEntities.BLOOD_NEEDLE.get(), level);
        this.setOwner(owner);
        this.targetUuid = target != null ? target.getUUID() : null;
        this.setPos(x, y, z);
        this.damage = damage;
        this.hoverTicks = hoverTicks;
        updateAimVector(target);
    }

    public BloodNeedleEntity(Level level, LivingEntity owner, double x, double y, double z,
                             Vec3 immediateVelocity, float damage) {
        this(ModEntities.BLOOD_NEEDLE.get(), level);
        this.setOwner(owner);
        this.setPos(x, y, z);
        this.damage = damage;
        this.hoverTicks = 0;
        this.entityData.set(DATA_LAUNCHED, true);
        this.setDeltaMovement(immediateVelocity);
        Vec3 dir = immediateVelocity.lengthSqr() > 1e-4 ? immediateVelocity.normalize() : new Vec3(0, -1, 0);
        setAimVec(dir);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_AIM_X, 0.0F);
        this.entityData.define(DATA_AIM_Y, -1.0F);
        this.entityData.define(DATA_AIM_Z, 0.0F);
        this.entityData.define(DATA_LAUNCHED, false);
    }

    public Vec3 getAimVec() {
        return new Vec3(
                this.entityData.get(DATA_AIM_X),
                this.entityData.get(DATA_AIM_Y),
                this.entityData.get(DATA_AIM_Z));
    }

    private void setAimVec(Vec3 dir) {
        this.entityData.set(DATA_AIM_X, (float) dir.x);
        this.entityData.set(DATA_AIM_Y, (float) dir.y);
        this.entityData.set(DATA_AIM_Z, (float) dir.z);
    }

    public boolean isLaunched() {
        return this.entityData.get(DATA_LAUNCHED);
    }

    private void updateAimVector(@Nullable LivingEntity target) {
        if (target != null && target.isAlive()) {
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.45, 0).subtract(this.position());
            if (aim.lengthSqr() > 1e-4) {
                setAimVec(aim.normalize());
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > 120) {
            this.discard();
            return;
        }

        if (this.level().isClientSide && this.life % 4 == 0) {
            this.level().addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.08F, 0.22F), 1.15F),
                    this.getX(), this.getY(), this.getZ(), 0, 0.01, 0);
        }

        if (this.hoverTicks > 0) {
            this.hoverTicks--;
            double bob = Math.sin(this.life * 0.4) * 0.025;
            this.setPos(this.getX(), this.getY() + bob, this.getZ());
            if (!this.level().isClientSide) {
                LivingEntity target = findTarget();
                if (this.life % 2 == 0) {
                    updateAimVector(target);
                }
                if (this.hoverTicks == 0) {
                    updateAimVector(target);
                    Vec3 dir = getAimVec();
                    if (dir.lengthSqr() < 1e-4) dir = new Vec3(0, -1, 0);
                    this.setDeltaMovement(dir.normalize().scale(1.65));
                    this.entityData.set(DATA_LAUNCHED, true);
                    this.playSound(SoundEvents.TRIDENT_THROW, 0.9F, 1.45F);
                }
            }
            return;
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            this.onHit(hit);
            return;
        }

        Vec3 mov = this.getDeltaMovement();
        this.setPos(this.getX() + mov.x, this.getY() + mov.y, this.getZ() + mov.z);
    }

    @Nullable
    private LivingEntity findTarget() {
        if (this.targetUuid != null && this.level() instanceof ServerLevel sl) {
            Entity e = sl.getEntity(this.targetUuid);
            if (e instanceof LivingEntity le && le.isAlive()) {
                return le;
            }
        }
        return null;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity)) return false;
        return ZoeyEntity.canDamageEntity(this.getOwner(), entity);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            Entity owner = this.getOwner();
            this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.15F);
            this.playSound(SoundEvents.GLASS_BREAK, 0.65F, 1.6F);

            // Crimson cross-slash particles
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.06F, 0.2F), 1.65F),
                    this.getX(), this.getY() + 0.3, this.getZ(), 18, 0.9, 0.4, 0.9, 0.06);
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX(), this.getY() + 0.4, this.getZ(), 2, 0.4, 0.2, 0.4, 0);

            AABB area = new AABB(this.getX() - 2.3, this.getY() - 1.2, this.getZ() - 2.3,
                    this.getX() + 2.3, this.getY() + 2.2, this.getZ() + 2.3);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> ZoeyEntity.canDamageEntity(owner, e));
            for (LivingEntity v : victims) {
                ModDamageTypes.hurtBypassIFrames(v, ModDamageTypes.crimsonStitch(sl, this, owner), this.damage);
                v.addEffect(new MobEffectInstance(ModEffects.SOUL_CORROSION.get(), 400, 0)); // 20s Soul Corrosion
            }
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", this.damage);
        tag.putInt("Hover", this.hoverTicks);
        tag.putInt("Life", this.life);
        tag.putBoolean("Launched", isLaunched());
        if (this.targetUuid != null) tag.putUUID("Target", this.targetUuid);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        this.hoverTicks = tag.getInt("Hover");
        this.life = tag.getInt("Life");
        this.entityData.set(DATA_LAUNCHED, tag.getBoolean("Launched"));
        if (tag.hasUUID("Target")) this.targetUuid = tag.getUUID("Target");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
