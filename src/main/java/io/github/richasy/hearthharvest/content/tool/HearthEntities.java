package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Custom entity type registry for Hearth & Harvest. */
public final class HearthEntities {
    public static EntityType<RottenTomatoProjectile> ROTTEN_TOMATO;

    private HearthEntities() {}

    public static void register() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, HearthHarvestApi.id("rotten_tomato"));
        ROTTEN_TOMATO = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            key,
            EntityType.Builder.<RottenTomatoProjectile>of(RottenTomatoProjectile::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(10)
                .build(key)
        );
    }
}
