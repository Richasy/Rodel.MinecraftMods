package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Tossable bait chum ball that dissolves on water, lava, or End void edges to spawn a live
 * {@link FishingShoalManager} shoal with splash particles and action-bar feedback.
 */
public class ChumBallItem extends Item {
    public ChumBallItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(8.0));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));

        BlockPos targetPos;
        FluidMedium medium = null;
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            FluidState fluid = level.getFluidState(hitPos);
            if (fluid.is(FluidTags.WATER)) {
                targetPos = hitPos;
                medium = FluidMedium.WATER;
            } else if (fluid.is(FluidTags.LAVA)) {
                targetPos = hitPos;
                medium = FluidMedium.LAVA;
            } else {
                BlockPos above = hitPos.relative(hit.getDirection());
                FluidState aboveFluid = level.getFluidState(above);
                if (aboveFluid.is(FluidTags.WATER)) {
                    targetPos = above;
                    medium = FluidMedium.WATER;
                } else if (aboveFluid.is(FluidTags.LAVA)) {
                    targetPos = above;
                    medium = FluidMedium.LAVA;
                } else {
                    targetPos = above;
                }
            }
        } else {
            targetPos = BlockPos.containing(end);
            if (level.dimension() == Level.END && level.getBlockState(targetPos).isAir()) {
                medium = FluidMedium.VOID;
            }
        }

        if (medium == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel serverLevel) {
            FishingShoalManager.spawnChumShoal(serverLevel, targetPos, medium);
            serverLevel.playSound(null, targetPos, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.PLAYERS, 0.85F, 1.15F);
            var particle = switch (medium) {
                case WATER -> ParticleTypes.SPLASH;
                case LAVA -> ParticleTypes.LAVA;
                case VOID -> ParticleTypes.PORTAL;
            };
            serverLevel.sendParticles(particle, targetPos.getX() + 0.5, targetPos.getY() + 0.9, targetPos.getZ() + 0.5, 18, 0.6, 0.25, 0.6, 0.06);
            player.sendOverlayMessage(Component.translatable("hearthharvest.fishing.chum_deployed").withStyle(ChatFormatting.AQUA));
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
