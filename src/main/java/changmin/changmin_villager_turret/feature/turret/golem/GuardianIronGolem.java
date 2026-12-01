package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.enchant.EnchantUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 🛡️ 수호 철골렘 (철골렘 터렛이 소환). 바닐라 철골렘 모델 그대로 사용
 * 능력치는 터렛 업그레이드에서 계산한 stats 태그로 받습니다.
 */
public class GuardianIronGolem extends IronGolem implements IAlly {

    private CompoundTag stats = new CompoundTag();
    private int slamTimer = 0;

    public GuardianIronGolem(EntityType<? extends IronGolem> type, Level level) {
        super(type, level);
        this.setPlayerCreated(true); // 플레이어를 적대하지 않음
    }

    public void applyStats(CompoundTag stats) {
        this.stats = stats.copy();
        set(Attributes.MAX_HEALTH, stats.getDouble("hp"));
        set(Attributes.ATTACK_DAMAGE, stats.getDouble("dmg"));
        set(Attributes.KNOCKBACK_RESISTANCE, stats.getDouble("kbRes"));
        int resist = stats.getInt("resist");
        if (resist >= 0) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, resist, false, false));
        }
        if (this.getHealth() > this.getMaxHealth()) this.setHealth(this.getMaxHealth());
    }

    private void set(net.minecraft.world.entity.ai.attributes.Attribute attr, double value) {
        var inst = this.getAttribute(attr);
        if (inst != null && value > 0) inst.setBaseValue(value);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            if (stats.getBoolean("fire")) living.setSecondsOnFire(4);
            double kb = stats.getDouble("extraKb");
            if (kb > 0) {
                if (EnchantUtil.isBoss(living)) kb *= 0.5D;
                living.knockback(kb, this.getX() - living.getX(), this.getZ() - living.getZ());
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        double protect = stats.getDouble("protect");
        if (protect > 0) amount *= (float) (1.0D - protect);
        boolean result = super.hurt(source, amount);
        double thorns = stats.getDouble("thorns");
        if (result && thorns > 0 && !EnchantUtil.isSecondary() && source.getDirectEntity() instanceof LivingEntity attacker
                && source.getEntity() == attacker && EnchantUtil.isEnemy(attacker)) {
            EnchantUtil.hurtSecondary(attacker, this.damageSources().thorns(this), (float) (amount * thorns));
        }
        return result;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;

        // 💥 지면 강타 (파괴 루트 Ⅳ+)
        int interval = stats.getInt("slamInterval");
        if (interval > 0 && this.getTarget() != null && ++this.slamTimer >= interval) {
            this.slamTimer = 0;
            float radius = stats.getFloat("slamRadius");
            Vec3 c = this.position();
            sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.2D, c.z, 3, radius * 0.4D, 0.1D, radius * 0.4D, 0.0D);
            this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.5F, 0.6F);
            for (LivingEntity e : EnchantUtil.enemiesNear(sl, c, radius)) {
                EnchantUtil.hurtSecondary(e, this.damageSources().mobAttack(this), stats.getFloat("slamDmg"));
                e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 0.5D, 0.0D));
            }
        }

        if (this.tickCount % 40 == 0) {
            // 🗣️ 수호 거인 (방패 루트 Ⅴ): 주변 좀비 도발
            if (stats.getBoolean("taunt")) {
                for (LivingEntity e : EnchantUtil.enemiesNear(sl, this.position(), 10.0D)) {
                    if (e instanceof Mob mob) mob.setTarget(this);
                }
            }
            GuardianCommon.returnHome(this, sl);
        }
        if (stats.getBoolean("glint") && this.tickCount % 10 == 0) {
            sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.5D, this.getZ(), 4, 0.5D, 0.8D, 0.5D, 0.5D);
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
