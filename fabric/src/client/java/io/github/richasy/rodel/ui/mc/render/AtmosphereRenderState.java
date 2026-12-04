package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Fallback single-quad Vulkan GPU atmospheric scrim used before the 4-level progressive blur target warms up.
 */
public final class AtmosphereRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final ProgressiveAtmosphereNode.Payload payload;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private AtmosphereRenderState(
        Matrix3x2fc pose,
        Rect rect,
        ProgressiveAtmosphereNode.Payload payload,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.payload = payload;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static AtmosphereRenderState create(
        Matrix3x2fc pose,
        Rect rect,
        ProgressiveAtmosphereNode.Payload payload,
        ScreenRectangle scissorArea
    ) {
        if (rect.isEmpty() || payload == null || !TitlePipelines.atmosphereAvailable()) {
            return null;
        }
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(pose, rect.x(), rect.y(), rect.right(), rect.bottom());
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        return new AtmosphereRenderState(pose, rect, payload, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return TitlePipelines.ATMOSPHERE;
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
        float aspect = rect.width() / Math.max(1f, rect.height());
        short px = (short) Math.round(Math.max(-1f, Math.min(1f, payload.parallaxX())) * 1000f);
        short py = (short) Math.round(Math.max(-1f, Math.min(1f, payload.parallaxY())) * 1000f);
        float ar = ((payload.accentGlowRgb() >>> 16) & 0xFF) / 255f;
        float ag = ((payload.accentGlowRgb() >>> 8) & 0xFF) / 255f;
        float ab = (payload.accentGlowRgb() & 0xFF) / 255f;

        emit(vc, rect.x(), rect.y(), 0f, 0f, aspect, px, py, ar, ag, ab);
        emit(vc, rect.x(), rect.bottom(), 0f, 1f, aspect, px, py, ar, ag, ab);
        emit(vc, rect.right(), rect.bottom(), 1f, 1f, aspect, px, py, ar, ag, ab);
        emit(vc, rect.right(), rect.y(), 1f, 0f, aspect, px, py, ar, ag, ab);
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
        vc.addVertex(sx, sy, payload.styleMode())
            .setColor(payload.baseTintArgb())
            .setUv(u, v)
            .setUv3(payload.timeSeconds(), aspect)
            .setUv1(px, py)
            .setUv2(0, 0)
            .setLineWidth(Math.max(0f, Math.min(1f, payload.curtainProgress())))
            .setNormal(ar, ag, ab);
    }
}
