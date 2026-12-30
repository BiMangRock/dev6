package changmin.changmin_villager_turret.feature.turret.common;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.config.TurretConfig;
import changmin.changmin_villager_turret.feature.affix.AffixData;
import changmin.changmin_villager_turret.feature.affix.AffixRewards;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTradeManager;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTradeManager;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardTradeManager;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardTradeManager;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretTradeManager;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretTradeManager;
import changmin.changmin_villager_turret.feature.turret.villager_turret.TurretTradeManager;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie_commander.ZombieCommanderMaggotEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * 🎁 모드 좀비 처치 보상: 하급 포인트 토큰
 *
 * 이 모드의 좀비 진영(IZombieTribe)을 처치하면 낮은 확률(config: rewards.tokenDropChance, 기본 3%)로
 * 하급 포인트 토큰 1개를 떨어뜨립니다.
 *   - 터렛이 잡으면: 그 터렛 종류의 토큰 (벌·골렘 수호자가 잡으면 소환한 터렛의 토큰)
 *   - 플레이어가 잡으면: 전투 터렛 7종 중 무작위 토큰
 *   - 바닐라 좀비, 좀비 커맨더의 기생 구더기(대량 소환물)는 제외
 *
 * 토큰은 터렛 레벨업 때 떨어지는 것과 같은 함수로 만들어서 업그레이드 거래에 그대로 쓸 수 있습니다.
 * 드롭 테이블(JSON)의 "플레이어가 잡았을 때" 조건으로는 터렛 처치를 처리할 수 없어서 코드로 처리합니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TurretKillRewards {

    private TurretKillRewards() {}

    /** 플레이어 처치 시 무작위로 고를 전투 터렛 7종 */
    private static final List<Supplier<? extends EntityType<? extends AbstractTurretEntity>>> COMBAT_TURRETS = List.of(
            ModEntityTypes.VILLAGER_TURRET,
            ModEntityTypes.TRIDENT_TURRET,
            ModEntityTypes.TANKER_TURRET,
            ModEntityTypes.HEALER_TURRET,
            ModEntityTypes.LIGHTNING_WIZARD,
            ModEntityTypes.PLASMA_WIZARD,
            ModEntityTypes.BEE_SUMMONER_TURRET);

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        Level level = victim.level();
        if (level.isClientSide) return;
        if (!(victim instanceof IZombieTribe) || victim instanceof ZombieCommanderMaggotEntity) return;

        // 특성(★) 좀비와 그 소환물은 AffixRewards가 따로 보상하므로 제외
        if (AffixData.hasAny(victim) || AffixData.isChild(victim)) return;

        double chance = TurretConfig.tokenDropChance();
        if (chance <= 0.0D || victim.getRandom().nextDouble() >= chance) return;

        ItemStack token = tokenFor(event.getSource().getEntity(), level, victim);
        if (token.isEmpty()) return;

        ItemEntity drop = new ItemEntity(level, victim.getX(), victim.getY() + 0.5D, victim.getZ(), token);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    private static ItemStack tokenFor(@Nullable Entity killer, Level level, LivingEntity victim) {
        // 벌·골렘 수호자가 잡았으면 소환한 터렛 기준
        AbstractTurretEntity turret = AffixRewards.resolveTurret(killer);
        if (turret != null) return lowToken(turret);
        if (killer instanceof Player) {
            EntityType<? extends AbstractTurretEntity> type =
                    COMBAT_TURRETS.get(victim.getRandom().nextInt(COMBAT_TURRETS.size())).get();
            // 토큰에 "어느 터렛용인지" 정보가 들어가므로, 월드에 추가하지 않는 임시 터렛으로 만듭니다.
            AbstractTurretEntity template = type.create(level);
            return template == null ? ItemStack.EMPTY : lowToken(template);
        }
        return ItemStack.EMPTY; // 자연사·다른 몹 등은 보상 없음
    }

    /** 각 터렛의 레벨업 드롭과 똑같은 하급 토큰 1개 */
    private static ItemStack lowToken(AbstractTurretEntity turret) {
        if (turret instanceof VillagerTurretEntity t) return TurretTradeManager.getBoundToken(t, 1);
        if (turret instanceof TridentTurretEntity t) return TridentTurretTradeManager.getBoundToken(t, 1);
        if (turret instanceof TankerTurretEntity t) return TankerTurretTradeManager.getBoundToken(t, 1);
        if (turret instanceof LightningWizardEntity t) return LightningWizardTradeManager.getBoundToken(t, 1);
        if (turret instanceof BeeSummonerTurretEntity t) return BeeSummonerTradeManager.getBoundToken(t, 1);
        if (turret instanceof PlasmaWizardEntity t) return PlasmaWizardTradeManager.getBoundToken(t, 1, 0);
        if (turret instanceof HealerTurretEntity t) return HealerTradeManager.getBoundToken(t, 1, 0);
        if (turret instanceof GolemTurretEntity t) return new ItemStack(t.tokens()[0]);
        return ItemStack.EMPTY;
    }
}
