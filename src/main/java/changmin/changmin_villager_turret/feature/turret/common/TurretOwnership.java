package changmin.changmin_villager_turret.feature.turret.common;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.resource_easy.ResourceVillagerEasyEntity;
import changmin.changmin_villager_turret.feature.turret.resource_villager1.ResourceVillagerEntity;
import changmin.changmin_villager_turret.guide.TurretAdvancements;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 👤 터렛 소유자
 *
 * 스폰알로 터렛을 설치한 플레이어가 소유자가 됩니다.
 * 소유자(또는 OP)만 터렛을 회수하거나 업그레이드 화면을 열 수 있습니다.
 *
 * 소유자 정보는 엔티티의 Forge 영구 데이터(ForgeData)에 저장되므로
 * 회수한 스폰알 안에도 함께 들어가고, 다시 설치하면 설치한 사람이 새 소유자가 됩니다.
 * 이 기능이 생기기 전에 설치된 터렛(소유자 없음)은 예전처럼 누구나 사용할 수 있습니다.
 *
 * 설치자 판별 방법:
 *   스폰알 사용(블록/아이템 우클릭) 이벤트에서 "누가 어떤 터렛을 설치하려는지"를 잠시 기억해 두고,
 *   같은 틱에 그 종류의 터렛이 근처에 새로 생기면 그 플레이어를 소유자로 기록합니다.
 *   (바닐라 스폰알은 소환한 엔티티에 플레이어 정보를 넘겨주지 않기 때문)
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TurretOwnership {

    private static final String OWNER_KEY = "changmin_turret_owner";
    private static final String OWNER_NAME_KEY = "changmin_turret_owner_name";

    /** 스폰알 위치와 실제 소환 위치 사이 허용 거리 (블록) */
    private static final double MATCH_RANGE_SQR = 16.0D * 16.0D;

    private record Pending(UUID player, String playerName, EntityType<?> type, double x, double y, double z) {}

    @Nullable
    private static Pending pending;

    private TurretOwnership() {}

    // ─────────────────────────── 조회·판정 ───────────────────────────

    @Nullable
    public static UUID getOwner(Entity entity) {
        CompoundTag data = entity.getPersistentData();
        return data.hasUUID(OWNER_KEY) ? data.getUUID(OWNER_KEY) : null;
    }

    public static String getOwnerName(Entity entity) {
        return entity.getPersistentData().getString(OWNER_NAME_KEY);
    }

    public static void setOwner(Entity entity, UUID owner, String ownerName) {
        CompoundTag data = entity.getPersistentData();
        data.putUUID(OWNER_KEY, owner);
        data.putString(OWNER_NAME_KEY, ownerName);
    }

    /** 이 플레이어가 터렛을 회수·업그레이드할 수 있는지 (소유자 없음 / 본인 / OP) */
    public static boolean canManage(Player player, Entity entity) {
        UUID owner = getOwner(entity);
        return owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2);
    }

    /** 소유자 개념이 있는 엔티티 (회수 가능한 설치형 엔티티와 같음) */
    public static boolean isOwnable(Entity entity) {
        return entity instanceof AbstractTurretEntity
                || entity instanceof ResourceVillagerEntity
                || entity instanceof ResourceVillagerEasyEntity;
    }

    // ─────────────────────────── 설치자 기록 ───────────────────────────

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        remember(event.getEntity(), event.getItemStack(),
                event.getPos().getX() + 0.5D, event.getPos().getY() + 0.5D, event.getPos().getZ() + 0.5D);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        // 물 위에 스폰알을 쓰는 경우
        Player player = event.getEntity();
        remember(player, event.getItemStack(), player.getX(), player.getY(), player.getZ());
    }

    private static void remember(Player player, ItemStack stack, double x, double y, double z) {
        if (player.level().isClientSide || !(stack.getItem() instanceof SpawnEggItem egg)) return;
        EntityType<?> type = egg.getType(stack.getTag());
        pending = new Pending(player.getUUID(), player.getGameProfile().getName(), type, x, y, z);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        Pending p = pending;
        if (p == null || event.getLevel().isClientSide) return;

        Entity entity = event.getEntity();
        if (entity.getType() != p.type() || !isOwnable(entity)) return;
        if (entity.distanceToSqr(p.x(), p.y(), p.z()) > MATCH_RANGE_SQR) return;

        setOwner(entity, p.player(), p.playerName());
        pending = null;

        // 🏆 실제로 설치됐을 때만 튜토리얼 발전과제 지급
        if (entity.level() instanceof ServerLevel serverLevel) {
            ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(p.player());
            if (player != null) {
                TurretAdvancements.onTurretPlaced(player, entity.getType());
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        // 같은 틱 안에서만 유효 (다음 틱에 들어오는 엔티티에 잘못 붙지 않도록)
        if (event.phase == TickEvent.Phase.END) {
            pending = null;
        }
    }
}
