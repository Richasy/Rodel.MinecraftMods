package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;

import java.util.Objects;

/**
 * Container node emitting a {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.AnchorMarker}
 * during painting so host layers can record exact screen-space slot rectangles atomically
 * alongside the rendered UI frame.
 */
public class AnchorSlot extends UiNode<AnchorSlot> {
    private String anchorId;

    public AnchorSlot(String anchorId) {
        this.anchorId = Objects.requireNonNull(anchorId, "anchorId");
    }

    public String anchorId() {
        return anchorId;
    }

    public AnchorSlot anchorId(String anchorId) {
        String next = Objects.requireNonNull(anchorId, "anchorId");
        if (!next.equals(this.anchorId)) {
            this.anchorId = next;
            markVisualDirty();
        }
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (!anchorId.isEmpty() && !bounds().isEmpty()) {
            canvas.anchorMarker(anchorId, bounds());
        }
    }
}
