package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java interactive pannable &amp; zoomable advancement progression graph node.
 * Renders orthogonal elbow connectors, distinct {@code TASK}/{@code GOAL}/{@code CHALLENGE}
 * architectural frames, real Minecraft 3D item icons via {@link ItemIconNode#EFFECT_ID}, and
 * search/status emphasis using exclusively semantic {@link UiTheme} tokens (zero hex literals).
 */
public final class AdvancementGraphNode extends UiNode<AdvancementGraphNode> {
    public static final float MIN_ZOOM = 0.6f;
    public static final float MAX_ZOOM = 1.6f;
    private static final float CELL_STEP_X = 112f;
    private static final float CELL_STEP_Y = 76f;
    private static final float NODE_SIZE = 44f;

    private final AdvancementsState state;
    private float panX;
    private float panY;
    private float zoom = 1.0f;
    private boolean needsAutoCenter = true;
    private @Nullable String lastCenteredTabId;

    private boolean dragging;
    private boolean movedDuringDrag;
    private float dragStartX;
    private float dragStartY;
    private float dragOriginPanX;
    private float dragOriginPanY;

    public AdvancementGraphNode(AdvancementsState state) {
        this.state = Objects.requireNonNull(state, "state");
    }

    public float zoom() {
        return zoom;
    }

    public float panX() {
        return panX;
    }

    public float panY() {
        return panY;
    }

    public void requestCenter() {
        this.zoom = 1.0f;
        this.needsAutoCenter = true;
    }

    @Override
    public boolean isInteractive() {
        return true;
    }

    @Override
    public boolean isFocusable() {
        return true;
    }

    @Override
    public CursorShape preferredCursor() {
        return CursorShape.POINTER;
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (button != 0) {
            return false;
        }
        dragging = true;
        movedDuringDrag = false;
        dragStartX = x;
        dragStartY = y;
        dragOriginPanX = panX;
        dragOriginPanY = panY;
        return true;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (!dragging || button != 0) {
            return false;
        }
        float dx = x - dragStartX;
        float dy = y - dragStartY;
        if (Math.hypot(dx, dy) > 4.5f) {
            movedDuringDrag = true;
        }
        panX = dragOriginPanX + dx;
        panY = dragOriginPanY + dy;
        return true;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (button != 0) {
            return false;
        }
        boolean wasClick = dragging && !movedDuringDrag && inside;
        dragging = false;
        if (wasClick) {
            AdvancementsState.NodeEntry hit = hitTestNode(x, y);
            if (hit != null) {
                state.selectNode(hit.id());
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean onScroll(float x, float y, double deltaX, double deltaY) {
        if (Math.abs(deltaY) < 0.0001) {
            return false;
        }
        float factor = deltaY > 0 ? 1.12f : (1f / 1.12f);
        float nextZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * factor));
        if (Math.abs(nextZoom - zoom) < 0.001f) {
            return true;
        }
        Rect r = bounds();
        float localX = x - r.x();
        float localY = y - r.y();
        float worldX = (localX - panX) / zoom;
        float worldY = (localY - panY) / zoom;
        zoom = nextZoom;
        panX = localX - worldX * zoom;
        panY = localY - worldY * zoom;
        return true;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

        // Frosted architectural canvas frame
        if (theme.isHighContrast()) {
            canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
        } else if (theme.acrylicBlurRadius() > 0f) {
            int tint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.84f : 0.68f);
            canvas.acrylic(r, radius, tint, theme.acrylicBlurRadius());
            canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.72f), BevelStyle.FLAT, 0, 0, 0);
        } else {
            int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.92f : 0.86f);
            canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.72f), BevelStyle.FLAT, 0, 0, 0);
        }

        AdvancementsState.TabEntry tab = state.activeTab();
        if (tab == null) {
            return;
        }
        if (needsAutoCenter || !Objects.equals(lastCenteredTabId, tab.rootId())) {
            centerOnTab(tab, r);
            needsAutoCenter = false;
            lastCenteredTabId = tab.rootId();
        }

        // Hover hit-test against live pointer
        if (!dragging && ctx.hasPointer() && !isBlockedByOverlay(ctx) && containsTransformedPoint(ctx.pointerX(), ctx.pointerY())) {
            AdvancementsState.NodeEntry hovered = hitTestNode(ctx.pointerX(), ctx.pointerY());
            state.hoverNode(hovered != null ? hovered.id() : null);
        } else if (!dragging) {
            state.hoverNode(null);
        }

        Rect innerClip = new Rect(r.x() + 1f, r.y() + 1f, Math.max(0f, r.width() - 2f), Math.max(0f, r.height() - 2f));
        canvas.pushClip(innerClip);

        renderBlueprintGrid(canvas, innerClip, theme);

        List<AdvancementsState.NodeEntry> visibleNodes = tab.nodes().stream()
            .filter(AdvancementsState.NodeEntry::isVisibleInGraph)
            .toList();

        Map<String, AdvancementsState.NodeEntry> byId = new LinkedHashMap<>();
        for (AdvancementsState.NodeEntry n : visibleNodes) {
            byId.put(n.id(), n);
        }

        AdvancementsState.FilterMode filter = state.filterMode().get();
        String query = state.searchQuery().get();
        boolean hasActiveFilter = filter != AdvancementsState.FilterMode.ALL || (query != null && !query.isBlank());

        // Pass 1: Crisp deduplicated orthogonal connectors (skeleton pass + completed path pass)
        Map<String, List<AdvancementsState.NodeEntry>> childrenByParent = new LinkedHashMap<>();
        for (AdvancementsState.NodeEntry child : visibleNodes) {
            if (child.parentId() == null) {
                continue;
            }
            if (byId.containsKey(child.parentId())) {
                childrenByParent.computeIfAbsent(child.parentId(), ignored -> new ArrayList<>()).add(child);
            }
        }
        renderConnectors(canvas, r, byId, childrenByParent, theme, filter, query, hasActiveFilter);

        // Pass 2: Nodes + real Minecraft 3D item icons + crisp labels
        String selectedId = state.selectedNodeId().get();
        String hoveredId = state.hoveredNodeId().get();
        for (AdvancementsState.NodeEntry node : visibleNodes) {
            boolean matches = node.matchesFilter(filter, query);
            boolean dimmed = hasActiveFilter && !matches;
            boolean selected = node.id().equals(selectedId);
            boolean hovered = node.id().equals(hoveredId);
            renderNode(canvas, r, node, theme, selected, hovered, dimmed);
        }

        canvas.popClip();

        // Subtle zoom & interaction hint overlays
        renderOverlays(canvas, ctx, r, theme);

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(r, theme.focus(), 2f, 2f);
        }
    }

    private void centerOnTab(AdvancementsState.TabEntry tab, Rect r) {
        List<AdvancementsState.NodeEntry> visible = tab.nodes().stream()
            .filter(AdvancementsState.NodeEntry::isVisibleInGraph)
            .toList();
        if (visible.isEmpty()) {
            panX = r.width() * 0.5f;
            panY = r.height() * 0.5f;
            return;
        }
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (AdvancementsState.NodeEntry n : visible) {
            float wx = worldX(n);
            float wy = worldY(n);
            minX = Math.min(minX, wx - NODE_SIZE * 0.5f);
            maxX = Math.max(maxX, wx + NODE_SIZE * 0.5f);
            minY = Math.min(minY, wy - NODE_SIZE * 0.5f);
            maxY = Math.max(maxY, wy + NODE_SIZE * 0.5f + 18f);
        }
        float contentW = Math.max(1f, maxX - minX);
        float contentH = Math.max(1f, maxY - minY);
        float availW = Math.max(120f, r.width() - 80f);
        float availH = Math.max(120f, r.height() - 80f);
        float fitZoom = Math.min(1.0f, Math.min(availW / contentW, availH / contentH));
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, fitZoom));
        float cx = (minX + maxX) * 0.5f;
        float cy = (minY + maxY) * 0.5f;
        panX = r.width() * 0.5f - cx * zoom;
        panY = r.height() * 0.5f - cy * zoom;
    }

    private void renderBlueprintGrid(SceneCanvas canvas, Rect clip, UiTheme theme) {
        if (theme.isHighContrast()) {
            return;
        }
        float step = Math.max(22f, 36f * zoom);
        int lineCol = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.16f : 0.13f);
        float offsetX = ((panX % step) + step) % step;
        float offsetY = ((panY % step) + step) % step;
        for (float x = clip.x() + offsetX; x < clip.right(); x += step) {
            canvas.surface(new Rect(x, clip.y(), 1f, clip.height()), 0f, lineCol, lineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        for (float y = clip.y() + offsetY; y < clip.bottom(); y += step) {
            canvas.surface(new Rect(clip.x(), y, clip.width(), 1f), 0f, lineCol, lineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    private void renderConnectors(
        SceneCanvas canvas,
        Rect r,
        Map<String, AdvancementsState.NodeEntry> byId,
        Map<String, List<AdvancementsState.NodeEntry>> childrenByParent,
        UiTheme theme,
        AdvancementsState.FilterMode filter,
        String query,
        boolean hasActiveFilter
    ) {
        float halfNode = NODE_SIZE * 0.5f * zoom;
        float thickness = Math.max(1.5f, 2f * zoom);
        int skeletonBase = theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.58f : 0.48f);
        int skeletonDim = ColorUtil.withAlpha(skeletonBase, 0.22f);
        int completedBase = theme.isHighContrast() ? theme.focus() : theme.primary();
        int completedDim = ColorUtil.withAlpha(completedBase, 0.28f);

        // Pass 1A: Deduplicated skeleton connectors so shared trunks never alpha-stack
        for (Map.Entry<String, List<AdvancementsState.NodeEntry>> entry : childrenByParent.entrySet()) {
            AdvancementsState.NodeEntry parent = byId.get(entry.getKey());
            if (parent == null) {
                continue;
            }
            List<AdvancementsState.NodeEntry> children = entry.getValue();
            if (children.isEmpty()) {
                continue;
            }
            float px = screenX(r, worldX(parent)) + halfNode;
            float py = screenY(r, worldY(parent));
            boolean parentMatch = parent.matchesFilter(filter, query);

            Map<Integer, List<AdvancementsState.NodeEntry>> byColumn = new LinkedHashMap<>();
            float maxMidX = px;
            boolean anyActive = false;
            for (AdvancementsState.NodeEntry child : children) {
                float cx = screenX(r, worldX(child)) - halfNode;
                float midX = (px + cx) * 0.5f;
                maxMidX = Math.max(maxMidX, midX);
                if (!hasActiveFilter || parentMatch || child.matchesFilter(filter, query)) {
                    anyActive = true;
                }
                byColumn.computeIfAbsent(Math.round(midX), ignored -> new ArrayList<>()).add(child);
            }

            drawSegment(canvas, px, py, maxMidX, py, thickness, anyActive ? skeletonBase : skeletonDim);

            for (List<AdvancementsState.NodeEntry> colChildren : byColumn.values()) {
                float firstCx = screenX(r, worldX(colChildren.getFirst())) - halfNode;
                float midX = (px + firstCx) * 0.5f;
                float minY = py;
                float maxY = py;
                boolean colActive = false;
                for (AdvancementsState.NodeEntry child : colChildren) {
                    float cy = screenY(r, worldY(child));
                    minY = Math.min(minY, cy);
                    maxY = Math.max(maxY, cy);
                    boolean childDimmed = hasActiveFilter && !parentMatch && !child.matchesFilter(filter, query);
                    if (!childDimmed) {
                        colActive = true;
                    }
                    float cx = screenX(r, worldX(child)) - halfNode;
                    drawSegment(canvas, midX, cy, cx, cy, thickness, childDimmed ? skeletonDim : skeletonBase);
                }
                if (maxY - minY > 0.5f) {
                    drawSegment(canvas, midX, minY, midX, maxY, thickness, colActive ? skeletonBase : skeletonDim);
                }
            }
        }

        // Pass 1B: Highlighted completed progression paths drawn cleanly on top
        for (Map.Entry<String, List<AdvancementsState.NodeEntry>> entry : childrenByParent.entrySet()) {
            AdvancementsState.NodeEntry parent = byId.get(entry.getKey());
            if (parent == null) {
                continue;
            }
            float px = screenX(r, worldX(parent)) + halfNode;
            float py = screenY(r, worldY(parent));
            boolean parentMatch = parent.matchesFilter(filter, query);
            for (AdvancementsState.NodeEntry child : entry.getValue()) {
                if (!child.done()) {
                    continue;
                }
                boolean dimmed = hasActiveFilter && !parentMatch && !child.matchesFilter(filter, query);
                int col = dimmed ? completedDim : completedBase;
                float cx = screenX(r, worldX(child)) - halfNode;
                float cy = screenY(r, worldY(child));
                float midX = (px + cx) * 0.5f;
                drawSegment(canvas, px, py, midX, py, thickness, col);
                drawSegment(canvas, midX, py, midX, cy, thickness, col);
                drawSegment(canvas, midX, cy, cx, cy, thickness, col);
            }
        }
    }

    private static void drawSegment(SceneCanvas canvas, float x0, float y0, float x1, float y1, float t, int col) {
        float rx = Math.min(x0, x1) - t * 0.5f;
        float ry = Math.min(y0, y1) - t * 0.5f;
        float rw = Math.abs(x1 - x0) + t;
        float rh = Math.abs(y1 - y0) + t;
        canvas.surface(new Rect(rx, ry, rw, rh), 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    private void renderNode(
        SceneCanvas canvas,
        Rect r,
        AdvancementsState.NodeEntry node,
        UiTheme theme,
        boolean selected,
        boolean hovered,
        boolean dimmed
    ) {
        float size = NODE_SIZE * zoom;
        float cx = screenX(r, worldX(node));
        float cy = screenY(r, worldY(node));
        Rect tile = new Rect(cx - size * 0.5f, cy - size * 0.5f, size, size);

        if (tile.right() < r.x() - 40f || tile.x() > r.right() + 40f
            || tile.bottom() < r.y() - 40f || tile.y() > r.bottom() + 40f) {
            return;
        }

        float alphaScale = dimmed ? 0.34f : 1f;
        int accentColor = switch (node.type()) {
            case CHALLENGE -> theme.semantics().warning();
            case GOAL -> theme.semantics().info();
            case TASK -> theme.primary();
        };

        int fill;
        int border;
        float borderW = node.type() == AdvancementsState.NodeType.CHALLENGE ? 2f : 1.5f;
        if (theme.isHighContrast()) {
            fill = node.done() ? theme.selectionSurface() : (hovered ? theme.surfaceHover() : theme.surface());
            border = (selected || hovered) ? theme.focus() : theme.edge();
        } else if (node.done()) {
            fill = ColorUtil.withAlpha(accentColor, (theme.isLight() ? 0.20f : 0.28f) * alphaScale);
            border = ColorUtil.withAlpha(accentColor, 0.92f * alphaScale);
        } else if (node.hasProgress()) {
            fill = ColorUtil.withAlpha(theme.surfaceHover(), (theme.isLight() ? 0.88f : 0.72f) * alphaScale);
            border = ColorUtil.withAlpha(accentColor, 0.60f * alphaScale);
        } else {
            fill = ColorUtil.withAlpha(theme.surface(), (theme.isLight() ? 0.84f : 0.66f) * alphaScale);
            border = ColorUtil.withAlpha(theme.edge(), (hovered ? 0.82f : 0.54f) * alphaScale);
        }

        // Outer frame accents distinguishing GOAL (double halo) & CHALLENGE (corner notches)
        if (node.type() == AdvancementsState.NodeType.GOAL) {
            Rect outer = new Rect(tile.x() - 3f, tile.y() - 3f, tile.width() + 6f, tile.height() + 6f);
            int outerBorder = ColorUtil.withAlpha(node.done() ? accentColor : theme.edge(), 0.52f * alphaScale);
            canvas.surface(outer, 0f, 0, 0, 1f, outerBorder, BevelStyle.FLAT, 0, 0, 0);
        } else if (node.type() == AdvancementsState.NodeType.CHALLENGE) {
            float cLen = Math.max(5f, 7f * zoom);
            float cThick = 2f;
            int cornerCol = ColorUtil.withAlpha(node.done() ? accentColor : theme.muted(), 0.90f * alphaScale);
            Rect outer = new Rect(tile.x() - 3f, tile.y() - 3f, tile.width() + 6f, tile.height() + 6f);
            canvas.surface(new Rect(outer.x(), outer.y(), cLen, cThick), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(outer.x(), outer.y(), cThick, cLen), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(outer.right() - cLen, outer.y(), cLen, cThick), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(outer.right() - cThick, outer.y(), cThick, cLen), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(outer.x(), outer.bottom() - cThick, cLen, cThick), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(outer.x(), outer.bottom() - cLen, cThick, cLen), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(outer.right() - cLen, outer.bottom() - cThick, cLen, cThick), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(outer.right() - cThick, outer.bottom() - cLen, cThick, cLen), 0f, cornerCol, cornerCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        if (selected) {
            Rect selHalo = new Rect(tile.x() - 5f, tile.y() - 5f, tile.width() + 10f, tile.height() + 10f);
            int selCol = theme.isHighContrast() ? theme.focus() : theme.semantics().selectionIndicator();
            canvas.surface(selHalo, 0f, ColorUtil.withAlpha(selCol, 0.14f), ColorUtil.withAlpha(selCol, 0.14f), 2f, selCol, BevelStyle.FLAT, 0, 0, 0);
        }

        canvas.surface(tile, 0f, fill, fill, borderW, border, BevelStyle.FLAT, 0, 0, 0);

        // Partial criteria progress bar along bottom inside frame
        if (!node.done() && node.hasProgress() && node.progressPercent() > 0f) {
            float progW = Math.max(4f, (tile.width() - 4f) * node.progressPercent());
            Rect bar = new Rect(tile.x() + 2f, tile.bottom() - 4f, progW, 2.5f);
            int barCol = ColorUtil.withAlpha(accentColor, 0.90f * alphaScale);
            canvas.surface(bar, 0f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        // Real Minecraft 3D Item Icon
        if (!node.iconItemId().isBlank()) {
            float iconSz = Math.max(14f, size * 0.60f);
            Rect iconRect = new Rect(cx - iconSz * 0.5f, cy - iconSz * 0.5f, iconSz, iconSz);
            canvas.customEffect(iconRect, ItemIconNode.EFFECT_ID, new ItemIconNode.Payload(node.iconItemId(), iconSz));
        }

        // Crisp completion check pip in bottom-right corner
        if (node.done()) {
            float pip = Math.max(11f, 13f * zoom);
            Rect pipRect = new Rect(tile.right() - pip * 0.72f, tile.bottom() - pip * 0.72f, pip, pip);
            int pipBg = theme.isHighContrast() ? theme.primary() : theme.semantics().success();
            canvas.surface(pipRect, 0f, pipBg, pipBg, 1f, theme.surface(), BevelStyle.FLAT, 0, 0, 0);
            float ico = pip * 0.66f;
            canvas.icon(IconId.CHECK, pipRect.x() + (pip - ico) * 0.5f, pipRect.y() + (pip - ico) * 0.5f, ico, theme.primaryInk(), true);
        }

        // Node caption beneath tile when zoomed enough or highlighted
        if (zoom >= 0.72f || selected || hovered) {
            float capFont = Math.max(9.5f, Math.min(12f, 11f * zoom));
            float maxLabelW = Math.max(76f, CELL_STEP_X * zoom - 12f);
            int capInk = ColorUtil.withAlpha(
                (selected || hovered || node.done()) ? theme.ink() : theme.muted(),
                dimmed ? 0.35f : 1f
            );
            canvas.text(
                node.title(),
                cx - maxLabelW * 0.5f,
                tile.bottom() + 5f,
                maxLabelW,
                FontRole.UI_SEMIBOLD,
                capFont,
                capInk,
                DrawCommand.TextAlign.CENTER,
                true
            );
        }
    }

    private void renderOverlays(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
        String zoomText = Math.round(zoom * 100f) + "%";
        float zFont = 11f;
        float zw = ctx.textMeasurer().measureWidth(zoomText, FontRole.UI_SEMIBOLD, zFont) + 16f;
        float zh = 22f;
        Rect zRect = new Rect(r.right() - zw - 10f, r.y() + 10f, zw, zh);
        int pillBg = theme.isHighContrast()
            ? theme.surface()
            : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.88f : 0.78f);
        int pillBorder = theme.isHighContrast() ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.56f);
        canvas.surface(zRect, 0f, pillBg, pillBg, 1f, pillBorder, BevelStyle.FLAT, 0, 0, 0);
        float zlh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, zFont);
        canvas.text(zoomText, zRect.x(), zRect.y() + (zh - zlh) * 0.5f, zw, FontRole.UI_SEMIBOLD, zFont, theme.muted(), DrawCommand.TextAlign.CENTER, false);

        String hint = state.strings().hintText();
        if (!hint.isBlank() && r.width() >= 360f) {
            float hFont = 11f;
            float hlh = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, hFont);
            canvas.text(
                hint,
                r.x() + 12f,
                r.bottom() - hlh - 8f,
                r.width() - 24f,
                FontRole.UI_REGULAR,
                hFont,
                theme.quiet(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        }
    }

    private AdvancementsState.@Nullable NodeEntry hitTestNode(float px, float py) {
        AdvancementsState.TabEntry tab = state.activeTab();
        if (tab == null) {
            return null;
        }
        Rect r = bounds();
        float half = (NODE_SIZE * zoom) * 0.5f + 4f;
        for (AdvancementsState.NodeEntry node : tab.nodes()) {
            if (!node.isVisibleInGraph()) {
                continue;
            }
            float cx = screenX(r, worldX(node));
            float cy = screenY(r, worldY(node));
            if (px >= cx - half && px <= cx + half && py >= cy - half && py <= cy + half) {
                return node;
            }
        }
        return null;
    }

    private static float worldX(AdvancementsState.NodeEntry node) {
        return node.gridX() * CELL_STEP_X;
    }

    private static float worldY(AdvancementsState.NodeEntry node) {
        return node.gridY() * CELL_STEP_Y;
    }

    private float screenX(Rect r, float wx) {
        return r.x() + panX + wx * zoom;
    }

    private float screenY(Rect r, float wy) {
        return r.y() + panY + wy * zoom;
    }
}
