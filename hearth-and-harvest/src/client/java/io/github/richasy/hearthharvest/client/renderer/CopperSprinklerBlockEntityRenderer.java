package io.github.richasy.hearthharvest.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlock;
import io.github.richasy.hearthharvest.content.agriculture.CopperSprinklerBlockEntity;
import io.github.richasy.hearthharvest.core.IrrigationCalculator;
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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Minecraft 26.3 render-state BlockEntityRenderer animating the spinning copper spray arms atop
 * an active {@link CopperSprinklerBlock}.
 */
public final class CopperSprinklerBlockEntityRenderer
    implements BlockEntityRenderer<CopperSprinklerBlockEntity, CopperSprinklerBlockEntityRenderer.SprinklerRenderState> {
    private static final Identifier ROTOR_TEXTURE = HearthHarvestApi.id("textures/block/copper_sprinkler_rotor.png");
    private final ModelPart rotorPart;

    public CopperSprinklerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.rotorPart = createRotorModel();
    }

    private static ModelPart createRotorModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Central brass cap + twin opposing copper spray arms + angled end nozzles
        root.addOrReplaceChild(
            "hub",
            CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.5F, -1.0F, -1.5F, 3.0F, 2.5F, 3.0F)
                .texOffs(0, 6).addBox(-6.0F, -0.5F, -0.75F, 12.0F, 1.5F, 1.5F)
                .texOffs(0, 10).addBox(-6.5F, -1.5F, -1.0F, 2.0F, 2.5F, 2.0F)
                .texOffs(8, 10).addBox(4.5F, -1.5F, -1.0F, 2.0F, 2.5F, 2.0F),
            PartPose.ZERO
        );
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override
    public SprinklerRenderState createRenderState() {
        return new SprinklerRenderState();
    }

    @Override
    public void extractRenderState(
        CopperSprinklerBlockEntity entity,
        SprinklerRenderState state,
        float partialTick,
        Vec3 cameraPos,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, cameraPos, crumblingOverlay);
        state.active = entity.getBlockState().getValue(CopperSprinklerBlock.ACTIVE);
        Level level = entity.getLevel();
        long gameTime = level != null ? level.getGameTime() : 0L;
        state.rotorDegrees = IrrigationCalculator.sprinklerRotorDegrees(gameTime, partialTick, state.active);
    }

    @Override
    public void submit(SprinklerRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.72F, 0.5F);
        poseStack.rotateDegrees(Axis.YP, -state.rotorDegrees);
        collector.submitModelPart(
            rotorPart,
            poseStack,
            RenderTypes.entityCutout(ROTOR_TEXTURE),
            state.lightCoords,
            OverlayTexture.NO_OVERLAY,
            null
        );
        poseStack.popPose();
    }

    public static final class SprinklerRenderState extends BlockEntityRenderState {
        public boolean active;
        public float rotorDegrees;
    }
}
