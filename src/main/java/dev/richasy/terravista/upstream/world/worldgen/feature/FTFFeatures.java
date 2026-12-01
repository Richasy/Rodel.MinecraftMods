package dev.richasy.terravista.upstream.world.worldgen.feature;

import net.minecraft.core.registries.BuiltInRegistries;
import dev.richasy.terravista.worldgen.compat.Feature;
import dev.richasy.terravista.worldgen.compat.DiskConfiguration;
import dev.richasy.terravista.worldgen.compat.FeatureConfiguration;
import dev.richasy.terravista.worldgen.compat.NoneFeatureConfiguration;
import dev.richasy.terravista.upstream.platform.RegistryUtil;
import dev.richasy.terravista.upstream.world.worldgen.feature.chance.ChanceFeature;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.TemplateFeature;

public class FTFFeatures {
	public static final Feature<TemplateFeature.Config<?>> TEMPLATE = register("template", new TemplateFeature(TemplateFeature.Config.CODEC));
	public static final Feature<BushFeature.Config> BUSH = register("bush", new BushFeature(BushFeature.Config.CODEC));
	public static final Feature<DiskConfiguration> DISK = register("disk", new DiskFeature(DiskConfiguration.CODEC));
	public static final Feature<ChanceFeature.Config> CHANCE = register("chance", new ChanceFeature(ChanceFeature.Config.CODEC));
	public static final Feature<ErodeFeature.Config> ERODE = register("erode", new ErodeFeature(ErodeFeature.Config.CODEC));
	public static final Feature<DecorateSnowFeature.Config> DECORATE_SNOW = register("decorate_snow", new DecorateSnowFeature(DecorateSnowFeature.Config.CODEC));
	public static final Feature<SwampSurfaceFeature.Config> SWAMP_SURFACE = register("swamp_surface", new SwampSurfaceFeature(SwampSurfaceFeature.Config.CODEC));
	public static final Feature<NoneFeatureConfiguration> RIVER_GASKET = register("river_gasket", new RiverGasketFeature(NoneFeatureConfiguration.CODEC));

	public static void bootstrap() {

	}

	private static <T extends FeatureConfiguration> Feature<T> register(String name, Feature<T> feature) {
		feature.register("upstream/" + name);
		return feature;
	}
}