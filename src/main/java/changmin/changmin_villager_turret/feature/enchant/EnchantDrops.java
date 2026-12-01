package changmin.changmin_villager_turret.feature.enchant;

import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/**
 * 📕 마법부여 책 드롭 (이 모드 마법부여는 드롭으로만 얻음)
 *
 *   ★1 1% Ⅰ / ★2 2% Ⅰ / ★3 4% Ⅰ~Ⅱ / ★4 8% Ⅰ~Ⅲ / ★5 15% Ⅱ~Ⅲ / 보물 25% Ⅰ~Ⅲ
 *   좀비 보스 20% Ⅲ / 종말의 사도 30% Ⅲ (그중 15%는 Ⅴ)
 *   Ⅳ는 모루에서 Ⅲ 두 권을 합쳐 만듭니다.
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EnchantDrops {

    private EnchantDrops() {}

    /** ★ 특성 좀비 처치 시 AffixRewards 에서 호출 */
    public static void rollAffixDrop(Mob mob, int stars, boolean treasure, float mult) {
        RandomSource r = mob.getRandom();
        float chance;
        int min = 1, max = 1;
        if (treasure) { chance = 0.25F; max = 3; }
        else if (stars == 1) chance = 0.01F;
        else if (stars == 2) chance = 0.02F;
        else if (stars == 3) { chance = 0.04F; max = 2; }
        else if (stars == 4) { chance = 0.08F; max = 3; }
        else if (stars >= 5) { chance = 0.15F; min = 2; max = 3; }
        else return;
        if (r.nextFloat() < chance * mult) {
            dropBook(mob, min + r.nextInt(max - min + 1));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBossDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel)) return;
        RandomSource r = dead.getRandom();
        if (dead instanceof ZombieBossEntity && r.nextFloat() < 0.20F) {
            dropBook(dead, 3);
        } else if (dead instanceof ApostleOfTheEndEntity && r.nextFloat() < 0.30F) {
            dropBook(dead, r.nextFloat() < 0.15F ? 5 : 3);
        }
    }

    public static void dropBook(LivingEntity at, int level) {
        List<RegistryObject<Enchantment>> all = ModEnchantments.all();
        Enchantment ench = all.get(at.getRandom().nextInt(all.size())).get();
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(ench, level));
        at.spawnAtLocation(book);

        if (at.level() instanceof ServerLevel sl) {
            Component msg = Component.translatable("changmin_villager_turret.enchant.book_drop",
                    Component.translatable(ench.getDescriptionId()), Component.translatable("enchantment.level." + level))
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
            for (ServerPlayer p : sl.players()) {
                if (p.distanceToSqr(at) <= 48.0D * 48.0D) p.sendSystemMessage(msg);
            }
        }
    }
}
