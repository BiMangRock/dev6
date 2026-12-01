package changmin.changmin_villager_turret.feature.affix;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 🧬 웨이브 좀비 특성 목록
 *
 * 특성 하나 = enum 상수 하나. 필요한 훅만 재정의합니다.
 *   - onApply  : 처음 붙을 때 (속성·영구 효과)
 *   - onTick   : 10틱(0.5초)마다
 *   - onAttack : 이 좀비가 누군가를 때렸을 때
 *   - onHurt   : 이 좀비가 맞았을 때
 *   - onDeath  : 이 좀비가 죽었을 때
 *
 * 이름은 언어 파일의 affix.changmin_villager_turret.<id> 를 따릅니다.
 * 저장은 AffixData 가 몹 persistentData 에 id 목록으로 합니다.
 */
public enum Affix {

    // ───────────────────── 하급 (1점) ─────────────────────

    SWIFT("swift", AffixTier.LOW) {
        @Override public void onApply(Mob mob) {
            modify(mob, Attributes.MOVEMENT_SPEED, 0.30D, AttributeModifier.Operation.MULTIPLY_BASE, "speed");
        }
    },
    TOUGH("tough", AffixTier.LOW) {
        @Override public void onApply(Mob mob) {
            modify(mob, Attributes.ARMOR, 8.0D, AttributeModifier.Operation.ADDITION, "armor");
        }
    },
    HEAVY("heavy", AffixTier.LOW) {
        @Override public void onApply(Mob mob) {
            modify(mob, Attributes.KNOCKBACK_RESISTANCE, 1.0D, AttributeModifier.Operation.ADDITION, "kb");
        }
    },
    PERSISTENT("persistent", AffixTier.LOW) {
        @Override public void onTick(Mob mob) {
            if (mob.getHealth() < mob.getMaxHealth()) mob.heal(0.5F); // 0.5초마다 0.5 → 초당 1
        }
    },
    LIGHT("light", AffixTier.LOW) {
        @Override public void onApply(Mob mob) {
            modify(mob, Attributes.MAX_HEALTH, -0.5D, AttributeModifier.Operation.MULTIPLY_TOTAL, "hp");
            modify(mob, Attributes.MOVEMENT_SPEED, 0.5D, AttributeModifier.Operation.MULTIPLY_BASE, "speed");
        }
    },
    VENOM("venom", AffixTier.LOW) {
        @Override public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), mob);
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.SPIDER_EYE); }
    },
    BLAZING("blazing", AffixTier.LOW) {
        @Override public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {
            victim.setSecondsOnFire(4);
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.BLAZE_POWDER); }
    },
    SLAM("slam", AffixTier.LOW) {
        @Override public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {
            victim.knockback(1.5D, mob.getX() - victim.getX(), mob.getZ() - victim.getZ());
        }
    },
    INFECTIOUS("infectious", AffixTier.LOW), // 주민 → 좀비 주민 변환은 AffixEventHandler.onDeath 에서 처리

    // ───────────────────── 중급 (2점) ─────────────────────

    GIANT("giant", AffixTier.MID) {
        @Override public void onApply(Mob mob) {
            modify(mob, Attributes.MAX_HEALTH, 1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL, "hp");
            modify(mob, Attributes.KNOCKBACK_RESISTANCE, 0.5D, AttributeModifier.Operation.ADDITION, "kb");
            modify(mob, Attributes.MOVEMENT_SPEED, -0.10D, AttributeModifier.Operation.MULTIPLY_BASE, "speed");
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.IRON_INGOT, 2); }
    },
    BERSERK("berserk", AffixTier.MID) {
        @Override public void onApply(Mob mob) {
            modify(mob, Attributes.ATTACK_DAMAGE, 0.5D, AttributeModifier.Operation.MULTIPLY_TOTAL, "dmg");
        }
    },
    VAMPIRIC("vampiric", AffixTier.MID) {
        @Override public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {
            mob.heal(event.getAmount() * 0.5F);
            if (mob.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 3, 0.3D, 0.3D, 0.3D, 0.0D);
            }
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.FERMENTED_SPIDER_EYE); }
    },
    FROST("frost", AffixTier.MID) {
        @Override public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), mob);
            victim.setTicksFrozen(Math.min(victim.getTicksFrozen() + 80, 220)); // 화면 서리 효과
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.ICE); }
    },
    CURSED("cursed", AffixTier.MID) {
        @Override public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {
            if (mob.getRandom().nextBoolean()) {
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), mob);
            } else {
                victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), mob);
            }
        }
    },
    WRECKER("wrecker", AffixTier.MID) {
        @Override public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {
            if (victim instanceof IAlly && !(victim instanceof Player)) {
                event.setAmount(event.getAmount() * 2.0F);
            }
        }
    },
    THORNS("thorns", AffixTier.MID) {
        @Override public void onHurt(Mob mob, LivingHurtEvent event) {
            DamageSource src = event.getSource();
            if (src.is(DamageTypes.THORNS)) return; // 탱커 가시와 무한 반사 방지
            Entity direct = src.getDirectEntity();
            if (direct instanceof LivingEntity attacker && direct == src.getEntity() && attacker != mob) {
                attacker.hurt(mob.damageSources().thorns(mob), Math.max(1.0F, event.getAmount() * 0.3F));
            }
        }
    },
    EXPLOSIVE("explosive", AffixTier.MID) {
        @Override public void onDeath(Mob mob) {
            mob.level().explode(mob, mob.getX(), mob.getY(), mob.getZ(), 2.0F, Level.ExplosionInteraction.NONE);
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.GUNPOWDER, 2); }
    },
    LAST_STAND("last_stand", AffixTier.MID) {
        @Override public void onTick(Mob mob) {
            if (mob.getHealth() <= mob.getMaxHealth() * 0.3F && !hasModifier(mob, Attributes.MOVEMENT_SPEED, "rage_speed")) {
                modify(mob, Attributes.MOVEMENT_SPEED, 0.3D, AttributeModifier.Operation.MULTIPLY_BASE, "rage_speed");
                modify(mob, Attributes.ATTACK_DAMAGE, 0.5D, AttributeModifier.Operation.MULTIPLY_TOTAL, "rage_dmg");
                mob.playSound(SoundEvents.RAVAGER_ROAR, 1.0F, 1.4F);
                if (mob.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY() + 1.5D, mob.getZ(), 6, 0.4D, 0.4D, 0.4D, 0.0D);
                }
            }
        }
    },
    LEAPER("leaper", AffixTier.MID) {
        @Override public void onApply(Mob mob) {
            effect(mob, MobEffects.JUMP, 2);
        }
        @Override public void onTick(Mob mob) {
            // 벽에 막히면 크게 뛰어넘음
            if (mob.horizontalCollision && mob.onGround() && mob.getTarget() != null) {
                Vec3 v = mob.getDeltaMovement();
                mob.setDeltaMovement(v.x, 0.75D, v.z);
            }
        }
    },
    GUARDIAN("guardian", AffixTier.MID) {
        @Override public void onTick(Mob mob) {
            for (LivingEntity ally : nearbyZombies(mob, 6.0D)) {
                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 0, false, true));
            }
        }
    },
    MENDING_AURA("mending_aura", AffixTier.MID) {
        @Override public void onTick(Mob mob) {
            for (LivingEntity ally : nearbyZombies(mob, 6.0D)) {
                if (ally != mob && ally.getHealth() < ally.getMaxHealth()) {
                    ally.heal(0.5F);
                }
            }
            if (mob.level() instanceof ServerLevel sl && mob.tickCount % 40 < 10) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 4, 2.0D, 0.5D, 2.0D, 0.0D);
            }
        }
    },
    TERROR("terror", AffixTier.MID) {
        @Override public void onTick(Mob mob) {
            AABB box = mob.getBoundingBox().inflate(8.0D);
            for (Player p : mob.level().getEntitiesOfClass(Player.class, box, p -> !p.isCreative() && !p.isSpectator())) {
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            }
        }
    },

    // ───────────────────── 상급 (3점) ─────────────────────

    SPLITTING("splitting", AffixTier.HIGH) {
        @Override public void onDeath(Mob mob) {
            if (!(mob.level() instanceof ServerLevel sl)) return;
            for (int i = 0; i < 2; i++) {
                Zombie baby = EntityType.ZOMBIE.create(sl);
                if (baby == null) continue;
                baby.setBaby(true);
                baby.moveTo(mob.getX() + (i == 0 ? 0.5D : -0.5D), mob.getY(), mob.getZ(), mob.getYRot(), 0.0F);
                AffixData.markChild(baby, mob);
                sl.addFreshEntity(baby);
                if (mob.getTarget() != null) baby.setTarget(mob.getTarget());
            }
            sl.sendParticles(ParticleTypes.ITEM_SLIME, mob.getX(), mob.getY() + 0.5D, mob.getZ(), 15, 0.4D, 0.4D, 0.4D, 0.1D);
        }
    },
    TWIN("twin", AffixTier.HIGH), // 짝 소환은 WaveMobs, 짝이 죽을 때 강화는 AffixEventHandler
    SUMMONER("summoner", AffixTier.HIGH) {
        @Override public void onTick(Mob mob) {
            if (!(mob.level() instanceof ServerLevel sl)) return;
            if (mob.getTarget() == null || mob.tickCount % 200 >= 10) return; // 10초마다
            UUID me = mob.getUUID();
            int alive = sl.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(24.0D),
                    m -> m.isAlive() && me.equals(AffixData.summonerOf(m))).size();
            if (alive >= 3) return;
            Zombie minion = EntityType.ZOMBIE.create(sl);
            if (minion == null) return;
            double a = mob.getRandom().nextDouble() * Math.PI * 2.0D;
            minion.moveTo(mob.getX() + Math.cos(a) * 2.0D, mob.getY(), mob.getZ() + Math.sin(a) * 2.0D, mob.getYRot(), 0.0F);
            AffixData.markChild(minion, mob);
            AffixData.setSummoner(minion, me);
            sl.addFreshEntity(minion);
            minion.setTarget(mob.getTarget());
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, minion.getX(), minion.getY() + 0.5D, minion.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.02D);
            mob.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.0F, 1.0F);
        }
    },
    COMMANDER("commander", AffixTier.HIGH) {
        @Override public void onTick(Mob mob) {
            for (LivingEntity ally : nearbyZombies(mob, 8.0D)) {
                if (ally == mob) continue;
                ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, false, true));
                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 30, 0, false, true));
            }
        }
    },
    INVISIBLE("invisible", AffixTier.HIGH) {
        @Override public void onApply(Mob mob) {
            effect(mob, MobEffects.INVISIBILITY, 0);
        }
    },
    STEALTH("stealth", AffixTier.HIGH), // 터렛 표적 우선순위 최하위 (TargetPriority)
    BLINK("blink", AffixTier.HIGH) {
        @Override public void onHurt(Mob mob, LivingHurtEvent event) {
            long now = mob.level().getGameTime();
            if (now - mob.getPersistentData().getLong(AffixData.KEY_BLINK_CD) < 60) return; // 3초 쿨타임
            if (mob.getRandom().nextFloat() > 0.35F) return;
            for (int i = 0; i < 8; i++) {
                double x = mob.getX() + (mob.getRandom().nextDouble() - 0.5D) * 12.0D;
                double z = mob.getZ() + (mob.getRandom().nextDouble() - 0.5D) * 12.0D;
                double y = mob.getY() + mob.getRandom().nextInt(5) - 2;
                double ox = mob.getX(), oy = mob.getY(), oz = mob.getZ();
                if (mob.randomTeleport(x, y, z, true)) {
                    mob.level().playSound(null, ox, oy, oz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.0F);
                    mob.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
                    mob.getPersistentData().putLong(AffixData.KEY_BLINK_CD, now);
                    return;
                }
            }
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.ENDER_PEARL); }
    },
    FLYING("flying", AffixTier.HIGH) {
        @Override public void onTick(Mob mob) {
            // 6초마다 떠올랐다가 천천히 내려옴
            if (mob.tickCount % 120 < 10 && mob.getTarget() != null) {
                mob.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 140, 0, false, false));
            }
        }
        @Override public ItemStack themeDrop() { return new ItemStack(Items.PHANTOM_MEMBRANE); }
    },
    DIGGER("digger", AffixTier.HIGH) {
        @Override public void onTick(Mob mob) {
            if (!mob.horizontalCollision || mob.getTarget() == null || mob.tickCount % 20 >= 10) return;
            Level level = mob.level();
            if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
            BlockPos front = mob.blockPosition().relative(mob.getDirection());
            for (BlockPos pos : new BlockPos[]{front, front.above()}) {
                BlockState state = level.getBlockState(pos);
                if (state.is(BlockTags.DIRT) || state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)
                        || state.is(BlockTags.LEAVES) || state.is(BlockTags.SAND) || state.is(BlockTags.WOODEN_FENCES)) {
                    level.destroyBlock(pos, true, mob);
                }
            }
        }
        @Override public ItemStack themeDrop() {
            ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
            pick.setDamageValue(pick.getMaxDamage() / 2);
            return pick;
        }
    },
    ARROW_PROOF("arrow_proof", AffixTier.HIGH) {
        @Override public void onHurt(Mob mob, LivingHurtEvent event) {
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
                event.setAmount(event.getAmount() * 0.25F);
            }
        }
    },
    MAGIC_PROOF("magic_proof", AffixTier.HIGH) {
        @Override public void onHurt(Mob mob, LivingHurtEvent event) {
            DamageSource s = event.getSource();
            Entity owner = s.getEntity();
            if (s.is(DamageTypes.MAGIC) || s.is(DamageTypes.INDIRECT_MAGIC) || s.is(DamageTypeTags.IS_LIGHTNING)
                    || owner instanceof LightningWizardEntity || owner instanceof PlasmaWizardEntity) {
                event.setAmount(event.getAmount() * 0.25F);
            }
        }
    },

    // ───────────────────── 특수 (0점) ─────────────────────

    TREASURE("treasure", AffixTier.SPECIAL); // 도망·제한 시간·보상은 AffixEventHandler / AffixRewards

    // ─────────────────────────────────────────────────────

    public final String id;
    public final AffixTier tier;

    Affix(String id, AffixTier tier) {
        this.id = id;
        this.tier = tier;
    }

    public String langKey() {
        return "affix.changmin_villager_turret." + this.id;
    }

    @Nullable
    public static Affix byId(String id) {
        for (Affix a : values()) {
            if (a.id.equals(id)) return a;
        }
        return null;
    }

    // ── 훅 (필요한 특성만 재정의) ──
    public void onApply(Mob mob) {}
    public void onTick(Mob mob) {}
    public void onAttack(Mob mob, LivingEntity victim, LivingHurtEvent event) {}
    public void onHurt(Mob mob, LivingHurtEvent event) {}
    public void onDeath(Mob mob) {}
    /** 처치 시 30% 확률로 주는 테마 아이템. 없으면 EMPTY */
    public ItemStack themeDrop() { return ItemStack.EMPTY; }

    /** 서로 같이 붙을 수 없는 조합 */
    public boolean conflictsWith(Affix other) {
        return pair(this, other, LIGHT, GIANT)
                || pair(this, other, STEALTH, COMMANDER)
                || pair(this, other, ARROW_PROOF, MAGIC_PROOF);
    }

    private static boolean pair(Affix a, Affix b, Affix x, Affix y) {
        return (a == x && b == y) || (a == y && b == x);
    }

    // ── 공통 도우미 ──

    /** 특성 id + 이름으로 고정 UUID를 만들어, 같은 수정치가 두 번 붙지 않게 합니다. */
    protected UUID modifierId(String name) {
        return UUID.nameUUIDFromBytes(("changmin_affix_" + this.id + "_" + name).getBytes());
    }

    protected void modify(Mob mob, Attribute attribute, double amount, AttributeModifier.Operation op, String name) {
        AttributeInstance inst = mob.getAttribute(attribute);
        if (inst == null) return; // 이 몹에 없는 속성(예: 공격력 없는 몹)은 건너뜀
        UUID uuid = modifierId(name);
        if (inst.getModifier(uuid) != null) return;
        inst.addPermanentModifier(new AttributeModifier(uuid, "changmin_affix_" + this.id + "_" + name, amount, op));
    }

    protected boolean hasModifier(Mob mob, Attribute attribute, String name) {
        AttributeInstance inst = mob.getAttribute(attribute);
        return inst != null && inst.getModifier(modifierId(name)) != null;
    }

    /** 무한 지속 효과 (파티클 없음) */
    protected static void effect(Mob mob, MobEffect effect, int amplifier) {
        mob.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, amplifier, false, false));
    }

    protected static java.util.List<LivingEntity> nearbyZombies(Mob mob, double range) {
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range),
                e -> e.isAlive() && IZombieTribe.isZombieTribe(e));
    }
}
