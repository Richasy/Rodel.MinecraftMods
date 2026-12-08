package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.UiPopTransform;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.container.ContainerChromeState;
import io.github.richasy.rodel.ui.screens.container.ContainerFramingMode;
import io.github.richasy.rodel.ui.screens.container.ContainerKind;
import io.github.richasy.rodel.ui.screens.container.ContainerScreenView;
import io.github.richasy.rodel.ui.screens.container.ContainerSlotModel;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import io.github.richasy.rodel.ui.screens.container.StationLayoutGeometry;
import io.github.richasy.rodel.ui.screens.container.StationLayoutSolver;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies Rodel's right-anchored immersive container framing ({@link ContainerFramingMode#IMMERSIVE_RIGHT}),
 * compact right-docked Equipment Rail (zero duplicate 2D paper doll), workstation right-shift
 * alignment, directional focus veil, strict 0px sharp corners, and compositor pop-in without Taffy
 * layout churn.
 */
final class ImmersiveContainerFramingTest {
    private static final float VP_W = 1280f;
    private static final float VP_H = 720f;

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
    void survivalInventoryImmersiveRightUsesCompactEquipmentRailWithZeroPaperDollAndZeroRecipeJump() {
        SpatialContainerLayout immersive = SpatialContainerLayout.solve(
            VP_W,
            VP_H,
            ContainerKind.SURVIVAL_INVENTORY,
            false,
            5,
            false,
            ContainerFramingMode.IMMERSIVE_RIGHT
        );
        SpatialContainerLayout immersiveRecipes = SpatialContainerLayout.solve(
            VP_W,
            VP_H,
            ContainerKind.SURVIVAL_INVENTORY,
            true,
            5,
            false,
            ContainerFramingMode.IMMERSIVE_RIGHT
        );
        SpatialContainerLayout centered = SpatialContainerLayout.solve(
            VP_W,
            VP_H,
            ContainerKind.SURVIVAL_INVENTORY,
            false,
            5,
            false,
            ContainerFramingMode.CENTERED
        );

        assertEquals(ContainerFramingMode.IMMERSIVE_RIGHT, immersive.framingMode());
        assertTrue(immersive.compactEquipmentRail(), "Immersive Survival Inventory must use compact Equipment Rail");
        assertTrue(immersive.characterStageRect().isEmpty(), "Immersive Survival Inventory must hide duplicate 2D paper doll");
        assertFalse(centered.compactEquipmentRail(), "Centered/degraded fallback must restore full 2D paper doll wing");
        assertFalse(centered.characterStageRect().isEmpty());

        // Left showcase third stays clear for the live 3D crouched character.
        assertTrue(
            immersive.studioBounds().x() >= VP_W * 0.34f,
            "Right-anchored studio should leave left showcase third clear; got x=" + immersive.studioBounds().x()
        );
        assertTrue(
            immersive.studioBounds().right() <= VP_W - 12f,
            "Right-anchored studio must remain cleanly inside viewport"
        );

        // Compact Equipment Rail docks cleanly to the right of the Backpack card.
        // Compact Equipment Rail flanks the 3D character immediately left of the right-anchored
        // Backpack column so toggling Recipe Book keeps Backpack/Quickbar at zero horizontal jump.
        assertTrue(immersive.leftWingRect().right() < immersive.backpackCardRect().x());
        assertTrue(immersive.leftWingRect().x() >= VP_W * 0.34f);
        assertTrue(immersive.leftWingRect().width() <= 104f, "Compact equipment rail should remain slim");
        assertEquals(4, immersive.armorSlotRects().size());
        assertFalse(immersive.offhandSlotRect().isEmpty());
        assertFalse(immersive.vitalsStripRect().isEmpty());
        assertFalse(rectsOverlap(immersive.backpackCardRect(), immersive.leftWingRect()));
        assertFalse(rectsOverlap(immersive.workstationCardRect(), immersive.leftWingRect()));
        for (Rect armor : immersive.armorSlotRects()) {
            assertTrue(armor.x() >= immersive.leftWingRect().x() && armor.right() <= immersive.leftWingRect().right());
            assertFalse(rectsOverlap(armor, immersive.offhandSlotRect()));
            assertFalse(rectsOverlap(armor, immersive.vitalsStripRect()));
        }

        // Opening Recipe Book switches from Equipment Rail without jumping main inventory slots.
        assertFalse(immersiveRecipes.compactEquipmentRail());
        assertTrue(immersiveRecipes.showLeftWing() && immersiveRecipes.showRightWing());
        assertEquals(immersive.backpackCardRect(), immersiveRecipes.backpackCardRect());
        assertEquals(immersive.quickbarCardRect(), immersiveRecipes.quickbarCardRect());
        assertEquals(immersive.workstationCardRect(), immersiveRecipes.workstationCardRect());
        assertFalse(rectsOverlap(immersiveRecipes.leftWingRect(), immersiveRecipes.backpackCardRect()));
    }

