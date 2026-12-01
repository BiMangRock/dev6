package changmin.changmin_villager_turret.feature.wave;

import net.minecraft.ChatFormatting;

import javax.annotation.Nullable;

/**
 * 🌪️ 웨이브 변이: 전투 웨이브마다 1~2개가 무작위로 붙습니다.
 * 이름·설명은 언어 파일 changmin_villager_turret.wave.mut.<id> / .desc
 */
public enum WaveMutation {
    RUSH("rush", ChatFormatting.AQUA),            // 질주: 좀비 속도 +30%
    UNDYING("undying", ChatFormatting.GOLD),      // 불사: 화염 저항
    FOG("fog", ChatFormatting.DARK_GRAY),         // 안개: 플레이어 어둠 효과
    STORM("storm", ChatFormatting.YELLOW),        // 뇌우: 번개 맞은 좀비 강화
    BLIZZARD("blizzard", ChatFormatting.WHITE),   // 눈보라: 바깥에 있으면 감속·동상
    BLOOD_MOON("blood_moon", ChatFormatting.DARK_RED), // 핏빛 달: 밤 고정, 공격력 증가
    OMEN("omen", ChatFormatting.DARK_PURPLE),     // 흉조: ★ 확률 상승
    GOLDEN("golden", ChatFormatting.YELLOW),      // 황금: 보상 2배, 금 갑옷
    HORDE("horde", ChatFormatting.RED),           // 물량 공세: 수 2배, 체력 절반
    ELITE("elite", ChatFormatting.LIGHT_PURPLE);  // 정예: 수 절반, 전원 ★2 이상

    public final String id;
    public final ChatFormatting color;

    WaveMutation(String id, ChatFormatting color) {
        this.id = id;
        this.color = color;
    }

    public String langKey() {
        return "changmin_villager_turret.wave.mut." + id;
    }

    @Nullable
    public static WaveMutation byId(String id) {
        for (WaveMutation m : values()) if (m.id.equals(id)) return m;
        return null;
    }

    /** 함께 붙을 수 없는 조합 */
    public boolean conflictsWith(WaveMutation o) {
        return pair(this, o, HORDE, ELITE) || pair(this, o, STORM, BLIZZARD);
    }

    private static boolean pair(WaveMutation a, WaveMutation b, WaveMutation x, WaveMutation y) {
        return (a == x && b == y) || (a == y && b == x);
    }
}
