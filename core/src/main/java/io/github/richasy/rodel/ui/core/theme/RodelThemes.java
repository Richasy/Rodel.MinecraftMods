package io.github.richasy.rodel.ui.core.theme;

/**
 * Canonical RMCL color palettes synchronized with LauncherAppearance and LauncherSurfaceMaterials.
 */
public final class RodelThemes {
    private RodelThemes() {}

    public static final UiTheme LIGHT = new UiTheme(
        ThemeMode.LIGHT,
        0xFF141B22, // ink (crisp architectural slate black)
        0xFF4C5766, // muted (cool neutral slate)
        0xFF7B8796, // quiet (soft neutral mist)
        0xF2F7F9FC, // surface (clean porcelain frosted white)
        0xF8FFFFFF, // surfaceTopSheen
        0xEEF0F4F9, // surfaceBottomSheen
        0xF5EBF0F7, // surfaceHover
        0xFFDCE3EE, // surfacePressed
        0xCCE8EDF4, // surfaceDisabled
        0xFF0E151D, // pressedInk
        0xFFDCE6F2, // selectionSurface
        0xFF141F2B, // selectionInk
        0x808A99AD, // edge (cool silver-slate hairline)
        0xCCAFB9C8, // buttonEdge (crisp cool architectural border)
        0xFAFFFFFF, // bevelHighlight
        0x3D1E293B, // bevelShadow
        0x4D1E293B, // insetShadow
        0xF5FFFFFF, // glint
        0x2B141D28, // shadow
        0xFF22303F, // primary (deep architectural obsidian slate)
        0xFF2F4052, // primaryHover
        0xFF141C25, // primaryPressed
        0xFFF5F3EE, // primaryInk
        0xFF0E151D, // primaryBorder
        0xFF536B85, // primaryHighlight
        0xFF0A0F15, // primaryShadow
        0xFF1D6FA5, // focus (crisp steel-blue keyboard focus ring)
        0x0CF4F7FB, // shadeTop
        0xB2EEF3F8, // shadeBottom
        0x48F4F7FB, // shadeLeft
        0x00F4F7FB, // shadeRight
        0f,         // cornerRadius (RMCL sharp architectural bevels)
        20f,        // acrylicBlurRadius
        new SemanticPalette(
            0xE0C42B1C, // critical
            0xFFA4262C, // criticalHover
            0xF2F8FAFD, // tooltipTop
            0xEBEEF3F8, // tooltipBottom
            0x26141B22, // tooltipBorder
            0xFF141B22, // tooltipInk
            0x26141B22, // divider
            0xC8182028, // editorialInk
            0xFF0A0E13, // editorialInkActive
            0xA425303B, // editorialIcon
            0xA81A242E, // editorialMeta
            0xDC10161C, // editorialMetaActive
            0xFF101820, // editorialWash (base RGB modulated by alpha)
            0xFF101820, // editorialBorder
            0xFF141B22, // selectionIndicator
            0x99F4F6FA, // matteTint
            0xCCF9FBFD, // matteTintHover
            0xDDE2E7EE, // matteTintPressed
            0x4A141B22, // matteBorder
            0xA8141B22, // matteBorderHover
            0xEEF4F7FB, // inputSurface
            0xF7F9FBFD, // inputSurfaceHover
            0xFCFFFFFF, // inputSurfaceFocus
            0x808A99AD, // inputBorder
            0xFF22303F, // inputBorderFocus
            0xFF7B8796, // inputPlaceholder
            0x4822303F, // inputSelection
            0xFFB86B00, // warning
            0x28D97706, // warningSurface
            0xFF2E7D32, // success
            0x24388E3C, // successSurface
            0xFF1D6FA5, // info
            0x242563EB, // infoSurface
            0x66141B22, // overlayScrim
            0xF8F9FBFD, // popoverSurface
            0x668494A8  // popoverBorder
        ),
        new EditorialCtaPalette(
            0xFF1F2B38, 0xFF141C25, // fillTop/Bot
            0xFF2B3A4B, 0xFF1D2733, // hoverTop/Bot
            0xFF0E141C, 0xFF151E29, // pressedTop/Bot
            0xFFF5F3EE,             // ink
            0x99F5F3EE, 0xDDF5F3EE, // metaInk/Hover
            0xFF0A0F15, 0xFF394F68, // border/Hover
            0x52FFFFFF, 0x80FFFFFF, // bevelHi/Hover
            0xE005080C, 0xE005080C, // bevelLo/Hover
            0xB806090D, 0x38FFFFFF, // pressed bevelHi/Lo
            0x88FFFFFF, 0xCCFFFFFF, // glint/Hover
            0x260A121C              // shadow
        ),
        new HudPalette(
            0xFFF4F7FC, // blurTint (neutral-cool porcelain, zero yellow/cream)
            0.58f,      // blurMaxTintOpacity (translucent frosted porcelain, never heavy white fog)
            0x78EDF2F8, // slotFill
            0x888A99AD, // slotBorder (cool silver-slate)
            0x2822303F, // slotActiveFill
            0xFF22303F, // slotActiveBorder (deep architectural obsidian slate)
            0xC8FFFFFF, // slotActiveHighlight
            0x66141D28, // slotActiveShadow
            0xD8FFFFFF, // slotActiveGlint
            0x99DCE4EE, // barTrack
            0x8C8A99AD, // barBorder
            0xFF2CB870, // xpFill (rich translucent imperial emerald-jade legible inside bold ink outline)
            0xFFB8832E, // jumpFill
            0xFF22303F, // locatorFill
            0xFFE22E36, // vitalHeart (vivid ruby enamel)
            0xFFE6AC1E, // vitalAbsorption (rich studio gold)
            0xFF5E8A26, // vitalPoison
            0xFF3E333B, // vitalWither
            0xFF1D7FB8, // vitalFrozen
            0xFFBCC8D6, // vitalArmor (gleaming brushed steel contrasting dark socket & bold ink contour)
            0xFFC86E28, // vitalFood
            0xFF6B8432, // vitalHunger
            0xFF1D74B5, // vitalAir
            0xFFB84D32, // vitalMount
            0x55FFFFFF, // textShadow
            0xE8141B22, // crosshairColor
            0x88CFD8E4, // cooldownTrack
            0xFF22303F  // cooldownFill
        ),
        new DebugPalette(
            0xFFB8453E, // axisX (terracotta)
            0xFF3A7D56, // axisY (moss)
            0xFF2E6DA4, // axisZ (steel blue)
            0x444C5766, // chartGrid
            0xCC2E4054, // chartBarBase (architectural slate)
            0xFF2E6DA4, // tpsTick
            0xFFB87A24, // tpsTasks
            0xFF8C4A78, // tpsOther
            0xFF6B8A72, // tpsIdle
            0xFF2E6DA4, // pie0
            0xFF3A7D56, // pie1
            0xFFB87A24, // pie2
            0xFFB8453E, // pie3
            0xFF7B5799, // pie4
            0xFF2E858C, // pie5
            0xFFA66246, // pie6
            0xFF5A6B7D, // pie7
            0xFF141B22  // lightmapReticle
        ),
        new ContainerPalette(
            0xFF2B6EA8, // studioAzure (crisp cobalt drafting blue)
            0xFFA6641A, // oakAmber (burnished walnut oak)
            0xFF9C721D, // brassGold (antique studio brass)
            0xFF7B3BA8, // purpurViolet (End purpur plum)
            0xFFB8322A, // redstoneCrimson (mineral redstone)
            0xFFA85424, // copperWarm (forged copper)
            0xFFC45514, // emberOrange (hearth terracotta ember)
            0xFF9E2C7E, // alchemyMagenta (alchemical plum)
            0xFF3B5A76, // forgedSteel (brushed slate iron)
            0xFF6F3AA8, // amethystTrim (Netherite amethyst)
            0xFF473BC2, // arcaneIndigo (enchanting lapis indigo)
            0xFF0E8099, // beaconCyan (celestial cerulean prism)
            0xFF1A7C76, // cartographyTeal (nautical seafoam teal)
            0xFF1C874E  // emeraldJade (imperial merchant emerald)
        )
    );

