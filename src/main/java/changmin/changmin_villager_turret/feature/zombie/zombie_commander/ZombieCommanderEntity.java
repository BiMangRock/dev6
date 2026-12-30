package changmin.changmin_villager_turret.feature.zombie.zombie_commander;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.nbt.CompoundTag; // 🆕 추가
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class ZombieCommanderEntity extends PathfinderMob implements GeoEntity, IZombieTribe {
    private static final EntityDataAccessor<Integer> DATA_LEVEL = SynchedEntityData.defineId(ZombieCommanderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_XP_BUFF = SynchedEntityData.defineId(ZombieCommanderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_XP_ATTACK = SynchedEntityData.defineId(ZombieCommanderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIMATION = SynchedEntityData.defineId(ZombieCommanderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COOLDOWN = SynchedEntityData.defineId(ZombieCommanderEntity.class, EntityDataSerializers.INT);

    public static final UUID AURA_HEALTH_BUFF_ID = UUID.fromString("7b5a2b3c-1d9e-4f1a-8c8b-9d5e6f7a8b9c");
    public static final UUID MAGGOT_ABSORB_ID = UUID.fromString("1a2b3c4d-5e6f-4a1b-8c8d-9e0f1a2b3c4d");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int animationTick = 0;
    private double absorbedHealthBonus = 0;

    private float maggotAtkBonus = 0;
    private int maggotLifeBonus = 0;
    private double maggotHpBonus = 0;

    public ZombieCommanderEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 20; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.23D)
                .add(Attributes.FOLLOW_RANGE, 35.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_LEVEL, 1);
        this.entityData.define(DATA_XP_BUFF, 0);
        this.entityData.define(DATA_XP_ATTACK, 0);
        this.entityData.define(DATA_ANIMATION, 0);
        this.entityData.define(DATA_COOLDOWN, 0);
    }

    @Override
    protected float getJumpPower() { return 1.0F; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            if (this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) this.heal(1.0F);
            if (this.animationTick > 0) {
                this.animationTick--;
                if (this.animationTick <= 0) this.setAnimationState(0);
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FollowAlliesGoal(this, 2.0D));
        this.goalSelector.addGoal(2, new CommanderActionGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // 💡 레벨 및 보너스 데이터를 세이브파일에 저장하는 메서드
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BossLevel", this.getBossLevel());
        tag.putInt("BuffXp", this.getBuffXp());
        tag.putInt("AttackXp", this.getAttackXp());
        tag.putDouble("AbsorbedHealthBonus", this.absorbedHealthBonus);
        tag.putFloat("MaggotAtkBonus", this.maggotAtkBonus);
        tag.putInt("MaggotLifeBonus", this.maggotLifeBonus);
        tag.putDouble("MaggotHpBonus", this.maggotHpBonus);
    }

    // 💡 세이브파일로부터 이전 레벨 및 보너스 스탯을 불러오는 메서드
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BossLevel", 99)) {
            this.setBossLevel(tag.getInt("BossLevel"));
        }
        if (tag.contains("BuffXp", 99)) {
            this.setBuffXp(tag.getInt("BuffXp"));
        }
        if (tag.contains("AttackXp", 99)) {
            this.setAttackXp(tag.getInt("AttackXp"));
        }
        if (tag.contains("AbsorbedHealthBonus", 99)) {
            this.absorbedHealthBonus = tag.getDouble("AbsorbedHealthBonus");
        }
        if (tag.contains("MaggotAtkBonus", 99)) {
            this.maggotAtkBonus = tag.getFloat("MaggotAtkBonus");
        }
        if (tag.contains("MaggotLifeBonus", 99)) {
            this.maggotLifeBonus = tag.getInt("MaggotLifeBonus");
        }
        if (tag.contains("MaggotHpBonus", 99)) {
            this.maggotHpBonus = tag.getDouble("MaggotHpBonus");
        }

        // 데이터가 주입된 후 성장 속성을 갱신합니다.
        this.updateMaxHealthAttribute();
    }

    public void recordKill() {
        this.recordAttackXP(5.0D);
    }

    public void recordBuffs(int count) {
        this.setBuffXp(this.getBuffXp() + count);
        checkLevelUp();
    }

    public void recordAttackXP(double damage) {
        this.setAttackXp(this.getAttackXp() + (int)damage);
        this.absorbedHealthBonus += damage;
        updateMaxHealthAttribute();
        checkLevelUp();
    }

    private void checkLevelUp() {
        int needed = getNeededXp();
        if (this.getBuffXp() >= needed || this.getAttackXp() >= needed) {
            this.setBossLevel(this.getBossLevel() + 1);
            this.setBuffXp(0);
            this.setAttackXp(0);
            applyRandomUpgrade();
            updateMaxHealthAttribute();
        }
    }

    private void applyRandomUpgrade() {
        int r = this.random.nextInt(100);
        int value = (r < 70) ? 1 : (r < 85) ? 2 : (r < 95) ? 3 : 4;
        int type = this.random.nextInt(3);
        switch (type) {
            case 0 -> maggotAtkBonus += value;
            case 1 -> maggotLifeBonus += value * 20;
            case 2 -> maggotHpBonus += value * 2.0D;
        }
    }

    private void updateMaxHealthAttribute() {
        var attribute = this.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) {
            attribute.removeModifier(MAGGOT_ABSORB_ID);
            double levelBonus = (getBossLevel() - 1) * 5.0D;
            attribute.addPermanentModifier(new AttributeModifier(MAGGOT_ABSORB_ID, "Commander Growth", levelBonus + absorbedHealthBonus, AttributeModifier.Operation.ADDITION));
        }
    }

    public void triggerBuffAnimation() { this.triggerAnimation(1, 40); }
    public void triggerAttackAnimation() { this.triggerAnimation(2, 40); }
    public void triggerUltimateAnimation() { this.triggerAnimation(3, 60); }
    public void triggerAnimation(int state, int ticks) { this.setAnimationState(state); this.animationTick = ticks; }

    public float getMaggotAtk() { return 2.0F + maggotAtkBonus; }
    public int getMaggotLife() { return 200 + maggotLifeBonus; }
    public double getMaggotHp() { return 6.0D + maggotHpBonus; }

    public void setAnimationState(int state) { this.entityData.set(DATA_ANIMATION, state); }
    public int getAnimationState() { return this.entityData.get(DATA_ANIMATION); }
    public int getBossLevel() { return this.entityData.get(DATA_LEVEL); }
    public void setBossLevel(int level) { this.entityData.set(DATA_LEVEL, level); }
    public int getBuffXp() { return this.entityData.get(DATA_XP_BUFF); }
    public void setBuffXp(int xp) { this.entityData.set(DATA_XP_BUFF, xp); }
    public int getAttackXp() { return this.entityData.get(DATA_XP_ATTACK); }
    public void setAttackXp(int xp) { this.entityData.set(DATA_XP_ATTACK, xp); }
    public int getNeededXp() { return this.getBossLevel() * 10; }
    public float getBuffRange() { return 10.0F + (getBossLevel() * 0.5F); }
    public void setSyncCooldown(int ticks) { this.entityData.set(DATA_COOLDOWN, ticks); }
    public int getSyncCooldown() { return this.entityData.get(DATA_COOLDOWN); }

    private PlayState predicate(AnimationState<ZombieCommanderEntity> event) {
        if (this.getAnimationState() == 1 || this.getAnimationState() == 2) {
            event.getController().setAnimation(RawAnimation.begin().thenPlay("buff"));
            return PlayState.CONTINUE;
        } else if (this.getAnimationState() == 3) {
            event.getController().setAnimation(RawAnimation.begin().thenPlay("altimate"));
            return PlayState.CONTINUE;
        }
        if (event.isMoving()) {
            event.getController().setAnimation(RawAnimation.begin().thenLoop("walk"));
            return PlayState.CONTINUE;
        }
        return PlayState.STOP;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "controller", 5, this::predicate));
    }
    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return this.cache; }
}