package changmin.changmin_villager_turret.feature.enchant;

import changmin.changmin_villager_turret.effect.CowerEffect;
import changmin.changmin_villager_turret.feature.affix.AffixRewards;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaOrbEntity;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.List;

/**
 * ⚔️ 검 마법부여: 위축 · 수확자 · 과충전 · 좀비화 역전 · 굶주린 칼날
 * (위축의 피해 감소 자체는 검·활 공통으로 여기서 처리)
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WeaponEnchantHandler {

    private WeaponEnchantHandler() {}

    public static final String KEY_COWER_BY = "cvt_cower_by";
    private static final String KEY_OC_HITS = "cvt_oc_hits";
    public static final String KEY_OC_LEVEL = "cvt_oc_level";
    public static final String KEY_OC_BOUNCE = "cvt_oc_bounce";
    public static final String KEY_NO_PACK = "cvt_no_pack";
    public static final String KEY_HUNGER_BONUS = "cvt_hunger_bonus";
    private static final String KEY_HUNGER_LAST = "cvt_hunger_last";
    private static final String KEY_REDEEMED = "cvt_redeemed";

    /** 근접 공격인지 (투사체가 아니라 직접 때림) */
    private static boolean isMelee(DamageSource src, Player p) {
        return src.getEntity() == p && src.getDirectEntity() == p;
    }

    // ───────────────────── 피해 ─────────────────────

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        DamageSource src = event.getSource();

        // 😨 위축된 몹이 주는 피해 감소 (+ Ⅴ: 시전자 회복)
        if (src.getEntity() instanceof LivingEntity attacker) {
            MobEffectInstance cower = attacker.getEffect(ModEffects.COWER.get());
            if (cower != null) {
                float red = CowerEffect.reduction(cower.getAmplifier());
                float dealt = event.getAmount() * (1.0F - red);
                event.setAmount(dealt);
                if (cower.getAmplifier() >= 4 && attacker.getPersistentData().hasUUID(KEY_COWER_BY)) {
                    Player caster = attacker.level().getPlayerByUUID(attacker.getPersistentData().getUUID(KEY_COWER_BY));
                    if (caster != null && caster.isAlive()) caster.heal(dealt);
                }
            }
        }

        if (EnchantUtil.isSecondary()) return;
        if (!(src.getEntity() instanceof Player player) || !isMelee(src, player)) return;
        if (!EnchantUtil.isEnemy(victim)) return;

        // 😨 위축 (검)
        EnchantUtil.applyCower(victim, ModEnchantments.mainHand(player, ModEnchantments.COWERING), player);

        // 🍖 굶주린 칼날: 쌓인 보너스만큼 피해 추가
        ItemStack weapon = player.getMainHandItem();
        if (ModEnchantments.mainHand(player, ModEnchantments.HUNGRY_BLADE) > 0 && weapon.hasTag()) {
            event.setAmount(event.getAmount() + weapon.getTag().getFloat(KEY_HUNGER_BONUS));
        }

        // ⚡ 과충전: N번째 타격마다 플라즈마 마법구
        int oc = ModEnchantments.mainHand(player, ModEnchantments.OVERCHARGE);
        if (oc > 0) {
            int every = ModEnchantments.pick(oc, 4, 3, 3, 2, 1);
            CompoundTag pd = player.getPersistentData();
            int hits = pd.getInt(KEY_OC_HITS) + 1;
            if (hits >= every) {
                hits = 0;
                Vec3 eye = player.getEyePosition();
                fireOrb(player, eye, victim.position().add(0, victim.getBbHeight() * 0.5D, 0).subtract(eye), oc,
                        oc >= 5 ? 3 : 0);
            }
            pd.putInt(KEY_OC_HITS, hits);
        }
    }

    /** 과충전 마법구 발사 */
    static void fireOrb(Player owner, Vec3 from, Vec3 dir, int level, int bounces) {
        PlasmaOrbEntity orb = new PlasmaOrbEntity(owner.level(), owner);
        orb.setDamage((float) ModEnchantments.pick(level, 4.0D, 6.0D, 8.0D, 10.0D, 12.0D));
        orb.setStunDuration(30);
        orb.setOrbScale(0.6F);
        orb.setPos(from.x, from.y, from.z);
        orb.shoot(dir.x, dir.y, dir.z, 1.6F, 0.0F);
        orb.getPersistentData().putInt(KEY_OC_LEVEL, level);
        orb.getPersistentData().putInt(KEY_OC_BOUNCE, bounces);
        owner.level().addFreshEntity(orb);
        owner.playSound(SoundEvents.BEACON_POWER_SELECT, 0.6F, 1.6F);
    }

    /** 과충전 마법구가 맞았을 때: Ⅲ+ 폭발, Ⅴ 튕김 */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onOrbHit(LivingHurtEvent event) {
        if (EnchantUtil.isSecondary() || event.isCanceled()) return;
        if (!(event.getSource().getDirectEntity() instanceof PlasmaOrbEntity orb)) return;
        int level = orb.getPersistentData().getInt(KEY_OC_LEVEL);
        if (level <= 0 || !(orb.getOwner() instanceof Player owner)) return;
        LivingEntity victim = event.getEntity();
        if (!EnchantUtil.isEnemy(victim)) return;

        if (level >= 3) {
            EnchantUtil.blast(victim.level(), victim.position(), 2.5D, 3.0F, victim.damageSources().indirectMagic(orb, owner));
        }
        int bounces = orb.getPersistentData().getInt(KEY_OC_BOUNCE);
        if (bounces > 0) {
            orb.getPersistentData().putInt(KEY_OC_BOUNCE, 0); // 같은 마법구가 두 번 튕기지 않게
            List<LivingEntity> next = EnchantUtil.enemiesNear(victim.level(), victim.position(), 8.0D);
            next.remove(victim);
            next.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(victim))).ifPresent(t -> {
                Vec3 from = victim.position().add(0, victim.getBbHeight() * 0.5D, 0);
                Vec3 dir = t.position().add(0, t.getBbHeight() * 0.5D, 0).subtract(from);
                fireOrb(owner, from.add(dir.normalize().scale(1.0D)), dir, level, bounces - 1);
            });
        }
    }

    // ───────────────────── 처치 ─────────────────────

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel sl)) return;
        if (!(event.getSource().getEntity() instanceof Player player)) return;

        // 🍖 굶주린 칼날: 처치마다 +0.1 (근접·원거리 상관없이 칼을 들고 있을 때)
        int hb = ModEnchantments.mainHand(player, ModEnchantments.HUNGRY_BLADE);
        if (hb > 0 && dead instanceof Enemy) {
            CompoundTag tag = player.getMainHandItem().getOrCreateTag();
            float max = (float) ModEnchantments.pick(hb, 2.0D, 3.0D, 5.0D, 7.0D, 10.0D);
            tag.putFloat(KEY_HUNGER_BONUS, Math.min(max, tag.getFloat(KEY_HUNGER_BONUS) + 0.1F));
            tag.putLong(KEY_HUNGER_LAST, sl.getGameTime());
            if (hb >= 5) player.heal(1.0F);
        }

        // 😇 좀비화 역전: 막타 친 좀비가 주민으로
        int rd = ModEnchantments.mainHand(player, ModEnchantments.REDEMPTION);
        if (rd > 0 && isMelee(event.getSource(), player) && IZombieTribe.isZombieTribe(dead)
                && !EnchantUtil.isBoss(dead) && player.getRandom().nextFloat() < ModEnchantments.pick(rd, 0.05D, 0.08D, 0.12D, 0.18D, 0.25D)) {
            redeem(sl, dead, rd, player);
        }
    }

    private static void redeem(ServerLevel sl, LivingEntity dead, int level, Player player) {
        Vec3 pos = dead.position();
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y + 1.0D, pos.z, 20, 0.4D, 0.6D, 0.4D, 0.0D);
        sl.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ZOMBIE_VILLAGER_CURE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.2F);

        // Ⅴ: 주민 터렛 Lv.1 (회수 불가). 주변에 이미 10기 이상이면 일반 주민으로
        if (level >= 5) {
            int existing = sl.getEntitiesOfClass(AbstractTurretEntity.class, dead.getBoundingBox().inflate(32.0D),
                    t -> t.getPersistentData().getBoolean(KEY_REDEEMED)).size();
            if (existing < 10) {
                Entity turret = ModEntityTypes.VILLAGER_TURRET.get().create(sl);
                if (turret != null) {
                    turret.moveTo(pos.x, pos.y, pos.z, dead.getYRot(), 0.0F);
                    turret.getPersistentData().putBoolean(KEY_NO_PACK, true);
                    turret.getPersistentData().putBoolean(KEY_REDEEMED, true);
                    sl.addFreshEntity(turret);
                    player.displayClientMessage(Component.translatable("changmin_villager_turret.enchant.redemption_turret")
                            .withStyle(ChatFormatting.GREEN), true);
                    return;
                }
            }
        }

        Villager villager = EntityType.VILLAGER.create(sl);
        if (villager != null) {
            villager.moveTo(pos.x, pos.y, pos.z, dead.getYRot(), 0.0F);
            sl.addFreshEntity(villager);
        }
        int emeralds = switch (level) {
            case 1 -> 1;
            case 2 -> 1 + sl.random.nextInt(2);
            case 3 -> 2 + sl.random.nextInt(2);
            default -> 3 + sl.random.nextInt(2);
        };
        dead.spawnAtLocation(new ItemStack(Items.EMERALD, emeralds));
        if (level >= 3 && sl.random.nextFloat() < 0.05F) {
            dead.spawnAtLocation(new ItemStack(ModItems.CONDENSED_EMERALD.get()));
        }
    }

    // ───────────────────── 수확자: 처치 경험치를 터렛에게 ─────────────────────

    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        Player player = event.getAttackingPlayer();
        LivingEntity dead = event.getEntity();
        if (player == null || !(dead.level() instanceof ServerLevel sl)) return;
        int lv = ModEnchantments.mainHand(player, ModEnchantments.HARVESTER);
        if (lv <= 0 || !IZombieTribe.isZombieTribe(dead)) return;

        double radius = ModEnchantments.pick(lv, 8.0D, 12.0D, 16.0D, 20.0D, 24.0D);
        AbstractTurretEntity lowest = sl.getEntitiesOfClass(AbstractTurretEntity.class, dead.getBoundingBox().inflate(radius),
                        AbstractTurretEntity::isAlive)
                .stream().min(Comparator.comparingInt(AbstractTurretEntity::getTurretLevel)).orElse(null);
        if (lowest == null) return;

        int xp = event.getDroppedExperience();
        double share = ModEnchantments.pick(lv, 0.25D, 0.40D, 0.60D, 0.80D, 1.00D);
        float f = (float) (Math.max(1, xp) * share);
        int give = (int) f;
        if (sl.random.nextFloat() < f - give) give++;
        if (give > 0) {
            lowest.addXp(give);
            if (lv < 5) event.setDroppedExperience(Math.max(0, xp - give)); // Ⅴ는 내 경험치는 그대로
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, lowest.getX(), lowest.getY() + 2.0D, lowest.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.0D);
        }

        // Ⅲ+ 낮은 확률로 그 터렛의 토큰
        double tokenChance = lv >= 5 ? 0.03D : lv == 4 ? 0.02D : lv == 3 ? 0.01D : 0.0D;
        if (tokenChance > 0 && sl.random.nextDouble() < tokenChance) {
            Item[] tokens = AffixRewards.tokenItems(lowest, sl.random);
            Item item = (lv >= 5 && sl.random.nextInt(3) == 0) ? tokens[1] : tokens[0];
            dead.spawnAtLocation(new ItemStack(item));
        }
    }

    // ───────────────────── 굶주린 칼날: 5분간 처치가 없으면 체력 감소 ─────────────────────

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        Player player = event.player;
        if (player.tickCount % 20 != 0 || player.isCreative() || player.isSpectator()) return;

        int hb = ModEnchantments.mainHand(player, ModEnchantments.HUNGRY_BLADE);
        if (hb <= 0) return;
        CompoundTag tag = player.getMainHandItem().getOrCreateTag();
        long now = player.level().getGameTime();
        if (!tag.contains(KEY_HUNGER_LAST)) {
            tag.putLong(KEY_HUNGER_LAST, now);
            return;
        }
        long idle = now - tag.getLong(KEY_HUNGER_LAST);
        if (idle < 6000) return; // 5분

        int interval = ModEnchantments.pick(hb, 200, 200, 100, 100, 60); // 느림 10초 / 보통 5초 / 빠름 3초
        if ((idle - 6000) % interval >= 20) return;
        if (player.getHealth() > 2.0F) {
            player.hurt(player.damageSources().starve(), 1.0F);
            player.displayClientMessage(Component.translatable("changmin_villager_turret.enchant.hungry_drain")
                    .withStyle(ChatFormatting.DARK_RED), true);
        }
    }
}
