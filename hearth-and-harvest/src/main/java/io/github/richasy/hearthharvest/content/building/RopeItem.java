package io.github.richasy.hearthharvest.content.building;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Rope item supporting downward placement extension when clicked onto an existing Rope column. */
public final class RopeItem extends BlockItem {
    public RopeItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        if (level.getBlockState(clickedPos).getBlock() instanceof RopeBlock) {
            if (RopeBlock.extendDownward(level, clickedPos, context.getPlayer(), context.getItemInHand())) {
                return InteractionResult.SUCCESS;
            }
        }
        return super.useOn(context);
    }
}
