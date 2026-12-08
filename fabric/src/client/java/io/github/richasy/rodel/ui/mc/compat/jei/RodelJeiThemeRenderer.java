package io.github.richasy.rodel.ui.mc.compat.jei;

import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ContainerPalette;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.GradientRenderState;
import io.github.richasy.rodel.ui.mc.render.HudLocalBlurRenderState;
import io.github.richasy.rodel.ui.mc.render.RevealRenderState;
import io.github.richasy.rodel.ui.mc.render.RodelIcons;
import io.github.richasy.rodel.ui.mc.render.RodelOrnamentRenderer;
import io.github.richasy.rodel.ui.mc.render.ShadowSdfRenderState;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import io.github.richasy.rodel.ui.screens.container.ContainerChromePainter;
import io.github.richasy.rodel.ui.screens.container.ContainerKind;
import mezz.jei.common.gui.JeiGuiColors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.NautilusInventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Shared RenderPearl architectural GPU painter for Rodel's native JEI Companion Dock, native
 * two-pane Recipe Studio, and harmonized {@code IRecipeLayoutDrawable} diagram primitives across
 * Dark, Light, and High-Contrast themes.
 */
public final class RodelJeiThemeRenderer {
    public static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static int scopedAccentArgb;

    /**
     * Curated GPU surface motif and dual-tone ambient aura pairing for a JEI Companion Dock tab or
     * Recipe Studio workstation category, derived strictly from {@link UiTheme} tokens.
     */
    public record JeiSurfaceStyle(
        int motifId,
        int primaryAura,
        int secondaryAura,
        int accentColor,
        boolean warmWorkbench
    ) {}

    private RodelJeiThemeRenderer() {}

    public static UiTheme activeTheme() {
        return RodelUiExtensions.resolveActiveTheme(Minecraft.getInstance());
    }

    public static boolean isReducedMotionActive() {
        return Boolean.TRUE.equals(TokenHotReloader.poll().reducedMotion());
    }

    public static int pushScopedAccent(int accentArgb) {
        int previous = scopedAccentArgb;
        scopedAccentArgb = accentArgb;
        return previous;
    }

    public static void popScopedAccent(int previous) {
        scopedAccentArgb = previous;
    }

