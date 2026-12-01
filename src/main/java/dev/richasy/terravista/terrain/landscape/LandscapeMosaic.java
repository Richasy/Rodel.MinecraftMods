package dev.richasy.terravista.terrain.landscape;

import java.util.Set;
import static dev.richasy.terravista.terrain.landscape.SurfaceEcology.Habitat.*;
import static dev.richasy.terravista.terrain.landscape.SurfaceEcology.Water.*;

public final class LandscapeMosaic {
    private static final Set<String> SPECIAL = Set.of("mushroom_fields", "cherry_grove", "pale_garden",
            "dappled_forest", "ice_spikes", "mangrove_swamp", "beach", "snowy_beach", "stony_shore");

    public static String biome(String original, NaturalColumn column, float temperature, float humidity,
                               float seaY, SurfaceEcology.Water water, long seed, int x, int z) {
        return biome(original,column,temperature,humidity,seaY,water,seed,x,z,null,0);
    }

    public static String biome(String original, NaturalColumn column, float temperature, float humidity,
                               float seaY, SurfaceEcology.Water water, long seed, int x, int z,
                               LivingRegions.Site region, float weight) {
        if (column == null || water == OCEAN) return original;
        if (water != LAND) {
            var habitat = SurfaceEcology.select(column, temperature, humidity, seaY, water, 0.5f);
            return habitat == null ? original : "terravista:" + habitat.id();
        }
        if (SPECIAL.contains(original) || column.volcanic() || column.rawHeight() < seaY + 3) return original;
        float cover = cover(seed, x, z);
        float character = SurfaceEcology.region(seed + 0x5C913B, x, z, 1024);
        float height = column.rawHeight() - seaY;
        boolean exposed = column.localRelief() > 24 && column.terrainPosition() > 0.12f;
        if (original.endsWith("_peaks") && height > 70 && exposed) return original;
        if (original.contains("badlands") && temperature > 0.35f && humidity < -0.3f
                && exposed && character > 0.48f) return original;
        if (original.equals("desert") && temperature > 0.45f && humidity < -0.6f && cover > 0.3f) return original;
        if (region!=null && weight>0) cover=Math.clamp(cover+region.canopyBias(x,z,weight,column.terrainPosition(),seed),0,1);
        boolean open = margin(cover, humidity, column.terrainPosition()) < 0;
        SurfaceEcology.Habitat habitat;
        if (temperature < -0.65f) {
            habitat = open ? SNOWY_CLEARING : SNOWY_PINE_WOODS;
        } else if (height > 58 && temperature < -0.15f && column.localRelief() > 12) {
            habitat = exposed && cover < 0.35f ? ROCKY_UPLANDS : open ? ALPINE_MEADOW : PINE_FOOTHILLS;
        } else if (column.waterDistance() < 18 && column.wetness() > 0.68f
                && column.localRelief() < 14 && !open && temperature > -0.2f) {
            habitat = REED_MARSH;
        } else if (open) {
            habitat = temperature > 0.42f ? humidity < -0.3f ? GOLDEN_SAVANNA : WARM_MEADOW
                    : height > 38 && temperature < 0.35f ? WILDFLOWER_MEADOW : VALLEY_MEADOW;
        } else if (exposed && column.carbonate() > 0.76f && cover < 0.6f && humidity < 0.35f) {
            habitat = LIMESTONE_HILLS;
        } else if (temperature > 0.42f) {
            habitat = humidity < -0.32f ? DRY_SCRUBLAND
                    : humidity > 0.4f && cover > 0.67f ? MONSOON_FOREST : TROPICAL_WOODLAND;
        } else if (column.waterDistance() < 64 && column.wetness() > 0.5f) {
            habitat = FLOODPLAIN_WOODLAND;
        } else if (temperature < -0.15f) {
            habitat = humidity > 0.4f && character > 0.65f ? MISTY_WOODLAND : PINE_FOOTHILLS;
        } else {
            if (original.equals("dark_forest") && cover > 0.65f && character > 0.5f) return original;
            habitat = character > 0.62f ? BIRCH_UPLANDS : MIXED_WOODLAND;
        }
        return "terravista:" + habitat.id();
    }

    public static float cover(long seed, int x, int z) {
        return SurfaceEcology.region(seed + 0x7ACE91, x, z, 256) * 0.8f
                + SurfaceEcology.region(seed + 0x19FB31, x, z, 512) * 0.2f;
    }

    public static float margin(float cover, float humidity, float position) {
        float woodland = cover + humidity * 0.10f - Math.max(0, position) * 0.10f;
        return woodland - (0.48f + Math.max(0, -position) * 0.08f);
    }

    private LandscapeMosaic() { }
}
