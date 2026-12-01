package changmin.changmin_villager_turret.feature.stats;

import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import changmin.changmin_villager_turret.feature.wave.WaveDirector;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * 📊 터렛 전투 기록: 준 피해 · 처치 · 회복 · 받은 피해 (누적 / 이번 웨이브 / 웨이브 최고 기록)
 *
 * 터렛 persistentData 의 "cvt_stats" 에 저장되므로 재접속·회수 후 재설치해도 유지됩니다.
 * 업그레이드 화면 맨 앞의 "📊 전투 기록" 카드(구매 불가)에 마우스를 올리면 볼 수 있습니다.
 *
 * 집계 기준
 *  - 피해: 방어구 적용 후 실제 피해, 남은 체력을 넘는 넘침 피해는 제외
 *  - 투사체·벌·골렘 수호자·번개가 준 피해도 그 터렛 몫
 *  - 회복: 실제로 채운 체력 (치유 토템)
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TurretStats {

    private TurretStats() {}

    private static final String ROOT = "cvt_stats";
    public static final String DEALT = "dealt", KILLS = "kills", HEALED = "healed", TAKEN = "taken";
    private static final String WAVE = "wave_", BEST = "best_";

    private static CompoundTag root(Entity turret) {
        CompoundTag pd = turret.getPersistentData();
        if (!pd.contains(ROOT)) pd.put(ROOT, new CompoundTag());
        return pd.getCompound(ROOT);
    }

    public static void add(Entity turret, String key, float amount) {
        if (amount <= 0) return;
        CompoundTag r = root(turret);
        r.putFloat(key, r.getFloat(key) + amount);
        r.putFloat(WAVE + key, r.getFloat(WAVE + key) + amount);
        if (r.getFloat(WAVE + key) > r.getFloat(BEST + key)) r.putFloat(BEST + key, r.getFloat(WAVE + key));
    }

    /** 새 웨이브 시작 시 "이번 웨이브" 기록 초기화 */
    public static void resetWave(Entity turret) {
        CompoundTag r = root(turret);
        for (String k : new String[]{DEALT, KILLS, HEALED, TAKEN}) r.remove(WAVE + k);
    }

    /** 공격 원인을 거슬러 올라가 터렛 찾기 (투사체 주인·벌·골렘 수호자) */
    @Nullable
    public static AbstractTurretEntity resolve(@Nullable Entity source) {
        if (source instanceof AbstractTurretEntity t) return t;
        if (source instanceof SummonedBeeEntity bee) return bee.getParentTurret();
        if (source instanceof Mob m && m.level() instanceof ServerLevel sl
                && m.getPersistentData().hasUUID(GolemTurretEntity.KEY_OWNER)
                && sl.getEntity(m.getPersistentData().getUUID(GolemTurretEntity.KEY_OWNER)) instanceof AbstractTurretEntity t) {
            return t;
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.isCanceled()) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        float real = Math.min(event.getAmount(), victim.getHealth());

        AbstractTurretEntity attacker = resolve(event.getSource().getEntity());
        if (attacker != null && attacker != victim) add(attacker, DEALT, real);

        if (victim instanceof AbstractTurretEntity t) add(t, TAKEN, real);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || event.getEntity().level().isClientSide) return;
        AbstractTurretEntity killer = resolve(event.getSource().getEntity());
        if (killer != null) add(killer, KILLS, 1.0F);

        // 터렛이 부서지면 근처 웨이브의 "무피해 보너스"가 사라짐
        if (event.getEntity() instanceof AbstractTurretEntity dead) {
            WaveDirector.onTurretLost(dead);
        }
    }

    // ───────────────────── 업그레이드 화면 카드 ─────────────────────

    /** 업그레이드 화면 맨 앞에 넣는 구매 불가 카드 */
    public static MerchantOffer card(AbstractTurretEntity turret) {
        CompoundTag r = root(turret);
        ItemStack book = TurretTradeUtil.upgradeReceipt(Items.BOOK, turret, "stats_card",
                TurretTradeUtil.tr("changmin_villager_turret.stats.title"), 0x55FFFF,
                header("total"),
                line(DEALT, r.getFloat(DEALT)), line(KILLS, r.getFloat(KILLS)),
                line(HEALED, r.getFloat(HEALED)), line(TAKEN, r.getFloat(TAKEN)),
                header("wave"),
                line(DEALT, r.getFloat(WAVE + DEALT)), line(KILLS, r.getFloat(WAVE + KILLS)),
                line(HEALED, r.getFloat(WAVE + HEALED)), line(TAKEN, r.getFloat(WAVE + TAKEN)),
                header("best"),
                line(DEALT, r.getFloat(BEST + DEALT)), line(KILLS, r.getFloat(BEST + KILLS)),
                line(HEALED, r.getFloat(BEST + HEALED)));
        // 인증서로 오인되지 않게 표시 정보 제거 (업그레이드 재사용 차단 대상 아님)
        book.getOrCreateTag().remove("UpgradeType");
        book.getOrCreateTag().remove("TurretType");
        MerchantOffer offer = new MerchantOffer(new ItemStack(Items.PAPER), book, 0, 0, 0.0F);
        offer.setToOutOfStock();
        return offer;
    }

    private static TurretTradeUtil.Line header(String which) {
        return TurretTradeUtil.line(TurretTradeUtil.tr("changmin_villager_turret.stats." + which), TurretTradeUtil.YELLOW);
    }

    private static TurretTradeUtil.Line line(String key, float value) {
        String num = key.equals(KILLS) ? String.valueOf((int) value) : String.format("%.1f", value);
        Component text = TurretTradeUtil.tr("changmin_villager_turret.stats." + key, num);
        return TurretTradeUtil.line(text, TurretTradeUtil.GRAY);
    }
}
