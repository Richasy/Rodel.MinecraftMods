package io.github.richasy.rodel.ui.core.layout;

import dev.vfyjxf.taffy.geometry.TaffyPoint;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.Overflow;
import dev.vfyjxf.taffy.style.TaffyDimension;
import dev.vfyjxf.taffy.style.TaffyPosition;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.tree.Layout;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyTree;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * Synchronizes a {@link UiNode} tree into {@link TaffyTree}, computes CSS Flexbox/Grid geometry,
 * and writes resolved absolute screen rectangles back to every node.
 */
public final class TaffyLayoutEngine {
    private static final float POPUP_VIEWPORT_MARGIN = 8f;
    private static final float MODAL_VIEWPORT_MARGIN = 16f;
    private static final int MAX_CLAMP_STABILIZATION_PASSES = 4;

    private final TaffyTree tree = new TaffyTree();
    private final IdentityHashMap<UiNode<?>, NodeId> nodeIds = new IdentityHashMap<>();
    private final List<NodeId> boundedPercentNodes = new ArrayList<>();

    public TaffyLayoutEngine() {
        tree.enableRounding();
    }

    public void compute(UiNode<?> root, float viewportWidth, float viewportHeight, TextMeasurer measurer) {
        tree.clear();
        nodeIds.clear();
        boundedPercentNodes.clear();
        NodeId rootId = buildNode(root, measurer);
        TaffySize<AvailableSpace> available = new TaffySize<>(
            AvailableSpace.definite(Math.max(0f, viewportWidth)),
            AvailableSpace.definite(Math.max(0f, viewportHeight))
        );
        computeWithClampStabilization(rootId, available);
        applyBounds(root, 0f, 0f);
    }

    /**
     * Computes layout for a floating popup or centered modal overlay, applying viewport clamping
     * and bottom-to-top flip when anchored popups would overflow the bottom edge.
     */
    public void computeOverlay(OverlayEntry entry, float viewportWidth, float viewportHeight, TextMeasurer measurer) {
        tree.clear();
        nodeIds.clear();
        boundedPercentNodes.clear();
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
        computeWithClampStabilization(rootId, new TaffySize<>(availW, availH));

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
        TaffyDimension clampedW = clampLengthDimension(resolvedStyle.size.width, resolvedStyle.minSize.width, resolvedStyle.maxSize.width);
        TaffyDimension clampedH = clampLengthDimension(resolvedStyle.size.height, resolvedStyle.minSize.height, resolvedStyle.maxSize.height);
        if (clampedW != null || clampedH != null) {
            if (resolvedStyle == nodeStyle) {
                resolvedStyle = nodeStyle.copy();
            }
            resolvedStyle.size = new TaffySize<>(
                clampedW != null ? clampedW : resolvedStyle.size.width,
                clampedH != null ? clampedH : resolvedStyle.size.height
            );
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
        if (isBoundedPercentNode(resolvedStyle)) {
            boundedPercentNodes.add(id);
        }
        return id;
    }

    /**
     * Works around an upstream taffy-java 1.1.5 bug in {@code FlexboxComputer.determineFlexBaseSize}
     * where an item's percentage cross-size (e.g. {@code widthPercent(1f)} paired with
     * {@code maxWidth(M)}) is forwarded unclamped as {@code knownDimensions} while measuring the
     * item's flex base main-size. When wrapping descendants measure at the wider unclamped width,
     * the container locks onto an undersized height and bottom children overflow outside its border.
     * Pinning any clamped percentage dimension in the transient Taffy tree to its resolved clamped
     * length and re-running layout restores exact CSS Flexbox sizing without mutating node styles.
     */
    private void computeWithClampStabilization(NodeId rootId, TaffySize<AvailableSpace> available) {
        tree.computeLayout(rootId, available);
        if (boundedPercentNodes.isEmpty()) {
            return;
        }
        for (int pass = 0; pass < MAX_CLAMP_STABILIZATION_PASSES; pass++) {
            boolean updated = false;
            for (NodeId id : boundedPercentNodes) {
                TaffyStyle style = tree.getStyle(id);
                NodeId parentId = tree.getParent(id);
                float parentW;
                float parentH;
                if (parentId != null) {
                    Layout parentLayout = tree.getLayout(parentId);
                    parentW = Math.max(0f, parentLayout.contentBoxWidth());
                    parentH = Math.max(0f, parentLayout.contentBoxHeight());
                } else {
                    parentW = available.width.isDefinite() ? available.width.getValue() : Float.NaN;
                    parentH = available.height.isDefinite() ? available.height.getValue() : Float.NaN;
                }
                TaffyDimension nextW = resolveClampedPercent(style.size.width, style.minSize.width, style.maxSize.width, parentW);
                TaffyDimension nextH = resolveClampedPercent(style.size.height, style.minSize.height, style.maxSize.height, parentH);
                if (nextW != null || nextH != null) {
                    TaffyStyle patched = style.copy();
                    patched.size = new TaffySize<>(
                        nextW != null ? nextW : style.size.width,
                        nextH != null ? nextH : style.size.height
                    );
                    tree.setStyle(id, patched);
                    updated = true;
                }
            }
            if (!updated) {
                break;
            }
            tree.computeLayout(rootId, available);
        }
    }

    private static boolean isBoundedPercentNode(TaffyStyle style) {
        if (style.position == TaffyPosition.ABSOLUTE) {
            return false;
        }
        boolean boundedW = style.size.width.isPercent()
            && (!style.minSize.width.isAuto() || !style.maxSize.width.isAuto());
        boolean boundedH = style.size.height.isPercent()
            && (!style.minSize.height.isAuto() || !style.maxSize.height.isAuto());
        return boundedW || boundedH;
    }

    private static @Nullable TaffyDimension clampLengthDimension(TaffyDimension size, TaffyDimension minSize, TaffyDimension maxSize) {
        if (!size.isLength()) {
            return null;
        }
        float raw = size.getValue();
        float clamped = raw;
        if (maxSize.isLength()) {
            clamped = Math.min(clamped, maxSize.getValue());
        }
        if (minSize.isLength()) {
            clamped = Math.max(clamped, minSize.getValue());
        }
        return Math.abs(clamped - raw) > 0.01f ? TaffyDimension.length(clamped) : null;
    }

    private static @Nullable TaffyDimension resolveClampedPercent(
        TaffyDimension size,
        TaffyDimension minSize,
        TaffyDimension maxSize,
        float parentBasis
    ) {
        if (!size.isPercent() || Float.isNaN(parentBasis)) {
            return null;
        }
        float unclamped = parentBasis * size.getValue();
        float clamped = unclamped;
        float maxPx = resolveBound(maxSize, parentBasis);
        if (!Float.isNaN(maxPx)) {
            clamped = Math.min(clamped, maxPx);
        }
        float minPx = resolveBound(minSize, parentBasis);
        if (!Float.isNaN(minPx)) {
            clamped = Math.max(clamped, minPx);
        }
        if (Math.abs(clamped - unclamped) <= 0.5f) {
            return null;
        }
        return TaffyDimension.length(clamped);
    }

    private static float resolveBound(TaffyDimension bound, float parentBasis) {
        if (bound.isLength()) {
            return bound.getValue();
        }
        if (bound.isPercent() && !Float.isNaN(parentBasis)) {
            return parentBasis * bound.getValue();
        }
        return Float.NaN;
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
