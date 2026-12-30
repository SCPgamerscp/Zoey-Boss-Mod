package com.zoeyboss.entity;

import com.zoeyboss.registry.ModDamageTypes;
import com.zoeyboss.registry.ModEffects;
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
 * 3D発光する赤い糸レーザー斬撃（スレッド・ラビリンス / レクイエム / ワルツ用）。
 * 0.8秒(16 tick)の予告レーザーののち、白熱閃光とともに空間を切断して38ダメージ＋縫合の呪いを付与する。
 */
public class CrimsonThreadEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_EX =
            SynchedEntityData.defineId(CrimsonThreadEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_EY =
            SynchedEntityData.defineId(CrimsonThreadEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_EZ =
            SynchedEntityData.defineId(CrimsonThreadEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(CrimsonThreadEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DELAY =
            SynchedEntityData.defineId(CrimsonThreadEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID ownerUuid;
    private float damage = 38.0F;

    public CrimsonThreadEntity(EntityType<? extends CrimsonThreadEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public CrimsonThreadEntity(Level level, LivingEntity owner, Vec3 start, Vec3 end, int delayTicks, float damage) {
        this(ModEntities.CRIMSON_THREAD.get(), level);
        this.ownerUuid = owner.getUUID();
        this.setPos(start.x, start.y, start.z);
        this.entityData.set(DATA_EX, (float) end.x);
        this.entityData.set(DATA_EY, (float) end.y);
        this.entityData.set(DATA_EZ, (float) end.z);
        this.entityData.set(DATA_DELAY, delayTicks);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_EX, 0.0F);
        this.entityData.define(DATA_EY, 0.0F);
        this.entityData.define(DATA_EZ, 0.0F);
        this.entityData.define(DATA_AGE, 0);
        this.entityData.define(DATA_DELAY, 16);
    }

    public Vec3 getEndPos() {
        return new Vec3(this.entityData.get(DATA_EX), this.entityData.get(DATA_EY), this.entityData.get(DATA_EZ));
    }

    public int getThreadAge() {
        return this.entityData.get(DATA_AGE);
    }

    public int getSlashDelay() {
        return this.entityData.get(DATA_DELAY);
    }

    public boolean isOwnedBy(UUID uuid) {
        return uuid.equals(this.ownerUuid);
    }

    @Override
    public void tick() {
        super.tick();
        int age = getThreadAge() + 1;
        this.entityData.set(DATA_AGE, age);
        int delay = getSlashDelay();

        if (!this.level().isClientSide) {
            if (age == delay) {
                executeSlash();
            } else if (age >= delay + 8) {
                this.discard();
            }
        }
    }

    private void executeSlash() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        Vec3 start = this.position();
        Vec3 end = getEndPos();
        Vec3 mid = start.lerp(end, 0.5);

        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 1.6F);
        sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.12F, 0.25F), 1.4F),
                mid.x, mid.y, mid.z, 10, 0.8, 0.4, 0.8, 0.06);

        LivingEntity owner = null;
        if (this.ownerUuid != null && sl.getEntity(this.ownerUuid) instanceof LivingEntity le) {
            owner = le;
        }
        final LivingEntity finalOwner = owner;

        AABB bounds = new AABB(start, end).inflate(1.6);
        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> ZoeyEntity.canDamageEntity(finalOwner, e));

        Vec3 seg = end.subtract(start);
        double segLenSq = seg.lengthSqr();
        for (LivingEntity target : candidates) {
            Vec3 center = target.position().add(0, target.getBbHeight() * 0.5, 0);
            double distSq;
            if (segLenSq < 1e-6) {
                distSq = center.distanceToSqr(start);
            } else {
                double t = Math.max(0.0, Math.min(1.0, center.subtract(start).dot(seg) / segLenSq));
                Vec3 proj = start.add(seg.scale(t));
                distSq = center.distanceToSqr(proj);
            }
            if (distSq <= 1.35 * 1.35) {
                ModDamageTypes.hurtBypassIFrames(target, ModDamageTypes.crimsonStitch(sl, this, finalOwner), this.damage);
                target.addEffect(new MobEffectInstance(ModEffects.SUTURE_CURSE.get(), 120, 0)); // 6s Suture Curse
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_EX, tag.getFloat("EX"));
        this.entityData.set(DATA_EY, tag.getFloat("EY"));
        this.entityData.set(DATA_EZ, tag.getFloat("EZ"));
        this.entityData.set(DATA_AGE, tag.getInt("Age"));
        this.entityData.set(DATA_DELAY, tag.contains("Delay") ? tag.getInt("Delay") : 16);
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("EX", this.entityData.get(DATA_EX));
        tag.putFloat("EY", this.entityData.get(DATA_EY));
        tag.putFloat("EZ", this.entityData.get(DATA_EZ));
        tag.putInt("Age", getThreadAge());
        tag.putInt("Delay", getSlashDelay());
        tag.putFloat("Damage", this.damage);
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
