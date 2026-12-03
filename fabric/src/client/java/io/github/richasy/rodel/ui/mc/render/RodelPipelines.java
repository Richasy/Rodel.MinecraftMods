package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RenderPearl Vulkan/OpenGL custom GUI pipelines compiled from GLSL to SPIR-V by Mojang's ShaderC frontend.
 */
public final class RodelPipelines {
    public static final String NAMESPACE = "rodel_ui";
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private static final VertexFormat SDF_VERTEX_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .addAttribute("UV3", GpuFormat.RG32_FLOAT)
        .addAttribute("UV1", GpuFormat.RG16_SINT)
        .addAttribute("UV2", GpuFormat.RG16_SINT)
        .addAttribute("LineWidth", GpuFormat.R32_FLOAT)
        .addAttribute("Normal", GpuFormat.RGBA8_SNORM)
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

    private static boolean checked;
    private static boolean available;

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

    /**
     * Checks once per resource load whether both SDF pipelines compiled cleanly to SPIR-V.
     */
    public static boolean available() {
        if (checked) {
            return available;
        }
        checked = true;
        try {
            boolean surfaceOk = RenderSystem.getCompiledPipelineNullable(SURFACE_SDF) != null;
            boolean shadowOk = RenderSystem.getCompiledPipelineNullable(SHADOW_SDF) != null;
            available = surfaceOk && shadowOk;
            if (available) {
                LOGGER.info("Rodel UI RenderPearl SDF pipelines compiled cleanly (backend: {})", backendName());
            } else {
                LOGGER.warn("Rodel UI SDF pipelines unavailable (surface={}, shadow={}); falling back to vanilla quads",
                    surfaceOk, shadowOk);
            }
        } catch (RuntimeException e) {
            available = false;
            LOGGER.warn("Failed to compile Rodel UI SDF pipelines; falling back to vanilla quads", e);
        }
        return available;
    }

    public static void invalidate() {
        checked = false;
        available = false;
    }
}
