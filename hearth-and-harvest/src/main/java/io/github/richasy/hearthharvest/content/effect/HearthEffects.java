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
    public static Holder<MobEffect> TIPSY;
    public static Holder<MobEffect> CAFFEINATED;
    public static Holder<MobEffect> SEA_STRIDE;
    public static Holder<MobEffect> ANGLER_INSTINCT;
    public static Holder<MobEffect> HEARTH_WARMTH;
    public static Holder<MobEffect> VOID_GRACE;
    public static Holder<MobEffect> ARTISAN_REACH;
    public static Holder<MobEffect> HOMESTEAD_BANQUET;

    private HearthEffects() {}

    public static void register() {
        NOURISHMENT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("nourishment"), new NourishmentEffect());
        COMFORT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("comfort"), new ComfortEffect());
        TIPSY = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("tipsy"), new TipsyEffect());
        CAFFEINATED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("caffeinated"), new CaffeinatedEffect());
        SEA_STRIDE = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("sea_stride"), new SeaStrideEffect());
        ANGLER_INSTINCT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("angler_instinct"), new AnglerInstinctEffect());
        HEARTH_WARMTH = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("hearth_warmth"), new HearthWarmthEffect());
        VOID_GRACE = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("void_grace"), new VoidGraceEffect());
        ARTISAN_REACH = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("artisan_reach"), new ArtisanReachEffect());
        HOMESTEAD_BANQUET = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HearthHarvestApi.id("homestead_banquet"), new HomesteadBanquetEffect());
    }
}
