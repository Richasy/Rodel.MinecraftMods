package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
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
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Vertical desktop navigation rail following strict Fluent Selection Indicator discipline:
 * the 3px vertical left pill indicator renders strictly on the {@code selected == true} item,
 * while unselected items respond instantaneously with independent per-item hover washes.
 */
public final class NavRail<T> extends UiNode<NavRail<T>> {
    public record Item<T>(
        T id,
        String label,
        IconId icon,
        @Nullable String metaRight,
        @Nullable String badgeText,
        Badge.Tone badgeTone,
        boolean enabled
    ) {
        public Item {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
            Objects.requireNonNull(icon, "icon");
            badgeTone = badgeTone != null ? badgeTone : Badge.Tone.NEUTRAL;
        }

        public Item(
            T id,
            String label,
            IconId icon,
            @Nullable String badgeText,
            Badge.Tone badgeTone,
            boolean enabled
        ) {
            this(id, label, icon, null, badgeText, badgeTone, enabled);
        }

        public static <T> Item<T> of(T id, String label, IconId icon) {
            return new Item<>(id, label, icon, null, null, Badge.Tone.NEUTRAL, true);
        }

        public static <T> Item<T> of(T id, String label, IconId icon, @Nullable String metaRight) {
            return new Item<>(id, label, icon, metaRight, null, Badge.Tone.NEUTRAL, true);
        }

        public static <T> Item<T> of(
            T id,
            String label,
            IconId icon,
            @Nullable String badgeText,
            Badge.Tone badgeTone
        ) {
            return new Item<>(id, label, icon, null, badgeText, badgeTone, true);
        }

        public static <T> Item<T> of(
            T id,
            String label,
            IconId icon,
            @Nullable String metaRight,
            @Nullable String badgeText,
            Badge.Tone badgeTone
        ) {
            return new Item<>(id, label, icon, metaRight, badgeText, badgeTone, true);
        }
    }

    private static final SpringSpec CRISP_HOVER = new SpringSpec(520f, 0.96f, 0.002f);

    private List<Item<T>> items = List.of();
    private @Nullable T selectedId;
    private float itemHeight = 38f;
    private boolean customItemHeight;
    private boolean frameless;
    private float fontSize = 13.5f;
    private float iconSize = 16.5f;
    private @Nullable Consumer<T> onSelect;

    public NavRail(List<Item<T>> items, @Nullable T initialSelection) {
        column();
        width(220f);
        shrink(0f);
        gap(2f);
        padding(6f);
        this.selectedId = initialSelection;
        items(items);
    }

    public List<Item<T>> items() {
        return items;
    }

    public NavRail<T> items(List<Item<T>> items) {
        this.items = items != null ? List.copyOf(items) : List.of();
        if (selectedId == null && !this.items.isEmpty()) {
            selectedId = this.items.getFirst().id();
        }
        rebuildItems();
        return this;
    }

    public @Nullable T selected() {
        return selectedId;
    }

    public NavRail<T> select(T id) {
        this.selectedId = id;
        return this;
    }

    public NavRail<T> itemHeight(float height) {
        this.customItemHeight = true;
        this.itemHeight = Math.max(28f, height);
        rebuildItems();
        return this;
    }

    public boolean isFrameless() {
        return frameless;
    }

    public NavRail<T> frameless(boolean frameless) {
        if (this.frameless != frameless) {
            this.frameless = frameless;
            if (!customItemHeight) {
                this.itemHeight = frameless ? 42f : 38f;
            }
            this.fontSize = frameless ? 14.5f : 13.5f;
            this.iconSize = frameless ? 17f : 16.5f;
            gap(frameless ? 4f : 2f);
            padding(6f, frameless ? 8f : 6f);
            rebuildItems();
        }
        return this;
    }

    public NavRail<T> onSelect(@Nullable Consumer<T> onSelect) {
        this.onSelect = onSelect;
        return this;
    }

