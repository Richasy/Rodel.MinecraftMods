package io.github.richasy.rodel.ui.mc.hud.vitals;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import io.github.richasy.rodel.ui.screens.hud.HudVitalSprite;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Single-quad GUI element drawing one {@code 64x64} cell from the baked premultiplied-alpha
 * 3D voxel vitals atlas via {@link RenderPipelines#GUI_TEXTURED_PREMULTIPLIED_ALPHA}.
 */
public final class HudVitalsAtlasBlitState implements GuiElementRenderState {
    private static final float HALF_TEXEL_U = 0.5f / HudVitalSprite.ATLAS_WIDTH_PX;
    private static final float HALF_TEXEL_V = 0.5f / HudVitalSprite.ATLAS_HEIGHT_PX;

    private final Matrix3x2f pose;
    private final Rect rect;
    private final float u0;
    private final float vBottom;
    private final float u1;
    private final float vTop;
    private final int premultipliedColor;
    private final TextureSetup textureSetup;
    private final ScreenRectangle scissorArea;
    private final ScreenRectangle bounds;

    private HudVitalsAtlasBlitState(
        Matrix3x2fc pose,
        Rect rect,
        float u0,
        float vBottom,
        float u1,
        float vTop,
        int premultipliedColor,
        GpuTextureView atlasView,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds
    ) {
        this.pose = new Matrix3x2f(pose);
        this.rect = rect;
        this.u0 = u0;
        this.vBottom = vBottom;
        this.u1 = u1;
        this.vTop = vTop;
        this.premultipliedColor = premultipliedColor;
        this.textureSetup = TextureSetup.singleTexture(
            atlasView,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
        );
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    public static HudVitalsAtlasBlitState create(
        Matrix3x2fc pose,
        Rect rect,
        HudVitalSprite sprite,
        GpuTextureView atlasView,
        float opacity,
        ScreenRectangle scissorArea
    ) {
        if (rect == null || rect.isEmpty() || sprite == null || atlasView == null || atlasView.isClosed()) {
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

        float cellU = 1f / HudVitalSprite.ATLAS_COLS;
        float cellV = 1f / HudVitalSprite.ATLAS_ROWS;
        float u0 = sprite.col() * cellU + HALF_TEXEL_U;
        float u1 = (sprite.col() + 1) * cellU - HALF_TEXEL_U;
        float vBottom = sprite.row() * cellV + HALF_TEXEL_V;
        float vTop = (sprite.row() + 1) * cellV - HALF_TEXEL_V;

        int premulColor;
        if (clamped >= 0.999f) {
            premulColor = 0xFFFFFFFF;
        } else {
            int c = Math.round(clamped * 255f);
            premulColor = (c << 24) | (c << 16) | (c << 8) | c;
        }

        return new HudVitalsAtlasBlitState(
            pose,
            rect,
            u0,
            vBottom,
            u1,
            vTop,
            premulColor,
            atlasView,
            scissorArea,
            clipped
        );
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
        // Offscreen RenderPass targets place NDC +Y (top of icon) at V = vTop and NDC -Y at V = vBottom.
        vc.addVertexWith2DPose(pose, rect.x(), rect.y()).setUv(u0, vTop).setColor(premultipliedColor);
        vc.addVertexWith2DPose(pose, rect.x(), rect.bottom()).setUv(u0, vBottom).setColor(premultipliedColor);
        vc.addVertexWith2DPose(pose, rect.right(), rect.bottom()).setUv(u1, vBottom).setColor(premultipliedColor);
        vc.addVertexWith2DPose(pose, rect.right(), rect.y()).setUv(u1, vTop).setColor(premultipliedColor);
    }
}
