package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlock;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 26.3 render-state BER displaying trapped catch or bait inside the coastal Crab Trap cage. */
public final class CrabTrapBlockEntityRenderer implements BlockEntityRenderer<CrabTrapBlockEntity, CrabTrapBlockEntityRenderer.CrabTrapRenderState> {
    private final ItemModelResolver itemModelResolver;

    public CrabTrapBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public CrabTrapRenderState createRenderState() {
        return new CrabTrapRenderState();
    }

    @Override
    public void extractRenderState(
        CrabTrapBlockEntity entity,
        CrabTrapRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(CrabTrapBlock.FACING);
        ItemStack shown = ItemStack.EMPTY;
        for (int i = CrabTrapBlockEntity.OUTPUT_START; i < CrabTrapBlockEntity.INVENTORY_SIZE; i++) {
            if (!entity.getItem(i).isEmpty()) {
                shown = entity.getItem(i);
                break;
            }
        }
        if (shown.isEmpty()) {
            shown = entity.getItem(CrabTrapBlockEntity.BAIT_SLOT);
        }
        state.displayItem = new ItemStackRenderState();
        if (!shown.isEmpty()) {
            itemModelResolver.updateForTopItem(state.displayItem, shown, ItemDisplayContext.FIXED, entity.getLevel(), null, (int) entity.getBlockPos().asLong());
        }
    }

    @Override
    public void submit(CrabTrapRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.displayItem.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.28F, 0.5F);
        poseStack.rotateDegrees(Axis.YP, -state.facing.toYRot());
        poseStack.rotateDegrees(Axis.XP, 90.0F);
        poseStack.scale(0.45F, 0.45F, 0.45F);
        state.displayItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    public static final class CrabTrapRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public ItemStackRenderState displayItem = new ItemStackRenderState();
    }
}
