package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.CaveSettings;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.generator.ConstantFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.GradientFunction;
import net.minecraft.world.level.levelgen.densityfunction.generator.NoiseFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

public final class UpstreamGraph implements DensityFunction {
    public static final MapCodec<UpstreamGraph> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            DensityFunction.CODEC.fieldOf("input").forGetter(UpstreamGraph::input),
            Preset.CODEC.fieldOf("preset").forGetter(UpstreamGraph::preset),
            RegistryOps.retrieveGetter(Registries.DENSITY_FUNCTION),
            RegistryOps.retrieveGetter(Registries.NOISE)
    ).apply(instance, UpstreamGraph::new));
    private final DensityFunction input;
    private final Holder<Preset> preset;
    private final HolderGetter<DensityFunction> functions;
    private final HolderGetter<NormalNoise> noises;
    private volatile DensityFunction adapted;

    public UpstreamGraph(DensityFunction input, Holder<Preset> preset, HolderGetter<DensityFunction> functions,
                         HolderGetter<NormalNoise> noises) {
        this.input = input;
        this.preset = preset;
        this.functions = functions;
        this.noises = noises;
    }

    public DensityFunction input() {
        return input;
    }

    public Holder<Preset> preset() {
        return preset;
    }

    private DensityFunction adapted() {
        DensityFunction result = adapted;
        if (result == null) {
            synchronized (this) {
                result = adapted;
                if (result == null) {
                    result = new Rewrite().rewrite(input);
                    adapted = result;
                }
            }
        }
        return result;
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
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

    private final class Rewrite implements DfRewriteRule {
        private final Map<DensityFunction, DensityFunction> seen = new IdentityHashMap<>();
        private final CaveSettings caves = preset.value().caves();
        private final int minY = -preset.value().world().properties.worldDepth;
        private final int maxY = preset.value().world().properties.worldHeight;
        private final DensityFunction height = field(UpstreamField.Field.HEIGHT);
        private final DensityFunction depth = DensityFunctions.cache(height.mul(1 / 128.0f)
                .add(DensityFunctions.yClampedGradient(minY, maxY, -minY / 128.0f, -maxY / 128.0f))
                .sub(0.00375f));

        private DensityFunction field(UpstreamField.Field field) {
            return DensityFunctions.cache(new UpstreamField(preset, field));
        }

        @Override
        public DensityFunction rewrite(DensityFunction node) {
            DensityFunction existing = seen.get(node);
            if (existing != null) return existing;
            DensityFunction result;
            if (node instanceof DensityFunctions.HolderHolder holder) {
                Identifier id = holder.function().unwrapKey().map(key -> key.identifier()).orElse(null);
                String path = id != null && id.getNamespace().equals("minecraft") ? id.getPath() : "";
                result = switch (path) {
                    case "overworld/final_density" -> finalDensity();
                    case "overworld/depth" -> depth;
                    case "overworld/offset" -> height.mul(1 / 128.0f).sub(1.00375f);
                    case "overworld/continents" -> field(UpstreamField.Field.CONTINENT);
                    case "overworld/erosion" -> field(UpstreamField.Field.EROSION);
                    case "overworld/ridges" -> field(UpstreamField.Field.WEIRDNESS);
                    case "overworld/base_3d_noise", "overworld/jaggedness" -> DensityFunctions.zero();
                    // Vanilla NoiseBasedAquifer adds +8 via adjustSurfaceLevel and expects a lower-bound
                    // surface estimate; offset by -10 to cover +8 plus coastal quart/smoothing slack.
                    case "overworld/preliminary_surface_level" -> field(UpstreamField.Field.SURFACE).sub(10);
                    case "overworld/chunk_surface_level" -> field(UpstreamField.Field.SURFACE);
                    case "overworld/caves/entrances" ->
                            probability(caves.entranceCaveProbability, rewrite(holder.function().value()));
                    case "overworld/caves/spaghetti_2d" ->
                            probability(caves.spaghettiCaveProbability, rewrite(holder.function().value()));
                    case "overworld/caves/noodle" -> caves.noodleCaveProbability == 0
                            ? DensityFunctions.constant(64) : noodle(holder.function().value());
                    default -> rewrite(holder.function().value());
                };
            } else if (node instanceof GradientFunction gradient && gradient.axis() == Direction.Axis.Y
                    && gradient.fromCoordinate() instanceof GradientFunction.Coordinate.Absolute from
                    && gradient.toCoordinate() instanceof GradientFunction.Coordinate.Absolute to) {
                if (from.coordinate() == 240 && to.coordinate() == 256
                        && gradient.fromValue() == 1 && gradient.toValue() == 0) {
                    // Upstream removes the vanilla 256-block terrain ceiling.
                    result = DensityFunctions.constant(1);
                } else if (from.coordinate() == -64 && to.coordinate() == -40
                        && gradient.fromValue() == 0 && gradient.toValue() == 1) {
                    result = DensityFunctions.gradient(gradient.axis(), gradient.tiling(), minY, minY + 24, 0, 1);
                } else if (from.coordinate() == -64 && to.coordinate() == 320
                        && gradient.fromValue() == 8 && gradient.toValue() == -40) {
                    result = DensityFunctions.gradient(gradient.axis(), gradient.tiling(), minY, maxY, minY / -8.0f, maxY / -8.0f);
                } else {
                    result = node;
                }
            } else if (node instanceof NoiseFunction noise && noise.noise().is(Noises.CAVE_CHEESE)) {
                result = probability(caves.cheeseCaveProbability, node);
            } else if (node instanceof NoiseFunction noise && noise.noise().is(Noises.SPAGHETTI_2D_ELEVATION)) {
                // The native graph multiplies this normalized elevation by eight.
                result = DensityFunctions.mappedNoise(noise.noise(), 1, 0, Math.floorDiv(minY, 8) / 8.0f, 1);
            } else if (node instanceof RangeChoiceFunction choice && referenceIs(choice.input(), "y")
                    && choice.minInclusive() == -60 && choice.maxExclusive() == 321) {
                result = DensityFunctions.rangeChoice(rewrite(choice.input()), minY + 4, maxY + 1,
                        rewrite(choice.whenInRange()), rewrite(choice.whenOutOfRange()));
            } else if (node instanceof RangeChoiceFunction choice
                    && referenceIs(choice.input(), "overworld/sloped_cheese")) {
                DensityFunction selected = caves.entranceCaveProbability == 0
                        ? rewrite(choice.input()) : rewrite(choice.whenInRange());
                result = DensityFunctions.rangeChoice(rewrite(choice.input()), choice.minInclusive(),
                        caves.cheeseCaveDepthOffset, selected, rewrite(choice.whenOutOfRange()));
            } else {
                result = node.rewriteChildren(this);
            }
            seen.put(node, result);
            return result;
        }

        private DensityFunction noodle(DensityFunction node) {
            if (node instanceof RangeChoiceFunction choice && choice.maxExclusive() == 0
                    && choice.whenInRange() instanceof ConstantFunction constant && constant.value() == 64) {
                return DensityFunctions.rangeChoice(rewrite(choice.input()), choice.minInclusive(),
                        1 - caves.noodleCaveProbability, rewrite(choice.whenInRange()), rewrite(choice.whenOutOfRange()));
            }
            return node.rewriteChildren(this);
        }

        private DensityFunction reference(String path) {
            return rewrite(new DensityFunctions.HolderHolder(functions.getOrThrow(
                    ResourceKey.create(Registries.DENSITY_FUNCTION, Identifier.withDefaultNamespace(path)))));
        }

        private DensityFunction finalDensity() {
            DensityFunction sloped = reference("overworld/sloped_cheese");
            DensityFunction entrances = reference("overworld/caves/entrances");
            DensityFunction surface = caves.entranceCaveProbability > 0
                    ? DensityFunctions.min(sloped, DensityFunctions.linearUpscale(entrances, 4, 8).mul(5)) : sloped;
            DensityFunction layer = DensityFunctions.noise(noises.getOrThrow(Noises.CAVE_LAYER), 8).square().mul(4);
            DensityFunction cheese = probability(caves.cheeseCaveProbability,
                    DensityFunctions.noise(noises.getOrThrow(Noises.CAVE_CHEESE), 2.0 / 3.0));
            // In entranceVersion >= 5, gently widen deep cheese caverns below Y=16 while keeping shallow crust unchanged.
            DensityFunction cheeseOffset = caves.entranceVersion >= 5 && caves.cheeseCaveProbability > 0
                    ? DensityFunctions.yClampedGradient(-16, 16, 0.235f, 0.27f)
                    : DensityFunctions.constant(0.27f);
            DensityFunction slopedCaves = cheese.add(cheeseOffset).clamp(-1, 1)
                    .add(sloped.mul(-0.64f).add(1.5f).clamp(0, 0.5f));
            DensityFunction underground = DensityFunctions.min(
                    DensityFunctions.min(layer.add(slopedCaves), entrances),
                    reference("overworld/caves/spaghetti_2d").add(reference("overworld/caves/spaghetti_roughness_function")));
            DensityFunction pillars = reference("overworld/caves/pillars");
            underground = DensityFunctions.max(underground,
                    DensityFunctions.rangeChoice(pillars, -1_000_000, 0.03f,
                            DensityFunctions.constant(-1_000_000), pillars));
            DensityFunction slide = DensityFunctions.lerp(
                    DensityFunctions.yClampedGradient(minY, minY + 24, 0, 1), 15 / 128.0f, underground);
            DensityFunction terrain = DensityFunctions.rangeChoice(sloped, -1_000_000, caves.cheeseCaveDepthOffset,
                    surface, DensityFunctions.linearUpscale(slide, 4, 8)).mul(0.64f).squeeze();
            DensityFunction result = DensityFunctions.min(terrain, reference("overworld/caves/noodle"));
            return preset.value().terrain().general.landscapeVersion == 1
                    ? new NaturalCaves(result, preset) : result;
        }
    }

    private static DensityFunction probability(float probability, DensityFunction input) {
        return probability == 0 ? DensityFunctions.constant(1) : input.add(1 - probability);
    }

    private static boolean referenceIs(DensityFunction input, String path) {
        return input instanceof DensityFunctions.HolderHolder holder
                && holder.function().unwrapKey().map(key ->
                key.identifier().equals(Identifier.withDefaultNamespace(path))).orElse(false);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof UpstreamGraph graph && graph.input.equals(input) && graph.preset.equals(preset);
    }

    @Override
    public int hashCode() {
        return Objects.hash(input, preset);
    }
}
