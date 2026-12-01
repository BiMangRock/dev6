package changmin.changmin_villager_turret.feature.zombie.creaking;

import changmin.changmin_villager_turret.changmin_villager_turret;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class CreakingModel extends AnimatedGeoModel<CreakingEntity> {
    @Override
    public ResourceLocation getModelLocation(CreakingEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "geo/creaking.geo.json");
    }

    @Override
    public ResourceLocation getTextureLocation(CreakingEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "textures/entity/creaking.png");
    }

    @Override
    public ResourceLocation getAnimationFileLocation(CreakingEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "animations/creaking.animation.json");
    }
}