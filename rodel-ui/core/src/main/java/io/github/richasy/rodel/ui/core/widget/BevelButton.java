package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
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

/**
 * RMCL shallow micro-bevel button supporting Standard, Accent (3D green primary),
 * icon-only utility buttons, and side-panel rows with trailing chevron arrows.
 */
public final class BevelButton extends AbstractButtonNode<BevelButton> {
    public enum Role {
        STANDARD,
        ACCENT,
        SUBTLE,
        CRITICAL,
        SUBTLE_CRITICAL
    }

    private Role role = Role.STANDARD;
    private @Nullable IconId leadingIcon;
    private @Nullable IconId trailingIcon;
    private boolean iconOnly;
    private boolean alignLeft;
    private boolean flat;
    private boolean frosted;
    private float fontSize = 15f;
    private float iconSize = 18f;
    private float horizontalPadding = 16f;
    private @Nullable Float cornerRadiusOverride;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.SNAPPY);

    public BevelButton(String label) {
        super(label);
    }

    public BevelButton role(Role role) {
        this.role = role != null ? role : Role.STANDARD;
        return this;
    }

    public BevelButton accent() {
        return role(Role.ACCENT);
    }

    public BevelButton subtle() {
        return role(Role.SUBTLE);
    }

    public BevelButton critical() {
        return role(Role.CRITICAL);
    }

    /**
     * Ghost/subtle destructive button styling: calm transparent resting surface with a semantic
     * {@code critical} red glyph/label that acquires a soft critical wash and border on hover.
     */
    public BevelButton subtleCritical() {
        return role(Role.SUBTLE_CRITICAL);
    }

    public BevelButton flat(boolean flat) {
        this.flat = flat;
        return this;
    }

    public boolean isFrosted() {
        return frosted;
    }

    public BevelButton frosted(boolean frosted) {
        this.frosted = frosted;
        return this;
    }

    public BevelButton cornerRadius(float radius) {
        this.cornerRadiusOverride = radius;
        return this;
    }

    public BevelButton leadingIcon(@Nullable IconId icon) {
        this.leadingIcon = icon;
        markLayoutDirty();
        return this;
    }

    public BevelButton trailingIcon(@Nullable IconId icon) {
        this.trailingIcon = icon;
        markLayoutDirty();
        return this;
    }

    public BevelButton iconOnly(boolean iconOnly) {
        this.iconOnly = iconOnly;
        markLayoutDirty();
        return this;
    }

    public BevelButton alignLeft(boolean alignLeft) {
        this.alignLeft = alignLeft;
        return this;
    }

    public BevelButton fontSize(float fontSize) {
        this.fontSize = fontSize;
        markLayoutDirty();
        return this;
    }

    public BevelButton iconSize(float iconSize) {
        this.iconSize = iconSize;
        markLayoutDirty();
        return this;
    }

    public BevelButton horizontalPadding(float horizontalPadding) {
        this.horizontalPadding = horizontalPadding;
        markLayoutDirty();
        return this;
    }

    @Override
    public Size2f measureIntrinsic(
        Size2f knownDimensions,
        LayoutConstraint constraint,
        TextMeasurer measurer
    ) {
        float w;
        if (knownDimensions.hasWidth()) {
            w = knownDimensions.width();
        } else if (iconOnly) {
            w = Math.max(36f, iconSize + 24f);
        } else {
            float textW = measurer.measureWidth(label, FontRole.UI_SEMIBOLD, fontSize);
            float contentW = (float) Math.ceil(textW) + 2f
                + (leadingIcon != null ? iconSize + 10f : 0f)
                + (trailingIcon != null ? 14f + 10f : 0f);
            w = contentW + horizontalPadding * 2f;
        }
        float h = knownDimensions.hasHeight()
            ? knownDimensions.height()
            : Math.max(40f, fontSize + 24f);
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        pressAnim.setTarget(enabled && isPressed() ? 1f : 0f);
        boolean changed = hoverAnim.advance(deltaSeconds, instant);
        changed |= pressAnim.advance(deltaSeconds, instant);
        if (changed) {
            markVisualDirty();
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        boolean isAccent = enabled && role == Role.ACCENT;
        boolean isCritical = enabled && role == Role.CRITICAL;
        boolean isSubtleCritical = role == Role.SUBTLE_CRITICAL;
        boolean isSubtle = role == Role.SUBTLE;
        boolean down = enabled && isPressed();
        float hT = hoverAnim.value();
        float pT = pressAnim.value();
        float radius = theme.isHighContrast() ? 0f
            : (cornerRadiusOverride != null ? cornerRadiusOverride : theme.cornerRadius());

        // Outer subtle shadow matching RMCL control depth (omitted on flat chips and subtle ghost controls until hovered).
        if (!flat && !theme.isHighContrast() && enabled && ((!isSubtle && !isSubtleCritical) || hT > 0.08f)) {
            float shadowY = down ? 1f : 3f;
            float shadowBlur = down ? 2f : ((isAccent || isCritical) ? 7f : 4f);
            int shadowCol = (isSubtle || isSubtleCritical) ? ColorUtil.withAlpha(theme.shadow(), hT * 0.65f) : theme.shadow();
            canvas.shadow(bounds(), radius, shadowBlur, 0f, 0f, shadowY, shadowCol, false, false);
        }

        int fillTop;
        int fillBottom;
        int borderColor;
        int highlight;
        int shadowColor;
        int glint;
        int ink;
        BevelStyle bevel;

        if (theme.isHighContrast()) {
            fillTop = isAccent ? theme.primary() : (isHovered() ? theme.surfaceHover() : theme.surface());
            fillBottom = fillTop;
            borderColor = (isCritical || (isSubtleCritical && enabled && (isHovered() || down)))
                ? theme.semantics().critical()
                : ((isHovered() || down) ? theme.focus() : theme.edge());
            highlight = 0;
            shadowColor = 0;
            glint = 0;
            ink = !enabled
                ? theme.quiet()
                : (isAccent ? theme.primaryInk() : ((isCritical || isSubtleCritical) ? theme.semantics().critical() : theme.ink()));
            bevel = BevelStyle.FLAT;
        } else if (!enabled) {
            fillTop = (isSubtle || isSubtleCritical) ? 0 : ColorUtil.withAlpha(theme.surfaceDisabled(), theme.isLight() ? 0.72f : 0.68f);
            fillBottom = fillTop;
            borderColor = (isSubtle || isSubtleCritical)
                ? 0
                : ColorUtil.withAlpha(theme.semantics().inputBorder(), theme.isLight() ? 0.90f : 0.85f);
            highlight = 0;
            shadowColor = 0;
            glint = 0;
            ink = isSubtleCritical
                ? ColorUtil.withAlpha(theme.semantics().critical(), 0.36f)
                : ColorUtil.withAlpha(theme.ink(), 0.38f);
            bevel = BevelStyle.FLAT;
        } else if (isCritical) {
            int base = ColorUtil.lerp(theme.semantics().critical(), theme.semantics().criticalHover(), hT);
            int active = ColorUtil.lerp(base, theme.surfacePressed(), pT * 0.45f);
            fillTop = active;
            fillBottom = active;
            borderColor = theme.semantics().criticalHover();
            highlight = flat ? 0 : (down ? theme.insetShadow() : ColorUtil.withAlpha(theme.bevelHighlight(), 0.7f));
            shadowColor = flat ? 0 : (down ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.5f) : theme.bevelShadow());
            glint = (down || flat) ? 0 : ColorUtil.withAlpha(theme.glint(), 0.7f);
            ink = theme.primaryInk();
            bevel = flat ? BevelStyle.FLAT : (down ? BevelStyle.INSET : BevelStyle.RAISED);
        } else if (isSubtleCritical) {
            int crit = theme.semantics().critical();
            int critHover = theme.semantics().criticalHover();
            float washAlpha = hT * (theme.isLight() ? 0.13f : 0.18f) + pT * (theme.isLight() ? 0.10f : 0.12f);
            int activeFill = ColorUtil.withAlpha(crit, Math.min(0.32f, washAlpha));
            fillTop = activeFill;
            fillBottom = activeFill;
            borderColor = ColorUtil.withAlpha(crit, Math.max(hT * 0.62f, pT * 0.82f));
            highlight = 0;
            shadowColor = 0;
            glint = 0;
            ink = ColorUtil.lerp(crit, critHover, Math.max(hT, pT));
            bevel = BevelStyle.FLAT;
        } else if (isAccent) {
            int base = ColorUtil.lerp(theme.primary(), theme.primaryHover(), hT);
            int active = ColorUtil.lerp(base, theme.primaryPressed(), pT);
            fillTop = (down || flat) ? active : ColorUtil.lerp(active, theme.primaryHighlight(), 0.10f);
            fillBottom = (down || flat) ? active : ColorUtil.lerp(active, theme.primaryShadow(), 0.08f);
            borderColor = flat ? ColorUtil.withAlpha(theme.primaryBorder(), 0.65f) : theme.primaryBorder();
            highlight = flat ? 0 : (down ? ColorUtil.withAlpha(theme.primaryShadow(), 0.45f) : ColorUtil.withAlpha(theme.primaryHighlight(), 0.85f));
            shadowColor = flat ? 0 : (down ? ColorUtil.withAlpha(theme.primaryHighlight(), 0.45f) : ColorUtil.withAlpha(theme.primaryShadow(), 0.34f));
            glint = (down || flat) ? 0 : ColorUtil.withAlpha(theme.primaryHighlight(), 0.78f);
            ink = theme.primaryInk();
            bevel = flat ? BevelStyle.FLAT : (down ? BevelStyle.ACCENT_INSET : BevelStyle.ACCENT_RAISED);
        } else if (isSubtle) {
            int restFill = ColorUtil.withAlpha(theme.surface(), 0.0f);
            int hoverFill = ColorUtil.withAlpha(theme.surfaceHover(), 0.78f);
            int activeFill = ColorUtil.lerp(ColorUtil.lerp(restFill, hoverFill, hT), theme.surfacePressed(), pT);
            fillTop = activeFill;
            fillBottom = activeFill;
            borderColor = ColorUtil.withAlpha(theme.buttonEdge(), Math.max(hT * 0.85f, pT));
            highlight = flat ? 0 : (down ? theme.insetShadow() : ColorUtil.withAlpha(theme.bevelHighlight(), hT * 0.6f));
            shadowColor = flat ? 0 : (down ? theme.bevelHighlight() : ColorUtil.withAlpha(theme.bevelShadow(), hT * 0.5f));
            glint = 0;
            ink = down ? theme.pressedInk() : theme.ink();
            bevel = flat ? BevelStyle.FLAT : (down ? BevelStyle.INSET : (hT > 0.1f ? BevelStyle.RAISED : BevelStyle.FLAT));
        } else {
            int restTop = ColorUtil.lerp(theme.surfaceTopSheen(), theme.surfaceHover(), hT);
            int restBot = ColorUtil.lerp(theme.surfaceBottomSheen(), theme.surfaceHover(), hT);
            fillTop = ColorUtil.lerp(restTop, theme.surfacePressed(), pT);
            fillBottom = ColorUtil.lerp(restBot, theme.surfacePressed(), pT);
            borderColor = theme.buttonEdge();
            highlight = flat ? 0 : (down ? theme.insetShadow() : theme.bevelHighlight());
            shadowColor = flat ? 0 : (down ? theme.bevelHighlight() : theme.bevelShadow());
            glint = (down || flat) ? 0 : theme.glint();
            ink = down ? theme.pressedInk() : theme.ink();
            bevel = flat ? BevelStyle.FLAT : (down ? BevelStyle.INSET : BevelStyle.RAISED);
        }

        float borderWidth = 1f;
        boolean useFrostedGlass = frosted
            && !theme.isHighContrast()
            && theme.acrylicBlurRadius() > 0f
            && !isSubtle
            && !isSubtleCritical
            && (!enabled || role == Role.STANDARD);
        if (useFrostedGlass) {
            int glassBase = !enabled
                ? theme.semantics().inputSurface()
                : fillTop;
            int glassTint = ColorUtil.withAlpha(glassBase, theme.isLight() ? 0.76f : 0.66f);
            canvas.acrylic(bounds(), radius, glassTint, theme.acrylicBlurRadius());
            if ((borderColor >>> 24) > 0) {
                canvas.surface(bounds(), radius, 0, 0, borderWidth, borderColor, BevelStyle.FLAT, 0, 0, 0);
            }
        } else if ((fillTop >>> 24) > 0 || (borderColor >>> 24) > 0) {
            canvas.surface(
                bounds(),
                radius,
                fillTop,
                fillBottom,
                borderWidth,
                borderColor,
                bevel,
                highlight,
                shadowColor,
                glint
            );
        }

        float pressShiftY = (down && !theme.isHighContrast()) ? 1f : 0f;
        boolean textTruncated = false;
        FontRole textRole = FontRole.UI_SEMIBOLD;

        if (iconOnly) {
            if (leadingIcon != null) {
                float drawSize = Math.min(iconSize, Math.min(bounds().width(), bounds().height()) - 12f);
                float ix = bounds().x() + (bounds().width() - drawSize) * 0.5f;
                float iy = bounds().y() + (bounds().height() - drawSize) * 0.5f + pressShiftY;
                canvas.icon(leadingIcon, ix, iy, drawSize, ink, false);
            }
        } else {
            float innerLeft = bounds().x() + horizontalPadding;
            float innerRight = bounds().right() - horizontalPadding;
            float innerWidth = Math.max(0f, innerRight - innerLeft);
            float textWidth = ctx.textMeasurer().measureWidth(label, textRole, fontSize);
            float lineH = ctx.textMeasurer().lineHeight(textRole, fontSize);
            float centerY = bounds().y() + bounds().height() * 0.5f + pressShiftY;

            if (alignLeft) {
                float cursorX = innerLeft;
                if (leadingIcon != null) {
                    canvas.icon(leadingIcon, cursorX, centerY - iconSize * 0.5f, iconSize, ink, false);
                    cursorX += iconSize + 11f;
                }
                float trailingReserve = trailingIcon != null ? 14f + 8f : 0f;
                float availableTextW = Math.max(0f, innerRight - trailingReserve - cursorX);
                textTruncated = textWidth > availableTextW + 0.5f;
                canvas.text(
                    label,
                    cursorX,
                    centerY - lineH * 0.5f,
                    availableTextW,
                    textRole,
                    fontSize,
                    ink,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                if (trailingIcon != null) {
                    float arrowSize = 14f;
                    float arrowNudge = theme.isHighContrast() ? 0f : hoverAnim.value() * 3f;
                    int arrowColor = ColorUtil.withAlpha(ink, 0.55f + hoverAnim.value() * 0.35f);
                    canvas.icon(trailingIcon, innerRight - arrowSize + arrowNudge, centerY - arrowSize * 0.5f, arrowSize, arrowColor, false);
                }
            } else {
                float iconReserve = leadingIcon != null ? iconSize + 10f : 0f;
                float totalW = Math.min(innerWidth, iconReserve + textWidth);
                float startX = innerLeft + (innerWidth - totalW) * 0.5f;
                if (leadingIcon != null) {
                    canvas.icon(leadingIcon, startX, centerY - iconSize * 0.5f, iconSize, ink, false);
                    startX += iconReserve;
                }
                float availableTextW = Math.max(0f, innerRight - startX);
                textTruncated = textWidth > availableTextW + 0.5f;
                canvas.text(
                    label,
                    startX,
                    centerY - lineH * 0.5f,
                    availableTextW,
                    textRole,
                    fontSize,
                    ink,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }
        }

        // Keyboard focus ring appears strictly in KEYBOARD input mode (RMCL discipline).
        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 3f);
        }

        // Tooltip discipline: icon-only buttons, explicit disabled/custom tooltips, or actually truncated labels.
        boolean showAnchor = isHovered() || (isFocused() && ctx.focusVisible());
        if (showAnchor) {
            Rect tipAnchor = transformedBounds();
            if (tooltip != null && !tooltip.isBlank() && (iconOnly || !enabled)) {
                ctx.requestTooltip(new TooltipRequest(tooltip, tipAnchor));
            } else if (iconOnly && !label.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(label, tipAnchor));
            } else if (textTruncated && !label.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(label, tipAnchor));
            }
        }
    }
}
