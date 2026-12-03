package io.github.richasy.rodel.ui.core.layout;

import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.tree.Layout;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyTree;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Synchronizes a {@link UiNode} tree into {@link TaffyTree}, computes CSS Flexbox/Grid geometry,
 * and writes resolved absolute screen rectangles back to every node.
 */
public final class TaffyLayoutEngine {
    private final TaffyTree tree = new TaffyTree();
    private final Map<UiNode<?>, NodeId> nodeIds = new IdentityHashMap<>();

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

    private NodeId buildNode(UiNode<?> node, TextMeasurer measurer) {
        NodeId id;
        if (node.children().isEmpty()) {
            if (node.hasIntrinsicMeasure()) {
                id = tree.newLeafWithMeasure(
                    node.taffyStyle(),
                    (known, available) -> {
                        Size2f knownSize = new Size2f(known.width, known.height);
                        LayoutConstraint constraint = new LayoutConstraint(
                            available.width.isDefinite() ? available.width.getValue() : Float.POSITIVE_INFINITY,
                            available.width.isDefinite(),
                            available.height.isDefinite() ? available.height.getValue() : Float.POSITIVE_INFINITY,
                            available.height.isDefinite()
                        );
                        Size2f measured = node.measureIntrinsic(knownSize, constraint, measurer);
                        return new dev.vfyjxf.taffy.geometry.FloatSize(measured.width(), measured.height());
                    }
                );
            } else {
                id = tree.newLeaf(node.taffyStyle());
            }
        } else {
            NodeId[] childIds = new NodeId[node.children().size()];
            for (int i = 0; i < childIds.length; i++) {
                childIds[i] = buildNode(node.children().get(i), measurer);
            }
            id = tree.newWithChildren(node.taffyStyle(), childIds);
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
}
