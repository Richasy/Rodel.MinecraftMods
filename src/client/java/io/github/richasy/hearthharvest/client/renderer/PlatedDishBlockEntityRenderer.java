package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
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

/**
 * Minecraft 26.3 render-state BlockEntityRenderer rendering plated dishes atop the replaceable
 * per-{@link PlatingForm} vessel models of {@link PlatedDishBlock}.
 */
public final class PlatedDishBlockEntityRenderer implements BlockEntityRenderer<PlatedDishBlockEntity, PlatedDishBlockEntityRenderer.PlatedDishRenderState> {
    private static final float[][] BOTTLE_OFFSETS = new float[][] {
        { 0.0F, 0.0F },
        { -0.15F, -0.08F },
        { 0.15F, 0.10F }
    };
    private static final float[][] CUP_OFFSETS = new float[][] {
        { 0.0F, 0.0F },
        { -0.15F, 0.09F },
        { 0.14F, -0.09F }
    };

    private final ItemModelResolver itemModelResolver;

    public PlatedDishBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public PlatedDishRenderState createRenderState() {
        return new PlatedDishRenderState();
    }

    @Override
    public void extractRenderState(
        PlatedDishBlockEntity entity,
        PlatedDishRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(PlatedDishBlock.FACING);
        state.form = entity.getBlockState().getValue(PlatedDishBlock.FORM);
        state.item.clear();
        ItemStack food = entity.getStoredFood();
        state.portionCount = Math.min(state.form.maxDisplayCount(), food.getCount());
        if (!food.isEmpty()) {
            itemModelResolver.updateForTopItem(
                state.item,
                food,
                ItemDisplayContext.FIXED,
                entity.getLevel(),
                null,
                (int) entity.getBlockPos().asLong()
            );
        }
    }

    @Override
    public void submit(PlatedDishRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty() || state.portionCount <= 0) {
            return;
        }
        float yRot = -state.facing.toYRot();
        switch (state.form) {
            case BOWL -> {
                poseStack.pushPose();
                poseStack.translate(0.5F, 0.24F, 0.5F);
                poseStack.rotateDegrees(Axis.YP, yRot);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
                poseStack.scale(0.62F, 0.62F, 0.62F);
                state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
            }
            case PLATE -> {
                poseStack.pushPose();
                poseStack.translate(0.5F, 0.145F, 0.5F);
                poseStack.rotateDegrees(Axis.YP, yRot);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
                poseStack.scale(0.70F, 0.70F, 0.70F);
                state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
            }
            case HANDHELD -> {
                for (int i = 0; i < state.portionCount; i++) {
                    poseStack.pushPose();
                    float offset = state.portionCount == 1 ? 0.0F : (i == 0 ? -0.10F : 0.10F);
                    poseStack.translate(0.5F, 0.135F + i * 0.045F, 0.5F);
                    poseStack.rotateDegrees(Axis.YP, yRot + i * 24.0F);
                    poseStack.translate(offset, 0.0F, 0.0F);
                    poseStack.rotateDegrees(Axis.XP, 90.0F);
                    poseStack.scale(0.58F, 0.58F, 0.58F);
                    state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                    poseStack.popPose();
                }
            }
            case BOTTLE -> {
                for (int i = 0; i < state.portionCount && i < BOTTLE_OFFSETS.length; i++) {
                    poseStack.pushPose();
                    poseStack.translate(0.5F, 0.34F, 0.5F);
                    poseStack.rotateDegrees(Axis.YP, yRot + i * 32.0F);
                    float ox = state.portionCount == 1 ? 0.0F : BOTTLE_OFFSETS[i][0];
                    float oz = state.portionCount == 1 ? 0.0F : BOTTLE_OFFSETS[i][1];
                    poseStack.translate(ox, 0.0F, oz);
                    poseStack.scale(0.58F, 0.58F, 0.58F);
                    state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                    poseStack.popPose();
                }
            }
            case CUP -> {
                for (int i = 0; i < state.portionCount && i < CUP_OFFSETS.length; i++) {
                    poseStack.pushPose();
                    poseStack.translate(0.5F, 0.27F, 0.5F);
                    poseStack.rotateDegrees(Axis.YP, yRot + i * 40.0F);
                    float ox = state.portionCount == 1 ? 0.0F : CUP_OFFSETS[i][0];
                    float oz = state.portionCount == 1 ? 0.0F : CUP_OFFSETS[i][1];
                    poseStack.translate(ox, 0.0F, oz);
                    poseStack.scale(0.52F, 0.52F, 0.52F);
                    state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                    poseStack.popPose();
                }
            }
            case NONE -> {}
        }
    }

    public static final class PlatedDishRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public PlatingForm form = PlatingForm.PLATE;
        public int portionCount;
        public final ItemStackRenderState item = new ItemStackRenderState();
    }
}
