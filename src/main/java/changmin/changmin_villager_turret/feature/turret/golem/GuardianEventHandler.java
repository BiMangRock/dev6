package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.feature.enchant.BowEnchantHandler;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 수호자 공통 이벤트: 처치 경험치는 터렛에게, 눈골렘 눈 깔기 금지 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuardianEventHandler {

    private GuardianEventHandler() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (event.isCanceled() || !(dead.level() instanceof ServerLevel sl)) return;
        Entity killer = event.getSource().getEntity();
        if (killer instanceof Mob guardian && IZombieTribe.isZombieTribe(dead)) {
            GolemTurretEntity turret = GuardianCommon.owner(guardian, sl);
            if (turret != null) turret.addXp(1);
        }
    }

    /** 수호 눈골렘은 지나간 자리에 눈을 깔지 않음 */
    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity() instanceof GuardianSnowGolem) event.setResult(Event.Result.DENY);
    }

    /** 물약 루트 Ⅴ 잔류 구름 (적에게만) */
    static void addCloud(ServerLevel sl, Vec3 pos, MobEffectInstance effect, int ticks) {
        BowEnchantHandler.addCloud(sl, pos, effect, ticks);
    }
}
