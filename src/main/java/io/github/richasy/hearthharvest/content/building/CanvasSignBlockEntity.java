package io.github.richasy.hearthharvest.content.building;

import io.github.richasy.hearthharvest.content.workstation.HearthBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;

/** Editable standing/wall Canvas Sign block entity defaulting to white text on dark dyed canvas. */
public final class CanvasSignBlockEntity extends SignBlockEntity {
    private boolean appliedDarkDefault;

    public CanvasSignBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.CANVAS_SIGN, pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (!appliedDarkDefault && !level.isClientSide()
            && getBlockState().getBlock() instanceof CanvasSignVariant sign
            && sign.canvasColor().isDarkBackground()) {
            appliedDarkDefault = true;
            if (getText(SignTextSlot.FRONT).equals(SignText.EMPTY)) {
                setText(getText(SignTextSlot.FRONT).withColor(DyeColor.WHITE), SignTextSlot.FRONT);
            }
            if (getText(SignTextSlot.BACK).equals(SignText.EMPTY)) {
                setText(getText(SignTextSlot.BACK).withColor(DyeColor.WHITE), SignTextSlot.BACK);
            }
        }
    }
}
