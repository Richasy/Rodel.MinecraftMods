package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Title-overhaul-only RenderPearl pipelines (4K living backdrop, atmospheric scrim fallback,
 * procedural 3D stone poster title, and 16x SSAA graphic-contour resolve), cleanly separated
 * from the reusable SDK pipelines in {@link RodelPipelines}.
 */
public final class TitlePipelines {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Title");

    public static final VertexFormat POSTER_3D_VERTEX_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Normal", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .build();

    public static final BindGroupLayout BACKDROP_LAYOUT = BindGroupLayout.builder()
        .withUniform("VistaSampler", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("BackdropParams", UniformType.UNIFORM_BUFFER)
        .build();

    public static final BindGroupLayout POSTER_UNIFORMS_LAYOUT = BindGroupLayout.builder()
        .withUniform("PosterUniforms", UniformType.UNIFORM_BUFFER)
        .build();

    public static final RenderPipeline ATMOSPHERE = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/atmosphere"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(RodelPipelines.id("core/rodel_atmosphere"))
        .withFragmentShader(RodelPipelines.id("core/rodel_atmosphere"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, RodelPipelines.SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline END_COSMOS = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/end_cosmos"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(RodelPipelines.id("core/rodel_end_cosmos"))
        .withFragmentShader(RodelPipelines.id("core/rodel_end_cosmos"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, RodelPipelines.SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline BACKDROP_VISTA = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
        .withLocation(RodelPipelines.id("pipeline/backdrop_vista"))
        .withBindGroupLayout(BACKDROP_LAYOUT)
        .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
        .withFragmentShader(RodelPipelines.id("core/rodel_backdrop"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withCull(false)
        .build();

    public static final RenderPipeline POSTER_3D = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/poster_3d"))
        .withBindGroupLayout(POSTER_UNIFORMS_LAYOUT)
        .withVertexShader(RodelPipelines.id("core/rodel_poster3d"))
        .withFragmentShader(RodelPipelines.id("core/rodel_poster3d"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
        .withVertexBinding(0, POSTER_3D_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withCull(false)
        .build();

    public static final RenderPipeline POSTER_RESOLVE = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/poster_resolve"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexShader(RodelPipelines.id("core/rodel_poster_resolve"))
        .withFragmentShader(RodelPipelines.id("core/rodel_poster_resolve"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, RodelPipelines.TEXT_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    private static boolean checked;
    private static boolean backdropAvailable;
    private static boolean atmosphereAvailable;
    private static boolean endCosmosAvailable;
    private static boolean poster3dAvailable;
    private static boolean posterResolveAvailable;

    private TitlePipelines() {}

    private static void ensureChecked() {
        if (checked) {
            return;
        }
        checked = true;
        backdropAvailable = probe(BACKDROP_VISTA);
        atmosphereAvailable = probe(ATMOSPHERE);
        endCosmosAvailable = probe(END_COSMOS);
        poster3dAvailable = probe(POSTER_3D);
        posterResolveAvailable = probe(POSTER_RESOLVE);
        LOGGER.info(
            "Rodel UI title-overhaul pipelines compiled (backdrop={}, atmosphere={}, endCosmos={}, poster3d={}, posterResolve={})",
            backdropAvailable, atmosphereAvailable, endCosmosAvailable, poster3dAvailable, posterResolveAvailable
        );
    }

    private static boolean probe(RenderPipeline pipeline) {
        try {
            return RenderSystem.getCompiledPipelineNullable(pipeline) != null;
        } catch (RuntimeException e) {
            LOGGER.warn("Title pipeline {} failed to compile", pipeline.getLocation(), e);
            return false;
        }
    }

    public static boolean backdropAvailable() {
        ensureChecked();
        return backdropAvailable;
    }

    public static boolean atmosphereAvailable() {
        ensureChecked();
        return atmosphereAvailable;
    }

    public static boolean endCosmosAvailable() {
        ensureChecked();
        return endCosmosAvailable;
    }

    public static boolean poster3dAvailable() {
        ensureChecked();
        return poster3dAvailable;
    }

    public static boolean posterResolveAvailable() {
        ensureChecked();
        return posterResolveAvailable;
    }

    public static void invalidate() {
        checked = false;
        backdropAvailable = false;
        atmosphereAvailable = false;
        endCosmosAvailable = false;
        poster3dAvailable = false;
        posterResolveAvailable = false;
    }
}
