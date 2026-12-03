package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Single-quad RenderPearl Vulkan element rendering an antialiased SDF surface with
 * vertical material sheen, crisp border, RMCL 4-edge shallow micro-bevel, and corner glint.
 * All surfaces on screen batch into a single Vulkan draw call.
 */
public final class SurfaceSdfRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final float cornerRadius;
    private final int fillTop;
    private final int fillBottom;
    private final float borderWidth;
    private final int borderPackedLo;
    private final int borderPackedHi;
    private final int bevelPackedLo;
    private final int bevelPackedHi;
    private final float bevelMode;
    private final float shadowAlpha;
    private final float glintStrength;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private SurfaceSdfRenderState(
        Matrix3x2fc pose,
        DrawCommand.Surface surface,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = surface.bounds();
        this.cornerRadius = surface.cornerRadius();
        this.fillTop = surface.fillTop();
        this.fillBottom = surface.fillBottom();
        this.borderWidth = surface.borderWidth();
        this.borderPackedLo = packRg(surface.borderColor());
        this.borderPackedHi = packBa(surface.borderColor());
        this.bevelPackedLo = packRg(surface.bevelHighlight());
        this.bevelPackedHi = packBa(surface.bevelHighlight());
        this.bevelMode = encodeBevelMode(surface.bevelStyle());
        this.shadowAlpha = ((surface.bevelShadow() >>> 24) & 0xFF) / 255f;
        this.glintStrength = ((surface.glintColor() >>> 24) & 0xFF) / 255f;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static SurfaceSdfRenderState create(
        Matrix3x2fc pose,
        DrawCommand.Surface surface,
        ScreenRectangle scissorArea
    ) {
        Rect r = surface.bounds();
        if (r.isEmpty()) {
            return null;
        }
        ScreenRectangle rawBounds = computeScreenBounds(pose, r.x() - 1f, r.y() - 1f, r.right() + 1f, r.bottom() + 1f);
        ScreenRectangle clipped = scissorArea != null ? rawBounds.intersection(scissorArea) : rawBounds;
        if (clipped == null) {
            return null;
        }
        return new SurfaceSdfRenderState(pose, surface, scissorArea, clipped);
    }

    private static float encodeBevelMode(BevelStyle style) {
        return switch (style) {
            case FLAT -> 0f;
            case RAISED -> 0.5f;
            case INSET -> -0.5f;
            case ACCENT_RAISED -> 1f;
            case ACCENT_INSET -> -1f;
        };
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

    public static ScreenRectangle computeScreenBounds(Matrix3x2fc pose, float x0, float y0, float x1, float y1) {
        float ax = pose.m00() * x0 + pose.m10() * y0 + pose.m20();
        float ay = pose.m01() * x0 + pose.m11() * y0 + pose.m21();
        float bx = pose.m00() * x1 + pose.m10() * y1 + pose.m20();
        float by = pose.m01() * x1 + pose.m11() * y1 + pose.m21();
        int left = (int) Math.floor(Math.min(ax, bx));
        int top = (int) Math.floor(Math.min(ay, by));
        int right = (int) Math.ceil(Math.max(ax, bx));
        int bottom = (int) Math.ceil(Math.max(ay, by));
        return new ScreenRectangle(left, top, Math.max(1, right - left), Math.max(1, bottom - top));
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.SURFACE_SDF;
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
        // 1px AA bleed around the shape bounds.
        float pad = 1f;
        float x0 = rect.x() - pad;
        float y0 = rect.y() - pad;
        float x1 = rect.right() + pad;
        float y1 = rect.bottom() + pad;

        emitVertex(vc, x0, y0, x0 - cx, y0 - cy, halfW, halfH, fillTop);
        emitVertex(vc, x0, y1, x0 - cx, y1 - cy, halfW, halfH, fillBottom);
        emitVertex(vc, x1, y1, x1 - cx, y1 - cy, halfW, halfH, fillBottom);
        emitVertex(vc, x1, y0, x1 - cx, y0 - cy, halfW, halfH, fillTop);
    }

    private void emitVertex(
        VertexConsumer vc,
        float x,
        float y,
        float lx,
        float ly,
        float halfW,
        float halfH,
        int fillColor
    ) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        vc.addVertex(sx, sy, cornerRadius)
            .setColor(fillColor)
            .setUv(lx, ly)
            .setUv3(halfW, halfH)
            .setUv1(borderPackedLo, borderPackedHi)
            .setUv2(bevelPackedLo, bevelPackedHi)
            .setLineWidth(borderWidth)
            .setNormal(bevelMode, shadowAlpha, glintStrength);
    }
}
