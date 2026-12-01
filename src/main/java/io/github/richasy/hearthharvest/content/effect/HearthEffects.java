package io.github.richasy.hearthharvest.content.effect;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;

/** Status effect registry for Hearth & Harvest. */
public final class HearthEffects {
    public static Holder<MobEffect> NOURISHMENT;
    public static Holder<MobEffect> COMFORT;

    private HearthEffects() {}

    public static void register() {
        NOURISHMENT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("nourishment"), new NourishmentEffect());
        COMFORT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("comfort"), new ComfortEffect());
    }
}
