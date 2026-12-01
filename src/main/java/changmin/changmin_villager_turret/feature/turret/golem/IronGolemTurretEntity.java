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
 * 🛡️ 철골렘 터렛: 수호 철골렘을 소환
 *
 * 테크트리
 *   소환 Ⅰ → Ⅱ ─┬─ 방패 루트 Ⅰ~Ⅴ (체력 → 저항 → 가시 → 넉백 저항 → 수호 거인: 도발)
 *              └─ 파괴 루트 Ⅰ~Ⅴ (공격력 → 화염 → 밀치기 → 지면 강타 → 파괴 거인)
 *   (둘 중 하나만, 영구 고정)
 *   소환 Ⅲ/Ⅳ/Ⅴ ← 루트 Ⅰ/Ⅱ/Ⅲ 필요, 인챈트 n ← 소환 n 필요
 */
public class IronGolemTurretEntity extends GolemTurretEntity {

    private static final List<Upgrade> UPGRADES = List.of(
            new Upgrade("summon", Kind.SUMMON, null),
            new Upgrade("shield", Kind.ROUTE, "A"),
            new Upgrade("destroy", Kind.ROUTE, "B"),
            new Upgrade("enchant", Kind.ENCHANT, null));

    public IronGolemTurretEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override protected List<Upgrade> upgrades() { return UPGRADES; }
    @Override protected String key() { return "iron_golem"; }
    @Override protected int titleColor() { return 0xD8D8D8; }

    @Override
    public Item[] tokens() {
        return new Item[]{ModItems.IRON_GOLEM_POINT_TOKEN_LOW.get(), ModItems.IRON_GOLEM_POINT_TOKEN_MID.get(), ModItems.IRON_GOLEM_POINT_TOKEN_HIGH.get()};
    }

    @Override
    protected int summonCooldown() {
        return new int[]{90, 80, 70, 60, 50, 40}[up("summon")] * 20;
    }

    @Override
    protected int maxGuardians() {
        return new int[]{1, 1, 1, 2, 2, 3}[up("summon")];
    }

    @Override
    protected Mob createGuardian(ServerLevel level) {
        return ModEntityTypes.GUARDIAN_IRON_GOLEM.get().create(level);
    }

    @Override
    public CompoundTag buildStats() {
        int s = up("summon"), a = up("shield"), b = up("destroy"), e = up("enchant");
        double scale = levelScale();
        double hp = 60.0D, dmg = 10.0D, kbRes = 0.5D, thorns = 0.0D, extraKb = 0.0D, protect = 0.0D;
        int resist = -1, slamInterval = 0;
        float slamDmg = 0.0F, slamRadius = 0.0F;
        boolean fire = false, taunt = false, glint = false;

        // 방패 루트
        if (a >= 1) hp += 30.0D;
        if (a >= 2) resist = 0;
        if (a >= 3) thorns = 0.3D;
        if (a >= 4) { hp += 50.0D; kbRes = 1.0D; }
        if (a >= 5) { hp += 60.0D; resist = 1; taunt = true; }
        // 파괴 루트
        if (b >= 1) dmg *= 1.3D;
        if (b >= 2) fire = true;
        if (b >= 3) extraKb += 1.0D;
        if (b >= 4) { dmg *= 1.25D; slamInterval = 100; slamDmg = 5.0F; slamRadius = 3.0F; }
        if (b >= 5) { dmg *= 1.25D; slamInterval = 60; slamDmg = 8.0F; slamRadius = 4.0F; }
        // 인챈트
        if (e >= 1) dmg += 2.0D;
        if (e >= 2) fire = true;
        if (e >= 3) extraKb += 0.5D;
        if (e >= 4) protect = 0.2D;
        if (e >= 5) { dmg += 2.0D; protect = 0.3D; glint = true; }

        CompoundTag t = new CompoundTag();
        t.putDouble("hp", hp * scale);
        t.putDouble("dmg", dmg * scale);
        t.putDouble("kbRes", kbRes);
        t.putDouble("thorns", thorns);
        t.putDouble("extraKb", extraKb);
        t.putDouble("protect", protect);
        t.putInt("resist", resist);
        t.putInt("slamInterval", slamInterval);
        t.putFloat("slamDmg", (float) (slamDmg * scale));
        t.putFloat("slamRadius", slamRadius);
        t.putBoolean("fire", fire);
        t.putBoolean("taunt", taunt);
        t.putBoolean("glint", glint);
        t.putInt("lifetime", new int[]{60, 60, 75, 90, 120, -1}[s] * 20);
        return t;
    }

    @Override
    protected void applyStats(Mob guardian, CompoundTag stats) {
        if (guardian instanceof GuardianIronGolem g) g.applyStats(stats);
    }
}
