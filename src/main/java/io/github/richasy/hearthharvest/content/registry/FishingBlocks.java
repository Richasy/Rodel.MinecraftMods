package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.aquaculture.AquacultureCageBlock;
import io.github.richasy.hearthharvest.content.aquaculture.AquariumTankBlock;
import io.github.richasy.hearthharvest.content.aquaculture.CurioShelfBlock;
import io.github.richasy.hearthharvest.content.aquaculture.FishTrophyPlaqueBlock;
import io.github.richasy.hearthharvest.content.aquaculture.PondCoreBlock;
import io.github.richasy.hearthharvest.content.aquaculture.SunkenCrateBlock;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlock;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Modular block catalog for v0.5.0 fishing, blind-box crates, private fishery, and display blocks. */
public final class FishingBlocks {
    public static Block TACKLE_BOX;
    public static Block POND_CORE;
    public static Block AQUACULTURE_CAGE;
    public static Block AQUARIUM_TANK;
    public static Block FISH_TROPHY_PLAQUE;
    public static Block CURIO_SHELF;
    public static Block SUNKEN_CRATE;
    public static Block MAGMA_LOCKBOX;
    public static Block VOID_COFFER;
    public static Block DRIFTWOOD_LOG;

    private FishingBlocks() {}

    public static void register() {
        TACKLE_BOX = RegistryHelper.registerBlock(
            "tackle_box",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(BlockSoundSets.WOOD).noOcclusion(),
            TackleBoxBlock::new
        );
        POND_CORE = RegistryHelper.registerBlock(
            "pond_core",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIAMOND)
                .strength(2.5F, 6.0F)
                .sound(BlockSoundSets.STONE)
                .noOcclusion()
                .lightLevel(state -> state.getValue(PondCoreBlock.HAS_GIFT) ? 10 : (state.getValue(PondCoreBlock.ECOLOGY_LEVEL) >= 3 ? 6 : 0)),
            PondCoreBlock::new
        );
        AQUACULTURE_CAGE = RegistryHelper.registerBlock(
            "aquaculture_cage",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.5F, 2.5F).sound(BlockSoundSets.BAMBOO_WOOD).noOcclusion(),
            AquacultureCageBlock::new
        );
        AQUARIUM_TANK = RegistryHelper.registerBlock(
            "aquarium_tank",
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.WATER)
                .strength(1.2F, 3.0F)
                .sound(BlockSoundSets.GLASS)
                .noOcclusion()
                .lightLevel(state -> state.getValue(AquariumTankBlock.GLOWING) ? 12 : 0),
            AquariumTankBlock::new
        );
        FISH_TROPHY_PLAQUE = RegistryHelper.registerBlock(
            "fish_trophy_plaque",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F, 2.0F).sound(BlockSoundSets.WOOD).noOcclusion(),
            FishTrophyPlaqueBlock::new
        );
        CURIO_SHELF = RegistryHelper.registerBlock(
            "curio_shelf",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.5F).sound(BlockSoundSets.WOOD).noOcclusion(),
            CurioShelfBlock::new
        );
        SUNKEN_CRATE = RegistryHelper.registerBlock(
            "sunken_crate",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.8F, 4.0F).sound(BlockSoundSets.WOOD).noOcclusion(),
            props -> new SunkenCrateBlock("hearthharvest:sunken_crate", props)
        );
        MAGMA_LOCKBOX = RegistryHelper.registerBlock(
            "magma_lockbox",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.5F, 6.0F).sound(BlockSoundSets.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 7),
            props -> new SunkenCrateBlock("hearthharvest:magma_lockbox", props)
        );
        VOID_COFFER = RegistryHelper.registerBlock(
            "void_coffer",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.5F, 6.0F).sound(BlockSoundSets.AMETHYST_BLOCK).noOcclusion().lightLevel(s -> 9),
            props -> new SunkenCrateBlock("hearthharvest:void_coffer", props)
        );
        DRIFTWOOD_LOG = RegistryHelper.registerBlock(
            "driftwood_log",
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.0F, 2.5F).sound(BlockSoundSets.WOOD),
            RotatedPillarBlock::new
        );
    }
}
