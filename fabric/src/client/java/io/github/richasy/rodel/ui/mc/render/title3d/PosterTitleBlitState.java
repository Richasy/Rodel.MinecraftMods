package io.github.richasy.rodel.ui.mc.render.title3d;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Composites the 2x supersampled real-time 3D sculpted stone poster title texture
 * smoothly into the 2D GUI render state with an optional soft silhouette drop shadow.
 */
public final class PosterTitleBlitState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final int tintArgb;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private PosterTitleBlitState(
        Matrix3x2fc pose,
        Rect rect,
        int tintArgb,
        GpuTextureView view,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.tintArgb = tintArgb;
        this.textureSetup = TextureSetup.singleTexture(
            view,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
        );
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static PosterTitleBlitState create(
        Matrix3x2fc pose,
        Rect rect,
        int tintArgb,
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
        return new PosterTitleBlitState(pose, rect, tintArgb, view, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return TitlePipelines.posterResolveAvailable() ? TitlePipelines.POSTER_RESOLVE : RenderPipelines.GUI_TEXTURED;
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
        // RenderPearl offscreen RenderPass targets map NDC +Y (world top) to V=1 on both Vulkan and OpenGL.
        vc.addVertexWith2DPose(pose, rect.x(), rect.y()).setUv(0f, 1f).setColor(tintArgb);
        vc.addVertexWith2DPose(pose, rect.x(), rect.bottom()).setUv(0f, 0f).setColor(tintArgb);
        vc.addVertexWith2DPose(pose, rect.right(), rect.bottom()).setUv(1f, 0f).setColor(tintArgb);
        vc.addVertexWith2DPose(pose, rect.right(), rect.y()).setUv(1f, 1f).setColor(tintArgb);
    }
}
