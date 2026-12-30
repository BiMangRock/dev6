package changmin.changmin_villager_turret;

import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.assassin2.Assassin2Entity;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.RagedAngelZombieEntity;

import changmin.changmin_villager_turret.feature.zombie.zombie_commander.*;
import changmin.changmin_villager_turret.registry.*;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretRenderer;
import changmin.changmin_villager_turret.feature.turret.resource_villager1.ResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.resource_villager1.ResourceVillagerRenderer;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerRenderer;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretRenderer;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretRenderer;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardRenderer;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.*;
import changmin.changmin_villager_turret.feature.zombie.healer_zombie.*;

// 🆕 벌 소환사 터렛 관련 패키지 일괄 임포트 추가
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.*;
import changmin.changmin_villager_turret.feature.turret.goddess_of_flame.*;
import changmin.changmin_villager_turret.util.BetterBrewingRecipe;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import changmin.changmin_villager_turret.feature.zombie.assassin2.Assassin2Renderer;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.*;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.*;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.*;
import changmin.changmin_villager_turret.feature.turret.store.*;
import changmin.changmin_villager_turret.feature.zombie.assassin2.*;

import changmin.changmin_villager_turret.feature.zombie.creaking.*;

import changmin.changmin_villager_turret.feature.zombie.demon1.*;

import changmin.changmin_villager_turret.feature.hero.healer_hero.*;

@Mod(changmin_villager_turret.MODID)
public class changmin_villager_turret {
    public static final String MODID = "changmin_villager_turret";
    private static final Logger LOGGER = LogUtils.getLogger();

    public changmin_villager_turret() {
        // GeckoLib 4는 스스로 초기화되므로 GeckoLib.initialize() 호출이 필요 없습니다.
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModEntityTypes.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModEffects.register(modEventBus);
        ModPotions.register(modEventBus); // 💡 포션 레지스트리 버스 등록 추가
        changmin.changmin_villager_turret.feature.enchant.ModEnchantments.register(modEventBus); // ✨ 마법부여 14종

        // ⚙️ 밸런스·성능 설정 파일 등록 (월드마다 serverconfig/changmin_villager_turret-server.toml 자동 생성, 클라이언트에 동기화)
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
                net.minecraftforge.fml.config.ModConfig.Type.SERVER,
                changmin.changmin_villager_turret.config.TurretConfig.SPEC);

        modEventBus.addListener(this::setup);
        modEventBus.addListener(this::clientSetup);

