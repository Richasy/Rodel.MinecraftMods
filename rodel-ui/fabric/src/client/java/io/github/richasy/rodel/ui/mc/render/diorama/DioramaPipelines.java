package io.github.richasy.rodel.ui.mc.render.diorama;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RenderPearl Vulkan 1.4 & OpenGL 3.3 pipelines for sculpted 3D world miniature figurines:
 * opaque terrain/figurine pass, premultiplied translucent water/glass/shadow pass, and 16-tap
 * RGSS analytical supersampling resolve.
 */
public final class DioramaPipelines {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Diorama");

    public static final VertexFormat DIORAMA_3D_VERTEX_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Normal", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .addAttribute("UV1", GpuFormat.RG32_FLOAT)
        .build();

    public static final BindGroupLayout DIORAMA_UNIFORMS_LAYOUT = BindGroupLayout.builder()
        .withUniform("DioramaUniforms", UniformType.UNIFORM_BUFFER)
        .build();

    public static final RenderPipeline DIORAMA_3D_OPAQUE = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/diorama_3d_opaque"))
        .withBindGroupLayout(DIORAMA_UNIFORMS_LAYOUT)
        .withVertexShader(RodelPipelines.id("core/rodel_diorama3d"))
        .withFragmentShader(RodelPipelines.id("core/rodel_diorama3d"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
        .withVertexBinding(0, DIORAMA_3D_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withCull(false)
        .build();

    public static final RenderPipeline DIORAMA_3D_TRANSLUCENT = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/diorama_3d_translucent"))
        .withBindGroupLayout(DIORAMA_UNIFORMS_LAYOUT)
        .withVertexShader(RodelPipelines.id("core/rodel_diorama3d"))
        .withFragmentShader(RodelPipelines.id("core/rodel_diorama3d"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .withVertexBinding(0, DIORAMA_3D_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withCull(false)
        .build();

    public static final RenderPipeline DIORAMA_RESOLVE = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/diorama_resolve"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexShader(RodelPipelines.id("core/rodel_diorama_resolve"))
        .withFragmentShader(RodelPipelines.id("core/rodel_diorama_resolve"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, RodelPipelines.TEXT_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final GuiPipeline DIORAMA_RESOLVE_GUI = GuiPipeline.of(() -> DIORAMA_RESOLVE);

    private static boolean checked;
    private static boolean opaqueAvailable;
    private static boolean translucentAvailable;
    private static boolean resolveAvailable;

    private DioramaPipelines() {}

    private static void ensureChecked() {
        if (checked) {
            return;
        }
        checked = true;
        RenderPassLayout.Subpass colorDepth = RenderPassLayouts.COLOR_DEPTH.subpass(0);
        RenderPassLayout.Subpass colorOnly = RenderPassLayouts.COLOR_ONLY.subpass(0);
        opaqueAvailable = probe(DIORAMA_3D_OPAQUE, colorDepth);
        translucentAvailable = probe(DIORAMA_3D_TRANSLUCENT, colorDepth);
        resolveAvailable = probe(DIORAMA_RESOLVE, colorOnly);
        LOGGER.info(
            "Rodel UI 3D diorama pipelines compiled (opaque={}, translucent={}, resolve={})",
            opaqueAvailable, translucentAvailable, resolveAvailable
        );
    }

    private static boolean probe(RenderPipeline pipeline, RenderPassLayout.Subpass subpass) {
        try {
            return RenderSystem.getCompiledPipelineNullable(pipeline, subpass) != null;
        } catch (RuntimeException e) {
            LOGGER.warn("Diorama pipeline {} failed to compile", pipeline.getLocation(), e);
            return false;
        }
    }

    public static boolean available() {
        ensureChecked();
        return opaqueAvailable;
    }

    public static boolean translucentAvailable() {
        ensureChecked();
        return translucentAvailable;
    }

    public static boolean resolveAvailable() {
        ensureChecked();
        return resolveAvailable;
    }

    public static void invalidate() {
        checked = false;
        opaqueAvailable = false;
        translucentAvailable = false;
        resolveAvailable = false;
    }
}
