package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java catalog mapping all 67 vanilla Minecraft 26.3 biomes to their curated 3D voxel icons
 * sourced from {@code Rodel.MinecraftLauncher} and packed into the single {@code 512x576}
 * {@code biome_icons.png} GPU atlas. Unknown or modded biomes return {@code null} so views fall
 * back gracefully to a semantic globe glyph.
 */
public final class BiomeIconCatalog {
    public static final String ATLAS_TEXTURE_ID = "rodel_ui:biome_icons";
    public static final int ATLAS_WIDTH = 512;
    public static final int ATLAS_HEIGHT = 576;
    public static final TextureHandle ATLAS_HANDLE = new TextureHandle(ATLAS_TEXTURE_ID, ATLAS_WIDTH, ATLAS_HEIGHT);

    public static final int GRID_COLS = 8;
    public static final int CELL_SIZE = 64;
    public static final int TILE_INSET = 2;
    public static final int TILE_SIZE = CELL_SIZE - TILE_INSET * 2;

    public record BiomeTile(
        String key,
        int index,
        float u0,
        float v0,
        float u1,
        float v1
    ) {}

    private static final String[] BIOME_KEYS = {
        "badlands",
        "bamboo_jungle",
        "basalt_deltas",
        "beach",
        "birch_forest",
        "cherry_grove",
        "cold_ocean",
        "crimson_forest",
        "dappled_forest",
        "dark_forest",
        "deep_cold_ocean",
        "deep_dark",
        "deep_frozen_ocean",
        "deep_lukewarm_ocean",
        "deep_ocean",
        "desert",
        "dripstone_caves",
        "end_barrens",
        "end_highlands",
        "end_midlands",
        "eroded_badlands",
        "flower_forest",
        "forest",
        "frozen_ocean",
        "frozen_peaks",
        "frozen_river",
        "grove",
        "ice_spikes",
        "jagged_peaks",
        "jungle",
        "lukewarm_ocean",
        "lush_caves",
        "mangrove_swamp",
        "meadow",
        "mushroom_fields",
        "nether_wastes",
        "ocean",
        "old_growth_birch_forest",
        "old_growth_pine_taiga",
        "old_growth_spruce_taiga",
        "pale_garden",
        "plains",
        "river",
        "savanna_plateau",
        "savanna",
        "small_end_islands",
        "snowy_beach",
        "snowy_plains",
        "snowy_slopes",
        "snowy_taiga",
        "soul_sand_valley",
        "sparse_jungle",
        "stony_peaks",
        "stony_shore",
        "sulfur_caves",
        "sunflower_plains",
        "swamp",
        "taiga",
        "the_end",
        "the_void",
        "warm_ocean",
        "warped_forest",
        "windswept_forest",
        "windswept_gravelly_hills",
        "windswept_hills",
        "windswept_savanna",
        "wooded_badlands"
    };

    private static final Map<String, BiomeTile> TILES_BY_KEY;

    static {
        Map<String, BiomeTile> map = new HashMap<>(BIOME_KEYS.length * 2);
        for (int i = 0; i < BIOME_KEYS.length; i++) {
            String key = BIOME_KEYS[i];
            int col = i % GRID_COLS;
            int row = i / GRID_COLS;
            float x0 = col * CELL_SIZE + TILE_INSET;
            float y0 = row * CELL_SIZE + TILE_INSET;
            map.put(
                key,
                new BiomeTile(
                    key,
                    i,
                    x0 / ATLAS_WIDTH,
                    y0 / ATLAS_HEIGHT,
                    (x0 + TILE_SIZE) / ATLAS_WIDTH,
                    (y0 + TILE_SIZE) / ATLAS_HEIGHT
                )
            );
        }
        TILES_BY_KEY = Collections.unmodifiableMap(map);
    }

    private BiomeIconCatalog() {}

    /**
     * Resolves a biome identifier such as {@code "minecraft:cherry_grove"} or {@code "plains"}
     * to its packed atlas tile, or returns {@code null} for modded/unknown biomes.
     */
    public static @Nullable BiomeTile resolve(@Nullable String biomeId) {
        if (biomeId == null || biomeId.isBlank()) {
            return null;
        }
        String norm = biomeId.trim().toLowerCase(Locale.ROOT);
        int colon = norm.indexOf(':');
        if (colon >= 0) {
            String namespace = norm.substring(0, colon);
            if (!"minecraft".equals(namespace)) {
                return null;
            }
            norm = norm.substring(colon + 1);
        }
        norm = norm.replace('-', '_');
        return TILES_BY_KEY.get(norm);
    }

    public static int iconCount() {
        return TILES_BY_KEY.size();
    }
}
