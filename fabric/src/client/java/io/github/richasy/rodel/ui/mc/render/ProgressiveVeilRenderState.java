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
 * Full-screen GUI element compositing the 4-level progressive variable-radius side blur texture
 * produced by {@link AcrylicBlurEngine} cleanly beneath the editorial typography.
 */
public final class ProgressiveVeilRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private ProgressiveVeilRenderState(
        Matrix3x2fc pose,
        Rect rect,
        GpuTextureView view,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.textureSetup = TextureSetup.singleTexture(
            view,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
        );
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static ProgressiveVeilRenderState create(
        Matrix3x2fc pose,
        Rect rect,
        GpuTextureView view,
        ScreenRectangle scissorArea
    ) {
        if (rect.isEmpty() || view == null || view.isClosed()) {
            return null;
        }
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(pose, rect.x(), rect.y(), rect.right(), rect.bottom());
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        return new ProgressiveVeilRenderState(pose, rect, view, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI_TEXTURED;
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
        // RenderPearl screenquad offscreen texture has V=1 at top of screen and V=0 at bottom.
        vc.addVertexWith2DPose(pose, rect.x(), rect.y()).setUv(0f, 1f).setColor(0xFFFFFFFF);
        vc.addVertexWith2DPose(pose, rect.x(), rect.bottom()).setUv(0f, 0f).setColor(0xFFFFFFFF);
        vc.addVertexWith2DPose(pose, rect.right(), rect.bottom()).setUv(1f, 0f).setColor(0xFFFFFFFF);
        vc.addVertexWith2DPose(pose, rect.right(), rect.y()).setUv(1f, 1f).setColor(0xFFFFFFFF);
    }
}
