package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import changmin.changmin_villager_turret.changmin_villager_turret;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class AngelZombieModel extends AnimatedGeoModel<AngelZombieEntity> {
    @Override
    public ResourceLocation getModelLocation(AngelZombieEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "geo/angel_zombie.geo.json");
    }

    @Override
    public ResourceLocation getTextureLocation(AngelZombieEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "textures/entity/angel_zombie.png");
    }

    @Override
    public ResourceLocation getAnimationFileLocation(AngelZombieEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "animations/angel_zombie.animation.json");
    }
}