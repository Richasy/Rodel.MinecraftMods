package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.culinary.FeastBlock;
import io.github.richasy.hearthharvest.content.culinary.GleamingSaladBlock;
import io.github.richasy.hearthharvest.content.culinary.PieBlock;
import io.github.richasy.hearthharvest.content.culinary.RiceRollMedleyBlock;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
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
    }

    private static BlockBehaviour.Properties pieProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.SAND)
            .strength(0.5F)
            .sound(SoundType.WOOL)
            .noOcclusion()
            .pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties feastProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_WHITE)
            .strength(0.5F)
            .sound(SoundType.WOOD)
            .noOcclusion()
            .pushReaction(PushReaction.POPPED);
    }
}
