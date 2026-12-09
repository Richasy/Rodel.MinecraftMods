package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.content.aquaculture.FishTrophyPlaqueBlock;
import io.github.richasy.hearthharvest.content.aquaculture.FishTrophyPlaqueBlockEntity;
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
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 26.3 render-state BER displaying mounted specimens on wall or desk-stand Fish Trophy Plaques. */
public final class FishTrophyPlaqueBlockEntityRenderer implements BlockEntityRenderer<FishTrophyPlaqueBlockEntity, FishTrophyPlaqueBlockEntityRenderer.PlaqueRenderState> {
    private final ItemModelResolver itemModelResolver;

    public FishTrophyPlaqueBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public PlaqueRenderState createRenderState() {
        return new PlaqueRenderState();
    }

    @Override
    public void extractRenderState(
        FishTrophyPlaqueBlockEntity entity,
        PlaqueRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(FishTrophyPlaqueBlock.FACING);
        state.wall = entity.getBlockState().getValue(FishTrophyPlaqueBlock.WALL);
        state.fishItem.clear();

        FishRecord rec = entity.getMountedFish();
        if (rec != null) {
            String itemId = FishSpeciesCatalog.byId(rec.speciesId())
                .map(def -> def.itemId())
                .orElse("minecraft:cod");
            ItemStack stack = FishingItemHelper.itemStack(itemId, 1);
            if (!stack.isEmpty()) {
                itemModelResolver.updateForTopItem(
                    state.fishItem,
                    stack,
                    ItemDisplayContext.FIXED,
                    entity.getLevel(),
                    null,
                    (int) entity.getBlockPos().asLong()
                );
                float baseScale = switch (rec.grade()) {
                    case TROPHY -> 0.68F;
                    case PLUMP -> 0.60F;
                    case STANDARD -> 0.52F;
                };
                float lengthBonus = Math.clamp(rec.lengthCm() / 800.0F, 0.0F, 0.08F);
                state.scale = Math.clamp(baseScale + lengthBonus, 0.52F, 0.76F);
            }
        }
    }

    @Override
    public void submit(PlaqueRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fishItem.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        if (state.wall) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, -state.facing.toYRot());
            poseStack.translate(0.0F, 0.0F, -0.265F);
        } else {
            poseStack.translate(0.5F, 0.34F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, -state.facing.toYRot());
            poseStack.translate(0.0F, 0.0F, 0.235F);
            poseStack.rotateDegrees(Axis.XP, -6.0F);
        }
        poseStack.scale(state.scale, state.scale, state.scale);
        state.fishItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    public static final class PlaqueRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public boolean wall = true;
        public float scale = 0.75F;
        public final ItemStackRenderState fishItem = new ItemStackRenderState();
    }
}

