package dev.richasy.terravista.upstream.world.worldgen.feature.template.placement;

import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.upstream.platform.RegistryUtil;
import dev.richasy.terravista.upstream.registries.FTFBuiltInRegistries;

public class TemplatePlacements {

	public static void bootstrap() {
		register("any", AnyPlacement.CODEC);
		register("tree", TreePlacement.CODEC);
	}
	
	public static AnyPlacement any() {
		return new AnyPlacement();
	}	
	
	public static TreePlacement tree() {
		return new TreePlacement();
	}
	
	private static void register(String name, MapCodec<? extends TemplatePlacement<?>> placement) {
		RegistryUtil.register(FTFBuiltInRegistries.TEMPLATE_PLACEMENT_TYPE, name, placement);
	}
}
