package com.zoeyboss.entity;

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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 蒼い半透明ホログラム残像（アンデッド・ワルツ用）。
 * ターゲットの周囲に複数出現して包囲し、彩硝子弾・鬼火・赤い糸斬撃を一斉放出して消滅する。
 */
public class ZoeyAfterimageEntity extends Entity implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(ZoeyAfterimageEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MAX_LIFE =
            SynchedEntityData.defineId(ZoeyAfterimageEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CASTING =
            SynchedEntityData.defineId(ZoeyAfterimageEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_CAST = RawAnimation.begin().thenPlayAndHold("cast_wisp");
    private static final RawAnimation ANIM_EXPR_POSSESSED = RawAnimation.begin().thenLoop("expression.possessed");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID ownerUuid;
    @Nullable
    private UUID targetUuid;

    public ZoeyAfterimageEntity(EntityType<? extends ZoeyAfterimageEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ZoeyAfterimageEntity(Level level, LivingEntity owner, @Nullable LivingEntity target,
                                double x, double y, double z, int maxLife) {
        this(ModEntities.ZOEY_AFTERIMAGE.get(), level);
        this.ownerUuid = owner.getUUID();
        this.targetUuid = target != null ? target.getUUID() : null;
        this.setPos(x, y, z);
        this.entityData.set(DATA_MAX_LIFE, maxLife);
        if (target != null) {
            faceTarget(target);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_AGE, 0);
        this.entityData.define(DATA_MAX_LIFE, 40);
        this.entityData.define(DATA_CASTING, false);
    }

    public int getCloneAge() {
        return this.entityData.get(DATA_AGE);
    }

    public int getMaxLife() {
        return this.entityData.get(DATA_MAX_LIFE);
    }

    public boolean isCasting() {
        return this.entityData.get(DATA_CASTING);
    }

    public boolean isOwnedBy(UUID uuid) {
        return uuid.equals(this.ownerUuid);
    }

    private void faceTarget(LivingEntity target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yRotO = yaw;
    }

    @Override
    public void tick() {
        super.tick();
        int age = getCloneAge() + 1;
        this.entityData.set(DATA_AGE, age);

        // Gentle ghostly hover
        this.setPos(this.getX(), this.getY() + Math.sin(age * 0.3) * 0.02, this.getZ());

        if (this.level().isClientSide) {
            if (age % 5 == 0) {
                this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX() + (this.random.nextDouble() - 0.5) * 0.6,
                        this.getY() + 0.5 + this.random.nextDouble() * 1.1,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.6,
                        0, 0.03, 0);
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel sl)) return;
        LivingEntity owner = (this.ownerUuid != null && sl.getEntity(this.ownerUuid) instanceof LivingEntity le) ? le : null;
        LivingEntity target = (this.targetUuid != null && sl.getEntity(this.targetUuid) instanceof LivingEntity le && le.isAlive()) ? le : null;

        if (target != null) {
            faceTarget(target);
        }

        if (age == 10 && owner != null && target != null) {
            this.entityData.set(DATA_CASTING, true);
            this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9F, 1.45F);
            Vec3 origin = this.position().add(0, 1.45, 0);
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(origin).normalize();
            // 3 converging stained glass shards
            for (int i = -1; i <= 1; i++) {
                Vec3 vel = aim.yRot((float) Math.toRadians(i * 11.0)).scale(1.38);
                StainedShardProjectileEntity shard = new StainedShardProjectileEntity(sl, owner, vel, (i + 3) % 3, 16.0F);
                shard.setPos(origin.x + vel.x * 0.5, origin.y, origin.z + vel.z * 0.5);
                sl.addFreshEntity(shard);
            }
        } else if (age == 22 && owner != null && target != null) {
            this.playSound(SoundEvents.SOUL_ESCAPE, 1.0F, 1.3F);
            Vec3 origin = this.position().add(0, 1.45, 0);
            // 2 curving homing wisps
            for (int i = 0; i < 2; i++) {
                SoulWispProjectileEntity wisp = new SoulWispProjectileEntity(
                        sl, owner, target, 18.0F, i * 3, i == 0 ? 1.0 : -1.0);
                wisp.setPos(origin.x + (i == 0 ? 0.5 : -0.5), origin.y + 0.3, origin.z);
                sl.addFreshEntity(wisp);
            }
            // 1 crimson thread slash extending past the target
            Vec3 dir = target.position().add(0, 1.0, 0).subtract(origin).normalize();
            Vec3 end = origin.add(dir.scale(15.0));
            CrimsonThreadEntity thread = new CrimsonThreadEntity(sl, owner, origin, end, 14, 34.0F);
            sl.addFreshEntity(thread);
        }

        if (age >= getMaxLife()) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 1.0, this.getZ(), 18, 0.4, 0.7, 0.4, 0.08);
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_AGE, tag.getInt("Age"));
        if (tag.contains("MaxLife")) this.entityData.set(DATA_MAX_LIFE, tag.getInt("MaxLife"));
        this.entityData.set(DATA_CASTING, tag.getBoolean("Casting"));
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.hasUUID("Target")) this.targetUuid = tag.getUUID("Target");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", getCloneAge());
        tag.putInt("MaxLife", getMaxLife());
        tag.putBoolean("Casting", isCasting());
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        if (this.targetUuid != null) tag.putUUID("Target", this.targetUuid);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 2, state ->
                state.setAndContinue(this.isCasting() ? ANIM_CAST : ANIM_IDLE)));
        controllers.add(new AnimationController<>(this, "expression", 0, state ->
                state.setAndContinue(ANIM_EXPR_POSSESSED)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
