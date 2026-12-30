package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

public class AngelZombieEntity extends Monster implements GeoEntity, IZombieTribe, IAngelAttack {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private LivingEntity leader = null;
    public int attackTimer = 0;

    public AngelZombieEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 10; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
        this.moveControl = new FlyingMoveControl(this, 20, true);
    }

    /** 이 천사를 소환한 사도의 UUID (사도가 재접속 후에도 자기 천사를 찾을 수 있도록) */
    @Nullable
    public java.util.UUID getLeaderUUID() {
        return this.leaderUUID;
    }

    public void setLeader(@Nullable LivingEntity leader) {
        this.leader = leader;
        this.leaderUUID = leader == null ? null : leader.getUUID();
    }

    // 💾 리더 UUID 저장: 월드 재접속 후에도 리더(종말의 사도 등)와의 연결을 복원합니다.
    @Nullable private java.util.UUID leaderUUID = null;
    private int leaderLookupCooldown = 0;

    /** 리더 참조가 끊겼으면(재접속 등) 1초마다 UUID로 다시 찾아 연결합니다. */
    @Nullable
    LivingEntity resolveLeader() {
        // (AI 목표는 2틱마다 호출될 수 있어 tickCount % N 대신 호출 횟수 카운터 사용)
        if (this.leader == null && this.leaderUUID != null && --this.leaderLookupCooldown <= 0
                && this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            this.leaderLookupCooldown = 10;
            net.minecraft.world.entity.Entity found = serverLevel.getEntity(this.leaderUUID);
            if (found instanceof LivingEntity living) this.leader = living;
        }
        return this.leader;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.leaderUUID != null) tag.putUUID("LeaderUUID", this.leaderUUID);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("LeaderUUID")) this.leaderUUID = tag.getUUID("LeaderUUID");
    }


    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.FLYING_SPEED, 0.6D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new ReturnToLeaderGoal(this));
        this.goalSelector.addGoal(2, new AngelRangedAttackGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (entity) -> entity instanceof IAlly));
    }

    // 💡 IAngelAttack 인터페이스 구현: AI Goal이 호출하는 핵심 공격 시작 지점
    @Override
    public void startAttackSequence(LivingEntity target) {
        this.performDonutAttack(target);
    }

    // 💡 IAngelAttack 인터페이스 구현: Monster 객체 반환
    @Override
    public Monster asMonster() {
        return this;
    }

    public void performDonutAttack(LivingEntity target) {
        if (!this.level().isClientSide && target != null) {
            Vec3 direction = target.position().subtract(this.position()).normalize();
            double speed = 0.3D;

            ShockwaveEntity shockwave = new ShockwaveEntity(this.level(), this,
                    direction.x * speed, direction.y * speed, direction.z * speed);

            this.level().addFreshEntity(shockwave);
            this.attackTimer = 15;
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.attackTimer > 0) this.attackTimer--;
    }

    static class ReturnToLeaderGoal extends Goal {
        private final AngelZombieEntity angel;
        public ReturnToLeaderGoal(AngelZombieEntity angel) {
            this.angel = angel;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }
        @Override
        public boolean canUse() {
            return angel.resolveLeader() != null && angel.leader.isAlive() && angel.distanceToSqr(angel.leader) > 400.0D;
        }
        @Override
        public void tick() {
            if (angel.leader != null) {
                angel.getNavigation().moveTo(angel.leader.getX(), angel.leader.getY() + 6, angel.leader.getZ(), 1.5D);
            }
        }
    }

    @Override
    public void travel(Vec3 p_21280_) {
        if (this.isEffectiveAi() || this.isControlledByLocalInstance()) {
            float f = this.isInWater() ? 0.8F : 0.91F;
            this.moveRelative(0.02F, p_21280_);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(f));
        }
        this.calculateEntityAnimation(false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) { return new FlyingPathNavigation(this, level); }

    private PlayState predicate(AnimationState<AngelZombieEntity> event) {
        if (this.attackTimer > 0) {
            event.getController().setAnimation(RawAnimation.begin().thenPlay("attack1"));
        } else {
            event.getController().setAnimation(RawAnimation.begin().thenLoop("fly"));
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 5, this::predicate));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return this.cache; }
}