package io.github.richasy.rodel.ui.core.widget;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * RMCL shallow micro-bevel button supporting Standard, Accent (3D green primary),
 * icon-only utility buttons, and side-panel rows with trailing chevron arrows.
 */
public final class BevelButton extends UiNode<BevelButton> {
    public enum Role {
        STANDARD,
        ACCENT,
        SUBTLE
    }

    private String label = "";
    private Role role = Role.STANDARD;
    private IconId leadingIcon;
    private IconId trailingIcon;
    private boolean iconOnly;
    private boolean alignLeft;
    private boolean enabled = true;
    private float fontSize = 15f;
    private float iconSize = 18f;
    private float horizontalPadding = 16f;
    private Float cornerRadiusOverride;
    private String tooltip;
    private Runnable onClick;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.SNAPPY);
    private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public BevelButton(String label) {
        this.label = label != null ? label : "";
    }

    public String label() {
        return label;
    }

    public BevelButton label(String label) {
        String next = label != null ? label : "";
        if (!next.equals(this.label)) {
            this.label = next;
            markLayoutDirty();
        }
        return this;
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

    public BevelButton cornerRadius(float radius) {
        this.cornerRadiusOverride = radius;
        return this;
    }

    public BevelButton leadingIcon(IconId icon) {
        this.leadingIcon = icon;
        markLayoutDirty();
        return this;
    }

    public BevelButton trailingIcon(IconId icon) {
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

    public boolean isEnabled() {
        return enabled;
    }

    public BevelButton enabled(boolean enabled) {
        this.enabled = enabled;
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

    public BevelButton tooltip(String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public BevelButton onClick(Runnable onClick) {
        this.onClick = onClick;
        return this;
    }

    public void triggerClick() {
        if (enabled && onClick != null) {
            onClick.run();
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
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public FloatSize measureIntrinsic(
        FloatSize knownDimensions,
        TaffySize<AvailableSpace> availableSpace,
        TextMeasurer measurer
    ) {
        float w;
        if (!Float.isNaN(knownDimensions.width)) {
            w = knownDimensions.width;
        } else if (iconOnly) {
            w = Math.max(36f, iconSize + 24f);
        } else {
            float textW = measurer.measureWidth(label, FontRole.UI_BOLD, fontSize);
            float contentW = textW
                + (leadingIcon != null ? iconSize + 10f : 0f)
                + (trailingIcon != null ? 14f + 10f : 0f);
            w = contentW + horizontalPadding * 2f;
        }
        float h = !Float.isNaN(knownDimensions.height)
            ? knownDimensions.height
            : Math.max(40f, fontSize + 24f);
        return new FloatSize(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        pressAnim.setTarget(enabled && isPressed() ? 1f : 0f);
        hoverAnim.advance(deltaSeconds, instant);
        pressAnim.advance(deltaSeconds, instant);
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        return enabled && button == 0;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (enabled && button == 0 && inside) {
            triggerClick();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (enabled && (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE)) {
            triggerClick();
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        boolean isAccent = enabled && role == Role.ACCENT;
        boolean isSubtle = role == Role.SUBTLE;
        boolean down = enabled && isPressed();
        float hT = hoverAnim.value();
        float pT = pressAnim.value();
        float radius = theme.isHighContrast() ? 0f
            : (cornerRadiusOverride != null ? cornerRadiusOverride : theme.cornerRadius());

        // Outer subtle shadow matching RMCL control depth (omitted on subtle ghost controls until hovered).
        if (!theme.isHighContrast() && enabled && (!isSubtle || hT > 0.08f)) {
            float shadowY = down ? 1f : 3f;
            float shadowBlur = down ? 2f : (isAccent ? 8f : 4f);
            int shadowCol = isSubtle ? ColorUtil.withAlpha(theme.shadow(), hT * 0.65f) : theme.shadow();
            canvas.shadow(bounds(), radius, shadowBlur, 0f, 0f, shadowY, shadowCol, false, true);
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
            borderColor = (isHovered() || down) ? theme.focus() : theme.edge();
            highlight = 0;
            shadowColor = 0;
            glint = 0;
            ink = !enabled ? theme.quiet() : (isAccent ? theme.primaryInk() : theme.ink());
            bevel = BevelStyle.FLAT;
        } else if (!enabled) {
            fillTop = isSubtle ? 0 : theme.surfaceDisabled();
            fillBottom = fillTop;
            borderColor = isSubtle ? 0 : theme.buttonEdge();
            highlight = 0;
            shadowColor = 0;
            glint = 0;
            ink = theme.muted();
            bevel = BevelStyle.FLAT;
        } else if (isAccent) {
            int base = ColorUtil.lerp(theme.primary(), theme.primaryHover(), hT);
            int active = ColorUtil.lerp(base, theme.primaryPressed(), pT);
            fillTop = down ? active : ColorUtil.lerp(active, 0xFFFFFFFF, 0.08f);
            fillBottom = down ? active : ColorUtil.lerp(active, 0xFF000000, 0.07f);
            borderColor = theme.primaryBorder();
            highlight = down ? theme.primaryShadow() : theme.primaryHighlight();
            shadowColor = down ? theme.primaryHighlight() : theme.primaryShadow();
            glint = down ? 0 : ColorUtil.withAlpha(theme.primaryHighlight(), 0.9f);
            ink = theme.primaryInk();
            bevel = down ? BevelStyle.ACCENT_INSET : BevelStyle.ACCENT_RAISED;
        } else if (isSubtle) {
            int restFill = ColorUtil.withAlpha(theme.surface(), 0.0f);
            int hoverFill = ColorUtil.withAlpha(theme.surfaceHover(), 0.78f);
            int activeFill = ColorUtil.lerp(ColorUtil.lerp(restFill, hoverFill, hT), theme.surfacePressed(), pT);
            fillTop = activeFill;
            fillBottom = activeFill;
            borderColor = ColorUtil.withAlpha(theme.buttonEdge(), Math.max(hT * 0.85f, pT));
            highlight = down ? theme.insetShadow() : ColorUtil.withAlpha(theme.bevelHighlight(), hT * 0.6f);
            shadowColor = down ? theme.bevelHighlight() : ColorUtil.withAlpha(theme.bevelShadow(), hT * 0.5f);
            glint = 0;
            ink = down ? theme.pressedInk() : theme.ink();
            bevel = down ? BevelStyle.INSET : (hT > 0.1f ? BevelStyle.RAISED : BevelStyle.FLAT);
        } else {
            int restTop = ColorUtil.lerp(theme.surfaceTopSheen(), theme.surfaceHover(), hT);
            int restBot = ColorUtil.lerp(theme.surfaceBottomSheen(), theme.surfaceHover(), hT);
            fillTop = ColorUtil.lerp(restTop, theme.surfacePressed(), pT);
            fillBottom = ColorUtil.lerp(restBot, theme.surfacePressed(), pT);
            borderColor = theme.buttonEdge();
            highlight = down ? theme.insetShadow() : theme.bevelHighlight();
            shadowColor = down ? theme.bevelHighlight() : theme.bevelShadow();
            glint = down ? 0 : theme.glint();
            ink = down ? theme.pressedInk() : theme.ink();
            bevel = down ? BevelStyle.INSET : BevelStyle.RAISED;
        }

        float borderWidth = (isAccent && !theme.isHighContrast()) ? 2f : 1f;
        if ((fillTop >>> 24) > 0 || (borderColor >>> 24) > 0) {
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
        FontRole textRole = isAccent ? FontRole.UI_BOLD : FontRole.UI_SEMIBOLD;

        if (iconOnly) {
            if (leadingIcon != null) {
                float drawSize = Math.min(iconSize, Math.min(bounds().width(), bounds().height()) - 12f);
                float ix = bounds().x() + (bounds().width() - drawSize) * 0.5f;
                float iy = bounds().y() + (bounds().height() - drawSize) * 0.5f + pressShiftY;
                canvas.icon(leadingIcon, ix, iy, drawSize, ink);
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
                    canvas.icon(leadingIcon, cursorX, centerY - iconSize * 0.5f, iconSize, ink);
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
                    canvas.icon(trailingIcon, innerRight - arrowSize + arrowNudge, centerY - arrowSize * 0.5f, arrowSize, arrowColor);
                }
            } else {
                float iconReserve = leadingIcon != null ? iconSize + 10f : 0f;
                float totalW = Math.min(innerWidth, iconReserve + textWidth);
                float startX = innerLeft + (innerWidth - totalW) * 0.5f;
                if (leadingIcon != null) {
                    canvas.icon(leadingIcon, startX, centerY - iconSize * 0.5f, iconSize, ink);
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
            if (tooltip != null && !tooltip.isBlank() && (iconOnly || !enabled)) {
                ctx.requestTooltip(new TooltipRequest(tooltip, bounds()));
            } else if (iconOnly && !label.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(label, bounds()));
            } else if (textTruncated && !label.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(label, bounds()));
            }
        }
    }
}
