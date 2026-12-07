package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.container.ContainerChromePainter;
import io.github.richasy.rodel.ui.screens.container.ContainerChromeState;
import io.github.richasy.rodel.ui.screens.container.ContainerKind;
import io.github.richasy.rodel.ui.screens.container.ContainerScreenView;
import io.github.richasy.rodel.ui.screens.container.ContainerSlotModel;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java verification for Rodel's open-air Spatial Field Studio container architecture
 * ({@link SpatialContainerLayout}, {@link ContainerScreenView}, {@link ContainerChromePainter},
 * {@link ContainerChromeState}, {@link SideCatalogState}): adaptive zero-effects Quick Workbench,
 * Crafting Table drafting workbench identity, pluggable Side Catalog contract, zero-jump wing
 * swap, strict 0px sharp corners, zero hardcoded hex colors, zero LocalBlur / Reveal in High
 * Contrast, zero Taffy layout churn during slot hover updates, and interactive callback routing.
 */
final class ContainerViewTest {
    private static final float VIEWPORT_W = 1280f;
    private static final float VIEWPORT_H = 720f;
    private static final Pattern HEX_COLOR_LITERAL = Pattern.compile("0[xX][0-9a-fA-F]{6,8}");
    private static final Pattern NON_ZERO_CORNER_RADIUS = Pattern.compile("\\.cornerRadius\\(\\s*[1-9]");

    private static ContainerChromeState sampleInventoryState(
        boolean catalogOpen,
        int hoveredSlotIndex,
        boolean includeOverlay,
        boolean includeEffects
    ) {
        SpatialContainerLayout layout = SpatialContainerLayout.solve(
            VIEWPORT_W,
            VIEWPORT_H,
            ContainerKind.SURVIVAL_INVENTORY,
            catalogOpen,
            5,
            includeEffects
        );
        List<ContainerSlotModel> slots = new ArrayList<>();
        slots.add(new ContainerSlotModel(
            0, layout.craftResultRect(), ContainerSlotModel.SlotKind.OUTPUT_STANDARD,
            true, true, true, hoveredSlotIndex == 0, false, false, false, false, ""
        ));
        for (int i = 0; i < 4; i++) {
            int idx = 1 + i;
            slots.add(new ContainerSlotModel(
                idx, layout.craftInputRects().get(i), ContainerSlotModel.SlotKind.STANDARD,
                true, true, i < 2, hoveredSlotIndex == idx, i < 2, false, false, false, ""
            ));
        }
        if (!catalogOpen && layout.showLeftWing()) {
            ContainerSlotModel.SlotKind[] armorKinds = {
                ContainerSlotModel.SlotKind.ARMOR_HELMET,
                ContainerSlotModel.SlotKind.ARMOR_CHESTPLATE,
                ContainerSlotModel.SlotKind.ARMOR_LEGGINGS,
                ContainerSlotModel.SlotKind.ARMOR_BOOTS
            };
            for (int i = 0; i < 4; i++) {
                int idx = 5 + i;
                slots.add(new ContainerSlotModel(
                    idx, layout.armorSlotRects().get(i), armorKinds[i],
                    true, true, i < 3, hoveredSlotIndex == idx, false, false, false, true, ""
                ));
            }
            slots.add(new ContainerSlotModel(
                45, layout.offhandSlotRect(), ContainerSlotModel.SlotKind.OFFHAND_SHIELD,
                true, true, true, hoveredSlotIndex == 45, false, false, false, false, ""
            ));
        }
        for (int i = 0; i < 27; i++) {
            int idx = 9 + i;
            slots.add(new ContainerSlotModel(
                idx, layout.backpackSlotRects().get(i), ContainerSlotModel.SlotKind.STANDARD,
                true, true, i < 15, hoveredSlotIndex == idx, false, false, false, false, ""
            ));
        }
        for (int i = 0; i < 9; i++) {
            int idx = 36 + i;
            slots.add(new ContainerSlotModel(
                idx, layout.hotbarSlotRects().get(i), ContainerSlotModel.SlotKind.HOTBAR,
                true, true, i < 6, hoveredSlotIndex == idx, false, false, i == 0, false, Integer.toString(i + 1)
            ));
        }

        SideCatalogState cat = buildSampleCatalog(layout, catalogOpen, includeOverlay, true);
        List<ContainerChromeState.StatusEffectItem> effects = includeEffects
            ? List.of(
                new ContainerChromeState.StatusEffectItem("speed", "Speed", "II", "2:38", false, true, false),
                new ContainerChromeState.StatusEffectItem("regeneration", "Regeneration", "", "0:07", true, true, false)
            )
            : List.of();
        Rect hoveredRect = layout.craftResultRect();

        return new ContainerChromeState(
            ContainerKind.SURVIVAL_INVENTORY,
            "Inventory",
            IconId.BACKPACK,
            layout,
            true,
            catalogOpen,
            includeEffects,
            new ContainerChromeState.PlayerTelemetry("Player0", 20, 20, 15, 20, 27, 15, 27, 0, includeEffects ? "Oak Planks" : "", includeEffects ? 4 : 0),
            slots,
            cat,
            effects,
            hoveredRect.x() + hoveredRect.width() * 0.5f,
            hoveredRect.y() + hoveredRect.height() * 0.5f
        );
    }

