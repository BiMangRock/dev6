package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.feature.enchant.ArmorEnchantHandler;
import changmin.changmin_villager_turret.feature.enchant.EnchantUtil;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 🏭 골렘 터렛 공통 (철골렘 터렛 · 눈골렘 터렛)
 *
 * - 일정 쿨마다 수호자(골렘)를 소환하고, 수호자가 좀비를 잡으면 이 터렛이 경험치를 얻습니다.
 * - 업그레이드는 테크트리: 앞 단계를 찍어야 다음이 열리고, 루트 A/B 는 하나만 선택(영구 고정)
 * - 업그레이드 단계·선택 루트는 클라이언트에도 동기화(★ 업그레이드 가능 표시용)
 */
public abstract class GolemTurretEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(GolemTurretEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(GolemTurretEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(GolemTurretEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(GolemTurretEntity.class, EntityDataSerializers.COMPOUND_TAG);

    public static final String KEY_OWNER = "cvt_guardian_owner";
    public static final int MAX_LEVEL = 5;
    private static final String ROUTE = "route";
    private static final String[] ROMAN = {"Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ", "Ⅴ"};

    private int summonTimer = 40;

    /** 업그레이드 종류 */
    public enum Kind { SUMMON, ROUTE, ENCHANT, COMMON }

    /** 업그레이드 항목 (route 는 ROUTE 종류만 "A"/"B") */
    public record Upgrade(String id, Kind kind, @Nullable String route) {}

    protected GolemTurretEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(TURRET_LEVEL, 1);
        this.entityData.define(XP, 0);
        this.entityData.define(NEEDED_XP, 2);
        this.entityData.define(UPGRADES, new CompoundTag());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    // ───────────────────── 하위 클래스가 정하는 것 ─────────────────────

    /** 이 터렛의 업그레이드 목록 (거래 화면 순서) */
    protected abstract List<Upgrade> upgrades();

    /** 수호자 한 마리 생성 (아직 월드에 추가 전) */
    @Nullable
    protected abstract Mob createGuardian(ServerLevel level);

    /** 현재 업그레이드로 수호자 능력치 묶음 계산 */
    public abstract CompoundTag buildStats();

    /** 수호자에게 능력치 적용 */
    protected abstract void applyStats(Mob guardian, CompoundTag stats);

    /** 소환 쿨(틱), 동시 최대 수 */
    protected abstract int summonCooldown();
    protected abstract int maxGuardians();

    /** 하급/중급/상급 토큰 */
    public abstract Item[] tokens();

    /** 이 터렛 언어 키 접두사 (예: "iron_golem") */
    protected abstract String key();

    protected abstract int titleColor();

    // ───────────────────── 업그레이드 상태 ─────────────────────

    public int up(String id) {
        return this.entityData.get(UPGRADES).getInt(id);
    }

    public String route() {
        return this.entityData.get(UPGRADES).getString(ROUTE);
    }

    /** 선택한 루트의 단계 */
    public int routeLevel() {
        int max = 0;
        for (Upgrade u : upgrades()) {
            if (u.kind() == Kind.ROUTE) max = Math.max(max, up(u.id()));
        }
        return max;
    }

    private void setUp(String id, int level, @Nullable String route) {
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(id, level);
        if (route != null) tag.putString(ROUTE, route);
        this.entityData.set(UPGRADES, tag);
    }

    /** 이 단계를 살 수 없는 이유 (살 수 있으면 null) */
    @Nullable
    public Component lockReason(Upgrade u, int next) {
        String p = "changmin_villager_turret.golem.lock.";
        switch (u.kind()) {
            case SUMMON -> {
                int needRoute = next >= 3 ? next - 2 : 0; // 소환 Ⅲ/Ⅳ/Ⅴ ← 루트 Ⅰ/Ⅱ/Ⅲ
                if (routeLevel() < needRoute) return TurretTradeUtil.tr(p + "route_level", ROMAN[needRoute - 1]);
            }
            case ROUTE -> {
                String chosen = route();
                if (!chosen.isEmpty() && !chosen.equals(u.route())) return TurretTradeUtil.tr(p + "other_route");
                if (up("summon") < 2) return TurretTradeUtil.tr(p + "summon", ROMAN[1]);
            }
            case ENCHANT -> {
                if (up("summon") < next) return TurretTradeUtil.tr(p + "summon", ROMAN[next - 1]);
            }
            case COMMON -> {
                if (next >= 3 && up("summon") < 3) return TurretTradeUtil.tr(p + "summon", ROMAN[2]);
            }
        }
        return null;
    }

    // ───────────────────── 거래(업그레이드) 화면 ─────────────────────

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = new MerchantOffers();
            MerchantOffers emerald = new MerchantOffers();
            Item[] tk = tokens();
            for (Upgrade u : upgrades()) {
                int cur = up(u.id());
                String base = "changmin_villager_turret.golem." + key() + "." + u.id();
                if (cur >= MAX_LEVEL) {
                    ItemStack done = receipt(u.id(), TurretTradeUtil.tr(base).append(" MAX"),
                            TurretTradeUtil.line(TurretTradeUtil.tr("changmin_villager_turret.golem.maxed"), TurretTradeUtil.GRAY));
                    MerchantOffer o = new MerchantOffer(new ItemStack(tk[2]), done, 1, 0, 0.0F);
                    o.setToOutOfStock();
                    this.offers.add(o);
                    continue;
                }
                int next = cur + 1;
                MutableComponent title = TurretTradeUtil.tr(base).append(" " + ROMAN[next - 1]);
                Component desc = TurretTradeUtil.tr(base + "." + next);
                Component lock = lockReason(u, next);

                ItemStack result;
                if (lock != null) {
                    result = receipt(u.id(), Component.literal("🔒 ").append(title),
                            TurretTradeUtil.line(desc, TurretTradeUtil.GRAY),
                            TurretTradeUtil.line(lock, 0xFF5555));
                } else if (u.kind() == Kind.ROUTE && route().isEmpty()) {
                    result = receipt(u.id(), title,
                            TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                            TurretTradeUtil.line(desc, TurretTradeUtil.YELLOW),
                            TurretTradeUtil.line(TurretTradeUtil.tr("changmin_villager_turret.golem.route_warning"), 0xFF5555));
                } else {
                    result = receipt(u.id(), title,
                            TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                            TurretTradeUtil.line(desc, TurretTradeUtil.YELLOW));
                }

                ItemStack tokenCost = switch (next) {
                    case 1 -> new ItemStack(tk[0], 1);
                    case 2 -> new ItemStack(tk[0], 2);
                    case 3 -> new ItemStack(tk[1], 1);
                    case 4 -> new ItemStack(tk[1], 2);
                    default -> new ItemStack(tk[2], 1);
                };
                int emeralds = switch (next) { case 1 -> 8; case 2 -> 16; case 3 -> 24; case 4 -> 40; default -> 64; };

                MerchantOffer byToken = new MerchantOffer(tokenCost, result.copy(), 1, 2, 0.0F);
                MerchantOffer byEmerald = new MerchantOffer(new ItemStack(Items.EMERALD, emeralds), result.copy(), 1, 2, 0.0F);
                if (lock != null) {
                    byToken.setToOutOfStock();
                    byEmerald.setToOutOfStock();
                }
                this.offers.add(byToken);
                emerald.add(byEmerald);
            }
            this.offers.addAll(emerald);
            this.offers.add(0, changmin.changmin_villager_turret.feature.stats.TurretStats.card(this)); // 📊 전투 기록
        }
        return this.offers;
    }

    private ItemStack receipt(String id, Component title, TurretTradeUtil.Line... lines) {
        return TurretTradeUtil.upgradeReceipt(Items.PAPER, this, id, title, titleColor(), lines);
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide || !offer.getResult().hasTag()) return;
        String id = offer.getResult().getTag().getString("UpgradeType");
        for (Upgrade u : upgrades()) {
            if (!u.id().equals(id)) continue;
            int next = up(id) + 1;
            if (next > MAX_LEVEL || lockReason(u, next) != null) return;
            setUp(id, next, u.kind() == Kind.ROUTE ? u.route() : null);
            this.playSound(SoundEvents.ANVIL_USE, 1.0F, 1.0F);
            Player p = this.getTradingPlayer();
            if (p != null) {
                p.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.golem.upgraded",
                        TurretTradeUtil.tr("changmin_villager_turret.golem." + key() + "." + id), ROMAN[next - 1])
                        .withStyle(ChatFormatting.GREEN), true);
            }
            refreshGuardians();
            this.refreshTradeScreen();
            return;
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide) {
            if (this.getTradingPlayer() != null && this.getTradingPlayer() != player) return InteractionResult.FAIL;
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    // ───────────────────── 소환 ─────────────────────

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;
        if (--this.summonTimer > 0) return;
        this.summonTimer = 20; // 조건이 안 맞으면 1초 뒤 다시 확인

        List<Mob> mine = guardians(sl);
        if (mine.size() >= maxGuardians()) return;
        boolean enemyNear = !sl.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(20.0D),
                e -> e.isAlive() && IZombieTribe.isZombieTribe(e)).isEmpty();
        if (!enemyNear) return;

        Mob g = createGuardian(sl);
        if (g == null) return;
        double a = this.random.nextDouble() * Math.PI * 2.0D;
        g.moveTo(this.getX() + Math.cos(a) * 1.5D, this.getY(), this.getZ() + Math.sin(a) * 1.5D, this.getYRot(), 0.0F);
        g.getPersistentData().putUUID(KEY_OWNER, this.getUUID());
        CompoundTag stats = buildStats();
        int life = stats.getInt("lifetime");
        if (life > 0) g.getPersistentData().putInt(ArmorEnchantHandler.K_LIFETIME, life);
        applyStats(g, stats);
        g.setHealth(g.getMaxHealth());
        sl.addFreshEntity(g);
        sl.sendParticles(ParticleTypes.CLOUD, g.getX(), g.getY() + 0.5D, g.getZ(), 15, 0.4D, 0.6D, 0.4D, 0.02D);
        this.playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.0F, 1.2F);
        this.summonTimer = this.buffCooldown(summonCooldown());
    }

    public List<Mob> guardians(ServerLevel sl) {
        UUID me = this.getUUID();
        return sl.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(64.0D),
                m -> m.isAlive() && m.getPersistentData().hasUUID(KEY_OWNER) && me.equals(m.getPersistentData().getUUID(KEY_OWNER)));
    }

    /** 업그레이드·레벨업 후 살아있는 수호자 능력치 갱신 */
    public void refreshGuardians() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        CompoundTag stats = buildStats();
        for (Mob g : guardians(sl)) {
            float ratio = g.getHealth() / Math.max(1.0F, g.getMaxHealth());
            applyStats(g, stats);
            g.setHealth(g.getMaxHealth() * ratio);
            if (stats.getInt("lifetime") <= 0) g.getPersistentData().remove(ArmorEnchantHandler.K_LIFETIME);
        }
    }

    /** 터렛 레벨 보정: 레벨당 +5% */
    public double levelScale() {
        return 1.0D + (getTurretLevel() - 1) * 0.05D;
    }

    /** 수호자 피해·처치가 이 터렛 덕분일 때 (GuardianEventHandler) */
    public static boolean isEnemy(Entity e) {
        return EnchantUtil.isEnemy(e);
    }

    // ───────────────────── 레벨·경험치 ─────────────────────

    @Override public int getTurretLevel() { return this.entityData.get(TURRET_LEVEL); }
    @Override public int getXp() { return this.entityData.get(XP); }
    @Override public int getNeededXp() { return this.entityData.get(NEEDED_XP); }

    @Override
    public void addXp(int amount) {
        int xp = getXp() + amount;
        int lvl = getTurretLevel();
        int need = getNeededXp();
        if (xp >= need) {
            xp -= need;
            lvl++;
            this.entityData.set(TURRET_LEVEL, lvl);
            this.entityData.set(NEEDED_XP, need + 1);
            this.entityData.set(XP, xp);
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0D + (lvl - 1) * 5.0D);
            this.heal(5.0F);
            this.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
            if (!this.level().isClientSide) {
                this.spawnAtLocation(TurretTradeUtil.boundToken(tokens()[0], this, 1,
                        TurretTradeUtil.tr("item.changmin_villager_turret." + key() + "_point_token_low"), titleColor()), 0.5F);
            }
            this.celebrateLevelUp(lvl);
            refreshGuardians();
        } else {
            this.entityData.set(XP, xp);
        }
    }

    // ───────────────────── 저장 ─────────────────────

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TurretLevel", getTurretLevel());
        tag.putInt("TurretXP", getXp());
        tag.putInt("NeededXP", getNeededXp());
        tag.put("GolemUpgrades", this.entityData.get(UPGRADES).copy());
        tag.putInt("SummonTimer", this.summonTimer);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TurretLevel")) this.entityData.set(TURRET_LEVEL, tag.getInt("TurretLevel"));
        if (tag.contains("TurretXP")) this.entityData.set(XP, tag.getInt("TurretXP"));
        if (tag.contains("NeededXP")) this.entityData.set(NEEDED_XP, tag.getInt("NeededXP"));
        if (tag.contains("GolemUpgrades")) this.entityData.set(UPGRADES, tag.getCompound("GolemUpgrades"));
        if (tag.contains("SummonTimer")) this.summonTimer = tag.getInt("SummonTimer");
        float hp = this.getHealth();
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0D + (getTurretLevel() - 1) * 5.0D);
        if (tag.contains("Health")) this.setHealth(Math.min(hp, this.getMaxHealth()));
    }

    @Override
    public Component getDisplayName() {
        return this.getType().getDescription();
    }

    /** 이름표에 보여줄 루트 이름 (없으면 빈 문자열 키) */
    public Component routeName() {
        String r = route();
        if (r.isEmpty()) return TurretTradeUtil.tr("changmin_villager_turret.golem.no_route");
        for (Upgrade u : upgrades()) {
            if (u.kind() == Kind.ROUTE && r.equals(u.route())) {
                return TurretTradeUtil.tr("changmin_villager_turret.golem." + key() + "." + u.id());
            }
        }
        return Component.empty();
    }
}
