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
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Mutually exclusive horizontal segmented option strip with crisp 90-degree geometry,
 * subtle hairline dividers, instant per-item hover transitions, and keyboard stepping.
 */
public final class SegmentedControl<T> extends UiNode<SegmentedControl<T>> {
    public record Item<T>(
        T value,
        String label,
        @Nullable IconId icon,
        boolean enabled,
        @Nullable String tooltip
    ) {
        public Item {
            Objects.requireNonNull(value, "value");
            label = label != null ? label : "";
        }

        public static <T> Item<T> of(T value, String label) {
            return new Item<>(value, label, null, true, null);
        }

        public static <T> Item<T> of(T value, String label, @Nullable IconId icon) {
            return new Item<>(value, label, icon, true, null);
        }
    }

    private List<Item<T>> items = List.of();
    private @Nullable T selectedValue;
    private boolean enabled = true;
    private float fontSize = 13f;
    private float iconSize = 14.5f;
    private @Nullable Consumer<T> onChange;

    public SegmentedControl(List<Item<T>> items, @Nullable T initialValue) {
        row();
        height(34f);
        padding(2f);
        this.selectedValue = initialValue;
        items(items);
    }

    public List<Item<T>> items() {
        return items;
    }

    public SegmentedControl<T> items(List<Item<T>> items) {
        this.items = items != null ? List.copyOf(items) : List.of();
        if (selectedValue == null && !this.items.isEmpty()) {
            selectedValue = this.items.getFirst().value();
        }
        rebuildSegments();
        return this;
    }

    public @Nullable T value() {
        return selectedValue;
    }

    public int selectedIndex() {
        for (int i = 0; i < items.size(); i++) {
            if (Objects.equals(items.get(i).value(), selectedValue)) {
                return i;
            }
        }
        return -1;
    }

    public SegmentedControl<T> select(T value) {
        this.selectedValue = value;
        return this;
    }

    public SegmentedControl<T> enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public SegmentedControl<T> fontSize(float fontSize) {
        this.fontSize = Math.max(10f, fontSize);
        markLayoutDirty();
        return this;
    }

    public SegmentedControl<T> onChange(@Nullable Consumer<T> onChange) {
        this.onChange = onChange;
        return this;
    }

