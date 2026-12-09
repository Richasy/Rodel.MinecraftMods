package dev.richasy.terravista.mixin;

import dev.richasy.terravista.worldgen.full.RiverFlowData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
public abstract class FullFlowParticlesMixin {
    @Inject(method = "animateTick", at = @At("HEAD"))
    private void terravista$flowParticles(BlockState state, Level level, BlockPos position, RandomSource random,
                                          CallbackInfo callback) {
        if (!(state.getBlock() instanceof LiquidBlock) || !state.getFluidState().is(FluidTags.WATER)
                || !level.getBlockState(position.above()).isAir()) return;
        RiverFlowData flow = RiverFlowData.get(level.getChunk(position));
        if (flow == null || !flow.particles() || random.nextFloat() > 0.30f) return;
        int x = position.getX() & 15, z = position.getZ() & 15;
        float strength = flow.strength(x, z);
        if (strength <= 0) return;
        double angle = flow.radians(x, z);
        double wave = Math.sin(position.getX() * 0.4 + position.getZ() * 0.4 + level.getGameTime() * 0.15) * 0.03;
        double speed = (0.025 + random.nextDouble() * 0.02) * strength;
        double drift = (random.nextDouble() - 0.5) * 0.02 + wave;
        double vx = Math.cos(angle) * speed - Math.sin(angle) * drift;
        double vz = Math.sin(angle) * speed + Math.cos(angle) * drift;
        float roll = random.nextFloat();
        ParticleOptions particle = roll < 0.45f ? ParticleTypes.FISHING
                : roll < 0.75f ? ParticleTypes.DOLPHIN : ParticleTypes.SPLASH;
        level.addParticle(particle, position.getX() + random.nextDouble(),
                position.getY() + state.getFluidState().getHeight(level, position) + 0.15,
                position.getZ() + random.nextDouble(), vx, 0, vz);
    }
}
