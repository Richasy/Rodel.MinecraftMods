package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.content.building.BaleBlock;
import io.github.richasy.hearthharvest.content.building.CanvasRugBlock;
import io.github.richasy.hearthharvest.content.building.CanvasSignColor;
import io.github.richasy.hearthharvest.content.building.CeilingHangingCanvasSignBlock;
import io.github.richasy.hearthharvest.content.building.RopeBlock;
import io.github.richasy.hearthharvest.content.building.RopeFenceBlock;
import io.github.richasy.hearthharvest.content.building.RopeFenceGateBlock;
import io.github.richasy.hearthharvest.content.building.SafetyNetBlock;
import io.github.richasy.hearthharvest.content.building.StandingCanvasSignBlock;
import io.github.richasy.hearthharvest.content.building.TatamiBlock;
import io.github.richasy.hearthharvest.content.building.TatamiHalfMatBlock;
import io.github.richasy.hearthharvest.content.building.TatamiMatBlock;
import io.github.richasy.hearthharvest.content.building.WallCanvasSignBlock;
import io.github.richasy.hearthharvest.content.building.WallHangingCanvasSignBlock;
import io.github.richasy.hearthharvest.core.RegistryHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HayBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Modular block catalog for ropes, fences, safety nets, agricultural bales, tatami, canvas rugs, and canvas signs. */
public final class BuildingBlocks {
    public static Block ROPE;
    public static Block ROPE_FENCE;
    public static Block ROPE_FENCE_GATE;
    public static Block SAFETY_NET;
    public static Block STRAW_BALE;
    public static Block RICE_BALE;
    public static Block TATAMI;
    public static Block FULL_TATAMI_MAT;
    public static Block HALF_TATAMI_MAT;
    public static Block CANVAS_RUG;

    public static Map<CanvasSignColor, Block> STANDING_CANVAS_SIGNS = Map.of();
    public static Map<CanvasSignColor, Block> WALL_CANVAS_SIGNS = Map.of();
    public static Map<CanvasSignColor, Block> HANGING_CANVAS_SIGNS = Map.of();
    public static Map<CanvasSignColor, Block> WALL_HANGING_CANVAS_SIGNS = Map.of();

    private BuildingBlocks() {}

    public static void register() {
        ROPE = RegistryHelper.registerBlock(
            "rope",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).noCollision().strength(0.2F).sound(BlockSoundSets.WOOL),
            RopeBlock::new
        );
        ROPE_FENCE = RegistryHelper.registerBlock(
            "rope_fence",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(BlockSoundSets.WOOD).noOcclusion(),
            RopeFenceBlock::new
        );
        ROPE_FENCE_GATE = RegistryHelper.registerBlock(
            "rope_fence_gate",
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(BlockSoundSets.WOOD).noOcclusion(),
            RopeFenceGateBlock::new
        );
        SAFETY_NET = RegistryHelper.registerBlock(
            "safety_net",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.2F).sound(BlockSoundSets.WOOL).noOcclusion().bounceRestitution(0.66F),
            SafetyNetBlock::new
        );
        STRAW_BALE = RegistryHelper.registerBlock(
            "straw_bale",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F).sound(BlockSoundSets.GRASS),
            HayBlock::new
        );
        RICE_BALE = RegistryHelper.registerBlock(
            "rice_bale",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(0.5F).sound(BlockSoundSets.GRASS),
            BaleBlock::new
        );
        TATAMI = RegistryHelper.registerBlock(
            "tatami",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5F).sound(BlockSoundSets.GRASS),
            TatamiBlock::new
        );
        FULL_TATAMI_MAT = RegistryHelper.registerBlock(
            "full_tatami_mat",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.3F).sound(BlockSoundSets.GRASS).noOcclusion(),
            TatamiMatBlock::new
        );
        HALF_TATAMI_MAT = RegistryHelper.registerBlock(
            "half_tatami_mat",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.3F).sound(BlockSoundSets.GRASS).noOcclusion(),
            TatamiHalfMatBlock::new
        );
        CANVAS_RUG = RegistryHelper.registerBlock(
            "canvas_rug",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.2F).sound(BlockSoundSets.WOOL).noOcclusion(),
            CanvasRugBlock::new
        );

        EnumMap<CanvasSignColor, Block> standing = new EnumMap<>(CanvasSignColor.class);
        EnumMap<CanvasSignColor, Block> wall = new EnumMap<>(CanvasSignColor.class);
        EnumMap<CanvasSignColor, Block> hanging = new EnumMap<>(CanvasSignColor.class);
        EnumMap<CanvasSignColor, Block> wallHanging = new EnumMap<>(CanvasSignColor.class);

        for (CanvasSignColor color : CanvasSignColor.values()) {
            Block standingBlock = RegistryHelper.registerBlock(
                color.standingId(),
                BlockBehaviour.Properties.of().mapColor(color.mapColor()).forceSolidOn().noCollision().strength(1.0F).sound(BlockSoundSets.WOOD),
                props -> new StandingCanvasSignBlock(color, props)
            );
            Block wallBlock = RegistryHelper.registerBlock(
                color.wallId(),
                BlockBehaviour.Properties.of().mapColor(color.mapColor()).forceSolidOn().noCollision().strength(1.0F).sound(BlockSoundSets.WOOD),
                props -> new WallCanvasSignBlock(color, props)
            );
            Block hangingBlock = RegistryHelper.registerBlock(
                color.hangingId(),
                BlockBehaviour.Properties.of().mapColor(color.mapColor()).forceSolidOn().noCollision().strength(1.0F).sound(BlockSoundSets.HANGING_SIGN),
                props -> new CeilingHangingCanvasSignBlock(color, props)
            );
            Block wallHangingBlock = RegistryHelper.registerBlock(
                color.wallHangingId(),
                BlockBehaviour.Properties.of().mapColor(color.mapColor()).forceSolidOn().strength(1.0F).sound(BlockSoundSets.HANGING_SIGN).noOcclusion(),
                props -> new WallHangingCanvasSignBlock(color, props)
            );
            standing.put(color, standingBlock);
            wall.put(color, wallBlock);
            hanging.put(color, hangingBlock);
            wallHanging.put(color, wallHangingBlock);
        }

        STANDING_CANVAS_SIGNS = Collections.unmodifiableMap(standing);
        WALL_CANVAS_SIGNS = Collections.unmodifiableMap(wall);
        HANGING_CANVAS_SIGNS = Collections.unmodifiableMap(hanging);
        WALL_HANGING_CANVAS_SIGNS = Collections.unmodifiableMap(wallHanging);
    }
}
