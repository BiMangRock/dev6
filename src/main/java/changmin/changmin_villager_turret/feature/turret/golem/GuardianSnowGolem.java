package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.enchant.EnchantUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * ❄️ 수호 눈골렘 (눈골렘 터렛이 소환). 바닐라 눈골렘 모델 그대로 사용
 * - 더운 곳·비·물에서 녹지 않고, 지나간 자리에 눈을 깔지 않음(GuardianEventHandler)
 * - 이동 속도·발사 간격·넉백·물약/서리 효과는 터렛 업그레이드로 결정
 */
public class GuardianSnowGolem extends SnowGolem implements IAlly {

    private static final double BASE_SPEED = 0.2D;

    private CompoundTag stats = new CompoundTag();
    private int blizzardTimer = 0;
    private int appliedInterval = -1;

    public GuardianSnowGolem(EntityType<? extends SnowGolem> type, Level level) {
        super(type, level);
    }

    public void applyStats(CompoundTag stats) {
        this.stats = stats.copy();
        var hp = this.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(Math.max(1.0D, stats.getDouble("hp")));
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(BASE_SPEED * Math.max(1.0D, stats.getDouble("speed")));
        if (this.getHealth() > this.getMaxHealth()) this.setHealth(this.getMaxHealth());

        // 발사 간격 바꾸기: 기존 원거리 공격 목표를 새 간격으로 교체
        int interval = Math.max(4, stats.getInt("interval"));
        if (interval != this.appliedInterval) {
            this.appliedInterval = interval;
            List<Goal> old = this.goalSelector.getAvailableGoals().stream()
                    .map(WrappedGoal::getGoal).filter(g -> g instanceof RangedAttackGoal).toList();
            old.forEach(this.goalSelector::removeGoal);
            this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.25D, interval, interval, 10.0F));
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float pull) {
        shoot(target);
        float dbl = stats.getFloat("doubleShot");
        if (dbl > 0 && this.random.nextFloat() < dbl) shoot(target);
        this.playSound(SoundEvents.SNOW_GOLEM_SHOOT, 1.0F, 0.4F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
    }

    private void shoot(LivingEntity target) {
        GuardianSnowball ball = GuardianSnowball.create(this, stats);
        double dx = target.getX() - this.getX();
        double dy = target.getEyeY() - 1.1D - ball.getY();
        double dz = target.getZ() - this.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz) * 0.2D;
        ball.shoot(dx, dy + horiz, dz, 1.6F, 6.0F);
        this.level().addFreshEntity(ball);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 더운 바이옴에서 녹는 피해 무시 (진짜 불은 그대로)
        if (source.is(DamageTypes.ON_FIRE) && !this.isOnFire()) return false;
        double protect = stats.getDouble("protect");
        if (protect > 0) amount *= (float) (1.0D - protect);
        boolean result = super.hurt(source, amount);
        if (result && stats.getBoolean("speedBurst")) {
            this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, false, false)); // 회피 기동
        }
        return result;
    }

    @Override
    public boolean isSensitiveToWater() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;

        // 🌨️ 눈보라 (서리 루트 Ⅴ): 5초마다 주변 감속 + 동상
        if (stats.getInt("frost") >= 5 && this.getTarget() != null && ++this.blizzardTimer >= 100) {
            this.blizzardTimer = 0;
            sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1.0D, this.getZ(), 60, 3.0D, 1.0D, 3.0D, 0.05D);
            this.playSound(SoundEvents.POWDER_SNOW_STEP, 2.0F, 0.6F);
            for (LivingEntity e : EnchantUtil.enemiesNear(sl, this.position(), 4.0D)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
                e.setTicksFrozen(Math.max(e.getTicksFrozen(), 160));
                EnchantUtil.hurtSecondary(e, this.damageSources().freeze(), 2.0F);
            }
        }
        if (this.tickCount % 40 == 0) GuardianCommon.returnHome(this, sl);
        if (stats.getBoolean("glint") && this.tickCount % 10 == 0) {
            sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.2D, this.getZ(), 3, 0.3D, 0.6D, 0.3D, 0.5D);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("GuardianStats", this.stats.copy());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("GuardianStats")) {
            float hp = this.getHealth();
            applyStats(tag.getCompound("GuardianStats"));
            this.setHealth(Math.min(hp, this.getMaxHealth()));
        }
    }
}
