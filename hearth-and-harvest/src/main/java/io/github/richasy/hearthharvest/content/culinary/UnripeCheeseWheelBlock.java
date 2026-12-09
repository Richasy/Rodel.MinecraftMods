package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.FermentationCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/**
 * Static aging cheese wheel that matures over 3 stages into a sliceable {@link CheeseWheelBlock},
 * accelerated by its preferred 5-tier thermal cellar/hearth environment.
 */
public final class UnripeCheeseWheelBlock extends Block {
    public static final int MAX_AGING_STAGE = 2;
    public static final IntegerProperty AGING = IntegerProperty.create("aging", 0, MAX_AGING_STAGE);
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 6.0, 14.0);

    private final Supplier<Block> ripeBlock;
    private final boolean scarlet;

    public UnripeCheeseWheelBlock(Supplier<Block> ripeBlock, boolean scarlet, Properties properties) {
        super(properties);
        this.ripeBlock = ripeBlock;
        this.scarlet = scarlet;
        registerDefaultState(defaultBlockState().setValue(AGING, 0));
    }

    public boolean isScarlet() {
        return scarlet;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ThermalTier envTier = ThermalRegistry.sampleNeighborhood(level, pos).effectiveTier();
        float mult = FermentationCalculator.cheeseAgingMultiplier(envTier, scarlet);
        if (mult <= 0.0F) {
            return;
        }
        float chance = Math.min(1.0F, HearthConfigLoader.current().brewing().cheeseAgingChance() * mult);
        if (random.nextFloat() < chance) {
            advanceAging(level, pos, state);
        }
    }

    /** Advances one aging step, transforming into the ripe sliceable cheese wheel after stage 2. */
    public void advanceAging(ServerLevel level, BlockPos pos, BlockState state) {
        int stage = state.getValue(AGING);
        if (stage < MAX_AGING_STAGE) {
            level.setBlock(pos, state.setValue(AGING, stage + 1), Block.UPDATE_ALL);
        } else {
            level.setBlock(pos, ripeBlock.get().defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.SLIME_BLOCK.placeSound().orElseThrow(), SoundSource.BLOCKS, 0.5F, 1.3F);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() < 0.12F) {
            ThermalTier tier = ThermalRegistry.sampleNeighborhood(level, pos).effectiveTier();
            if (FermentationCalculator.cheeseAgingMultiplier(tier, scarlet) > 1.0F) {
                level.addParticle(
                    scarlet ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.SNOWFLAKE,
                    pos.getX() + 0.25 + random.nextDouble() * 0.5,
                    pos.getY() + 0.45,
                    pos.getZ() + 0.25 + random.nextDouble() * 0.5,
                    0.0,
                    0.01,
                    0.0
                );
            }
        }
    }
}
