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
 * Single-quad RenderPearl Vulkan/OpenGL element rendering a Windows 10 Fluent Reveal Highlight
 * (diffused radial perimeter edge illumination + soft cursor-tracking interior spotlight + optional
 * click bloom pulse). Shares {@link RodelPipelines#SDF_VERTEX_FORMAT} so all Reveal surfaces batch
 * cleanly into a single GPU draw call.
 */
public final class RevealRenderState implements GuiElementRenderState {
    private static final float MAX_LIGHT_RADIUS_PX = 320f;

    private final Matrix3x2f pose;
    private final Rect rect;
    private final float cornerRadius;
    private final int fillColor;
    private final float borderWidth;
    private final short pointerPackedX;
    private final short pointerPackedY;
    private final short borderPackedLo;
    private final short borderPackedHi;
    private final float normBorderR;
    private final float normFillR;
    private final float normPressBloom;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private RevealRenderState(
        Matrix3x2fc pose,
        DrawCommand.Reveal reveal,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = reveal.bounds();
        this.cornerRadius = reveal.cornerRadius();
        this.fillColor = reveal.fillColor();
        this.borderWidth = Math.max(0f, reveal.borderWidth());

        float cx = rect.x() + rect.width() * 0.5f;
        float cy = rect.y() + rect.height() * 0.5f;
        this.pointerPackedX = packQuarterPx(reveal.pointerX() - cx);
        this.pointerPackedY = packQuarterPx(reveal.pointerY() - cy);
        this.borderPackedLo = packRg(reveal.borderColor());
        this.borderPackedHi = packBa(reveal.borderColor());
        this.normBorderR = clamp01(reveal.borderRadiusPx() / MAX_LIGHT_RADIUS_PX);
        this.normFillR = clamp01(reveal.fillRadiusPx() / MAX_LIGHT_RADIUS_PX);
        this.normPressBloom = clamp01(reveal.pressBloom());
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static RevealRenderState create(
        Matrix3x2fc pose,
        DrawCommand.Reveal reveal,
        ScreenRectangle scissorArea
    ) {
        Rect r = reveal.bounds();
        if (r.isEmpty()) {
            return null;
        }
        int borderA = (reveal.borderColor() >>> 24) & 0xFF;
        int fillA = (reveal.fillColor() >>> 24) & 0xFF;
        if (borderA == 0 && fillA == 0) {
            return null;
        }
        ScreenRectangle rawBounds = SurfaceSdfRenderState.computeScreenBounds(
            pose, r.x() - 1f, r.y() - 1f, r.right() + 1f, r.bottom() + 1f
        );
        ScreenRectangle clipped = scissorArea != null ? rawBounds.intersection(scissorArea) : rawBounds;
        if (clipped == null) {
            return null;
        }
        return new RevealRenderState(pose, reveal, scissorArea, clipped);
    }

    private static short packQuarterPx(float value) {
        int q = Math.round(value * 4f);
        return (short) Math.max(-32760, Math.min(32760, q));
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static short packRg(int argb) {
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        return (short) ((g << 8) | r);
    }

    private static short packBa(int argb) {
        int b = argb & 0xFF;
        int a = (argb >>> 24) & 0xFF;
        return (short) ((a << 8) | b);
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.REVEAL_SDF;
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
        float halfW = rect.width() * 0.5f;
        float halfH = rect.height() * 0.5f;
        float cx = rect.x() + halfW;
        float cy = rect.y() + halfH;
        float pad = 1f;
        float x0 = rect.x() - pad;
        float y0 = rect.y() - pad;
        float x1 = rect.right() + pad;
        float y1 = rect.bottom() + pad;

        emitVertex(vc, x0, y0, x0 - cx, y0 - cy, halfW, halfH);
        emitVertex(vc, x0, y1, x0 - cx, y1 - cy, halfW, halfH);
        emitVertex(vc, x1, y1, x1 - cx, y1 - cy, halfW, halfH);
        emitVertex(vc, x1, y0, x1 - cx, y0 - cy, halfW, halfH);
    }

    private void emitVertex(
        VertexConsumer vc,
        float x,
        float y,
        float lx,
        float ly,
        float halfW,
        float halfH
    ) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        vc.addVertex(sx, sy, cornerRadius)
            .setColor(fillColor)
            .setUv(lx, ly)
            .setUv3(halfW, halfH)
            .setUv1(pointerPackedX, pointerPackedY)
            .setUv2(borderPackedLo, borderPackedHi)
            .setLineWidth(borderWidth)
            .setNormal(normBorderR, normFillR, normPressBloom);
    }
}
