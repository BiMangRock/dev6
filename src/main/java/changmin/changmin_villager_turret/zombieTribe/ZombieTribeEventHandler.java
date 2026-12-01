package changmin.changmin_villager_turret.zombieTribe;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ZombieTribeEventHandler {

    private static boolean isTribeFriendlyFire(LivingEntity victim, Entity attacker) {
        return attacker instanceof LivingEntity livingAttacker
                && IZombieTribe.isZombieTribe(victim)
                && IZombieTribe.isZombieTribe(livingAttacker);
    }

    // 좀비끼리의 피해는 피격 처리 시작 전에 취소 (넉백·피격 무적시간까지 막힘)
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (isTribeFriendlyFire(event.getEntityLiving(), event.getSource().getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (isTribeFriendlyFire(event.getEntityLiving(), event.getSource().getEntity())) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity attacker = event.getEntityLiving();
        LivingEntity newTarget = event.getNewTarget();

        if (IZombieTribe.isZombieTribe(attacker) && newTarget != null) {
            if (IZombieTribe.isZombieTribe(newTarget)) {
                event.setCanceled(true);
            }
        }
    }
}
