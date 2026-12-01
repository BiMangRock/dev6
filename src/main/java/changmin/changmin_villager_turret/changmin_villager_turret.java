package changmin.changmin_villager_turret;

import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.registry.ModBlocks;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.registry.ModPotions;
import changmin.changmin_villager_turret.util.BetterBrewingRecipe;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import software.bernie.geckolib3.GeckoLib;

/**
 * 메인 모드 클래스 (서버·클라이언트 공통)
 *
 * 등록 위치 안내
 *   - 엔티티 능력치: registry/ModEvents
 *   - 엔티티 렌더러: client/ClientModEvents (클라이언트 전용, 이 클래스는 클라이언트 코드를 참조하지 않습니다)
 */
@Mod(changmin_villager_turret.MODID)
public class changmin_villager_turret {
    public static final String MODID = "changmin_villager_turret";
    private static final Logger LOGGER = LogUtils.getLogger();

    public changmin_villager_turret() {
        GeckoLib.initialize();
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModEntityTypes.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModEffects.register(modEventBus);
        ModPotions.register(modEventBus); // 💡 포션 레지스트리 버스 등록 추가

        // ⚙️ 밸런스·성능 설정 파일 등록 (월드마다 serverconfig/changmin_villager_turret-server.toml 자동 생성, 클라이언트에 동기화)
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
                net.minecraftforge.fml.config.ModConfig.Type.SERVER,
                changmin.changmin_villager_turret.config.TurretConfig.SPEC);

        modEventBus.addListener(this::setup);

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
}
