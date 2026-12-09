package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;

/**
 * Pure-Java layout node requesting a real Minecraft 3D block/item icon via
 * {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.Custom} without importing any
 * Minecraft classes into {@code :screens}.
 */
public final class ItemIconNode extends UiNode<ItemIconNode> {
    public static final String EFFECT_ID = "rodel_ui:mc_item_icon";

    public record Payload(String itemId, float iconSize) {}

    private String itemId;
    private final float iconSize;

    public ItemIconNode(String itemId, float iconSize) {
        this.itemId = itemId != null ? itemId : "";
        this.iconSize = Math.max(12f, iconSize);
        size(this.iconSize, this.iconSize);
        shrink(0f);
    }

    public String itemId() {
        return itemId;
    }

    public ItemIconNode itemId(String itemId) {
        this.itemId = itemId != null ? itemId : "";
        return this;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : iconSize;
        float h = known.hasHeight() ? known.height() : iconSize;
        return new Size2f(w, h);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (r.isEmpty() || itemId.isBlank()) {
            return;
        }
        canvas.customEffect(r, EFFECT_ID, new Payload(itemId, iconSize));
    }
}
