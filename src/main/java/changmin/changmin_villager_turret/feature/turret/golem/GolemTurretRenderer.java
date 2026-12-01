package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** 골렘 터렛: 바닐라 주민 모델 + 이름·레벨·루트 표시 */
public class GolemTurretRenderer extends MobRenderer<GolemTurretEntity, VillagerModel<GolemTurretEntity>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/villager/villager.png");

    public GolemTurretRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new VillagerModel<>(ctx.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(GolemTurretEntity entity) {
        return TEXTURE;
    }

    @Override
    protected boolean shouldShowName(GolemTurretEntity entity) {
        return true;
    }

    @Override
    protected void renderNameTag(GolemTurretEntity entity, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(entity) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, entity.getBbHeight() + 0.5F, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        Matrix4f m = pose.last().pose();
        Font font = this.getFont();

        Component title = entity.getType().getDescription();
        font.drawInBatch(title, -font.width(title) / 2.0F, -32.0F, -1, false, m, buffer, Font.DisplayMode.NORMAL, 0, light);
        if (TurretUpgradeHint.canUpgrade(entity)) {
            Component star = TurretUpgradeHint.STAR;
            font.drawInBatch(star, -font.width(star) / 2.0F, -42.0F, TurretUpgradeHint.STAR_COLOR, false, m, buffer, Font.DisplayMode.NORMAL, 0, light);
        }
        Component info = Component.literal(String.format("Lv. %d (%d/%d)  XP %d/%d", entity.getTurretLevel(),
                (int) entity.getHealth(), (int) entity.getMaxHealth(), entity.getXp(), entity.getNeededXp()));
        font.drawInBatch(info, -font.width(info) / 2.0F, -22.0F, -1, false, m, buffer, Font.DisplayMode.NORMAL, 0, light);
        Component route = entity.routeName();
        font.drawInBatch(route, -font.width(route) / 2.0F, -12.0F, 0xFFFFD27F, false, m, buffer, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }
}