    public static final UiTheme DARK = new UiTheme(
        ThemeMode.DARK,
        0xFFF0F1E6, // ink
        0xFFC0CCC3, // muted
        0xFF93A4A0, // quiet
        0xE6182225, // surface (deep slate translucent)
        0xEA1E2B2F, // surfaceTopSheen
        0xE8131C1F, // surfaceBottomSheen
        0xF2344346, // surfaceHover
        0xFF283639, // surfacePressed
        0xCC333D40, // surfaceDisabled
        0xFFE0E7D6, // pressedInk
        0xFF333F45, // selectionSurface
        0xFFF5F3EE, // selectionInk
        0xA86E827F, // edge
        0x8A5C6E6B, // buttonEdge
        0x54E2E6CF, // bevelHighlight
        0xC0020C0F, // bevelShadow
        0xC4040F13, // insetShadow
        0x99D2E6CE, // glint
        0x78040C0F, // shadow
        0xFFE6E0D4, // primary (warm sculpted alabaster ivory)
        0xFFF4F0E8, // primaryHover
        0xFFC8C0B1, // primaryPressed
        0xFF14181D, // primaryInk
        0xFF9E9687, // primaryBorder
        0xFFFFFFFF, // primaryHighlight
        0xFF837B6D, // primaryShadow
        0xFFF4DE9B, // focus
        0x0C09161B, // shadeTop
        0xB8061216, // shadeBottom
        0x7209161B, // shadeLeft
        0x0009161B, // shadeRight
        0f,         // cornerRadius
        20f,        // acrylicBlurRadius
        new SemanticPalette(
            0xEBFF6B6B, // critical
            0xFFFF8585, // criticalHover
            0xEB181E27, // tooltipTop
            0xEB12171F, // tooltipBottom
            0x2EFFFFFF, // tooltipBorder
            0xFFF3F1EC, // tooltipInk
            0x30FFFFFF, // divider
            0xCCE6E4DE, // editorialInk
            0xFFFFFFFF, // editorialInkActive
            0xA8DDDAD2, // editorialIcon
            0x78E5E2DA, // editorialMeta
            0xEEF6F3EC, // editorialMetaActive
            0xFFFFFFFF, // editorialWash
            0xFFFFFFFF, // editorialBorder
            0xFFF6F2EA, // selectionIndicator
            0x9010161D, // matteTint
            0xBE1C2530, // matteTintHover
            0xD80A0E14, // matteTintPressed
            0x58F3EFE8, // matteBorder
            0xCCF3EFE8, // matteBorderHover
            0xCC11191C, // inputSurface
            0xDD182428, // inputSurfaceHover
            0xEE141F23, // inputSurfaceFocus
            0x786E827F, // inputBorder
            0xFFEBE6DC, // inputBorderFocus
            0xFFA4B3AE, // inputPlaceholder
            0x5CEBE6DC, // inputSelection
            0xFFF5B942, // warning
            0x2EF59E0B, // warningSurface
            0xFF6BCB77, // success
            0x2C4ADE80, // successSurface
            0xFF60B2F5, // info
            0x2C38BDF8, // infoSurface
            0x88060B0E, // overlayScrim
            0xF5172125, // popoverSurface
            0x996E827F  // popoverBorder
        ),
        new EditorialCtaPalette(
            0xFFEBE6DC, 0xFFDDD6C9, // fillTop/Bot
            0xFFF7F4EE, 0xFFEBE6DC, // hoverTop/Bot
            0xFFD2CBBB, 0xFFDDD6C9, // pressedTop/Bot
            0xFF14181D,             // ink
            0x8814181D, 0xCC14181D, // metaInk/Hover
            0xFF8E877A, 0xFFB8B0A0, // border/Hover
            0xFAFFFFFF, 0xFFFFFFFF, // bevelHi/Hover
            0xCC999081, 0xB0999081, // bevelLo/Hover
            0x78554E45, 0xB8FFFFFF, // pressed bevelHi/Lo
            0xFFFFFFFF, 0xFFFFFFFF, // glint/Hover
            0x4E000000              // shadow
        ),
        new HudPalette(
            0xFF0A1118, // blurTint (deep smoked slate)
            0.44f,      // blurMaxTintOpacity (restrained atmospheric glass)
            0x660E161E, // slotFill
            0x42D8DFEA, // slotBorder
            0x30E6E0D4, // slotActiveFill
            0xFFE6E0D4, // slotActiveBorder (warm alabaster ivory)
            0xDCE6E0D4, // slotActiveHighlight (warm alabaster ivory)
            0xB8050A0F, // slotActiveShadow
            0xD8FAF7F0, // slotActiveGlint
            0x800B131A, // barTrack
            0x45D6E0E8, // barBorder
            0xFF4BE088, // xpFill (luminous translucent celadon-emerald jade legible inside bold ink contour)
            0xFFD9C08C, // jumpFill
            0xFFE6E0D4, // locatorFill
            0xFFF03E44, // vitalHeart (vivid ruby enamel)
            0xFFF5C842, // vitalAbsorption (luminous studio gold)
            0xFF8FB848, // vitalPoison
            0xFF5C4B51, // vitalWither
            0xFF6EC8F5, // vitalFrozen
            0xFFC4CED8, // vitalArmor
            0xFFE08E46, // vitalFood
            0xFF96B056, // vitalHunger
            0xFF69B7E8, // vitalAir
            0xFFD97254, // vitalMount
            0xB004080E, // textShadow
            0xE8F4F2EC, // crosshairColor
            0x700A1118, // cooldownTrack
            0xFFE6E0D4  // cooldownFill
        ),
        new DebugPalette(
            0xFFE07A72, // axisX (soft terracotta)
            0xFF7DC292, // axisY (soft moss)
            0xFF78B4E6, // axisZ (soft steel blue)
            0x3CE6E0D4, // chartGrid
            0xCCE6E0D4, // chartBarBase (warm alabaster ivory)
            0xFF78B4E6, // tpsTick
            0xFFE8B45A, // tpsTasks
            0xFFC48AB8, // tpsOther
            0xFF78A88C, // tpsIdle
            0xFF78B4E6, // pie0
            0xFF7DC292, // pie1
            0xFFE8B45A, // pie2
            0xFFE07A72, // pie3
            0xFFB592D6, // pie4
            0xFF6EC4C8, // pie5
            0xFFD99672, // pie6
            0xFFAAB8C4, // pie7
            0xFFF4DE9B  // lightmapReticle
        ),
        new ContainerPalette(
            0xFF68B6EE, // studioAzure (luminous studio sky blue)
            0xFFE8A44E, // oakAmber (warm golden oak)
            0xFFF2D078, // brassGold (burnished guild brass)
            0xFFC878F5, // purpurViolet (End-city purpur lilac)
            0xFFF25C52, // redstoneCrimson (active redstone ruby)
            0xFFE88E54, // copperWarm (warm forge copper)
            0xFFF89038, // emberOrange (molten furnace ember)
            0xFFE664C0, // alchemyMagenta (elixir magenta-rose)
            0xFF8CB4D8, // forgedSteel (tempered steel silver-blue)
            0xFFB676F6, // amethystTrim (amethyst armor trim)
            0xFF8278FF, // arcaneIndigo (royal arcane violet-indigo)
            0xFF48E4F0, // beaconCyan (celestial diamond cyan)
            0xFF46C8BE, // cartographyTeal (abyssal & nautical aqua)
            0xFF44DC86  // emeraldJade (vivid merchant emerald)
        )
    );

