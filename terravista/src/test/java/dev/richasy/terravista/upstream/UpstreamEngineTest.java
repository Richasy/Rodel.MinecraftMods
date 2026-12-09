package dev.richasy.terravista.upstream;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import java.util.List;
import java.util.function.Supplier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class UpstreamEngineTest {
    @Test
    void concurrentForkJoinReadersDoNotWaitOnTheirOwnTilePublication() throws Exception {
        Preset preset = Presets.makeFTFDefault();
        GeneratorContext generator = GeneratorContext.makeCached(preset, PresetNoiseData.createLookup(preset),
                18421, 1, 2, false);
        ForkJoinPool pool = new ForkJoinPool(2);
        try {
            var reads = IntStream.range(0, 24).mapToObj(i -> CompletableFuture.supplyAsync(
                    () -> generator.cache.provide(i % 3, 0), pool)).toList();
            CompletableFuture.allOf(reads.toArray(CompletableFuture[]::new)).get(20, TimeUnit.SECONDS);
            for (int i = 0; i < reads.size(); i++) {
                assertSame(reads.get(i % 3).join(), reads.get(i).join());
            }
            assertEquals(3, generator.cache.generatedTiles());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void spawnSettingsAreOwnedByEachPreset() {
        Preset first = Presets.makeFTFDefault();
        Preset second = first.copy();
        second.world().properties.spawnX = 1234;
        second.world().properties.spawnZ = -4567;
        second.world().properties.spawnType = dev.richasy.terravista.upstream.data.worldgen.preset.settings.SpawnType.USER_SELECTED;
        assertNotEquals(second.world().properties.spawnX, first.world().properties.spawnX);
        assertNotEquals(second.world().properties.spawnType, first.world().properties.spawnType);
    }

    @Test
    void everyOriginalPresetSurvivesSerializationWithoutChangingTerrain() {
        List<Supplier<Preset>> presets = List.of(Presets::makeFTFDefault, Presets::makeLegacyDefault,
                Presets::makeLegacyVanillaish, Presets::makeLegacyBeautiful, Presets::makeLegacyLite,
                Presets::makeLegacyHugeBiomes, Presets::makeCommunityPreset1, Presets::modernDefaultWithRivers);
        for (Supplier<Preset> factory : presets) {
            Preset original = factory.get();
            var json = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
            Preset restored = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            GeneratorContext first = context(original, 18421);
            GeneratorContext second = context(restored, 18421);
            Cell a = new Cell();
            Cell b = new Cell();
            for (int[] point : new int[][]{{0, 0}, {-913, 428}, {4391, 2876}, {-12000, -7000}}) {
                first.generator.getHeightmap().apply(a.reset(), point[0], point[1], true);
                second.generator.getHeightmap().apply(b.reset(), point[0], point[1], true);
                assertTrue(Float.isFinite(a.height) && Float.isFinite(a.erosion) && Float.isFinite(a.weirdness));
                assertEquals(Float.floatToIntBits(a.height), Float.floatToIntBits(b.height));
                assertEquals(Float.floatToIntBits(a.waterTable), Float.floatToIntBits(b.waterTable));
                assertEquals(a.terrain.getName(), b.terrain.getName());
            }
        }
    }

    @Test
    void overlappingTilesReuseRawChunksWithoutSharingFilterBuffers() {
        Preset preset = Presets.makeLegacyLite();
        GeneratorContext generator = GeneratorContext.makeCached(preset, PresetNoiseData.createLookup(preset),
                9251, 1, 1, false);
        var first = generator.cache.provide(0, 0);
        int height = Float.floatToIntBits(first.lookup(0, 0).height);
        long firstBuilds = generator.generator.generatedRawChunks();
        generator.cache.provide(1, 0);
        long sharedBuilds = generator.generator.generatedRawChunks();
        assertTrue(sharedBuilds > firstBuilds && sharedBuilds - firstBuilds < firstBuilds,
                "Adjacent erosion tiles must reuse their shared raw halo");
        generator.cache.drop(0, 0);
        first.lookup(0, 0).height += 1;
        var rebuilt = generator.cache.provide(0, 0);
        assertEquals(sharedBuilds, generator.generator.generatedRawChunks(),
                "Rebuilding a filtered tile must reuse the immutable raw samples");
        assertNotSame(first.lookup(0, 0), rebuilt.lookup(0, 0));
        assertEquals(height, Float.floatToIntBits(rebuilt.lookup(0, 0).height),
                "Changing an evicted filter buffer must not corrupt raw terrain shared with other tiles");
    }

    @Test
    void nearbyViewWorkingSetDoesNotRegenerateEvictedTiles() {
        Preset preset = Presets.makeLegacyLite();
        GeneratorContext generator = GeneratorContext.makeCached(preset, PresetNoiseData.createLookup(preset),
                9251, 0, 1, false);
        var first = generator.cache.provide(0, 0);
        for (int z = 0; z < 5; z++) {
            for (int x = 0; x < 5; x++) {
                generator.cache.provide(x, z);
            }
        }
        long generated = generator.cache.generatedTiles();
        assertSame(first, generator.cache.provide(0, 0), "Nearby chunks must share the completed terrain tile");
        for (int z = 0; z < 5; z++) {
            for (int x = 0; x < 5; x++) {
                generator.cache.provide(x, z);
            }
        }
        assertEquals(generated, generator.cache.generatedTiles(), "The surface/feature pass must not rebuild the view's tiles");
    }

    @Test
    void cachedGenerationRetainsBorrowedTilesAcrossEviction() {
        Preset preset = Presets.makeLegacyLite();
        GeneratorContext generator = GeneratorContext.makeCached(preset, PresetNoiseData.createLookup(preset),
                9251, 0, 1, false);
        var first = generator.cache.provide(0, 0);
        float height = first.lookup(0, 0).height;
        var terrain = first.lookup(0, 0).terrain;
        for (int i = 1; i <= 64; i++) {
            generator.cache.provide(i, 0);
        }
        assertEquals(64, generator.cache.cachedTiles());
        assertNull(generator.cache.provideIfPresent(0, 0), "The least-recently-used tile must actually be evicted");
        assertEquals(height, first.lookup(0, 0).height, 0, "Eviction must not recycle a published cell buffer");
        assertSame(terrain, first.lookup(0, 0).terrain);
        assertEquals(height, generator.cache.provide(0, 0).lookup(0, 0).height, 0);
    }

    private static GeneratorContext context(Preset preset, int seed) {
        return GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), seed, 1, 1, 1);
    }
}
