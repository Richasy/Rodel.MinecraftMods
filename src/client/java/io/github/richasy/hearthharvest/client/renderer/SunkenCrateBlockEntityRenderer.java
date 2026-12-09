package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.aquaculture.SunkenCrateBlockEntity;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 26.3 render-state BER animating the escalating rattle wobble and rising golden sparkle preview
 * during the 24-tick Sunken Crate / Magma Lockbox / Void Coffer unboxing ritual.
 */
public final class SunkenCrateBlockEntityRenderer implements BlockEntityRenderer<SunkenCrateBlockEntity, SunkenCrateBlockEntityRenderer.CrateRenderState> {
    private final ItemModelResolver itemModelResolver;

    public SunkenCrateBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public CrateRenderState createRenderState() {
        return new CrateRenderState();
    }

    @Override
    public void extractRenderState(
        SunkenCrateBlockEntity entity,
        CrateRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.opening = entity.isOpening();
        state.progress = Math.clamp(
            (entity.getOpeningTicks() + partialTick) / (float) SunkenCrateBlockEntity.UNBOXING_DURATION_TICKS,
            0.0F,
            1.0F
        );
        state.previewItem.clear();
        if (state.opening) {
            ItemStack preview = previewIconForCrate(entity.getCrateId());
            itemModelResolver.updateForTopItem(
                state.previewItem,
                preview,
                ItemDisplayContext.FIXED,
                entity.getLevel(),
                null,
                (int) entity.getBlockPos().asLong()
            );
        }
    }

    @Override
    public void submit(CrateRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.opening || state.previewItem.isEmpty()) {
            return;
        }
        float p = state.progress;
        float rattle = Mth.sin(p * 38.0F) * (4.0F + 14.0F * p);
        float riseY = 0.62F + p * 0.55F;
        float scale = 0.30F + p * 0.32F;

        poseStack.pushPose();
        poseStack.translate(0.5F, riseY, 0.5F);
        poseStack.rotateDegrees(Axis.YP, p * 360.0F);
        poseStack.rotateDegrees(Axis.ZP, rattle);
        poseStack.scale(scale, scale, scale);
        state.previewItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    private static ItemStack previewIconForCrate(String crateId) {
        String id = switch (crateId == null ? "" : crateId) {
            case "hearthharvest:magma_lockbox" -> "hearthharvest:black_pearl";
            case "hearthharvest:void_coffer" -> "hearthharvest:neptune_pearl";
            default -> "hearthharvest:white_pearl";
        };
        ItemStack stack = FishingItemHelper.itemStack(id, 1);
        return stack.isEmpty() ? new ItemStack(Items.NETHER_STAR) : stack;
    }

    public static final class CrateRenderState extends BlockEntityRenderState {
        public boolean opening;
        public float progress;
        public final ItemStackRenderState previewItem = new ItemStackRenderState();
    }
}

