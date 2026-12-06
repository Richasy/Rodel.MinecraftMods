package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Single-quad RenderPearl GUI element rendering a localized, smoothly feathered two-stage
 * progressive blur behind an In-Game HUD widget using {@link RodelPipelines#HUD_LOCAL_BLUR}
 * and {@link AcrylicBlurEngine}'s lightweight Tier 1 ({@code Blur1} ~4px + {@code Blur2} ~12px)
 * downsample pyramid.
 */
public final class HudLocalBlurRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final float featherPx;
    private final int packedTint;
    private final int blurStrengthPacked;
    private final int lightFlagPacked;
    private final float layerOpacity;
    private final float guiWidth;
    private final float guiHeight;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private HudLocalBlurRenderState(
        Matrix3x2fc pose,
        Rect rect,
        float featherPx,
        int packedTint,
        int blurStrengthPacked,
        int lightFlagPacked,
        float layerOpacity,
        float guiWidth,
        float guiHeight,
        GpuTextureView blur1,
        GpuTextureView blur2,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.featherPx = featherPx;
        this.packedTint = packedTint;
        this.blurStrengthPacked = blurStrengthPacked;
        this.lightFlagPacked = lightFlagPacked;
        this.layerOpacity = layerOpacity;
        this.guiWidth = Math.max(1f, guiWidth);
        this.guiHeight = Math.max(1f, guiHeight);
        GpuSampler linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        this.textureSetup = TextureSetup.doubleTexture(blur1, linear, blur2, linear);
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static HudLocalBlurRenderState create(
        Matrix3x2fc pose,
        Rect bounds,
        float featherPx,
        float blurStrength,
        int tintArgb,
        float maxTintOpacity,
        boolean lightTheme,
        float layerOpacity,
        ScreenRectangle scissorArea
    ) {
        if (bounds == null || bounds.isEmpty() || layerOpacity <= 0.002f || !RodelPipelines.hudLocalBlurAvailable()) {
            return null;
        }
        if (!AcrylicBlurEngine.prepareHudLocalBlurTargets()) {
            return null;
        }
        GpuTextureView blur1 = AcrylicBlurEngine.blurLevel1View();
        GpuTextureView blur2 = AcrylicBlurEngine.blurLevel2View();
        if (blur1 == null || blur2 == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        float orthoW = 0f;
        float orthoH = 0f;
        if (mc.gameRenderer != null) {
            var ws = mc.gameRenderer.gameRenderState().windowRenderState;
            if (ws != null && ws.width > 0 && ws.height > 0 && ws.guiScale > 0) {
                orthoW = (float) ws.width / (float) ws.guiScale;
                orthoH = (float) ws.height / (float) ws.guiScale;
            }
        }
        if (orthoW <= 0f || orthoH <= 0f) {
            var window = mc.getWindow();
            if (window == null || window.getWidth() <= 0 || window.getHeight() <= 0) {
                return null;
            }
            int scale = Math.max(1, window.getGuiScale());
            orthoW = (float) window.getWidth() / (float) scale;
            orthoH = (float) window.getHeight() / (float) scale;
        }
        if (orthoW <= 0f || orthoH <= 0f) {
            return null;
        }

        boolean edgeGradient = featherPx < 0f;
        float effectiveFeather = edgeGradient ? featherPx : Math.max(1f, featherPx);
        float expand = edgeGradient ? 0f : (effectiveFeather + 1f);
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(
            pose,
            bounds.x() - expand,
            bounds.y() - expand,
            bounds.right() + expand,
            bounds.bottom() + expand
        );
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }

        float clampedStrength = Math.max(0f, Math.min(1f, blurStrength));
        float clampedMaxTint = Math.max(0f, Math.min(1f, maxTintOpacity));
        float clampedLayerOpacity = Math.max(0f, Math.min(1f, layerOpacity));
        int packedTint = (tintArgb & 0x00FFFFFF) | (Math.round(clampedMaxTint * 255f) << 24);
        int strengthPacked = Math.round(clampedStrength * 1000f);
        int lightPacked = lightTheme ? 1000 : 0;

        return new HudLocalBlurRenderState(
            pose,
            bounds,
            effectiveFeather,
            packedTint,
            strengthPacked,
            lightPacked,
            clampedLayerOpacity,
            orthoW,
            orthoH,
            blur1,
            blur2,
            scissorArea,
            clipped
        );
    }

    @Override
    public RenderPipeline pipeline() {
        return RodelPipelines.HUD_LOCAL_BLUR;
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
        float expand = featherPx < 0f ? 0f : (featherPx + 1f);
        float x0 = rect.x() - expand;
        float y0 = rect.y() - expand;
        float x1 = rect.right() + expand;
        float y1 = rect.bottom() + expand;

        emitVertex(vc, x0, y0, x0 - cx, y0 - cy, halfW, halfH);
        emitVertex(vc, x0, y1, x0 - cx, y1 - cy, halfW, halfH);
        emitVertex(vc, x1, y1, x1 - cx, y1 - cy, halfW, halfH);
        emitVertex(vc, x1, y0, x1 - cx, y0 - cy, halfW, halfH);
    }

    private void emitVertex(VertexConsumer vc, float x, float y, float lx, float ly, float halfW, float halfH) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        // Unclamped signed screen UVs prevent edge-overhanging feather quads from warping linear interpolation.
        short su = (short) Math.max(-32000, Math.min(32000, Math.round((sx / guiWidth) * 16384f)));
        short sv = (short) Math.max(-32000, Math.min(32000, Math.round((1f - sy / guiHeight) * 16384f)));
        vc.addVertex(sx, sy, featherPx)
            .setColor(packedTint)
            .setUv(lx, ly)
            .setUv3(halfW, halfH)
            .setUv1(su, sv)
            .setUv2(blurStrengthPacked, lightFlagPacked)
            .setLineWidth(layerOpacity)
            .setNormal(0f, 0f, 0f);
    }
}
