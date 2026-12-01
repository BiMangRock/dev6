package changmin.changmin_villager_turret.feature.turret.common;

import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 💰 자원 수확 주민(일반·쉬움) 공통 부모 클래스
 *
 * 두 주민은 전투/휴식 페이즈 진행, 좀비 웨이브 소환, 저장·불러오기 코드가 완전히 같고
 * "무슨 자원을 떨어뜨리는지"와 "어떤 좀비를 소환하는지"만 다릅니다.
 * 공통 부분은 여기에 두고, 하위 클래스는 아래 두 메서드만 구현합니다.
 *   - {@link #spawnResources(int)}        : 레벨별 자원 드롭
 *   - {@link #createRandomZombieByLevel(int)} : 레벨별 좀비 생성
 *
 * 🧟 소환한 좀비 수 제한
 *   예전에는 소환한 좀비를 메모리 목록으로만 세서, 청크를 다시 불러오거나 재접속·회수 후 재설치하면
 *   목록이 비어 제한 없이 좀비가 계속 쌓였습니다.
 *   이제는 소환한 좀비에 이 주민의 고유 소환 ID를 기록해 두고, 웨이브마다 주변에서 그 ID를 가진 좀비를 직접 셉니다.
 *   소환 ID는 저장 데이터에 남고 회수(스폰알)해도 유지됩니다.
 */
public abstract class AbstractResourceVillagerEntity extends PathfinderMob implements VillagerDataHolder, IAlly {

    private static final EntityDataAccessor<Integer> DATA_LEVEL = SynchedEntityData.defineId(AbstractResourceVillagerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RESOURCE_TIMER = SynchedEntityData.defineId(AbstractResourceVillagerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_IS_COMBAT = SynchedEntityData.defineId(AbstractResourceVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PHASE_TIMER = SynchedEntityData.defineId(AbstractResourceVillagerEntity.class, EntityDataSerializers.INT);

    // 15초 통합 주기 설정 (15초 * 20틱 = 300틱)
    public static final int RESOURCE_COOLDOWN_MAX = 300;

    /** 소환한 좀비에 붙는 표식 (좀비의 ForgeData에 소환한 주민의 소환 ID 저장) */
    private static final String SPAWNER_TAG = "changmin_resource_spawner";
    /** 소환한 좀비를 셀 범위 (블록). 좀비는 주민을 향해 오므로 이 안에 있습니다. */
    private static final double ZOMBIE_COUNT_RANGE = 64.0D;

    // 주민이 살아있던 누적 시간 기록 (전체 진행 제어 및 세이브 보존용)
    private int totalTicksAlive = 0;

    /** 소환한 좀비를 구분하는 고유 ID (엔티티 UUID는 회수·재설치 때 바뀌므로 따로 둠) */
    @Nullable
    private UUID spawnerId;

    protected AbstractResourceVillagerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    /** 일반·쉬움 공통 능력치. 하위 클래스에서는 createAttributes()로 그대로 사용합니다. */
    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    // ── 하위 클래스가 구현할 부분 ──

    /** 전투 페이즈 중 15초마다 호출: 레벨에 맞는 자원을 떨어뜨립니다. */
    protected abstract void spawnResources(int level);

    /** 웨이브 좀비 1마리 생성 (월드에 추가하기 전 상태로 반환) */
    @Nullable
    protected abstract Mob createRandomZombieByLevel(int level);

    // ── 공통 구현 ──

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_LEVEL, 1);
        this.entityData.define(DATA_RESOURCE_TIMER, RESOURCE_COOLDOWN_MAX);
        this.entityData.define(DATA_IS_COMBAT, true);   // 최초 기동 시 전투로 시작
        this.entityData.define(DATA_PHASE_TIMER, 2400); // LEVEL 1 최초 전투 시간 (2분 = 2400틱)
    }

    @Override
    public VillagerData getVillagerData() {
        return new VillagerData(VillagerType.JUNGLE, VillagerProfession.NONE, 1);
    }

    @Override
    public void setVillagerData(VillagerData data) {
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    // 설치형이므로 플레이어가 멀리 가도 사라지지 않음
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();

        if (!this.level.isClientSide) {
            this.totalTicksAlive++;

            // 시간 경과에 따른 전투/정비 페이즈 정보 실시간 갱신 및 동기화
            updatePhaseInfo();

            // 전투 기간에만 15초 타이머가 흘러가며 자원과 좀비를 동시 스폰시킵니다.
            if (this.isCombatPhase()) {
                int rTimer = this.getResourceTimer();
                if (rTimer > 0) {
                    this.setResourceTimer(rTimer - 1);
                } else {
                    spawnResources(this.getTurretLevel());
                    spawnZombieWave();
                    this.setResourceTimer(RESOURCE_COOLDOWN_MAX);
                }
            } else {
                // 휴식 기간에는 타이머를 초기 대기 상태로 정지시켜 둡니다. (휴식기 자원/좀비 일절 없음)
                this.setResourceTimer(RESOURCE_COOLDOWN_MAX);
            }
        }
    }

    // 전투 선순위 루프를 완벽히 통제하는 시간 계산기
    private void updatePhaseInfo() {
        int ticks = this.totalTicksAlive;
        int level;
        boolean isCombat;
        int timer;

        if (ticks < 2400) { // 0 ~ 2분 (전투 Level 1)
            level = 1;
            isCombat = true;
            timer = 2400 - ticks;
        } else if (ticks < 7200) { // 2 ~ 6분 (휴식 1 - 4분)
            level = 1;
            isCombat = false;
            timer = 7200 - ticks;
        } else if (ticks < 12000) { // 6 ~ 10분 (전투 Level 2 - 4분)
            level = 2;
            isCombat = true;
            timer = 12000 - ticks;
        } else if (ticks < 16800) { // 10 ~ 14분 (휴식 2 - 4분)
            level = 2;
            isCombat = false;
            timer = 16800 - ticks;
        } else if (ticks < 24000) { // 14 ~ 20분 (전투 Level 3 - 6분)
            level = 3;
            isCombat = true;
            timer = 24000 - ticks;
        } else if (ticks < 28800) { // 20 ~ 24분 (휴식 3 - 4분)
            level = 3;
            isCombat = false;
            timer = 28800 - ticks;
        } else if (ticks < 38400) { // 24 ~ 32분 (전투 Level 4 - 8분)
            level = 4;
            isCombat = true;
            timer = 38400 - ticks;
        } else if (ticks < 43200) { // 32 ~ 36분 (휴식 4 - 4분)
            level = 4;
            isCombat = false;
            timer = 43200 - ticks;
        } else { // 36분 이상 (무한 루프: 10분 전투 + 4분 휴식의 14분 순환)
            int endlessTicks = ticks - 43200;
            int cycleLength = 16800; // 14분 주기
            int offset = endlessTicks % cycleLength;

            level = 5; // Infinite
            if (offset < 12000) { // 10분 전투
                isCombat = true;
                timer = 12000 - offset;
            } else { // 4분 휴식
                isCombat = false;
                timer = 16800 - offset;
            }
        }

        if (this.getTurretLevel() != level) {
            this.setTurretLevel(level);
            updateMaxHealth(level);
        }
        if (this.isCombatPhase() != isCombat) this.setCombatPhase(isCombat);
        if (this.getPhaseTimer() != timer) this.setPhaseTimer(timer);
    }

    protected int getMaxZombiesLimit(int level) {
        if (level == 1) return 10;
        if (level == 2) return 20;
        if (level == 3) return 30;
        return 40;
    }

    private void updateMaxHealth(int level) {
        double newMaxHealth = 50.0D + (level - 1) * 10.0D;
        var attribute = this.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) {
            attribute.setBaseValue(newMaxHealth);
            this.setHealth((float) newMaxHealth);
        }
    }

    private UUID getSpawnerId() {
        if (this.spawnerId == null) {
            this.spawnerId = UUID.randomUUID();
        }
        return this.spawnerId;
    }

    /** 이 주민이 소환해서 아직 살아 있는 좀비 수 (청크 재로드·재접속·회수 후에도 정확함) */
    private int countAliveSpawnedZombies() {
        String id = getSpawnerId().toString();
        AABB area = this.getBoundingBox().inflate(ZOMBIE_COUNT_RANGE);
        return this.level.getEntitiesOfClass(Mob.class, area,
                mob -> mob.isAlive() && id.equals(mob.getPersistentData().getString(SPAWNER_TAG))).size();
    }

    private void spawnZombieWave() {
        int level = this.getTurretLevel();
        int maxAllowable = getMaxZombiesLimit(level) - countAliveSpawnedZombies();

        if (maxAllowable <= 0) {
            return;
        }

        int spawnCount;
        if (level == 1) {
            spawnCount = 1 + this.random.nextInt(3);
        } else if (level == 2) {
            spawnCount = 2 + this.random.nextInt(4);
        } else if (level == 3) {
            spawnCount = 4 + this.random.nextInt(5);
        } else if (level == 4) {
            spawnCount = 8 + this.random.nextInt(8);
        } else {
            spawnCount = 15 + this.random.nextInt(16);
        }

        spawnCount = Math.min(spawnCount, maxAllowable);
        String id = getSpawnerId().toString();

        for (int i = 0; i < spawnCount; i++) {
            double angle = this.random.nextDouble() * 2 * Math.PI;
            double radius = 8.0D + this.random.nextDouble() * 4.0D;
            double x = this.getX() + Math.cos(angle) * radius;
            double z = this.getZ() + Math.sin(angle) * radius;
            double y = this.level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) x, (int) z);

            Mob mob = createRandomZombieByLevel(level);
            if (mob != null) {
                mob.moveTo(x, y, z, this.random.nextFloat() * 360F, 0.0F);
                mob.getPersistentData().putString(SPAWNER_TAG, id);
                this.level.addFreshEntity(mob);
                mob.setTarget(this);
            }
        }
    }

    // 렌더러의 진행 바: 다음 자원 드롭까지 남은 시간
    public int getXp() {
        return RESOURCE_COOLDOWN_MAX - this.getResourceTimer();
    }

    public int getNeededXp() {
        return RESOURCE_COOLDOWN_MAX;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TurretLevel", this.getTurretLevel());
        tag.putInt("ResourceTimer", this.getResourceTimer());
        tag.putInt("TotalTicksAlive", this.totalTicksAlive);
        tag.putBoolean("IsCombatPhase", this.isCombatPhase());
        tag.putInt("PhaseTimer", this.getPhaseTimer());
        tag.putUUID("SpawnerId", getSpawnerId());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setTurretLevel(tag.contains("TurretLevel") ? tag.getInt("TurretLevel") : 1);
        if (tag.contains("ResourceTimer")) this.setResourceTimer(tag.getInt("ResourceTimer"));
        if (tag.contains("TotalTicksAlive")) this.totalTicksAlive = tag.getInt("TotalTicksAlive");
        if (tag.contains("IsCombatPhase")) this.setCombatPhase(tag.getBoolean("IsCombatPhase"));
        if (tag.contains("PhaseTimer")) this.setPhaseTimer(tag.getInt("PhaseTimer"));
        if (tag.hasUUID("SpawnerId")) this.spawnerId = tag.getUUID("SpawnerId");

        // 저장된 체력 유지: updateMaxHealth()가 체력을 가득 채우므로, 불러오기(재접속·회수 후 재설치) 때는 원래 체력으로 되돌립니다.
        float savedHealth = this.getHealth();
        updateMaxHealth(this.getTurretLevel());
        if (tag.contains("Health")) {
            this.setHealth(Math.min(savedHealth, this.getMaxHealth()));
        }
    }

    public int getWaveCount() { return 1; }
    public void setWaveCount(int wave) {}

    public int getTurretLevel() { return this.entityData.get(DATA_LEVEL); }
    public void setTurretLevel(int lvl) { this.entityData.set(DATA_LEVEL, lvl); }
    public int getResourceTimer() { return this.entityData.get(DATA_RESOURCE_TIMER); }
    public void setResourceTimer(int timer) { this.entityData.set(DATA_RESOURCE_TIMER, timer); }

    public boolean isCombatPhase() { return this.entityData.get(DATA_IS_COMBAT); }
    public void setCombatPhase(boolean combat) { this.entityData.set(DATA_IS_COMBAT, combat); }
    public int getPhaseTimer() { return this.entityData.get(DATA_PHASE_TIMER); }
    public void setPhaseTimer(int timer) { this.entityData.set(DATA_PHASE_TIMER, timer); }
}
