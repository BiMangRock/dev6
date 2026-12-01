package changmin.changmin_villager_turret.feature.affix;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.config.TurretConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * ⚡ 특성 훅을 실제 게임 이벤트에 연결
 *  - 공격/피격 → onAttack / onHurt
 *  - 10틱마다 → onTick, 보물 제한 시간, 5성 보스바
 *  - 사망 → onDeath, 쌍둥이 분노, 보상, 전염
 *  - 표적 지정 → 보물은 공격 안 함, 투명한 좀비는 3블록 밖 터렛이 못 봄
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AffixEventHandler {

    private AffixEventHandler() {}

    /** 투명한 좀비를 터렛이 인식하는 거리 */
    public static final double INVISIBLE_DETECT_RANGE = 3.0D;
    /** 보물 좀비 제한 시간 (60초) */
    private static final int TREASURE_LIFETIME = 1200;

    private static final Map<UUID, ServerBossEvent> BOSS_BARS = new HashMap<>();

    // ───────────────────── 공격 / 피격 ─────────────────────

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        if (event.isCanceled()) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;

        if (event.getSource().getEntity() instanceof Mob attacker && AffixData.hasAny(attacker)) {
            for (Affix a : AffixData.get(attacker)) a.onAttack(attacker, victim, event);
        }
        if (victim instanceof Mob mob && AffixData.hasAny(mob)) {
            for (Affix a : AffixData.get(mob)) a.onHurt(mob, event);
        }
    }

    // ───────────────────── 10틱마다 ─────────────────────

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (mob.level().isClientSide || mob.tickCount % 10 != 0) return;
        if (!AffixData.hasAny(mob) || !mob.isAlive()) return;

        List<Affix> affixes = AffixData.get(mob);
        for (Affix a : affixes) a.onTick(mob);

        if (affixes.contains(Affix.TREASURE)) tickTreasure(mob);
        if (AffixData.stars(affixes) >= TurretConfig.affixBossBarMinStars()) tickBossBar(mob);
    }

    private static void tickTreasure(Mob mob) {
        int t = mob.getPersistentData().getInt(AffixData.KEY_TREASURE_TICKS) + 10;
        mob.getPersistentData().putInt(AffixData.KEY_TREASURE_TICKS, t);
        if (!(mob.level() instanceof ServerLevel sl)) return;

        sl.sendParticles(ParticleTypes.WAX_ON, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 2, 0.3D, 0.5D, 0.3D, 0.0D);
        if (t >= TREASURE_LIFETIME) {
            // 땅속으로 사라짐 (보상 없음)
            sl.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 0.5D, mob.getZ(), 20, 0.4D, 0.4D, 0.4D, 0.05D);
            mob.playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.5F, 0.6F);
            Component msg = Component.translatable("changmin_villager_turret.affix.treasure_escaped").withStyle(ChatFormatting.GRAY);
            for (ServerPlayer p : sl.players()) {
                if (p.distanceToSqr(mob) <= 48.0D * 48.0D) p.sendSystemMessage(msg);
            }
            cleanup(mob);
            mob.discard();
        }
    }

    private static void tickBossBar(Mob mob) {
        if (!(mob.level() instanceof ServerLevel sl)) return;
        ServerBossEvent bar = BOSS_BARS.computeIfAbsent(mob.getUUID(), id ->
                new ServerBossEvent(mob.getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));
        bar.setProgress(Math.max(0.0F, Math.min(1.0F, mob.getHealth() / mob.getMaxHealth())));

        double rangeSqr = 48.0D * 48.0D;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(mob) <= rangeSqr) bar.addPlayer(p);
        }
        for (ServerPlayer p : new ArrayList<>(bar.getPlayers())) {
            if (p.level() != sl || p.distanceToSqr(mob) > rangeSqr) bar.removePlayer(p);
        }
    }

    private static void removeBossBar(Entity e) {
        ServerBossEvent bar = BOSS_BARS.remove(e.getUUID());
        if (bar != null) bar.removeAllPlayers();
    }

    private static void cleanup(Entity e) {
        removeBossBar(e);
        WaveMobs.leaveColorTeam(e);
    }

    // ───────────────────── 사망 ─────────────────────

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel sl)) return;

        // 전염: 전염 특성 좀비에게 죽은 주민은 좀비 주민이 됨
        if (dead instanceof Villager villager && event.getSource().getEntity() instanceof Mob killer
                && AffixData.has(killer, Affix.INFECTIOUS)) {
            ZombieVillager zv = villager.convertTo(EntityType.ZOMBIE_VILLAGER, false);
            if (zv != null) {
                zv.setVillagerData(villager.getVillagerData());
                AffixData.markChild(zv, killer);
                sl.sendParticles(ParticleTypes.SNEEZE, zv.getX(), zv.getY() + 1.0D, zv.getZ(), 15, 0.3D, 0.5D, 0.3D, 0.02D);
                event.setCanceled(true);
            }
            return;
        }

        if (!(dead instanceof Mob mob) || !AffixData.hasAny(mob)) return;

        for (Affix a : AffixData.get(mob)) a.onDeath(mob);
        enrageTwin(sl, mob);
        AffixRewards.grant(mob, event.getSource());
        cleanup(mob);
    }

    /** 쌍둥이 중 하나가 죽으면 남은 하나가 분노 */
    private static void enrageTwin(ServerLevel sl, Mob mob) {
        UUID twinId = AffixData.twinOf(mob);
        if (twinId == null) return;
        if (!(sl.getEntity(twinId) instanceof Mob twin) || !twin.isAlive()) return;
        if (twin.getPersistentData().getBoolean(AffixData.KEY_TWIN_RAGED)) return;

        twin.getPersistentData().putBoolean(AffixData.KEY_TWIN_RAGED, true);
        twin.setHealth(twin.getMaxHealth());
        twin.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, MobEffectInstance.INFINITE_DURATION, 1, false, true));
        twin.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MobEffectInstance.INFINITE_DURATION, 1, false, true));
        twin.playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 1.0F);
        sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, twin.getX(), twin.getY() + 1.5D, twin.getZ(), 10, 0.5D, 0.5D, 0.5D, 0.0D);
    }

    // ───────────────────── 월드 입장 / 퇴장 ─────────────────────

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        // 목표(Goal)는 저장되지 않으므로, 불러올 때마다 보물 좀비 도망 AI를 다시 붙임
        if (event.getEntity() instanceof PathfinderMob mob && AffixData.has(mob, Affix.TREASURE)) {
            mob.goalSelector.addGoal(0, new AvoidEntityGoal<>(mob, LivingEntity.class,
                    e -> e instanceof Player || e instanceof IAlly, 12.0F, 1.0D, 1.4D,
                    e -> !(e instanceof Player p) || (!p.isCreative() && !p.isSpectator())));
            mob.setTarget(null);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide) removeBossBar(event.getEntity());
    }

    // ───────────────────── 표적 지정 ─────────────────────

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity attacker = event.getEntity();
        LivingEntity target = event.getNewTarget();
        if (attacker.level().isClientSide || target == null) return;

        // 보물 좀비는 아무도 공격하지 않음
        if (AffixData.has(attacker, Affix.TREASURE)) {
            event.setCanceled(true);
            return;
        }
        // 투명한 좀비: 아군 터렛은 3블록 안에서만 인식
        if (attacker instanceof IAlly && !(attacker instanceof Player) && isHiddenFrom(attacker, target)) {
            event.setCanceled(true);
        }
    }

    /** 터렛 입장에서 이 대상이 투명해서 안 보이는지 */
    public static boolean isHiddenFrom(Entity observer, Entity target) {
        return AffixData.has(target, Affix.INVISIBLE)
                && observer.distanceToSqr(target) > INVISIBLE_DETECT_RANGE * INVISIBLE_DETECT_RANGE;
    }
}
