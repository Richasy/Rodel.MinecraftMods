package dev.richasy.terravista.upstream.world.worldgen.feature.chance;

import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile;
import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import dev.richasy.terravista.worldgen.compat.FeaturePlaceContext;

class ElevationChanceModifier extends RangeChanceModifier {
	public static final MapCodec<ElevationChanceModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Codec.FLOAT.fieldOf("from").forGetter((o) -> o.from),
		Codec.FLOAT.fieldOf("to").forGetter((o) -> o.to),
		Codec.BOOL.fieldOf("exclusive").forGetter((o) -> o.exclusive)
	).apply(instance, ElevationChanceModifier::new));
	
	public ElevationChanceModifier(float from, float to, boolean exclusive) {
		super(from, to, exclusive);
	}

	@Override
	public MapCodec<ElevationChanceModifier> codec() {
		return CODEC;
	}

    @Override
    protected float getValue(ChanceContext chanceCtx, FeaturePlaceContext<?> placeCtx) {
        BlockPos pos = placeCtx.origin();
        if ((Object) placeCtx.level().getLevel().getChunkSource().randomState() instanceof FTFRandomState ftfRandomState) {
            GeneratorContext generatorContext = ftfRandomState.generatorContext();
            if (generatorContext != null) {
                int x = pos.getX();
                int z = pos.getZ();
                int chunkX = SectionPos.blockToSectionCoord(x);
                int chunkZ = SectionPos.blockToSectionCoord(z);
                Tile.Chunk chunk = generatorContext.cache.provideAtChunk(chunkX, chunkZ).getChunkReader(chunkX, chunkZ);
                return generatorContext.generator.getHeightmap().levels().elevation(chunk.getCell(x, z).height);
            }
        }
        return 0.0F;
    }
}
