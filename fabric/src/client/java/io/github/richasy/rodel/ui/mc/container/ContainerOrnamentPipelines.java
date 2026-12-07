package io.github.richasy.rodel.ui.mc.container;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;

/**
 * Delegates container ornament rendering to the shared {@link RodelPipelines#SURFACE_ORNAMENT}
 * pipeline hosted in {@code :fabric-runtime}.
 */
public final class ContainerOrnamentPipelines {
    public static final RenderPipeline ORNAMENT = RodelPipelines.SURFACE_ORNAMENT;

    private ContainerOrnamentPipelines() {}

    public static boolean available() {
        return RodelPipelines.ornamentAvailable();
    }

    public static void invalidate() {
        RodelPipelines.invalidate();
    }
}
