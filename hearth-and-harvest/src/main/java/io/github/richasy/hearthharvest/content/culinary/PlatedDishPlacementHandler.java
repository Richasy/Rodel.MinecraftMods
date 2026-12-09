package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.Optional;

/**
 * Fabric {@link UseBlockCallback} handler enabling Sneak + Right-Click 3D table plating for any
 * food or beverage registered/resolved in {@link CulinaryRegistry}, without extra item mixins.
 */
public final class PlatedDishPlacementHandler {
    private PlatedDishPlacementHandler() {}

    public static void register() {
        UseBlockCallback.EVENT.register(PlatedDishPlacementHandler::onUseBlock);
    }

    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (!HearthConfigLoader.current().culinary().enableFoodTablePlating()
            || HearthBlocks.PLATED_DISH == null
            || !player.isShiftKeyDown()
            || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            return InteractionResult.PASS;
        }
        // Preserve dedicated vanilla Pumpkin Pie sliceable block placement
        if (stack.is(Items.PUMPKIN_PIE) && HearthConfigLoader.current().culinary().enablePumpkinPieSneakPlace()) {
            return InteractionResult.PASS;
        }
        // If clicking an existing PlatedDishBlock directly, let PlatedDishBlock.useItemOn handle stacking
        if (level.getBlockState(hit.getBlockPos()).is(HearthBlocks.PLATED_DISH)) {
            return InteractionResult.PASS;
        }
        // Only plate on top faces of sturdy surfaces
        if (hit.getDirection() != Direction.UP) {
            return InteractionResult.PASS;
        }
        Optional<CulinaryFoodMetadata> metaOpt = CulinaryRegistry.resolve(stack);
        if (metaOpt.isEmpty() || !metaOpt.get().isPlaceableOnTable()) {
            return InteractionResult.PASS;
        }
        BlockPos targetPos = hit.getBlockPos().above();
        return tryPlaceDish(level, targetPos, player, stack, metaOpt.get().platingForm());
    }

    /** Places a single food/drink item as a {@link PlatedDishBlock} at {@code targetPos}. */
    public static InteractionResult tryPlaceDish(
        Level level,
        BlockPos targetPos,
        Player player,
        ItemStack stack,
        PlatingForm form
    ) {
        if (!form.isPlaceable() || HearthBlocks.PLATED_DISH == null) {
            return InteractionResult.PASS;
        }
        BlockState existing = level.getBlockState(targetPos);
        if (!existing.canBeReplaced()) {
            return InteractionResult.PASS;
        }
        BlockState dishState = HearthBlocks.PLATED_DISH.defaultBlockState()
            .setValue(PlatedDishBlock.FACING, player.getDirection().getOpposite())
            .setValue(PlatedDishBlock.FORM, form)
            .setValue(PlatedDishBlock.WATERLOGGED, level.getFluidState(targetPos).getType() == Fluids.WATER);

        if (!dishState.canSurvive(level, targetPos) || !level.isUnobstructed(dishState, targetPos, CollisionContext.of(player))) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            level.setBlock(targetPos, dishState, Block.UPDATE_ALL);
            if (level.getBlockEntity(targetPos) instanceof PlatedDishBlockEntity dishBe) {
                dishBe.setInitialFood(stack.copyWithCount(1));
            }
            level.playSound(
                null,
                targetPos,
                form == PlatingForm.BOTTLE ? SoundEvents.GLASS.placeSound().orElseThrow() : SoundEvents.WOOD.placeSound().orElseThrow(),
                SoundSource.BLOCKS,
                0.8F,
                1.05F
            );
            if (player instanceof ServerPlayer serverPlayer) {
                CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, targetPos, stack);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
