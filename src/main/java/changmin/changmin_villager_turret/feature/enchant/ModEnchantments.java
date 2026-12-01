package changmin.changmin_villager_turret.feature.enchant;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.function.Predicate;

/**
 * ✨ 이 모드의 마법부여 14종 (전부 최대 Ⅴ, 보물 전용)
 *
 * 마법부여대·상점·주민 거래·상자 전리품에서는 나오지 않고,
 * ★ 특성 좀비와 보스 처치 드롭(EnchantDrops)으로만 얻습니다. Ⅳ는 모루에서 Ⅲ 두 권을 합쳐 만듭니다.
 */
public final class ModEnchantments {

    private ModEnchantments() {}

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, changmin_villager_turret.MODID);

    private static final EquipmentSlot[] HANDS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final EquipmentSlot[] MAIN = {EquipmentSlot.MAINHAND};
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EquipmentSlot[] ALL = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final Predicate<ItemStack> SWORD = s -> s.getItem() instanceof SwordItem;
    private static final Predicate<ItemStack> BOW = s -> s.getItem() instanceof BowItem;
    private static final Predicate<ItemStack> ARMOR_ANY = s -> s.getItem() instanceof ArmorItem;

    private static Predicate<ItemStack> armorSlot(EquipmentSlot slot) {
        return s -> s.getItem() instanceof ArmorItem a && a.getEquipmentSlot() == slot;
    }

    // ── 검 ──
    public static final RegistryObject<Enchantment> COWERING = reg("cowering", EnchantmentCategory.WEAPON, ALL, SWORD.or(BOW)); // 검·활
    public static final RegistryObject<Enchantment> HARVESTER = reg("harvester", EnchantmentCategory.WEAPON, MAIN, SWORD);
    public static final RegistryObject<Enchantment> OVERCHARGE = reg("overcharge", EnchantmentCategory.WEAPON, MAIN, SWORD);
    public static final RegistryObject<Enchantment> REDEMPTION = reg("redemption", EnchantmentCategory.WEAPON, MAIN, SWORD);
    public static final RegistryObject<Enchantment> HUNGRY_BLADE = reg("hungry_blade", EnchantmentCategory.WEAPON, MAIN, SWORD);

    // ── 활 ──
    public static final RegistryObject<Enchantment> NEPTUNE_BOW = reg("neptune_bow", EnchantmentCategory.BOW, HANDS, BOW);
    public static final RegistryObject<Enchantment> CHAIN_FIREWORK = reg("chain_firework", EnchantmentCategory.BOW, HANDS, BOW);
    public static final RegistryObject<Enchantment> STREAK = reg("streak", EnchantmentCategory.BOW, HANDS, BOW);

    // ── 활·갑옷 겸용 ──
    public static final RegistryObject<Enchantment> ALCHEMY = reg("alchemy", EnchantmentCategory.BREAKABLE, ALL, BOW.or(ARMOR_ANY));

    // ── 갑옷 ──
    public static final RegistryObject<Enchantment> EMERGENCY_TOTEM = reg("emergency_totem", EnchantmentCategory.ARMOR, ARMOR, ARMOR_ANY);
    public static final RegistryObject<Enchantment> HIVE_ARMOR = reg("hive_armor", EnchantmentCategory.ARMOR_CHEST, ARMOR, armorSlot(EquipmentSlot.CHEST));
    public static final RegistryObject<Enchantment> TAUNT = reg("taunt", EnchantmentCategory.ARMOR, ARMOR, ARMOR_ANY);
    public static final RegistryObject<Enchantment> COMMANDER_HELMET = reg("commander_helmet", EnchantmentCategory.ARMOR_HEAD, ARMOR, armorSlot(EquipmentSlot.HEAD));
    public static final RegistryObject<Enchantment> DECOY = reg("decoy", EnchantmentCategory.ARMOR_FEET, ARMOR, armorSlot(EquipmentSlot.FEET));

    private static RegistryObject<Enchantment> reg(String id, EnchantmentCategory cat, EquipmentSlot[] slots, Predicate<ItemStack> canApply) {
        return ENCHANTMENTS.register(id, () -> new TurretEnchantment(cat, slots, canApply));
    }

    public static void register(IEventBus bus) {
        ENCHANTMENTS.register(bus);
    }

    /** 드롭 대상 목록 */
    public static List<RegistryObject<Enchantment>> all() {
        return List.of(COWERING, HARVESTER, OVERCHARGE, REDEMPTION, HUNGRY_BLADE,
                NEPTUNE_BOW, CHAIN_FIREWORK, STREAK, ALCHEMY,
                EMERGENCY_TOTEM, HIVE_ARMOR, TAUNT, COMMANDER_HELMET, DECOY);
    }

    // ── 레벨 조회 도우미 ──

    /** 주 손 아이템의 레벨 */
    public static int mainHand(LivingEntity e, RegistryObject<Enchantment> ench) {
        return EnchantmentHelper.getItemEnchantmentLevel(ench.get(), e.getMainHandItem());
    }

    /** 활: 주 손 → 보조 손 순서로 활을 찾아 레벨 */
    public static int bow(LivingEntity e, RegistryObject<Enchantment> ench) {
        ItemStack main = e.getMainHandItem();
        if (main.getItem() instanceof BowItem) return EnchantmentHelper.getItemEnchantmentLevel(ench.get(), main);
        ItemStack off = e.getOffhandItem();
        if (off.getItem() instanceof BowItem) return EnchantmentHelper.getItemEnchantmentLevel(ench.get(), off);
        return 0;
    }

    /** 입은 갑옷 중 가장 높은 레벨 */
    public static int armor(LivingEntity e, RegistryObject<Enchantment> ench) {
        int max = 0;
        for (EquipmentSlot slot : ARMOR) {
            max = Math.max(max, EnchantmentHelper.getItemEnchantmentLevel(ench.get(), e.getItemBySlot(slot)));
        }
        return max;
    }

    /** 레벨(1~5)에 맞는 값 */
    public static int pick(int level, int... values) {
        return values[Math.max(0, Math.min(values.length - 1, level - 1))];
    }

    public static double pick(int level, double... values) {
        return values[Math.max(0, Math.min(values.length - 1, level - 1))];
    }

    /** 보물 전용 마법부여 */
    public static class TurretEnchantment extends Enchantment {
        private final Predicate<ItemStack> canApply;

        public TurretEnchantment(EnchantmentCategory category, EquipmentSlot[] slots, Predicate<ItemStack> canApply) {
            super(Rarity.VERY_RARE, category, slots);
            this.canApply = canApply;
        }

        @Override public int getMaxLevel() { return 5; }
        @Override public int getMinCost(int level) { return 20 + level * 8; }
        @Override public int getMaxCost(int level) { return getMinCost(level) + 30; }
        @Override public boolean isTreasureOnly() { return true; }
        @Override public boolean isTradeable() { return false; }
        @Override public boolean isDiscoverable() { return false; }
        @Override public boolean canEnchant(ItemStack stack) { return this.canApply.test(stack); }
        @Override public boolean canApplyAtEnchantingTable(ItemStack stack) { return false; }
    }
}
