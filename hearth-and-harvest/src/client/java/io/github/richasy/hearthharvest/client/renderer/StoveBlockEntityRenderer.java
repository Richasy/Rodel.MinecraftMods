package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlockEntity;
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

import java.util.ArrayList;
import java.util.List;

/** Minecraft 26.3 render-state BlockEntityRenderer rendering sizzling ingredients atop the Stove. */
public final class StoveBlockEntityRenderer implements BlockEntityRenderer<StoveBlockEntity, StoveBlockEntityRenderer.StoveRenderState> {
    private static final float[][] SLOT_OFFSETS = new float[][] {
        { -0.28F, -0.22F }, { 0.0F, -0.22F }, { 0.28F, -0.22F },
        { -0.28F,  0.22F }, { 0.0F,  0.22F }, { 0.28F,  0.22F }
    };

    private final ItemModelResolver itemModelResolver;

    public StoveBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public StoveRenderState createRenderState() {
        return new StoveRenderState();
    }

    @Override
    public void extractRenderState(
        StoveBlockEntity entity,
        StoveRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(StoveBlock.FACING);
        state.items = new ArrayList<>(StoveBlockEntity.SLOT_COUNT);
        int seed = (int) entity.getBlockPos().asLong();
        for (int i = 0; i < StoveBlockEntity.SLOT_COUNT; i++) {
            ItemStack stack = entity.getItems().get(i);
            ItemStackRenderState itemState = new ItemStackRenderState();
            if (!stack.isEmpty()) {
                itemModelResolver.updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, entity.getLevel(), null, seed + i);
            }
            state.items.add(itemState);
        }
    }

    @Override
    public void submit(StoveRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float yRot = -state.facing.toYRot();
        for (int i = 0; i < state.items.size() && i < SLOT_OFFSETS.length; i++) {
            ItemStackRenderState itemState = state.items.get(i);
            if (itemState.isEmpty()) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(0.5F, 1.02F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, yRot);
            poseStack.translate(SLOT_OFFSETS[i][0], 0.0F, SLOT_OFFSETS[i][1]);
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(0.375F, 0.375F, 0.375F);
            itemState.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    public static final class StoveRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public List<ItemStackRenderState> items = List.of();
    }
}
