package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.hud.HudRichText;
import io.github.richasy.rodel.ui.screens.hud.TabListHudState;
import io.github.richasy.rodel.ui.screens.hud.TabListHudState.PlayerEntry;
import io.github.richasy.rodel.ui.screens.hud.TabListHudView;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState.NowPlayingCard;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState.ToastCard;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState.ToastKind;
import io.github.richasy.rodel.ui.screens.hud.ToastHudView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java verification for Batch-2 HUD views ({@link HudRichText}, {@link TabListHudView},
 * {@link ToastHudView}): theme-adaptive rich text contrast, multi-column Tab List layout and
 * objective modes, all 9 toast kinds, Now Playing pill, zero-layout slide ticks, and strict
 * 0px architectural corners.
 */
final class HudBatch2ViewsTest {
    private static final float VIEWPORT_W = 1280f;
    private static final float VIEWPORT_H = 720f;

    private static int rgb(int r, int g, int b) {
        return ((r & 255) << 16) | ((g & 255) << 8) | (b & 255);
    }

    private static float luminance(int argb) {
        int r = (argb >>> 16) & 255;
        int g = (argb >>> 8) & 255;
        int b = argb & 255;
        return 0.2126f * r + 0.7152f * g + 0.0722f * b;
    }

    private static void assertSharpCorners(RecordingCanvas canvas, String context) {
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

    private static List<DrawCommand.LocalBlur> localBlurs(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.LocalBlur.class::isInstance)
            .map(DrawCommand.LocalBlur.class::cast)
            .toList();
    }

