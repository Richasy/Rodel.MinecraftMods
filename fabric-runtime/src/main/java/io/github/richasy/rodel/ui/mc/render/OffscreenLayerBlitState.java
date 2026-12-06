package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Single-quad GUI element compositing a premultiplied-alpha {@link OffscreenUiLayer} target onto
 * the main framebuffer with exact 1:1 nearest-neighbor sampling and premultiplied opacity fade.
 */
public final class OffscreenLayerBlitState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final int premultipliedColor;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private OffscreenLayerBlitState(
        Matrix3x2fc pose,
        Rect rect,
        int premultipliedColor,
        GpuTextureView view,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.premultipliedColor = premultipliedColor;
        this.textureSetup = TextureSetup.singleTexture(
            view,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)
        );
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static OffscreenLayerBlitState create(
        Matrix3x2fc pose,
        Rect rect,
        GpuTextureView view,
        float opacity,
        ScreenRectangle scissorArea
    ) {
        if (rect == null || rect.isEmpty() || view == null || view.isClosed()) {
            return null;
        }
        float clamped = Math.max(0f, Math.min(1f, opacity));
        if (clamped <= 0.002f) {
            return null;
        }
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(
            pose,
            rect.x(),
            rect.y(),
            rect.right(),
            rect.bottom()
        );
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        int premulColor;
        if (clamped >= 0.999f) {
            premulColor = 0xFFFFFFFF;
        } else {
            int c = Math.round(clamped * 255f);
            premulColor = (c << 24) | (c << 16) | (c << 8) | c;
        }
        return new OffscreenLayerBlitState(pose, rect, premulColor, view, scissorArea, clipped);
    }

    public static OffscreenLayerBlitState createFullscreen(
        Matrix3x2fc pose,
        float guiWidth,
        float guiHeight,
        GpuTextureView view,
        float opacity,
        ScreenRectangle scissorArea
    ) {
        return create(pose, new Rect(0f, 0f, guiWidth, guiHeight), view, opacity, scissorArea);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA;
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
        // RenderPearl offscreen GUI textures rendered with orthoInvertY=true have V=1 at top and V=0 at bottom.
        vc.addVertexWith2DPose(pose, rect.x(), rect.y()).setUv(0f, 1f).setColor(premultipliedColor);
        vc.addVertexWith2DPose(pose, rect.x(), rect.bottom()).setUv(0f, 0f).setColor(premultipliedColor);
        vc.addVertexWith2DPose(pose, rect.right(), rect.bottom()).setUv(1f, 0f).setColor(premultipliedColor);
        vc.addVertexWith2DPose(pose, rect.right(), rect.y()).setUv(1f, 1f).setColor(premultipliedColor);
    }
}
