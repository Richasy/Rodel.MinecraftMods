package dev.richasy.terravista.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.richasy.terravista.terrain.TerrainProfile;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.generator.GradientFunction;

public final class TerrainGraph implements DensityFunction {
    public static final MapCodec<TerrainGraph> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            DensityFunction.CODEC.fieldOf("input").forGetter(TerrainGraph::input),
            TerrainField.PROFILE_CODEC.fieldOf("profile").forGetter(TerrainGraph::profile)
    ).apply(instance, TerrainGraph::new));

    private final DensityFunction input;
    private final TerrainProfile profile;
    private volatile DensityFunction adapted;

    public TerrainGraph(DensityFunction input, TerrainProfile profile) {
        this.input = Objects.requireNonNull(input);
        this.profile = Objects.requireNonNull(profile);
    }

    public DensityFunction input() {
        return input;
    }

    public TerrainProfile profile() {
        return profile;
    }

    private DensityFunction adapted() {
        DensityFunction result = adapted;
        if (result == null) {
            synchronized (this) {
                result = adapted;
                if (result == null) {
                    result = new TerrainRewrite().rewrite(input);
                    adapted = result;
                }
            }
        }
        return result;
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        // Expand before the native compiler inlines holders, while registry identity
        // is still available. No registry entries or original nodes are mutated.
        return rule.rewrite(adapted());
    }

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        return adapted().compileSampler(context);
    }

    @Override
    public Interval range() {
        return Interval.INFINITE;
    }

    @Override
    public int domainAxes() {
        return ALL_AXES;
    }

    @Override
    public MapCodec<? extends DensityFunction> codec() {
        return CODEC;
    }

    private final class TerrainRewrite implements DfRewriteRule {
        private final Map<DensityFunction, DensityFunction> rewritten = new IdentityHashMap<>();
        private final DensityFunction height = DensityFunctions.cache(new TerrainField(profile, TerrainField.Field.HEIGHT));
        private final DensityFunction depth = DensityFunctions.cache(
                height.mul(1 / 128.0f).add(DensityFunctions.yClampedGradient(-64, 320, 0.5f, -2.5f)));

        @Override
        public DensityFunction rewrite(DensityFunction function) {
            DensityFunction cached = rewritten.get(function);
            if (cached != null) {
                return cached;
            }
            DensityFunction result;
            if (function instanceof DensityFunctions.HolderHolder holder) {
                Identifier id = holder.function().unwrapKey().map(key -> key.identifier()).orElse(null);
                String path = id != null && id.getNamespace().equals("minecraft") ? id.getPath() : "";
                result = switch (path) {
                    case "overworld/sloped_cheese" -> slopedTerrain(holder.function().value());
                    case "overworld/depth" -> depth;
                    case "overworld/offset" -> height.mul(1 / 128.0f).sub(1);
                    case "overworld/factor" -> DensityFunctions.constant(5);
                    case "overworld/jaggedness" -> DensityFunctions.zero();
                    case "overworld/preliminary_surface_level", "overworld/chunk_surface_level" -> height;
                    default -> rewrite(holder.function().value());
                };
            } else if (function instanceof GradientFunction gradient
                    && gradient.axis() == Direction.Axis.Y
                    && gradient.fromCoordinate() instanceof GradientFunction.Coordinate.Absolute from
                    && gradient.toCoordinate() instanceof GradientFunction.Coordinate.Absolute to
                    && from.coordinate() == 240 && to.coordinate() == 256
                    && gradient.fromValue() == 1 && gradient.toValue() == 0) {
                result = DensityFunctions.gradient(gradient.axis(), gradient.tiling(), 296, 312, 1, 0);
            } else {
                result = function.rewriteChildren(this);
            }
            rewritten.put(function, result);
            return result;
        }

        private DensityFunction slopedTerrain(DensityFunction original) {
            DensityFunction detail = findReference(original, Identifier.withDefaultNamespace("overworld/base_3d_noise"),
                    Collections.newSetFromMap(new IdentityHashMap<>()));
            if (detail == null) {
                throw new IllegalStateException("TerraVista cannot adapt this sloped_cheese graph: base_3d_noise is missing. "
                        + "Another terrain datapack may have replaced Minecraft's terrain graph.");
            }
            return DensityFunctions.cache(depth.mul(5).quarterNegative().mul(4).add(detail.mul(0.35f)));
        }
    }

    private static DensityFunction findReference(DensityFunction function, Identifier id, Set<DensityFunction> seen) {
        if (!seen.add(function)) {
            return null;
        }
        if (function instanceof DensityFunctions.HolderHolder holder
                && holder.function().unwrapKey().map(key -> key.identifier().equals(id)).orElse(false)) {
            return function;
        }
        DensityFunction[] found = new DensityFunction[1];
        function.rewriteChildren(child -> {
            if (found[0] == null) {
                found[0] = findReference(child, id, seen);
            }
            return child;
        });
        return found[0];
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TerrainGraph graph && graph.profile == profile && graph.input.equals(input);
    }

    @Override
    public int hashCode() {
        return Objects.hash(input, profile);
    }
}
