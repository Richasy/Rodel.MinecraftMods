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
    private float cornerRadius = 4f;
    private boolean selected;
    private boolean critical;
    private String tooltip;
    private Runnable onClick;

    // Fast, crisp per-item spring for silky hover background + text animation (zero cross-item rolling lag!).
    private static final SpringSpec CRISP_HOVER = new SpringSpec(520f, 0.96f, 0.002f);
    private final SpringMotion hoverAnim = new SpringMotion(0f, CRISP_HOVER);
    private final SpringMotion selectAnim = new SpringMotion(0f, SpringSpec.SNAPPY);
    private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private float sheenProgress = 1f;
    private boolean wasHovered;

    public EditorialButton(String label) {
        this.label = label != null ? label : "";
    }

    public EditorialButton selected(boolean selected) {
        this.selected = selected;
        return this;
    }

    public EditorialButton critical(boolean critical) {
        this.critical = critical;
        return this;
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
        boolean activeHover = enabled && (isHovered() || isFocused());
        if (activeHover && !wasHovered && !instant) {
            sheenProgress = 0f;
        }
        wasHovered = activeHover;
        if (!instant && sheenProgress < 1f) {
            sheenProgress = Math.min(1f, sheenProgress + Math.max(0.001f, deltaSeconds) * 2.6f);
        } else if (instant) {
            sheenProgress = 1f;
        }

        hoverAnim.setTarget(activeHover ? 1f : 0f);
        selectAnim.setTarget(selected ? 1f : 0f);
        pressAnim.setTarget(enabled && isPressed() ? 1f : 0f);
        hoverAnim.advance(deltaSeconds, instant);
        selectAnim.advance(deltaSeconds, instant);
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
            case PRIMARY_SOLID -> renderPrimarySolid(canvas, ctx, r, hT, pT, theme.isLight());
            case MATTE_OUTLINE -> renderMatteOutline(canvas, ctx, r, hT, pT, theme.isLight());
            case TYPO_HORIZONTAL -> renderTypoHorizontal(canvas, ctx, r, hT, pT, theme.isLight());
            case TYPO_VERTICAL -> renderTypoVertical(canvas, ctx, r, hT, pT, theme.isLight());
            case MINIMAL_ICON -> renderMinimalIcon(canvas, ctx, r, hT, pT, theme.isLight());
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(r, theme.isLight() ? 0xFF141B22 : 0xFFF2ECE0, 1.5f, 3f);
        }

        boolean showTip = isHovered() || (isFocused() && ctx.focusVisible());
        if (showTip && variant == Variant.MINIMAL_ICON && tooltip != null && !tooltip.isBlank()) {
            ctx.requestTooltip(new TooltipRequest(tooltip, r));
        }
    }

    private void renderPrimarySolid(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, boolean light) {
        // Authentic RMCL tactile bevel craftsmanship: crisp 90-degree architectural geometry (radius=0),
        // tight soft contact shadow, connected 4-sided raised/recessed bevel rim, and signature
        // crisp top-left L-shaped specular corner highlight ("左上角的高光直角")!
        boolean pressed = pT > 0.35f;
        float radius = 0f;

        canvas.shadow(r, radius, pressed ? 3f : 8f, 0f, 0f, pressed ? 1f : 2.5f,
            light ? 0x260A121C : 0x4E000000, false, false);

        int fillTop = light
            ? ColorUtil.lerp(0xFF1F2B38, 0xFF2B3A4B, hT)
            : ColorUtil.lerp(0xFFEBE6DC, 0xFFF7F4EE, hT);
        int fillBot = light
            ? ColorUtil.lerp(0xFF141C25, 0xFF1D2733, hT)
            : ColorUtil.lerp(0xFFDDD6C9, 0xFFEBE6DC, hT);
        if (pressed) {
            fillTop = light ? 0xFF0E141C : 0xFFD2CBBB;
            fillBot = light ? 0xFF151E29 : 0xFFDDD6C9;
        }
        int frameBorder = light
            ? ColorUtil.lerp(0xFF0A0F15, 0xFF394F68, hT)
            : ColorUtil.lerp(0xFF8E877A, 0xFFB8B0A0, hT);

        // Connected 4-sided raised/recessed bevel colors seamlessly integrated with the button face.
        int bevelHi = light
            ? (pressed ? 0xB806090D : ColorUtil.lerp(0x52FFFFFF, 0x80FFFFFF, hT))
            : (pressed ? 0x78554E45 : 0xFAFFFFFF);
        int bevelLo = light
            ? (pressed ? 0x38FFFFFF : 0xE005080C)
            : (pressed ? 0xB8FFFFFF : ColorUtil.lerp(0xCC999081, 0xB0999081, hT));

        canvas.surface(r, radius, fillTop, fillBot, 1f, frameBorder, BevelStyle.FLAT, 0, 0, 0);

        // Connected 4-sided structural bevel strips flush inside the 1px architectural frame.
        float ix0 = r.x() + 1f;
        float iy0 = r.y() + 1f;
        float iw = Math.max(0f, r.width() - 2f);
        float ih = Math.max(0f, r.height() - 2f);
        float topW = pressed ? 2.5f : 2.0f;
        float leftW = pressed ? 2.0f : 1.5f;
        float botW = pressed ? 1.5f : 3.5f;
        float rightW = pressed ? 1.5f : 2.0f;
        if (iw > 6f && ih > 6f) {
            canvas.surface(new Rect(ix0, iy0, iw, topW), 0f, bevelHi, bevelHi, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0, iy0, leftW, ih), 0f, ColorUtil.withAlpha(bevelHi, 0.72f), ColorUtil.withAlpha(bevelHi, 0.72f), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0, iy0 + ih - botW, iw, botW), 0f, bevelLo, bevelLo, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0 + iw - rightW, iy0, rightW, ih), 0f, ColorUtil.withAlpha(bevelLo, 0.78f), ColorUtil.withAlpha(bevelLo, 0.78f), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        // Signature RMCL top-left crisp specular L-corner highlight ("左上角的高光直角", hidden while pressed).
        if (enabled && !pressed && iw > 16f && ih > 16f) {
            int glint = light
                ? ColorUtil.lerp(0x88FFFFFF, 0xCCFFFFFF, hT)
                : 0xFFFFFFFF;
            float gx = r.x() + 5f;
            float gy = r.y() + 5f;
            canvas.surface(new Rect(gx, gy, 8f, 1.5f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(gx, gy, 1.5f, 8f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        // Subtle warm directional sheen sweeping across the CTA surface on hover enter.
        if (sheenProgress < 0.99f && hT > 0.05f && !pressed) {
            float sheenW = r.width() * 0.36f;
            float sheenX = r.x() - sheenW + (r.width() + sheenW * 2f) * sheenProgress;
            float sheenAlpha = (float) Math.sin(sheenProgress * Math.PI) * (light ? 0.14f : 0.24f);
            canvas.pushClip(r);
            Rect band = new Rect(sheenX, r.y(), sheenW, r.height());
            int midCol = ColorUtil.withAlpha(0xFFFFFFFF, sheenAlpha);
            canvas.shadeGradient(new Rect(band.x(), band.y(), band.width() * 0.5f, band.height()), 0x00FFFFFF, midCol, true);
            canvas.shadeGradient(new Rect(band.x() + band.width() * 0.5f, band.y(), band.width() * 0.5f, band.height()), midCol, 0x00FFFFFF, true);
            canvas.popClip();
        }

        int ink = light ? 0xFFF5F3EE : 0xFF14181D;
        int metaInk = light ? ColorUtil.lerp(0x99F5F3EE, 0xDDF5F3EE, hT) : ColorUtil.lerp(0x8814181D, 0xCC14181D, hT);
        // Subtle tactile press depth: content shifts +1px down inside the fixed frame when pressed!
        float pressContentShift = pressed ? 1.0f : -0.5f;
        float cy = r.y() + r.height() * 0.5f + pressContentShift;
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, fontSize);

        if (!metaRight.isEmpty()) {
            float cx = r.x() + 20f + hT * 2.5f;
            if (icon != null) {
                canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, ink);
                cx += iconSize + 10f;
            }
            canvas.text(label, cx, cy - lineH * 0.5f, r.width() - 124f, FontRole.UI_BOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
            float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 10.5f);
            float metaW = ctx.textMeasurer().measureWidth(metaRight, FontRole.UI_SEMIBOLD, 10.5f);
            canvas.text(metaRight, r.right() - 20f - hT * 2.5f - metaW, cy - metaH * 0.5f, metaW + 4f, FontRole.UI_SEMIBOLD, 10.5f, metaInk, DrawCommand.TextAlign.LEFT, false);
        } else {
            drawCenteredIconAndText(canvas, ctx, r, cy, FontRole.UI_BOLD, ink, ink);
        }
    }

    private void renderMatteOutline(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, boolean light) {
        boolean pressed = pT > 0.35f;
        float radius = 0f;
        int bgTint = light
            ? ColorUtil.lerp(0x99F4F6FA, 0xCCF9FBFD, hT)
            : ColorUtil.lerp(0x9010161D, 0xBE1C2530, hT);
        if (pressed) {
            bgTint = light ? 0xDDE2E7EE : 0xD80A0E14;
        }
        canvas.shadow(r, radius, pressed ? 3f : 7f, 0f, 0f, pressed ? 1f : 2f,
            light ? 0x1E0A121C : 0x44000000, false, false);
        canvas.acrylic(r, radius, bgTint, 18f);

        int border = light
            ? ColorUtil.lerp(0x4A141B22, 0xA8141B22, hT)
            : ColorUtil.lerp(0x58F3EFE8, 0xCCF3EFE8, hT);
        canvas.surface(r, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        // Connected 4-sided raised/recessed bevel + signature RMCL top-left specular L-corner glint!
        float ix0 = r.x() + 1f;
        float iy0 = r.y() + 1f;
        float iw = Math.max(0f, r.width() - 2f);
        float ih = Math.max(0f, r.height() - 2f);
        int bevHi = pressed ? (light ? 0x260A121C : 0x55000000) : (light ? 0x99FFFFFF : 0x38FFFFFF);
        int bevLo = pressed ? (light ? 0x44FFFFFF : 0x1EFFFFFF) : (light ? 0x2E0A121C : 0x78000000);
        if (iw > 6f && ih > 6f) {
            canvas.surface(new Rect(ix0, iy0, iw, 1.5f), 0f, bevHi, bevHi, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0, iy0, 1.5f, ih), 0f, ColorUtil.withAlpha(bevHi, 0.7f), ColorUtil.withAlpha(bevHi, 0.7f), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0, iy0 + ih - 3.0f, iw, 3.0f), 0f, bevLo, bevLo, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0 + iw - 2.0f, iy0, 2.0f, ih), 0f, ColorUtil.withAlpha(bevLo, 0.75f), ColorUtil.withAlpha(bevLo, 0.75f), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        if (enabled && !pressed && iw > 16f && ih > 16f) {
            int glint = light
                ? ColorUtil.lerp(0x88FFFFFF, 0xCCFFFFFF, hT)
                : ColorUtil.lerp(0x55FFFFFF, 0x99FFFFFF, hT);
            canvas.surface(new Rect(r.x() + 5f, r.y() + 5f, 7f, 1.5f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(r.x() + 5f, r.y() + 5f, 1.5f, 7f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        int ink = light
            ? ColorUtil.lerp(0xFF1C232B, 0xFF0A0E13, hT)
            : ColorUtil.lerp(0xFFECEAE4, 0xFFFFFFFF, hT);
        float cy = r.y() + r.height() * 0.5f + (pressed ? 1.0f : -0.5f);
        drawCenteredIconAndText(canvas, ctx, r, cy, FontRole.UI_SEMIBOLD, ink, ink);
    }

    private void renderTypoHorizontal(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, boolean light) {
        if (hT > 0.02f) {
            int washBase = critical ? (light ? 0xFFC42B1C : 0xFFFF6B6B) : (light ? 0xFF141B22 : 0xFFFFFFFF);
            int wash = ColorUtil.withAlpha(washBase, hT * (critical ? 0.14f : 0.09f));
            canvas.surface(r, cornerRadius, wash, wash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        int ink = light
            ? ColorUtil.lerp(0xCC182028, 0xFF0A0E13, hT)
            : ColorUtil.lerp(0xD8E8E6E0, 0xFFFFFFFF, hT);
        int iconCol = critical
            ? (light ? ColorUtil.lerp(0xDDC42B1C, 0xFFA4262C, hT) : ColorUtil.lerp(0xE6FF6B6B, 0xFFFF8787, hT))
            : (light ? ColorUtil.lerp(0xAA25303B, 0xFF0A0E13, hT) : ColorUtil.lerp(0xB8DDDAD2, 0xFFFFFFFF, hT));
        drawCenteredIconAndText(canvas, ctx, r, r.y() + r.height() * 0.5f, FontRole.UI_SEMIBOLD, ink, iconCol);

        if (hT > 0.02f) {
            float barW = (r.width() - 16f) * hT;
            Rect underline = new Rect(r.x() + (r.width() - barW) * 0.5f, r.bottom() - 2f, barW, 2f);
            int barCol = critical
                ? (light ? 0xFFC42B1C : 0xFFFF6B6B)
                : (light ? 0xFF141B22 : 0xFFF5F2EB);
            canvas.surface(underline, 0f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    private void renderTypoVertical(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, boolean light) {
        float sT = selectAnim.value();
        float bgT = Math.max(hT, sT * 0.72f);

        // Smooth per-item Fluent hover background & subtle border animation (no cross-item rolling!).
        if (bgT > 0.01f) {
            int washBase = critical ? (light ? 0xFFC42B1C : 0xFFFF6B6B) : (light ? 0xFF101820 : 0xFFFFFFFF);
            int wash = ColorUtil.withAlpha(washBase, bgT * (critical ? (0.13f + pT * 0.06f) : (light ? (0.09f + pT * 0.05f) : (0.11f + pT * 0.05f))));
            int border = ColorUtil.withAlpha(washBase, bgT * (critical ? 0.28f : (light ? 0.13f : 0.15f)));
            canvas.surface(r, 5f, wash, wash, 0.75f, border, BevelStyle.FLAT, 0, 0, 0);
        }

        // Authentic Fluent Selection Indicator pill — ONLY rendered when this item is genuinely selected!
        if (sT > 0.01f) {
            float barH = r.height() * (0.46f * sT);
            Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
            int barCol = light
                ? ColorUtil.withAlpha(0xFF141B22, sT)
                : ColorUtil.withAlpha(0xFFF6F2EA, sT);
            canvas.surface(indicator, 1.5f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        // Smooth, refined per-item text & icon hover animation (+3.5px gentle glide + contrast bloom).
        float slide = hT * 3.5f - pT * 1.0f;
        float cx = r.x() + 16f + slide;
        float cy = r.y() + r.height() * 0.5f;
        float active = Math.max(hT, sT);
        int ink = light
            ? ColorUtil.lerp(0xC8182028, 0xFF0A0E13, active)
            : ColorUtil.lerp(0xCCE6E4DE, 0xFFFFFFFF, active);
        int iconCol = critical
            ? (light ? ColorUtil.lerp(0xE0C42B1C, 0xFFA4262C, active) : ColorUtil.lerp(0xEBFF6B6B, 0xFFFF8585, active))
            : (light ? ColorUtil.lerp(0xA425303B, 0xFF0A0E13, active) : ColorUtil.lerp(0xA8DDDAD2, 0xFFFFFFFF, active));

        if (icon != null) {
            canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, iconCol);
            cx += iconSize + 13f;
        }
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
        canvas.text(label, cx, cy - lineH * 0.5f, r.right() - 92f - cx, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);

        if (!metaRight.isEmpty()) {
            float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 10.5f);
            float metaW = ctx.textMeasurer().measureWidth(metaRight, FontRole.UI_REGULAR, 10.5f);
            int metaCol = light
                ? ColorUtil.lerp(0x781A242E, 0xDC10161C, active)
                : ColorUtil.lerp(0x78E5E2DA, 0xEEF6F3EC, active);
            canvas.text(metaRight, r.right() - 16f - hT * 2.5f - metaW, cy - metaH * 0.5f, metaW + 4f, FontRole.UI_REGULAR, 10.5f, metaCol, DrawCommand.TextAlign.LEFT, false);
        }
    }

    private void renderMinimalIcon(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, boolean light) {
        float liftY = -hT * 1.0f + pT * 1.5f;
        Rect shifted = new Rect(r.x(), r.y() + liftY, r.width(), r.height());
        if (hT > 0.02f) {
            int wash = ColorUtil.withAlpha(light ? 0xFF141B22 : 0xFFFFFFFF, hT * (0.14f + pT * 0.06f));
            int border = ColorUtil.withAlpha(light ? 0xFF141B22 : 0xFFFFFFFF, hT * 0.34f);
            canvas.surface(shifted, 6f, wash, wash, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
        if (icon != null) {
            int icCol = light
                ? ColorUtil.lerp(0xCC1B242E, 0xFF0A0E13, hT)
                : ColorUtil.lerp(0xD8ECEAE4, 0xFFFFFFFF, hT);
            float s = Math.min(iconSize + hT * 1.0f, shifted.width() - 12f);
            canvas.icon(icon, shifted.x() + (shifted.width() - s) * 0.5f, shifted.y() + (shifted.height() - s) * 0.5f, s, icCol);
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
