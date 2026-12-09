package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.soil.SoilGrowthHook;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.workstation.HearthBlockEntities;
import io.github.richasy.hearthharvest.core.IrrigationCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server/client ticker for {@link CopperSprinklerBlock}: keeps farmland within the configured
 * square radius saturated, gently advances crop growth via {@link SoilGrowthHook}, and emits
 * twin rotating water-spray particle streams on the client.
 */
public final class CopperSprinklerBlockEntity extends BlockEntity {
    private static final int HYDRATE_INTERVAL_TICKS = 20;
    private int tickCounter;

    public CopperSprinklerBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.COPPER_SPRINKLER, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CopperSprinklerBlockEntity entity) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        entity.tickCounter++;
        HearthConfig.FarmingConfig farming = HearthConfigLoader.current().farming();

        if (entity.tickCounter % HYDRATE_INTERVAL_TICKS == 0) {
            boolean shouldBeActive = CopperSprinklerBlock.isWateredBelow(serverLevel, pos) && !serverLevel.hasNeighborSignal(pos);
            if (state.getValue(CopperSprinklerBlock.ACTIVE) != shouldBeActive) {
                state = state.setValue(CopperSprinklerBlock.ACTIVE, shouldBeActive);
                serverLevel.setBlock(pos, state, Block.UPDATE_ALL);
            }
            if (shouldBeActive) {
                hydrateFarmland(serverLevel, pos, farming.sprinklerRadius());
            }
        }

        if (state.getValue(CopperSprinklerBlock.ACTIVE)
            && entity.tickCounter % farming.sprinklerGrowthIntervalTicks() == 0) {
            triggerGentleGrowthPulse(serverLevel, pos, farming.sprinklerRadius(), farming.sprinklerGrowthChance());
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, CopperSprinklerBlockEntity entity) {
        if (!state.getValue(CopperSprinklerBlock.ACTIVE)) {
            return;
        }
        long gameTime = level.getGameTime();
        if ((gameTime & 1L) != 0L) {
            return;
        }
        float angleDeg = IrrigationCalculator.sprinklerRotorDegrees(gameTime, 0.0F, true);
        double rad = Math.toRadians(angleDeg);
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.72;
        double cz = pos.getZ() + 0.5;
        for (int arm = 0; arm < 2; arm++) {
            double dirRad = rad + arm * Math.PI;
            double dx = Math.cos(dirRad);
            double dz = Math.sin(dirRad);
            level.addParticle(
                ParticleTypes.SPLASH,
                cx + dx * 0.34,
                cy,
                cz + dz * 0.34,
                dx * 0.24,
                0.16,
                dz * 0.24
            );
        }
    }

    /** Immediately saturates all farmland blocks within the sprinkler's 9x9 horizontal footprint. */
    public static int hydrateFarmland(ServerLevel level, BlockPos origin, int radius) {
        int hydrated = 0;
        for (BlockPos scan : BlockPos.betweenClosed(
            origin.getX() - radius,
            origin.getY() - 1,
            origin.getZ() - radius,
            origin.getX() + radius,
            origin.getY() + 1,
            origin.getZ() + radius
        )) {
            BlockState candidate = level.getBlockState(scan);
            if (candidate.getBlock() instanceof FarmlandBlock
                && candidate.hasProperty(FarmlandBlock.MOISTURE)
                && candidate.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
                level.setBlock(scan, candidate.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
                hydrated++;
            }
        }
        return hydrated;
    }

    private static void triggerGentleGrowthPulse(ServerLevel level, BlockPos origin, int radius, float baseChance) {
        if (baseChance <= 0.0F) {
            return;
        }
        RandomSource random = level.getRandom();
        int span = radius * 2 + 1;
        for (int attempt = 0; attempt < 2; attempt++) {
            int dx = random.nextInt(span) - radius;
            int dz = random.nextInt(span) - radius;
            if (dx == 0 && dz == 0) {
                continue;
            }
            for (int dy = 1; dy >= -1; dy--) {
                BlockPos targetPos = origin.offset(dx, dy, dz);
                BlockState targetState = level.getBlockState(targetPos);
                if (!targetState.is(HearthTags.Blocks.UNAFFECTED_BY_RICH_SOIL)
                    && targetState.getBlock() instanceof BonemealableBlock growable) {
                    float chance = SoilGrowthHook.effectiveChance(level, targetPos, targetState, baseChance);
                    if (chance > 0.0F
                        && random.nextFloat() <= chance
                        && growable.isValidBonemealTarget(level, targetPos, targetState, BonemealSource.INTERACTION)) {
                        growable.performBonemeal(level, random, targetPos, targetState, BonemealSource.INTERACTION);
                        level.sendParticles(
                            ParticleTypes.HAPPY_VILLAGER,
                            targetPos.getX() + 0.5,
                            targetPos.getY() + 0.45,
                            targetPos.getZ() + 0.5,
                            2,
                            0.2,
                            0.18,
                            0.2,
                            0.01
                        );
                    }
                    break;
                }
            }
        }
    }
}
