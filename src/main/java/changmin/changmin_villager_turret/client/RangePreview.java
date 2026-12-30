package changmin.changmin_villager_turret.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretRanges;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import org.joml.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 🎯 사거리 미리보기 (클라이언트 전용, 본인 화면에만 보임)
 *
 *  - 터렛 스폰알을 들고 있으면: 조준한 바닥(설치될 자리)에 기본 사거리 원
 *  - 웅크린 채 터렛을 바라보면(최대 32블록): 그 터렛의 현재 사거리 원과 탐지 거리 원(흰색), 조준점 아래에 숫자
 *
 * 주민 터렛은 "설정 사거리(attackRange)"와 "화살이 실제로 닿는 거리" 중 짧은 값을 그립니다.
 * 그래서 탄속이 낮으면 원이 작게 보입니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RangePreview {

    private static final int DRAW_INTERVAL_TICKS = 4;
    private static final double LOOK_DISTANCE = 32.0D;
    /** 탐지 거리 원 색 (사거리 원은 터렛마다 다른 색) */
    private static final Vector3f DETECTION_COLOR = new Vector3f(1.0F, 1.0F, 1.0F);

    /** 지금 바라보는 터렛의 거리 안내 문구 (없으면 빈 목록) */
    private static List<Component> hudLines = List.of();

    private RangePreview() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            hudLines = List.of();
            return;
        }
        if (mc.isPaused() || player.tickCount % DRAW_INTERVAL_TICKS != 0) return;
        hudLines = List.of();

        // 1. 터렛 스폰알을 들고 있으면 설치 예정 위치에 기본 사거리
        EntityType<?> eggType = heldTurretEggType(player);
        if (eggType != null) {
            if (mc.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = blockHit.getBlockPos().relative(blockHit.getDirection());
                double range = TurretRanges.defaultRange(eggType);
                if (range > 0.0D) {
                    drawRing(level, new Vec3(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D), range, colorOf(eggType));
                }
            }
            return;
        }

        // 2. 웅크린 채 터렛을 바라보면 현재 사거리
        if (player.isShiftKeyDown()) {
            AbstractTurretEntity turret = lookedAtTurret(player);
            if (turret != null) {
                showRanges(level, turret);
            }
        }
    }

    private static void showRanges(ClientLevel level, AbstractTurretEntity turret) {
        double range = TurretRanges.currentRange(turret);
        if (range <= 0.0D) return;
        Vector3f color = colorOf(turret.getType());
        double detection = TurretRanges.detectionRange(turret);

        drawRing(level, turret.position(), range, color);
        // 두 거리가 같으면 원이 겹치므로 하나만 그립니다.
        if (detection > 0.0D && Math.abs(detection - range) > 0.05D) {
            drawRing(level, turret.position(), detection, DETECTION_COLOR);
        }

        List<Component> lines = new ArrayList<>();
        lines.add(hudLine("changmin_villager_turret.range.attack", range, color));
        if (detection > 0.0D) lines.add(hudLine("changmin_villager_turret.range.detection", detection, DETECTION_COLOR));
        hudLines = lines;
    }

    /** 조준점 아래에 사거리·탐지 거리 숫자 표시. (수리·회수 안내가 뜨는 액션바는 가리지 않음) */
    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        if (hudLines.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null) return;

        int y = mc.getWindow().getGuiScaledHeight() / 2 + 14;
        for (Component line : hudLines) {
            int x = (mc.getWindow().getGuiScaledWidth() - mc.font.width(line)) / 2;
            event.getGuiGraphics().drawString(mc.font, line, x, y, 0xFFFFFF);
            y += mc.font.lineHeight + 2;
        }
    }

    private static Component hudLine(String key, double range, Vector3f color) {
        int rgb = Mth.color(color.x(), color.y(), color.z());
        return Component.translatable(key, String.format(Locale.ROOT, "%.1f", range)).withStyle(s -> s.withColor(rgb));
    }

    // ── 색상 (터렛마다 구분) ──
    private static Vector3f colorOf(EntityType<?> type) {
        if (type == ModEntityTypes.TRIDENT_TURRET.get()) return new Vector3f(0.2F, 0.8F, 1.0F);
        if (type == ModEntityTypes.TANKER_TURRET.get()) return new Vector3f(1.0F, 0.55F, 0.1F);
        if (type == ModEntityTypes.HEALER_TURRET.get()) return new Vector3f(1.0F, 0.45F, 0.75F);
        if (type == ModEntityTypes.LIGHTNING_WIZARD.get()) return new Vector3f(0.6F, 0.3F, 1.0F);
        if (type == ModEntityTypes.PLASMA_WIZARD.get()) return new Vector3f(0.2F, 0.4F, 1.0F);
        if (type == ModEntityTypes.BEE_SUMMONER_TURRET.get()) return new Vector3f(1.0F, 0.85F, 0.2F);
        if (type == ModEntityTypes.IRON_GOLEM_TURRET.get()) return new Vector3f(0.85F, 0.85F, 0.85F);
        if (type == ModEntityTypes.SNOW_GOLEM_TURRET.get()) return new Vector3f(0.6F, 0.9F, 1.0F);
        return new Vector3f(0.3F, 1.0F, 0.3F); // 주민 터렛: 초록
    }

    // ── 보조 ──

    @Nullable
    private static EntityType<?> heldTurretEggType(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SpawnEggItem egg) {
                EntityType<?> type = egg.getType(stack.getTag());
                if (TurretRanges.defaultRange(type) > 0.0D) return type;
            }
        }
        return null;
    }

    @Nullable
    private static AbstractTurretEntity lookedAtTurret(LocalPlayer player) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(LOOK_DISTANCE));
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(LOOK_DISTANCE)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, searchBox,
                e -> e instanceof AbstractTurretEntity && e.isAlive());
        return hit != null && hit.getEntity() instanceof AbstractTurretEntity turret ? turret : null;
    }

    /** 바닥 높이에 파티클로 원을 그립니다. 반지름에 비례해 점 개수를 정하되 너무 많아지지 않게 제한 */
    private static void drawRing(ClientLevel level, Vec3 center, double radius, Vector3f color) {
        int points = Mth.clamp((int) (2.0D * Math.PI * radius * 1.2D), 24, 180);
        DustParticleOptions dust = new DustParticleOptions(color, 1.0F);
        double y = center.y + 0.15D;
        // true: 32블록보다 먼 점도 표시 (안 그러면 큰 원의 반대쪽이 끊겨 보임)
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0D) * i / points;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            level.addParticle(dust, true, x, y, z, 0.0D, 0.0D, 0.0D);
        }
    }
}
