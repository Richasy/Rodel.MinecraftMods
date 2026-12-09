package io.github.richasy.rodel.ui.mc.hud.vitals;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.diorama.DioramaPipelines;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 pipeline for baking 16-tap RGSS supersampled 3D voxel
 * survival vital miniatures with crisp contour and studio shadow into a single premultiplied atlas.
 */
public final class HudVitalsPipelines {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-HudVitals");

    public static final BindGroupLayout VITALS_BAKE_LAYOUT = BindGroupLayout.builder()
        .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
        .withUniform("VitalsBakeParams", UniformType.UNIFORM_BUFFER)
        .build();

    public static final RenderPipeline VITALS_BAKE = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/hud_vitals_bake"))
        .withBindGroupLayout(VITALS_BAKE_LAYOUT)
        .withVertexShader(RodelPipelines.id("core/rodel_vitals_bake"))
        .withFragmentShader(RodelPipelines.id("core/rodel_vitals_bake"))
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withVertexBinding(0, RodelPipelines.TEXT_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withCull(false)
        .build();

    private static boolean checked;
    private static boolean bakeAvailable;

    private HudVitalsPipelines() {}

    public static boolean available() {
        if (!checked) {
            checked = true;
            bakeAvailable = DioramaPipelines.available() && probe(VITALS_BAKE);
            LOGGER.info(
                "Rodel UI 3D HUD vitals atlas pipelines compiled (diorama3d={}, bake={})",
                DioramaPipelines.available(),
                bakeAvailable
            );
        }
        return bakeAvailable;
    }

    private static boolean probe(RenderPipeline pipeline) {
        try {
            return RenderSystem.getCompiledPipelineNullable(
                pipeline,
                RenderPassLayouts.COLOR_ONLY.subpass(0)
            ) != null;
        } catch (RuntimeException e) {
            LOGGER.warn("HUD vitals pipeline {} failed to compile", pipeline.getLocation(), e);
            return false;
        }
    }

    public static void invalidate() {
        checked = false;
        bakeAvailable = false;
    }
}
