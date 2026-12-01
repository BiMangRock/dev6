package changmin.changmin_villager_turret.feature.affix;

import changmin.changmin_villager_turret.config.TurretConfig;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 🌊 자원 수확 주민이 웨이브 좀비를 소환할 때 쓰는 공통 도우미
 *
 *  1. 웨이브 레벨에 따라 별 개수(0~5)를 굴림
 *  2. 별마다 등급(하/중/상)을 굴리고 그 등급에서 특성 하나를 뽑음 (중복·금지 조합 제외)
 *  3. 보물은 따로 굴림
 *  4. 이름·발광·팀 색을 붙이고, 쌍둥이면 짝을 하나 더 소환
 *  5. 소환한 주민 UUID를 몹에 기록 → 재접속해도 소환 수 제한이 정확함
 */
public final class WaveMobs {

    private WaveMobs() {}

    /** [유효 레벨 0~5][별 0~5] 확률(%) */
    private static final int[][] STAR_TABLE = {
            {100, 0, 0, 0, 0, 0},   // 0: 특성 없음
            { 75, 20, 5, 0, 0, 0},  // Lv.1
            { 50, 30, 15, 5, 0, 0}, // Lv.2
            { 30, 30, 25, 12, 3, 0},// Lv.3
            { 15, 25, 28, 20, 10, 2},// Lv.4
            {  5, 15, 25, 25, 20, 10} // 무한
    };

    /** [별 1~5][하, 중, 상] 확률(%) */
    private static final int[][] TIER_TABLE = {
            {0, 0, 0},
            {80, 20, 0},
            {60, 35, 5},
            {40, 45, 15},
            {20, 50, 30},
            {10, 40, 50}
    };

    /** [유효 레벨 0~5] 보물 좀비 확률 */
    private static final float[] TREASURE_CHANCE = {0.0F, 0.0F, 0.01F, 0.02F, 0.03F, 0.04F};

    /** 투명·은신·순간이동은 셋 중 최대 2개 */
    private static final Set<Affix> EVASIVE = EnumSet.of(Affix.INVISIBLE, Affix.STEALTH, Affix.BLINK);

    /**
     * 웨이브 좀비 한 마리를 특성과 함께 소환합니다. (mob은 위치만 잡힌, 아직 월드에 추가되지 않은 상태)
     *
     * @param owner        소환한 자원 수확 주민 (공격 대상 + 소환 수 집계 기준)
     * @param waveLevel    주민 레벨 1~5 (5 = 무한)
     * @param levelShift   레벨 보정 (현재 일반·쉬움 모두 0 = 같은 표 사용)
     * @param endlessCycle 무한 웨이브 회차 (0부터). 회차마다 별 +1 확률이 10%씩 증가(최대 50%)
     * @return 실제로 소환된 몹 수 (쌍둥이면 2)
     */
    public static int spawn(ServerLevel level, Mob mob, LivingEntity owner, int waveLevel, int levelShift, int endlessCycle) {
        AffixData.setWaveOwner(mob, owner.getUUID());

        List<Affix> affixes = TurretConfig.affixEnabled()
                ? roll(mob, mob.getRandom(), waveLevel + levelShift, endlessCycle)
                : new ArrayList<>();

        if (!affixes.isEmpty()) apply(mob, affixes, 1.0F);
        level.addFreshEntity(mob);
        mob.setTarget(owner);
        int spawned = 1;

        // 쌍둥이: 같은 종류·같은 특성·같은 장비의 짝을 하나 더 (보상은 절반)
        if (affixes.contains(Affix.TWIN)) {
            Entity created = mob.getType().create(level);
            if (created instanceof Mob twin) {
                twin.moveTo(mob.getX() + 1.0D, mob.getY(), mob.getZ() + 1.0D, mob.getYRot(), 0.0F);
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    twin.setItemSlot(slot, mob.getItemBySlot(slot).copy());
                }
                AffixData.setWaveOwner(twin, owner.getUUID());
                apply(twin, affixes, 0.5F);
                AffixData.linkTwins(mob, twin);
                level.addFreshEntity(twin);
                twin.setTarget(owner);
                spawned++;
            }
        }

