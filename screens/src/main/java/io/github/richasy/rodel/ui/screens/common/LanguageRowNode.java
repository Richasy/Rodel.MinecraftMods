package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.input.CursorShape;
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
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.settings.LanguageEntryModel;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Shared interactive language list row used identically across the Title Screen Language Flyout
 * and the Settings -> Language &amp; Font workbench.
 *
 * <p>Renders either a theme-native 90-degree architectural language code plate (e.g. {@code 简},
 * {@code 港}, {@code 繁}, {@code US}, {@code JA}, {@code TA}, {@code TH}) or one of 17 curated
 * apolitical special/conlang/classical graphic emblems (Pirate Speak, LOLCAT, Upside-down,
 * Classical Chinese seal, Klingon, Quenya, Toki Pona, etc.), alongside native name + region
 * subtitle, locale code tag, tightly localized Win10 Fluent Reveal, overflow-only tooltip, and a
 * strict 3px left Selection Indicator exclusively on the active locale.</p>
 */
public final class LanguageRowNode extends UiNode<LanguageRowNode> {
    private static final float BADGE_W_FULL = 28f;
    private static final float BADGE_H_FULL = 18f;
    private static final float BADGE_W_COMPACT = 26f;
    private static final float BADGE_H_COMPACT = 17f;

    private final LanguageEntryModel model;
    private final Supplier<String> selectedCodeSupplier;
    private final Consumer<String> onSelect;
    private final String activeBadgeText;
    private final boolean compact;
    private final LanguageBadgeCatalog.@Nullable EmblemTile emblemTile;
    private final String plateLabel;
    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private boolean highlighted;

    public LanguageRowNode(
        LanguageEntryModel model,
        Supplier<String> selectedCodeSupplier,
        Consumer<String> onSelect,
        String activeBadgeText,
        boolean compact
    ) {
        this.model = Objects.requireNonNull(model, "model");
        this.selectedCodeSupplier = Objects.requireNonNull(selectedCodeSupplier, "selectedCodeSupplier");
        this.onSelect = Objects.requireNonNull(onSelect, "onSelect");
        this.activeBadgeText = activeBadgeText != null ? activeBadgeText : "";
        this.compact = compact;
        this.emblemTile = LanguageBadgeCatalog.resolveEmblem(model.code());
        this.plateLabel = LanguageBadgeCatalog.plateLabel(model.code());
        widthPercent(1f);
        height(compact ? 44f : 50f);
        shrink(0f);
    }

    public LanguageEntryModel model() {
        return model;
    }

    public LanguageRowNode highlighted(boolean highlighted) {
        this.highlighted = highlighted;
        return this;
    }

    public boolean isSelected() {
        return Objects.equals(selectedCodeSupplier.get(), model.code());
    }

    @Override
    public boolean isInteractive() {
        return true;
    }

    @Override
    public boolean isFocusable() {
        return true;
    }

