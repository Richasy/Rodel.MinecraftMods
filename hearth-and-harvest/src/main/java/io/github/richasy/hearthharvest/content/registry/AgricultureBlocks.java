package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.agriculture.BuddingTomatoBlock;
import io.github.richasy.hearthharvest.content.agriculture.CabbageCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.CaveCarrotCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.ChiliCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlock;
import io.github.richasy.hearthharvest.content.agriculture.CornCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.FruitTreeGrowers;
import io.github.richasy.hearthharvest.content.agriculture.FruitTreeLeavesBlock;
import io.github.richasy.hearthharvest.content.agriculture.GrapeCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.MushroomColonyBlock;
import io.github.richasy.hearthharvest.content.agriculture.OnionCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.OrganicCompostBlock;
import io.github.richasy.hearthharvest.content.agriculture.PerennialBushCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.PlanterBoxBlock;
import io.github.richasy.hearthharvest.content.agriculture.RiceCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.RicePaniclesBlock;
import io.github.richasy.hearthharvest.content.agriculture.RichSoilBlock;
import io.github.richasy.hearthharvest.content.agriculture.RichSoilFarmlandBlock;
import io.github.richasy.hearthharvest.content.agriculture.SandyShrubBlock;
import io.github.richasy.hearthharvest.content.agriculture.ScarecrowBlock;
import io.github.richasy.hearthharvest.content.agriculture.SimpleHearthCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.TeaBushBlock;
import io.github.richasy.hearthharvest.content.agriculture.TomatoVineBlock;
import io.github.richasy.hearthharvest.content.agriculture.WildCornBlock;
import io.github.richasy.hearthharvest.content.agriculture.WildCropBlock;
import io.github.richasy.hearthharvest.content.agriculture.WildRiceBlock;
import io.github.richasy.hearthharvest.content.agriculture.WoodenTrellisBlock;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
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
    public static Block TEA_BUSH;
    public static Block CAVE_CARROT_CROP;
    public static Block CHILI_CROP;

    public static Block WILD_CABBAGES;
    public static Block WILD_ONIONS;
    public static Block WILD_TOMATOES;
    public static Block WILD_CARROTS;
    public static Block WILD_POTATOES;
    public static Block WILD_BEETROOTS;
    public static Block WILD_RICE;
    public static Block WILD_TEA_BUSH;
    public static Block WILD_CAVE_CARROTS;
    public static Block WILD_CHILI_BUSH;
    public static Block SANDY_SHRUB;

    public static Block CARROT_CRATE;
    public static Block POTATO_CRATE;
    public static Block BEETROOT_CRATE;
    public static Block CABBAGE_CRATE;
    public static Block TOMATO_CRATE;
    public static Block ONION_CRATE;
    public static Block RICE_BAG;

    // Phase 3 · Homestead facilities, Overworld crops, fruit trees & storage crates/bags
    public static Block COPPER_SPRINKLER;
    public static Block WOODEN_TRELLIS;
    public static Block PLANTER_BOX;
    public static Block SCARECROW;

    public static Block CORN_CROP;
    public static Block GRAPE_CROP;
    public static Block SOYBEAN_CROP;
    public static Block GARLIC_CROP;
    public static Block SWEET_POTATO_CROP;
    public static Block CUCUMBER_CROP;
    public static Block BELL_PEPPER_CROP;
    public static Block STRAWBERRY_BUSH;
    public static Block COFFEE_BUSH;

    public static Block WILD_CORN;
    public static Block WILD_GRAPES;
    public static Block WILD_SOYBEANS;
    public static Block WILD_GARLIC;
    public static Block WILD_SWEET_POTATOES;
    public static Block WILD_CUCUMBERS;
    public static Block WILD_BELL_PEPPERS;
    public static Block WILD_STRAWBERRIES;
    public static Block WILD_COFFEE_BUSH;

    public static Block LEMON_SAPLING;
    public static Block LEMON_LEAVES;
    public static Block PEACH_SAPLING;
    public static Block PEACH_LEAVES;

    public static Block CORN_CRATE;
    public static Block GRAPE_CRATE;
    public static Block SOYBEAN_BAG;
    public static Block GARLIC_CRATE;
    public static Block SWEET_POTATO_CRATE;
    public static Block CUCUMBER_CRATE;
    public static Block BELL_PEPPER_CRATE;
    public static Block STRAWBERRY_CRATE;
    public static Block COFFEE_BEAN_BAG;
    public static Block LEMON_CRATE;
    public static Block PEACH_CRATE;

    private AgricultureBlocks() {}

    public static void register() {
        ORGANIC_COMPOST = RegistryHelper.registerBlock(
            "organic_compost",
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(1.2F).sound(BlockSoundSets.GRAVEL).randomTicks(),
            OrganicCompostBlock::new
        );
        RICH_SOIL = RegistryHelper.registerBlock(
            "rich_soil",
            BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(0.6F).sound(BlockSoundSets.ROOTED_DIRT).randomTicks(),
            RichSoilBlock::new
        );
        RICH_SOIL_FARMLAND = RegistryHelper.registerBlock(
            "rich_soil_farmland",
            BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(0.6F).sound(BlockSoundSets.ROOTED_DIRT).randomTicks().noOcclusion(),
            RichSoilFarmlandBlock::new
        );

        BROWN_MUSHROOM_COLONY = RegistryHelper.registerBlock(
            "brown_mushroom_colony",
            cropProps().sound(BlockSoundSets.FUNGUS),
            props -> new MushroomColonyBlock(() -> Items.BROWN_MUSHROOM, props)
        );
        RED_MUSHROOM_COLONY = RegistryHelper.registerBlock(
            "red_mushroom_colony",
            cropProps().sound(BlockSoundSets.FUNGUS),
            props -> new MushroomColonyBlock(() -> Items.RED_MUSHROOM, props)
        );

        CABBAGE_CROP = RegistryHelper.registerBlock("cabbages", cropProps(), CabbageCropBlock::new);
        ONION_CROP = RegistryHelper.registerBlock("onions", cropProps(), OnionCropBlock::new);
        BUDDING_TOMATO_CROP = RegistryHelper.registerBlock("budding_tomatoes", cropProps(), BuddingTomatoBlock::new);
        TOMATO_CROP = RegistryHelper.registerBlock("tomatoes", cropProps(), TomatoVineBlock::new);
        RICE_CROP = RegistryHelper.registerBlock("rice", cropProps(), RiceCropBlock::new);
        RICE_CROP_PANICLES = RegistryHelper.registerBlock("rice_panicles", cropProps(), RicePaniclesBlock::new);
        TEA_BUSH = RegistryHelper.registerBlock("tea_bush", cropProps().sound(BlockSoundSets.SWEET_BERRY_BUSH), TeaBushBlock::new);
        CAVE_CARROT_CROP = RegistryHelper.registerBlock("cave_carrots", cropProps(), CaveCarrotCropBlock::new);
        CHILI_CROP = RegistryHelper.registerBlock("chili_peppers", cropProps(), ChiliCropBlock::new);

        WILD_CABBAGES = RegistryHelper.registerBlock("wild_cabbages", wildProps(), props -> new WildCropBlock(MobEffects.LUCK, 6.0F, true, props));
        WILD_ONIONS = RegistryHelper.registerBlock("wild_onions", wildProps(), props -> new WildCropBlock(MobEffects.FIRE_RESISTANCE, 6.0F, false, props));
        WILD_TOMATOES = RegistryHelper.registerBlock("wild_tomatoes", wildProps(), props -> new WildCropBlock(MobEffects.POISON, 10.0F, true, props));
        WILD_CARROTS = RegistryHelper.registerBlock("wild_carrots", wildProps(), props -> new WildCropBlock(MobEffects.NIGHT_VISION, 6.0F, false, props));
        WILD_POTATOES = RegistryHelper.registerBlock("wild_potatoes", wildProps(), props -> new WildCropBlock(MobEffects.WEAKNESS, 8.0F, false, props));
        WILD_BEETROOTS = RegistryHelper.registerBlock("wild_beetroots", wildProps(), props -> new WildCropBlock(MobEffects.WATER_BREATHING, 8.0F, true, props));
        WILD_RICE = RegistryHelper.registerBlock("wild_rice", wildProps(), WildRiceBlock::new);
        WILD_TEA_BUSH = RegistryHelper.registerBlock("wild_tea_bush", wildProps(), props -> new WildCropBlock(MobEffects.HASTE, 6.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_CAVE_CARROTS = RegistryHelper.registerBlock("wild_cave_carrots", wildProps(), props -> new WildCropBlock(MobEffects.NIGHT_VISION, 8.0F, WildCropBlock.SoilKind.CAVE_FLOOR, props));
        WILD_CHILI_BUSH = RegistryHelper.registerBlock("wild_chili_bush", wildProps(), props -> new WildCropBlock(MobEffects.FIRE_RESISTANCE, 8.0F, WildCropBlock.SoilKind.NETHER_FLOOR, props));
        SANDY_SHRUB = RegistryHelper.registerBlock("sandy_shrub", wildProps(), SandyShrubBlock::new);

        CARROT_CRATE = crate("carrot_crate", MapColor.COLOR_ORANGE);
        POTATO_CRATE = crate("potato_crate", MapColor.COLOR_YELLOW);
        BEETROOT_CRATE = crate("beetroot_crate", MapColor.COLOR_RED);
        CABBAGE_CRATE = crate("cabbage_crate", MapColor.COLOR_LIGHT_GREEN);
        TOMATO_CRATE = crate("tomato_crate", MapColor.COLOR_RED);
        ONION_CRATE = crate("onion_crate", MapColor.TERRACOTTA_YELLOW);
        RICE_BAG = RegistryHelper.registerBlock(
            "rice_bag",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.8F).sound(BlockSoundSets.WOOL),
            Block::new
        );

        // Phase 3 · Homestead efficiency & decorative facilities
        COPPER_SPRINKLER = RegistryHelper.registerBlock(
            "copper_sprinkler",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2.5F, 4.0F).sound(BlockSoundSets.COPPER).noOcclusion(),
            CopperSprinklerBlock::new
        );
        WOODEN_TRELLIS = RegistryHelper.registerBlock(
            "wooden_trellis",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.2F, 2.0F)
                .sound(BlockSoundSets.WOOD)
                .noOcclusion()
                .randomTicks()
                .lightLevel(WoodenTrellisBlock::lightEmission),
            WoodenTrellisBlock::new
        );
        PLANTER_BOX = RegistryHelper.registerBlock(
            "planter_box",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.6F, 2.5F).sound(BlockSoundSets.WOOD).randomTicks(),
            PlanterBoxBlock::new
        );
        SCARECROW = RegistryHelper.registerBlock(
            "scarecrow",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.0F, 1.5F).sound(BlockSoundSets.WOOD).noOcclusion(),
            ScarecrowBlock::new
        );

        // Phase 3 · Overworld crops & revitalized Jungle Coffee Bush
        CORN_CROP = RegistryHelper.registerBlock("corn_crop", cropProps(), CornCropBlock::new);
        GRAPE_CROP = RegistryHelper.registerBlock("grape_crop", cropProps().sound(BlockSoundSets.SWEET_BERRY_BUSH), GrapeCropBlock::new);
        SOYBEAN_CROP = RegistryHelper.registerBlock("soybean_crop", cropProps(), props -> new SimpleHearthCropBlock(() -> HearthItems.SOYBEAN, props));
        GARLIC_CROP = RegistryHelper.registerBlock("garlic_crop", cropProps(), props -> new SimpleHearthCropBlock(() -> HearthItems.GARLIC, props));
        SWEET_POTATO_CROP = RegistryHelper.registerBlock("sweet_potato_crop", cropProps(), props -> new SimpleHearthCropBlock(() -> HearthItems.SWEET_POTATO, props));
        CUCUMBER_CROP = RegistryHelper.registerBlock("cucumber_crop", cropProps(), props -> new SimpleHearthCropBlock(() -> HearthItems.CUCUMBER_SEEDS, props));
        BELL_PEPPER_CROP = RegistryHelper.registerBlock("bell_pepper_crop", cropProps(), props -> new SimpleHearthCropBlock(() -> HearthItems.BELL_PEPPER_SEEDS, props));
        STRAWBERRY_BUSH = RegistryHelper.registerBlock("strawberry_bush", cropProps().sound(BlockSoundSets.SWEET_BERRY_BUSH), props -> new PerennialBushCropBlock(() -> HearthItems.STRAWBERRY, props));
        COFFEE_BUSH = RegistryHelper.registerBlock("coffee_bush", cropProps().sound(BlockSoundSets.SWEET_BERRY_BUSH), props -> new PerennialBushCropBlock(() -> HearthItems.COFFEE_BEANS, props));

        // Phase 3 · Overworld wild flora
        WILD_CORN = RegistryHelper.registerBlock("wild_corn", wildProps(), WildCornBlock::new);
        WILD_GRAPES = RegistryHelper.registerBlock("wild_grapes", wildProps(), props -> new WildCropBlock(MobEffects.REGENERATION, 6.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_SOYBEANS = RegistryHelper.registerBlock("wild_soybeans", wildProps(), props -> new WildCropBlock(MobEffects.SATURATION, 4.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_GARLIC = RegistryHelper.registerBlock("wild_garlic", wildProps(), props -> new WildCropBlock(MobEffects.RESISTANCE, 6.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_SWEET_POTATOES = RegistryHelper.registerBlock("wild_sweet_potatoes", wildProps(), props -> new WildCropBlock(MobEffects.FIRE_RESISTANCE, 6.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_CUCUMBERS = RegistryHelper.registerBlock("wild_cucumbers", wildProps(), props -> new WildCropBlock(MobEffects.WATER_BREATHING, 6.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_BELL_PEPPERS = RegistryHelper.registerBlock("wild_bell_peppers", wildProps(), props -> new WildCropBlock(MobEffects.SPEED, 6.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_STRAWBERRIES = RegistryHelper.registerBlock("wild_strawberries", wildProps(), props -> new WildCropBlock(MobEffects.REGENERATION, 5.0F, WildCropBlock.SoilKind.DIRT, props));
        WILD_COFFEE_BUSH = RegistryHelper.registerBlock("wild_coffee_bush", wildProps(), props -> new WildCropBlock(MobEffects.SPEED, 8.0F, WildCropBlock.SoilKind.DIRT, props));

        // Phase 3 · Overworld orchard fruit trees (Lemon & Peach)
        LEMON_SAPLING = RegistryHelper.registerBlock(
            "lemon_sapling",
            cropProps().sound(BlockSoundSets.GRASS),
            props -> new SaplingBlock(FruitTreeGrowers.LEMON, props)
        );
        LEMON_LEAVES = RegistryHelper.registerBlock(
            "lemon_leaves",
            leavesProps(MapColor.PLANT),
            props -> new FruitTreeLeavesBlock(() -> HearthItems.LEMON, props)
        );
        PEACH_SAPLING = RegistryHelper.registerBlock(
            "peach_sapling",
            cropProps().sound(BlockSoundSets.GRASS),
            props -> new SaplingBlock(FruitTreeGrowers.PEACH, props)
        );
        PEACH_LEAVES = RegistryHelper.registerBlock(
            "peach_leaves",
            leavesProps(MapColor.COLOR_PINK),
            props -> new FruitTreeLeavesBlock(() -> HearthItems.PEACH, props)
        );

        // Phase 3 · New crop & fruit crates / bags
        CORN_CRATE = crate("corn_crate", MapColor.COLOR_YELLOW);
        GRAPE_CRATE = crate("grape_crate", MapColor.COLOR_PURPLE);
        SOYBEAN_BAG = bag("soybean_bag", MapColor.SAND);
        GARLIC_CRATE = crate("garlic_crate", MapColor.TERRACOTTA_WHITE);
        SWEET_POTATO_CRATE = crate("sweet_potato_crate", MapColor.TERRACOTTA_ORANGE);
        CUCUMBER_CRATE = crate("cucumber_crate", MapColor.COLOR_GREEN);
        BELL_PEPPER_CRATE = crate("bell_pepper_crate", MapColor.COLOR_RED);
        STRAWBERRY_CRATE = crate("strawberry_crate", MapColor.CRIMSON_NYLIUM);
        COFFEE_BEAN_BAG = bag("coffee_bean_bag", MapColor.COLOR_BROWN);
        LEMON_CRATE = crate("lemon_crate", MapColor.COLOR_YELLOW);
        PEACH_CRATE = crate("peach_crate", MapColor.COLOR_PINK);
    }

    private static Block crate(String id, MapColor color) {
        return RegistryHelper.registerBlock(
            id,
            BlockBehaviour.Properties.of().mapColor(color).strength(2.0F, 3.0F).sound(BlockSoundSets.WOOD),
            Block::new
        );
    }

    private static Block bag(String id, MapColor color) {
        return RegistryHelper.registerBlock(
            id,
            BlockBehaviour.Properties.of().mapColor(color).strength(0.8F).sound(BlockSoundSets.WOOL),
            Block::new
        );
    }

    private static BlockBehaviour.Properties leavesProps(MapColor color) {
        return BlockBehaviour.Properties.of()
            .mapColor(color)
            .strength(0.2F)
            .randomTicks()
            .sound(BlockSoundSets.GRASS)
            .noOcclusion()
            .isSuffocating((state, level, pos) -> false)
            .ignitedByLava()
            .pushReaction(PushReaction.POPPED)
            .isRedstoneConductor((state, level, pos) -> false);
    }

    private static BlockBehaviour.Properties cropProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.PLANT)
            .noCollision()
            .randomTicks()
            .instabreak()
            .sound(BlockSoundSets.CROP)
            .pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties wildProps() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.PLANT)
            .noCollision()
            .instabreak()
            .sound(BlockSoundSets.GRASS)
            .offsetType(BlockBehaviour.OffsetType.XZ)
            .pushReaction(PushReaction.POPPED);
    }
}
