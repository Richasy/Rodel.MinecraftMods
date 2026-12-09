package io.github.richasy.hearthharvest.api.fishing;

import io.github.richasy.hearthharvest.api.aquaculture.PondSubstrateKind;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Authoritative catalog of all 22 Hearth &amp; Harvest v0.5.0 fish species (18 curated species across
 * 6 tri-realm habitats + 4 enhanced vanilla species) plus public registration hook for add-ons.
 */
public final class FishSpeciesCatalog {
    private static final Map<String, FishSpeciesDef> BY_ID = new LinkedHashMap<>();
    private static final Map<String, FishSpeciesDef> BY_ITEM = new LinkedHashMap<>();

    static {
        // 1. Overworld Freshwater (3 new)
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:koi", "hearthharvest:koi",
            FishHabitat.FRESHWATER, FluidMedium.WATER, ThermalTier.CHILLY, ThermalTier.WARM,
            FishBehavior.SMOOTH, 2, 28, 78, 22, false, false, false,
            FishFilletKind.WHITE_FILLET, "hearthharvest:golden_roe", "hearthharvest:koi_scale",
            PondSubstrateKind.VEGETATION, 0xF26D3D, true
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:river_trout", "hearthharvest:river_trout",
            FishHabitat.FRESHWATER, FluidMedium.WATER, ThermalTier.CHILLY, ThermalTier.AMBIENT,
            FishBehavior.SMOOTH, 1, 24, 65, 36, false, false, false,
            FishFilletKind.WHITE_FILLET, "hearthharvest:fish_roe", "hearthharvest:white_pearl",
            PondSubstrateKind.VEGETATION, 0x72A68C, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:swamp_catfish", "hearthharvest:swamp_catfish",
            FishHabitat.FRESHWATER, FluidMedium.WATER, ThermalTier.AMBIENT, ThermalTier.WARM,
            FishBehavior.SINKER, 3, 45, 130, 24, true, true, false,
            FishFilletKind.WHITE_FILLET, "hearthharvest:fish_roe", "hearthharvest:driftwood_log",
            PondSubstrateKind.VEGETATION, 0x616B4A, false
        ));

        // 2. Overworld Shallow & Warm Ocean (3 new)
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:bluefin_tuna", "hearthharvest:bluefin_tuna",
            FishHabitat.OCEAN, FluidMedium.WATER, ThermalTier.CHILLY, ThermalTier.AMBIENT,
            FishBehavior.DART, 4, 85, 220, 14, false, false, false,
            FishFilletKind.FATTY_FILLET, "hearthharvest:golden_roe", "hearthharvest:black_pearl",
            PondSubstrateKind.CORAL, 0x2F5F99, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:red_snapper", "hearthharvest:red_snapper",
            FishHabitat.OCEAN, FluidMedium.WATER, ThermalTier.AMBIENT, ThermalTier.WARM,
            FishBehavior.SMOOTH, 2, 30, 82, 32, false, false, false,
            FishFilletKind.WHITE_FILLET, "hearthharvest:fish_roe", "hearthharvest:sea_salt",
            PondSubstrateKind.CORAL, 0xDF5C4B, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:coral_butterflyfish", "hearthharvest:coral_butterflyfish",
            FishHabitat.OCEAN, FluidMedium.WATER, ThermalTier.WARM, ThermalTier.WARM,
            FishBehavior.FLOATER, 2, 12, 34, 26, false, false, false,
            FishFilletKind.WHITE_FILLET, "hearthharvest:fish_roe", "hearthharvest:white_pearl",
            PondSubstrateKind.CORAL, 0xF5D042, true
        ));

        // 3. Cold & Frozen Seas (3 new)
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:frost_salmon", "hearthharvest:frost_salmon",
            FishHabitat.COLD_SEA, FluidMedium.WATER, ThermalTier.FRIGID, ThermalTier.CHILLY,
            FishBehavior.DART, 3, 45, 115, 28, false, false, false,
            FishFilletKind.FATTY_FILLET, "hearthharvest:golden_roe", "hearthharvest:sea_salt",
            PondSubstrateKind.ICE, 0x9CD6F5, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:glacial_lanternfish", "hearthharvest:glacial_lanternfish",
            FishHabitat.COLD_SEA, FluidMedium.WATER, ThermalTier.FRIGID, ThermalTier.CHILLY,
            FishBehavior.FLOATER, 3, 18, 46, 20, true, false, true,
            FishFilletKind.WHITE_FILLET, "hearthharvest:fish_roe", "hearthharvest:frost_gel",
            PondSubstrateKind.ICE, 0x5EE8FF, true
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:sea_urchin", "hearthharvest:sea_urchin",
            FishHabitat.COLD_SEA, FluidMedium.WATER, ThermalTier.FRIGID, ThermalTier.CHILLY,
            FishBehavior.SINKER, 2, 10, 26, 22, false, false, false,
            FishFilletKind.NONE, "hearthharvest:golden_roe", "hearthharvest:white_pearl",
            PondSubstrateKind.ICE, 0x5B2E6E, false
        ));

        // 4. Subterranean Cave Lakes (3 new)
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:crystal_cavefish", "hearthharvest:crystal_cavefish",
            FishHabitat.CAVE, FluidMedium.WATER, ThermalTier.CHILLY, ThermalTier.AMBIENT,
            FishBehavior.FLOATER, 2, 16, 44, 28, false, false, true,
            FishFilletKind.WHITE_FILLET, "hearthharvest:fish_roe", "minecraft:amethyst_shard",
            PondSubstrateKind.CRYSTAL, 0xB882F5, true
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:moss_eel", "hearthharvest:moss_eel",
            FishHabitat.CAVE, FluidMedium.WATER, ThermalTier.CHILLY, ThermalTier.AMBIENT,
            FishBehavior.SINKER, 3, 55, 145, 26, false, false, false,
            FishFilletKind.EEL_CUT, "hearthharvest:fish_roe", "minecraft:moss_block",
            PondSubstrateKind.VEGETATION, 0x5E9E47, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:abyssal_flounder", "hearthharvest:abyssal_flounder",
            FishHabitat.CAVE, FluidMedium.WATER, ThermalTier.FRIGID, ThermalTier.CHILLY,
            FishBehavior.ELUSIVE, 5, 60, 165, 12, true, false, true,
            FishFilletKind.WHITE_FILLET, "hearthharvest:golden_roe", "hearthharvest:black_pearl",
            PondSubstrateKind.CRYSTAL, 0x1E5E6E, false
        ));

        // 5. Nether Lava Oceans & Soul Valleys (3 new)
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:magma_carp", "hearthharvest:magma_carp",
            FishHabitat.NETHER_LAVA, FluidMedium.LAVA, ThermalTier.SCORCHING, ThermalTier.SCORCHING,
            FishBehavior.SMOOTH, 3, 35, 95, 34, false, false, true,
            FishFilletKind.MAGMA_CUT, "hearthharvest:golden_roe", "hearthharvest:ember_fish_oil",
            PondSubstrateKind.VOLCANIC, 0xF06824, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:basalt_eel", "hearthharvest:basalt_eel",
            FishHabitat.NETHER_LAVA, FluidMedium.LAVA, ThermalTier.SCORCHING, ThermalTier.SCORCHING,
            FishBehavior.DART, 4, 70, 185, 22, false, false, false,
            FishFilletKind.EEL_CUT, "hearthharvest:fish_roe", "hearthharvest:ember_fish_oil",
            PondSubstrateKind.VOLCANIC, 0x4A444F, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:soul_lanternfish", "hearthharvest:soul_lanternfish",
            FishHabitat.NETHER_LAVA, FluidMedium.LAVA, ThermalTier.SCORCHING, ThermalTier.SCORCHING,
            FishBehavior.ELUSIVE, 4, 22, 60, 18, false, false, true,
            FishFilletKind.MAGMA_CUT, "hearthharvest:golden_roe", "minecraft:quartz",
            PondSubstrateKind.VOLCANIC, 0x3FD6E6, true
        ));

        // 6. End Void & Chorus Islands (3 new)
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:chorus_koi", "hearthharvest:chorus_koi",
            FishHabitat.END_VOID, FluidMedium.VOID, ThermalTier.FRIGID, ThermalTier.AMBIENT,
            FishBehavior.FLOATER, 3, 32, 92, 32, false, false, true,
            FishFilletKind.VOID_FILLET, "hearthharvest:golden_roe", "minecraft:chorus_fruit",
            PondSubstrateKind.END, 0xC675E8, true
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:void_jelly", "hearthharvest:void_jelly",
            FishHabitat.END_VOID, FluidMedium.VOID, ThermalTier.FRIGID, ThermalTier.AMBIENT,
            FishBehavior.FLOATER, 4, 25, 70, 24, false, false, true,
            FishFilletKind.VOID_FILLET, "hearthharvest:fish_roe", "hearthharvest:void_gel",
            PondSubstrateKind.END, 0x9B52FF, true
        ));
        registerBuiltIn(new FishSpeciesDef(
            "hearthharvest:starlight_ray", "hearthharvest:starlight_ray",
            FishHabitat.END_VOID, FluidMedium.VOID, ThermalTier.FRIGID, ThermalTier.AMBIENT,
            FishBehavior.ELUSIVE, 5, 110, 260, 10, false, false, true,
            FishFilletKind.VOID_FILLET, "hearthharvest:golden_roe", "hearthharvest:neptune_pearl",
            PondSubstrateKind.END, 0xE8D878, true
        ));

        // 7. Vanilla Enhanced Species (4 vanilla fish woven seamlessly into the full ecosystem)
        registerBuiltIn(new FishSpeciesDef(
            "minecraft:cod", "minecraft:cod",
            FishHabitat.OCEAN, FluidMedium.WATER, ThermalTier.CHILLY, ThermalTier.AMBIENT,
            FishBehavior.SMOOTH, 1, 25, 70, 40, false, false, false,
            FishFilletKind.COD_SLICE, "hearthharvest:fish_roe", "hearthharvest:sea_salt",
            PondSubstrateKind.VEGETATION, 0xB8A684, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "minecraft:salmon", "minecraft:salmon",
            FishHabitat.FRESHWATER, FluidMedium.WATER, ThermalTier.CHILLY, ThermalTier.AMBIENT,
            FishBehavior.DART, 2, 35, 95, 34, false, false, false,
            FishFilletKind.SALMON_SLICE, "hearthharvest:fish_roe", "hearthharvest:white_pearl",
            PondSubstrateKind.VEGETATION, 0xC95948, false
        ));
        registerBuiltIn(new FishSpeciesDef(
            "minecraft:tropical_fish", "minecraft:tropical_fish",
            FishHabitat.OCEAN, FluidMedium.WATER, ThermalTier.AMBIENT, ThermalTier.WARM,
            FishBehavior.FLOATER, 1, 10, 28, 30, false, false, false,
            FishFilletKind.WHITE_FILLET, "hearthharvest:fish_roe", "hearthharvest:conch_shell",
            PondSubstrateKind.CORAL, 0xF08A38, true
        ));
        registerBuiltIn(new FishSpeciesDef(
            "minecraft:pufferfish", "minecraft:pufferfish",
            FishHabitat.OCEAN, FluidMedium.WATER, ThermalTier.AMBIENT, ThermalTier.WARM,
            FishBehavior.SINKER, 3, 18, 45, 20, false, false, false,
            FishFilletKind.NONE, "hearthharvest:fish_roe", "hearthharvest:scallop_shell",
            PondSubstrateKind.CORAL, 0xE6C85A, true
        ));
    }

    private FishSpeciesCatalog() {}

    private static void registerBuiltIn(FishSpeciesDef def) {
        BY_ID.put(def.id(), def);
        BY_ITEM.put(def.itemId(), def);
    }

    /** Public add-on hook to register additional custom fish species. */
    public static synchronized void register(FishSpeciesDef def) {
        if (def == null || def.id() == null || def.id().isBlank()) {
            throw new IllegalArgumentException("FishSpeciesDef and id must be non-blank");
        }
        BY_ID.put(def.id(), def);
        if (def.itemId() != null && !def.itemId().isBlank()) {
            BY_ITEM.put(def.itemId(), def);
        }
    }

    public static Optional<FishSpeciesDef> byId(String id) {
        return Optional.ofNullable(id == null ? null : BY_ID.get(id));
    }

    public static Optional<FishSpeciesDef> byItemId(String itemId) {
        return Optional.ofNullable(itemId == null ? null : BY_ITEM.get(itemId));
    }

    public static List<FishSpeciesDef> all() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }

    public static List<FishSpeciesDef> byHabitat(FishHabitat habitat) {
        List<FishSpeciesDef> result = new ArrayList<>();
        for (FishSpeciesDef def : BY_ID.values()) {
            if (def.habitat() == habitat) {
                result.add(def);
            }
        }
        return List.copyOf(result);
    }

    public static List<FishSpeciesDef> byFluid(FluidMedium fluid) {
        List<FishSpeciesDef> result = new ArrayList<>();
        for (FishSpeciesDef def : BY_ID.values()) {
            if (def.fluid() == fluid) {
                result.add(def);
            }
        }
        return List.copyOf(result);
    }

    public static int size() {
        return BY_ID.size();
    }
}
