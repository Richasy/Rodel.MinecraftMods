package io.github.richasy.rodel.ui.screens.reporting;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Interactive sharp 90-degree 3D Minecraft player skin pedestal node for abuse skin reporting.
 * Emits a {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.Custom} rendered via Minecraft
 * 26.3's native {@code GuiGraphicsExtractor.skin(...)} with pointer-drag 360-degree rotation.
 */
public final class PlayerSkinPreviewNode extends UiNode<PlayerSkinPreviewNode> {
    public static final String EFFECT_ID = "rodel_ui:player_skin_3d";

    public record Payload(
        @Nullable String skinKey,
        float rotationX,
        float rotationY
    ) {}

    private final @Nullable String skinKey;
    private final String dragHint;
    private float rotationX = -5f;
    private float rotationY = 30f;
    private boolean dragging;
    private float lastDragX;
    private float lastDragY;

    public PlayerSkinPreviewNode(@Nullable String skinKey, String dragHint) {
        this.skinKey = (skinKey != null && !skinKey.isBlank()) ? skinKey : null;
        this.dragHint = dragHint != null ? dragHint : "";
        size(144f, 214f);
        shrink(0f);
    }

    public float rotationX() {
        return rotationX;
    }

    public float rotationY() {
        return rotationY;
    }

    @Override
    public boolean isInteractive() {
        return true;
    }

    @Override
    public CursorShape preferredCursor() {
        return CursorShape.POINTER;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : 144f;
        float h = known.hasHeight() ? known.height() : 214f;
        return new Size2f(w, h);
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (button == 0) {
            dragging = true;
            lastDragX = x;
            lastDragY = y;
            return true;
        }
        return false;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (dragging && button == 0) {
            float dx = x - lastDragX;
            float dy = y - lastDragY;
            lastDragX = x;
            lastDragY = y;
            rotationX = Math.max(-50f, Math.min(50f, rotationX - dy * 0.9f));
            rotationY += dx * 1.1f;
            return true;
        }
        return false;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (button == 0 && dragging) {
            dragging = false;
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        int fill = theme.isHighContrast()
            ? theme.surface()
            : (theme.isLight()
                ? ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.78f)
                : ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.86f));
        int border = theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.56f : 0.48f);
        canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        float hintH = dragHint.isBlank() ? 0f : 24f;
        Rect modelRect = new Rect(r.x() + 6f, r.y() + 8f, Math.max(24f, r.width() - 12f), Math.max(40f, r.height() - 14f - hintH));
        canvas.customEffect(modelRect, EFFECT_ID, new Payload(skinKey, rotationX, rotationY));

        if (!dragHint.isBlank()) {
            canvas.text(
                dragHint,
                r.x() + 6f,
                r.bottom() - 20f,
                Math.max(20f, r.width() - 12f),
                FontRole.UI_REGULAR,
                10.5f,
                theme.muted(),
                DrawCommand.TextAlign.CENTER,
                true
            );
        }
    }
}
