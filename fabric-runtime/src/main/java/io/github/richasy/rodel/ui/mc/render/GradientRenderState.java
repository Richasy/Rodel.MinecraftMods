package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Supports both vertical and horizontal 4-corner linear gradient fills on vanilla {@link RenderPipelines#GUI}.
 */
public final class GradientRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final int topLeft;
    private final int topRight;
    private final int bottomRight;
    private final int bottomLeft;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private GradientRenderState(
        Matrix3x2fc pose,
        Rect rect,
        int topLeft,
        int topRight,
        int bottomRight,
        int bottomLeft,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.topLeft = topLeft;
        this.topRight = topRight;
        this.bottomRight = bottomRight;
        this.bottomLeft = bottomLeft;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static GradientRenderState create(
        Matrix3x2fc pose,
        Rect rect,
        int startColor,
        int endColor,
        boolean horizontal,
        ScreenRectangle scissorArea
    ) {
        if (rect.isEmpty()) {
            return null;
        }
        ScreenRectangle raw = SurfaceSdfRenderState.computeScreenBounds(pose, rect.x(), rect.y(), rect.right(), rect.bottom());
        ScreenRectangle clipped = scissorArea != null ? raw.intersection(scissorArea) : raw;
        if (clipped == null) {
            return null;
        }
        int tl = startColor;
        int tr = horizontal ? endColor : startColor;
        int br = endColor;
        int bl = horizontal ? startColor : endColor;
        return new GradientRenderState(pose, rect, tl, tr, br, bl, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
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
        vc.addVertexWith2DPose(pose, rect.x(), rect.y()).setColor(topLeft);
        vc.addVertexWith2DPose(pose, rect.x(), rect.bottom()).setColor(bottomLeft);
        vc.addVertexWith2DPose(pose, rect.right(), rect.bottom()).setColor(bottomRight);
        vc.addVertexWith2DPose(pose, rect.right(), rect.y()).setColor(topRight);
    }
}