        int stars = AffixData.stars(affixes);
        if (stars >= TurretConfig.affixAnnounceMinStars()) {
            announceSpawn(level, mob);
        }
        return spawned;
    }

    /** 이 주민이 소환한(분열·소환 포함) 살아있는 몹 수 */
    public static int countAlive(ServerLevel level, Entity owner) {
        UUID id = owner.getUUID();
        return level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(64.0D),
                m -> m.isAlive() && id.equals(AffixData.waveOwner(m))).size();
    }

    // ───────────────────── 굴림 ─────────────────────

    static List<Affix> roll(Mob mob, RandomSource random, int effectiveLevel, int endlessCycle) {
        int lvl = Math.max(0, Math.min(5, effectiveLevel));
        int stars = pickWeighted(random, STAR_TABLE[lvl]);

        // 무한 웨이브: 회차가 쌓일수록 별 +1 확률 증가
        if (lvl == 5 && endlessCycle > 0 && stars < 5) {
            float bump = Math.min(0.5F, endlessCycle * 0.1F);
            if (random.nextFloat() < bump) stars++;
        }

        boolean boss = mob instanceof ZombieBossEntity || mob instanceof ApostleOfTheEndEntity;
        List<Affix> chosen = new ArrayList<>();
        for (int i = 0; i < stars; i++) {
            AffixTier tier = switch (pickWeighted(random, TIER_TABLE[stars])) {
                case 0 -> AffixTier.LOW;
                case 1 -> AffixTier.MID;
                default -> AffixTier.HIGH;
            };
            Affix picked = pickFrom(random, tier, chosen, boss);
            if (picked == null) {
                // 그 등급에 남은 게 없으면 다른 등급에서
                for (AffixTier t : new AffixTier[]{AffixTier.MID, AffixTier.LOW, AffixTier.HIGH}) {
                    picked = pickFrom(random, t, chosen, boss);
                    if (picked != null) break;
                }
            }
            if (picked != null) chosen.add(picked);
        }

        if (random.nextFloat() < TREASURE_CHANCE[lvl] && !boss) {
            chosen.add(Affix.TREASURE);
        }
        return chosen;
    }

    private static Affix pickFrom(RandomSource random, AffixTier tier, List<Affix> chosen, boolean boss) {
        List<Affix> pool = new ArrayList<>();
        long evasive = chosen.stream().filter(EVASIVE::contains).count();
        for (Affix a : Affix.values()) {
            if (a.tier != tier || chosen.contains(a)) continue;
            if (boss && a == Affix.TWIN) continue;
            if (EVASIVE.contains(a) && evasive >= 2) continue;
            boolean conflict = false;
            for (Affix c : chosen) {
                if (a.conflictsWith(c)) { conflict = true; break; }
            }
            if (!conflict) pool.add(a);
        }
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    private static int pickWeighted(RandomSource random, int[] weights) {
        int total = 0;
        for (int w : weights) total += w;
        if (total <= 0) return 0;
        int r = random.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            r -= weights[i];
            if (r < 0) return i;
        }
        return 0;
    }

    // ───────────────────── 적용 ─────────────────────

    static void apply(Mob mob, List<Affix> affixes, float rewardMult) {
        AffixData.set(mob, affixes);
        AffixData.setRewardMult(mob, rewardMult);
        for (Affix a : affixes) a.onApply(mob);
        mob.setHealth(mob.getMaxHealth()); // 최대 체력이 바뀌었으면 가득 채움

        boolean invisible = affixes.contains(Affix.INVISIBLE);
        mob.setCustomName(AffixData.buildName(mob, affixes));
        mob.setCustomNameVisible(!invisible); // 투명한 좀비는 이름표로 위치가 들키지 않게

        int stars = AffixData.stars(affixes);
        boolean treasure = affixes.contains(Affix.TREASURE);
        if (!invisible && (stars >= TurretConfig.affixGlowMinStars() || treasure)) {
            mob.setGlowingTag(true);
            joinColorTeam(mob, treasure && stars < TurretConfig.affixGlowMinStars()
                    ? ChatFormatting.YELLOW : AffixData.starColor(stars));
        }
    }

    /** 발광 테두리 색 = 스코어보드 팀 색 */
    private static void joinColorTeam(Mob mob, ChatFormatting color) {
        Scoreboard sb = mob.level().getScoreboard();
        String name = "cvt_" + color.getName();
        PlayerTeam team = sb.getPlayerTeam(name);
        if (team == null) {
            team = sb.addPlayerTeam(name);
            team.setColor(color);
        }
        sb.addPlayerToTeam(mob.getStringUUID(), team);
    }

    /** 죽거나 사라질 때 팀 목록에서 정리 */
    public static void leaveColorTeam(Entity e) {
        Scoreboard sb = e.level().getScoreboard();
        PlayerTeam team = sb.getPlayersTeam(e.getStringUUID());
        if (team != null && team.getName().startsWith("cvt_")) {
            sb.removePlayerFromTeam(e.getStringUUID(), team);
        }
    }

    private static void announceSpawn(ServerLevel level, Mob mob) {
        Component msg = Component.translatable("changmin_villager_turret.affix.spawn_announce", mob.getDisplayName())
                .withStyle(ChatFormatting.RED);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(mob) <= 96.0D * 96.0D) {
                p.sendSystemMessage(msg);
                p.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.5F, 1.2F);
            }
        }
    }
}
