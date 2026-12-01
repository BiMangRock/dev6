package changmin.changmin_villager_turret.ally;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent; // 신형 이벤트로 변경
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class AllyEventHandler {

    /**
     * 아군끼리 오가는 피해인지 판정합니다.
     *   1. 아군 → 아군
     *   2. 플레이어 → 아군 (플레이어 오사 방지)
     *   3. 아군 → 플레이어 (터렛 오인 사격 방지)
     *   4. 아군 → 바닐라 주민 (마을 주민 오인 사격 방지)
     * 플레이어끼리(PvP)나 플레이어 → 바닐라 주민은 바닐라 그대로 둡니다.
     */
    public static boolean isFriendlyFire(LivingEntity victim, Entity attacker) {
        if (attacker == null || attacker == victim) return false;
        if (victim instanceof IAlly && (attacker instanceof IAlly || attacker instanceof Player)) return true;
        return attacker instanceof IAlly && (victim instanceof Player || victim instanceof AbstractVillager);
    }

    // 🛡️ 피격 처리 "시작 전"에 취소합니다.
    // LivingHurtEvent에서 막으면 피해량만 0이 되고 넉백·피격 무적시간·화살 소멸은 그대로 일어나서,
    // 넉백 사격에 플레이어가 날아가는 문제가 있었습니다. LivingAttackEvent는 hurt() 맨 앞에서 호출되므로 전부 막힙니다.
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (isFriendlyFire(event.getEntityLiving(), event.getSource().getEntity())) {
            event.setCanceled(true);
        }
    }

    // 다른 경로로 LivingAttackEvent를 거치지 않고 들어온 피해를 위한 2차 방어
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (isFriendlyFire(event.getEntityLiving(), event.getSource().getEntity())) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }

    // 🎯 신형 이벤트를 이용해 아군끼리 타겟 지정을 시도할 때 원천 차단
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity attacker = event.getEntityLiving();
        LivingEntity newTarget = event.getNewTarget(); // 새로 설정되려는 타겟팅 대상

        // 타겟팅을 시도하려는 주체가 아군이고, 지정하려는 대상이 있는 경우
        if (attacker instanceof IAlly && newTarget != null) {
            // 대상이 아군이거나 플레이어라면 타겟 변경 이벤트 자체를 취소(Canceled)하여 무효화!
            if (newTarget instanceof IAlly || newTarget instanceof Player) {
                event.setCanceled(true);
            }
        }
    }
}
