package com.zoeyboss.entity;

import com.zoeyboss.registry.ModDamageTypes;
import com.zoeyboss.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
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

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 蒼炎の鬼火弾（ウィスプ・バラージ / ファントム・スパイラル / 蒼炎の銀針 右クリック共用）。
 * 無敵時間(i-frame)を貫通して多段ヒットする。
 */
public class SoulWispProjectileEntity extends Projectile {
    private static final EntityDataAccessor<Float> DATA_DAMAGE =
            SynchedEntityData.defineId(SoulWispProjectileEntity.class, EntityDataSerializers.FLOAT);

    @Nullable
    private UUID targetUuid;
    private int launchDelay = 0;
    private int life = 0;
    private double curveSign = 1.0;
    private boolean homing = true;

    public SoulWispProjectileEntity(EntityType<? extends SoulWispProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    /** ホーミング鬼火弾用コンストラクタ */
    public SoulWispProjectileEntity(Level level, LivingEntity owner, @Nullable LivingEntity target,
                                    float damage, int launchDelay, double curveSign) {
        this(ModEntities.SOUL_WISP.get(), level);
        this.setOwner(owner);
        this.targetUuid = target != null ? target.getUUID() : null;
        this.entityData.set(DATA_DAMAGE, damage);
        this.launchDelay = launchDelay;
        this.curveSign = curveSign;
        this.homing = true;
    }

    /** 幾何学弾幕（スパイラル／放射状）用の直進・緩旋回鬼火弾コンストラクタ */
    public SoulWispProjectileEntity(Level level, LivingEntity owner, Vec3 velocity, float damage, double spinCurve) {
        this(ModEntities.SOUL_WISP.get(), level);
        this.setOwner(owner);
        this.entityData.set(DATA_DAMAGE, damage);
        this.setDeltaMovement(velocity);
        this.launchDelay = 0;
        this.curveSign = spinCurve;
        this.homing = false;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_DAMAGE, 18.0F);
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > 110) {
            this.discard();
            return;
        }

        // Throttled client trail for smooth FPS during 46-wisp / spiral barrages
        if (this.level().isClientSide && this.life % 3 == 0) {
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.18,
                    this.getY() + 0.2 + (this.random.nextDouble() - 0.5) * 0.18,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.18,
                    0, 0.01, 0);
        }

        if (this.launchDelay > 0) {
            this.launchDelay--;
            this.setDeltaMovement(0, Math.sin(this.life * 0.35) * 0.03, 0);
            this.setPos(this.getX(), this.getY() + this.getDeltaMovement().y, this.getZ());
            return;
        }

        if (!this.level().isClientSide) {
            if (this.homing) {
                LivingEntity target = findTarget();
                Vec3 vel = this.getDeltaMovement();
                double speed = 0.82;

                if (target != null && target.isAlive()) {
                    Vec3 aim = target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(this.position());
                    double dist = aim.length();
                    Vec3 dir = dist > 1e-4 ? aim.scale(1.0 / dist) : Vec3.ZERO;
                    if (this.life < 26 && dist > 3.2) {
                        Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize().scale(0.36 * this.curveSign);
                        dir = dir.add(side).normalize();
                    }
                    Vec3 desired = dir.scale(speed);
                    if (vel.lengthSqr() < 0.01) {
                        vel = desired;
                    } else {
                        vel = vel.lerp(desired, 0.16).normalize().scale(speed);
                    }
                    this.setDeltaMovement(vel);
                } else if (vel.lengthSqr() < 0.01) {
                    Entity owner = this.getOwner();
                    Vec3 look = owner != null ? owner.getLookAngle() : new Vec3(0, 0, 1);
                    this.setDeltaMovement(look.normalize().scale(speed));
                }
            } else if (Math.abs(this.curveSign) > 1e-4) {
                // Gentle geometric spiral curvature
                Vec3 vel = this.getDeltaMovement().yRot((float) (0.024 * this.curveSign));
                this.setDeltaMovement(vel);
            }
        }

        HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hitResult.getType() != HitResult.Type.MISS) {
            this.onHit(hitResult);
            return;
        }

        Vec3 mov = this.getDeltaMovement();
        this.setPos(this.getX() + mov.x, this.getY() + mov.y, this.getZ() + mov.z);
        this.updateRotation();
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
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide && result.getEntity() instanceof LivingEntity target) {
            Entity owner = this.getOwner();
            float dmg = this.entityData.get(DATA_DAMAGE);
            ModDamageTypes.hurtBypassIFrames(target, ModDamageTypes.danmaku(this.level(), this, owner), dmg);
            this.playSound(SoundEvents.SOUL_ESCAPE, 0.7F, 1.35F);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.2, this.getZ(),
                        6, 0.22, 0.22, 0.22, 0.05);
            }
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY(), this.getZ(),
                        4, 0.15, 0.15, 0.15, 0.03);
            }
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", this.entityData.get(DATA_DAMAGE));
        tag.putInt("Delay", this.launchDelay);
        tag.putInt("Life", this.life);
        tag.putDouble("Curve", this.curveSign);
        tag.putBoolean("Homing", this.homing);
        if (this.targetUuid != null) tag.putUUID("Target", this.targetUuid);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Damage")) this.entityData.set(DATA_DAMAGE, tag.getFloat("Damage"));
        this.launchDelay = tag.getInt("Delay");
        this.life = tag.getInt("Life");
        this.curveSign = tag.contains("Curve") ? tag.getDouble("Curve") : 1.0;
        this.homing = !tag.contains("Homing") || tag.getBoolean("Homing");
        if (tag.hasUUID("Target")) this.targetUuid = tag.getUUID("Target");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
