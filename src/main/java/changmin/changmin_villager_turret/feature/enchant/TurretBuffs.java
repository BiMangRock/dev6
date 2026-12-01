package changmin.changmin_villager_turret.feature.enchant;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

/**
 * 🪖 지휘관의 투구가 주변 터렛에 거는 버프
 *
 * 투구를 쓴 플레이어가 0.5초마다 주변 터렛 persistentData 에 버프를 갱신하고,
 * 각 터렛은 재장전 쿨타임을 정할 때 scaleCooldown()을 거칩니다.
 */
public final class TurretBuffs {

    private TurretBuffs() {}

    static final String K_RELOAD = "cvt_reload_bonus";
    static final String K_RELOAD_UNTIL = "cvt_reload_until";
    static final String K_RANGE = "cvt_range_bonus";
    static final String K_FRENZY_UNTIL = "cvt_frenzy_until";

    static void giveReload(Entity turret, double bonus, double range, long until) {
        CompoundTag d = turret.getPersistentData();
        // 여러 플레이어가 겹치면 가장 큰 값
        if (d.getLong(K_RELOAD_UNTIL) < turret.level().getGameTime() || d.getDouble(K_RELOAD) <= bonus) {
            d.putDouble(K_RELOAD, bonus);
            d.putDouble(K_RANGE, range);
        }
        d.putLong(K_RELOAD_UNTIL, until);
    }

    static void giveFrenzy(Entity turret, long until) {
        turret.getPersistentData().putLong(K_FRENZY_UNTIL, until);
    }

    /** 버프가 적용된 쿨타임(틱) */
    public static int scaleCooldown(Entity turret, int base) {
        CompoundTag d = turret.getPersistentData();
        long now = turret.level().getGameTime();
        double cd = base;
        if (d.getLong(K_RELOAD_UNTIL) >= now) cd /= (1.0D + d.getDouble(K_RELOAD));
        if (d.getLong(K_FRENZY_UNTIL) >= now) cd /= 2.0D;
        return Math.max(1, (int) Math.round(cd));
    }

    /** 추가 사거리(블록) */
    public static double rangeBonus(Entity turret) {
        CompoundTag d = turret.getPersistentData();
        return d.getLong(K_RELOAD_UNTIL) >= turret.level().getGameTime() ? d.getDouble(K_RANGE) : 0.0D;
    }
}