    private static Map<String, Rect> anchorBounds(RecordingCanvas canvas) {
        Map<String, Rect> map = new HashMap<>();
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.AnchorMarker marker) {
                map.put(marker.anchorId(), marker.bounds());
            }
        }
        return map;
    }

    private static List<DrawCommand.PushTransform> pushTransforms(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.PushTransform.class::isInstance)
            .map(DrawCommand.PushTransform.class::cast)
            .toList();
    }

    private static List<DrawCommand.Text> textCommands(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .toList();
    }

    private static List<DrawCommand.Icon> iconCommands(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.Icon.class::isInstance)
            .map(DrawCommand.Icon.class::cast)
            .toList();
    }

    private static List<DrawCommand.Surface> surfaceCommands(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .toList();
    }

    @Test
    void richTextAdaptsContrastAcrossLightDarkAndHighContrastWhilePreservingAlpha() {
        HudRichText.Run plain = HudRichText.Run.plain("Alex");
        HudRichText.Run white = new HudRichText.Run("White", true, rgb(255, 255, 255), false, false, false, false);
        HudRichText.Run yellow = new HudRichText.Run("Yellow", true, rgb(255, 255, 85), false, false, false, false);
        HudRichText.Run aqua = new HudRichText.Run("Aqua", true, rgb(85, 255, 255), false, false, false, false);
        HudRichText.Run darkBlue = new HudRichText.Run("Blue", true, rgb(0, 0, 170), false, false, false, false);
        HudRichText.Run black = new HudRichText.Run("Black", true, rgb(0, 0, 0), false, false, false, false);
        HudRichText.Run darkRed = new HudRichText.Run("Red", true, rgb(170, 0, 0), false, false, false, false);

        // Plain run always resolves to defaultInk
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            assertEquals(theme.ink(), HudRichText.resolveRunColor(theme, plain, theme.ink()));
        }

        // High Contrast always maps colored runs to defaultInk
        int hcInk = RodelThemes.HIGH_CONTRAST.ink();
        assertEquals(hcInk, HudRichText.resolveRunColor(RodelThemes.HIGH_CONTRAST, yellow, hcInk));
        assertEquals(hcInk, HudRichText.resolveRunColor(RodelThemes.HIGH_CONTRAST, darkBlue, hcInk));

        // Light mode: near-white maps to defaultInk; bright colors scale down preserving hue
        int lightInk = RodelThemes.LIGHT.ink();
        assertEquals(lightInk, HudRichText.resolveRunColor(RodelThemes.LIGHT, white, lightInk));

        int lightYellow = HudRichText.resolveRunColor(RodelThemes.LIGHT, yellow, lightInk);
        assertTrue(luminance(lightYellow) <= 116f, "Yellow must be darkened for Light porcelain legibility");
        int yr = (lightYellow >>> 16) & 255;
        int yg = (lightYellow >>> 8) & 255;
        int yb = lightYellow & 255;
        assertTrue(yr > yb && yg > yb, "Darkened yellow must preserve warm yellow hue");

        int lightAqua = HudRichText.resolveRunColor(RodelThemes.LIGHT, aqua, lightInk);
        assertTrue(luminance(lightAqua) <= 116f, "Aqua must be darkened for Light porcelain legibility");
        int ar = (lightAqua >>> 16) & 255;
        int ag = (lightAqua >>> 8) & 255;
        int ab = lightAqua & 255;
        assertTrue(ag > ar && ab > ar, "Darkened aqua must preserve cyan hue");

        int lightDarkRed = HudRichText.resolveRunColor(RodelThemes.LIGHT, darkRed, lightInk);
        assertEquals(170, (lightDarkRed >>> 16) & 255);
        assertEquals(0, (lightDarkRed >>> 8) & 255);

        // Dark mode: dark blue and black lift luminance cleanly toward theme.ink(); bright aqua stays vivid
        int darkInk = RodelThemes.DARK.ink();
        int darkLiftedBlue = HudRichText.resolveRunColor(RodelThemes.DARK, darkBlue, darkInk);
        assertTrue(luminance(darkLiftedBlue) > 95f, "Dark blue must be lifted on Dark glass");
        assertTrue((darkLiftedBlue & 255) > ((darkLiftedBlue >>> 16) & 255), "Lifted blue must retain blue dominance");

        int darkLiftedBlack = HudRichText.resolveRunColor(RodelThemes.DARK, black, darkInk);
        assertTrue(luminance(darkLiftedBlack) > 100f, "Black text must be lifted on Dark glass");

        int darkAqua = HudRichText.resolveRunColor(RodelThemes.DARK, aqua, darkInk);
        assertEquals(85, (darkAqua >>> 16) & 255);
        assertEquals(255, (darkAqua >>> 8) & 255);
        assertEquals(255, darkAqua & 255);

        // Spectator alpha preservation across both themes
        int spectatorDark = ColorUtil.withAlpha(darkInk, 0.55f);
        int spectatorLight = ColorUtil.withAlpha(lightInk, 0.55f);
        assertEquals(
            (spectatorDark >>> 24) & 255,
            (HudRichText.resolveRunColor(RodelThemes.DARK, aqua, spectatorDark) >>> 24) & 255
        );
        assertEquals(
            (spectatorLight >>> 24) & 255,
            (HudRichText.resolveRunColor(RodelThemes.LIGHT, yellow, spectatorLight) >>> 24) & 255
        );
    }

    @Test
    void richTextRendersBoldDecorationsAlignmentAndEllipsisTruncation() {
        HudRichText.Line styled = new HudRichText.Line(List.of(
            new HudRichText.Run("[VIP] ", true, rgb(255, 170, 0), true, false, false, false),
            new HudRichText.Run("Builder", false, 0, false, false, true, true)
        ));
        assertEquals("[VIP] Builder", styled.plainText());
        assertFalse(styled.isEmpty());
        assertFalse(styled.isBlank());
        assertTrue(HudRichText.Line.EMPTY.isEmpty());
        assertEquals("Plain", HudRichText.Line.plain("Plain").plainText());

        float fullWidth = HudRichText.measureLineWidth(styled, TextMeasurer.MONOSPACE_TEST, 12f);
        assertTrue(fullWidth > 60f);

        // Right alignment + bold UI_SEMIBOLD + underline & strikethrough 1px bars
        RecordingCanvas canvas = new RecordingCanvas();
        HudRichText.renderLine(
            canvas,
            TextMeasurer.MONOSPACE_TEST,
            RodelThemes.DARK,
            styled,
            100f,
            40f,
            240f,
            12f,
            RodelThemes.DARK.ink(),
            DrawCommand.TextAlign.RIGHT,
            true
        );
        assertSharpCorners(canvas, "HudRichText/RIGHT");

        List<DrawCommand.Text> texts = textCommands(canvas);
        assertEquals(2, texts.size());
        assertEquals(FontRole.UI_SEMIBOLD, texts.get(0).fontRole());
        assertEquals(FontRole.UI_REGULAR, texts.get(1).fontRole());
        assertTrue(texts.get(0).x() > 150f, "Right-aligned multi-run line must start near right edge");
        assertTrue(texts.get(1).x() > texts.get(0).x(), "Second run must follow first run horizontally");

        List<DrawCommand.Surface> bars = surfaceCommands(canvas);
        assertEquals(2, bars.size(), "Expected 1px underline + 1px strikethrough bar on second run");
        for (DrawCommand.Surface bar : bars) {
            assertEquals(1f, bar.bounds().height(), 0.01f);
            assertEquals(0f, bar.cornerRadius(), 1e-4f);
        }

        // Ellipsis truncation when maxWidth is smaller than totalWidth
        RecordingCanvas ellCanvas = new RecordingCanvas();
        HudRichText.renderLine(
            ellCanvas,
            TextMeasurer.MONOSPACE_TEST,
            RodelThemes.LIGHT,
            styled,
            10f,
            10f,
            56f,
            12f,
            RodelThemes.LIGHT.ink(),
            DrawCommand.TextAlign.LEFT,
            true
        );
        String renderedEll = textCommands(ellCanvas).stream()
            .map(DrawCommand.Text::text)
            .reduce("", String::concat);
        assertTrue(renderedEll.endsWith("…"), "Overflowing multi-run line with ellipsis=true must end with ellipsis");

        // Clean clip when ellipsis=false
        RecordingCanvas clipCanvas = new RecordingCanvas();
        HudRichText.renderLine(
            clipCanvas,
            TextMeasurer.MONOSPACE_TEST,
            RodelThemes.LIGHT,
            styled,
            10f,
            10f,
            56f,
            12f,
            RodelThemes.LIGHT.ink(),
            DrawCommand.TextAlign.CENTER,
            false
        );
        String renderedClip = textCommands(clipCanvas).stream()
            .map(DrawCommand.Text::text)
            .reduce("", String::concat);
        assertFalse(renderedClip.contains("…"), "ellipsis=false must clip without adding ellipsis");
        assertTrue(renderedClip.length() < styled.plainText().length());
    }

    @Test
    void tabListEmptyAndHiddenEmitsZeroCommands() {
        TabListHudView view = new TabListHudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        assertFalse(view.update(TabListHudState.EMPTY));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(localBlurs(canvas).isEmpty());
        assertTrue(anchorBounds(canvas).isEmpty());
        assertTrue(textCommands(canvas).isEmpty());
    }

    @Test
    void tabListRendersMultiColumnHeaderFooterObjectivesSpectatorAndSignalMeters() {
        List<PlayerEntry> players = new ArrayList<>();
        int[] pings = {-1, 42, 210, 420, 820, 1450};
        for (int i = 0; i < 85; i++) {
            boolean hasFace = i % 5 != 0;
            boolean spectator = i == 1;
            players.add(new PlayerEntry(
                TabListHudView.faceAnchorId(i),
                new HudRichText.Line(List.of(
                    new HudRichText.Run("[S] ", true, rgb(85, 255, 255), true, false, false, false),
                    HudRichText.Run.plain("Player" + i)
                )),
                hasFace,
                spectator,
                pings[i % pings.length],
                HudRichText.Line.plain(Integer.toString(100 + i)),
                i == 0 ? 15 : 28,
                i == 0 ? 18 : 28,
                i == 0 || i == 2
            ));
        }

        // Verify column/row math on 85 players (capped at 80 -> 4 cols x 20 rows)
        TabListHudState eightyFive = new TabListHudState(
            true,
            List.of(HudRichText.Line.plain("Alpine SMP — Season IV")),
            List.of(HudRichText.Line.plain("TPS 20.0 · 80 / 100 Online")),
            players,
            true,
            false
        );
        assertEquals(TabListHudState.MAX_PLAYERS, eightyFive.visiblePlayerCount());
        assertEquals(4, eightyFive.columnCount());
        assertEquals(20, eightyFive.rowsPerColumn());

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            TabListHudView view = new TabListHudView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);

            assertTrue(view.update(eightyFive));
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

            String label = "TabList(" + theme.mode() + ")";
            assertSharpCorners(canvas, label);

            if (theme.isHighContrast()) {
                assertTrue(localBlurs(canvas).isEmpty(), "High Contrast TabList must emit 0 LocalBlur");
            } else {
                assertEquals(1, localBlurs(canvas).size(), "Unified TabList frosted plate must emit 1 LocalBlur");
            }

            // 80 visible players, 1 out of 5 has no face -> 64 face anchors + 16 PERSON fallback icons
            Map<String, Rect> anchors = anchorBounds(canvas);
            assertEquals(64, anchors.size(), label + " expected 64 face anchors out of 80 capped players");
            assertFalse(anchors.containsKey(TabListHudView.faceAnchorId(80)), "Players >= 80 must be capped");

            Set<Integer> distinctColumnXs = new HashSet<>();
            for (Rect rect : anchors.values()) {
                assertEquals(16f, rect.width(), 0.01f);
                assertEquals(16f, rect.height(), 0.01f);
                distinctColumnXs.add(Math.round(rect.x()));
            }
            assertEquals(4, distinctColumnXs.size(), label + " must lay out 80 players across 4 balanced columns");

            long personFallbacks = iconCommands(canvas).stream()
                .filter(ic -> ic.icon() == IconId.PERSON)
                .count();
            assertEquals(16L, personFallbacks, label + " expected 16 PERSON icons for faceless entries");

            // Spectator player (index 1) display name must render at ~55% opacity
            DrawCommand.Text spectatorText = textCommands(canvas).stream()
                .filter(t -> t.text().equals("Player1"))
                .findFirst()
                .orElseThrow();
            int expectedAlpha = Math.round(((theme.ink() >>> 24) & 255) * 0.55f);
            assertEquals(expectedAlpha, (spectatorText.color() >>> 24) & 255, 2, label + " spectator opacity mismatch");

            // Header and footer lines rendered
            assertTrue(textCommands(canvas).stream().anyMatch(t -> t.text().contains("Alpine SMP")));
            assertTrue(textCommands(canvas).stream().anyMatch(t -> t.text().contains("TPS 20.0")));
        }

        // Now verify heartsObjective mode: <= 20 HP sculpted mini-hearts AND > 20 HP numeric IconId.HEART badge
        TabListHudState heartsState = new TabListHudState(
            true,
            List.of(),
            List.of(),
            List.of(
                new PlayerEntry(TabListHudView.faceAnchorId(0), HudRichText.Line.plain("LowHp"), true, false, 35, HudRichText.Line.EMPTY, 13, 17, true),
                new PlayerEntry(TabListHudView.faceAnchorId(1), HudRichText.Line.plain("TankHp"), true, false, 480, HudRichText.Line.EMPTY, 36, 36, true),
                new PlayerEntry(TabListHudView.faceAnchorId(2), HudRichText.Line.plain("NormalHp"), true, false, 1200, HudRichText.Line.EMPTY, 20, 20, false)
            ),
            true,
            true
        );
        TabListHudView heartsView = new TabListHudView();
        UiRoot heartsUi = new UiRoot(heartsView.root());
        heartsUi.setTheme(RodelThemes.DARK);
        assertTrue(heartsView.update(heartsState));
        RecordingCanvas heartsCanvas = new RecordingCanvas();
        heartsUi.render(heartsCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(heartsCanvas, "TabList/Hearts");

        long heartBadgeIcons = iconCommands(heartsCanvas).stream()
            .filter(ic -> ic.icon() == IconId.HEART && ic.filled())
            .count();
        assertEquals(1L, heartBadgeIcons, "Expected numeric heart badge with IconId.HEART for > 20 HP entry");
        assertTrue(textCommands(heartsCanvas).stream().anyMatch(t -> t.text().equals("36")));

        // Zero extra Taffy layouts across 50 continuous visual ticks (ping/health/blink/score updates)
        long baselineLayouts = heartsUi.layoutCount();
        for (int tick = 1; tick <= 50; tick++) {
            TabListHudState next = new TabListHudState(
                true,
                List.of(),
                List.of(),
                List.of(
                    new PlayerEntry(TabListHudView.faceAnchorId(0), HudRichText.Line.plain("LowHp"), true, false, 20 + tick * 25, HudRichText.Line.EMPTY, 10 + (tick % 11), 18, tick % 2 == 0),
                    new PlayerEntry(TabListHudView.faceAnchorId(1), HudRichText.Line.plain("TankHp"), true, false, -1, HudRichText.Line.EMPTY, 24 + tick, 24 + tick, tick % 3 == 0),
                    new PlayerEntry(TabListHudView.faceAnchorId(2), HudRichText.Line.plain("NormalHp"), true, tick % 2 == 0, 500 + tick * 15, HudRichText.Line.EMPTY, 20, 20, false)
                ),
                true,
                true
            );
            assertTrue(heartsView.state().isStructurallyCompatible(next));
            assertFalse(heartsView.update(next), "Visual-only TabList tick must return false");
            assertFalse(heartsUi.isLayoutDirty(), "Visual-only TabList tick must not dirty layout");
            heartsUi.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertEquals(baselineLayouts, heartsUi.layoutCount(), "50 TabList visual ticks must execute 0 extra layouts");

        // Structural change (switch from 3 players to 25 players -> 2 columns x 13 rows)
        List<PlayerEntry> twentyFive = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            twentyFive.add(new PlayerEntry(TabListHudView.faceAnchorId(i), HudRichText.Line.plain("P" + i), true, false, 50, HudRichText.Line.EMPTY, 20, 20, false));
        }
        TabListHudState twoCols = new TabListHudState(true, List.of(), List.of(), twentyFive, false, false);
        assertEquals(2, twoCols.columnCount());
        assertEquals(13, twoCols.rowsPerColumn());
        assertTrue(heartsView.update(twoCols));
        heartsUi.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(baselineLayouts + 1L, heartsUi.layoutCount(), "Structural TabList change must trigger 1 layout");
    }

    @Test
    void toastViewRendersAllNineKindsAnchorsProgressNowPlayingAndZeroLayoutSlide() {
        ToastHudView emptyView = new ToastHudView();
        UiRoot emptyUi = new UiRoot(emptyView.root());
        emptyUi.setTheme(RodelThemes.DARK);
        assertFalse(emptyView.update(ToastHudState.EMPTY));
        RecordingCanvas emptyCanvas = new RecordingCanvas();
        emptyUi.render(emptyCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(localBlurs(emptyCanvas).isEmpty());
        assertTrue(anchorBounds(emptyCanvas).isEmpty());
        assertTrue(pushTransforms(emptyCanvas).isEmpty());

        // 1. Verify all 9 ToastKind values + NowPlayingCard across Dark, Light, High Contrast
        ToastKind[] allKinds = ToastKind.values();
        assertEquals(9, allKinds.length, "Expected exactly 9 ToastKind variants");

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            List<ToastCard> cards = new ArrayList<>();
            for (int i = 0; i < allKinds.length; i++) {
                ToastKind kind = allKinds[i];
                boolean isRecipe = kind == ToastKind.RECIPE;
                boolean isFriend = kind == ToastKind.FRIEND;
                boolean isTutorial = kind == ToastKind.TUTORIAL;
                boolean isAdvancement = kind == ToastKind.ADVANCEMENT_CHALLENGE;
                cards.add(new ToastCard(
                    ToastHudView.itemAnchorId(i),
                    kind,
                    i,
                    1,
                    1.0f,
                    "Toast " + kind.name(),
                    isTutorial
                        ? List.of("Hold WASD to move forward", "Press Space to jump over ledges")
                        : List.of("Subtitle for " + kind.name()),
                    isAdvancement || isRecipe,
                    isRecipe,
                    isFriend,
                    kind == ToastKind.SYSTEM_INFO ? IconId.GLOBE : null,
                    isTutorial,
                    isTutorial ? 0.60f : 0f
                ));
            }
            NowPlayingCard nowPlaying = new NowPlayingCard(1.0f, "C418 — Subwoofer Lullaby", 120f, false);
            ToastHudState allState = new ToastHudState(cards, nowPlaying);

            ToastHudView view = new ToastHudView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);
            assertTrue(view.update(allState));

            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

            String label = "ToastHudView(" + theme.mode() + ")";
            assertSharpCorners(canvas, label);

            if (theme.isHighContrast()) {
                assertTrue(localBlurs(canvas).isEmpty(), "High Contrast Toasts must emit 0 LocalBlur");
            } else {
                // 9 right toasts + 1 Now Playing pill = 10 LocalBlurs
                assertEquals(10, localBlurs(canvas).size(), label + " expected 10 LocalBlur plates");
            }

            // Anchors: ADVANCEMENT_CHALLENGE item + RECIPE item + RECIPE _sub + FRIEND face = 4 anchors
            Map<String, Rect> anchors = anchorBounds(canvas);
            assertEquals(4, anchors.size(), label + " expected primary + secondary + face anchors");
            String recipeId = cards.stream()
                .filter(c -> c.kind() == ToastKind.RECIPE)
                .map(ToastCard::anchorId)
                .findFirst()
                .orElseThrow();
            assertTrue(anchors.containsKey(recipeId));
            assertTrue(anchors.containsKey(recipeId + ToastHudView.ANCHOR_SUBITEM_SUFFIX));
            Rect subRect = anchors.get(recipeId + ToastHudView.ANCHOR_SUBITEM_SUFFIX);
            assertEquals(22f, subRect.width(), 0.01f);
            assertEquals(22f, subRect.height(), 0.01f);

            String advId = cards.stream()
                .filter(c -> c.kind() == ToastKind.ADVANCEMENT_CHALLENGE)
                .map(ToastCard::anchorId)
                .findFirst()
                .orElseThrow();
            Rect advRect = anchors.get(advId);
            assertEquals(48f, advRect.width(), 0.01f);
            assertEquals(48f, advRect.height(), 0.01f);

            assertTrue(
                surfaceCommands(canvas).stream().noneMatch(s -> s.bevelStyle() == BevelStyle.INSET),
                label + " must not paint recessed inset boxes around toast icons"
            );

            // Music icon for Now Playing + explicit GLOBE override for SYSTEM_INFO
            assertTrue(iconCommands(canvas).stream().anyMatch(ic ->
                ic.icon() == IconId.MUSIC && ic.filled() && ic.size() >= 22f));
            assertTrue(iconCommands(canvas).stream().anyMatch(ic ->
                ic.icon() == IconId.GLOBE && ic.filled() && ic.size() >= 32f));
            assertTrue(textCommands(canvas).stream().anyMatch(t -> t.text().contains("Subwoofer Lullaby")));

            // Tutorial 4px bottom progress bar using hud.barTrack() and theme.primary()
            assertTrue(
                surfaceCommands(canvas).stream().anyMatch(s ->
                    s.fillTop() == theme.hud().barTrack() && Math.abs(s.bounds().height() - 4f) < 0.01f),
                label + " must emit 4px progress rail track"
            );
            assertTrue(
                surfaceCommands(canvas).stream().anyMatch(s ->
                    s.fillTop() == theme.primary() && Math.abs(s.bounds().height() - 4f) < 0.01f),
                label + " must emit 4px progress rail primary fill"
            );
        }

        // 2. Slide-in/out motion: zero extra Taffy layouts, right-to-left & left-to-right slide,
        //    and instant snap in reducedMotion and High Contrast
        ToastHudView slideView = new ToastHudView();
        UiRoot slideUi = new UiRoot(slideView.root());
        slideUi.setTheme(RodelThemes.DARK);
        slideUi.motion().setReducedMotion(false);

        ToastHudState initialSlide = new ToastHudState(
            List.of(new ToastCard(
                "hud_toast_item_0",
                ToastKind.TUTORIAL,
                0,
                1,
                0.25f,
                "Craft a Crafting Table",
                List.of("Place 4 wooden planks in your grid"),
                false,
                false,
                false,
                null,
                true,
                0.10f
            )),
            new NowPlayingCard(0.30f, "Lena Raine — Pigstep", 0f, true)
        );
        assertTrue(slideView.update(initialSlide));
        RecordingCanvas midSlideCanvas = new RecordingCanvas();
        slideUi.render(midSlideCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long baselineLayouts = slideUi.layoutCount();
        assertEquals(1L, baselineLayouts);

        List<DrawCommand.PushTransform> midTransforms = pushTransforms(midSlideCanvas);
        assertEquals(2, midTransforms.size(), "Expected PushTransform for right toast and Now Playing pill");
        assertTrue(midTransforms.get(0).offsetX() > 0f, "Right toast must slide in from positive X");
        assertTrue(midTransforms.get(0).opacity() < 1f, "Right toast must fade in while sliding");
        assertTrue(midTransforms.get(1).offsetX() < 0f, "Bottom-left Now Playing must slide in from negative X");
        assertTrue(midTransforms.get(1).opacity() < 1f, "Now Playing must fade in while sliding");

        // Verify bottom-left Now Playing pill sits near bottom edge (bottom = 20f, height = 38f)
        DrawCommand.Text songCmd = textCommands(midSlideCanvas).stream()
            .filter(t -> t.text().contains("Pigstep"))
            .findFirst()
            .orElseThrow();
        assertTrue(songCmd.y() > VIEWPORT_H - 65f, "Bottom-left Now Playing must sit near viewport bottom");

        // 60 continuous slide & progress frames -> 0 extra Taffy layouts!
        for (int frame = 1; frame <= 60; frame++) {
            float portion = frame <= 30 ? (frame / 30f) : Math.max(0.05f, (61 - frame) / 30f);
            float progress = frame / 60f;
            ToastHudState tickState = new ToastHudState(
                List.of(new ToastCard(
                    "hud_toast_item_0",
                    ToastKind.TUTORIAL,
                    0,
                    1,
                    portion,
                    "Craft a Crafting Table",
                    List.of("Place 4 wooden planks in your grid"),
                    false,
                    false,
                    false,
                    null,
                    true,
                    progress
                )),
                new NowPlayingCard(portion, "Lena Raine — Pigstep", 0f, true)
            );
            assertTrue(slideView.state().isStructurallyCompatible(tickState));
            assertFalse(slideView.update(tickState), "Slide frame " + frame + " must not trigger structural layout");
            assertFalse(slideUi.isLayoutDirty(), "Slide frame " + frame + " must not dirty layout");
            slideUi.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertEquals(baselineLayouts, slideUi.layoutCount(), "60 slide/progress frames must execute 0 extra layouts");

        // Reduced motion must snap to slideX = 0, opacity = 1 when visiblePortion > 0
        slideUi.motion().setReducedMotion(true);
        assertFalse(slideView.update(initialSlide));
        RecordingCanvas reducedCanvas = new RecordingCanvas();
        slideUi.render(reducedCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        for (DrawCommand.PushTransform tr : pushTransforms(reducedCanvas)) {
            assertEquals(0f, tr.offsetX(), 1e-4f, "Reduced motion must snap slideX to 0");
            assertEquals(1f, tr.opacity(), 1e-4f, "Reduced motion must snap opacity to 1");
        }

        // High Contrast must also snap to slideX = 0, opacity = 1 even with reducedMotion = false
        slideUi.motion().setReducedMotion(false);
        slideUi.setTheme(RodelThemes.HIGH_CONTRAST);
        RecordingCanvas hcCanvas = new RecordingCanvas();
        slideUi.render(hcCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        for (DrawCommand.PushTransform tr : pushTransforms(hcCanvas)) {
            assertEquals(0f, tr.offsetX(), 1e-4f, "High Contrast must snap slideX to 0");
            assertEquals(1f, tr.opacity(), 1e-4f, "High Contrast must snap opacity to 1");
        }
    }

    @Test
    void rightToastsShiftCleanlyBelowTopRightMinimapReservation() {
        ToastHudView view = new ToastHudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        ToastHudState reservedState = new ToastHudState(
            List.of(new ToastCard(
                ToastHudView.itemAnchorId(0),
                ToastKind.ADVANCEMENT_TASK,
                0,
                1,
                1.0f,
                "Advancement Made!",
                List.of("Cover Me with Diamonds"),
                true,
                false,
                false,
                IconId.TROPHY,
                false,
                0f
            )),
            null,
            176f
        );
        assertTrue(view.update(reservedState));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

        DrawCommand.Text titleCmd = textCommands(canvas).stream()
            .filter(t -> t.text().contains("Advancement Made"))
            .findFirst()
            .orElseThrow();
        assertTrue(
            titleCmd.y() >= 176f,
            "Toast card must shift below top-right minimap reservation (176f), got y=" + titleCmd.y()
        );
    }
}
