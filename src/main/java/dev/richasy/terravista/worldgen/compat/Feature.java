package dev.richasy.terravista.worldgen.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.TerraVista;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelWriter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.NoOpFeature;
import net.minecraft.world.level.levelgen.feature.RandomSelectorFeature;
import net.minecraft.world.level.levelgen.feature.SimpleBlockFeature;

/** Adapts the upstream configured-feature contract to the 26.3 feature interface. */
public abstract class Feature<C extends FeatureConfiguration> {
    private static final net.minecraft.world.level.levelgen.feature.Feature HELPERS = new NoOpFeature();
    private final MapCodec<Configured<C>> codec;

    public static final Feature<RandomFeatureConfiguration> RANDOM_SELECTOR = new Feature<>(RandomFeatureConfiguration.CODEC) {
        @Override
        public boolean place(FeaturePlaceContext<RandomFeatureConfiguration> context) {
            return configured(context.config()).place(context.level(), context.chunkGenerator(), context.random(), context.origin());
        }

        @Override
        public net.minecraft.world.level.levelgen.feature.Feature configured(RandomFeatureConfiguration configuration) {
            return new RandomSelectorFeature(configuration.features(), configuration.defaultFeature());
        }
    };
    public static final Feature<SimpleBlockConfiguration> SIMPLE_BLOCK = new Feature<>(SimpleBlockConfiguration.CODEC) {
        @Override
        public boolean place(FeaturePlaceContext<SimpleBlockConfiguration> context) {
            return configured(context.config()).place(context.level(), context.chunkGenerator(), context.random(), context.origin());
        }

        @Override
        public net.minecraft.world.level.levelgen.feature.Feature configured(SimpleBlockConfiguration configuration) {
            return new SimpleBlockFeature(configuration.toPlace());
        }
    };
    public static final Feature<RandomPatchConfiguration> RANDOM_PATCH = new Feature<>(RandomPatchConfiguration.CODEC) {
        @Override
        public boolean place(FeaturePlaceContext<RandomPatchConfiguration> context) {
            var configuration = context.config();
            var random = context.random();
            var pos = new BlockPos.MutableBlockPos();
            int placed = 0;
            for (int i = 0; i < configuration.tries(); i++) {
                pos.setWithOffset(context.origin(),
                        random.nextInt(configuration.xzSpread() + 1) - random.nextInt(configuration.xzSpread() + 1),
                        random.nextInt(configuration.ySpread() + 1) - random.nextInt(configuration.ySpread() + 1),
                        random.nextInt(configuration.xzSpread() + 1) - random.nextInt(configuration.xzSpread() + 1));
                if (configuration.feature().value().place(context.level(), context.chunkGenerator(), random, pos)) placed++;
            }
            return placed > 0;
        }
    };

    protected Feature(Codec<C> configuration) {
        codec = configuration.fieldOf("config").xmap(value -> new Configured<>(this, value), Configured::config);
    }

    public abstract boolean place(FeaturePlaceContext<C> context);

    public net.minecraft.world.level.levelgen.feature.Feature configured(C configuration) {
        return new Configured<>(this, configuration);
    }

    public boolean owns(net.minecraft.world.level.levelgen.feature.Feature feature) {
        return feature instanceof Configured<?> configured && configured.type() == this;
    }

    public void register(String name) {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, TerraVista.id(name), codec);
    }

    protected void setBlock(LevelWriter level, BlockPos pos, BlockState state) {
        HELPERS.setBlock(level, pos, state);
    }

    protected void safeSetBlock(WorldGenLevel level, BlockPos pos, BlockState state, Predicate<BlockState> predicate) {
        HELPERS.safeSetBlock(level, pos, state, predicate);
    }

    protected void markAboveForPostProcessing(WorldGenLevel level, BlockPos pos) {
        HELPERS.markAboveForPostProcessing(level, pos);
    }

    private record Configured<C extends FeatureConfiguration>(Feature<C> type, C config)
            implements net.minecraft.world.level.levelgen.feature.Feature {
        @Override
        public MapCodec<? extends net.minecraft.world.level.levelgen.feature.Feature> codec() {
            return type.codec;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos pos) {
            return type.place(new FeaturePlaceContext<>(level, generator, random, pos, config));
        }
    }
}
