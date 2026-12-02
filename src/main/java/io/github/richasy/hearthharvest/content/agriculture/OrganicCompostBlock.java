package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.core.CompostCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Multi-stage organic compost block that matures into Rich Soil over random ticks. */
public final class OrganicCompostBlock extends Block {
    public static final int MAX_COMPOSTING_STAGE = CompostCalculator.MAX_STAGE;
    public static final IntegerProperty COMPOSTING = IntegerProperty.create("composting", 0, MAX_COMPOSTING_STAGE);

    public OrganicCompostBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(COMPOSTING, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COMPOSTING);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int activators = 0;
        boolean hasWater = false;
        for (BlockPos offset : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (offset.equals(pos)) {
                continue;
            }
            BlockState neighbor = level.getBlockState(offset);
            if (neighbor.is(HearthTags.Blocks.COMPOST_ACTIVATORS)) {
                activators++;
            }
            if (neighbor.getFluidState().is(FluidTags.WATER)) {
                hasWater = true;
            }
        }
        boolean sunlit = level.getBrightness(LightLayer.SKY, pos.above()) > 0;
        float chance = CompostCalculator.computeAdvancementChance(
            HearthConfigLoader.current().farming().organicCompostBaseChance(),
            activators,
            hasWater,
            sunlit
        );
        if (random.nextFloat() <= chance) {
            advanceStage(level, pos, state);
        }
    }

    public void advanceStage(ServerLevel level, BlockPos pos, BlockState state) {
        int stage = state.getValue(COMPOSTING);
        if (stage >= MAX_COMPOSTING_STAGE) {
            level.setBlock(pos, HearthBlocks.RICH_SOIL.defaultBlockState(), Block.UPDATE_ALL);
        } else {
            level.setBlock(pos, state.setValue(COMPOSTING, stage + 1), Block.UPDATE_ALL);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (random.nextInt(10) == 0) {
            level.addParticle(ParticleTypes.MYCELIUM, pos.getX() + random.nextDouble(), pos.getY() + 1.1, pos.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return CompostCalculator.comparatorSignal(state.getValue(COMPOSTING));
    }
}
