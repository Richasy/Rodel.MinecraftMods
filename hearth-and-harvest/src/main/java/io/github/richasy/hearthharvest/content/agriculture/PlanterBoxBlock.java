package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.soil.SoilGrowthHook;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Raised wooden garden planter filled with permanently moist, trample-proof Rich Soil.
 * Connects horizontally into balcony/courtyard beds and boosts crops above via {@link SoilGrowthHook}.
 */
public final class PlanterBoxBlock extends Block {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    public PlanterBoxBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
            .setValue(NORTH, false)
            .setValue(EAST, false)
            .setValue(SOUTH, false)
            .setValue(WEST, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return computeConnections(context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(
        BlockState state,
        LevelReader level,
        ScheduledTickAccess ticks,
        BlockPos pos,
        Direction direction,
        BlockPos neighborPos,
        BlockState neighborState,
        RandomSource random
    ) {
        return computeConnections(level, pos);
    }

    private BlockState computeConnections(LevelReader level, BlockPos pos) {
        return defaultBlockState()
            .setValue(NORTH, level.getBlockState(pos.north()).is(this))
            .setValue(EAST, level.getBlockState(pos.east()).is(this))
            .setValue(SOUTH, level.getBlockState(pos.south()).is(this))
            .setValue(WEST, level.getBlockState(pos.west()).is(this));
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if (!aboveState.is(HearthTags.Blocks.UNAFFECTED_BY_RICH_SOIL)
            && aboveState.getBlock() instanceof BonemealableBlock growable) {
            float chance = SoilGrowthHook.effectiveChance(
                level,
                abovePos,
                aboveState,
                HearthConfigLoader.current().farming().richSoilFarmlandBonusGrowthChance()
            );
            if (chance > 0.0F
                && random.nextFloat() <= chance
                && growable.isValidBonemealTarget(level, abovePos, aboveState, BonemealSource.INTERACTION)) {
                growable.performBonemeal(level, random, abovePos, aboveState, BonemealSource.INTERACTION);
                level.levelEvent(1505, abovePos, 0);
            }
        }
    }
}
