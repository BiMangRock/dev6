package changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;

import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelZombieEntity;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.RagedAngelZombieEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class ApostleOfTheEndEntity extends Monster implements GeoEntity, IZombieTribe {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final EntityDataAccessor<Integer> DATA_SUMMON_TIME = SynchedEntityData.defineId(ApostleOfTheEndEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANGEL_COUNT = SynchedEntityData.defineId(ApostleOfTheEndEntity.class, EntityDataSerializers.INT);
    public static final int MAX_SUMMON_COOLDOWN = 600;

    // 일반 천사와 분노한 천사를 공통으로 관리하기 위해 Generic 타입을 Monster로 변경합니다.
    // 메모리 목록은 저장되지 않으므로, 주기적으로 주변에서 "리더가 나인 천사"를 다시 찾아 채웁니다. (refreshAngels)
    // → 재접속·청크 재로드 후에도 기존 천사를 인식해서 무적이 유지되고 천사를 중복 소환하지 않습니다.
    private final List<Monster> summonedAngels = new ArrayList<>();
    private static final double ANGEL_SCAN_RANGE = 64.0D;
    private static final int ANGEL_SCAN_INTERVAL = 20;
    private long lastAngelScanTick = Long.MIN_VALUE;

    // 💡 체력이 처음으로 50% 이하가 되었는지 기록할 감지 플래그
    private boolean hasRaged = false;

    public int attackTimer = 0;

    public ApostleOfTheEndEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 150; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SUMMON_TIME, MAX_SUMMON_COOLDOWN);
        this.entityData.define(DATA_ANGEL_COUNT, 0);
    }

    // 💡 게임 저장/로드 시 체력 50% 이하 달성 상태(hasRaged)가 보존되도록 NBT 입출력을 추가합니다.
    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("HasRaged", this.hasRaged);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.hasRaged = compound.getBoolean("HasRaged");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ApostleCirclingAttackGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (entity) -> entity instanceof IAlly));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            if (this.tickCount % ANGEL_SCAN_INTERVAL == 0) {
                refreshAngels();
            } else {
                summonedAngels.removeIf(angel -> !angel.isAlive());
            }
            this.entityData.set(DATA_ANGEL_COUNT, summonedAngels.size());

            // 💡 1. 체력이 처음으로 50% 이하가 되었을 때의 특수 소환 기믹
            if (!this.hasRaged && this.getHealth() <= this.getMaxHealth() * 0.5F) {
                this.hasRaged = true;

                // 기존 소환되어 있던 일반 천사들을 모두 안전하게 월드에서 지우고 리스트를 정리합니다.
                for (Monster angel : this.summonedAngels) {
                    if (angel.isAlive()) {
                        angel.discard();
                    }
                }
                this.summonedAngels.clear();

                // 즉시 최대 수치(3마리)만큼 분노한 천사(Raged Angel)를 강제 소환합니다.
                for (int i = 0; i < 3; i++) {
                    summonRagedAngel();
                }

                // 기믹 발동 후 소환 쿨타임을 초기화합니다.
                this.entityData.set(DATA_SUMMON_TIME, MAX_SUMMON_COOLDOWN);
            }

            // 2. 주기적인 소환 로직
            int currentTimer = this.entityData.get(DATA_SUMMON_TIME);
            if (currentTimer > 0) {
                this.entityData.set(DATA_SUMMON_TIME, currentTimer - 1);
            } else {
                if (this.getSummonedAngelsCount() < 3) {
                    // 💡 분노 모드가 활성화되었다면 Raged Angel을 소환하고, 아니라면 일반 Angel을 소환합니다.
                    if (this.hasRaged) {
                        summonRagedAngel();
                    } else {
                        summonAngel();
                    }
                }
                this.entityData.set(DATA_SUMMON_TIME, MAX_SUMMON_COOLDOWN);
            }
        }
        if (this.attackTimer > 0) this.attackTimer--;
    }

    // 일반 천사 소환
    private void summonAngel() {
        if (this.level() instanceof ServerLevel serverLevel) {
            AngelZombieEntity angel = (AngelZombieEntity) ModEntityTypes.ANGEL_ZOMBIE.get().spawn(
                    serverLevel, (net.minecraft.world.item.ItemStack) null, null, this.blockPosition().above(),
                    MobSpawnType.MOB_SUMMONED, true, false
            );

            if (angel != null) {
                angel.setLeader(this);
                summonedAngels.add(angel);
                this.entityData.set(DATA_ANGEL_COUNT, summonedAngels.size());
            }
        }
    }

    // 💡 분노한 천사(Raged Angel) 소환 신규 메서드
    private void summonRagedAngel() {
        if (this.level() instanceof ServerLevel serverLevel) {
            // ※ ModEntityTypes.RAGED_ANGEL_ZOMBIE 명칭이 모드 프로젝트 내 등록된 명칭과 일치하는지 확인해 주세요.
            RagedAngelZombieEntity ragedAngel = (RagedAngelZombieEntity) ModEntityTypes.RAGED_ANGEL_ZOMBIE.get().spawn(
                    serverLevel, (net.minecraft.world.item.ItemStack) null, null, this.blockPosition().above(),
                    MobSpawnType.MOB_SUMMONED, true, false
            );

            if (ragedAngel != null) {
                ragedAngel.setLeader(this);
                summonedAngels.add(ragedAngel);
                this.entityData.set(DATA_ANGEL_COUNT, summonedAngels.size());
            }
        }
    }

    /** 주변에서 이 사도가 소환한(리더가 나인) 살아 있는 천사를 다시 찾아 목록을 채웁니다. */
    private void refreshAngels() {
        long now = this.level().getGameTime();
        if (now == this.lastAngelScanTick) return; // 같은 틱에 중복 검색 방지
        this.lastAngelScanTick = now;

        java.util.UUID myId = this.getUUID();
        this.summonedAngels.clear();
        this.summonedAngels.addAll(this.level().getEntitiesOfClass(Monster.class,
                this.getBoundingBox().inflate(ANGEL_SCAN_RANGE),
                m -> m.isAlive() && (
                        (m instanceof AngelZombieEntity a && myId.equals(a.getLeaderUUID()))
                        || (m instanceof RagedAngelZombieEntity r && myId.equals(r.getLeaderUUID())))));
        this.entityData.set(DATA_ANGEL_COUNT, this.summonedAngels.size());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // /kill·공허 등 무적을 무시하는 피해는 천사 보호와 상관없이 그대로 받습니다.
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!this.level().isClientSide) {
            // 불러온 직후 등 목록이 비어 있으면 한 번 다시 찾아서 무적 판정이 정확하도록
            if (this.summonedAngels.isEmpty()) {
                refreshAngels();
            }
            // 사도가 공격받으면 모든 천사에게 공격자를 알림 (호위 모드)
            if (source.getEntity() instanceof LivingEntity attacker) {
                for (Monster angel : summonedAngels) {
                    if (angel.isAlive()) {
                        angel.setTarget(attacker);
                    }
                }
            }

            // 무적 상태 체크
            if (this.getSummonedAngelsCount() > 0) {
                if (source.getEntity() instanceof Player player) {
                    player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.text.misc.7"), true);
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, this.getSoundSource(), 1.0F, 1.0F);
                }
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    public int getSummonTimer() { return this.entityData.get(DATA_SUMMON_TIME); }
    public int getSummonedAngelsCount() { return this.entityData.get(DATA_ANGEL_COUNT); }

    private PlayState predicate(AnimationState<ApostleOfTheEndEntity> event) {
        if (this.attackTimer > 0) {
            event.getController().setAnimation(RawAnimation.begin().thenPlay("attack"));
        } else if (event.isMoving()) {
            event.getController().setAnimation(RawAnimation.begin().thenLoop("walk"));
        } else {
            event.getController().setAnimation(RawAnimation.begin().thenLoop("idle"));
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 2, this::predicate));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return this.cache; }
}