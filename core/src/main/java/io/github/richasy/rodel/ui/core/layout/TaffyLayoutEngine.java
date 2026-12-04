package io.github.richasy.rodel.ui.core.layout;

import dev.vfyjxf.taffy.geometry.TaffyPoint;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.Overflow;
import dev.vfyjxf.taffy.style.TaffyDimension;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.tree.Layout;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyTree;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;

import java.util.IdentityHashMap;

/**
 * Synchronizes a {@link UiNode} tree into {@link TaffyTree}, computes CSS Flexbox/Grid geometry,
 * and writes resolved absolute screen rectangles back to every node.
 */
public final class TaffyLayoutEngine {
    private static final float POPUP_VIEWPORT_MARGIN = 8f;
    private static final float MODAL_VIEWPORT_MARGIN = 16f;

    private final TaffyTree tree = new TaffyTree();
    private final IdentityHashMap<UiNode<?>, NodeId> nodeIds = new IdentityHashMap<>();

    public TaffyLayoutEngine() {
        tree.enableRounding();
    }

    public void compute(UiNode<?> root, float viewportWidth, float viewportHeight, TextMeasurer measurer) {
        tree.clear();
        nodeIds.clear();
        NodeId rootId = buildNode(root, measurer);
        TaffySize<AvailableSpace> available = new TaffySize<>(
            AvailableSpace.definite(Math.max(0f, viewportWidth)),
            AvailableSpace.definite(Math.max(0f, viewportHeight))
        );
        tree.computeLayout(rootId, available);
        applyBounds(root, 0f, 0f);
    }

    /**
     * Computes layout for a floating popup or centered modal overlay, applying viewport clamping
     * and bottom-to-top flip when anchored popups would overflow the bottom edge.
     */
    public void computeOverlay(OverlayEntry entry, float viewportWidth, float viewportHeight, TextMeasurer measurer) {
        tree.clear();
        nodeIds.clear();
        UiNode<?> content = entry.content();
        float safeWidth = Math.max(0f, viewportWidth);
        float safeHeight = Math.max(0f, viewportHeight);
        float margin = entry.modal() ? MODAL_VIEWPORT_MARGIN : POPUP_VIEWPORT_MARGIN;
        float maxW = Math.max(0f, safeWidth - margin * 2f);
        float maxH = Math.max(0f, safeHeight - margin * 2f);

        TaffyStyle effectiveStyle = content.taffyStyle().copy();
        effectiveStyle.maxSize = new TaffySize<>(
            capDimension(effectiveStyle.maxSize.width, maxW),
            capDimension(effectiveStyle.maxSize.height, maxH)
        );

        Rect anchor = entry.anchor();
        if (!entry.modal() && anchor != null && entry.matchAnchorWidth()) {
            float targetWidth = Math.min(anchor.width(), maxW);
            float existingMinW = effectiveStyle.minSize.width.isLength() ? effectiveStyle.minSize.width.getValue() : 0f;
            effectiveStyle.minSize = new TaffySize<>(
                TaffyDimension.length(Math.max(existingMinW, targetWidth)),
                effectiveStyle.minSize.height
            );
            if (effectiveStyle.size.width.isAuto()) {
                effectiveStyle.size = new TaffySize<>(TaffyDimension.length(targetWidth), effectiveStyle.size.height);
            }
        }

        NodeId rootId = buildNodeWithStyle(content, effectiveStyle, measurer);
        AvailableSpace availW = effectiveStyle.size.width.isPercent()
            ? AvailableSpace.definite(maxW)
            : AvailableSpace.maxContent();
        AvailableSpace availH = effectiveStyle.size.height.isPercent()
            ? AvailableSpace.definite(maxH)
            : AvailableSpace.maxContent();
        tree.computeLayout(rootId, new TaffySize<>(availW, availH));

        Layout rootLayout = tree.getLayout(rootId);
        float contentW = rootLayout.size().width;
        float contentH = rootLayout.size().height;

        float placedX;
        float placedY;
        if (!entry.modal() && anchor != null) {
            float gap = entry.anchorGap();
            float maxX = Math.max(margin, safeWidth - margin - contentW);
            placedX = Math.max(margin, Math.min(maxX, anchor.x()));

            float belowY = anchor.bottom() + gap;
            float spaceBelow = safeHeight - margin - belowY;
            float spaceAbove = (anchor.y() - gap) - margin;
            if (belowY + contentH > safeHeight - margin && spaceAbove > spaceBelow) {
                placedY = anchor.y() - gap - contentH;
            } else {
                placedY = belowY;
            }
            float maxY = Math.max(margin, safeHeight - margin - contentH);
            placedY = Math.max(margin, Math.min(maxY, placedY));
        } else {
            float maxX = Math.max(margin, safeWidth - margin - contentW);
            float maxY = Math.max(margin, safeHeight - margin - contentH);
            placedX = Math.max(margin, Math.min(maxX, (safeWidth - contentW) * 0.5f));
            placedY = Math.max(margin, Math.min(maxY, (safeHeight - contentH) * 0.5f));
        }

        float snappedX = Math.round(placedX);
        float snappedY = Math.round(placedY);
        entry.setPlacement(snappedX, snappedY);
        applyBounds(content, snappedX, snappedY);
    }

