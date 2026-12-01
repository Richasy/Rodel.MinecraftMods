package io.github.richasy.hearthharvest.content.building;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;

public final class WallCanvasSignBlock extends WallSignBlock implements CanvasSignVariant {
    private final CanvasSignColor color;

    public WallCanvasSignBlock(CanvasSignColor color, Properties properties) {
        super(WoodType.SPRUCE, properties);
        this.color = color;
    }

    @Override
    public CanvasSignColor canvasColor() {
        return color;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CanvasSignBlockEntity(pos, state);
    }
}
