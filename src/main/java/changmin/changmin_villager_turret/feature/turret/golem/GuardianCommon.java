package changmin.changmin_villager_turret.feature.turret.golem;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import javax.annotation.Nullable;

/** 수호자 공통: 소환한 터렛 찾기, 너무 멀어지면 복귀 */
final class GuardianCommon {

    private GuardianCommon() {}

    @Nullable
    static GolemTurretEntity owner(Mob guardian, ServerLevel sl) {
        if (!guardian.getPersistentData().hasUUID(GolemTurretEntity.KEY_OWNER)) return null;
        Entity e = sl.getEntity(guardian.getPersistentData().getUUID(GolemTurretEntity.KEY_OWNER));
        return e instanceof GolemTurretEntity t && t.isAlive() ? t : null;
    }

    /** 터렛에서 16블록 넘게 벗어났고 싸우는 중이 아니면 터렛 쪽으로 복귀 */
    static void returnHome(Mob guardian, ServerLevel sl) {
        GolemTurretEntity turret = owner(guardian, sl);
        if (turret == null) return;
        double d = guardian.distanceToSqr(turret);
        if (d > 24.0D * 24.0D || (d > 16.0D * 16.0D && guardian.getTarget() == null)) {
            guardian.setTarget(null);
            guardian.getNavigation().moveTo(turret, 1.2D);
        }
    }
}
