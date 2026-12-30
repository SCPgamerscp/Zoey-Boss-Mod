package com.zoeyboss.entity;

import com.zoeyboss.registry.ModDamageTypes;
import com.zoeyboss.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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

import java.util.List;

/**
 * 蒼炎の流星（レクイエム・チャペル v2.0.0用）。
 * 着弾時に半径2.8mへ24ダメージ（無敵時間貫通）の蒼炎爆発。
 */
public class RequiemMeteorEntity extends Projectile {
    private int life = 0;

    public RequiemMeteorEntity(EntityType<? extends RequiemMeteorEntity> type, Level level) {
        super(type, level);
    }

    public RequiemMeteorEntity(Level level, LivingEntity owner, double x, double y, double z, Vec3 velocity) {
        this(ModEntities.REQUIEM_METEOR.get(), level);
        this.setOwner(owner);
        this.setPos(x, y, z);
        this.setDeltaMovement(velocity);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > 100) {
            this.discard();
            return;
        }

        // Throttled trail for 45-meteor Requiem storm
        if (this.level().isClientSide && this.life % 2 == 0) {
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.35,
                    this.getY() + 0.3 + (this.random.nextDouble() - 0.5) * 0.35,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.35,
                    0, 0.04, 0);
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            this.onHit(hit);
            return;
        }
        Vec3 mov = this.getDeltaMovement();
        this.setPos(this.getX() + mov.x, this.getY() + mov.y, this.getZ() + mov.z);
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
            this.playSound(SoundEvents.FIRECHARGE_USE, 0.85F, 0.8F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 14, 1.1, 0.4, 1.1, 0.1);
            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.3, this.getZ(), 1, 0.3, 0.2, 0.3, 0);

            AABB area = new AABB(this.getX() - 2.8, this.getY() - 1.0, this.getZ() - 2.8,
                    this.getX() + 2.8, this.getY() + 2.6, this.getZ() + 2.8);
            List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> ZoeyEntity.canDamageEntity(owner, e));
            for (LivingEntity v : victims) {
                ModDamageTypes.hurtBypassIFrames(v, ModDamageTypes.requiem(sl, this, owner), 24.0F);
            }
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", this.life);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.life = tag.getInt("Life");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
