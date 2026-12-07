package io.github.richasy.rodel.ui.mc.container;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.minecraft.client.renderer.BindGroupLayouts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 pipeline for Rodel's procedural workstation signature
 * motif engraving and dual-zone ambient aura layer inside frosted container slabs.
 *
 * <p>Uses zero persistent textures or extra uniform buffers; all parameters stream per quad via
 * {@link RodelPipelines#SDF_VERTEX_FORMAT}.
 */
public final class ContainerOrnamentPipelines {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Container");

    public static final RenderPipeline ORNAMENT = RenderPipeline.builder()
        .withLocation(RodelPipelines.id("pipeline/container_ornament"))
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader(RodelPipelines.id("core/rodel_container_ornament"))
        .withFragmentShader(RodelPipelines.id("core/rodel_container_ornament"))
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withVertexBinding(0, RodelPipelines.SDF_VERTEX_FORMAT)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withCull(false)
        .build();

    private static boolean checked;
    private static boolean available;

    private ContainerOrnamentPipelines() {}

    public static boolean available() {
        if (!checked) {
            checked = true;
            available = probe(ORNAMENT);
            LOGGER.info("Rodel UI container ornament pipeline compiled (available={})", available);
        }
        return available;
    }

    private static boolean probe(RenderPipeline pipeline) {
        try {
            return RenderSystem.getCompiledPipelineNullable(pipeline) != null;
        } catch (RuntimeException e) {
            LOGGER.warn("Container ornament pipeline {} failed to compile", pipeline.getLocation(), e);
            return false;
        }
    }

    public static void invalidate() {
        checked = false;
        available = false;
    }
}
