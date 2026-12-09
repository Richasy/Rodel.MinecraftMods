package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.workstation.BasketBlock;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.KegBlock;
import io.github.richasy.hearthharvest.content.workstation.KettleBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.List;

/** Modular block catalog for kitchen workstations, utensils, and pantry storage. */
public final class WorkstationBlocks {
    public static Block STOVE;
    public static Block NETHER_STOVE;
    public static Block COOKING_POT;
    public static Block KEG;
    public static Block KETTLE;
    public static Block CRAB_TRAP;
    public static Block CUTTING_BOARD;
    public static Block SKILLET;
    public static Block BASKET;
    public static Block WOODEN_BASKET;

    public static Block OAK_CABINET;
    public static Block SPRUCE_CABINET;
    public static Block BIRCH_CABINET;
    public static Block JUNGLE_CABINET;
    public static Block ACACIA_CABINET;
    public static Block DARK_OAK_CABINET;
    public static Block MANGROVE_CABINET;
    public static Block CHERRY_CABINET;
    public static Block PALE_OAK_CABINET;
    public static Block BAMBOO_CABINET;
    public static Block CRIMSON_CABINET;
    public static Block WARPED_CABINET;

    private WorkstationBlocks() {}

    public static void register() {
        STOVE = RegistryHelper.registerBlock(
            "stove",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_RED)
                .strength(2.5F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(BlockSoundSets.STONE)
                .lightLevel(state -> state.getValue(StoveBlock.LIT) ? 13 : 0),
            props -> new StoveBlock(props, false)
        );
        NETHER_STOVE = RegistryHelper.registerBlock(
            "nether_stove",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(3.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(BlockSoundSets.DEEPSLATE_BRICKS)
                .lightLevel(state -> state.getValue(StoveBlock.LIT) ? 14 : 0),
            props -> new StoveBlock(props, true)
        );
        COOKING_POT = RegistryHelper.registerBlock(
            "cooking_pot",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(0.5F, 6.0F)
                .sound(BlockSoundSets.LANTERN)
                .noOcclusion(),
            CookingPotBlock::new
        );
        KEG = RegistryHelper.registerBlock(
            "keg",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0F, 3.0F)
                .sound(BlockSoundSets.WOOD)
                .noOcclusion(),
            KegBlock::new
        );
        KETTLE = RegistryHelper.registerBlock(
            "kettle",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .strength(0.5F, 5.0F)
                .sound(BlockSoundSets.COPPER)
                .noOcclusion(),
            KettleBlock::new
        );
        CRAB_TRAP = RegistryHelper.registerBlock(
            "crab_trap",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F, 2.0F)
                .sound(BlockSoundSets.WOOD)
                .noOcclusion(),
            CrabTrapBlock::new
        );
        CUTTING_BOARD = RegistryHelper.registerBlock(
            "cutting_board",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0F)
                .sound(BlockSoundSets.WOOD)
                .noOcclusion(),
            CuttingBoardBlock::new
        );
        SKILLET = RegistryHelper.registerBlock(
            "skillet",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(0.5F, 6.0F)
                .sound(BlockSoundSets.LANTERN)
                .noOcclusion(),
            SkilletBlock::new
        );
        BASKET = RegistryHelper.registerBlock(
            "basket",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F)
                .sound(BlockSoundSets.BAMBOO_WOOD)
                .noOcclusion(),
            BasketBlock::new
        );
        WOODEN_BASKET = RegistryHelper.registerBlock(
            "wooden_basket",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F)
                .sound(BlockSoundSets.WOOD)
                .noOcclusion(),
            BasketBlock::new
        );

        OAK_CABINET = cabinet("oak_cabinet", MapColor.WOOD, BlockSoundSets.WOOD);
        SPRUCE_CABINET = cabinet("spruce_cabinet", MapColor.PODZOL, BlockSoundSets.WOOD);
        BIRCH_CABINET = cabinet("birch_cabinet", MapColor.SAND, BlockSoundSets.WOOD);
        JUNGLE_CABINET = cabinet("jungle_cabinet", MapColor.DIRT, BlockSoundSets.WOOD);
        ACACIA_CABINET = cabinet("acacia_cabinet", MapColor.COLOR_ORANGE, BlockSoundSets.WOOD);
        DARK_OAK_CABINET = cabinet("dark_oak_cabinet", MapColor.COLOR_BROWN, BlockSoundSets.WOOD);
        MANGROVE_CABINET = cabinet("mangrove_cabinet", MapColor.COLOR_RED, BlockSoundSets.WOOD);
        CHERRY_CABINET = cabinet("cherry_cabinet", MapColor.TERRACOTTA_WHITE, BlockSoundSets.CHERRY_WOOD);
        PALE_OAK_CABINET = cabinet("pale_oak_cabinet", MapColor.QUARTZ, BlockSoundSets.WOOD);
        BAMBOO_CABINET = cabinet("bamboo_cabinet", MapColor.COLOR_YELLOW, BlockSoundSets.BAMBOO_WOOD);
        CRIMSON_CABINET = cabinet("crimson_cabinet", MapColor.CRIMSON_STEM, BlockSoundSets.NETHER_WOOD);
        WARPED_CABINET = cabinet("warped_cabinet", MapColor.WARPED_STEM, BlockSoundSets.NETHER_WOOD);
    }

    public static List<Block> allCabinets() {
        return List.of(
            OAK_CABINET, SPRUCE_CABINET, BIRCH_CABINET, JUNGLE_CABINET, ACACIA_CABINET,
            DARK_OAK_CABINET, MANGROVE_CABINET, CHERRY_CABINET, PALE_OAK_CABINET, BAMBOO_CABINET,
            CRIMSON_CABINET, WARPED_CABINET
        );
    }

    private static Block cabinet(String id, MapColor color, ResourceKey<BlockSoundSet> sound) {
        return RegistryHelper.registerBlock(
            id,
            BlockBehaviour.Properties.of().mapColor(color).strength(2.5F).sound(sound),
            CabinetBlock::new
        );
    }
}
