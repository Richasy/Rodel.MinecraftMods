package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.content.aquaculture.AquariumTankBlockEntity;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.core.AquariumTopology;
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

/**
 * 26.3 render-state BER for modular multi-block Aquarium Tanks:
 * renders per-cell floor substrate and controller-driven fish swimming smoothly across the full tank bounds.
 */
public final class AquariumTankBlockEntityRenderer implements BlockEntityRenderer<AquariumTankBlockEntity, AquariumTankBlockEntityRenderer.AquariumRenderState> {
    private static final int MAX_VISUAL_FISH = 12;

    private final ItemModelResolver itemModelResolver;

    public AquariumTankBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public AquariumRenderState createRenderState() {
        return new AquariumRenderState();
    }

    @Override
    public void extractRenderState(
        AquariumTankBlockEntity entity,
        AquariumRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.animTime = (entity.getLevel() != null ? (entity.getLevel().getGameTime() % 24000L) : 0L) + partialTick;
        state.substrateItem.clear();
        state.fish.clear();

        String subId = entity.getSubstrateItemId();
        if (subId != null && !subId.isBlank()) {
            ItemStack subStack = FishingItemHelper.itemStack(subId, 1);
            if (!subStack.isEmpty()) {
                itemModelResolver.updateForTopItem(
                    state.substrateItem,
                    subStack,
                    ItemDisplayContext.FIXED,
                    entity.getLevel(),
                    null,
                    (int) entity.getBlockPos().asLong()
                );
            }
        }

        if (!entity.isController()) {
            return;
        }

        BlockPos pos = entity.getBlockPos();
        AquariumTopology.TankBounds b = entity.getBounds();
        state.minRelX = b.minX() - pos.getX() + 0.22F;
        state.maxRelX = b.maxX() - pos.getX() + 0.78F;
        state.minRelY = b.minY() - pos.getY() + 0.26F;
        state.maxRelY = b.maxY() - pos.getY() + 0.78F;
        state.minRelZ = b.minZ() - pos.getZ() + 0.22F;
        state.maxRelZ = b.maxZ() - pos.getZ() + 0.78F;

        List<FishRecord> housed = entity.getHousedFish();
        int count = Math.min(MAX_VISUAL_FISH, housed.size());
        for (int i = 0; i < count; i++) {
            FishRecord rec = housed.get(i);
            String itemId = FishSpeciesCatalog.byId(rec.speciesId())
                .map(def -> def.itemId())
                .orElse("minecraft:cod");
            ItemStack stack = FishingItemHelper.itemStack(itemId, 1);
            if (stack.isEmpty()) {
                continue;
            }
            TankFishEntry entry = new TankFishEntry();
            itemModelResolver.updateForTopItem(
                entry.item,
                stack,
                ItemDisplayContext.FIXED,
                entity.getLevel(),
                null,
                (int) pos.asLong() + i * 53
            );
            entry.scale = scaleForGrade(rec.grade());
            state.fish.add(entry);
        }
    }

    @Override
    public void submit(AquariumRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.substrateItem.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.14F, 0.5F);
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(0.68F, 0.68F, 0.68F);
            state.substrateItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        if (state.fish.isEmpty()) {
            return;
        }
        float midX = (state.minRelX + state.maxRelX) * 0.5F;
        float midY = (state.minRelY + state.maxRelY) * 0.5F;
        float midZ = (state.minRelZ + state.maxRelZ) * 0.5F;
        float halfX = Math.max(0.14F, (state.maxRelX - state.minRelX) * 0.44F);
        float halfY = Math.max(0.10F, (state.maxRelY - state.minRelY) * 0.36F);
        float halfZ = Math.max(0.14F, (state.maxRelZ - state.minRelZ) * 0.44F);

        for (int i = 0; i < state.fish.size(); i++) {
            TankFishEntry entry = state.fish.get(i);
            if (entry.item.isEmpty()) {
                continue;
            }
            float speed = 0.038F + (i % 4) * 0.009F;
            float t = state.animTime * speed + i * 1.7F;
            float fx = midX + Mth.cos(t) * halfX;
            float fy = midY + Mth.sin(t * 1.3F + i) * halfY;
            float fz = midZ + Mth.sin(t * 0.85F + i * 0.6F) * halfZ;

            float vx = -Mth.sin(t) * halfX;
            float vz = 0.85F * Mth.cos(t * 0.85F + i * 0.6F) * halfZ;
            float yawDeg = (float) Math.toDegrees(Math.atan2(vx, vz)) + Mth.sin(t * 5.0F) * 6.0F;

            poseStack.pushPose();
            poseStack.translate(fx, fy, fz);
            poseStack.rotateDegrees(Axis.YP, yawDeg);
            poseStack.rotateDegrees(Axis.ZP, Mth.sin(t * 3.5F) * 4.5F);
            poseStack.scale(entry.scale, entry.scale, entry.scale);
            entry.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    private static float scaleForGrade(FishGrade grade) {
        return switch (grade) {
            case TROPHY -> 0.86F;
            case PLUMP -> 0.68F;
            case STANDARD -> 0.54F;
        };
    }

    public static final class TankFishEntry {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public float scale = 0.58F;
    }

    public static final class AquariumRenderState extends BlockEntityRenderState {
        public float animTime;
        public final ItemStackRenderState substrateItem = new ItemStackRenderState();
        public float minRelX = 0.25F;
        public float maxRelX = 0.75F;
        public float minRelY = 0.25F;
        public float maxRelY = 0.75F;
        public float minRelZ = 0.25F;
        public float maxRelZ = 0.75F;
        public final List<TankFishEntry> fish = new ArrayList<>();
    }
}

