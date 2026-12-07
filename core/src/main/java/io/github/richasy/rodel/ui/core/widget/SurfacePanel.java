package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/**
 * RMCL floating architectural surface panel with translucent acrylic or localized in-game blur
 * backdrop, crisp 1px outer edge, shallow micro-bevel, analytical drop shadow, and optional
 * customizable GPU SDF aura &amp; motif ornamentation.
 */
public final class SurfacePanel extends UiNode<SurfacePanel> {
    /**
     * Extension callback invoked after glass &amp; optional GPU ornament rendering and before child
     * nodes, allowing external mods to paint bespoke decorative motifs or custom shader effects.
     */
    @FunctionalInterface
    public interface OrnamentPainter {
        void paint(SceneCanvas canvas, UiTheme theme, Rect bounds);
    }

    private boolean acrylic = true;
    private boolean localBlur;
    private boolean elevatedShadow = true;
    private @Nullable Float cornerRadiusOverride;
    private float surfaceAlphaScale = 1f;
    private boolean ornamentEnabled;
    private int ornamentMotifId = SurfaceOrnamentPayload.MOTIF_NONE;
    private int ornamentRole = SurfaceOrnamentPayload.ROLE_HERO;
    private @Nullable Function<UiTheme, Integer> auraPrimaryResolver;
    private @Nullable Function<UiTheme, Integer> auraSecondaryResolver;
    private @Nullable Function<UiTheme, Integer> motifColorResolver;
    private float auraIntensity = 0.65f;
    private float motifIntensity = 0.62f;
    private boolean topCrownBar;
    private float topCrownThickness = 2.0f;
    private boolean leftAccentBar;
    private @Nullable OrnamentPainter customOrnamentPainter;

    public SurfacePanel acrylic(boolean acrylic) {
        this.acrylic = acrylic;
        markVisualDirty();
        return this;
    }

    /**
     * Uses sealed 2px-inset localized backdrop blur over live 3D gameplay instead of screen-space
     * acrylic sampling.
     */
    public SurfacePanel localBlur(boolean localBlur) {
        this.localBlur = localBlur;
        markVisualDirty();
        return this;
    }

    public SurfacePanel elevatedShadow(boolean elevatedShadow) {
        this.elevatedShadow = elevatedShadow;
        markVisualDirty();
        return this;
    }

    public SurfacePanel cornerRadius(float radius) {
        this.cornerRadiusOverride = radius;
        markVisualDirty();
        return this;
    }

    public SurfacePanel surfaceAlpha(float alphaScale) {
        this.surfaceAlphaScale = Math.max(0f, Math.min(1f, alphaScale));
        markVisualDirty();
        return this;
    }

    /**
     * Enables Rodel UI's procedural GPU SDF aura and optional motif engraving inside this panel.
     * Pass {@link SurfaceOrnamentPayload#MOTIF_NONE} to render only the customizable ambient aura.
     */
    public SurfacePanel ornament(int motifId, int panelRole) {
        this.ornamentEnabled = true;
        this.ornamentMotifId = motifId;
        this.ornamentRole = panelRole;
        markVisualDirty();
        return this;
    }

    /** Enables a customizable dual-tone ambient aura without an engraved motif. */
    public SurfacePanel auraOnly(int panelRole) {
        return ornament(SurfaceOrnamentPayload.MOTIF_NONE, panelRole);
    }

    public SurfacePanel clearOrnament() {
        this.ornamentEnabled = false;
        this.ornamentMotifId = SurfaceOrnamentPayload.MOTIF_NONE;
        markVisualDirty();
        return this;
    }

    public SurfacePanel ornamentColors(
        @Nullable Function<UiTheme, Integer> primary,
        @Nullable Function<UiTheme, Integer> secondary
    ) {
        this.auraPrimaryResolver = primary;
        this.auraSecondaryResolver = secondary;
        markVisualDirty();
        return this;
    }

