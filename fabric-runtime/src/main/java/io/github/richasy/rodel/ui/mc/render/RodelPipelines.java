package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reusable core RenderPearl Vulkan/OpenGL pipelines compiled from GLSL 330 to SPIR-V by Mojang's
 * ShaderC frontend (SDF surfaces/shadows, FreeType text/Fluent icons, SDF icons, Dual-Kawase Acrylic,
 * and 4-level progressive variable-radius blur).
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

    public static final BindGroupLayout KAWASE_PARAMS_LAYOUT = BindGroupLayout.builder()
        .withUniform("KawaseParams", UniformType.UNIFORM_BUFFER)
        .build();

    public static final BindGroupLayout PROGRESSIVE_BLUR_LAYOUT = BindGroupLayout.builder()
        .withUniform("Blur0", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("Blur1", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("Blur2", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("Blur3", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("ProgressiveParams", UniformType.UNIFORM_BUFFER)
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

    public static final RenderPipeline REVEAL_SDF = RenderPipeline.builder()
        .withLocation(id("pipeline/reveal_sdf"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(id("core/rodel_reveal"))
        .withFragmentShader(id("core/rodel_reveal"))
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

    public static final RenderPipeline HUD_LOCAL_BLUR = RenderPipeline.builder()
        .withLocation(id("pipeline/hud_local_blur"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1)
        .withVertexShader(id("core/rodel_hud_blur"))
        .withFragmentShader(id("core/rodel_hud_blur"))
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

    public static final RenderPipeline SURFACE_ORNAMENT = RenderPipeline.builder()
        .withLocation(id("pipeline/surface_ornament"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(id("core/rodel_container_ornament"))
        .withFragmentShader(id("core/rodel_container_ornament"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    public static final RenderPipeline KAWASE_BLUR = RenderPipeline.builder()
        .withLocation(id("pipeline/kawase_blur"))
        .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
        .withBindGroupLayout(KAWASE_PARAMS_LAYOUT)
        .withVertexShader(Identifier.withDefaultNamespace("core/screentriangle"))
        .withFragmentShader(id("core/rodel_kawase"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withCull(false)
        .build();

    public static final RenderPipeline PROGRESSIVE_BLUR = RenderPipeline.builder()
        .withLocation(id("pipeline/progressive_blur"))
        .withBindGroupLayout(PROGRESSIVE_BLUR_LAYOUT)
        .withVertexShader(Identifier.withDefaultNamespace("core/screentriangle"))
        .withFragmentShader(id("core/rodel_progressive_blur"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withCull(false)
        .build();

    public static final GuiPipeline SURFACE_SDF_GUI = GuiPipeline.of(() -> SURFACE_SDF);
    public static final GuiPipeline SHADOW_SDF_GUI = GuiPipeline.of(() -> SHADOW_SDF);
    public static final GuiPipeline REVEAL_SDF_GUI = GuiPipeline.of(() -> REVEAL_SDF);
    public static final GuiPipeline TEXT_FREETYPE_GUI = GuiPipeline.of(() -> TEXT_FREETYPE);
    public static final GuiPipeline ACRYLIC_SDF_GUI = GuiPipeline.of(() -> ACRYLIC_SDF);
    public static final GuiPipeline HUD_LOCAL_BLUR_GUI = GuiPipeline.of(() -> HUD_LOCAL_BLUR);
    public static final GuiPipeline ICON_SDF_GUI = GuiPipeline.of(() -> ICON_SDF);
    public static final GuiPipeline SURFACE_ORNAMENT_GUI = GuiPipeline.of(() -> SURFACE_ORNAMENT);

    private static boolean coreChecked;
    private static boolean sdfAvailable;
    private static boolean revealAvailable;
    private static boolean textAvailable;
    private static boolean blurAvailable;
    private static boolean progressiveBlurAvailable;
    private static boolean hudLocalBlurAvailable;
    private static boolean iconAvailable;
    private static boolean ornamentAvailable;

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
        revealAvailable = probe(REVEAL_SDF);
        textAvailable = probe(TEXT_FREETYPE);
        blurAvailable = probe(KAWASE_BLUR) && probe(ACRYLIC_SDF);
        progressiveBlurAvailable = blurAvailable && probe(PROGRESSIVE_BLUR);
        hudLocalBlurAvailable = probe(KAWASE_BLUR) && probe(HUD_LOCAL_BLUR);
        iconAvailable = probe(ICON_SDF);
        ornamentAvailable = probe(SURFACE_ORNAMENT);
        LOGGER.info(
            "Rodel UI core RenderPearl pipelines compiled (backend={}, sdf={}, reveal={}, text={}, blur={}, progressive={}, hudLocalBlur={}, icon={}, ornament={})",
            backendName(), sdfAvailable, revealAvailable, textAvailable, blurAvailable, progressiveBlurAvailable, hudLocalBlurAvailable, iconAvailable, ornamentAvailable
        );
    }

    private static boolean probe(RenderPipeline pipeline) {
        try {
            return RenderSystem.getCompiledPipelineNullable(pipeline, RenderPassLayouts.COLOR_ONLY.subpass(0)) != null;
        } catch (RuntimeException e) {
            LOGGER.warn("Pipeline {} failed to compile", pipeline.getLocation(), e);
            return false;
        }
    }

    public static boolean available() {
        ensureCoreChecked();
        return sdfAvailable;
    }

    public static boolean revealAvailable() {
        ensureCoreChecked();
        return revealAvailable;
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

    public static boolean hudLocalBlurAvailable() {
        ensureCoreChecked();
        return hudLocalBlurAvailable;
    }

    public static boolean iconAvailable() {
        ensureCoreChecked();
        return iconAvailable;
    }

    public static boolean ornamentAvailable() {
        ensureCoreChecked();
        return ornamentAvailable;
    }

    public static void invalidate() {
        coreChecked = false;
        sdfAvailable = false;
        revealAvailable = false;
        textAvailable = false;
        blurAvailable = false;
        progressiveBlurAvailable = false;
        hudLocalBlurAvailable = false;
        iconAvailable = false;
        ornamentAvailable = false;
    }
}
