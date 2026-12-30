package changmin.changmin_villager_turret.test;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.config.TurretConfig;
import changmin.changmin_villager_turret.feature.affix.AffixData;
import changmin.changmin_villager_turret.feature.affix.WaveMobs;
import changmin.changmin_villager_turret.feature.hero.healer_hero.HealerHeroEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretInteractionHandler;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretRanges;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.resource_villager1.ResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretShooter;
import changmin.changmin_villager_turret.feature.turret.villager_turret.TurretShooter;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.feature.wave.WaveDirector;
import changmin.changmin_villager_turret.feature.wave.WaveMutation;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * 🧪 게임 안 자동 테스트 (Forge GameTest). 실행: gradlew runGameTestServer
 *
 * 고친 버그가 다시 생기지 않는지 확인합니다. 이 클래스는 배포용 jar에 들어가지 않습니다.
 * 터렛 사거리 안에 다른 테스트의 몹이 들어오지 않도록, 테스트마다 batch를 다르게 해서 하나씩 실행합니다.
 */
@GameTestHolder(changmin_villager_turret.MODID)
@PrefixGameTestTemplate(false)
public class TurretGameTests {

    private static final String FLOOR = "empty_floor"; // 24x6x5, 바닥만 있는 빈 공간

    // ── 도우미 ──

