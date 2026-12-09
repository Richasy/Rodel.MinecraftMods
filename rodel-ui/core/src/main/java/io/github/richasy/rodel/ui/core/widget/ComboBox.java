package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.OverlayHost;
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
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Generic desktop dropdown selector opening an anchored scrollable popup via {@link OverlayHost},
 * with optional embedded search filtering (enabled automatically when items exceed 8),
 * a 3px left Selection Indicator + checkmark strictly on the selected item, and clean focus restoration.
 */
public final class ComboBox<T> extends UiNode<ComboBox<T>> {
    public record Item<T>(
        T value,
        String label,
        @Nullable String subtitle,
        @Nullable IconId icon,
        boolean enabled
    ) {
        public Item {
            Objects.requireNonNull(value, "value");
            label = label != null ? label : "";
        }

        public static <T> Item<T> of(T value, String label) {
            return new Item<>(value, label, null, null, true);
        }

        public static <T> Item<T> of(T value, String label, @Nullable IconId icon) {
            return new Item<>(value, label, null, icon, true);
        }

        public static <T> Item<T> of(
            T value,
            String label,
            @Nullable String subtitle,
            @Nullable IconId icon
        ) {
            return new Item<>(value, label, subtitle, icon, true);
        }
    }

    private static final float PAD_X = 11f;
    private static final float CHEVRON_SIZE = 14f;
    private static final int AUTO_SEARCH_THRESHOLD = 8;

    private List<Item<T>> items = List.of();
    private @Nullable T selectedValue;
    private String placeholder = "Select…";
    private String searchPlaceholder = "Filter options…";
    private boolean searchable;
    private boolean enabled = true;
    private boolean frosted;
    private boolean borderless;
    private float maxPopupHeight = 280f;
    private float fontSize = 13.5f;
    private float iconSize = 15.5f;
    private @Nullable String tooltip;
    private @Nullable Consumer<T> onChange;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private @Nullable ScrollArea activeListArea;
    private final List<ComboOptionRow> activeRows = new ArrayList<>();
    private List<Item<T>> filteredItems = List.of();

    public ComboBox(List<Item<T>> items, @Nullable T initialValue) {
        minWidth(180f);
        height(34f);
        this.selectedValue = initialValue;
        items(items);
    }

    public List<Item<T>> items() {
        return items;
    }

    public ComboBox<T> items(List<Item<T>> items) {
        this.items = items != null ? List.copyOf(items) : List.of();
        this.filteredItems = List.of();
        if (isOpen()) {
            closePopup();
        }
        return this;
    }

    public @Nullable T value() {
        return selectedValue;
    }

    public @Nullable Item<T> selectedItem() {
        for (Item<T> item : items) {
            if (Objects.equals(item.value(), selectedValue)) {
                return item;
            }
        }
        return null;
    }

    public ComboBox<T> select(@Nullable T value) {
        this.selectedValue = value;
        return this;
    }

    public ComboBox<T> placeholder(@Nullable String placeholder) {
        this.placeholder = placeholder != null ? placeholder : "";
        return this;
    }

    public ComboBox<T> searchPlaceholder(@Nullable String searchPlaceholder) {
        this.searchPlaceholder = searchPlaceholder != null ? searchPlaceholder : "";
        return this;
    }

    public boolean isBorderless() {
        return borderless;
    }

    public boolean isFrosted() {
        return frosted;
    }

    public ComboBox<T> frosted(boolean frosted) {
        this.frosted = frosted;
        return this;
    }

    public ComboBox<T> fontSize(float fontSize) {
        this.fontSize = Math.max(10f, fontSize);
        markLayoutDirty();
        return this;
    }

    public ComboBox<T> iconSize(float iconSize) {
        this.iconSize = Math.max(10f, iconSize);
        markLayoutDirty();
        return this;
    }

    /**
     * Removes the resting 1px box outline in non-High-Contrast themes so the selector blends cleanly
     * into open control ribbons and lights up via localized 64px Fluent Reveal on hover.
     */
    public ComboBox<T> borderless(boolean borderless) {
        this.borderless = borderless;
        return this;
    }

