package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.soil.SoilGrowthHook;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Permanently hydrated, trampling-proof farmland tilled from Rich Soil with extensible bonus crop growth. */
public final class RichSoilFarmlandBlock extends FarmlandBlock {
    public RichSoilFarmlandBlock(Properties properties) {
        super(HearthBlocks.RICH_SOIL, properties);
        registerDefaultState(defaultBlockState().setValue(MOISTURE, MAX_MOISTURE));
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        entity.causeFallDamage(fallDistance, 1.0F, level.damageSources().fall());
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            turnToBaseBlock(null, state, level, pos);
            return;
        }
        if (state.getValue(MOISTURE) < MAX_MOISTURE) {
            level.setBlock(pos, state.setValue(MOISTURE, MAX_MOISTURE), Block.UPDATE_CLIENTS);
        }
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if (!aboveState.is(HearthTags.Blocks.UNAFFECTED_BY_RICH_SOIL) && aboveState.getBlock() instanceof BonemealableBlock growable) {
            float chance = SoilGrowthHook.effectiveChance(level, abovePos, aboveState, HearthConfigLoader.current().farming().richSoilFarmlandBonusGrowthChance());
            if (chance > 0.0F && random.nextFloat() <= chance && growable.isValidBonemealTarget(level, abovePos, aboveState, BonemealSource.INTERACTION)) {
                growable.performBonemeal(level, random, abovePos, aboveState, BonemealSource.INTERACTION);
                level.levelEvent(1505, abovePos, 0);
            }
        }
    }
}
