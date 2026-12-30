package changmin.changmin_villager_turret.feature.zombie.zombie1;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.nbt.CompoundTag; // 🆕 추가
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.network.syncher.EntityDataAccessor;            // 동기화 변수 관리 클래스
import net.minecraft.network.syncher.EntityDataSerializers;        // 동기화 변수 직렬화 클래스
import net.minecraft.network.syncher.SynchedEntityData;            // 데이터 와처 클래스

public class ZombieBossEntity extends Monster implements GeoEntity, IZombieTribe {
    // 렌더러와 서버 연산을 실시간으로 강제 동기화하는 데이터 감시자 변수(EntityDataAccessor) 선언 [1]
    private static final EntityDataAccessor<Integer> DATA_BOSS_LEVEL = SynchedEntityData.defineId(ZombieBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CURRENT_XP = SynchedEntityData.defineId(ZombieBossEntity.class, EntityDataSerializers.INT);

    private int activeAttack = 0;
    private int attackTick = 0;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public ZombieBossEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 100; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.23D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6D);
    }

    // 자바 기본 메모리에만 상주하던 동기화용 메모리를 마인크래프트 데이터 와처 시스템에 등재합니다 [1].
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_BOSS_LEVEL, 1); // 기본 보스 레벨 1 등록
        this.entityData.define(DATA_CURRENT_XP, 0); // 기본 처치 경험치 0 등록
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<LivingEntity>(
                this,
                LivingEntity.class,
                10,
                true,
                false,
                IAlly.class::isInstance
        ));

        this.goalSelector.addGoal(1, new BossPatternGoal(this));

        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    // 💡 좀비 보스의 데이터(레벨 및 경험치)를 월드 세이브파일에 기록하는 메서드
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BossLevel", this.getBossLevel());
        tag.putInt("CurrentXp", this.getCurrentXp());
    }

    // 💡 세이브파일로부터 보스 레벨 및 처치 경험치를 로드하고 최대 체력 속성을 올바르게 업데이트하는 메서드
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BossLevel", 99)) {
            this.setBossLevel(tag.getInt("BossLevel"));
        }
        if (tag.contains("CurrentXp", 99)) {
            this.setCurrentXp(tag.getInt("CurrentXp"));
        }

        // 💡 [속성 주입 동기화] 저장된 보스 레벨 값에 맞춰 최대 체력을 로딩 시점에 올바르게 동기화합니다.
        int loadedLevel = this.getBossLevel();
        double newMaxHealth = 50.0D + (loadedLevel - 1) * 10.0D;
        if (this.getAttribute(Attributes.MAX_HEALTH) != null) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(newMaxHealth);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();

        if (!this.level().isClientSide) {
            ZombieBossAttackHelper.handleAttackPatterns(this);
            ZombieBossAttackHelper.handlePassiveGimmick(this);
        }
    }

    public int getNeededXp() {
        return this.getBossLevel() * 5; // 동기화 게터 활용
    }

    // 경험치 누적 및 연산을 동기화 변수(EntityData) 기반으로 가동합니다 [1].
    public void recordKill() {
        int nextXp = this.getCurrentXp() + 1;
        this.setCurrentXp(nextXp);
        if (nextXp >= getNeededXp()) {
            levelUp();
        }
    }

    // 레벨업 시 내부 데이터 동기화와 속성 수치를 정확하게 갱신합니다 [1].
    private void levelUp() {
        this.setCurrentXp(0);
        int nextLevel = this.getBossLevel() + 1;
        this.setBossLevel(nextLevel);

        double newMaxHealth = 50.0D + (nextLevel - 1) * 10.0D;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(newMaxHealth);
        this.setHealth((float) newMaxHealth);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);

        float rewardMultiplier = 1.0F + (this.getBossLevel() - 1) * 0.50F;

        int baseDiamond = this.random.nextInt(5) + 1;
        int finalDiamond = Math.round(baseDiamond * rewardMultiplier);
        this.spawnAtLocation(new ItemStack(Blocks.DIAMOND_BLOCK, finalDiamond));

        int baseTokens = this.random.nextInt(5) + 1;
        int finalTokens = Math.round(baseTokens * rewardMultiplier);

        if (this.getBossLevel() % 5 == 0) {
            finalTokens += 1;
        }

        // 🆕 [수정] TURRET_POINT_TOKEN 대신 TURRET_POINT_TOKEN_MID (중급 토큰)을 드롭하도록 변경
        this.spawnAtLocation(new ItemStack(ModItems.TURRET_POINT_TOKEN_MID.get(), finalTokens));
    }

    public void triggerAttack2() {
        if (this.activeAttack == 0) {
            this.activeAttack = 2;
            this.attackTick = 0;
        }
    }

    public void triggerAttack3() {
        if (this.activeAttack == 0) {
            this.activeAttack = 3;
            this.attackTick = 0;
        }
    }

    public void triggerAttack5() {
        if (this.activeAttack == 0) {
            this.activeAttack = 5;
            this.attackTick = 0;
        }
    }

    // 렌더러가 접근하는 Getter와 Setter를 와처(EntityData) 기반으로 고쳐 실시간 반영을 이끌어냅니다.
    public int getBossLevel() { return this.entityData.get(DATA_BOSS_LEVEL); }
    public void setBossLevel(int level) { this.entityData.set(DATA_BOSS_LEVEL, level); }
    public int getCurrentXp() { return this.entityData.get(DATA_CURRENT_XP); }
    public void setCurrentXp(int xp) { this.entityData.set(DATA_CURRENT_XP, xp); }

    public int getActiveAttack() { return this.activeAttack; }
    public void setActiveAttack(int activeAttack) { this.activeAttack = activeAttack; }
    public int getAttackTick() { return this.attackTick; }
    public void setAttackTick(int attackTick) { this.attackTick = attackTick; }

    private PlayState predicate(AnimationState<ZombieBossEntity> event) {
        if (this.activeAttack == 2) {
            event.getController().setAnimation(RawAnimation.begin().thenPlay("attack2"));
            return PlayState.CONTINUE;
        } else if (this.activeAttack == 3) {
            event.getController().setAnimation(RawAnimation.begin().thenPlay("attack3"));
            return PlayState.CONTINUE;
        } else if (this.activeAttack == 5) {
            event.getController().setAnimation(RawAnimation.begin().thenPlay("attack5"));
            return PlayState.CONTINUE;
        }

        if (event.isMoving()) {
            event.getController().setAnimation(RawAnimation.begin().thenLoop("walk"));
            return PlayState.CONTINUE;
        }

        event.getController().setAnimation(RawAnimation.begin().thenLoop("idle"));
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 5, this::predicate));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return this.cache; }
}