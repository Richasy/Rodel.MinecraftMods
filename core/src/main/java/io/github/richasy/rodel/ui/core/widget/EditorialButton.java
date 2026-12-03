package io.github.richasy.rodel.ui.core.widget;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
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

/**
 * Refined typography-first editorial button prioritizing proportion, optical icon-text alignment,
 * subtle matte surfaces, and restrained spring choreography over flashy visual clutter.
 */
public final class EditorialButton extends UiNode<EditorialButton> {
    public enum Variant {
        /** Crisp solid architectural primary anchor (warm ivory on dark, deep obsidian on light). */
        PRIMARY_SOLID,
        /** Restrained translucent frosted secondary button with crisp 1px hairline border. */
        MATTE_OUTLINE,
        /** Frameless horizontal typographic nav item with animated center-out bottom hairline on hover. */
        TYPO_HORIZONTAL,
        /** Frameless vertical Swiss-editorial nav item with animated left 3px bar and gentle right slide. */
        TYPO_VERTICAL,
        /** Clean frameless minimal icon utility control with top-stratum tooltip. */
        MINIMAL_ICON
    }

    private String label;
    private String metaRight = "";
    private Variant variant = Variant.TYPO_HORIZONTAL;
    private IconId icon;
    private boolean enabled = true;
    private float fontSize = 15f;
    private float iconSize = 16f;
    private float cornerRadius = 2f;
    private String tooltip;
    private Runnable onClick;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.SNAPPY);
    private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public EditorialButton(String label) {
        this.label = label != null ? label : "";
    }

    public EditorialButton label(String label) {
        this.label = label != null ? label : "";
        markLayoutDirty();
        return this;
    }

    public EditorialButton metaRight(String meta) {
        this.metaRight = meta != null ? meta : "";
        return this;
    }

    public EditorialButton variant(Variant variant) {
        this.variant = variant != null ? variant : Variant.TYPO_HORIZONTAL;
        return this;
    }

    public EditorialButton icon(IconId icon) {
        this.icon = icon;
        markLayoutDirty();
        return this;
    }

    public EditorialButton enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public EditorialButton fontSize(float size) {
        this.fontSize = size;
        markLayoutDirty();
        return this;
    }

    public EditorialButton iconSize(float size) {
        this.iconSize = size;
        markLayoutDirty();
        return this;
    }

    public EditorialButton cornerRadius(float radius) {
        this.cornerRadius = radius;
        return this;
    }

    public EditorialButton tooltip(String tip) {
        this.tooltip = tip;
        return this;
    }

    public EditorialButton onClick(Runnable onClick) {
        this.onClick = onClick;
        return this;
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
    public FloatSize measureIntrinsic(FloatSize known, TaffySize<AvailableSpace> avail, TextMeasurer measurer) {
        if (variant == Variant.MINIMAL_ICON) {
            float s = !Float.isNaN(known.width) ? known.width : 38f;
            return new FloatSize(s, !Float.isNaN(known.height) ? known.height : s);
        }
        FontRole role = variant == Variant.PRIMARY_SOLID ? FontRole.UI_BOLD : FontRole.UI_SEMIBOLD;
        float textW = measurer.measureWidth(label, role, fontSize);
        float iconW = icon != null ? iconSize + 9f : 0f;
        float padH = variant == Variant.TYPO_HORIZONTAL ? 14f : 22f;
        float w = !Float.isNaN(known.width) ? known.width : (textW + iconW + padH * 2f);
        float h = !Float.isNaN(known.height) ? known.height : Math.max(36f, fontSize + 20f);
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
        if (enabled && button == 0 && inside && onClick != null) {
            onClick.run();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (enabled && (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE)) {
            if (onClick != null) {
                onClick.run();
            }
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        boolean hc = theme.isHighContrast();
        float hT = hoverAnim.value();
        float pT = pressAnim.value();
        Rect r = bounds();

        if (hc) {
            renderHighContrast(canvas, ctx, r, theme);
            return;
        }

        switch (variant) {
            case PRIMARY_SOLID -> renderPrimarySolid(canvas, ctx, r, hT, pT);
            case MATTE_OUTLINE -> renderMatteOutline(canvas, ctx, r, hT, pT);
            case TYPO_HORIZONTAL -> renderTypoHorizontal(canvas, ctx, r, hT, pT);
            case TYPO_VERTICAL -> renderTypoVertical(canvas, ctx, r, hT, pT);
            case MINIMAL_ICON -> renderMinimalIcon(canvas, ctx, r, hT, pT);
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(r, 0xFFF2ECE0, 1.5f, 3f);
        }

        boolean showTip = isHovered() || (isFocused() && ctx.focusVisible());
        if (showTip && variant == Variant.MINIMAL_ICON && tooltip != null && !tooltip.isBlank()) {
            ctx.requestTooltip(new TooltipRequest(tooltip, r));
        }
    }

    private void renderPrimarySolid(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT) {
        // Refined warm architectural ivory block — unmistakable focal anchor without garish neon!
        canvas.shadow(r, cornerRadius, 10f + hT * 4f, 0f, 0f, 4f, 0x70000000, false, true);
        int fill = ColorUtil.lerp(0xFFF3F0EA, 0xFFFFFFFF, hT);
        if (pT > 0.02f) {
            fill = ColorUtil.lerp(fill, 0xFFD9D4CA, pT);
        }
        canvas.surface(r, cornerRadius, fill, fill, 1f, 0xFFFFFFFF, BevelStyle.FLAT, 0, 0, 0);

        int ink = 0xFF121518;
        float cy = r.y() + r.height() * 0.5f;
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, fontSize);

        if (!metaRight.isEmpty()) {
            // Left-aligned editorial primary bar with crisp right-aligned uppercase micro-label.
            float cx = r.x() + 20f;
            if (icon != null) {
                canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, ink);
                cx += iconSize + 10f;
            }
            canvas.text(label, cx, cy - lineH * 0.5f, r.width() - 120f, FontRole.UI_BOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
            float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 10.5f);
            float metaW = ctx.textMeasurer().measureWidth(metaRight, FontRole.UI_SEMIBOLD, 10.5f);
            canvas.text(metaRight, r.right() - 20f - metaW, cy - metaH * 0.5f, metaW + 4f, FontRole.UI_SEMIBOLD, 10.5f, 0x99121518, DrawCommand.TextAlign.LEFT, false);
        } else {
            drawCenteredIconAndText(canvas, ctx, r, cy, FontRole.UI_BOLD, ink, ink);
        }
    }

    private void renderMatteOutline(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT) {
        int bgTint = ColorUtil.lerp(0x8810161B, 0xB81E272E, hT);
        if (pT > 0.02f) {
            bgTint = ColorUtil.lerp(bgTint, 0xD40A0E12, pT);
        }
        canvas.acrylic(r, cornerRadius, bgTint, 18f);
        int border = ColorUtil.lerp(0x55F3EFE8, 0xCCF3EFE8, hT);
        canvas.surface(r, cornerRadius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        int ink = ColorUtil.lerp(0xFFECEAE4, 0xFFFFFFFF, hT);
        drawCenteredIconAndText(canvas, ctx, r, r.y() + r.height() * 0.5f, FontRole.UI_SEMIBOLD, ink, ink);
    }

    private void renderTypoHorizontal(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT) {
        // Pure typographic link — no box! Gentle translucent plate + expanding 2px bottom hairline on hover.
        if (hT > 0.02f) {
            int wash = ColorUtil.withAlpha(0xFFFFFFFF, hT * 0.09f);
            canvas.surface(r, cornerRadius, wash, wash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        int ink = ColorUtil.lerp(0xD8E8E6E0, 0xFFFFFFFF, hT);
        int iconCol = ColorUtil.lerp(0xB8DDDAD2, 0xFFFFFFFF, hT);
        drawCenteredIconAndText(canvas, ctx, r, r.y() + r.height() * 0.5f, FontRole.UI_SEMIBOLD, ink, iconCol);

        if (hT > 0.02f) {
            float barW = (r.width() - 16f) * hT;
            Rect underline = new Rect(r.x() + (r.width() - barW) * 0.5f, r.bottom() - 2f, barW, 2f);
            canvas.surface(underline, 0f, 0xFFF5F2EB, 0xFFF5F2EB, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    private void renderTypoVertical(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT) {
        // Swiss-editorial vertical typographic navigation: crisp 3px left bar + soft matte wash + gentle +5px slide.
        if (hT > 0.02f) {
            int wash = ColorUtil.withAlpha(0xFFFFFFFF, hT * 0.10f);
            canvas.surface(r, cornerRadius, wash, wash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            float barH = r.height() * (0.45f + hT * 0.35f);
            Rect indicator = new Rect(r.x(), r.y() + (r.height() - barH) * 0.5f, 3f, barH);
            canvas.surface(indicator, 0f, 0xFFF5F2EB, 0xFFF5F2EB, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        float slide = hT * 5f;
        float cx = r.x() + 18f + slide;
        float cy = r.y() + r.height() * 0.5f;
        int ink = ColorUtil.lerp(0xCCE6E4DE, 0xFFFFFFFF, hT);
        int iconCol = ColorUtil.lerp(0x99D8D5CE, 0xFFFFFFFF, hT);

        if (icon != null) {
            canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, iconCol);
            cx += iconSize + 12f;
        }
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
        canvas.text(label, cx, cy - lineH * 0.5f, r.right() - 90f - cx, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);

        if (!metaRight.isEmpty()) {
            float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 10.5f);
            float metaW = ctx.textMeasurer().measureWidth(metaRight, FontRole.UI_REGULAR, 10.5f);
            int metaCol = ColorUtil.lerp(0x88E5E2DA, 0xDDF4F1EA, hT);
            canvas.text(metaRight, r.right() - 16f - metaW, cy - metaH * 0.5f, metaW + 4f, FontRole.UI_REGULAR, 10.5f, metaCol, DrawCommand.TextAlign.LEFT, false);
        }
    }

    private void renderMinimalIcon(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT) {
        if (hT > 0.02f) {
            int wash = ColorUtil.withAlpha(0xFFFFFFFF, hT * 0.14f);
            canvas.surface(r, cornerRadius, wash, wash, 1f, ColorUtil.withAlpha(0xFFFFFFFF, hT * 0.35f), BevelStyle.FLAT, 0, 0, 0);
        }
        if (icon != null) {
            int icCol = ColorUtil.lerp(0xCCE6E4DE, 0xFFFFFFFF, hT);
            float s = Math.min(iconSize, r.width() - 14f);
            canvas.icon(icon, r.x() + (r.width() - s) * 0.5f, r.y() + (r.height() - s) * 0.5f, s, icCol);
        }
    }

    private void drawCenteredIconAndText(
        SceneCanvas canvas,
        UiContext ctx,
        Rect r,
        float cy,
        FontRole role,
        int textCol,
        int iconCol
    ) {
        float textW = ctx.textMeasurer().measureWidth(label, role, fontSize);
        float lineH = ctx.textMeasurer().lineHeight(role, fontSize);
        float gap = icon != null ? 9f : 0f;
        float totalW = (icon != null ? iconSize + gap : 0f) + textW;
        float availW = Math.max(0f, r.width() - 20f);
        float startX = r.x() + (r.width() - Math.min(availW, totalW)) * 0.5f;

        if (icon != null) {
            canvas.icon(icon, startX, cy - iconSize * 0.5f, iconSize, iconCol);
            startX += iconSize + gap;
        }
        float maxTextW = Math.max(0f, r.right() - 10f - startX);
        canvas.text(label, startX, cy - lineH * 0.5f, maxTextW, role, fontSize, textCol, DrawCommand.TextAlign.LEFT, true);
    }

    private void renderHighContrast(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
        boolean primary = variant == Variant.PRIMARY_SOLID;
        int fill = primary ? theme.primary() : (isHovered() ? theme.surfaceHover() : theme.surface());
        int ink = primary ? theme.primaryInk() : theme.ink();
        canvas.surface(r, 0f, fill, fill, 1.5f, isHovered() ? theme.focus() : theme.edge(), BevelStyle.FLAT, 0, 0, 0);
        if (variant == Variant.MINIMAL_ICON && icon != null) {
            float s = Math.min(iconSize, r.width() - 12f);
            canvas.icon(icon, r.x() + (r.width() - s) * 0.5f, r.y() + (r.height() - s) * 0.5f, s, ink);
        } else {
            drawCenteredIconAndText(canvas, ctx, r, r.y() + r.height() * 0.5f, FontRole.UI_BOLD, ink, ink);
        }
    }
}