    private void rebuildSegments() {
        clearChildren();
        List<SegmentNode> nodes = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            nodes.add(new SegmentNode(i));
        }
        children(nodes);
    }

    private void selectByUser(int index) {
        if (!enabled || index < 0 || index >= items.size()) {
            return;
        }
        Item<T> item = items.get(index);
        if (!item.enabled() || Objects.equals(selectedValue, item.value())) {
            return;
        }
        selectedValue = item.value();
        if (onChange != null) {
            onChange.accept(item.value());
        }
    }

    private void stepSelection(int delta) {
        if (!enabled || items.isEmpty()) {
            return;
        }
        int cur = selectedIndex();
        int count = items.size();
        for (int step = 1; step <= count; step++) {
            int candidate = Math.floorMod((cur < 0 ? 0 : cur) + delta * step, count);
            if (items.get(candidate).enabled()) {
                selectByUser(candidate);
                return;
            }
        }
    }

    private void selectEdge(boolean first) {
        if (!enabled || items.isEmpty()) {
            return;
        }
        if (first) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).enabled()) {
                    selectByUser(i);
                    return;
                }
            }
        } else {
            for (int i = items.size() - 1; i >= 0; i--) {
                if (items.get(i).enabled()) {
                    selectByUser(i);
                    return;
                }
            }
        }
    }

    @Override
    public boolean isFocusable() {
        return enabled && !items.isEmpty();
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (!enabled) {
            return false;
        }
        return switch (keyCode) {
            case KeyCode.LEFT -> {
                stepSelection(-1);
                yield true;
            }
            case KeyCode.RIGHT -> {
                stepSelection(1);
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
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        int bg;
        int border;
        if (theme.isHighContrast()) {
            bg = !enabled ? theme.surfaceDisabled() : sem.inputSurface();
            border = isFocused() ? theme.focus() : theme.edge();
        } else if (!enabled) {
            bg = ColorUtil.withAlpha(theme.surfaceDisabled(), theme.isLight() ? 0.62f : 0.48f);
            border = ColorUtil.withAlpha(sem.inputBorder(), 0.42f);
        } else {
            bg = ColorUtil.withAlpha(sem.inputSurface(), theme.isLight() ? 0.72f : 0.62f);
            border = isFocused() ? sem.inputBorderFocus() : sem.inputBorder();
        }
        canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
    }

    @Override
    protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        int selIdx = selectedIndex();
        List<UiNode<?>> kids = children();
        for (int i = 0; i < kids.size() - 1; i++) {
            if (i == selIdx || i + 1 == selIdx) {
                continue;
            }
            Rect leftBounds = kids.get(i).bounds();
            float divY = leftBounds.y() + 5f;
            float divH = Math.max(0f, leftBounds.height() - 10f);
            if (divH > 0f) {
                int divCol = theme.isHighContrast()
                    ? theme.edge()
                    : (enabled ? theme.semantics().divider() : ColorUtil.withAlpha(theme.semantics().divider(), 0.48f));
                canvas.surface(new Rect(leftBounds.right(), divY, 1f, divH), 0f, divCol, divCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 2f);
        }
    }

    private final class SegmentNode extends UiNode<SegmentNode> {
        private final int index;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private SegmentNode(int index) {
            this.index = index;
            grow(1f).flexBasisAuto();
            heightPercent(1f);
        }

        private Item<T> item() {
            return items.get(index);
        }

        private boolean isItemEnabled() {
            return enabled && item().enabled();
        }

        private boolean isSelected() {
            return Objects.equals(selectedValue, item().value());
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
            return isItemEnabled() ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
            Item<T> item = item();
            float textW = measurer.measureWidth(item.label(), FontRole.UI_SEMIBOLD, fontSize);
            float iconW = item.icon() != null ? iconSize + (item.label().isEmpty() ? 0f : 6f) : 0f;
            float w = known.hasWidth() ? known.width() : Math.max(48f, iconW + textW + 24f);
            float h = known.hasHeight() ? known.height() : 30f;
            return new Size2f(w, h);
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isItemEnabled() && isHovered() && !isSelected() ? 1f : 0f);
            if (hoverAnim.advance(deltaSeconds, instant)) {
                markVisualDirty();
            }
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (!isItemEnabled() || button != 0) {
                return false;
            }
            UiRoot r = root();
            if (r != null) {
                r.focus(SegmentedControl.this);
            }
            return true;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (isItemEnabled() && button == 0 && inside) {
                selectByUser(index);
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Item<T> item = item();
            boolean active = isSelected();
            boolean itemEnabled = isItemEnabled();
            float hT = hoverAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

            int fill = 0;
            int border = 0;
            int ink;
            if (active) {
                if (theme.isHighContrast()) {
                    fill = theme.selectionSurface();
                    border = theme.edge();
                    ink = theme.selectionInk();
                } else if (!itemEnabled) {
                    // Keep the filled active-pill silhouette at muted disabled strength so locked
                    // controls read clearly as disabled rather than a mismatched outline style.
                    fill = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.16f : 0.22f);
                    border = 0;
                    ink = ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.42f : 0.46f);
                } else {
                    fill = isHovered() ? theme.primaryHover() : theme.primary();
                    border = theme.primaryBorder();
                    ink = theme.primaryInk();
                }
            } else {
                if (hT > 0.01f) {
                    fill = theme.isHighContrast()
                        ? theme.surfaceHover()
                        : ColorUtil.withAlpha(theme.surfaceHover(), hT * 0.72f);
                }
                ink = !itemEnabled
                    ? (theme.isHighContrast()
                        ? theme.quiet()
                        : ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.30f : 0.34f))
                    : ColorUtil.lerp(theme.muted(), theme.ink(), hT);
            }

            if ((fill >>> 24) > 0 || (border >>> 24) > 0) {
                canvas.surface(bounds(), radius, fill, fill, (border >>> 24) > 0 ? 1f : 0f, border, BevelStyle.FLAT, 0, 0, 0);
            }

            FontRole role = FontRole.UI_SEMIBOLD;
            float textW = item.label().isEmpty() ? 0f : ctx.textMeasurer().measureWidth(item.label(), role, fontSize);
            float iconPart = item.icon() != null ? iconSize + (item.label().isEmpty() ? 0f : 6f) : 0f;
            float availW = Math.max(0f, bounds().width() - 12f);
            float totalW = Math.min(availW, iconPart + textW);
            float startX = bounds().x() + (bounds().width() - totalW) * 0.5f;
            float cy = bounds().y() + bounds().height() * 0.5f;

            if (item.icon() != null) {
                canvas.icon(item.icon(), startX, cy - iconSize * 0.5f, iconSize, ink, active);
                startX += iconSize + 6f;
            }
            boolean textTruncated = false;
            if (!item.label().isEmpty()) {
                float lineH = ctx.textMeasurer().lineHeight(role, fontSize);
                float maxTextW = Math.max(0f, bounds().right() - 6f - startX);
                textTruncated = textW > maxTextW + 0.5f;
                canvas.text(item.label(), startX, cy - lineH * 0.5f, maxTextW, role, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
            }

            if (isHovered()) {
                if (!itemEnabled && item.tooltip() != null && !item.tooltip().isBlank()) {
                    ctx.requestTooltip(new TooltipRequest(item.tooltip(), transformedBounds()));
                } else if (item.label().isEmpty() && item.tooltip() != null && !item.tooltip().isBlank()) {
                    ctx.requestTooltip(new TooltipRequest(item.tooltip(), transformedBounds()));
                } else if (textTruncated) {
                    ctx.requestTooltip(new TooltipRequest(item.label(), transformedBounds()));
                }
            }
        }
    }
}