    public SurfacePanel motifColor(@Nullable Function<UiTheme, Integer> motifColor) {
        this.motifColorResolver = motifColor;
        markVisualDirty();
        return this;
    }

    public SurfacePanel ornamentIntensities(float auraIntensity, float motifIntensity) {
        this.auraIntensity = Math.max(0f, Math.min(1f, auraIntensity));
        this.motifIntensity = Math.max(0f, Math.min(1f, motifIntensity));
        markVisualDirty();
        return this;
    }

    public SurfacePanel topCrownBar(boolean enabled) {
        this.topCrownBar = enabled;
        markVisualDirty();
        return this;
    }

    public SurfacePanel topCrownThickness(float thicknessPx) {
        this.topCrownThickness = Math.max(1f, thicknessPx);
        markVisualDirty();
        return this;
    }

    public SurfacePanel leftAccentBar(boolean enabled) {
        this.leftAccentBar = enabled;
        markVisualDirty();
        return this;
    }

    /**
     * Registers an optional custom painter invoked inside this panel's surface bounds (suppressed
     * automatically in High-Contrast mode) for bespoke mod-defined patterns or custom effects.
     */
    public SurfacePanel customOrnament(@Nullable OrnamentPainter painter) {
        this.customOrnamentPainter = painter;
        markVisualDirty();
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect b = bounds();
        if (b.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float radius = theme.isHighContrast() ? 0f
            : (cornerRadiusOverride != null ? cornerRadiusOverride : theme.cornerRadius());
        if (localBlur) {
            renderLocalBlurSubstrate(canvas, theme, b, radius);
        } else {
            if (elevatedShadow && !theme.isHighContrast()) {
                canvas.shadow(b, radius, 12f, 0f, 0f, 6f, theme.shadow(), false, true);
            }
            boolean useRealAcrylic = acrylic && !theme.isHighContrast() && theme.acrylicBlurRadius() > 0f;
            if (useRealAcrylic) {
                int tint = ColorUtil.withAlpha(theme.surface(), 0.72f * surfaceAlphaScale);
                canvas.acrylic(b, radius, tint, theme.acrylicBlurRadius());
                // Draw crisp border & shallow bevel overlay on top of the frosted glass.
                canvas.surface(
                    b,
                    radius,
                    ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.16f),
                    ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.08f),
                    1f,
                    theme.edge(),
                    BevelStyle.RAISED,
                    theme.bevelHighlight(),
                    theme.bevelShadow(),
                    0
                );
            } else {
                canvas.surface(
                    b,
                    radius,
                    theme.surfaceTopSheen(),
                    theme.surfaceBottomSheen(),
                    1f,
                    theme.edge(),
                    theme.isHighContrast() ? BevelStyle.FLAT : BevelStyle.RAISED,
                    theme.bevelHighlight(),
                    theme.bevelShadow(),
                    0
                );
            }
        }

        int accentPrimary = auraPrimaryResolver != null ? auraPrimaryResolver.apply(theme) : theme.primary();
        int accentSecondary = auraSecondaryResolver != null ? auraSecondaryResolver.apply(theme) : accentPrimary;

        if (ornamentEnabled && !theme.isHighContrast() && b.width() > 4f && b.height() > 4f) {
            Rect inner = new Rect(
                b.x() + 1f,
                b.y() + 1f,
                Math.max(1f, b.width() - 2f),
                Math.max(1f, b.height() - 2f)
            );
            int motifTint = motifColorResolver != null
                ? motifColorResolver.apply(theme)
                : ColorUtil.lerp(accentPrimary, theme.ink(), theme.isLight() ? 0.22f : 0.18f);
            SurfaceOrnamentPayload payload = new SurfaceOrnamentPayload(
                ornamentMotifId,
                ornamentRole,
                accentPrimary,
                accentSecondary,
                motifTint,
                auraIntensity,
                ornamentMotifId < 0 ? 0f : motifIntensity,
                theme.isLight()
            );
            canvas.customEffect(inner, SurfaceOrnamentPayload.EFFECT_ID, payload);
        }

