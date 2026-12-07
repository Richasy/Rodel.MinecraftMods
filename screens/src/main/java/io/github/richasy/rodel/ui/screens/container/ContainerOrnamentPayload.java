package io.github.richasy.rodel.ui.screens.container;

/**
 * Immutable payload emitted via {@code SceneCanvas.customEffect} for Rodel's procedural GPU
 * workstation ornamentation and ambient aura layer inside frosted container slabs.
 *
 * <p>Rendered as a single zero-allocation RenderPearl SDF quad on both Vulkan 1.4 and OpenGL 3.3,
 * giving each Minecraft workstation an unmistakable engraved architectural motif and dual-tone
 * ambient radiance while preserving the unified sharp-0px frosted glass substrate.
 */
public record ContainerOrnamentPayload(
    int motifId,
    int panelRole,
    int auraPrimaryArgb,
    int auraSecondaryArgb,
    int motifColorArgb,
    float auraIntensity,
    float motifIntensity,
    boolean lightTheme
) {
    public static final String EFFECT_ID = "rodel:container_ornament";

    public static final int ROLE_HERO = 0;
    public static final int ROLE_SUPPORT = 1;
    public static final int ROLE_HEADER = 2;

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
}
