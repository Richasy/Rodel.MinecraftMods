package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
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

/** Minecraft 26.3 render-state BlockEntityRenderer rendering items laid flat or tools carved upright on the Cutting Board. */
public final class CuttingBoardBlockEntityRenderer implements BlockEntityRenderer<CuttingBoardBlockEntity, CuttingBoardBlockEntityRenderer.CuttingBoardRenderState> {
    private final ItemModelResolver itemModelResolver;

    public CuttingBoardBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public CuttingBoardRenderState createRenderState() {
        return new CuttingBoardRenderState();
    }

    @Override
    public void extractRenderState(
        CuttingBoardBlockEntity entity,
        CuttingBoardRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(CuttingBoardBlock.FACING);
        state.carved = entity.isItemCarved();
        state.item.clear();
        ItemStack stack = entity.getStoredItem();
        if (!stack.isEmpty()) {
            itemModelResolver.updateForTopItem(state.item, stack, ItemDisplayContext.FIXED, entity.getLevel(), null, (int) entity.getBlockPos().asLong());
        }
    }

    @Override
    public void submit(CuttingBoardRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        float yRot = -state.facing.toYRot();
        if (state.carved) {
            poseStack.translate(0.5F, 0.24F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, yRot + 180.0F);
            poseStack.rotateDegrees(Axis.ZP, 225.0F);
            poseStack.scale(0.6F, 0.6F, 0.6F);
        } else {
            poseStack.translate(0.5F, 0.08F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, yRot);
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(0.6F, 0.6F, 0.6F);
        }
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    public static final class CuttingBoardRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public boolean carved;
        public final ItemStackRenderState item = new ItemStackRenderState();
    }
}