    public ComboBox<T> searchable(boolean searchable) {
        this.searchable = searchable;
        return this;
    }

    public boolean isSearchable() {
        return searchable || items.size() > AUTO_SEARCH_THRESHOLD;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public ComboBox<T> enabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            closePopup();
        }
        return this;
    }

    public ComboBox<T> maxPopupHeight(float maxPopupHeight) {
        this.maxPopupHeight = Math.max(80f, maxPopupHeight);
        return this;
    }

    public ComboBox<T> tooltip(@Nullable String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public ComboBox<T> onChange(@Nullable Consumer<T> onChange) {
        this.onChange = onChange;
        return this;
    }

    public String popupId() {
        String key = !id().isEmpty() ? id() : Integer.toHexString(System.identityHashCode(this));
        return "combobox-popup-" + key;
    }

    public boolean isOpen() {
        UiRoot r = root();
        return r != null && r.overlays().isOpen(popupId());
    }

    public void closePopup() {
        UiRoot r = root();
        if (r != null) {
            r.overlays().dismiss(popupId());
        }
        activeListArea = null;
        activeRows.clear();
    }

    public void openPopup() {
        UiRoot r = root();
        if (r == null || !enabled || items.isEmpty()) {
            return;
        }
        String overlayId = popupId();
        if (r.overlays().isOpen(overlayId)) {
            r.overlays().dismiss(overlayId);
            return;
        }

        PopupCard popup = new PopupCard();
        @Nullable TextInput filterInput = null;
        if (isSearchable()) {
            filterInput = TextInput.searchBox()
                .id(overlayId + "-filter")
                .placeholder(searchPlaceholder)
                .height(30f)
                .widthPercent(1f)
                .onChange(this::populateFilteredList)
                .onSubmit(ignored -> selectFirstMatchingAndClose());
            popup.add(filterInput);
        }

        ScrollArea listArea = new ScrollArea()
            .id(overlayId + "-list")
            .widthPercent(1f)
            .maxHeight(maxPopupHeight)
            .gap(2f);
        this.activeListArea = listArea;
        populateFilteredList("");
        popup.add(listArea);

        Rect anchor = transformedBounds();
        r.overlays().showPopup(overlayId, popup, anchor, true, true, () -> {
            this.activeListArea = null;
            this.activeRows.clear();
        });

        if (filterInput != null) {
            r.focus(filterInput);
        } else {
            focusSelectedOrFirstOption(r);
        }
    }

    private void focusSelectedOrFirstOption(UiRoot r) {
        UiNode<?> firstEnabled = null;
        for (ComboOptionRow row : activeRows) {
            if (row.item.enabled()) {
                if (firstEnabled == null) {
                    firstEnabled = row;
                }
                if (Objects.equals(row.item.value(), selectedValue)) {
                    r.focus(row);
                    return;
                }
            }
        }
        if (firstEnabled != null) {
            r.focus(firstEnabled);
        }
    }

    private void populateFilteredList(String rawQuery) {
        ScrollArea listArea = this.activeListArea;
        if (listArea == null) {
            return;
        }
        String query = rawQuery != null ? rawQuery.trim().toLowerCase(Locale.ROOT) : "";
        List<Item<T>> matches = new ArrayList<>();
        for (Item<T> item : items) {
            if (query.isEmpty() || matchesQuery(item, query)) {
                matches.add(item);
            }
        }
        this.filteredItems = matches;
        this.activeRows.clear();
        listArea.clearChildren();
        listArea.setScrollY(0f);

        if (matches.isEmpty()) {
            listArea.add(
                new Label("No matching options")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12.5f)
                    .muted()
                    .align(DrawCommand.TextAlign.CENTER)
                    .widthPercent(1f)
                    .height(36f)
            );
            return;
        }

        for (int i = 0; i < matches.size(); i++) {
            ComboOptionRow row = new ComboOptionRow(matches.get(i), i);
            activeRows.add(row);
            listArea.add(row);
        }
    }

    private boolean matchesQuery(Item<T> item, String query) {
        if (item.label().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        String sub = item.subtitle();
        return sub != null && sub.toLowerCase(Locale.ROOT).contains(query);
    }

    private void selectFirstMatchingAndClose() {
        for (Item<T> item : filteredItems) {
            if (item.enabled()) {
                commitSelection(item.value());
                return;
            }
        }
    }

    private void commitSelection(T next) {
        boolean valid = false;
        for (Item<T> item : items) {
            if (item.enabled() && Objects.equals(item.value(), next)) {
                valid = true;
                break;
            }
        }
        if (!valid) {
            closePopup();
            return;
        }
        boolean changed = !Objects.equals(selectedValue, next);
        selectedValue = next;
        closePopup();
        if (changed && onChange != null) {
            onChange.accept(next);
        }
    }

    @Override
    public boolean isInteractive() {
        return true;
    }

    @Override
    public boolean isFocusable() {
        return enabled;
    }

    @Override
    public CursorShape preferredCursor() {
        return enabled ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : 200f;
        float h = known.hasHeight() ? known.height() : 34f;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        if (hoverAnim.advance(deltaSeconds, instant)) {
            markVisualDirty();
        }
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        return enabled && button == 0;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (enabled && button == 0 && inside) {
            openPopup();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (!enabled) {
            return false;
        }
        if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE || keyCode == KeyCode.DOWN) {
            openPopup();
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        boolean open = isOpen();
        float hT = hoverAnim.value();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

        int bg;
        int border;
        float borderW;
        if (theme.isHighContrast()) {
            bg = !enabled ? theme.surfaceDisabled() : (isHovered() ? sem.inputSurfaceHover() : sem.inputSurface());
            border = (open || isFocused()) ? theme.focus() : theme.edge();
            borderW = (open || isFocused()) ? 1.5f : 1f;
        } else if (!enabled) {
            bg = theme.surfaceDisabled();
            border = borderless ? 0 : sem.inputBorder();
            borderW = borderless ? 0f : 1f;
        } else if (borderless) {
            boolean light = theme.isLight();
            int restFill = ColorUtil.withAlpha(sem.inputSurface(), light ? 0.62f : 0.48f);
            int hoverFill = ColorUtil.withAlpha(sem.inputSurfaceHover(), light ? 0.78f : 0.62f);
            int openFill = ColorUtil.withAlpha(sem.inputSurfaceFocus(), light ? 0.88f : 0.74f);
            bg = open ? openFill : ColorUtil.lerp(restFill, hoverFill, hT);
            border = (open || isFocused()) ? sem.inputBorderFocus() : 0;
            borderW = (open || isFocused()) ? 1.25f : 0f;
        } else {
            bg = open ? sem.inputSurfaceFocus() : ColorUtil.lerp(sem.inputSurface(), sem.inputSurfaceHover(), hT);
            border = (open || isFocused()) ? sem.inputBorderFocus() : ColorUtil.lerp(sem.inputBorder(), theme.edge(), hT);
            borderW = (open || isFocused()) ? 1.5f : 1f;
        }

        if (frosted && !theme.isHighContrast() && theme.acrylicBlurRadius() > 0f) {
            int glassTint = borderless
                ? bg
                : ColorUtil.withAlpha(bg, theme.isLight() ? 0.80f : 0.72f);
            canvas.acrylic(bounds(), radius, glassTint, theme.acrylicBlurRadius());
            if (borderW > 0f && (border >>> 24) > 0) {
                canvas.surface(bounds(), radius, 0, 0, borderW, border, BevelStyle.FLAT, 0, 0, 0);
            }
        } else {
            canvas.surface(bounds(), radius, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);
        }

        if (borderless && enabled && !theme.isHighContrast() && isWithinRevealRange(ctx, 64f)) {
            boolean light = theme.isLight();
            int lightBase = light ? theme.primary() : sem.selectionIndicator();
            canvas.reveal(
                bounds(),
                radius,
                toLocalPointerX(ctx),
                toLocalPointerY(ctx),
                64f,
                104f,
                1.0f,
                ColorUtil.withAlpha(lightBase, light ? 0.42f : 0.56f),
                ColorUtil.withAlpha(lightBase, hT * (light ? 0.045f : 0.075f)),
                0f
            );
        }

        float cy = bounds().y() + bounds().height() * 0.5f;
        float cx = bounds().x() + PAD_X;
        float rightLimit = bounds().right() - PAD_X - CHEVRON_SIZE - 8f;

        Item<T> selected = selectedItem();
        boolean labelTruncated = false;
        @Nullable String activeLabel = null;
        if (selected != null) {
            int ink = !enabled ? theme.quiet() : theme.ink();
            if (selected.icon() != null) {
                canvas.icon(selected.icon(), cx, cy - iconSize * 0.5f, iconSize, !enabled ? theme.quiet() : theme.muted(), false);
                cx += iconSize + 8f;
            }
            float availW = Math.max(0f, rightLimit - cx);
            activeLabel = selected.label();
            float textW = ctx.textMeasurer().measureWidth(activeLabel, FontRole.UI_SEMIBOLD, fontSize);
            labelTruncated = !activeLabel.isEmpty() && textW > availW + 0.5f;
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            canvas.text(
                activeLabel,
                cx,
                cy - lineH * 0.5f,
                availW,
                FontRole.UI_SEMIBOLD,
                fontSize,
                ink,
                DrawCommand.TextAlign.LEFT,
                true
            );
        } else if (!placeholder.isEmpty()) {
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize);
            canvas.text(
                placeholder,
                cx,
                cy - lineH * 0.5f,
                Math.max(0f, rightLimit - cx),
                FontRole.UI_REGULAR,
                fontSize,
                sem.inputPlaceholder(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        }

        IconId chevron = open ? IconId.CHEVRON_UP : IconId.CHEVRON_DOWN;
        int chevronCol = !enabled ? theme.quiet() : (open ? theme.ink() : theme.muted());
        canvas.icon(chevron, bounds().right() - PAD_X - CHEVRON_SIZE, cy - CHEVRON_SIZE * 0.5f, CHEVRON_SIZE, chevronCol, false);

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 2f);
        }

        boolean showAnchor = !open && (isHovered() || (isFocused() && ctx.focusVisible()));
        if (showAnchor) {
            if (!enabled && tooltip != null && !tooltip.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(tooltip, transformedBounds()));
            } else if (labelTruncated && activeLabel != null && !activeLabel.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(activeLabel, transformedBounds()));
            } else if (tooltip != null && !tooltip.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(tooltip, transformedBounds()));
            }
        }
    }

    private static final class PopupCard extends UiNode<PopupCard> {
        private PopupCard() {
            column();
            padding(5f);
            gap(4f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            Rect r = bounds();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, sem.popoverSurface(), sem.popoverSurface(), 1.5f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            canvas.shadow(r, radius, 12f, 0f, 0f, 4f, theme.shadow(), false, false);
            if (theme.acrylicBlurRadius() > 0f) {
                int glassTint = ColorUtil.withAlpha(sem.popoverSurface(), theme.isLight() ? 0.88f : 0.82f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                canvas.surface(r, radius, 0, 0, 1f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
            } else {
                canvas.surface(r, radius, sem.popoverSurface(), sem.popoverSurface(), 1f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.34f);
                canvas.surface(
                    new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f),
                    0f,
                    topSpecular,
                    topSpecular,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
        }
    }

    private final class ComboOptionRow extends UiNode<ComboOptionRow> {
        private final Item<T> item;
        private final SpringMotion rowHover = new SpringMotion(0f, SpringSpec.STIFF);

        private ComboOptionRow(Item<T> item, int index) {
            this.item = item;
            id(popupId() + "-item-" + index);
            widthPercent(1f);
            height(item.subtitle() != null && !item.subtitle().isBlank() ? 44f : 32f);
            shrink(0f);
        }

        private boolean isSelected() {
            return Objects.equals(selectedValue, item.value());
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return item.enabled();
        }

        @Override
        public CursorShape preferredCursor() {
            return item.enabled() ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            rowHover.setTarget(item.enabled() && (isHovered() || isFocused()) ? 1f : 0f);
            if (rowHover.advance(deltaSeconds, instant)) {
                markVisualDirty();
            }
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return item.enabled() && button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (item.enabled() && button == 0 && inside) {
                commitSelection(item.value());
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (item.enabled() && (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE)) {
                commitSelection(item.value());
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            boolean selected = isSelected();
            float hT = rowHover.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            Rect r = bounds();

            int fill = 0;
            if (theme.isHighContrast()) {
                if (selected) {
                    fill = theme.selectionSurface();
                } else if (isHovered() || isFocused()) {
                    fill = theme.surfaceHover();
                }
            } else {
                if (selected) {
                    fill = ColorUtil.lerp(
                        ColorUtil.withAlpha(theme.selectionSurface(), 0.55f),
                        ColorUtil.withAlpha(theme.surfaceHover(), 0.85f),
                        hT
                    );
                } else if (hT > 0.01f) {
                    fill = ColorUtil.withAlpha(theme.surfaceHover(), hT * 0.68f);
                }
            }

            if ((fill >>> 24) > 0) {
                canvas.surface(r, radius, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            // Strict Fluent Selection Indicator discipline: 3px left pill strictly on selected item!
            if (selected) {
                float barH = Math.max(14f, r.height() * 0.50f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pill = theme.isHighContrast() ? theme.focus() : theme.primary();
                canvas.surface(indicator, 0f, pill, pill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            int ink;
            if (!item.enabled()) {
                ink = theme.quiet();
            } else if (selected && theme.isHighContrast()) {
                ink = theme.selectionInk();
            } else {
                ink = theme.ink();
            }

            float cx = r.x() + 12f;
            float cy = r.y() + r.height() * 0.5f;
            if (item.icon() != null) {
                int icCol = !item.enabled() ? theme.quiet() : (selected ? (theme.isHighContrast() ? theme.selectionInk() : theme.primary()) : theme.muted());
                canvas.icon(item.icon(), cx, cy - iconSize * 0.5f, iconSize, icCol, selected);
                cx += iconSize + 8f;
            }

            float checkReserve = 10f;
            float availW = Math.max(0f, r.right() - checkReserve - cx);
            FontRole role = FontRole.UI_SEMIBOLD;
            String sub = item.subtitle();
            float lineH = ctx.textMeasurer().lineHeight(role, 13f);
            boolean labelTrunc = ctx.textMeasurer().measureWidth(item.label(), role, 13f) > availW + 0.5f;
            boolean subTrunc = sub != null && !sub.isBlank()
                && ctx.textMeasurer().measureWidth(sub, FontRole.UI_REGULAR, 11f) > availW + 0.5f;
            if (sub != null && !sub.isBlank()) {
                float subH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 11f);
                float topY = r.y() + (r.height() - (lineH + subH + 2f)) * 0.5f;
                canvas.text(item.label(), cx, topY, availW, role, 13f, ink, DrawCommand.TextAlign.LEFT, true);
                int subCol = selected && theme.isHighContrast() ? theme.selectionInk() : theme.muted();
                canvas.text(sub, cx, topY + lineH + 2f, availW, FontRole.UI_REGULAR, 11f, subCol, DrawCommand.TextAlign.LEFT, true);
            } else {
                canvas.text(item.label(), cx, cy - lineH * 0.5f, availW, role, 13f, ink, DrawCommand.TextAlign.LEFT, true);
            }

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 1.5f, 1f);
            }

            if ((isHovered() || (isFocused() && ctx.focusVisible())) && (labelTrunc || subTrunc)) {
                String fullText = (sub != null && !sub.isBlank() && subTrunc)
                    ? (item.label() + " — " + sub)
                    : item.label();
                if (!fullText.isBlank()) {
                    ctx.requestTooltip(new TooltipRequest(fullText, transformedBounds()));
                }
            }
        }
    }
}
