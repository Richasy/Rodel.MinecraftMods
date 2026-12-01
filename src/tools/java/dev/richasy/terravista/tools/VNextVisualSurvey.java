package dev.richasy.terravista.tools;

import dev.richasy.terravista.terrain.landscape.CaveGallery;
import dev.richasy.terravista.terrain.landscape.GeologicalWonders;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;

/** Exports compact binary height/cave/wonder grids for tools/render_vnext_review.py visual QA. */
public final class VNextVisualSurvey {
    public static void main(String[] args) throws IOException {
        Path outDir = Path.of(args.length > 0 ? args[0] : "artifacts/vnext-review/raw");
        Files.createDirectories(outDir);

        // 1. Export v5 vs v6 island height & skin grids across all 4 coastal personalities.
        long[] islandSeeds = {-6879726259017187849L, 4L, 9251L, 18421L};
        var islandMeta = new StringBuilder("[\n");
        for (int idx = 0; idx < islandSeeds.length; idx++) {
            long seed = islandSeeds[idx];
            for (int ver : new int[]{5, 6}) {
                var island = SurvivalIsland.select(seed, 62, 100, 40, true, true,
                        SurvivalIsland.IslandSize.MEDIUM, SurvivalIsland.IslandLayout.SINGLE, 1, ver, (x, z) -> 30);
                int span = 340, step = 2, n = (span * 2) / step + 1;
                Path bin = outDir.resolve("island_" + idx + "_v" + ver + ".bin");
                try (var dos = new DataOutputStream(Files.newOutputStream(bin))) {
                    dos.writeInt(n);
                    dos.writeInt(step);
                    dos.writeInt(island.centerX());
                    dos.writeInt(island.centerZ());
                    for (int j = 0; j < n; j++) {
                        int wz = island.centerZ() + (j * step - span);
                        for (int i = 0; i < n; i++) {
                            int wx = island.centerX() + (i * step - span);
                            var g = island.homeGround(wx, wz);
                            dos.writeFloat(g.height());
                            dos.writeByte(g.skin().ordinal());
                        }
                    }
                }
                if (islandMeta.length() > 2) islandMeta.append(",\n");
                var arch = island.seaArch();
                var cave = island.seaCave();
                islandMeta.append(String.format(java.util.Locale.ROOT,
                        "  {\"idx\":%d,\"seed\":%d,\"version\":%d,\"kind\":\"%s\",\"cx\":%d,\"cz\":%d,"
                                + "\"seaCave\":%s,\"seaArch\":%s}",
                        idx, seed, ver, island.homeKind().name(), island.centerX(), island.centerZ(),
                        cave == null ? "null" : String.format(java.util.Locale.ROOT, "[%.1f,%.1f]", cave.x() - island.centerX(), cave.z() - island.centerZ()),
                        arch == null ? "null" : String.format(java.util.Locale.ROOT, "[%.1f,%.1f]", arch.x() - island.centerX(), arch.z() - island.centerZ())));
            }
        }
        islandMeta.append("\n]\n");
        Files.writeString(outDir.resolve("islands.json"), islandMeta.toString(), StandardCharsets.UTF_8);

        // 2. Export v5 LEGACY_HELIX vs all 4 v6 deep cave archetypes planform bitmaps.
        var presetV6 = Presets.makePerfectWorld();
        var ctxV6 = GeneratorContext.makeUncached(presetV6, PresetNoiseData.createLookup(presetV6), 18421L, 1, 1, 1);
        var landV6 = (CoupledLandscape) ctxV6.generator.getHeightmap().terrain();
        var picked = new EnumMap<CaveGallery.DeepSystem.Archetype, CaveGallery.DeepSystem>(CaveGallery.DeepSystem.Archetype.class);
        for (var m : landV6.mouthsNear(0, 0, 4096)) {
            var g = landV6.galleryAt(m);
            if (g != null && g.deep() != null) picked.putIfAbsent(g.deep().archetype(), g.deep());
            if (picked.size() == 4) break;
        }
        var presetV5 = Presets.makePerfectWorld();
        presetV5.caves().entranceVersion = 5;
        var ctxV5 = GeneratorContext.makeUncached(presetV5, PresetNoiseData.createLookup(presetV5), 18421L, 1, 1, 1);
        var landV5 = (CoupledLandscape) ctxV5.generator.getHeightmap().terrain();
        for (var m : landV5.mouthsNear(0, 0, 4096)) {
            var g = landV5.galleryAt(m);
            if (g != null && g.deep() != null) { picked.put(g.deep().archetype(), g.deep()); break; }
        }
        var caveMeta = new StringBuilder("[\n");
        for (var entry : picked.entrySet()) {
            var deep = entry.getValue();
            int n = 220;
            float cx = 0.5f * (deep.minX() + deep.maxX());
            float cz = 0.5f * (deep.minZ() + deep.maxZ());
            float span = Math.max(125f, 0.52f * Math.max(deep.maxX() - deep.minX(), deep.maxZ() - deep.minZ()));
            Path bin = outDir.resolve("cave_" + entry.getKey().name() + ".bin");
            try (var dos = new DataOutputStream(Files.newOutputStream(bin))) {
                dos.writeInt(n);
                for (int j = 0; j < n; j++) {
                    float bz = cz + (j / (float) (n - 1) * 2f - 1f) * span;
                    for (int i = 0; i < n; i++) {
                        float bx = cx + (i / (float) (n - 1) * 2f - 1f) * span;
                        var sec = deep.section(bx, bz);
                        if (sec == null) {
                            dos.writeFloat(0);
                            dos.writeFloat(0);
                        } else {
                            // Sum carved air thickness & record min floor for depth shading.
                            float thick = 0, minF = 999;
                            for (var cur = sec; cur != null; cur = cur.other()) {
                                thick += Math.max(0, cur.ceiling() - cur.floor());
                                minF = Math.min(minF, cur.floor());
                            }
                            dos.writeFloat(thick);
                            dos.writeFloat(minF);
                        }
                    }
                }
            }
            if (caveMeta.length() > 2) caveMeta.append(",\n");
            caveMeta.append(String.format(java.util.Locale.ROOT,
                    "  {\"archetype\":\"%s\",\"arms\":%d,\"pillars\":%d,\"hubY\":%.1f,\"hubR\":%.1f,\"hubH\":%.1f}",
                    entry.getKey().name(), deep.arms().length, deep.pillarX().length,
                    deep.hubY(), deep.hubRadius(), deep.hubHeight()));
        }
        caveMeta.append("\n]\n");
        Files.writeString(outDir.resolve("caves.json"), caveMeta.toString(), StandardCharsets.UTF_8);
        System.out.println("Exported visual survey data to " + outDir.toAbsolutePath());
    }
}