        MinecraftForge.EVENT_BUS.register(this);
    }

    private void setup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // 💡 [컴파일 에러 우회 해결]: 포지 공식 레지스트리에 헬퍼 객체를 등록하여 private 제한을 우회합니다.
            // 조합 공식: 어색한 물약(AWKWARD) + 레드스톤 가루(REDSTONE) ➔ 우리가 등록한 분노 물약(RAGE_POTION)
            BrewingRecipeRegistry.addRecipe(new BetterBrewingRecipe(
                    net.minecraft.world.item.alchemy.Potions.AWKWARD,
                    net.minecraft.world.item.Items.REDSTONE,
                    ModPotions.RAGE_POTION.get()
            ));

            // 💡 벌 소환사 터렛 내부에서 소환할 벌의 EntityType이 null이 되지 않도록 연동합니다.
            BeeSummonerTurretEntity.SUMMONED_BEE_TYPE = ModEntityTypes.SUMMONED_BEE.get();
        });
        LOGGER.info("changmin_villager_turret Setup Complete");
    }

    private void clientSetup(final FMLClientSetupEvent event) {
        EntityRenderers.register(ModEntityTypes.VILLAGER_TURRET.get(), VillagerTurretRenderer::new);
        EntityRenderers.register(ModEntityTypes.RESOURCE_VILLAGER.get(), ResourceVillagerRenderer::new);
        EntityRenderers.register(ModEntityTypes.HEALER_TURRET.get(), HealerRenderer::new);
        EntityRenderers.register(ModEntityTypes.TRIDENT_TURRET.get(), TridentTurretRenderer::new);
        EntityRenderers.register(ModEntityTypes.TANKER_TURRET.get(), TankerTurretRenderer::new);
        EntityRenderers.register(ModEntityTypes.LIGHTNING_WIZARD.get(), LightningWizardRenderer::new);
        EntityRenderers.register(ModEntityTypes.LIGHTNING_PROJECTILE.get(), NoopRenderer::new);

        // 🆕 플라즈마 마법사 및 게코립 3D 투사체 렌더러 등록 추가
        EntityRenderers.register(ModEntityTypes.PLASMA_WIZARD.get(), PlasmaWizardRenderer::new);
        EntityRenderers.register(ModEntityTypes.PLASMA_ORB.get(), PlasmaOrbRenderer::new);

        EntityRenderers.register(ModEntityTypes.ASSASSIN2.get(), Assassin2Renderer::new);

        // 🆕 벌 소환사 터렛 및 소환되는 벌 클라이언트 렌더러 등록
        EntityRenderers.register(ModEntityTypes.BEE_SUMMONER_TURRET.get(), BeeSummonerTurretRenderer::new);
        EntityRenderers.register(ModEntityTypes.SUMMONED_BEE.get(), SummonedBeeRenderer::new);

        EntityRenderers.register(ModEntityTypes.ANGEL_ZOMBIE.get(), AngelZombieRenderer::new);
        EntityRenderers.register(ModEntityTypes.ANGEL_ZOMBIE_ARROW.get(), net.minecraft.client.renderer.entity.TippableArrowRenderer::new);


        // 🆕 도넛 충격파 전용 렌더러 등록
        EntityRenderers.register(ModEntityTypes.SHOCKWAVE.get(), ShockwaveRenderer::new);

        // clientSetup 메서드 안에 추가
        EntityRenderers.register(ModEntityTypes.APOSTLE_OF_THE_END.get(), ApostleOfTheEndRenderer::new);

        EntityRenderers.register(ModEntityTypes.RAGED_ANGEL_ZOMBIE.get(), RagedAngelZombieRenderer::new);
        EntityRenderers.register(ModEntityTypes.RAGED_SHOCKWAVE.get(), RagedShockwaveRenderer::new);
        EntityRenderers.register(ModEntityTypes.SWORD_GHOUL.get(), SwordGhoulRenderer::new);

        EntityRenderers.register(ModEntityTypes.CREAKING.get(), CreakingRenderer::new);
        EntityRenderers.register(ModEntityTypes.DEMON1.get(), Demon1Renderer::new);
        EntityRenderers.register(ModEntityTypes.DEMON1_BAT.get(), Demon1BatRenderer::new);

        EntityRenderers.register(ModEntityTypes.GODDESS_OF_FLAME.get(), GoddessOfFlameRenderer::new);
        // 바닐라의 다목적 투척형 아이템 렌더러를 투사체에 바로 연결하여 렌더링
        EntityRenderers.register(ModEntityTypes.GODDESS_FIREBALL.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);

        EntityRenderers.register(ModEntityTypes.ZOMBIE_COMMANDER.get(), ZombieCommanderRenderer::new);

        // 💡 에러 해결: 전용 렌더러(위에서 만든 것)를 사용하여 등록
        EntityRenderers.register(ModEntityTypes.COMMANDER_MAGGOT.get(), ZombieCommanderMaggotRenderer::new);

        // 투사체는 슬라임볼(바닐라 아이템) 모델을 사용하도록 등록
        EntityRenderers.register(ModEntityTypes.COMMANDER_PROJECTILE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);


        EntityRenderers.register(ModEntityTypes.HEALER_ZOMBIE.get(), HealerZombieRenderer::new);

        EntityRenderers.register(ModEntityTypes.HEALER_HERO.get(), HealerHeroRenderer::new);
        EntityRenderers.register(ModEntityTypes.LOVE_PROJECTILE.get(), LoveProjectileRenderer::new);

        EntityRenderers.register(ModEntityTypes.TURRET_STORE.get(), TurretStoreRenderer::new);
        EntityRenderers.register(ModEntityTypes.DECOY.get(), changmin.changmin_villager_turret.client.DecoyRenderer::new);
        EntityRenderers.register(ModEntityTypes.IRON_GOLEM_TURRET.get(), changmin.changmin_villager_turret.feature.turret.golem.GolemTurretRenderer::new);
        EntityRenderers.register(ModEntityTypes.SNOW_GOLEM_TURRET.get(), changmin.changmin_villager_turret.feature.turret.golem.GolemTurretRenderer::new);
        EntityRenderers.register(ModEntityTypes.GUARDIAN_IRON_GOLEM.get(), net.minecraft.client.renderer.entity.IronGolemRenderer::new);
        EntityRenderers.register(ModEntityTypes.GUARDIAN_SNOW_GOLEM.get(), net.minecraft.client.renderer.entity.SnowGolemRenderer::new);
        EntityRenderers.register(ModEntityTypes.GUARDIAN_SNOWBALL.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);

        EntityRenderers.register(ModEntityTypes.RESOURCE_VILLAGER_EASY.get(), changmin.changmin_villager_turret.feature.turret.resource_easy.ResourceVillagerEasyRenderer::new);


    }

    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModEventBusEvents {

        @SubscribeEvent
        public static void onAttributeCreate(EntityAttributeCreationEvent event) {
            event.put(ModEntityTypes.VILLAGER_TURRET.get(), VillagerTurretEntity.createAttributes().build());
            event.put(ModEntityTypes.RESOURCE_VILLAGER.get(), ResourceVillagerEntity.createAttributes().build());
            event.put(ModEntityTypes.HEALER_TURRET.get(), HealerTurretEntity.createAttributes().build());
            event.put(ModEntityTypes.TRIDENT_TURRET.get(), TridentTurretEntity.createAttributes().build());
            event.put(ModEntityTypes.TANKER_TURRET.get(), TankerTurretEntity.createAttributes().build());
            event.put(ModEntityTypes.LIGHTNING_WIZARD.get(), LightningWizardEntity.createAttributes().build());

            // 🆕 플라즈마 마법사 기본 능력치 정식 매핑 등록
            event.put(ModEntityTypes.PLASMA_WIZARD.get(), PlasmaWizardEntity.createAttributes().build());

            event.put(ModEntityTypes.ASSASSIN2.get(), Assassin2Entity.createAttributes().build());

            // 🆕 벌 소환사 터렛 및 소환되는 벌의 기본 능력치 정보 등록
            event.put(ModEntityTypes.BEE_SUMMONER_TURRET.get(), BeeSummonerTurretEntity.createAttributes().build());
            event.put(ModEntityTypes.SUMMONED_BEE.get(), SummonedBeeEntity.createAttributes().build());

            event.put(ModEntityTypes.ANGEL_ZOMBIE.get(), AngelZombieEntity.createAttributes().build());

            // onAttributeCreate 메서드 안에 추가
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
            event.put(ModEntityTypes.DECOY.get(), changmin.changmin_villager_turret.feature.enchant.DecoyEntity.createAttributes().build());
            event.put(ModEntityTypes.IRON_GOLEM_TURRET.get(), changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity.createAttributes().build());
            event.put(ModEntityTypes.SNOW_GOLEM_TURRET.get(), changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity.createAttributes().build());
            event.put(ModEntityTypes.GUARDIAN_IRON_GOLEM.get(), net.minecraft.world.entity.animal.IronGolem.createAttributes().build());
            event.put(ModEntityTypes.GUARDIAN_SNOW_GOLEM.get(), net.minecraft.world.entity.animal.SnowGolem.createAttributes().build());

            event.put(ModEntityTypes.RESOURCE_VILLAGER_EASY.get(),
                    changmin.changmin_villager_turret.feature.turret.resource_easy.
                            ResourceVillagerEasyEntity.createAttributes().build());

        }
    }
}