    private void rebuildItems() {
        clearChildren();
        List<NavItemNode> nodes = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            nodes.add(new NavItemNode(i));
        }
        children(nodes);
    }

    private int selectedIndex() {
        for (int i = 0; i < items.size(); i++) {
            if (Objects.equals(items.get(i).id(), selectedId)) {
                return i;
            }
        }
        return -1;
    }

    private void activateIndex(int index, boolean allowSame) {
        if (index < 0 || index >= items.size()) {
            return;
        }
        Item<T> item = items.get(index);
        if (!item.enabled()) {
            return;
        }
        boolean changed = !Objects.equals(selectedId, item.id());
        if (!changed && !allowSame) {
            return;
        }
        selectedId = item.id();
        if (onSelect != null) {
            onSelect.accept(item.id());
        }
    }

    private void stepSelection(int delta) {
        if (items.isEmpty()) {
            return;
        }
        int cur = selectedIndex();
        int count = items.size();
        for (int step = 1; step <= count; step++) {
            int candidate = Math.floorMod((cur < 0 ? 0 : cur) + delta * step, count);
            if (items.get(candidate).enabled()) {
                activateIndex(candidate, false);
                return;
            }
        }
    }

    private void selectEdge(boolean first) {
        if (first) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).enabled()) {
                    activateIndex(i, false);
                    return;
                }
            }
        } else {
            for (int i = items.size() - 1; i >= 0; i--) {
                if (items.get(i).enabled()) {
                    activateIndex(i, false);
                    return;
                }
            }
        }
    }

    @Override
    public boolean isFocusable() {
        return !items.isEmpty();
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        return switch (keyCode) {
            case KeyCode.UP -> {
                stepSelection(-1);
                yield true;
            }
            case KeyCode.DOWN -> {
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
            case KeyCode.ENTER, KeyCode.KP_ENTER, KeyCode.SPACE -> {
                int idx = selectedIndex();
                if (idx >= 0) {
                    activateIndex(idx, true);
                }
                yield true;
            }
            default -> false;
        };
    }

    @Override
    protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), ctx.theme().focus(), 2f, 2f);
        }
    }

    private final class NavItemNode extends UiNode<NavItemNode> {
        private final int index;
        private final SpringMotion hoverAnim = new SpringMotion(0f, CRISP_HOVER);

        private NavItemNode(int index) {
            this.index = index;
            widthPercent(1f);
            height(itemHeight);
            shrink(0f);
        }

        private Item<T> item() {
            return items.get(index);
        }

        private boolean isSelected() {
            return Objects.equals(selectedId, item().id());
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
            return item().enabled() ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(item().enabled() && isHovered() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (!item().enabled() || button != 0) {
                return false;
            }
            UiRoot r = root();
            if (r != null) {
                r.focus(NavRail.this);
            }
            return true;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (item().enabled() && button == 0 && inside) {
                activateIndex(index, false);
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            Item<T> item = item();
            boolean selected = isSelected();
            float hT = hoverAnim.value();
            float radius = theme.isHighContrast() ? 0f : (frameless ? 5f : theme.cornerRadius());
            Rect r = bounds();

            int fill = 0;
            int border = 0;
            if (theme.isHighContrast()) {
                if (selected) {
                    fill = theme.selectionSurface();
                    border = theme.focus();
                } else if (isHovered() && item.enabled()) {
                    fill = theme.surfaceHover();
                    border = theme.edge();
                }
            } else if (frameless) {
                if (selected) {
                    int baseTint = ColorUtil.withAlpha(sem.editorialWash(), 0.11f);
                    int hoverTint = ColorUtil.withAlpha(sem.editorialWash(), 0.14f);
                    fill = ColorUtil.lerp(baseTint, hoverTint, hT);
                    border = ColorUtil.withAlpha(sem.editorialBorder(), 0.14f);
                } else if (hT > 0.01f) {
                    fill = ColorUtil.withAlpha(sem.editorialWash(), hT * 0.06f);
                    border = ColorUtil.withAlpha(sem.editorialBorder(), hT * 0.09f);
                }
            } else {
                if (selected) {
                    fill = ColorUtil.lerp(
                        ColorUtil.withAlpha(theme.selectionSurface(), 0.55f),
                        ColorUtil.withAlpha(theme.surfaceHover(), 0.80f),
                        hT
                    );
                    border = ColorUtil.withAlpha(theme.edge(), 0.35f);
                } else if (hT > 0.01f) {
                    fill = ColorUtil.withAlpha(theme.surfaceHover(), hT * 0.62f);
                    border = ColorUtil.withAlpha(sem.divider(), hT * 0.5f);
                }
            }

            if ((fill >>> 24) > 0 || (border >>> 24) > 0) {
                float bw = (border >>> 24) > 0 ? (frameless && !theme.isHighContrast() ? 0.75f : 1f) : 0f;
                canvas.surface(r, radius, fill, fill, bw, border, BevelStyle.FLAT, 0, 0, 0);
            }

            if (frameless && item.enabled() && isWithinRevealRange(ctx, 130f)) {
                int revealBase = theme.isLight() ? theme.primary() : sem.selectionIndicator();
                int revealBorder = ColorUtil.withAlpha(revealBase, theme.isLight() ? 0.48f : 0.62f);
                int revealFill = ColorUtil.withAlpha(revealBase, hT * (theme.isLight() ? 0.07f : 0.12f));
                canvas.reveal(
                    r,
                    radius,
                    toLocalPointerX(ctx),
                    toLocalPointerY(ctx),
                    130f,
                    175f,
                    1.0f,
                    revealBorder,
                    revealFill,
                    0f
                );
            }

            // Strict Fluent Selection Indicator discipline: 3px vertical left pill ONLY when selected == true!
            if (selected) {
                float barH = Math.max(14f, r.height() * 0.48f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillCol = theme.isHighContrast()
                    ? theme.focus()
                    : (frameless ? sem.selectionIndicator() : theme.primary());
                float pillRadius = frameless && !theme.isHighContrast() ? 1.5f : 0f;
                canvas.surface(indicator, pillRadius, pillCol, pillCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            int textInk;
            int iconInk;
            if (!item.enabled()) {
                textInk = theme.quiet();
                iconInk = theme.quiet();
            } else if (selected) {
                textInk = theme.isHighContrast()
                    ? theme.selectionInk()
                    : (frameless ? sem.editorialInkActive() : theme.ink());
                iconInk = theme.isHighContrast()
                    ? theme.selectionInk()
                    : (frameless ? sem.editorialInkActive() : theme.primary());
            } else if (frameless && !theme.isHighContrast()) {
                textInk = ColorUtil.lerp(sem.editorialInk(), sem.editorialInkActive(), hT);
                iconInk = ColorUtil.lerp(sem.editorialIcon(), sem.editorialInkActive(), hT);
            } else {
                textInk = ColorUtil.lerp(theme.muted(), theme.ink(), hT);
                iconInk = ColorUtil.lerp(theme.muted(), theme.ink(), hT);
            }

            // Visual-only horizontal micro-glide in frameless mode (hitbox & focus ring stay stationary).
            float glide = (frameless && !theme.isHighContrast()) ? hT * 3.5f : 0f;
            float cy = r.y() + r.height() * 0.5f;
            float cx = r.x() + (frameless ? 15f : 14f) + glide;
            canvas.icon(item.icon(), cx, cy - iconSize * 0.5f, iconSize, iconInk);
            cx += iconSize + (frameless ? 12f : 10f);

            float rightLimit = r.right() - 10f;
            String badge = item.badgeText();
            if (badge != null && !badge.isBlank()) {
                float badgeFont = 10.5f;
                float badgeW = ctx.textMeasurer().measureWidth(badge, FontRole.UI_SEMIBOLD, badgeFont) + 12f;
                float badgeH = 18f;
                Rect badgeRect = new Rect(rightLimit - badgeW, cy - badgeH * 0.5f, badgeW, badgeH);
                int badgeBg = resolveBadgeBg(theme, item.badgeTone());
                int badgeInk = resolveBadgeInk(theme, item.badgeTone());
                canvas.surface(badgeRect, 0f, badgeBg, badgeBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                float bh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, badgeFont);
                canvas.text(
                    badge,
                    badgeRect.x(),
                    badgeRect.y() + (badgeH - bh) * 0.5f,
                    badgeW,
                    FontRole.UI_SEMIBOLD,
                    badgeFont,
                    badgeInk,
                    DrawCommand.TextAlign.CENTER,
                    false
                );
                rightLimit = badgeRect.x() - 8f;
            } else if (frameless && r.width() >= 205f) {
                String meta = item.metaRight();
                if (meta != null && !meta.isBlank()) {
                    float metaFont = 10.5f;
                    float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, metaFont);
                    float metaW = ctx.textMeasurer().measureWidth(meta, FontRole.UI_REGULAR, metaFont);
                    float active = selected ? 1f : hT;
                    int metaCol;
                    if (theme.isHighContrast()) {
                        metaCol = selected ? theme.selectionInk() : theme.muted();
                    } else {
                        metaCol = ColorUtil.lerp(sem.editorialMeta(), sem.editorialMetaActive(), active);
                        if (!item.enabled()) {
                            metaCol = ColorUtil.withAlpha(metaCol, 0.42f);
                        }
                    }
                    float metaSlide = theme.isHighContrast() ? 0f : (hT * 2f);
                    float metaX = r.right() - 14f - metaSlide - metaW;
                    canvas.text(
                        meta,
                        metaX,
                        cy - metaH * 0.5f,
                        metaW + 4f,
                        FontRole.UI_REGULAR,
                        metaFont,
                        metaCol,
                        DrawCommand.TextAlign.LEFT,
                        false
                    );
                    rightLimit = Math.min(rightLimit, metaX - 8f);
                }
            }

            FontRole role = selected ? FontRole.UI_BOLD : FontRole.UI_SEMIBOLD;
            float lineH = ctx.textMeasurer().lineHeight(role, fontSize);
            float availLabelW = Math.max(0f, rightLimit - cx);
            float fullLabelW = ctx.textMeasurer().measureWidth(item.label(), role, fontSize);
            canvas.text(
                item.label(),
                cx,
                cy - lineH * 0.5f,
                availLabelW,
                role,
                fontSize,
                textInk,
                DrawCommand.TextAlign.LEFT,
                true
            );
            if (isHovered() && !item.label().isBlank() && fullLabelW > availLabelW + 0.5f) {
                ctx.requestTooltip(new TooltipRequest(item.label(), transformedBounds()));
            }
        }
    }

    private static int resolveBadgeBg(UiTheme theme, Badge.Tone tone) {
        if (theme.isHighContrast()) {
            return theme.surface();
        }
        return switch (tone) {
            case NEUTRAL -> ColorUtil.withAlpha(theme.surfaceHover(), 0.75f);
            case ACCENT -> ColorUtil.withAlpha(theme.primary(), 0.22f);
            case SUCCESS -> theme.semantics().successSurface();
            case WARNING -> theme.semantics().warningSurface();
            case CRITICAL -> ColorUtil.withAlpha(theme.semantics().critical(), 0.20f);
            case INFO -> theme.semantics().infoSurface();
        };
    }

    private static int resolveBadgeInk(UiTheme theme, Badge.Tone tone) {
        return switch (tone) {
            case NEUTRAL -> theme.muted();
            case ACCENT -> theme.isLight() ? theme.primaryBorder() : theme.primaryHighlight();
            case SUCCESS -> theme.semantics().success();
            case WARNING -> theme.semantics().warning();
            case CRITICAL -> theme.semantics().critical();
            case INFO -> theme.semantics().info();
        };
    }
}
