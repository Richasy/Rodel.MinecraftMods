package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Single-quad Vulkan Acrylic frosted-glass element sampling the live Dual-Kawase blurred
 * backdrop texture at exact screen-space UV coordinates with SDF edge clipping and micro-grain.
 */
public final class AcrylicRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final float cornerRadius;
    private final int tintColor;
    private final float layerOpacity;
    private final float guiWidth;
    private final float guiHeight;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private AcrylicRenderState(
        Matrix3x2fc pose,
        DrawCommand.Acrylic ac,
        float layerOpacity,
        float guiWidth,
        float guiHeight,
        GpuTextureView blurredView,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = ac.bounds();
        this.cornerRadius = ac.cornerRadius();
        this.tintColor = ac.tintColor();
        this.layerOpacity = Math.max(0f, Math.min(1f, layerOpacity));
        this.guiWidth = Math.max(1f, guiWidth);
        this.guiHeight = Math.max(1f, guiHeight);
        this.textureSetup = TextureSetup.singleTexture(
            blurredView,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
        );
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static AcrylicRenderState create(
        Matrix3x2fc pose,
        DrawCommand.Acrylic ac,
        float layerOpacity,
        ScreenRectangle scissorArea
    ) {
        if (ac.bounds().isEmpty() || !RodelPipelines.blurAvailable()) {
            return null;
        }
        AcrylicBlurEngine.markRequestedThisFrame();
        GpuTextureView view = AcrylicBlurEngine.blurredBackdropView();
        if (view == null) {
            return null;
        }
        var window = Minecraft.getInstance().getWindow();
        if (window == null || window.getGuiScaledWidth() <= 0 || window.getGuiScaledHeight() <= 0) {
            return null;
        }
        Rect r = ac.bounds();
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(pose, r.x() - 1f, r.y() - 1f, r.right() + 1f, r.bottom() + 1f);
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        return new AcrylicRenderState(pose, ac, layerOpacity, window.getGuiScaledWidth(), window.getGuiScaledHeight(), view, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.ACRYLIC_SDF;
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

    private void emitVertex(VertexConsumer vc, float x, float y, float lx, float ly, float halfW, float halfH) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        short su = (short) Math.max(0, Math.min(16384, Math.round((sx / guiWidth) * 16384f)));
        // RenderPearl main framebuffer V=0 is at the bottom of the screen, while GUI Y=0 is at the top.
        short sv = (short) Math.max(0, Math.min(16384, Math.round((1f - sy / guiHeight) * 16384f)));
        vc.addVertex(sx, sy, cornerRadius)
            .setColor(tintColor)
            .setUv(lx, ly)
            .setUv3(halfW, halfH)
            .setUv1(su, sv)
            .setUv2(480, 14) // luminosity=0.48, subtle frosted micro-grain=0.014
            .setLineWidth(layerOpacity)
            .setNormal(0f, 0f, 0f);
    }
}
