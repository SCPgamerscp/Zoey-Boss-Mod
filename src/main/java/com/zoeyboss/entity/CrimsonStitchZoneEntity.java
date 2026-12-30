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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 魔法陣・設置トラップエンティティ（v2.0.0）。
 * - mode 0: 『クリムゾン・ステッチ』(1.5s後に48ダメージ＋8秒『縫合の呪い』)
 * - mode 1: 『リステッチ・エスケープ』残置爆弾(1.5s後に45ダメージ蒼炎爆発＋放射状8発の鬼火)
 * - mode 2: 『ステンド・カテドラル』四方包囲の彩硝子魔法陣(2連斉射×5発＝計10発の収束彩硝子弾を中央へ連射)
 */
public class CrimsonStitchZoneEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(CrimsonStitchZoneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(CrimsonStitchZoneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_AIM_X =
            SynchedEntityData.defineId(CrimsonStitchZoneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AIM_Y =
            SynchedEntityData.defineId(CrimsonStitchZoneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AIM_Z =
            SynchedEntityData.defineId(CrimsonStitchZoneEntity.class, EntityDataSerializers.FLOAT);

    private static final int FUSE_TICKS = 30; // 1.5 seconds

    @Nullable
    private UUID ownerUuid;

    public CrimsonStitchZoneEntity(EntityType<? extends CrimsonStitchZoneEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public CrimsonStitchZoneEntity(Level level, LivingEntity owner, double x, double y, double z, int mode) {
        this(ModEntities.CRIMSON_STITCH_ZONE.get(), level);
        this.ownerUuid = owner.getUUID();
        this.setPos(x, y, z);
        this.entityData.set(DATA_MODE, mode);
    }

    /** Mode 2: 『ステンド・カテドラル』包囲魔法陣用コンストラクタ */
    public CrimsonStitchZoneEntity(Level level, LivingEntity owner, Vec3 pos, Vec3 focusTarget) {
        this(level, owner, pos.x, pos.y, pos.z, 2);
        this.entityData.set(DATA_AIM_X, (float) focusTarget.x);
        this.entityData.set(DATA_AIM_Y, (float) focusTarget.y);
        this.entityData.set(DATA_AIM_Z, (float) focusTarget.z);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_MODE, 0);
        this.entityData.define(DATA_AGE, 0);
        this.entityData.define(DATA_AIM_X, 0.0F);
        this.entityData.define(DATA_AIM_Y, 0.0F);
        this.entityData.define(DATA_AIM_Z, 0.0F);
    }

    public int getMode() {
        return this.entityData.get(DATA_MODE);
    }

    public int getZoneAge() {
        return this.entityData.get(DATA_AGE);
    }

    public Vec3 getAimTarget() {
        return new Vec3(this.entityData.get(DATA_AIM_X), this.entityData.get(DATA_AIM_Y), this.entityData.get(DATA_AIM_Z));
    }

    @Override
    public void tick() {
        super.tick();
        int age = getZoneAge() + 1;
        this.entityData.set(DATA_AGE, age);
        int mode = getMode();

        if (this.level().isClientSide && age % 3 == 0) {
            if (mode == 2) {
                Vector3f rgb = (age % 9 < 3) ? new Vector3f(0.72F, 0.24F, 0.96F)
                        : (age % 9 < 6 ? new Vector3f(0.25F, 0.58F, 1.0F) : new Vector3f(0.98F, 0.16F, 0.28F));
                this.level().addParticle(new DustParticleOptions(rgb, 1.3F),
                        this.getX() + (this.random.nextDouble() - 0.5) * 1.6,
                        this.getY() + (this.random.nextDouble() - 0.5) * 1.6,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 1.6,
                        0, 0.02, 0);
            } else {
                double r = mode == 0 ? 2.5 : 2.9;
                Vector3f rgb = mode == 0 ? new Vector3f(0.98F, 0.08F, 0.22F) : new Vector3f(0.28F, 0.85F, 1.0F);
                for (int i = 0; i < 4; i++) {
                    double ang = (age * 0.25) + (Math.PI * 0.5 * i);
                    this.level().addParticle(new DustParticleOptions(rgb, 1.25F),
                            this.getX() + Math.cos(ang) * r,
                            this.getY() + 0.15,
                            this.getZ() + Math.sin(ang) * r,
                            0, 0.04, 0);
                }
            }
        }

        if (!this.level().isClientSide) {
            if (mode == 2) {
                // Stained Cathedral circle fires 2 converging bursts of 5 shards (10 per circle x 4 = 40)
                if (age == 14 || age == 24) {
                    fireCathedralVolley(age == 24);
                }
                if (age >= 32) {
                    this.discard();
                }
            } else if (age >= FUSE_TICKS) {
                detonate();
                this.discard();
            }
        }
    }

    private void fireCathedralVolley(boolean secondWave) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        LivingEntity owner = (this.ownerUuid != null && sl.getEntity(this.ownerUuid) instanceof LivingEntity le) ? le : null;
        if (owner == null) return;

        this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0F, secondWave ? 1.5F : 1.25F);
        Vec3 origin = this.position();
        Vec3 focus = getAimTarget();
        Vec3 dir = focus.subtract(origin);
        if (dir.lengthSqr() < 1e-4) dir = new Vec3(0, 0, 1);
        dir = dir.normalize();

        double offsetDeg = secondWave ? 5.0 : 0.0;
        for (int i = 0; i < 5; i++) {
            double yawDeg = (i - 2) * 11.0 + offsetDeg;
            double pitchMod = (i % 2 == 0 ? 0.04 : -0.04);
            Vec3 vel = dir.yRot((float) Math.toRadians(yawDeg)).add(0, pitchMod, 0).normalize().scale(1.38);
            StainedShardProjectileEntity shard = new StainedShardProjectileEntity(sl, owner, vel, (i + (secondWave ? 1 : 0)) % 3, 18.0F);
            shard.setPos(origin.x + vel.x * 0.4, origin.y, origin.z + vel.z * 0.4);
            sl.addFreshEntity(shard);
        }
    }

    public boolean isOwnedBy(UUID uuid) {
        return uuid.equals(this.ownerUuid);
    }

    private void detonate() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        LivingEntity owner = null;
        if (this.ownerUuid != null && sl.getEntity(this.ownerUuid) instanceof LivingEntity le) {
            owner = le;
        }
        final LivingEntity finalOwner = owner;

        if (getMode() == 0) {
            // Crimson Stitch: 48 dmg (bypass i-frame) + 8s Suture Curse
            this.playSound(SoundEvents.TRIDENT_THUNDER, 1.05F, 1.55F);
            this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.3F, 0.7F);
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.05F, 0.18F), 2.0F),
                    this.getX(), this.getY() + 1.2, this.getZ(), 32, 1.5, 1.2, 1.5, 0.1);
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX(), this.getY() + 1.0, this.getZ(), 4, 1.0, 0.6, 1.0, 0);

            AABB area = new AABB(this.getX() - 2.8, this.getY() - 0.5, this.getZ() - 2.8,
                    this.getX() + 2.8, this.getY() + 3.2, this.getZ() + 2.8);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> ZoeyEntity.canDamageEntity(finalOwner, e));
            for (LivingEntity v : victims) {
                ModDamageTypes.hurtBypassIFrames(v, ModDamageTypes.crimsonStitch(sl, this, finalOwner), 48.0F);
                v.addEffect(new MobEffectInstance(ModEffects.SUTURE_CURSE.get(), 160, 0)); // 8s
            }
        } else {
            // Restitch Escape cluster bomb: 45 dmg soul flame explosion + 8 radial wisps
            this.playSound(SoundEvents.GENERIC_EXPLODE, 1.2F, 1.05F);
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.8, this.getZ(), 1, 0, 0, 0, 0);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.8, this.getZ(), 36, 1.6, 0.9, 1.6, 0.14);

            AABB area = new AABB(this.getX() - 3.4, this.getY() - 0.5, this.getZ() - 3.4,
                    this.getX() + 3.4, this.getY() + 3.2, this.getZ() + 3.4);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> ZoeyEntity.canDamageEntity(finalOwner, e));
            for (LivingEntity v : victims) {
                ModDamageTypes.hurtBypassIFrames(v, ModDamageTypes.danmaku(sl, this, finalOwner), 45.0F);
            }

            if (finalOwner != null) {
                for (int i = 0; i < 8; i++) {
                    double ang = Math.PI * 2.0 * i / 8.0;
                    Vec3 vel = new Vec3(Math.cos(ang), 0.06, Math.sin(ang)).normalize().scale(0.85);
                    SoulWispProjectileEntity wisp = new SoulWispProjectileEntity(sl, finalOwner, vel, 18.0F, 0.6);
                    wisp.setPos(this.getX(), this.getY() + 1.0, this.getZ());
                    sl.addFreshEntity(wisp);
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_MODE, tag.getInt("Mode"));
        this.entityData.set(DATA_AGE, tag.getInt("Age"));
        this.entityData.set(DATA_AIM_X, tag.getFloat("AimX"));
        this.entityData.set(DATA_AIM_Y, tag.getFloat("AimY"));
        this.entityData.set(DATA_AIM_Z, tag.getFloat("AimZ"));
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Mode", getMode());
        tag.putInt("Age", getZoneAge());
        tag.putFloat("AimX", this.entityData.get(DATA_AIM_X));
        tag.putFloat("AimY", this.entityData.get(DATA_AIM_Y));
        tag.putFloat("AimZ", this.entityData.get(DATA_AIM_Z));
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
