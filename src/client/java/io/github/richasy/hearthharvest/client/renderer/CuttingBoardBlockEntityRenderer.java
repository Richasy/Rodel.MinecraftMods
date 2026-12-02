package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlockEntity;
import io.github.richasy.hearthharvest.core.WorkstationInteractionMath;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Minecraft 26.3 render-state BlockEntityRenderer rendering items laid flat, tools carved upright,
 * and active chopping impact + descending blade strikes on the Cutting Board.
 */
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
        state.chopProgress = entity.getChopProgress();
        Level level = entity.getLevel();
        long gameTime = level != null ? level.getGameTime() : 0L;
        float animT = entity.motionState().progressAt(gameTime, partialTick);
        state.chopImpulse = WorkstationInteractionMath.cuttingChopImpulse(animT);
        state.item.clear();
        ItemStack stack = entity.getStoredItem();
        if (!stack.isEmpty()) {
            itemModelResolver.updateForTopItem(state.item, stack, ItemDisplayContext.FIXED, level, null, (int) entity.getBlockPos().asLong());
        }
        state.choppingTool.clear();
        ItemStack tool = entity.getLastChopTool();
        if (state.chopImpulse > 0.01F && !tool.isEmpty()) {
            itemModelResolver.updateForTopItem(state.choppingTool, tool, ItemDisplayContext.FIXED, level, null, (int) entity.getBlockPos().asLong() + 31);
        }
    }

    @Override
    public void submit(CuttingBoardRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float yRot = -state.facing.toYRot();
        if (!state.item.isEmpty()) {
            poseStack.pushPose();
            if (state.carved) {
                poseStack.translate(0.5F, 0.24F, 0.5F);
                poseStack.rotateDegrees(Axis.YP, yRot + 180.0F);
                poseStack.rotateDegrees(Axis.ZP, 225.0F);
                poseStack.scale(0.6F, 0.6F, 0.6F);
            } else {
                float squash = 1.0F - state.chopImpulse * 0.14F;
                float spread = 1.0F + state.chopImpulse * 0.08F;
                float progressOffset = Math.min(0.05F, state.chopProgress * 0.015F);
                poseStack.translate(0.5F + progressOffset * 0.3F, 0.08F + state.chopImpulse * 0.015F, 0.5F);
                poseStack.rotateDegrees(Axis.YP, yRot + state.chopProgress * 6.0F);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
                poseStack.scale(0.6F * spread, 0.6F * squash, 0.6F);
            }
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        if (!state.choppingTool.isEmpty() && state.chopImpulse > 0.01F) {
            poseStack.pushPose();
            float dropY = 0.22F + (1.0F - state.chopImpulse) * 0.22F;
            poseStack.translate(0.5F, dropY, 0.5F);
            poseStack.rotateDegrees(Axis.YP, yRot + 180.0F);
            poseStack.rotateDegrees(Axis.ZP, 215.0F + state.chopImpulse * 35.0F);
            poseStack.scale(0.58F, 0.58F, 0.58F);
            state.choppingTool.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    public static final class CuttingBoardRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public boolean carved;
        public int chopProgress;
        public float chopImpulse;
        public final ItemStackRenderState item = new ItemStackRenderState();
        public final ItemStackRenderState choppingTool = new ItemStackRenderState();
    }
}
