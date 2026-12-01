package changmin.changmin_villager_turret.feature.enchant;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 마법부여 공통 도우미 */
public final class EnchantUtil {

    private EnchantUtil() {}

    /**
     * 마법부여가 만든 "추가 피해"를 주는 동안 true.
     * 이 피해가 다시 마법부여를 발동시켜(폭발 → 폭발 → …) 무한 반복되는 것을 막습니다.
     */
    private static boolean secondary = false;

    public static boolean isSecondary() {
        return secondary;
    }

    public static void hurtSecondary(LivingEntity target, DamageSource source, float amount) {
        if (amount <= 0.0F || !target.isAlive()) return;
        boolean prev = secondary;
        secondary = true;
        try {
            target.hurt(source, amount);
        } finally {
            secondary = prev;
        }
    }

    /** 플레이어 편이 공격해도 되는 적인지 (터렛·플레이어·주민 제외) */
    public static boolean isEnemy(Entity e) {
        if (!(e instanceof LivingEntity living) || !living.isAlive()) return false;
        if (e instanceof Player || IAlly.isAllyEntity(e)) return false;
        return IZombieTribe.isZombieTribe(living) || e instanceof Enemy;
    }

    public static boolean isBoss(Entity e) {
        return e instanceof ZombieBossEntity || e instanceof ApostleOfTheEndEntity;
    }

    public static List<LivingEntity> enemiesNear(Level level, Vec3 center, double radius) {
        return new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(radius), EnchantUtil::isEnemy));
    }

    /** 범위 피해 (적에게만) + 폭발 연출. 블록은 부수지 않습니다. */
    public static void blast(Level level, Vec3 center, double radius, float damage, DamageSource source) {
        if (!(level instanceof ServerLevel sl)) return;
        sl.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 2, 0.3D, 0.3D, 0.3D, 0.0D);
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.7F, 1.3F);
        for (LivingEntity e : enemiesNear(level, center, radius)) {
            hurtSecondary(e, source, damage);
        }
    }

    /** 연출용 번개(불·주변 피해 없음) + 대상에게만 피해 */
    public static void strike(LivingEntity target, DamageSource source, float damage) {
        Level level = target.level();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(target.getX(), target.getY(), target.getZ());
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        hurtSecondary(target, source, damage);
    }

    /** 위축 효과 부여 (보스는 지속시간 절반). Ⅴ는 시전자를 기록해 회복에 사용 */
    public static void applyCower(LivingEntity target, int level, Player by) {
        if (level <= 0 || !isEnemy(target)) return;
        int ticks = ModEnchantments.pick(level, 60, 80, 100, 120, 160);
        if (isBoss(target)) ticks /= 2;
        target.addEffect(new MobEffectInstance(ModEffects.COWER.get(), ticks, level - 1), by);
        if (level >= 3) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 0), by);
        }
        if (level >= 5) {
            target.getPersistentData().putUUID(WeaponEnchantHandler.KEY_COWER_BY, by.getUUID());
        }
    }

    /** 연금술: 레벨별 해로운 효과 하나를 무작위로 */
    public static MobEffectInstance randomHarmful(int level, RandomSource random) {
        int amp = level >= 3 ? 1 : 0;
        List<MobEffectInstance> pool = new ArrayList<>();
        pool.add(new MobEffectInstance(MobEffects.POISON, 100, amp));
        pool.add(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, amp));
        if (level >= 2) pool.add(new MobEffectInstance(MobEffects.WEAKNESS, 100, amp));
        if (level >= 3) {
            pool.add(new MobEffectInstance(MobEffects.WITHER, 80, amp));
            pool.add(new MobEffectInstance(ModEffects.RAGE.get(), 100, 0)); // 맞은 좀비가 같은 편을 공격
        }
        return pool.get(random.nextInt(pool.size()));
    }

    /** 물약이 깨지는 연출 (실제 물약을 던지지 않아 아군·플레이어는 맞지 않음) */
    public static void splashFx(LivingEntity target, MobEffectInstance effect) {
        target.level().levelEvent(2002, target.blockPosition(), effect.getEffect().getColor());
    }

    /** 플레이어 손에 든 활이 아니라 실제 아이템 NBT용 */
    public static long now(Level level) {
        return level.getGameTime();
    }
}
