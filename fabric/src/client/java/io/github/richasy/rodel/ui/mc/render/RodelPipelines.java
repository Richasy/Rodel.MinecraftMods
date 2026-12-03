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
 * All RenderPearl Vulkan/OpenGL custom pipelines compiled from GLSL 330 to SPIR-V by Mojang's ShaderC frontend.
 */
public final class RodelPipelines {
    public static final String NAMESPACE = "rodel_ui";
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    public static final VertexFormat SDF_VERTEX_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .addAttribute("UV3", GpuFormat.RG32_FLOAT)
        .addAttribute("UV1", GpuFormat.RG16_SINT)
        .addAttribute("UV2", GpuFormat.RG16_SINT)
        .addAttribute("LineWidth", GpuFormat.R32_FLOAT)
        .addAttribute("Normal", GpuFormat.RGBA8_SNORM)
        .build();

    public static final VertexFormat TEXT_VERTEX_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .build();

    public static final VertexFormat POSTER_3D_VERTEX_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Normal", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .build();

    public static final BindGroupLayout KAWASE_PARAMS_LAYOUT = BindGroupLayout.builder()
        .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
        .build();

    public static final BindGroupLayout BACKDROP_LAYOUT = BindGroupLayout.builder()
        .withUniform("VistaSampler", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("BackdropParams", UniformType.UNIFORM_BUFFER)
        .build();

    public static final BindGroupLayout PROGRESSIVE_BLUR_LAYOUT = BindGroupLayout.builder()
        .withUniform("Blur0", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("Blur1", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("Blur2", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("Blur3", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("ProgressiveParams", UniformType.UNIFORM_BUFFER)
        .build();

    public static final BindGroupLayout POSTER_UNIFORMS_LAYOUT = BindGroupLayout.builder()
        .withUniform("PosterUniforms", UniformType.UNIFORM_BUFFER)
        .build();

    public static final RenderPipeline SURFACE_SDF = RenderPipeline.builder()
        .withLocation(id("pipeline/surface_sdf"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(id("core/rodel_surface"))
        .withFragmentShader(id("core/rodel_surface"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline SHADOW_SDF = RenderPipeline.builder()
        .withLocation(id("pipeline/shadow_sdf"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(id("core/rodel_shadow"))
        .withFragmentShader(id("core/rodel_shadow"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline TEXT_FREETYPE = RenderPipeline.builder()
        .withLocation(id("pipeline/text_freetype"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexShader(id("core/rodel_text"))
        .withFragmentShader(id("core/rodel_text"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, TEXT_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline ACRYLIC_SDF = RenderPipeline.builder()
        .withLocation(id("pipeline/acrylic_sdf"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexShader(id("core/rodel_acrylic"))
        .withFragmentShader(id("core/rodel_acrylic"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline ICON_SDF = RenderPipeline.builder()
        .withLocation(id("pipeline/icon_sdf"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(id("core/rodel_icon"))
        .withFragmentShader(id("core/rodel_icon"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline ATMOSPHERE = RenderPipeline.builder()
        .withLocation(id("pipeline/atmosphere"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(id("core/rodel_atmosphere"))
        .withFragmentShader(id("core/rodel_atmosphere"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline KAWASE_BLUR = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
        .withLocation(id("pipeline/kawase_blur"))
        .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
        .withBindGroupLayout(KAWASE_PARAMS_LAYOUT)
        .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
        .withFragmentShader(id("core/rodel_kawase"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withCull(false)
        .build();

    public static final RenderPipeline BACKDROP_VISTA = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
        .withLocation(id("pipeline/backdrop_vista"))
        .withBindGroupLayout(BACKDROP_LAYOUT)
        .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
        .withFragmentShader(id("core/rodel_backdrop"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withCull(false)
        .build();

    public static final RenderPipeline PROGRESSIVE_BLUR = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
        .withLocation(id("pipeline/progressive_blur"))
        .withBindGroupLayout(PROGRESSIVE_BLUR_LAYOUT)
        .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
        .withFragmentShader(id("core/rodel_progressive_blur"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withCull(false)
        .build();

    public static final RenderPipeline POSTER_3D = RenderPipeline.builder()
        .withLocation(id("pipeline/poster_3d"))
        .withBindGroupLayout(POSTER_UNIFORMS_LAYOUT)
        .withVertexShader(id("core/rodel_poster3d"))
        .withFragmentShader(id("core/rodel_poster3d"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
        .withVertexBinding(0, POSTER_3D_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withCull(false)
        .build();

    public static final RenderPipeline POSTER_RESOLVE = RenderPipeline.builder()
        .withLocation(id("pipeline/poster_resolve"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexShader(id("core/rodel_poster_resolve"))
        .withFragmentShader(id("core/rodel_poster_resolve"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, TEXT_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    private static boolean coreChecked;
    private static boolean titleChecked;
    private static boolean sdfAvailable;
    private static boolean textAvailable;
    private static boolean blurAvailable;
    private static boolean progressiveBlurAvailable;
    private static boolean backdropAvailable;
    private static boolean iconAvailable;
    private static boolean atmosphereAvailable;
    private static boolean poster3dAvailable;
    private static boolean posterResolveAvailable;

    private RodelPipelines() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NAMESPACE, path);
    }

    public static String backendName() {
        try {
            var device = RenderSystem.tryGetDevice();
            if (device != null && device.getDeviceInfo() != null && device.getDeviceInfo().backendName() != null) {
                return device.getDeviceInfo().backendName();
            }
        } catch (RuntimeException ignored) {
            // Fall back cleanly if queried before device creation.
        }
        return "RenderPearl";
    }

    private static void ensureCoreChecked() {
        if (coreChecked) {
            return;
        }
        coreChecked = true;
        sdfAvailable = probe(SURFACE_SDF) && probe(SHADOW_SDF);
        textAvailable = probe(TEXT_FREETYPE);
        blurAvailable = probe(KAWASE_BLUR) && probe(ACRYLIC_SDF);
        progressiveBlurAvailable = blurAvailable && probe(PROGRESSIVE_BLUR);
        iconAvailable = probe(ICON_SDF);
        LOGGER.info(
            "Rodel UI core RenderPearl pipelines compiled (backend={}, sdf={}, text={}, blur={}, progressive={}, icon={})",
            backendName(), sdfAvailable, textAvailable, blurAvailable, progressiveBlurAvailable, iconAvailable
        );
    }

    private static void ensureTitleChecked() {
        if (titleChecked) {
            return;
        }
        titleChecked = true;
        backdropAvailable = probe(BACKDROP_VISTA);
        atmosphereAvailable = probe(ATMOSPHERE);
        poster3dAvailable = probe(POSTER_3D);
        posterResolveAvailable = probe(POSTER_RESOLVE);
        LOGGER.info(
            "Rodel UI title-effect RenderPearl pipelines compiled (backdrop={}, atmosphere={}, poster3d={}, posterResolve={})",
            backdropAvailable, atmosphereAvailable, poster3dAvailable, posterResolveAvailable
        );
    }

    private static boolean probe(RenderPipeline pipeline) {
        try {
            return RenderSystem.getCompiledPipelineNullable(pipeline) != null;
        } catch (RuntimeException e) {
            LOGGER.warn("Pipeline {} failed to compile", pipeline.getLocation(), e);
            return false;
        }
    }

    public static boolean available() {
        ensureCoreChecked();
        return sdfAvailable;
    }

    public static boolean textAvailable() {
        ensureCoreChecked();
        return textAvailable;
    }

    public static boolean blurAvailable() {
        ensureCoreChecked();
        return blurAvailable;
    }

    public static boolean progressiveBlurAvailable() {
        ensureCoreChecked();
        return progressiveBlurAvailable;
    }

    public static boolean backdropAvailable() {
        ensureTitleChecked();
        return backdropAvailable;
    }

    public static boolean iconAvailable() {
        ensureCoreChecked();
        return iconAvailable;
    }

    public static boolean atmosphereAvailable() {
        ensureTitleChecked();
        return atmosphereAvailable;
    }

    public static boolean poster3dAvailable() {
        ensureTitleChecked();
        return poster3dAvailable;
    }

    public static boolean posterResolveAvailable() {
        ensureTitleChecked();
        return posterResolveAvailable;
    }

    public static void invalidate() {
        coreChecked = false;
        titleChecked = false;
        sdfAvailable = false;
        textAvailable = false;
        blurAvailable = false;
        progressiveBlurAvailable = false;
        backdropAvailable = false;
        iconAvailable = false;
        atmosphereAvailable = false;
        poster3dAvailable = false;
        posterResolveAvailable = false;
    }
}
