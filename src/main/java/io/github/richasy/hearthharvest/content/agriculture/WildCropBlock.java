package io.github.richasy.hearthharvest.content.agriculture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Wild vegetable block generating across biomes and usable in suspicious stew. */
public final class WildCropBlock extends FlowerBlock {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0);
    private final boolean allowsSand;

    public WildCropBlock(Holder<MobEffect> stewEffect, float durationSeconds, boolean allowsSand, Properties properties) {
        super(stewEffect, durationSeconds, properties);
        this.allowsSand = allowsSand;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState floor, BlockGetter level, BlockPos pos) {
        if (allowsSand && (floor.is(BlockTags.SAND) || floor.is(BlockTags.TERRACOTTA))) {
            return true;
        }
        return floor.is(BlockTags.DIRT) || super.mayPlaceOn(floor, level, pos);
    }
}