    private static TaffyDimension capDimension(TaffyDimension existing, float maxPx) {
        if (existing.isLength()) {
            return TaffyDimension.length(Math.min(existing.getValue(), maxPx));
        }
        return TaffyDimension.length(maxPx);
    }

    private NodeId buildNode(UiNode<?> node, TextMeasurer measurer) {
        return buildNodeWithStyle(node, node.taffyStyle(), measurer);
    }

    private NodeId buildNodeWithStyle(UiNode<?> node, TaffyStyle nodeStyle, TextMeasurer measurer) {
        TaffyStyle resolvedStyle = nodeStyle;
        if (node.clipsChildren() && nodeStyle.overflow.y == Overflow.VISIBLE) {
            resolvedStyle = nodeStyle.copy();
            resolvedStyle.overflow = new TaffyPoint<>(Overflow.HIDDEN, Overflow.HIDDEN);
        }
        NodeId id;
        if (node.children().isEmpty()) {
            if (node.hasIntrinsicMeasure()) {
                id = tree.newLeafWithMeasure(
                    resolvedStyle,
                    (known, available) -> {
                        Size2f knownSize = new Size2f(known.width, known.height);
                        LayoutConstraint constraint = new LayoutConstraint(
                            available.width.isDefinite() ? available.width.getValue() : Float.POSITIVE_INFINITY,
                            available.width.isDefinite(),
                            available.height.isDefinite() ? available.height.getValue() : Float.POSITIVE_INFINITY,
                            available.height.isDefinite()
                        );
                        Size2f measured = node.measureIntrinsic(knownSize, constraint, measurer);
                        // Round up to whole pixels so Taffy's layout pixel-grid snapping never shaves
                        // fractional width off intrinsic text widgets and triggers phantom ellipsis.
                        float cw = Float.isFinite(measured.width()) ? (float) Math.ceil(measured.width()) : measured.width();
                        float ch = Float.isFinite(measured.height()) ? (float) Math.ceil(measured.height()) : measured.height();
                        return new dev.vfyjxf.taffy.geometry.FloatSize(cw, ch);
                    }
                );
            } else {
                id = tree.newLeaf(resolvedStyle);
            }
        } else {
            NodeId[] childIds = new NodeId[node.children().size()];
            for (int i = 0; i < childIds.length; i++) {
                childIds[i] = buildNode(node.children().get(i), measurer);
            }
            id = tree.newWithChildren(resolvedStyle, childIds);
        }
        nodeIds.put(node, id);
        return id;
    }

    private void applyBounds(UiNode<?> node, float parentX, float parentY) {
        NodeId id = nodeIds.get(node);
        if (id == null) {
            return;
        }
        Layout layout = tree.getLayout(id);
        float absX = parentX + layout.location().x;
        float absY = parentY + layout.location().y;
        node.setBounds(new Rect(absX, absY, layout.size().width, layout.size().height));

        float childBaseX = absX + node.childOffsetX();
        float childBaseY = absY + node.childOffsetY();
        for (UiNode<?> child : node.children()) {
            applyBounds(child, childBaseX, childBaseY);
        }
    }

    public void refreshOffsets(UiNode<?> root) {
        applyBounds(root, 0f, 0f);
    }

    public void refreshOffsets(UiNode<?> root, float baseX, float baseY) {
        applyBounds(root, baseX, baseY);
    }
}
