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
import io.github.richasy.rodel.ui.core.theme.EditorialCtaPalette;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Token-driven editorial button extending {@link AbstractButtonNode}.
 * Resolves all colors, bevel rims, glints, critical accents, and selection indicators strictly
 * from {@link UiTheme} so light/dark cross-fades, High-Contrast, and hot-reloadable tokens apply everywhere.
 */
public final class EditorialButton extends AbstractButtonNode<EditorialButton> {
    public enum Variant {
        PRIMARY_SOLID,
        MATTE_OUTLINE,
        TYPO_HORIZONTAL,
        TYPO_VERTICAL,
        MINIMAL_ICON
    }

    private static final SpringSpec CRISP_HOVER = new SpringSpec(520f, 0.96f, 0.002f);

    private String metaRight = "";
    private Variant variant = Variant.TYPO_HORIZONTAL;
    private @Nullable IconId icon;
    private float fontSize = 15f;
    private float iconSize = 16f;
    private @Nullable Float cornerRadiusOverride;
    private boolean selected;
    private boolean critical;
    private boolean hoverUnderline;

    private final SpringMotion hoverAnim = new SpringMotion(0f, CRISP_HOVER);
    private final SpringMotion selectAnim = new SpringMotion(0f, SpringSpec.SNAPPY);
    private float sheenProgress = 1f;
    private float pressBloom;
    private boolean pendingPressPulse;
    private boolean wasHovered;
    private boolean wasPressed;
    private boolean lastTextTruncated;

    public EditorialButton(String label) {
        super(label);
    }

    public EditorialButton metaRight(String meta) {
        this.metaRight = meta != null ? meta : "";
        return this;
    }

    public EditorialButton variant(Variant variant) {
        this.variant = variant != null ? variant : Variant.TYPO_HORIZONTAL;
        return this;
    }

    public EditorialButton icon(@Nullable IconId icon) {
        this.icon = icon;
        markLayoutDirty();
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
        this.cornerRadiusOverride = radius;
        return this;
    }

    private float resolvedRadius(UiTheme theme) {
        if (theme.isHighContrast()) {
            return 0f;
        }
        return cornerRadiusOverride != null ? cornerRadiusOverride : theme.cornerRadius();
    }

    public EditorialButton selected(boolean selected) {
        this.selected = selected;
        return this;
    }

    public EditorialButton critical(boolean critical) {
        this.critical = critical;
        return this;
    }

    public EditorialButton hoverUnderline(boolean hoverUnderline) {
        this.hoverUnderline = hoverUnderline;
        return this;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        if (variant == Variant.MINIMAL_ICON) {
            float s = known.hasWidth() ? known.width() : 38f;
            return new Size2f(s, known.hasHeight() ? known.height() : s);
        }
        FontRole role = FontRole.UI_SEMIBOLD;
        float textW = measurer.measureWidth(label, role, fontSize);
        float iconW = icon != null ? iconSize + 9f : 0f;
        float padH = variant == Variant.TYPO_HORIZONTAL ? 14f : 22f;
        float w = known.hasWidth() ? known.width() : (textW + iconW + padH * 2f);
        float h = known.hasHeight() ? known.height() : Math.max(36f, fontSize + 20f);
        return new Size2f(w, h);
    }

