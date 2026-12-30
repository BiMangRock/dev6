package changmin.changmin_villager_turret.feature.wave;

import changmin.changmin_villager_turret.feature.affix.AffixData;
import changmin.changmin_villager_turret.feature.affix.AffixRewards;
import changmin.changmin_villager_turret.feature.affix.WaveMobs;
import changmin.changmin_villager_turret.feature.stats.TurretStats;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 🌊 웨이브 진행 (자원 수확 주민 1마리 = 웨이브 1개)
 *
 *  - 전투 시작: 웨이브 번호 +1, 변이 1~2개 굴림, 타이틀·효과음 알림, 주변 터렛 "이번 웨이브" 기록 초기화
 *  - 전투 중: 변이 효과(안개·눈보라·뇌우·핏빛 달), 25% 확률로 보물 수레 이벤트
 *  - 전투 종료: 남은 좀비 3마리 이하면 클리어 → 보상 (연속 클리어 콤보 배율, 무피해 보너스, 황금 웨이브 2배)
 *              그보다 많이 남으면 정리 실패 → 콤보 초기화
 *
 * 상태는 주민 persistentData 에 저장되어 재접속해도 이어집니다.
 */
public final class WaveDirector {

    private WaveDirector() {}

    private static final String ACTIVE = "cvt_wave_active";
    private static final String NUM = "cvt_wave_num";
    private static final String MUTS = "cvt_wave_muts";
    private static final String COMBO = "cvt_wave_combo";
    private static final String LOST = "cvt_wave_lost";
    private static final String TREASURE_IN = "cvt_wave_treasure_in";
    private static final String WEATHER = "cvt_wave_weather";

    private static final double RANGE = 64.0D;
    private static final int CLEAR_LEFTOVER = 3;

    // ───────────────────── 조회 ─────────────────────

    public static Set<WaveMutation> mutations(Entity villager) {
        Set<WaveMutation> set = EnumSet.noneOf(WaveMutation.class);
        CompoundTag pd = villager.getPersistentData();
        if (!pd.getBoolean(ACTIVE)) return set;
        ListTag list = pd.getList(MUTS, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            WaveMutation m = WaveMutation.byId(list.getString(i));
            if (m != null) set.add(m);
        }
        return set;
    }

    /** 소환 수 배율 (물량 공세 2배 / 정예 절반) */
    public static double countMultiplier(Entity villager) {
        Set<WaveMutation> m = mutations(villager);
        if (m.contains(WaveMutation.HORDE)) return 2.0D;
        if (m.contains(WaveMutation.ELITE)) return 0.5D;
        return 1.0D;
    }

    // ───────────────────── 매 틱 ─────────────────────

    /** 자원 수확 주민 aiStep 에서 매 틱 호출 */
    public static void tick(PathfinderMob villager, boolean combat, int waveLevel) {
        if (!(villager.level() instanceof ServerLevel sl)) return;
        CompoundTag pd = villager.getPersistentData();
        boolean active = pd.getBoolean(ACTIVE);

        if (combat && !active) {
            startWave(sl, villager, waveLevel);
        } else if (!combat && active) {
            endWave(sl, villager, waveLevel);
        } else if (combat) {
            tickEffects(sl, villager);
        }
    }

