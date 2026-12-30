package com.zoeyboss.entity;

import com.zoeyboss.registry.ModDamageTypes;
import com.zoeyboss.registry.ModEffects;
import com.zoeyboss.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ボス『朽ちた聖堂の屍姫 ゾーイ（Zoey）』v2.0.0 本体実装。
 * - MobType.UNDEAD（回復の矢・即時回復ポーション防御無視／アンデッド特攻有効）
 * - 最大HP 1600 / 防御力200・防具強度20（バニラ防御計算準拠・防御減少デバフ有効） / 毎秒+30HP直接回復
 * - ホーリー・ブレイク（Smite実ダメージ時5%で10秒スタン＋回復停止＋解除後5秒耐性＋半径40m弾幕全浄化）
 * - 全20種の弾幕攻撃技（既存14種超強化＋新規6種）＋全攻撃無敵フレーム貫通＋第2フェーズ同時重ね掛け弾幕
 * - グレイブ・ホード（上限6体厳守・装備エンチャントLv.20・耐性IV・衝撃吸収X・攻撃力上昇III）
 * - GeckoLib 4 デュアルコントローラー（行動19種＋表情16種）
 */
public class ZoeyEntity extends Monster implements GeoEntity {
    public static final String MINION_TAG = "zoey_grave_horde_minion";
    public static final String MINION_OWNER_PREFIX = "zoey_owner:";
    private static final UUID PHASE2_SPEED_UUID = UUID.fromString("e43d7b3a-2085-4c11-94c8-2f3e8c41b002");

