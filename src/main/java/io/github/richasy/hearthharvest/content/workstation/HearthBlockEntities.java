package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureRegistries;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlockEntity;
import io.github.richasy.hearthharvest.content.agriculture.ScarecrowBlockEntity;
import io.github.richasy.hearthharvest.content.building.CanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.WorkstationBlocks;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.ArrayList;
import java.util.List;

/** Block entity type registrations for all Hearth & Harvest kitchen workstations, storage, and canvas signs. */
public final class HearthBlockEntities {
    public static BlockEntityType<StoveBlockEntity> STOVE;
    public static BlockEntityType<CookingPotBlockEntity> COOKING_POT;
    public static BlockEntityType<KegBlockEntity> KEG;
    public static BlockEntityType<KettleBlockEntity> KETTLE;
    public static BlockEntityType<CrabTrapBlockEntity> CRAB_TRAP;
    public static BlockEntityType<CuttingBoardBlockEntity> CUTTING_BOARD;
    public static BlockEntityType<SkilletBlockEntity> SKILLET;
    public static BlockEntityType<CabinetBlockEntity> CABINET;
    public static BlockEntityType<BasketBlockEntity> BASKET;
    public static BlockEntityType<CanvasSignBlockEntity> CANVAS_SIGN;
    public static BlockEntityType<HangingCanvasSignBlockEntity> HANGING_CANVAS_SIGN;
    public static BlockEntityType<PlatedDishBlockEntity> PLATED_DISH;
    public static BlockEntityType<CopperSprinklerBlockEntity> COPPER_SPRINKLER;
    public static BlockEntityType<ScarecrowBlockEntity> SCARECROW;

    private HearthBlockEntities() {}

    public static void register() {
        STOVE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("stove"),
            FabricBlockEntityTypeBuilder.create(StoveBlockEntity::new, HearthBlocks.STOVE, HearthBlocks.NETHER_STOVE).build()
        );
        COOKING_POT = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("cooking_pot"),
            FabricBlockEntityTypeBuilder.create(CookingPotBlockEntity::new, HearthBlocks.COOKING_POT).build()
        );
        KEG = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("keg"),
            FabricBlockEntityTypeBuilder.create(KegBlockEntity::new, HearthBlocks.KEG).build()
        );
        KETTLE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("kettle"),
            FabricBlockEntityTypeBuilder.create(KettleBlockEntity::new, HearthBlocks.KETTLE).build()
        );
        CRAB_TRAP = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("crab_trap"),
            FabricBlockEntityTypeBuilder.create(CrabTrapBlockEntity::new, HearthBlocks.CRAB_TRAP).build()
        );
        CUTTING_BOARD = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("cutting_board"),
            FabricBlockEntityTypeBuilder.create(CuttingBoardBlockEntity::new, HearthBlocks.CUTTING_BOARD).build()
        );
        SKILLET = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("skillet"),
            FabricBlockEntityTypeBuilder.create(SkilletBlockEntity::new, HearthBlocks.SKILLET).build()
        );
        CABINET = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("cabinet"),
            FabricBlockEntityTypeBuilder.create(
                CabinetBlockEntity::new,
                WorkstationBlocks.allCabinets().toArray(Block[]::new)
            ).build()
        );
        BASKET = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("basket"),
            FabricBlockEntityTypeBuilder.create(BasketBlockEntity::new, HearthBlocks.BASKET, HearthBlocks.WOODEN_BASKET).build()
        );

        List<Block> canvasSignBlocks = new ArrayList<>();
        canvasSignBlocks.addAll(HearthBlocks.STANDING_CANVAS_SIGNS.values());
        canvasSignBlocks.addAll(HearthBlocks.WALL_CANVAS_SIGNS.values());
        CANVAS_SIGN = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("canvas_sign"),
            FabricBlockEntityTypeBuilder.create(CanvasSignBlockEntity::new, canvasSignBlocks.toArray(Block[]::new)).build()
        );

        List<Block> hangingSignBlocks = new ArrayList<>();
        hangingSignBlocks.addAll(HearthBlocks.HANGING_CANVAS_SIGNS.values());
        hangingSignBlocks.addAll(HearthBlocks.WALL_HANGING_CANVAS_SIGNS.values());
        HANGING_CANVAS_SIGN = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("hanging_canvas_sign"),
            FabricBlockEntityTypeBuilder.create(HangingCanvasSignBlockEntity::new, hangingSignBlocks.toArray(Block[]::new)).build()
        );
        PLATED_DISH = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("plated_dish"),
            FabricBlockEntityTypeBuilder.create(PlatedDishBlockEntity::new, HearthBlocks.PLATED_DISH).build()
        );
        COPPER_SPRINKLER = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("copper_sprinkler"),
            FabricBlockEntityTypeBuilder.create(CopperSprinklerBlockEntity::new, HearthBlocks.COPPER_SPRINKLER).build()
        );
        SCARECROW = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("scarecrow"),
            FabricBlockEntityTypeBuilder.create(ScarecrowBlockEntity::new, HearthBlocks.SCARECROW).build()
        );
        AquacultureRegistries.registerBlockEntities(
            HearthBlocks.TACKLE_BOX,
            HearthBlocks.POND_CORE,
            HearthBlocks.AQUACULTURE_CAGE,
            HearthBlocks.AQUARIUM_TANK,
            HearthBlocks.FISH_TROPHY_PLAQUE,
            HearthBlocks.CURIO_SHELF,
            HearthBlocks.SUNKEN_CRATE,
            HearthBlocks.MAGMA_LOCKBOX,
            HearthBlocks.VOID_COFFER
        );
    }
}
