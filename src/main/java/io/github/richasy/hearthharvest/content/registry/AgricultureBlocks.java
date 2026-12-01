package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.agriculture.BuddingTomatoBlock;
import io.github.richasy.hearthharvest.content.agriculture.CabbageCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.MushroomColonyBlock;
import io.github.richasy.hearthharvest.content.agriculture.OnionCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.OrganicCompostBlock;
import io.github.richasy.hearthharvest.content.agriculture.RiceCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.RicePaniclesBlock;
import io.github.richasy.hearthharvest.content.agriculture.RichSoilBlock;
import io.github.richasy.hearthharvest.content.agriculture.RichSoilFarmlandBlock;
import io.github.richasy.hearthharvest.content.agriculture.SandyShrubBlock;
import io.github.richasy.hearthharvest.content.agriculture.TomatoVineBlock;
import io.github.richasy.hearthharvest.content.agriculture.WildCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.WildRiceBlock;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Modular block catalog for soils, crops, wild flora, mushroom colonies, and harvest crates. */
public final class AgricultureBlocks {
    public static Block ORGANIC_COMPOST;
    public static Block RICH_SOIL;
    public static Block RICH_SOIL_FARMLAND;

    public static Block BROWN_MUSHROOM_COLONY;
    public static Block RED_MUSHROOM_COLONY;

    public static Block CABBAGE_CROP;
    public static Block ONION_CROP;
    public static Block BUDDING_TOMATO_CROP;
    public static Block TOMATO_CROP;
    public static Block RICE_CROP;
    public static Block RICE_CROP_PANICLES;

    public static Block WILD_CABBAGES;
    public static Block WILD_ONIONS;
    public static Block WILD_TOMATOES;
    public static Block WILD_CARROTS;
    public static Block WILD_POTATOES;
    public static Block WILD_BEETROOTS;
    public static Block WILD_RICE;
    public static Block SANDY_SHRUB;

    public static Block CARROT_CRATE;
    public static Block POTATO_CRATE;
    public static Block BEETROOT_CRATE;
    public static Block CABBAGE_CRATE;
    public static Block TOMATO_CRATE;
    public static Block ONION_CRATE;
    public static Block RICE_BAG;

    private AgricultureBlocks() {}

    public static void register() {
        ORGANIC_COMPOST = RegistryHelper.registerBlock(
            "organic_compost",
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(1.2F).sound(SoundType.GRAVEL).randomTicks(),
            OrganicCompostBlock::new
        );
        RICH_SOIL = RegistryHelper.registerBlock(
            "rich_soil",
            BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(0.6F).sound(SoundType.ROOTED_DIRT).randomTicks(),
            RichSoilBlock::new
        );
        RICH_SOIL_FARMLAND = RegistryHelper.registerBlock(
            "rich_soil_farmland",
            BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(0.6F).sound(SoundType.ROOTED_DIRT).randomTicks().noOcclusion(),
            RichSoilFarmlandBlock::new
        );

        BROWN_MUSHROOM_COLONY = RegistryHelper.registerBlock(
            "brown_mushroom_colony",
            cropProps().sound(SoundType.FUNGUS),
            props -> new MushroomColonyBlock(() -> Items.BROWN_MUSHROOM, props)
        );
        RED_MUSHROOM_COLONY = RegistryHelper.registerBlock(
            "red_mushroom_colony",
            cropProps().sound(SoundType.FUNGUS),
            props -> new MushroomColonyBlock(() -> Items.RED_MUSHROOM, props)
        );

        CABBAGE_CROP = RegistryHelper.registerBlock("cabbages", cropProps(), CabbageCropBlock::new);
        ONION_CROP = RegistryHelper.registerBlock("onions", cropProps(), OnionCropBlock::new);
        BUDDING_TOMATO_CROP = RegistryHelper.registerBlock("budding_tomatoes", cropProps(), BuddingTomatoBlock::new);
        TOMATO_CROP = RegistryHelper.registerBlock("tomatoes", cropProps(), TomatoVineBlock::new);
        RICE_CROP = RegistryHelper.registerBlock("rice", cropProps(), RiceCropBlock::new);
        RICE_CROP_PANICLES = RegistryHelper.registerBlock("rice_panicles", cropProps(), RicePaniclesBlock::new);

        WILD_CABBAGES = RegistryHelper.registerBlock("wild_cabbages", wildProps(), props -> new WildCropBlock(MobEffects.LUCK, 6.0F, true, props));
        WILD_ONIONS = RegistryHelper.registerBlock("wild_onions", wildProps(), props -> new WildCropBlock(MobEffects.FIRE_RESISTANCE, 6.0F, false, props));
        WILD_TOMATOES = RegistryHelper.registerBlock("wild_tomatoes", wildProps(), props -> new WildCropBlock(MobEffects.POISON, 10.0F, true, props));
        WILD_CARROTS = RegistryHelper.registerBlock("wild_carrots", wildProps(), props -> new WildCropBlock(MobEffects.NIGHT_VISION, 6.0F, false, props));
        WILD_POTATOES = RegistryHelper.registerBlock("wild_potatoes", wildProps(), props -> new WildCropBlock(MobEffects.WEAKNESS, 8.0F, false, props));
        WILD_BEETROOTS = RegistryHelper.registerBlock("wild_beetroots", wildProps(), props -> new WildCropBlock(MobEffects.WATER_BREATHING, 8.0F, true, props));
        WILD_RICE = RegistryHelper.registerBlock("wild_rice", wildProps(), WildRiceBlock::new);
        SANDY_SHRUB = RegistryHelper.registerBlock("sandy_shrub", wildProps(), SandyShrubBlock::new);

        CARROT_CRATE = crate("carrot_crate", MapColor.COLOR_ORANGE);
        POTATO_CRATE = crate("potato_crate", MapColor.COLOR_YELLOW);
        BEETROOT_CRATE = crate("beetroot_crate", MapColor.COLOR_RED);
        CABBAGE_CRATE = crate("cabbage_crate", MapColor.COLOR_LIGHT_GREEN);
        TOMATO_CRATE = crate("tomato_crate", MapColor.COLOR_RED);
        ONION_CRATE = crate("onion_crate", MapColor.TERRACOTTA_YELLOW);
        RICE_BAG = RegistryHelper.registerBlock(
            "rice_bag",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.8F).sound(SoundType.WOOL),
            Block::new
        );
    }

    private static Block crate(String id, MapColor color) {
        return RegistryHelper.registerBlock(
            id,
            BlockBehaviour.Properties.of().mapColor(color).strength(2.0F, 3.0F).sound(SoundType.WOOD),
            Block::new
        );
    }

    private static BlockBehaviour.Properties cropProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.PLANT)
            .noCollision()
            .randomTicks()
            .instabreak()
            .sound(SoundType.CROP)
            .pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties wildProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.PLANT)
            .noCollision()
            .instabreak()
            .sound(SoundType.GRASS)
            .offsetType(BlockBehaviour.OffsetType.XZ)
            .pushReaction(PushReaction.POPPED);
    }
}
