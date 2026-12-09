package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/**
 * Unified pure-Java architectural frosted glass surface with optional procedural GPU SDF motif
 * engraving ({@link ContainerOrnamentPayload}), dual-tone ambient aura, and semantic top/left
 * accent stripes.
 *
 * <p>Supports both {@link GlassMode#LOCAL_BLUR} (sealed 2px-inset local blur over live 3D scenes
 * for in-game overlays, editors, and Realms) and {@link GlassMode#ACRYLIC} (screen-space acrylic
 * blur over full-screen {@link LivingBackdropNode} scenes). High-Contrast mode always renders
 * solid vector borders with blur, shadows, and decorative auras disabled.
 */
public final class FrostedOrnamentSlab extends UiNode<FrostedOrnamentSlab> {
    /**
     * Substrate blur &amp; glass compositing mode.
     */
    public enum GlassMode {
        LOCAL_BLUR,
        ACRYLIC
    }

    private GlassMode glassMode = GlassMode.LOCAL_BLUR;
    private int motifId = -1;
    private int panelRole = ContainerOrnamentPayload.ROLE_HERO;
    private @Nullable Function<UiTheme, Integer> accentPrimaryResolver;
    private @Nullable Function<UiTheme, Integer> accentSecondaryResolver;
    private float auraIntensity = 0.72f;
    private float motifIntensity = 0.70f;
    private boolean topCrownBar;
    private float topCrownThickness = 2.5f;
    private boolean leftAccentBar;
    private boolean elevatedShadow = true;
    private boolean topSpecular = true;
    private float acrylicLightAlpha = 0.84f;
    private float acrylicDarkAlpha = 0.74f;
    private float borderAlpha = 0.75f;
    private boolean popoverSurfaceInHighContrast;
    private boolean criticalHighContrastBorder;

    public FrostedOrnamentSlab() {
        column();
    }

    public static FrostedOrnamentSlab localBlur() {
        return new FrostedOrnamentSlab().glassMode(GlassMode.LOCAL_BLUR);
    }

    public static FrostedOrnamentSlab acrylic() {
        return new FrostedOrnamentSlab()
            .glassMode(GlassMode.ACRYLIC)
            .topCrownThickness(2.0f);
    }

