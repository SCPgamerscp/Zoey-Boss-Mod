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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 蒼炎の火柱（ソウル・ノヴァ・チェイン用）。
 * 0.6秒(12 tick)の地面魔法陣予告ののち、高さ12mの回転する蒼炎3D柱が噴出し、
 * 範囲内の敵へ32ダメージ＋打ち上げを与える。
 */
public class SoulPillarEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(SoulPillarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(SoulPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DELAY =
            SynchedEntityData.defineId(SoulPillarEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID ownerUuid;
    private float damage = 32.0F;

    public SoulPillarEntity(EntityType<? extends SoulPillarEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SoulPillarEntity(Level level, LivingEntity owner, double x, double y, double z,
                            float radius, int delayTicks, float damage) {
        this(ModEntities.SOUL_PILLAR.get(), level);
        this.ownerUuid = owner.getUUID();
        this.setPos(x, y, z);
        this.entityData.set(DATA_RADIUS, radius);
        this.entityData.set(DATA_DELAY, delayTicks);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_AGE, 0);
        this.entityData.define(DATA_RADIUS, 2.1F);
        this.entityData.define(DATA_DELAY, 12);
    }

    public int getPillarAge() {
        return this.entityData.get(DATA_AGE);
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public int getEruptDelay() {
        return this.entityData.get(DATA_DELAY);
    }

    public boolean isOwnedBy(UUID uuid) {
        return uuid.equals(this.ownerUuid);
    }

    @Override
    public void tick() {
        super.tick();
        int age = getPillarAge() + 1;
        this.entityData.set(DATA_AGE, age);
        int delay = getEruptDelay();

        if (this.level().isClientSide && age >= delay && age < delay + 16 && age % 3 == 0) {
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX() + (this.random.nextDouble() - 0.5) * getRadius() * 1.4,
                    this.getY() + 0.5 + this.random.nextDouble() * 6.0,
                    this.getZ() + (this.random.nextDouble() - 0.5) * getRadius() * 1.4,
                    0, 0.25, 0);
        }

        if (!this.level().isClientSide) {
            if (age == delay) {
                erupt(this.damage, true);
            } else if (age == delay + 8) {
                erupt(this.damage * 0.5F, false);
            } else if (age >= delay + 20) {
                this.discard();
            }
        }
    }

    private void erupt(float dmg, boolean launchUp) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        float r = getRadius();
        if (launchUp) {
            this.playSound(SoundEvents.BLAZE_SHOOT, 1.3F, 0.75F);
            this.playSound(SoundEvents.SOUL_ESCAPE, 1.2F, 1.15F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 2.5, this.getZ(), 24, r * 0.5, 2.5, r * 0.5, 0.12);
        }

        LivingEntity owner = null;
        if (this.ownerUuid != null && sl.getEntity(this.ownerUuid) instanceof LivingEntity le) {
            owner = le;
        }
        final LivingEntity finalOwner = owner;

        AABB area = new AABB(
                this.getX() - r - 0.5, this.getY() - 0.8, this.getZ() - r - 0.5,
                this.getX() + r + 0.5, this.getY() + 12.0, this.getZ() + r + 0.5);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area,
                e -> ZoeyEntity.canDamageEntity(finalOwner, e));
        for (LivingEntity v : victims) {
            double horiz = Math.hypot(v.getX() - this.getX(), v.getZ() - this.getZ());
            if (horiz <= r + 0.45) {
                ModDamageTypes.hurtBypassIFrames(v, ModDamageTypes.danmaku(sl, this, finalOwner), dmg);
                if (launchUp && !v.hasEffect(com.zoeyboss.registry.ModEffects.UNDERTAKER_BLESSING.get())) {
                    v.setDeltaMovement(v.getDeltaMovement().x, 0.55, v.getDeltaMovement().z);
                    v.hurtMarked = true;
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_AGE, tag.getInt("Age"));
        if (tag.contains("Radius")) this.entityData.set(DATA_RADIUS, tag.getFloat("Radius"));
        if (tag.contains("Delay")) this.entityData.set(DATA_DELAY, tag.getInt("Delay"));
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", getPillarAge());
        tag.putFloat("Radius", getRadius());
        tag.putInt("Delay", getEruptDelay());
        tag.putFloat("Damage", this.damage);
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
