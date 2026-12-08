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
    private boolean customIntensities;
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
        this.customIntensities = true;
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
        int accentPrimary = auraPrimaryResolver != null ? auraPrimaryResolver.apply(theme) : theme.primary();
        int accentSecondary = auraSecondaryResolver != null ? auraSecondaryResolver.apply(theme) : accentPrimary;

        if (localBlur) {
            renderLocalBlurSubstrate(canvas, theme, b, radius, accentPrimary, accentSecondary);
        } else {
            if (elevatedShadow && !theme.isHighContrast()) {
                canvas.shadow(b, radius, 12f, 0f, 0f, 6f, theme.shadow(), false, true);
            }
            boolean useRealAcrylic = acrylic && !theme.isHighContrast() && theme.acrylicBlurRadius() > 0f;
            if (useRealAcrylic) {
                int tintedSurface = ornamentEnabled
                    ? ColorUtil.lerp(theme.surface(), accentPrimary, theme.isLight() ? 0.045f : 0.065f)
                    : theme.surface();
                int tint = ColorUtil.withAlpha(tintedSurface, 0.72f * surfaceAlphaScale);
                canvas.acrylic(b, radius, tint, theme.acrylicBlurRadius());
                // Draw crisp border & shallow bevel overlay on top of the frosted glass.
                canvas.surface(
                    b,
                    radius,
                    ColorUtil.withAlpha(
                        ornamentEnabled ? ColorUtil.lerp(theme.surfaceTopSheen(), accentPrimary, 0.14f) : theme.surfaceTopSheen(),
                        0.18f
                    ),
                    ColorUtil.withAlpha(
                        ornamentEnabled ? ColorUtil.lerp(theme.surfaceBottomSheen(), accentSecondary, 0.08f) : theme.surfaceBottomSheen(),
                        0.10f
                    ),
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

        if (ornamentEnabled && !theme.isHighContrast() && b.width() > 4f && b.height() > 4f) {
            Rect inner = new Rect(
                b.x() + 1.5f,
                b.y() + 1.5f,
                Math.max(1f, b.width() - 3f),
                Math.max(1f, b.height() - 3f)
            );
            int motifTint = motifColorResolver != null
                ? motifColorResolver.apply(theme)
                : (theme.isLight()
                    ? ColorUtil.lerp(accentPrimary, theme.ink(), 0.24f)
                    : ColorUtil.lerp(accentPrimary, theme.bevelHighlight(), 0.32f));
            float resolvedAura;
            float resolvedMotif;
            if (customIntensities) {
                resolvedAura = auraIntensity;
                resolvedMotif = motifIntensity;
            } else if (ornamentRole == SurfaceOrnamentPayload.ROLE_HERO) {
                resolvedAura = theme.isLight() ? 0.58f : 0.86f;
                resolvedMotif = theme.isLight() ? 0.72f : 0.84f;
            } else if (ornamentRole == SurfaceOrnamentPayload.ROLE_HEADER) {
                resolvedAura = theme.isLight() ? 0.44f : 0.68f;
                resolvedMotif = theme.isLight() ? 0.52f : 0.62f;
            } else {
                resolvedAura = theme.isLight() ? 0.28f : 0.38f;
                resolvedMotif = theme.isLight() ? 0.36f : 0.44f;
            }
            SurfaceOrnamentPayload payload = new SurfaceOrnamentPayload(
                ornamentMotifId,
                ornamentRole,
                accentPrimary,
                accentSecondary,
                motifTint,
                resolvedAura,
                ornamentMotifId < 0 ? 0f : resolvedMotif,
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

    private void renderLocalBlurSubstrate(
        SceneCanvas canvas,
        UiTheme theme,
        Rect b,
        float radius,
        int primaryAura,
        int secondaryAura
    ) {
        if (theme.isHighContrast()) {
            canvas.surface(b, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        if (elevatedShadow) {
            int shadowCol = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.22f : 0.56f);
            canvas.emit(new DrawCommand.Shadow(b, radius, 14f, 0f, 0f, 5f, shadowCol, false, true));
        }
        Rect blurRect = new Rect(
            b.x() + 2f,
            b.y() + 2f,
            Math.max(1f, b.width() - 4f),
            Math.max(1f, b.height() - 4f)
        );
        HudPalette hud = theme.hud();
        float blurTintAlpha = (theme.isLight() ? 0.24f : 0.20f) * surfaceAlphaScale;
        canvas.localBlur(blurRect, 1f, 0.92f, hud.blurTint(), blurTintAlpha, theme.isLight());

        boolean hero = ornamentEnabled && ornamentRole == SurfaceOrnamentPayload.ROLE_HERO;
        boolean header = ornamentEnabled && ornamentRole == SurfaceOrnamentPayload.ROLE_HEADER;
        float topTintMix = hero ? (theme.isLight() ? 0.085f : 0.115f) : (header ? 0.055f : (ornamentEnabled ? 0.030f : 0f));
        float botTintMix = hero ? (theme.isLight() ? 0.045f : 0.060f) : (ornamentEnabled ? 0.018f : 0f);
        int fillTop;
        int fillBot;
        if (theme.isLight()) {
            int baseTop = ColorUtil.lerp(theme.surface(), theme.bevelHighlight(), 0.24f);
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(baseTop, primaryAura, topTintMix), 0.74f * surfaceAlphaScale);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), secondaryAura, botTintMix), 0.81f * surfaceAlphaScale);
        } else {
            int baseTop = ColorUtil.lerp(theme.surface(), theme.ink(), 0.07f);
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(baseTop, primaryAura, topTintMix), 0.68f * surfaceAlphaScale);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), secondaryAura, botTintMix), 0.77f * surfaceAlphaScale);
        }
        int border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.76f : 0.64f);
        int bevelHi = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, 0.14f), 0.78f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, hero ? 0.24f : 0.12f), 0.26f);
        int bevelLo = ColorUtil.withAlpha(theme.bevelShadow(), theme.isLight() ? 0.16f : 0.44f);
        canvas.surface(
            b,
            radius,
            fillTop,
            fillBot,
            1f,
            border,
            BevelStyle.RAISED,
            bevelHi,
            bevelLo,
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
            Rect topRail = new Rect(b.x() + 1f, b.y() + 1f, Math.max(0f, b.width() - 2f), topCrownThickness);
            int railLeft = ColorUtil.withAlpha(accentPrimary, theme.isLight() ? 0.80f : 0.88f);
            int railRight = ColorUtil.withAlpha(accentSecondary, theme.isLight() ? 0.64f : 0.76f);
            canvas.shadeGradient(topRail, railLeft, railRight, true);
        }
        if (leftAccentBar) {
            canvas.surface(
                new Rect(b.x() + 1f, b.y() + 1f, 3f, Math.max(0f, b.height() - 2f)),
                0f,
                ColorUtil.withAlpha(accentPrimary, theme.isLight() ? 0.82f : 0.90f),
                ColorUtil.withAlpha(accentSecondary, theme.isLight() ? 0.64f : 0.76f),
                0f, 0, BevelStyle.FLAT, 0, 0, 0
            );
        }
    }
}
