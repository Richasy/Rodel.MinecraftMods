package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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
 * Reusable pure-Java frosted architectural slab for in-game overlays and functional editors.
 * Renders a sealed 0px frosted glass plate ({@code localBlur} inset 2px), optional procedural GPU
 * SDF ornament &amp; dual-tone ambient aura ({@link ContainerOrnamentPayload}), hairline bevel rim,
 * and optional top/left architectural accent stripe. High-Contrast mode renders strictly solid
 * vector borders with blur, Reveal, shadows, and decorative auras disabled.
 */
public final class InGameOrnamentSlab extends UiNode<InGameOrnamentSlab> {
    private int motifId = -1;
    private int panelRole = ContainerOrnamentPayload.ROLE_HERO;
    private @Nullable Function<UiTheme, Integer> accentPrimaryResolver;
    private @Nullable Function<UiTheme, Integer> accentSecondaryResolver;
    private float auraIntensity = 0.72f;
    private float motifIntensity = 0.70f;
    private boolean topCrownBar;
    private boolean leftAccentBar;
    private boolean elevatedShadow = true;

    public InGameOrnamentSlab motif(int motifId, int panelRole) {
        this.motifId = motifId;
        this.panelRole = panelRole;
        markVisualDirty();
        return this;
    }

    public InGameOrnamentSlab accent(
        @Nullable Function<UiTheme, Integer> primary,
        @Nullable Function<UiTheme, Integer> secondary
    ) {
        this.accentPrimaryResolver = primary;
        this.accentSecondaryResolver = secondary;
        markVisualDirty();
        return this;
    }

    public InGameOrnamentSlab intensities(float aura, float motif) {
        this.auraIntensity = Math.max(0f, Math.min(1f, aura));
        this.motifIntensity = Math.max(0f, Math.min(1f, motif));
        markVisualDirty();
        return this;
    }

    public InGameOrnamentSlab topCrownBar(boolean enabled) {
        this.topCrownBar = enabled;
        markVisualDirty();
        return this;
    }

    public InGameOrnamentSlab leftAccentBar(boolean enabled) {
        this.leftAccentBar = enabled;
        markVisualDirty();
        return this;
    }

    public InGameOrnamentSlab elevatedShadow(boolean enabled) {
        this.elevatedShadow = enabled;
        markVisualDirty();
        return this;
    }

    static void requestRepaint(io.github.richasy.rodel.ui.core.layout.UiNode<?> node) {
        io.github.richasy.rodel.ui.core.layout.UiRoot r = node.root();
        if (r != null) {
            r.markVisualDirty();
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect b = bounds();
        if (b.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float radius = theme.cornerRadius();
        int accentPrimary = accentPrimaryResolver != null ? accentPrimaryResolver.apply(theme) : theme.primary();
        int accentSecondary = accentSecondaryResolver != null ? accentSecondaryResolver.apply(theme) : accentPrimary;

        if (theme.isHighContrast()) {
            canvas.surface(b, radius, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            if (topCrownBar) {
                canvas.surface(
                    new Rect(b.x() + 1.5f, b.y() + 1.5f, Math.max(0f, b.width() - 3f), 3f),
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
            if (leftAccentBar) {
                canvas.surface(
                    new Rect(b.x() + 1.5f, b.y() + 1.5f, 3f, Math.max(0f, b.height() - 3f)),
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

        if (elevatedShadow) {
            int shadowCol = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.28f : 0.62f);
            canvas.emit(new DrawCommand.Shadow(b, radius, 14f, 0f, 0f, 5f, shadowCol, false, true));
        }

        // Sealed frosted glass backdrop inset 2px with zero outer fog spill.
        Rect blurRect = new Rect(
            b.x() + 2f,
            b.y() + 2f,
            Math.max(1f, b.width() - 4f),
            Math.max(1f, b.height() - 4f)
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

        // Emit zero-texture procedural SDF ornament inside the glass slab (strictly after blur + fill).
        if (motifId >= 0) {
            Rect innerOrnament = new Rect(
                b.x() + 1f,
                b.y() + 1f,
                Math.max(1f, b.width() - 2f),
                Math.max(1f, b.height() - 2f)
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
                auraIntensity,
                motifIntensity,
                theme.isLight()
            );
            canvas.customEffect(innerOrnament, ContainerOrnamentPayload.EFFECT_ID, payload);
        }

        if (topCrownBar) {
            canvas.surface(
                new Rect(b.x() + 1f, b.y() + 1f, Math.max(0f, b.width() - 2f), 2.5f),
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
        if (leftAccentBar) {
            canvas.surface(
                new Rect(b.x() + 1f, b.y() + 1f, 3f, Math.max(0f, b.height() - 2f)),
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
}
