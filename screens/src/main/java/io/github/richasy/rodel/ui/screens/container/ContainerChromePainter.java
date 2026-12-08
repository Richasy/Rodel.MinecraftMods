package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ContainerPalette;
import io.github.richasy.rodel.ui.core.theme.EditorialCtaPalette;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Pure-Java architectural painter for Rodel's open-air Spatial Field Studio container experience.
 *
 * <p>Breaks free from Minecraft's cramped 2009 176x166 grid while continuing Rodel's signature
 * sharp-90° architectural language: sealed frosted glass plates ({@code localBlur} strictly inset
 * 2px with zero outer fog bleed, disabled in High Contrast), symmetric 4-sided raised studio
 * bevels, open-air heroic 3D character pedestal with anatomical flanking armor sockets, separated
 * Quick Workbench / Backpack / HUD-twin Quickbar modules, and a full-height Recipe Book Atelier.
 *
 * <p>Zero hardcoded hex color literals; every color derives strictly from {@link UiTheme} tokens.
 */
public final class ContainerChromePainter {
    public static final float LOGICAL_PER_GUI = SpatialContainerLayout.LOGICAL_PER_GUI;

    private ContainerChromePainter() {}

    /**
     * Paints a subtle atmospheric focus veil over the live 3D world while keeping the world vivid
     * around and between the floating studio modules.
     */
    public static void paintWorldFocusVeil(SceneCanvas canvas, UiTheme theme, Rect viewport) {
        paintWorldFocusVeil(canvas, theme, viewport, ContainerFramingMode.CENTERED, 1f);
    }

