package io.github.richasy.rodel.ui.core.inspector;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Built-in F9 Visual DevTools Inspector rendering Taffy box-model wireframes,
 * hovered node metadata, layout pass counters, and live Vulkan / font engine telemetry.
 */
public final class UiInspector {
    private boolean enabled;
    private String extraTelemetry = "";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void toggle() {
        this.enabled = !this.enabled;
    }

    public void setExtraTelemetry(String telemetry) {
        this.extraTelemetry = telemetry != null ? telemetry : "";
    }

    public void render(SceneCanvas canvas, UiRoot root, UiContext ctx) {
        if (!enabled || root == null) {
            return;
        }
        canvas.nextStratum();

        // Highlight every visible node's layout outline softly, and the hovered node brightly.
        UiNode<?> hovered = root.hoveredNode();
        if (root.rootNode() != null) {
            drawSubtleGrid(canvas, root.rootNode(), hovered);
        }

        if (hovered != null && !hovered.bounds().isEmpty()) {
            Rect b = hovered.bounds();
            canvas.surface(b, 0f, 0x2438BDF8, 0x2438BDF8, 1.5f, 0xEE38BDF8, BevelStyle.FLAT, 0, 0, 0);
            String tag = (hovered.id().isEmpty() ? hovered.getClass().getSimpleName() : "#" + hovered.id())
                + String.format("  %.0f×%.0f @(%.0f, %.0f)", b.width(), b.height(), b.x(), b.y());
            float tagW = ctx.textMeasurer().measureWidth(tag, FontRole.UI_SEMIBOLD, 11f) + 14f;
            float tagY = b.y() >= 26f ? b.y() - 24f : b.bottom() + 4f;
            float tagX = Math.max(8f, Math.min(ctx.viewportWidth() - tagW - 8f, b.x()));
            Rect badge = new Rect(tagX, tagY, tagW, 20f);
            canvas.surface(badge, 0f, 0xEE0F172A, 0xEE0F172A, 1f, 0xFF38BDF8, BevelStyle.FLAT, 0, 0, 0);
            canvas.text(tag, tagX + 7f, tagY + 4f, tagW - 14f, FontRole.UI_SEMIBOLD, 11f, 0xFFF8FAFC, DrawCommand.TextAlign.LEFT, true);
        }

        // Top-left compact HUD telemetry card.
        String line1 = "Rodel UI Inspector (F9)";
        String line2 = String.format(
            "Viewport %.0f×%.0f · Layouts: %d · Anim: %s · Theme: %s",
            ctx.viewportWidth(),
            ctx.viewportHeight(),
            root.layoutCount(),
            root.isAnimating() ? "ACTIVE" : "IDLE",
            root.targetTheme().mode().name()
        );
        String line3 = extraTelemetry.isEmpty() ? "Hover any control to inspect Taffy layout bounds" : extraTelemetry;

        float maxW = Math.max(
            ctx.textMeasurer().measureWidth(line2, FontRole.UI_REGULAR, 11.5f),
            ctx.textMeasurer().measureWidth(line3, FontRole.UI_REGULAR, 11.5f)
        );
        float cardW = Math.min(ctx.viewportWidth() - 24f, Math.max(300f, maxW + 24f));
        Rect card = new Rect(14f, 14f, cardW, 66f);
        canvas.surface(card, 0f, 0xE60B1317, 0xE60F1A20, 1f, 0xCC38BDF8, BevelStyle.FLAT, 0, 0, 0);
        canvas.text(line1, card.x() + 12f, card.y() + 8f, cardW - 24f, FontRole.UI_BOLD, 12f, 0xFF38BDF8, DrawCommand.TextAlign.LEFT, true);
        canvas.text(line2, card.x() + 12f, card.y() + 27f, cardW - 24f, FontRole.UI_REGULAR, 11.5f, 0xFFE2E8F0, DrawCommand.TextAlign.LEFT, true);
        canvas.text(line3, card.x() + 12f, card.y() + 44f, cardW - 24f, FontRole.UI_REGULAR, 11.5f, 0xFF94A3B8, DrawCommand.TextAlign.LEFT, true);
    }

    private void drawSubtleGrid(SceneCanvas canvas, UiNode<?> node, @Nullable UiNode<?> hovered) {
        if (!node.isVisible() || node.bounds().isEmpty()) {
            return;
        }
        if (!Objects.equals(node, hovered) && (node.isInteractive() || !node.id().isEmpty())) {
            canvas.surface(node.bounds(), 0f, 0, 0, 1f, 0x38FBBF24, BevelStyle.FLAT, 0, 0, 0);
        }
        for (UiNode<?> child : node.children()) {
            drawSubtleGrid(canvas, child, hovered);
        }
    }
}
