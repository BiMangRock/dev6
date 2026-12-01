package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * ❄️ 눈골렘 터렛: 수호 눈골렘을 소환
 *
 * 테크트리
 *   소환 Ⅰ → Ⅱ ─┬─ 물약 루트 Ⅰ~Ⅴ (물약 투척 → 나약함 → 연사 → 강화 물약·위더 → 분노의 물약 + 잔류 구름)
 *              └─ 서리 루트 Ⅰ~Ⅴ (감속 눈덩이 → 연사 → 빙결 → 관통 → 눈보라)
 *   (둘 중 하나만, 영구 고정)
 *   공통 강화: 이동 속도 · 발사 속도 · 넉백 · 체력 (Ⅲ부터 소환 Ⅲ 필요), 인챈트 n ← 소환 n
 */
public class SnowGolemTurretEntity extends GolemTurretEntity {

    private static final List<Upgrade> UPGRADES = List.of(
            new Upgrade("summon", Kind.SUMMON, null),
            new Upgrade("potion", Kind.ROUTE, "A"),
            new Upgrade("frost", Kind.ROUTE, "B"),
            new Upgrade("speed", Kind.COMMON, null),
            new Upgrade("firerate", Kind.COMMON, null),
            new Upgrade("knockback", Kind.COMMON, null),
            new Upgrade("health", Kind.COMMON, null),
            new Upgrade("enchant", Kind.ENCHANT, null));

    public SnowGolemTurretEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override protected List<Upgrade> upgrades() { return UPGRADES; }
    @Override protected String key() { return "snow_golem"; }
    @Override protected int titleColor() { return 0x9EE7FF; }

    @Override
    public Item[] tokens() {
        return new Item[]{ModItems.SNOW_GOLEM_POINT_TOKEN_LOW.get(), ModItems.SNOW_GOLEM_POINT_TOKEN_MID.get(), ModItems.SNOW_GOLEM_POINT_TOKEN_HIGH.get()};
    }

    @Override
    protected int summonCooldown() {
        return new int[]{50, 40, 30, 25, 20, 15}[up("summon")] * 20;
    }

    @Override
    protected int maxGuardians() {
        return new int[]{1, 1, 2, 3, 3, 4}[up("summon")];
    }

    @Override
    protected Mob createGuardian(ServerLevel level) {
        return ModEntityTypes.GUARDIAN_SNOW_GOLEM.get().create(level);
    }

    @Override
    public CompoundTag buildStats() {
        int s = up("summon"), p = up("potion"), f = up("frost"), sp = up("speed"),
                fr = up("firerate"), kb = up("knockback"), hpUp = up("health"), e = up("enchant");
        double scale = levelScale();

        double hp = 10.0D + new double[]{0, 6, 12, 20, 30, 45}[hpUp];
        double speedMult = 1.0D + new double[]{0, 0.15, 0.30, 0.45, 0.60, 0.80}[sp];
        double interval = 20.0D * (1.0D - fr * 0.10D);
        double knock = new double[]{0, 0.3, 0.5, 0.8, 1.1, 1.4}[kb];
        double knockUp = kb >= 5 ? 0.3D : 0.0D;
        double dmg = 1.0D, protect = 0.0D;
        float doubleShot = fr >= 5 ? 0.25F : 0.0F;
        boolean fire = false, glint = false, speedBurst = sp >= 5;

        // 물약 루트
        if (p >= 3) interval *= 0.85D;
        // 서리 루트
        if (f >= 2) interval *= 0.80D;
        // 인챈트
        if (e >= 1) dmg += 1.0D;
        if (e >= 2) fire = true;
        if (e >= 3) knock += 0.3D;
        if (e >= 4) protect = 0.2D;
        if (e >= 5) { dmg += 1.0D; protect = 0.3D; glint = true; }

        CompoundTag t = new CompoundTag();
        t.putDouble("hp", hp * scale);
        t.putDouble("speed", speedMult);
        t.putInt("interval", Math.max(4, (int) Math.round(interval)));
        t.putDouble("knock", knock);
        t.putDouble("knockUp", knockUp);
        t.putDouble("dmg", dmg * scale);
        t.putDouble("protect", protect);
        t.putFloat("doubleShot", doubleShot);
        t.putBoolean("fire", fire);
        t.putBoolean("glint", glint);
        t.putBoolean("speedBurst", speedBurst);
        t.putInt("potion", p);
        t.putInt("frost", f);
        t.putInt("lifetime", new int[]{60, 60, 60, 90, 90, -1}[s] * 20);
        return t;
    }

    @Override
    protected void applyStats(Mob guardian, CompoundTag stats) {
        if (guardian instanceof GuardianSnowGolem g) g.applyStats(stats);
    }
}
