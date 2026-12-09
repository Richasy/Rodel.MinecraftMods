package dev.richasy.terravista.mixin;

import java.util.BitSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseColumn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(NoiseColumn.class)
public interface NoiseColumnAccessor {
    @Accessor("blocks")
    BlockState[] terravista$blocks();

    @Accessor("fluidUpdates")
    BitSet terravista$fluidUpdates();

    @Accessor("topIndexY")
    int terravista$topIndexY();

    @Accessor("topIndexY")
    void terravista$setTopIndexY(int topIndexY);
}
