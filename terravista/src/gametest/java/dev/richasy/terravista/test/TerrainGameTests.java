package dev.richasy.terravista.test;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.terrain.TerrainProfile;
import dev.richasy.terravista.terrain.landscape.CaveHabitat;
import dev.richasy.terravista.worldgen.TerrainField;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import dev.richasy.terravista.worldgen.full.UpstreamField;
import dev.richasy.terravista.worldgen.full.UpstreamHydrology;
import dev.richasy.terravista.worldgen.full.RiverFlowData;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.impl.attachment.AttachmentTypeImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TerrainGameTests {
    private static final Logger LOGGER = LoggerFactory.getLogger("TerraVistaTests");

    @GameTest(dimension = "minecraft:the_end", maxTicks = 400)
    public void structurePaletteSupportsParallelLookups(GameTestHelper helper) throws Exception {
        List<StructureTemplate.StructureBlockInfo> blocks = new ArrayList<>();
        for (int i = 0; i < 8192; i++) {
            var block = i == 0 ? Blocks.JIGSAW : (i & 1) == 0 ? Blocks.DIRT : Blocks.STONE;
            blocks.add(new StructureTemplate.StructureBlockInfo(
                    new BlockPos(i & 15, i >> 8, (i >> 4) & 15), block.defaultBlockState(),
                    i == 0 ? new CompoundTag() : null));
        }
        var constructor = StructureTemplate.Palette.class.getDeclaredConstructor(List.class);
        constructor.setAccessible(true);
        List<StructureTemplate.Palette> palettes = new ArrayList<>();
        for (int i = 0; i < 32; i++) palettes.add(constructor.newInstance(List.copyOf(blocks)));
        var executor = Executors.newFixedThreadPool(8);
        var start = new CyclicBarrier(8);
        try {
            var work = new ArrayList<java.util.concurrent.Future<?>>();
            for (int worker = 0; worker < 8; worker++) {
                int kind = worker % 3;
                work.add(executor.submit(() -> {
                    for (var palette : palettes) {
                        start.await(3, TimeUnit.SECONDS);
                        if (kind == 0) {
                            if (palette.jigsaws().size() != 1) throw new AssertionError("Jigsaw cache lost entries");
                        } else {
                            var block = kind == 1 ? Blocks.STONE : Blocks.DIRT;
                            int expected = kind == 1 ? 4096 : 4095;
                            var selected = palette.blocks(block);
                            if (selected.size() != expected || selected.stream().anyMatch(info -> !info.state().is(block))) {
                                throw new AssertionError("Palette cache returned another block type or incomplete data");
                            }
                            if (selected != palette.blocks(block)) throw new AssertionError("Palette cache was replaced concurrently");
                        }
                    }
                    return null;
                }));
            }
            for (var future : work) future.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 2400)
    public void fullPresetSamplersAndScopedFeatures(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var worldPresets = registries.lookupOrThrow(Registries.WORLD_PRESET);
        for (String name : new String[]{"perfect_world", "default", "modern_rivers", "community", "legacy", "vanillaish",
                "beautiful", "lite", "huge_biomes"}) {
            var world = worldPresets.getOrThrow(ResourceKey.create(Registries.WORLD_PRESET,
                    TerraVista.id(name.equals("perfect_world") ? name : "full_" + name))).value().overworld().orElseThrow();
            var generator = (NoiseBasedChunkGenerator) world.generator();
            var settings = generator.generatorSettings().value();
            var source = (FullBiomeSource) generator.getBiomeSource();
            Preset preset = source.preset().value();
            helper.assertTrue(world.type().value().minY() == -preset.world().properties.worldDepth,
                    "Original preset depth must be retained");
            helper.assertTrue(world.type().value().height() == preset.world().properties.worldHeight
                    + preset.world().properties.worldDepth, "Original preset height must be retained");
            var state = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), 18421, settings);
            var density = state.getSampler(settings.noiseRouter().finalDensity());
            for (int y : new int[]{-preset.world().properties.worldDepth + 4, 64, 280}) {
                helper.assertTrue(Float.isFinite(density.sampleValue(SamplerContext.EMPTY_UNCACHED, 17, y, -13)),
                        "Full density must compile and remain finite: " + name);
            }
            DensityVolume volume = new DensityVolume(3, 5, 3, 16, 0, -16, 4, 8, 4);
            DensityBuffer buffer = DensityBuffer.createUnpooled(volume.size());
            density.sampleVolume(SamplerContext.EMPTY_UNCACHED, buffer, volume);
            for (int index = 0; index < volume.size(); index++) {
                helper.assertTrue(Float.isFinite(buffer.get(index)), "Full volume density must remain finite: " + name);
            }
            var sampler = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
            NoiseBiomeResolver scalar = source.createResolver(sampler);
            NoiseBiomeResolver bulk = source.createResolverForChunk(sampler, -4, 0, -4, 4, 8, 4);
            for (int y : new int[]{0, 3, 7, 3, 0}) {
                for (int z = -4; z <= 0; z++) {
                    for (int x = -4; x <= 0; x++) {
                        helper.assertTrue(scalar.getNoiseBiome(x, y, z).equals(bulk.getNoiseBiome(x, y, z)),
                                "Cached, uncached and out-of-volume biome selection must agree: " + name);
                    }
                }
            }
            for (var biome : source.possibleBiomes()) {
                var original = biome.value().getGenerationSettings();
                var modified = generator.getBiomeGenerationSettings(biome);
                helper.assertTrue(biome.value().getGenerationSettings() == original,
                        "Full features must not mutate a vanilla biome");
                helper.assertTrue(modified != original, "Full generator must use its own feature settings");
                for (var step : modified.features()) {
                    for (var feature : step) helper.assertTrue(feature.isBound(), "Every full feature must be bound");
                }
            }
            net.minecraft.world.level.biome.FeatureSorter.buildFeaturesPerStep(
                    java.util.List.copyOf(source.possibleBiomes()),
                    biome -> generator.getBiomeGenerationSettings(biome).features(), true);
            LOGGER.info("Verified full preset {}: height {}, depth {}, biomes {}", name,
                    preset.world().properties.worldHeight, preset.world().properties.worldDepth, source.possibleBiomes().size());
        }
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:full", maxTicks = 2400)
    public void riverFlowPublicationAndDetachedChunkIsolation(GameTestHelper helper) {
        var level = helper.getLevel();
        Preset preset = Presets.modernDefaultWithRivers();
        preset.world().properties.worldHeight = 528;
        var context = GeneratorContext.makeCached(preset, PresetNoiseData.createLookup(preset), 0, 3, 2, false);
        var chunk = level.getChunk(6, 104);
        byte[] expected = new byte[256];
        int flowingWaterColumns = 0;
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        var tile = context.cache.provideAtChunk(chunk.getPos().x(), chunk.getPos().z());
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                var cell = tile.lookup(minX + x, minZ + z);
                if (cell.hasFlow) {
                    expected[(z << 4) | x] = cell.flowAngle;
                    if (UpstreamHydrology.isWater(cell)
                            && UpstreamHydrology.waterHeight(context, cell) > context.levels.scale(cell.height)) {
                        flowingWaterColumns++;
                    }
                }
            }
        }
        helper.assertTrue(flowingWaterColumns > 1,
                "The regression chunk must exercise multiple moving river columns; found " + flowingWaterColumns);
        AtomicInteger publications = new AtomicInteger();
        ((AttachmentTarget) chunk).onAttachedSet(RiverFlowData.TYPE).register((before, after) -> publications.incrementAndGet());
        UpstreamHydrology.buildSurface(chunk, level, context);
        helper.assertTrue(publications.get() == 1,
                "A complete river flow field must be published once; observed " + publications.get());
        var actual = RiverFlowData.get(chunk);
        helper.assertTrue(actual != null, "Completed river flow must be attached");
        helper.assertTrue(RiverFlowData.CODEC.encodeStart(JsonOps.INSTANCE, actual).getOrThrow().equals(
                RiverFlowData.CODEC.encodeStart(JsonOps.INSTANCE, new RiverFlowData(expected, preset.flow())).getOrThrow()),
                "The published flow field must include every column");

        var predicate = ((AttachmentTypeImpl<RiverFlowData>) RiverFlowData.TYPE).syncPredicate();
        helper.assertTrue(predicate.test((AttachmentTarget) chunk, null), "The live server chunk must remain synchronizable");
        var detached = new LevelChunk(level, chunk.getPos());
        helper.assertTrue(!predicate.test((AttachmentTarget) detached, null),
                "A detached LOD generation chunk must not send data for a different live chunk at the same position");
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:full", maxTicks = 2400)
    public void fullTerrainReachesBlockGeneration(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = level.getChunkSource().randomState();
        helper.assertTrue(((Object) state instanceof FTFRandomState full) && full.generatorContext() != null,
                "Test must enter the actual full upstream generator");
        for (int[] coordinate : new int[][]{{12, 12}, {13, 12}}) {
            ChunkAccess chunk = level.getChunk(coordinate[0], coordinate[1]);
            int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, 8, 8);
            helper.assertTrue(top > level.getMinY() + 32 && top < level.getMaxY(),
                    "Full terrain must generate a nonempty, unclipped column");
            helper.assertTrue(chunk.getBlockState(new BlockPos(coordinate[0] * 16 + 8, level.getMinY(),
                    coordinate[1] * 16 + 8)).is(Blocks.BEDROCK), "Full terrain must retain bottom bedrock");
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void presetsAndSamplerContracts(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var presets = registries.lookupOrThrow(Registries.WORLD_PRESET);
        var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS);
        NoiseGeneratorSettings vanilla = settings.getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
        DensityFunction originalDensity = vanilla.noiseRouter().finalDensity();

        for (TerrainProfile profile : TerrainProfile.values()) {
            var preset = presets.getOrThrow(ResourceKey.create(Registries.WORLD_PRESET, TerraVista.id(profile.id))).value();
            var dimensions = preset.createWorldDimensions().dimensions();
            var generator = (NoiseBasedChunkGenerator) dimensions.get(LevelStem.OVERWORLD).generator();
            NoiseGeneratorSettings actual = generator.generatorSettings().value();
            helper.assertTrue(actual.materialRule().equals(vanilla.materialRule()), "Native material rules must be retained");
            helper.assertTrue(actual.noiseSettings().equals(vanilla.noiseSettings()), "Native height range must be retained");
            helper.assertTrue(actual.noiseRouter().temperature().equals(vanilla.noiseRouter().temperature()),
                    "Native temperature must be retained");
            helper.assertTrue(actual.noiseRouter().vegetation().equals(vanilla.noiseRouter().vegetation()),
                    "Native moisture must be retained");
            helper.assertTrue(((NoiseBasedChunkGenerator) dimensions.get(LevelStem.NETHER).generator()).stable(NoiseGeneratorSettings.NETHER),
                    "Nether generator must remain native");
            helper.assertTrue(((NoiseBasedChunkGenerator) dimensions.get(LevelStem.END).generator()).stable(NoiseGeneratorSettings.END),
                    "End generator must remain native");

            var ops = RegistryOps.create(JsonOps.INSTANCE, registries);
            var encoded = NoiseGeneratorSettings.DIRECT_CODEC.encodeStart(ops, actual).getOrThrow();
            var decoded = NoiseGeneratorSettings.DIRECT_CODEC.parse(ops, encoded).getOrThrow();
            var noiseRegistry = registries.lookupOrThrow(Registries.NOISE);
            RandomState first = RandomState.createForTesting(noiseRegistry, 912345, actual);
            RandomState reloaded = RandomState.createForTesting(noiseRegistry, 912345, decoded);
            DensitySampler density = first.getSampler(actual.noiseRouter().finalDensity());
            DensitySampler densityReloaded = reloaded.getSampler(decoded.noiseRouter().finalDensity());
            for (int y : new int[]{-60, -8, 63, 128, 300, 319}) {
                float value = density.sampleValue(SamplerContext.EMPTY_UNCACHED, 2048, y, 2048);
                helper.assertTrue(Float.isFinite(value), "Final density must remain finite");
                helper.assertTrue(value == densityReloaded.sampleValue(SamplerContext.EMPTY_UNCACHED, 2048, y, 2048),
                        "Codec reload must preserve terrain exactly");
            }
            for (TerrainField.Field field : TerrainField.Field.values()) {
                DensitySampler sampler = first.getSampler(new TerrainField(profile, field));
                DensityVolume volume = new DensityVolume(3, 5, 4, -128, -32, 127, 4, 16, 4);
                DensityBuffer buffer = DensityBuffer.createUnpooled(volume.size());
                sampler.sampleVolume(SamplerContext.EMPTY_UNCACHED, buffer, volume);
                for (int z = 0; z < volume.sizeZ(); z++) {
                    for (int x = 0; x < volume.sizeX(); x++) {
                        for (int y = 0; y < volume.sizeY(); y++) {
                            float scalar = sampler.sampleValue(SamplerContext.EMPTY_UNCACHED,
                                    volume.blockX(x), volume.blockY(y), volume.blockZ(z));
                            helper.assertTrue(scalar == buffer.get(volume.indexUnchecked(x, y, z)),
                                    "Bulk/scalar density mismatch: " + field);
                        }
                    }
                }
            }
            verifyBiomeDefinitions(helper, generator);
        }
        helper.assertTrue(vanilla.noiseRouter().finalDensity() == originalDensity, "Native worldgen must not be mutated");
        var normal = presets.getOrThrow(ResourceKey.create(Registries.WORLD_PRESET,
                Identifier.withDefaultNamespace("normal"))).value();
        helper.assertTrue(((NoiseBasedChunkGenerator) normal.overworld().orElseThrow().generator()).stable(NoiseGeneratorSettings.OVERWORLD),
                "Installing the mod must not replace normal worlds");
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:standard", maxTicks = 1200)
    public void standardChunksAndDiskReload(GameTestHelper helper) throws Exception {
        verifyChunks(helper, "standard");
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void perfectWorldChunksAndDiskReload(GameTestHelper helper) throws Exception {
        var presets = helper.getLevel().registryAccess().lookupOrThrow(Registries.WORLD_PRESET);
        var menu = presets.getOrThrow(net.minecraft.tags.TagKey.create(Registries.WORLD_PRESET,
                Identifier.withDefaultNamespace("normal")));
        var entries = menu.stream().map(holder -> holder.unwrapKey().orElseThrow().identifier())
                .filter(id -> id.getNamespace().equals(TerraVista.MOD_ID)).toList();
        helper.assertTrue(entries.equals(List.of(TerraVista.id("perfect_world"))),
                "Perfect World must be the only TerraVista new-world menu entry: " + entries);
        verifyChunks(helper, "perfect_world");
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void perfectWorldSurfaceLavaPolicy(GameTestHelper helper) {
        var presets = helper.getLevel().registryAccess().lookupOrThrow(Registries.WORLD_PRESET);
        var world = presets.getOrThrow(ResourceKey.create(Registries.WORLD_PRESET,
                TerraVista.id("perfect_world"))).value().overworld().orElseThrow();
        var generator = (NoiseBasedChunkGenerator) world.generator();
        int surfacePools = 0;
        int undergroundPools = 0;
        for (var biome : generator.getBiomeSource().possibleBiomes()) {
            var original = biome.value().getGenerationSettings();
            var configured = generator.getBiomeGenerationSettings(biome);
            var before = original.features().stream().flatMap(step -> step.stream()).toList();
            var after = configured.features().stream().flatMap(step -> step.stream()).toList();
            if (before.stream().anyMatch(feature -> feature.is(MiscOverworldPlacements.LAKE_LAVA_SURFACE))) {
                surfacePools++;
            }
            helper.assertTrue(after.stream().noneMatch(feature -> feature.is(MiscOverworldPlacements.LAKE_LAVA_SURFACE)),
                    "Perfect World must not place random surface lava pools");
            for (var underground : List.of(MiscOverworldPlacements.LAKE_LAVA_UNDERGROUND,
                    MiscOverworldPlacements.SPRING_LAVA, MiscOverworldPlacements.SPRING_LAVA_FROZEN)) {
                if (before.stream().anyMatch(feature -> feature.is(underground))) {
                    undergroundPools++;
                    helper.assertTrue(after.stream().anyMatch(feature -> feature.is(underground)),
                            "Surface lava policy must preserve underground feature " + underground);
                }
            }
            helper.assertTrue(biome.value().getGenerationSettings() == original,
                    "Surface lava policy must not modify shared vanilla biome settings");
        }
        helper.assertTrue(surfacePools > 0 && undergroundPools > 0,
                "The regression must exercise actual surface and underground lava features");
        var restored = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, Preset.DIRECT_CODEC
                .encodeStart(JsonOps.INSTANCE, ((FullBiomeSource) generator.getBiomeSource()).preset().value().copy())
                .getOrThrow()).getOrThrow();
        helper.assertTrue(!restored.miscellaneous().surfaceLavaLakes,
                "Surface lava policy must survive editor copies and exported presets");
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void perfectWorldKeepsNativeForestFeatures(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var world = registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(
                ResourceKey.create(Registries.WORLD_PRESET, TerraVista.id("perfect_world")))
                .value().overworld().orElseThrow();
        var generator = (NoiseBasedChunkGenerator) world.generator();
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        for (var key : List.of(net.minecraft.world.level.biome.Biomes.FOREST,
                net.minecraft.world.level.biome.Biomes.JUNGLE, net.minecraft.world.level.biome.Biomes.TAIGA)) {
            var biome = biomes.getOrThrow(key);
            var original = biome.value().getGenerationSettings();
            var trees = original.features().stream().flatMap(step -> step.stream()).filter(feature ->
                    feature.unwrapKey().map(id -> id.identifier().getNamespace().equals("minecraft")
                            && id.identifier().getPath().startsWith("trees_")).orElse(false)).toList();
            var configured = generator.getBiomeGenerationSettings(biome).features().stream()
                    .flatMap(step -> step.stream()).toList();
            helper.assertTrue(!trees.isEmpty(), "Exercise actual native trees for " + key);
            helper.assertTrue(configured.containsAll(trees),
                    "Perfect World must retain native forest canopies instead of replacing them with sparse templates: " + key);
            helper.assertTrue(biome.value().getGenerationSettings() == original,
                    "Native forest policy must not mutate shared biome settings");
        }
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void visibleCaveMoundsHaveRealWalkwaysAndOccasionalMineRemnants(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = level.getChunkSource().randomState();
        var context = ((FTFRandomState) (Object) state).generatorContext();
        var landscape = (dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape)
                context.generator.getHeightmap().terrain();
        var mouths = landscape.mouthsNear(0, 0, 4096);
        var natural = mouths.stream().filter(mouth -> !mouth.ruins()).findFirst().orElseThrow();
        var ruined = mouths.stream().filter(mouth -> mouth.ruins()).findFirst().orElseThrow();
        int checked = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (var raw : List.of(natural, ruined)) {
            int bx = (int) Math.floor(raw.x()), bz = (int) Math.floor(raw.z());
            var mouth = dev.richasy.terravista.worldgen.nature.CaveMouthFeature.resolve(context, raw);
            for (int cz = (bz - 14) >> 4; cz <= (bz + 14) >> 4; cz++) {
                for (int cx = (bx - 14) >> 4; cx <= (bx + 14) >> 4; cx++) level.getChunk(cx, cz);
            }
            int clear = 0, solidFloor = 0;
            int previousFloor = Integer.MIN_VALUE;
            var blocked = new ArrayList<String>();
            var missingFloor = new ArrayList<String>();
            for (int step = -16; step <= 7; step++) {
                int x = Math.round(mouth.x() + mouth.dx() * step), z = Math.round(mouth.z() + mouth.dz() * step);
                int floorY = mouth.floor(mouth.forward(x, z));
                boolean standable = false;
                for (int candidate = floorY + 1; candidate >= floorY - 5; candidate--) {
                    if (previousFloor != Integer.MIN_VALUE && Math.abs(previousFloor - candidate) > 1) continue;
                    var footing = level.getBlockState(pos.set(x, candidate, z));
                    var shape = footing.getCollisionShape(level, pos);
                    if (shape.isEmpty() || shape.max(net.minecraft.core.Direction.Axis.Y) < 0.99
                            || !footing.getFluidState().isEmpty()) continue;
                    boolean open = true;
                    for (int h = 1; h <= 3; h++) {
                        var body = level.getBlockState(pos.set(x, candidate + h, z));
                        var collision = body.getCollisionShape(level, pos);
                        boolean snow = h == 1 && body.is(Blocks.SNOW)
                                && collision.max(net.minecraft.core.Direction.Axis.Y) <= 0.6;
                        if (!body.getFluidState().isEmpty() || !collision.isEmpty() && !snow) open = false;
                    }
                    if (open) { floorY = candidate; standable = true; break; }
                }
                var profile = new ArrayList<String>();
                if (!standable) {
                    for (int sy = floorY - 5; sy <= floorY + 4; sy++) {
                        profile.add(sy + "=" + level.getBlockState(pos.set(x, sy, z)));
                    }
                }
                helper.assertTrue(standable, "The actual draped entrance must contain a connected, full-footing three-block passage at step "
                        + step + " near " + new BlockPos(x, floorY, z) + " after floor " + previousFloor
                        + " mouth=" + mouth + " profile=" + profile);
                var floor = level.getBlockState(pos.set(x, floorY, z));
                if (!floor.getCollisionShape(level, pos).isEmpty() && floor.getFluidState().isEmpty()) solidFloor++;
                else missingFloor.add("step=" + step + " " + pos.immutable() + "=" + floor
                        + " below=" + level.getBlockState(pos.below()));
                helper.assertTrue(previousFloor == Integer.MIN_VALUE || Math.abs(previousFloor - floorY) <= 1,
                        "A draped approach must stay step-walkable, not become a floating causeway or shaft");
                previousFloor = floorY;
                for (int h = 1; h <= 3; h++) {
                    var block = level.getBlockState(pos.set(x, floorY + h, z));
                    boolean thinSnow = h == 1 && block.is(Blocks.SNOW)
                            && block.getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y) <= 0.6;
                    if (!(block.getCollisionShape(level, pos).isEmpty() || thinSnow)) {
                        blocked.add(pos.immutable() + "=" + block);
                    }
                    helper.assertTrue(block.getFluidState().isEmpty(), "A marked dry entrance must not be flooded");
                    clear++;
                }
            }
            int crown = 0, face = 0, covered = 0, timber = 0, rails = 0, weatheredGround = 0;
            for (int z = bz - 10; z <= bz + 10; z++) {
                for (int x = bx - 10; x <= bx + 10; x++) {
                    var ground = context.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                    int height = context.levels.scale(ground.height);
                    if (Math.abs(mouth.side(x, z)) >= 2.1f && mouth.erosion(x, z) > 0.3f) {
                        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                        var soil = level.getBlockState(pos.set(x, top, z));
                        if (soil.is(Blocks.COARSE_DIRT) || soil.is(Blocks.GRAVEL)) weatheredGround++;
                    }
                    for (int y = mouth.floor(0); y <= mouth.y() + 8; y++) {
                        var block = level.getBlockState(pos.set(x, y, z));
                        if (block.is(Blocks.STRIPPED_SPRUCE_LOG) || block.is(Blocks.SPRUCE_LOG)) timber++;
                        if (block.is(Blocks.RAIL)) rails++;
                        boolean stone = block.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || block.is(Blocks.MOSSY_COBBLESTONE);
                        if (y > height + 1 && stone) crown++;
                        if (mouth.bedded() && mouth.rock(x, y, z) && stone) {
                            if (Math.abs(mouth.side(x, z)) < 1.5 && mouth.forward(x, z) >= 1
                                    && y > mouth.floor(mouth.forward(x,z)) + 2 && level.getBlockState(pos.below()).isAir()) covered++;
                            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                                if (level.getBlockState(pos.relative(dir)).isAir()) { face++; break; }
                            }
                        }
                    }
                }
            }
            LOGGER.info("Cave evidence {} crown={} exposedBedding={} coveredOpening={} worn={} timber={} rails={}",
                    mouth, crown, face, covered, weatheredGround, timber, rails);
            helper.assertTrue(mouth.bedded() ? face > 12 && covered >= 2 : crown > 12,
                    "Require an exposed bed and a real overhang above the aperture, not a mound above a numerical height");
            if (mouth.ruins()) helper.assertTrue(timber > 4 && rails > 0,
                    "Occasional mine remnants must really generate without blocking the entrance");
            LOGGER.info("Verified native cave mouth ruins={} at {} clear={} floor={} crown={} timber={} rails={} weatheredGround={}",
                    mouth.ruins(), mouth, clear, solidFloor, crown, timber, rails, weatheredGround);
            helper.assertTrue(weatheredGround > 8, "An old mine mouth needs actual surrounding weathering and talus, not a model sitting on grass");
            helper.assertTrue(solidFloor >= 22 && clear == 72, "The visible entrance must have a walkable approach: "
                    + mouth + " solidFloor=" + solidFloor + " crown=" + crown + " blockers=" + blocked + " missingFloor=" + missingFloor);
            helper.assertTrue(blocked.isEmpty(), "A marked cave must have a real unblocked entrance: " + mouth
                    + " crown=" + crown + " blockers=" + blocked);
            checked++;
        }
        helper.assertTrue(checked == 2, "Exercise both natural outcrop and ruined entrance");
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void naturalRiverSectionsPublishTheirActualVariableCurrents(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = level.getChunkSource().randomState();
        var context = ((FTFRandomState) (Object) state).generatorContext();
        helper.assertTrue(context.preset.rivers().morphologyVersion == 1,
                "Exercise persisted natural river sections rather than the alpha.9 uniform profile");
        var sites = new java.util.LinkedHashMap<Integer, BlockPos>();
        // The fastest reaches can fall between coarse drainage nodes, especially below revised spillways.
        for (int z = -3072; z <= 3072 && sites.size() < 4; z += 32) {
            for (int x = -3072; x <= 3072 && sites.size() < 4; x += 32) {
                var cell = context.climateCell(x, z);
                if (!cell.terrain.isRiver() || !cell.hasFlow || cell.height >= cell.riverWaterLevel) continue;
                sites.putIfAbsent((cell.flowAngle & 255) >> 5, new BlockPos(x, 0, z));
            }
        }
        helper.assertTrue(sites.size() >= 4, "Generated rivers must exercise distinct real encoded currents");
        int actualWater = 0, actualCurrents = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (var site : sites.values()) {
            var chunk = level.getChunk(site.getX() >> 4, site.getZ() >> 4);
            var field = RiverFlowData.get(chunk);
            helper.assertTrue(field != null, "Native generation must persist the actual new flow field");
            var tile = context.cache.provideAtChunk(site.getX() >> 4, site.getZ() >> 4);
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int bx = chunk.getPos().getMinBlockX() + x, bz = chunk.getPos().getMinBlockZ() + z;
                    var cell = tile.lookup(bx, bz);
                    helper.assertTrue(field.strength(x, z) == ((cell.flowAngle & 255) >> 5) / 7f,
                            "Published boat/particle current must match the generated cross section");
                    if (!cell.hasFlow || !cell.terrain.isRiver()) continue;
                    actualCurrents++;
                    int waterY = UpstreamHydrology.waterHeight(context, cell);
                    if (waterY <= context.levels.scale(cell.height)) continue;
                    var block = chunk.getBlockState(pos.set(bx, waterY, bz));
                    if (block.is(Blocks.WATER) || block.is(Blocks.ICE)) actualWater++;
                }
            }
        }
        helper.assertTrue(actualWater > 16 && actualCurrents > 16,
                "Variable currents must correspond to generated moving-water columns, not just numerical labels");
        LOGGER.info("Verified natural river native currents={} actualWater={} sites={}", actualCurrents, actualWater, sites);
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void naturalWorldEcosystemsAndMaterials(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = level.getChunkSource().randomState();
        var context = ((FTFRandomState) (Object) state).generatorContext();
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        var source = (FullBiomeSource) generator.getBiomeSource();
        helper.assertTrue(source.preset().value().terrain().general.ecosystemVersion == 1,
                "Exercise the persisted natural-world version");
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        for (var key : dev.richasy.terravista.worldgen.nature.NaturalBiomes.ALL) {
            helper.assertTrue(source.possibleBiomes().contains(biomes.getOrThrow(key)),
                    "Every reachable ecosystem must be declared to native generation");
        }
        var climate = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        var resolver = source.createResolver(climate);
        var originalResolver = source.input().createResolver(climate);
        var found = new java.util.LinkedHashMap<String, BlockPos>();
        BlockPos carbonate = null;
        int waterColumns = 0, preservedOpenColumns = 0, originalOpenColumns = 0;
        for (int z = -1536; z <= 1536; z += 128) {
            for (int x = -1536; x <= 1536; x += 128) {
                var cell = context.climateCell(x, z);
                int y = (context.levels.scale(cell.height) + 4) >> 2;
                var biome = resolver.getNoiseBiome(x >> 2, y, z >> 2);
                var originalBiome = originalResolver.getNoiseBiome(x >> 2, y, z >> 2);
                boolean open = originalBiome.is(net.minecraft.world.level.biome.Biomes.PLAINS)
                        || originalBiome.is(net.minecraft.world.level.biome.Biomes.SUNFLOWER_PLAINS)
                        || originalBiome.is(net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS);
                if (open && !cell.terrain.isRiver() && !cell.terrain.isLake()
                        && !cell.terrain.isDeepOcean() && !cell.terrain.isShallowOcean()) {
                    originalOpenColumns++;
                    if (source.preset().value().climate().ecotoneVersion == 0) {
                        helper.assertTrue(biome.equals(originalBiome),
                                "Legacy ecology must retain its original survival-grassland policy");
                    }
                    var path = biome.unwrapKey().orElseThrow().identifier().getPath();
                    if (biome.equals(originalBiome) || path.contains("meadow") || path.contains("clearing")
                            || path.equals("golden_savanna") || path.equals("clover_prairie")
                            || path.equals("semiarid_steppe") || path.equals("coastal_heath")
                            || path.equals("subalpine_heath") || path.equals("glacial_tundra")
                            || path.equals("blooming_desert") || path.equals("karst_tableland")
                            || path.equals("highland_steppe_plateau") || path.equals("painted_mesa")) {
                        preservedOpenColumns++;
                    }
                }
                var id = biome.unwrapKey().orElseThrow().identifier();
                if (id.getNamespace().equals(TerraVista.MOD_ID)) {
                    found.putIfAbsent(id.getPath(), new BlockPos(x, y * 4, z));
                    var bulk = source.createResolverForChunk(climate, x >> 2, y, z >> 2, 1, 2, 1);
                    helper.assertTrue(biome.equals(bulk.getNoiseBiome(x >> 2, y, z >> 2)),
                            "Actual ecological selection must agree in scalar and cached chunk paths");
                }
                if (cell.terrain.isRiver() || cell.terrain.isLake()) {
                    boolean expectedWater = cell.terrain.isLake()
                            ? (id.getPath().endsWith("_lake") || id.getPath().equals("glacial_tarn"))
                            : id.getPath().endsWith("_river");
                    helper.assertTrue(id.getNamespace().equals(TerraVista.MOD_ID)
                                    && expectedWater,
                            "Real elevated water bodies must receive their own climate-aware ecology: " + id);
                    waterColumns++;
                }
                if (carbonate == null && cell.natural != null && !cell.natural.volcanic()
                        && cell.natural.carbonate() > 0.88f && context.levels.scale(cell.height) > 105) {
                    carbonate = new BlockPos(x, context.levels.scale(cell.height) - 24, z);
                }
            }
        }
        helper.assertTrue(found.size() >= 4 && waterColumns > 0 && carbonate != null && preservedOpenColumns > 0,
                "New ecosystems and actual carbonate terrain must be spatially reachable: " + found.keySet());
        helper.assertTrue(preservedOpenColumns >= originalOpenColumns * 0.35,
                "Local woodland variation must not forest all former survival grasslands");
        int verified = 0;
        for (var entry : found.entrySet()) {
            BlockPos pos = entry.getValue();
            var chunk = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
            helper.assertTrue(chunk.getBiome(pos.getX(), pos.getY(), pos.getZ())
                            .is(ResourceKey.create(Registries.BIOME, TerraVista.id(entry.getKey()))),
                    "Actual generated chunk must retain its selected ecosystem");
            if (++verified >= 3) break;
        }
        var chunk = level.getChunk(carbonate.getX() >> 4, carbonate.getZ() >> 4);
        int limestone = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int y = Math.max(1, carbonate.getY() - 24); y < carbonate.getY() + 8; y++) {
            if (chunk.getBlockState(pos.set(carbonate.getX(), y, carbonate.getZ()))
                    .is(dev.richasy.terravista.worldgen.nature.NaturalBlocks.LIMESTONE)) limestone++;
        }
        helper.assertTrue(limestone > 4, "Karst potential must correspond to actual limestone, not only a biome label");
        int silt = 0, waterSites = 0;
        for (var entry : found.entrySet()) {
            if (entry.getKey().startsWith("cold_")
                    || !(entry.getKey().endsWith("_lake") || entry.getKey().endsWith("_river"))) continue;
            var site = entry.getValue();
            var waterChunk = level.getChunk(site.getX() >> 4, site.getZ() >> 4);
            for (int dz = 0; dz < 16; dz++) {
                for (int dx = 0; dx < 16; dx++) {
                    int x = waterChunk.getPos().getMinBlockX() + dx, z = waterChunk.getPos().getMinBlockZ() + dz;
                    var cell = context.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                    int surface = context.levels.scale(cell.height);
                    for (int y = surface - 3; y <= surface; y++) {
                        if (waterChunk.getBlockState(pos.set(x, y, z))
                                .is(dev.richasy.terravista.worldgen.nature.NaturalBlocks.ALLUVIAL_SILT)) silt++;
                    }
                }
            }
            if (++waterSites >= 3) break;
        }
        helper.assertTrue(silt > 0, "New sediment must actually survive native decoration on elevated water beds");
        var oreStone = net.minecraft.tags.TagKey.create(Registries.BLOCK,
                Identifier.withDefaultNamespace("stone_ore_replaceables"));
        for (var block : List.of(dev.richasy.terravista.worldgen.nature.NaturalBlocks.LIMESTONE,
                dev.richasy.terravista.worldgen.nature.NaturalBlocks.WEATHERED_LIMESTONE)) {
            helper.assertTrue(block.defaultBlockState().is(oreStone), "New carbonate stone must retain normal ore placement");
            var item = block.asItem().getDefaultInstance();
            helper.assertTrue(item.is(net.minecraft.tags.ItemTags.STONE_TOOL_MATERIALS)
                    && item.is(net.minecraft.tags.ItemTags.STONE_CRAFTING_MATERIALS)
                    && block.defaultBlockState().requiresCorrectToolForDrops(),
                    "Stone exposed in a new outcrop must support the stone pickaxe and furnace without bypassing the first pickaxe");
        }
        for (String id : List.of("limestone", "weathered_limestone", "alluvial_silt", "peat")) {
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(TerraVista.id(id));
            helper.assertTrue(block.getLootTable().orElseThrow().identifier().equals(TerraVista.id("blocks/" + id)),
                    "Natural blocks must drop their own obtainable items, not inherited vanilla loot");
            var drops = net.minecraft.world.level.block.Block.getDrops(block.defaultBlockState(), level, BlockPos.ZERO, null, null,
                    net.minecraft.world.item.Items.NETHERITE_PICKAXE.getDefaultInstance());
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(block.asItem())),
                    "Mining must resolve a loaded loot table and yield the new block's actual item: " + id);
        }
        var saved = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, source.preset().value()).getOrThrow().getAsJsonObject();
        saved.getAsJsonObject("terrain").getAsJsonObject("general").remove("ecosystemVersion");
        helper.assertTrue(Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()
                        .terrain().general.ecosystemVersion == 0,
                "Old complete preset JSON must not opt in to new ecosystem generation");
        LOGGER.info("Verified natural world ecosystems={} waterColumns={} actualLimestone={} at {} actualSilt={} preservedOpenColumns={}",
                found, waterColumns, limestone, carbonate, silt, preservedOpenColumns);
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void livingRegionSupportsResidentsAndConnectedHabitats(GameTestHelper helper) {
        var level=helper.getLevel();
        var state=level.getChunkSource().randomState();
        var c=((FTFRandomState)(Object)state).generatorContext();
        var old=dev.richasy.terravista.worldgen.full.UpstreamSpawnFinder.findNaturalStart(state,c);
        long tilesBeforeSurvey=c.cache.generatedTiles();
        var choice=dev.richasy.terravista.worldgen.full.LivingStart.choose(level,c,old);
        // With structure generation off there is no native village start to verify: the entire survey is surface-only.
        if(!level.structureManager().shouldGenerateStructures())
            helper.assertTrue(c.cache.generatedTiles()==tilesBeforeSurvey,
                    "Ranking regional homes must not generate erosion tiles at distant biome samples");
        var home=choice.ground();
        var landscape=(dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape)c.generator.getHeightmap().terrain();
        var sites=landscape.mainlandRegions(home.getX(),home.getZ());
        helper.assertTrue(choice.site()!=null && sites.size()>1,"The first home and at least one remote living region must exist: "+old+" sites="+sites);
        var remote=sites.stream().filter(s->Math.hypot(s.x()-choice.site().x(),s.z()-choice.site().z())>1500
                && c.climateCell(s.x(),s.z()).regionWeight>0.6f).findFirst().orElseThrow();
        if(level.structureManager().shouldGenerateStructures()) {
            var p=choice.resident();
            helper.assertTrue(p!=null,"Test seed must resolve an inhabited native village, not a prospective biome: "+choice);
            var people=generatedVillagers(level,p);
            helper.assertTrue(people.stream().anyMatch(v->v.distSqr(p)<48*48),"Actual generated healthy villagers near "+p);
            LOGGER.info("LIVING RESIDENT seed={} villagers={} position={} spawnDistance={}",level.getSeed(),people.size(),
                    people.getFirst(),Math.round(Math.hypot(home.getX()-p.getX(),home.getZ()-p.getZ())));
        } else helper.assertTrue(choice.resident()==null,"Structures off must not inject any village");
        var dry=net.minecraft.server.level.PlayerSpawnFinder.getSpawnPosInChunk(level,net.minecraft.world.level.ChunkPos.containing(home));
        helper.assertTrue(dry!=null && level.getFluidState(dry.below()).isEmpty(),"The actual starting chunk must admit a dry native spawn");
        var biomes=new java.util.TreeSet<String>();
        boolean wood=false, meadow=false;
        for(int dz=-2;dz<=2;dz++)for(int dx=-2;dx<=2;dx++) {
            int x=home.getX()+dx*112, z=home.getZ()+dz*112;
            var chunk=level.getChunk(x>>4,z>>4);
            int y=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15);
            var b=chunk.getBiome(x,y+4,z);
            biomes.add(b.unwrapKey().orElseThrow().identifier().toString());
            wood |= b.is(net.minecraft.tags.BiomeTags.IS_FOREST)||b.is(net.minecraft.tags.BiomeTags.IS_TAIGA)||b.is(net.minecraft.tags.BiomeTags.IS_JUNGLE);
            meadow |= b.is(net.minecraft.tags.BiomeTags.HAS_VILLAGE_PLAINS)||b.is(net.minecraft.tags.BiomeTags.HAS_VILLAGE_SAVANNA)
                    ||b.is(net.minecraft.tags.BiomeTags.HAS_VILLAGE_SNOWY);
        }
        LOGGER.info("LIVING REGION seed={} old={} chosen={} dry={} kind={} sites={} remote={} remoteKind={} actualBiomes={} residentTemplate={}",
                level.getSeed(),old,home,dry,choice.site().kind(),sites.size(),List.of(remote.x(),remote.z()),remote.kind(),biomes,choice.resident());
        helper.assertTrue(wood && meadow && biomes.size()>=3,"Multiple ecosystems including woods and open ground: "+biomes);
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void livingLakeKeepsAnOpenWaterCircuit(GameTestHelper helper) {
        var level=helper.getLevel();
        if(level.getSeed()!=18421){helper.succeed();return;}
        var state=level.getChunkSource().randomState();
        var c=((FTFRandomState)(Object)state).generatorContext();
        var fallback=dev.richasy.terravista.worldgen.full.UpstreamSpawnFinder.findNaturalStart(state,c);
        var home=dev.richasy.terravista.worldgen.full.LivingStart.choose(level,c,fallback);
        var data=level.getServer().getWorldData().overworldData();var previous=data.getRespawnData();
        try {
            dev.richasy.terravista.test.mixin.TestInitialSpawnAccess.select(level,data,false,false,
                    net.minecraft.server.level.progress.LoggingLevelLoadListener.forDedicatedServer());
            var actual=data.getRespawnData().pos();
            helper.assertTrue(home.site()!=null && Math.hypot(actual.getX()-home.ground().getX(),actual.getZ()-home.ground().getZ())<=120,
                    "Minecraft setInitialSpawn must use the regional home, not just the generator origin: "+actual+" vs "+home);
            LOGGER.info("LIVING INITIAL SPAWN seed={} actual={}",level.getSeed(),actual);
        } finally {data.setSpawn(previous);}
        int cx=-1979,cz=558,head=75, dry=0, wet=0, shallowest=100;
        var pos=new BlockPos.MutableBlockPos();
        for(int z=-56;z<=56;z++)for(int x=-56;x<=56;x++){
            var chunk=level.getChunk((cx+x)>>4,(cz+z)>>4);
            if(Math.abs(x)<=5 && Math.abs(z)<=5){
                int y=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,(cx+x)&15,(cz+z)&15);
                while(y>head && (chunk.getBlockState(pos.set(cx+x,y,cz+z)).is(net.minecraft.tags.BlockTags.LOGS)
                        || chunk.getBlockState(pos).is(net.minecraft.tags.BlockTags.LEAVES)))y--;
                if(y>head && chunk.getFluidState(pos.set(cx+x,y,cz+z)).isEmpty())dry++;
            }
            if(Math.max(Math.abs(x),Math.abs(z))==30) {
                var top=chunk.getBlockState(pos.set(cx+x,head,cz+z));
                helper.assertTrue(top.getFluidState().is(net.minecraft.tags.FluidTags.WATER) || top.is(Blocks.ICE),
                        "A lake islet must not turn into a shoreline bridge at "+pos);
                int d=0;
                for(int y=head-1;y>=head-12 && chunk.getFluidState(pos.set(cx+x,y,cz+z)).is(net.minecraft.tags.FluidTags.WATER);y--)d++;
                helper.assertTrue(d>=1,"No dry shortcut across the water circuit at "+pos);wet++;shallowest=Math.min(shallowest,d+1);
            }
        }
        helper.assertTrue(dry>=32,"A real, dry crown above the lake, not an underwater noise bump: "+dry);
        LOGGER.info("LIVING LAKE seed={} center={},{} head={} dryCoreColumns={} wetCircuit={} minimumDepth={}",
                level.getSeed(),cx,cz,head,dry,wet,shallowest);
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void regionalLandscapesMixCanopiesAndOpenValleys(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = level.getChunkSource().randomState();
        var context = ((FTFRandomState) (Object) state).generatorContext();
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var climate = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        var resolver = source.createResolver(climate);
        helper.assertTrue(context.preset.climate().ecotoneVersion >= 1, "Use persisted landscape mosaics");
        int habitable = 0, mixed = 0;
        var examples = new java.util.LinkedHashMap<String, BlockPos>();
        for (int cz = -512; cz <= 512; cz += 512) {
            for (int cx = -512; cx <= 512; cx += 512) {
                int land = 0, open = 0, forest = 0, water = 0;
                for (int z = cz - 256; z < cz + 256; z += 32) {
                    for (int x = cx - 256; x < cx + 256; x += 32) {
                        var cell = context.climateCell(x, z);
                        int y = (context.levels.scale(cell.height) + 4) >> 2;
                        var biome = resolver.getNoiseBiome(x >> 2, y, z >> 2);
                        String path = biome.unwrapKey().orElseThrow().identifier().getPath();
                        if (cell.terrain.isRiver() || cell.terrain.isLake()) {
                            helper.assertTrue(path.endsWith("_river") || path.endsWith("_lake"),
                                    "Local biome variation must keep the actual watershed's water biomes");
                            water++;
                        } else if (!cell.terrain.isDeepOcean() && !cell.terrain.isShallowOcean()
                                && cell.natural.rawHeight() > context.levels.waterY + 3) {
                            land++;
                            boolean grass = path.contains("meadow") || path.contains("clearing")
                                    || path.equals("plains") || path.equals("sunflower_plains") || path.equals("snowy_plains")
                                    || path.equals("golden_savanna") || path.equals("clover_prairie")
                                    || path.equals("semiarid_steppe") || path.equals("coastal_heath")
                                    || path.equals("subalpine_heath") || path.equals("glacial_tundra")
                                    || path.equals("blooming_desert") || path.equals("karst_tableland")
                                    || path.equals("highland_steppe_plateau") || path.equals("painted_mesa");
                            boolean trees = path.contains("wood") || path.contains("forest")
                                    || path.contains("taiga") || path.contains("foothills") || path.contains("jungle")
                                    || path.contains("parkland") || path.contains("cypress") || path.contains("chaparral")
                                    || path.contains("bog") || path.contains("oasis") || path.contains("dunes")
                                    || path.contains("scrubland") || path.contains("uplands");
                            if (grass) open++;
                            if (trees) forest++;
                            if (grass || trees) {
                                String family = grass ? "open" : "wooded";
                                examples.putIfAbsent(family, new BlockPos(x, y * 4, z));
                                var bulk = source.createResolverForChunk(climate, x >> 2, y, z >> 2, 1, 2, 1);
                                helper.assertTrue(bulk.getNoiseBiome(x >> 2, y, z >> 2).equals(biome),
                                        "Native scalar and chunk-batched mosaic selection must agree");
                            }
                        }
                    }
                }
                if (land >= 128) {
                    habitable++;
                    if (open >= land * 0.1 && forest >= land * 0.1) mixed++;
                }
                LOGGER.info("Native landscape window center={},{} land={} open={} wooded={} water={}", cx, cz, land, open, forest, water);
            }
        }
        helper.assertTrue(habitable >= 3 && mixed >= habitable * 0.55,
                "Actual native biome windows must usually combine canopies and open valleys: " + mixed + "/" + habitable);
        helper.assertTrue(examples.size() == 2, "Exercise both land-cover families");
        for (var entry : examples.entrySet()) {
            var pos = entry.getValue();
            var actual = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4)
                    .getBiome(pos.getX(), pos.getY(), pos.getZ());
            var expected = new BiomeManager(resolver, BiomeManager.obfuscateSeed(state.seed())).getBiome(pos);
            helper.assertTrue(actual.equals(expected),
                    "The mosaic must survive real native chunk biome generation");
            LOGGER.info("Native landscape example {} at {} biome={}", entry.getKey(), pos, actual.unwrapKey().orElseThrow());
        }
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void coupledCaveRoofsAndHabitats(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = level.getChunkSource().randomState();
        var context = ((FTFRandomState) (Object) state).generatorContext();
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        var preset = ((FullBiomeSource) generator.getBiomeSource()).preset().value();
        helper.assertTrue(preset.terrain().general.landscapeVersion == 1,
                "Exercise the persisted coupled preset, not an earlier terrain model");
        var density = state.getSampler(generator.generatorSettings().value().noiseRouter().finalDensity());
        var climate = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        var resolver = generator.getBiomeSource().createResolver(climate);
        var habitats = new HashMap<CaveHabitat, BlockPos>();
        int roofs = 0;
        for (int z = -2048; z <= 2048; z += 128) {
            for (int x = -2048; x <= 2048; x += 128) {
                var raw = context.climateCell(x, z);
                helper.assertTrue(raw.natural != null, "The native compiler must share the landscape column");
                if (raw.height < context.levels.water(12)) continue;
                if (roofs < 24 && raw.natural.tubeDistanceSquared() > 2
                        && raw.natural.roomDistanceSquared() > 2) {
                    var cell = context.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                    int height = context.levels.scale(cell.height);
                    var volume = new DensityVolume(1, 4, 1, x, height - 12, z, 1, 3, 1);
                    var buffer = DensityBuffer.createUnpooled(volume.size());
                    density.sampleVolume(SamplerContext.EMPTY_UNCACHED, buffer, volume);
                    for (int y = 0; y < volume.sizeY(); y++) {
                        float value = density.sampleValue(SamplerContext.EMPTY_UNCACHED, x, volume.blockY(y), z);
                        helper.assertTrue(value > 0 && Math.abs(value - buffer.get(y)) < 0.00001f,
                                "Native scalar/bulk cave density must retain the ordinary near-surface roof at "
                                        + x + "," + volume.blockY(y) + "," + z);
                    }
                    roofs++;
                }
                if (habitats.containsKey(CaveHabitat.LUSH) && habitats.containsKey(CaveHabitat.DRIPSTONE)) continue;
                int y = Math.floorDiv((int) raw.natural.rawHeight() - 56, 4);
                var target = climate.sample(x >> 2, y, z >> 2);
                float clearance = (net.minecraft.world.level.biome.Climate.unquantizeCoord(target.depth()) + 0.00375f) * 128;
                var shape = preset.climate().biomeShape;
                CaveHabitat habitat = CaveHabitat.select(raw.natural, clearance,
                        net.minecraft.world.level.biome.Climate.unquantizeCoord(target.temperature()),
                        net.minecraft.world.level.biome.Climate.unquantizeCoord(target.humidity()),
                        shape.undergroundBiomeCoverage(), shape.undergroundBiomeClimateInfluence());
                if (habitat != CaveHabitat.LUSH && habitat != CaveHabitat.DRIPSTONE) continue;
                var expected = habitat == CaveHabitat.LUSH ? net.minecraft.world.level.biome.Biomes.LUSH_CAVES
                        : net.minecraft.world.level.biome.Biomes.DRIPSTONE_CAVES;
                helper.assertTrue(resolver.getNoiseBiome(x >> 2, y, z >> 2).is(expected),
                        "Cave ecology must agree with the shared groundwater/geology model");
                var surfaceTarget = climate.sample(x >> 2, (int) raw.natural.rawHeight() / 4, z >> 2);
                var surfaceBiome = resolver.getNoiseBiome(x >> 2, (int) raw.natural.rawHeight() / 4, z >> 2);
                helper.assertTrue(!surfaceBiome.is(net.minecraft.world.level.biome.Biomes.LUSH_CAVES)
                                && !surfaceBiome.is(net.minecraft.world.level.biome.Biomes.DRIPSTONE_CAVES),
                        "A special cave must not replace its ordinary surface biome: " + surfaceTarget);
                if (!habitats.containsKey(habitat)) {
                    var chunk = level.getChunk(x >> 4, z >> 4);
                    helper.assertTrue(chunk.getBiome(x, y << 2, z).is(expected),
                            "Actual generated chunk biomes must match the ecological sampler");
                    habitats.put(habitat, new BlockPos(x, y * 4, z));
                }
            }
        }
        helper.assertTrue(roofs >= 16 && habitats.containsKey(CaveHabitat.LUSH)
                        && habitats.containsKey(CaveHabitat.DRIPSTONE),
                "Exercise protected roofs and both native karst habitats: roofs=" + roofs + " habitats=" + habitats);
        helper.assertTrue(preset.caves().caveCarverProbability == 0 && preset.caves().deepCaveCarverProbability == 0
                        && preset.caves().ravineCarverProbability == 0,
                "Later random carvers must not cut the protected roof open again");
        LOGGER.info("Verified native coupled cave roofs={} habitats={}", roofs, habitats);
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:grand", maxTicks = 1200)
    public void grandChunksAndDiskReload(GameTestHelper helper) throws Exception {
        verifyChunks(helper, "grand");
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:standard", maxTicks = 2400)
    public void newBiomesAreSpatiallyReachable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var randomState = level.getChunkSource().randomState();
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        NoiseBiomeResolver resolver = generator.getBiomeSource().createResolver(
                randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED));
        DensitySampler surface = randomState.getSampler(new TerrainField(TerrainProfile.STANDARD, TerrainField.Field.SURFACE));
        Map<String, BlockPos> found = new HashMap<>();
        for (int z = -8192; z <= 8192 && found.size() < 2; z += 256) {
            for (int x = -8192; x <= 8192 && found.size() < 2; x += 256) {
                int height = (int) surface.sampleValue(SamplerContext.EMPTY_UNCACHED, x, 0, z);
                recordBiome(resolver, found, x, height, z, "dappled_forest");
                recordBiome(resolver, found, x, height - 48, z, "sulfur_caves");
            }
        }
        helper.assertTrue(found.containsKey("dappled_forest"), "Dappled forest must be reachable in actual terrain climate");
        helper.assertTrue(found.containsKey("sulfur_caves"), "Sulfur caves must be reachable below actual terrain");
        for (var entry : found.entrySet()) {
            BlockPos pos = entry.getValue();
            ChunkAccess chunk = level.getChunk(Math.floorDiv(pos.getX(), 16), Math.floorDiv(pos.getZ(), 16));
            Holder<Biome> actual = chunk.getBiome(pos.getX(), pos.getY(), pos.getZ());
            helper.assertTrue(actual.is(ResourceKey.create(Registries.BIOME,
                    Identifier.withDefaultNamespace(entry.getKey()))), "Generated biome does not match the terrain sampler");
            LOGGER.info("Verified generated {} at {} in {}", entry.getKey(), pos, level.dimension().identifier());
        }
        helper.succeed();
    }

    static List<BlockPos> generatedVillagers(net.minecraft.server.level.ServerLevel level,BlockPos p) {
        // Read native placements before FULL hands them to async entity storage, or load already-saved residents.
        var chunks=level.getChunkSource();
        var residentChunk=chunks.getChunk(p.getX()>>4,p.getZ()>>4,net.minecraft.world.level.chunk.status.ChunkStatus.SPAWN,true);
        var people=new ArrayList<BlockPos>();
        if(residentChunk instanceof net.minecraft.world.level.chunk.ProtoChunk proto)for(var tag:proto.getEntities()){
            if(!"minecraft:villager".equals(tag.getStringOr("id","")) || tag.getFloatOr("Health",0)<=0)continue;
            var pos=tag.getListOrEmpty("Pos");
            if(pos.size()==3)people.add(BlockPos.containing(pos.getDoubleOr(0,0),pos.getDoubleOr(1,0),pos.getDoubleOr(2,0)));
        }
        if(people.isEmpty()){
            var cp=net.minecraft.world.level.ChunkPos.containing(p);
            var ticket=net.minecraft.server.level.TicketType.FORCED;
            var loaded=chunks.addTicketAndLoadWithRadius(ticket,cp,2);
            try {
                level.getServer().managedBlock(loaded::isDone);
                loaded.join();
                level.getEntities(net.minecraft.world.entity.EntityTypes.VILLAGER,
                        v->v.isAlive() && v.distanceToSqr(p.getX()+0.5,p.getY(),p.getZ()+0.5)<48*48)
                        .forEach(v->people.add(v.blockPosition()));
            } finally { chunks.removeTicketWithRadius(ticket,cp,2); }
        }
        return people;
    }

    private static void recordBiome(NoiseBiomeResolver resolver, Map<String, BlockPos> found,
                                    int x, int y, int z, String expected) {
        if (found.containsKey(expected)) {
            return;
        }
        Holder<Biome> biome = resolver.getNoiseBiome(Math.floorDiv(x, 4), Math.floorDiv(y, 4), Math.floorDiv(z, 4));
        if (biome.is(ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(expected)))) {
            found.put(expected, new BlockPos(x, y, z));
        }
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void riverbanksDoNotOverflowOrWashAwayLeafLitter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var context = ((FTFRandomState) (Object) level.getChunkSource().randomState()).generatorContext();
        int targetX = 0, targetZ = 0;
        boolean found = false;
        if (level.getSeed() == -4663731375079021075L) {
            targetX = 4032; targetZ = 4592; found = true;
        } else {
            outer: for (int r = 0; r <= 1024; r += 32) {
                for (int dz = -r; dz <= r; dz += 32) for (int dx = -r; dx <= r; dx += 32) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    var cell = context.climateCell(dx, dz);
                    if (cell.terrain.isRiver() && cell.riverWaterLevel > 0) {
                        targetX = dx; targetZ = dz; found = true; break outer;
                    }
                }
            }
        }
        helper.assertTrue(found, "Expected an inland river near search origin");
        int cx0 = targetX >> 4, cz0 = targetZ >> 4;
        for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
            level.getChunk(cx0 + dx, cz0 + dz);
        }
        int riverWater = 0, spillingBanks = 0, droppedBankPlants = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int wz = (cz0 - 2) * 16; wz < (cz0 + 3) * 16; wz++) {
            for (int wx = (cx0 - 2) * 16; wx < (cx0 + 3) * 16; wx++) {
                var cell = context.cache.provideAtChunk(wx >> 4, wz >> 4).lookup(wx, wz);
                if (!cell.terrain.isRiver() || cell.riverWaterLevel <= 0) continue;
                int waterY = dev.richasy.terravista.worldgen.full.UpstreamHydrology.waterHeight(context, cell);
                pos.set(wx, waterY, wz);
                if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
                riverWater++;
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    int nx = wx + dir.getStepX(), nz = wz + dir.getStepZ();
                    var ncell = context.cache.provideAtChunk(nx >> 4, nz >> 4).lookup(nx, nz);
                    if (ncell.terrain.isRiver() || ncell.terrain.isLake() || ncell.terrain.isDeepOcean() || ncell.terrain.isShallowOcean()) continue;
                    var sideState = level.getBlockState(pos.set(nx, waterY, nz));
                    if (sideState.isAir() || sideState.is(Blocks.LEAF_LITTER) || sideState.is(Blocks.SHORT_GRASS)
                            || sideState.is(Blocks.BROWN_MUSHROOM)
                            || (sideState.is(Blocks.WATER) && !sideState.getFluidState().isSource())) {
                        spillingBanks++;
                    }
                }
            }
        }
        var box = new net.minecraft.world.phys.AABB(
                (cx0 - 3) * 16, 40, (cz0 - 3) * 16,
                (cx0 + 4) * 16, 160, (cx0 + 4) * 16);
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
            var stack = item.getItem();
            if (stack.is(net.minecraft.world.item.Items.LEAF_LITTER)
                    || stack.is(net.minecraft.world.item.Items.WHEAT_SEEDS)
                    || stack.is(net.minecraft.world.item.Items.BROWN_MUSHROOM)) {
                droppedBankPlants += stack.getCount();
            }
        }
        LOGGER.info("RIVERBANK CHECK seed={} origin=({},{}) riverWater={} spillingBanks={} droppedBankPlants={}",
                level.getSeed(), targetX, targetZ, riverWater, spillingBanks, droppedBankPlants);
        helper.assertTrue(riverWater >= 40, "Expected actual river surface columns: " + riverWater);
        helper.assertTrue(spillingBanks == 0, "River water must not spill sideways onto lower banks: " + spillingBanks);
        helper.assertTrue(droppedBankPlants == 0, "River generation must not uproot bank leaf litter/grass: " + droppedBankPlants);
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void emergentWondersAndOrganicSceneryGenerateCleanly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var context = ((FTFRandomState) (Object) level.getChunkSource().randomState()).generatorContext();
        var landscape = (dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape)
                context.generator.getHeightmap().terrain();
        var sites = landscape.mainlandWonders(0, 0);
        helper.assertTrue(!sites.isEmpty(), "Expected sparse emergent wonders on perfect_world continent");

        // Pick up to 3 distinct wonder types (preferring KARST_CENOTE, SANDSTONE_PILLARS, ALPINE_CIRQUE/TEPUI_MESA/TRAVERTINE_TERRACES)
        // and generate real FULL chunks around them to verify geometry, rock strata, organic flora, and zero spilling water.
        var chosen = new ArrayList<dev.richasy.terravista.terrain.landscape.GeologicalWonders.Site>();
        var seenKinds = new java.util.HashSet<dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind>();
        for (var preferred : new dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind[]{
                dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE,
                dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.SANDSTONE_PILLARS,
                dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.ALPINE_CIRQUE,
                dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.TRAVERTINE_TERRACES,
                dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.TEPUI_MESA,
                dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.INCISED_GORGE
        }) {
            for (var s : sites) {
                if (s.kind() == preferred && seenKinds.add(preferred)) {
                    chosen.add(s);
                    break;
                }
            }
            if (chosen.size() >= 3) break;
        }
        helper.assertTrue(chosen.size() >= 2, "Expected at least 2 distinct wonder kinds: " + chosen);

        int verifiedWonders = 0;
        int organicFeatures = 0;
        int spillingWonderWater = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (var site : chosen) {
            // Find actual world-space peak/core offset (accounting for continental horizontal warp up to +-40 blocks).
            int coreX = site.x(), coreZ = site.z();
            float bestInt = -1;
            for (int dz = -48; dz <= 48; dz += 8) {
                for (int dx = -48; dx <= 48; dx += 8) {
                    var c = context.climateCell(site.x() + dx, site.z() + dz);
                    if (c.natural != null && c.natural.wonderKind() == site.kind() && c.natural.wonderIntensity() > bestInt) {
                        bestInt = c.natural.wonderIntensity();
                        coreX = site.x() + dx;
                        coreZ = site.z() + dz;
                    }
                }
            }
            int cx0 = coreX >> 4, cz0 = coreZ >> 4;
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                level.getChunk(cx0 + dx, cz0 + dz);
            }
            int peakY = level.getMinY();
            int strataBlocks = 0, wonderWater = 0, cenoteAirUnderRoof = 0, gateAirUnderBridge = 0;
            for (int wz = (cz0 - 2) * 16; wz < (cz0 + 3) * 16; wz++) {
                for (int wx = (cx0 - 2) * 16; wx < (cx0 + 3) * 16; wx++) {
                    var cell = context.cache.provideAtChunk(wx >> 4, wz >> 4).lookup(wx, wz);
                    int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz) - 1;
                    peakY = Math.max(peakY, top);
                    var topState = level.getBlockState(pos.set(wx, top, wz));
                    var aboveState = level.getBlockState(pos.set(wx, top + 1, wz));
                    if (topState.is(Blocks.SANDSTONE) || topState.is(Blocks.SMOOTH_SANDSTONE)
                            || topState.is(Blocks.CALCITE) || topState.is(Blocks.TERRACOTTA)
                            || topState.is(Blocks.DIORITE) || topState.is(Blocks.RED_SANDSTONE)
                            || topState.is(dev.richasy.terravista.worldgen.nature.NaturalBlocks.LIMESTONE)
                            || topState.is(dev.richasy.terravista.worldgen.nature.NaturalBlocks.WEATHERED_LIMESTONE)) {
                        strataBlocks++;
                    }
                    if (aboveState.is(Blocks.MOSS_CARPET) || aboveState.is(Blocks.VINE)
                            || aboveState.is(Blocks.CAVE_VINES) || aboveState.is(Blocks.CAVE_VINES_PLANT)
                            || topState.is(Blocks.MOSS_BLOCK) || topState.is(Blocks.OAK_LOG) || topState.is(Blocks.SPRUCE_LOG)) {
                        organicFeatures++;
                    }
                    if (cell.natural != null && Float.isFinite(cell.natural.wonderWaterLevel())) {
                        int wy = (int) Math.floor(cell.natural.wonderWaterLevel());
                        var st = level.getBlockState(pos.set(wx, wy, wz));
                        if (st.is(Blocks.WATER)) {
                            wonderWater++;
                            if (!st.getFluidState().isSource()) spillingWonderWater++;
                            if (site.kind() != dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE) {
                                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                                    var side = level.getBlockState(pos.set(wx + dir.getStepX(), wy, wz + dir.getStepZ()));
                                    if (side.isAir() || (side.is(Blocks.WATER) && !side.getFluidState().isSource())) {
                                        spillingWonderWater++;
                                    }
                                }
                            }
                        }
                    }
                    if (site.kind() == dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE) {
                        // Check overhanging air beneath a solid limestone roof inside the cenote grotto.
                        if (top > context.levels.waterY + 12) {
                            boolean foundAir = false;
                            for (int y = context.levels.waterY + 2; y <= top - 4; y++) {
                                if (level.getBlockState(pos.set(wx, y, wz)).isAir()) { foundAir = true; break; }
                            }
                            if (foundAir) cenoteAirUnderRoof++;
                        }
                    }
                    if (site.kind() == dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.SANDSTONE_PILLARS
                            && top > context.levels.waterY + 55) {
                        boolean openArch = false;
                        for (int y = context.levels.waterY + 20; y <= top - 8; y++) {
                            if (level.getBlockState(pos.set(wx, y, wz)).isAir()) { openArch = true; break; }
                        }
                        if (openArch) gateAirUnderBridge++;
                    }
                }
            }
            LOGGER.info("WONDER FULL CHECK seed={} kind={} core=({},{}) peakY={} strata={} wonderWater={} cenoteOverhang={} gateBridge={} organic={} spilling={}",
                    level.getSeed(), site.kind(), coreX, coreZ, peakY, strataBlocks, wonderWater,
                    cenoteAirUnderRoof, gateAirUnderBridge, organicFeatures, spillingWonderWater);
            if (site.kind() == dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.KARST_CENOTE) {
                helper.assertTrue(wonderWater >= 80 && cenoteAirUnderRoof >= 30,
                        "Cenote must generate a sunlit groundwater pool and overhanging limestone vault: water="
                                + wonderWater + " overhang=" + cenoteAirUnderRoof);
            } else if (site.kind() == dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.SANDSTONE_PILLARS) {
                helper.assertTrue(peakY >= context.levels.waterY + 60 && strataBlocks >= 100,
                        "Sandstone pillars must rise dramatically with stratified stone: peakY=" + peakY + " strata=" + strataBlocks);
            } else if (site.kind() == dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.ALPINE_CIRQUE) {
                helper.assertTrue(peakY >= context.levels.waterY + 80 && strataBlocks >= 80,
                        "Alpine cirque must tower with Dolomite crags: peakY=" + peakY + " strata=" + strataBlocks);
            } else {
                helper.assertTrue(strataBlocks >= 40, "Wonder must expose authentic geological strata: " + site.kind() + " strata=" + strataBlocks);
            }
            verifiedWonders++;
        }
        helper.assertTrue(spillingWonderWater == 0, "Wonder water basins must never spill sideways: " + spillingWonderWater);
        helper.assertTrue(verifiedWonders >= 2 && organicFeatures >= 20,
                "Expected verified wonders and organic surface scenery: wonders=" + verifiedWonders + " organic=" + organicFeatures);
        helper.succeed();
    }

    private static void verifyBiomeDefinitions(GameTestHelper helper, NoiseBasedChunkGenerator generator) {
        helper.assertTrue(generator.getBiomeSource() instanceof MultiNoiseBiomeSource, "Use the native extensible biome source");
        Set<String> possible = generator.getBiomeSource().possibleBiomes().stream()
                .map(biome -> biome.unwrapKey().orElseThrow().identifier().toString()).collect(Collectors.toSet());
        for (String id : new String[]{"dappled_forest", "sulfur_caves", "pale_garden", "cherry_grove", "deep_dark"}) {
            helper.assertTrue(possible.contains("minecraft:" + id), "Missing native biome: " + id);
        }
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        for (var expected : Map.of("dappled_forest", "trees_dappled_forest", "sulfur_caves", "sulfur_pool").entrySet()) {
            Biome biome = biomes.getOrThrow(ResourceKey.create(Registries.BIOME,
                    Identifier.withDefaultNamespace(expected.getKey()))).value();
            boolean present = biome.getGenerationSettings().features().stream().flatMap(holders -> holders.stream())
                    .anyMatch(feature -> feature.unwrapKey().map(key ->
                            key.identifier().equals(Identifier.withDefaultNamespace(expected.getValue()))).orElse(false));
            helper.assertTrue(present, "Native biome feature was lost: " + expected.getValue());
        }
    }

    private static void verifyChunks(GameTestHelper helper, String profile)
            throws NoSuchAlgorithmException, IOException {
        ServerLevel level = helper.getLevel();
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        helper.assertTrue(generator.generatorSettings().is(ResourceKey.create(Registries.NOISE_SETTINGS, TerraVista.id(profile))),
                "Integration test must generate TerraVista chunks, not a flat fixture");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        Map<BlockState, byte[]> encodings = new HashMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int undergroundAir = 0;
        int solid = 0;
        for (int[] coordinate : new int[][]{{202, 202}, {203, 202}, {-129, 31}}) {
            ChunkAccess chunk = level.getChunk(coordinate[0], coordinate[1]);
            int baseX = coordinate[0] * 16;
            int baseZ = coordinate[1] * 16;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    helper.assertTrue(chunk.getBlockState(pos.set(baseX + x, -64, baseZ + z)).is(Blocks.BEDROCK),
                            "Native bottom bedrock must be present");
                    helper.assertTrue(chunk.getBlockState(pos.set(baseX + x, 319, baseZ + z)).isAir(),
                            "Terrain must not be clipped against the world ceiling");
                    for (int y = -64; y < 320; y++) {
                        BlockState state = chunk.getBlockState(pos.set(baseX + x, y, baseZ + z));
                        digest.update(encodings.computeIfAbsent(state,
                                value -> (value.toString() + "\n").getBytes(StandardCharsets.UTF_8)));
                        if (y > -48 && y < 24 && state.isAir()) undergroundAir++;
                        if (y > -48 && y < 24 && state.is(Blocks.STONE)) solid++;
                    }
                }
            }
            for (int y = -16; y < 80; y++) {
                for (int z = 0; z < 4; z++) {
                    for (int x = 0; x < 4; x++) {
                        String biome = chunk.getBiome((coordinate[0] * 4 + x) << 2, y << 2, (coordinate[1] * 4 + z) << 2)
                                .unwrapKey().orElseThrow().identifier().toString();
                        digest.update(biome.getBytes(StandardCharsets.UTF_8));
                    }
                }
            }
        }
        helper.assertTrue(solid > 1000, "Generated terrain must contain substantial solid ground");
        helper.assertTrue(undergroundAir > 100, "Native underground caves must remain present");
        String hash = HexFormat.of().formatHex(digest.digest());
        Path receipt = Path.of("terravista-" + profile + "-generation.properties").toAbsolutePath();
        Properties previous = new Properties();
        if (Files.exists(receipt)) {
            try (var reader = Files.newBufferedReader(receipt)) {
                previous.load(reader);
            }
            helper.assertTrue(hash.equals(previous.getProperty("sha256")),
                    "Saved chunks/biomes changed across a server restart");
            LOGGER.info("Verified {} persisted chunk fingerprint {}", profile, hash);
        } else {
            previous.setProperty("sha256", hash);
            previous.setProperty("seed", Long.toString(level.getSeed()));
            try (var writer = Files.newBufferedWriter(receipt)) {
                previous.store(writer, "TerraVista generated blocks and biomes; compare on the next server run");
            }
            LOGGER.info("Recorded {} generated chunk fingerprint {}", profile, hash);
        }
    }
}
