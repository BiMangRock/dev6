package changmin.changmin_villager_turret.feature.affix;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 💾 몹에 붙은 특성 정보 저장/조회 (몹 persistentData → 재접속해도 유지)
 *
 *   changmin_affixes      : 특성 id 목록
 *   changmin_reward_mult  : 보상 배율 (쌍둥이 짝 0.5)
 *   changmin_wave_owner   : 이 몹을 소환한 자원 수확 주민 UUID (소환 수 제한용)
 *   changmin_twin         : 쌍둥이 짝 UUID
 *   changmin_child        : 분열·소환으로 생긴 몹 (특성·보상 없음)
 */
public final class AffixData {

    public static final String KEY_AFFIXES = "changmin_affixes";
    public static final String KEY_REWARD_MULT = "changmin_reward_mult";
    public static final String KEY_WAVE_ID = "changmin_wave_id";
    public static final String KEY_WAVE_OWNER = "changmin_wave_owner";
    public static final String KEY_TWIN = "changmin_twin";
    public static final String KEY_CHILD = "changmin_child";
    public static final String KEY_SUMMONER = "changmin_summoner";
    public static final String KEY_BLINK_CD = "changmin_blink_cd";
    public static final String KEY_TREASURE_TICKS = "changmin_treasure_ticks";
    public static final String KEY_TWIN_RAGED = "changmin_twin_raged";

    private AffixData() {}

    public static boolean hasAny(Entity e) {
        return e.getPersistentData().contains(KEY_AFFIXES, Tag.TAG_LIST);
    }

    public static List<Affix> get(Entity e) {
        List<Affix> out = new ArrayList<>();
        CompoundTag data = e.getPersistentData();
        if (!data.contains(KEY_AFFIXES, Tag.TAG_LIST)) return out;
        ListTag list = data.getList(KEY_AFFIXES, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            Affix a = Affix.byId(list.getString(i));
            if (a != null) out.add(a);
        }
        return out;
    }

    public static boolean has(Entity e, Affix affix) {
        if (!hasAny(e)) return false;
        ListTag list = e.getPersistentData().getList(KEY_AFFIXES, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            if (affix.id.equals(list.getString(i))) return true;
        }
        return false;
    }

    public static void set(Entity e, List<Affix> affixes) {
        ListTag list = new ListTag();
        for (Affix a : affixes) list.add(StringTag.valueOf(a.id));
        e.getPersistentData().put(KEY_AFFIXES, list);
    }

    /** 별 개수 = 보물을 뺀 특성 수 */
    public static int stars(List<Affix> affixes) {
        int n = 0;
        for (Affix a : affixes) if (a.tier != AffixTier.SPECIAL) n++;
        return n;
    }

    public static int points(List<Affix> affixes) {
        int p = 0;
        for (Affix a : affixes) p += a.tier.points;
        return p;
    }

    public static int stars(Entity e) { return stars(get(e)); }
    public static int points(Entity e) { return points(get(e)); }

    public static float rewardMult(Entity e) {
        CompoundTag d = e.getPersistentData();
        return d.contains(KEY_REWARD_MULT) ? d.getFloat(KEY_REWARD_MULT) : 1.0F;
    }

    public static void setRewardMult(Entity e, float mult) {
        e.getPersistentData().putFloat(KEY_REWARD_MULT, mult);
    }

    // ── 소환 주인 (자원 수확 주민) ──
    public static void setWaveOwner(Entity e, UUID owner) {
        e.getPersistentData().putUUID(KEY_WAVE_OWNER, owner);
    }

    /**
     * 이 자원 수확 주민의 웨이브 ID. 처음엔 주민 UUID와 같고, 스폰알로 회수했다 다시 설치해도 유지됩니다.
     * (UUID는 재설치하면 바뀌어서, 남아 있던 웨이브 좀비가 소환 수·클리어 판정에서 빠졌습니다)
     */
    public static UUID waveId(Entity villager) {
        CompoundTag d = villager.getPersistentData();
        if (!d.hasUUID(KEY_WAVE_ID)) d.putUUID(KEY_WAVE_ID, villager.getUUID());
        return d.getUUID(KEY_WAVE_ID);
    }

    @Nullable
    public static UUID waveOwner(Entity e) {
        CompoundTag d = e.getPersistentData();
        return d.hasUUID(KEY_WAVE_OWNER) ? d.getUUID(KEY_WAVE_OWNER) : null;
    }

    // ── 분열·소환으로 생긴 몹: 같은 주인으로 묶되, 특성·보상은 없음 ──
    public static void markChild(Entity child, Entity parent) {
        child.getPersistentData().putBoolean(KEY_CHILD, true);
        UUID owner = waveOwner(parent);
        if (owner != null) setWaveOwner(child, owner);
    }

    public static boolean isChild(Entity e) {
        return e.getPersistentData().getBoolean(KEY_CHILD);
    }

    public static void setSummoner(Entity e, UUID summoner) {
        e.getPersistentData().putUUID(KEY_SUMMONER, summoner);
    }

    @Nullable
    public static UUID summonerOf(Entity e) {
        CompoundTag d = e.getPersistentData();
        return d.hasUUID(KEY_SUMMONER) ? d.getUUID(KEY_SUMMONER) : null;
    }

    // ── 쌍둥이 ──
    public static void linkTwins(Entity a, Entity b) {
        a.getPersistentData().putUUID(KEY_TWIN, b.getUUID());
        b.getPersistentData().putUUID(KEY_TWIN, a.getUUID());
    }

    @Nullable
    public static UUID twinOf(Entity e) {
        CompoundTag d = e.getPersistentData();
        return d.hasUUID(KEY_TWIN) ? d.getUUID(KEY_TWIN) : null;
    }

    // ── 표시 ──
    public static ChatFormatting starColor(int stars) {
        return switch (stars) {
            case 1 -> ChatFormatting.WHITE;
            case 2 -> ChatFormatting.GREEN;
            case 3 -> ChatFormatting.AQUA;
            case 4 -> ChatFormatting.LIGHT_PURPLE;
            case 5 -> ChatFormatting.GOLD;
            default -> ChatFormatting.YELLOW; // 보물만 있는 경우
        };
    }

    /** 예: "★★★ 재빠른·투명한·분열 좀비" */
    public static MutableComponent buildName(Mob mob, List<Affix> affixes) {
        int stars = stars(affixes);
        ChatFormatting color = starColor(stars);
        MutableComponent name = Component.empty();
        if (stars > 0) {
            name.append(Component.literal("★".repeat(stars) + " ").withStyle(color));
        }
        boolean first = true;
        for (Affix a : affixes) {
            if (!first) name.append(Component.literal("·").withStyle(ChatFormatting.GRAY));
            ChatFormatting c = a.tier == AffixTier.SPECIAL ? ChatFormatting.GOLD : color;
            name.append(Component.translatable(a.langKey()).withStyle(c));
            first = false;
        }
        name.append(Component.literal(" "));
        name.append(mob.getType().getDescription().copy().withStyle(color));
        return name;
    }
}
