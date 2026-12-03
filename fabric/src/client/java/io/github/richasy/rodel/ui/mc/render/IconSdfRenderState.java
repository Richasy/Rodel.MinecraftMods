package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

import java.util.List;

/**
 * Analytic SDF vector icon primitive batch rendered in a single Vulkan draw call
 * with resolution-independent {@code fwidth} antialiasing and round line caps.
 */
public final class IconSdfRenderState implements GuiElementRenderState {
    public record Stroke(float kind, float ax, float ay, float bx, float by, float halfStroke) {}

    private final Matrix3x2f pose;
    private final float x;
    private final float y;
    private final float size;
    private final int color;
    private final List<Stroke> strokes;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private IconSdfRenderState(
        Matrix3x2fc pose,
        float x,
        float y,
        float size,
        int color,
        List<Stroke> strokes,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.x = x;
        this.y = y;
        this.size = size;
        this.color = color;
        this.strokes = strokes;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static IconSdfRenderState create(
        Matrix3x2fc pose,
        float x,
        float y,
        float size,
        int color,
        List<Stroke> strokes,
        ScreenRectangle scissorArea
    ) {
        if (strokes.isEmpty() || size <= 0f || ((color >>> 24) & 0xFF) == 0) {
            return null;
        }
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(pose, x - 1f, y - 1f, x + size + 1f, y + size + 1f);
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        return new IconSdfRenderState(pose, x, y, size, color, strokes, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.ICON_SDF;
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
        float x0 = x;
        float y0 = y;
        float x1 = x + size;
        float y1 = y + size;
        for (Stroke s : strokes) {
            short b0 = (short) Math.round(s.bx() * 64f);
            short b1 = (short) Math.round(s.by() * 64f);
            emit(vc, x0, y0, 0f, 0f, s, b0, b1);
            emit(vc, x0, y1, 0f, 24f, s, b0, b1);
            emit(vc, x1, y1, 24f, 24f, s, b0, b1);
            emit(vc, x1, y0, 24f, 0f, s, b0, b1);
        }
    }

    private void emit(VertexConsumer vc, float px, float py, float lx, float ly, Stroke s, short b0, short b1) {
        float sx = pose.m00() * px + pose.m10() * py + pose.m20();
        float sy = pose.m01() * px + pose.m11() * py + pose.m21();
        vc.addVertex(sx, sy, s.kind())
            .setColor(color)
            .setUv(lx, ly)
            .setUv3(s.ax(), s.ay())
            .setUv1(b0, b1)
            .setUv2(0, 0)
            .setLineWidth(s.halfStroke())
            .setNormal(0f, 0f, 0f);
    }
}
