package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Horizontal architectural tab strip with a 2.5px bottom active underline strictly on the
 * selected tab, independent per-tab hover washes, and keyboard navigation.
 */
public final class TabStrip<T> extends UiNode<TabStrip<T>> {
    public record Tab<T>(
        T id,
        String label,
        @Nullable IconId icon,
        @Nullable String badgeText,
        boolean enabled
    ) {
        public Tab {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
        }

        public static <T> Tab<T> of(T id, String label) {
            return new Tab<>(id, label, null, null, true);
        }

        public static <T> Tab<T> of(T id, String label, @Nullable IconId icon) {
            return new Tab<>(id, label, icon, null, true);
        }
    }

    private List<Tab<T>> tabs = List.of();
    private @Nullable T selectedId;
    private float fontSize = 13.5f;
    private float iconSize = 15f;
    private boolean flushStart;
    private boolean showTrack = true;
    private @Nullable Consumer<T> onSelect;

    public TabStrip(List<Tab<T>> tabs, @Nullable T initialSelection) {
        row();
        widthPercent(1f);
        height(38f);
        minHeight(38f);
        gap(4f);
        this.selectedId = initialSelection;
        tabs(tabs);
    }

    public TabStrip<T> flushStart(boolean flushStart) {
        this.flushStart = flushStart;
        gap(flushStart ? 24f : 4f);
        markLayoutDirty();
        return this;
    }

    /**
     * Controls whether the full-width 1px bottom track divider is drawn under the tab strip.
     * Disable when placing tabs inline beside search/sort controls in a shared control ribbon.
     */
    public TabStrip<T> showTrack(boolean showTrack) {
        this.showTrack = showTrack;
        return this;
    }

    public List<Tab<T>> tabs() {
        return tabs;
    }

    public TabStrip<T> tabs(List<Tab<T>> tabs) {
        this.tabs = tabs != null ? List.copyOf(tabs) : List.of();
        if (selectedId == null && !this.tabs.isEmpty()) {
            selectedId = this.tabs.getFirst().id();
        }
        rebuildTabs();
        return this;
    }

    public @Nullable T selected() {
        return selectedId;
    }

    public TabStrip<T> select(T id) {
        this.selectedId = id;
        return this;
    }

    public TabStrip<T> onSelect(@Nullable Consumer<T> onSelect) {
        this.onSelect = onSelect;
        return this;
    }

    private void rebuildTabs() {
        clearChildren();
        List<TabItemNode> nodes = new ArrayList<>(tabs.size());
        for (int i = 0; i < tabs.size(); i++) {
            nodes.add(new TabItemNode(i));
        }
        children(nodes);
    }

    private int selectedIndex() {
        for (int i = 0; i < tabs.size(); i++) {
            if (Objects.equals(tabs.get(i).id(), selectedId)) {
                return i;
            }
        }
        return -1;
    }

