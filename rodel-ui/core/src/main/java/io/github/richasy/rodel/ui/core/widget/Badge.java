package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Compact inline semantic status or metadata tag resolving all colors from {@link UiTheme}.
 */
public final class Badge extends UiNode<Badge> {
    public enum Tone {
        NEUTRAL,
        ACCENT,
        SUCCESS,
        WARNING,
        CRITICAL,
        INFO
    }

    private String text;
    private Tone tone = Tone.NEUTRAL;
    private @Nullable IconId icon;
    private float fontSize = 11f;
    private float iconSize = 12f;
    private boolean borderless;

    public Badge(String text) {
        this.text = text != null ? text : "";
        shrink(0f);
    }

    public String text() {
        return text;
    }

    public Badge text(@Nullable String text) {
        String next = text != null ? text : "";
        if (!next.equals(this.text)) {
            this.text = next;
            markLayoutDirty();
        }
        return this;
    }

    public Tone tone() {
        return tone;
    }

    public Badge tone(@Nullable Tone tone) {
        this.tone = tone != null ? tone : Tone.NEUTRAL;
        return this;
    }

    public Badge icon(@Nullable IconId icon) {
        this.icon = icon;
        markLayoutDirty();
        return this;
    }

    public Badge fontSize(float fontSize) {
        if (Math.abs(fontSize - this.fontSize) > 0.01f) {
            this.fontSize = Math.max(9f, fontSize);
            markLayoutDirty();
        }
        return this;
    }

    /**
     * Removes the 1px outer border in non-High-Contrast themes for calm tonal tags.
     */
    public Badge borderless(boolean borderless) {
        this.borderless = borderless;
        return this;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float padX = 8f;
        float textW = measurer.measureWidth(text, FontRole.UI_SEMIBOLD, fontSize);
        float iconW = icon != null ? iconSize + (text.isEmpty() ? 0f : 5f) : 0f;
        float w = known.hasWidth() ? known.width() : Math.max(20f, iconW + textW + padX * 2f);
        float h = known.hasHeight() ? known.height() : Math.max(20f, measurer.lineHeight(FontRole.UI_SEMIBOLD, fontSize) + 6f);
        return new Size2f(w, h);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        int bg;
        int border;
        int ink;

        if (theme.isHighContrast()) {
            bg = tone == Tone.ACCENT ? theme.selectionSurface() : theme.surface();
            ink = switch (tone) {
                case NEUTRAL -> theme.ink();
                case ACCENT -> theme.selectionInk();
                case SUCCESS -> sem.success();
                case WARNING -> sem.warning();
                case CRITICAL -> sem.critical();
                case INFO -> sem.info();
            };
            border = tone == Tone.ACCENT ? theme.edge() : ink;
        } else {
            switch (tone) {
                case NEUTRAL -> {
                    bg = ColorUtil.withAlpha(theme.surfaceHover(), 0.72f);
                    border = sem.divider();
                    ink = theme.muted();
                }
                case ACCENT -> {
                    bg = ColorUtil.withAlpha(theme.primary(), 0.22f);
                    border = ColorUtil.withAlpha(theme.primary(), 0.58f);
                    ink = theme.isLight() ? theme.primaryBorder() : theme.primaryHighlight();
                }
                case SUCCESS -> {
                    bg = sem.successSurface();
                    border = ColorUtil.withAlpha(sem.success(), 0.55f);
                    ink = sem.success();
                }
                case WARNING -> {
                    bg = sem.warningSurface();
                    border = ColorUtil.withAlpha(sem.warning(), 0.55f);
                    ink = sem.warning();
                }
                case CRITICAL -> {
                    bg = ColorUtil.withAlpha(sem.critical(), 0.18f);
                    border = ColorUtil.withAlpha(sem.critical(), 0.55f);
                    ink = sem.critical();
                }
                case INFO -> {
                    bg = sem.infoSurface();
                    border = ColorUtil.withAlpha(sem.info(), 0.55f);
                    ink = sem.info();
                }
                default -> {
                    bg = theme.surfaceHover();
                    border = sem.divider();
                    ink = theme.muted();
                }
            }
        }

        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        float borderW = theme.isHighContrast() ? 1.5f : (borderless ? 0f : 1f);
        int effectiveBorder = (borderW > 0f) ? border : 0;
        canvas.surface(bounds(), radius, bg, bg, borderW, effectiveBorder, BevelStyle.FLAT, 0, 0, 0);

        float padX = 8f;
        float cy = bounds().y() + bounds().height() * 0.5f;
        float textW = text.isEmpty() ? 0f : ctx.textMeasurer().measureWidth(text, FontRole.UI_SEMIBOLD, fontSize);
        float iconPart = icon != null ? iconSize + (text.isEmpty() ? 0f : 5f) : 0f;
        float totalW = Math.min(Math.max(0f, bounds().width() - padX * 2f), iconPart + textW);
        float startX = bounds().x() + (bounds().width() - totalW) * 0.5f;

        if (icon != null) {
            canvas.icon(icon, startX, cy - iconSize * 0.5f, iconSize, ink, false);
            startX += iconSize + 5f;
        }
        if (!text.isEmpty()) {
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            float maxTextW = Math.max(0f, bounds().right() - padX - startX);
            canvas.text(text, startX, cy - lineH * 0.5f, maxTextW, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
        }
    }
}
