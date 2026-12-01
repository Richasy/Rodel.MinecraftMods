package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlockEntity;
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

/** Minecraft 26.3 render-state BlockEntityRenderer displaying frying food items stacked inside the Skillet. */
public final class SkilletBlockEntityRenderer implements BlockEntityRenderer<SkilletBlockEntity, SkilletBlockEntityRenderer.SkilletRenderState> {
    private final ItemModelResolver itemModelResolver;

    public SkilletBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public SkilletRenderState createRenderState() {
        return new SkilletRenderState();
    }

    @Override
    public void extractRenderState(
        SkilletBlockEntity entity,
        SkilletRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(SkilletBlock.FACING);
        state.item.clear();
        ItemStack stack = entity.getStoredStack();
        state.visibleCount = stack.isEmpty() ? 0 : Math.min(4, 1 + stack.getCount() / 16);
        if (!stack.isEmpty()) {
            itemModelResolver.updateForTopItem(state.item, stack, ItemDisplayContext.FIXED, entity.getLevel(), null, (int) entity.getBlockPos().asLong());
        }
    }

    @Override
    public void submit(SkilletRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty() || state.visibleCount <= 0) {
            return;
        }
        float yRot = -state.facing.toYRot();
        for (int i = 0; i < state.visibleCount; i++) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.1F + i * 0.03F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, yRot + i * 25.0F);
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(0.5F, 0.5F, 0.5F);
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    public static final class SkilletRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public int visibleCount;
        public final ItemStackRenderState item = new ItemStackRenderState();
    }
}