    private static void startWave(ServerLevel sl, PathfinderMob villager, int waveLevel) {
        CompoundTag pd = villager.getPersistentData();
        RandomSource r = villager.getRandom();
        int num = pd.getInt(NUM) + 1;
        pd.putInt(NUM, num);
        pd.putBoolean(ACTIVE, true);
        pd.putBoolean(LOST, false);

        // 변이 1개(70%) 또는 2개(30%)
        List<WaveMutation> chosen = new ArrayList<>();
        int count = r.nextFloat() < 0.30F ? 2 : 1;
        List<WaveMutation> pool = new ArrayList<>(List.of(WaveMutation.values()));
        while (chosen.size() < count && !pool.isEmpty()) {
            WaveMutation m = pool.remove(r.nextInt(pool.size()));
            if (chosen.stream().noneMatch(c -> c.conflictsWith(m))) chosen.add(m);
        }
        ListTag list = new ListTag();
        for (WaveMutation m : chosen) list.add(StringTag.valueOf(m.id));
        pd.put(MUTS, list);

        // 날씨 변이
        boolean weather = false;
        if (chosen.contains(WaveMutation.STORM)) { sl.setWeatherParameters(0, 12000, true, true); weather = true; }
        if (chosen.contains(WaveMutation.BLIZZARD)) { sl.setWeatherParameters(0, 12000, true, false); weather = true; }
        pd.putBoolean(WEATHER, weather);

        // 보물 수레: 25% 확률, 30~90초 뒤
        pd.putInt(TREASURE_IN, r.nextFloat() < 0.25F ? 600 + r.nextInt(1200) : -1);

        // 주변 터렛 "이번 웨이브" 기록 초기화
        for (AbstractTurretEntity t : sl.getEntitiesOfClass(AbstractTurretEntity.class, villager.getBoundingBox().inflate(RANGE))) {
            TurretStats.resetWave(t);
        }

        // 알림
        MutableComponent sub = Component.empty();
        for (int i = 0; i < chosen.size(); i++) {
            if (i > 0) sub.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY));
            sub.append(Component.translatable(chosen.get(i).langKey()).withStyle(chosen.get(i).color));
        }
        Component title = Component.translatable("changmin_villager_turret.wave.start", num).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        for (ServerPlayer p : near(sl, villager)) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 15));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.4F, 1.4F);
            for (WaveMutation m : chosen) {
                p.sendSystemMessage(Component.translatable(m.langKey()).withStyle(m.color)
                        .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                        .append(Component.translatable(m.langKey() + ".desc").withStyle(ChatFormatting.GRAY)));
            }
        }
    }

    private static void endWave(ServerLevel sl, PathfinderMob villager, int waveLevel) {
        CompoundTag pd = villager.getPersistentData();
        Set<WaveMutation> muts = mutations(villager);
        int num = pd.getInt(NUM);
        pd.putBoolean(ACTIVE, false);
        if (pd.getBoolean(WEATHER)) sl.setWeatherParameters(6000, 0, false, false);

        UUID ownerId = AffixData.waveId(villager);
        int leftover = sl.getEntitiesOfClass(Mob.class, villager.getBoundingBox().inflate(RANGE),
                m -> m.isAlive() && ownerId.equals(AffixData.waveOwner(m))
                        && !AffixData.has(m, changmin.changmin_villager_turret.feature.affix.Affix.TREASURE)).size(); // 도망치는 보물 좀비는 제외
        List<ServerPlayer> players = near(sl, villager);
        if (leftover > CLEAR_LEFTOVER) {
            pd.putInt(COMBO, 0);
            for (ServerPlayer p : players) {
                p.sendSystemMessage(Component.translatable("changmin_villager_turret.wave.failed", num, leftover).withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        int combo = pd.getInt(COMBO) + 1;
        pd.putInt(COMBO, combo);
        double mult = Math.min(2.0D, 1.0D + 0.1D * (combo - 1));
        if (muts.contains(WaveMutation.GOLDEN)) mult *= 2.0D;
        boolean flawless = !pd.getBoolean(LOST);

        RandomSource r = villager.getRandom();
        int lvl = Math.max(1, Math.min(5, waveLevel));
        dropScaled(villager, AffixRewards.tokenItems(null, r)[0], lvl, mult);
        dropScaled(villager, Items.EMERALD, lvl * 4, mult);
        if (flawless) {
            villager.spawnAtLocation(new ItemStack(AffixRewards.tokenItems(null, r)[1]));
        }
        if (lvl >= 5 && r.nextFloat() < 0.25F * mult) {
            villager.spawnAtLocation(new ItemStack(ModItems.CONDENSED_EMERALD.get()));
        }

        sl.sendParticles(ParticleTypes.FIREWORK, villager.getX(), villager.getY() + 2.0D, villager.getZ(), 40, 0.6D, 0.8D, 0.6D, 0.15D);
        Component title = Component.translatable("changmin_villager_turret.wave.clear", num).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        MutableComponent sub = Component.translatable("changmin_villager_turret.wave.combo", combo, String.format("%.1f", mult))
                .withStyle(ChatFormatting.GOLD);
        if (flawless) sub.append(Component.literal(" · ")).append(Component.translatable("changmin_villager_turret.wave.flawless").withStyle(ChatFormatting.AQUA));
        for (ServerPlayer p : players) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 40, 15));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7F, 1.0F);
        }
    }

    private static void dropScaled(Entity at, Item item, int base, double mult) {
        double f = base * mult;
        int n = (int) f;
        if (at.level().random.nextDouble() < f - n) n++;
        while (n > 0) {
            int c = Math.min(n, item.getMaxStackSize());
            at.spawnAtLocation(new ItemStack(item, c));
            n -= c;
        }
    }

    private static void tickEffects(ServerLevel sl, PathfinderMob villager) {
        CompoundTag pd = villager.getPersistentData();
        int t = villager.tickCount;
        Set<WaveMutation> muts = mutations(villager);

        // 💰 보물 수레
        int treasureIn = pd.getInt(TREASURE_IN);
        if (treasureIn > 0) {
            pd.putInt(TREASURE_IN, --treasureIn);
            if (treasureIn == 0) treasureCart(sl, villager);
        }

        if (t % 20 != 0) return;
        List<ServerPlayer> players = near(sl, villager);

        if (muts.contains(WaveMutation.FOG) && t % 40 == 0) {
            for (ServerPlayer p : players) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
        }
        if (muts.contains(WaveMutation.BLIZZARD)) {
            for (ServerPlayer p : players) {
                sl.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 2.0D, p.getZ(), 30, 6.0D, 2.0D, 6.0D, 0.05D);
                if (!p.isCreative() && !p.isSpectator() && sl.canSeeSky(p.blockPosition().above())) {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false));
                    p.setTicksFrozen(Math.min(p.getTicksFrozen() + 60, 200));
                }
            }
        }
        if (muts.contains(WaveMutation.BLOOD_MOON)) {
            // 날짜(달 모양·지역 난이도에 쓰임)는 그대로 두고 시각만 한밤중으로 고정
            long time = sl.getDayTime();
            sl.setDayTime(time - Math.floorMod(time, 24000L) + 18000L);
            if (t % 60 == 0) {
                sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.7F, 0.0F, 0.0F), 1.5F),
                        villager.getX(), villager.getY() + 4.0D, villager.getZ(), 40, 12.0D, 3.0D, 12.0D, 0.0D);
            }
        }
        if (muts.contains(WaveMutation.STORM) && t % 160 == 0) {
            UUID owner = AffixData.waveId(villager);
            List<Mob> wave = sl.getEntitiesOfClass(Mob.class, villager.getBoundingBox().inflate(RANGE),
                    m -> m.isAlive() && owner.equals(AffixData.waveOwner(m)));
            if (!wave.isEmpty()) {
                Mob lucky = wave.get(villager.getRandom().nextInt(wave.size()));
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                if (bolt != null) {
                    bolt.moveTo(lucky.getX(), lucky.getY(), lucky.getZ());
                    bolt.setVisualOnly(true);
                    sl.addFreshEntity(bolt);
                }
                lucky.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, MobEffectInstance.INFINITE_DURATION, 0));
                lucky.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MobEffectInstance.INFINITE_DURATION, 0));
                lucky.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
            }
        }
    }

    private static void treasureCart(ServerLevel sl, PathfinderMob villager) {
        int n = 3 + villager.getRandom().nextInt(3);
        for (int i = 0; i < n; i++) {
            WaveMobs.spawnTreasure(sl, villager);
        }
        for (ServerPlayer p : near(sl, villager)) {
            p.sendSystemMessage(Component.translatable("changmin_villager_turret.wave.treasure_cart", n).withStyle(ChatFormatting.GOLD));
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.8F, 1.6F);
        }
    }

    /** 터렛이 부서지면 근처 진행 중인 웨이브의 무피해 보너스 취소 */
    public static void onTurretLost(AbstractTurretEntity dead) {
        if (!(dead.level() instanceof ServerLevel sl)) return;
        for (PathfinderMob v : sl.getEntitiesOfClass(PathfinderMob.class, dead.getBoundingBox().inflate(RANGE),
                e -> e.getPersistentData().getBoolean(ACTIVE))) {
            v.getPersistentData().putBoolean(LOST, true);
        }
    }

    private static List<ServerPlayer> near(ServerLevel sl, Entity villager) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(villager) <= RANGE * RANGE) out.add(p);
        }
        return out;
    }
}