    public static final UiTheme HIGH_CONTRAST = new UiTheme(
        ThemeMode.HIGH_CONTRAST,
        0xFFFFFFFF, // ink
        0xFFEEEEEE, // muted
        0xFFC6C6C6, // quiet
        0xFF000000, // surface
        0xFF000000, // surfaceTopSheen
        0xFF000000, // surfaceBottomSheen
        0xFF202020, // surfaceHover
        0xFF000000, // surfacePressed
        0xFF000000, // surfaceDisabled
        0xFFFFFFFF, // pressedInk
        0xFFFFFF00, // selectionSurface
        0xFF000000, // selectionInk
        0xFFFFFFFF, // edge
        0xFFFFFFFF, // buttonEdge
        0x00000000, // bevelHighlight
        0x00000000, // bevelShadow
        0x00000000, // insetShadow
        0x00000000, // glint
        0x00000000, // shadow
        0xFFFFFF00, // primary
        0xFFFFF37A, // primaryHover
        0xFF000000, // primaryPressed
        0xFF000000, // primaryInk
        0xFFFFFFFF, // primaryBorder
        0x00000000, // primaryHighlight
        0x00000000, // primaryShadow
        0xFFFFFF00, // focus
        0x00000000, // shadeTop
        0x00000000, // shadeBottom
        0x00000000, // shadeLeft
        0x00000000, // shadeRight
        0f,
        0f,
        new SemanticPalette(
            0xFFFF4444, 0xFFFF6666, 0xFF000000, 0xFF000000, 0xFFFFFF00, 0xFFFFFFFF,
            0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFF00, 0xFFFFFFFF, 0xFFEEEEEE, 0xFFFFFF00,
            0xFF202020, 0xFFFFFFFF, 0xFFFFFF00, 0xFF000000, 0xFF202020, 0xFF000000,
            0xFFFFFFFF, 0xFFFFFF00,
            0xFF000000, // inputSurface
            0xFF181818, // inputSurfaceHover
            0xFF000000, // inputSurfaceFocus
            0xFFFFFFFF, // inputBorder
            0xFFFFFF00, // inputBorderFocus
            0xFFC6C6C6, // inputPlaceholder
            0x80FFFF00, // inputSelection
            0xFFFFFF00, // warning
            0xFF202000, // warningSurface
            0xFF00FF66, // success
            0xFF002410, // successSurface
            0xFF00FFFF, // info
            0xFF002028, // infoSurface
            0xCC000000, // overlayScrim
            0xFF000000, // popoverSurface
            0xFFFFFF00  // popoverBorder
        ),
        new EditorialCtaPalette(
            0xFFFFFF00, 0xFFFFFF00, 0xFFFFF37A, 0xFFFFF37A, 0xFF000000, 0xFF000000,
            0xFF000000, 0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFFFFFF00,
            0, 0, 0, 0, 0, 0, 0, 0, 0
        ),
        new HudPalette(
            0xFF000000, // blurTint (pure black)
            1.0f,       // blurMaxTintOpacity
            0xFF000000, // slotFill
            0xFFFFFFFF, // slotBorder
            0xFF202020, // slotActiveFill
            0xFFFFFF00, // slotActiveBorder
            0x00000000, // slotActiveHighlight (zero bevel clutter)
            0x00000000, // slotActiveShadow (zero bevel clutter)
            0x00000000, // slotActiveGlint (zero glint clutter)
            0xFF000000, // barTrack
            0xFFFFFFFF, // barBorder
            0xFF00FF66, // xpFill
            0xFFFFFF00, // jumpFill
            0xFFFFFF00, // locatorFill
            0xFFFF4444, // vitalHeart
            0xFFFFFF00, // vitalAbsorption
            0xFF88FF00, // vitalPoison
            0xFFCCCCCC, // vitalWither
            0xFF00FFFF, // vitalFrozen
            0xFFFFFFFF, // vitalArmor
            0xFFFFAA00, // vitalFood
            0xFFAAFF00, // vitalHunger
            0xFF00FFFF, // vitalAir
            0xFFFF7744, // vitalMount
            0xFF000000, // textShadow
            0xFFFFFF00, // crosshairColor
            0xFF000000, // cooldownTrack
            0xFFFFFF00  // cooldownFill
        ),
        new DebugPalette(
            0xFFFF5555, // axisX
            0xFF55FF55, // axisY
            0xFF55CCFF, // axisZ
            0xAAFFFFFF, // chartGrid
            0xFFFFFFFF, // chartBarBase
            0xFF00FFFF, // tpsTick
            0xFFFFFF00, // tpsTasks
            0xFFFF66FF, // tpsOther
            0xFF00FF66, // tpsIdle
            0xFFFFFF00, // pie0
            0xFF00FFFF, // pie1
            0xFF00FF66, // pie2
            0xFFFF5555, // pie3
            0xFFFF66FF, // pie4
            0xFFFFAA00, // pie5
            0xFF88CCFF, // pie6
            0xFFFFFFFF, // pie7
            0xFFFFFF00  // lightmapReticle
        ),
        new ContainerPalette(
            0xFFFFFF00, // studioAzure
            0xFFFFFF00, // oakAmber
            0xFFFFFF00, // brassGold
            0xFFFF66FF, // purpurViolet
            0xFFFF5555, // redstoneCrimson
            0xFFFFAA00, // copperWarm
            0xFFFFAA00, // emberOrange
            0xFFFF66FF, // alchemyMagenta
            0xFFFFFFFF, // forgedSteel
            0xFFFF66FF, // amethystTrim
            0xFF00FFFF, // arcaneIndigo
            0xFF00FFFF, // beaconCyan
            0xFF00FFFF, // cartographyTeal
            0xFF00FF66  // emeraldJade
        )
    );

    public static UiTheme of(ThemeMode mode) {
        return switch (mode) {
            case LIGHT -> LIGHT;
            case DARK -> DARK;
            case HIGH_CONTRAST -> HIGH_CONTRAST;
        };
    }
}
