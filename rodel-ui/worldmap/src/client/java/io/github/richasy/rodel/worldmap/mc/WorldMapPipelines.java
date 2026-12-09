package io.github.richasy.rodel.worldmap.mc;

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
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 pipelines for the real-time 3D miniature World Map POC:
 * chunk-local opaque terrain/cutaway pass, premultiplied translucent water/glass pass, and
 * 4-tap RGSS fullscreen resolve.
 */
public final class WorldMapPipelines {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-WorldMap");
    public static final String MOD_ID = "rodel_worldmap";

    public static final int BYTES_PER_VERTEX = 44;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static final VertexFormat WORLDMAP_3D_VERTEX_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Normal", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .addAttribute("UV1", GpuFormat.RG32_FLOAT)
        .build();

    public static final BindGroupLayout FRAME_UNIFORMS_LAYOUT = BindGroupLayout.builder()
        .withUniform("WorldMapFrameUniforms", UniformType.UNIFORM_BUFFER)
        .build();

    public static final BindGroupLayout CHUNK_UNIFORMS_LAYOUT = BindGroupLayout.builder()
        .withUniform("WorldMapChunkUniforms", UniformType.UNIFORM_BUFFER)
        .build();

    public static final RenderPipeline WORLDMAP_3D_OPAQUE = RenderPipeline.builder()
        .withLocation(id("pipeline/worldmap_3d_opaque"))
        .withBindGroupLayout(FRAME_UNIFORMS_LAYOUT)
        .withBindGroupLayout(CHUNK_UNIFORMS_LAYOUT)
        .withVertexShader(id("core/rodel_worldmap3d"))
        .withFragmentShader(id("core/rodel_worldmap3d"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
        .withVertexBinding(0, WORLDMAP_3D_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withCull(false)
        .build();

    public static final RenderPipeline WORLDMAP_3D_TRANSLUCENT = RenderPipeline.builder()
        .withLocation(id("pipeline/worldmap_3d_translucent"))
        .withBindGroupLayout(FRAME_UNIFORMS_LAYOUT)
        .withBindGroupLayout(CHUNK_UNIFORMS_LAYOUT)
        .withVertexShader(id("core/rodel_worldmap3d"))
        .withFragmentShader(id("core/rodel_worldmap3d"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .withVertexBinding(0, WORLDMAP_3D_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withCull(false)
        .build();

    public static final RenderPipeline WORLDMAP_RESOLVE_FULLSCREEN = RenderPipeline.builder()
        .withLocation(id("pipeline/worldmap_resolve_fullscreen"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexShader(id("core/rodel_worldmap_resolve"))
        .withFragmentShader(id("core/rodel_worldmap_resolve"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, RodelPipelines.TEXT_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline WORLDMAP_RESOLVE_MEDALLION = RenderPipeline.builder()
        .withLocation(id("pipeline/worldmap_resolve_medallion"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexShader(id("core/rodel_worldmap_medallion_resolve"))
        .withFragmentShader(id("core/rodel_worldmap_medallion_resolve"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, RodelPipelines.TEXT_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final GuiPipeline WORLDMAP_RESOLVE_FULLSCREEN_GUI = GuiPipeline.of(() -> WORLDMAP_RESOLVE_FULLSCREEN);
    public static final GuiPipeline WORLDMAP_RESOLVE_MEDALLION_GUI = GuiPipeline.of(() -> WORLDMAP_RESOLVE_MEDALLION);

    private static boolean checked;
    private static boolean opaqueAvailable;
    private static boolean translucentAvailable;
    private static boolean resolveAvailable;
    private static boolean medallionResolveAvailable;

    private WorldMapPipelines() {}

    private static void ensureChecked() {
        if (checked) {
            return;
        }
        checked = true;
        opaqueAvailable = probe(WORLDMAP_3D_OPAQUE, RenderPassLayouts.COLOR_DEPTH.subpass(0));
        translucentAvailable = probe(WORLDMAP_3D_TRANSLUCENT, RenderPassLayouts.COLOR_DEPTH.subpass(0));
        resolveAvailable = probe(WORLDMAP_RESOLVE_FULLSCREEN, RenderPassLayouts.COLOR_ONLY.subpass(0));
        medallionResolveAvailable = probe(WORLDMAP_RESOLVE_MEDALLION, RenderPassLayouts.COLOR_ONLY.subpass(0));
        LOGGER.info(
            "Rodel WorldMap 3D pipelines compiled (opaque={}, translucent={}, resolve={}, medallion={})",
            opaqueAvailable, translucentAvailable, resolveAvailable, medallionResolveAvailable
        );
    }

    private static boolean probe(RenderPipeline pipeline, RenderPassLayout.Subpass subpass) {
        try {
            return RenderSystem.getCompiledPipelineNullable(pipeline, subpass) != null;
        } catch (RuntimeException e) {
            LOGGER.warn("WorldMap pipeline {} failed to compile", pipeline.getLocation(), e);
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

    public static boolean medallionResolveAvailable() {
        ensureChecked();
        return medallionResolveAvailable;
    }

    public static void invalidate() {
        checked = false;
        opaqueAvailable = false;
        translucentAvailable = false;
        resolveAvailable = false;
        medallionResolveAvailable = false;
    }
}
