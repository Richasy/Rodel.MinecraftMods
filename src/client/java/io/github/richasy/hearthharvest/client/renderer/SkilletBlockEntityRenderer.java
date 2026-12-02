package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlockEntity;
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
 * Minecraft 26.3 render-state BlockEntityRenderer displaying frying food items stacked inside
 * the Skillet with parabolic toss-and-flip animations and double-sided sear orientation.
 */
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
        state.flipped = entity.isFlipped();
        Level level = entity.getLevel();
        long gameTime = level != null ? level.getGameTime() : 0L;
        float animT = entity.motionState().progressAt(gameTime, partialTick);
        state.flipping = animT < 1.0F;
        state.tossHeight = state.flipping ? WorkstationInteractionMath.skilletTossHeight(animT, 0.42F) : 0.0F;
        state.flipAngleDegrees = state.flipping
            ? WorkstationInteractionMath.skilletFlipAngleDegrees(animT, state.flipped)
            : (state.flipped ? 180.0F : 0.0F);
        state.item.clear();
        ItemStack stack = entity.getStoredStack();
        state.visibleCount = stack.isEmpty() ? 0 : Math.min(4, 1 + stack.getCount() / 16);
        if (!stack.isEmpty()) {
            itemModelResolver.updateForTopItem(state.item, stack, ItemDisplayContext.FIXED, level, null, (int) entity.getBlockPos().asLong());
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
            float layerLift = state.tossHeight * (1.0F + i * 0.08F);
            poseStack.translate(0.5F, 0.1F + i * 0.03F + layerLift, 0.5F);
            poseStack.rotateDegrees(Axis.YP, yRot + i * 25.0F);
            poseStack.rotateDegrees(Axis.XP, 90.0F + state.flipAngleDegrees);
            poseStack.scale(0.5F, 0.5F, 0.5F);
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    public static final class SkilletRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public boolean flipped;
        public boolean flipping;
        public float tossHeight;
        public float flipAngleDegrees;
        public int visibleCount;
        public final ItemStackRenderState item = new ItemStackRenderState();
    }
}
