package changmin.changmin_villager_turret.client;

import changmin.changmin_villager_turret.feature.enchant.BowEnchantHandler;
import changmin.changmin_villager_turret.feature.enchant.ModEnchantments;
import changmin.changmin_villager_turret.feature.enchant.WeaponEnchantHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 굶주린 칼날 누적 공격력, 해신의 활 처치 수·단계를 아이템 툴팁에 표시 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EnchantTooltips {

    private EnchantTooltips() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.hasTag()) return;
        CompoundTag tag = stack.getTag();

        if (EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.HUNGRY_BLADE.get(), stack) > 0) {
            event.getToolTip().add(Component.translatable("changmin_villager_turret.enchant.tooltip.hungry",
                    String.format("%.1f", tag.getFloat(WeaponEnchantHandler.KEY_HUNGER_BONUS))).withStyle(ChatFormatting.DARK_RED));
        }
        int nep = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.NEPTUNE_BOW.get(), stack);
        if (nep > 0) {
            int kills = tag.getInt(BowEnchantHandler.I_NEPTUNE_KILLS);
            int stage = BowEnchantHandler.neptuneStage(stack, nep);
            event.getToolTip().add(Component.translatable("changmin_villager_turret.enchant.tooltip.neptune",
                    kills, stage, nep + 1).withStyle(ChatFormatting.AQUA));
        }
    }
}
