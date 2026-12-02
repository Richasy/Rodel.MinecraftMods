package io.github.richasy.hearthharvest.content.agriculture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Wild vegetable block generating across biomes and usable in suspicious stew. */
public final class WildCropBlock extends FlowerBlock {
    /** Soil placement group supported by a wild flora block. */
    public enum SoilKind {
        DIRT,
        SAND_AND_DIRT,
        CAVE_FLOOR,
        NETHER_FLOOR
    }

    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0);
    private final SoilKind soilKind;

    public WildCropBlock(Holder<MobEffect> stewEffect, float durationSeconds, boolean allowsSand, Properties properties) {
        this(stewEffect, durationSeconds, allowsSand ? SoilKind.SAND_AND_DIRT : SoilKind.DIRT, properties);
    }

    public WildCropBlock(Holder<MobEffect> stewEffect, float durationSeconds, SoilKind soilKind, Properties properties) {
        super(stewEffect, durationSeconds, properties);
        this.soilKind = soilKind;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        return switch (soilKind) {
            case DIRT -> floor.is(BlockTags.DIRT) || super.mayPlaceOn(floor, level, pos);
            case SAND_AND_DIRT -> floor.is(BlockTags.SAND) || floor.is(BlockTags.TERRACOTTA) || floor.is(BlockTags.DIRT) || super.mayPlaceOn(floor, level, pos);
            case CAVE_FLOOR -> floor.is(BlockTags.DIRT)
                || floor.is(Blocks.MOSS_BLOCK)
                || floor.is(Blocks.CLAY)
                || floor.is(Blocks.DRIPSTONE_BLOCK)
                || floor.is(BlockTags.BASE_STONE_OVERWORLD)
                || super.mayPlaceOn(floor, level, pos);
            case NETHER_FLOOR -> floor.is(BlockTags.NYLIUM)
                || floor.is(Blocks.NETHERRACK)
                || floor.is(Blocks.SOUL_SOIL)
                || floor.is(Blocks.SOUL_SAND)
                || floor.is(BlockTags.DIRT);
        };
    }
}
