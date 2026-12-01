package changmin.changmin_villager_turret.feature.enchant;

import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 👥 분신술: 플레이어 모습의 미끼. 주변 좀비가 이 분신을 노립니다.
 * 저장되지 않는 임시 엔티티이며, 수명이 다하면 사라집니다(Ⅲ+ 폭발).
 * Ⅴ의 분신은 주인 무기를 들고 직접 싸웁니다.
 */
public class DecoyEntity extends PathfinderMob implements IAlly {

    private int lifetime = 60;
    private boolean explodeOnVanish = false;
    private Player owner;

    public DecoyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        for (EquipmentSlot slot : EquipmentSlot.values()) this.setDropChance(slot, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    /** 생성 직후 한 번 호출 */
    public void setup(Player owner, int lifetimeTicks, boolean explode, boolean fighter) {
        this.owner = owner;
        this.lifetime = lifetimeTicks;
        this.explodeOnVanish = explode;
        // 주인의 모습(장비) 복사
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot == EquipmentSlot.OFFHAND) continue;
            this.setItemSlot(slot, owner.getItemBySlot(slot).copy());
        }
        this.setCustomName(Component.translatable("entity.changmin_villager_turret.decoy.name", owner.getDisplayName()));
        if (fighter) {
            this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2D, true));
            this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 5, true, false,
                    EnchantUtil::isEnemy));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) return;
        if (--this.lifetime <= 0) {
            vanish();
        }
    }

    private void vanish() {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0D, this.getZ(), 15, 0.3D, 0.6D, 0.3D, 0.02D);
            if (this.explodeOnVanish) {
                EnchantUtil.blast(sl, this.position().add(0, 0.5D, 0), 3.0D, 6.0F,
                        this.damageSources().explosion(this, this.owner));
            }
        }
        this.explodeOnVanish = false;
        this.discard();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.level().isClientSide && this.explodeOnVanish) vanish();
    }

    /** 임시 엔티티: 월드에 저장하지 않음 */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
