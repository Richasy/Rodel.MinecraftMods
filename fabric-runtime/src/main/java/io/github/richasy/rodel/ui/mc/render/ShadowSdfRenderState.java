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
 * Single-quad RenderPearl Vulkan element rendering an analytical Gaussian box shadow
 * (outer or inset) with zero framebuffer render-target overhead.
 */
public final class ShadowSdfRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final DrawCommand.Shadow shadow;
    private final float quadX0;
    private final float quadY0;
    private final float quadX1;
    private final float quadY1;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private ShadowSdfRenderState(
        Matrix3x2fc pose,
        DrawCommand.Shadow shadow,
        float quadX0,
        float quadY0,
        float quadX1,
        float quadY1,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.shadow = shadow;
        this.quadX0 = quadX0;
        this.quadY0 = quadY0;
        this.quadX1 = quadX1;
        this.quadY1 = quadY1;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static ShadowSdfRenderState create(
        Matrix3x2fc pose,
        DrawCommand.Shadow shadow,
        ScreenRectangle scissorArea
    ) {
        Rect r = shadow.bounds();
        if (r.isEmpty() || ((shadow.color() >>> 24) & 0xFF) == 0) {
            return null;
        }
        float expand = shadow.inset() ? 1f : Math.max(2f, shadow.blurSigma() * 2.5f + Math.max(0f, shadow.spread()) + 1f);
        float qx0 = r.x() + shadow.offsetX() - expand;
        float qy0 = r.y() + shadow.offsetY() - expand;
        float qx1 = r.right() + shadow.offsetX() + expand;
        float qy1 = r.bottom() + shadow.offsetY() + expand;
        ScreenRectangle rawBounds = SurfaceSdfRenderState.computeScreenBounds(pose, qx0, qy0, qx1, qy1);
        ScreenRectangle clipped = scissorArea != null ? rawBounds.intersection(scissorArea) : rawBounds;
        if (clipped == null) {
            return null;
        }
        return new ShadowSdfRenderState(pose, shadow, qx0, qy0, qx1, qy1, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.SHADOW_SDF;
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
        Rect r = shadow.bounds();
        float halfW = r.width() * 0.5f;
        float halfH = r.height() * 0.5f;
        float cx = r.x() + shadow.offsetX() + halfW;
        float cy = r.y() + shadow.offsetY() + halfH;
        short encodedRadius = (short) Math.round(Math.max(0f, shadow.cornerRadius()) * 16f);

        emitVertex(vc, quadX0, quadY0, quadX0 - cx, quadY0 - cy, halfW, halfH, encodedRadius);
        emitVertex(vc, quadX0, quadY1, quadX0 - cx, quadY1 - cy, halfW, halfH, encodedRadius);
        emitVertex(vc, quadX1, quadY1, quadX1 - cx, quadY1 - cy, halfW, halfH, encodedRadius);
        emitVertex(vc, quadX1, quadY0, quadX1 - cx, quadY0 - cy, halfW, halfH, encodedRadius);
    }

    private void emitVertex(
        VertexConsumer vc,
        float x,
        float y,
        float lx,
        float ly,
        float halfW,
        float halfH,
        short encodedRadius
    ) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        vc.addVertex(sx, sy, shadow.spread())
            .setColor(shadow.color())
            .setUv(lx, ly)
            .setUv3(halfW, halfH)
            .setUv1(encodedRadius, 0)
            .setUv2(0, 0)
            .setLineWidth(Math.max(0.5f, shadow.blurSigma()))
            .setNormal(shadow.inset() ? 1f : 0f, shadow.cutout() ? 1f : 0f, 0f);
    }
}
