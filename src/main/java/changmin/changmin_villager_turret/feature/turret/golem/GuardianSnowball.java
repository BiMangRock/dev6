package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.enchant.EnchantUtil;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * ❄️ 수호 눈골렘의 투사체. 적에게만 효과가 들어가고 아군·플레이어는 통과합니다.
 * 물약 루트면 물약 병 모양으로 날아가고 해로운 효과를, 서리 루트면 감속·빙결·관통을 줍니다.
 */
public class GuardianSnowball extends Snowball {

    private CompoundTag stats = new CompoundTag();
    private int pierceLeft = 0;
    private final List<Integer> hitIds = new ArrayList<>();

    public GuardianSnowball(EntityType<? extends Snowball> type, Level level) {
        super(type, level);
    }

    public static GuardianSnowball create(LivingEntity shooter, CompoundTag stats) {
        GuardianSnowball ball = new GuardianSnowball(ModEntityTypes.GUARDIAN_SNOWBALL.get(), shooter.level());
        ball.setOwner(shooter);
        ball.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
        ball.stats = stats.copy();
        ball.pierceLeft = stats.getInt("frost") >= 4 ? 2 : 0;
        if (stats.getInt("potion") > 0) {
            net.minecraft.world.item.ItemStack bottle = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SPLASH_POTION);
            net.minecraft.world.item.alchemy.PotionUtils.setPotion(bottle,
                    stats.getInt("potion") >= 4 ? net.minecraft.world.item.alchemy.Potions.STRONG_POISON : net.minecraft.world.item.alchemy.Potions.POISON);
            ball.setItem(bottle);
        }
        if (stats.getBoolean("fire")) ball.setSecondsOnFire(100);
        return ball;
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && !IAlly.isAllyEntity(e) && !hitIds.contains(e.getId());
    }

    @Override
    protected void onHit(HitResult result) {
        if (result instanceof EntityHitResult ehr && this.pierceLeft > 0 && !this.level().isClientSide) {
            this.pierceLeft--;
            this.onHitEntity(ehr); // 관통: 사라지지 않고 계속 날아감
            return;
        }
        super.onHit(result);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity hit = result.getEntity();
        hitIds.add(hit.getId());
        if (this.level().isClientSide || !(hit instanceof LivingEntity target) || !EnchantUtil.isEnemy(target)) return;
        Entity owner = this.getOwner();

        target.hurt(this.damageSources().thrown(this, owner), (float) stats.getDouble("dmg"));
        if (stats.getBoolean("fire")) target.setSecondsOnFire(3);

        // 넉백 (보스는 절반)
        double kb = stats.getDouble("knock");
        if (kb > 0) {
            if (EnchantUtil.isBoss(target)) kb *= 0.5D;
            Vec3 dir = this.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D).normalize();
            target.knockback(kb, -dir.x, -dir.z);
            double up = stats.getDouble("knockUp");
            if (up > 0) target.setDeltaMovement(target.getDeltaMovement().add(0.0D, up, 0.0D));
        }

        // 🧪 물약 루트
        int p = stats.getInt("potion");
        if (p > 0) {
            int amp = p >= 4 ? 1 : 0;
            List<MobEffectInstance> pool = new ArrayList<>();
            pool.add(new MobEffectInstance(MobEffects.POISON, 100, amp));
            pool.add(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, amp));
            if (p >= 2) pool.add(new MobEffectInstance(MobEffects.WEAKNESS, 100, amp));
            if (p >= 4) pool.add(new MobEffectInstance(MobEffects.WITHER, 80, amp));
            if (p >= 5) pool.add(new MobEffectInstance(ModEffects.RAGE.get(), 100, 0));
            MobEffectInstance effect = pool.get(this.random.nextInt(pool.size()));
            changmin.changmin_villager_turret.effect.UndeadPoison.apply(target, effect, owner);
            EnchantUtil.splashFx(target, effect);
            if (p >= 5 && this.level() instanceof ServerLevel sl) {
                GuardianEventHandler.addCloud(sl, target.position(), new MobEffectInstance(effect), 80);
            }
        }

        // ❄️ 서리 루트
        int f = stats.getInt("frost");
        if (f >= 1) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0), owner);
        if (f >= 3 && this.random.nextFloat() < 0.20F) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6), owner); // 빙결
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), 160));
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 1.0D, target.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("GuardianStats", this.stats.copy());
        tag.putInt("PierceLeft", this.pierceLeft);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.stats = tag.getCompound("GuardianStats");
        this.pierceLeft = tag.getInt("PierceLeft");
    }
}