    @Override
    public CursorShape preferredCursor() {
        return CursorShape.POINTER;
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(isHovered() ? 1f : 0f);
        hoverAnim.advance(deltaSeconds, instant);
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        return button == 0;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (button == 0 && inside) {
            onSelect.accept(model.code());
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
            onSelect.accept(model.code());
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        boolean selected = isSelected();
        float hT = hoverAnim.value();
        Rect r = bounds();

        int fill;
        int border;
        if (theme.isHighContrast()) {
            fill = selected ? theme.selectionSurface() : ((isHovered() || highlighted) ? theme.surfaceHover() : theme.surface());
            border = selected ? theme.focus() : theme.edge();
        } else if (selected) {
            fill = ColorUtil.lerp(
                ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.56f : 0.54f),
                ColorUtil.withAlpha(theme.surfaceHover(), 0.68f),
                hT
            );
            border = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.44f : 0.46f);
        } else if (highlighted) {
            fill = ColorUtil.lerp(
                ColorUtil.withAlpha(theme.selectionSurface(), 0.46f),
                ColorUtil.withAlpha(theme.surfaceHover(), 0.58f),
                hT
            );
            border = ColorUtil.withAlpha(theme.primary(), 0.40f);
        } else {
            int restFill = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), compact ? 0.40f : 0.52f)
                : ColorUtil.withAlpha(theme.surface(), compact ? 0.30f : 0.38f);
            int hoverFill = theme.isLight()
                ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.78f)
                : ColorUtil.withAlpha(theme.surfaceHover(), 0.56f);
            fill = ColorUtil.lerp(restFill, hoverFill, hT);
            int restBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.20f : 0.18f);
            int hoverBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.46f : 0.44f);
            border = ColorUtil.lerp(restBorder, hoverBorder, hT);
        }

        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        if (isWithinRevealRange(ctx, 74f)) {
            int revealBorder = theme.isLight()
                ? ColorUtil.withAlpha(theme.primary(), 0.58f)
                : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), 0.76f);
            int revealFill = theme.isLight()
                ? ColorUtil.withAlpha(theme.primary(), hT * 0.075f)
                : ColorUtil.withAlpha(theme.semantics().editorialWash(), hT * 0.13f);
            canvas.reveal(
                r,
                radius,
                toLocalPointerX(ctx),
                toLocalPointerY(ctx),
                74f,
                125f,
                1.15f,
                revealBorder,
                revealFill,
                0f
            );
        }

        // Strict Fluent Selection Indicator: 3px vertical left bar ONLY when selected == true.
        if (selected) {
            float barH = Math.max(16f, r.height() * 0.52f);
            Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
            int pillColor = theme.isHighContrast() ? theme.focus() : theme.semantics().selectionIndicator();
            canvas.surface(indicator, 0f, pillColor, pillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        float cy = r.y() + r.height() * 0.5f;
        float padX = compact ? 11f : 12f;
        float leftX = r.x() + padX;
        float rightLimit = r.right() - padX;

        // Crisp 90-degree architectural language plate or special-language emblem on the left
        float badgeW = compact ? BADGE_W_COMPACT : BADGE_W_FULL;
        float badgeH = compact ? BADGE_H_COMPACT : BADGE_H_FULL;
        Rect plateRect = new Rect(Math.round(leftX), Math.round(cy - badgeH * 0.5f), badgeW, badgeH);
        renderLanguageBadge(canvas, ctx, theme, plateRect, selected, hT);
        leftX = plateRect.right() + (compact ? 10f : 12f);

        // Right-aligned status cluster: checkmark, optional active badge, and subtle locale code
        if (selected) {
            float checkSize = compact ? 15f : 16f;
            int checkColor = theme.isHighContrast() ? theme.selectionInk() : theme.primary();
            canvas.icon(IconId.CHECK, rightLimit - checkSize, cy - checkSize * 0.5f, checkSize, checkColor, true);
            rightLimit -= checkSize + (compact ? 8f : 10f);

            if (!activeBadgeText.isBlank() && (!compact || r.width() >= 300f)) {
                float bFont = compact ? 10f : 10.5f;
                float bw = ctx.textMeasurer().measureWidth(activeBadgeText, FontRole.UI_SEMIBOLD, bFont) + 10f;
                float bh = compact ? 17f : 18f;
                Rect badgeRect = new Rect(rightLimit - bw, cy - bh * 0.5f, bw, bh);
                int bBg = theme.isHighContrast()
                    ? theme.surface()
                    : ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.14f : 0.18f);
                int bInk = theme.isHighContrast()
                    ? theme.selectionInk()
                    : (theme.isLight() ? theme.primary() : theme.primaryHighlight());
                canvas.surface(badgeRect, 0f, bBg, bBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                float blh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, bFont);
                canvas.text(
                    activeBadgeText,
                    badgeRect.x(),
                    badgeRect.y() + (bh - blh) * 0.5f,
                    bw,
                    FontRole.UI_SEMIBOLD,
                    bFont,
                    bInk,
                    DrawCommand.TextAlign.CENTER,
                    false
                );
                rightLimit = badgeRect.x() - (compact ? 8f : 10f);
            }
        }

        // Locale code subtle tag on the right (always shown when horizontal space permits)
        float codeFont = compact ? 10.5f : 11.5f;
        float codeW = ctx.textMeasurer().measureWidth(model.code(), FontRole.UI_REGULAR, codeFont);
        if (rightLimit - leftX > codeW + 76f) {
            float codeLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, codeFont);
            int codeInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.quiet();
            canvas.text(
                model.code(),
                rightLimit - codeW,
                cy - codeLineH * 0.5f,
                codeW + 2f,
                FontRole.UI_REGULAR,
                codeFont,
                codeInk,
                DrawCommand.TextAlign.RIGHT,
                false
            );
            rightLimit -= codeW + (compact ? 10f : 14f);
        }

        // Primary native language name + region subtitle
        FontRole nameRole = selected ? FontRole.UI_BOLD : FontRole.UI_SEMIBOLD;
        float nameFont = compact ? 13f : 13.5f;
        float nameLineH = ctx.textMeasurer().lineHeight(nameRole, nameFont);
        int nameInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.ink();
        String subtitle = model.region();
        float textMaxW = Math.max(0f, rightLimit - leftX);

        float nameW = ctx.textMeasurer().measureWidth(model.name(), nameRole, nameFont);
        boolean nameTruncated = nameW > textMaxW + 0.5f;
        boolean subTruncated = false;

        if (subtitle.isBlank()) {
            canvas.text(
                model.name(),
                leftX,
                cy - nameLineH * 0.5f,
                textMaxW,
                nameRole,
                nameFont,
                nameInk,
                DrawCommand.TextAlign.LEFT,
                true
            );
        } else {
            float subFont = compact ? 11f : 11.5f;
            float subLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, subFont);
            float subW = ctx.textMeasurer().measureWidth(subtitle, FontRole.UI_REGULAR, subFont);
            subTruncated = subW > textMaxW + 0.5f;
            float lineGap = compact ? 1f : 2f;
            float totalH = nameLineH + lineGap + subLineH;
            float topY = cy - totalH * 0.5f;
            int subInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.muted();
            canvas.text(
                model.name(),
                leftX,
                topY,
                textMaxW,
                nameRole,
                nameFont,
                nameInk,
                DrawCommand.TextAlign.LEFT,
                true
            );
            canvas.text(
                subtitle,
                leftX,
                topY + nameLineH + lineGap,
                textMaxW,
                FontRole.UI_REGULAR,
                subFont,
                subInk,
                DrawCommand.TextAlign.LEFT,
                true
            );
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(r, theme.focus(), 2f, 2f);
        }

        if ((isHovered() || (isFocused() && ctx.focusVisible())) && (nameTruncated || subTruncated)) {
            String full = subtitle.isBlank()
                ? (model.name() + " (" + model.code() + ")")
                : (model.name() + " · " + subtitle + " (" + model.code() + ")");
            if (!full.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(full, transformedBounds()));
            }
        }
    }

    private void renderLanguageBadge(
        SceneCanvas canvas,
        UiContext ctx,
        UiTheme theme,
        Rect badgeRect,
        boolean selected,
        float hoverT
    ) {
        if (emblemTile != null) {
            int frameColor = theme.isHighContrast()
                ? (selected ? theme.focus() : theme.edge())
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.42f : 0.36f);
            canvas.texture(
                badgeRect,
                LanguageBadgeCatalog.ATLAS_HANDLE,
                emblemTile.u0(),
                emblemTile.v0(),
                emblemTile.u1(),
                emblemTile.v1(),
                0xFFFFFFFF
            );
            canvas.surface(badgeRect, 0f, 0, 0, 1f, frameColor, BevelStyle.FLAT, 0, 0, 0);
            return;
        }

        // Theme-native 90-degree architectural language code plate (politically neutral, monochrome-pure).
        int bg;
        int border;
        int ink;
        if (theme.isHighContrast()) {
            bg = selected ? theme.primary() : theme.surface();
            border = selected ? theme.focus() : theme.edge();
            ink = selected ? theme.primaryInk() : theme.ink();
        } else if (selected) {
            bg = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.16f : 0.20f);
            border = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.62f : 0.64f);
            ink = theme.isLight() ? theme.primary() : theme.primaryHighlight();
        } else {
            int restBg = theme.isLight()
                ? ColorUtil.withAlpha(theme.surfaceHover(), 0.52f)
                : ColorUtil.withAlpha(theme.surfaceHover(), 0.44f);
            int hoverBg = theme.isLight()
                ? ColorUtil.withAlpha(theme.primary(), 0.10f)
                : ColorUtil.withAlpha(theme.primary(), 0.12f);
            bg = ColorUtil.lerp(restBg, hoverBg, hoverT);

            int restBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.34f : 0.30f);
            int hoverBorder = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.44f : 0.42f);
            border = ColorUtil.lerp(restBorder, hoverBorder, hoverT);

            ink = ColorUtil.lerp(
                ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.80f : 0.78f),
                theme.ink(),
                hoverT
            );
        }

        canvas.surface(badgeRect, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        if (!theme.isHighContrast() && badgeRect.width() > 4f && badgeRect.height() > 4f) {
            int topSpec = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.42f : 0.18f);
            canvas.surface(
                new Rect(badgeRect.x() + 1f, badgeRect.y() + 1f, badgeRect.width() - 2f, 1f),
                0f,
                topSpec,
                topSpec,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }

        boolean singleCjk = plateLabel.length() == 1 && plateLabel.charAt(0) >= 0x2E80;
        float fontSize = singleCjk
            ? (compact ? 10.0f : 10.5f)
            : (plateLabel.length() >= 3 ? (compact ? 8.2f : 8.6f) : (compact ? 9.0f : 9.5f));
        float lh = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, fontSize);
        canvas.text(
            plateLabel,
            badgeRect.x(),
            badgeRect.y() + (badgeRect.height() - lh) * 0.5f,
            badgeRect.width(),
            FontRole.UI_BOLD,
            fontSize,
            ink,
            DrawCommand.TextAlign.CENTER,
            false
        );
    }
}
