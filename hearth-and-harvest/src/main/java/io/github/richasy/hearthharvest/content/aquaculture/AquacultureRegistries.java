package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Central block entity and container menu registrations for v0.5.0 private-fishery,
 * blind-box unboxing, and trophy/curio display blocks.
 */
public final class AquacultureRegistries {
    public static BlockEntityType<TackleBoxBlockEntity> TACKLE_BOX;
    public static BlockEntityType<PondCoreBlockEntity> POND_CORE;
    public static BlockEntityType<AquacultureCageBlockEntity> AQUACULTURE_CAGE;
    public static BlockEntityType<AquariumTankBlockEntity> AQUARIUM_TANK;
    public static BlockEntityType<FishTrophyPlaqueBlockEntity> FISH_TROPHY_PLAQUE;
    public static BlockEntityType<CurioShelfBlockEntity> CURIO_SHELF;
    public static BlockEntityType<SunkenCrateBlockEntity> SUNKEN_CRATE;

    public static MenuType<TackleBoxMenu> TACKLE_BOX_MENU;
    public static MenuType<PondCoreMenu> POND_CORE_MENU;
    public static MenuType<AquacultureCageMenu> AQUACULTURE_CAGE_MENU;

    private AquacultureRegistries() {}

    /** Registers all v0.5.0 aquaculture, blind-box, and display block entity types. */
    public static void registerBlockEntities(
        Block tackleBox,
        Block pondCore,
        Block cage,
        Block aquarium,
        Block plaque,
        Block shelf,
        Block... crateBlocks
    ) {
        TACKLE_BOX = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("tackle_box"),
            FabricBlockEntityTypeBuilder.create(TackleBoxBlockEntity::new, tackleBox).build()
        );
        POND_CORE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("pond_core"),
            FabricBlockEntityTypeBuilder.create(PondCoreBlockEntity::new, pondCore).build()
        );
        AQUACULTURE_CAGE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("aquaculture_cage"),
            FabricBlockEntityTypeBuilder.create(AquacultureCageBlockEntity::new, cage).build()
        );
        AQUARIUM_TANK = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("aquarium_tank"),
            FabricBlockEntityTypeBuilder.create(AquariumTankBlockEntity::new, aquarium).build()
        );
        FISH_TROPHY_PLAQUE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("fish_trophy_plaque"),
            FabricBlockEntityTypeBuilder.create(FishTrophyPlaqueBlockEntity::new, plaque).build()
        );
        CURIO_SHELF = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("curio_shelf"),
            FabricBlockEntityTypeBuilder.create(CurioShelfBlockEntity::new, shelf).build()
        );
        SUNKEN_CRATE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("sunken_crate"),
            FabricBlockEntityTypeBuilder.create(SunkenCrateBlockEntity::new, crateBlocks).build()
        );
    }

    /** Registers all v0.5.0 aquaculture container menu types. */
    public static void registerMenus() {
        TACKLE_BOX_MENU = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("tackle_box"),
            new MenuType<>(TackleBoxMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
        POND_CORE_MENU = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("pond_core"),
            new MenuType<>(PondCoreMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
        AQUACULTURE_CAGE_MENU = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("aquaculture_cage"),
            new MenuType<>(AquacultureCageMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
    }
}
