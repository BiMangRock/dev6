package changmin.changmin_villager_turret.feature.turret.resource_easy;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SuspiciousStewItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * 공통 진행(전투/휴식 페이즈, 좀비 웨이브, 저장)은 {@link AbstractResourceVillagerEntity}에 있습니다.
 * 이 클래스에는 레벨별 자원 드롭과 좀비 구성만 있습니다.
 */
public class ResourceVillagerEasyEntity extends AbstractResourceVillagerEntity {

    public ResourceVillagerEasyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void spawnResources(int level) {
        if (level == 1) {
            // 기존 100% 드롭 -> 20% 확률로 감소
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.EMERALD, 1 + this.random.nextInt(2)));
            }
            // 기존 20% -> 4% 확률로 감소
            if (this.random.nextFloat() < 0.04F) {
                this.spawnAtLocation(new ItemStack(Items.COAL, 1));
            }
            // 기존 20% -> 4% 확률로 감소
            if (this.random.nextFloat() < 0.04F) {
                ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
                SuspiciousStewItem.saveMobEffect(stew, MobEffects.SATURATION, 7);
                this.spawnAtLocation(stew);
            }
        } else if (level == 2) {
            // 기존 100% 드롭 -> 20% 확률로 감소
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.EMERALD, 2 + this.random.nextInt(2)));
            }
            // 기존 30% -> 6% 확률로 감소
            if (this.random.nextFloat() < 0.06F) {
                this.spawnAtLocation(new ItemStack(Items.IRON_INGOT, 1));
            }
            // 기존 50% -> 10% 확률로 감소
            if (this.random.nextFloat() < 0.10F) {
                this.spawnAtLocation(new ItemStack(Items.BREAD, 1));
            }
            // 기존 30% -> 6% 확률로 감소
            if (this.random.nextFloat() < 0.06F) {
                this.spawnAtLocation(new ItemStack(Items.HONEY_BOTTLE, 1));
            }
            // 기존 20% -> 4% 확률로 감소
            if (this.random.nextFloat() < 0.04F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.SWIFTNESS);
                this.spawnAtLocation(pot);
            }
            // 기존 15% -> 3% 확률로 감소
            if (this.random.nextFloat() < 0.03F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.NIGHT_VISION);
                this.spawnAtLocation(pot);
            }
        } else if (level == 3) {
            // 기존 100% 드롭 -> 20% 확률로 감소
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.EMERALD, 3 + this.random.nextInt(3)));
            }
            // 기존 40% -> 8% 확률로 감소
            if (this.random.nextFloat() < 0.08F) {
                this.spawnAtLocation(new ItemStack(Items.GOLD_INGOT, 1));
            }
            // 기존 50% -> 10% 확률로 감소
            if (this.random.nextFloat() < 0.10F) {
                this.spawnAtLocation(new ItemStack(Items.EXPERIENCE_BOTTLE, 1));
            }
            // 기존 25% -> 5% 확률로 감소
            if (this.random.nextFloat() < 0.05F) {
                this.spawnAtLocation(getRandomEnchantedBook(1, 2));
            }
            // 기존 50% -> 10% 확률로 감소
            if (this.random.nextFloat() < 0.10F) {
                this.spawnAtLocation(new ItemStack(Items.LAPIS_LAZULI, 2 + this.random.nextInt(3)));
            }
            // 기존 15% -> 3% 확률로 감소
            if (this.random.nextFloat() < 0.03F) {
                this.spawnAtLocation(new ItemStack(Items.SHIELD, 1));
            }
            // 기존 20% -> 4% 확률로 감소
            if (this.random.nextFloat() < 0.04F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.STRENGTH);
                this.spawnAtLocation(pot);
            }
            // 기존 15% -> 3% 확률로 감소
            if (this.random.nextFloat() < 0.03F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.SLOW_FALLING);
                this.spawnAtLocation(pot);
            }
        } else if (level == 4) {
            // 🌟 응축된 에메랄드 원본 제외 처리 -> 오직 에메랄드 5개 드롭을 1/5 확률(20%)로 제공
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.EMERALD, 5));
            }
            // 기존 40% -> 8% 확률로 감소
            if (this.random.nextFloat() < 0.08F) {
                this.spawnAtLocation(new ItemStack(Items.DIAMOND, 1 + this.random.nextInt(2)));
            }
            // 기존 70% -> 14% 확률로 감소
            if (this.random.nextFloat() < 0.14F) {
                this.spawnAtLocation(new ItemStack(Items.EXPERIENCE_BOTTLE, 2));
            }
            // 기존 35% -> 7% 확률로 감소
            if (this.random.nextFloat() < 0.07F) {
                this.spawnAtLocation(getRandomEnchantedBook(1, 3));
            }
            // 기존 20% -> 4% 확률로 감소
            if (this.random.nextFloat() < 0.04F) {
                this.spawnAtLocation(new ItemStack(Items.ENDER_PEARL, 4));
            }
            // 기존 30% -> 6% 확률로 감소
            if (this.random.nextFloat() < 0.06F) {
                ItemStack pot = new ItemStack(Items.SPLASH_POTION);
                PotionUtils.setPotion(pot, Potions.STRONG_HEALING);
                this.spawnAtLocation(pot);
            }
            // 기존 10% -> 2% 확률로 감소
            if (this.random.nextFloat() < 0.02F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.TURTLE_MASTER);
                this.spawnAtLocation(pot);
            }
            // 기존 20% -> 4% 확률로 감소
            if (this.random.nextFloat() < 0.04F) {
                this.spawnAtLocation(new ItemStack(Items.GOLDEN_APPLE, 1));
            }
            // 기존 25% -> 5% 확률로 감소
            if (this.random.nextFloat() < 0.05F) {
                this.spawnAtLocation(new ItemStack(Items.SPECTRAL_ARROW, 16));
            }
        } else { // Level 5 (INFINITE)
            // 🌟 응축된 에메랄드 대형 배제 -> 대신 20%(1/5) 확률로 일반 에메랄드 9개 드롭 연산 교체
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.EMERALD, 9));
            }
            // 기존 40% -> 8% 확률로 감소
            if (this.random.nextFloat() < 0.08F) {
                this.spawnAtLocation(new ItemStack(Items.DIAMOND, 1 + this.random.nextInt(2)));
            }
            // 기존 100% -> 20% 확률로 감소
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.EXPERIENCE_BOTTLE, 3));
            }
            // 기존 45% -> 9% 확률로 감소
            if (this.random.nextFloat() < 0.09F) {
                this.spawnAtLocation(getRandomEnchantedBook(3, 3));
            }
            // 기존 5% -> 1% 확률로 감소
            if (this.random.nextFloat() < 0.01F) {
                this.spawnAtLocation(new ItemStack(Items.TOTEM_OF_UNDYING, 1));
            }
            // 기존 10% -> 2% 확률로 감소
            if (this.random.nextFloat() < 0.02F) {
                this.spawnAtLocation(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
            }
            // 기존 5% -> 1% 확률로 감소
            if (this.random.nextFloat() < 0.01F) {
                this.spawnAtLocation(new ItemStack(Items.ELYTRA, 1));
            }
            // 기존 5% -> 1% 확률로 감소
            if (this.random.nextFloat() < 0.01F) {
                this.spawnAtLocation(new ItemStack(Items.FIREWORK_ROCKET, 16));
            }
            // 기존 10% -> 2% 확률로 감소
            if (this.random.nextFloat() < 0.02F) {
                this.spawnAtLocation(new ItemStack(Items.NETHERITE_INGOT, 1));
            }
            // 기존 3% -> 0.6% 확률로 감소
            if (this.random.nextFloat() < 0.006F) {
                this.spawnAtLocation(new ItemStack(Items.BEACON, 1));
            }
            // 기존 10% -> 2% 확률로 감소
            if (this.random.nextFloat() < 0.02F) {
                this.spawnAtLocation(getRandomShulkerBox());
            }
        }
    }

    private ItemStack getRandomShulkerBox() {
        net.minecraft.world.item.Item[] boxes = {
                Items.SHULKER_BOX, Items.WHITE_SHULKER_BOX, Items.ORANGE_SHULKER_BOX,
                Items.MAGENTA_SHULKER_BOX, Items.LIGHT_BLUE_SHULKER_BOX, Items.YELLOW_SHULKER_BOX,
                Items.LIME_SHULKER_BOX, Items.PINK_SHULKER_BOX, Items.GRAY_SHULKER_BOX,
                Items.LIGHT_GRAY_SHULKER_BOX, Items.CYAN_SHULKER_BOX, Items.PURPLE_SHULKER_BOX,
                Items.BLUE_SHULKER_BOX, Items.BROWN_SHULKER_BOX, Items.GREEN_SHULKER_BOX,
                Items.RED_SHULKER_BOX, Items.BLACK_SHULKER_BOX
        };
        return new ItemStack(boxes[this.random.nextInt(boxes.length)]);
    }

    // 🌟 [수정] 최종 인챈트 레벨 3 고정 장치 추가 (4레벨 도달 원천 차단)
    private ItemStack getRandomEnchantedBook(int minLvl, int maxLvl) {
        int resolvedMax = Math.min(maxLvl, 3);
        int resolvedMin = Math.min(minLvl, resolvedMax);

        List<Enchantment> enchantments = Registry.ENCHANTMENT.stream().toList();
        if (!enchantments.isEmpty()) {
            Enchantment randomEnch = enchantments.get(this.random.nextInt(enchantments.size()));
            int minPossible = Math.max(randomEnch.getMinLevel(), resolvedMin);
            int maxPossible = Math.min(randomEnch.getMaxLevel(), resolvedMax);
            if (minPossible > maxPossible) {
                minPossible = randomEnch.getMinLevel();
                maxPossible = Math.min(randomEnch.getMaxLevel(), resolvedMax);
            }
            int lvl = minPossible;
            if (maxPossible > minPossible) {
                lvl = minPossible + this.random.nextInt(maxPossible - minPossible + 1);
            }
            lvl = Math.min(lvl, 3); // 4레벨 드롭 원천 차단 2중 안전 장치
            return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(randomEnch, lvl));
        }
        return new ItemStack(Items.BOOK);
    }

    @Override
    protected Mob createRandomZombieByLevel(int level) {
        float r = this.random.nextFloat();
        Zombie zombie;

        if (level == 1) {
            zombie = EntityType.ZOMBIE.create(this.level);
        } else if (level == 2) {
            if (r < 0.30F) {
                zombie = EntityType.HUSK.create(this.level);
            } else {
                zombie = EntityType.ZOMBIE.create(this.level);
            }
        } else if (level == 3) {
            if (r < 0.20F) {
                zombie = EntityType.DROWNED.create(this.level);
            } else if (r < 0.50F) {
                zombie = EntityType.HUSK.create(this.level);
            } else {
                zombie = EntityType.ZOMBIE.create(this.level);
            }
        } else if (level == 4) {
            if (r < 0.30F) {
                zombie = EntityType.DROWNED.create(this.level);
            } else if (r < 0.60F) {
                zombie = EntityType.HUSK.create(this.level);
            } else {
                zombie = EntityType.ZOMBIE.create(this.level);
            }
        } else { // Level 5 (INFINITE)
            if (r < 0.40F) {
                zombie = EntityType.DROWNED.create(this.level);
            } else if (r < 0.70F) {
                zombie = EntityType.HUSK.create(this.level);
            } else {
                zombie = EntityType.ZOMBIE.create(this.level);
            }
        }

        if (zombie != null) {
            // 세세하게 정립된 파트별 무작위 비대칭 갑옷 계산 시스템 탑재
            applyRandomGear(zombie, level);
        }
        return zombie;
    }

    // 🌟 [수정] 비대칭 독립 롤링 장비 배정 알고리즘
    private void applyRandomGear(Zombie zombie, int level) {
        // 1. 머리 장막 설정 (초반 가벼운 발사 및 햇빛 면역 연산)
        float helmChance;
        if (level == 1) helmChance = 0.85F;
        else if (level == 2) helmChance = 0.70F;
        else if (level == 3) helmChance = 0.50F;
        else if (level == 4) helmChance = 0.55F;
        else helmChance = 0.75F;

        if (this.random.nextFloat() < helmChance) {
            ItemStack helm = getArmorPiece(EquipmentSlot.HEAD, level);
            if (!helm.isEmpty()) zombie.setItemSlot(EquipmentSlot.HEAD, helm);
        }

        // 2. 가슴 갑바 설정
        float chestChance;
        if (level == 1) chestChance = 0.15F;
        else if (level == 2) chestChance = 0.30F;
        else if (level == 3) chestChance = 0.50F;
        else if (level == 4) chestChance = 0.60F;
        else chestChance = 0.85F;

        if (this.random.nextFloat() < chestChance) {
            ItemStack chest = getArmorPiece(EquipmentSlot.CHEST, level);
            if (!chest.isEmpty()) zombie.setItemSlot(EquipmentSlot.CHEST, chest);
        }

        // 3. 다리 바지 설정
        float legsChance;
        if (level == 1) legsChance = 0.05F;
        else if (level == 2) legsChance = 0.20F;
        else if (level == 3) legsChance = 0.40F;
        else if (level == 4) legsChance = 0.50F;
        else legsChance = 0.70F;

        if (this.random.nextFloat() < legsChance) {
            ItemStack legs = getArmorPiece(EquipmentSlot.LEGS, level);
            if (!legs.isEmpty()) zombie.setItemSlot(EquipmentSlot.LEGS, legs);
        }

        // 4. 신발 설정
        float bootsChance;
        if (level == 1) bootsChance = 0.05F;
        else if (level == 2) bootsChance = 0.20F;
        else if (level == 3) bootsChance = 0.40F;
        else if (level == 4) bootsChance = 0.50F;
        else bootsChance = 0.70F;

        if (this.random.nextFloat() < bootsChance) {
            ItemStack boots = getArmorPiece(EquipmentSlot.FEET, level);
            if (!boots.isEmpty()) zombie.setItemSlot(EquipmentSlot.FEET, boots);
        }

        // 5. 무기 권장 확률 설정
        float weaponChance;
        if (level == 1) weaponChance = 0.10F;
        else if (level == 2) weaponChance = 0.20F;
        else if (level == 3) weaponChance = 0.40F;
        else if (level == 4) weaponChance = 0.60F;
        else weaponChance = 0.80F;

        if (this.random.nextFloat() < weaponChance) {
            ItemStack weapon = getWeaponPiece(level);
            if (!weapon.isEmpty()) zombie.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        }
    }

    // 슬롯 재질 확률 연산부
    private ItemStack getArmorPiece(EquipmentSlot slot, int level) {
        float r = this.random.nextFloat();
        if (level == 1) {
            // 90% 가죽, 10% 금
            if (r < 0.90F) return new ItemStack(getLeatherItem(slot));
            else return new ItemStack(getGoldItem(slot));
        } else if (level == 2) {
            // 60% 가죽, 30% 금, 10% 사슬
            if (r < 0.60F) return new ItemStack(getLeatherItem(slot));
            else if (r < 0.90F) return new ItemStack(getGoldItem(slot));
            else return new ItemStack(getChainItem(slot));
        } else if (level == 3) {
            // 20% 금, 50% 사슬, 30% 철
            if (r < 0.20F) return new ItemStack(getGoldItem(slot));
            else if (r < 0.70F) return new ItemStack(getChainItem(slot));
            else return new ItemStack(getIronItem(slot));
        } else if (level == 4) {
            // 20% 사슬, 60% 철, 20% 다이아몬드
            if (r < 0.20F) return new ItemStack(getChainItem(slot));
            else if (r < 0.80F) return new ItemStack(getIronItem(slot));
            else return new ItemStack(getDiamondItem(slot));
        } else {
            // Level 5 (INFINITE): 15% 철, 55% 다이아몬드, 30% 마법부여 다이아몬드
            if (r < 0.15F) return new ItemStack(getIronItem(slot));
            else if (r < 0.70F) return new ItemStack(getDiamondItem(slot));
            else {
                ItemStack stack = new ItemStack(getDiamondItem(slot));
                stack.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 1 + this.random.nextInt(4));
                return stack;
            }
        }
    }

    private net.minecraft.world.item.Item getLeatherItem(EquipmentSlot slot) {
        switch(slot) {
            case HEAD: return Items.LEATHER_HELMET;
            case CHEST: return Items.LEATHER_CHESTPLATE;
            case LEGS: return Items.LEATHER_LEGGINGS;
            default: return Items.LEATHER_BOOTS;
        }
    }

    private net.minecraft.world.item.Item getGoldItem(EquipmentSlot slot) {
        switch(slot) {
            case HEAD: return Items.GOLDEN_HELMET;
            case CHEST: return Items.GOLDEN_CHESTPLATE;
            case LEGS: return Items.GOLDEN_LEGGINGS;
            default: return Items.GOLDEN_BOOTS;
        }
    }

    private net.minecraft.world.item.Item getChainItem(EquipmentSlot slot) {
        switch(slot) {
            case HEAD: return Items.CHAINMAIL_HELMET;
            case CHEST: return Items.CHAINMAIL_CHESTPLATE;
            case LEGS: return Items.CHAINMAIL_LEGGINGS;
            default: return Items.CHAINMAIL_BOOTS;
        }
    }

    private net.minecraft.world.item.Item getIronItem(EquipmentSlot slot) {
        switch(slot) {
            case HEAD: return Items.IRON_HELMET;
            case CHEST: return Items.IRON_CHESTPLATE;
            case LEGS: return Items.IRON_LEGGINGS;
            default: return Items.IRON_BOOTS;
        }
    }

    private net.minecraft.world.item.Item getDiamondItem(EquipmentSlot slot) {
        switch(slot) {
            case HEAD: return Items.DIAMOND_HELMET;
            case CHEST: return Items.DIAMOND_CHESTPLATE;
            case LEGS: return Items.DIAMOND_LEGGINGS;
            default: return Items.DIAMOND_BOOTS;
        }
    }

    private ItemStack getWeaponPiece(int level) {
        float r = this.random.nextFloat();
        if (level == 1) {
            return new ItemStack(r < 0.50F ? Items.WOODEN_SWORD : Items.WOODEN_SHOVEL);
        } else if (level == 2) {
            return new ItemStack(r < 0.50F ? Items.STONE_SWORD : Items.WOODEN_SWORD);
        } else if (level == 3) {
            if (r < 0.40F) return new ItemStack(Items.STONE_SWORD);
            else if (r < 0.80F) return new ItemStack(Items.IRON_SWORD);
            else return new ItemStack(Items.TRIDENT);
        } else if (level == 4) {
            ItemStack weapon;
            if (r < 0.40F) weapon = new ItemStack(Items.IRON_SWORD);
            else if (r < 0.80F) weapon = new ItemStack(Items.IRON_AXE);
            else weapon = new ItemStack(Items.TRIDENT);
            if (this.random.nextFloat() < 0.15F) {
                weapon.enchant(Enchantments.SHARPNESS, 1);
            }
            return weapon;
        } else {
            ItemStack weapon;
            if (r < 0.40F) weapon = new ItemStack(Items.DIAMOND_SWORD);
            else if (r < 0.70F) weapon = new ItemStack(Items.TRIDENT);
            else {
                weapon = new ItemStack(Items.DIAMOND_SWORD);
                weapon.enchant(Enchantments.SHARPNESS, 2 + this.random.nextInt(4));
            }
            if (weapon.is(Items.TRIDENT) && this.random.nextFloat() < 0.30F) {
                weapon.enchant(Enchantments.LOYALTY, 1 + this.random.nextInt(3));
            }
            return weapon;
        }
    }
}
