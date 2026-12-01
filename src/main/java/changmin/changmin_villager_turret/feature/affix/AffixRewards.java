package changmin.changmin_villager_turret.feature.affix;

import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.guide.TurretAdvancements;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 🎁 특성 좀비 처치 보상
 *
 * 점수(하 1 / 중 2 / 상 3)에 따라:
 *   1~2점 : 하급 토큰 1개(50%), 에메랄드 1~2
 *   3~5점 : 하급 토큰 2~3, 에메랄드 3~5
 *   6~8점 : 중급 1 + 하급 1~2, 에메랄드 블록 1
 *   9~11점: 중급 1~2, 에메랄드 블록 2~3
 *   12점~ : 상급 1 + 중급 1, 응축된 에메랄드 1
 * 토큰은 마지막으로 잡은 터렛 종류의 것. 플레이어나 기타 원인이면 무작위 종류.
 * 잡은 터렛은 점수만큼 추가 경험치. 쌍둥이 짝은 모든 보상 절반.
 */
public final class AffixRewards {

    private AffixRewards() {}

    private static final double CREDIT_RANGE = 48.0D;
    private static final double ANNOUNCE_RANGE = 96.0D;

    public static void grant(Mob mob, DamageSource source) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        if (AffixData.isChild(mob)) return;
        List<Affix> affixes = AffixData.get(mob);
        if (affixes.isEmpty()) return;

        float mult = AffixData.rewardMult(mob);
        if (mult <= 0.0F) return;

        RandomSource random = mob.getRandom();
        int points = AffixData.points(affixes);
        int stars = AffixData.stars(affixes);
        boolean treasure = affixes.contains(Affix.TREASURE);

        Entity killer = source.getEntity();
        AbstractTurretEntity turret = resolveTurret(killer);
        Tokens tokens = tokensFor(turret, random);

        // ── 점수별 토큰·에메랄드 ──
        if (points >= 12) {
            drop(mob, tokens.high, 1, mult);
            drop(mob, tokens.mid, 1, mult);
            drop(mob, ModItems.CONDENSED_EMERALD.get(), 1, mult);
        } else if (points >= 9) {
            drop(mob, tokens.mid, 1 + random.nextInt(2), mult);
            drop(mob, Items.EMERALD_BLOCK, 2 + random.nextInt(2), mult);
        } else if (points >= 6) {
            drop(mob, tokens.mid, 1, mult);
            drop(mob, tokens.low, 1 + random.nextInt(2), mult);
            drop(mob, Items.EMERALD_BLOCK, 1, mult);
        } else if (points >= 3) {
            drop(mob, tokens.low, 2 + random.nextInt(2), mult);
            drop(mob, Items.EMERALD, 3 + random.nextInt(3), mult);
        } else if (points >= 1) {
            if (random.nextBoolean()) drop(mob, tokens.low, 1, mult);
            drop(mob, Items.EMERALD, 1 + random.nextInt(2), mult);
        }

        // ── 보물 ──
        if (treasure) {
            drop(mob, ModItems.CONDENSED_EMERALD.get(), 1, mult);
            drop(mob, randomTokens(random).high, 1, mult);
        }

        // ── 특성별 테마 드롭 (각 30%) ──
        for (Affix a : affixes) {
            ItemStack theme = a.themeDrop();
            if (!theme.isEmpty() && random.nextFloat() < 0.30F * mult) {
                mob.spawnAtLocation(theme);
            }
        }

        // ── ✨ 마법부여 책 (가끔) ──
        changmin.changmin_villager_turret.feature.enchant.EnchantDrops.rollAffixDrop(mob, stars, treasure, mult);

        // ── 잡은 터렛 추가 경험치 ──
        if (turret != null && turret.isAlive()) {
            int xp = Math.max(1, Math.round((points + (treasure ? 5 : 0)) * mult));
            turret.addXp(xp);
        }