    @Test
    void narrowViewportSafelyFallsBackToCenteredFraming() {
        SpatialContainerLayout narrow = SpatialContainerLayout.solve(
            700f,
            480f,
            ContainerKind.SURVIVAL_INVENTORY,
            false,
            5,
            false,
            ContainerFramingMode.IMMERSIVE_RIGHT
        );
        assertEquals(ContainerFramingMode.CENTERED, narrow.framingMode());
        assertFalse(narrow.compactEquipmentRail());
        assertFalse(narrow.characterStageRect().isEmpty());
    }

    @Test
    void workstationAndStorageGeometriesShiftRightPreservingInternalSpacing() {
        List<StationLayoutGeometry> centeredList = List.of(
            StationLayoutSolver.solveSmelting(VP_W, VP_H, ContainerKind.FURNACE, false, 3),
            StationLayoutSolver.solveStorageGrid(VP_W, VP_H, ContainerKind.CHEST, 3),
            StationLayoutSolver.solveAnvil(VP_W, VP_H),
            StationLayoutSolver.solveEnchanting(VP_W, VP_H),
            StationLayoutSolver.solveBeacon(VP_W, VP_H)
        );
        for (StationLayoutGeometry centered : centeredList) {
            StationLayoutGeometry right = centered.withFraming(ContainerFramingMode.IMMERSIVE_RIGHT);
            assertEquals(ContainerFramingMode.IMMERSIVE_RIGHT, right.base().framingMode());
            float dx = right.base().studioBounds().x() - centered.base().studioBounds().x();
            assertTrue(dx > 40f, "Expected positive right-shift for immersive workstation/container framing");
            assertTrue(right.base().studioBounds().right() <= VP_W - 12f);
            assertEquals(
                centered.stationSlot(0).x() + dx,
                right.stationSlot(0).x(),
                0.01f,
                "Station slot 0 must translate by exact studio delta"
            );
            assertEquals(
                centered.base().backpackSlotRects().get(0).x() + dx,
                right.base().backpackSlotRects().get(0).x(),
                0.01f
            );
        }

        // Opening Furnace Recipe Book in IMMERSIVE_RIGHT keeps Backpack/Quickbar at zero jump.
        StationLayoutGeometry furnaceClosed = StationLayoutSolver
            .solveSmelting(VP_W, VP_H, ContainerKind.FURNACE, false, 3)
            .withFraming(ContainerFramingMode.IMMERSIVE_RIGHT);
        StationLayoutGeometry furnaceRecipes = StationLayoutSolver
            .solveSmelting(VP_W, VP_H, ContainerKind.FURNACE, true, 3)
            .withFraming(ContainerFramingMode.IMMERSIVE_RIGHT);
        assertEquals(ContainerFramingMode.IMMERSIVE_RIGHT, furnaceRecipes.base().framingMode());
        assertEquals(
            furnaceClosed.base().backpackCardRect(),
            furnaceRecipes.base().backpackCardRect(),
            "Toggling Furnace Recipe Book in IMMERSIVE_RIGHT must keep Backpack column at 0px jump"
        );
    }

