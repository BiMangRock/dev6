package changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie;

import changmin.changmin_villager_turret.changmin_villager_turret;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class RagedShockwaveModel extends AnimatedGeoModel<RagedShockwaveEntity> {
    @Override
    public ResourceLocation getModelLocation(RagedShockwaveEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "geo/raged_shockwave.geo.json");
    }
    @Override
    public ResourceLocation getTextureLocation(RagedShockwaveEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "textures/entity/raged_shockwave.png");
    }
    @Override
    public ResourceLocation getAnimationFileLocation(RagedShockwaveEntity animatable) {

        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "animations/raged_shockwave.animation.json");
    }
}