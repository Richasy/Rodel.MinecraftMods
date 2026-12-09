package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.AxisCoord;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.AxisTag;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.ChartSample;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.DebugCard;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.GroupId;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.HistogramChartData;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.HotkeyChip;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.LegendItem;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.LightmapCardData;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.MetricRow;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.PieSlice;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.ProfilerPieData;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.ReferenceLine;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState.ValueTone;
import io.github.richasy.rodel.ui.screens.hud.DebugHudView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudBatch4ViewsTest {
    private static final float VIEWPORT_W = 1280f;
    private static final float VIEWPORT_H = 720f;

    @Test
    void fullDebugOverlayRendersCardsChartsAnchorsAndZeroExtraLayoutsOnTick() {
        DebugHudView view = new DebugHudView();
        UiRoot ui = new UiRoot(view.root());

        DebugHudState fullState = sampleFullState("144 fps", 0.42f);
        assertTrue(view.update(fullState));

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, "FullF3/" + theme.mode());

            assertTrue(hasText(canvas, "RUNTIME"));
            assertTrue(hasText(canvas, "SPATIAL"));
            assertTrue(hasText(canvas, "SYSTEM"));
            assertTrue(hasText(canvas, "TARGET"));
            assertTrue(hasText(canvas, "+4 more"));
            assertTrue(hasText(canvas, "FPS · Frame Time"));
            assertTrue(hasText(canvas, "TPS · Server Tick"));
            assertTrue(hasText(canvas, "42%"));

            Map<String, Rect> anchors = anchorBounds(canvas);
            Rect donutAnchor = anchors.get(DebugHudView.ANCHOR_PROFILER_DONUT);
            assertNotNull(donutAnchor, "Expected ANCHOR_PROFILER_DONUT when profiler pie is active");
            assertTrue(donutAnchor.width() > 80f && donutAnchor.height() > 80f);
        }

        // Dynamic bottom clearances are reported for Chat & Subtitles collision avoidance.
        assertTrue(view.estimatedBottomLeftChartHeightLogical() > 120f);
        assertTrue(view.estimatedBottomRightChartHeightLogical() > 280f);

        // Live telemetry tick with identical structure triggers 0 extra Taffy layouts.
        ui.setTheme(RodelThemes.DARK);
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long layoutsBeforeTick = ui.layoutCount();
        assertFalse(view.update(sampleFullState("141 fps", 0.46f)));
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(layoutsBeforeTick, ui.layoutCount(), "Live F3 sample tick must incur 0 extra Taffy layouts");

        // F3+4 Lightmap card emits exact ANCHOR_LIGHTMAP bounds and block/sky readout.
        DebugHudState lightmapState = new DebugHudState(
            true,
            true,
            18f,
            fullState.leftCards(),
            fullState.rightCards(),
            List.of(),
            fullState.hotkeyChips(),
            fullState.bottomLeftChart(),
            null,
            new LightmapCardData(7, 15),
            null,
            560f
        );
        assertTrue(view.update(lightmapState));
        RecordingCanvas lmCanvas = new RecordingCanvas();
        ui.render(lmCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(lmCanvas, "FullF3/Lightmap");
        Rect lmAnchor = anchorBounds(lmCanvas).get(DebugHudView.ANCHOR_LIGHTMAP);
        assertNotNull(lmAnchor, "Expected ANCHOR_LIGHTMAP when lightmap card is active");
        assertTrue(lmAnchor.width() > 80f && lmAnchor.height() > 80f);
        assertTrue(hasText(lmCanvas, "B:7 S:15"));
    }

    @Test
    void compactAlwaysOnMiniHudRendersTitlelessStripBelowTelemetryOffset() {
        DebugHudView view = new DebugHudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        DebugHudState compact = new DebugHudState(
            true,
            false,
            78f,
            List.of(),
            List.of(),
            List.of("144 fps · 6.9 ms", "XYZ: 128.4 / 72.0 / -41.2", "Biome: minecraft:meadow"),
            List.of(),
            null,
            null,
            null,
            null,
            560f
        );
        view.update(compact);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(canvas, "MiniHudCompact");

        assertTrue(hasText(canvas, "144 fps · 6.9 ms"));
        assertTrue(hasText(canvas, "XYZ: 128.4 / 72.0 / -41.2"));
        assertFalse(hasText(canvas, "RUNTIME"), "MiniHUD compact strip must stay title-less");
        assertEquals(0f, view.estimatedBottomLeftChartHeightLogical(), 0.01f);
        assertEquals(0f, view.estimatedBottomRightChartHeightLogical(), 0.01f);
    }

    @Test
    void emptyDebugStateEmitsZeroCommandsAndZeroClearance() {
        DebugHudView view = new DebugHudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);
        view.update(DebugHudState.EMPTY);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().isEmpty());
        assertEquals(0f, view.estimatedBottomLeftChartHeightLogical(), 0.01f);
        assertEquals(0f, view.estimatedBottomRightChartHeightLogical(), 0.01f);
    }

    private static DebugHudState sampleFullState(String fpsValue, float memRatio) {
        List<ChartSample> fpsSamples = new ArrayList<>();
        List<ChartSample> tpsSamples = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            float r = 0.22f + (i % 7) * 0.06f;
            ValueTone tone = r > 0.5f ? ValueTone.WARNING : ValueTone.NORMAL;
            fpsSamples.add(new ChartSample(r, tone, 0f, 0f, 0f, 0f));
            tpsSamples.add(new ChartSample(0.45f, ValueTone.NORMAL, 0.16f, 0.09f, 0.05f, 0.15f));
        }
        return new DebugHudState(
            true,
            true,
            18f,
            List.of(
                new DebugCard(
                    GroupId.RUNTIME,
                    "RUNTIME",
                    IconId.FLASH,
                    List.of(),
                    List.of(
                        new MetricRow("Version", "Minecraft 26.3 / fabric", ValueTone.NORMAL, null, false, -1f),
                        new MetricRow("FPS", fpsValue, ValueTone.NORMAL, null, false, -1f)
                    ),
                    0
                ),
                new DebugCard(
                    GroupId.SPATIAL,
                    "SPATIAL",
                    IconId.COMPASS,
                    List.of(
                        new AxisCoord(AxisTag.X, "X", "124.5"),
                        new AxisCoord(AxisTag.Y, "Y", "71.0"),
                        new AxisCoord(AxisTag.Z, "Z", "-88.2")
                    ),
                    List.of(
                        new MetricRow("Biome", "meadow", ValueTone.NORMAL, "minecraft:", false, -1f),
                        new MetricRow("Light", "15 (15 sky, 0 block)", ValueTone.NORMAL, null, true, -1f)
                    ),
                    0
                )
            ),
            List.of(
                new DebugCard(
                    GroupId.SYSTEM,
                    "SYSTEM",
                    IconId.DISPLAY,
                    List.of(),
                    List.of(
                        new MetricRow("Mem", "42% 1720/4096MB", ValueTone.NORMAL, null, false, memRatio),
                        new MetricRow("RenderPearl", "Vulkan 1.4", ValueTone.PRIMARY, null, false, -1f)
                    ),
                    0
                ),
                new DebugCard(
                    GroupId.TARGET,
                    "TARGET",
                    IconId.TARGET,
                    List.of(),
                    List.of(
                        new MetricRow("Block", "grass_block", ValueTone.NORMAL, "minecraft:", false, -1f),
                        new MetricRow("Tag", "dirt", ValueTone.MUTED, "#minecraft:", false, -1f)
                    ),
                    4
                )
            ),
            List.of(),
            List.of(
                new HotkeyChip("F3+1", "Profiler", IconId.STATS, true),
                new HotkeyChip("F3+2", "FPS/TPS", IconId.FLASH, true),
                new HotkeyChip("F3+3", "Net", IconId.WIFI, false),
                new HotkeyChip("F3+4", "Lightmap", IconId.THEME_LIGHT, true)
            ),
            new HistogramChartData(
                "FPS · Frame Time",
                IconId.FLASH,
                "6.2ms",
                "7.1ms",
                "11.8ms",
                fpsSamples,
                List.of(new ReferenceLine(0.5f, "60 FPS"), new ReferenceLine(1.0f, "30 FPS")),
                List.of(),
                false
            ),
            new HistogramChartData(
                "TPS · Server Tick",
                IconId.STATS,
                "4.1ms",
                "8.4ms",
                "16.2ms",
                tpsSamples,
                List.of(new ReferenceLine(0.8f, "50ms")),
                List.of(
                    new LegendItem("TICK", 0),
                    new LegendItem("TASKS", 1),
                    new LegendItem("OTHER", 2),
                    new LegendItem("IDLE", 3)
                ),
                true
            ),
            null,
            new ProfilerPieData(
                "root",
                "42%",
                List.of(
                    new PieSlice(1, "gameRenderer", 42.0f, 42.0f),
                    new PieSlice(2, "tick", 28.5f, 28.5f),
                    new PieSlice(3, "sound", 12.0f, 12.0f),
                    new PieSlice(4, "unspecified", 17.5f, 17.5f)
                )
            ),
            560f
        );
    }

    private static Map<String, Rect> anchorBounds(RecordingCanvas canvas) {
        Map<String, Rect> anchors = new HashMap<>();
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.AnchorMarker marker) {
                anchors.put(marker.anchorId(), marker.bounds());
            }
        }
        return anchors;
    }

    private static boolean hasText(RecordingCanvas canvas, String expected) {
        return canvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .anyMatch(t -> expected.equals(t.text()));
    }

    private static void assertSharpCorners(RecordingCanvas canvas, String context) {
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 0.001f, context + " Surface must use 0px sharp corners");
            } else if (cmd instanceof DrawCommand.Reveal r) {
                assertEquals(0f, r.cornerRadius(), 0.001f, context + " Reveal must use 0px sharp corners");
            } else if (cmd instanceof DrawCommand.Shadow sh) {
                assertEquals(0f, sh.cornerRadius(), 0.001f, context + " Shadow must use 0px sharp corners");
            } else if (cmd instanceof DrawCommand.Acrylic a) {
                assertEquals(0f, a.cornerRadius(), 0.001f, context + " Acrylic must use 0px sharp corners");
            }
        }
    }
}
