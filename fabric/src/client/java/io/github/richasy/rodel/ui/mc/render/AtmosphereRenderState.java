package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Single-quad Vulkan GPU atmospheric VFX backdrop rendering cinematic twilight/golden grading,
 * diagonal hero light shafts, and 60+ drifting glowing firefly particles at zero CPU cost.
 */
public final class AtmosphereRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final DrawCommand.Atmosphere cmd;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private AtmosphereRenderState(
        Matrix3x2fc pose,
        DrawCommand.Atmosphere cmd,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.cmd = cmd;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static AtmosphereRenderState create(
        Matrix3x2fc pose,
        DrawCommand.Atmosphere cmd,
        ScreenRectangle scissorArea
    ) {
        Rect r = cmd.bounds();
        if (r.isEmpty() || !RodelPipelines.atmosphereAvailable()) {
            return null;
        }
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(pose, r.x(), r.y(), r.right(), r.bottom());
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        return new AtmosphereRenderState(pose, cmd, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.ATMOSPHERE;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public ScreenRectangle scissorArea() {
        return scissorArea;
    }

    @Override
    public ScreenRectangle bounds() {
        return bounds;
    }

    @Override
    public void buildVertices(VertexConsumer vc) {
        Rect r = cmd.bounds();
        float aspect = r.width() / Math.max(1f, r.height());
        short px = (short) Math.round(Math.max(-1f, Math.min(1f, cmd.parallaxX())) * 1000f);
        short py = (short) Math.round(Math.max(-1f, Math.min(1f, cmd.parallaxY())) * 1000f);
        float ar = ((cmd.accentGlowRgb() >>> 16) & 0xFF) / 255f;
        float ag = ((cmd.accentGlowRgb() >>> 8) & 0xFF) / 255f;
        float ab = (cmd.accentGlowRgb() & 0xFF) / 255f;

        emit(vc, r.x(), r.y(), 0f, 0f, aspect, px, py, ar, ag, ab);
        emit(vc, r.x(), r.bottom(), 0f, 1f, aspect, px, py, ar, ag, ab);
        emit(vc, r.right(), r.bottom(), 1f, 1f, aspect, px, py, ar, ag, ab);
        emit(vc, r.right(), r.y(), 1f, 0f, aspect, px, py, ar, ag, ab);
    }

    private void emit(
        VertexConsumer vc,
        float x,
        float y,
        float u,
        float v,
        float aspect,
        short px,
        short py,
        float ar,
        float ag,
        float ab
    ) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        vc.addVertex(sx, sy, cmd.styleMode())
            .setColor(cmd.baseTintArgb())
            .setUv(u, v)
            .setUv3(cmd.timeSeconds(), aspect)
            .setUv1(px, py)
            .setUv2(0, 0)
            .setLineWidth(1f)
            .setNormal(ar, ag, ab);
    }
}
