package io.github.richasy.rodel.ui.mc.container;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Single-quad RenderPearl Vulkan 1.4 &amp; OpenGL 3.3 render state painting a workstation's
 * engraved SDF architectural motif and dual-zone ambient glass aura with zero extra GPU allocations.
 */
public final class ContainerOrnamentRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose;
    private final Rect rect;
    private final ContainerOrnamentPayload payload;
    private final float opacity;
    private final @Nullable ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private ContainerOrnamentRenderState(
        Matrix3x2fc pose,
        Rect rect,
        ContainerOrnamentPayload payload,
        float opacity,
        @Nullable ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.payload = payload;
        this.opacity = opacity;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static @Nullable ContainerOrnamentRenderState create(
        Matrix3x2fc pose,
        Rect rect,
        ContainerOrnamentPayload payload,
        float opacity,
        @Nullable ScreenRectangle scissorArea
    ) {
        if (rect == null || rect.isEmpty() || payload == null || opacity <= 0.001f || !ContainerOrnamentPipelines.available()) {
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
        return new ContainerOrnamentRenderState(pose, rect, payload, opacity, scissorArea, clipped);
    }

    private static short packRg(int argb) {
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        return (short) ((g << 8) | r);
    }

    private static short packBa(int argb) {
        int b = argb & 0xFF;
        int a = (argb >>> 24) & 0xFF;
        return (short) ((a << 8) | b);
    }

    @Override
    public RenderPipeline pipeline() {
        return ContainerOrnamentPipelines.ORNAMENT;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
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

        short secRg = packRg(payload.auraSecondaryArgb());
        short secBa = packBa(payload.auraSecondaryArgb());
        short motRg = packRg(payload.motifColorArgb());
        short motBa = packBa(payload.motifColorArgb());

        float auraInt = Math.max(0f, Math.min(1f, payload.auraIntensity() * opacity));
        float motifInt = Math.max(0f, Math.min(1f, payload.motifIntensity() * opacity));
        float lightFlag = payload.lightTheme() ? 1.0f : 0.0f;
        float roleZ = payload.panelRole();
        float motifId = payload.motifId();
        int primaryArgb = payload.auraPrimaryArgb();

        emitVertex(vc, rect.x(), rect.y(), -halfW, -halfH, halfW, halfH, roleZ, primaryArgb, secRg, secBa, motRg, motBa, motifId, auraInt, motifInt, lightFlag);
        emitVertex(vc, rect.x(), rect.bottom(), -halfW, halfH, halfW, halfH, roleZ, primaryArgb, secRg, secBa, motRg, motBa, motifId, auraInt, motifInt, lightFlag);
        emitVertex(vc, rect.right(), rect.bottom(), halfW, halfH, halfW, halfH, roleZ, primaryArgb, secRg, secBa, motRg, motBa, motifId, auraInt, motifInt, lightFlag);
        emitVertex(vc, rect.right(), rect.y(), halfW, -halfH, halfW, halfH, roleZ, primaryArgb, secRg, secBa, motRg, motBa, motifId, auraInt, motifInt, lightFlag);
    }

    private void emitVertex(
        VertexConsumer vc,
        float x,
        float y,
        float lx,
        float ly,
        float halfW,
        float halfH,
        float roleZ,
        int primaryArgb,
        short secRg,
        short secBa,
        short motRg,
        short motBa,
        float motifId,
        float auraInt,
        float motifInt,
        float lightFlag
    ) {
        float sx = pose.m00() * x + pose.m10() * y + pose.m20();
        float sy = pose.m01() * x + pose.m11() * y + pose.m21();
        vc.addVertex(sx, sy, roleZ)
            .setColor(primaryArgb)
            .setUv(lx, ly)
            .setUv3(halfW, halfH)
            .setUv1(secRg, secBa)
            .setUv2(motRg, motBa)
            .setLineWidth(motifId)
            .setNormal(auraInt, motifInt, lightFlag);
    }
}
