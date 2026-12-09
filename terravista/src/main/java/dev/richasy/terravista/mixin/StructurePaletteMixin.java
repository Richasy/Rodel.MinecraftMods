package dev.richasy.terravista.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(StructureTemplate.Palette.class)
public abstract class StructurePaletteMixin {
    @WrapMethod(method = "blocks(Lnet/minecraft/world/level/block/Block;)Ljava/util/List;")
    private List<StructureTemplate.StructureBlockInfo> terravista$cachedBlocks(
            Block block, Operation<List<StructureTemplate.StructureBlockInfo>> original) {
        synchronized (this) {
            return original.call(block);
        }
    }

    @WrapMethod(method = "jigsaws")
    private List<StructureTemplate.JigsawBlockInfo> terravista$cachedJigsaws(
            Operation<List<StructureTemplate.JigsawBlockInfo>> original) {
        synchronized (this) {
            return original.call();
        }
    }
}