    private static ContainerChromeState sampleCraftingState(boolean catalogOpen) {
        SpatialContainerLayout layout = SpatialContainerLayout.solve(
            VIEWPORT_W,
            VIEWPORT_H,
            ContainerKind.CRAFTING_TABLE,
            catalogOpen,
            5,
            false
        );
        List<ContainerSlotModel> slots = new ArrayList<>();
        slots.add(new ContainerSlotModel(
            0, layout.craftResultRect(), ContainerSlotModel.SlotKind.OUTPUT_LARGE,
            true, true, true, true, false, false, false, false, ""
        ));
        for (int i = 0; i < 9; i++) {
            slots.add(new ContainerSlotModel(
                1 + i, layout.craftInputRects().get(i), ContainerSlotModel.SlotKind.STANDARD,
                true, true, i < 3 || i == 4 || i == 7, false, false, false, false, false, ""
            ));
        }
        for (int i = 0; i < 27; i++) {
            slots.add(new ContainerSlotModel(
                10 + i, layout.backpackSlotRects().get(i), ContainerSlotModel.SlotKind.STANDARD,
                true, true, i < 12, false, false, false, false, false, ""
            ));
        }
        for (int i = 0; i < 9; i++) {
            slots.add(new ContainerSlotModel(
                37 + i, layout.hotbarSlotRects().get(i), ContainerSlotModel.SlotKind.HOTBAR,
                true, true, i < 8, false, false, false, i == 0, false, Integer.toString(i + 1)
            ));
        }
        return new ContainerChromeState(
            ContainerKind.CRAFTING_TABLE,
            "Crafting",
            IconId.TOOLBOX,
            layout,
            true,
            catalogOpen,
            true,
            new ContainerChromeState.PlayerTelemetry("Player0", 20, 20, 15, 20, 27, 12, 27, 0, "Diamond Pickaxe", 1),
            slots,
            buildSampleCatalog(layout, catalogOpen, false, true),
            List.of(),
            layout.craftResultRect().x() + 20f,
            layout.craftResultRect().y() + 20f
        );
    }

    private static SideCatalogState buildSampleCatalog(
        SpatialContainerLayout layout,
        boolean catalogOpen,
        boolean includeOverlay,
        boolean supportsFilter
    ) {
        if (!catalogOpen) {
            return SideCatalogState.HIDDEN;
        }
        List<SideCatalogState.CatalogTab> tabs = new ArrayList<>();
        for (int i = 0; i < layout.catalogTabRects().size(); i++) {
            tabs.add(new SideCatalogState.CatalogTab(i, "", layout.catalogTabRects().get(i), i == 0, i == 1));
        }
        List<SideCatalogState.CatalogEntry> entries = new ArrayList<>();
        for (int i = 0; i < Math.min(8, layout.catalogTileRects().size()); i++) {
            entries.add(new SideCatalogState.CatalogEntry(
                i,
                layout.catalogTileRects().get(i),
                i % 2 == 0,
                i == 0 || i == 3,
                i == 2,
                i == 0
            ));
        }
        SideCatalogState.CatalogOverlayState overlay = includeOverlay
            ? new SideCatalogState.CatalogOverlayState(
                new Rect(140f, 150f, 58f, 33f),
                List.of(
                    new SideCatalogState.CatalogOverlayEntry(0, 144f, 154f, 24f, 24f, true, true),
                    new SideCatalogState.CatalogOverlayEntry(1, 169f, 154f, 24f, 24f, false, false)
                )
            )
            : null;
        return new SideCatalogState(
            supportsFilter ? "vanilla_recipe_book" : "rodel_jei",
            supportsFilter ? "Recipe Book" : "Item Guide",
            supportsFilter ? IconId.BOOK_OPEN : IconId.GRID,
            true,
            layout.narrowCollapse(),
            "oak",
            "Search...",
            supportsFilter,
            supportsFilter,
            supportsFilter ? "Craftable" : "All Items",
            "Showing Craftable",
            1,
            4,
            true,
            true,
            tabs,
            entries,
            overlay
        );
    }

