package io.github.richasy.rodel.worldmap.ui;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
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
 * Pure-Java behavioral, layout, camera interaction, and sharp-corner verification for the
 * real-time 3D miniature World Map POC screen.
 */
final class WorldMapScreenTest {
    private static final Pattern NON_ZERO_CORNER_RADIUS = Pattern.compile("\\.cornerRadius\\(\\s*[1-9]");

    private static void assertAllDrawCommandsSharpCorners(RecordingCanvas canvas, String context) {
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, context + " emitted rounded Surface: " + s);
            } else if (cmd instanceof DrawCommand.Shadow s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, context + " emitted rounded Shadow: " + s);
            } else if (cmd instanceof DrawCommand.Acrylic a) {
                assertEquals(0f, a.cornerRadius(), 1e-4f, context + " emitted rounded Acrylic: " + a);
            } else if (cmd instanceof DrawCommand.Reveal r) {
                assertEquals(0f, r.cornerRadius(), 1e-4f, context + " emitted rounded Reveal: " + r);
            }
        }
    }

    private static void clickCenter(UiRoot ui, UiNode<?> node) {
        assertNotNull(node, "Target node must not be null");
        Rect b = node.transformedBounds();
        assertFalse(b.isEmpty(), "Expected non-empty bounds for node " + node.id());
        float cx = b.x() + b.width() * 0.5f;
        float cy = b.y() + b.height() * 0.5f;
        ui.pointerMoved(cx, cy);
        ui.pointerDown(cx, cy, 0);
        ui.pointerUp(cx, cy, 0);
    }

    private static WorldMapState newTestState(
        List<WorldMapState.WaypointEntry> store,
        AtomicInteger tpCount,
        AtomicInteger hudToggleCount,
        AtomicBoolean closed
    ) {
        WorldMapState.Actions actions = new WorldMapState.Actions() {
            @Override
            public void onAddWaypoint(String name, int x, int y, int z) {
                store.add(new WorldMapState.WaypointEntry(
                    "wp-" + (store.size() + 1),
                    name.isBlank() ? "Pin " + (store.size() + 1) : name,
                    x, y, z,
                    0xD6A852,
                    true
                ));
            }

            @Override
            public void onDeleteWaypoint(String id) {
                store.removeIf(w -> w.id().equals(id));
            }

            @Override
            public void onToggleWaypointVisibility(String id) {
                for (int i = 0; i < store.size(); i++) {
                    WorldMapState.WaypointEntry w = store.get(i);
                    if (w.id().equals(id)) {
                        store.set(i, new WorldMapState.WaypointEntry(
                            w.id(), w.name(), w.x(), w.y(), w.z(), w.colorRgb(), !w.visible()
                        ));
                    }
                }
            }

            @Override
            public void onTeleportTo(int x, int y, int z) {
                tpCount.incrementAndGet();
            }

            @Override
            public void onToggleMinimapHud() {
                hudToggleCount.incrementAndGet();
            }

            @Override
            public void onClose() {
                closed.set(true);
            }
        };
        WorldMapState state = new WorldMapState(WorldMapState.Strings.englishDefaults(), actions);
        state.updateLiveTelemetry(
            128.5, 72.0, -44.25, 35f,
            "Overworld",
            WorldMapState.DimensionKind.OVERWORLD,
            "Meadow",
            84,
            "LOD0+1",
            "VULKAN",
            true,
            false,
            true
        );
        return state;
    }

    @Test
    void rendersSharpZeroCornerPrimitivesAcrossAllThemesAndModes() {
        List<WorldMapState.WaypointEntry> store = new ArrayList<>();
        store.add(new WorldMapState.WaypointEntry("wp-1", "Home Base", 120, 70, -40, 0xD6A852, true));
        store.add(new WorldMapState.WaypointEntry("wp-2", "Village Harbor", 220, 64, 18, 0x56A8D8, true));

        WorldMapState state = newTestState(store, new AtomicInteger(), new AtomicInteger(), new AtomicBoolean());
        state.setWaypoints(store);
        state.setProjectedPins(List.of(
            new WorldMapState.ProjectedPin("wp-1", "Home Base", 120, 70, -40, 0xD6A852, 0.45f, 0.42f, true, false),
            new WorldMapState.ProjectedPin("wp-2", "Village Harbor", 220, 64, 18, 0x56A8D8, 0.68f, 0.56f, true, false)
        ));

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = WorldMapView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            state.setLayerMode(WorldMapState.LayerMode.CUTAWAY);
            state.setDrainWater(true);
            state.setWaypointsDrawerOpen(true);

            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

            assertFalse(canvas.commands().isEmpty());
            assertAllDrawCommandsSharpCorners(canvas, "WorldMapView(" + theme.mode() + ")");
            boolean emittedViewportEffect = canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Custom ce
                    && WorldMapViewportNode.EFFECT_ID.equals(ce.effectId())
                    && ce.payload() instanceof WorldMapViewportNode.Payload p
                    && p.drainWater()
            );
            assertTrue(emittedViewportEffect, "Expected WorldMapViewportNode custom GPU effect command with drainWater=true");
            boolean emittedNauticalOrnament = canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Custom ce
                    && SurfaceOrnamentPayload.EFFECT_ID.equals(ce.effectId())
                    && ce.payload() instanceof SurfaceOrnamentPayload p
                    && p.motifId() == SurfaceOrnamentPayload.MOTIF_NAUTICAL_CHART
            );
            assertEquals(!theme.isHighContrast(), emittedNauticalOrnament,
                "Expected MOTIF_NAUTICAL_CHART ornament on non-HC themes and suppression in HC");
            state.setDrainWater(false);
        }
    }

    @Test
    void supportsCameraPresetsCutawaySliceKeyboardAndWaypointDrawerWorkflow() {
        List<WorldMapState.WaypointEntry> store = new ArrayList<>();
        AtomicInteger tpCount = new AtomicInteger();
        AtomicInteger hudToggle = new AtomicInteger();
        AtomicBoolean closed = new AtomicBoolean();
        WorldMapState state = newTestState(store, tpCount, hudToggle, closed);
        Box root = WorldMapView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);

        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        UiNode<?> viewport = ui.findById("worldmap-viewport");
        assertNotNull(viewport);
        assertFalse(ui.findById("worldmap-slice-rail").isVisible());
        assertFalse(ui.findById("worldmap-waypoints-drawer").isVisible());

        ui.focus(viewport);
        assertTrue(ui.keyDown(KeyCode.DIGIT_2, 0));
        assertEquals(WorldMapState.ViewMode.ISOMETRIC, state.viewMode().get());
        assertTrue(ui.keyDown(KeyCode.DIGIT_3, 0));
        assertEquals(WorldMapState.ViewMode.TOP_DOWN, state.viewMode().get());
        assertTrue(ui.keyDown(KeyCode.C, 0));
        assertEquals(WorldMapState.LayerMode.CUTAWAY, state.layerMode().get());
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("worldmap-slice-rail").isVisible());

        assertFalse(state.drainWater().get());
        assertTrue(ui.keyDown(KeyCode.V, 0));
        assertTrue(state.drainWater().get());
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        clickCenter(ui, ui.findById("worldmap-drain-water"));
        assertFalse(state.drainWater().get());
        ui.focus(viewport);

        double startX = state.focusX().get();
        double startZ = state.focusZ().get();
        assertTrue(ui.keyDown(KeyCode.D, 0));
        assertFalse(state.followPlayer().get());
        assertTrue(Math.abs(state.focusX().get() - startX) + Math.abs(state.focusZ().get() - startZ) > 0.1);
        assertTrue(ui.keyDown(KeyCode.SPACE, 0));
        assertTrue(state.followPlayer().get());
        assertEquals(state.playerX(), state.focusX().get(), 1e-4);

        clickCenter(ui, ui.findById("worldmap-waypoints-toggle"));
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("worldmap-waypoints-drawer").isVisible());

        TextInput wpInput = (TextInput) ui.findById("worldmap-wp-input");
        assertNotNull(wpInput);
        ui.focus(wpInput);
        for (char ch : "Outpost Alpha".toCharArray()) {
            ui.charTyped(ch);
        }
        clickCenter(ui, ui.findById("worldmap-wp-add-player"));
        assertEquals(1, store.size());
        assertEquals("Outpost Alpha", store.getFirst().name());
        state.setWaypoints(store);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        clickCenter(ui, ui.findById("worldmap-hud-toggle"));
        assertEquals(1, hudToggle.get());

        clickCenter(ui, ui.findById("worldmap-back"));
        assertTrue(closed.get());
    }

    @Test
    void sourceFilesHaveZeroNonZeroCornerRadiusCalls() throws Exception {
        Path dir = Path.of("src/main/java/io/github/richasy/rodel/worldmap/ui");
        assertTrue(Files.isDirectory(dir));
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> javaFiles = files.filter(p -> p.toString().endsWith(".java")).toList();
            assertFalse(javaFiles.isEmpty());
            for (Path file : javaFiles) {
                String content = Files.readString(file);
                assertFalse(
                    NON_ZERO_CORNER_RADIUS.matcher(content).find(),
                    "Found non-zero cornerRadius in " + file.getFileName()
                );
            }
        }
    }
}
