package io.github.richasy.rodel.ui.mc.api;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Immutable atomic snapshot published by {@link RodelHudHost} whenever its offscreen foreground
 * layer refreshes. Keeps the cached foreground texture view, real-time localized blur pads, and
 * exact transformed GUI-space 3D-item/overlay anchor rectangles locked to one single generation.
 */
public record PublishedHudFrame(
    long generation,
    @Nullable GpuTextureView foregroundView,
    int guiWidth,
    int guiHeight,
    float exactGuiWidth,
    float exactGuiHeight,
    int guiScale,
    int physicalWidth,
    int physicalHeight,
    List<CapturedBlurPad> blurPads,
    Map<String, Rect> guiAnchors
) {
    public static final PublishedHudFrame EMPTY = new PublishedHudFrame(
        0L,
        null,
        0,
        0,
        0f,
        0f,
        1,
        0,
        0,
        List.of(),
        Map.of()
    );

    /**
     * Screen-space localized blur pad captured during {@code RenderPearlCanvas} traversal with its
     * exact active pose matrix, cumulative opacity, and scissor clip.
     */
    public record CapturedBlurPad(
        Matrix3x2f pose,
        Rect logicalBounds,
        float featherPx,
        float blurStrength,
        int tintColor,
        float maxTintOpacity,
        boolean lightTheme,
        float layerOpacity,
        @Nullable ScreenRectangle scissorArea
    ) {
        public static CapturedBlurPad from(
            Matrix3x2fc pose,
            DrawCommand.LocalBlur blur,
            float layerOpacity,
            @Nullable ScreenRectangle scissorArea
        ) {
            return new CapturedBlurPad(
                new Matrix3x2f(pose),
                blur.bounds(),
                blur.featherPx(),
                blur.blurStrength(),
                blur.tintColor(),
                blur.maxTintOpacity(),
                blur.lightTheme(),
                layerOpacity,
                scissorArea
            );
        }
    }

    public @Nullable Rect anchor(String id) {
        return id != null ? guiAnchors.get(id) : null;
    }

    public boolean hasForeground() {
        return foregroundView != null && !foregroundView.isClosed()
            && exactGuiWidth > 0f && exactGuiHeight > 0f;
    }
}
