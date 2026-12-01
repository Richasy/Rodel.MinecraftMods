package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.building.CanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.building.HangingCanvasSignBlockEntity;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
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
    public static BlockEntityType<CuttingBoardBlockEntity> CUTTING_BOARD;
    public static BlockEntityType<SkilletBlockEntity> SKILLET;
    public static BlockEntityType<CabinetBlockEntity> CABINET;
    public static BlockEntityType<BasketBlockEntity> BASKET;
    public static BlockEntityType<CanvasSignBlockEntity> CANVAS_SIGN;
    public static BlockEntityType<HangingCanvasSignBlockEntity> HANGING_CANVAS_SIGN;

    private HearthBlockEntities() {}

    public static void register() {
        STOVE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("stove"),
            FabricBlockEntityTypeBuilder.create(StoveBlockEntity::new, HearthBlocks.STOVE).build()
        );
        COOKING_POT = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            HearthHarvestApi.id("cooking_pot"),
            FabricBlockEntityTypeBuilder.create(CookingPotBlockEntity::new, HearthBlocks.COOKING_POT).build()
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
                HearthBlocks.OAK_CABINET,
                HearthBlocks.SPRUCE_CABINET,
                HearthBlocks.BIRCH_CABINET,
                HearthBlocks.JUNGLE_CABINET,
                HearthBlocks.ACACIA_CABINET,
                HearthBlocks.DARK_OAK_CABINET,
                HearthBlocks.MANGROVE_CABINET,
                HearthBlocks.CHERRY_CABINET,
                HearthBlocks.BAMBOO_CABINET,
                HearthBlocks.CRIMSON_CABINET,
                HearthBlocks.WARPED_CABINET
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
    }
}
