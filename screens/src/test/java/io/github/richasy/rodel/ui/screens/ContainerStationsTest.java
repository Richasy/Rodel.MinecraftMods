package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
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
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import io.github.richasy.rodel.ui.screens.container.ContainerScreenView;
import io.github.richasy.rodel.ui.screens.container.ContainerSlotModel;
import io.github.richasy.rodel.ui.screens.container.ContainerStationModel;
import io.github.richasy.rodel.ui.screens.container.ContainerStationState;
import io.github.richasy.rodel.ui.screens.container.ContainerStationStrings;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.StationLayoutGeometry;
import io.github.richasy.rodel.ui.screens.container.StationLayoutSolver;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java verification for Batch 2–6 Spatial Field Studio container workstations.
 */
final class ContainerStationsTest {
    private static final float VP_W = 1280f;
    private static final float VP_H = 720f;

    private static void assertSharpCorners(RecordingCanvas canvas, String label) {
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, label + " emitted rounded Surface");
            } else if (cmd instanceof DrawCommand.Shadow s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, label + " emitted rounded Shadow");
            } else if (cmd instanceof DrawCommand.Acrylic a) {
                assertEquals(0f, a.cornerRadius(), 1e-4f, label + " emitted rounded Acrylic");
            } else if (cmd instanceof DrawCommand.Reveal r) {
                assertEquals(0f, r.cornerRadius(), 1e-4f, label + " emitted rounded Reveal");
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

    private static void renderAllThemes(ContainerChromeState state, String label) {
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            ContainerScreenView view = new ContainerScreenView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);
            view.update(state, ContainerStrings.ENGLISH_DEFAULT, ContainerStationStrings.ENGLISH_DEFAULT);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VP_W, VP_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, label + "(" + theme.mode() + ")");
            if (theme.isHighContrast()) {
                assertEquals(0L, canvas.commands().stream().filter(DrawCommand.LocalBlur.class::isInstance).count());
                assertEquals(0L, canvas.commands().stream().filter(DrawCommand.Reveal.class::isInstance).count());
                assertEquals(
                    0L,
                    canvas.commands().stream()
                        .filter(cmd -> cmd instanceof DrawCommand.Custom c
                            && ContainerOrnamentPayload.EFFECT_ID.equals(c.effectId()))
                        .count(),
                    label + " must not emit GPU container ornaments in High-Contrast"
                );
            } else {
                assertTrue(canvas.commands().stream().filter(DrawCommand.LocalBlur.class::isInstance).count() >= 2L);
                assertTrue(
                    canvas.commands().stream()
                        .filter(cmd -> cmd instanceof DrawCommand.Custom c
                            && ContainerOrnamentPayload.EFFECT_ID.equals(c.effectId()))
                        .count() >= 1L,
                    label + " must emit workstation ornament custom effects in " + theme.mode()
                );
            }
        }
    }

    @Test
    void allContainerKindsResolveSignatureMotifAndDualToneAura() {
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            for (ContainerKind kind : ContainerKind.values()) {
                ContainerOrnamentPayload hero = ContainerChromePainter.resolveStationOrnament(
                    theme,
                    kind,
                    ContainerOrnamentPayload.ROLE_HERO
                );
                ContainerOrnamentPayload support = ContainerChromePainter.resolveStationOrnament(
                    theme,
                    kind,
                    ContainerOrnamentPayload.ROLE_SUPPORT
                );
                assertTrue(
                    hero.motifId() >= ContainerOrnamentPayload.MOTIF_STUDIO_DRAFTING
                        && hero.motifId() <= ContainerOrnamentPayload.MOTIF_NAUTILUS_SPIRAL,
                    "Motif id out of range for " + kind
                );
                assertEquals(hero.motifId(), support.motifId(), "Support role must share station motif for " + kind);
                assertTrue(hero.auraIntensity() > support.auraIntensity(), "Hero aura must exceed support aura for " + kind);
                assertTrue(hero.motifIntensity() > support.motifIntensity(), "Hero motif must exceed support motif for " + kind);
                assertNotEquals(0, hero.auraPrimaryArgb(), "Primary aura color must be non-zero for " + kind);
                assertNotEquals(0, hero.auraSecondaryArgb(), "Secondary aura color must be non-zero for " + kind);
                assertNotEquals(0, hero.motifColorArgb(), "Motif color must be non-zero for " + kind);
            }
        }
    }

    @Test
    void batch2StorageAndCrafterLayoutsAlignCleanlyAndRenderAcrossThemes() {
        for (int rows : new int[] {1, 3, 6}) {
            StationLayoutGeometry geom = StationLayoutSolver.solveStorageGrid(VP_W, VP_H, ContainerKind.CHEST, rows);
            assertEquals(rows * 9, geom.stationSlotRects().size());
            assertFalse(rectsOverlap(geom.base().headerRect(), geom.base().workstationCardRect()));
            assertFalse(rectsOverlap(geom.base().workstationCardRect(), geom.base().backpackCardRect()));
            assertFalse(rectsOverlap(geom.base().backpackCardRect(), geom.base().quickbarCardRect()));
            assertTrue(geom.base().studioBounds().bottom() <= VP_H + 0.5f);
            for (int c = 0; c < 9; c++) {
                assertEquals(
                    geom.stationSlot(c).x(),
                    geom.base().backpackSlotRects().get(c).x(),
                    0.01f,
                    "Chest column " + c + " must align with Backpack"
                );
            }
            List<ContainerSlotModel> slots = new ArrayList<>();
            for (int i = 0; i < geom.stationSlotRects().size(); i++) {
                slots.add(new ContainerSlotModel(
                    i, geom.stationSlot(i), ContainerSlotModel.SlotKind.STANDARD,
                    true, true, i < 5, i == 0, false, false, false, false, ""
                ));
            }
            ContainerStationState st = ContainerStationState.withHeaderMeta(
                geom,
                new ContainerStationModel.Storage(rows, 9, 5, rows * 9, "Storage", IconId.BOX, "5 / " + (rows * 9)),
                rows + "×9"
            );
            renderAllThemes(new ContainerChromeState(
                ContainerKind.CHEST, "Large Chest", IconId.BOX, geom.base(),
                false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
                slots, SideCatalogState.HIDDEN, List.of(),
                geom.stationSlot(0).x() + 10f, geom.stationSlot(0).y() + 10f, st
            ), "Chest" + rows);
        }

        StationLayoutGeometry shulker = StationLayoutSolver.solveStorageGrid(VP_W, VP_H, ContainerKind.SHULKER_BOX, 3);
        assertEquals(27, shulker.stationSlotRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.SHULKER_BOX, "Shulker Box", IconId.PACK, shulker.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(shulker, new ContainerStationModel.Storage(3, 9, 4, 27, "Shulker Box", IconId.PACK, "4 / 27"))
        ), "ShulkerBox");

        StationLayoutGeometry dispenser = StationLayoutSolver.solveDispenser(VP_W, VP_H);
        assertEquals(9, dispenser.stationSlotRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.DISPENSER, "Dispenser", IconId.GRID, dispenser.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(dispenser, new ContainerStationModel.Storage(3, 3, 2, 9, "3×3 Mechanism", IconId.GRID, "2 / 9"))
        ), "Dispenser");

        StationLayoutGeometry hopper = StationLayoutSolver.solveHopper(VP_W, VP_H);
        assertEquals(5, hopper.stationSlotRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.HOPPER, "Hopper", IconId.FILTER, hopper.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(hopper, new ContainerStationModel.Storage(1, 5, 3, 5, "Transfer Queue", IconId.FILTER, "3 / 5"))
        ), "Hopper");

        StationLayoutGeometry crafter = StationLayoutSolver.solveCrafter(VP_W, VP_H);
        assertEquals(10, crafter.stationSlotRects().size());
        List<ContainerSlotModel> crafterSlots = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            boolean locked = i >= 6;
            crafterSlots.add(new ContainerSlotModel(
                i, crafter.stationSlot(i),
                locked ? ContainerSlotModel.SlotKind.LOCKED_CRAFTER : ContainerSlotModel.SlotKind.STANDARD,
                true, true, i < 3, i == 0, false, locked, false, false, ""
            ));
        }
        crafterSlots.add(new ContainerSlotModel(
            45, crafter.stationSlot(9), ContainerSlotModel.SlotKind.OUTPUT_LARGE,
            true, true, true, false, false, false, false, false, ""
        ));
        renderAllThemes(new ContainerChromeState(
            ContainerKind.CRAFTER, "Crafter", IconId.WRENCH, crafter.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            crafterSlots, SideCatalogState.HIDDEN, List.of(),
            crafter.stationSlot(0).x() + 10f, crafter.stationSlot(0).y() + 10f,
            ContainerStationState.of(crafter, new ContainerStationModel.Crafter(true, true, "Iron Ingot", 1, 3, "Powered", "3 locked"))
        ), "Crafter");
    }

    @Test
    void batch3SmeltingAndBrewingRenderAcrossThemesAndSupportSideCatalog() {
        for (ContainerKind kind : List.of(ContainerKind.FURNACE, ContainerKind.BLAST_FURNACE, ContainerKind.SMOKER)) {
            for (boolean catalogOpen : new boolean[] {false, true}) {
                StationLayoutGeometry geom = StationLayoutSolver.solveSmelting(VP_W, VP_H, kind, catalogOpen, 4);
                assertEquals(3, geom.stationSlotRects().size());
                assertEquals(catalogOpen, geom.base().showLeftWing());
                assertFalse(rectsOverlap(geom.stationSlot(0), geom.stationSlot(1)));
                assertFalse(rectsOverlap(geom.stationSlot(0), geom.stationSlot(2)));
                SideCatalogState cat = catalogOpen
                    ? new SideCatalogState(
                        "vanilla_recipe_book", "Recipe Book", IconId.BOOK_OPEN, true, false,
                        "", "Search...", true, true, "Craftable", "Showing Craftable",
                        0, 2, false, true, List.of(), List.of(), null
                    )
                    : SideCatalogState.HIDDEN;
                renderAllThemes(new ContainerChromeState(
                    kind, kind.name(), IconId.FLAME, geom.base(),
                    true, catalogOpen, true, ContainerChromeState.PlayerTelemetry.EMPTY,
                    List.of(
                        new ContainerSlotModel(0, geom.stationSlot(0), ContainerSlotModel.SlotKind.INGREDIENT, true, true, true, false, false, false, false, false, ""),
                        new ContainerSlotModel(1, geom.stationSlot(1), ContainerSlotModel.SlotKind.FUEL, true, true, true, false, false, false, false, false, ""),
                        new ContainerSlotModel(2, geom.stationSlot(2), ContainerSlotModel.SlotKind.OUTPUT_LARGE, true, true, true, true, false, false, false, false, "")
                    ),
                    cat, List.of(), geom.stationSlot(2).x() + 10f, geom.stationSlot(2).y() + 10f,
                    ContainerStationState.of(geom, new ContainerStationModel.Smelting(true, 0.72f, 0.45f, true, "Iron Ingot", 4, "Smelting"))
                ), kind.name() + (catalogOpen ? "_Catalog" : ""));
            }
        }

        StationLayoutGeometry brew = StationLayoutSolver.solveBrewing(VP_W, VP_H);
        assertEquals(5, brew.stationSlotRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.BREWING_STAND, "Brewing Stand", IconId.POTION, brew.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(brew, new ContainerStationModel.Brewing(16, 20, 220, 400, true, "Brewing · 45%"))
        ), "BrewingStand");
    }

    @Test
    void batch4AnvilSmithingEnchantingAndGrindstoneRenderCleanlyAcrossThemes() {
        StationLayoutGeometry anvil = StationLayoutSolver.solveAnvil(VP_W, VP_H);
        assertEquals(3, anvil.stationSlotRects().size());
        assertFalse(anvil.primaryWidgetRect().isEmpty());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.ANVIL, "Repair & Name", IconId.WRENCH, anvil.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            new ContainerStationState(
                anvil,
                new ContainerStationModel.Anvil(true, true, false, 7, false, true, "Enchantment Cost: 7", "Excalibur"),
                true, true, "Excalibur", "Item name...", 50, "Cost: 7"
            )
        ), "Anvil");

        StationLayoutGeometry smith = StationLayoutSolver.solveSmithing(VP_W, VP_H);
        assertEquals(4, smith.stationSlotRects().size());
        assertTrue(smith.base().showLeftWing());
        assertFalse(smith.previewStageRect().isEmpty());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.SMITHING, "Upgrade Gear", IconId.SHIELD, smith.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(smith, new ContainerStationModel.Smithing(false, true, "Netherite Chestplate", "Ready"))
        ), "Smithing");

        StationLayoutGeometry ench = StationLayoutSolver.solveEnchanting(VP_W, VP_H);
        assertEquals(2, ench.stationSlotRects().size());
        assertEquals(3, ench.interactiveRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.ENCHANTING, "Enchant", IconId.SPARKLE, ench.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(),
            ench.interactive(1).x() + 10f, ench.interactive(1).y() + 10f,
            ContainerStationState.of(ench, new ContainerStationModel.Enchanting(
                12, 30, false,
                List.of(
                    new ContainerStationModel.EnchantOffer(0, 7, 1, "Unbreaking II ...?", "elder scroll", true, true, false),
                    new ContainerStationModel.EnchantOffer(1, 16, 2, "Efficiency III ...?", "water elemental", true, true, true),
                    new ContainerStationModel.EnchantOffer(2, 30, 3, "Fortune III ...?", "twist sphere", true, true, false)
                )
            ))
        ), "Enchanting");

        StationLayoutGeometry grind = StationLayoutSolver.solveGrindstone(VP_W, VP_H);
        assertEquals(3, grind.stationSlotRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.GRINDSTONE, "Repair & Disenchant", IconId.WRENCH, grind.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(grind, new ContainerStationModel.Grindstone(false, true, "Diamond Sword", "Ready"))
        ), "Grindstone");
    }

    @Test
    void batch5SpecialtyWorkstationsRenderCleanlyAcrossThemes() {
        StationLayoutGeometry sc = StationLayoutSolver.solveStonecutter(VP_W, VP_H, true, 0.35f);
        assertEquals(20, sc.interactiveRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.STONECUTTER, "Stonecutter", IconId.TOOLBOX, sc.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(),
            sc.interactive(2).x() + 10f, sc.interactive(2).y() + 10f,
            ContainerStationState.of(sc, new ContainerStationModel.Stonecutter(28, 2, 0, 20, 2, true, 0.35f, true, "Stone Bricks"))
        ), "Stonecutter");

        StationLayoutGeometry loom = StationLayoutSolver.solveLoom(VP_W, VP_H, true, 0.25f);
        assertEquals(12, loom.interactiveRects().size());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.LOOM, "Loom", IconId.LAYOUT, loom.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(loom, new ContainerStationModel.Loom(38, 1, 0, 12, 1, true, false, true, true, true, 0.25f, "Banner"))
        ), "Loom");

        StationLayoutGeometry carto = StationLayoutSolver.solveCartography(VP_W, VP_H);
        assertFalse(carto.previewStageRect().isEmpty());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.CARTOGRAPHY, "Cartography Table", IconId.COMPASS, carto.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(carto, new ContainerStationModel.Cartography(
                ContainerStationModel.Cartography.MapMode.ZOOM, true, true, "1:1 → 1:2", "Zoom Out", "Map"
            ))
        ), "Cartography");

        StationLayoutGeometry beacon = StationLayoutSolver.solveBeacon(VP_W, VP_H);
        assertEquals(5, beacon.interactiveRects().size());
        assertEquals(2, beacon.secondaryInteractiveRects().size());
        assertTrue(
            beacon.confirmButtonRect().x() - beacon.stationSlot(0).right() >= 10f,
            "Beacon tribute slot must keep clear horizontal separation from Confirm button"
        );
        renderAllThemes(new ContainerChromeState(
            ContainerKind.BEACON, "Beacon", IconId.SPARKLE, beacon.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(beacon, new ContainerStationModel.Beacon(
                4, true, true, true, false,
                List.of(
                    new ContainerStationModel.BeaconEffectButton(0, 1, "Speed", true, true, false),
                    new ContainerStationModel.BeaconEffectButton(1, 1, "Haste", true, false, false),
                    new ContainerStationModel.BeaconEffectButton(2, 2, "Resistance", true, false, false),
                    new ContainerStationModel.BeaconEffectButton(3, 2, "Jump Boost", true, false, false),
                    new ContainerStationModel.BeaconEffectButton(4, 3, "Strength", true, false, false)
                ),
                List.of(
                    new ContainerStationModel.BeaconEffectButton(0, 4, "Regeneration", true, true, false),
                    new ContainerStationModel.BeaconEffectButton(1, 4, "Speed II", true, false, false)
                )
            ))
        ), "Beacon");
    }

    @Test
    void batch6MerchantMountsAndCreativeStudioAlignAndRenderCleanlyAcrossThemes() {
        // 1. Merchant (Villager Trading with discount & out-of-stock offer)
        StationLayoutGeometry merchant = StationLayoutSolver.solveMerchant(VP_W, VP_H, true, 0.35f);
        assertEquals(3, merchant.stationSlotRects().size());
        assertEquals(7, merchant.interactiveRects().size());
        assertTrue(merchant.base().showLeftWing());
        assertFalse(rectsOverlap(merchant.base().leftWingRect(), merchant.base().workstationCardRect()));
        assertFalse(rectsOverlap(merchant.stationSlot(0), merchant.stationSlot(1)));
        assertFalse(rectsOverlap(merchant.stationSlot(1), merchant.arrowRect()));
        assertFalse(rectsOverlap(merchant.arrowRect(), merchant.stationSlot(2)));
        renderAllThemes(new ContainerChromeState(
            ContainerKind.MERCHANT, "Librarian - Master", IconId.PEOPLE, merchant.base(),
            false, false, true, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(),
            merchant.interactive(1).x() + 12f, merchant.interactive(1).y() + 12f,
            ContainerStationState.withHeaderMeta(
                merchant,
                new ContainerStationModel.Merchant(
                    3, true, 0.62f, 0.14f, "Journeyman", 10, 0, 1, 1, true, 0.35f, false, true, "Enchanted Book",
                    List.of(
                        new ContainerStationModel.MerchantOfferRow(0, false, false, false, false, true, "26", "14"),
                        new ContainerStationModel.MerchantOfferRow(1, true, true, false, true, false, "", ""),
                        new ContainerStationModel.MerchantOfferRow(2, false, false, true, false, false, "", "")
                    )
                ),
                "10 Trade Ledger"
            )
        ), "Merchant");

        // 2. Horse (chestless + 5-col chested donkey/mule) & Nautilus
        for (int cols : new int[] {0, 5}) {
            StationLayoutGeometry horse = StationLayoutSolver.solveMount(VP_W, VP_H, ContainerKind.HORSE, true, cols == 0, cols);
            assertEquals(2 + cols * 3, horse.stationSlotRects().size());
            assertFalse(horse.previewStageRect().isEmpty());
            assertFalse(rectsOverlap(horse.base().leftWingRect(), horse.base().workstationCardRect()));
            renderAllThemes(new ContainerChromeState(
                ContainerKind.HORSE, cols > 0 ? "Donkey" : "Horse", IconId.SHIELD, horse.base(),
                false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
                List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
                ContainerStationState.of(horse, new ContainerStationModel.Mount(
                    false, true, cols == 0, true, cols == 0, true, cols, cols > 0 ? 4 : 0, cols * 3,
                    24, 24, cols == 0 ? 11 : 0, "Speed", "11.4 m/s", "Jump", "4.2 m"
                ))
            ), "Horse_cols" + cols);
        }

        StationLayoutGeometry nautilus = StationLayoutSolver.solveMount(VP_W, VP_H, ContainerKind.NAUTILUS, true, true, 0);
        assertEquals(2, nautilus.stationSlotRects().size());
        assertFalse(nautilus.previewStageRect().isEmpty());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.NAUTILUS, "Nautilus", IconId.WATER_DROP, nautilus.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            ContainerStationState.of(nautilus, new ContainerStationModel.Mount(
                true, true, true, true, true, true, 0, 0, 0,
                20, 20, 8, "Speed", "8.2 m/s", "Armor", "8"
            ))
        ), "Nautilus");

        // 3. Creative Studio (Category, Search with IME input, and Survival Inventory with 0.0px column alignment)
        List<ContainerStationModel.CreativeTabEntry> tabs = List.of(
            new ContainerStationModel.CreativeTabEntry(0, "Search Items", ContainerStationModel.Creative.CreativeTabMode.SEARCH, false, false),
            new ContainerStationModel.CreativeTabEntry(1, "Survival Inventory", ContainerStationModel.Creative.CreativeTabMode.INVENTORY, false, false),
            new ContainerStationModel.CreativeTabEntry(2, "Saved Hotbars", ContainerStationModel.Creative.CreativeTabMode.HOTBAR, false, false),
            new ContainerStationModel.CreativeTabEntry(3, "Building Blocks", ContainerStationModel.Creative.CreativeTabMode.CATEGORY, true, true),
            new ContainerStationModel.CreativeTabEntry(4, "Redstone Blocks", ContainerStationModel.Creative.CreativeTabMode.CATEGORY, false, false)
        );
        StationLayoutGeometry creativeCat = StationLayoutSolver.solveCreative(VP_W, VP_H, 14, 3, false, false, true, 0.25f);
        assertEquals(45, creativeCat.stationSlotRects().size());
        assertEquals(9, creativeCat.base().hotbarSlotRects().size());
        assertEquals(14, creativeCat.interactiveRects().size());
        assertTrue(creativeCat.base().studioBounds().bottom() <= VP_H + 0.5f);
        for (int c = 0; c < 9; c++) {
            assertEquals(
                creativeCat.stationSlot(c).x(),
                creativeCat.base().hotbarSlotRects().get(c).x(),
                0.01f,
                "Creative catalog column " + c + " must align 0.0px with Quickbar"
            );
        }
        renderAllThemes(new ContainerChromeState(
            ContainerKind.CREATIVE, "Building Blocks", IconId.SPARKLE, creativeCat.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(),
            creativeCat.interactive(3).x() + 10f, creativeCat.interactive(3).y() + 10f,
            ContainerStationState.withHeaderMeta(
                creativeCat,
                new ContainerStationModel.Creative(
                    ContainerStationModel.Creative.CreativeTabMode.CATEGORY,
                    "Building Blocks", 3, 3, 210, 3, true, 0.25f, false, "210 items", tabs
                ),
                "210 items"
            )
        ), "CreativeCategory");

        StationLayoutGeometry creativeSearch = StationLayoutSolver.solveCreative(VP_W, VP_H, 14, 3, false, true, true, 0.0f);
        assertFalse(creativeSearch.primaryWidgetRect().isEmpty());
        renderAllThemes(new ContainerChromeState(
            ContainerKind.CREATIVE, "Search Items", IconId.SEARCH, creativeSearch.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(), 0f, 0f,
            new ContainerStationState(
                creativeSearch,
                new ContainerStationModel.Creative(
                    ContainerStationModel.Creative.CreativeTabMode.SEARCH,
                    "Search Items", 0, -1, 18, 3, false, 0f, false, "18 items", tabs
                ),
                true, true, "石砖", "Search items or #tags...", 50, "18 items"
            )
        ), "CreativeSearch");

        StationLayoutGeometry creativeInv = StationLayoutSolver.solveCreative(VP_W, VP_H, 14, 3, true, false, false, 0.0f);
        assertEquals(32, creativeInv.stationSlotRects().size());
        assertFalse(creativeInv.previewStageRect().isEmpty());
        assertFalse(creativeInv.destroySlotRect().isEmpty());
        for (int c = 0; c < 9; c++) {
            assertEquals(
                creativeInv.stationSlot(5 + c).x(),
                creativeInv.base().hotbarSlotRects().get(c).x(),
                0.01f,
                "Creative Survival Backpack column " + c + " must align 0.0px with Quickbar"
            );
        }
        renderAllThemes(new ContainerChromeState(
            ContainerKind.CREATIVE, "Survival Inventory", IconId.BACKPACK, creativeInv.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(),
            creativeInv.destroySlotRect().x() + 10f, creativeInv.destroySlotRect().y() + 10f,
            ContainerStationState.withHeaderMeta(
                creativeInv,
                new ContainerStationModel.Creative(
                    ContainerStationModel.Creative.CreativeTabMode.INVENTORY,
                    "Survival Inventory", 1, -1, 36, 3, false, 0f, true, "12 / 27", tabs
                ),
                "12 / 27"
            )
        ), "CreativeInventory");

        // Multi-modpack stress test: 50 creative tabs on 1280x673 (4K maximized @ guiScale 6) + JEI right dock
        List<ContainerStationModel.CreativeTabEntry> moddedTabs = new ArrayList<>(50);
        moddedTabs.add(new ContainerStationModel.CreativeTabEntry(0, "Search", ContainerStationModel.Creative.CreativeTabMode.SEARCH, false, false));
        moddedTabs.add(new ContainerStationModel.CreativeTabEntry(1, "Survival Inventory", ContainerStationModel.Creative.CreativeTabMode.INVENTORY, false, false));
        moddedTabs.add(new ContainerStationModel.CreativeTabEntry(2, "Saved Hotbars", ContainerStationModel.Creative.CreativeTabMode.HOTBAR, false, false));
        for (int i = 3; i < 50; i++) {
            moddedTabs.add(new ContainerStationModel.CreativeTabEntry(
                i, "Mod Tab " + i, ContainerStationModel.Creative.CreativeTabMode.CATEGORY, i == 3, false
            ));
        }
        StationLayoutGeometry moddedGeom = StationLayoutSolver.solveCreative(
            1280f, 673f, 50, 3, false, false, true, 0.0f, 0.5f, 256f
        );
        assertEquals(50, moddedGeom.interactiveRects().size());
        assertFalse(moddedGeom.secondaryScrollViewportRect().isEmpty(), "50 tabs must define a clipped category viewport");
        assertFalse(moddedGeom.secondaryScrollTrackRect().isEmpty(), "50 tabs must expose a category rail scrollbar");
        assertTrue(StationLayoutSolver.computeCreativeMaxTabScroll(moddedGeom, 50, 3) > 0f);
        assertTrue(
            moddedGeom.base().studioBounds().right() <= 1280f - 256f + 1f,
            "Creative studio must stay clear of active JEI right dock: " + moddedGeom.base().studioBounds()
        );
        for (int i = 0; i < 50; i++) {
            assertTrue(
                moddedGeom.interactive(i).height() >= 34f,
                "Tab row " + i + " must remain >= 34 logical px tall so 32px icons never overlap: " + moddedGeom.interactive(i)
            );
        }
        for (int i = 4; i < 50; i++) {
            assertTrue(
                moddedGeom.interactive(i).y() >= moddedGeom.interactive(i - 1).bottom() + 1f,
                "Adjacent category tab rows must never overlap vertically at index " + i
            );
        }
        renderAllThemes(new ContainerChromeState(
            ContainerKind.CREATIVE, "Mod Tab 3", IconId.SPARKLE, moddedGeom.base(),
            false, false, false, ContainerChromeState.PlayerTelemetry.EMPTY,
            List.of(), SideCatalogState.HIDDEN, List.of(),
            0f, 0f,
            ContainerStationState.withHeaderMeta(
                moddedGeom,
                new ContainerStationModel.Creative(
                    ContainerStationModel.Creative.CreativeTabMode.CATEGORY,
                    "Mod Tab 3", 3, -1, 475, 3, true, 0.0f, false, "475 items", moddedTabs, true, 0.5f
                ),
                "475 items"
            )
        ), "CreativeMultiMod50");
    }
}