        // ── 알림·발전과제 ──
        if (stars >= 4) announceKill(level, mob, killer, turret);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(mob) > CREDIT_RANGE * CREDIT_RANGE) continue;
            if (stars >= 3) TurretAdvancements.award(p, TurretAdvancements.KILL_STAR3);
            if (stars >= 5) TurretAdvancements.award(p, TurretAdvancements.KILL_STAR5);
            if (treasure) TurretAdvancements.award(p, TurretAdvancements.TREASURE_HUNTER);
        }
    }

    /** 투사체·벌 등을 거슬러 올라가 실제 터렛을 찾음 */
    @Nullable
    public static AbstractTurretEntity resolveTurret(@Nullable Entity killer) {
        if (killer instanceof AbstractTurretEntity t) return t;
        if (killer instanceof SummonedBeeEntity bee && bee.getParentTurret() != null) return bee.getParentTurret();
        // 골렘 터렛의 수호자가 잡았으면 그 터렛
        if (killer instanceof Mob guardian && killer.level() instanceof ServerLevel sl
                && guardian.getPersistentData().hasUUID(changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity.KEY_OWNER)
                && sl.getEntity(guardian.getPersistentData().getUUID(changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity.KEY_OWNER))
                    instanceof AbstractTurretEntity owner) {
            return owner;
        }
        return null;
    }

    private static void drop(Mob mob, Item item, int count, float mult) {
        float f = count * mult;
        int n = (int) f;
        if (mob.getRandom().nextFloat() < f - n) n++; // 소수점은 확률로
        if (n > 0) mob.spawnAtLocation(new ItemStack(item, n));
    }

    private static void announceKill(ServerLevel level, Mob mob, @Nullable Entity killer, @Nullable AbstractTurretEntity turret) {
        Component who;
        if (turret != null) who = turret.getDisplayName();
        else if (killer instanceof Player p) who = p.getDisplayName();
        else who = Component.translatable("changmin_villager_turret.affix.unknown_killer");

        Component msg = Component.translatable("changmin_villager_turret.affix.kill_announce", who, mob.getDisplayName())
                .withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(mob) <= ANNOUNCE_RANGE * ANNOUNCE_RANGE) p.sendSystemMessage(msg);
        }
    }

    // ───────────────────── 터렛별 토큰 ─────────────────────

    private record Tokens(Item low, Item mid, Item high) {
        static Tokens of(RegistryObject<Item> l, RegistryObject<Item> m, RegistryObject<Item> h) {
            return new Tokens(l.get(), m.get(), h.get());
        }
    }

    private static Tokens tokensFor(@Nullable AbstractTurretEntity turret, RandomSource random) {
        if (turret instanceof changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity golem) {
            Item[] t = golem.tokens();
            return new Tokens(t[0], t[1], t[2]);
        }
        if (turret instanceof HealerTurretEntity)
            return Tokens.of(ModItems.HEALER_POINT_TOKEN_LOW, ModItems.HEALER_POINT_TOKEN_MID, ModItems.HEALER_POINT_TOKEN_HIGH);
        if (turret instanceof TridentTurretEntity)
            return Tokens.of(ModItems.TRIDENT_POINT_TOKEN_LOW, ModItems.TRIDENT_POINT_TOKEN_MID, ModItems.TRIDENT_POINT_TOKEN_HIGH);
        if (turret instanceof TankerTurretEntity)
            return Tokens.of(ModItems.TANKER_POINT_TOKEN_LOW, ModItems.TANKER_POINT_TOKEN_MID, ModItems.TANKER_POINT_TOKEN_HIGH);
        if (turret instanceof LightningWizardEntity)
            return Tokens.of(ModItems.LIGHTNING_POINT_TOKEN_LOW, ModItems.LIGHTNING_POINT_TOKEN_MID, ModItems.LIGHTNING_POINT_TOKEN_HIGH);
        if (turret instanceof PlasmaWizardEntity)
            return Tokens.of(ModItems.PLASMA_POINT_TOKEN_LOW, ModItems.PLASMA_POINT_TOKEN_MID, ModItems.PLASMA_POINT_TOKEN_HIGH);
        if (turret instanceof BeeSummonerTurretEntity)
            return Tokens.of(ModItems.BEE_POINT_TOKEN_LOW, ModItems.BEE_POINT_TOKEN_MID, ModItems.BEE_POINT_TOKEN_HIGH);
        if (turret != null) // 주민 터렛
            return Tokens.of(ModItems.TURRET_POINT_TOKEN_LOW, ModItems.TURRET_POINT_TOKEN_MID, ModItems.TURRET_POINT_TOKEN_HIGH);
        return randomTokens(random);
    }

    /** [하급, 중급, 상급] 토큰 아이템. 터렛이 없으면 무작위 종류 */
    public static Item[] tokenItems(@Nullable AbstractTurretEntity turret, RandomSource random) {
        Tokens t = tokensFor(turret, random);
        return new Item[]{t.low, t.mid, t.high};
    }

    private static Tokens randomTokens(RandomSource random) {
        return switch (random.nextInt(7)) {
            case 0 -> Tokens.of(ModItems.HEALER_POINT_TOKEN_LOW, ModItems.HEALER_POINT_TOKEN_MID, ModItems.HEALER_POINT_TOKEN_HIGH);
            case 1 -> Tokens.of(ModItems.TRIDENT_POINT_TOKEN_LOW, ModItems.TRIDENT_POINT_TOKEN_MID, ModItems.TRIDENT_POINT_TOKEN_HIGH);
            case 2 -> Tokens.of(ModItems.TANKER_POINT_TOKEN_LOW, ModItems.TANKER_POINT_TOKEN_MID, ModItems.TANKER_POINT_TOKEN_HIGH);
            case 3 -> Tokens.of(ModItems.LIGHTNING_POINT_TOKEN_LOW, ModItems.LIGHTNING_POINT_TOKEN_MID, ModItems.LIGHTNING_POINT_TOKEN_HIGH);
            case 4 -> Tokens.of(ModItems.PLASMA_POINT_TOKEN_LOW, ModItems.PLASMA_POINT_TOKEN_MID, ModItems.PLASMA_POINT_TOKEN_HIGH);
            case 5 -> Tokens.of(ModItems.BEE_POINT_TOKEN_LOW, ModItems.BEE_POINT_TOKEN_MID, ModItems.BEE_POINT_TOKEN_HIGH);
            default -> Tokens.of(ModItems.TURRET_POINT_TOKEN_LOW, ModItems.TURRET_POINT_TOKEN_MID, ModItems.TURRET_POINT_TOKEN_HIGH);
        };
    }
}
