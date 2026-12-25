package changmin.changmin_villager_turret.feature.enchant;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 🏹 활 마법부여: 해신의 활 · 연쇄 폭죽 · 연속 사격 · 연금술(활) · 위축(활)
 *
 * 화살이 월드에 들어오는 순간(EntityJoinLevelEvent) 쏜 사람이 든 활의 마법부여 레벨을
 * 화살 persistentData 에 적어 두고, 맞거나 죽일 때 그 값을 읽어 동작합니다.
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BowEnchantHandler {

    private BowEnchantHandler() {}

    private static final String K_DONE = "cvt_bow_done";
    private static final String K_COWER = "cvt_cower";
    private static final String K_STREAK = "cvt_streak";
    private static final String K_STREAK_HIT = "cvt_streak_hit";
    private static final String K_STREAK_BOLT = "cvt_streak_bolt";
    private static final String K_CHAIN = "cvt_chain";
    private static final String K_CHAIN_GEN = "cvt_chain_gen";
    private static final String K_BOOM = "cvt_boom";
    private static final String K_ALCH_CLOUD = "cvt_alch_cloud";
    private static final String K_ALCH_POISON = "cvt_alch_poison";
    private static final String K_NEPTUNE = "cvt_neptune_stage";
    private static final String K_PIERCE = "cvt_pierce_left";
    private static final String K_HIT_IDS = "cvt_hit_ids";
    private static final String K_RAIN = "cvt_trident_rain";
    private static final String K_RAINED = "cvt_rained";

    // 플레이어 데이터
    private static final String P_COMBO = "cvt_streak_combo";
    private static final String P_STREAK_READY = "cvt_streak_ready";
    private static final String P_CHAIN_WINDOW = "cvt_chain_window";
    private static final String P_CHAIN_COUNT = "cvt_chain_count";

    // 아이템 NBT
    public static final String I_NEPTUNE_KILLS = "cvt_neptune_kills";
    public static final int[] NEPTUNE_THRESHOLDS = {0, 50, 150, 400, 800, 1500};
    private static final String[] ROMAN = {"Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ", "Ⅴ", "Ⅵ"};

    /** 연쇄 폭죽으로 1초에 만들 수 있는 화살 수 상한 (렉 방지) */
    private static final int CHAIN_ARROWS_PER_SECOND = 60;

    // ───────────────────── 발사 ─────────────────────

    @SubscribeEvent
    public static void onArrowJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk()) return;
        if (!(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident) return;
        CompoundTag data = arrow.getPersistentData();
        if (data.getBoolean(K_DONE)) return;
        data.putBoolean(K_DONE, true);
        if (!(arrow.getOwner() instanceof Player player)) return;

        ItemStack bow = heldBow(player);
        if (bow.isEmpty()) return;

        // 🔱 해신의 활: 확률로 화살 대신 삼지창
        int nep = ModEnchantments.bow(player, ModEnchantments.NEPTUNE_BOW);
        if (nep > 0 && player.getRandom().nextFloat() < ModEnchantments.pick(nep, 0.20D, 0.35D, 0.50D, 0.70D, 1.00D)) {
            event.setCanceled(true);
            throwTridents(player, bow, arrow, nep);
            return;
        }

        int cower = ModEnchantments.bow(player, ModEnchantments.COWERING);
        if (cower > 0) data.putInt(K_COWER, cower);

        int chain = ModEnchantments.bow(player, ModEnchantments.CHAIN_FIREWORK);
        if (chain > 0) {
            data.putInt(K_CHAIN, chain);
            data.putInt(K_CHAIN_GEN, 0);
        }

        int streak = ModEnchantments.bow(player, ModEnchantments.STREAK);
        if (streak > 0) {
            data.putInt(K_STREAK, streak);
            if (streak >= 5 && player.getPersistentData().getBoolean(P_STREAK_READY)) {
                player.getPersistentData().putBoolean(P_STREAK_READY, false);
                arrow.setPierceLevel((byte) 4);
                data.putBoolean(K_STREAK_BOLT, true);
                arrow.setGlowingTag(true);
            }
        }

        // 🧪 연금술(활): 확률로 해로운 물약 화살
        int alch = ModEnchantments.bow(player, ModEnchantments.ALCHEMY);
        if (alch > 0 && arrow instanceof Arrow tipped
                && player.getRandom().nextFloat() < ModEnchantments.pick(alch, 0.15D, 0.25D, 0.40D, 0.55D, 0.75D)) {
            MobEffectInstance effect = EnchantUtil.randomHarmful(alch, player.getRandom());
            tipped.addEffect(effect);
            // 화살의 기본 효과 적용은 언데드 독 면역에 막히므로, 독이면 명중 시 직접 걸도록 기록
            if (effect.getEffect() == net.minecraft.world.effect.MobEffects.POISON) {
                data.put(K_ALCH_POISON, effect.save(new CompoundTag()));
            }
            if (alch >= 5) {
                data.put(K_ALCH_CLOUD, effect.save(new CompoundTag()));
            }
        }
    }

    private static ItemStack heldBow(Player p) {
        if (p.getMainHandItem().getItem() instanceof BowItem) return p.getMainHandItem();
        if (p.getOffhandItem().getItem() instanceof BowItem) return p.getOffhandItem();
        return ItemStack.EMPTY;
    }

    // ───────────────────── 해신의 활 ─────────────────────

    public static int neptuneStageFromKills(int kills) {
        int stage = 1;
        for (int i = 0; i < NEPTUNE_THRESHOLDS.length; i++) {
            if (kills >= NEPTUNE_THRESHOLDS[i]) stage = i + 1;
        }
        return stage;
    }

    /** 처치 수 단계와 마법부여 레벨 상한(Ⅰ→Ⅱ단계 … Ⅴ→Ⅵ단계) 중 낮은 쪽 */
    public static int neptuneStage(ItemStack bow, int enchantLevel) {
        int kills = bow.hasTag() ? bow.getTag().getInt(I_NEPTUNE_KILLS) : 0;
        return Math.min(neptuneStageFromKills(kills), enchantLevel + 1);
    }

    private static void throwTridents(Player player, ItemStack bow, AbstractArrow arrow, int level) {
        int stage = neptuneStage(bow, level);
        ThrownTrident trident = new ThrownTrident(player.level(), player, new ItemStack(Items.TRIDENT));
        trident.setPos(arrow.getX(), arrow.getY(), arrow.getZ());
        trident.setDeltaMovement(arrow.getDeltaMovement().scale(1.1D));
        trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY; // 공짜 삼지창 방지
        trident.getPersistentData().putInt(K_NEPTUNE, stage);
        trident.getPersistentData().putInt(K_PIERCE, 3); // 단계 Ⅰ: 관통
        trident.getPersistentData().putBoolean(K_DONE, true);
        player.level().addFreshEntity(trident);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** 단계 Ⅵ: 명중 지점 주변 하늘에서 삼지창 5~8개가 쏟아짐 */
    private static void tridentRain(ServerLevel sl, Vec3 center, Entity owner) {
        int count = 5 + sl.random.nextInt(4);
        for (int i = 0; i < count; i++) {
            double a = sl.random.nextDouble() * Math.PI * 2.0D;
            double r = 1.0D + sl.random.nextDouble() * 3.5D;
            ThrownTrident drop = owner instanceof LivingEntity living
                    ? new ThrownTrident(sl, living, new ItemStack(Items.TRIDENT))
                    : null;
            if (drop == null) return;
            drop.setPos(center.x + Math.cos(a) * r, center.y + 12.0D + sl.random.nextDouble() * 4.0D, center.z + Math.sin(a) * r);
            drop.setDeltaMovement(0.0D, -2.2D, 0.0D);
            drop.pickup = AbstractArrow.Pickup.DISALLOWED;
            drop.getPersistentData().putBoolean(K_RAIN, true);
            drop.getPersistentData().putBoolean(K_DONE, true);
            sl.addFreshEntity(drop);
        }
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    /** 삼지창 관통: 적을 맞히면 직접 피해를 주고 계속 날아감 (최대 3마리), 아군은 그냥 통과 */
    @SubscribeEvent
    @SuppressWarnings("deprecation")
    public static void onImpact(ProjectileImpactEvent event) {
        Projectile proj = event.getProjectile();
        if (proj.level().isClientSide) return;
        CompoundTag data = proj.getPersistentData();
        HitResult hit = event.getRayTraceResult();

        // 🌧️ 삼지창 비: 아군은 통과, 땅에 닿으면 사라짐
        if (proj instanceof ThrownTrident && data.getBoolean(K_RAIN)) {
            if (hit instanceof EntityHitResult eh && !EnchantUtil.isEnemy(eh.getEntity())) {
                event.setCanceled(true);
            } else if (hit instanceof BlockHitResult && proj.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SPLASH, proj.getX(), proj.getY(), proj.getZ(), 10, 0.3D, 0.1D, 0.3D, 0.1D);
                proj.discard();
                event.setCanceled(true);
            }
            return;
        }

        // 🔱 해신의 삼지창
        if (proj instanceof ThrownTrident trident && data.contains(K_NEPTUNE) && hit instanceof EntityHitResult eh) {
            Entity target = eh.getEntity();
            if (!EnchantUtil.isEnemy(target)) {
                event.setCanceled(true); // 터렛·플레이어·주민은 통과
                return;
            }
            int[] ids = data.getIntArray(K_HIT_IDS);
            for (int id : ids) {
                if (id == target.getId()) { event.setCanceled(true); return; }
            }
            int pierce = data.getInt(K_PIERCE);
            if (pierce > 0) {
                data.putInt(K_PIERCE, pierce - 1);
                int[] next = java.util.Arrays.copyOf(ids, ids.length + 1);
                next[ids.length] = target.getId();
                data.putIntArray(K_HIT_IDS, next);
                Entity owner = trident.getOwner();
                ((LivingEntity) target).hurt(trident.damageSources().trident(trident, owner == null ? trident : owner), 8.0F);
                event.setCanceled(true);
            }
            return;
        }

        if (!(proj instanceof AbstractArrow arrow)) return;

        // 💥 연쇄 폭죽 마지막 화살: 어디에 맞든 폭발
        if (data.getBoolean(K_BOOM)) {
            data.putBoolean(K_BOOM, false);
            Entity owner = arrow.getOwner();
            EnchantUtil.blast(arrow.level(), hit.getLocation(), 2.5D, 6.0F,
                    arrow.damageSources().explosion(arrow, owner));
        }

        // 🧪 연금술 Ⅴ: 잔류형 물약 구름 (적에게만)
        if (data.contains(K_ALCH_CLOUD) && arrow.level() instanceof ServerLevel sl) {
            MobEffectInstance effect = MobEffectInstance.load(data.getCompound(K_ALCH_CLOUD));
            data.remove(K_ALCH_CLOUD);
            if (effect != null) CLOUDS.add(new Cloud(sl, hit.getLocation(), effect, 100));
        }

        // 🎯 연속 사격: 블록에 맞으면(빗나감) 콤보 초기화
        if (hit instanceof BlockHitResult && data.contains(K_STREAK) && !data.getBoolean(K_STREAK_HIT)
                && arrow.getOwner() instanceof Player p) {
            data.putBoolean(K_STREAK_HIT, true);
            int lv = data.getInt(K_STREAK);
            int combo = p.getPersistentData().getInt(P_COMBO);
            int kept = lv >= 3 ? combo / 2 : 0; // Ⅲ+ 빗나가도 절반 유지
            p.getPersistentData().putInt(P_COMBO, kept);
            if (combo > 0) {
                p.displayClientMessage(Component.translatable("changmin_villager_turret.enchant.streak_break", kept)
                        .withStyle(ChatFormatting.GRAY), true);
            }
        }
    }

    // ───────────────────── 명중 ─────────────────────

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        if (EnchantUtil.isSecondary()) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        Entity direct = event.getSource().getDirectEntity();
        if (direct == null || !EnchantUtil.isEnemy(victim)) return;
        CompoundTag data = direct.getPersistentData();

        // 🔱 해신의 삼지창: 단계별 번개
        //   Ⅱ 비·뇌우일 때 번개 / Ⅲ 항상 번개 / Ⅳ 연쇄 번개 2 / Ⅴ 주위에도 번개 / Ⅵ 삼지창 비
        if (direct instanceof ThrownTrident trident && data.contains(K_NEPTUNE)) {
            int stage = data.getInt(K_NEPTUNE);
            Entity owner = trident.getOwner();
            Entity credit = owner == null ? trident : owner;
            boolean bolt = stage >= 3 || (stage >= 2 && (victim.level().isRaining() || victim.level().isThundering()));
            if (bolt) {
                EnchantUtil.strike(victim, victim.damageSources().trident(trident, credit), 5.0F);
            }
            if (stage >= 4) {
                List<LivingEntity> near = EnchantUtil.enemiesNear(victim.level(), victim.position(), 6.0D);
                near.remove(victim);
                near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(victim)));
                for (int i = 0; i < Math.min(2, near.size()); i++) {
                    EnchantUtil.strike(near.get(i), victim.damageSources().trident(trident, credit), 4.0F);
                }
            }
            if (stage >= 5 && victim.level() instanceof ServerLevel sl) {
                // 주위에도 번개: 반경 5 안 적 최대 4마리 + 빈 땅에 연출용 번개 2개
                List<LivingEntity> around = EnchantUtil.enemiesNear(sl, victim.position(), 5.0D);
                around.remove(victim);
                java.util.Collections.shuffle(around);
                for (int i = 0; i < Math.min(4, around.size()); i++) {
                    EnchantUtil.strike(around.get(i), victim.damageSources().trident(trident, credit), 3.0F);
                }
                for (int i = 0; i < 2; i++) {
                    net.minecraft.world.entity.LightningBolt fx = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(sl);
                    if (fx == null) continue;
                    fx.moveTo(victim.getX() + (sl.random.nextDouble() - 0.5D) * 8.0D, victim.getY(),
                            victim.getZ() + (sl.random.nextDouble() - 0.5D) * 8.0D);
                    fx.setVisualOnly(true);
                    sl.addFreshEntity(fx);
                }
            }
            if (stage >= 6 && !data.getBoolean(K_RAINED) && owner != null && victim.level() instanceof ServerLevel sl) {
                data.putBoolean(K_RAINED, true); // 삼지창 하나당 한 번
                tridentRain(sl, victim.position(), owner);
            }
            return;
        }

        if (!(direct instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof Player player)) return;

        // 🧪 연금술 독 화살: 언데드에게도 적용
        if (data.contains(K_ALCH_POISON)) {
            MobEffectInstance poison = MobEffectInstance.load(data.getCompound(K_ALCH_POISON));
            if (poison != null) changmin.changmin_villager_turret.effect.UndeadPoison.apply(victim, poison, player);
        }

        // 😨 위축 (활)
        if (data.contains(K_COWER)) EnchantUtil.applyCower(victim, data.getInt(K_COWER), player);

        // 🎯 연속 사격
        if (data.contains(K_STREAK) && !data.getBoolean(K_STREAK_HIT)) {
            data.putBoolean(K_STREAK_HIT, true);
            int lv = data.getInt(K_STREAK);
            double per = ModEnchantments.pick(lv, 0.03D, 0.04D, 0.05D, 0.06D, 0.08D);
            double max = ModEnchantments.pick(lv, 0.60D, 0.80D, 1.00D, 1.50D, 2.00D);
            int combo = player.getPersistentData().getInt(P_COMBO) + 1;
            int maxCombo = (int) Math.ceil(max / per);
            combo = Math.min(combo, maxCombo);
            player.getPersistentData().putInt(P_COMBO, combo);
            double bonus = Math.min(max, combo * per);
            event.setAmount((float) (event.getAmount() * (1.0D + bonus)));
            player.displayClientMessage(Component.translatable("changmin_villager_turret.enchant.streak_combo",
                    combo, Math.round(bonus * 100)).withStyle(ChatFormatting.GOLD), true);
            if (lv >= 5 && combo >= maxCombo) {
                player.getPersistentData().putBoolean(P_STREAK_READY, true);
                player.getPersistentData().putInt(P_COMBO, 0);
            }
        }
        if (data.getBoolean(K_STREAK_BOLT)) {
            EnchantUtil.strike(victim, victim.damageSources().arrow(arrow, player), 6.0F);
        }
    }

    // ───────────────────── 처치 ─────────────────────

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel sl)) return;
        Entity direct = event.getSource().getDirectEntity();
        if (!(event.getSource().getEntity() instanceof Player player)) return;

        // 🔱 해신의 활 처치 수 (투사체로 잡았을 때)
        if (direct instanceof AbstractArrow && EnchantUtil.isEnemy(dead)) {
            ItemStack bow = heldBow(player);
            int nep = ModEnchantments.bow(player, ModEnchantments.NEPTUNE_BOW);
            if (nep > 0 && !bow.isEmpty()) {
                int before = neptuneStage(bow, nep);
                CompoundTag tag = bow.getOrCreateTag();
                tag.putInt(I_NEPTUNE_KILLS, tag.getInt(I_NEPTUNE_KILLS) + 1);
                int after = neptuneStage(bow, nep);
                if (after > before) {
                    player.displayClientMessage(Component.translatable("changmin_villager_turret.enchant.neptune_stage",
                            ROMAN[after - 1]).withStyle(ChatFormatting.AQUA), false);
                    sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 0.8F);
                }
            }
        }

        // 🎆 연쇄 폭죽: 화살로 죽인 몹에게서 화살이 사방으로
        if (direct instanceof AbstractArrow arrow && arrow.getPersistentData().contains(K_CHAIN)) {
            CompoundTag data = arrow.getPersistentData();
            int lv = data.getInt(K_CHAIN);
            int gen = data.getInt(K_CHAIN_GEN) + 1;
            int maxChain = ModEnchantments.pick(lv, 1, 1, 2, 2, 3);
            if (gen > maxChain) return;
            if (player.getRandom().nextFloat() >= ModEnchantments.pick(lv, 0.50D, 0.60D, 0.70D, 0.85D, 1.00D)) return;

            int count = ModEnchantments.pick(lv, 3, 5, 8, 10, 12);
            count = Math.min(count, chainBudget(player, sl.getGameTime()));
            for (int i = 0; i < count; i++) {
                double a = (Math.PI * 2.0D / count) * i;
                Arrow shard = new Arrow(sl, player);
                shard.setPos(dead.getX(), dead.getY() + dead.getBbHeight() * 0.6D, dead.getZ());
                shard.shoot(Math.cos(a), 0.15D, Math.sin(a), 1.3F, 0.0F);
                shard.pickup = AbstractArrow.Pickup.DISALLOWED;
                CompoundTag sd = shard.getPersistentData();
                sd.putBoolean(K_DONE, true);
                sd.putInt(K_CHAIN, lv);
                sd.putInt(K_CHAIN_GEN, gen);
                if (lv >= 3) shard.setSecondsOnFire(100);
                if (lv >= 5 && gen == maxChain) sd.putBoolean(K_BOOM, true);
                sl.addFreshEntity(shard);
            }
            if (count > 0) {
                sl.sendParticles(ParticleTypes.FIREWORK, dead.getX(), dead.getY() + 1.0D, dead.getZ(), 15, 0.3D, 0.3D, 0.3D, 0.15D);
                sl.playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
    }

    /** 1초에 최대 CHAIN_ARROWS_PER_SECOND 발까지만 */
    private static int chainBudget(Player p, long now) {
        CompoundTag pd = p.getPersistentData();
        if (now - pd.getLong(P_CHAIN_WINDOW) >= 20) {
            pd.putLong(P_CHAIN_WINDOW, now);
            pd.putInt(P_CHAIN_COUNT, 0);
        }
        return Math.max(0, CHAIN_ARROWS_PER_SECOND - pd.getInt(P_CHAIN_COUNT));
    }

    @SubscribeEvent
    public static void countChain(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        if (event.getEntity() instanceof Arrow a && a.getPersistentData().getInt(K_CHAIN_GEN) > 0
                && a.getOwner() instanceof Player p && !event.loadedFromDisk()) {
            p.getPersistentData().putInt(P_CHAIN_COUNT, p.getPersistentData().getInt(P_CHAIN_COUNT) + 1);
        }
    }

    // ───────────────────── 연금술 Ⅴ 잔류 구름 ─────────────────────

    private record Cloud(ServerLevel level, Vec3 pos, MobEffectInstance effect, int[] ticksLeft) {
        Cloud(ServerLevel level, Vec3 pos, MobEffectInstance effect, int ticks) {
            this(level, pos, effect, new int[]{ticks});
        }
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();

    /** 적에게만 효과를 주는 잔류 구름 (눈골렘 물약 루트도 사용) */
    public static void addCloud(ServerLevel level, Vec3 pos, MobEffectInstance effect, int ticks) {
        if (CLOUDS.size() < 64) CLOUDS.add(new Cloud(level, pos, effect, ticks));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || CLOUDS.isEmpty()) return;
        Iterator<Cloud> it = CLOUDS.iterator();
        while (it.hasNext()) {
            Cloud c = it.next();
            c.ticksLeft()[0]--;
            if (c.ticksLeft()[0] % 10 == 0) {
                c.level().sendParticles(ParticleTypes.EFFECT, c.pos().x, c.pos().y + 0.3D, c.pos().z, 12, 1.5D, 0.2D, 1.5D, 0.0D);
                for (LivingEntity e : EnchantUtil.enemiesNear(c.level(), c.pos(), 3.0D)) {
                    changmin.changmin_villager_turret.effect.UndeadPoison.apply(e, new MobEffectInstance(c.effect()), null);
                }
            }
            if (c.ticksLeft()[0] <= 0) it.remove();
        }
    }
}