    @Override
    protected void onPressedChanged(boolean pressed) {
        if (pressed && enabled) {
            pendingPressPulse = true;
        }
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        boolean activeHover = enabled && (isHovered() || isFocused());
        boolean activePressed = enabled && isPressed();
        float prevSheen = sheenProgress;
        float prevBloom = pressBloom;
        if (!enabled) {
            sheenProgress = 1f;
            pressBloom = 0f;
            pendingPressPulse = false;
        } else {
            if (activeHover && !wasHovered && !instant) {
                sheenProgress = 0f;
            }
            if (!instant && sheenProgress < 1f) {
                sheenProgress = Math.min(1f, sheenProgress + Math.max(0.001f, deltaSeconds) * 2.6f);
            } else if (instant) {
                sheenProgress = 1f;
            }

            if (instant) {
                pressBloom = 0f;
                pendingPressPulse = false;
            } else if (pendingPressPulse || (activePressed && !wasPressed)) {
                pressBloom = 1f;
                pendingPressPulse = false;
            } else if (pressBloom > 0f) {
                pressBloom = Math.max(0f, pressBloom - Math.max(0.001f, deltaSeconds) / 0.22f);
            }
        }
        wasHovered = activeHover;
        wasPressed = activePressed;

        hoverAnim.setTarget(activeHover ? 1f : 0f);
        selectAnim.setTarget(selected ? 1f : 0f);
        pressAnim.setTarget(activePressed ? 1f : 0f);
        boolean changed = hoverAnim.advance(deltaSeconds, instant);
        changed |= selectAnim.advance(deltaSeconds, instant);
        changed |= pressAnim.advance(deltaSeconds, instant);
        if (changed || sheenProgress != prevSheen || pressBloom != prevBloom) {
            markVisualDirty();
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        float hT = hoverAnim.value();
        float pT = pressAnim.value();
        Rect r = bounds();
        lastTextTruncated = false;

        if (theme.isHighContrast()) {
            renderHighContrast(canvas, ctx, r, theme);
        } else {
            switch (variant) {
                case PRIMARY_SOLID -> renderPrimarySolid(canvas, ctx, r, hT, pT, theme);
                case MATTE_OUTLINE -> renderMatteOutline(canvas, ctx, r, hT, pT, theme);
                case TYPO_HORIZONTAL -> renderTypoHorizontal(canvas, ctx, r, hT, theme);
                case TYPO_VERTICAL -> renderTypoVertical(canvas, ctx, r, hT, pT, theme);
                case MINIMAL_ICON -> renderMinimalIcon(canvas, ctx, r, hT, pT, theme);
            }
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(r, theme.focus(), theme.isHighContrast() ? 2f : 1.5f, 3f);
        }

        boolean showTip = isHovered() || (isFocused() && ctx.focusVisible());
        if (showTip) {
            Rect tipAnchor = transformedBounds();
            if ((variant == Variant.MINIMAL_ICON || !enabled) && tooltip != null && !tooltip.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(tooltip, tipAnchor));
            } else if (variant == Variant.MINIMAL_ICON && !label.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(label, tipAnchor));
            } else if (lastTextTruncated && !label.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(label, tipAnchor));
            }
        }
    }

    private void renderPrimarySolid(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, UiTheme theme) {
        EditorialCtaPalette cta = theme.editorialCta();
        float radius = theme.cornerRadius();

        if (!enabled) {
            int disabledFill = ColorUtil.withAlpha(theme.surfaceDisabled(), theme.isLight() ? 0.85f : 0.78f);
            int disabledBorder = ColorUtil.withAlpha(theme.buttonEdge(), 0.55f);
            canvas.surface(r, radius, disabledFill, disabledFill, 1f, disabledBorder, BevelStyle.FLAT, 0, 0, 0);

            int ink = ColorUtil.withAlpha(theme.ink(), 0.45f);
            int metaInk = ColorUtil.withAlpha(theme.muted(), 0.45f);
            float cy = r.y() + r.height() * 0.5f;
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            if (!metaRight.isEmpty()) {
                float cx = r.x() + 20f;
                if (icon != null) {
                    canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, ink, selected);
                    cx += iconSize + 10f;
                }
                canvas.text(label, cx, cy - lineH * 0.5f, r.width() - 124f, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
                float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 10.5f);
                float metaW = ctx.textMeasurer().measureWidth(metaRight, FontRole.UI_SEMIBOLD, 10.5f);
                canvas.text(metaRight, r.right() - 20f - metaW, cy - metaH * 0.5f, metaW + 4f, FontRole.UI_SEMIBOLD, 10.5f, metaInk, DrawCommand.TextAlign.LEFT, false);
            } else {
                drawCenteredIconAndText(canvas, ctx, r, cy, FontRole.UI_SEMIBOLD, ink, ink);
            }
            return;
        }

        boolean pressed = pT > 0.35f;

        canvas.shadow(r, radius, pressed ? 3f : 8f, 0f, 0f, pressed ? 1f : 2.5f, cta.shadow(), false, false);

        int fillTop = pressed ? cta.fillPressedTop() : ColorUtil.lerp(cta.fillTop(), cta.fillHoverTop(), hT);
        int fillBot = pressed ? cta.fillPressedBot() : ColorUtil.lerp(cta.fillBot(), cta.fillHoverBot(), hT);
        int frameBorder = ColorUtil.lerp(cta.border(), cta.borderHover(), hT);
        int bevelHi = pressed ? cta.bevelPressedHi() : ColorUtil.lerp(cta.bevelHi(), cta.bevelHiHover(), hT);
        int bevelLo = pressed ? cta.bevelPressedLo() : ColorUtil.lerp(cta.bevelLo(), cta.bevelLoHover(), hT);

        canvas.surface(r, radius, fillTop, fillBot, 1f, frameBorder, BevelStyle.FLAT, 0, 0, 0);
        paintConnectedBevelAndGlint(
            canvas, r, pressed, bevelHi, bevelLo,
            ColorUtil.lerp(cta.glint(), cta.glintHover(), hT),
            pressed ? 2.5f : 2.0f, pressed ? 2.0f : 1.5f, pressed ? 1.5f : 3.5f, pressed ? 1.5f : 2.0f, 8f
        );

        if (sheenProgress < 0.99f && hT > 0.05f && !pressed) {
            float sheenW = r.width() * 0.36f;
            float sheenX = r.x() - sheenW + (r.width() + sheenW * 2f) * sheenProgress;
            float sheenAlpha = (float) Math.sin(sheenProgress * Math.PI) * (theme.isLight() ? 0.14f : 0.24f);
            canvas.pushClip(r);
            Rect band = new Rect(sheenX, r.y(), sheenW, r.height());
            int midCol = ColorUtil.withAlpha(cta.glintHover(), sheenAlpha);
            int zeroCol = ColorUtil.withAlpha(cta.glintHover(), 0f);
            canvas.shadeGradient(new Rect(band.x(), band.y(), band.width() * 0.5f, band.height()), zeroCol, midCol, true);
            canvas.shadeGradient(new Rect(band.x() + band.width() * 0.5f, band.y(), band.width() * 0.5f, band.height()), midCol, zeroCol, true);
            canvas.popClip();
        }

        int ink = cta.ink();
        int metaInk = ColorUtil.lerp(cta.metaInk(), cta.metaInkHover(), hT);
        float cy = r.y() + r.height() * 0.5f + (pressed ? 1.0f : -0.5f);
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);

        if (!metaRight.isEmpty()) {
            float cx = r.x() + 20f + hT * 2.5f;
            if (icon != null) {
                canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, ink, selected);
                cx += iconSize + 10f;
            }
            float availLabelW = Math.max(0f, r.width() - 124f);
            lastTextTruncated = !label.isEmpty()
                && ctx.textMeasurer().measureWidth(label, FontRole.UI_SEMIBOLD, fontSize) > availLabelW + 0.5f;
            canvas.text(label, cx, cy - lineH * 0.5f, availLabelW, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
            float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 10.5f);
            float metaW = ctx.textMeasurer().measureWidth(metaRight, FontRole.UI_SEMIBOLD, 10.5f);
            canvas.text(metaRight, r.right() - 20f - hT * 2.5f - metaW, cy - metaH * 0.5f, metaW + 4f, FontRole.UI_SEMIBOLD, 10.5f, metaInk, DrawCommand.TextAlign.LEFT, false);
        } else {
            drawCenteredIconAndText(canvas, ctx, r, cy, FontRole.UI_SEMIBOLD, ink, ink);
        }
    }

    private void renderMatteOutline(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, UiTheme theme) {
        SemanticPalette sem = theme.semantics();
        boolean pressed = pT > 0.35f;
        float radius = theme.cornerRadius();
        int bgTint = pressed ? sem.matteTintPressed() : ColorUtil.lerp(sem.matteTint(), sem.matteTintHover(), hT);

        canvas.shadow(r, radius, pressed ? 3f : 7f, 0f, 0f, pressed ? 1f : 2f, ColorUtil.withAlpha(theme.shadow(), 0.55f), false, false);
        canvas.acrylic(r, radius, bgTint, theme.acrylicBlurRadius());

        int border = ColorUtil.lerp(sem.matteBorder(), sem.matteBorderHover(), hT);
        canvas.surface(r, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        int bevHi = pressed ? theme.insetShadow() : ColorUtil.withAlpha(theme.bevelHighlight(), 0.7f);
        int bevLo = pressed ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.45f) : ColorUtil.withAlpha(theme.bevelShadow(), 0.65f);
        int glint = ColorUtil.withAlpha(theme.glint(), 0.55f + hT * 0.35f);
        paintConnectedBevelAndGlint(canvas, r, pressed, bevHi, bevLo, glint, 1.5f, 1.5f, 3.0f, 2.0f, 7f);

        int ink = ColorUtil.lerp(sem.editorialInk(), sem.editorialInkActive(), hT);
        if (!enabled) {
            ink = ColorUtil.withAlpha(ink, 0.45f);
        }
        float cy = r.y() + r.height() * 0.5f + (pressed ? 1.0f : -0.5f);
        drawCenteredIconAndText(canvas, ctx, r, cy, FontRole.UI_SEMIBOLD, ink, ink);
    }

    private void emitEditorialReveal(
        SceneCanvas canvas,
        UiContext ctx,
        Rect r,
        float radius,
        float hT,
        UiTheme theme
    ) {
        if (!enabled || !isWithinRevealRange(ctx, 66f)) {
            return;
        }
        SemanticPalette sem = theme.semantics();
        int lightBase = critical
            ? sem.critical()
            : (theme.isLight() ? theme.primary() : sem.selectionIndicator());
        int borderColor = ColorUtil.withAlpha(
            lightBase,
            theme.isLight() ? (critical ? 0.65f : 0.56f) : (critical ? 0.78f : 0.74f)
        );
        float fillFactor = Math.max(hT, pressBloom * 0.45f);
        int fillColor = ColorUtil.withAlpha(
            lightBase,
            fillFactor * (theme.isLight() ? 0.09f : 0.15f)
        );
        canvas.reveal(
            r,
            radius,
            toLocalPointerX(ctx),
            toLocalPointerY(ctx),
            66f,
            115f,
            1.1f,
            borderColor,
            fillColor,
            pressBloom
        );
    }

    private void renderTypoHorizontal(SceneCanvas canvas, UiContext ctx, Rect r, float hT, UiTheme theme) {
        SemanticPalette sem = theme.semantics();
        float radius = resolvedRadius(theme);
        if (hT > 0.02f) {
            int washBase = critical ? sem.critical() : sem.editorialWash();
            int wash = ColorUtil.withAlpha(washBase, hT * (critical ? 0.10f : 0.06f));
            canvas.surface(r, radius, wash, wash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        emitEditorialReveal(canvas, ctx, r, radius, hT, theme);
        int ink = ColorUtil.lerp(sem.editorialInk(), sem.editorialInkActive(), hT);
        int iconCol = critical
            ? ColorUtil.lerp(sem.critical(), sem.criticalHover(), hT)
            : ColorUtil.lerp(sem.editorialIcon(), sem.editorialInkActive(), hT);
        if (!enabled) {
            ink = ColorUtil.withAlpha(ink, 0.42f);
            iconCol = ColorUtil.withAlpha(iconCol, 0.42f);
        }
        drawCenteredIconAndText(canvas, ctx, r, r.y() + r.height() * 0.5f, FontRole.UI_SEMIBOLD, ink, iconCol);

        if (hoverUnderline && hT > 0.02f) {
            float barW = (r.width() - 16f) * hT;
            Rect underline = new Rect(r.x() + (r.width() - barW) * 0.5f, r.bottom() - 2f, barW, 2f);
            int barCol = critical ? sem.critical() : sem.selectionIndicator();
            canvas.surface(underline, 0f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    private void renderTypoVertical(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, UiTheme theme) {
        SemanticPalette sem = theme.semantics();
        float radius = resolvedRadius(theme);
        float sT = selectAnim.value();
        float bgT = Math.max(hT, sT * 0.72f);

        if (bgT > 0.01f) {
            int washBase = critical ? sem.critical() : sem.editorialWash();
            int wash = ColorUtil.withAlpha(washBase, bgT * (critical ? (0.07f + pT * 0.05f) : (0.05f + pT * 0.04f)));
            int border = ColorUtil.withAlpha(critical ? sem.critical() : sem.editorialBorder(), bgT * (critical ? 0.18f : 0.09f));
            canvas.surface(r, radius, wash, wash, 0.75f, border, BevelStyle.FLAT, 0, 0, 0);
        }
        emitEditorialReveal(canvas, ctx, r, radius, hT, theme);

        if (sT > 0.01f) {
            float barH = r.height() * (0.46f * sT);
            Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
            int barCol = ColorUtil.withAlpha(sem.selectionIndicator(), sT);
            canvas.surface(indicator, 0f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        float slide = hT * 3.5f - pT * 1.0f;
        float cx = r.x() + 16f + slide;
        float cy = r.y() + r.height() * 0.5f;
        float active = Math.max(hT, sT);
        int ink = ColorUtil.lerp(sem.editorialInk(), sem.editorialInkActive(), active);
        int iconCol = critical
            ? ColorUtil.lerp(sem.critical(), sem.criticalHover(), active)
            : ColorUtil.lerp(sem.editorialIcon(), sem.editorialInkActive(), active);
        if (!enabled) {
            ink = ColorUtil.withAlpha(ink, 0.42f);
            iconCol = ColorUtil.withAlpha(iconCol, 0.42f);
        }

        if (icon != null) {
            canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, iconCol, selected);
            cx += iconSize + 13f;
        }
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
        float availLabelW = Math.max(0f, r.right() - 92f - cx);
        lastTextTruncated = !label.isEmpty()
            && ctx.textMeasurer().measureWidth(label, FontRole.UI_SEMIBOLD, fontSize) > availLabelW + 0.5f;
        canvas.text(label, cx, cy - lineH * 0.5f, availLabelW, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);

        if (!metaRight.isEmpty()) {
            float metaH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 10.5f);
            float metaW = ctx.textMeasurer().measureWidth(metaRight, FontRole.UI_REGULAR, 10.5f);
            int metaCol = ColorUtil.lerp(sem.editorialMeta(), sem.editorialMetaActive(), active);
            if (!enabled) {
                metaCol = ColorUtil.withAlpha(metaCol, 0.42f);
            }
            canvas.text(metaRight, r.right() - 16f - hT * 2.5f - metaW, cy - metaH * 0.5f, metaW + 4f, FontRole.UI_REGULAR, 10.5f, metaCol, DrawCommand.TextAlign.LEFT, false);
        }
    }

    private void renderMinimalIcon(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, UiTheme theme) {
        SemanticPalette sem = theme.semantics();
        float radius = resolvedRadius(theme);
        float liftY = enabled ? (-hT * 1.0f + pT * 1.5f) : 0f;
        Rect shifted = new Rect(r.x(), r.y() + liftY, r.width(), r.height());
        if (enabled && hT > 0.02f) {
            int wash = ColorUtil.withAlpha(sem.editorialWash(), hT * (0.09f + pT * 0.05f));
            int border = ColorUtil.withAlpha(sem.editorialBorder(), hT * 0.22f);
            canvas.surface(shifted, radius, wash, wash, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
        emitEditorialReveal(canvas, ctx, shifted, radius, hT, theme);
        if (icon != null) {
            int icCol = enabled
                ? ColorUtil.lerp(sem.editorialInk(), sem.editorialInkActive(), hT)
                : ColorUtil.withAlpha(sem.editorialInk(), 0.42f);
            float s = Math.min(iconSize + (enabled ? hT * 1.0f : 0f), shifted.width() - 12f);
            canvas.icon(icon, shifted.x() + (shifted.width() - s) * 0.5f, shifted.y() + (shifted.height() - s) * 0.5f, s, icCol, selected);
        }
    }

    private void paintConnectedBevelAndGlint(
        SceneCanvas canvas,
        Rect r,
        boolean pressed,
        int bevelHi,
        int bevelLo,
        int glint,
        float topW,
        float leftW,
        float botW,
        float rightW,
        float glintLen
    ) {
        float ix0 = r.x() + 1f;
        float iy0 = r.y() + 1f;
        float iw = Math.max(0f, r.width() - 2f);
        float ih = Math.max(0f, r.height() - 2f);
        if (iw > 6f && ih > 6f) {
            canvas.surface(new Rect(ix0, iy0, iw, topW), 0f, bevelHi, bevelHi, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0, iy0, leftW, ih), 0f, ColorUtil.withAlpha(bevelHi, 0.72f), ColorUtil.withAlpha(bevelHi, 0.72f), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0, iy0 + ih - botW, iw, botW), 0f, bevelLo, bevelLo, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(ix0 + iw - rightW, iy0, rightW, ih), 0f, ColorUtil.withAlpha(bevelLo, 0.78f), ColorUtil.withAlpha(bevelLo, 0.78f), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        if (enabled && !pressed && iw > 16f && ih > 16f) {
            float gx = r.x() + 5f;
            float gy = r.y() + 5f;
            canvas.surface(new Rect(gx, gy, glintLen, 1.5f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(gx, gy, 1.5f, glintLen), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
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
            canvas.icon(icon, startX, cy - iconSize * 0.5f, iconSize, iconCol, selected);
            startX += iconSize + gap;
        }
        float maxTextW = Math.max(0f, r.right() - 10f - startX);
        lastTextTruncated = !label.isEmpty() && textW > maxTextW + 0.5f;
        canvas.text(label, startX, cy - lineH * 0.5f, maxTextW, role, fontSize, textCol, DrawCommand.TextAlign.LEFT, true);
    }

    private void renderHighContrast(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
        boolean primary = variant == Variant.PRIMARY_SOLID;
        int fill = !enabled
            ? theme.surfaceDisabled()
            : (primary ? theme.primary() : (isHovered() ? theme.surfaceHover() : theme.surface()));
        int ink = !enabled
            ? theme.quiet()
            : (primary ? theme.primaryInk() : theme.ink());
        int border = (enabled && isHovered()) ? theme.focus() : theme.edge();
        canvas.surface(r, 0f, fill, fill, 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
        if (variant == Variant.MINIMAL_ICON && icon != null) {
            float s = Math.min(iconSize, r.width() - 12f);
            canvas.icon(icon, r.x() + (r.width() - s) * 0.5f, r.y() + (r.height() - s) * 0.5f, s, ink, selected);
        } else {
            drawCenteredIconAndText(canvas, ctx, r, r.y() + r.height() * 0.5f, FontRole.UI_SEMIBOLD, ink, ink);
        }
    }
}
