package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Allows players to place vanilla Pumpkin Pie as a sliceable block while sneaking. */
@Mixin(Item.class)
public abstract class PlacePumpkinPieMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$placeVanillaPumpkinPieOnSneak(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (!HearthConfigLoader.current().culinary().enablePumpkinPieSneakPlace() || HearthBlocks.PUMPKIN_PIE == null) {
            return;
        }
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        if (!stack.is(Items.PUMPKIN_PIE) || player == null || !player.isShiftKeyDown()) {
            return;
        }
        BlockPlaceContext placeContext = new BlockPlaceContext(context);
        if (!placeContext.canPlace()) {
            return;
        }
        Level level = placeContext.getLevel();
        BlockPos pos = placeContext.getClickedPos();
        BlockState state = HearthBlocks.PUMPKIN_PIE.getStateForPlacement(placeContext);
        if (state == null || !state.canSurvive(level, pos) || !level.isUnobstructed(state, pos, CollisionContext.of(player))) {
            return;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            BlockSoundSet soundSet = state.getSounds(level);
            soundSet.placeSound().ifPresent(sound ->
                level.playSound(null, pos, sound, SoundSource.BLOCKS, (soundSet.volume() + 1.0F) / 2.0F, soundSet.pitch() * 0.8F)
            );
            if (player instanceof ServerPlayer serverPlayer) {
                CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, pos, stack);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