    private static final EntityDataAccessor<Boolean> DATA_PHASE2 =
            SynchedEntityData.defineId(ZoeyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_STUNNED =
            SynchedEntityData.defineId(ZoeyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LAMENTING =
            SynchedEntityData.defineId(ZoeyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RINGING_BELL =
            SynchedEntityData.defineId(ZoeyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_EXPRESSION =
            SynchedEntityData.defineId(ZoeyEntity.class, EntityDataSerializers.STRING);

    // GeckoLib animation definitions (19 body/combat animations + 16 dynamic expressions)
    private static final RawAnimation ANIM_IDLE             = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_WALK             = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ANIM_RUN              = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation ANIM_CRY_LAMENT       = RawAnimation.begin().thenLoop("cry_lament");
    private static final RawAnimation ANIM_STUNNED          = RawAnimation.begin().thenLoop("stunned");
    private static final RawAnimation ANIM_DEATH            = RawAnimation.begin().thenPlayAndHold("death");
    private static final RawAnimation ANIM_ATTACK_WHIP      = RawAnimation.begin().thenPlay("attack_whip");
    private static final RawAnimation ANIM_ATTACK_SNARE     = RawAnimation.begin().thenPlay("attack_snare");
    private static final RawAnimation ANIM_ATTACK_TEMPEST   = RawAnimation.begin().thenPlay("attack_tempest");
    private static final RawAnimation ANIM_CAST_WISP        = RawAnimation.begin().thenPlay("cast_wisp");
    private static final RawAnimation ANIM_CAST_BELL        = RawAnimation.begin().thenPlay("cast_bell");
    private static final RawAnimation ANIM_CAST_REQUIEM     = RawAnimation.begin().thenPlay("cast_requiem");
    private static final RawAnimation ANIM_SCREAM_RAGE      = RawAnimation.begin().thenPlay("scream_rage");
    private static final RawAnimation ANIM_LEAP_AMBUSH      = RawAnimation.begin().thenPlay("leap_ambush");
    private static final RawAnimation ANIM_ESCAPE_RESTITCH  = RawAnimation.begin().thenPlay("escape_restitch");
    private static final RawAnimation ANIM_CAST_NEEDLE_RAIN = RawAnimation.begin().thenPlay("cast_needle_rain");
    private static final RawAnimation ANIM_CAST_SPIRAL      = RawAnimation.begin().thenPlay("cast_spiral");
    private static final RawAnimation ANIM_CAST_LABYRINTH   = RawAnimation.begin().thenPlay("cast_labyrinth");
    private static final RawAnimation ANIM_CAST_CATHEDRAL   = RawAnimation.begin().thenPlay("cast_cathedral");

    private enum Skill {
        NONE(0),
        // Existing 14 supercharged skills
        WHIP(55),             // No.1  バンデージ・ウィップ (3-hit + 20s 魂の腐蝕 + slash needles)
        WISP(95),             // No.2  ウィスプ・バラージ (30 / P2:46 homing wisps)
        SNARE(120),           // No.3  バンデージ・スネア (3-way fan bind + pull)
        HORDE(360),           // No.4  グレイブ・ホード (Lv.20 + Res IV / Abs X / Str III, cap 6)
        TEMPEST(110),         // No.5  ステッチ・テンペスト (P2: 720° 2-hit + 16 shards)
        CRIMSON(140),         // No.6  クリムゾン・ステッチ (P2: 3-chain / <30% 5-chain traps)
        REQUIEM(520),         // No.7  レクイエム・チャペル (P2: 3s chant -> 45 meteors + 3 waves + threads)
        LAMENT(240),          // No.8  ウィッチズ・ラメント (2s sobbing -> counter roar + 16 wisps)
        LAMENT_COUNTER(0),
        LEAP(110),            // No.9  ファントム・リープ (blink strike + 4 needles + 8 shards)
        SHATTER(95),          // No.10 ステンド・シャッター (5 volleys x 18 = 90 shards)
        COFFIN(160),          // No.11 コフィン・ドロップ (10 rapid coffins)
        SIPHON(280),          // No.12 ソウル・サイフォン (P2: 4s tether 12 dmg/s, +24 HP/s)
        BELL(180),            // No.13 デス・ベル (P2: 3D phantom bell + 5 jumpable rings)
        ESCAPE(220),          // No.14 リステッチ・エスケープ (invuln blink + 45 dmg bomb + 8 wisps)
        // Brand new 6 bullet-hell skills
        NEEDLE_RAIN(125),     // No.15 ブラッドニードル・レイン (24 / P2:36 giant diving needles)
        SPIRAL(115),          // No.16 ファントム・スパイラル (60 / P2:80 360° rotating spiral)
        LABYRINTH(130),       // No.17 スレッド・ラビリンス (10 / P2:16 crimson thread lasers)
        CATHEDRAL(140),       // No.18 ステンド・カテドラル (4 gothic portals -> 40 converging shards)
        NOVA_CHAIN(130),      // No.19 ソウル・ノヴァ・チェイン (7 / P2:10 tracking soul pillars)
        WALTZ(170),           // No.20 アンデッド・ワルツ (3 / P2:4 cyan hologram Zoey clones)
        PHASE_ROAR(0);

        final int cooldownTicks;
        Skill(int cooldownTicks) {
            this.cooldownTicks = cooldownTicks;
        }
    }

    private static final class BellWave {
        final double ox, oy, oz;
        final float damage;
        final boolean applySlow;
        final boolean isRequiem;
        double radius = 1.0;
        final Set<UUID> hitEntities = new HashSet<>();

        BellWave(double ox, double oy, double oz, float damage, boolean applySlow, boolean isRequiem) {
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.damage = damage;
            this.applySlow = applySlow;
            this.isRequiem = isRequiem;
        }
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.zoey_boss.zoey_undead_princess"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS
    );

    // Passive / state timers
    private int stunTicks = 0;
    private int stunImmunityTicks = 0;
    private int invulnAbilityTicks = 0;
    private int customDeathTicks = 0;

    // Active skill execution state
    private Skill activeSkill = Skill.NONE;
    private int skillTick = 0;
    private int globalSkillPause = 12;
    private final int[] cooldowns = new int[Skill.values().length];

    // Phase 2 simultaneous background barrage scheduler
    private int bgBarrageTimer = 40;
    private int bgBarragePattern = 0;

    // Recent 3-second damage ring buffer for Restitch Escape (>= 150 dmg in 3s)
    private final float[] recentDamage = new float[60];
    private int recentDamageIdx = 0;

    // Grave Horde summoned minion tracking (strict cap: 6 alive)
    private final List<UUID> activeMinions = new ArrayList<>();

    // Soul Siphon active tether tracking
    @Nullable
    private UUID siphonTargetUuid = null;
    private int siphonTicksRemaining = 0;

    // Expanding ground flame rings (Death Bell & Requiem Chapel shockwaves)
    private final List<BellWave> activeBellWaves = new ArrayList<>();

    // Temporary expression override
    private String overrideExpression = null;
    private int overrideExpressionTicks = 0;

    // Spiral base angle
    private double spiralBaseAngle = 0.0;

    public ZoeyEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 1200;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1600.0D)
                .add(Attributes.ARMOR, 200.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85D)
                .add(Attributes.ATTACK_DAMAGE, 28.0D)
                .add(Attributes.FOLLOW_RANGE, 56.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE2, false);
        this.entityData.define(DATA_STUNNED, false);
        this.entityData.define(DATA_LAMENTING, false);
        this.entityData.define(DATA_RINGING_BELL, false);
        this.entityData.define(DATA_EXPRESSION, "normal");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 20.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Never let player auto-aggro hijack an active Mob Battle target set via stick or retaliation!
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                LivingEntity cur = ZoeyEntity.this.getTarget();
                if (cur != null && cur.isAlive() && canDamageEntity(ZoeyEntity.this, cur)) {
                    return false;
                }
                return super.canUse();
            }
        });
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return super.isAlliedTo(other) || isOwnedMinion(this, other);
    }

    /** オーナーUUID単位で自分の召喚したしもべかどうかを判定（ゾーイ同士の対決でも敵のしもべを攻撃可能） */
    public static boolean isOwnedMinion(@Nullable Entity owner, Entity candidate) {
        if (owner == null) return false;
        return candidate.getTags().contains(MINION_OWNER_PREFIX + owner.getUUID());
    }

    /** 2つのモブが同一のゾーイから召喚された兄弟しもべかどうかを判定 */
    public static boolean isSameZoeyMinion(Entity a, Entity b) {
        for (String tag : a.getTags()) {
            if (tag.startsWith(MINION_OWNER_PREFIX) && b.getTags().contains(tag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * チーム戦 (`isAlliedTo`)・ゾーイ同士対決・クリエイティブ除外を統一判定するモブバトル対応ヘルパー。
     */
    public static boolean canDamageEntity(@Nullable Entity owner, Entity candidate) {
        if (!(candidate instanceof LivingEntity living) || !living.isAlive()) return false;
        if (living instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (owner == null) return true;
        if (living == owner) return false;
        if (isOwnedMinion(owner, living)) return false;
        if (owner.isAlliedTo(living)) return false;
        return true;
    }

    @Override
    public MobType getMobType() {
        return MobType.UNDEAD;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    public boolean isPhase2() {
        return this.entityData.get(DATA_PHASE2);
    }

    public boolean isStunned() {
        return this.entityData.get(DATA_STUNNED);
    }

    public boolean isLamenting() {
        return this.entityData.get(DATA_LAMENTING);
    }

    public boolean isRingingBell() {
        return this.entityData.get(DATA_RINGING_BELL);
    }

    public String getExpressionName() {
        return this.entityData.get(DATA_EXPRESSION);
    }

    private void setExpressionOverride(String expr, int ticks) {
        this.overrideExpression = expr;
        this.overrideExpressionTicks = ticks;
        this.entityData.set(DATA_EXPRESSION, expr);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag tag) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData, tag);
        if (!this.level().isClientSide) {
            broadcastToNearby("message.zoey_boss.summon", ChatFormatting.LIGHT_PURPLE);
        }
        return data;
    }

    private void retaliateAgainst(@Nullable Entity rawAttacker) {
        if (!(rawAttacker instanceof LivingEntity attacker)) return;
        if (!canDamageEntity(this, attacker)) return;

        this.setLastHurtByMob(attacker);
        LivingEntity cur = this.getTarget();
        if (cur == null || !cur.isAlive() || !canDamageEntity(this, cur)) {
            this.setTarget(attacker);
        } else if (cur != attacker && this.distanceToSqr(attacker) < this.distanceToSqr(cur) * 0.75) {
            this.setTarget(attacker);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && this.invulnAbilityTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            retaliateAgainst(source.getEntity());
            return false;
        }

        // Ignore stray friendly fire from Zoey's own minions or teammates
        if (!this.level().isClientSide && source.getEntity() != null && !canDamageEntity(this, source.getEntity())) {
            if (isOwnedMinion(this, source.getEntity()) || this.isAlliedTo(source.getEntity())) {
                return false;
            }
        }

        // Witch's Lament counter trigger on hit (and lock onto attacker immediately!)
        if (!this.level().isClientSide && this.activeSkill == Skill.LAMENT && source.getEntity() instanceof LivingEntity attacker) {
            retaliateAgainst(attacker);
            triggerLamentCounter();
            return false;
        }

        boolean outsideIFrames = this.invulnerableTime <= 10;
        float hpBefore = this.getHealth();
        boolean damaged = super.hurt(source, amount);

        if (damaged && !this.level().isClientSide && this.isAlive()) {
            retaliateAgainst(source.getEntity());

            float actualLoss = Math.max(0.0F, hpBefore - this.getHealth());
            this.recentDamage[this.recentDamageIdx] += actualLoss;

            // Phase 2 trigger at HP < 50%
            if (!isPhase2() && this.getHealth() < this.getMaxHealth() * 0.5F) {
                enterPhase2();
            }

            // Passive 3.2: 『ホーリー・ブレイク』
            // 無敵時間外に Smite 付き攻撃で実ダメージが通った際のみ 5% 発動
            if (outsideIFrames && actualLoss > 0.0F && this.stunTicks <= 0 && this.stunImmunityTicks <= 0 && isSmiteAttack(source)) {
                if (this.random.nextFloat() < 0.05F) {
                    triggerHolyBreak();
                }
            }
        }
        return damaged;
    }

    private boolean isSmiteAttack(DamageSource source) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        if (direct instanceof LivingEntity le) {
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SMITE, le.getMainHandItem()) > 0) {
                return true;
            }
        }
        if (attacker instanceof LivingEntity le) {
            return EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SMITE, le.getMainHandItem()) > 0;
        }
        return false;
    }

    private void triggerHolyBreak() {
        this.stunTicks = 200; // 10 seconds
        this.stunImmunityTicks = 0; // 5s post-stun immunity starts after stun finishes
        this.entityData.set(DATA_STUNNED, true);
        this.entityData.set(DATA_LAMENTING, false);
        this.entityData.set(DATA_RINGING_BELL, false);
        this.bossEvent.setColor(BossEvent.BossBarColor.WHITE);

        // Interrupt all active actions, Requiem chant, Bell waves, and Soul Siphon
        this.activeSkill = Skill.NONE;
        this.skillTick = 0;
        this.activeBellWaves.clear();
        this.clearSiphon();
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);

        this.playSound(SoundEvents.BELL_RESONATE, 2.0F, 1.8F);
        this.playSound(SoundEvents.GLASS_BREAK, 1.7F, 1.4F);

        // Purify & clear ONLY this Zoey's own active projectiles and skill entities within 40m
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.1, this.getZ(),
                    65, 1.4, 1.1, 1.4, 0.18);

            UUID myId = this.getUUID();
            AABB purifyBox = this.getBoundingBox().inflate(40.0);
            List<Entity> ownedDanmaku = sl.getEntitiesOfClass(Entity.class, purifyBox, e ->
                    (e instanceof SoulWispProjectileEntity p1 && p1.getOwner() == this)
                            || (e instanceof StainedShardProjectileEntity p2 && p2.getOwner() == this)
                            || (e instanceof BloodNeedleEntity p3 && p3.getOwner() == this)
                            || (e instanceof RequiemMeteorEntity p4 && p4.getOwner() == this)
                            || (e instanceof CrimsonThreadEntity t && t.isOwnedBy(myId))
                            || (e instanceof SoulPillarEntity sp && sp.isOwnedBy(myId))
                            || (e instanceof ZoeyAfterimageEntity clone && clone.isOwnedBy(myId))
                            || (e instanceof CrimsonStitchZoneEntity z && z.isOwnedBy(myId)));
            for (Entity e : ownedDanmaku) {
                sl.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 0.4, e.getZ(),
                        4, 0.25, 0.25, 0.25, 0.05);
                e.discard();
            }
        }
        broadcastToNearby("message.zoey_boss.stun", ChatFormatting.WHITE);
    }

    private void enterPhase2() {
        this.entityData.set(DATA_PHASE2, true);
        this.invulnAbilityTicks = 30; // 1.5s invulnerability during transition
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(PHASE2_SPEED_UUID) == null) {
            speed.addPermanentModifier(new AttributeModifier(
                    PHASE2_SPEED_UUID, "Zoey Phase 2 Speed", 0.04D, AttributeModifier.Operation.ADDITION));
        }

        this.activeSkill = Skill.PHASE_ROAR;
        this.skillTick = 0;
        this.entityData.set(DATA_LAMENTING, false);
        this.entityData.set(DATA_RINGING_BELL, false);
        this.getNavigation().stop();
        this.triggerAnim("main", "scream_rage");
        this.setExpressionOverride("scream", 34);
        this.bgBarrageTimer = 24;

        this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.5F, 1.35F);
        this.playSound(SoundEvents.BELL_RESONATE, 1.6F, 0.65F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.08F, 0.2F), 1.8F),
                    this.getX(), this.getY() + 1.0, this.getZ(), 55, 1.6, 1.0, 1.6, 0.12);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 1.0, this.getZ(), 50, 1.9, 1.0, 1.9, 0.14);
        }
        broadcastToNearby("message.zoey_boss.phase2", ChatFormatting.RED);
    }

    @Override
    public void aiStep() {
        super.aiStep();

        if (this.level().isClientSide) {
            return;
        }

        // Advance recent 3s damage ring buffer
        this.recentDamageIdx = (this.recentDamageIdx + 1) % this.recentDamage.length;
        this.recentDamage[this.recentDamageIdx] = 0.0F;

        // Tick down timers & cooldowns
        if (this.invulnAbilityTicks > 0) this.invulnAbilityTicks--;
        if (this.globalSkillPause > 0) this.globalSkillPause--;
        for (int i = 0; i < this.cooldowns.length; i++) {
            if (this.cooldowns[i] > 0) this.cooldowns[i]--;
        }
        if (this.overrideExpressionTicks > 0) {
            this.overrideExpressionTicks--;
            if (this.overrideExpressionTicks == 0) {
                this.overrideExpression = null;
            }
        }

        // Update Boss Bar progress
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());

        // Tick active ground flame rings & Soul Siphon tether
        tickBellWaves();
        tickSiphon();
        pruneMinions();

        if (!this.isAlive()) {
            this.clearSiphon();
            return;
        }

        // Handle Stun state (『ホーリー・ブレイク』)
        if (this.stunTicks > 0) {
            this.stunTicks--;
            this.getNavigation().stop();
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            if (this.stunTicks == 0) {
                this.entityData.set(DATA_STUNNED, false);
                this.stunImmunityTicks = 100; // 5s post-stun immunity
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            }
            updateSyncedExpression();
            return;
        } else if (this.stunImmunityTicks > 0) {
            this.stunImmunityTicks--;
        }

        // Passive 3.1: 『エンドレス・ステッチ』 (毎秒+30HP = 1 tickあたり 1.5F 直接回復)
        if (this.getHealth() < this.getMaxHealth()) {
            this.heal(1.5F);
        }
        if (this.tickCount % 20 == 0 && this.level() instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(new Vector3f(0.95F, 0.1F, 0.22F), 1.0F),
                    this.getX(), this.getY() + 1.0, this.getZ(), isPhase2() ? 8 : 4, 0.45, 0.65, 0.45, 0.02);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 0.9, this.getZ(), isPhase2() ? 5 : 2, 0.6, 0.6, 0.6, 0.02);
        }

        // Combat AI & Skill Execution
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || !canDamageEntity(this, target))) {
            this.setTarget(null);
            target = null;
        }

        // Phase 2 simultaneous overlapping background barrage!
        if (isPhase2() && target != null
                && this.activeSkill != Skill.LAMENT
                && this.activeSkill != Skill.REQUIEM
                && this.activeSkill != Skill.PHASE_ROAR) {
            tickPhase2BackgroundBarrage(target);
        }

        if (this.activeSkill != Skill.NONE) {
            tickActiveSkill(target);
        } else if (target != null) {
            tickMovementAndChooseSkill(target);
        }

        updateSyncedExpression();
    }

    /**
     * 第2フェーズ専用：メイン技の実行中にも同時重ね掛けで背景弾幕・赤い糸・蒼炎柱を織り交ぜる。
     */
    private void tickPhase2BackgroundBarrage(LivingEntity target) {
        if (this.bgBarrageTimer > 0) {
            this.bgBarrageTimer--;
            return;
        }
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.bgBarrageTimer = (this.getHealth() < this.getMaxHealth() * 0.30F) ? 34 : 44;

        int mode = this.bgBarragePattern++ % 4;
        switch (mode) {
            case 0 -> {
                // 8-way rotating stained glass shard burst
                Vec3 origin = this.position().add(0, 1.5, 0);
                double base = this.tickCount * 0.18;
                for (int i = 0; i < 8; i++) {
                    double ang = base + Math.PI * 2.0 * i / 8.0;
                    Vec3 vel = new Vec3(Math.cos(ang), 0.02, Math.sin(ang)).normalize().scale(1.25);
                    StainedShardProjectileEntity shard = new StainedShardProjectileEntity(sl, this, vel, i % 3, 18.0F);
                    shard.setPos(origin.x, origin.y, origin.z);
                    sl.addFreshEntity(shard);
                }
            }
            case 1 -> {
                // 3 crisscrossing crimson thread laser telegraphs around target
                spawnCrimsonThreadWeb(target, 3, 34.0F);
            }
            case 2 -> {
                // 2 tracking soul-flame pillars under target
                for (int i = 0; i < 2; i++) {
                    double ox = (i == 0) ? 0.0 : (this.random.nextDouble() - 0.5) * 6.0;
                    double oz = (i == 0) ? 0.0 : (this.random.nextDouble() - 0.5) * 6.0;
                    SoulPillarEntity pillar = new SoulPillarEntity(sl, this,
                            target.getX() + ox, target.getY(), target.getZ() + oz, 2.0F, 14 + i * 4, 28.0F);
                    sl.addFreshEntity(pillar);
                }
            }
            case 3 -> {
                // 6 hovering blood needles overhead
                for (int i = 0; i < 6; i++) {
                    double ang = Math.PI * 2.0 * i / 6.0;
                    BloodNeedleEntity needle = new BloodNeedleEntity(sl, this, target,
                            target.getX() + Math.cos(ang) * 4.5,
                            target.getY() + 7.5 + (i % 2) * 1.5,
                            target.getZ() + Math.sin(ang) * 4.5,
                            24.0F, 10 + i * 2);
                    sl.addFreshEntity(needle);
                }
            }
        }
    }

    private void updateSyncedExpression() {
        String desired;
        if (!this.isAlive()) {
            desired = "blink";
        } else if (isStunned()) {
            desired = "stunned";
        } else if (isLamenting()) {
            desired = "cry";
        } else if (this.overrideExpression != null) {
            desired = this.overrideExpression;
        } else if (isPhase2()) {
            desired = "possessed";
        } else {
            desired = "normal";
        }
        if (!desired.equals(this.entityData.get(DATA_EXPRESSION))) {
            this.entityData.set(DATA_EXPRESSION, desired);
        }
    }

    private float getRecent3SecDamage() {
        float sum = 0.0F;
        for (float f : this.recentDamage) sum += f;
        return sum;
    }

    private void tickMovementAndChooseSkill(LivingEntity target) {
        double dist = this.distanceTo(target);
        this.getLookControl().setLookAt(target, 35.0F, 35.0F);

        if (dist > 3.2) {
            this.getNavigation().moveTo(target, 1.05D);
        } else {
            this.getNavigation().stop();
        }

        if (this.globalSkillPause > 0) {
            return;
        }

        // Emergency escape on >= 150 dmg in 3s or cornered
        if (isReady(Skill.ESCAPE) && (getRecent3SecDamage() >= 150.0F || (this.horizontalCollision && dist < 5.0))) {
            startSkill(Skill.ESCAPE);
            return;
        }

        // High-priority signature skills
        if (isPhase2() && isReady(Skill.REQUIEM) && dist <= 32.0 && this.random.nextFloat() < 0.32F) {
            startSkill(Skill.REQUIEM);
            return;
        }
        if (isReady(Skill.HORDE) && this.activeMinions.size() <= 2 && this.random.nextFloat() < 0.30F) {
            startSkill(Skill.HORDE);
            return;
        }
        if (isReady(Skill.LAMENT) && dist <= 11.0 && this.random.nextFloat() < 0.11F) {
            startSkill(Skill.LAMENT);
            return;
        }

        // Distance-prioritized 20-skill bullet-hell pools
        List<Skill> pool = new ArrayList<>();
        if (dist <= 6.5) {
            if (isReady(Skill.WHIP)) pool.add(Skill.WHIP);
            if (isPhase2() && isReady(Skill.TEMPEST)) pool.add(Skill.TEMPEST);
            if (isReady(Skill.SPIRAL)) pool.add(Skill.SPIRAL);
            if (isReady(Skill.SHATTER)) pool.add(Skill.SHATTER);
            if (isReady(Skill.LABYRINTH)) pool.add(Skill.LABYRINTH);
            if (isPhase2() && isReady(Skill.SIPHON) && this.siphonTicksRemaining <= 0) pool.add(Skill.SIPHON);
            if (isPhase2() && isReady(Skill.BELL)) pool.add(Skill.BELL);
            if (isReady(Skill.WALTZ)) pool.add(Skill.WALTZ);
        } else if (dist <= 16.0) {
            if (isReady(Skill.SHATTER)) pool.add(Skill.SHATTER);
            if (isReady(Skill.WISP)) pool.add(Skill.WISP);
            if (isReady(Skill.NEEDLE_RAIN)) pool.add(Skill.NEEDLE_RAIN);
            if (isReady(Skill.SPIRAL)) pool.add(Skill.SPIRAL);
            if (isReady(Skill.LABYRINTH)) pool.add(Skill.LABYRINTH);
            if (isReady(Skill.CATHEDRAL)) pool.add(Skill.CATHEDRAL);
            if (isReady(Skill.NOVA_CHAIN)) pool.add(Skill.NOVA_CHAIN);
            if (isReady(Skill.WALTZ)) pool.add(Skill.WALTZ);
            if (isReady(Skill.SNARE)) pool.add(Skill.SNARE);
            if (isReady(Skill.COFFIN)) pool.add(Skill.COFFIN);
            if (isPhase2() && isReady(Skill.BELL)) pool.add(Skill.BELL);
            if (isPhase2() && isReady(Skill.CRIMSON)) pool.add(Skill.CRIMSON);
            if (isPhase2() && isReady(Skill.SIPHON) && dist <= 12.0 && this.siphonTicksRemaining <= 0) pool.add(Skill.SIPHON);
        } else if (dist <= 48.0) {
            if (isReady(Skill.LEAP) && dist <= 32.0) pool.add(Skill.LEAP);
            if (isReady(Skill.NEEDLE_RAIN)) pool.add(Skill.NEEDLE_RAIN);
            if (isReady(Skill.CATHEDRAL)) pool.add(Skill.CATHEDRAL);
            if (isReady(Skill.NOVA_CHAIN)) pool.add(Skill.NOVA_CHAIN);
            if (isReady(Skill.WALTZ)) pool.add(Skill.WALTZ);
            if (isReady(Skill.LABYRINTH)) pool.add(Skill.LABYRINTH);
            if (isReady(Skill.COFFIN) && dist <= 36.0) pool.add(Skill.COFFIN);
            if (isReady(Skill.WISP)) pool.add(Skill.WISP);
            if (isReady(Skill.SHATTER)) pool.add(Skill.SHATTER);
            if (isPhase2() && isReady(Skill.CRIMSON) && dist <= 36.0) pool.add(Skill.CRIMSON);
            if (isReady(Skill.SNARE) && dist <= 22.0) pool.add(Skill.SNARE);
        }

        if (!pool.isEmpty()) {
            Skill chosen = pool.get(this.random.nextInt(pool.size()));
            startSkill(chosen);
        }
    }

    private boolean isReady(Skill s) {
        return this.cooldowns[s.ordinal()] <= 0;
    }

    private void startSkill(Skill skill) {
        this.activeSkill = skill;
        this.skillTick = 0;
        if (skill.cooldownTicks > 0) {
            // Faster cooldown rotation in Phase 2
            this.cooldowns[skill.ordinal()] = isPhase2()
                    ? Math.max(24, (int) (skill.cooldownTicks * 0.78F))
                    : skill.cooldownTicks;
        }
        this.getNavigation().stop();

        switch (skill) {
            case WHIP -> {
                this.triggerAnim("main", "attack_whip");
                this.setExpressionOverride("angry", 24);
            }
            case WISP, CRIMSON, SHATTER, COFFIN, NOVA_CHAIN -> {
                this.triggerAnim("main", "cast_wisp");
                this.setExpressionOverride(isPhase2() ? "possessed" : "angry", 26);
            }
            case SNARE, HORDE, SIPHON -> {
                this.triggerAnim("main", "attack_snare");
                this.setExpressionOverride(isPhase2() ? "possessed" : "angry", 22);
            }
            case TEMPEST -> {
                this.triggerAnim("main", "attack_tempest");
                this.setExpressionOverride("crazy", 26);
            }
            case REQUIEM -> {
                this.triggerAnim("main", "cast_requiem");
                this.setExpressionOverride("scream", 76);
                this.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.5F, 0.75F);
            }
            case LAMENT -> {
                this.entityData.set(DATA_LAMENTING, true);
                this.playSound(SoundEvents.GHAST_AMBIENT, 1.1F, 1.5F);
            }
            case LEAP -> {
                this.triggerAnim("main", "leap_ambush");
                this.setExpressionOverride("crazy", 22);
            }
            case BELL -> {
                this.entityData.set(DATA_RINGING_BELL, true);
                this.triggerAnim("main", "cast_bell");
                this.setExpressionOverride("possessed", 48);
            }
            case ESCAPE -> {
                this.triggerAnim("main", "escape_restitch");
                this.setExpressionOverride("surprised", 16);
                this.invulnAbilityTicks = 10; // 0.5s invulnerability
            }
            case NEEDLE_RAIN -> {
                this.triggerAnim("main", "cast_needle_rain");
                this.setExpressionOverride("crazy", 28);
                this.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.4F, 1.25F);
            }
            case SPIRAL -> {
                this.spiralBaseAngle = this.random.nextDouble() * Math.PI * 2.0;
                this.triggerAnim("main", "cast_spiral");
                this.setExpressionOverride("possessed", 30);
                this.playSound(SoundEvents.SOUL_ESCAPE, 1.4F, 1.4F);
            }
            case LABYRINTH -> {
                this.triggerAnim("main", "cast_labyrinth");
                this.setExpressionOverride("crazy", 28);
                this.playSound(SoundEvents.TRIDENT_THUNDER, 0.9F, 1.8F);
            }
            case CATHEDRAL, WALTZ -> {
                this.triggerAnim("main", "cast_cathedral");
                this.setExpressionOverride(skill == Skill.WALTZ ? "smirk" : "possessed", 28);
                this.playSound(SoundEvents.BELL_RESONATE, 1.4F, 1.25F);
            }
            default -> {}
        }
    }

    private void endSkill(int basePauseTicks) {
        this.activeSkill = Skill.NONE;
        this.skillTick = 0;
        this.entityData.set(DATA_LAMENTING, false);
        this.entityData.set(DATA_RINGING_BELL, false);
        // Ultra high-tempo bullet-hell pacing: 2-6 ticks pause (even tighter in Phase 2)
        int pause = isPhase2() ? Math.max(2, basePauseTicks - 2) : basePauseTicks;
        this.globalSkillPause = pause;
    }

    private void tickActiveSkill(@Nullable LivingEntity target) {
        this.skillTick++;
        if (target != null && this.activeSkill != Skill.LAMENT && this.activeSkill != Skill.PHASE_ROAR) {
            this.getLookControl().setLookAt(target, 45.0F, 45.0F);
        }

        switch (this.activeSkill) {
            case PHASE_ROAR -> {
                if (this.skillTick >= 28) endSkill(4);
            }
            // No.1 バンデージ・ウィップ: fast 3-hit combo (28 dmg x 3) + 20s 魂の腐蝕 + red slash arcs
            case WHIP -> {
                if (this.skillTick == 6 || this.skillTick == 12 || this.skillTick == 18) {
                    performWhipSweep(this.skillTick == 18, target);
                }
                if (this.skillTick >= 22) endSkill(4);
            }
            // No.2 ウィスプ・バラージ: 30 wisps (P1) / 46 wisps (P2) curving homing barrage
            case WISP -> {
                if (target != null && (this.skillTick == 8 || this.skillTick == 13 || this.skillTick == 18)) {
                    int waveIdx = (this.skillTick - 8) / 5;
                    int count = isPhase2() ? (waveIdx == 0 ? 16 : 15) : 10; // 30 in P1, 46 in P2!
                    launchWispWave(target, count, waveIdx);
                }
                if (this.skillTick >= 24) endSkill(5);
            }
            // No.3 バンデージ・スネア: 3-way fan ground bandage burst (20 dmg + 3s 包帯の呪縛 + pull)
            case SNARE -> {
                if (this.skillTick == 9 && target != null) {
                    performBandageSnareFan(target);
                }
                if (this.skillTick >= 20) endSkill(4);
            }
            // No.4 グレイブ・ホード: 3-5 Lv.20 + Res IV / Abs X / Str III minions (strict cap 6) + 22 dmg burst
            case HORDE -> {
                if (this.skillTick == 10) {
                    summonGraveHorde();
                }
                if (this.skillTick >= 20) endSkill(6);
            }
            // No.5 ステッチ・テンペスト (P2): 720° spin (38 dmg x 2) + heavy knockback + 16 radial shards
            case TEMPEST -> {
                if (this.skillTick == 8 || this.skillTick == 16) {
                    performStitchTempest(this.skillTick == 8);
                }
                if (this.skillTick >= 24) endSkill(4);
            }
            // No.6 クリムゾン・ステッチ (P2): 3-chain (5-chain below 30% HP) delayed traps (48 dmg + 8s 縫合の呪い)
            case CRIMSON -> {
                int maxChains = (this.getHealth() < this.getMaxHealth() * 0.30F) ? 5 : 3;
                if (target != null && this.skillTick >= 8 && (this.skillTick - 8) % 4 == 0) {
                    int idx = (this.skillTick - 8) / 4;
                    if (idx < maxChains) {
                        spawnCrimsonStitch(target, idx);
                    }
                }
                if (this.skillTick >= 8 + maxChains * 4 + 4) endSkill(5);
            }
            // No.7 レクイエム・チャペル (P2): 3s immobile chant -> 45 meteors + 3 waves + crossing threads
            case REQUIEM -> {
                this.getNavigation().stop();
                this.setDeltaMovement(0, 0, 0);
                if (this.level() instanceof ServerLevel sl && this.skillTick <= 60) {
                    if (this.skillTick % 4 == 0) {
                        double ang = this.skillTick * 0.45;
                        for (int i = 0; i < 4; i++) {
                            double a = ang + i * Math.PI * 0.5;
                            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                                    this.getX() + Math.cos(a) * 3.4, this.getY() + 1.5 + Math.sin(ang) * 0.6,
                                    this.getZ() + Math.sin(a) * 3.4, 2, 0.1, 0.1, 0.1, 0.02);
                        }
                    }
                    if (this.skillTick == 10) {
                        for (Player p : sl.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(32.0))) {
                            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 65, 0, false, false));
                        }
                    }
                }
                if (this.skillTick == 60) {
                    releaseRequiemCore(target);
                } else if (this.skillTick == 66) {
                    spawnRequiemMeteorWave(target, 15);
                    this.activeBellWaves.add(new BellWave(this.getX(), this.getY(), this.getZ(), 55.0F, false, true));
                } else if (this.skillTick == 72) {
                    spawnRequiemMeteorWave(target, 15);
                    this.activeBellWaves.add(new BellWave(this.getX(), this.getY(), this.getZ(), 55.0F, false, true));
                }
                if (this.skillTick >= 78) endSkill(6);
            }
            // No.8 ウィッチズ・ラメント: 2s sobbing -> counter roar if hit or hostile target (player or mob!) <= 4.2m
            case LAMENT -> {
                this.getNavigation().stop();
                if (this.level() instanceof ServerLevel sl) {
                    if (this.skillTick % 8 == 0) {
                        sl.sendParticles(ParticleTypes.FALLING_WATER, this.getX(), this.getY() + 1.1, this.getZ(),
                                4, 0.3, 0.2, 0.3, 0.02);
                    }
                    List<LivingEntity> close = getHostileTargetsIn(sl, this.getBoundingBox().inflate(4.2));
                    if (!close.isEmpty()) {
                        triggerLamentCounter();
                        return;
                    }
                }
                if (this.skillTick >= 40) {
                    endSkill(5);
                }
            }
            case LAMENT_COUNTER -> {
                if (this.skillTick == 7) {
                    releaseLamentRoar();
                }
                if (this.skillTick >= 24) endSkill(5);
            }
            // No.9 ファントム・リープ: ambush blink + 36 dmg strike + 4 needles + 8 radial shards
            case LEAP -> {
                if (this.skillTick == 6 && target != null) {
                    performPhantomLeap(target);
                }
                if (this.skillTick == 13) {
                    performLeapStrike();
                }
                if (this.skillTick >= 20) endSkill(4);
            }
            // No.10 ステンド・シャッター: 5 rapid volleys x 18 shards = 90 shards total!
            case SHATTER -> {
                if (target != null && (this.skillTick == 6 || this.skillTick == 10
                        || this.skillTick == 14 || this.skillTick == 18 || this.skillTick == 22)) {
                    int volley = (this.skillTick - 6) / 4;
                    fireStainedShatterVolley(target, volley);
                }
                if (this.skillTick >= 26) endSkill(4);
            }
            // No.11 コフィン・ドロップ: 10 rapid falling stone coffins (2 every 3 ticks)
            case COFFIN -> {
                if (target != null && this.skillTick >= 6 && this.skillTick <= 18 && (this.skillTick - 6) % 3 == 0) {
                    int wave = (this.skillTick - 6) / 3;
                    dropStoneCoffinPair(target, wave);
                }
                if (this.skillTick >= 24) endSkill(5);
            }
            // No.12 ソウル・サイフォン (P2): 4s crimson thread tether (12 dmg/s, heals Zoey +24 HP/s)
            case SIPHON -> {
                if (this.skillTick == 8 && target != null && this.distanceTo(target) <= 12.0) {
                    this.siphonTargetUuid = target.getUUID();
                    this.siphonTicksRemaining = 80; // 4 seconds
                    this.playSound(SoundEvents.SOUL_ESCAPE, 1.4F, 0.7F);
                }
                if (this.skillTick >= 18) endSkill(4);
            }
            // No.13 デス・ベル (P2): 3D phantom bell overhead + 5 expanding jumpable ground rings
            case BELL -> {
                if (this.skillTick == 8 || this.skillTick == 16 || this.skillTick == 24
                        || this.skillTick == 32 || this.skillTick == 40) {
                    spawnBellWave();
                }
                if (this.skillTick >= 46) endSkill(5);
            }
            // No.14 リステッチ・エスケープ: 0.5s invuln blink 8m back + 45 dmg bomb (bursts 8 wisps)
            case ESCAPE -> {
                if (this.skillTick == 5) {
                    performRestitchEscape(target);
                }
                if (this.skillTick >= 14) endSkill(4);
            }
            // No.15 ブラッドニードル・レイン: 24 (P2: 36) giant hovering & diving crimson sewing needles
            case NEEDLE_RAIN -> {
                if (target != null && this.skillTick >= 6 && this.skillTick <= 21 && (this.skillTick - 6) % 3 == 0) {
                    int wave = (this.skillTick - 6) / 3; // 6 waves: 4 each = 24 (P1) / 6 each = 36 (P2)
                    spawnBloodNeedleWave(target, isPhase2() ? 6 : 4, wave);
                }
                if (this.skillTick >= 26) endSkill(5);
            }
            // No.16 ファントム・スパイラル: 360° 3-arm (P2: 4-arm) rotating spiral (60 / P2: 80 bullets)
            case SPIRAL -> {
                if (this.skillTick >= 6 && this.skillTick <= 25) {
                    fireSpiralStep(this.skillTick - 6);
                }
                if (this.skillTick >= 29) endSkill(4);
            }
            // No.17 スレッド・ラビリンス: 10 (P2: 16) 3D crimson laser thread lines crisscrossing target
            case LABYRINTH -> {
                if (target != null && (this.skillTick == 8 || this.skillTick == 15)) {
                    int batch = isPhase2() ? 8 : 5; // 5+5 = 10 (P1), 8+8 = 16 (P2)
                    spawnCrimsonThreadWeb(target, batch, 38.0F);
                }
                if (this.skillTick >= 24) endSkill(5);
            }
            // No.18 ステンド・カテドラル: 4 gothic magic circles surround player -> 40 converging shards
            case CATHEDRAL -> {
                if (this.skillTick == 10 && target != null) {
                    spawnStainedCathedral(target);
                }
                if (this.skillTick >= 22) endSkill(5);
            }
            // No.19 ソウル・ノヴァ・チェイン: 7 (P2: 10) sequential tracking soul-flame pillars
            case NOVA_CHAIN -> {
                int maxPillars = isPhase2() ? 10 : 7;
                if (target != null && this.skillTick >= 6 && (this.skillTick - 6) % 3 == 0) {
                    int idx = (this.skillTick - 6) / 3;
                    if (idx < maxPillars) {
                        spawnTrackingSoulPillar(target, idx);
                    }
                }
                if (this.skillTick >= 6 + maxPillars * 3 + 3) endSkill(5);
            }
            // No.20 アンデッド・ワルツ: 3 (P2: 4) cyan hologram clones surround player & fire synchronized volleys
            case WALTZ -> {
                if (this.skillTick == 10 && target != null) {
                    performUndeadWaltz(target);
                }
                if (this.skillTick >= 24) endSkill(5);
            }
            default -> endSkill(4);
        }
    }

    // ==================== Skill Implementations (No.1 - No.20) ====================

    /** No.1 バンデージ・ウィップ: 3連高速薙ぎ払い (28×3) + 20秒『魂の腐蝕』+ 斬撃飛針 */
    private void performWhipSweep(boolean finalSlash, @Nullable LivingEntity target) {
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.35F, finalSlash ? 0.72F : 0.95F);
        if (!(this.level() instanceof ServerLevel sl)) return;

        Vec3 look = this.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0, look.z);
        if (flatLook.lengthSqr() < 1e-4) flatLook = new Vec3(0, 0, 1);
        flatLook = flatLook.normalize();

        for (int i = -4; i <= 4; i++) {
            double ang = Math.toRadians(i * 15.0);
            Vec3 dir = flatLook.yRot((float) ang).scale(4.6);
            sl.sendParticles(new DustParticleOptions(new Vector3f(0.98F, 0.10F, 0.22F), 1.4F),
                    this.getX() + dir.x, this.getY() + 1.1, this.getZ() + dir.z, 2, 0.18, 0.18, 0.18, 0.02);
        }

        AABB area = this.getBoundingBox().inflate(6.4, 1.6, 6.4);
        for (LivingEntity e : getHostileTargetsIn(sl, area)) {
            Vec3 toE = e.position().subtract(this.position());
            Vec3 flatTo = new Vec3(toE.x, 0, toE.z);
            if (flatTo.length() <= 6.5 && (flatTo.lengthSqr() < 1.0 || flatTo.normalize().dot(flatLook) > 0.1)) {
                ModDamageTypes.hurtBypassIFrames(e, ModDamageTypes.danmaku(sl, this, this), 28.0F);
                e.addEffect(new MobEffectInstance(ModEffects.SOUL_CORROSION.get(), 400, 0)); // 20s = 300 dmg!
            }
        }

        // Launch 3 crimson slash needles forward on the 3rd combo hit
        if (finalSlash) {
            Vec3 origin = this.position().add(0, 1.3, 0);
            Vec3 aim = (target != null)
                    ? target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin).normalize()
                    : flatLook;
            for (int k = -1; k <= 1; k++) {
                Vec3 vel = aim.yRot((float) Math.toRadians(k * 16.0)).scale(1.45);
                BloodNeedleEntity slashNeedle = new BloodNeedleEntity(sl, this,
                        origin.x + vel.x * 0.5, origin.y, origin.z + vel.z * 0.5, vel, 24.0F);
                sl.addFreshEntity(slashNeedle);
            }
        }
    }

    /** No.2 ウィスプ・バラージ: 30発(P1) / 46発(P2) のカーブ追尾鬼火弾幕 */
    private void launchWispWave(LivingEntity target, int count, int waveIdx) {
        this.playSound(SoundEvents.BLAZE_SHOOT, 1.15F, 1.25F + waveIdx * 0.1F);
        double ringRadius = 1.9 + waveIdx * 0.55;
        double baseAng = waveIdx * 0.42;
        for (int i = 0; i < count; i++) {
            double ang = baseAng + (Math.PI * 2.0 * i / count);
            double sx = this.getX() + Math.cos(ang) * ringRadius;
            double sy = this.getY() + 1.45 + (i % 3) * 0.42;
            double sz = this.getZ() + Math.sin(ang) * ringRadius;
            double curve = (i % 2 == 0) ? 1.0 : -1.0;
            SoulWispProjectileEntity wisp = new SoulWispProjectileEntity(
                    this.level(), this, target, 18.0F, (i % 6) * 2, curve);
            wisp.setPos(sx, sy, sz);
            this.level().addFreshEntity(wisp);
        }
    }

    /** No.3 バンデージ・スネア: 3方向扇状の地面包帯拘束 (20 dmg + 3s 包帯の呪縛 + 引き寄せ) */
    private void performBandageSnareFan(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.FISHING_BOBBER_THROW, 1.4F, 0.7F);
        Vec3 start = this.position().add(0, 0.4, 0);
        Vec3 baseDir = target.position().add(0, 0.4, 0).subtract(start);
        double dist = Math.min(20.0, Math.max(8.0, baseDir.length() + 2.0));
        Vec3 baseNorm = baseDir.lengthSqr() > 1e-4 ? baseDir.normalize() : this.getLookAngle().normalize();

        Set<UUID> hit = new HashSet<>();
        for (int fan = -1; fan <= 1; fan++) {
            Vec3 step = baseNorm.yRot((float) Math.toRadians(fan * 22.0));
            for (double d = 1.0; d <= dist; d += 0.85) {
                Vec3 p = start.add(step.scale(d));
                sl.sendParticles(new DustParticleOptions(new Vector3f(0.90F, 0.84F, 0.68F), 1.45F),
                        p.x, p.y, p.z, 2, 0.15, 0.1, 0.15, 0.01);
                AABB box = new AABB(p.x - 1.2, p.y - 0.8, p.z - 1.2, p.x + 1.2, p.y + 1.5, p.z + 1.2);
                for (LivingEntity e : getHostileTargetsIn(sl, box)) {
                    if (hit.add(e.getUUID())) {
                        ModDamageTypes.hurtBypassIFrames(e, ModDamageTypes.danmaku(sl, this, this), 20.0F);
                        e.addEffect(new MobEffectInstance(ModEffects.BANDAGE_BIND.get(), 60, 0)); // 3s bind
                        if (!e.hasEffect(ModEffects.UNDERTAKER_BLESSING.get())) {
                            Vec3 pull = this.position().subtract(e.position());
                            if (pull.lengthSqr() > 1e-4) {
                                pull = pull.normalize().scale(1.1);
                                e.setDeltaMovement(pull.x, 0.28, pull.z);
                                e.hurtMarked = true;
                            }
                        }
                    }
                }
            }
        }
    }

    /** No.4 グレイブ・ホード: Lv.20エンチャント＋耐性IV・衝撃吸収X・攻撃力上昇IIIの精鋭しもべ召喚（上限6体厳守） */
    private void summonGraveHorde() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        pruneMinions();
        int room = 6 - this.activeMinions.size(); // Strict cap: max 6 alive
        if (room <= 0) return;

        int toSpawn = Math.min(room, 3 + this.random.nextInt(3)); // 3-5
        this.playSound(SoundEvents.WITHER_SPAWN, 0.85F, 1.4F);

        for (int i = 0; i < toSpawn; i++) {
            double ang = (Math.PI * 2.0 * i / toSpawn) + this.random.nextDouble() * 0.5;
            double sx = this.getX() + Math.cos(ang) * (3.5 + this.random.nextDouble() * 3.5);
            double sz = this.getZ() + Math.sin(ang) * (3.5 + this.random.nextDouble() * 3.5);
            double sy = this.getY();

            Monster minion = this.random.nextBoolean()
                    ? EntityType.ZOMBIE.create(sl)
                    : EntityType.SKELETON.create(sl);
            if (minion == null) continue;

            minion.moveTo(sx, sy, sz, this.random.nextFloat() * 360.0F, 0.0F);
            minion.addTag(MINION_TAG);
            minion.addTag(MINION_OWNER_PREFIX + this.getUUID());
            minion.setCustomName(Component.translatable("entity.zoey_boss.grave_minion"));

            // Inherit Zoey's Mob Battle scoreboard team so minions respect allies!
            if (this.getTeam() instanceof PlayerTeam team) {
                sl.getScoreboard().addPlayerToTeam(minion.getStringUUID(), team);
            }

            // Enchant weapon to Lv.20
            if (minion instanceof Skeleton) {
                ItemStack bow = new ItemStack(Items.BOW);
                bow.enchant(Enchantments.POWER_ARROWS, 20);
                bow.enchant(Enchantments.PUNCH_ARROWS, 2);
                minion.setItemSlot(EquipmentSlot.MAINHAND, bow);
            } else {
                ItemStack sword = new ItemStack(Items.IRON_SWORD);
                sword.enchant(Enchantments.SHARPNESS, 20);
                sword.enchant(Enchantments.FIRE_ASPECT, 2);
                minion.setItemSlot(EquipmentSlot.MAINHAND, sword);
            }

            // Full armor enchanted to Protection Lv.20
            ItemStack helm = new ItemStack(Items.IRON_HELMET);
            helm.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 20);
            ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
            chest.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 20);
            ItemStack legs = new ItemStack(Items.IRON_LEGGINGS);
            legs.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 20);
            ItemStack boots = new ItemStack(Items.IRON_BOOTS);
            boots.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 20);

            minion.setItemSlot(EquipmentSlot.HEAD, helm);
            minion.setItemSlot(EquipmentSlot.CHEST, chest);
            minion.setItemSlot(EquipmentSlot.LEGS, legs);
            minion.setItemSlot(EquipmentSlot.FEET, boots);

            // Prevent players from farming Lv.20 gear drops
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                minion.setDropChance(slot, 0.0F);
            }

            // User-requested buffs: 耐性IV(amp=3), 衝撃吸収X(amp=9), 攻撃力上昇III(amp=2), 火炎耐性
            minion.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 12000, 3, false, true));
            minion.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 12000, 9, false, true));
            minion.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 12000, 2, false, true));
            minion.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 12000, 0, false, false));

            if (this.getTarget() != null && canDamageEntity(this, this.getTarget())) {
                minion.setTarget(this.getTarget());
            }
            sl.addFreshEntity(minion);
            this.activeMinions.add(minion.getUUID());

            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sx, sy + 0.8, sz, 18, 0.4, 0.8, 0.4, 0.06);
            AABB burst = new AABB(sx - 1.7, sy - 0.5, sz - 1.7, sx + 1.7, sy + 2.2, sz + 1.7);
            for (LivingEntity e : getHostileTargetsIn(sl, burst)) {
                ModDamageTypes.hurtBypassIFrames(e, ModDamageTypes.danmaku(sl, this, this), 22.0F);
            }
        }
    }

    private void pruneMinions() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        LivingEntity zoeyTarget = this.getTarget();
        boolean syncNow = (this.tickCount % 10 == 0);
        Iterator<UUID> it = this.activeMinions.iterator();
        while (it.hasNext()) {
            Entity e = sl.getEntity(it.next());
            if (!(e instanceof Monster minion) || !minion.isAlive()) {
                it.remove();
                continue;
            }
            if (syncNow) {
                // Keep minion aligned with Zoey's scoreboard team and current Mob Battle target
                if (this.getTeam() instanceof PlayerTeam team && minion.getTeam() != team) {
                    sl.getScoreboard().addPlayerToTeam(minion.getStringUUID(), team);
                }
                LivingEntity mTarget = minion.getTarget();
                if (mTarget != null && !canDamageEntity(this, mTarget)) {
                    minion.setTarget(null);
                    mTarget = null;
                }
                if (zoeyTarget != null && canDamageEntity(this, zoeyTarget)
                        && (mTarget == null || !mTarget.isAlive())) {
                    minion.setTarget(zoeyTarget);
                }
            }
        }
    }

    /** No.5 ステッチ・テンペスト (P2): 720°高速回転2連撃(38×2) + 強烈ノックバック + 全方位16発彩硝子弾 */
    private void performStitchTempest(boolean emitShards) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.55F, 0.7F);
        for (int i = 0; i < 20; i++) {
            double ang = Math.PI * 2.0 * i / 20.0;
            sl.sendParticles(new DustParticleOptions(new Vector3f(0.95F, 0.14F, 0.25F), 1.5F),
                    this.getX() + Math.cos(ang) * 5.8, this.getY() + 1.1, this.getZ() + Math.sin(ang) * 5.8,
                    1, 0.2, 0.15, 0.2, 0.04);
        }

        AABB area = this.getBoundingBox().inflate(7.5, 1.6, 7.5);
        for (LivingEntity e : getHostileTargetsIn(sl, area)) {
            if (this.distanceTo(e) <= 7.6) {
                ModDamageTypes.hurtBypassIFrames(e, ModDamageTypes.danmaku(sl, this, this), 38.0F);
                if (!e.hasEffect(ModEffects.UNDERTAKER_BLESSING.get())) {
                    Vec3 push = e.position().subtract(this.position());
                    Vec3 flat = new Vec3(push.x, 0, push.z);
                    if (flat.lengthSqr() < 1e-4) flat = new Vec3(1, 0, 0);
                    flat = flat.normalize().scale(2.35);
                    e.setDeltaMovement(flat.x, 0.58, flat.z);
                    e.hurtMarked = true;
                }
            }
        }

        if (emitShards) {
            Vec3 origin = this.position().add(0, 1.35, 0);
            for (int i = 0; i < 16; i++) {
                double ang = Math.PI * 2.0 * i / 16.0;
                Vec3 vel = new Vec3(Math.cos(ang), 0.02, Math.sin(ang)).normalize().scale(1.32);
                StainedShardProjectileEntity shard = new StainedShardProjectileEntity(sl, this, vel, i % 3, 18.0F);
                shard.setPos(origin.x, origin.y, origin.z);
                sl.addFreshEntity(shard);
            }
        }
    }

    /** No.6 クリムゾン・ステッチ (P2): 3連(HP30%未満で5連) 遅延魔法陣 (48 dmg + 8s 縫合の呪い) */
    private void spawnCrimsonStitch(LivingEntity target, int chainIdx) {
        this.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.2F, 0.85F + chainIdx * 0.08F);
        Vec3 lead = target.getDeltaMovement().scale(chainIdx * 2.5);
        CrimsonStitchZoneEntity zone = new CrimsonStitchZoneEntity(
                this.level(), this,
                target.getX() + lead.x, target.getY(), target.getZ() + lead.z, 0);
        this.level().addFreshEntity(zone);
    }

    /** No.7 レクイエム・チャペル (P2): 45連流星群 + 3連蒼炎衝撃波(75+55+55) + 交差する赤い糸8本 */
    private void releaseRequiemCore(@Nullable LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.GENERIC_EXPLODE, 2.0F, 0.65F);
        this.playSound(SoundEvents.WITHER_DEATH, 1.3F, 1.15F);

        spawnRequiemMeteorWave(target, 15); // 15 now + 15 at +6t + 15 at +12t = 45 meteors!
        if (target != null) {
            spawnCrimsonThreadWeb(target, 8, 42.0F);
        }

        // First massive centered detonation (75 dmg within 11m) + 1st expanding wave
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 1.5, this.getZ(), 4, 2.5, 1.0, 2.5, 0);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.2, this.getZ(), 90, 4.5, 1.8, 4.5, 0.22);
        AABB blast = this.getBoundingBox().inflate(11.0, 4.0, 11.0);
        for (LivingEntity e : getHostileTargetsIn(sl, blast)) {
            if (this.distanceTo(e) <= 11.2) {
                ModDamageTypes.hurtBypassIFrames(e, ModDamageTypes.requiem(sl, this, this), 75.0F);
                if (!e.hasEffect(ModEffects.UNDERTAKER_BLESSING.get())) {
                    Vec3 push = e.position().subtract(this.position());
                    if (push.lengthSqr() < 1e-4) push = new Vec3(1, 0, 0);
                    push = push.normalize().scale(1.8);
                    e.setDeltaMovement(push.x, 0.55, push.z);
                    e.hurtMarked = true;
                }
            }
        }
        this.activeBellWaves.add(new BellWave(this.getX(), this.getY(), this.getZ(), 60.0F, false, true));
    }

    private void spawnRequiemMeteorWave(@Nullable LivingEntity target, int count) {
        for (int i = 0; i < count; i++) {
            double ang = this.random.nextDouble() * Math.PI * 2.0;
            double dist = 2.0 + this.random.nextDouble() * 19.0;
            double tx = (i < 5 && target != null)
                    ? target.getX() + (this.random.nextDouble() - 0.5) * 7.0
                    : this.getX() + Math.cos(ang) * dist;
            double tz = (i < 5 && target != null)
                    ? target.getZ() + (this.random.nextDouble() - 0.5) * 7.0
                    : this.getZ() + Math.sin(ang) * dist;
            double sy = this.getY() + 14.0 + this.random.nextDouble() * 9.0;
            RequiemMeteorEntity meteor = new RequiemMeteorEntity(
                    this.level(), this, tx, sy, tz,
                    new Vec3((this.random.nextDouble() - 0.5) * 0.16, -1.05, (this.random.nextDouble() - 0.5) * 0.16));
            this.level().addFreshEntity(meteor);
        }
    }

    /** No.8 ウィッチズ・ラメント 反撃咆哮: 50 dmg + Darkness + ノックバック + 全方位16発鬼火 */
    private void triggerLamentCounter() {
        this.entityData.set(DATA_LAMENTING, false);
        this.activeSkill = Skill.LAMENT_COUNTER;
        this.skillTick = 0;
        this.triggerAnim("main", "scream_rage");
        this.setExpressionOverride("scream", 28);
        this.playSound(SoundEvents.GHAST_SCREAM, 1.85F, 1.15F);
    }

    private void releaseLamentRoar() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.3F, 1.25F);
        sl.sendParticles(ParticleTypes.SONIC_BOOM, this.getX(), this.getY() + 1.3, this.getZ(), 6, 1.5, 0.5, 1.5, 0);
        sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.2F), 2.0F),
                this.getX(), this.getY() + 1.3, this.getZ(), 40, 3.0, 1.0, 3.0, 0.12);

        AABB area = this.getBoundingBox().inflate(10.5, 3.0, 10.5);
        for (LivingEntity e : getHostileTargetsIn(sl, area)) {
            if (this.distanceTo(e) <= 10.8) {
                ModDamageTypes.hurtBypassIFrames(e, ModDamageTypes.danmaku(sl, this, this), 50.0F);
                e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
                if (!e.hasEffect(ModEffects.UNDERTAKER_BLESSING.get())) {
                    Vec3 push = e.position().subtract(this.position());
                    Vec3 flat = new Vec3(push.x, 0, push.z);
                    if (flat.lengthSqr() < 1e-4) flat = new Vec3(1, 0, 0);
                    flat = flat.normalize().scale(2.2);
                    e.setDeltaMovement(flat.x, 0.58, flat.z);
                    e.hurtMarked = true;
                }
            }
        }

        // 16 radial curving wisps burst
        for (int i = 0; i < 16; i++) {
            double ang = Math.PI * 2.0 * i / 16.0;
            Vec3 vel = new Vec3(Math.cos(ang), 0.04, Math.sin(ang)).normalize().scale(0.88);
            SoulWispProjectileEntity wisp = new SoulWispProjectileEntity(sl, this, vel, 18.0F, (i % 2 == 0) ? 0.55 : -0.55);
            wisp.setPos(this.getX(), this.getY() + 1.3, this.getZ());
            sl.addFreshEntity(wisp);
        }
    }

    /** No.9 ファントム・リープ: 瞬間奇襲(36 dmg) + 着地4方向深紅の針 + 8方向彩硝子弾 */
    private void performPhantomLeap(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0, this.getZ(),
                24, 0.5, 0.8, 0.5, 0.08);
        this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.35F, 1.2F);

        Vec3 behind = target.getLookAngle().scale(-2.2);
        double tx = target.getX() + behind.x;
        double ty = target.getY() + 1.1;
        double tz = target.getZ() + behind.z;
        BlockPos bp = BlockPos.containing(tx, ty, tz);
        if (!this.level().getBlockState(bp).isSuffocating(this.level(), bp)) {
            this.teleportTo(tx, ty, tz);
        } else {
            this.teleportTo(target.getX(), target.getY() + 1.1, target.getZ());
        }
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0, this.getZ(),
                24, 0.5, 0.8, 0.5, 0.08);
    }

    private void performLeapStrike() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.45F, 0.85F);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX(), this.getY() + 1.1, this.getZ(), 4, 0.9, 0.3, 0.9, 0);
        AABB area = this.getBoundingBox().inflate(3.8, 1.6, 3.8);
        for (LivingEntity e : getHostileTargetsIn(sl, area)) {
            ModDamageTypes.hurtBypassIFrames(e, ModDamageTypes.danmaku(sl, this, this), 36.0F);
        }

        // 4-way crimson needle burst + 8-way stained shards on landing
        Vec3 origin = this.position().add(0, 1.25, 0);
        for (int i = 0; i < 4; i++) {
            double ang = Math.PI * 0.5 * i + Math.PI * 0.25;
            Vec3 vel = new Vec3(Math.cos(ang), -0.05, Math.sin(ang)).normalize().scale(1.45);
            sl.addFreshEntity(new BloodNeedleEntity(sl, this, origin.x, origin.y, origin.z, vel, 24.0F));
        }
        for (int i = 0; i < 8; i++) {
            double ang = Math.PI * 2.0 * i / 8.0;
            Vec3 vel = new Vec3(Math.cos(ang), 0.02, Math.sin(ang)).normalize().scale(1.28);
            StainedShardProjectileEntity shard = new StainedShardProjectileEntity(sl, this, vel, i % 3, 18.0F);
            shard.setPos(origin.x, origin.y, origin.z);
            sl.addFreshEntity(shard);
        }
    }

    /** No.10 ステンド・シャッター: 5連斉射 × 18発 = 計90発の彩硝子結晶弾 (盾ガード可・無敵貫通) */
    private void fireStainedShatterVolley(LivingEntity target, int volleyIdx) {
        int count = 18;
        this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.25F, 1.2F + volleyIdx * 0.08F);
        Vec3 origin = this.position().add(0, 1.5, 0);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(origin).normalize();
        double spreadDeg = 76.0;
        double phaseShift = (volleyIdx % 2 == 0) ? 0.0 : 2.1;

        for (int i = 0; i < count; i++) {
            double frac = ((double) i / (count - 1)) - 0.5;
            float yawRad = (float) Math.toRadians(frac * spreadDeg + phaseShift);
            double pitchOff = ((i + volleyIdx) % 3 - 1) * 0.035;
            Vec3 vel = aim.yRot(yawRad).add(0, pitchOff, 0).normalize().scale(1.42);
            StainedShardProjectileEntity shard = new StainedShardProjectileEntity(
                    this.level(), this, vel, (i + volleyIdx) % 3, 18.0F);
            shard.setPos(origin.x + vel.x * 0.55, origin.y, origin.z + vel.z * 0.55);
            this.level().addFreshEntity(shard);
        }
    }

    /** No.11 コフィン・ドロップ: 高速連続10基の石棺投下 (2基 × 5波 = 10基) */
    private void dropStoneCoffinPair(LivingEntity target, int wave) {
        this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.15F, 0.65F + wave * 0.06F);
        for (int k = 0; k < 2; k++) {
            double ox = (wave == 0 && k == 0) ? 0.0 : (this.random.nextDouble() - 0.5) * 9.5;
            double oz = (wave == 0 && k == 0) ? 0.0 : (this.random.nextDouble() - 0.5) * 9.5;
            Vec3 lead = target.getDeltaMovement().scale(3.0);
            StoneCoffinEntity coffin = new StoneCoffinEntity(
                    this.level(), this,
                    target.getX() + lead.x + ox,
                    target.getY() + 10.5 + k * 2.5,
                    target.getZ() + lead.z + oz);
            this.level().addFreshEntity(coffin);
        }
    }

    /** No.12 ソウル・サイフォン (P2): 4秒間赤い糸拘束(12 dmg/s、ゾーイ2倍回復=+24 HP/s、12m超/死亡/ログアウト/スタンで即切断) */
    private void tickSiphon() {
        if (this.siphonTicksRemaining <= 0 || this.siphonTargetUuid == null) return;
        if (!(this.level() instanceof ServerLevel sl)) return;

        Entity e = sl.getEntity(this.siphonTargetUuid);
        if (!(e instanceof LivingEntity target) || !target.isAlive() || target.isRemoved()
                || !this.isAlive() || isStunned() || this.distanceTo(target) > 12.0) {
            clearSiphon();
            return;
        }

        Vec3 p0 = this.position().add(0, 1.3, 0);
        Vec3 p1 = target.position().add(0, target.getBbHeight() * 0.55, 0);
        if (this.siphonTicksRemaining % 2 == 0) {
            int steps = 10;
            for (int i = 1; i < steps; i++) {
                Vec3 p = p0.lerp(p1, (double) i / steps);
                sl.sendParticles(new DustParticleOptions(new Vector3f(0.98F, 0.08F, 0.2F), 1.05F),
                        p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0);
            }
        }

        if (this.siphonTicksRemaining % 20 == 0) {
            float hpBefore = target.getHealth();
            if (ModDamageTypes.hurtBypassIFrames(target, ModDamageTypes.soulSiphon(sl, this, this), 12.0F)) {
                float dealt = Math.max(12.0F, hpBefore - target.getHealth());
                this.heal(dealt * 2.0F); // +24 HP/s minimum!
            }
        }

        this.siphonTicksRemaining--;
        if (this.siphonTicksRemaining <= 0) {
            clearSiphon();
        }
    }

    private void clearSiphon() {
        this.siphonTargetUuid = null;
        this.siphonTicksRemaining = 0;
    }

    /** No.13 デス・ベル (P2): 頭上3D幻影の鐘 + 5連ジャンプ回避可能な蒼炎地面リング(30 dmg + 鈍化II) */
    private void spawnBellWave() {
        this.playSound(SoundEvents.BELL_BLOCK, 2.0F, 0.55F);
        this.playSound(SoundEvents.BELL_RESONATE, 1.6F, 0.6F);
        this.activeBellWaves.add(new BellWave(this.getX(), this.getY(), this.getZ(), 30.0F, true, false));
    }

    private void tickBellWaves() {
        if (this.activeBellWaves.isEmpty() || !(this.level() instanceof ServerLevel sl)) return;
        Iterator<BellWave> it = this.activeBellWaves.iterator();
        while (it.hasNext()) {
            BellWave wave = it.next();
            wave.radius += 0.80;

            // Throttled clean ring particles
            int pts = Math.max(16, (int) (wave.radius * 3.6));
            for (int i = 0; i < pts; i++) {
                double ang = Math.PI * 2.0 * i / pts;
                double px = wave.ox + Math.cos(ang) * wave.radius;
                double pz = wave.oz + Math.sin(ang) * wave.radius;
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, wave.oy + 0.35, pz, 1, 0.04, 0.12, 0.04, 0.01);
            }

            // Hit entities on the ring band that are NOT jumping above 1.45 blocks
            AABB box = new AABB(wave.ox - wave.radius - 1.0, wave.oy - 1.0, wave.oz - wave.radius - 1.0,
                    wave.ox + wave.radius + 1.0, wave.oy + 2.0, wave.oz + wave.radius + 1.0);
            for (LivingEntity e : getHostileTargetsIn(sl, box)) {
                if (wave.hitEntities.contains(e.getUUID())) continue;
                double horiz = Math.hypot(e.getX() - wave.ox, e.getZ() - wave.oz);
                double heightAboveWave = e.getY() - wave.oy;
                if (Math.abs(horiz - wave.radius) <= 1.2 && heightAboveWave <= 1.42 && heightAboveWave >= -1.2) {
                    wave.hitEntities.add(e.getUUID());
                    DamageSource ringSource = wave.isRequiem
                            ? ModDamageTypes.requiem(sl, this, this)
                            : ModDamageTypes.deathBell(sl, this, this);
                    ModDamageTypes.hurtBypassIFrames(e, ringSource, wave.damage);
                    if (wave.applySlow) {
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1)); // 3s Slowness II
                    }
                }
            }

            if (wave.radius >= 21.0) {
                it.remove();
            }
        }
    }

    /** No.14 リステッチ・エスケープ: 0.5秒無敵8m後方ワープ + 45dmg残置爆弾(炸裂時8発鬼火拡散) */
    private void performRestitchEscape(@Nullable LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        double oldX = this.getX(), oldY = this.getY(), oldZ = this.getZ();

        CrimsonStitchZoneEntity bomb = new CrimsonStitchZoneEntity(this.level(), this, oldX, oldY, oldZ, 1);
        this.level().addFreshEntity(bomb);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, oldX, oldY + 1.0, oldZ, 30, 0.6, 0.8, 0.6, 0.12);
        this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.4F, 0.85F);

        Vec3 away = target != null
                ? this.position().subtract(target.position())
                : this.getLookAngle().scale(-1);
        Vec3 flatAway = new Vec3(away.x, 0, away.z);
        if (flatAway.lengthSqr() < 1e-4) flatAway = new Vec3(1, 0, 0);
        flatAway = flatAway.normalize();

        for (double d = 8.0; d >= 3.0; d -= 1.0) {
            double nx = oldX + flatAway.x * d;
            double nz = oldZ + flatAway.z * d;
            BlockPos bp = BlockPos.containing(nx, oldY, nz);
            if (!sl.getBlockState(bp).isSuffocating(sl, bp) && !sl.getBlockState(bp.above()).isSuffocating(sl, bp.above())) {
                this.teleportTo(nx, oldY + 0.1, nz);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, nx, oldY + 1.0, nz, 22, 0.5, 0.8, 0.5, 0.08);
                break;
            }
        }
    }

    /** No.15 ブラッドニードル・レイン: 24本(P2:36本)の巨大深紅の縫い針が頭上展開→連続急降下爆撃 */
    private void spawnBloodNeedleWave(LivingEntity target, int count, int wave) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.TRIDENT_RETURN, 0.9F, 1.35F + wave * 0.07F);
        double baseAng = wave * 0.65;
        for (int i = 0; i < count; i++) {
            double ang = baseAng + Math.PI * 2.0 * i / count;
            double rad = 3.2 + (wave % 3) * 2.2 + this.random.nextDouble() * 1.5;
            double nx = target.getX() + Math.cos(ang) * rad;
            double ny = target.getY() + 7.5 + (i % 3) * 1.6;
            double nz = target.getZ() + Math.sin(ang) * rad;
            BloodNeedleEntity needle = new BloodNeedleEntity(
                    sl, this, target, nx, ny, nz, 26.0F, 9 + i * 2);
            sl.addFreshEntity(needle);
        }
    }

    /** No.16 ファントム・スパイラル: 360° 3本腕(P2:4本腕)回転渦巻き弾幕 (60 / P2:80発) */
    private void fireSpiralStep(int step) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        int arms = isPhase2() ? 4 : 3;
        if (step % 4 == 0) {
            this.playSound(SoundEvents.SOUL_ESCAPE, 0.95F, 1.35F);
        }
        Vec3 origin = this.position().add(0, 1.45, 0);
        double angStep = this.spiralBaseAngle + step * 0.34;
        boolean fireWisp = (step % 2 == 0);

        for (int a = 0; a < arms; a++) {
            double ang = angStep + (Math.PI * 2.0 * a / arms);
            Vec3 dir = new Vec3(Math.cos(ang), 0.01, Math.sin(ang)).normalize();
            if (fireWisp) {
                SoulWispProjectileEntity wisp = new SoulWispProjectileEntity(
                        sl, this, dir.scale(0.86), 18.0F, 0.75);
                wisp.setPos(origin.x + dir.x * 0.9, origin.y, origin.z + dir.z * 0.9);
                sl.addFreshEntity(wisp);
            } else {
                StainedShardProjectileEntity shard = new StainedShardProjectileEntity(
                        sl, this, dir.scale(1.22), (step + a) % 3, 18.0F);
                shard.setPos(origin.x + dir.x * 0.9, origin.y, origin.z + dir.z * 0.9);
                sl.addFreshEntity(shard);
            }
        }
    }

    /** No.17 スレッド・ラビリンス: 10本(P2:16本)の3D発光赤い糸レーザー予告→0.8秒後に白熱空間切断 */
    private void spawnCrimsonThreadWeb(LivingEntity target, int count, float damage) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.3F, 1.55F);
        Vec3 center = target.position().add(0, 1.1, 0);

        for (int i = 0; i < count; i++) {
            double yaw = this.random.nextDouble() * Math.PI * 2.0;
            double pitch = (this.random.nextDouble() - 0.5) * 0.85;
            Vec3 dir = new Vec3(
                    Math.cos(yaw) * Math.cos(pitch),
                    Math.sin(pitch),
                    Math.sin(yaw) * Math.cos(pitch)).normalize();

            // Aim first few threads directly across target, remaining weave a tight cage around target
            double offsetScale = (i < 2) ? 0.6 : 4.2;
            Vec3 passThrough = center.add(
                    (this.random.nextDouble() - 0.5) * offsetScale,
                    (this.random.nextDouble() - 0.5) * 1.4,
                    (this.random.nextDouble() - 0.5) * offsetScale);

            Vec3 start = passThrough.subtract(dir.scale(11.0));
            Vec3 end = passThrough.add(dir.scale(11.0));
            CrimsonThreadEntity thread = new CrimsonThreadEntity(sl, this, start, end, 16, damage);
            sl.addFreshEntity(thread);
        }
    }

    /** No.18 ステンド・カテドラル: 東西南北4基の彩硝子魔法陣が包囲し中央へ収束斉射(4×10=40発) */
    private void spawnStainedCathedral(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.8F, 0.85F);
        Vec3 focus = target.position().add(0, 1.1, 0);
        double baseRot = this.random.nextDouble() * Math.PI * 0.5;

        for (int i = 0; i < 4; i++) {
            double ang = baseRot + Math.PI * 0.5 * i;
            Vec3 portalPos = new Vec3(
                    focus.x + Math.cos(ang) * 8.5,
                    focus.y + 1.2,
                    focus.z + Math.sin(ang) * 8.5);
            CrimsonStitchZoneEntity portal = new CrimsonStitchZoneEntity(sl, this, portalPos, focus);
            sl.addFreshEntity(portal);
        }
    }

    /** No.19 ソウル・ノヴァ・チェイン: 7連(P2:10連)追尾蒼炎火柱 */
    private void spawnTrackingSoulPillar(LivingEntity target, int idx) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.SOUL_ESCAPE, 1.0F, 0.9F + idx * 0.06F);
        Vec3 lead = target.getDeltaMovement().scale(4.0);
        SoulPillarEntity pillar = new SoulPillarEntity(sl, this,
                target.getX() + lead.x, target.getY(), target.getZ() + lead.z,
                2.15F, 12, 32.0F);
        sl.addFreshEntity(pillar);
    }

    /** No.20 アンデッド・ワルツ: 3体(P2:4体)の蒼半透明ホログラム残像が包囲し本体と同時弾幕攻撃 */
    private void performUndeadWaltz(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.4F, 1.35F);
        this.playSound(SoundEvents.BELL_RESONATE, 1.5F, 1.45F);

        int clones = isPhase2() ? 4 : 3;
        int slots = clones + 1;
        double baseAng = this.random.nextDouble() * Math.PI * 2.0;

        for (int i = 0; i < slots; i++) {
            double ang = baseAng + (Math.PI * 2.0 * i / slots);
            double x = target.getX() + Math.cos(ang) * 7.2;
            double y = target.getY() + 0.15;
            double z = target.getZ() + Math.sin(ang) * 7.2;

            if (i == 0) {
                // Real Zoey blinks to slot 0 if unblocked and fires a crimson slash
                BlockPos bp = BlockPos.containing(x, y, z);
                if (!sl.getBlockState(bp).isSuffocating(sl, bp) && !sl.getBlockState(bp.above()).isSuffocating(sl, bp.above())) {
                    this.teleportTo(x, y, z);
                }
                Vec3 origin = this.position().add(0, 1.4, 0);
                Vec3 dir = target.position().add(0, 1.0, 0).subtract(origin).normalize();
                sl.addFreshEntity(new CrimsonThreadEntity(sl, this, origin, origin.add(dir.scale(16.0)), 14, 38.0F));
            } else {
                ZoeyAfterimageEntity clone = new ZoeyAfterimageEntity(sl, this, target, x, y, z, 38);
                sl.addFreshEntity(clone);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 1.0, z, 14, 0.4, 0.7, 0.4, 0.06);
            }
        }
    }

    private List<LivingEntity> getHostileTargetsIn(ServerLevel sl, AABB area) {
        return sl.getEntitiesOfClass(LivingEntity.class, area, e -> canDamageEntity(this, e));
    }

    private void broadcastToNearby(String translationKey, ChatFormatting color) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        Component msg = Component.translatable(translationKey).withStyle(color);
        for (ServerPlayer player : sl.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(56.0))) {
            player.sendSystemMessage(msg);
        }
    }

    // --- Death, Loot & BossBar Tracking ---

    @Override
    public void die(DamageSource source) {
        this.clearSiphon();
        this.activeBellWaves.clear();
        this.entityData.set(DATA_RINGING_BELL, false);
        if (!this.level().isClientSide) {
            broadcastToNearby("message.zoey_boss.death", ChatFormatting.AQUA);
        }
        super.die(source);
    }

    @Override
    protected void tickDeath() {
        this.customDeathTicks++;
        if (this.level() instanceof ServerLevel sl && this.customDeathTicks % 3 == 0) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 0.6 + this.customDeathTicks * 0.04, this.getZ(),
                    6, 0.6, 0.3, 0.6, 0.06);
        }
        if (this.customDeathTicks >= 48 && !this.level().isClientSide && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.PRINCESS_BANDAGE.get()));
        this.spawnAtLocation(new ItemStack(ModItems.SOULFLAME_SILVER_NEEDLE.get()));
        this.spawnAtLocation(new ItemStack(ModItems.RUINED_CHAPEL_CORE.get()));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Phase2", isPhase2());
        tag.putInt("StunTicks", this.stunTicks);
        tag.putInt("StunImmunityTicks", this.stunImmunityTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_PHASE2, tag.getBoolean("Phase2"));
        this.stunTicks = tag.getInt("StunTicks");
        this.stunImmunityTicks = tag.getInt("StunImmunityTicks");
        this.entityData.set(DATA_STUNNED, this.stunTicks > 0);
        this.bossEvent.setColor(this.stunTicks > 0 ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.PURPLE);
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SOUL_ESCAPE;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STRAY_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    private static final Map<String, RawAnimation> EXPR_ANIM_CACHE = new ConcurrentHashMap<>();

    // --- GeckoLib 4 Dual Animation Controllers (Zero Bone Overlap) ---

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(ANIM_DEATH);
            }
            if (this.isStunned()) {
                return state.setAndContinue(ANIM_STUNNED);
            }
            if (this.isLamenting()) {
                return state.setAndContinue(ANIM_CRY_LAMENT);
            }
            if (state.isMoving()) {
                return state.setAndContinue(this.isPhase2() ? ANIM_RUN : ANIM_WALK);
            }
            return state.setAndContinue(ANIM_IDLE);
        })
                .triggerableAnim("attack_whip", ANIM_ATTACK_WHIP)
                .triggerableAnim("attack_snare", ANIM_ATTACK_SNARE)
                .triggerableAnim("attack_tempest", ANIM_ATTACK_TEMPEST)
                .triggerableAnim("cast_wisp", ANIM_CAST_WISP)
                .triggerableAnim("cast_bell", ANIM_CAST_BELL)
                .triggerableAnim("cast_requiem", ANIM_CAST_REQUIEM)
                .triggerableAnim("scream_rage", ANIM_SCREAM_RAGE)
                .triggerableAnim("leap_ambush", ANIM_LEAP_AMBUSH)
                .triggerableAnim("escape_restitch", ANIM_ESCAPE_RESTITCH)
                .triggerableAnim("cast_needle_rain", ANIM_CAST_NEEDLE_RAIN)
                .triggerableAnim("cast_spiral", ANIM_CAST_SPIRAL)
                .triggerableAnim("cast_labyrinth", ANIM_CAST_LABYRINTH)
                .triggerableAnim("cast_cathedral", ANIM_CAST_CATHEDRAL));

        // Expression controller with 0-tick snap so expr_* scale switches cleanly without overlap
        controllers.add(new AnimationController<>(this, "expression", 0, state -> {
            String expr = this.getExpressionName();
            RawAnimation anim = EXPR_ANIM_CACHE.computeIfAbsent(expr,
                    k -> RawAnimation.begin().thenLoop("expression." + k));
            return state.setAndContinue(anim);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
