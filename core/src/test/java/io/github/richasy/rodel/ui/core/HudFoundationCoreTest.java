package io.github.richasy.rodel.ui.core;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AnchorSlot;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.LocalBlurPanel;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class HudFoundationCoreTest {

    @Test
    void localBlurPanelEmitsLocalBlurInDarkAndLightAndSolidSurfaceInHighContrast() {
        LocalBlurPanel panel = Ui.localBlurPanel()
            .id("hud-panel")
            .size(220f, 56f)
            .padding(8f)
            .children(Ui.label("Biome").id("biome-label"));
        UiRoot ui = new UiRoot(Ui.box().fillSize().padding(16f).children(panel));
        RecordingCanvas canvas = new RecordingCanvas();

        // Dark mode: emits LocalBlur with dark HUD tint, max opacity, and lightTheme == false.
        ui.setTheme(RodelThemes.DARK);
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        List<DrawCommand.LocalBlur> darkBlurs = canvas.commands().stream()
            .filter(DrawCommand.LocalBlur.class::isInstance)
            .map(DrawCommand.LocalBlur.class::cast)
            .toList();
        assertEquals(1, darkBlurs.size());
        DrawCommand.LocalBlur darkBlur = darkBlurs.getFirst();
        assertEquals(panel.bounds(), darkBlur.bounds());
        assertEquals(20f, darkBlur.featherPx(), 0.001f);
        assertEquals(1f, darkBlur.blurStrength(), 0.001f);
        assertEquals(RodelThemes.DARK.hud().blurTint(), darkBlur.tintColor());
        assertEquals(RodelThemes.DARK.hud().blurMaxTintOpacity(), darkBlur.maxTintOpacity(), 0.001f);
        assertFalse(darkBlur.lightTheme());
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "Biome".equals(t.text())
        ));

        // Light mode: emits LocalBlur with light porcelain tint and lightTheme == true.
        canvas.clear();
        ui.setTheme(RodelThemes.LIGHT);
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        DrawCommand.LocalBlur lightBlur = canvas.commands().stream()
            .filter(DrawCommand.LocalBlur.class::isInstance)
            .map(DrawCommand.LocalBlur.class::cast)
            .findFirst()
            .orElseThrow();
        assertEquals(RodelThemes.LIGHT.hud().blurTint(), lightBlur.tintColor());
        assertEquals(RodelThemes.LIGHT.hud().blurMaxTintOpacity(), lightBlur.maxTintOpacity(), 0.001f);
        assertTrue(lightBlur.lightTheme());

        // Custom feather/strength/tintOpacity and optional hairline border.
        panel.feather(14f).blurStrength(0.75f).tintOpacity(0.62f).borderWidth(1f);
        canvas.clear();
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        DrawCommand.LocalBlur customBlur = canvas.commands().stream()
            .filter(DrawCommand.LocalBlur.class::isInstance)
            .map(DrawCommand.LocalBlur.class::cast)
            .findFirst()
            .orElseThrow();
        assertEquals(14f, customBlur.featherPx(), 0.001f);
        assertEquals(0.75f, customBlur.blurStrength(), 0.001f);
        assertEquals(0.62f, customBlur.maxTintOpacity(), 0.001f);
        DrawCommand.Surface borderSurface = canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .findFirst()
            .orElseThrow();
        assertEquals(0f, borderSurface.cornerRadius(), 0.001f);
        assertEquals(1f, borderSurface.borderWidth(), 0.001f);

        // High-Contrast mode: solid Surface with 0f cornerRadius and zero LocalBlur.
        panel.borderWidth(0f);
        canvas.clear();
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.LocalBlur.class::isInstance));
        DrawCommand.Surface hcSurface = canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .findFirst()
            .orElseThrow();
        assertEquals(panel.bounds(), hcSurface.bounds());
        assertEquals(0f, hcSurface.cornerRadius(), 0.001f);
        assertEquals(RodelThemes.HIGH_CONTRAST.surface(), hcSurface.fillTop());
        assertEquals(RodelThemes.HIGH_CONTRAST.surface(), hcSurface.fillBottom());
        assertEquals(1f, hcSurface.borderWidth(), 0.001f);
        assertEquals(RodelThemes.HIGH_CONTRAST.edge(), hcSurface.borderColor());
        assertEquals(BevelStyle.FLAT, hcSurface.bevelStyle());
        assertEquals(0, hcSurface.bevelHighlight());
        assertEquals(0, hcSurface.bevelShadow());
        assertEquals(0, hcSurface.glintColor());

        // Disabling blur emits no LocalBlur or Surface while preserving children.
        panel.blurEnabled(false);
        canvas.clear();
        ui.setTheme(RodelThemes.DARK);
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.LocalBlur.class::isInstance));
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Surface.class::isInstance));
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "Biome".equals(t.text())
        ));
    }

    @Test
    void anchorSlotEmitsAnchorMarkerWithExactLayoutBounds() {
        AnchorSlot slot0 = Ui.anchorSlot("hotbar_slot_0").size(36f, 36f).children(
            Ui.dynamicLabel(() -> "1").size(16f, 16f)
        );
        AnchorSlot slot1 = Ui.anchorSlot("hotbar_slot_1").size(36f, 36f);
        Box hotbar = Ui.row().padding(12f).gap(4f).children(slot0, slot1);
        UiRoot ui = new UiRoot(Ui.box().fillSize().children(hotbar));
        RecordingCanvas canvas = new RecordingCanvas();

        ui.render(canvas, 640f, 360f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long initialLayouts = ui.layoutCount();

        List<DrawCommand.AnchorMarker> markers = canvas.commands().stream()
            .filter(DrawCommand.AnchorMarker.class::isInstance)
            .map(DrawCommand.AnchorMarker.class::cast)
            .toList();
        assertEquals(2, markers.size());
        assertEquals("hotbar_slot_0", markers.get(0).anchorId());
        assertEquals(slot0.bounds(), markers.get(0).bounds());
        assertEquals(12f, markers.get(0).bounds().x(), 0.01f);
        assertEquals(12f, markers.get(0).bounds().y(), 0.01f);
        assertEquals(36f, markers.get(0).bounds().width(), 0.01f);
        assertEquals(36f, markers.get(0).bounds().height(), 0.01f);

        assertEquals("hotbar_slot_1", markers.get(1).anchorId());
        assertEquals(slot1.bounds(), markers.get(1).bounds());
        assertEquals(52f, markers.get(1).bounds().x(), 0.01f);

        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "1".equals(t.text())
        ));

        // Updating anchorId marks visual dirty without invalidating layout.
        slot1.anchorId("offhand_slot");
        assertTrue(ui.isVisualDirty());
        assertFalse(ui.isLayoutDirty());
        canvas.clear();
        ui.layoutIfNeeded(640f, 360f, TextMeasurer.MONOSPACE_TEST);
        ui.paint(canvas);
        assertEquals(initialLayouts, ui.layoutCount());
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.AnchorMarker m && "offhand_slot".equals(m.anchorId())
        ));
    }

    @Test
    void dynamicLabelUpdatesThousandTimesWithZeroExtraTaffyLayouts() {
        AtomicReference<String> fpsRef = new AtomicReference<>("144 FPS");
        AtomicInteger dynamicColor = new AtomicInteger(RodelThemes.DARK.hud().xpFill());

        DynamicLabel coords = Ui.dynamicLabel("0, 64, 0")
            .sampleText("-99999, 320, -99999")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .textShadow(true);
        DynamicLabel fps = Ui.dynamicLabel(fpsRef::get)
            .size(96f, 18f)
            .color(dynamicColor::get)
            .align(DrawCommand.TextAlign.RIGHT)
            .ellipsis(false);

        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(16f).gap(4f).children(coords, fps));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();

        ui.layoutIfNeeded(1280f, 720f, TextMeasurer.MONOSPACE_TEST);
        ui.advance(0.016f);
        ui.paint(canvas);
        long baselineLayouts = ui.layoutCount();
        assertEquals(1L, baselineLayouts);
        assertFalse(ui.needsRedraw());

        for (int i = 1; i <= 1000; i++) {
            int z = -i;
            String nextCoords = i + ", 64, " + z;
            String nextFps = (60 + (i % 180)) + " FPS";
            coords.setDynamicText(nextCoords);
            fpsRef.set(nextFps);
            assertFalse(ui.isLayoutDirty(), "DynamicLabel updates must never dirty Taffy layout");
            assertTrue(ui.isVisualDirty(), "DynamicLabel updates must mark visual dirty");
            assertTrue(ui.needsRedraw());

            canvas.clear();
            ui.advance(0.016f);
            ui.layoutIfNeeded(1280f, 720f, TextMeasurer.MONOSPACE_TEST);
            ui.paint(canvas);
            assertFalse(ui.needsRedraw());

            List<DrawCommand.Text> texts = canvas.commands().stream()
                .filter(DrawCommand.Text.class::isInstance)
                .map(DrawCommand.Text.class::cast)
                .toList();
            assertEquals(3, texts.size());
            // Shadow command emitted 1px offset immediately before main text using theme.hud().textShadow().
            DrawCommand.Text shadow = texts.get(0);
            DrawCommand.Text main = texts.get(1);
            assertEquals(nextCoords, shadow.text());
            assertEquals(nextCoords, main.text());
            assertEquals(main.x() + 1f, shadow.x(), 0.001f);
            assertEquals(main.y() + 1f, shadow.y(), 0.001f);
            assertEquals(RodelThemes.DARK.hud().textShadow(), shadow.color());
            assertEquals(RodelThemes.DARK.ink(), main.color());

            DrawCommand.Text fpsCmd = texts.get(2);
            assertEquals(nextFps, fpsCmd.text());
            assertEquals(dynamicColor.get(), fpsCmd.color());
            assertEquals(DrawCommand.TextAlign.RIGHT, fpsCmd.align());
            assertFalse(fpsCmd.ellipsis());
        }

        assertEquals(0L, ui.layoutCount() - baselineLayouts, "1000 dynamic updates must trigger 0 extra Taffy layouts");
    }

    @Test
    void uiRootVisualDirtyAdvanceLayoutPaintAndRenderParity() {
        LocalBlurPanel panel = Ui.localBlurPanel().size(200f, 44f).children(
            Ui.dynamicLabel(() -> "HP 20/20").size(120f, 20f).textShadow(true)
        );
        UiRoot ui = new UiRoot(Ui.box().fillSize().padding(20f).children(panel));
        assertTrue(ui.isLayoutDirty());
        assertTrue(ui.isVisualDirty());
        assertTrue(ui.needsRedraw());

        RecordingCanvas canvas = new RecordingCanvas();
        ui.layoutIfNeeded(800f, 600f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.isLayoutDirty());
        assertTrue(ui.isVisualDirty(), "Recomputing layout must leave visualDirty set for repaint");
        assertTrue(ui.needsRedraw());

        ui.advance(0.016f);
        ui.paint(canvas);
        assertFalse(ui.isVisualDirty());
        assertFalse(ui.needsRedraw());
        assertFalse(ui.consumeVisualDirty());

        // Explicit visual dirty flag and consumption.
        ui.markVisualDirty();
        assertTrue(ui.isVisualDirty());
        assertTrue(ui.needsRedraw());
        assertTrue(ui.consumeVisualDirty());
        assertFalse(ui.isVisualDirty());
        assertFalse(ui.needsRedraw());

        // Viewport resize sets visualDirty so split pipeline repaints cleanly.
        ui.layoutIfNeeded(1024f, 600f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(2L, ui.layoutCount());
        assertTrue(ui.isVisualDirty());
        assertTrue(ui.needsRedraw());
        canvas.clear();
        ui.paint(canvas);
        assertFalse(ui.needsRedraw());

        // Theme transition keeps needsRedraw true across animation and final settlement frame.
        ui.transitionTheme(RodelThemes.LIGHT, 0.16f);
        assertTrue(ui.needsRedraw());
        boolean paintedSettledFrame = false;
        for (int i = 0; i < 30; i++) {
            ui.advance(0.016f);
            if (ui.needsRedraw()) {
                canvas.clear();
                ui.paint(canvas);
                if (ui.theme().equals(RodelThemes.LIGHT)) {
                    paintedSettledFrame = true;
                }
            }
        }
        assertTrue(paintedSettledFrame, "Final settled theme frame must be painted");
        assertFalse(ui.isAnimating());
        ui.advance(0.016f);
        assertFalse(ui.needsRedraw(), "Idle frames after settlement must not request redraw");

        // paint() without advance() must not advance theme transition or recompute layout.
        ui.transitionTheme(RodelThemes.DARK, 0.25f);
        UiTheme beforePaint = ui.theme();
        long layoutsBeforePaint = ui.layoutCount();
        canvas.clear();
        ui.paint(canvas);
        assertEquals(beforePaint, ui.theme());
        assertEquals(layoutsBeforePaint, ui.layoutCount());

        // Exact DrawCommand parity between UiRoot.render(...) and split layoutIfNeeded + advance + paint.
        UiRoot combinedRoot = buildSampleHudRoot();
        UiRoot splitRoot = buildSampleHudRoot();
        combinedRoot.setTheme(RodelThemes.DARK);
        splitRoot.setTheme(RodelThemes.DARK);
        combinedRoot.transitionTheme(RodelThemes.LIGHT, 0.20f);
        splitRoot.transitionTheme(RodelThemes.LIGHT, 0.20f);
        combinedRoot.motion().animateEntrance(combinedRoot.findById("hud-card"), 0f, 12f, 0.25f, 0f);
        splitRoot.motion().animateEntrance(splitRoot.findById("hud-card"), 0f, 12f, 0.25f, 0f);

        RecordingCanvas combinedCanvas = new RecordingCanvas();
        RecordingCanvas splitCanvas = new RecordingCanvas();
        for (int frame = 0; frame < 6; frame++) {
            combinedCanvas.clear();
            splitCanvas.clear();
            combinedRoot.render(combinedCanvas, 1280f, 720f, 0.025f, TextMeasurer.MONOSPACE_TEST);
            splitRoot.layoutIfNeeded(1280f, 720f, TextMeasurer.MONOSPACE_TEST);
            splitRoot.advance(0.025f);
            splitRoot.paint(splitCanvas);
            assertEquals(combinedCanvas.commands(), splitCanvas.commands(), "Split pipeline must match render() frame " + frame);
        }
    }

    @Test
    void hudPaletteLerpThemeModesAndHudIcons() {
        HudPalette dark = RodelThemes.DARK.hud();
        HudPalette light = RodelThemes.LIGHT.hud();
        HudPalette hc = RodelThemes.HIGH_CONTRAST.hud();

        // Dark theme design-principle anchors.
        assertEquals(0xFF0A1118, dark.blurTint());
        assertEquals(0.44f, dark.blurMaxTintOpacity(), 0.001f);
        assertEquals(0xFFE6E0D4, dark.slotActiveBorder());
        assertEquals(0xFF9AC98C, dark.xpFill());
        assertEquals(0xB004080E, dark.textShadow());

        // Light theme neutral-cool porcelain anchors (zero yellow/cream staining).
        assertEquals(0xFFF4F7FC, light.blurTint());
        assertEquals(0.58f, light.blurMaxTintOpacity(), 0.001f);
        assertEquals(0xFF22303F, light.slotActiveBorder());
        int lightTintR = (light.blurTint() >>> 16) & 0xFF;
        int lightTintB = light.blurTint() & 0xFF;
        assertTrue(lightTintB >= lightTintR, "Light blurTint must stay neutral-cool porcelain without yellow cast");

        // High-Contrast anchors.
        assertEquals(0xFF000000, hc.blurTint());
        assertEquals(1.0f, hc.blurMaxTintOpacity(), 0.001f);
        assertEquals(0xFFFFFFFF, hc.slotBorder());
        assertEquals(0xFFFFFFFF, hc.barBorder());
        assertEquals(0xFFFFFF00, hc.slotActiveBorder());
        assertEquals(0, hc.slotActiveHighlight());
        assertEquals(0, hc.slotActiveShadow());
        assertEquals(0, hc.slotActiveGlint());

        // HudPalette.lerp endpoints, clamping, and midpoint.
        assertEquals(dark, HudPalette.lerp(dark, light, 0f));
        assertEquals(dark, HudPalette.lerp(dark, light, -0.5f));
        assertEquals(light, HudPalette.lerp(dark, light, 1f));
        assertEquals(light, HudPalette.lerp(dark, light, 1.5f));

        HudPalette mid = HudPalette.lerp(dark, light, 0.5f);
        assertEquals(ColorUtil.lerp(dark.blurTint(), light.blurTint(), 0.5f), mid.blurTint());
        assertEquals((dark.blurMaxTintOpacity() + light.blurMaxTintOpacity()) * 0.5f, mid.blurMaxTintOpacity(), 0.001f);
        assertEquals(ColorUtil.lerp(dark.xpFill(), light.xpFill(), 0.5f), mid.xpFill());
        assertEquals(ColorUtil.lerp(dark.vitalHeart(), light.vitalHeart(), 0.5f), mid.vitalHeart());
        assertEquals(ColorUtil.lerp(dark.cooldownFill(), light.cooldownFill(), 0.5f), mid.cooldownFill());
        assertNotEquals(dark, mid);
        assertNotEquals(light, mid);

        // UiTheme modifiers and UiTheme.lerp preserve/interpolate HudPalette.
        assertEquals(dark, RodelThemes.DARK.withCornerRadius(0f).hud());
        assertEquals(dark, RodelThemes.DARK.withAcrylicBlurRadius(16f).hud());
        assertEquals(dark, RodelThemes.DARK.withAccent(0xFF112233, 0xFF223344, 0xFF001122, 0xFFFFFFFF, 0xFF000000, 0xFFFFFFFF).hud());
        UiTheme midTheme = UiTheme.lerp(RodelThemes.DARK, RodelThemes.LIGHT, 0.5f);
        assertEquals(mid, midTheme.hud());

        // Verify all 13 HUD icon identifiers are registered.
        IconId[] hudIcons = {
            IconId.COMPASS,
            IconId.WEATHER_RAIN,
            IconId.WEATHER_STORM,
            IconId.WEATHER_PARTLY_CLOUDY,
            IconId.MOUNTAIN,
            IconId.HEART,
            IconId.POTION,
            IconId.CALENDAR,
            IconId.FLAME,
            IconId.WATER_DROP,
            IconId.CROWN,
            IconId.TARGET,
            IconId.PIN
        };
        for (IconId icon : hudIcons) {
            assertNotNull(icon);
        }
    }

    @Test
    void selfAnimatingWidgetsPropagateVisualDirtyThroughFinalSettlingFrame() {
        ProgressBar bar = Ui.indeterminateProgressBar().size(180f, 12f);
        BevelButton btn = Ui.button("Action").size(120f, 40f);
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(16f).gap(12f).children(bar, btn));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();

        // Initial layout + paint clears dirty flag.
        ui.layoutIfNeeded(640f, 360f, TextMeasurer.MONOSPACE_TEST);
        ui.advance(0.016f);
        ui.paint(canvas);
        assertFalse(ui.needsRedraw());

        // Indeterminate ProgressBar sweep must keep marking visual dirty on every tick.
        ui.advance(0.016f);
        assertTrue(ui.isVisualDirty(), "Indeterminate ProgressBar tick must mark visual dirty");
        assertTrue(ui.needsRedraw());
        ui.paint(canvas);
        assertFalse(ui.needsRedraw());

        // Switch ProgressBar to determinate; once settled, idle frames must not mark visual dirty.
        bar.indeterminate(false).progress(0.5);
        ui.paint(canvas);
        assertFalse(ui.needsRedraw());
        ui.advance(0.016f);
        assertFalse(ui.needsRedraw(), "Determinate ProgressBar and idle BevelButton must stay clean");

        // Hover BevelButton -> spring animates across multiple frames, including final settling frame, then goes clean.
        float cx = btn.bounds().x() + btn.bounds().width() * 0.5f;
        float cy = btn.bounds().y() + btn.bounds().height() * 0.5f;
        ui.pointerMoved(cx, cy);
        ui.paint(canvas);

        int animatedFrames = 0;
        for (int i = 0; i < 120; i++) {
            ui.advance(0.016f);
            if (ui.isVisualDirty()) {
                animatedFrames++;
                ui.paint(canvas);
            } else if (animatedFrames > 0) {
                break;
            }
        }
        assertTrue(animatedFrames >= 3, "BevelButton hover spring must mark visual dirty across animation frames");
        ui.advance(0.016f);
        assertFalse(ui.needsRedraw(), "Settled BevelButton must stop marking visual dirty");
    }

    private static UiRoot buildSampleHudRoot() {
        LocalBlurPanel card = Ui.localBlurPanel()
            .id("hud-card")
            .size(260f, 52f)
            .padding(8f)
            .row()
            .gap(8f)
            .children(
                Ui.anchorSlot("hotbar_slot_0").size(36f, 36f),
                Ui.dynamicLabel(() -> "X: 120 Y: 64 Z: -48").size(160f, 20f).textShadow(true)
            );
        return new UiRoot(Ui.box().fillSize().padding(24f).children(card));
    }
}
