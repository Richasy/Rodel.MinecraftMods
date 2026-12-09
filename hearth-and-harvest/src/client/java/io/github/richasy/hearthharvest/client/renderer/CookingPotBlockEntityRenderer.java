package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.core.BrothColorCalculator;
import io.github.richasy.hearthharvest.core.WorkstationInteractionMath;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Minecraft 26.3 render-state BlockEntityRenderer animating simmering ingredients, finished meals,
 * and stirring vortex motion inside the Cooking Pot cavity without altering replaceable block models.
 */
public final class CookingPotBlockEntityRenderer implements BlockEntityRenderer<CookingPotBlockEntity, CookingPotBlockEntityRenderer.CookingPotRenderState> {
    private static final Identifier BROTH_TEXTURE = HearthHarvestApi.id("textures/block/cooking_pot_broth.png");
    private final ItemModelResolver itemModelResolver;
    private final ModelPart brothSurfacePart;

    public CookingPotBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
        this.brothSurfacePart = createBrothSurfaceModel();
    }

    private static ModelPart createBrothSurfaceModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Full 16x16 UV-mapped vertical slab rotated flat onto the pot cavity (scaled to 9.88x9.88 px inside the 10x10 rim)
        root.addOrReplaceChild(
            "broth",
            CubeListBuilder.create().texOffs(0, 0).addBox(-7.9F, -7.9F, -0.15F, 15.8F, 15.8F, 0.15F),
            PartPose.ZERO
        );
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override
    public CookingPotRenderState createRenderState() {
        return new CookingPotRenderState();
    }

    @Override
    public void extractRenderState(
        CookingPotBlockEntity entity,
        CookingPotRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = entity.getBlockState().getValue(CookingPotBlock.FACING);
        state.heated = entity.isHeated();
        Level level = entity.getLevel();
        long gameTime = level != null ? level.getGameTime() : 0L;
        float stirProgress = entity.motionState().progressAt(gameTime, partialTick);
        state.stirProgress = stirProgress;
        state.orbitDegrees = WorkstationInteractionMath.potOrbitDegrees(gameTime, partialTick, stirProgress);
        state.bobPhase = (float) (((gameTime % 200L) + partialTick) * 0.25);
        BrothColorCalculator.BrothVisual broth = HearthConfigLoader.current().visuals().enableDynamicPotBroth()
            ? entity.resolveBrothVisual()
            : BrothColorCalculator.BrothVisual.NONE;
        state.showBroth = broth.isVisible();
        state.brothArgb = broth.packedArgb();

        int seed = (int) entity.getBlockPos().asLong();
        state.mealItem.clear();
        ItemStack meal = entity.activeMealStack();
        if (!meal.isEmpty()) {
            itemModelResolver.updateForTopItem(state.mealItem, meal, ItemDisplayContext.FIXED, level, null, seed + 99);
        }

        state.ingredients = new ArrayList<>(CookingPotBlockEntity.INPUT_SLOTS);
        for (int i = 0; i < CookingPotBlockEntity.INPUT_SLOTS; i++) {
            ItemStack stack = entity.getItem(i);
            if (!stack.isEmpty()) {
                ItemStackRenderState itemState = new ItemStackRenderState();
                itemModelResolver.updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, level, null, seed + i);
                state.ingredients.add(itemState);
            }
        }
    }

    @Override
    public void submit(CookingPotRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float stirBoostLift = state.stirProgress < 1.0F ? (float) Math.sin(state.stirProgress * Math.PI) * 0.045F : 0.0F;
        if (state.showBroth) {
            float simmerSwell = state.heated ? (float) Math.sin(state.bobPhase * 1.4F) * 0.005F : 0.0F;
            float pulseScale = state.heated ? 0.620F + (float) Math.sin(state.bobPhase * 1.8F) * 0.005F : 0.618F;
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.630F + simmerSwell + stirBoostLift * 0.35F, 0.5F);
            // Keep broth flush with the square 10x10 iron cavity (no corner clipping) while facing the full UV surface straight up
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(pulseScale, pulseScale, pulseScale);
            collector.submitModelPart(
                brothSurfacePart,
                poseStack,
                RenderTypes.entityTranslucent(BROTH_TEXTURE),
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                null,
                state.brothArgb
            );
            poseStack.popPose();
        }

        int count = state.ingredients.size();
        if (count > 0) {
            float radius = count == 1 ? 0.02F : 0.145F;
            for (int i = 0; i < count; i++) {
                ItemStackRenderState itemState = state.ingredients.get(i);
                if (itemState.isEmpty()) {
                    continue;
                }
                double angleRad = Math.toRadians(state.orbitDegrees + (360.0 / count) * i);
                float ox = (float) Math.cos(angleRad) * radius;
                float oz = (float) Math.sin(angleRad) * radius;
                float bob = state.heated
                    ? (float) Math.sin(state.bobPhase + i * 1.15F) * 0.014F
                    : 0.0F;
                poseStack.pushPose();
                // Pot top sits at y = 10/16 (0.625); place simmering ingredients floating atop the colored broth
                poseStack.translate(0.5F + ox, 0.654F + bob + stirBoostLift, 0.5F + oz);
                poseStack.rotateDegrees(Axis.YP, (float) Math.toDegrees(-angleRad) + 45.0F);
                poseStack.rotateDegrees(Axis.XP, 76.0F);
                poseStack.scale(0.32F, 0.32F, 0.32F);
                itemState.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
            }
        } else if (!state.mealItem.isEmpty()) {
            float bob = state.heated ? (float) Math.sin(state.bobPhase) * 0.012F : 0.0F;
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.660F + bob, 0.5F);
            poseStack.rotateDegrees(Axis.YP, -state.facing.toYRot());
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(0.38F, 0.38F, 0.38F);
            state.mealItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    public static final class CookingPotRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public boolean heated;
        public boolean showBroth;
        public int brothArgb = -1;
        public float stirProgress = 1.0F;
        public float orbitDegrees;
        public float bobPhase;
        public final ItemStackRenderState mealItem = new ItemStackRenderState();
        public List<ItemStackRenderState> ingredients = List.of();
    }
}
