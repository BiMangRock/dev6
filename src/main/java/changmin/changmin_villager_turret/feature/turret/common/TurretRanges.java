package changmin.changmin_villager_turret.feature.turret.common;

import changmin.changmin_villager_turret.config.TurretConfig;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.util.BallisticAim;
import net.minecraft.world.entity.EntityType;

/**
 * 📏 터렛의 사거리·탐지 거리 계산 (화면 표시용)
 *
 *  - 사거리: 공격·치유·도발이 실제로 닿는 거리
 *  - 탐지 거리: 적을 표적으로 잡는 거리
 *
 * 탐지 거리 속성(FOLLOW_RANGE)은 클라이언트로 동기화되지 않으므로, 동기화되는 업그레이드 레벨로 다시 계산합니다.
 */
public final class TurretRanges {

    private TurretRanges() {}

    /** 설치 직후(업그레이드 0) 기본 사거리. 터렛이 아니면 0 */
    public static double defaultRange(EntityType<?> type) {
        if (type == ModEntityTypes.VILLAGER_TURRET.get()) {
            return Math.min(TurretConfig.attackRange(),
                    BallisticAim.maxFlatRange(TurretConfig.arrowSpeed(), BallisticAim.ARROW_GRAVITY, BallisticAim.ARROW_DRAG));
        }
        if (type == ModEntityTypes.TRIDENT_TURRET.get()) return 16.0D;
        if (type == ModEntityTypes.TANKER_TURRET.get()) return 10.0D;      // 도발 범위
        if (type == ModEntityTypes.HEALER_TURRET.get()) return 8.0D;       // 치유 범위
        if (type == ModEntityTypes.LIGHTNING_WIZARD.get()) return 14.0D;
        if (type == ModEntityTypes.PLASMA_WIZARD.get()) return 14.0D;
        if (type == ModEntityTypes.BEE_SUMMONER_TURRET.get()) return 16.0D;
        if (isGolemTurret(type)) return 16.0D; // 수호자 활동 범위
        return 0.0D;
    }

    private static boolean isGolemTurret(EntityType<?> type) {
        return type == ModEntityTypes.IRON_GOLEM_TURRET.get() || type == ModEntityTypes.SNOW_GOLEM_TURRET.get();
    }

    /** 업그레이드가 반영된 현재 사거리 */
    public static double currentRange(AbstractTurretEntity turret) {
        if (turret instanceof VillagerTurretEntity villager) return Math.min(TurretConfig.attackRange(), villager.getArrowReach());
        if (turret instanceof TridentTurretEntity trident) return 16.0D + trident.getRangeLevel() * 4.0D;
        if (turret instanceof BeeSummonerTurretEntity bee) return 16.0D + bee.getRangeLevel() * 4.0D;
        if (turret instanceof HealerTurretEntity healer) return 8.0D + healer.getRangeLevel();
        return defaultRange(turret.getType());
    }

    /** 업그레이드가 반영된 현재 탐지 거리. 스스로 적을 노리지 않는 터렛(힐러·골렘)은 0 */
    public static double detectionRange(AbstractTurretEntity turret) {
        EntityType<?> type = turret.getType();
        if (type == ModEntityTypes.HEALER_TURRET.get() || isGolemTurret(type)) return 0.0D;
        if (type == ModEntityTypes.VILLAGER_TURRET.get()) return TurretConfig.attackRange();
        if (type == ModEntityTypes.TANKER_TURRET.get()) return 12.0D;
        return currentRange(turret); // 나머지는 탐지한 거리에서 바로 공격
    }
}
