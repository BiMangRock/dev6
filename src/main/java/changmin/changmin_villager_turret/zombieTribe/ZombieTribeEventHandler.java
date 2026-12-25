package changmin.changmin_villager_turret.zombieTribe;

import changmin.changmin_villager_turret.registry.ModEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ZombieTribeEventHandler {

    /** 분노에 걸린 좀비는 같은 편도 공격할 수 있습니다. */
    private static boolean isEnraged(LivingEntity entity) {
        return entity.hasEffect(ModEffects.RAGE.get());
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();

        if (attacker instanceof LivingEntity livingAttacker && !isEnraged(livingAttacker)) {
            if (IZombieTribe.isZombieTribe(victim) && IZombieTribe.isZombieTribe(livingAttacker)) {
                event.setAmount(0.0F);
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity attacker = event.getEntity();
        LivingEntity newTarget = event.getNewTarget();

        if (newTarget != null && IZombieTribe.isZombieTribe(attacker) && !isEnraged(attacker)) {
            if (IZombieTribe.isZombieTribe(newTarget)) {
                event.setCanceled(true);
            }
        }
    }
}