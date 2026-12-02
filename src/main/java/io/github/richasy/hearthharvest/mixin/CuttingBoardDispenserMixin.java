package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enables Dispensers facing a populated Cutting Board to automate tool-based cutting recipes. */
@Mixin(DispenserBlock.class)
public abstract class CuttingBoardDispenserMixin {
    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$cutOnFacingBoard(ServerLevel level, BlockState state, BlockPos pos, CallbackInfo ci) {
        if (!HearthConfigLoader.current().cooking().enableDispenserCuttingBoard()) {
            return;
        }
        Direction facing = state.getValue(DispenserBlock.FACING);
        BlockPos targetPos = pos.relative(facing);
        if (!(level.getBlockEntity(targetPos) instanceof CuttingBoardBlockEntity board) || board.isEmpty()) {
            return;
        }
        DispenserBlockEntity dispenser = level.getBlockEntity(pos, BlockEntityTypes.DISPENSER).orElse(null);
        if (dispenser == null) {
            return;
        }
        int slot = dispenser.getRandomSlot(level.getRandom());
        if (slot < 0) {
            return;
        }
        ItemStack tool = dispenser.getItem(slot);
        if (board.processItemUsingTool(tool, null, InteractionHand.MAIN_HAND)) {
            dispenser.setItem(slot, tool);
            level.levelEvent(1000, pos, 0);
            level.levelEvent(2000, pos, facing.get3DDataValue());
            ci.cancel();
        }
    }
}
