package io.github.richasy.rodel.buildsim.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import io.github.richasy.rodel.buildsim.mc.BuildSimNetworking;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 order-independent translucent ghost pipeline for
 * BuildSim structural previews. Occluded by terrain without writing depth itself.
 */
final class BuildSimGhostRenderType {
    private static final RenderPipeline STANDARD = baseBuilder()
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withLocation(BuildSimNetworking.id("pipeline/buildsim_ghost"))
        .build();
    private static final RenderPipeline OIT_DEPTH_BOUNDS = baseBuilder()
        .withSnippet(RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET)
        .withLocation(BuildSimNetworking.id("pipeline/buildsim_ghost_depth_bounds"))
        .build();
    private static final RenderPipeline OIT_TRANSMITTANCE = baseBuilder()
        .withSnippet(RenderPipelines.OIT_TRANSMITTANCE_SNIPPET)
        .withLocation(BuildSimNetworking.id("pipeline/buildsim_ghost_transmittance"))
        .build();
    private static final RenderPipeline OIT_ACCUMULATE = baseBuilder()
        .withSnippet(RenderPipelines.OIT_ACCUMULATE_SNIPPET)
        .withLocation(BuildSimNetworking.id("pipeline/buildsim_ghost_accumulate"))
        .build();
    private static final Map<Identifier, RenderType> TYPES = new ConcurrentHashMap<>();

    private BuildSimGhostRenderType() {}

    private static RenderPipeline.Builder baseBuilder() {
        return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexShader(BuildSimNetworking.id("core/buildsim_ghost"))
            .withFragmentShader(BuildSimNetworking.id("core/buildsim_ghost"))
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
            .withCull(true);
    }

    private static RenderPipeline pipelineFor(@Nullable OitStage stage) {
        if (stage == null) {
            return STANDARD;
        }
        return switch (stage) {
            case DEPTH_BOUNDS -> OIT_DEPTH_BOUNDS;
            case TRANSMITTANCE -> OIT_TRANSMITTANCE;
            case ACCUMULATE -> OIT_ACCUMULATE;
        };
    }

    static void install() {
        if (STANDARD == null || OIT_DEPTH_BOUNDS == null || OIT_TRANSMITTANCE == null || OIT_ACCUMULATE == null) {
            throw new IllegalStateException("BuildSim ghost RenderPearl pipelines failed to register");
        }
    }

    static RenderType textured(Identifier atlas) {
        return TYPES.computeIfAbsent(atlas, texture -> RenderType.create(
            "rodel_buildsim_ghost",
            RenderSetup.builder(BuildSimGhostRenderType::pipelineFor)
                .withTexture("Sampler0", texture)
                .sortOnUpload()
                .createRenderSetup()
        ));
    }
}
