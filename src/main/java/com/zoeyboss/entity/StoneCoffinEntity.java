package com.zoeyboss.entity;

import com.zoeyboss.registry.ModDamageTypes;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 墜ちる石棺（コフィン・ドロップ v2.0.0）。
 * 落下着弾で36ダメージ（無敵時間貫通） → フィールドに5秒(100 tick)残留して射線・移動を遮断 →
 * 小爆発(22ダメージ)して確実に消滅。
 */
public class StoneCoffinEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_LANDED =
            SynchedEntityData.defineId(StoneCoffinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STAY_TICKS =
            SynchedEntityData.defineId(StoneCoffinEntity.class, EntityDataSerializers.INT);

    private static final int MAX_STAY_TICKS = 100; // 5 seconds
    private static final int MAX_FALL_TICKS = 80;

    @Nullable
    private UUID ownerUuid;
    private int fallTicks = 0;

    public StoneCoffinEntity(EntityType<? extends StoneCoffinEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public StoneCoffinEntity(Level level, LivingEntity owner, double x, double y, double z) {
        this(ModEntities.STONE_COFFIN.get(), level);
        this.ownerUuid = owner.getUUID();
        this.setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_LANDED, false);
        this.entityData.define(DATA_STAY_TICKS, 0);
    }

    public boolean isLanded() {
        return this.entityData.get(DATA_LANDED);
    }

    public int getStayTicks() {
        return this.entityData.get(DATA_STAY_TICKS);
    }

    @Override
    public boolean canBeCollidedWith() {
        return true; // Solid obstacle blocking movement & arrows (射線遮断)
    }

    @Override
    public boolean isPickable() {
        return true; // Intercepts projectiles (arrows / healing arrows) cleanly
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide) {
            this.playSound(SoundEvents.STONE_HIT, 0.7F, 0.8F);
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isLanded()) {
            this.fallTicks++;
            this.setDeltaMovement(0, -1.35, 0);
            this.move(MoverType.SELF, this.getDeltaMovement());

            if (this.level().isClientSide && this.fallTicks % 2 == 0) {
                this.level().addParticle(new DustParticleOptions(new Vector3f(0.45F, 0.2F, 0.72F), 1.3F),
                        this.getX() + (this.random.nextDouble() - 0.5) * 1.4,
                        this.getY() + 0.5,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 1.4,
                        0, 0.05, 0);
            }

            if (this.onGround() || this.verticalCollision || this.fallTicks >= MAX_FALL_TICKS) {
                this.entityData.set(DATA_LANDED, true);
                this.setDeltaMovement(Vec3.ZERO);
                if (!this.level().isClientSide) {
                    onImpact();
                }
            }
        } else {
            int stay = getStayTicks() + 1;
            this.entityData.set(DATA_STAY_TICKS, stay);
            this.setDeltaMovement(Vec3.ZERO);

            if (this.level().isClientSide && stay % 8 == 0) {
                this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX() + (this.random.nextDouble() - 0.5) * 1.4,
                        this.getY() + this.random.nextDouble() * 2.1,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 1.4,
                        0, 0.03, 0);
            }

            if (stay >= MAX_STAY_TICKS) {
                if (!this.level().isClientSide) {
                    onCollapseExplode();
                }
                this.discard();
            }
        }
    }

    public boolean isOwnedBy(UUID uuid) {
        return uuid.equals(this.ownerUuid);
    }

    private void onImpact() {
        this.playSound(SoundEvents.ANVIL_LAND, 1.25F, 0.65F);
        this.playSound(SoundEvents.DEEPSLATE_BRICKS_BREAK, 1.3F, 0.7F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.4, this.getZ(), 2, 0.6, 0.2, 0.6, 0.02);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 14, 1.1, 0.2, 1.1, 0.07);
            LivingEntity owner = getOwnerEntity(sl);
            AABB area = this.getBoundingBox().inflate(1.75, 0.9, 1.75);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> ZoeyEntity.canDamageEntity(owner, e));
            for (LivingEntity victim : victims) {
                ModDamageTypes.hurtBypassIFrames(victim, ModDamageTypes.stoneCoffin(sl, this, owner), 36.0F);
                if (!victim.hasEffect(com.zoeyboss.registry.ModEffects.UNDERTAKER_BLESSING.get())) {
                    Vec3 push = victim.position().subtract(this.position());
                    if (push.lengthSqr() < 1e-4) push = new Vec3(1, 0, 0);
                    push = push.normalize().scale(0.85);
                    victim.push(push.x, 0.38, push.z);
                }
            }
        }
    }

    private void onCollapseExplode() {
        this.playSound(SoundEvents.GENERIC_EXPLODE, 0.85F, 1.2F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.0, this.getZ(), 3, 0.7, 0.5, 0.7, 0);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0, this.getZ(), 18, 1.0, 0.7, 1.0, 0.1);
            LivingEntity owner = getOwnerEntity(sl);
            AABB area = this.getBoundingBox().inflate(2.5, 1.2, 2.5);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> ZoeyEntity.canDamageEntity(owner, e));
            for (LivingEntity victim : victims) {
                ModDamageTypes.hurtBypassIFrames(victim, ModDamageTypes.stoneCoffin(sl, this, owner), 22.0F);
            }
        }
    }

    @Nullable
    private LivingEntity getOwnerEntity(ServerLevel sl) {
        if (this.ownerUuid == null) return null;
        Entity e = sl.getEntity(this.ownerUuid);
        return e instanceof LivingEntity le ? le : null;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_LANDED, tag.getBoolean("Landed"));
        this.entityData.set(DATA_STAY_TICKS, tag.getInt("StayTicks"));
        this.fallTicks = tag.getInt("FallTicks");
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Landed", isLanded());
        tag.putInt("StayTicks", getStayTicks());
        tag.putInt("FallTicks", this.fallTicks);
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
