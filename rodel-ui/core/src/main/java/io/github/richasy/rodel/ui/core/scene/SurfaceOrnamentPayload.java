package io.github.richasy.rodel.ui.core.scene;

import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Public immutable payload emitted via {@link SceneCanvas#customEffect} for Rodel UI's
 * procedural GPU SDF surface ornamentation and dual-tone ambient aura layer.
 *
 * <p>Consumed by both internal frosted panels and external mods depending only on
 * {@code :core} and {@code :fabric-runtime}. Pass {@link #MOTIF_NONE} to render a pure
 * customizable ambient aura without engraved linework.
 */
public record SurfaceOrnamentPayload(
    int motifId,
    int panelRole,
    int auraPrimaryArgb,
    int auraSecondaryArgb,
    int motifColorArgb,
    float auraIntensity,
    float motifIntensity,
    boolean lightTheme
) {
    public static final String EFFECT_ID = "rodel:surface_ornament";

    public static final int ROLE_HERO = 0;
    public static final int ROLE_SUPPORT = 1;
    public static final int ROLE_HEADER = 2;

    /** Renders only the customizable ambient aura without a motif engraving. */
    public static final int MOTIF_NONE = -1;

    public static final int MOTIF_STUDIO_DRAFTING = 0;
    public static final int MOTIF_BLUEPRINT_RULER = 1;
    public static final int MOTIF_COFFERED_BRASS = 2;
    public static final int MOTIF_END_PURPUR_LATTICE = 3;
    public static final int MOTIF_REDSTONE_CIRCUIT = 4;
    public static final int MOTIF_THERMAL_HEARTH = 5;
    public static final int MOTIF_ALCHEMY_SIGIL = 6;
    public static final int MOTIF_FORGED_GUILLOCHE = 7;
    public static final int MOTIF_ARMOR_TRIM_FRET = 8;
    public static final int MOTIF_ARCANE_ASTROLABE = 9;
    public static final int MOTIF_BEACON_PRISM = 10;
    public static final int MOTIF_TAPESTRY_TWILL = 11;
    public static final int MOTIF_NAUTICAL_CHART = 12;
    public static final int MOTIF_MERCANTILE_EMERALD = 13;
    public static final int MOTIF_EQUESTRIAN_QUILT = 14;
    public static final int MOTIF_NAUTILUS_SPIRAL = 15;
    public static final int MOTIF_FOLIO_BOOK = 16;
    public static final int MOTIF_TIMBER_GRAIN = 17;
    public static final int MOTIF_COMMAND_CONSOLE = 18;
    public static final int MOTIF_STRUCTURAL_WIREFRAME = 19;
    public static final int MOTIF_REALMS_CROWN = 20;
    public static final int MOTIF_NETWORK_SIGNAL = 21;
    public static final int MOTIF_ADVANCEMENT_STAR = 22;
    public static final int MOTIF_DEATH_OBELISK = 23;
    /** Precision isometric cube emblem and workshop drafting brackets for tools and equipment. */
    public static final int MOTIF_ISOMETRIC_CUBE = 24;
    /** Four-point celestial sparkle constellation and orbital nodes for assistant and arcane surfaces. */
    public static final int MOTIF_CONSTELLATION_SPARK = 25;

    public static SurfaceOrnamentPayload of(
        int motifId,
        int panelRole,
        int auraPrimaryArgb,
        int auraSecondaryArgb,
        UiTheme theme,
        float auraIntensity,
        float motifIntensity
    ) {
        int motifTint = ColorUtil.lerp(auraPrimaryArgb, theme.ink(), theme.isLight() ? 0.22f : 0.18f);
        return new SurfaceOrnamentPayload(
            motifId,
            panelRole,
            auraPrimaryArgb,
            auraSecondaryArgb,
            motifTint,
            clamp01(auraIntensity),
            motifId < 0 ? 0f : clamp01(motifIntensity),
            theme.isLight()
        );
    }

    public static SurfaceOrnamentPayload auraOnly(
        int panelRole,
        int auraPrimaryArgb,
        int auraSecondaryArgb,
        UiTheme theme,
        float auraIntensity
    ) {
        return new SurfaceOrnamentPayload(
            MOTIF_NONE,
            panelRole,
            auraPrimaryArgb,
            auraSecondaryArgb,
            auraPrimaryArgb,
            clamp01(auraIntensity),
            0f,
            theme.isLight()
        );
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