    public static boolean isChineseLocale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getLanguageManager() == null) {
            return false;
        }
        return mc.getLanguageManager().getSelected().toLowerCase(Locale.ROOT).startsWith("zh");
    }

    public static int dividerColor(UiTheme theme) {
        if (theme.isHighContrast()) {
            return theme.edge();
        }
        return ContainerChromePainter.dividerColor(theme);
    }

    public static int accentColor(UiTheme theme) {
        if (theme.isHighContrast()) {
            return theme.focus();
        }
        if (scopedAccentArgb != 0) {
            return scopedAccentArgb;
        }
        return theme.containers().studioAzure();
    }

    /**
     * Resolves the workstation-tailored engraved SDF motif and dual-tone ambient aura for a JEI
     * recipe category UID so Recipe Studio harmonizes with Rodel's native workstation screens.
     */
    public static JeiSurfaceStyle resolveCategoryStyle(UiTheme theme, @Nullable Identifier recipeTypeUid) {
        if (theme.isHighContrast()) {
            return new JeiSurfaceStyle(SurfaceOrnamentPayload.MOTIF_NONE, theme.focus(), theme.focus(), theme.focus(), false);
        }
        String id = recipeTypeUid != null ? recipeTypeUid.toString().toLowerCase(Locale.ROOT) : "";
        ContainerKind mapped = mapRecipeUidToContainerKind(id);
        if (mapped != null) {
            return styleFromContainerKind(theme, mapped, null);
        }
        ContainerPalette p = theme.containers();
        if (id.contains("info") || id.contains("book") || id.contains("lectern") || id.contains("wiki") || id.contains("guide")) {
            return new JeiSurfaceStyle(
                SurfaceOrnamentPayload.MOTIF_FOLIO_BOOK,
                p.studioAzure(),
                p.brassGold(),
                p.studioAzure(),
                false
            );
        }
        int secondary = theme.isLight() ? p.brassGold() : theme.editorialCta().fillTop();
        return new JeiSurfaceStyle(
            SurfaceOrnamentPayload.MOTIF_ISOMETRIC_CUBE,
            p.studioAzure(),
            secondary,
            p.studioAzure(),
            false
        );
    }

    /**
     * Resolves the GPU motif and dual-tone ambient aura for the right-edge Companion Dock based on
     * the active tab (Catalog / Saved / Recent) and the underlying host screen.
     */
    public static JeiSurfaceStyle resolveDockStyle(
        UiTheme theme,
        @Nullable Screen hostScreen,
        RodelJeiDockOverlay.DockTab tab,
        @Nullable JeiSurfaceStyle studioStyle
    ) {
        if (theme.isHighContrast()) {
            return new JeiSurfaceStyle(SurfaceOrnamentPayload.MOTIF_NONE, theme.focus(), theme.focus(), theme.focus(), false);
        }
        ContainerPalette p = theme.containers();
        if (tab == RodelJeiDockOverlay.DockTab.BOOKMARKS) {
            return new JeiSurfaceStyle(
                SurfaceOrnamentPayload.MOTIF_ADVANCEMENT_STAR,
                p.brassGold(),
                p.oakAmber(),
                p.brassGold(),
                true
            );
        }
        if (tab == RodelJeiDockOverlay.DockTab.HISTORY) {
            return new JeiSurfaceStyle(
                SurfaceOrnamentPayload.MOTIF_NAUTICAL_CHART,
                p.cartographyTeal(),
                p.studioAzure(),
                p.cartographyTeal(),
                false
            );
        }
        if (studioStyle != null) {
            return new JeiSurfaceStyle(
                SurfaceOrnamentPayload.MOTIF_ISOMETRIC_CUBE,
                studioStyle.primaryAura(),
                studioStyle.secondaryAura(),
                studioStyle.accentColor(),
                studioStyle.warmWorkbench()
            );
        }
        ContainerKind hostKind = resolveContainerKind(hostScreen);
        return styleFromContainerKind(theme, hostKind, SurfaceOrnamentPayload.MOTIF_ISOMETRIC_CUBE);
    }

    private static JeiSurfaceStyle styleFromContainerKind(
        UiTheme theme,
        ContainerKind kind,
        @Nullable Integer motifOverride
    ) {
        var ornament = ContainerChromePainter.resolveStationOrnament(theme, kind, SurfaceOrnamentPayload.ROLE_HERO);
        int motifId = motifOverride != null ? motifOverride : ornament.motifId();
        boolean warm = kind == ContainerKind.CRAFTING_TABLE
            || kind == ContainerKind.CHEST
            || kind == ContainerKind.FURNACE
            || kind == ContainerKind.BLAST_FURNACE
            || kind == ContainerKind.SMOKER
            || kind == ContainerKind.HORSE;
        return new JeiSurfaceStyle(
            motifId,
            ornament.auraPrimaryArgb(),
            ornament.auraSecondaryArgb(),
            ornament.auraPrimaryArgb(),
            warm
        );
    }

    private static @Nullable ContainerKind mapRecipeUidToContainerKind(String id) {
        if (id.isEmpty()) {
            return null;
        }
        if (id.contains("blast")) {
            return ContainerKind.BLAST_FURNACE;
        }
        if (id.contains("smok")) {
            return ContainerKind.SMOKER;
        }
        if (id.contains("smelt") || id.contains("furnace") || id.contains("campfire") || id.contains("fuel") || id.contains("cook") || id.contains("kiln") || id.contains("alloy")) {
            return ContainerKind.FURNACE;
        }
        if (id.contains("craft") || id.contains("workbench")) {
            return ContainerKind.CRAFTING_TABLE;
        }
        if (id.contains("brew") || id.contains("potion") || id.contains("alchem") || id.contains("distill")) {
            return ContainerKind.BREWING_STAND;
        }
        if (id.contains("smith") || id.contains("trim")) {
            return ContainerKind.SMITHING;
        }
        if (id.contains("stonecut")) {
            return ContainerKind.STONECUTTER;
        }
        if (id.contains("grind")) {
            return ContainerKind.GRINDSTONE;
        }
        if (id.contains("anvil") || id.contains("forge") || id.contains("saw") || id.contains("mill") || id.contains("crush")) {
            return ContainerKind.ANVIL;
        }
        if (id.contains("enchant") || id.contains("arcane") || id.contains("magic") || id.contains("infus") || id.contains("ritual")) {
            return ContainerKind.ENCHANTING;
        }
        if (id.contains("beacon") || id.contains("prism") || id.contains("crystal")) {
            return ContainerKind.BEACON;
        }
        if (id.contains("loom") || id.contains("banner") || id.contains("weav")) {
            return ContainerKind.LOOM;
        }
        if (id.contains("cartograph") || id.contains("map") || id.contains("atlas")) {
            return ContainerKind.CARTOGRAPHY;
        }
        if (id.contains("compost") || id.contains("merchant") || id.contains("villager") || id.contains("trade") || id.contains("farm") || id.contains("garden")) {
            return ContainerKind.MERCHANT;
        }
        if (id.contains("redstone") || id.contains("circuit") || id.contains("mechan") || id.contains("machine") || id.contains("press") || id.contains("mixer")) {
            return ContainerKind.CRAFTER;
        }
        return null;
    }

    private static ContainerKind resolveContainerKind(@Nullable Screen screen) {
        return switch (screen) {
            case CraftingScreen ignored -> ContainerKind.CRAFTING_TABLE;
            case BlastFurnaceScreen ignored -> ContainerKind.BLAST_FURNACE;
            case SmokerScreen ignored -> ContainerKind.SMOKER;
            case FurnaceScreen ignored -> ContainerKind.FURNACE;
            case BrewingStandScreen ignored -> ContainerKind.BREWING_STAND;
            case AnvilScreen ignored -> ContainerKind.ANVIL;
            case SmithingScreen ignored -> ContainerKind.SMITHING;
            case EnchantmentScreen ignored -> ContainerKind.ENCHANTING;
            case GrindstoneScreen ignored -> ContainerKind.GRINDSTONE;
            case StonecutterScreen ignored -> ContainerKind.STONECUTTER;
            case LoomScreen ignored -> ContainerKind.LOOM;
            case CartographyTableScreen ignored -> ContainerKind.CARTOGRAPHY;
            case BeaconScreen ignored -> ContainerKind.BEACON;
            case MerchantScreen ignored -> ContainerKind.MERCHANT;
            case HorseInventoryScreen ignored -> ContainerKind.HORSE;
            case NautilusInventoryScreen ignored -> ContainerKind.NAUTILUS;
            case CreativeModeInventoryScreen ignored -> ContainerKind.CREATIVE;
            case ShulkerBoxScreen ignored -> ContainerKind.SHULKER_BOX;
            case ContainerScreen ignored -> ContainerKind.CHEST;
            case CrafterScreen ignored -> ContainerKind.CRAFTER;
            case DispenserScreen ignored -> ContainerKind.DISPENSER;
            case HopperScreen ignored -> ContainerKind.HOPPER;
            case InventoryScreen ignored -> ContainerKind.SURVIVAL_INVENTORY;
            case null, default -> ContainerKind.SURVIVAL_INVENTORY;
        };
    }

    /**
     * Paints Rodel's subtle world focus veil behind modal screens such as
     * {@link RodelRecipeStudioScreen}.
     */
    public static void drawModalFocusVeil(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }
        UiTheme theme = activeTheme();
        Rect full = new Rect(0f, 0f, screenWidth, screenHeight);
        ScreenRectangle scissor = graphics.scissorStack.peek();
        if (theme.isHighContrast()) {
            int fill = ColorUtil.withAlpha(theme.surface(), 0.78f);
            emitSurface(graphics, full, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, scissor);
        } else {
            int top = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.16f)
                : ColorUtil.withAlpha(theme.shadeTop(), 0.30f);
            int bot = theme.isLight()
                ? ColorUtil.withAlpha(theme.ink(), 0.10f)
                : ColorUtil.withAlpha(theme.shadeBottom(), 0.50f);
            emitSurface(graphics, full, top, bot, 0f, 0, BevelStyle.FLAT, 0, 0, scissor);
        }
        graphics.nextStratum();
    }

    /**
     * Paints a sealed Rodel architectural frosted-glass slab calibrated to match
     * {@code ContainerChromePainter.paintStationModule} material translucency, blur sealing,
     * dual-tone GPU ambient aura, engraved SDF architectural motif texture, inlaid chromatic crown
     * rail, symmetric 4-sided raised studio bevels, and outer contour frame.
     */
    public static void drawStudioSlab(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rect,
        JeiSurfaceStyle style,
        int panelRole,
        boolean dropShadow
    ) {
        if (rect.isEmpty()) {
            return;
        }
        boolean hero = panelRole == SurfaceOrnamentPayload.ROLE_HERO;
        boolean header = panelRole == SurfaceOrnamentPayload.ROLE_HEADER;
        ScreenRectangle scissor = graphics.scissorStack.peek();
        if (theme.isHighContrast()) {
            emitSurface(graphics, rect, theme.surface(), theme.surface(), 1.0f, theme.edge(), BevelStyle.FLAT, 0, 0, scissor);
            if (hero) {
                emitFlat(graphics, new Rect(rect.x() + 1.0f, rect.y() + 1.0f, Math.max(0f, rect.width() - 2f), 1.5f), theme.focus(), scissor);
            }
            return;
        }
        int primaryAura = style.primaryAura();
        int secondaryAura = style.secondaryAura();
        if (dropShadow) {
            int shadowColor = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.20f : 0.56f);
            DrawCommand.Shadow shadow = new DrawCommand.Shadow(rect, 0f, 7f, 0f, 0f, 2.5f, shadowColor, false, true);
            ShadowSdfRenderState shadowState = ShadowSdfRenderState.create(graphics.pose(), shadow, scissor);
            if (shadowState != null) {
                graphics.guiRenderState.addGuiElement(shadowState);
            }
        }
        emitLocalBlur(graphics, insetRect(rect, 1.0f), theme, 0.92f, theme.hud().blurTint(), theme.isLight() ? 0.22f : 0.18f, scissor);

        int inkContour = ContainerChromePainter.boldInkContour(theme, 1.0f);
        float topTintMix = hero ? (theme.isLight() ? 0.085f : 0.115f) : (header ? 0.055f : 0.025f);
        float botTintMix = hero ? (theme.isLight() ? 0.045f : 0.060f) : 0.015f;
        int fillTop;
        int fillBot;
        if (theme.isLight()) {
            int baseTop = ColorUtil.lerp(theme.surface(), theme.bevelHighlight(), 0.24f);
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(baseTop, primaryAura, topTintMix), 0.72f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), secondaryAura, botTintMix), 0.79f);
        } else {
            int baseTop = ColorUtil.lerp(theme.surface(), theme.ink(), 0.07f);
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(baseTop, primaryAura, topTintMix), 0.68f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), secondaryAura, botTintMix), 0.77f);
        }
        emitSurface(graphics, rect, fillTop, fillBot, 0f, 0, BevelStyle.FLAT, 0, 0, scissor);

        // Procedural GPU SDF architectural motif engraving + dual-zone ambient luminescence strictly inside the glass slab.
        emitOrnament(graphics, theme, rect, style, panelRole, scissor);

        // Inlaid luminous dual-tone chromatic crown rail (HERO) or studio top bevel.
        float bevel = 0.75f;
        if (hero) {
            Rect topRail = new Rect(rect.x() + 0.5f, rect.y() + 0.5f, Math.max(0f, rect.width() - 1f), 1.0f);
            int railLeft = ColorUtil.withAlpha(primaryAura, theme.isLight() ? 0.78f : 0.86f);
            int railRight = ColorUtil.withAlpha(secondaryAura, theme.isLight() ? 0.62f : 0.74f);
            emitGradient(graphics, topRail, railLeft, railRight, true, scissor);
        } else {
            int topBevel = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, 0.14f), 0.92f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, 0.24f), 0.28f);
            emitFlat(graphics, new Rect(rect.x() + 0.5f, rect.y() + 0.5f, Math.max(0f, rect.width() - 1f), bevel), topBevel, scissor);
        }

        int sideBevel = theme.isLight()
            ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.72f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, hero ? 0.18f : 0.08f), 0.16f);
        int botBevel = theme.isLight()
            ? ColorUtil.withAlpha(theme.edge(), 0.64f)
            : ColorUtil.withAlpha(inkContour, 0.52f);

        float topInset = hero ? 1.5f : (0.5f + bevel);
        emitFlat(graphics, new Rect(rect.x() + 0.5f, rect.bottom() - 0.5f - bevel, Math.max(0f, rect.width() - 1f), bevel), botBevel, scissor);
        emitFlat(graphics, new Rect(rect.x() + 0.5f, rect.y() + topInset, bevel, Math.max(0f, rect.height() - topInset - 0.5f - bevel)), sideBevel, scissor);
        emitFlat(graphics, new Rect(rect.right() - 0.5f - bevel, rect.y() + topInset, bevel, Math.max(0f, rect.height() - topInset - 0.5f - bevel)), sideBevel, scissor);

        int outerBorder = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.edge(), primaryAura, hero ? 0.30f : 0.12f), 0.76f)
            : ColorUtil.withAlpha(ColorUtil.lerp(inkContour, primaryAura, hero ? 0.24f : 0.08f), 0.90f);
        emitHollowBorder(graphics, rect, 0.5f, outerBorder, scissor);
    }

    /**
     * Paints a recessed inner studio card enriched with restrained {@code ROLE_SUPPORT} ambient
     * mist, crisp architectural corner brackets, and Fluent Reveal cursor illumination.
     */
    public static void drawInnerCard(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rect,
        JeiSurfaceStyle style,
        boolean hovered,
        float mouseX,
        float mouseY
    ) {
        if (rect.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        if (theme.isHighContrast()) {
            emitSurface(graphics, rect, theme.surface(), theme.surface(), hovered ? 1.5f : 1.0f, hovered ? theme.focus() : theme.edge(), BevelStyle.FLAT, 0, 0, scissor);
            return;
        }
        int fillTop = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surfaceTopSheen(), style.primaryAura(), 0.04f), hovered ? 0.78f : 0.64f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), style.primaryAura(), 0.05f), hovered ? 0.56f : 0.44f);
        int fillBot = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surfaceBottomSheen(), style.secondaryAura(), 0.025f), hovered ? 0.84f : 0.72f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surfaceBottomSheen(), style.secondaryAura(), 0.03f), hovered ? 0.64f : 0.52f);
        int border = hovered
            ? ColorUtil.withAlpha(style.accentColor(), theme.isLight() ? 0.62f : 0.58f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.edge(), style.primaryAura(), 0.14f), theme.isLight() ? 0.58f : 0.50f);
        emitSurface(graphics, rect, fillTop, fillBot, 0.75f, border, BevelStyle.FLAT, 0, 0, scissor);
        emitOrnament(graphics, theme, rect, style, SurfaceOrnamentPayload.ROLE_SUPPORT, scissor);
        drawChromeReveal(graphics, theme, rect, mouseX, mouseY, style, hovered);
    }

    /**
     * Paints a deeply carved architectural slot well matching
     * {@code ContainerChromePainter.paintCarvedSlotCavity} with top/left inset shadow, bottom/right
     * specular rim, optional Reveal hover light, and optional brass-gold bookmark corner pip.
     */
    public static void drawCarvedSlotWell(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rect,
        boolean isOutput,
        boolean hovered,
        boolean bookmarked
    ) {
        if (rect.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        HudPalette hud = theme.hud();

        if (theme.isHighContrast()) {
            int border = (hovered || isOutput) ? theme.focus() : theme.edge();
            emitSurface(graphics, rect, hud.slotFill(), hud.slotFill(), (hovered || isOutput) ? 1.5f : 1.0f, border, BevelStyle.FLAT, 0, 0, scissor);
            if (bookmarked) {
                emitFlat(graphics, new Rect(rect.right() - 4f, rect.y() + 1.5f, 2.5f, 2.5f), theme.focus(), scissor);
            }
            return;
        }

        int inkContour = theme.isLight() ? theme.ink() : theme.shadow();
        int fillTop;
        int fillBot;
        if (theme.isLight()) {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), isOutput ? 0.08f : 0.11f), 0.84f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), 0.05f), 0.76f);
        } else {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), inkContour, isOutput ? 0.24f : 0.36f), 0.84f);
            fillBot = ColorUtil.withAlpha(hud.slotFill(), 0.74f);
        }
        emitSurface(graphics, rect, fillTop, fillBot, 0f, 0, BevelStyle.FLAT, 0, 0, scissor);

        int insetShadow = theme.isLight()
            ? ColorUtil.withAlpha(theme.ink(), 0.24f)
            : ColorUtil.withAlpha(inkContour, 0.74f);
        int insetRim = theme.isLight()
            ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.90f)
            : ColorUtil.withAlpha(theme.bevelHighlight(), 0.14f);
        emitFlat(graphics, new Rect(rect.x(), rect.y(), rect.width(), 1.0f), insetShadow, scissor);
        emitFlat(graphics, new Rect(rect.x(), rect.y(), 1.0f, rect.height()), insetShadow, scissor);
        emitFlat(graphics, new Rect(rect.x() + 0.75f, rect.bottom() - 0.75f, Math.max(0f, rect.width() - 0.75f), 0.75f), insetRim, scissor);
        emitFlat(graphics, new Rect(rect.right() - 0.75f, rect.y() + 0.75f, 0.75f, Math.max(0f, rect.height() - 0.75f)), insetRim, scissor);

        if (isOutput) {
            int accent = accentColor(theme);
            int rim = ColorUtil.withAlpha(accent, theme.isLight() ? 0.68f : 0.62f);
            emitSurface(graphics, rect, 0, 0, 1.0f, rim, BevelStyle.FLAT, 0, 0, scissor);
            emitFlat(graphics, new Rect(rect.x() + 1f, rect.y() + 1f, Math.max(0f, rect.width() - 2f), 1.0f), ColorUtil.withAlpha(accent, 0.42f), scissor);
        }

        if (hovered) {
            int accent = accentColor(theme);
            int wash = ColorUtil.withAlpha(accent, theme.isLight() ? 0.16f : 0.20f);
            emitFlat(graphics, insetRect(rect, 0.75f), wash, scissor);
            emitSurface(graphics, rect, 0, 0, 1.0f, ColorUtil.withAlpha(accent, 0.88f), BevelStyle.FLAT, 0, 0, scissor);
        }

        if (bookmarked) {
            int gold = theme.containers().brassGold();
            emitFlat(graphics, new Rect(rect.right() - 3.5f, rect.y() + 1.5f, 2.25f, 2.25f), gold, scissor);
        }
    }

    /**
     * Paints a clean architectural pill or icon button surface.
     */
    public static void drawActionSurface(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rect,
        boolean hovered,
        boolean active,
        boolean disabled,
        int activeAccentArgb
    ) {
        if (rect.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        if (theme.isHighContrast()) {
            int fill = active ? theme.focus() : (disabled ? theme.surfaceDisabled() : theme.surface());
            int border = (hovered || active) ? theme.focus() : theme.edge();
            emitSurface(graphics, rect, fill, fill, (hovered || active) ? 1.5f : 1.0f, border, BevelStyle.FLAT, 0, 0, scissor);
            return;
        }
        int fillTop;
        int fillBot;
        int border;
        if (disabled) {
            fillTop = ColorUtil.withAlpha(theme.surfaceDisabled(), 0.48f);
            fillBot = fillTop;
            border = ColorUtil.withAlpha(theme.edge(), 0.30f);
        } else if (active) {
            fillTop = ColorUtil.withAlpha(activeAccentArgb, theme.isLight() ? 0.16f : 0.22f);
            fillBot = ColorUtil.withAlpha(activeAccentArgb, theme.isLight() ? 0.10f : 0.14f);
            border = ColorUtil.withAlpha(activeAccentArgb, theme.isLight() ? 0.72f : 0.76f);
        } else if (hovered) {
            fillTop = ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.90f : 0.82f);
            fillBot = ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.94f : 0.86f);
            border = ColorUtil.withAlpha(accentColor(theme), theme.isLight() ? 0.65f : 0.62f);
        } else {
            fillTop = ColorUtil.withAlpha(theme.surfaceTopSheen(), theme.isLight() ? 0.74f : 0.56f);
            fillBot = ColorUtil.withAlpha(theme.surfaceBottomSheen(), theme.isLight() ? 0.80f : 0.64f);
            border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.62f : 0.52f);
        }
        emitSurface(graphics, rect, fillTop, fillBot, 0.75f, border, BevelStyle.FLAT, 0, 0, scissor);
    }

    public static void drawFloatingPopover(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rect,
        JeiSurfaceStyle style
    ) {
        if (rect.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        if (theme.isHighContrast()) {
            emitSurface(graphics, rect, theme.surface(), theme.surface(), 1.5f, theme.focus(), BevelStyle.FLAT, 0, 0, scissor);
            return;
        }
        int shadowColor = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.28f : 0.66f);
        DrawCommand.Shadow shadow = new DrawCommand.Shadow(rect, 0f, 8f, 0f, 0f, 2f, shadowColor, false, true);
        ShadowSdfRenderState shadowState = ShadowSdfRenderState.create(graphics.pose(), shadow, scissor);
        if (shadowState != null) {
            graphics.guiRenderState.addGuiElement(shadowState);
        }
        emitLocalBlur(graphics, insetRect(rect, 1f), theme, 0.86f, theme.hud().blurTint(), theme.isLight() ? 0.44f : 0.36f, scissor);
        int fillTop = ColorUtil.withAlpha(ColorUtil.lerp(theme.semantics().popoverSurface(), style.primaryAura(), 0.05f), theme.isLight() ? 0.92f : 0.88f);
        int fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surfaceBottomSheen(), style.secondaryAura(), 0.03f), theme.isLight() ? 0.95f : 0.92f);
        int border = ColorUtil.withAlpha(ColorUtil.lerp(theme.semantics().popoverBorder(), style.primaryAura(), 0.24f), 0.90f);
        emitSurface(graphics, rect, fillTop, fillBot, 1.0f, border, BevelStyle.FLAT, 0, 0, scissor);
        emitOrnament(graphics, theme, rect, style, SurfaceOrnamentPayload.ROLE_SUPPORT, scissor);
    }

    /**
     * Emits Rodel's Fluent Reveal cursor-tracking perimeter &amp; interior illumination on a carved
     * slot well using logical coordinates matching {@code ContainerChromePainter.emitSlotReveal}.
     */
    public static void drawSlotReveal(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rectGui,
        float mouseXGui,
        float mouseYGui,
        JeiSurfaceStyle style,
        boolean hovered
    ) {
        if (theme.isHighContrast() || isReducedMotionActive() || rectGui.isEmpty()) {
            return;
        }
        Rect logicalRect = toLogicalRect(rectGui);
        float px = mouseXGui / DESIGN_SCALE;
        float py = mouseYGui / DESIGN_SCALE;
        float borderRadius = 92f;
        float fillRadius = 112f;
        if (!logicalRect.outset(fillRadius).contains(px, py)) {
            return;
        }
        int lightBase = resolveRevealLightBase(theme, style);
        int borderColor = ColorUtil.withAlpha(lightBase, theme.isLight() ? 0.58f : 0.76f);
        float fillAlpha = hovered
            ? (theme.isLight() ? 0.085f : 0.135f)
            : (theme.isLight() ? 0.03f : 0.055f);
        int fillColor = ColorUtil.withAlpha(lightBase, fillAlpha);
        emitLogicalReveal(graphics, logicalRect, px, py, borderRadius, fillRadius, 1.35f, borderColor, fillColor);
    }

    /**
     * Emits Rodel's Fluent Reveal cursor illumination on buttons, tabs, category rows, and inner
     * recipe cards matching {@code ContainerChromePainter.emitChromeReveal}.
     */
    public static void drawChromeReveal(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rectGui,
        float mouseXGui,
        float mouseYGui,
        JeiSurfaceStyle style,
        boolean hovered
    ) {
        if (theme.isHighContrast() || isReducedMotionActive() || rectGui.isEmpty()) {
            return;
        }
        Rect logicalRect = toLogicalRect(rectGui);
        float px = mouseXGui / DESIGN_SCALE;
        float py = mouseYGui / DESIGN_SCALE;
        float borderRadius = 76f;
        float fillRadius = 118f;
        if (!logicalRect.outset(fillRadius).contains(px, py)) {
            return;
        }
        int lightBase = resolveRevealLightBase(theme, style);
        int borderColor = ColorUtil.withAlpha(lightBase, theme.isLight() ? 0.56f : 0.74f);
        int fillColor = hovered
            ? ColorUtil.withAlpha(lightBase, theme.isLight() ? 0.09f : 0.15f)
            : 0;
        emitLogicalReveal(graphics, logicalRect, px, py, borderRadius, fillRadius, 1.15f, borderColor, fillColor);
    }

    private static int resolveRevealLightBase(UiTheme theme, JeiSurfaceStyle style) {
        int neutral = theme.isLight() ? theme.primary() : theme.semantics().selectionIndicator();
        float tint = style.warmWorkbench() ? 0.50f : 0.38f;
        return ColorUtil.lerp(neutral, style.accentColor(), tint);
    }

    public static void drawHairline(GuiGraphicsExtractor graphics, UiTheme theme, float x, float y, float w, float h) {
        if (w <= 0f || h <= 0f) {
            return;
        }
        emitFlat(graphics, new Rect(x, y, w, h), dividerColor(theme), graphics.scissorStack.peek());
    }

    public static void drawFlatRect(GuiGraphicsExtractor graphics, Rect rect, int argb) {
        if (rect.isEmpty() || ((argb >>> 24) & 0xFF) == 0) {
            return;
        }
        emitFlat(graphics, rect, argb, graphics.scissorStack.peek());
    }

    public static void drawBorderRect(GuiGraphicsExtractor graphics, Rect rect, float borderW, int borderColor) {
        if (rect.isEmpty() || borderW <= 0f) {
            return;
        }
        emitSurface(graphics, rect, 0, 0, borderW, borderColor, BevelStyle.FLAT, 0, 0, graphics.scissorStack.peek());
    }

    // -------------------------------------------------------------------------
    // JEI IRecipeLayoutDrawable Diagram Harmonization (Vanilla + Modded Recipes)
    // -------------------------------------------------------------------------

    public static boolean drawScalableSprite(
        GuiGraphicsExtractor graphics,
        @Nullable Identifier spriteId,
        int x,
        int y,
        int width,
        int height
    ) {
        if (spriteId == null || width <= 0 || height <= 0 || !"jei".equals(spriteId.getNamespace())) {
            return false;
        }
        String path = spriteId.getPath();
        UiTheme theme = activeTheme();
        Rect rect = new Rect(x, y, width, height);
        return switch (path) {
            case "single_recipe_background_v2" -> {
                drawInnerCard(graphics, theme, rect, resolveCategoryStyle(theme, null), false, -1000f, -1000f);
                yield true;
            }
            case "recipe_catalyst_slot_background_v2",
                 "ingredient_list_slot_background_v2",
                 "bookmark_list_slot_background_v2" -> {
                if (!theme.isHighContrast()) {
                    int tint = theme.isLight()
                        ? ColorUtil.withAlpha(theme.ink(), 0.04f)
                        : ColorUtil.withAlpha(theme.insetShadow(), 0.30f);
                    drawFlatRect(graphics, rect, tint);
                }
                yield true;
            }
            case "completion_overlay_background",
                 "recipe_preview_background_v2",
                 "interactive_ingredient_tooltip_background" -> {
                drawFloatingPopover(graphics, theme, rect, resolveCategoryStyle(theme, null));
                graphics.nextStratum();
                yield true;
            }
            case "scrollbar_background_v2" -> {
                int fill = theme.isHighContrast()
                    ? theme.surface()
                    : (theme.isLight() ? ColorUtil.withAlpha(theme.ink(), 0.08f) : ColorUtil.withAlpha(theme.insetShadow(), 0.42f));
                emitSurface(graphics, rect, fill, fill, 0.75f, dividerColor(theme), BevelStyle.FLAT, 0, 0, graphics.scissorStack.peek());
                yield true;
            }
            case "scrollbar_marker_v2" -> {
                int fill = theme.isHighContrast() ? theme.focus() : ColorUtil.withAlpha(accentColor(theme), 0.78f);
                emitSurface(graphics, rect, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, graphics.scissorStack.peek());
                yield true;
            }
            case "button_disabled_v2" -> {
                drawActionSurface(graphics, theme, rect, false, false, true, accentColor(theme));
                graphics.nextStratum();
                yield true;
            }
            case "button_enabled_v2" -> {
                drawActionSurface(graphics, theme, rect, false, false, false, accentColor(theme));
                graphics.nextStratum();
                yield true;
            }
            case "button_highlight_v2" -> {
                drawActionSurface(graphics, theme, rect, true, false, false, accentColor(theme));
                graphics.nextStratum();
                yield true;
            }
            case "button_pressed_v2", "button_pressed_highlight_v2" -> {
                drawActionSurface(graphics, theme, rect, true, true, false, accentColor(theme));
                graphics.nextStratum();
                yield true;
            }
            default -> false;
        };
    }

    public static boolean drawStaticSprite(
        GuiGraphicsExtractor graphics,
        @Nullable Identifier spriteId,
        int x,
        int y,
        int width,
        int height,
        int maskTop,
        int maskBottom,
        int maskLeft,
        int maskRight
    ) {
        if (spriteId == null || width <= 0 || height <= 0 || !"jei".equals(spriteId.getNamespace())) {
            return false;
        }
        String path = spriteId.getPath();
        UiTheme theme = activeTheme();
        Rect rect = new Rect(x, y, width, height);
        return switch (path) {
            case "slot" -> {
                drawCarvedSlotWell(graphics, theme, rect, false, false, false);
                yield true;
            }
            case "output_slot" -> {
                drawCarvedSlotWell(graphics, theme, rect, true, false, false);
                yield true;
            }
            case "recipe_arrow" -> {
                drawRecipeArrow(graphics, theme, rect, false, 1f);
                yield true;
            }
            case "recipe_arrow_filled" -> {
                float frac = Math.max(0f, Math.min(1f, (width - maskLeft - maskRight) / (float) width));
                drawRecipeArrow(graphics, theme, rect, true, frac);
                yield true;
            }
            case "recipe_plus_sign" -> {
                drawPlusSign(graphics, theme, rect);
                yield true;
            }
            case "icons/flame_empty" -> {
                drawFluentIconInBox(graphics, IconId.FLAME, rect, 0.86f, ColorUtil.withAlpha(theme.muted(), theme.isHighContrast() ? 0.85f : 0.45f), false);
                yield true;
            }
            case "icons/flame" -> {
                int flameColor = theme.isHighContrast() ? theme.focus() : theme.containers().emberOrange();
                drawMaskedFluentIcon(graphics, IconId.FLAME, rect, maskTop, maskBottom, maskLeft, maskRight, 0.88f, flameColor, true);
                yield true;
            }
            case "brewing_stand_background" -> {
                drawBrewingStandBackground(graphics, theme, rect);
                yield true;
            }
            case "brewing_stand_blaze_heat" -> {
                int heatColor = theme.isHighContrast() ? theme.focus() : theme.containers().emberOrange();
                drawClippedBar(graphics, rect, maskTop, maskBottom, maskLeft, maskRight, heatColor);
                yield true;
            }
            case "brewing_stand_bubbles" -> {
                int bubbleColor = theme.isHighContrast() ? theme.focus() : theme.containers().alchemyMagenta();
                drawBrewingBubbles(graphics, rect, maskTop, maskBottom, maskLeft, maskRight, bubbleColor);
                yield true;
            }
            case "brewing_stand_arrow" -> {
                int arrowColor = theme.isHighContrast() ? theme.focus() : accentColor(theme);
                drawDownwardProgressArrow(graphics, rect, maskTop, maskBottom, maskLeft, maskRight, arrowColor);
                yield true;
            }
            case "icons/shapeless_icon_v2" -> {
                drawFluentIconInBox(graphics, IconId.SYNC, rect, 0.86f, ColorUtil.withAlpha(theme.muted(), theme.isHighContrast() ? 1.0f : 0.86f), false);
                yield true;
            }
            case "icons/info" -> {
                int infoColor = theme.isHighContrast() ? theme.focus() : theme.semantics().info();
                drawFluentIconInBox(graphics, IconId.INFO, rect, 0.84f, infoColor, false);
                yield true;
            }
            case "icons/tag_badge" -> {
                int badgeColor = theme.isHighContrast() ? theme.focus() : accentColor(theme);
                drawFluentIconInBox(graphics, IconId.FILTER, rect, 0.92f, badgeColor, true);
                yield true;
            }
            case "icons/list_badge" -> {
                int badgeColor = theme.isHighContrast() ? theme.focus() : theme.containers().cartographyTeal();
                drawFluentIconInBox(graphics, IconId.LIST, rect, 0.92f, badgeColor, true);
                yield true;
            }
            case "icons/arrow_previous_v2" -> {
                drawFluentIconInBox(graphics, IconId.CHEVRON_LEFT, rect, 0.90f, theme.ink(), false);
                yield true;
            }
            case "icons/arrow_next_v2" -> {
                drawFluentIconInBox(graphics, IconId.CHEVRON_RIGHT, rect, 0.90f, theme.ink(), false);
                yield true;
            }
            default -> false;
        };
    }

    public static int resolveGuiColor(JeiGuiColors.GuiColor color) {
        UiTheme theme = activeTheme();
        boolean hc = theme.isHighContrast();
        return switch (color) {
            case RECIPE_TEXT_WIDGET_TEXT,
                 RECIPE_SCROLL_BOX_TEXT,
                 RECIPE_CATEGORY_ICON_TEXT,
                 RECIPE_CATEGORY_TITLE_TEXT,
                 PAGE_NAVIGATION_TEXT,
                 SEARCH_FIELD_TEXT -> theme.ink();
            case RECIPE_BREWING_STEPS_TEXT,
                 RECIPE_COMPOSTING_CHANCE_TEXT,
                 RECIPE_COOKING_EXPERIENCE_TEXT,
                 RECIPE_COOKING_TIME_TEXT,
                 RECIPE_FUEL_SMELT_COUNT_TEXT,
                 TAG_INFORMATION_TEXT,
                 TAG_INFORMATION_IDENTIFIER_TEXT,
                 TAG_CONTENT_TOOLTIP_COUNT_TEXT -> hc ? theme.ink() : theme.muted();
            case ANVIL_EXPERIENCE_COST_TEXT,
                 GRINDSTONE_EXPERIENCE_REWARD_TEXT -> hc ? theme.focus() : theme.semantics().success();
            case ANVIL_EXPERIENCE_COST_ERROR_TEXT,
                 SEARCH_FIELD_ERROR_TEXT,
                 INGREDIENT_RENDER_ERROR_TEXT -> hc ? theme.focus() : theme.semantics().critical();
            case LOOKUP_HISTORY_LINE -> hc ? theme.edge() : theme.semantics().divider();
            case PAGE_NAVIGATION_BACKGROUND -> hc
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.72f : 0.52f);
            case INTERACTIVE_INGREDIENT_TOOLTIP_SCREEN_DIM -> hc
                ? ColorUtil.withAlpha(theme.surface(), 0.72f)
                : theme.semantics().overlayScrim();
            case BOOKMARKED_RECIPE_OVERLAY -> ColorUtil.withAlpha(hc ? theme.focus() : accentColor(theme), 0.24f);
            case RECIPE_TRANSFER_MISSING_SLOT_HIGHLIGHT -> ColorUtil.withAlpha(theme.semantics().critical(), 0.42f);
            case RECIPE_TRANSFER_BUTTON_HIGHLIGHT -> ColorUtil.withAlpha(theme.semantics().warning(), 0.46f);
            default -> color.getDefaultColor();
        };
    }

    /**
     * Renders JEI's {@code TextWidget} lines using Rodel's FreeType 2 MiSans font and dynamically
     * adapts stale/hardcoded light-paper ink colors against the live Rodel theme.
     */
    public static void drawTextWidgetSequence(
        GuiGraphicsExtractor graphics,
        Font fallbackFont,
        FormattedCharSequence sequence,
        int x,
        int y,
        int rawColor,
        boolean shadow
    ) {
        UiTheme theme = activeTheme();
        int adaptedColor = adaptTextColorToTheme(rawColor, theme);

        StringBuilder plain = new StringBuilder();
        boolean[] complexStyle = {false};
        sequence.accept((idx, style, cp) -> {
            if (style != null && style != Style.EMPTY && (style.getColor() != null || style.isBold() || style.isItalic())) {
                complexStyle[0] = true;
            }
            plain.appendCodePoint(cp);
            return true;
        });

        RodelFontEngine ft = RodelFontEngine.get();
        if (!complexStyle[0] && ft.isAvailable() && plain.length() > 0) {
            float poseScale = Math.max(0.1f, Math.abs(graphics.pose().m00()));
            float deviceScale = ft.currentDeviceScale(poseScale * DESIGN_SCALE);
            float logicalSize = 12.5f;
            float lineH = ft.lineHeight(FontRole.UI_REGULAR, logicalSize);
            float drawX = x / DESIGN_SCALE;
            float drawY = y / DESIGN_SCALE + ((9f / DESIGN_SCALE) - lineH) * 0.5f;
            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            try {
                ft.emitText(graphics, plain.toString(), drawX, drawY, logicalSize, FontRole.UI_REGULAR, adaptedColor, deviceScale);
            } finally {
                graphics.pose().popMatrix();
            }
            return;
        }
        graphics.text(fallbackFont, sequence, x, y, adaptedColor, false);
    }

    private static int adaptTextColorToTheme(int rawColor, UiTheme theme) {
        int r = (rawColor >> 16) & 0xFF;
        int g = (rawColor >> 8) & 0xFF;
        int b = rawColor & 0xFF;
        int maxC = Math.max(r, Math.max(g, b));
        int minC = Math.min(r, Math.min(g, b));
        boolean neutral = (maxC - minC) <= 36;
        float lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;

        if (theme.isHighContrast()) {
            return neutral ? theme.ink() : theme.focus();
        }
        if (neutral) {
            if (theme.isLight() && lum > 0.55f) {
                return theme.muted();
            }
            if (!theme.isLight() && lum < 0.55f) {
                return lum < 0.30f ? theme.ink() : theme.muted();
            }
        }
        return (rawColor & 0xFF000000) == 0 ? (0xFF000000 | rawColor) : rawColor;
    }

    // -------------------------------------------------------------------------
    // Geometric Progress Arrows, Plus Signs, Flames & Brewing Conduits
    // -------------------------------------------------------------------------

    private static void drawRecipeArrow(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect rect,
        boolean filled,
        float fillFraction
    ) {
        if (rect.isEmpty() || (filled && fillFraction <= 0.005f)) {
            return;
        }
        int color = filled
            ? (theme.isHighContrast() ? theme.focus() : accentColor(theme))
            : ColorUtil.withAlpha(theme.muted(), theme.isHighContrast() ? 0.85f : 0.44f);
        float maxW = filled ? (rect.width() * Math.max(0f, Math.min(1f, fillFraction))) : rect.width();
        if (maxW <= 0.5f) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        float cy = rect.y() + rect.height() * 0.5f;
        float shaftX = rect.x() + 1f;
        float tipX = rect.right() - 1f;
        float headLen = Math.min(6f, rect.width() * 0.34f);
        float headBaseX = tipX - headLen;

        float shaftEnd = Math.min(rect.x() + maxW, headBaseX + 1f);
        if (shaftEnd > shaftX) {
            emitFlat(graphics, new Rect(shaftX, cy - 1.25f, shaftEnd - shaftX, 2.5f), color, scissor);
        }

        float clipRight = rect.x() + maxW;
        int steps = Math.max(4, Math.round(headLen));
        float stepW = headLen / steps;
        for (int i = 0; i < steps; i++) {
            float sx0 = headBaseX + i * stepW;
            float sx1 = Math.min(clipRight, sx0 + stepW + 0.25f);
            if (sx1 <= sx0) {
                break;
            }
            float t = (i + 0.5f) / steps;
            float halfH = Math.max(0.75f, (1f - t) * Math.min(5.5f, rect.height() * 0.36f));
            emitFlat(graphics, new Rect(sx0, cy - halfH, sx1 - sx0, halfH * 2f), color, scissor);
        }
    }

    private static void drawPlusSign(GuiGraphicsExtractor graphics, UiTheme theme, Rect rect) {
        if (rect.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        int color = theme.isHighContrast() ? theme.ink() : ColorUtil.withAlpha(theme.muted(), 0.85f);
        float len = Math.min(rect.width(), rect.height()) * 0.72f;
        float thick = 2.0f;
        float cx = rect.x() + rect.width() * 0.5f;
        float cy = rect.y() + rect.height() * 0.5f;
        emitFlat(graphics, new Rect(cx - len * 0.5f, cy - thick * 0.5f, len, thick), color, scissor);
        emitFlat(graphics, new Rect(cx - thick * 0.5f, cy - len * 0.5f, thick, len), color, scissor);
    }

    private static void drawBrewingStandBackground(GuiGraphicsExtractor graphics, UiTheme theme, Rect rect) {
        if (rect.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        int track = theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(theme.muted(), theme.isLight() ? 0.34f : 0.32f);
        float spineX = rect.x() + 31f;
        emitFlat(graphics, new Rect(spineX, rect.y() + 18f, 2f, 24f), track, scissor);
        emitFlat(graphics, new Rect(rect.x() + 14f, rect.y() + 36f, 36f, 2f), track, scissor);
        emitFlat(graphics, new Rect(rect.x() + 14f, rect.y() + 36f, 2f, 6f), track, scissor);
        emitFlat(graphics, new Rect(rect.x() + 48f, rect.y() + 36f, 2f, 6f), track, scissor);
        emitFlat(graphics, new Rect(rect.x() + 5f, rect.y() + 29f, 18f, 4f), track, scissor);
    }

    private static void drawClippedBar(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int maskTop,
        int maskBottom,
        int maskLeft,
        int maskRight,
        int color
    ) {
        float x0 = rect.x() + maskLeft;
        float y0 = rect.y() + maskTop;
        float w = rect.width() - maskLeft - maskRight;
        float h = rect.height() - maskTop - maskBottom;
        if (w <= 0.5f || h <= 0.5f) {
            return;
        }
        emitFlat(graphics, new Rect(x0, y0, w, h), color, graphics.scissorStack.peek());
    }

    private static void drawBrewingBubbles(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int maskTop,
        int maskBottom,
        int maskLeft,
        int maskRight,
        int color
    ) {
        float clipTop = rect.y() + maskTop;
        float clipBot = rect.bottom() - maskBottom;
        if (clipBot <= clipTop + 0.5f) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        float[][] bubbles = {
            {0.25f, 0.82f, 3.0f},
            {0.68f, 0.64f, 3.5f},
            {0.34f, 0.44f, 2.5f},
            {0.62f, 0.24f, 3.0f},
            {0.42f, 0.10f, 2.0f}
        };
        for (float[] b : bubbles) {
            float bx = rect.x() + rect.width() * b[0] - b[2] * 0.5f;
            float by = rect.y() + rect.height() * b[1] - b[2] * 0.5f;
            float y0 = Math.max(clipTop, by);
            float y1 = Math.min(clipBot, by + b[2]);
            if (y1 > y0 + 0.25f) {
                emitFlat(graphics, new Rect(bx, y0, b[2], y1 - y0), color, scissor);
            }
        }
    }

    private static void drawDownwardProgressArrow(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int maskTop,
        int maskBottom,
        int maskLeft,
        int maskRight,
        int color
    ) {
        float clipTop = rect.y() + maskTop;
        float clipBot = rect.bottom() - maskBottom;
        if (clipBot <= clipTop + 0.5f) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        float cx = rect.x() + rect.width() * 0.5f;
        float headH = Math.min(5f, rect.height() * 0.25f);
        float shaftEnd = Math.min(clipBot, rect.bottom() - headH);
        if (shaftEnd > clipTop) {
            emitFlat(graphics, new Rect(cx - 1.25f, clipTop, 2.5f, shaftEnd - clipTop), color, scissor);
        }
        float headStart = rect.bottom() - headH;
        if (clipBot > headStart) {
            int steps = Math.max(3, Math.round(headH));
            float stepH = headH / steps;
            for (int i = 0; i < steps; i++) {
                float sy0 = Math.max(clipTop, headStart + i * stepH);
                float sy1 = Math.min(clipBot, headStart + (i + 1) * stepH + 0.25f);
                if (sy1 <= sy0) {
                    continue;
                }
                float t = (i + 0.5f) / steps;
                float halfW = Math.max(0.75f, (1f - t) * Math.min(4.0f, rect.width() * 0.45f));
                emitFlat(graphics, new Rect(cx - halfW, sy0, halfW * 2f, sy1 - sy0), color, scissor);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Fluent System Icons & FreeType 2 MiSans Typography Helpers
    // -------------------------------------------------------------------------

    private static void drawMaskedFluentIcon(
        GuiGraphicsExtractor graphics,
        IconId icon,
        Rect box,
        int maskTop,
        int maskBottom,
        int maskLeft,
        int maskRight,
        float fillScale,
        int color,
        boolean filled
    ) {
        int x0 = Math.round(box.x() + maskLeft);
        int y0 = Math.round(box.y() + maskTop);
        int x1 = Math.round(box.right() - maskRight);
        int y1 = Math.round(box.bottom() - maskBottom);
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        boolean clipped = maskTop > 0 || maskBottom > 0 || maskLeft > 0 || maskRight > 0;
        if (clipped) {
            graphics.enableScissor(x0, y0, x1, y1);
        }
        try {
            drawFluentIconInBox(graphics, icon, box, fillScale, color, filled);
        } finally {
            if (clipped) {
                graphics.disableScissor();
            }
        }
    }

    public static void drawFluentIconInBox(
        GuiGraphicsExtractor graphics,
        IconId icon,
        Rect box,
        float fillScale,
        int color,
        boolean filled
    ) {
        if (box.isEmpty()) {
            return;
        }
        float poseScale = Math.max(0.1f, Math.abs(graphics.pose().m00()));
        float effectiveDesignScale = poseScale * DESIGN_SCALE;
        float iconGuiSize = Math.min(box.width(), box.height()) * fillScale;
        float iconLogicalSize = iconGuiSize / DESIGN_SCALE;
        float ixLogical = (box.x() + (box.width() - iconGuiSize) * 0.5f) / DESIGN_SCALE;
        float iyLogical = (box.y() + (box.height() - iconGuiSize) * 0.5f) / DESIGN_SCALE;

        graphics.pose().pushMatrix();
        graphics.pose().scale(DESIGN_SCALE);
        try {
            RodelIcons.draw(graphics, icon, ixLogical, iyLogical, iconLogicalSize, color, filled, effectiveDesignScale);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    public static float measureTextGuiWidth(String text, FontRole role, float logicalSize) {
        if (text == null || text.isEmpty()) {
            return 0f;
        }
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
            return ft.measureWidth(text, role, logicalSize, deviceScale) * DESIGN_SCALE;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.font != null ? mc.font.width(text) : text.length() * 6f;
    }

    public static void drawCenteredText(
        GuiGraphicsExtractor graphics,
        @Nullable Font fallbackFont,
        String text,
        float x,
        float y,
        float width,
        float height,
        FontRole role,
        float logicalSize,
        int color
    ) {
        if (text == null || text.isEmpty() || width <= 0f || height <= 0f) {
            return;
        }
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            float poseScale = Math.max(0.1f, Math.abs(graphics.pose().m00()));
            float deviceScale = ft.currentDeviceScale(poseScale * DESIGN_SCALE);
            float maxLogicalW = width / DESIGN_SCALE;
            String fitted = truncateToWidth(ft, text, role, logicalSize, deviceScale, maxLogicalW);
            float textW = ft.measureWidth(fitted, role, logicalSize, deviceScale);
            float lineH = ft.lineHeight(role, logicalSize);
            float drawX = x / DESIGN_SCALE + Math.max(0f, (maxLogicalW - textW) * 0.5f);
            float drawY = y / DESIGN_SCALE + ((height / DESIGN_SCALE) - lineH) * 0.5f;
            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            try {
                ft.emitText(graphics, fitted, drawX, drawY, logicalSize, role, color, deviceScale);
            } finally {
                graphics.pose().popMatrix();
            }
        } else if (fallbackFont != null) {
            String fitted = fallbackFont.plainSubstrByWidth(text, Math.round(width));
            int tx = Math.round(x + Math.max(0f, (width - fallbackFont.width(fitted)) * 0.5f));
            int ty = Math.round(y + Math.max(0f, (height - fallbackFont.lineHeight) * 0.5f));
            graphics.text(fallbackFont, fitted, tx, ty, color, false);
        }
    }

    public static void drawLeftText(
        GuiGraphicsExtractor graphics,
        @Nullable Font fallbackFont,
        String text,
        float x,
        float y,
        float width,
        float height,
        FontRole role,
        float logicalSize,
        int color
    ) {
        if (text == null || text.isEmpty() || width <= 0f || height <= 0f) {
            return;
        }
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            float poseScale = Math.max(0.1f, Math.abs(graphics.pose().m00()));
            float deviceScale = ft.currentDeviceScale(poseScale * DESIGN_SCALE);
            float maxLogicalW = width / DESIGN_SCALE;
            String fitted = truncateToWidth(ft, text, role, logicalSize, deviceScale, maxLogicalW);
            float lineH = ft.lineHeight(role, logicalSize);
            float drawX = x / DESIGN_SCALE;
            float drawY = y / DESIGN_SCALE + ((height / DESIGN_SCALE) - lineH) * 0.5f;
            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            try {
                ft.emitText(graphics, fitted, drawX, drawY, logicalSize, role, color, deviceScale);
            } finally {
                graphics.pose().popMatrix();
            }
        } else if (fallbackFont != null) {
            String fitted = fallbackFont.plainSubstrByWidth(text, Math.round(width));
            int ty = Math.round(y + Math.max(0f, (height - fallbackFont.lineHeight) * 0.5f));
            graphics.text(fallbackFont, fitted, Math.round(x), ty, color, false);
        }
    }

    public static void drawRightText(
        GuiGraphicsExtractor graphics,
        @Nullable Font fallbackFont,
        String text,
        float x,
        float y,
        float width,
        float height,
        FontRole role,
        float logicalSize,
        int color
    ) {
        if (text == null || text.isEmpty() || width <= 0f || height <= 0f) {
            return;
        }
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            float poseScale = Math.max(0.1f, Math.abs(graphics.pose().m00()));
            float deviceScale = ft.currentDeviceScale(poseScale * DESIGN_SCALE);
            float maxLogicalW = width / DESIGN_SCALE;
            String fitted = truncateToWidth(ft, text, role, logicalSize, deviceScale, maxLogicalW);
            float textW = ft.measureWidth(fitted, role, logicalSize, deviceScale);
            float lineH = ft.lineHeight(role, logicalSize);
            float drawX = (x + width) / DESIGN_SCALE - textW;
            float drawY = y / DESIGN_SCALE + ((height / DESIGN_SCALE) - lineH) * 0.5f;
            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            try {
                ft.emitText(graphics, fitted, drawX, drawY, logicalSize, role, color, deviceScale);
            } finally {
                graphics.pose().popMatrix();
            }
        } else if (fallbackFont != null) {
            String fitted = fallbackFont.plainSubstrByWidth(text, Math.round(width));
            int tx = Math.round(x + width - fallbackFont.width(fitted));
            int ty = Math.round(y + Math.max(0f, (height - fallbackFont.lineHeight) * 0.5f));
            graphics.text(fallbackFont, fitted, tx, ty, color, false);
        }
    }

    private static String truncateToWidth(
        RodelFontEngine ft,
        String text,
        FontRole role,
        float logicalSize,
        float deviceScale,
        float maxLogicalW
    ) {
        if (ft.measureWidth(text, role, logicalSize, deviceScale) <= maxLogicalW) {
            return text;
        }
        float ellipsisW = ft.measureWidth("…", role, logicalSize, deviceScale);
        float budget = Math.max(0f, maxLogicalW - ellipsisW);
        int end = text.length();
        while (end > 1 && ft.measureWidth(text.substring(0, end), role, logicalSize, deviceScale) > budget) {
            end--;
        }
        return text.substring(0, Math.max(1, end)) + "…";
    }

    private static Rect insetRect(Rect r, float inset) {
        return new Rect(
            r.x() + inset,
            r.y() + inset,
            Math.max(0f, r.width() - inset * 2f),
            Math.max(0f, r.height() - inset * 2f)
        );
    }

    private static Rect toLogicalRect(Rect guiRect) {
        return new Rect(
            guiRect.x() / DESIGN_SCALE,
            guiRect.y() / DESIGN_SCALE,
            guiRect.width() / DESIGN_SCALE,
            guiRect.height() / DESIGN_SCALE
        );
    }

    private static void emitOrnament(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Rect guiRect,
        JeiSurfaceStyle style,
        int panelRole,
        @Nullable ScreenRectangle scissor
    ) {
        if (theme.isHighContrast() || guiRect.width() <= 3f || guiRect.height() <= 3f) {
            return;
        }
        Rect logicalBounds = insetRect(toLogicalRect(guiRect), 1.5f);
        if (logicalBounds.isEmpty()) {
            return;
        }
        int motifColor = theme.isLight()
            ? ColorUtil.lerp(style.primaryAura(), theme.ink(), 0.24f)
            : ColorUtil.lerp(style.primaryAura(), theme.bevelHighlight(), 0.32f);
        float auraIntensity;
        float motifIntensity;
        if (panelRole == SurfaceOrnamentPayload.ROLE_HERO) {
            auraIntensity = theme.isLight() ? 0.58f : 0.86f;
            motifIntensity = theme.isLight() ? 0.72f : 0.84f;
        } else if (panelRole == SurfaceOrnamentPayload.ROLE_HEADER) {
            auraIntensity = theme.isLight() ? 0.44f : 0.68f;
            motifIntensity = theme.isLight() ? 0.52f : 0.62f;
        } else {
            auraIntensity = theme.isLight() ? 0.26f : 0.38f;
            motifIntensity = theme.isLight() ? 0.40f : 0.50f;
        }
        SurfaceOrnamentPayload payload = new SurfaceOrnamentPayload(
            style.motifId(),
            panelRole,
            style.primaryAura(),
            style.secondaryAura(),
            motifColor,
            auraIntensity,
            motifIntensity,
            theme.isLight()
        );
        graphics.pose().pushMatrix();
        graphics.pose().scale(DESIGN_SCALE);
        try {
            RodelOrnamentRenderer.emit(graphics, logicalBounds, payload, 1.0f, scissor);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private static void emitLogicalReveal(
        GuiGraphicsExtractor graphics,
        Rect logicalRect,
        float pointerLogicalX,
        float pointerLogicalY,
        float borderRadiusPx,
        float fillRadiusPx,
        float borderWidth,
        int borderColor,
        int fillColor
    ) {
        DrawCommand.Reveal reveal = new DrawCommand.Reveal(
            logicalRect,
            0f,
            pointerLogicalX,
            pointerLogicalY,
            borderRadiusPx,
            fillRadiusPx,
            borderWidth,
            borderColor,
            fillColor,
            0f
        );
        ScreenRectangle scissor = graphics.scissorStack.peek();
        graphics.pose().pushMatrix();
        graphics.pose().scale(DESIGN_SCALE);
        try {
            RevealRenderState state = RevealRenderState.create(graphics.pose(), reveal, scissor);
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
            }
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private static void emitGradient(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int startColor,
        int endColor,
        boolean horizontal,
        @Nullable ScreenRectangle scissor
    ) {
        if (rect.isEmpty()) {
            return;
        }
        GradientRenderState state = GradientRenderState.create(graphics.pose(), rect, startColor, endColor, horizontal, scissor);
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        }
    }

    private static void emitHollowBorder(
        GuiGraphicsExtractor graphics,
        Rect rect,
        float thickness,
        int color,
        @Nullable ScreenRectangle scissor
    ) {
        if (rect.isEmpty() || thickness <= 0f || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        float outerW = rect.width() + thickness * 2f;
        emitFlat(graphics, new Rect(rect.x() - thickness, rect.y() - thickness, outerW, thickness), color, scissor);
        emitFlat(graphics, new Rect(rect.x() - thickness, rect.bottom(), outerW, thickness), color, scissor);
        emitFlat(graphics, new Rect(rect.x() - thickness, rect.y(), thickness, rect.height()), color, scissor);
        emitFlat(graphics, new Rect(rect.right(), rect.y(), thickness, rect.height()), color, scissor);
    }

    private static void emitLocalBlur(
        GuiGraphicsExtractor graphics,
        Rect rect,
        UiTheme theme,
        float blurStrength,
        int blurTintColor,
        float tintOpacity,
        @Nullable ScreenRectangle scissor
    ) {
        if (rect.isEmpty() || theme.isHighContrast()) {
            return;
        }
        HudLocalBlurRenderState blur = HudLocalBlurRenderState.create(
            graphics.pose(),
            rect,
            1.0f,
            blurStrength,
            blurTintColor,
            tintOpacity,
            theme.isLight(),
            1.0f,
            scissor
        );
        if (blur != null) {
            graphics.guiRenderState.addGuiElement(blur);
        }
    }

    private static void emitFlat(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int color,
        @Nullable ScreenRectangle scissor
    ) {
        emitSurface(graphics, rect, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, scissor);
    }

    private static void emitSurface(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int top,
        int bot,
        float borderW,
        int borderColor,
        BevelStyle bevel,
        int bevelHighlight,
        int bevelShadow,
        @Nullable ScreenRectangle scissor
    ) {
        if (rect.isEmpty()) {
            return;
        }
        DrawCommand.Surface surface = new DrawCommand.Surface(
            rect,
            0f,
            top,
            bot,
            borderW,
            borderColor,
            bevel,
            bevelHighlight,
            bevelShadow,
            0
        );
        SurfaceSdfRenderState state = SurfaceSdfRenderState.create(graphics.pose(), surface, scissor);
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        } else if (((top >>> 24) & 0xFF) > 0) {
            graphics.fill(
                Math.round(rect.x()),
                Math.round(rect.y()),
                Math.round(rect.right()),
                Math.round(rect.bottom()),
                top
            );
        }
    }
}