    /** 이전 테스트가 남긴 엔티티를 치우고, 번개 화재가 가능한 난이도로 맞춥니다. */
    private static void prepare(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80.0D);
        helper.getLevel().getEntitiesOfClass(Entity.class, area, e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    private static <T extends Mob> T spawnStill(GameTestHelper helper, EntityType<T> type, double x) {
        T mob = type.create(helper.getLevel());
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 2, 2))).add(x, 0.0D, 0.0D);
        mob.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        mob.setNoAi(true);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** AI가 켜진 엔티티 (터렛이 직접 표적을 찾아 쏘는 테스트용) */
    private static <T extends Mob> T spawnActive(GameTestHelper helper, EntityType<T> type, double x) {
        T mob = spawnStill(helper, type, x);
        mob.setNoAi(false);
        return mob;
    }

    private static Husk toughHusk(GameTestHelper helper, double x) {
        Husk husk = spawnStill(helper, EntityType.HUSK, x);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
        husk.setHealth(200.0F);
        return husk;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new net.minecraft.gametest.framework.GameTestAssertException(message);
    }

    // ── 디스폰·소유자·회수 ──

    @GameTest(template = FLOOR, batch = "despawn")
    public static void placedEntitiesNeverDespawn(GameTestHelper helper) {
        List<EntityType<? extends Mob>> types = List.of(
                ModEntityTypes.VILLAGER_TURRET.get(), ModEntityTypes.TRIDENT_TURRET.get(), ModEntityTypes.TANKER_TURRET.get(),
                ModEntityTypes.HEALER_TURRET.get(), ModEntityTypes.LIGHTNING_WIZARD.get(), ModEntityTypes.PLASMA_WIZARD.get(),
                ModEntityTypes.BEE_SUMMONER_TURRET.get(), ModEntityTypes.RESOURCE_VILLAGER.get(),
                ModEntityTypes.RESOURCE_VILLAGER_EASY.get(), ModEntityTypes.HEALER_HERO.get(), ModEntityTypes.GODDESS_OF_FLAME.get());
        for (EntityType<? extends Mob> type : types) {
            Mob mob = type.create(helper.getLevel());
            check(!mob.removeWhenFarAway(200.0D * 200.0D), EntityType.getKey(type) + " 이(가) 멀어지면 사라집니다");
        }
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "owner")
    public static void onlyOwnerCanManage(GameTestHelper helper) {
        prepare(helper);
        VillagerTurretEntity turret = spawnStill(helper, ModEntityTypes.VILLAGER_TURRET.get(), 2);
        Player player = helper.makeMockPlayer();
        TurretOwnership.setOwner(turret, UUID.randomUUID(), "other");
        check(!TurretOwnership.canManage(player, turret), "소유자가 아닌데 관리할 수 있습니다");
        TurretOwnership.setOwner(turret, player.getUUID(), "me");
        check(TurretOwnership.canManage(player, turret), "소유자가 관리할 수 없습니다");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "totem")
    public static void healerHeroCountsExistingTotems(GameTestHelper helper) {
        prepare(helper);
        HealerHeroEntity hero = spawnStill(helper, ModEntityTypes.HEALER_HERO.get(), 2);
        HealerTurretEntity totem = spawnStill(helper, ModEntityTypes.HEALER_TURRET.get(), 5);
        totem.setOwnerUUID(hero.getUUID());
        helper.runAfterDelay(25, () -> {
            check(hero.getSummonedTurretsCount() == 1, "이미 있는 토템을 세지 못합니다: " + hero.getSummonedTurretsCount());
            helper.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "busy")
    public static void tradingTurretRejectsSecondPlayer(GameTestHelper helper) {
        prepare(helper);
        TridentTurretEntity turret = spawnStill(helper, ModEntityTypes.TRIDENT_TURRET.get(), 2);
        Player first = helper.makeMockPlayer();
        Player second = helper.makeMockPlayer();
        turret.setTradingPlayer(first);
        check(MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(second, InteractionHand.MAIN_HAND, turret)),
                "다른 플레이어가 거래 상대를 덮어쓸 수 있습니다");
        check(!MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(first, InteractionHand.MAIN_HAND, turret)),
                "거래 중인 본인이 막힙니다");
        helper.succeed();
    }

    // ── 주민 터렛 ──

    @GameTest(template = FLOOR, batch = "arrow_ally", timeoutTicks = 100)
    public static void turretArrowPassesThroughVillager(GameTestHelper helper) {
        prepare(helper);
        VillagerTurretEntity turret = spawnStill(helper, ModEntityTypes.VILLAGER_TURRET.get(), 2);
        turret.setNoGravityEnabled(1);
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 5);
        Husk husk = toughHusk(helper, 8);
        TurretShooter.shootSingleArrow(turret, husk, 2, 0.0F);
        helper.runAfterDelay(30, () -> {
            check(villager.getHealth() == villager.getMaxHealth(), "주민이 터렛 화살에 맞았습니다");
            check(husk.getHealth() < husk.getMaxHealth(), "화살이 주민 뒤의 좀비에게 닿지 못했습니다");
            helper.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "arrow_poison", timeoutTicks = 100)
    public static void poisonAndStunArrowsAffectUndead(GameTestHelper helper) {
        prepare(helper);
        VillagerTurretEntity turret = spawnStill(helper, ModEntityTypes.VILLAGER_TURRET.get(), 2);
        turret.setNoGravityEnabled(1);
        turret.setPoisonLevel(2);
        turret.setSlownessLevel(5);
        Husk husk = toughHusk(helper, 6);
        TurretShooter.shootSingleArrow(turret, husk, 2, 0.0F);
        helper.succeedWhen(() -> {
            check(husk.hasEffect(MobEffects.POISON), "독이 바닐라 좀비에게 걸리지 않습니다");
            check(husk.hasEffect(ModEffects.STUN.get()), "감속 5레벨인데 기절하지 않습니다");
        });
    }

    @GameTest(template = FLOOR, batch = "arrow_range", timeoutTicks = 100)
    public static void villagerTurretUsesConfiguredRange(GameTestHelper helper) {
        prepare(helper);
        VillagerTurretEntity turret = spawnActive(helper, ModEntityTypes.VILLAGER_TURRET.get(), 2);
        Husk husk = toughHusk(helper, 20); // 18블록 거리 (기본 설정 20 이내, 예전 탐지 한계 16 밖)
        helper.succeedWhen(() -> check(turret.getTarget() == husk, "18블록 거리의 적을 표적으로 잡지 못합니다"));
    }

    @GameTest(template = FLOOR, batch = "arrow_reach", timeoutTicks = 100)
    public static void villagerTurretPrefersReachableTarget(GameTestHelper helper) {
        prepare(helper);
        VillagerTurretEntity turret = spawnActive(helper, ModEntityTypes.VILLAGER_TURRET.get(), 2);
        // 위협도가 높은 힐러 좀비는 기본 탄속으로 닿지 않는 거리, 일반 좀비는 닿는 거리
        Mob healer = spawnStill(helper, ModEntityTypes.HEALER_ZOMBIE.get(), 19);
        Husk husk = toughHusk(helper, 9);
        helper.succeedWhen(() -> {
            LivingEntity target = turret.getTarget();
            check(target != healer, "화살이 닿지 않는 적을 우선합니다");
            check(target == husk, "가까운 적을 표적으로 잡지 못합니다");
        });
    }

    // ── 삼지창 터렛 ──

    @GameTest(template = FLOOR, batch = "trident_damage", timeoutTicks = 100)
    public static void tridentDamageUpgradeAppliesToEveryHit(GameTestHelper helper) {
        prepare(helper);
        TridentTurretEntity turret = spawnStill(helper, ModEntityTypes.TRIDENT_TURRET.get(), 2);
        turret.setDamageLevel(8); // 9 + 8 * 2.5 = 29
        Husk husk = toughHusk(helper, 7);
        TridentTurretShooter.shootTarget(turret, husk);
        helper.succeedWhen(() -> check(husk.getMaxHealth() - husk.getHealth() > 20.0F,
                "강화된 피해가 적용되지 않습니다. 받은 피해: " + (husk.getMaxHealth() - husk.getHealth())));
    }

    @GameTest(template = FLOOR, batch = "trident_range", timeoutTicks = 100)
    public static void tridentRangeUpgradeExtendsTargeting(GameTestHelper helper) {
        prepare(helper);
        TridentTurretEntity turret = spawnActive(helper, ModEntityTypes.TRIDENT_TURRET.get(), 2);
        turret.setRangeLevel(1); // 20블록
        Husk husk = toughHusk(helper, 20);
        helper.succeedWhen(() -> check(turret.getTarget() == husk, "사거리 업그레이드가 표적 탐지에 반영되지 않습니다"));
    }

    @GameTest(template = FLOOR, batch = "trident_lightning", timeoutTicks = 100)
    public static void lightningTridentIsSafeForBase(GameTestHelper helper) {
        prepare(helper);
        TridentTurretEntity turret = spawnStill(helper, ModEntityTypes.TRIDENT_TURRET.get(), 2);
        turret.setLightningLevel(1);
        Husk husk = toughHusk(helper, 7);
        Husk nearby = toughHusk(helper, 9);
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 5.5D);
        TridentTurretShooter.shootTarget(turret, husk);
        helper.runAfterDelay(40, () -> {
            check(husk.getHealth() < husk.getMaxHealth(), "삼지창이 맞지 않았습니다");
            check(nearby.getHealth() < nearby.getMaxHealth(), "번개가 근처 좀비에게 피해를 주지 않습니다");
            check(villager.isAlive() && !villager.isRemoved() && villager.getHealth() == villager.getMaxHealth(),
                    "근처 주민이 번개에 맞거나 마녀로 변했습니다");
            for (int x = 0; x < 24; x++) {
                for (int z = 0; z < 5; z++) {
                    BlockPos pos = new BlockPos(x, 2, z);
                    check(!helper.getBlockState(pos).is(Blocks.FIRE), "번개 때문에 불이 붙었습니다: " + pos);
                }
            }
            helper.succeed();
        });
    }

    // ── 벌 소환사 ──

    @GameTest(template = FLOOR, batch = "bee_range", timeoutTicks = 100)
    public static void beeRangeUpgradeExtendsTargeting(GameTestHelper helper) {
        prepare(helper);
        BeeSummonerTurretEntity turret = spawnActive(helper, ModEntityTypes.BEE_SUMMONER_TURRET.get(), 2);
        turret.setRangeLevel(1); // 20블록
        Husk husk = toughHusk(helper, 20);
        helper.succeedWhen(() -> check(turret.getTarget() == husk, "사거리 업그레이드가 표적 탐지에 반영되지 않습니다"));
    }

    @GameTest(template = FLOOR, batch = "bee_xp")
    public static void beeKillGivesTurretXp(GameTestHelper helper) {
        prepare(helper);
        BeeSummonerTurretEntity turret = spawnStill(helper, ModEntityTypes.BEE_SUMMONER_TURRET.get(), 2);
        SummonedBeeEntity bee = spawnStill(helper, ModEntityTypes.SUMMONED_BEE.get(), 4);
        bee.setParentTurret(turret);
        Husk husk = spawnStill(helper, EntityType.HUSK, 6);
        husk.setHealth(1.0F);
        bee.doHurtTarget(husk);
        check(husk.isDeadOrDying(), "벌이 좀비를 잡지 못했습니다");
        check(turret.getTurretLevel() == 2, "벌의 처치가 터렛 경험치로 들어가지 않습니다"); // 첫 레벨업은 경험치 1
        helper.succeed();
    }

    // ── 사거리 표시 ──

    @GameTest(template = FLOOR, batch = "range_display")
    public static void displayedRangesMatchActualTargeting(GameTestHelper helper) {
        prepare(helper);
        VillagerTurretEntity villager = spawnStill(helper, ModEntityTypes.VILLAGER_TURRET.get(), 2);
        check(TurretRanges.detectionRange(villager) == TurretConfig.attackRange(), "주민 터렛 탐지 거리 표시가 설정과 다릅니다");
        check(TurretRanges.currentRange(villager) == villager.getArrowReach(), "주민 터렛 사거리 표시가 화살이 닿는 거리와 다릅니다");
        check(TurretRanges.currentRange(villager) == TurretRanges.defaultRange(villager.getType()), "설치 전후 사거리 표시가 다릅니다");
        villager.setNoGravityEnabled(1);
        check(TurretRanges.currentRange(villager) == TurretConfig.attackRange(), "무중력 화살의 사거리 표시가 설정과 다릅니다");

        TridentTurretEntity trident = spawnStill(helper, ModEntityTypes.TRIDENT_TURRET.get(), 4);
        trident.setRangeLevel(2);
        BeeSummonerTurretEntity bee = spawnStill(helper, ModEntityTypes.BEE_SUMMONER_TURRET.get(), 6);
        bee.setRangeLevel(1);
        List<AbstractTurretEntity> turrets = List.of(trident, bee,
                spawnStill(helper, ModEntityTypes.TANKER_TURRET.get(), 8),
                spawnStill(helper, ModEntityTypes.LIGHTNING_WIZARD.get(), 10),
                spawnStill(helper, ModEntityTypes.PLASMA_WIZARD.get(), 12));
        for (AbstractTurretEntity turret : turrets) {
            check(TurretRanges.detectionRange(turret) == turret.getAttributeValue(Attributes.FOLLOW_RANGE),
                    "탐지 거리 표시가 실제와 다릅니다: " + turret.getType());
        }
        helper.succeed();
    }

    // ── 웨이브 (1.20.1 전용) ──

    @GameTest(template = FLOOR, batch = "blood_moon")
    public static void bloodMoonKeepsDayCount(GameTestHelper helper) {
        prepare(helper);
        ResourceVillagerEntity villager = spawnStill(helper, ModEntityTypes.RESOURCE_VILLAGER.get(), 2);
        CompoundTag data = villager.getPersistentData();
        ListTag mutations = new ListTag();
        mutations.add(StringTag.valueOf(WaveMutation.BLOOD_MOON.id));
        data.putBoolean("cvt_wave_active", true);
        data.put("cvt_wave_muts", mutations);
        villager.tickCount = 20; // 효과는 1초마다 적용

        long before = helper.getLevel().getDayTime();
        helper.getLevel().setDayTime(5 * 24000L + 1000L);
        WaveDirector.tick(villager, true, 1);
        long after = helper.getLevel().getDayTime();
        helper.getLevel().setDayTime(before);

        check(after == 5 * 24000L + 18000L, "핏빛 달이 날짜를 바꿉니다: " + after);
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "wave_repack")
    public static void waveZombiesStillCountAfterRepacking(GameTestHelper helper) {
        prepare(helper);
        ResourceVillagerEntity villager = spawnStill(helper, ModEntityTypes.RESOURCE_VILLAGER.get(), 2);
        Husk zombie = spawnStill(helper, EntityType.HUSK, 6);
        AffixData.setWaveOwner(zombie, AffixData.waveId(villager));

        CompoundTag packed = TurretInteractionHandler.packTurret(villager).getTag().getCompound("EntityTag");
        villager.discard();
        ResourceVillagerEntity placed = spawnStill(helper, ModEntityTypes.RESOURCE_VILLAGER.get(), 3);
        UUID newId = placed.getUUID();
        Vec3 pos = placed.position();
        placed.load(packed);
        placed.setUUID(newId);
        placed.setPos(pos);

        check(WaveMobs.countAlive(helper.getLevel(), placed) == 1, "재설치한 자원 주민이 기존 웨이브 좀비를 세지 않습니다");
        helper.succeed();
    }
}
