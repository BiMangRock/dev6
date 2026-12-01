package changmin.changmin_villager_turret.feature.turret.resource_villager1;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.registry.ModItems;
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
public class ResourceVillagerEntity extends AbstractResourceVillagerEntity {

    public ResourceVillagerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void spawnResources(int level) {
        if (level == 1) {
            this.spawnAtLocation(new ItemStack(Items.EMERALD, 1 + this.random.nextInt(2)));
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.COAL, 1));
            }
            if (this.random.nextFloat() < 0.20F) {
                ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW);
                SuspiciousStewItem.saveMobEffect(stew, MobEffects.SATURATION, 7);
                this.spawnAtLocation(stew);
            }
        } else if (level == 2) {
            this.spawnAtLocation(new ItemStack(Items.EMERALD, 2 + this.random.nextInt(2)));
            if (this.random.nextFloat() < 0.30F) {
                this.spawnAtLocation(new ItemStack(Items.IRON_INGOT, 1));
            }
            if (this.random.nextFloat() < 0.50F) {
                this.spawnAtLocation(new ItemStack(Items.BREAD, 1));
            }
            if (this.random.nextFloat() < 0.30F) {
                this.spawnAtLocation(new ItemStack(Items.HONEY_BOTTLE, 1));
            }
            if (this.random.nextFloat() < 0.20F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.SWIFTNESS);
                this.spawnAtLocation(pot);
            }
            if (this.random.nextFloat() < 0.15F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.NIGHT_VISION);
                this.spawnAtLocation(pot);
            }
        } else if (level == 3) {
            this.spawnAtLocation(new ItemStack(Items.EMERALD, 3 + this.random.nextInt(3)));
            if (this.random.nextFloat() < 0.40F) {
                this.spawnAtLocation(new ItemStack(Items.GOLD_INGOT, 1));
            }
            if (this.random.nextFloat() < 0.50F) {
                this.spawnAtLocation(new ItemStack(Items.EXPERIENCE_BOTTLE, 1));
            }
            if (this.random.nextFloat() < 0.25F) {
                this.spawnAtLocation(getRandomEnchantedBook(1, 2));
            }
            if (this.random.nextFloat() < 0.50F) {
                this.spawnAtLocation(new ItemStack(Items.LAPIS_LAZULI, 2 + this.random.nextInt(3)));
            }
            if (this.random.nextFloat() < 0.15F) {
                this.spawnAtLocation(new ItemStack(Items.SHIELD, 1));
            }
            if (this.random.nextFloat() < 0.20F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.STRENGTH);
                this.spawnAtLocation(pot);
            }
            if (this.random.nextFloat() < 0.15F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.SLOW_FALLING);
                this.spawnAtLocation(pot);
            }
        } else if (level == 4) {
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(ModItems.CONDENSED_EMERALD.get(), 1));
            } else {
                this.spawnAtLocation(new ItemStack(Items.EMERALD, 5));
            }
            if (this.random.nextFloat() < 0.40F) {
                this.spawnAtLocation(new ItemStack(Items.DIAMOND, 1 + this.random.nextInt(2)));
            }
            if (this.random.nextFloat() < 0.70F) {
                this.spawnAtLocation(new ItemStack(Items.EXPERIENCE_BOTTLE, 2));
            }
            if (this.random.nextFloat() < 0.35F) {
                this.spawnAtLocation(getRandomEnchantedBook(1, 3));
            }
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.ENDER_PEARL, 4));
            }
            if (this.random.nextFloat() < 0.30F) {
                ItemStack pot = new ItemStack(Items.SPLASH_POTION);
                PotionUtils.setPotion(pot, Potions.STRONG_HEALING);
                this.spawnAtLocation(pot);
            }
            if (this.random.nextFloat() < 0.10F) {
                ItemStack pot = new ItemStack(Items.POTION);
                PotionUtils.setPotion(pot, Potions.TURTLE_MASTER);
                this.spawnAtLocation(pot);
            }
            if (this.random.nextFloat() < 0.20F) {
                this.spawnAtLocation(new ItemStack(Items.GOLDEN_APPLE, 1));
            }
            if (this.random.nextFloat() < 0.25F) {
                this.spawnAtLocation(new ItemStack(Items.SPECTRAL_ARROW, 16));
            }
        } else { // Level 5 (INFINITE)
            this.spawnAtLocation(new ItemStack(ModItems.CONDENSED_EMERALD.get(), 1));
            if (this.random.nextFloat() < 0.40F) {
                this.spawnAtLocation(new ItemStack(Items.DIAMOND, 1 + this.random.nextInt(2)));
            }
            this.spawnAtLocation(new ItemStack(Items.EXPERIENCE_BOTTLE, 3));
            if (this.random.nextFloat() < 0.45F) {
                this.spawnAtLocation(getRandomEnchantedBook(3, 4));
            }
            if (this.random.nextFloat() < 0.05F) {
                this.spawnAtLocation(new ItemStack(Items.TOTEM_OF_UNDYING, 1));
            }
            if (this.random.nextFloat() < 0.10F) {
                this.spawnAtLocation(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
            }
            if (this.random.nextFloat() < 0.05F) {
                this.spawnAtLocation(new ItemStack(Items.ELYTRA, 1));
            }
            if (this.random.nextFloat() < 0.05F) {
                this.spawnAtLocation(new ItemStack(Items.FIREWORK_ROCKET, 16));
            }
            if (this.random.nextFloat() < 0.10F) {
                this.spawnAtLocation(new ItemStack(Items.NETHERITE_INGOT, 1));
            }
            if (this.random.nextFloat() < 0.03F) {
                this.spawnAtLocation(new ItemStack(Items.BEACON, 1));
            }
            if (this.random.nextFloat() < 0.10F) {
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

    private ItemStack getRandomEnchantedBook(int minLvl, int maxLvl) {
        List<Enchantment> enchantments = Registry.ENCHANTMENT.stream().toList();
        if (!enchantments.isEmpty()) {
            Enchantment randomEnch = enchantments.get(this.random.nextInt(enchantments.size()));
            int minPossible = Math.max(randomEnch.getMinLevel(), minLvl);
            int maxPossible = Math.min(randomEnch.getMaxLevel(), maxLvl);
            if (minPossible > maxPossible) {
                minPossible = randomEnch.getMinLevel();
                maxPossible = randomEnch.getMaxLevel();
            }
            int lvl = minPossible + this.random.nextInt(maxPossible - minPossible + 1);
            return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(randomEnch, lvl));
        }
        return new ItemStack(Items.BOOK);
    }

    @Override
    protected Mob createRandomZombieByLevel(int level) {
        if (level == 1) {
            return EntityType.ZOMBIE.create(this.level);
        }
        if (level == 2) {
            Zombie zombie = EntityType.ZOMBIE.create(this.level);
            if (zombie != null) {
                applyLeatherGoldGear(zombie);
            }
            return zombie;
        }
        if (level == 3) {
            float r = this.random.nextFloat();
            if (r < 0.15F) return ModEntityTypes.HEALER_ZOMBIE.get().create(this.level);
            if (r < 0.30F) return ModEntityTypes.ASSASSIN2.get().create(this.level);
            Zombie zombie = EntityType.ZOMBIE.create(this.level);
            if (zombie != null) {
                applyChainmailIronGear(zombie);
            }
            return zombie;
        }
        if (level == 4) {
            float r = this.random.nextFloat();
            if (r < 0.20F) return ModEntityTypes.ZOMBIE_COMMANDER.get().create(this.level);
            if (r < 0.40F) return ModEntityTypes.ANGEL_ZOMBIE.get().create(this.level);
            if (r < 0.50F) return ModEntityTypes.ZOMBIE_BOSS.get().create(this.level);
            Zombie zombie = EntityType.ZOMBIE.create(this.level);
            if (zombie != null) {
                applyIronDiamondGear(zombie);
            }
            return zombie;
        }

        int choice = this.random.nextInt(8);
        switch (choice) {
            case 0 -> {
                Zombie zombie = EntityType.ZOMBIE.create(this.level);
                if (zombie != null) applyGodGear(zombie);
                return zombie;
            }
            case 1 -> { return ModEntityTypes.HEALER_ZOMBIE.get().create(this.level); }
            case 2 -> { return ModEntityTypes.ASSASSIN2.get().create(this.level); }
            case 3 -> { return ModEntityTypes.ZOMBIE_COMMANDER.get().create(this.level); }
            case 4 -> { return ModEntityTypes.ANGEL_ZOMBIE.get().create(this.level); }
            case 5 -> { return ModEntityTypes.RAGED_ANGEL_ZOMBIE.get().create(this.level); }
            case 6 -> { return ModEntityTypes.ZOMBIE_BOSS.get().create(this.level); }
            default -> { return ModEntityTypes.APOSTLE_OF_THE_END.get().create(this.level); }
        }
    }

    private void applyLeatherGoldGear(Zombie zombie) {
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(this.random.nextBoolean() ? Items.LEATHER_HELMET : Items.GOLDEN_HELMET));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
    }

    private void applyChainmailIronGear(Zombie zombie) {
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
    }

    private void applyIronDiamondGear(Zombie zombie) {
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
    }

    private void applyGodGear(Zombie zombie) {
        ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
        helmet.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        zombie.setItemSlot(EquipmentSlot.HEAD, helmet);

        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chestplate.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        zombie.setItemSlot(EquipmentSlot.CHEST, chestplate);

        ItemStack leggings = new ItemStack(Items.DIAMOND_LEGGINGS);
        leggings.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        zombie.setItemSlot(EquipmentSlot.LEGS, leggings);

        ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
        boots.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        zombie.setItemSlot(EquipmentSlot.FEET, boots);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(Enchantments.SHARPNESS, 5);
        zombie.setItemSlot(EquipmentSlot.MAINHAND, sword);
    }
}