    @Test
    void immersiveViewEmitsDirectionalVeilZeroCornerRadiusAndZeroTaffyChurnDuringPopIn() {
        SpatialContainerLayout layout = SpatialContainerLayout.solve(
            VP_W,
            VP_H,
            ContainerKind.SURVIVAL_INVENTORY,
            false,
            5,
            false,
            ContainerFramingMode.IMMERSIVE_RIGHT
        );
        List<ContainerSlotModel> slots = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            slots.add(new ContainerSlotModel(
                5 + i,
                layout.armorSlotRects().get(i),
                ContainerSlotModel.SlotKind.ARMOR_HELMET,
                true,
                true,
                i < 2,
                false,
                false,
                false,
                false,
                true,
                ""
            ));
        }
        slots.add(new ContainerSlotModel(
            45,
            layout.offhandSlotRect(),
            ContainerSlotModel.SlotKind.OFFHAND_SHIELD,
            true,
            true,
            true,
            false,
            false,
            false,
            false,
            false,
            ""
        ));
        ContainerChromeState state = new ContainerChromeState(
            ContainerKind.SURVIVAL_INVENTORY,
            "Inventory",
            IconId.BACKPACK,
            layout,
            true,
            false,
            false,
            new ContainerChromeState.PlayerTelemetry("Player0", 20, 20, 14, 20, 12, 8, 27, 0, "", 0),
            slots,
            SideCatalogState.HIDDEN,
            List.of(),
            layout.offhandSlotRect().x() + 10f,
            layout.offhandSlotRect().y() + 10f
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            ContainerScreenView view = new ContainerScreenView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);

            view.update(state, ContainerStrings.ENGLISH_DEFAULT);
            view.setPopTransform(new UiPopTransform(16f, 4f, 0.97f, 900f, 360f, 0.72f), 0.75f);
            RecordingCanvas popCanvas = new RecordingCanvas();
            ui.render(popCanvas, VP_W, VP_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            long layoutsAfterFirst = ui.layoutCount();

            // Advancing pop-in to settled identity must trigger 0 extra Taffy layouts!
            view.setPopTransform(UiPopTransform.IDENTITY, 1.0f);
            RecordingCanvas settledCanvas = new RecordingCanvas();
            ui.render(settledCanvas, VP_W, VP_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertEquals(layoutsAfterFirst, ui.layoutCount(), "Pop-in updates must trigger 0 Taffy layout passes");

            // Directional focus veil uses ShadeGradient in non-HC themes and sharp 0px corners everywhere.
            long gradientCount = settledCanvas.commands().stream()
                .filter(DrawCommand.ShadeGradient.class::isInstance)
                .count();
            if (theme.isHighContrast()) {
                assertEquals(0L, settledCanvas.commands().stream().filter(DrawCommand.LocalBlur.class::isInstance).count());
                assertEquals(0L, settledCanvas.commands().stream().filter(DrawCommand.Reveal.class::isInstance).count());
            } else {
                assertTrue(gradientCount >= 1L, "Immersive right framing should emit directional ShadeGradient focus veil");
            }

            // Pop frame emitted a scaled PushTransform for studioLayer while keeping sharp 0px corners.
            assertTrue(
                popCanvas.commands().stream()
                    .filter(DrawCommand.PushTransform.class::isInstance)
                    .map(DrawCommand.PushTransform.class::cast)
                    .anyMatch(p -> Math.abs(p.scale() - 0.97f) < 1e-3f && Math.abs(p.offsetX() - 16f) < 1e-3f),
                "Pop-in frame must apply compositor PushTransform onto studioLayer"
            );
            for (DrawCommand cmd : settledCanvas.commands()) {
                if (cmd instanceof DrawCommand.Surface s) {
                    assertEquals(0f, s.cornerRadius(), 1e-4f);
                } else if (cmd instanceof DrawCommand.Shadow s) {
                    assertEquals(0f, s.cornerRadius(), 1e-4f);
                } else if (cmd instanceof DrawCommand.Acrylic a) {
                    assertEquals(0f, a.cornerRadius(), 1e-4f);
                } else if (cmd instanceof DrawCommand.Reveal r) {
                    assertEquals(0f, r.cornerRadius(), 1e-4f);
                }
            }
        }
    }
}
