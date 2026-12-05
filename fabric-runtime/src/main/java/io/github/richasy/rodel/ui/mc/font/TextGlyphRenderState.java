package io.github.richasy.rodel.ui.mc.font;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

import java.util.List;

/**
 * Batched Vulkan glyph run emitted by {@link RodelFontEngine}, rendering an entire string's
 * physical-pixel glyphs in a single draw call against the shared FreeType atlas.
 */
public final class TextGlyphRenderState implements GuiElementRenderState {
    public record GlyphQuad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {}

    private final Matrix3x2f pose;
    private final List<GlyphQuad> quads;
    private final int color;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    public TextGlyphRenderState(
        Matrix3x2fc pose,
        List<GlyphQuad> quads,
        int color,
        GpuTextureView atlasView,
        GpuSampler sampler,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.quads = quads;
        this.color = color;
        this.textureSetup = TextureSetup.singleTexture(atlasView, sampler);
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.TEXT_FREETYPE;
    }

    @Override
    public TextureSetup textureSetup() {
        return textureSetup;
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
        for (int i = 0, size = quads.size(); i < size; i++) {
            GlyphQuad q = quads.get(i);
            emit(vc, q.x0(), q.y0(), q.u0(), q.v0());
            emit(vc, q.x0(), q.y1(), q.u0(), q.v1());
            emit(vc, q.x1(), q.y1(), q.u1(), q.v1());
            emit(vc, q.x1(), q.y0(), q.u1(), q.v0());
        }
    }

    private void emit(VertexConsumer vc, float x, float y, float u, float v) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        vc.addVertex(sx, sy, 0f)
            .setColor(color)
            .setUv(u, v);
    }
}
