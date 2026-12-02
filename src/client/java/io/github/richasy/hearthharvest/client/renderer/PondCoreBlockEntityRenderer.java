package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.content.aquaculture.PondCoreBlockEntity;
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
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 26.3 render-state BER animating up to 8 stocked fish swimming around an Ecology Pond Core. */
public final class PondCoreBlockEntityRenderer implements BlockEntityRenderer<PondCoreBlockEntity, PondCoreBlockEntityRenderer.PondCoreRenderState> {
    private static final int MAX_SWIMMERS = 8;

    private final ItemModelResolver itemModelResolver;

    public PondCoreBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public PondCoreRenderState createRenderState() {
        return new PondCoreRenderState();
    }

    @Override
    public void extractRenderState(
        PondCoreBlockEntity entity,
        PondCoreRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.swimmers.clear();
        state.animTime = (entity.getLevel() != null ? (entity.getLevel().getGameTime() % 24000L) : 0L) + partialTick;

        List<FishRecord> stocked = entity.getStockedFish();
        List<BlockPos> anchors = entity.getSwimAnchorOffsets();
        int count = Math.min(MAX_SWIMMERS, stocked.size());
        for (int i = 0; i < count; i++) {
            FishRecord rec = stocked.get(i);
            String itemId = FishSpeciesCatalog.byId(rec.speciesId())
                .map(def -> def.itemId())
                .orElse("minecraft:cod");
            ItemStack stack = FishingItemHelper.itemStack(itemId, 1);
            if (stack.isEmpty()) {
                continue;
            }
            SwimmerEntry entry = new SwimmerEntry();
            itemModelResolver.updateForTopItem(
                entry.item,
                stack,
                ItemDisplayContext.FIXED,
                entity.getLevel(),
                null,
                (int) entity.getBlockPos().asLong() + i * 31
            );
            entry.scale = scaleForGrade(rec.grade());
            if (!anchors.isEmpty()) {
                BlockPos offset = anchors.get(i % anchors.size());
                entry.anchorX = offset.getX();
                entry.anchorY = offset.getY();
                entry.anchorZ = offset.getZ();
            }
            state.swimmers.add(entry);
        }
    }

    @Override
    public void submit(PondCoreRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int count = state.swimmers.size();
        for (int i = 0; i < count; i++) {
            SwimmerEntry swimmer = state.swimmers.get(i);
            if (swimmer.item.isEmpty()) {
                continue;
            }
            float phase = state.animTime * (0.045F + (i % 3) * 0.012F) + i * 1.35F;
            float radiusX = 0.85F + (i % 3) * 0.25F;
            float radiusZ = 0.72F + ((i + 1) % 3) * 0.28F;
            float ox = 0.5F + swimmer.anchorX + Mth.cos(phase) * radiusX;
            float oy = 0.65F + swimmer.anchorY + Mth.sin(phase * 1.7F) * 0.14F + (i % 2) * 0.12F;
            float oz = 0.5F + swimmer.anchorZ + Mth.sin(phase) * radiusZ;

            float dx = -Mth.sin(phase) * radiusX;
            float dz = Mth.cos(phase) * radiusZ;
            float yawDeg = (float) Math.toDegrees(Math.atan2(dx, dz)) + Mth.sin(phase * 4.0F) * 7.0F;

            poseStack.pushPose();
            poseStack.translate(ox, oy, oz);
            poseStack.rotateDegrees(Axis.YP, yawDeg);
            poseStack.rotateDegrees(Axis.ZP, Mth.sin(phase * 3.0F) * 5.0F);
            poseStack.scale(swimmer.scale, swimmer.scale, swimmer.scale);
            swimmer.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    private static float scaleForGrade(FishGrade grade) {
        return switch (grade) {
            case TROPHY -> 0.92F;
            case PLUMP -> 0.74F;
            case STANDARD -> 0.58F;
        };
    }

    public static final class SwimmerEntry {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public float scale = 0.6F;
        public float anchorX;
        public float anchorY;
        public float anchorZ;
    }

    public static final class PondCoreRenderState extends BlockEntityRenderState {
        public float animTime;
        public final List<SwimmerEntry> swimmers = new ArrayList<>();
    }
}

