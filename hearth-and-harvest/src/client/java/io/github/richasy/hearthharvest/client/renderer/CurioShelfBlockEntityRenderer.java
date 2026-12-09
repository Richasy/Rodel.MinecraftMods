package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.aquaculture.CurioShelfBlock;
import io.github.richasy.hearthharvest.content.aquaculture.CurioShelfBlockEntity;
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
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 26.3 render-state BER displaying up to 3 coastal curios evenly spaced across the Curio Shelf. */
public final class CurioShelfBlockEntityRenderer implements BlockEntityRenderer<CurioShelfBlockEntity, CurioShelfBlockEntityRenderer.CurioShelfRenderState> {
    private static final float[] SLOT_OFFSETS_X = new float[] { -0.28F, 0.0F, 0.28F };

    private final ItemModelResolver itemModelResolver;

    public CurioShelfBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public CurioShelfRenderState createRenderState() {
        return new CurioShelfRenderState();
    }

    @Override
    public void extractRenderState(
        CurioShelfBlockEntity entity,
        CurioShelfRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(CurioShelfBlock.FACING);
        NonNullList<ItemStack> items = entity.getItems();
        for (int i = 0; i < CurioShelfBlockEntity.SLOT_COUNT; i++) {
            state.slots[i].clear();
            ItemStack stack = i < items.size() ? items.get(i) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                itemModelResolver.updateForTopItem(
                    state.slots[i],
                    stack,
                    ItemDisplayContext.FIXED,
                    entity.getLevel(),
                    null,
                    (int) entity.getBlockPos().asLong() + i * 17
                );
            }
        }
    }

    @Override
    public void submit(CurioShelfRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float yRot = -state.facing.toYRot();
        for (int i = 0; i < CurioShelfBlockEntity.SLOT_COUNT; i++) {
            if (state.slots[i].isEmpty()) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.56F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, yRot);
            poseStack.translate(SLOT_OFFSETS_X[i], 0.0F, 0.0F);
            poseStack.scale(0.38F, 0.38F, 0.38F);
            state.slots[i].submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    public static final class CurioShelfRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public final ItemStackRenderState[] slots = new ItemStackRenderState[] {
            new ItemStackRenderState(),
            new ItemStackRenderState(),
            new ItemStackRenderState()
        };
    }
}