    public FrostedOrnamentSlab glassMode(GlassMode mode) {
        this.glassMode = mode != null ? mode : GlassMode.LOCAL_BLUR;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab motif(int motifId, int panelRole) {
        this.motifId = motifId;
        this.panelRole = panelRole;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab clearMotif() {
        this.motifId = -1;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab accent(
        @Nullable Function<UiTheme, Integer> primary,
        @Nullable Function<UiTheme, Integer> secondary
    ) {
        this.accentPrimaryResolver = primary;
        this.accentSecondaryResolver = secondary;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab intensities(float aura, float motif) {
        this.auraIntensity = Math.max(0f, Math.min(1f, aura));
        this.motifIntensity = Math.max(0f, Math.min(1f, motif));
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab topCrownBar(boolean enabled) {
        this.topCrownBar = enabled;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab topCrownThickness(float px) {
        this.topCrownThickness = Math.max(1f, px);
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab leftAccentBar(boolean enabled) {
        this.leftAccentBar = enabled;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab elevatedShadow(boolean enabled) {
        this.elevatedShadow = enabled;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab topSpecular(boolean enabled) {
        this.topSpecular = enabled;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab surfaceOpacity(float lightAlpha, float darkAlpha) {
        this.acrylicLightAlpha = Math.max(0.1f, Math.min(1f, lightAlpha));
        this.acrylicDarkAlpha = Math.max(0.1f, Math.min(1f, darkAlpha));
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab borderAlpha(float alpha) {
        this.borderAlpha = Math.max(0.1f, Math.min(1f, alpha));
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab popoverHighContrast(boolean enabled) {
        this.popoverSurfaceInHighContrast = enabled;
        markVisualDirty();
        return this;
    }

    public FrostedOrnamentSlab criticalHighContrastBorder(boolean enabled) {
        this.criticalHighContrastBorder = enabled;
        markVisualDirty();
        return this;
    }

    public static void requestRepaint(UiNode<?> node) {
        UiRoot r = node.root();
        if (r != null) {
            r.markVisualDirty();
        }
    }

    /**
     * Paints a standard Acrylic glass substrate over a {@link LivingBackdropNode} scene.
     */
    public static void paintAcrylicGlass(
        SceneCanvas canvas,
        UiTheme theme,
        Rect bounds,
        boolean elevatedShadow,
        float lightAlpha,
        float darkAlpha,
        float borderAlpha,
        boolean topSpecular
    ) {
        paintAcrylicGlass(
            canvas,
            theme,
            bounds,
            elevatedShadow,
            lightAlpha,
            darkAlpha,
            borderAlpha,
            topSpecular,
            false,
            false
        );
    }

    public static void paintAcrylicGlass(
        SceneCanvas canvas,
        UiTheme theme,
        Rect bounds,
        boolean elevatedShadow,
        float lightAlpha,
        float darkAlpha,
        float borderAlpha,
        boolean topSpecular,
        boolean popoverHighContrast,
        boolean criticalHighContrastBorder
    ) {
        if (bounds.isEmpty()) {
            return;
        }
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        if (theme.isHighContrast()) {
            int surf = popoverHighContrast ? theme.semantics().popoverSurface() : theme.surface();
            int edge = criticalHighContrastBorder
                ? theme.semantics().critical()
                : (popoverHighContrast ? theme.semantics().popoverBorder() : theme.edge());
            canvas.surface(bounds, 0f, surf, surf, 1.5f, edge, BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        if (elevatedShadow) {
            canvas.shadow(
                bounds,
                radius,
                16f,
                0f,
                0f,
                6f,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.30f : 0.48f),
                false,
                false
            );
        }
        int border = ColorUtil.withAlpha(theme.edge(), borderAlpha);
        if (theme.acrylicBlurRadius() > 0f) {
            int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? lightAlpha : darkAlpha);
            canvas.acrylic(bounds, radius, glassTint, theme.acrylicBlurRadius());
            canvas.surface(bounds, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        } else {
            int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? Math.min(0.95f, lightAlpha + 0.08f) : Math.min(0.92f, darkAlpha + 0.12f));
            canvas.surface(bounds, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
        if (topSpecular && bounds.width() > 2f && bounds.height() > 2f) {
            int spec = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.34f);
            canvas.surface(
                new Rect(bounds.x() + 1f, bounds.y() + 1f, bounds.width() - 2f, 1f),
                0f,
                spec,
                spec,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
    }

    /**
     * Paints a sealed 2px-inset {@code localBlur} glass substrate over live 3D gameplay.
     */
    public static void paintLocalBlurGlass(
        SceneCanvas canvas,
        UiTheme theme,
        Rect bounds,
        boolean elevatedShadow
    ) {
        if (bounds.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(bounds, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        if (elevatedShadow) {
            int shadowCol = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.28f : 0.62f);
            canvas.emit(new DrawCommand.Shadow(bounds, radius, 14f, 0f, 0f, 5f, shadowCol, false, true));
        }
        Rect blurRect = new Rect(
            bounds.x() + 2f,
            bounds.y() + 2f,
            Math.max(1f, bounds.width() - 4f),
            Math.max(1f, bounds.height() - 4f)
        );
        HudPalette hud = theme.hud();
        float blurTintAlpha = theme.isLight() ? 0.86f : 0.74f;
        canvas.localBlur(blurRect, 1f, 0.92f, hud.blurTint(), blurTintAlpha, theme.isLight());

        int fillTop = theme.isLight()
            ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.86f)
            : ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.78f);
        int fillBot = theme.isLight()
            ? ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.90f)
            : ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.84f);
        int border = theme.isLight()
            ? ColorUtil.withAlpha(theme.edge(), 0.78f)
            : ColorUtil.withAlpha(theme.edge(), 0.66f);
        canvas.surface(
            bounds,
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

    /**
     * Emits the zero-texture procedural SDF ornament &amp; ambient aura quad strictly inside the
     * glass surface bounds. Automatically suppressed in High-Contrast mode.
     */
    public static void paintOrnamentOverlay(
        SceneCanvas canvas,
        UiTheme theme,
        Rect bounds,
        int motifId,
        int panelRole,
        int accentPrimary,
        int accentSecondary,
        float auraIntensity,
        float motifIntensity
    ) {
        if (theme.isHighContrast() || motifId < 0 || bounds.width() <= 4f || bounds.height() <= 4f) {
            return;
        }
        Rect innerOrnament = new Rect(
            bounds.x() + 1f,
            bounds.y() + 1f,
            Math.max(1f, bounds.width() - 2f),
            Math.max(1f, bounds.height() - 2f)
        );
        int motifTint = theme.isLight()
            ? ColorUtil.lerp(accentPrimary, theme.ink(), 0.22f)
            : ColorUtil.lerp(accentPrimary, theme.ink(), 0.18f);
        ContainerOrnamentPayload payload = new ContainerOrnamentPayload(
            motifId,
            panelRole,
            accentPrimary,
            accentSecondary,
            motifTint,
            Math.max(0f, Math.min(1f, auraIntensity)),
            Math.max(0f, Math.min(1f, motifIntensity)),
            theme.isLight()
        );
        canvas.customEffect(innerOrnament, ContainerOrnamentPayload.EFFECT_ID, payload);
    }

    /**
     * Paints optional top crown hairline and/or left accent stripe inside {@code bounds}.
     */
    public static void paintAccentStripes(
        SceneCanvas canvas,
        UiTheme theme,
        Rect bounds,
        int accentPrimary,
        int accentSecondary,
        boolean topCrown,
        float topThickness,
        boolean leftBar
    ) {
        if (bounds.width() <= 4f || bounds.height() <= 4f) {
            return;
        }
        if (theme.isHighContrast()) {
            if (topCrown) {
                canvas.surface(
                    new Rect(bounds.x() + 1.5f, bounds.y() + 1.5f, Math.max(0f, bounds.width() - 3f), 3f),
                    0f,
                    theme.focus(),
                    theme.focus(),
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
            if (leftBar) {
                canvas.surface(
                    new Rect(bounds.x() + 1.5f, bounds.y() + 1.5f, 3f, Math.max(0f, bounds.height() - 3f)),
                    0f,
                    theme.focus(),
                    theme.focus(),
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
            return;
        }
        if (topCrown) {
            canvas.surface(
                new Rect(bounds.x() + 1f, bounds.y() + 1f, Math.max(0f, bounds.width() - 2f), topThickness),
                0f,
                accentPrimary,
                accentSecondary,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
        if (leftBar) {
            canvas.surface(
                new Rect(bounds.x() + 1f, bounds.y() + 1f, 3f, Math.max(0f, bounds.height() - 2f)),
                0f,
                accentPrimary,
                accentSecondary,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect b = bounds();
        if (b.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        int accentPrimary = accentPrimaryResolver != null ? accentPrimaryResolver.apply(theme) : theme.primary();
        int accentSecondary = accentSecondaryResolver != null ? accentSecondaryResolver.apply(theme) : accentPrimary;

        if (glassMode == GlassMode.ACRYLIC) {
            paintAcrylicGlass(
                canvas,
                theme,
                b,
                elevatedShadow,
                acrylicLightAlpha,
                acrylicDarkAlpha,
                borderAlpha,
                topSpecular && !topCrownBar,
                popoverSurfaceInHighContrast,
                criticalHighContrastBorder
            );
        } else {
            paintLocalBlurGlass(canvas, theme, b, elevatedShadow);
        }

        if (motifId >= 0) {
            paintOrnamentOverlay(
                canvas,
                theme,
                b,
                motifId,
                panelRole,
                accentPrimary,
                accentSecondary,
                auraIntensity,
                motifIntensity
            );
        }

        if (topCrownBar || leftAccentBar) {
            paintAccentStripes(
                canvas,
                theme,
                b,
                accentPrimary,
                accentSecondary,
                topCrownBar,
                topCrownThickness,
                leftAccentBar
            );
        }
    }
}
