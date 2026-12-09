package io.github.richasy.rodel.ui.core.theme;

import java.util.Locale;

/**
 * Curated theme token bundle for non-container in-game screens (F3 overlays, books &amp; lectern,
 * 13 wood sign materials, technical blocks) and edge overlays (loading splash &amp; bundle tooltip)
 * across Dark, Light, and High-Contrast themes.
 */
public record InGamePalette(
    int modeCreative,
    int modeSurvival,
    int modeAdventure,
    int modeSpectator,
    int folioAccent,
    int folioRule,
    int folioLink,
    int folioWellSurface,
    int folioWellBorder,
    int commandImpulse,
    int commandChain,
    int commandRepeat,
    int structureAccent,
    int jigsawAccent,
    int testStart,
    int testLog,
    int testFail,
    int testAccept,
    int splashCanvas,
    int splashLogoTint,
    int splashTrack,
    int splashFill,
    int splashBorder,
    int bundleSlotFill,
    int bundleSlotBorder,
    int bundleSelectedFill,
    int bundleSelectedBorder,
    int bundleBarTrack,
    int bundleBarFill,
    int bundleBarFull,
    SignWoodTone woodOak,
    SignWoodTone woodSpruce,
    SignWoodTone woodBirch,
    SignWoodTone woodAcacia,
    SignWoodTone woodCherry,
    SignWoodTone woodJungle,
    SignWoodTone woodDarkOak,
    SignWoodTone woodPaleOak,
    SignWoodTone woodPoplar,
    SignWoodTone woodCrimson,
    SignWoodTone woodWarped,
    SignWoodTone woodMangrove,
    SignWoodTone woodBamboo
) {
    /**
     * Per-wood material color trio used for Sign &amp; Hanging Sign live preview plaques and timber
     * ornament aura across Dark, Light, and High-Contrast themes.
     */
    public record SignWoodTone(
        int plaqueTop,
        int plaqueBottom,
        int grainAccent,
        int borderTrim,
        int hangingChain
    ) {
        public static SignWoodTone lerp(SignWoodTone a, SignWoodTone b, float t) {
            float c = Math.max(0f, Math.min(1f, t));
            if (c <= 0f) {
                return a;
            }
            if (c >= 1f) {
                return b;
            }
            return new SignWoodTone(
                ColorUtil.lerp(a.plaqueTop, b.plaqueTop, c),
                ColorUtil.lerp(a.plaqueBottom, b.plaqueBottom, c),
                ColorUtil.lerp(a.grainAccent, b.grainAccent, c),
                ColorUtil.lerp(a.borderTrim, b.borderTrim, c),
                ColorUtil.lerp(a.hangingChain, b.hangingChain, c)
            );
        }
    }

    /**
     * Resolves the curated material tone for any Minecraft 26.3 {@code WoodType} registry name.
     */
    public SignWoodTone woodTone(String woodTypeName) {
        if (woodTypeName == null || woodTypeName.isBlank()) {
            return woodOak;
        }
        String key = woodTypeName.toLowerCase(Locale.ROOT);
        int colon = key.indexOf(':');
        if (colon >= 0 && colon + 1 < key.length()) {
            key = key.substring(colon + 1);
        }
        return switch (key) {
            case "spruce" -> woodSpruce;
            case "birch" -> woodBirch;
            case "acacia" -> woodAcacia;
            case "cherry" -> woodCherry;
            case "jungle" -> woodJungle;
            case "dark_oak" -> woodDarkOak;
            case "pale_oak" -> woodPaleOak;
            case "poplar" -> woodPoplar;
            case "crimson" -> woodCrimson;
            case "warped" -> woodWarped;
            case "mangrove" -> woodMangrove;
            case "bamboo" -> woodBamboo;
            default -> woodOak;
        };
    }

    /**
     * Smoothly interpolates all in-game screen and edge-overlay tokens between two themes.
     */
    public static InGamePalette lerp(InGamePalette a, InGamePalette b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        if (c <= 0f) {
            return a;
        }
        if (c >= 1f) {
            return b;
        }
        return new InGamePalette(
            ColorUtil.lerp(a.modeCreative, b.modeCreative, c),
            ColorUtil.lerp(a.modeSurvival, b.modeSurvival, c),
            ColorUtil.lerp(a.modeAdventure, b.modeAdventure, c),
            ColorUtil.lerp(a.modeSpectator, b.modeSpectator, c),
            ColorUtil.lerp(a.folioAccent, b.folioAccent, c),
            ColorUtil.lerp(a.folioRule, b.folioRule, c),
            ColorUtil.lerp(a.folioLink, b.folioLink, c),
            ColorUtil.lerp(a.folioWellSurface, b.folioWellSurface, c),
            ColorUtil.lerp(a.folioWellBorder, b.folioWellBorder, c),
            ColorUtil.lerp(a.commandImpulse, b.commandImpulse, c),
            ColorUtil.lerp(a.commandChain, b.commandChain, c),
            ColorUtil.lerp(a.commandRepeat, b.commandRepeat, c),
            ColorUtil.lerp(a.structureAccent, b.structureAccent, c),
            ColorUtil.lerp(a.jigsawAccent, b.jigsawAccent, c),
            ColorUtil.lerp(a.testStart, b.testStart, c),
            ColorUtil.lerp(a.testLog, b.testLog, c),
            ColorUtil.lerp(a.testFail, b.testFail, c),
            ColorUtil.lerp(a.testAccept, b.testAccept, c),
            ColorUtil.lerp(a.splashCanvas, b.splashCanvas, c),
            ColorUtil.lerp(a.splashLogoTint, b.splashLogoTint, c),
            ColorUtil.lerp(a.splashTrack, b.splashTrack, c),
            ColorUtil.lerp(a.splashFill, b.splashFill, c),
            ColorUtil.lerp(a.splashBorder, b.splashBorder, c),
            ColorUtil.lerp(a.bundleSlotFill, b.bundleSlotFill, c),
            ColorUtil.lerp(a.bundleSlotBorder, b.bundleSlotBorder, c),
            ColorUtil.lerp(a.bundleSelectedFill, b.bundleSelectedFill, c),
            ColorUtil.lerp(a.bundleSelectedBorder, b.bundleSelectedBorder, c),
            ColorUtil.lerp(a.bundleBarTrack, b.bundleBarTrack, c),
            ColorUtil.lerp(a.bundleBarFill, b.bundleBarFill, c),
            ColorUtil.lerp(a.bundleBarFull, b.bundleBarFull, c),
            SignWoodTone.lerp(a.woodOak, b.woodOak, c),
            SignWoodTone.lerp(a.woodSpruce, b.woodSpruce, c),
            SignWoodTone.lerp(a.woodBirch, b.woodBirch, c),
            SignWoodTone.lerp(a.woodAcacia, b.woodAcacia, c),
            SignWoodTone.lerp(a.woodCherry, b.woodCherry, c),
            SignWoodTone.lerp(a.woodJungle, b.woodJungle, c),
            SignWoodTone.lerp(a.woodDarkOak, b.woodDarkOak, c),
            SignWoodTone.lerp(a.woodPaleOak, b.woodPaleOak, c),
            SignWoodTone.lerp(a.woodPoplar, b.woodPoplar, c),
            SignWoodTone.lerp(a.woodCrimson, b.woodCrimson, c),
            SignWoodTone.lerp(a.woodWarped, b.woodWarped, c),
            SignWoodTone.lerp(a.woodMangrove, b.woodMangrove, c),
            SignWoodTone.lerp(a.woodBamboo, b.woodBamboo, c)
        );
    }
}