        if (customOrnamentPainter != null && !theme.isHighContrast() && b.width() > 4f && b.height() > 4f) {
            Rect inner = new Rect(
                b.x() + 1f,
                b.y() + 1f,
                Math.max(1f, b.width() - 2f),
                Math.max(1f, b.height() - 2f)
            );
            customOrnamentPainter.paint(canvas, theme, inner);
        }

        if ((topCrownBar || leftAccentBar) && b.width() > 4f && b.height() > 4f) {
            renderAccentStripes(canvas, theme, b, accentPrimary, accentSecondary);
        }
    }

    private void renderLocalBlurSubstrate(SceneCanvas canvas, UiTheme theme, Rect b, float radius) {
        if (theme.isHighContrast()) {
            canvas.surface(b, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        if (elevatedShadow) {
            int shadowCol = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.28f : 0.62f);
            canvas.emit(new DrawCommand.Shadow(b, radius, 14f, 0f, 0f, 5f, shadowCol, false, true));
        }
        Rect blurRect = new Rect(
            b.x() + 2f,
            b.y() + 2f,
            Math.max(1f, b.width() - 4f),
            Math.max(1f, b.height() - 4f)
        );
        HudPalette hud = theme.hud();
        float blurTintAlpha = (theme.isLight() ? 0.86f : 0.74f) * surfaceAlphaScale;
        canvas.localBlur(blurRect, 1f, 0.92f, hud.blurTint(), blurTintAlpha, theme.isLight());

        int fillTop = ColorUtil.withAlpha(theme.surfaceTopSheen(), (theme.isLight() ? 0.86f : 0.78f) * surfaceAlphaScale);
        int fillBot = ColorUtil.withAlpha(theme.surfaceBottomSheen(), (theme.isLight() ? 0.90f : 0.84f) * surfaceAlphaScale);
        int border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.78f : 0.66f);
        canvas.surface(
            b,
            radius,
            fillTop,
            fillBot,
            1f,
            border,
            BevelStyle.RAISED,
            ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.55f : 0.24f),
            ColorUtil.withAlpha(theme.bevelShadow(), theme.isLight() ? 0.16f : 0.42f),
            0
        );
    }

    private void renderAccentStripes(
        SceneCanvas canvas,
        UiTheme theme,
        Rect b,
        int accentPrimary,
        int accentSecondary
    ) {
        if (theme.isHighContrast()) {
            if (topCrownBar) {
                canvas.surface(
                    new Rect(b.x() + 1.5f, b.y() + 1.5f, Math.max(0f, b.width() - 3f), 3f),
                    0f, theme.focus(), theme.focus(), 0f, 0, BevelStyle.FLAT, 0, 0, 0
                );
            }
            if (leftAccentBar) {
                canvas.surface(
                    new Rect(b.x() + 1.5f, b.y() + 1.5f, 3f, Math.max(0f, b.height() - 3f)),
                    0f, theme.focus(), theme.focus(), 0f, 0, BevelStyle.FLAT, 0, 0, 0
                );
            }
            return;
        }
        if (topCrownBar) {
            canvas.surface(
                new Rect(b.x() + 1f, b.y() + 1f, Math.max(0f, b.width() - 2f), topCrownThickness),
                0f, accentPrimary, accentSecondary, 0f, 0, BevelStyle.FLAT, 0, 0, 0
            );
        }
        if (leftAccentBar) {
            canvas.surface(
                new Rect(b.x() + 1f, b.y() + 1f, 3f, Math.max(0f, b.height() - 2f)),
                0f, accentPrimary, accentSecondary, 0f, 0, BevelStyle.FLAT, 0, 0, 0
            );
        }
    }
}
