package io.github.richasy.hearthharvest.content.building;

import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rope fence gate matching Farmer's Delight custom leash-knot gate sounds and slender profile. */
public final class RopeFenceGateBlock extends FenceGateBlock {
    private static final VoxelShape Z_SHAPE = Block.box(0.0, 0.0, 7.0, 16.0, 14.0, 9.0);
    private static final VoxelShape X_SHAPE = Block.box(7.0, 0.0, 0.0, 9.0, 14.0, 16.0);
    private static final VoxelShape Z_COLLISION = Block.box(0.0, 0.0, 7.0, 16.0, 24.0, 9.0);
    private static final VoxelShape X_COLLISION = Block.box(7.0, 0.0, 0.0, 9.0, 24.0, 16.0);

    public RopeFenceGateBlock(Properties properties) {
        super(
            new WoodType(
                "hearthharvest_rope",
                BlockSetType.DEFAULT_WOOD,
                BlockSoundSets.WOOL,
                BlockSoundSets.WOOL,
                HearthSounds.BLOCK_ROPE_FENCE_GATE_CLOSE,
                HearthSounds.BLOCK_ROPE_FENCE_GATE_OPEN
            ),
            properties
        );
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OPEN)) {
            return Shapes.empty();
        }
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? Z_COLLISION : X_COLLISION;
    }
}
