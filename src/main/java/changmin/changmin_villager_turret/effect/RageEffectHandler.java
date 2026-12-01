package changmin.changmin_villager_turret.effect;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.PotionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;

/**
 * 😡 분노의 물약
 *
 * 분노에 걸린 적대 몹은 종류에 상관없이 주변의 다른 적대 몹을 공격합니다.
 * (크리퍼 ↔ 스켈레톤, 좀비 ↔ 좀비 등. 아군 터렛·플레이어·주민은 노리지 않음)
 *
 * 동작 방식
 *   - 바닐라 몹의 공격 AI는 대부분 "현재 표적(getTarget)"만 보고 각자의 방식으로 공격합니다.
 *     (스켈레톤은 활, 크리퍼는 폭발, 블레이즈는 화염구…)
 *     그래서 분노한 몹의 표적을 다른 몹으로 바꿔 주기만 하면 원래 공격 방식으로 싸웁니다.
 *   - 공격 AI가 전혀 없는 몹에만 보조 근접 AI를 넣습니다.
 *     (예전에는 모든 몹에 근접 AI를 최우선으로 넣어서 스켈레톤이 활 대신 주먹질을 했습니다)
 *   - 브레인 AI를 쓰는 몹(피글린·호글린 등)은 브레인의 공격 대상 기억도 함께 바꿉니다.
 *   - 슬라임·마그마 큐브는 바닐라에서 플레이어에게만 접촉 피해를 주므로, 분노 중에는 표적 몹에게도 접촉 피해를 줍니다.
 *   - 분노한 몹에게 맞은 몹은 종류에 상관없이 반격합니다. (원래 반격 AI가 없는 크리퍼 등 포함)
 *   - 좀비끼리 싸움 차단(ZombieTribeEventHandler)은 분노한 몹이 끼어 있으면 예외로 둡니다.
 *   - 분노가 끝나면 몹을 노리던 표적을 해제하고 원래 AI로 돌아갑니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class RageEffectHandler {

    /** 분노한 몹이 다른 몹을 찾는 반경 (블록) */
    private static final double SEARCH_RANGE = 10.0D;

    // ─────────────────────────── 공용 판정 ───────────────────────────

    public static boolean isRaged(@Nullable LivingEntity entity) {
        return entity != null && entity.hasEffect(ModEffects.RAGE.get());
    }

    /**
     * 적대 몹인지: 바닐라 적대 몹(Enemy) + 이 모드의 좀비 진영
     * (힐러 좀비·좀비 커맨더·기생 구더기는 Monster가 아닌 PathfinderMob을 상속해서 Enemy가 아니므로 따로 포함)
     */
    private static boolean isHostile(Entity entity) {
        return entity instanceof Enemy || entity instanceof IZombieTribe;
    }

    /** 분노의 영향을 받는 몹: 아군이 아닌 적대 몹 (동물·주민·터렛 등은 제외) */
    private static boolean isRageable(Mob mob) {
        return isHostile(mob) && !(mob instanceof IAlly);
    }

    /** 분노한 몹이 노릴 수 있는 대상: 자신이 아닌, 살아 있는 아군이 아닌 적대 몹 */
    private static boolean isRageTarget(Mob self, @Nullable LivingEntity target) {
        return target != null
                && target != self
                && target.isAlive()
                && isHostile(target)
                && !IAlly.isAllyEntity(target);
    }

    /** 표적 지정 (일반 AI와 브레인 AI 모두) */
    private static void setAttackTarget(Mob mob, @Nullable LivingEntity target) {
        mob.setTarget(target);
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            if (target == null) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            } else {
                mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
            }
        }
    }

    // ─────────────────────────── 이벤트 ───────────────────────────

    // 분노 중인 몹에 AI 주입 (이미 있으면 건너뜀) + 슬라임 접촉 피해
    @SubscribeEvent
    public static void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof Mob mob) || mob.level.isClientSide) return;
        if (!isRaged(mob) || !isRageable(mob)) return;

        injectRageGoals(mob);

        if (mob instanceof Slime slime) {
            tickSlimeContactDamage(slime);
        }
    }

    // 버프 자연 만료 시 원래대로
    @SubscribeEvent
    public static void onPotionExpired(PotionEvent.PotionExpiryEvent event) {
        if (event.getPotionEffect() != null && event.getPotionEffect().getEffect() == ModEffects.RAGE.get()) {
            if (event.getEntityLiving() instanceof Mob mob && !mob.level.isClientSide) {
                endRage(mob);
            }
        }
    }

    // 우유 등 강제 삭제 시 원래대로
    @SubscribeEvent
    public static void onPotionRemoved(PotionEvent.PotionRemoveEvent event) {
        if (event.getPotion() == ModEffects.RAGE.get()) {
            if (event.getEntityLiving() instanceof Mob mob && !mob.level.isClientSide) {
                endRage(mob);
            }
        }
    }

    // ⚔️ 반격: 분노한 몹에게 맞은 적대 몹은 종류에 상관없이 공격자를 노립니다.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntityLiving() instanceof Mob victim) || victim.level.isClientSide) return;
        if (!(event.getSource().getEntity() instanceof Mob attacker) || attacker == victim) return;
        if (!isRaged(attacker) || !isRageable(victim)) return;

        // 분노 중인 피해자는 자기 분노 AI가 표적을 관리하므로 그대로 둡니다.
        if (isRaged(victim) && isRageTarget(victim, victim.getTarget())) return;

        if (victim.getTarget() != attacker) {
            setAttackTarget(victim, attacker);
        }
    }

    // ─────────────────────────── AI 주입·제거 ───────────────────────────

    private static void injectRageGoals(Mob mob) {
        // 1. 표적 AI (최우선 순위 0, TARGET 플래그로 플레이어를 노리는 기존 표적 AI를 억제)
        boolean hasTarget = false;
        for (WrappedGoal g : mob.targetSelector.getAvailableGoals()) {
            if (g.getGoal() instanceof RageTargetGoal) { hasTarget = true; break; }
        }
        if (!hasTarget) {
            mob.targetSelector.addGoal(0, new RageTargetGoal(mob));
        }

        // 2. 공격 AI가 전혀 없는 몹에만 보조 근접 AI
        if (mob instanceof PathfinderMob pathfinderMob && needsMeleeGoal(pathfinderMob)) {
            mob.goalSelector.addGoal(0, new RageAttackGoal(pathfinderMob));
        }
    }

    /**
     * 보조 근접 AI가 필요한지 판정합니다.
     * 원거리 몹, 이미 공격 AI가 있는 몹, 이 모드의 몹(전용 공격 AI 보유), 공격력 속성이 없는 몹은 제외합니다.
     */
    private static boolean needsMeleeGoal(PathfinderMob mob) {
        if (mob instanceof RangedAttackMob) return false;
        if (mob.getAttribute(Attributes.ATTACK_DAMAGE) == null) return false;

        var id = mob.getType().getRegistryName();
        if (id != null && changmin_villager_turret.MODID.equals(id.getNamespace())) return false;

        for (WrappedGoal g : mob.goalSelector.getAvailableGoals()) {
            Goal goal = g.getGoal();
            if (goal instanceof MeleeAttackGoal          // RageAttackGoal 포함
                    || goal instanceof RangedAttackGoal
                    || goal instanceof RangedBowAttackGoal
                    || goal instanceof RangedCrossbowAttackGoal) {
                return false;
            }
        }
        return true;
    }

    private static void endRage(Mob mob) {
        mob.goalSelector.getAvailableGoals().stream()
                .map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof RageAttackGoal)
                .findFirst()
                .ifPresent(mob.goalSelector::removeGoal);

        mob.targetSelector.getAvailableGoals().stream()
                .map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof RageTargetGoal)
                .findFirst()
                .ifPresent(mob.targetSelector::removeGoal);

        // 분노 때문에 노리던 몹 표적을 해제 → 원래 AI가 다시 플레이어 등을 노림
        LivingEntity target = mob.getTarget();
        if (target != null && isHostile(target) && !IAlly.isAllyEntity(target)) {
            setAttackTarget(mob, null);
        }
    }

    // ─────────────────────────── 슬라임 ───────────────────────────

    /**
     * 슬라임·마그마 큐브는 바닐라에서 플레이어에게만 접촉 피해를 줍니다(playerTouch).
     * 분노 중에는 표적 몹에 닿으면 같은 규칙(크기·공격력)으로 피해를 줍니다. 피격 무적시간이 있어 매 틱 피해가 들어가지는 않습니다.
     */
    private static void tickSlimeContactDamage(Slime slime) {
        boolean dealsDamage = slime instanceof MagmaCube || !slime.isTiny();
        if (!dealsDamage || slime.getAttribute(Attributes.ATTACK_DAMAGE) == null) return;

        LivingEntity target = slime.getTarget();
        if (!isRageTarget(slime, target)) return;

        double reach = 0.6D * slime.getSize();
        if (slime.distanceToSqr(target) < reach * reach + 1.0D && slime.hasLineOfSight(target)) {
            float damage = (float) slime.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (target.hurt(DamageSource.mobAttack(slime), damage)) {
                slime.playSound(net.minecraft.sounds.SoundEvents.SLIME_ATTACK, 1.0F, (slime.getRandom().nextFloat() - slime.getRandom().nextFloat()) * 0.2F + 1.0F);
            }
        }
    }

    // ==========================================
    //       분노 상태 전용 커스텀 AI Goal 정의
    // ==========================================

    // [보조 공격 AI] 원래 공격 AI가 없는 몹에게만 들어가는 근접 공격
    public static class RageAttackGoal extends MeleeAttackGoal {
        public RageAttackGoal(PathfinderMob pathfinderMob) {
            super(pathfinderMob, 1.2D, true);
        }
    }

    /**
     * [표적 AI] 주변의 다른 적대 몹을 표적으로 잡습니다.
     * 표적이 유효한 동안 계속 실행되어(TARGET 플래그 점유) 플레이어를 노리는 기존 표적 AI가 끼어들지 못합니다.
     * 플레이어·주민을 노리던 중에 분노가 걸려도 바로 주변 몹으로 표적을 바꿉니다.
     */
    public static class RageTargetGoal extends Goal {
        private final Mob mob;
        private int scanCooldown = 0; // 범위 검색 주기 카운터

        public RageTargetGoal(Mob mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            // 이미 다른 몹을 노리고 있으면 그대로 실행
            if (isRageTarget(this.mob, this.mob.getTarget())) {
                return true;
            }

            // 대상이 없을 때 범위 검색이 매번 반복되지 않도록 주기 제한
            // (canUse는 2틱마다 호출될 수 있어 tickCount % N 대신 호출 횟수 카운터 사용)
            if (--this.scanCooldown > 0) {
                return false;
            }
            this.scanCooldown = Math.max(1, changmin.changmin_villager_turret.config.TurretConfig.scanInterval() / 2);

            LivingEntity closest = findClosestTarget();
            if (closest != null) {
                setAttackTarget(this.mob, closest);
                return true;
            }
            return false;
        }

        @Nullable
        private LivingEntity findClosestTarget() {
            AABB area = this.mob.getBoundingBox().inflate(SEARCH_RANGE);
            List<Mob> candidates = this.mob.level.getEntitiesOfClass(Mob.class, area,
                    target -> isRageTarget(this.mob, target));

            LivingEntity closest = null;
            double closestDist = Double.MAX_VALUE;
            for (Mob target : candidates) {
                double dist = this.mob.distanceToSqr(target);
                if (dist < closestDist) {
                    closestDist = dist;
                    closest = target;
                }
            }
            return closest;
        }

        @Override
        public boolean canContinueToUse() {
            return isRageTarget(this.mob, this.mob.getTarget());
        }

        @Override
        public void stop() {
            // 표적이 죽었으면 바로 다음 대상을 찾도록 검색 대기 초기화
            this.scanCooldown = 0;
        }
    }

    // 다른 클래스에서 쓰는 판정 (좀비 진영 예외 처리)
    public static boolean involvesRage(@Nullable Entity a, @Nullable Entity b) {
        return (a instanceof LivingEntity la && isRaged(la)) || (b instanceof LivingEntity lb && isRaged(lb));
    }
}
