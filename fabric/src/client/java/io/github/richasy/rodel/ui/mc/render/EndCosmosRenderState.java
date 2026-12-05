package io.github.richasy.rodel.ui.mc.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.screens.system.WinCreditsView;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Procedural RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 deep-space End Cosmos backdrop render state
 * for the literary End Poem book-spread view. Uses zero offscreen textures or persistent buffers.
 */
public final class EndCosmosRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final WinCreditsView.EndCosmosPayload payload;
    private final float opacity;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private EndCosmosRenderState(
        Matrix3x2fc pose,
        Rect rect,
        WinCreditsView.EndCosmosPayload payload,
        float opacity,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.payload = payload;
        this.opacity = opacity;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static EndCosmosRenderState create(
        Matrix3x2fc pose,
        Rect rect,
        WinCreditsView.EndCosmosPayload payload,
        float opacity,
        ScreenRectangle scissorArea
    ) {
        if (rect.isEmpty() || payload == null || !TitlePipelines.endCosmosAvailable()) {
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
        return new EndCosmosRenderState(pose, rect, payload, opacity, scissorArea, clipped);
    }

    @Override
    public RenderPipeline pipeline() {
        return TitlePipelines.END_COSMOS;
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
        float aspect = rect.width() / Math.max(1f, rect.height());
        short splitFixed = (short) Math.round(Math.max(0f, Math.min(0.65f, payload.splitFraction())) * 1000f);
        short progFixed = (short) Math.round(Math.max(0f, Math.min(1f, payload.progressFraction())) * 1000f);
        short haloYFixed = (short) Math.round(Math.max(0.15f, Math.min(0.85f, payload.haloCenterY())) * 1000f);
        short creditsFixed = (short) Math.round(Math.max(0f, Math.min(1f, payload.creditsBlend())) * 1000f);
        float intensity = Math.max(0f, Math.min(1f, opacity));

        emit(vc, rect.x(), rect.y(), 0f, 0f, aspect, splitFixed, progFixed, haloYFixed, creditsFixed, intensity);
        emit(vc, rect.x(), rect.bottom(), 0f, 1f, aspect, splitFixed, progFixed, haloYFixed, creditsFixed, intensity);
        emit(vc, rect.right(), rect.bottom(), 1f, 1f, aspect, splitFixed, progFixed, haloYFixed, creditsFixed, intensity);
        emit(vc, rect.right(), rect.y(), 1f, 0f, aspect, splitFixed, progFixed, haloYFixed, creditsFixed, intensity);
    }

    private void emit(
        VertexConsumer vc,
        float x,
        float y,
        float u,
        float v,
        float aspect,
        short splitFixed,
        short progFixed,
        short haloYFixed,
        short creditsFixed,
        float intensity
    ) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        vc.addVertex(sx, sy, 0f)
            .setColor(0xFFFFFFFF)
            .setUv(u, v)
            .setUv3(payload.timeSeconds(), aspect)
            .setUv1(splitFixed, progFixed)
            .setUv2(haloYFixed, creditsFixed)
            .setLineWidth(intensity)
            .setNormal(0.35f, 0.72f, 0.78f);
    }
}