    /**
     * Paints a subtle atmospheric focus veil over the live 3D world. In
     * {@link ContainerFramingMode#IMMERSIVE_RIGHT} mode the veil uses a horizontal directional
     * gradient so the left-third 3D character showcase stays bright and unobstructed while the
     * right-side frosted studio keeps crisp legibility.
     */
    public static void paintWorldFocusVeil(
        SceneCanvas canvas,
        UiTheme theme,
        Rect viewport,
        ContainerFramingMode framingMode,
        float alphaScale
    ) {
        float safeAlpha = Math.max(0f, Math.min(1f, alphaScale));
        if (viewport.isEmpty() || safeAlpha <= 0.002f) {
            return;
        }
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            emitFlat(canvas, viewport, radius, ColorUtil.withAlpha(theme.surface(), 0.72f * safeAlpha));
            return;
        }
        if (framingMode == ContainerFramingMode.IMMERSIVE_RIGHT) {
            int leftClear = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.02f * safeAlpha)
                : ColorUtil.withAlpha(theme.shadeTop(), 0.04f * safeAlpha);
            int rightShade = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.22f * safeAlpha)
                : ColorUtil.withAlpha(theme.shadeBottom(), 0.50f * safeAlpha);
            canvas.shadeGradient(viewport, leftClear, rightShade, true);
            int floorTint = theme.isLight()
                ? ColorUtil.withAlpha(theme.ink(), 0.05f * safeAlpha)
                : ColorUtil.withAlpha(theme.shadeBottom(), 0.16f * safeAlpha);
            canvas.surface(viewport, radius, 0, floorTint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        int veilTop = theme.isLight()
            ? ColorUtil.withAlpha(theme.surface(), 0.14f * safeAlpha)
            : ColorUtil.withAlpha(theme.shadeTop(), 0.28f * safeAlpha);
        int veilBot = theme.isLight()
            ? ColorUtil.withAlpha(theme.ink(), 0.10f * safeAlpha)
            : ColorUtil.withAlpha(theme.shadeBottom(), 0.46f * safeAlpha);
        canvas.surface(viewport, radius, veilTop, veilBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    /**
     * Paints the frameless editorial top bar: left architectural title + live telemetry chip, and
     * right sculpted Recipe Book toggle pill separated by open 3D world sky.
     */
    public static void paintEditorialHeader(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStrings strings,
        boolean toggleHovered,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        Rect header = layout.headerRect();
        if (header.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float radius = theme.cornerRadius();

        String title = state.title().isBlank() ? strings.inventorySectionTitle() : state.title();
        ContainerChromeState.PlayerTelemetry tel = state.telemetry();
        String metaOverride = state.station().headerMetaOverride();
        String metaText = !metaOverride.isBlank()
            ? metaOverride
            : (tel.playerName().isBlank()
                ? ("Lv." + tel.experienceLevel())
                : (tel.playerName() + "  ·  Lv." + tel.experienceLevel()));

        float titleSize = 20f * s;
        float metaSize = 11.5f * s;
        float titleW = ctx.textMeasurer().measureWidth(title, FontRole.UI_SEMIBOLD, titleSize);
        float metaW = ctx.textMeasurer().measureWidth(metaText, FontRole.UI_REGULAR, metaSize);
        float padX = 14f * s;
        float iconSz = 18f * s;
        float accentW = 3f;
        float plateW = Math.min(
            header.width() - layout.headerCatalogToggleRect().width() - 16f * s,
            accentW + padX + iconSz + 10f * s + titleW + 14f * s + metaW + padX
        );
        Rect titlePlate = new Rect(header.x(), header.y(), Math.max(120f * s, plateW), header.height());
        paintStationModule(canvas, theme, titlePlate, false, state.kind(), ContainerOrnamentPayload.ROLE_HEADER);

        int accent = resolveStationAccent(theme, state.kind());
        emitFlat(
            canvas,
            new Rect(titlePlate.x() + 1f, titlePlate.y() + 1f, accentW, Math.max(0f, titlePlate.height() - 2f)),
            radius,
            accent
        );

        float curX = titlePlate.x() + accentW + padX;
        float midY = titlePlate.y() + titlePlate.height() * 0.5f;
        drawIcon(
            canvas,
            state.headerIcon(),
            curX,
            midY - iconSz * 0.5f,
            iconSz,
            accent
        );
        curX += iconSz + 10f * s;

        drawTextBox(
            canvas,
            ctx,
            title,
            new Rect(curX, titlePlate.y(), titleW + 6f, titlePlate.height()),
            FontRole.UI_SEMIBOLD,
            titleSize,
            theme.ink(),
            DrawCommand.TextAlign.LEFT
        );
        curX += titleW + 14f * s;

        if (curX + metaW <= titlePlate.right() - 8f * s) {
            emitFlat(canvas, new Rect(curX - 7f * s, midY - 7f * s, 1f, 14f * s), radius, dividerColor(theme));
            drawTextBox(
                canvas,
                ctx,
                metaText,
                new Rect(curX, titlePlate.y() + 1f * s, titlePlate.right() - curX - 8f * s, titlePlate.height()),
                FontRole.UI_REGULAR,
                metaSize,
                theme.muted(),
                DrawCommand.TextAlign.LEFT
            );
        }

        if (state.hasCatalogToggle()) {
            SideCatalogState cat = state.catalog();
            String catLabel = !cat.title().isBlank() ? cat.title() : strings.recipeBookTitle();
            IconId catIcon = cat.icon() != null ? cat.icon() : IconId.BOOK_OPEN;
            boolean allowReveal = !reducedMotion && !(cat.visible() && cat.overlay() != null);
            paintActionPill(
                canvas,
                ctx,
                layout.headerCatalogToggleRect(),
                catIcon,
                catLabel,
                state.catalogOpen(),
                toggleHovered,
                accent,
                state.kind(),
                state.pointerLogicalX(),
                state.pointerLogicalY(),
                allowReveal,
                s
            );
        }
    }

    /**
     * Paints the Left Wing in Heroic Character &amp; Equipment Rig mode (Survival Inventory).
     */
    public static void paintCharacterStudioWing(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStrings strings,
        boolean equipTabHovered,
        boolean recipeTabHovered,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        Rect wing = layout.leftWingRect();
        if (wing.isEmpty()) {
            return;
        }
        if (layout.compactEquipmentRail()) {
            paintCompactEquipmentRail(canvas, ctx, state);
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float radius = theme.cornerRadius();
        int stationAccent = resolveStationAccent(theme, state.kind());

        paintStationModule(canvas, theme, wing, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
        paintLeftWingModeBar(canvas, ctx, state, strings, false, equipTabHovered, recipeTabHovered, false, reducedMotion);

        Rect stage = layout.characterStageRect();
        if (!stage.isEmpty()) {
            if (!theme.isHighContrast()) {
                int stageTop = theme.isLight()
                    ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.22f)
                    : ColorUtil.withAlpha(theme.bevelHighlight(), 0.045f);
                int stageBot = theme.isLight()
                    ? ColorUtil.withAlpha(theme.ink(), 0.06f)
                    : ColorUtil.withAlpha(theme.hud().textShadow(), 0.22f);
                canvas.surface(stage, radius, stageTop, stageBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            paintCornerDraftingBrackets(
                canvas,
                theme,
                stage,
                10f * s,
                1.25f,
                theme.isHighContrast() ? 0 : ColorUtil.withAlpha(stationAccent, theme.isLight() ? 0.50f : 0.44f)
            );
        }

        Rect ped = layout.characterPedestalRect();
        if (!ped.isEmpty()) {
            paintStudioPedestal(canvas, theme, ped);
        }

        Rect offhand = layout.offhandSlotRect();
        if (!offhand.isEmpty()) {
            drawTextBox(
                canvas,
                ctx,
                strings.offhandLabel(),
                new Rect(offhand.x() - 10f * s, offhand.bottom() + 4f * s, offhand.width() + 20f * s, 14f * s),
                FontRole.UI_SEMIBOLD,
                10.5f * s,
                theme.muted(),
                DrawCommand.TextAlign.CENTER
            );
        }

        paintVitalsTelemetryStrip(canvas, ctx, layout.vitalsStripRect(), state.telemetry(), strings, s);
    }

    /**
     * Paints the streamlined right-docked Equipment Rail used when the live 3D third-person
     * character occupies the left showcase stage, displaying armor sockets, offhand socket, and
     * compact HP/Armor telemetry with zero duplicate paper doll.
     */
    private static void paintCompactEquipmentRail(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state
    ) {
        SpatialContainerLayout layout = state.layout();
        Rect rail = layout.leftWingRect();
        if (rail.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = resolveStationAccent(theme, state.kind());

        paintStationModule(canvas, theme, rail, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);

        float headerIconSz = 14f * s;
        drawIcon(
            canvas,
            IconId.SHIELD,
            rail.x() + rail.width() * 0.5f - headerIconSz * 0.5f,
            rail.y() + 11f * s,
            headerIconSz,
            accent
        );
        emitFlat(
            canvas,
            new Rect(rail.x() + 14f * s, rail.y() + 30f * s, rail.width() - 28f * s, 1f),
            r,
            dividerColor(theme)
        );

        List<Rect> armor = layout.armorSlotRects();
        Rect offhand = layout.offhandSlotRect();
        if (armor.size() >= 4 && !offhand.isEmpty()) {
            float divY = (armor.get(3).bottom() + offhand.y()) * 0.5f;
            emitFlat(
                canvas,
                new Rect(rail.x() + 16f * s, divY, rail.width() - 32f * s, 1f),
                r,
                dividerColor(theme)
            );
        }

        Rect strip = layout.vitalsStripRect();
        if (!strip.isEmpty()) {
            HudPalette hud = theme.hud();
            int trayBg = theme.isHighContrast()
                ? hud.slotFill()
                : ColorUtil.withAlpha(hud.slotFill(), theme.isLight() ? 0.68f : 0.72f);
            canvas.surface(strip, r, trayBg, trayBg, 1.0f, dividerColor(theme), BevelStyle.FLAT, 0, 0, 0);

            ContainerChromeState.PlayerTelemetry tel = state.telemetry();
            float rowH = strip.height() * 0.5f;
            paintCompactVitalRow(
                canvas,
                ctx,
                new Rect(strip.x(), strip.y(), strip.width(), rowH),
                IconId.HEART,
                hud.vitalHeart(),
                tel.health() + "/" + Math.max(1, tel.maxHealth()),
                s
            );
            emitFlat(
                canvas,
                new Rect(strip.x() + 8f * s, strip.y() + rowH, strip.width() - 16f * s, 1f),
                r,
                dividerColor(theme)
            );
            paintCompactVitalRow(
                canvas,
                ctx,
                new Rect(strip.x(), strip.y() + rowH, strip.width(), rowH),
                IconId.SHIELD,
                theme.semantics().info(),
                Integer.toString(tel.armor()),
                s
            );
        }
    }

    private static void paintCompactVitalRow(
        SceneCanvas canvas,
        UiContext ctx,
        Rect row,
        IconId icon,
        int iconColor,
        String value,
        float scale
    ) {
        UiTheme theme = ctx.theme();
        float iconSz = 11f * scale;
        float textSize = 11f * scale;
        float gap = 5f * scale;
        float textW = ctx.textMeasurer().measureWidth(value, FontRole.UI_SEMIBOLD, textSize);
        float totalW = iconSz + gap + textW;
        float startX = row.x() + Math.max(4f * scale, (row.width() - totalW) * 0.5f);
        drawIcon(canvas, icon, startX, row.y() + row.height() * 0.5f - iconSz * 0.5f, iconSz, iconColor);
        drawTextBox(
            canvas,
            ctx,
            value,
            new Rect(startX + iconSz + gap, row.y(), Math.max(16f, row.right() - (startX + iconSz + gap) - 2f), row.height()),
            FontRole.UI_SEMIBOLD,
            textSize,
            theme.ink(),
            DrawCommand.TextAlign.LEFT
        );
    }

    /**
     * Paints the Left Wing in Full-Height Pluggable Side Catalog mode (shared across Survival
     * Inventory, Crafting Table, and future Rodel JEI catalog providers).
     */
    public static void paintCatalogAtelierWing(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStrings strings,
        boolean equipTabHovered,
        boolean catalogTabHovered,
        boolean closeHovered,
        boolean filterHovered,
        boolean prevHovered,
        boolean nextHovered,
        boolean reducedMotion,
        boolean searchFocused
    ) {
        SpatialContainerLayout layout = state.layout();
        Rect wing = layout.leftWingRect();
        SideCatalogState cat = state.catalog();
        if (wing.isEmpty() || !cat.visible()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float radius = theme.cornerRadius();
        int stationAccent = resolveStationAccent(theme, state.kind());

        paintStationModule(canvas, theme, wing, true, state.kind(), ContainerOrnamentPayload.ROLE_SUPPORT);
        paintLeftWingModeBar(canvas, ctx, state, strings, true, equipTabHovered, catalogTabHovered, closeHovered, reducedMotion);

        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();
        boolean overlayOpen = cat.overlay() != null;
        boolean allowReveal = !overlayOpen && !reducedMotion;
        int revealBase = resolveRevealLightBase(theme, state.kind(), stationAccent, false);

        for (SideCatalogState.CatalogTab tab : cat.tabs()) {
            paintHorizontalCatalogTab(canvas, theme, tab, stationAccent, revealBase, px, py, allowReveal);
        }

        if (!layout.catalogSearchRect().isEmpty()) {
            Rect searchRect = layout.catalogSearchRect();
            if (!cat.supportsFilterToggle() && !layout.catalogFilterRect().isEmpty()) {
                searchRect = new Rect(
                    searchRect.x(),
                    searchRect.y(),
                    Math.max(searchRect.width(), layout.catalogFilterRect().right() - searchRect.x()),
                    searchRect.height()
                );
            }
            paintArchitecturalInputBox(
                canvas,
                theme,
                searchRect,
                true,
                searchFocused,
                !overlayOpen && searchRect.contains(px, py),
                px,
                py,
                allowReveal
            );
        }

        if (cat.supportsFilterToggle()) {
            String filterLbl = !cat.filterLabel().isBlank()
                ? cat.filterLabel()
                : (cat.filterActive() ? strings.craftableShortLabel() : strings.allRecipesShortLabel());
            paintFilterPill(
                canvas,
                ctx,
                layout.catalogFilterRect(),
                cat.filterActive(),
                filterHovered,
                filterLbl,
                stationAccent,
                revealBase,
                px,
                py,
                allowReveal,
                s
            );
        }

        int readyAccent = theme.isHighContrast()
            ? theme.focus()
            : resolveSocketIconColor(theme, theme.semantics().success());
        int subMarkColor = theme.isHighContrast()
            ? theme.focus()
            : ColorUtil.withAlpha(theme.isLight() ? theme.primary() : theme.editorialCta().fillTop(), theme.isLight() ? 0.72f : 0.78f);

        for (SideCatalogState.CatalogEntry entry : cat.entries()) {
            Rect tile = entry.rectLogical();
            if (tile.isEmpty()) {
                continue;
            }
            // Unified calm carved well across all catalog tiles across Dark and Light themes.
            paintCarvedSlotCavity(canvas, theme, tile, false, false);

            if (entry.available()) {
                // Crisp subtle readiness bar in top-left indicates immediately available item.
                emitFlat(
                    canvas,
                    new Rect(tile.x() + 2f, tile.y() + 2f, Math.max(8f, 12f * s), 2f),
                    radius,
                    readyAccent
                );
                if (!theme.isHighContrast()) {
                    int readyRim = ColorUtil.withAlpha(readyAccent, theme.isLight() ? 0.34f : 0.36f);
                    canvas.surface(tile, radius, 0, 0, 1.0f, readyRim, BevelStyle.FLAT, 0, 0, 0);
                }
            } else if (!theme.isHighContrast()) {
                // Gentle uniform recessed shade distinguishes unavailable items calmly in both Dark and Light.
                int dimWash = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.06f : 0.22f);
                emitFlat(canvas, insetRect(tile, 1.5f), radius, dimWash);
            }

            if (allowReveal && !theme.isHighContrast()) {
                emitSlotReveal(canvas, theme, tile, px, py, revealBase, entry.hovered());
            }

            if (entry.hasSubEntries()) {
                // Unified architectural top-right corner bracket for multi-variant / expandable entries.
                float arm = Math.max(4f, 5.5f * s);
                float t = 1.5f;
                emitFlat(canvas, new Rect(tile.right() - 3f - arm, tile.y() + 3f, arm, t), radius, subMarkColor);
                emitFlat(canvas, new Rect(tile.right() - 3f - t, tile.y() + 3f, t, arm), radius, subMarkColor);
            }

            if (entry.bookmarked()) {
                float starSz = Math.max(8f, 9f * s);
                drawIcon(
                    canvas,
                    IconId.STAR,
                    tile.x() + 3f,
                    tile.bottom() - 3f - starSz,
                    starSz,
                    theme.isHighContrast() ? theme.focus() : theme.semantics().warning()
                );
            }

            if (entry.hovered() && !overlayOpen) {
                paintSlotHoverFrame(canvas, theme, tile);
            }
        }

        Rect footer = layout.catalogFooterRect();
        if (!footer.isEmpty()) {
            emitFlat(
                canvas,
                new Rect(wing.x() + 14f * s, footer.y() - 5f * s, wing.width() - 28f * s, 1f),
                radius,
                dividerColor(theme)
            );
            paintArchitecturalIconButton(
                canvas,
                theme,
                layout.catalogPrevRect(),
                IconId.CHEVRON_LEFT,
                false,
                prevHovered,
                cat.hasPrevPage(),
                revealBase,
                px,
                py,
                allowReveal
            );
            paintArchitecturalIconButton(
                canvas,
                theme,
                layout.catalogNextRect(),
                IconId.CHEVRON_RIGHT,
                false,
                nextHovered,
                cat.hasNextPage(),
                revealBase,
                px,
                py,
                allowReveal
            );
            String filterTag = !cat.filterLabel().isBlank()
                ? cat.filterLabel()
                : (cat.filterActive() ? strings.craftableShortLabel() : strings.allRecipesShortLabel());
            String pageStr = cat.totalPages() > 0
                ? (filterTag.isBlank()
                    ? ((cat.currentPage() + 1) + " / " + cat.totalPages())
                    : (filterTag + "  ·  " + (cat.currentPage() + 1) + " / " + cat.totalPages()))
                : filterTag;
            Rect centerRect = new Rect(
                layout.catalogPrevRect().right() + 6f * s,
                footer.y(),
                Math.max(20f, layout.catalogNextRect().x() - layout.catalogPrevRect().right() - 12f * s),
                footer.height()
            );
            drawTextBox(
                canvas,
                ctx,
                pageStr,
                centerRect,
                FontRole.UI_SEMIBOLD,
                11.5f * s,
                theme.muted(),
                DrawCommand.TextAlign.CENTER
            );
        }
    }

    /**
     * Paints the Right Wing's 3 separated floating modules.
     */
    public static void paintRightWingModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStrings strings
    ) {
        SpatialContainerLayout layout = state.layout();
        if (!layout.showRightWing()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float radius = theme.cornerRadius();
        boolean inventory = state.kind() == ContainerKind.SURVIVAL_INVENTORY;
        int stationAccent = resolveStationAccent(theme, state.kind());

        Rect mod1 = layout.workstationCardRect();

        if (inventory) {
            paintStationModule(canvas, theme, mod1, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            if (layout.hasStatusEffects()) {
                Rect leftHalf = layout.quickWorkbenchLeftRect();
                paintModuleMicroHeader(
                    canvas,
                    ctx,
                    new Rect(leftHalf.x() + 18f * s, leftHalf.y() + 12f * s, leftHalf.width() - 32f * s, 20f * s),
                    IconId.TOOLBOX,
                    strings.quickWorkbenchTitle(),
                    "2×2",
                    stationAccent,
                    s
                );
                paintDraftingMat(canvas, ctx, layout.craftMatRect(), false, stationAccent, s);
                paintFlowArrow(canvas, theme, layout.craftArrowRect(), state.craftResultReady() ? 1f : 0f, state.craftResultReady(), stationAccent);

                emitFlat(
                    canvas,
                    new Rect(leftHalf.right(), mod1.y() + 12f * s, 1f, Math.max(0f, mod1.height() - 24f * s)),
                    radius,
                    dividerColor(theme)
                );
                paintStatusEffectsBay(canvas, ctx, layout, state, strings);
            } else {
                // Adaptive full-width Quick Workbench Studio when no status effects are active.
                float bagPadX = layout.backpackSlotRects().isEmpty()
                    ? 30f * s
                    : (layout.backpackSlotRects().get(0).x() - mod1.x());
                paintModuleMicroHeader(
                    canvas,
                    ctx,
                    new Rect(mod1.x() + bagPadX, mod1.y() + 12f * s, mod1.width() - bagPadX * 2f, 20f * s),
                    IconId.TOOLBOX,
                    strings.quickWorkbenchTitle(),
                    "2×2",
                    stationAccent,
                    s
                );
                paintDraftingMat(canvas, ctx, layout.craftMatRect(), false, stationAccent, s);
                paintFlowArrow(canvas, theme, layout.craftArrowRect(), state.craftResultReady() ? 1f : 0f, state.craftResultReady(), stationAccent);
                paintQuickWorkbenchReadout(canvas, ctx, layout.craftResultInfoRect(), state, strings, s);
            }
        } else {
            // Dedicated Carpenter's Workbench architectural identity for Crafting Table.
            paintStationModule(canvas, theme, mod1, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            paintWorkbenchGridWatermark(canvas, theme, mod1, layout.craftResultInfoRect(), stationAccent, s);

            float matLeftX = layout.craftMatRect().isEmpty()
                ? 28f * s
                : (layout.craftMatRect().x() - mod1.x());
            paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(mod1.x() + matLeftX, mod1.y() + 9f * s, mod1.width() - matLeftX * 2f, 18f * s),
                IconId.TOOLBOX,
                strings.craftingMatrixTitle(),
                "3×3",
                stationAccent,
                s
            );
            paintDraftingMat(canvas, ctx, layout.craftMatRect(), true, stationAccent, s);
            paintFlowArrow(canvas, theme, layout.craftArrowRect(), state.craftResultReady() ? 1f : 0f, state.craftResultReady(), stationAccent);
            paintCraftingResultReadout(canvas, ctx, layout.craftResultInfoRect(), state, strings, s);
        }

        Rect mod2 = layout.backpackCardRect();
        paintStationModule(canvas, theme, mod2, true, state.kind(), ContainerOrnamentPayload.ROLE_SUPPORT);
        float bagPadX = layout.backpackSlotRects().isEmpty()
            ? 30f * s
            : (layout.backpackSlotRects().get(0).x() - mod2.x());
        ContainerChromeState.PlayerTelemetry tel = state.telemetry();
        String capText = tel.backpackUsed() + " / " + Math.max(1, tel.backpackTotal());
        paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(mod2.x() + bagPadX, mod2.y() + 10f * s, mod2.width() - bagPadX * 2f - 84f * s, 20f * s),
            IconId.BACKPACK,
            strings.inventorySectionTitle(),
            capText,
            resolveHeaderIconColor(theme),
            s
        );
        paintCapacityGauge(canvas, theme, layout.backpackCapacityBarRect(), tel.backpackUsed(), Math.max(1, tel.backpackTotal()));

        Rect mod3 = layout.quickbarCardRect();
        paintStationModule(canvas, theme, mod3, true, state.kind(), ContainerOrnamentPayload.ROLE_SUPPORT);
        paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(mod3.x() + bagPadX, mod3.y() + 7f * s, mod3.width() - bagPadX * 2f, 16f * s),
            IconId.GRID,
            strings.quickbarTitle(),
            "1–9",
            resolveHeaderIconColor(theme),
            s
        );
    }

    /**
     * Paints a deeply carved recessed slot well, floating armor socket, HUD-twin quickbar slot, or
     * heroic Output Pedestal directly at {@code slot.rectLogical()}.
     */
    public static void paintSlotWell(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerKind kind,
        ContainerSlotModel slot,
        float scale,
        float pointerLogicalX,
        float pointerLogicalY,
        boolean reducedMotion
    ) {
        if (!slot.active() || slot.rectLogical().isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        Rect wellRect = slot.rectLogical();

        if (slot.kind() == ContainerSlotModel.SlotKind.OUTPUT_LARGE
            || slot.kind() == ContainerSlotModel.SlotKind.OUTPUT_STANDARD
        ) {
            paintOutputPedestal(canvas, theme, kind, wellRect, slot, pointerLogicalX, pointerLogicalY, reducedMotion);
            return;
        }

        if (slot.calloutTickRight()) {
            float tickW = Math.max(4f, 8f * scale);
            float midY = Math.round(wellRect.y() + wellRect.height() * 0.5f);
            int tickColor = slot.hasItem()
                ? ColorUtil.withAlpha(theme.isLight() ? theme.primary() : theme.editorialCta().fillTop(), 0.55f)
                : dividerColor(theme);
            emitFlat(canvas, new Rect(wellRect.right() + 2f, midY, tickW, 1f), theme.cornerRadius(), tickColor);
        }

        paintCarvedSlotCavity(canvas, theme, wellRect, slot.disabledOrLocked(), false);

        if (slot.kind() == ContainerSlotModel.SlotKind.LOCKED_CRAFTER && slot.disabledOrLocked()) {
            int lockWash = theme.isHighContrast()
                ? ColorUtil.withAlpha(theme.edge(), 0.20f)
                : ColorUtil.withAlpha(theme.semantics().critical(), theme.isLight() ? 0.08f : 0.12f);
            emitFlat(canvas, insetRect(wellRect, 1.5f), theme.cornerRadius(), lockWash);
            int lockColor = theme.isHighContrast()
                ? theme.ink()
                : ColorUtil.withAlpha(theme.muted(), 0.78f);
            float lockSz = Math.min(wellRect.width(), wellRect.height()) * 0.42f;
            drawIcon(
                canvas,
                IconId.LOCK,
                wellRect.x() + (wellRect.width() - lockSz) * 0.5f,
                wellRect.y() + (wellRect.height() - lockSz) * 0.5f,
                lockSz,
                lockColor
            );
        }

        if (slot.selectedHotbar()) {
            int activeAccent = theme.isHighContrast()
                ? theme.focus()
                : (theme.isLight() ? theme.primary() : theme.editorialCta().fillTop());
            int wash = ColorUtil.withAlpha(activeAccent, theme.isLight() ? 0.08f : 0.10f);
            emitFlat(canvas, insetRect(wellRect, 1f), theme.cornerRadius(), wash);
            // Top architectural accent bar keeps the bottom well clear for item durability bars.
            emitFlat(
                canvas,
                new Rect(wellRect.x() + 1f, wellRect.y() + 1f, Math.max(4f, wellRect.width() - 2f), 2.5f),
                theme.cornerRadius(),
                activeAccent
            );
        }

        if (!slot.microBadge().isEmpty()) {
            int keyColor = theme.isHighContrast()
                ? theme.ink()
                : ColorUtil.withAlpha(theme.muted(), slot.selectedHotbar() ? 0.92f : 0.58f);
            drawTextBox(
                canvas,
                ctx,
                slot.microBadge(),
                new Rect(wellRect.x() + 3.0f * scale, wellRect.y() + (slot.selectedHotbar() ? 3.5f : 1.5f) * scale, 14f * scale, 11f * scale),
                FontRole.UI_SEMIBOLD,
                8.5f * scale,
                keyColor,
                DrawCommand.TextAlign.LEFT
            );
        }

        if (slot.highlightable() && !theme.isHighContrast() && !reducedMotion) {
            boolean isCraftingMatrixSlot = kind == ContainerKind.CRAFTING_TABLE && slot.slotIndex() >= 1 && slot.slotIndex() <= 9;
            int lightBase = resolveRevealLightBase(theme, kind, resolveStationAccent(theme, kind), isCraftingMatrixSlot);
            emitSlotReveal(canvas, theme, wellRect, pointerLogicalX, pointerLogicalY, lightBase, slot.hovered());
        }

        if (slot.quickCraftTarget()) {
            paintQuickCraftHighlight(canvas, theme, wellRect);
        }

        if (slot.hovered() && slot.highlightable()) {
            paintSlotHoverFrame(canvas, theme, wellRect);
        }
    }

    /**
     * Paints the floating right-click multi-variant recipe selector popover on Stratum 4.
     */
    public static void paintRecipeOverlayPopover(
        SceneCanvas canvas,
        UiTheme theme,
        SideCatalogState.CatalogOverlayState overlay
    ) {
        Rect raw = overlay.boundsGui();
        if (raw.isEmpty()) {
            return;
        }
        Rect popRect = new Rect(
            raw.x() * LOGICAL_PER_GUI - 4f,
            raw.y() * LOGICAL_PER_GUI - 4f,
            raw.width() * LOGICAL_PER_GUI + 8f,
            raw.height() * LOGICAL_PER_GUI + 8f
        );
        paintFrostedModule(canvas, theme, popRect, true);
        for (SideCatalogState.CatalogOverlayEntry entry : overlay.variants()) {
            Rect cell = new Rect(
                entry.xGui() * LOGICAL_PER_GUI + 1f,
                entry.yGui() * LOGICAL_PER_GUI + 1f,
                entry.widthGui() * LOGICAL_PER_GUI - 2f,
                entry.heightGui() * LOGICAL_PER_GUI - 2f
            );
            paintCarvedSlotCavity(canvas, theme, cell, !entry.available(), false);
            if (entry.hovered()) {
                paintSlotHoverFrame(canvas, theme, cell);
            }
        }
    }

    // ---- Internal Architectural Primitives ----

    private static void paintLeftWingModeBar(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStrings strings,
        boolean catalogActive,
        boolean equipTabHovered,
        boolean catalogTabHovered,
        boolean closeHovered,
        boolean reducedMotion
    ) {
        UiTheme theme = ctx.theme();
        SpatialContainerLayout layout = state.layout();
        SideCatalogState cat = state.catalog();
        float s = layout.scale();
        float radius = theme.cornerRadius();
        Rect wing = layout.leftWingRect();
        String catLabel = !cat.title().isBlank() ? cat.title() : strings.recipeBookTitle();
        IconId catIcon = cat.icon() != null ? cat.icon() : IconId.BOOK_OPEN;
        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();
        boolean allowReveal = !reducedMotion && !(cat.visible() && cat.overlay() != null);
        int stationAccent = resolveStationAccent(theme, layout.kind());
        int revealBase = resolveRevealLightBase(theme, layout.kind(), stationAccent, false);

        if (layout.kind() == ContainerKind.SURVIVAL_INVENTORY) {
            paintModeTab(
                canvas,
                ctx,
                layout.leftModeEquipTabRect(),
                IconId.PERSON,
                strings.equipmentTabLabel(),
                !catalogActive,
                equipTabHovered,
                revealBase,
                px,
                py,
                allowReveal,
                s
            );
            paintModeTab(
                canvas,
                ctx,
                layout.leftModeCatalogTabRect(),
                catIcon,
                catLabel,
                catalogActive,
                catalogTabHovered,
                revealBase,
                px,
                py,
                allowReveal,
                s
            );
            float barBottom = layout.leftModeEquipTabRect().bottom();
            emitFlat(canvas, new Rect(wing.x() + 1f, barBottom - 1f, wing.width() - 2f, 1f), radius, dividerColor(theme));
            emitFlat(
                canvas,
                new Rect(layout.leftModeEquipTabRect().right(), wing.y() + 6f * s, 1f, layout.leftModeEquipTabRect().height() - 12f * s),
                radius,
                dividerColor(theme)
            );
        } else {
            float barH = 38f * s;
            Rect titleArea = new Rect(wing.x() + 14f * s, wing.y(), wing.width() - 56f * s, barH);
            float iconSz = 15f * s;
            float midY = wing.y() + barH * 0.5f;
            drawIcon(canvas, catIcon, titleArea.x(), midY - iconSz * 0.5f, iconSz, stationAccent);
            drawTextBox(
                canvas,
                ctx,
                catLabel,
                new Rect(titleArea.x() + iconSz + 8f * s, wing.y(), titleArea.width() - iconSz - 8f * s, barH),
                FontRole.UI_SEMIBOLD,
                13.5f * s,
                theme.ink(),
                DrawCommand.TextAlign.LEFT
            );
            paintArchitecturalIconButton(
                canvas,
                theme,
                layout.leftCloseCatalogRect(),
                IconId.CLOSE,
                false,
                closeHovered,
                true,
                revealBase,
                px,
                py,
                allowReveal
            );
            emitFlat(canvas, new Rect(wing.x() + 1f, wing.y() + barH - 1f, wing.width() - 2f, 1f), radius, dividerColor(theme));
        }
    }

    private static void paintModeTab(
        SceneCanvas canvas,
        UiContext ctx,
        Rect tabRect,
        IconId icon,
        String label,
        boolean active,
        boolean hovered,
        int revealBase,
        float pointerX,
        float pointerY,
        boolean allowReveal,
        float scale
    ) {
        if (tabRect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float radius = theme.cornerRadius();
        int accent = theme.isHighContrast()
            ? theme.focus()
            : (theme.isLight() ? theme.primary() : theme.editorialCta().fillTop());

        if (active) {
            int activeBg = theme.isHighContrast()
                ? ColorUtil.withAlpha(theme.focus(), 0.20f)
                : ColorUtil.withAlpha(accent, theme.isLight() ? 0.10f : 0.12f);
            emitFlat(canvas, insetRect(tabRect, 1f), radius, activeBg);
            emitFlat(canvas, new Rect(tabRect.x() + 1f, tabRect.bottom() - 2.5f, Math.max(0f, tabRect.width() - 2f), 2.5f), radius, accent);
        } else if (hovered) {
            int hoverBg = ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.05f : 0.06f);
            emitFlat(canvas, insetRect(tabRect, 1f), radius, hoverBg);
        }
        if (allowReveal) {
            emitChromeReveal(canvas, theme, tabRect, pointerX, pointerY, revealBase, hovered);
        }

        float fontSize = 12.5f * scale;
        float iconSz = 14f * scale;
        float gap = 6f * scale;
        FontRole role = active ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
        float textW = ctx.textMeasurer().measureWidth(label, role, fontSize);
        float groupW = iconSz + gap + textW;
        float startX = tabRect.x() + Math.max(8f * scale, (tabRect.width() - groupW) * 0.5f);
        float midY = tabRect.y() + tabRect.height() * 0.5f;
        int fg = active ? theme.ink() : theme.muted();
        int iconFg = active ? accent : theme.muted();

        drawIcon(canvas, icon, startX, midY - iconSz * 0.5f, iconSz, iconFg);
        drawTextBox(
            canvas,
            ctx,
            label,
            new Rect(startX + iconSz + gap, tabRect.y(), textW + 4f, tabRect.height()),
            role,
            fontSize,
            fg,
            DrawCommand.TextAlign.LEFT
        );
    }

    private static void paintHorizontalCatalogTab(
        SceneCanvas canvas,
        UiTheme theme,
        SideCatalogState.CatalogTab tab,
        int stationAccent,
        int revealBase,
        float pointerX,
        float pointerY,
        boolean allowReveal
    ) {
        Rect rect = tab.rectLogical();
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        int accent = theme.isHighContrast() ? theme.focus() : stationAccent;

        if (theme.isHighContrast()) {
            int border = (tab.selected() || tab.hovered()) ? theme.focus() : theme.edge();
            int fill = tab.selected() ? ColorUtil.withAlpha(theme.focus(), 0.22f) : theme.hud().slotFill();
            canvas.surface(rect, radius, fill, fill, tab.selected() ? 2.0f : 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
            return;
        }

        // Unified cohesive glass lift for selected tab (no harsh white flash).
        int top;
        int bot;
        int border;
        if (tab.selected()) {
            top = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.bevelHighlight(), 0.45f), 0.92f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.ink(), 0.12f), 0.88f);
            bot = ColorUtil.withAlpha(theme.surface(), 0.84f);
            border = ColorUtil.withAlpha(accent, theme.isLight() ? 0.44f : 0.42f);
        } else {
            top = ColorUtil.withAlpha(theme.hud().slotFill(), tab.hovered() ? 0.85f : 0.64f);
            bot = ColorUtil.withAlpha(theme.hud().slotFill(), tab.hovered() ? 0.92f : 0.76f);
            border = ColorUtil.withAlpha(theme.edge(), tab.hovered() ? 0.72f : 0.44f);
        }
        canvas.surface(rect, radius, top, bot, 1.0f, border, BevelStyle.FLAT, 0, 0, 0);
        if (allowReveal) {
            emitChromeReveal(canvas, theme, rect, pointerX, pointerY, revealBase, tab.hovered());
        }

        if (tab.selected()) {
            emitFlat(canvas, new Rect(rect.x(), rect.y(), rect.width(), 2.5f), radius, accent);
        }
    }

    private static void paintFilterPill(
        SceneCanvas canvas,
        UiContext ctx,
        Rect rect,
        boolean active,
        boolean hovered,
        String label,
        int stationAccent,
        int revealBase,
        float pointerX,
        float pointerY,
        boolean allowReveal,
        float scale
    ) {
        if (rect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float radius = theme.cornerRadius();
        int accent = theme.isHighContrast() ? theme.focus() : stationAccent;

        int fillTop;
        int fillBot;
        int border;
        int fg;
        if (theme.isHighContrast()) {
            fillTop = active ? theme.focus() : theme.surface();
            fillBot = fillTop;
            border = (active || hovered) ? theme.focus() : theme.edge();
            fg = active ? theme.surface() : theme.ink();
        } else if (active) {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), accent, 0.16f), 0.88f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), accent, 0.10f), 0.92f);
            border = ColorUtil.withAlpha(accent, theme.isLight() ? 0.68f : 0.75f);
            fg = theme.ink();
        } else {
            fillTop = ColorUtil.withAlpha(theme.surfaceHover(), hovered ? 0.92f : 0.72f);
            fillBot = ColorUtil.withAlpha(theme.surface(), hovered ? 0.94f : 0.78f);
            border = ColorUtil.withAlpha(theme.edge(), hovered ? 0.85f : 0.55f);
            fg = hovered ? theme.ink() : theme.muted();
        }
        canvas.surface(rect, radius, fillTop, fillBot, theme.isHighContrast() ? 2.0f : 1.0f, border, BevelStyle.FLAT, 0, 0, 0);
        if (allowReveal) {
            emitChromeReveal(canvas, theme, rect, pointerX, pointerY, revealBase, hovered);
        }
        if (active && !theme.isHighContrast()) {
            emitFlat(canvas, new Rect(rect.x() + 1f, rect.bottom() - 2f, Math.max(0f, rect.width() - 2f), 2f), radius, accent);
        }

        float iconSz = 12.5f * scale;
        float fontSz = 10.5f * scale;
        float gap = 4f * scale;
        float textW = ctx.textMeasurer().measureWidth(label, FontRole.UI_SEMIBOLD, fontSz);
        float startX = rect.x() + Math.max(5f * scale, (rect.width() - (iconSz + gap + textW)) * 0.5f);
        float midY = rect.y() + rect.height() * 0.5f;
        drawIcon(canvas, IconId.FILTER, startX, midY - iconSz * 0.5f, iconSz, active && !theme.isHighContrast() ? accent : fg);
        drawTextBox(
            canvas,
            ctx,
            label,
            new Rect(startX + iconSz + gap, rect.y(), rect.right() - (startX + iconSz + gap) - 3f, rect.height()),
            FontRole.UI_SEMIBOLD,
            fontSz,
            fg,
            DrawCommand.TextAlign.LEFT
        );
    }

    private static void paintActionPill(
        SceneCanvas canvas,
        UiContext ctx,
        Rect rect,
        IconId icon,
        String label,
        boolean active,
        boolean hovered,
        int stationAccent,
        ContainerKind kind,
        float pointerX,
        float pointerY,
        boolean allowReveal,
        float scale
    ) {
        if (rect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float radius = theme.cornerRadius();
        int accent = theme.isHighContrast() ? theme.focus() : stationAccent;

        // Unified frosted architectural pill across closed and open states.
        paintStationModule(canvas, theme, rect, false, kind, ContainerOrnamentPayload.ROLE_HEADER);

        int fg;
        int iconFg;
        if (theme.isHighContrast()) {
            int fill = active ? theme.focus() : theme.surface();
            int border = (active || hovered) ? theme.focus() : theme.edge();
            fg = active ? theme.surface() : theme.ink();
            iconFg = fg;
            canvas.surface(rect, radius, fill, fill, 2.0f, border, BevelStyle.FLAT, 0, 0, 0);
        } else if (active) {
            int wash = ColorUtil.withAlpha(accent, theme.isLight() ? 0.11f : 0.14f);
            int activeRim = ColorUtil.withAlpha(accent, theme.isLight() ? 0.62f : 0.70f);
            canvas.surface(insetRect(rect, 0.5f), radius, wash, wash, 1.25f, activeRim, BevelStyle.FLAT, 0, 0, 0);
            emitFlat(canvas, new Rect(rect.x() + 1f, rect.bottom() - 2.5f, Math.max(0f, rect.width() - 2f), 2.5f), radius, accent);
            fg = theme.ink();
            iconFg = accent;
        } else {
            if (hovered) {
                emitFlat(canvas, insetRect(rect, 1f), radius, ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.06f : 0.08f));
            }
            fg = theme.ink();
            iconFg = hovered ? accent : theme.muted();
        }
        if (allowReveal) {
            int revealBase = resolveRevealLightBase(theme, kind, stationAccent, kind == ContainerKind.CRAFTING_TABLE);
            emitChromeReveal(canvas, theme, rect, pointerX, pointerY, revealBase, hovered);
        }

        float iconSz = 14f * scale;
        float fontSz = 12f * scale;
        float gap = 7f * scale;
        float textW = ctx.textMeasurer().measureWidth(label, FontRole.UI_SEMIBOLD, fontSz);
        float startX = rect.x() + Math.max(10f * scale, (rect.width() - (iconSz + gap + textW)) * 0.5f);
        float midY = rect.y() + rect.height() * 0.5f;
        drawIcon(canvas, icon, startX, midY - iconSz * 0.5f, iconSz, iconFg);
        drawTextBox(
            canvas,
            ctx,
            label,
            new Rect(startX + iconSz + gap, rect.y(), textW + 6f, rect.height()),
            FontRole.UI_SEMIBOLD,
            fontSz,
            fg,
            DrawCommand.TextAlign.LEFT
        );
    }

    static void paintCornerDraftingBrackets(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        float arm,
        float thick
    ) {
        paintCornerDraftingBrackets(canvas, theme, rect, arm, thick, 0);
    }

    static void paintCornerDraftingBrackets(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        float arm,
        float thick,
        int overrideColor
    ) {
        int color = overrideColor != 0
            ? overrideColor
            : (theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.isLight() ? theme.ink() : theme.bevelHighlight(), theme.isLight() ? 0.26f : 0.30f));
        float r = theme.cornerRadius();
        emitFlat(canvas, new Rect(rect.x(), rect.y(), arm, thick), r, color);
        emitFlat(canvas, new Rect(rect.x(), rect.y(), thick, arm), r, color);
        emitFlat(canvas, new Rect(rect.right() - arm, rect.y(), arm, thick), r, color);
        emitFlat(canvas, new Rect(rect.right() - thick, rect.y(), thick, arm), r, color);
        emitFlat(canvas, new Rect(rect.x(), rect.bottom() - thick, arm, thick), r, color);
        emitFlat(canvas, new Rect(rect.x(), rect.bottom() - arm, thick, arm), r, color);
        emitFlat(canvas, new Rect(rect.right() - arm, rect.bottom() - thick, arm, thick), r, color);
        emitFlat(canvas, new Rect(rect.right() - thick, rect.bottom() - arm, thick, arm), r, color);
    }

    static void paintStudioPedestal(SceneCanvas canvas, UiTheme theme, Rect ped) {
        float r = theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(ped, r, theme.hud().slotFill(), theme.hud().slotFill(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        Rect topTier = new Rect(ped.x() + 10f, ped.y(), Math.max(20f, ped.width() - 20f), Math.max(4f, ped.height() * 0.45f));
        Rect baseTier = new Rect(ped.x(), topTier.bottom(), ped.width(), Math.max(4f, ped.bottom() - topTier.bottom()));

        int topFill = theme.isLight()
            ? ColorUtil.withAlpha(theme.surfaceHover(), 0.90f)
            : ColorUtil.withAlpha(theme.surfaceHover(), 0.78f);
        int baseFill = ColorUtil.withAlpha(theme.hud().slotFill(), 0.92f);
        int rim = theme.isLight()
            ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.92f)
            : ColorUtil.withAlpha(theme.bevelHighlight(), 0.34f);

        canvas.surface(baseTier, r, baseFill, baseFill, 1.0f, dividerColor(theme), BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(topTier, r, topFill, baseFill, 1.0f, dividerColor(theme), BevelStyle.FLAT, 0, 0, 0);
        emitFlat(canvas, new Rect(topTier.x() + 1f, topTier.y() + 1f, Math.max(0f, topTier.width() - 2f), 1.25f), r, rim);
    }

    private static void paintVitalsTelemetryStrip(
        SceneCanvas canvas,
        UiContext ctx,
        Rect strip,
        ContainerChromeState.PlayerTelemetry tel,
        ContainerStrings strings,
        float scale
    ) {
        if (strip.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        HudPalette hud = theme.hud();
        float r = theme.cornerRadius();

        int trayBg = theme.isHighContrast()
            ? theme.hud().slotFill()
            : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.68f : 0.72f);
        canvas.surface(strip, r, trayBg, trayBg, 1.0f, dividerColor(theme), BevelStyle.FLAT, 0, 0, 0);

        String[] labels = {strings.healthLabel(), strings.armorLabel(), strings.foodLabel(), strings.levelLabel()};
        String[] values = {
            tel.health() + "/" + Math.max(1, tel.maxHealth()),
            String.valueOf(tel.armor()),
            tel.food() + "/20",
            "Lv." + tel.experienceLevel()
        };
        IconId[] icons = {IconId.HEART, IconId.SHIELD, IconId.FLAME, IconId.STAR};
        int[] accents = {
            hud.vitalHeart(),
            theme.semantics().info(),
            hud.vitalFood(),
            theme.semantics().success()
        };

        float colW = strip.width() / 4f;
        for (int i = 0; i < 4; i++) {
            Rect cell = new Rect(strip.x() + i * colW, strip.y(), colW, strip.height());
            if (i > 0) {
                emitFlat(
                    canvas,
                    new Rect(cell.x(), strip.y() + 10f * scale, 1f, Math.max(0f, strip.height() - 20f * scale)),
                    r,
                    dividerColor(theme)
                );
            }
            emitFlat(
                canvas,
                new Rect(cell.x() + 10f * scale, cell.y() + 1f, Math.max(8f, cell.width() - 20f * scale), 2f),
                r,
                accents[i]
            );
            float iconSz = 13f * scale;
            float iconX = cell.x() + (cell.width() - iconSz) * 0.5f;
            drawIcon(canvas, icons[i], iconX, cell.y() + 13f * scale, iconSz, resolveSocketIconColor(theme, accents[i]));
            drawTextBox(
                canvas,
                ctx,
                values[i],
                new Rect(cell.x() + 2f, cell.y() + 31f * scale, cell.width() - 4f, 22f * scale),
                FontRole.UI_BOLD,
                14f * scale,
                theme.ink(),
                DrawCommand.TextAlign.CENTER
            );
            drawTextBox(
                canvas,
                ctx,
                labels[i],
                new Rect(cell.x() + 2f, cell.y() + 56f * scale, cell.width() - 4f, 16f * scale),
                FontRole.UI_REGULAR,
                10.5f * scale,
                theme.muted(),
                DrawCommand.TextAlign.CENTER
            );
        }
    }

    private static void paintStatusEffectsBay(
        SceneCanvas canvas,
        UiContext ctx,
        SpatialContainerLayout layout,
        ContainerChromeState state,
        ContainerStrings strings
    ) {
        Rect bay = layout.statusEffectsBayRect();
        List<ContainerChromeState.StatusEffectItem> effects = state.statusEffects();
        if (bay.isEmpty() || effects.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();

        paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(bay.x() + 14f * s, bay.y() + 11f * s, bay.width() - 26f * s, 18f * s),
            IconId.POTION,
            strings.statusEffectsTitle(),
            effects.size() > 4 ? ("+" + (effects.size() - 4)) : String.valueOf(effects.size()),
            resolveHeaderIconColor(theme),
            s
        );

        int maxVisible = Math.min(4, effects.size());
        float rowX = bay.x() + 14f * s;
        float rowW = bay.width() - 26f * s;
        float rowY = bay.y() + 36f * s;
        float rowH = 26f * s;
        float rowGap = 4f * s;

        for (int i = 0; i < maxVisible; i++) {
            ContainerChromeState.StatusEffectItem item = effects.get(i);
            Rect row = new Rect(rowX, rowY + i * (rowH + rowGap), rowW, rowH);
            String key = normalizeEffectKey(item.id());
            int accent = resolveEffectAccent(theme, item, key);
            IconId icon = resolveEffectIcon(item, key);

            int rowBg = theme.isHighContrast()
                ? theme.hud().slotFill()
                : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.56f : 0.62f);
            canvas.surface(row, r, rowBg, rowBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            emitFlat(canvas, new Rect(row.x(), row.y(), 2.5f, row.height()), r, accent);

            float iconSz = 12.5f * s;
            float midY = row.y() + row.height() * 0.5f;
            drawIcon(canvas, icon, row.x() + 8f * s, midY - iconSz * 0.5f, iconSz, resolveSocketIconColor(theme, accent));

            String duration = item.durationText().isBlank() ? strings.infinityDuration() : item.durationText();
            float durW = ctx.textMeasurer().measureWidth(duration, FontRole.UI_SEMIBOLD, 10.5f * s) + 6f;
            int durColor = item.lowDurationWarning()
                ? resolveSemanticTextColor(theme, theme.semantics().warning())
                : theme.muted();
            drawTextBox(
                canvas,
                ctx,
                duration,
                new Rect(row.right() - durW - 6f * s, row.y(), durW, row.height()),
                FontRole.UI_SEMIBOLD,
                10.5f * s,
                durColor,
                DrawCommand.TextAlign.RIGHT
            );

            String title = item.amplifierRoman().isBlank()
                ? item.displayName()
                : item.displayName() + " " + item.amplifierRoman();
            float nameX = row.x() + 26f * s;
            float nameW = Math.max(20f, row.right() - durW - 10f * s - nameX);
            drawTextBox(
                canvas,
                ctx,
                title,
                new Rect(nameX, row.y(), nameW, row.height()),
                FontRole.UI_SEMIBOLD,
                11.5f * s,
                theme.ink(),
                DrawCommand.TextAlign.LEFT
            );
        }
    }

    private static void paintCraftingResultReadout(
        SceneCanvas canvas,
        UiContext ctx,
        Rect infoRect,
        ContainerChromeState state,
        ContainerStrings strings,
        float scale
    ) {
        if (infoRect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        ContainerChromeState.PlayerTelemetry tel = state.telemetry();
        if (state.craftResultReady() && !tel.craftedResultName().isBlank()) {
            int badgeColor = theme.isHighContrast()
                ? theme.focus()
                : resolveSemanticTextColor(theme, theme.semantics().success());
            String statusTag = tel.craftedResultCount() > 1
                ? (strings.readyCraftLabel() + "  ·  ×" + tel.craftedResultCount())
                : strings.readyCraftLabel();
            drawTextBox(
                canvas,
                ctx,
                statusTag,
                new Rect(infoRect.x(), infoRect.y() + 6f * scale, infoRect.width(), 16f * scale),
                FontRole.UI_SEMIBOLD,
                10.5f * scale,
                badgeColor,
                DrawCommand.TextAlign.LEFT
            );
            drawTextBox(
                canvas,
                ctx,
                tel.craftedResultName(),
                new Rect(infoRect.x(), infoRect.y() + 25f * scale, infoRect.width(), 24f * scale),
                FontRole.UI_SEMIBOLD,
                14f * scale,
                theme.ink(),
                DrawCommand.TextAlign.LEFT
            );
        } else {
            drawTextBox(
                canvas,
                ctx,
                strings.emptyCraftHint(),
                new Rect(infoRect.x(), infoRect.y(), infoRect.width(), infoRect.height()),
                FontRole.UI_REGULAR,
                11.5f * scale,
                theme.muted(),
                DrawCommand.TextAlign.LEFT
            );
        }
    }

    private static void paintQuickWorkbenchReadout(
        SceneCanvas canvas,
        UiContext ctx,
        Rect infoRect,
        ContainerChromeState state,
        ContainerStrings strings,
        float scale
    ) {
        if (infoRect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        ContainerChromeState.PlayerTelemetry tel = state.telemetry();
        if (state.craftResultReady() && !tel.craftedResultName().isBlank()) {
            paintCraftingResultReadout(
                canvas,
                ctx,
                new Rect(infoRect.x(), infoRect.y() + 16f * scale, infoRect.width(), 56f * scale),
                state,
                strings,
                scale
            );
            return;
        }

        // Calm, purposeful craft prompt + tidy architectural keycap reference chips when empty.
        drawTextBox(
            canvas,
            ctx,
            strings.emptyCraftHint(),
            new Rect(infoRect.x(), infoRect.y() + 10f * scale, infoRect.width(), 18f * scale),
            FontRole.UI_SEMIBOLD,
            11.5f * scale,
            theme.ink(),
            DrawCommand.TextAlign.LEFT
        );
        String[] chips = {
            strings.keycapQuickMove(),
            strings.keycapSplitStack(),
            strings.keycapOffhandSwap()
        };
        float chipY = infoRect.y() + 36f * scale;
        float chipH = 22f * scale;
        float chipGap = 6f * scale;
        float curX = infoRect.x();
        float fontSz = 10f * scale;
        int chipBg = theme.isHighContrast()
            ? theme.hud().slotFill()
            : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.66f : 0.72f);
        int chipBorder = dividerColor(theme);
        for (String chip : chips) {
            if (chip.isBlank()) {
                continue;
            }
            float w = (float) Math.ceil(ctx.textMeasurer().measureWidth(chip, FontRole.UI_REGULAR, fontSz)) + 14f * scale;
            if (curX + w > infoRect.right() && curX > infoRect.x()) {
                curX = infoRect.x();
                chipY += chipH + 5f * scale;
            }
            if (chipY + chipH > infoRect.bottom() + 4f * scale) {
                break;
            }
            Rect chipRect = new Rect(curX, chipY, Math.min(w, infoRect.right() - curX), chipH);
            canvas.surface(chipRect, theme.cornerRadius(), chipBg, chipBg, 1.0f, chipBorder, BevelStyle.FLAT, 0, 0, 0);
            drawTextBox(canvas, ctx, chip, chipRect, FontRole.UI_REGULAR, fontSz, theme.muted(), DrawCommand.TextAlign.CENTER);
            curX += chipRect.width() + chipGap;
        }
    }

    static void paintDraftingMat(
        SceneCanvas canvas,
        UiContext ctx,
        Rect matRect,
        boolean showCoordinates,
        int stationAccent,
        float scale
    ) {
        if (matRect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float r = theme.cornerRadius();
        if (!theme.isHighContrast()) {
            int matFill = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.hud().slotFill(), stationAccent, showCoordinates ? 0.08f : 0.03f), 0.36f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.hud().slotFill(), stationAccent, showCoordinates ? 0.09f : 0.03f), 0.44f);
            int matBorder = ColorUtil.withAlpha(
                showCoordinates ? stationAccent : theme.edge(),
                showCoordinates ? (theme.isLight() ? 0.30f : 0.28f) : 0.28f
            );
            canvas.surface(matRect, r, matFill, matFill, 1.0f, matBorder, BevelStyle.FLAT, 0, 0, 0);
        } else {
            canvas.surface(matRect, r, 0, 0, 1.0f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
        }

        paintCornerDraftingBrackets(
            canvas,
            theme,
            matRect,
            (showCoordinates ? 9f : 7f) * scale,
            1.25f,
            showCoordinates ? ColorUtil.withAlpha(stationAccent, theme.isHighContrast() ? 1.0f : 0.68f) : 0
        );

        if (showCoordinates) {
            float slotSz = Math.round(44f * scale);
            float gap = Math.round(5f * scale);
            float startX = matRect.x() + Math.round(18f * scale);
            float startY = matRect.y() + Math.round(16f * scale);
            int coordColor = theme.isHighContrast()
                ? theme.ink()
                : ColorUtil.withAlpha(stationAccent, theme.isLight() ? 0.72f : 0.66f);
            String[] cols = {"A", "B", "C"};
            for (int c = 0; c < 3; c++) {
                float cx = startX + c * (slotSz + gap);
                drawTextBox(
                    canvas,
                    ctx,
                    cols[c],
                    new Rect(cx, matRect.y() + 1f * scale, slotSz, 14f * scale),
                    FontRole.UI_SEMIBOLD,
                    8.5f * scale,
                    coordColor,
                    DrawCommand.TextAlign.CENTER
                );
            }
            for (int row = 0; row < 3; row++) {
                float ry = startY + row * (slotSz + gap);
                drawTextBox(
                    canvas,
                    ctx,
                    Integer.toString(row + 1),
                    new Rect(matRect.x() + 1f * scale, ry, 15f * scale, slotSz),
                    FontRole.UI_SEMIBOLD,
                    8.5f * scale,
                    coordColor,
                    DrawCommand.TextAlign.CENTER
                );
            }
        }
    }

    private static void paintWorkbenchGridWatermark(
        SceneCanvas canvas,
        UiTheme theme,
        Rect modRect,
        Rect infoRect,
        int stationAccent,
        float scale
    ) {
        if (theme.isHighContrast() || modRect.isEmpty() || infoRect.isEmpty()) {
            return;
        }
        // Quiet geometric 3x3 joinery emblem tucked in the upper-right of the Crafting Table deck.
        float cell = Math.max(7f, Math.round(9f * scale));
        float gap = Math.max(2f, Math.round(2.5f * scale));
        float total = cell * 3f + gap * 2f;
        float gx = modRect.right() - Math.round(22f * scale) - total;
        float gy = modRect.y() + Math.round(42f * scale);
        int wmColor = ColorUtil.withAlpha(stationAccent, theme.isLight() ? 0.10f : 0.08f);
        float r = theme.cornerRadius();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                emitFlat(canvas, new Rect(gx + col * (cell + gap), gy + row * (cell + gap), cell, cell), r, wmColor);
            }
        }
    }

    static void paintModuleMicroHeader(
        SceneCanvas canvas,
        UiContext ctx,
        Rect rect,
        IconId icon,
        String title,
        String rightMeta,
        int iconColor,
        float scale
    ) {
        if (rect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float iconSz = 13f * scale;
        float midY = rect.y() + rect.height() * 0.5f;
        drawIcon(canvas, icon, rect.x(), midY - iconSz * 0.5f, iconSz, iconColor);
        drawTextBox(
            canvas,
            ctx,
            title,
            new Rect(rect.x() + iconSz + 7f * scale, rect.y(), rect.width() - iconSz - 7f * scale, rect.height()),
            FontRole.UI_SEMIBOLD,
            12f * scale,
            theme.ink(),
            DrawCommand.TextAlign.LEFT
        );
        if (!rightMeta.isBlank()) {
            drawTextBox(
                canvas,
                ctx,
                rightMeta,
                rect,
                FontRole.UI_REGULAR,
                11f * scale,
                theme.muted(),
                DrawCommand.TextAlign.RIGHT
            );
        }
    }

    static void paintCapacityGauge(SceneCanvas canvas, UiTheme theme, Rect bar, int used, int total) {
        if (bar.isEmpty()) {
            return;
        }
        float r = theme.cornerRadius();
        float frac = Math.max(0f, Math.min(1f, (float) used / Math.max(1, total)));
        int track = theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.85f : 0.90f);
        emitFlat(canvas, bar, r, track);
        if (frac > 0.001f) {
            int fill = theme.isHighContrast()
                ? theme.focus()
                : (frac >= 0.92f
                    ? theme.semantics().warning()
                    : (theme.isLight() ? theme.primary() : theme.editorialCta().fillTop()));
            emitFlat(canvas, new Rect(bar.x(), bar.y(), Math.max(2f, bar.width() * frac), bar.height()), r, fill);
        }
    }

    /**
     * Paints a sealed frosted architectural module plate (localBlur strictly inset 2px, crisp
     * symmetric 4-sided raised studio bevels, hollow perimeter frame, 0 blur in High Contrast).
     */
    public static void paintFrostedModule(SceneCanvas canvas, UiTheme theme, Rect rect, boolean elevatedShadow) {
        paintStationModule(canvas, theme, rect, elevatedShadow, ContainerKind.SURVIVAL_INVENTORY, ContainerOrnamentPayload.ROLE_SUPPORT);
    }

    /**
     * Paints a sealed architectural frosted glass slab enriched with the active workstation's
     * curated dual-tone ambient aura, chromatic inlaid top rail, and bespoke GPU-etched geometric
     * motif while preserving Rodel's unified sharp-0px architectural glass grammar.
     */
    public static void paintStationModule(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        boolean elevatedShadow,
        ContainerKind kind,
        int panelRole
    ) {
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        boolean hero = panelRole == ContainerOrnamentPayload.ROLE_HERO;
        boolean header = panelRole == ContainerOrnamentPayload.ROLE_HEADER;
        if (theme.isHighContrast()) {
            canvas.surface(rect, radius, theme.surface(), theme.surface(), 2.0f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            if (hero) {
                emitFlat(
                    canvas,
                    new Rect(rect.x() + 2f, rect.y() + 2f, Math.max(0f, rect.width() - 4f), 2.5f),
                    radius,
                    theme.focus()
                );
            }
            return;
        }

        ContainerOrnamentPayload ornament = resolveStationOrnament(theme, kind, panelRole);
        int primaryAura = ornament.auraPrimaryArgb();
        int secondaryAura = ornament.auraSecondaryArgb();

        if (elevatedShadow) {
            canvas.shadow(
                rect,
                radius,
                14f,
                0f,
                0f,
                5f,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.20f : 0.56f),
                false,
                true
            );
        }

        Rect blurRect = insetRect(rect, 2.0f);
        if (!blurRect.isEmpty()) {
            canvas.localBlur(
                blurRect,
                1.0f,
                0.92f,
                theme.hud().blurTint(),
                theme.isLight() ? 0.22f : 0.18f,
                theme.isLight()
            );
        }

        int inkContour = boldInkContour(theme, 1.0f);
        int fillTop;
        int fillBot;
        float topTintMix = hero ? (theme.isLight() ? 0.085f : 0.115f) : (header ? 0.055f : 0.025f);
        float botTintMix = hero ? (theme.isLight() ? 0.045f : 0.060f) : 0.015f;
        if (theme.isLight()) {
            int baseTop = ColorUtil.lerp(theme.surface(), theme.bevelHighlight(), 0.24f);
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(baseTop, primaryAura, topTintMix), 0.72f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), secondaryAura, botTintMix), 0.79f);
        } else {
            int baseTop = ColorUtil.lerp(theme.surface(), theme.ink(), 0.07f);
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(baseTop, primaryAura, topTintMix), 0.68f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), secondaryAura, botTintMix), 0.77f);
        }
        canvas.surface(rect, radius, fillTop, fillBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        // Procedural GPU workstation motif engraving + dual-zone ambient luminescence strictly inside the glass plate.
        Rect ornamentBounds = insetRect(rect, 1.5f);
        if (!ornamentBounds.isEmpty()) {
            canvas.customEffect(ornamentBounds, ContainerOrnamentPayload.EFFECT_ID, ornament);
        }

        float bevel = 1.5f;
        if (hero) {
            // Inlaid luminous dual-tone chromatic crown rail giving instant workstation recognition.
            float railH = 2.0f;
            Rect topRail = new Rect(rect.x() + 1f, rect.y() + 1f, Math.max(0f, rect.width() - 2f), railH);
            int railLeft = ColorUtil.withAlpha(primaryAura, theme.isLight() ? 0.78f : 0.86f);
            int railRight = ColorUtil.withAlpha(secondaryAura, theme.isLight() ? 0.62f : 0.74f);
            canvas.shadeGradient(topRail, railLeft, railRight, true);
        } else {
            int topBevel = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, 0.14f), 0.92f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, 0.24f), 0.28f);
            emitFlat(canvas, new Rect(rect.x() + 1f, rect.y() + 1f, Math.max(0f, rect.width() - 2f), bevel), radius, topBevel);
        }
        int sideBevel = theme.isLight()
            ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.72f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), primaryAura, hero ? 0.18f : 0.08f), 0.16f);
        int botBevel = theme.isLight()
            ? ColorUtil.withAlpha(theme.edge(), 0.64f)
            : ColorUtil.withAlpha(inkContour, 0.52f);

        float topInset = hero ? 3.0f : (1f + bevel);
        emitFlat(canvas, new Rect(rect.x() + 1f, rect.bottom() - 1f - bevel, Math.max(0f, rect.width() - 2f), bevel), radius, botBevel);
        emitFlat(canvas, new Rect(rect.x() + 1f, rect.y() + topInset, bevel, Math.max(0f, rect.height() - topInset - 1f - bevel)), radius, sideBevel);
        emitFlat(canvas, new Rect(rect.right() - 1f - bevel, rect.y() + topInset, bevel, Math.max(0f, rect.height() - topInset - 1f - bevel)), radius, sideBevel);

        int outerBorder = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.edge(), primaryAura, hero ? 0.30f : 0.12f), 0.76f)
            : ColorUtil.withAlpha(ColorUtil.lerp(inkContour, primaryAura, hero ? 0.24f : 0.08f), 0.90f);
        emitHollowBorder(canvas, rect, 1.0f, radius, outerBorder);
    }

    private static void paintOutputPedestal(
        SceneCanvas canvas,
        UiTheme theme,
        ContainerKind kind,
        Rect pedestalRect,
        ContainerSlotModel slot,
        float pointerLogicalX,
        float pointerLogicalY,
        boolean reducedMotion
    ) {
        float radius = theme.cornerRadius();
        EditorialCtaPalette cta = theme.editorialCta();
        int inkContour = boldInkContour(theme, 1.0f);
        boolean workbench = kind == ContainerKind.CRAFTING_TABLE;
        int stationAccent = resolveStationAccent(theme, kind);

        if (theme.isHighContrast()) {
            int border = (slot.hasItem() || slot.hovered()) ? theme.focus() : theme.edge();
            canvas.surface(pedestalRect, radius, theme.hud().slotFill(), theme.hud().slotFill(), 2.0f, border, BevelStyle.FLAT, 0, 0, 0);
            return;
        }

        paintCarvedSlotCavity(canvas, theme, pedestalRect, false, false);
        Rect innerSocket = insetRect(pedestalRect, 6f);
        paintCarvedSlotCavity(canvas, theme, innerSocket, false, false);

        if (slot.hasItem()) {
            float frameThickness = 2.0f;
            int rimTop = workbench
                ? ColorUtil.lerp(stationAccent, theme.bevelHighlight(), theme.isLight() ? 0.14f : 0.24f)
                : cta.fillTop();
            int rimBot = workbench
                ? ColorUtil.lerp(stationAccent, theme.ink(), theme.isLight() ? 0.28f : 0.16f)
                : cta.fillBot();
            int outerContour = theme.isLight()
                ? ColorUtil.lerp(rimBot, theme.ink(), 0.28f)
                : inkContour;
            canvas.shadow(
                pedestalRect.outset(1.0f),
                radius,
                8f,
                0f,
                0f,
                2f,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.24f : 0.68f),
                false,
                false
            );
            emitHollowBorder(canvas, pedestalRect, 1.0f, radius, outerContour);
            emitFlat(canvas, new Rect(pedestalRect.x(), pedestalRect.y(), pedestalRect.width(), frameThickness), radius, rimTop);
            emitFlat(canvas, new Rect(pedestalRect.x(), pedestalRect.bottom() - frameThickness, pedestalRect.width(), frameThickness), radius, rimBot);
            canvas.surface(
                new Rect(pedestalRect.x(), pedestalRect.y() + frameThickness, frameThickness, Math.max(0f, pedestalRect.height() - frameThickness * 2f)),
                radius,
                rimTop,
                rimBot,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            canvas.surface(
                new Rect(pedestalRect.right() - frameThickness, pedestalRect.y() + frameThickness, frameThickness, Math.max(0f, pedestalRect.height() - frameThickness * 2f)),
                radius,
                rimTop,
                rimBot,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            int readyWash = ColorUtil.withAlpha(workbench ? stationAccent : (theme.isLight() ? theme.primary() : cta.fillTop()), theme.isLight() ? 0.08f : 0.10f);
            emitFlat(canvas, insetRect(innerSocket, 1f), radius, readyWash);
            int glint = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.88f : 1.0f);
            emitFlat(canvas, new Rect(pedestalRect.x() + 1.5f, pedestalRect.y() + 1.5f, 10f, 1.5f), radius, glint);
            emitFlat(canvas, new Rect(pedestalRect.x() + 1.5f, pedestalRect.y() + 1.5f, 1.5f, 10f), radius, glint);
        }

        if (slot.highlightable() && !reducedMotion) {
            int revealBase = resolveRevealLightBase(theme, kind, stationAccent, workbench);
            emitSlotReveal(canvas, theme, pedestalRect, pointerLogicalX, pointerLogicalY, revealBase, slot.hovered());
        }
        if (slot.hovered() && slot.highlightable()) {
            if (slot.hasItem()) {
                int accent = theme.isLight() ? theme.primary() : cta.fillTop();
                int wash = ColorUtil.withAlpha(accent, theme.isLight() ? 0.14f : 0.15f);
                int innerRim = ColorUtil.withAlpha(accent, theme.isLight() ? 0.45f : 0.52f);
                canvas.surface(innerSocket, radius, wash, wash, 1.0f, innerRim, BevelStyle.FLAT, 0, 0, 0);
            } else {
                paintSlotHoverFrame(canvas, theme, pedestalRect);
            }
        }
    }

    public static void paintCarvedSlotCavity(
        SceneCanvas canvas,
        UiTheme theme,
        Rect wellRect,
        boolean muted,
        boolean uncraftableTint
    ) {
        if (wellRect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        HudPalette hud = theme.hud();

        if (theme.isHighContrast()) {
            int border = uncraftableTint ? theme.semantics().critical() : theme.edge();
            canvas.surface(wellRect, radius, hud.slotFill(), hud.slotFill(), 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
            return;
        }

        int inkContour = boldInkContour(theme, 1.0f);
        int fillTop;
        int fillBot;
        if (uncraftableTint) {
            int crit = theme.semantics().critical();
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), crit, theme.isLight() ? 0.12f : 0.18f), theme.isLight() ? 0.80f : 0.84f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), crit, theme.isLight() ? 0.08f : 0.12f), theme.isLight() ? 0.74f : 0.78f);
        } else if (theme.isLight()) {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), muted ? 0.05f : 0.11f), 0.84f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), muted ? 0.02f : 0.06f), 0.76f);
        } else {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), inkContour, muted ? 0.16f : 0.34f), 0.82f);
            fillBot = ColorUtil.withAlpha(hud.slotFill(), 0.72f);
        }
        canvas.surface(wellRect, radius, fillTop, fillBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        int insetShadow = theme.isLight()
            ? ColorUtil.withAlpha(theme.ink(), 0.25f)
            : ColorUtil.withAlpha(inkContour, 0.76f);
        int insetRim = theme.isLight()
            ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.92f)
            : ColorUtil.withAlpha(theme.bevelHighlight(), 0.14f);

        emitFlat(canvas, new Rect(wellRect.x(), wellRect.y(), wellRect.width(), 1.25f), radius, insetShadow);
        emitFlat(canvas, new Rect(wellRect.x(), wellRect.y(), 1.25f, wellRect.height()), radius, insetShadow);
        emitFlat(canvas, new Rect(wellRect.x() + 1f, wellRect.bottom() - 1f, Math.max(0f, wellRect.width() - 1f), 1f), radius, insetRim);
        emitFlat(canvas, new Rect(wellRect.right() - 1f, wellRect.y() + 1f, 1f, Math.max(0f, wellRect.height() - 1f)), radius, insetRim);

        if (uncraftableTint) {
            int critRim = ColorUtil.withAlpha(theme.semantics().critical(), theme.isLight() ? 0.48f : 0.56f);
            canvas.surface(wellRect, radius, 0, 0, 1.0f, critRim, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    public static void paintFlowArrow(
        SceneCanvas canvas,
        UiTheme theme,
        Rect arrowRect,
        float progress,
        boolean lit,
        int litAccent
    ) {
        if (arrowRect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        int trackColor = theme.isHighContrast()
            ? ColorUtil.withAlpha(theme.edge(), 0.70f)
            : ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.20f : 0.22f);
        int activeColor = theme.isHighContrast()
            ? theme.focus()
            : (litAccent != 0 ? litAccent : (theme.isLight() ? theme.primary() : theme.editorialCta().fillTop()));
        int color = lit ? activeColor : trackColor;

        float shaftH = Math.max(4f, Math.round(arrowRect.height() * 0.30f));
        float headW = Math.max(10f, Math.round(arrowRect.width() * 0.36f));
        float shaftW = Math.max(4f, arrowRect.width() - headW);
        float midY = arrowRect.y() + arrowRect.height() * 0.5f;

        emitFlat(canvas, new Rect(arrowRect.x(), midY - shaftH * 0.5f, shaftW, shaftH), radius, color);

        int steps = Math.max(4, Math.round(headW * 0.5f));
        float stepW = headW / steps;
        for (int i = 0; i < steps; i++) {
            float t = 1f - (float) i / steps;
            float sliceH = Math.max(2f, arrowRect.height() * t);
            emitFlat(
                canvas,
                new Rect(arrowRect.x() + shaftW + i * stepW, midY - sliceH * 0.5f, stepW + 0.5f, sliceH),
                radius,
                color
            );
        }

        if (!lit && progress > 0.01f) {
            float fillW = arrowRect.width() * Math.min(1f, progress);
            emitFlat(canvas, new Rect(arrowRect.x(), midY - shaftH * 0.5f, Math.min(shaftW, fillW), shaftH), radius, activeColor);
        }
    }

    static void paintArchitecturalIconButton(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        IconId icon,
        boolean active,
        boolean hovered,
        boolean enabled,
        int revealBase,
        float pointerX,
        float pointerY,
        boolean allowReveal
    ) {
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        EditorialCtaPalette cta = theme.editorialCta();

        int fillTop;
        int fillBot;
        int border;
        int iconColor;
        if (!enabled) {
            fillTop = ColorUtil.withAlpha(theme.hud().slotFill(), 0.42f);
            fillBot = fillTop;
            border = ColorUtil.withAlpha(theme.edge(), 0.32f);
            iconColor = ColorUtil.withAlpha(theme.muted(), 0.42f);
        } else if (theme.isHighContrast()) {
            fillTop = active ? theme.focus() : theme.surface();
            fillBot = fillTop;
            border = (active || hovered) ? theme.focus() : theme.edge();
            iconColor = active ? theme.surface() : theme.ink();
        } else if (active) {
            fillTop = cta.fillTop();
            fillBot = cta.fillBot();
            border = boldInkContour(theme, 0.85f);
            iconColor = cta.ink();
        } else {
            fillTop = ColorUtil.withAlpha(theme.surfaceHover(), hovered ? 0.90f : 0.64f);
            fillBot = ColorUtil.withAlpha(theme.surface(), hovered ? 0.92f : 0.72f);
            border = ColorUtil.withAlpha(theme.edge(), hovered ? 0.82f : 0.52f);
            iconColor = hovered ? theme.ink() : theme.muted();
        }

        canvas.surface(rect, radius, fillTop, fillBot, theme.isHighContrast() ? 2.0f : 1.0f, border, BevelStyle.FLAT, 0, 0, 0);
        if (enabled && allowReveal) {
            emitChromeReveal(canvas, theme, rect, pointerX, pointerY, revealBase, hovered);
        }
        float iconSz = Math.min(rect.width(), rect.height()) * 0.54f;
        drawIcon(
            canvas,
            icon,
            rect.x() + (rect.width() - iconSz) * 0.5f,
            rect.y() + (rect.height() - iconSz) * 0.5f,
            iconSz,
            iconColor
        );
    }

    public static void paintSlotHoverFrame(SceneCanvas canvas, UiTheme theme, Rect rect) {
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(rect, radius, ColorUtil.withAlpha(theme.focus(), 0.18f), ColorUtil.withAlpha(theme.focus(), 0.18f), 2.0f, theme.focus(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        EditorialCtaPalette cta = theme.editorialCta();
        int border = theme.isLight() ? theme.primary() : cta.fillTop();
        int wash = ColorUtil.withAlpha(border, theme.isLight() ? 0.13f : 0.15f);
        canvas.surface(rect, radius, wash, wash, 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
        int glint = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.72f : 0.92f);
        emitFlat(canvas, new Rect(rect.x() + 1.5f, rect.y() + 1.5f, 7f, 1.25f), radius, glint);
        emitFlat(canvas, new Rect(rect.x() + 1.5f, rect.y() + 1.5f, 1.25f, 7f), radius, glint);
    }

    private static void paintQuickCraftHighlight(SceneCanvas canvas, UiTheme theme, Rect rect) {
        float radius = theme.cornerRadius();
        int wash = ColorUtil.withAlpha(theme.primary(), theme.isHighContrast() ? 0.34f : 0.24f);
        int border = theme.isHighContrast() ? theme.focus() : theme.primary();
        canvas.surface(rect, radius, wash, wash, 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
    }

    /**
     * Paints a clean, unified 0px architectural text input well with crisp 1px perimeter border,
     * calm focus border transition, optional Fluent Reveal, and zero distracting bottom focus bar.
     */
    public static void paintArchitecturalInputBox(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        boolean enabled,
        boolean focused,
        boolean hovered,
        float pointerX,
        float pointerY,
        boolean allowReveal
    ) {
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        int fill;
        int border;
        float borderW;
        if (theme.isHighContrast()) {
            fill = enabled ? theme.semantics().inputSurface() : theme.surfaceDisabled();
            border = focused ? theme.focus() : theme.edge();
            borderW = focused ? 2.0f : 1.5f;
        } else if (!enabled) {
            fill = ColorUtil.withAlpha(theme.hud().slotFill(), 0.45f);
            border = ColorUtil.withAlpha(theme.edge(), 0.34f);
            borderW = 1.0f;
        } else {
            int baseSurface = focused
                ? theme.semantics().inputSurfaceFocus()
                : (hovered ? theme.semantics().inputSurfaceHover() : theme.semantics().inputSurface());
            fill = ColorUtil.withAlpha(baseSurface, theme.isLight() ? 0.88f : 0.78f);
            border = focused
                ? (theme.isLight() ? theme.primary() : theme.editorialCta().fillTop())
                : ColorUtil.withAlpha(theme.edge(), hovered ? 0.78f : 0.50f);
            borderW = focused ? 1.25f : 1.0f;
        }
        canvas.surface(rect, radius, fill, fill, borderW, border, BevelStyle.FLAT, 0, 0, 0);
        if (enabled && allowReveal && !theme.isHighContrast()) {
            int lightBase = theme.isLight() ? theme.primary() : theme.semantics().selectionIndicator();
            emitChromeReveal(canvas, theme, rect, pointerX, pointerY, lightBase, hovered);
        }
    }

    static int resolveRevealLightBase(UiTheme theme, ContainerKind kind, int stationAccent, boolean warmWorkbench) {
        int neutral = theme.isLight() ? theme.primary() : theme.semantics().selectionIndicator();
        if (!theme.isHighContrast()) {
            float tint = warmWorkbench ? 0.50f : 0.38f;
            return ColorUtil.lerp(neutral, stationAccent, tint);
        }
        return neutral;
    }

    static void emitSlotReveal(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        float pointerX,
        float pointerY,
        int lightBase,
        boolean hovered
    ) {
        if (theme.isHighContrast() || rect.isEmpty()) {
            return;
        }
        float borderRadius = 92f;
        float fillRadius = 112f;
        if (!rect.outset(fillRadius).contains(pointerX, pointerY)) {
            return;
        }
        int borderColor = ColorUtil.withAlpha(lightBase, theme.isLight() ? 0.58f : 0.76f);
        float fillAlpha = hovered
            ? (theme.isLight() ? 0.085f : 0.135f)
            : (theme.isLight() ? 0.03f : 0.055f);
        int fillColor = ColorUtil.withAlpha(lightBase, fillAlpha);
        canvas.reveal(rect, theme.cornerRadius(), pointerX, pointerY, borderRadius, fillRadius, 1.35f, borderColor, fillColor, 0f);
    }

    static void emitChromeReveal(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        float pointerX,
        float pointerY,
        int lightBase,
        boolean hovered
    ) {
        if (theme.isHighContrast() || rect.isEmpty()) {
            return;
        }
        float borderRadius = 76f;
        float fillRadius = 118f;
        if (!rect.outset(fillRadius).contains(pointerX, pointerY)) {
            return;
        }
        int borderColor = ColorUtil.withAlpha(lightBase, theme.isLight() ? 0.56f : 0.74f);
        int fillColor = hovered
            ? ColorUtil.withAlpha(lightBase, theme.isLight() ? 0.09f : 0.15f)
            : 0;
        canvas.reveal(rect, theme.cornerRadius(), pointerX, pointerY, borderRadius, fillRadius, 1.15f, borderColor, fillColor, 0f);
    }

    // ---- Shared Theme-Derived Color Utilities (Zero Hardcoded Hex) ----

    public static int boldInkContour(UiTheme theme, float alpha) {
        if (theme.isHighContrast()) {
            return theme.edge();
        }
        int base = theme.isLight() ? theme.ink() : theme.hud().textShadow();
        return ColorUtil.withAlpha(base, alpha);
    }

    public static int dividerColor(UiTheme theme) {
        return theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(theme.isLight() ? theme.edge() : theme.ink(), theme.isLight() ? 0.48f : 0.14f);
    }

    static int resolveHeaderIconColor(UiTheme theme) {
        if (theme.isHighContrast()) {
            return theme.primary();
        }
        return theme.isLight() ? theme.primary() : theme.editorialCta().fillTop();
    }

    /**
     * Resolves each container station's architectural material accent strictly from {@link UiTheme}
     * tokens: warm oak-amber timber for Crafting Tables and neutral studio accent for Survival
     * Inventory, extensible for Furnace, Anvil, Brewing, and Enchanting stations.
     */
    public static int resolveStationAccent(UiTheme theme, ContainerKind kind) {
        if (theme.isHighContrast()) {
            return theme.focus();
        }
        ContainerPalette p = theme.containers();
        return switch (kind) {
            case SURVIVAL_INVENTORY -> p.studioAzure();
            case CRAFTING_TABLE, CHEST -> p.oakAmber();
            case SHULKER_BOX -> p.purpurViolet();
            case DISPENSER, HOPPER, CRAFTER -> p.redstoneCrimson();
            case FURNACE, BLAST_FURNACE -> p.emberOrange();
            case SMOKER -> p.copperWarm();
            case BREWING_STAND -> p.alchemyMagenta();
            case ANVIL, GRINDSTONE, STONECUTTER -> p.forgedSteel();
            case SMITHING -> p.amethystTrim();
            case ENCHANTING -> p.arcaneIndigo();
            case LOOM -> ColorUtil.lerp(p.arcaneIndigo(), p.studioAzure(), 0.45f);
            case CARTOGRAPHY, NAUTILUS -> p.cartographyTeal();
            case BEACON -> p.beaconCyan();
            case MERCHANT -> p.emeraldJade();
            case HORSE -> ColorUtil.lerp(p.oakAmber(), p.copperWarm(), 0.35f);
            case CREATIVE -> ColorUtil.lerp(p.studioAzure(), p.beaconCyan(), 0.35f);
        };
    }

    /**
     * Resolves the complementary secondary luminous color paired with each workstation's primary
     * aura hue (for example burnished gold for Merchant/Smithing/Loom, forge gold for Furnaces,
     * seafoam for Nautilus, and copper for Redstone mechanisms).
     */
    public static int resolveStationSecondaryAccent(UiTheme theme, ContainerKind kind) {
        if (theme.isHighContrast()) {
            return theme.focus();
        }
        ContainerPalette p = theme.containers();
        return switch (kind) {
            case SURVIVAL_INVENTORY -> theme.isLight() ? p.forgedSteel() : theme.editorialCta().fillTop();
            case CRAFTING_TABLE, CHEST, LOOM, SMITHING, MERCHANT, CREATIVE -> p.brassGold();
            case SHULKER_BOX -> ColorUtil.lerp(p.purpurViolet(), theme.bevelHighlight(), theme.isLight() ? 0.18f : 0.36f);
            case DISPENSER, HOPPER, CRAFTER -> p.copperWarm();
            case FURNACE, BLAST_FURNACE, SMOKER, BREWING_STAND -> p.brassGold();
            case ANVIL, GRINDSTONE, STONECUTTER -> ColorUtil.lerp(p.forgedSteel(), p.studioAzure(), 0.30f);
            case ENCHANTING -> p.amethystTrim();
            case CARTOGRAPHY -> p.brassGold();
            case BEACON -> ColorUtil.lerp(p.beaconCyan(), theme.bevelHighlight(), theme.isLight() ? 0.15f : 0.45f);
            case HORSE -> p.brassGold();
            case NAUTILUS -> ColorUtil.lerp(p.beaconCyan(), p.emeraldJade(), 0.32f);
        };
    }

    /**
     * Builds the immutable GPU ornament payload mapping a container kind and panel role to its
     * signature engraved architectural motif and calibrated dual-tone ambient aura.
     */
    public static ContainerOrnamentPayload resolveStationOrnament(UiTheme theme, ContainerKind kind, int panelRole) {
        int motifId = switch (kind) {
            case SURVIVAL_INVENTORY, CREATIVE -> ContainerOrnamentPayload.MOTIF_STUDIO_DRAFTING;
            case CRAFTING_TABLE -> ContainerOrnamentPayload.MOTIF_BLUEPRINT_RULER;
            case CHEST -> ContainerOrnamentPayload.MOTIF_COFFERED_BRASS;
            case SHULKER_BOX -> ContainerOrnamentPayload.MOTIF_END_PURPUR_LATTICE;
            case DISPENSER, HOPPER, CRAFTER -> ContainerOrnamentPayload.MOTIF_REDSTONE_CIRCUIT;
            case FURNACE, BLAST_FURNACE, SMOKER -> ContainerOrnamentPayload.MOTIF_THERMAL_HEARTH;
            case BREWING_STAND -> ContainerOrnamentPayload.MOTIF_ALCHEMY_SIGIL;
            case ANVIL, GRINDSTONE, STONECUTTER -> ContainerOrnamentPayload.MOTIF_FORGED_GUILLOCHE;
            case SMITHING -> ContainerOrnamentPayload.MOTIF_ARMOR_TRIM_FRET;
            case ENCHANTING -> ContainerOrnamentPayload.MOTIF_ARCANE_ASTROLABE;
            case BEACON -> ContainerOrnamentPayload.MOTIF_BEACON_PRISM;
            case LOOM -> ContainerOrnamentPayload.MOTIF_TAPESTRY_TWILL;
            case CARTOGRAPHY -> ContainerOrnamentPayload.MOTIF_NAUTICAL_CHART;
            case MERCHANT -> ContainerOrnamentPayload.MOTIF_MERCANTILE_EMERALD;
            case HORSE -> ContainerOrnamentPayload.MOTIF_EQUESTRIAN_QUILT;
            case NAUTILUS -> ContainerOrnamentPayload.MOTIF_NAUTILUS_SPIRAL;
        };
        int primary = resolveStationAccent(theme, kind);
        int secondary = resolveStationSecondaryAccent(theme, kind);
        int motifColor = theme.isLight()
            ? ColorUtil.lerp(primary, theme.ink(), 0.24f)
            : ColorUtil.lerp(primary, theme.bevelHighlight(), 0.32f);

        float auraIntensity;
        float motifIntensity;
        if (panelRole == ContainerOrnamentPayload.ROLE_HERO) {
            auraIntensity = theme.isLight() ? 0.58f : 0.86f;
            motifIntensity = theme.isLight() ? 0.72f : 0.84f;
        } else if (panelRole == ContainerOrnamentPayload.ROLE_HEADER) {
            auraIntensity = theme.isLight() ? 0.44f : 0.68f;
            motifIntensity = theme.isLight() ? 0.52f : 0.62f;
        } else {
            auraIntensity = theme.isLight() ? 0.24f : 0.34f;
            motifIntensity = theme.isLight() ? 0.32f : 0.38f;
        }
        return new ContainerOrnamentPayload(
            motifId,
            panelRole,
            primary,
            secondary,
            motifColor,
            auraIntensity,
            motifIntensity,
            theme.isLight()
        );
    }
    static int resolveSocketIconColor(UiTheme theme, int accentColor) {
        if (theme.isHighContrast()) {
            return accentColor;
        }
        return theme.isLight()
            ? ColorUtil.lerp(accentColor, theme.ink(), 0.22f)
            : ColorUtil.lerp(accentColor, theme.bevelHighlight(), 0.16f);
    }

    static int resolveSemanticTextColor(UiTheme theme, int accentColor) {
        if (theme.isHighContrast()) {
            return accentColor;
        }
        return theme.isLight()
            ? ColorUtil.lerp(accentColor, theme.ink(), 0.34f)
            : ColorUtil.lerp(accentColor, theme.bevelHighlight(), 0.26f);
    }

    private static String normalizeEffectKey(@Nullable String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return "";
        }
        String lower = rawId.toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < lower.length()) {
            lower = lower.substring(dot + 1);
        }
        int colon = lower.lastIndexOf(':');
        if (colon >= 0 && colon + 1 < lower.length()) {
            lower = lower.substring(colon + 1);
        }
        return lower;
    }

    private static int resolveEffectAccent(UiTheme theme, ContainerChromeState.StatusEffectItem entry, String key) {
        if (entry.lowDurationWarning()) {
            return theme.semantics().warning();
        }
        if (!entry.beneficial()) {
            return theme.semantics().critical();
        }
        HudPalette hud = theme.hud();
        if (key.contains("regeneration") || key.contains("health") || key.contains("absorption")) {
            return hud.vitalHeart();
        }
        if (key.contains("fire") || key.contains("strength")) {
            return hud.vitalFood();
        }
        if (key.contains("water") || key.contains("conduit") || key.contains("dolphin") || key.contains("night")) {
            return theme.semantics().info();
        }
        if (key.contains("resistance") || key.contains("hero")) {
            return hud.vitalAbsorption();
        }
        return theme.semantics().success();
    }

    private static IconId resolveEffectIcon(ContainerChromeState.StatusEffectItem entry, String key) {
        if (!entry.beneficial()) {
            return IconId.WARNING;
        }
        if (key.contains("speed") || key.contains("haste") || key.contains("jump")) {
            return IconId.FLASH;
        }
        if (key.contains("regeneration") || key.contains("health") || key.contains("absorption")) {
            return IconId.HEART;
        }
        if (key.contains("resistance") || key.contains("hero")) {
            return IconId.SHIELD;
        }
        if (key.contains("night_vision") || key.contains("invisibility")) {
            return IconId.EYE;
        }
        if (key.contains("fire")) {
            return IconId.FLAME;
        }
        if (key.contains("water") || key.contains("conduit") || key.contains("dolphin")) {
            return IconId.WATER_DROP;
        }
        if (key.contains("strength") || key.contains("luck")) {
            return IconId.STAR;
        }
        return IconId.POTION;
    }

    private static void emitHollowBorder(SceneCanvas canvas, Rect rect, float thickness, float radius, int color) {
        if (rect.isEmpty() || thickness <= 0f || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        float outerW = rect.width() + thickness * 2f;
        emitFlat(canvas, new Rect(rect.x() - thickness, rect.y() - thickness, outerW, thickness), radius, color);
        emitFlat(canvas, new Rect(rect.x() - thickness, rect.bottom(), outerW, thickness), radius, color);
        emitFlat(canvas, new Rect(rect.x() - thickness, rect.y(), thickness, rect.height()), radius, color);
        emitFlat(canvas, new Rect(rect.right(), rect.y(), thickness, rect.height()), radius, color);
    }

    static Rect insetRect(Rect rect, float amount) {
        if (amount <= 0f) {
            return rect;
        }
        return new Rect(
            rect.x() + amount,
            rect.y() + amount,
            Math.max(0f, rect.width() - amount * 2f),
            Math.max(0f, rect.height() - amount * 2f)
        );
    }

    public static void emitFlat(SceneCanvas canvas, Rect rect, float radius, int color) {
        if (rect.isEmpty() || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        canvas.surface(rect, radius, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    static void drawTextBox(
        SceneCanvas canvas,
        UiContext ctx,
        String text,
        Rect box,
        FontRole role,
        float size,
        int color,
        DrawCommand.TextAlign align
    ) {
        if (text == null || text.isEmpty() || box.isEmpty()) {
            return;
        }
        float lineH = ctx.textMeasurer().lineHeight(role, size);
        float y = box.y() + Math.max(0f, (box.height() - lineH) * 0.5f);
        canvas.text(text, box.x(), y, Math.max(4f, box.width()), role, size, color, align, true);
    }

    static void drawIcon(SceneCanvas canvas, IconId icon, float x, float y, float size, int color) {
        canvas.icon(icon, x, y, size, color, false);
    }
}
