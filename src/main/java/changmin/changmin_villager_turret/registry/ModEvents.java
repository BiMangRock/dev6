package changmin.changmin_villager_turret.registry;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.hero.healer_hero.HealerHeroEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.goddess_of_flame.GoddessOfFlameEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.feature.turret.resource_easy.ResourceVillagerEasyEntity;
import changmin.changmin_villager_turret.feature.turret.resource_villager1.ResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelZombieEntity;
import changmin.changmin_villager_turret.feature.zombie.assassin2.Assassin2Entity;
import changmin.changmin_villager_turret.feature.zombie.creaking.CreakingEntity;
import changmin.changmin_villager_turret.feature.zombie.demon1.Demon1Entity;
import changmin.changmin_villager_turret.feature.zombie.healer_zombie.HealerZombieEntity;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.RagedAngelZombieEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie_commander.ZombieCommanderEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie_commander.ZombieCommanderMaggotEntity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 🧬 모든 엔티티 능력치(체력·속도 등) 등록 (MOD 버스)
 *
 * 예전에는 좀비 보스만 여기 있고 나머지는 메인 클래스 안에 있었습니다. 이제 한 곳에서 관리합니다.
 * 렌더러는 client/ClientModEvents에서 등록합니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEvents {

    private ModEvents() {}

    @SubscribeEvent
    public static void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntityTypes.ZOMBIE_BOSS.get(), ZombieBossEntity.createAttributes().build());
        event.put(ModEntityTypes.VILLAGER_TURRET.get(), VillagerTurretEntity.createAttributes().build());
        event.put(ModEntityTypes.RESOURCE_VILLAGER.get(), ResourceVillagerEntity.createAttributes().build());
        event.put(ModEntityTypes.HEALER_TURRET.get(), HealerTurretEntity.createAttributes().build());
        event.put(ModEntityTypes.TRIDENT_TURRET.get(), TridentTurretEntity.createAttributes().build());
        event.put(ModEntityTypes.TANKER_TURRET.get(), TankerTurretEntity.createAttributes().build());
        event.put(ModEntityTypes.LIGHTNING_WIZARD.get(), LightningWizardEntity.createAttributes().build());
        event.put(ModEntityTypes.PLASMA_WIZARD.get(), PlasmaWizardEntity.createAttributes().build());
        event.put(ModEntityTypes.ASSASSIN2.get(), Assassin2Entity.createAttributes().build());
        event.put(ModEntityTypes.BEE_SUMMONER_TURRET.get(), BeeSummonerTurretEntity.createAttributes().build());
        event.put(ModEntityTypes.SUMMONED_BEE.get(), SummonedBeeEntity.createAttributes().build());
        event.put(ModEntityTypes.ANGEL_ZOMBIE.get(), AngelZombieEntity.createAttributes().build());
        event.put(ModEntityTypes.APOSTLE_OF_THE_END.get(), ApostleOfTheEndEntity.createAttributes().build());
        event.put(ModEntityTypes.RAGED_ANGEL_ZOMBIE.get(), RagedAngelZombieEntity.createAttributes().build());
        event.put(ModEntityTypes.CREAKING.get(), CreakingEntity.createAttributes().build());
        event.put(ModEntityTypes.DEMON1.get(), Demon1Entity.createAttributes().build());
        event.put(ModEntityTypes.GODDESS_OF_FLAME.get(), GoddessOfFlameEntity.createAttributes().build());
        event.put(ModEntityTypes.ZOMBIE_COMMANDER.get(), ZombieCommanderEntity.createAttributes().build());
        event.put(ModEntityTypes.COMMANDER_MAGGOT.get(), ZombieCommanderMaggotEntity.createAttributes().build());
        event.put(ModEntityTypes.HEALER_ZOMBIE.get(), HealerZombieEntity.createAttributes().build());
        event.put(ModEntityTypes.HEALER_HERO.get(), HealerHeroEntity.createAttributes().build());
        event.put(ModEntityTypes.TURRET_STORE.get(), TurretStoreEntity.createAttributes().build());
        event.put(ModEntityTypes.RESOURCE_VILLAGER_EASY.get(), ResourceVillagerEasyEntity.createAttributes().build());
    }
}
