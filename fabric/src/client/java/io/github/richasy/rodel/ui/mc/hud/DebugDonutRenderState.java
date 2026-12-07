package io.github.richasy.rodel.ui.mc.hud;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Zero-allocation, cross-backend (Vulkan 1.4 &amp; OpenGL 3.3) flat 2D architectural donut chart
 * mesh emitted through vanilla {@link RenderPipelines#GUI} ({@code POSITION_COLOR} quads) with
 * zero extra shaders or GPU texture allocations.
 */
public final class DebugDonutRenderState implements GuiElementRenderState {
    private static final int TOTAL_SEGMENTS = 96;
    private static final float INNER_RADIUS_RATIO = 0.56f;

    public record SliceArc(float fraction, int colorArgb) {}

    private final Matrix3x2f pose;
    private final float centerX;
    private final float centerY;
    private final float outerRadius;
    private final float innerRadius;
    private final List<SliceArc> slices;
    private final int trackColorArgb;
    private final @Nullable ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private DebugDonutRenderState(
        Matrix3x2fc pose,
        float centerX,
        float centerY,
        float outerRadius,
        float innerRadius,
        List<SliceArc> slices,
        int trackColorArgb,
        @Nullable ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.centerX = centerX;
        this.centerY = centerY;
        this.outerRadius = outerRadius;
        this.innerRadius = innerRadius;
        this.slices = List.copyOf(slices);
        this.trackColorArgb = trackColorArgb;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static @Nullable DebugDonutRenderState create(
        Matrix3x2fc pose,
        Rect anchorRect,
        List<SliceArc> slices,
        int trackColorArgb,
        @Nullable ScreenRectangle scissorArea
    ) {
        if (anchorRect == null || anchorRect.isEmpty()) {
            return null;
        }
        float outerR = Math.min(anchorRect.width(), anchorRect.height()) * 0.48f;
        if (outerR < 6f) {
            return null;
        }
        float cx = anchorRect.x() + anchorRect.width() * 0.5f;
        float cy = anchorRect.y() + anchorRect.height() * 0.5f;
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(
            pose,
            anchorRect.x(),
            anchorRect.y(),
            anchorRect.right(),
            anchorRect.bottom()
        );
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        return new DebugDonutRenderState(
            pose,
            cx,
            cy,
            outerR,
            outerR * INNER_RADIUS_RATIO,
            slices,
            trackColorArgb,
            scissorArea,
            clipped
        );
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
        return scissorArea;
    }

    @Override
    public ScreenRectangle bounds() {
        return bounds;
    }

    @Override
    public void buildVertices(VertexConsumer vc) {
        // Base ring track for seamless coverage.
        emitRingSpan(vc, 0.0, Math.PI * 2.0, TOTAL_SEGMENTS, trackColorArgb);

        double angle = -Math.PI * 0.5; // Start at 12 o'clock clockwise.
        double fullCircle = Math.PI * 2.0;
        double remaining = 1.0;
        for (SliceArc slice : slices) {
            double frac = Math.max(0.0, Math.min(remaining, slice.fraction()));
            if (frac <= 0.002) {
                continue;
            }
            double span = frac * fullCircle;
            int segs = Math.max(2, (int) Math.ceil(frac * TOTAL_SEGMENTS));
            // Subtle 1-degree hairline gap between slices for crisp architectural clarity.
            double gap = slices.size() > 1 ? Math.min(span * 0.12, 0.022) : 0.0;
            emitRingSpan(vc, angle + gap * 0.5, angle + span - gap * 0.5, segs, slice.colorArgb());
            angle += span;
            remaining -= frac;
            if (remaining <= 0.001) {
                break;
            }
        }
    }

    private void emitRingSpan(
        VertexConsumer vc,
        double startRad,
        double endRad,
        int segments,
        int argb
    ) {
        if (endRad <= startRad || ((argb >>> 24) & 0xFF) == 0) {
            return;
        }
        double step = (endRad - startRad) / Math.max(1, segments);
        for (int i = 0; i < segments; i++) {
            double a0 = startRad + i * step;
            double a1 = startRad + (i + 1) * step;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);

            float ox0 = centerX + c0 * outerRadius;
            float oy0 = centerY + s0 * outerRadius;
            float ox1 = centerX + c1 * outerRadius;
            float oy1 = centerY + s1 * outerRadius;
            float ix1 = centerX + c1 * innerRadius;
            float iy1 = centerY + s1 * innerRadius;
            float ix0 = centerX + c0 * innerRadius;
            float iy0 = centerY + s0 * innerRadius;

            // Emit both windings or standard CCW GUI quad (outer0 -> inner0 -> inner1 -> outer1).
            vc.addVertexWith2DPose(pose, ox0, oy0).setColor(argb);
            vc.addVertexWith2DPose(pose, ix0, iy0).setColor(argb);
            vc.addVertexWith2DPose(pose, ix1, iy1).setColor(argb);
            vc.addVertexWith2DPose(pose, ox1, oy1).setColor(argb);
        }
    }
}
