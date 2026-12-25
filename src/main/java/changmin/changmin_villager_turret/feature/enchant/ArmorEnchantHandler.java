package changmin.changmin_villager_turret.feature.enchant;

import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/**
 * 🛡️ 갑옷 마법부여: 연금술(반격) · 응급 토템 · 벌집 갑옷 · 도발 · 지휘관의 투구 · 분신술
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArmorEnchantHandler {

    private ArmorEnchantHandler() {}

    // 플레이어 쿨타임 (게임 시간)
    private static final String P_ALCH_CD = "cvt_alch_cd";
    private static final String P_TOTEM_CD = "cvt_totem_cd";
    private static final String P_HIVE_CD = "cvt_hive_cd";
    private static final String P_FRENZY_CD = "cvt_frenzy_cd";
    private static final String P_DECOY_CD = "cvt_decoy_cd";
    private static final String P_SHIFT_PREV = "cvt_shift_prev";
    private static final String P_SHIFT_LAST = "cvt_shift_last";

    // 엔티티 표시
    public static final String K_LIFETIME = "cvt_lifetime";
    private static final String K_TOTEM_DMG = "cvt_totem_dmg";
    private static final String K_HIVE_OWNER = "cvt_hive_owner";
    private static final String K_QUEEN = "cvt_queen";
    private static final String K_QUEEN_TARGET = "cvt_queen_target";

    private static final int MAX_HIVE_BEES = 10;

    private static boolean ready(Player p, String key, long now) {
        return now >= p.getPersistentData().getLong(key);
    }

    private static void setCd(Player p, String key, long now, int ticks) {
        p.getPersistentData().putLong(key, now + ticks);
    }

    // ───────────────────── 맞았을 때 ─────────────────────

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        if (event.isCanceled() || EnchantUtil.isSecondary()) return;
        if (!(event.getEntity() instanceof Player player) || !(player.level() instanceof ServerLevel sl)) return;
        DamageSource src = event.getSource();
        Entity attackerEntity = src.getEntity();
        LivingEntity attacker = attackerEntity instanceof LivingEntity l && EnchantUtil.isEnemy(l) ? l : null;
        long now = sl.getGameTime();

        // 🗡️ 도발: 받는 피해 감소, Ⅲ+ 가시 반사, Ⅴ 피해 분산
        int taunt = ModEnchantments.armor(player, ModEnchantments.TAUNT);
        if (taunt > 0) {
            float reduced = event.getAmount() * (1.0F - (float) ModEnchantments.pick(taunt, 0.15D, 0.20D, 0.25D, 0.35D, 0.50D));
            event.setAmount(reduced);
            if (taunt >= 3 && attacker != null && src.getDirectEntity() == attacker) {
                EnchantUtil.hurtSecondary(attacker, player.damageSources().thorns(player), reduced * 0.2F);
            }
            if (taunt >= 5) {
                List<LivingEntity> near = EnchantUtil.enemiesNear(sl, player.position(), 20.0D);
                if (!near.isEmpty()) {
                    float each = reduced * 0.3F / near.size();
                    for (LivingEntity e : near) EnchantUtil.hurtSecondary(e, player.damageSources().thorns(player), each);
                }
            }
        }

        if (attacker == null) return;

        // 🧪 연금술(갑옷): 공격자에게 해로운 물약
        int alch = ModEnchantments.armor(player, ModEnchantments.ALCHEMY);
        if (alch > 0 && ready(player, P_ALCH_CD, now)) {
            setCd(player, P_ALCH_CD, now, ModEnchantments.pick(alch, 160, 120, 80, 60, 40));
            int throwsPerTarget = ModEnchantments.pick(alch, 1, 1, 1, 2, 3);
            List<LivingEntity> targets = alch >= 5
                    ? EnchantUtil.enemiesNear(sl, player.position(), 6.0D)
                    : List.of(attacker);
            for (LivingEntity t : targets) {
                for (int i = 0; i < throwsPerTarget; i++) {
                    MobEffectInstance effect = EnchantUtil.randomHarmful(alch, player.getRandom());
                    changmin.changmin_villager_turret.effect.UndeadPoison.apply(t, effect, player);
                    EnchantUtil.splashFx(t, effect);
                }
            }
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, 0.8F, 1.0F);
        }

        // 🐝 벌집 갑옷: 아군 벌 소환
        int hive = ModEnchantments.armor(player, ModEnchantments.HIVE_ARMOR);
        if (hive > 0 && ready(player, P_HIVE_CD, now)) {
            setCd(player, P_HIVE_CD, now, ModEnchantments.pick(hive, 200, 160, 120, 80, 40));
            int min = ModEnchantments.pick(hive, 1, 1, 2, 3, 4);
            int max = ModEnchantments.pick(hive, 1, 2, 3, 4, 5);
            int count = min + player.getRandom().nextInt(max - min + 1);
            for (int i = 0; i < count; i++) {
                if (!spawnHiveBee(sl, player, attacker, hive, false)) break;
            }
            if (hive >= 5 && countQueens(sl, player) == 0) {
                spawnHiveBee(sl, player, attacker, hive, true);
            }
        }
    }

    /** 실제로 받는 피해 기준 체력이 낮아지면 응급 토템 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof Player player) || !(player.level() instanceof ServerLevel sl)) return;
        int lv = ModEnchantments.armor(player, ModEnchantments.EMERGENCY_TOTEM);
        if (lv <= 0) return;
        float after = player.getHealth() - event.getAmount();
        float threshold = player.getMaxHealth() * (float) ModEnchantments.pick(lv, 0.30D, 0.35D, 0.40D, 0.45D, 0.50D);
        long now = sl.getGameTime();
        if (after > threshold || after <= 0.0F || !ready(player, P_TOTEM_CD, now)) return;

        setCd(player, P_TOTEM_CD, now, ModEnchantments.pick(lv, 1800, 1500, 1200, 900, 600));
        int life = ModEnchantments.pick(lv, 160, 200, 240, 300, 400);
        int count = lv >= 5 ? 2 : 1;
        for (int i = 0; i < count; i++) {
            HealerTurretEntity totem = ModEntityTypes.HEALER_TURRET.get().create(sl);
            if (totem == null) continue;
            double a = player.getRandom().nextDouble() * Math.PI * 2.0D;
            totem.moveTo(player.getX() + Math.cos(a) * 1.5D, player.getY(), player.getZ() + Math.sin(a) * 1.5D, 0.0F, 0.0F);
            CompoundTag d = totem.getPersistentData();
            d.putInt(K_LIFETIME, life);
            d.putBoolean(WeaponEnchantHandler.KEY_NO_PACK, true);
            if (lv >= 5) d.putBoolean(K_TOTEM_DMG, true);
            sl.addFreshEntity(totem);
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, totem.getX(), totem.getY() + 1.0D, totem.getZ(), 30, 0.4D, 0.8D, 0.4D, 0.3D);
        }
        sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7F, 1.2F);
        player.displayClientMessage(Component.translatable("changmin_villager_turret.enchant.totem_summoned")
                .withStyle(ChatFormatting.GREEN), true);
    }

    // ───────────────────── 벌집 ─────────────────────

    private static int countHiveBees(ServerLevel sl, Player owner) {
        UUID id = owner.getUUID();
        return sl.getEntitiesOfClass(SummonedBeeEntity.class, owner.getBoundingBox().inflate(48.0D),
                b -> b.isAlive() && b.getPersistentData().hasUUID(K_HIVE_OWNER) && id.equals(b.getPersistentData().getUUID(K_HIVE_OWNER))).size();
    }

    private static int countQueens(ServerLevel sl, Player owner) {
        UUID id = owner.getUUID();
        return sl.getEntitiesOfClass(SummonedBeeEntity.class, owner.getBoundingBox().inflate(48.0D),
                b -> b.isAlive() && b.getPersistentData().getBoolean(K_QUEEN)
                        && b.getPersistentData().hasUUID(K_HIVE_OWNER) && id.equals(b.getPersistentData().getUUID(K_HIVE_OWNER))).size();
    }

    /** @return 상한(10마리)에 걸리면 false */
    private static boolean spawnHiveBee(ServerLevel sl, Player owner, LivingEntity target, int level, boolean queen) {
        if (countHiveBees(sl, owner) >= MAX_HIVE_BEES) return false;
        SummonedBeeEntity bee = ModEntityTypes.SUMMONED_BEE.get().create(sl);
        if (bee == null) return false;
        bee.moveTo(owner.getX(), owner.getY() + 1.2D, owner.getZ(), owner.getYRot(), 0.0F);
        bee.setRemainingLife(queen ? 600 : 300);
        bee.setAttackDamage(2.0F + level * 0.5F);
        if (level >= 3) bee.setPoisonLevel(level >= 5 ? 2 : 1);
        if (target != null) bee.setPriorityDefenseTarget(target);
        bee.getPersistentData().putUUID(K_HIVE_OWNER, owner.getUUID());
        if (queen) {
            bee.getPersistentData().putBoolean(K_QUEEN, true);
            bee.setCustomName(Component.translatable("changmin_villager_turret.enchant.queen_bee").withStyle(ChatFormatting.GOLD));
            if (target != null) bee.getPersistentData().putUUID(K_QUEEN_TARGET, target.getUUID());
        }
        sl.addFreshEntity(bee);
        return true;
    }

    // ───────────────────── 임시 엔티티 수명 · 여왕벌 · 토템 피해 ─────────────────────

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || e.tickCount % 10 != 0) return;
        CompoundTag d = e.getPersistentData();
        if (!(e.level() instanceof ServerLevel sl)) return;

        if (d.contains(K_LIFETIME)) {
            int left = d.getInt(K_LIFETIME) - 10;
            d.putInt(K_LIFETIME, left);
            if (d.getBoolean(K_TOTEM_DMG) && e.tickCount % 20 == 0) {
                for (LivingEntity enemy : EnchantUtil.enemiesNear(sl, e.position(), 4.0D)) {
                    EnchantUtil.hurtSecondary(enemy, e.damageSources().magic(), 2.0F);
                }
            }
            if (left <= 0) {
                sl.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.8D, e.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.02D);
                e.discard();
                return;
            }
        }

        // 👑 여왕벌: 3초마다 벌 생산 (상한 10마리)
        if (e instanceof SummonedBeeEntity queen && d.getBoolean(K_QUEEN) && e.tickCount % 60 == 0 && d.hasUUID(K_HIVE_OWNER)) {
            Player owner = sl.getPlayerByUUID(d.getUUID(K_HIVE_OWNER));
            if (owner == null) return;
            LivingEntity target = queen.getTarget();
            if (target == null && d.hasUUID(K_QUEEN_TARGET) && sl.getEntity(d.getUUID(K_QUEEN_TARGET)) instanceof LivingEntity t && t.isAlive()) {
                target = t;
            }
            if (target == null) return;
            int lv = ModEnchantments.armor(owner, ModEnchantments.HIVE_ARMOR);
            if (lv <= 0) return;
            if (spawnHiveBee(sl, owner, target, lv, false)) {
                sl.sendParticles(ParticleTypes.WAX_ON, queen.getX(), queen.getY() + 0.5D, queen.getZ(), 5, 0.2D, 0.2D, 0.2D, 0.0D);
            }
        }
    }

    // ───────────────────── 플레이어 틱: 도발 · 지휘관의 투구 · 분신술 ─────────────────────

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        Player player = event.player;
        if (!(player.level() instanceof ServerLevel sl) || player.isSpectator()) return;
        long now = sl.getGameTime();
        CompoundTag pd = player.getPersistentData();

        // 웅크리기 입력(눌린 순간) 감지
        boolean shift = player.isShiftKeyDown();
        boolean pressed = shift && !pd.getBoolean(P_SHIFT_PREV);
        pd.putBoolean(P_SHIFT_PREV, shift);
        if (pressed) onShiftPressed(sl, player, now);

        if (player.tickCount % 10 != 0) return;

        // 🗡️ 도발: 주변 좀비가 나를 노림
        int taunt = ModEnchantments.armor(player, ModEnchantments.TAUNT);
        if (taunt > 0 && !player.isCreative()) {
            double r = ModEnchantments.pick(taunt, 6.0D, 8.0D, 10.0D, 14.0D, 20.0D);
            for (LivingEntity e : EnchantUtil.enemiesNear(sl, player.position(), r)) {
                if (e instanceof Mob mob && mob.getTarget() != player && !(mob.getTarget() instanceof Player)) {
                    mob.setTarget(player);
                }
            }
        }

        // 🪖 지휘관의 투구: 주변 터렛 재장전 가속
        int cmd = ModEnchantments.armor(player, ModEnchantments.COMMANDER_HELMET);
        if (cmd > 0) {
            double r = ModEnchantments.pick(cmd, 6.0D, 8.0D, 10.0D, 12.0D, 16.0D);
            double bonus = ModEnchantments.pick(cmd, 0.10D, 0.15D, 0.20D, 0.30D, 0.40D);
            double range = cmd >= 3 ? 2.0D : 0.0D;
            for (AbstractTurretEntity t : sl.getEntitiesOfClass(AbstractTurretEntity.class, player.getBoundingBox().inflate(r))) {
                TurretBuffs.giveReload(t, bonus, range, now + 15);
            }
        }
    }

    private static void onShiftPressed(ServerLevel sl, Player player, long now) {
        CompoundTag pd = player.getPersistentData();
        long last = pd.getLong(P_SHIFT_LAST);
        pd.putLong(P_SHIFT_LAST, now);

        // 🪖 지휘관의 투구 Ⅴ: 웅크리면 10초간 주변 터렛 공속 2배 (쿨 60초)
        int cmd = ModEnchantments.armor(player, ModEnchantments.COMMANDER_HELMET);
        if (cmd >= 5 && ready(player, P_FRENZY_CD, now)) {
            setCd(player, P_FRENZY_CD, now, 1200);
            int n = 0;
            for (AbstractTurretEntity t : sl.getEntitiesOfClass(AbstractTurretEntity.class, player.getBoundingBox().inflate(16.0D))) {
                TurretBuffs.giveFrenzy(t, now + 200);
                sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, t.getX(), t.getY() + 2.0D, t.getZ(), 3, 0.3D, 0.3D, 0.3D, 0.0D);
                n++;
            }
            if (n > 0) {
                sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.PLAYERS, 0.6F, 1.4F);
                player.displayClientMessage(Component.translatable("changmin_villager_turret.enchant.frenzy", n)
                        .withStyle(ChatFormatting.GOLD), true);
            }
        }

        // 👥 분신술: 0.5초 안에 웅크리기 두 번
        if (now - last > 10) return;
        int lv = ModEnchantments.armor(player, ModEnchantments.DECOY);
        if (lv <= 0 || !ready(player, P_DECOY_CD, now)) return;
        setCd(player, P_DECOY_CD, now, ModEnchantments.pick(lv, 600, 500, 400, 300, 200));
        pd.putLong(P_SHIFT_LAST, 0L); // 세 번 연속 입력으로 두 번 발동하지 않게

        int life = ModEnchantments.pick(lv, 60, 80, 120, 160, 240);
        int count = lv >= 5 ? 2 : 1;
        for (int i = 0; i < count; i++) {
            DecoyEntity decoy = ModEntityTypes.DECOY.get().create(sl);
            if (decoy == null) continue;
            double off = count == 1 ? 0.0D : (i == 0 ? -1.0D : 1.0D);
            decoy.moveTo(player.getX() + off, player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            decoy.setup(player, life, lv >= 3, lv >= 5);
            sl.addFreshEntity(decoy);
            for (LivingEntity e : EnchantUtil.enemiesNear(sl, player.position(), 16.0D)) {
                if (e instanceof Mob mob) mob.setTarget(decoy);
            }
        }
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1.0D, player.getZ(), 20, 0.3D, 0.6D, 0.3D, 0.02D);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