    private void activateIndex(int index) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        Tab<T> tab = tabs.get(index);
        if (!tab.enabled() || Objects.equals(selectedId, tab.id())) {
            return;
        }
        selectedId = tab.id();
        if (onSelect != null) {
            onSelect.accept(tab.id());
        }
    }

    private void step(int delta) {
        if (tabs.isEmpty()) {
            return;
        }
        int cur = selectedIndex();
        int count = tabs.size();
        for (int step = 1; step <= count; step++) {
            int candidate = Math.floorMod((cur < 0 ? 0 : cur) + delta * step, count);
            if (tabs.get(candidate).enabled()) {
                activateIndex(candidate);
                return;
            }
        }
    }

    private void selectEdge(boolean first) {
        if (first) {
            for (int i = 0; i < tabs.size(); i++) {
                if (tabs.get(i).enabled()) {
                    activateIndex(i);
                    return;
                }
            }
        } else {
            for (int i = tabs.size() - 1; i >= 0; i--) {
                if (tabs.get(i).enabled()) {
                    activateIndex(i);
                    return;
                }
            }
        }
    }

    @Override
    public boolean isFocusable() {
        return !tabs.isEmpty();
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        return switch (keyCode) {
            case KeyCode.LEFT -> {
                step(-1);
                yield true;
            }
            case KeyCode.RIGHT -> {
                step(1);
                yield true;
            }
            case KeyCode.HOME -> {
                selectEdge(true);
                yield true;
            }
            case KeyCode.END -> {
                selectEdge(false);
                yield true;
            }
            default -> false;
        };
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (!showTrack && !ctx.theme().isHighContrast()) {
            return;
        }
        UiTheme theme = ctx.theme();
        int div = theme.isHighContrast() ? theme.edge() : theme.semantics().divider();
        Rect rule = new Rect(bounds().x(), bounds().bottom() - 1f, bounds().width(), 1f);
        canvas.surface(rule, 0f, div, div, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    @Override
    protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), ctx.theme().focus(), 2f, 2f);
        }
    }

    private final class TabItemNode extends UiNode<TabItemNode> {
        private final int index;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private TabItemNode(int index) {
            this.index = index;
            heightPercent(1f);
            shrink(0f);
        }

        private Tab<T> tab() {
            return tabs.get(index);
        }

        private boolean isSelected() {
            return Objects.equals(selectedId, tab().id());
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return false;
        }

        @Override
        public CursorShape preferredCursor() {
            return tab().enabled() ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
            Tab<T> tab = tab();
            float textW = measurer.measureWidth(tab.label(), FontRole.UI_SEMIBOLD, fontSize);
            float iconW = tab.icon() != null ? iconSize + 7f : 0f;
            float badgeW = (tab.badgeText() != null && !tab.badgeText().isBlank())
                ? measurer.measureWidth(tab.badgeText(), FontRole.UI_SEMIBOLD, 10.5f) + 18f
                : 0f;
            float padX = flushStart ? 0f : 14f;
            float minW = flushStart ? 32f : 64f;
            float w = known.hasWidth()
                ? known.width()
                : Math.max(minW, (float) Math.ceil(iconW + textW + badgeW) + padX * 2f + 2f);
            float h = known.hasHeight() ? known.height() : 38f;
            return new Size2f(w, h);
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(tab().enabled() && isHovered() ? 1f : 0f);
            if (hoverAnim.advance(deltaSeconds, instant)) {
                markVisualDirty();
            }
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (!tab().enabled() || button != 0) {
                return false;
            }
            UiRoot r = root();
            if (r != null) {
                r.focus(TabStrip.this);
            }
            return true;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (tab().enabled() && button == 0 && inside) {
                activateIndex(index);
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Tab<T> tab = tab();
            boolean selected = isSelected();
            float hT = hoverAnim.value();
            Rect r = bounds();

            if (hT > 0.01f && !flushStart) {
                int wash = theme.isHighContrast()
                    ? theme.surfaceHover()
                    : ColorUtil.withAlpha(theme.surfaceHover(), hT * 0.55f);
                canvas.surface(r, 0f, wash, wash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            int ink;
            if (!tab.enabled()) {
                ink = theme.quiet();
            } else if (selected) {
                ink = theme.ink();
            } else {
                ink = ColorUtil.lerp(theme.muted(), theme.ink(), hT);
            }

            FontRole role = FontRole.UI_SEMIBOLD;
            float padX = flushStart ? 0f : 14f;
            float cx = r.x() + padX;
            float cy = r.y() + (r.height() - 2f) * 0.5f;

            if (tab.icon() != null) {
                int iconInk = selected ? (theme.isHighContrast() ? theme.focus() : theme.primary()) : ink;
                canvas.icon(tab.icon(), cx, cy - iconSize * 0.5f, iconSize, iconInk, selected);
                cx += iconSize + 7f;
            }

            String badge = tab.badgeText();
            float badgeReserve = 0f;
            float bw = 0f;
            float bFont = 10.5f;
            if (badge != null && !badge.isBlank()) {
                bw = ctx.textMeasurer().measureWidth(badge, FontRole.UI_SEMIBOLD, bFont) + 10f;
                badgeReserve = bw + 8f;
            }

            float lineH = ctx.textMeasurer().lineHeight(role, fontSize);
            float textW = ctx.textMeasurer().measureWidth(tab.label(), role, fontSize);
            float maxTextW = Math.max(0f, r.right() - padX - badgeReserve - cx);
            canvas.text(tab.label(), cx, cy - lineH * 0.5f, maxTextW, role, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
            if (isHovered() && !tab.label().isBlank() && textW > maxTextW + 0.5f) {
                ctx.requestTooltip(new TooltipRequest(tab.label(), transformedBounds()));
            }

            if (badge != null && !badge.isBlank()) {
                float bh = 18f;
                float bx = Math.min(r.right() - padX - bw, cx + Math.min(textW, maxTextW) + 7f);
                if (bx > cx + 8f) {
                    int bBg = ColorUtil.withAlpha(theme.surfaceHover(), 0.72f);
                    canvas.surface(new Rect(bx, cy - bh * 0.5f, bw, bh), 0f, bBg, bBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    float blh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, bFont);
                    canvas.text(badge, bx, cy - blh * 0.5f, bw, FontRole.UI_SEMIBOLD, bFont, theme.muted(), DrawCommand.TextAlign.CENTER, false);
                }
            }

            // Active 2.5px bottom underline strictly on selected == true tab (flush 90-degree edge).
            if (selected) {
                int underlineCol = theme.isHighContrast() ? theme.focus() : theme.primary();
                Rect bar = new Rect(r.x(), r.bottom() - 2.5f, Math.max(8f, r.width()), 2.5f);
                canvas.surface(bar, 0f, underlineCol, underlineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            } else if (flushStart && hT > 0.02f) {
                int hoverBar = theme.isHighContrast()
                    ? theme.edge()
                    : ColorUtil.withAlpha(theme.muted(), hT * 0.45f);
                Rect bar = new Rect(r.x(), r.bottom() - 2f, Math.max(8f, r.width()), 2f);
                canvas.surface(bar, 0f, hoverBar, hoverBar, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
