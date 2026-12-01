package changmin.changmin_villager_turret.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 😨 위축: 이 효과에 걸린 몹이 주는 피해가 줄어듭니다.
 * 감소량은 증폭(amplifier = 마법부여 레벨 - 1)에 따라 30/40/50/60/75%.
 * 실제 감소는 WeaponEnchantHandler(LivingHurtEvent)에서 처리합니다.
 */
public class CowerEffect extends MobEffect {
    private static final float[] REDUCTION = {0.30F, 0.40F, 0.50F, 0.60F, 0.75F};

    public CowerEffect() {
        super(MobEffectCategory.HARMFUL, 0x8C7BA8);
    }

    public static float reduction(int amplifier) {
        return REDUCTION[Math.max(0, Math.min(REDUCTION.length - 1, amplifier))];
    }
}
