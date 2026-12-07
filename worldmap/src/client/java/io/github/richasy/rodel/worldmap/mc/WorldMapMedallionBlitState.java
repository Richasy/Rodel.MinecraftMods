package io.github.richasy.rodel.worldmap.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Composites the live 320x320 sculpted 3D HUD medallion texture into the GUI render state using
 * 16-tap RGSS analytical supersampling with a crisp outer graphic ink contour.
 */
public final class WorldMapMedallionBlitState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final int tintArgb;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private WorldMapMedallionBlitState(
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

    public static WorldMapMedallionBlitState create(
        Matrix3x2fc pose,
        Rect rect,
        int tintArgb,
        GpuTextureView view,
        ScreenRectangle scissorArea
    ) {
        if (rect.isEmpty() || view == null || view.isClosed()) {
            return null;
        }
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(
            pose, rect.x(), rect.y(), rect.right(), rect.bottom()
        );
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        return new WorldMapMedallionBlitState(pose, rect, tintArgb, view, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return WorldMapPipelines.medallionResolveAvailable()
            ? WorldMapPipelines.WORLDMAP_RESOLVE_MEDALLION
            : RenderPipelines.GUI_TEXTURED;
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
