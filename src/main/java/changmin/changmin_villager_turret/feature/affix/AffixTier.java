package changmin.changmin_villager_turret.feature.affix;

/**
 * 🏷️ 특성 등급
 *
 * 기준: "터렛을 더 세게 키우기만 하면 해결되는가?"
 *  - LOW  (하급, 1점): 수치만 조금 바뀜. 화력으로 해결
 *  - MID  (중급, 2점): 특정 상황에서 위협. 배치·터렛 선택을 고민하게 됨
 *  - HIGH (상급, 3점): 터렛 무력화 / 수 증가 / 방어선 우회 / 다른 좀비 강화
 *  - SPECIAL (특수, 0점): 별 개수와 상관없이 따로 굴림 (보물)
 */
public enum AffixTier {
    LOW(1),
    MID(2),
    HIGH(3),
    SPECIAL(0);

    public final int points;

    AffixTier(int points) {
        this.points = points;
    }
}
