package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureCageBlockEntity;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 26.3 render-state BER rendering the broodstock fish gently bobbing and turning inside the Aquaculture Cage. */
public final class AquacultureCageBlockEntityRenderer implements BlockEntityRenderer<AquacultureCageBlockEntity, AquacultureCageBlockEntityRenderer.CageRenderState> {
    private final ItemModelResolver itemModelResolver;

    public AquacultureCageBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public CageRenderState createRenderState() {
        return new CageRenderState();
    }

    @Override
    public void extractRenderState(
        AquacultureCageBlockEntity entity,
        CageRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.animTime = (entity.getLevel() != null ? (entity.getLevel().getGameTime() % 24000L) : 0L) + partialTick;
        state.fishItem.clear();

        String speciesId = entity.getBroodstockSpeciesId();
        if (!speciesId.isEmpty()) {
            String itemId = FishSpeciesCatalog.byId(speciesId)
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
            }
        }
    }

    @Override
    public void submit(CageRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fishItem.isEmpty()) {
            return;
        }
        float bob = Mth.sin(state.animTime * 0.08F) * 0.06F;
        float yaw = (state.animTime * 1.8F) % 360.0F;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.42F + bob, 0.5F);
        poseStack.rotateDegrees(Axis.YP, yaw);
        poseStack.rotateDegrees(Axis.ZP, Mth.sin(state.animTime * 0.16F) * 6.0F);
        poseStack.scale(0.56F, 0.56F, 0.56F);
        state.fishItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    public static final class CageRenderState extends BlockEntityRenderState {
        public float animTime;
        public final ItemStackRenderState fishItem = new ItemStackRenderState();
    }
}

