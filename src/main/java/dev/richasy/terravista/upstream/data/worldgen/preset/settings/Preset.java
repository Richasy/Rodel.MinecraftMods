package dev.richasy.terravista.upstream.data.worldgen.preset.settings;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.richasy.terravista.upstream.registries.FTFRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.codec.RegistryFileCodec;
import net.minecraft.resources.ResourceKey;

public record Preset(
		WorldSettings world,
		SurfaceSettings surface,
		CaveSettings caves,
		ClimateSettings climate,
		TerrainSettings terrain,
		RiverSettings rivers,
		FlowSettings flow,
		IslandSettings island,
		FilterSettings filters,
		StructureSettings structures,
		MiscellaneousSettings miscellaneous,
		PresentationSettings presentation
) {

	public static final Codec<Preset> DIRECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			WorldSettings.CODEC
					.fieldOf("world")
					.forGetter(Preset::world),

			SurfaceSettings.CODEC
					.optionalFieldOf(
							"surface",
							new SurfaceSettings(
									new SurfaceSettings.Erosion(
											30,
											140,
											40,
											95,
											0.65F,
											0.475F,
											0.4F
									)
							)
					)
					.forGetter(Preset::surface),

			CaveSettings.CODEC
					.optionalFieldOf(
							"caves",
							new CaveSettings(
									0.0F,
									1.5625F,
									1.0F,
									1.0F,
									1.0F,
									0.14285715F,
									0.07F,
									0.02F,
									true,
									false
							)
					)
					.forGetter(Preset::caves),

			ClimateSettings.CODEC
					.fieldOf("climate")
					.forGetter(Preset::climate),

			TerrainSettings.CODEC
					.fieldOf("terrain")
					.forGetter(Preset::terrain),

			RiverSettings.CODEC
					.fieldOf("rivers")
					.forGetter(Preset::rivers),

			FlowSettings.CODEC
					.optionalFieldOf("flow")
					.xmap(
							optional -> optional.orElseGet(FlowSettings::makeDefault),
							Optional::of
					)
					.forGetter(Preset::flow),

			IslandSettings.CODEC
					.optionalFieldOf("island")
					.xmap(
							optional -> optional.orElseGet(IslandSettings::makeDefault),
							Optional::of
					)
					.forGetter(Preset::island),

			FilterSettings.CODEC
					.fieldOf("filters")
					.forGetter(Preset::filters),

			StructureSettings.CODEC
					.fieldOf("structures")
					.forGetter(Preset::structures),

			MiscellaneousSettings.CODEC
					.fieldOf("miscellaneous")
					.forGetter(Preset::miscellaneous),

			PresentationSettings.CODEC
					.optionalFieldOf("presentation")
					.xmap(
							optional -> optional.orElseGet(PresentationSettings::makeDefault),
							Optional::of
					)
					.forGetter(Preset::presentation)

	).apply(instance, Preset::new));

	public static final Codec<Holder<Preset>> CODEC =
			RegistryFileCodec.create(FTFRegistries.PRESET, DIRECT_CODEC, true);

	@Deprecated
	public static final ResourceKey<Preset> KEY =
			FTFRegistries.createKey(FTFRegistries.PRESET, "preset");

	public Preset copy() {
		return new Preset(
				this.world.copy(),
				this.surface.copy(),
				this.caves.copy(),
				this.climate.copy(),
				this.terrain.copy(),
				this.rivers.copy(),
				this.flow.copy(),
				this.island.copy(),
				this.filters.copy(),
				this.structures.copy(),
				this.miscellaneous.copy(),
				this.presentation.copy()
		);
	}

}