    private static void assertSharpCorners(RecordingCanvas canvas, String label) {
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, label + " emitted rounded Surface: " + s);
            } else if (cmd instanceof DrawCommand.Shadow s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, label + " emitted rounded Shadow: " + s);
            } else if (cmd instanceof DrawCommand.Acrylic a) {
                assertEquals(0f, a.cornerRadius(), 1e-4f, label + " emitted rounded Acrylic: " + a);
            } else if (cmd instanceof DrawCommand.Reveal r) {
                assertEquals(0f, r.cornerRadius(), 1e-4f, label + " emitted rounded Reveal: " + r);
            }
        }
    }

    private static boolean rectsOverlap(Rect a, Rect b) {
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        return a.x() < b.right() - 0.5f
            && b.x() < a.right() - 0.5f
            && a.y() < b.bottom() - 0.5f
            && b.y() < a.bottom() - 0.5f;
    }

    @Test
    void spatialLayoutProducesNonOverlappingModulesAndZeroRightWingJumpAcrossViewports() {
        for (float[] vp : new float[][] {{1280f, 720f}, {854f, 480f}}) {
            SpatialContainerLayout invLoadout = SpatialContainerLayout.solve(
                vp[0], vp[1], ContainerKind.SURVIVAL_INVENTORY, false, 5, true
            );
            SpatialContainerLayout invRecipes = SpatialContainerLayout.solve(
                vp[0], vp[1], ContainerKind.SURVIVAL_INVENTORY, true, 5, true
            );
            SpatialContainerLayout invNoEffects = SpatialContainerLayout.solve(
                vp[0], vp[1], ContainerKind.SURVIVAL_INVENTORY, false, 5, false
            );
            assertTrue(invLoadout.showLeftWing() && invLoadout.showRightWing());
            assertTrue(invLoadout.hasStatusEffects());
            assertFalse(invNoEffects.hasStatusEffects());
            assertTrue(invNoEffects.statusEffectsBayRect().isEmpty());
            assertFalse(invNoEffects.craftResultInfoRect().isEmpty());
            assertFalse(rectsOverlap(invLoadout.headerRect(), invLoadout.leftWingRect()));
            assertFalse(rectsOverlap(invLoadout.leftWingRect(), invLoadout.workstationCardRect()));
            assertFalse(rectsOverlap(invLoadout.workstationCardRect(), invLoadout.backpackCardRect()));
            assertFalse(rectsOverlap(invLoadout.backpackCardRect(), invLoadout.quickbarCardRect()));
            for (Rect armor : invLoadout.armorSlotRects()) {
                assertFalse(rectsOverlap(armor, invLoadout.characterStageRect()));
            }
            assertFalse(rectsOverlap(invLoadout.offhandSlotRect(), invLoadout.characterStageRect()));

            assertEquals(invLoadout.workstationCardRect(), invRecipes.workstationCardRect());
            assertEquals(invLoadout.backpackCardRect(), invRecipes.backpackCardRect());
            assertEquals(invLoadout.quickbarCardRect(), invRecipes.quickbarCardRect());
            assertEquals(invLoadout.backpackCardRect(), invNoEffects.backpackCardRect());
            assertEquals(invLoadout.quickbarCardRect(), invNoEffects.quickbarCardRect());

            for (int c = 0; c < 9; c++) {
                assertEquals(
                    invLoadout.backpackSlotRects().get(c).x(),
                    invLoadout.hotbarSlotRects().get(c).x(),
                    0.01f,
                    "Quickbar column " + c + " must align cleanly with Backpack column " + c
                );
            }

            SpatialContainerLayout craftSolo = SpatialContainerLayout.solve(
                vp[0], vp[1], ContainerKind.CRAFTING_TABLE, false, 5, false
            );
            assertFalse(craftSolo.showLeftWing());
            assertTrue(craftSolo.showRightWing());
            assertEquals(9, craftSolo.craftInputRects().size());
            assertFalse(craftSolo.craftMatRect().isEmpty());
        }

        SpatialContainerLayout narrow = SpatialContainerLayout.solve(
            640f, 480f, ContainerKind.SURVIVAL_INVENTORY, true, 5, true
        );
        assertTrue(narrow.narrowCollapse());
        assertTrue(narrow.showLeftWing());
        assertFalse(narrow.showRightWing());
    }

    @Test
    void rendersInventoryAndCraftingAcrossDarkLightAndHighContrastWithSharpCornersAndHcBlurSuppression() {
        ContainerChromeState invLoadout = sampleInventoryState(false, 0, false, true);
        ContainerChromeState invNoEffects = sampleInventoryState(false, 0, false, false);
        ContainerChromeState invRecipes = sampleInventoryState(true, 0, true, true);
        ContainerChromeState craft = sampleCraftingState(false);
        ContainerChromeState craftRecipes = sampleCraftingState(true);

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            ContainerScreenView view = new ContainerScreenView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);

            view.update(invLoadout, ContainerStrings.ENGLISH_DEFAULT);
            RecordingCanvas invCanvas = new RecordingCanvas();
            ui.render(invCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(invCanvas, "InventoryLoadout(" + theme.mode() + ")");

            view.update(invNoEffects, ContainerStrings.ENGLISH_DEFAULT);
            RecordingCanvas invNoEffectsCanvas = new RecordingCanvas();
            ui.render(invNoEffectsCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(invNoEffectsCanvas, "InventoryNoEffects(" + theme.mode() + ")");

            view.update(invRecipes, ContainerStrings.ENGLISH_DEFAULT);
            RecordingCanvas invRecipeCanvas = new RecordingCanvas();
            ui.render(invRecipeCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(invRecipeCanvas, "InventoryRecipes(" + theme.mode() + ")");

            // Overlay popover also strictly 0px and HC-safe.
            RecordingCanvas overlayCanvas = new RecordingCanvas();
            ContainerChromePainter.paintRecipeOverlayPopover(overlayCanvas, theme, invRecipes.catalog().overlay());
            assertSharpCorners(overlayCanvas, "RecipeOverlay(" + theme.mode() + ")");

            long blurCount = invCanvas.commands().stream().filter(DrawCommand.LocalBlur.class::isInstance).count();
            long revealCount = invCanvas.commands().stream().filter(DrawCommand.Reveal.class::isInstance).count();
            if (theme.isHighContrast()) {
                assertEquals(0L, blurCount, "High-Contrast must emit ZERO LocalBlur commands");
                assertEquals(0L, revealCount, "High-Contrast must suppress Fluent Reveal");
                assertTrue(
                    invCanvas.commands().stream()
                        .filter(DrawCommand.Surface.class::isInstance)
                        .map(DrawCommand.Surface.class::cast)
                        .noneMatch(s -> s.bevelStyle() == BevelStyle.RAISED),
                    "High-Contrast must not emit raised bevels"
                );
            } else {
                assertTrue(blurCount >= 5L, "Expected sealed frosted local blur pads on floating modules");
                assertTrue(revealCount > 0L, "Expected Fluent Reveal proximity highlights across slots");
            }

            view.update(craft, ContainerStrings.ENGLISH_DEFAULT);
            RecordingCanvas craftCanvas = new RecordingCanvas();
            ui.render(craftCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(craftCanvas, "Crafting(" + theme.mode() + ")");

            view.update(craftRecipes, ContainerStrings.ENGLISH_DEFAULT);
            RecordingCanvas craftRecipeCanvas = new RecordingCanvas();
            ui.render(craftRecipeCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(craftRecipeCanvas, "CraftingRecipes(" + theme.mode() + ")");
        }
    }

    @Test
    void hoverUpdatesCauseZeroTaffyLayoutChurnAndChromeCallbacksRouteAccurately() {
        ContainerScreenView view = new ContainerScreenView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        AtomicInteger toggledBookCount = new AtomicInteger();
        AtomicBoolean toggledFilter = new AtomicBoolean();
        AtomicInteger pageDelta = new AtomicInteger();
        view.setCallbacks(
            toggledBookCount::incrementAndGet,
            () -> toggledFilter.set(true),
            () -> pageDelta.addAndGet(-1),
            () -> pageDelta.addAndGet(1),
            null
        );

        ContainerChromeState initial = sampleInventoryState(true, 1, false, false);
        view.update(initial, ContainerStrings.ENGLISH_DEFAULT);
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long layoutsAfterOpen = ui.layoutCount();

        // Moving hover from slot 1 -> slot 2 must trigger 0 extra Taffy layouts!
        ContainerChromeState hoverMoved = sampleInventoryState(true, 2, false, false);
        view.update(hoverMoved, ContainerStrings.ENGLISH_DEFAULT);
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(layoutsAfterOpen, ui.layoutCount(), "Slot hover changes must trigger 0 extra Taffy layouts");

        SpatialContainerLayout layout = initial.layout();
        Rect bookBtn = layout.headerCatalogToggleRect();
        assertTrue(view.handleChromeClick(bookBtn.x() + 4f, bookBtn.y() + 4f, 0));
        assertEquals(1, toggledBookCount.get(), "Header Recipe Book toggle should invoke callback");
        assertTrue(view.containsAnyChrome(bookBtn.x() + 4f, bookBtn.y() + 4f));

        Rect equipTab = layout.leftModeEquipTabRect();
        assertTrue(view.handleChromeClick(equipTab.x() + 8f, equipTab.y() + 8f, 0));
        assertEquals(2, toggledBookCount.get(), "Left Wing Loadout mode tab should switch back from Recipe Book");

        Rect filterBtn = layout.catalogFilterRect();
        assertTrue(view.handleChromeClick(filterBtn.x() + 4f, filterBtn.y() + 4f, 0));
        assertTrue(toggledFilter.get(), "Craftable-Only filter button should invoke callback");

        Rect nextBtn = layout.catalogNextRect();
        assertTrue(view.handleChromeClick(nextBtn.x() + 4f, nextBtn.y() + 4f, 0));
        assertEquals(1, pageDelta.get());

        Rect prevBtn = layout.catalogPrevRect();
        assertTrue(view.handleChromeClick(prevBtn.x() + 4f, prevBtn.y() + 4f, 0));
        assertEquals(0, pageDelta.get());

        // Pluggable JEI-style catalog with supportsFilterToggle == false expands search field cleanly.
        SideCatalogState jeiCatalog = buildSampleCatalog(layout, true, false, false);
        ContainerChromeState jeiState = new ContainerChromeState(
            initial.kind(), initial.title(), initial.headerIcon(), layout, true, true, false,
            initial.telemetry(), initial.slots(), jeiCatalog, List.of(), 0f, 0f
        );
        view.update(jeiState, ContainerStrings.ENGLISH_DEFAULT);
        RecordingCanvas farCanvas = new RecordingCanvas();
        ui.render(farCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(
            view.catalogSearchInput().transformedBounds().width() > layout.catalogSearchRect().width() + 20f,
            "Pluggable catalog without filter toggle should expand search input across toolbar width"
        );
        assertEquals(
            0L,
            farCanvas.commands().stream().filter(DrawCommand.Reveal.class::isInstance).count(),
            "Off-studio pointer must emit 0 culled Reveal commands"
        );

        // Hovering header catalog toggle & left mode tab must emit Title-Screen-parity Fluent Reveal.
        ContainerChromeState headerHoverState = new ContainerChromeState(
            initial.kind(), initial.title(), initial.headerIcon(), layout, true, true, false,
            initial.telemetry(), initial.slots(), initial.catalog(), List.of(),
            bookBtn.x() + bookBtn.width() * 0.5f,
            bookBtn.y() + bookBtn.height() * 0.5f
        );
        view.update(headerHoverState, ContainerStrings.ENGLISH_DEFAULT);
        RecordingCanvas headerCanvas = new RecordingCanvas();
        ui.render(headerCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(
            headerCanvas.commands().stream()
                .filter(DrawCommand.Reveal.class::isInstance)
                .map(DrawCommand.Reveal.class::cast)
                .anyMatch(r -> r.bounds().equals(bookBtn)),
            "Expected Fluent Reveal highlight on interactive header catalog toggle pill"
        );
    }

    @Test
    void containerScreenSourcesContainZeroHardcodedHexColorsAndZeroNonZeroCornerRadius() throws Exception {
        Path containerDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens", "container");
        assertTrue(Files.isDirectory(containerDir), "Expected container source directory: " + containerDir);
        try (Stream<Path> paths = Files.walk(containerDir)) {
            List<Path> javaFiles = paths.filter(p -> p.toString().endsWith(".java")).toList();
            assertFalse(javaFiles.isEmpty());
            for (Path file : javaFiles) {
                String content = Files.readString(file);
                assertFalse(
                    HEX_COLOR_LITERAL.matcher(content).find(),
                    "Found forbidden hardcoded hex color literal in " + file
                );
                assertFalse(
                    NON_ZERO_CORNER_RADIUS.matcher(content).find(),
                    "Found forbidden non-zero .cornerRadius(...) call in " + file
                );
            }
        }
    }
}
