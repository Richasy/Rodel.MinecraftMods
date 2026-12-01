package dev.richasy.terravista.upstream;

import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class RiverVariationTest {
    @Test
    void actualWetCrossSectionsAndPublishedCurrentsAreNotUniformCanalProfiles() {
        var preset = Presets.makePerfectWorld();
        var restored = dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset.DIRECT_CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE,
                        dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset.DIRECT_CODEC
                                .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, preset.copy()).getOrThrow()).getOrThrow();
        assertEquals(1, restored.rivers().morphologyVersion);
        var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), 18421, 1, 1, 1);
        var heightmap = context.generator.getHeightmap();
        var widths = new ArrayList<Integer>();
        var speeds = new HashSet<Integer>();
        Cell origin = new Cell(), probe = new Cell();
        for (int z = -3072; z <= 3072 && widths.size() < 160; z += 48) {
            for (int x = -3072; x <= 3072 && widths.size() < 160; x += 48) {
                heightmap.apply(origin.reset(), x, z, true);
                if (!origin.terrain.isRiver() || !origin.hasFlow || origin.height >= origin.riverWaterLevel) continue;
                int direction = (origin.flowAngle & 31);
                double angle = direction * Math.PI / 16;
                float nx = -(float) Math.sin(angle), nz = (float) Math.cos(angle);
                int width = 2;
                boolean valid = true;
                for (int sign : new int[]{-1, 1}) {
                    for (int distance = 2; distance <= 128; distance += 2) {
                        heightmap.apply(probe.reset(), x + nx * distance * sign, z + nz * distance * sign, true);
                        if (probe.terrain.isLake()) { valid = false; break; }
                        if (!probe.terrain.isRiver() || probe.height >= probe.riverWaterLevel) break;
                        if (distance == 128) valid = false;
                        width += 2;
                    }
                }
                if (!valid) continue;
                widths.add(width);
                speeds.add((origin.flowAngle & 255) >> 5);
                if (widths.size() <= 5 || width < 8 || width > 40) {
                    System.out.println("River reach x=" + x + " z=" + z + " bedY="
                            + context.levels.scale(origin.height) + " width=" + width
                            + " current=" + ((origin.flowAngle & 255) >> 5));
                }
            }
        }
        Collections.sort(widths);
        assertTrue(widths.size() >= 40, "Measure actual routed rivers, excluding lake transects");
        int p10 = widths.get(widths.size() / 10), p90 = widths.get(widths.size() * 9 / 10);
        System.out.println("Actual river sections=" + widths.size() + " p10=" + p10 + " p90=" + p90 + " currents=" + speeds);
        assertTrue(p10 <= 14 && p90 >= p10 * 2, "Headwaters and large/confined/open reaches must remain visibly distinct");
        assertTrue(speeds.size() >= 4, "Persisted flow must use more than the old narrow set of uniform current levels");
        var json = dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset.DIRECT_CODEC
                .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, preset).getOrThrow().getAsJsonObject();
        json.getAsJsonObject("rivers").remove("morphologyVersion");
        assertEquals(0, dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset.DIRECT_CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow().rivers().morphologyVersion);
    }
}
