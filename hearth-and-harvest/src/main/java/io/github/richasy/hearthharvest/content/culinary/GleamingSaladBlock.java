package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shimmering 4-serving Gleaming Salad banquet bowl emitting golden sparkles while servings remain. */
public final class GleamingSaladBlock extends FeastBlock {
    private static final VoxelShape BOWL_SHAPE = Shapes.or(
        Block.box(3.0, 0.0, 3.0, 13.0, 2.0, 13.0),
        Block.box(2.0, 2.0, 2.0, 14.0, 6.0, 14.0)
    );

    public GleamingSaladBlock(Properties properties) {
        super(() -> HearthItems.GLEAMING_SALAD, true, properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BOWL_SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int servings = state.getValue(getServingsProperty());
        if (servings > 0 && random.nextFloat() < 0.05F * servings) {
            double x = pos.getX() + 0.5 + (random.nextDouble() * 0.5 - 0.25);
            double y = pos.getY() + 0.5;
            double z = pos.getZ() + 0.5 + (random.nextDouble() * 0.5 - 0.25);
            level.addParticle(ParticleTypes.WAX_OFF, x, y, z, 0.0, 0.02, 0.0);
        }
    }
}
