package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.culinary.CheeseWheelBlock;
import io.github.richasy.hearthharvest.content.culinary.FeastBlock;
import io.github.richasy.hearthharvest.content.culinary.GleamingSaladBlock;
import io.github.richasy.hearthharvest.content.culinary.PieBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.RiceRollMedleyBlock;
import io.github.richasy.hearthharvest.content.culinary.UnripeCheeseWheelBlock;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Modular block catalog for placeable pies and multi-serving banquet feasts. */
public final class CulinaryBlocks {
    public static Block APPLE_PIE;
    public static Block SWEET_BERRY_CHEESECAKE;
    public static Block CHOCOLATE_PIE;
    public static Block PUMPKIN_PIE;

    public static Block ROAST_CHICKEN_BLOCK;
    public static Block STUFFED_PUMPKIN_BLOCK;
    public static Block HONEY_GLAZED_HAM_BLOCK;
    public static Block SHEPHERDS_PIE_BLOCK;
    public static Block RICE_ROLL_MEDLEY_BLOCK;
    public static Block GLEAMING_SALAD_BLOCK;
    public static Block PLATED_DISH;
    public static Block UNRIPE_FLAXEN_CHEESE_WHEEL;
    public static Block FLAXEN_CHEESE_WHEEL;
    public static Block UNRIPE_SCARLET_CHEESE_WHEEL;
    public static Block SCARLET_CHEESE_WHEEL;
    public static Block STRAWBERRY_CREAM_PIE;
    public static Block SWEET_POTATO_PIE;
    public static Block ORCHARD_HARVEST_FEAST_BLOCK;
    public static Block HARBOR_SEAFOOD_PLATTER_BLOCK;
    public static Block GOLDEN_ROE_QUICHE;

    private CulinaryBlocks() {}

    public static void register() {
        APPLE_PIE = RegistryHelper.registerBlock("apple_pie", pieProps(), props -> new PieBlock(() -> HearthItems.APPLE_PIE_SLICE, props));
        SWEET_BERRY_CHEESECAKE = RegistryHelper.registerBlock("sweet_berry_cheesecake", pieProps(), props -> new PieBlock(() -> HearthItems.SWEET_BERRY_CHEESECAKE_SLICE, props));
        CHOCOLATE_PIE = RegistryHelper.registerBlock("chocolate_pie", pieProps(), props -> new PieBlock(() -> HearthItems.CHOCOLATE_PIE_SLICE, props));
        PUMPKIN_PIE = RegistryHelper.registerBlock("pumpkin_pie", pieProps(), props -> new PieBlock(() -> HearthItems.PUMPKIN_PIE_SLICE, props));

        ROAST_CHICKEN_BLOCK = RegistryHelper.registerBlock("roast_chicken_block", feastProps(), props -> new FeastBlock(() -> HearthItems.ROAST_CHICKEN, true, props));
        STUFFED_PUMPKIN_BLOCK = RegistryHelper.registerBlock("stuffed_pumpkin_block", feastProps(), props -> new FeastBlock(() -> HearthItems.STUFFED_PUMPKIN, false, props));
        HONEY_GLAZED_HAM_BLOCK = RegistryHelper.registerBlock("honey_glazed_ham_block", feastProps(), props -> new FeastBlock(() -> HearthItems.HONEY_GLAZED_HAM, true, props));
        SHEPHERDS_PIE_BLOCK = RegistryHelper.registerBlock("shepherds_pie_block", feastProps(), props -> new FeastBlock(() -> HearthItems.SHEPHERDS_PIE, true, props));
        RICE_ROLL_MEDLEY_BLOCK = RegistryHelper.registerBlock("rice_roll_medley_block", feastProps(), RiceRollMedleyBlock::new);
        GLEAMING_SALAD_BLOCK = RegistryHelper.registerBlock(
            "gleaming_salad_block",
            feastProps().lightLevel(state -> state.getValue(FeastBlock.SERVINGS) * 3),
            GleamingSaladBlock::new
        );
        PLATED_DISH = RegistryHelper.registerBlock(
            "plated_dish",
            feastProps().strength(0.2F),
            PlatedDishBlock::new
        );
        FLAXEN_CHEESE_WHEEL = RegistryHelper.registerBlock(
            "flaxen_cheese_wheel",
            pieProps().mapColor(MapColor.COLOR_YELLOW),
            props -> new CheeseWheelBlock(() -> HearthItems.FLAXEN_CHEESE_WEDGE, props)
        );
        UNRIPE_FLAXEN_CHEESE_WHEEL = RegistryHelper.registerBlock(
            "unripe_flaxen_cheese_wheel",
            pieProps().mapColor(MapColor.SAND).randomTicks(),
            props -> new UnripeCheeseWheelBlock(() -> FLAXEN_CHEESE_WHEEL, false, props)
        );
        SCARLET_CHEESE_WHEEL = RegistryHelper.registerBlock(
            "scarlet_cheese_wheel",
            pieProps().mapColor(MapColor.COLOR_RED),
            props -> new CheeseWheelBlock(() -> HearthItems.SCARLET_CHEESE_WEDGE, props)
        );
        UNRIPE_SCARLET_CHEESE_WHEEL = RegistryHelper.registerBlock(
            "unripe_scarlet_cheese_wheel",
            pieProps().mapColor(MapColor.TERRACOTTA_RED).randomTicks(),
            props -> new UnripeCheeseWheelBlock(() -> SCARLET_CHEESE_WHEEL, true, props)
        );
        STRAWBERRY_CREAM_PIE = RegistryHelper.registerBlock(
            "strawberry_cream_pie",
            pieProps().mapColor(MapColor.COLOR_PINK),
            props -> new PieBlock(() -> HearthItems.STRAWBERRY_CREAM_PIE_SLICE, props)
        );
        SWEET_POTATO_PIE = RegistryHelper.registerBlock(
            "sweet_potato_pie",
            pieProps().mapColor(MapColor.TERRACOTTA_ORANGE),
            props -> new PieBlock(() -> HearthItems.SWEET_POTATO_PIE_SLICE, props)
        );
        ORCHARD_HARVEST_FEAST_BLOCK = RegistryHelper.registerBlock(
            "orchard_harvest_feast_block",
            feastProps(),
            props -> new FeastBlock(() -> HearthItems.ORCHARD_HARVEST_FEAST, true, props)
        );
        HARBOR_SEAFOOD_PLATTER_BLOCK = RegistryHelper.registerBlock(
            "harbor_seafood_platter_block",
            feastProps(),
            props -> new FeastBlock(() -> HearthItems.HARBOR_SEAFOOD_PLATTER, true, props)
        );
        GOLDEN_ROE_QUICHE = RegistryHelper.registerBlock(
            "golden_roe_quiche",
            pieProps().mapColor(MapColor.COLOR_YELLOW),
            props -> new PieBlock(() -> HearthItems.GOLDEN_ROE_QUICHE_SLICE, props)
        );
    }

    private static BlockBehaviour.Properties pieProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.SAND)
            .strength(0.5F)
            .sound(BlockSoundSets.WOOL)
            .noOcclusion()
            .pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties feastProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_WHITE)
            .strength(0.5F)
            .sound(BlockSoundSets.WOOD)
            .noOcclusion()
            .pushReaction(PushReaction.POPPED);
    }
}
