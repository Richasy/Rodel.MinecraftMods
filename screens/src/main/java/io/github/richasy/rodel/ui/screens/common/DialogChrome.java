package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Shared architectural dialog surfaces, hairline dividers, WinUI 3 ContentDialog half-width
 * single-button footer helpers, and full-row interactive navigation rows with strict 90-degree
 * geometry ({@code theme.cornerRadius() == 0f}).
 */
public final class DialogChrome {
    private DialogChrome() {}

    public static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    public static Box verticalHairline() {
        return Ui.box()
            .width(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    /**
     * Builds a dialog footer honoring the WinUI 3 {@code ContentDialog} equal 2-column grid
     * ({@code 1* | 10px | 1*}): a single button sits flush in the right half column, while two or
     * more buttons share equal columns across the full width.
     */
    public static Box dialogFooter(String id, List<UiNode<?>> buttons) {
        Box footer = Ui.row()
            .id(id)
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER);
        if (buttons.size() == 1) {
            footer.add(Ui.box().grow(1f).minWidth(0f));
        }
        for (UiNode<?> button : buttons) {
            footer.add(button);
        }
        return footer;
    }

    /**
     * Sharp architectural inset surface matching {@code FrostedDialogCard} geometry with strict
     * {@code theme.cornerRadius()} ({@code 0f}) and calm flat borders.
     */
    public static final class FlatInsetCard extends UiNode<FlatInsetCard> {
        private final boolean recessed;

        public FlatInsetCard() {
            this(false);
        }

        public FlatInsetCard(boolean recessed) {
            this.recessed = recessed;
            column();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            int fill;
            int border;
            if (recessed) {
                fill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.72f)
                    : ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.82f);
                border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.56f : 0.48f);
            } else {
                fill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.80f)
                    : ColorUtil.withAlpha(theme.surface(), 0.56f);
                border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.52f : 0.46f);
            }
            canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Full-row interactive architectural navigation/selection row for dialogs. The entire row bounds
     * act as the click and keyboard hit target while the trailing chevron/icon serves purely as a
     * subtle gliding affordance.
     */
    public static final class DialogNavRow extends UiNode<DialogNavRow> {
        private final @Nullable IconId leadingIcon;
        private String title;
        private @Nullable String subtitle;
        private @Nullable String valueText;
        private final @Nullable IconId trailingIcon;
        private boolean enabled;
        private boolean selected;
        private @Nullable String disabledTooltip;
        private final Runnable onClick;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
        private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.SNAPPY);

        public DialogNavRow(
            String id,
            @Nullable IconId leadingIcon,
            String title,
            @Nullable String subtitle,
            @Nullable IconId trailingIcon,
            boolean enabled,
            Runnable onClick
        ) {
            this.leadingIcon = leadingIcon;
            this.title = title != null ? title : "";
            this.subtitle = (subtitle != null && !subtitle.isBlank()) ? subtitle.strip() : null;
            this.trailingIcon = trailingIcon;
            this.enabled = enabled;
            this.onClick = onClick != null ? onClick : () -> {};
            id(id);
            widthPercent(1f);
            height(this.subtitle != null ? 56f : 46f);
            shrink(0f);
        }

        public DialogNavRow valueText(@Nullable String value) {
            this.valueText = (value != null && !value.isBlank()) ? value.strip() : null;
            return this;
        }

        public DialogNavRow title(String nextTitle) {
            this.title = nextTitle != null ? nextTitle : "";
            return this;
        }

        public DialogNavRow subtitle(@Nullable String nextSubtitle) {
            String clean = (nextSubtitle != null && !nextSubtitle.isBlank()) ? nextSubtitle.strip() : null;
            this.subtitle = clean;
            height(clean != null ? 56f : 46f);
            return this;
        }

        public DialogNavRow selected(boolean selected) {
            this.selected = selected;
            return this;
        }

        public DialogNavRow rowEnabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public DialogNavRow disabledTooltip(@Nullable String tip) {
            this.disabledTooltip = (tip != null && !tip.isBlank()) ? tip.strip() : null;
            return this;
        }

        public boolean isRowEnabled() {
            return enabled;
        }

        public boolean isRowSelected() {
            return selected;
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
            return enabled ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(enabled && (isHovered() || isFocused()) ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            pressAnim.setTarget(enabled && isPressed() ? 1f : 0f);
            pressAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return enabled && button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (enabled && button == 0 && inside) {
                onClick.run();
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (enabled && (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE)) {
                onClick.run();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float hT = hoverAnim.value();
            float pT = pressAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

            if (theme.isHighContrast()) {
                if (selected || (enabled && (isHovered() || isFocused()))) {
                    canvas.surface(r, 0f, theme.surfaceHover(), theme.surfaceHover(), 1.5f, theme.focus(), BevelStyle.FLAT, 0, 0, 0);
                }
            } else {
                if (selected) {
                    int selFill = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.09f : 0.14f);
                    canvas.surface(r, radius, selFill, selFill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
                if (enabled && (hT > 0.01f || pT > 0.01f)) {
                    int hoverFill = theme.isLight()
                        ? ColorUtil.withAlpha(theme.surfaceHover(), 0.78f * hT)
                        : ColorUtil.withAlpha(theme.surfaceHover(), 0.56f * hT);
                    int activeFill = theme.isLight()
                        ? ColorUtil.withAlpha(theme.surfacePressed(), 0.88f)
                        : ColorUtil.withAlpha(theme.surfacePressed(), 0.72f);
                    int fill = pT > 0.01f ? ColorUtil.lerp(hoverFill, activeFill, pT) : hoverFill;
                    canvas.surface(r, radius, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
                if (enabled && isWithinRevealRange(ctx, 74f)) {
                    int revealBorder = theme.isLight()
                        ? ColorUtil.withAlpha(theme.primary(), 0.42f)
                        : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), 0.56f);
                    int revealFill = theme.isLight()
                        ? ColorUtil.withAlpha(theme.primary(), hT * 0.055f)
                        : ColorUtil.withAlpha(theme.semantics().editorialWash(), hT * 0.10f);
                    canvas.reveal(r, radius, toLocalPointerX(ctx), toLocalPointerY(ctx), 74f, 120f, 1.0f, revealBorder, revealFill, 0f);
                }
            }

            float barAlpha = selected ? 1f : hT;
            if (barAlpha > 0.02f) {
                float barH = Math.max(18f, r.height() * 0.56f);
                Rect indicator = new Rect(r.x(), r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int barCol = theme.isHighContrast()
                    ? theme.focus()
                    : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), barAlpha);
                canvas.surface(indicator, 0f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float cy = r.y() + r.height() * 0.5f + (pT > 0.35f ? 0.5f : 0f);
            float leftX = r.x() + 16f;
            float rightX = r.right() - 16f;
            TextMeasurer measurer = ctx.textMeasurer();

            float textLeft = leftX;
            if (leadingIcon != null) {
                float icoSize = 16f;
                int icoColor;
                if (!enabled) {
                    icoColor = ColorUtil.withAlpha(theme.muted(), 0.45f);
                } else if (selected) {
                    icoColor = theme.primary();
                } else {
                    icoColor = ColorUtil.lerp(theme.muted(), theme.ink(), hT);
                }
                canvas.icon(leadingIcon, leftX, cy - icoSize * 0.5f, icoSize, icoColor, false);
                textLeft += icoSize + 12f;
            }

            float trailSpace = 0f;
            if (trailingIcon != null) {
                float trailSize = 13.5f;
                float trailGlide = enabled ? hT * 2.5f : 0f;
                int trailRest = ColorUtil.withAlpha(theme.muted(), enabled ? (theme.isLight() ? 0.72f : 0.68f) : 0.35f);
                int trailCol = enabled ? ColorUtil.lerp(trailRest, theme.ink(), hT) : trailRest;
                canvas.icon(trailingIcon, rightX - trailSize + trailGlide, cy - trailSize * 0.5f, trailSize, trailCol, false);
                trailSpace += trailSize + 10f;
            }

            if (valueText != null) {
                float valFont = 12.5f;
                float valW = Math.min(180f, measurer.measureWidth(valueText, FontRole.UI_SEMIBOLD, valFont) + 2f);
                float valLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, valFont);
                int valCol = !enabled
                    ? ColorUtil.withAlpha(theme.muted(), 0.45f)
                    : (selected ? theme.primary() : theme.muted());
                canvas.text(
                    valueText,
                    rightX - trailSpace - valW,
                    cy - valLineH * 0.5f,
                    valW,
                    FontRole.UI_SEMIBOLD,
                    valFont,
                    valCol,
                    DrawCommand.TextAlign.RIGHT,
                    true
                );
                trailSpace += valW + 12f;
            }

            float textMaxW = Math.max(40f, (rightX - trailSpace) - textLeft);
            float titleFont = 13.5f;
            float titleLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, titleFont);
            int titleColor = !enabled
                ? ColorUtil.withAlpha(theme.ink(), 0.42f)
                : (selected ? theme.primary() : theme.ink());

            boolean truncated = measurer.measureWidth(title, FontRole.UI_SEMIBOLD, titleFont) > textMaxW + 0.5f;
            if (subtitle == null) {
                canvas.text(
                    title,
                    textLeft,
                    cy - titleLineH * 0.5f,
                    textMaxW,
                    FontRole.UI_SEMIBOLD,
                    titleFont,
                    titleColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            } else {
                float subFont = 11.5f;
                float subLineH = measurer.lineHeight(FontRole.UI_REGULAR, subFont);
                float stackH = titleLineH + 2f + subLineH;
                float topY = cy - stackH * 0.5f;
                int subColor = !enabled ? ColorUtil.withAlpha(theme.muted(), 0.68f) : theme.muted();
                canvas.text(
                    title,
                    textLeft,
                    topY,
                    textMaxW,
                    FontRole.UI_SEMIBOLD,
                    titleFont,
                    titleColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                canvas.text(
                    subtitle,
                    textLeft,
                    topY + titleLineH + 2f,
                    textMaxW,
                    FontRole.UI_REGULAR,
                    subFont,
                    subColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                if (measurer.measureWidth(subtitle, FontRole.UI_REGULAR, subFont) > textMaxW + 0.5f) {
                    truncated = true;
                }
            }

            if (isHovered()) {
                if (!enabled && disabledTooltip != null) {
                    ctx.requestTooltip(new TooltipRequest(disabledTooltip, transformedBounds()));
                } else if (truncated) {
                    String tip = subtitle != null ? title + " · " + subtitle : title;
                    ctx.requestTooltip(new TooltipRequest(tip, transformedBounds()));
                }
            }
        }
    }
}
