package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.soil.SoilGrowthHook;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.workstation.HearthBlockEntities;
import io.github.richasy.hearthharvest.core.IrrigationCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Periodically applies a gentle, soft-capped crop growth boost around a placed {@link ScarecrowBlock}. */
public final class ScarecrowBlockEntity extends BlockEntity {
    public static final int AURA_INTERVAL_TICKS = 120;
    private int tickCounter;

    public ScarecrowBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.SCARECROW, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ScarecrowBlockEntity entity) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        entity.tickCounter++;
        if (entity.tickCounter % AURA_INTERVAL_TICKS != 0) {
            return;
        }
        HearthConfig.FarmingConfig farming = HearthConfigLoader.current().farming();
        applyAuraPulse(serverLevel, pos, farming.scarecrowRadius(), farming.scarecrowGrowthChance());
    }

    public static boolean applyAuraPulse(ServerLevel level, BlockPos origin, int radius, float baseChance) {
        if (baseChance <= 0.0F) {
            return false;
        }
        RandomSource random = level.getRandom();
        int span = radius * 2 + 1;
        for (int attempt = 0; attempt < 3; attempt++) {
            int dx = random.nextInt(span) - radius;
            int dz = random.nextInt(span) - radius;
            if (dx == 0 && dz == 0) {
                continue;
            }
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos targetPos = origin.offset(dx, dy, dz);
                BlockState targetState = level.getBlockState(targetPos);
                if (!targetState.is(HearthTags.Blocks.UNAFFECTED_BY_RICH_SOIL)
                    && targetState.getBlock() instanceof BonemealableBlock growable
                    && growable.isValidBonemealTarget(level, targetPos, targetState, BonemealSource.INTERACTION)) {
                    int nearbyScarecrows = countOverlappingScarecrows(level, targetPos, radius);
                    float auraChance = IrrigationCalculator.scarecrowEffectiveChance(baseChance, nearbyScarecrows);
                    float effective = SoilGrowthHook.effectiveChance(level, targetPos, targetState, auraChance);
                    if (effective > 0.0F && random.nextFloat() <= effective) {
                        growable.performBonemeal(level, random, targetPos, targetState, BonemealSource.INTERACTION);
                        level.sendParticles(
                            ParticleTypes.HAPPY_VILLAGER,
                            targetPos.getX() + 0.5,
                            targetPos.getY() + 0.55,
                            targetPos.getZ() + 0.5,
                            3,
                            0.25,
                            0.2,
                            0.25,
                            0.01
                        );
                        return true;
                    }
                    break;
                }
            }
        }
        return false;
    }

    private static int countOverlappingScarecrows(ServerLevel level, BlockPos targetPos, int radius) {
        int count = 0;
        for (BlockPos scan : BlockPos.betweenClosed(
            targetPos.getX() - radius,
            targetPos.getY() - 2,
            targetPos.getZ() - radius,
            targetPos.getX() + radius,
            targetPos.getY() + 2,
            targetPos.getZ() + radius
        )) {
            BlockState s = level.getBlockState(scan);
            if (s.is(HearthBlocks.SCARECROW) && s.getValue(ScarecrowBlock.HALF) == DoubleBlockHalf.LOWER) {
                count++;
                if (count >= 3) {
                    return 3;
                }
            }
        }
        return Math.max(1, count);
    }
}
