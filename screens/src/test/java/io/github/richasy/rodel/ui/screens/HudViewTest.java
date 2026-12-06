package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.hud.HudState;
import io.github.richasy.rodel.ui.screens.hud.HudState.BossBarEntry;
import io.github.richasy.rodel.ui.screens.hud.HudState.BossColorTone;
import io.github.richasy.rodel.ui.screens.hud.HudState.BossOverlayStyle;
import io.github.richasy.rodel.ui.screens.hud.HudState.ContextualBarData;
import io.github.richasy.rodel.ui.screens.hud.HudState.ContextualBarMode;
import io.github.richasy.rodel.ui.screens.hud.HudState.CrosshairData;
import io.github.richasy.rodel.ui.screens.hud.HudState.HeartStyle;
import io.github.richasy.rodel.ui.screens.hud.HudState.HotbarData;
import io.github.richasy.rodel.ui.screens.hud.HudState.LocatorMarker;
import io.github.richasy.rodel.ui.screens.hud.HudState.MessageOverlayData;
import io.github.richasy.rodel.ui.screens.hud.HudState.ScoreboardData;
import io.github.richasy.rodel.ui.screens.hud.HudState.ScoreboardEntry;
import io.github.richasy.rodel.ui.screens.hud.HudState.StatusEffectEntry;
import io.github.richasy.rodel.ui.screens.hud.HudState.TelemetryData;
import io.github.richasy.rodel.ui.screens.hud.HudState.VitalsData;
import io.github.richasy.rodel.ui.screens.hud.HudState.WeatherKind;
import io.github.richasy.rodel.ui.screens.hud.HudStrings;
import io.github.richasy.rodel.ui.screens.hud.HudView;
import io.github.richasy.rodel.ui.screens.hud.HudVitalPayload;
import io.github.richasy.rodel.ui.screens.hud.HudVitalSprite;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java verification for the Phase-1 Survival HUD ({@link HudView}, {@link HudState},
 * {@link HudStrings}): zero-layout visual ticks, localized blur discipline, 3D vital sprite
 * payloads, hotbar/offhand anchors, and strict monochrome / 0px corner invariants.
 */
final class HudViewTest {
    private static final float VIEWPORT_W = 1280f;
    private static final float VIEWPORT_H = 720f;
    private static final Pattern HEX_COLOR_LITERAL = Pattern.compile("0[xX][0-9a-fA-F]{6,8}");
    private static final Pattern NON_ZERO_CORNER_RADIUS = Pattern.compile("\\.cornerRadius\\(\\s*[1-9]");

    private static HudState fullActiveHudState() {
        return new HudState(
            new TelemetryData(true, false, 1783, 152, -624, "Windswept Hills", "09:42", WeatherKind.CLEAR, 14L),
            new VitalsData(
                true, true,
                17, 17, 20, 4,
                HeartStyle.NORMAL, false, false, 0f,
                15, 19, false,
                271, 300, true,
                19, 22, true
            ),
            new HotbarData(true, 2, true, false, 2f),
            new ContextualBarData(ContextualBarMode.EXPERIENCE, 0.65f, 32, true, List.of()),
            List.of(
                new StatusEffectEntry("speed", "Speed", "II", "02:14", false, true, false),
                new StatusEffectEntry("night_vision", "Night Vision", "", "00:08", true, true, true),
                new StatusEffectEntry("weakness", "Weakness", "I", "", false, false, false)
            ),
            List.of(
                new BossBarEntry("dragon", "Ender Dragon", 0.72f, BossColorTone.PURPLE, BossOverlayStyle.NOTCHED_10),
                new BossBarEntry("wither", "Wither", 0.45f, BossColorTone.RED, BossOverlayStyle.NOTCHED_6),
                new BossBarEntry("raid", "Raid", 0.90f, BossColorTone.YELLOW, BossOverlayStyle.NOTCHED_20)
            ),
            new ScoreboardData(
                "Alpine SMP",
                List.of(
                    new ScoreboardEntry("Alex", "1240"),
                    new ScoreboardEntry("Steve", "980"),
                    new ScoreboardEntry("Kai", "645")
                )
            ),
            new CrosshairData(true, 0.75f, true, false),
            new MessageOverlayData(
                "Netherite Pickaxe", 0.95f,
                "Respawn point set", 0.85f,
                "The Summit", "Alpine Highlands", 0.90f
            )
        );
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

    private static List<DrawCommand.Custom> vitalCommands(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(DrawCommand.Custom.class::cast)
            .filter(c -> HudVitalPayload.EFFECT_ID.equals(c.effectId()))
            .toList();
    }

    @Test
    void rendersAllClustersAcrossDarkLightAndHighContrastWithSharpCornersAndZeroBlurInHc() {
        HudState fullState = fullActiveHudState();

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            HudView view = new HudView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);
            assertTrue(view.update(fullState, HudStrings.ENGLISH_DEFAULT));

            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

            String label = "HudView(" + theme.mode() + ")";
            assertSharpCorners(canvas, label);

            List<DrawCommand.LocalBlur> blurs = localBlurs(canvas);
            if (theme.isHighContrast()) {
                assertTrue(blurs.isEmpty(), "High-Contrast theme must emit ZERO LocalBlur commands");
                assertTrue(
                    canvas.commands().stream()
                        .filter(DrawCommand.Surface.class::isInstance)
                        .map(DrawCommand.Surface.class::cast)
                        .noneMatch(s -> s.bevelStyle() == BevelStyle.RAISED),
                    "High-Contrast theme must omit raised bevels"
                );
            } else {
                // Weather + coords + status effects + scoreboard + action bar + held item = 6 (zero bottom blur & zero boss-bar sky blur)
                assertEquals(6, blurs.size(), label + " expected 6 LocalBlur commands across frosted peripheral cards (zero blur behind hotbar/boss bars)");
                assertTrue(
                    blurs.stream().noneMatch(b -> b.featherPx() < 0f),
                    label + " must emit zero bottom-edge blur behind the hotbar"
                );
                for (DrawCommand.LocalBlur blur : blurs) {
                    assertEquals(theme.isLight(), blur.lightTheme(), label + " lightTheme flag mismatch");
                }
                assertTrue(
                    canvas.commands().stream()
                        .filter(DrawCommand.Icon.class::isInstance)
                        .map(DrawCommand.Icon.class::cast)
                        .anyMatch(ic -> ic.icon() == io.github.richasy.rodel.ui.core.scene.IconId.CROWN && ic.filled()),
                    label + " monumental boss bars must render flat filled crown crest"
                );
                assertTrue(
                    canvas.commands().stream()
                        .filter(DrawCommand.Surface.class::isInstance)
                        .map(DrawCommand.Surface.class::cast)
                        .anyMatch(s -> s.fillTop() == theme.editorialCta().fillTop()
                            && Math.abs(s.bounds().width() - (HudView.HOTBAR_SLOT_SIZE + 4f)) < 0.5f),
                    label + " must render Title-Screen sculpted raised active hotbar block"
                );
            }

            // Verify contextual bar Jump and Locator modes also render cleanly with 0px corners.
            HudState jumpState = new HudState(
                fullState.telemetry(),
                fullState.vitals(),
                fullState.hotbar(),
                new ContextualBarData(ContextualBarMode.JUMP, 0.80f, 0, false, List.of()),
                fullState.statusEffects(),
                fullState.bossBars(),
                fullState.scoreboard(),
                new CrosshairData(true, 1f, false, true),
                fullState.messages()
            );
            assertFalse(view.update(jumpState, HudStrings.ENGLISH_DEFAULT));
            RecordingCanvas jumpCanvas = new RecordingCanvas();
            ui.render(jumpCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(jumpCanvas, label + "/JUMP");

            HudState locatorState = new HudState(
                fullState.telemetry(),
                fullState.vitals(),
                fullState.hotbar(),
                new ContextualBarData(
                    ContextualBarMode.LOCATOR,
                    0f,
                    0,
                    false,
                    List.of(
                        new LocatorMarker(0.25f, 0, true, false),
                        new LocatorMarker(0.75f, 2, false, true)
                    )
                ),
                fullState.statusEffects(),
                fullState.bossBars(),
                fullState.scoreboard(),
                fullState.crosshair(),
                fullState.messages()
            );
            assertFalse(view.update(locatorState, HudStrings.ENGLISH_DEFAULT));
            RecordingCanvas locatorCanvas = new RecordingCanvas();
            ui.render(locatorCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(locatorCanvas, label + "/LOCATOR");
        }
    }

    @Test
    void zeroExtraTaffyLayoutsAcross200ContinuousGameplayTicks() {
        HudView view = new HudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        HudState initial = fullActiveHudState();
        assertTrue(view.update(initial, HudStrings.ENGLISH_DEFAULT));
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long baselineLayouts = ui.layoutCount();
        assertEquals(1L, baselineLayouts, "Initial HUD render must execute exactly 1 Taffy layout");

        List<WeatherKind> weathers = List.of(WeatherKind.CLEAR, WeatherKind.RAIN, WeatherKind.THUNDER);
        List<HeartStyle> heartStyles = List.of(
            HeartStyle.NORMAL,
            HeartStyle.HARDCORE,
            HeartStyle.POISON,
            HeartStyle.WITHER,
            HeartStyle.FROZEN
        );
        List<BossColorTone> tones = List.of(
            BossColorTone.PINK,
            BossColorTone.BLUE,
            BossColorTone.RED,
            BossColorTone.GREEN,
            BossColorTone.YELLOW,
            BossColorTone.PURPLE,
            BossColorTone.WHITE
        );
        List<BossOverlayStyle> styles = List.of(
            BossOverlayStyle.PROGRESS,
            BossOverlayStyle.NOTCHED_6,
            BossOverlayStyle.NOTCHED_10,
            BossOverlayStyle.NOTCHED_12,
            BossOverlayStyle.NOTCHED_20
        );

        for (int tick = 1; tick <= 200; tick++) {
            HudState next = new HudState(
                new TelemetryData(
                    true,
                    false,
                    1783 + tick,
                    152 - (tick % 5),
                    -624 - tick * 2,
                    (tick % 2 == 0) ? "Windswept Hills" : "Cherry Grove",
                    String.format("%02d:%02d", (9 + tick / 60) % 24, tick % 60),
                    weathers.get(tick % weathers.size()),
                    14L + tick / 50
                ),
                new VitalsData(
                    true,
                    true,
                    4 + (tick % 17),
                    6 + (tick % 15),
                    20,
                    4,
                    heartStyles.get(tick % heartStyles.size()),
                    tick % 4 == 0,
                    tick % 5 == 0,
                    tick * 0.25f,
                    2 + (tick % 19),
                    2 + (tick % 19),
                    tick % 3 == 0,
                    10 + ((tick * 13) % 290),
                    300,
                    true,
                    2 + (tick % 21),
                    22,
                    true
                ),
                new HotbarData(true, tick % 9, true, false, tick % 9),
                new ContextualBarData(
                    ContextualBarMode.EXPERIENCE,
                    (tick % 100) / 100f,
                    32 + tick / 20,
                    tick % 2 == 0,
                    List.of()
                ),
                List.of(
                    new StatusEffectEntry("speed", "Speed", "II", String.format("01:%02d", 59 - (tick % 60)), false, true, false),
                    new StatusEffectEntry("night_vision", "Night Vision", "", String.format("00:%02d", 10 - (tick % 10)), tick % 2 == 0, true, true),
                    new StatusEffectEntry("weakness", "Weakness", "I", "", false, false, false)
                ),
                List.of(
                    new BossBarEntry("dragon", "Ender Dragon", (200 - tick) / 200f, tones.get(tick % tones.size()), styles.get(tick % styles.size())),
                    new BossBarEntry("wither", "Wither", (tick % 100) / 100f, tones.get((tick + 1) % tones.size()), BossOverlayStyle.NOTCHED_12),
                    new BossBarEntry("raid", "Raid", 0.5f, BossColorTone.WHITE, BossOverlayStyle.PROGRESS)
                ),
                new ScoreboardData(
                    "Alpine SMP",
                    List.of(
                        new ScoreboardEntry("Alex", Integer.toString(1240 + tick)),
                        new ScoreboardEntry("Steve", Integer.toString(980 + tick * 2)),
                        new ScoreboardEntry("Kai", Integer.toString(645 + tick))
                    )
                ),
                new CrosshairData(true, (tick % 20) / 20f, tick % 2 == 0, tick % 2 != 0),
                new MessageOverlayData(
                    "Item #" + tick, Math.max(0.1f, 1f - (tick % 20) * 0.04f),
                    "Action #" + tick, Math.max(0.1f, 1f - (tick % 15) * 0.05f),
                    "Chapter " + tick, "Subtitle " + tick, Math.max(0.1f, 1f - (tick % 25) * 0.03f)
                )
            );

            assertTrue(view.state().isStructurallyCompatible(next), "Tick " + tick + " should remain structurally compatible");
            boolean structural = view.update(next, HudStrings.ENGLISH_DEFAULT);
            assertFalse(structural, "Tick " + tick + " visual update must return false");
            assertFalse(ui.isLayoutDirty(), "Tick " + tick + " visual update must not dirty Taffy layout");
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }

        assertEquals(
            0L,
            ui.layoutCount() - baselineLayouts,
            "200 continuous HUD visual ticks must execute 0 extra Taffy layouts"
        );

        // Now perform a genuine structural change (hide offhand) and confirm layout updates once.
        HudState noOffhand = new HudState(
            initial.telemetry(),
            initial.vitals(),
            new HotbarData(true, 2, false, false, 2f),
            initial.contextualBar(),
            initial.statusEffects(),
            initial.bossBars(),
            initial.scoreboard(),
            initial.crosshair(),
            initial.messages()
        );
        assertTrue(view.update(noOffhand, HudStrings.ENGLISH_DEFAULT));
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(baselineLayouts + 1L, ui.layoutCount(), "Structural change must trigger 1 layout pass");
    }

    @Test
    void inactiveClustersEmitZeroLocalBlurCommands() {
        HudView view = new HudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        // 1. Completely empty HUD -> zero LocalBlur and zero anchors
        view.update(HudState.EMPTY, HudStrings.ENGLISH_DEFAULT);
        RecordingCanvas emptyCanvas = new RecordingCanvas();
        ui.render(emptyCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(localBlurs(emptyCanvas).isEmpty(), "HudState.EMPTY must emit 0 LocalBlur commands");
        assertTrue(anchorBounds(emptyCanvas).isEmpty(), "HudState.EMPTY must emit 0 AnchorMarkers");

        // 2. F3 debug HUD open + empty status effects + empty boss bars + null scoreboard + hidden offhand + hidden hotbar
        HudState f3HiddenHotbar = new HudState(
            new TelemetryData(true, true, 100, 64, -200, "Plains", "12:00", WeatherKind.CLEAR, 1L),
            new VitalsData(true, true, 20, 20, 20, 0, HeartStyle.NORMAL, false, false, 0f, 0, 20, false, 300, 300, false, 0, 0, false),
            new HotbarData(false, 0, false, false, 0f),
            new ContextualBarData(ContextualBarMode.EXPERIENCE, 0.5f, 5, true, List.of()),
            List.of(),
            List.of(),
            null,
            new CrosshairData(true, 1f, false, false),
            MessageOverlayData.EMPTY
        );
        view.update(f3HiddenHotbar, HudStrings.ENGLISH_DEFAULT);
        RecordingCanvas f3NoHotbarCanvas = new RecordingCanvas();
        ui.render(f3NoHotbarCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(
            localBlurs(f3NoHotbarCanvas).isEmpty(),
            "F3 debug open with all optional panels inactive and hotbar hidden must emit 0 LocalBlur commands"
        );

        // 3. Hotbar visible ONLY (telemetry disabled, empty effects/bosses, empty scoreboard entries, hidden offhand)
        HudState hotbarOnly = new HudState(
            new TelemetryData(false, false, 100, 64, -200, "Plains", "12:00", WeatherKind.CLEAR, 1L),
            f3HiddenHotbar.vitals(),
            new HotbarData(true, 0, false, false, 0f),
            f3HiddenHotbar.contextualBar(),
            List.of(),
            List.of(),
            new ScoreboardData("Empty", List.of()),
            f3HiddenHotbar.crosshair(),
            MessageOverlayData.EMPTY
        );
        view.update(hotbarOnly, HudStrings.ENGLISH_DEFAULT);
        RecordingCanvas hotbarOnlyCanvas = new RecordingCanvas();
        ui.render(hotbarOnlyCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(
            0,
            localBlurs(hotbarOnlyCanvas).size(),
            "Hotbar-only HUD must emit 0 LocalBlur commands (bottom blur removed)"
        );

        // 4. Minimap active -> coordinates card suppressed automatically while Weather card remains active
        HudState full = fullActiveHudState();
        assertTrue(view.update(full, HudStrings.ENGLISH_DEFAULT));
        RecordingCanvas fullCanvas = new RecordingCanvas();
        ui.render(fullCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(6, localBlurs(fullCanvas).size());
        long layoutsBeforeMinimap = ui.layoutCount();

        HudState withMinimap = new HudState(
            new TelemetryData(true, false, 1783, 152, -624, "Windswept Hills", "09:42", WeatherKind.CLEAR, 14L, 0.25f, false),
            full.vitals(),
            full.hotbar(),
            full.contextualBar(),
            full.statusEffects(),
            full.bossBars(),
            full.scoreboard(),
            full.crosshair(),
            full.messages()
        );
        assertTrue(view.update(withMinimap, HudStrings.ENGLISH_DEFAULT), "Hiding coordinates for minimap is structural");
        RecordingCanvas minimapCanvas = new RecordingCanvas();
        ui.render(minimapCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(layoutsBeforeMinimap + 1L, ui.layoutCount(), "Minimap coordinates toggle must execute 1 layout");
        assertEquals(5, localBlurs(minimapCanvas).size(), "Active minimap must hide coordinates card LocalBlur while preserving weather");
        assertTrue(
            minimapCanvas.commands().stream()
                .filter(DrawCommand.Icon.class::isInstance)
                .map(DrawCommand.Icon.class::cast)
                .noneMatch(ic -> ic.icon() == io.github.richasy.rodel.ui.core.scene.IconId.COMPASS
                    || ic.icon() == io.github.richasy.rodel.ui.core.scene.IconId.MOUNTAIN),
            "Active minimap must suppress compass and biome icons"
        );
    }

    @Test
    void survivalVitalsEmitExactHudVitalPayloadsAcrossAllSpriteStates() {
        HudView view = new HudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        Set<HudVitalSprite> observed = EnumSet.noneOf(HudVitalSprite.class);

        // Scenario 1: Normal full/half/empty hearts + absorption full/half + armor full/half/empty
        //             + normal food full/half/empty + mount full/half + air full/popping
        VitalsData combo = new VitalsData(
            true, true,
            13, 13, 20, 3, // 6 full, 1 half, 3 empty + 1 abs full, 1 abs half
            HeartStyle.NORMAL, false, false, 0f,
            11, // 5 full, 1 half, 4 empty armor
            15, false, // 7 full, 1 half, 2 empty food
            271, 300, true, // 9 full + 1 popping air bubbles
            15, 20, true // 7 full, 1 half, 2 empty mount hearts
        );
        RecordingCanvas comboCanvas = renderVitals(view, ui, combo);
        List<DrawCommand.Custom> comboCmds = vitalCommands(comboCanvas);
        assertFalse(comboCmds.isEmpty());
        for (DrawCommand.Custom cmd : comboCmds) {
            HudVitalPayload payload = assertInstanceOf(HudVitalPayload.class, cmd.payload());
            assertEquals(ThemeMode.DARK, payload.themeMode());
            assertTrue(payload.use3dAtlas());
            assertEquals(20f, cmd.bounds().width(), 0.01f);
            assertEquals(20f, cmd.bounds().height(), 0.01f);
            observed.add(payload.sprite());
        }

        // Verify stacked armor, mount, and air rows do not overlap vertically.
        List<Rect> armorRects = rectsFor(comboCmds, HudVitalSprite.ARMOR_FULL);
        List<Rect> heartRects = rectsFor(comboCmds, HudVitalSprite.HEART_FULL);
        List<Rect> foodRects = rectsFor(comboCmds, HudVitalSprite.FOOD_FULL);
        List<Rect> mountRects = rectsFor(comboCmds, HudVitalSprite.HEART_MOUNT_FULL);
        List<Rect> airRects = rectsFor(comboCmds, HudVitalSprite.AIR_FULL);
        assertTrue(armorRects.getFirst().bottom() <= heartRects.getFirst().y(), "Armor row must stack above hearts");
        assertTrue(mountRects.getFirst().bottom() <= foodRects.getFirst().y(), "Mount health must stack above hunger");
        assertTrue(airRects.getFirst().bottom() <= mountRects.getFirst().y(), "Air bubbles must stack above mount health");

        // Scenario 2: Hurt blink flash (full flash, half flash, blinking empty) + Hunger effect (full/half)
        VitalsData hurtAndHunger = new VitalsData(
            true, false,
            6, 13, 20, 0, // health 6 -> slots 0..2 full; displayHealth 13 -> slots 3..5 full flash, slot 6 half flash, 7..9 blinking empty
            HeartStyle.NORMAL, true, false, 0f,
            0,
            13, true,
            300, 300, false,
            0, 0, false
        );
        RecordingCanvas hurtCanvas = renderVitals(view, ui, hurtAndHunger);
        for (DrawCommand.Custom cmd : vitalCommands(hurtCanvas)) {
            HudVitalPayload payload = assertInstanceOf(HudVitalPayload.class, cmd.payload());
            assertFalse(payload.use3dAtlas());
            observed.add(payload.sprite());
        }

        // Scenario 3: Hardcore, Poison, Wither, Frozen styles (each full + half)
        for (HeartStyle style : List.of(HeartStyle.HARDCORE, HeartStyle.POISON, HeartStyle.WITHER, HeartStyle.FROZEN)) {
            VitalsData styled = new VitalsData(
                true, true,
                5, 5, 10, 0,
                style, false, false, 0f,
                0, 20, false,
                300, 300, false,
                0, 0, false
            );
            RecordingCanvas c = renderVitals(view, ui, styled);
            for (DrawCommand.Custom cmd : vitalCommands(c)) {
                observed.add(((HudVitalPayload) cmd.payload()).sprite());
            }
        }

        // Scenario 3b: Peripheral cards use crisp flat filled Fluent icons (Weather, Compass, Mountain,
        // Status Effects, and Scoreboard Trophy) instead of 3D voxel models.
        Set<io.github.richasy.rodel.ui.core.scene.IconId> observedPeripheralIcons = EnumSet.noneOf(
            io.github.richasy.rodel.ui.core.scene.IconId.class
        );
        for (var sample : List.of(
            new TelemetryData(true, false, 10, 80, -20, "Plains", "10:00", WeatherKind.CLEAR, 4L, 0.25f),
            new TelemetryData(true, false, 10, 80, -20, "Plains", "22:00", WeatherKind.CLEAR, 4L, 0.75f),
            new TelemetryData(true, false, 10, 80, -20, "Plains", "14:00", WeatherKind.RAIN, 4L, 0.35f),
            new TelemetryData(true, false, 10, 80, -20, "Plains", "16:00", WeatherKind.THUNDER, 4L, 0.45f)
        )) {
            HudState teleState = new HudState(
                sample,
                VitalsData.EMPTY,
                HotbarData.EMPTY,
                ContextualBarData.EMPTY,
                List.of(
                    new StatusEffectEntry("effect.minecraft.speed", "Speed", "II", "2:14", false, true, false),
                    new StatusEffectEntry("effect.minecraft.regeneration", "Regeneration", "", "0:07", true, true, false),
                    new StatusEffectEntry("effect.minecraft.weakness", "Weakness", "", "1:13", false, false, false)
                ),
                List.of(),
                new ScoreboardData("Alpine SMP", List.of(new ScoreboardEntry("Alex", "1240"))),
                CrosshairData.EMPTY,
                MessageOverlayData.EMPTY
            );
            view.update(teleState, new HudStrings("Clear", "Rain", "Storm", "Day %s", "\u221e"));
            RecordingCanvas tc = new RecordingCanvas();
            ui.render(tc, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            for (DrawCommand.Custom cmd : vitalCommands(tc)) {
                observed.add(((HudVitalPayload) cmd.payload()).sprite());
            }
            for (DrawCommand cmd : tc.commands()) {
                if (cmd instanceof DrawCommand.Icon ic && ic.filled()) {
                    observedPeripheralIcons.add(ic.icon());
                }
            }
        }
        assertEquals("Day 7", new HudStrings("Clear", "Rain", "Storm", "Day %s", "\u221e").formatDay(7));
        assertEquals("Day 7", HudStrings.ENGLISH_DEFAULT.formatDay(7));
        assertEquals(
            EnumSet.of(
                io.github.richasy.rodel.ui.core.scene.IconId.THEME_LIGHT,
                io.github.richasy.rodel.ui.core.scene.IconId.THEME_DARK,
                io.github.richasy.rodel.ui.core.scene.IconId.WEATHER_RAIN,
                io.github.richasy.rodel.ui.core.scene.IconId.WEATHER_STORM,
                io.github.richasy.rodel.ui.core.scene.IconId.COMPASS,
                io.github.richasy.rodel.ui.core.scene.IconId.MOUNTAIN,
                io.github.richasy.rodel.ui.core.scene.IconId.FLASH,
                io.github.richasy.rodel.ui.core.scene.IconId.HEART,
                io.github.richasy.rodel.ui.core.scene.IconId.WARNING,
                io.github.richasy.rodel.ui.core.scene.IconId.TROPHY
            ),
            observedPeripheralIcons,
            "Peripheral HUD cards must emit flat filled Fluent icons across weather, coords, effects, and scoreboard"
        );

        Set<HudVitalSprite> expectedVitals = EnumSet.allOf(HudVitalSprite.class);
        expectedVitals.remove(HudVitalSprite.TELEMETRY_COMPASS);
        expectedVitals.remove(HudVitalSprite.TELEMETRY_SUN);
        expectedVitals.remove(HudVitalSprite.TELEMETRY_RAIN);
        expectedVitals.remove(HudVitalSprite.TELEMETRY_STORM);
        assertEquals(
            expectedVitals,
            observed,
            "All 28 survival vital 3D sprites must be emitted"
        );

        // Scenario 4: Low-health vertical pulse moves hearts in normal Dark mode and snaps in reduced motion & HC
        VitalsData pulsing = new VitalsData(
            true, true,
            4, 4, 20, 0,
            HeartStyle.NORMAL, false, true, 1.2f,
            0, 20, false,
            300, 300, false,
            0, 0, false
        );
        ui.motion().setReducedMotion(false);
        ui.setTheme(RodelThemes.DARK);
        List<Rect> normalPulseRects = rectsFor(vitalCommands(renderVitals(view, ui, pulsing)), HudVitalSprite.HEART_FULL);
        assertNotEquals(
            normalPulseRects.get(0).y(),
            normalPulseRects.get(1).y(),
            "Low-health pulse should apply staggered vertical offset across hearts when motion is enabled"
        );

        ui.motion().setReducedMotion(true);
        List<Rect> reducedPulseRects = rectsFor(vitalCommands(renderVitals(view, ui, pulsing)), HudVitalSprite.HEART_FULL);
        assertEquals(
            reducedPulseRects.get(0).y(),
            reducedPulseRects.get(1).y(),
            0.001f,
            "Low-health pulse must snap flat under reduced motion"
        );

        // Scenario 5: Sculpted golden saturation micro-bar + held-food restoration preview (0 extra Taffy layouts)
        VitalsData satBase = new VitalsData(
            true, true,
            15, 15, 20, 0,
            HeartStyle.NORMAL, false, false, 0f,
            10, 15, false,
            300, 300, false,
            0, 0, false,
            true, 5.0f, 15, 5.0f, 0f
        );
        RecordingCanvas satBaseCanvas = renderVitals(view, ui, satBase);
        assertSharpCorners(satBaseCanvas, "SaturationBase");
        long baseFoodCount = vitalCommands(satBaseCanvas).stream()
            .filter(c -> {
                HudVitalSprite sp = ((HudVitalPayload) c.payload()).sprite();
                return sp == HudVitalSprite.FOOD_FULL || sp == HudVitalSprite.FOOD_HALF || sp == HudVitalSprite.FOOD_EMPTY;
            })
            .count();
        assertEquals(10, baseFoodCount, "Expected exactly 10 food sprites without held food");

        long layoutsBeforeSatUpdate = ui.layoutCount();
        VitalsData satPreview = new VitalsData(
            true, true,
            15, 15, 20, 0,
            HeartStyle.NORMAL, false, false, 0f,
            10, 15, false,
            300, 300, false,
            0, 0, false,
            true, 5.0f, 20, 17.8f, 0.75f
        );
        RecordingCanvas satPreviewCanvas = renderVitals(view, ui, satPreview);
        assertSharpCorners(satPreviewCanvas, "SaturationPreview");
        assertEquals(
            layoutsBeforeSatUpdate,
            ui.layoutCount(),
            "Saturation and food-preview updates must trigger 0 extra Taffy layouts"
        );
        long previewFoodCount = vitalCommands(satPreviewCanvas).stream()
            .filter(c -> {
                HudVitalSprite sp = ((HudVitalPayload) c.payload()).sprite();
                return sp == HudVitalSprite.FOOD_FULL || sp == HudVitalSprite.FOOD_HALF || sp == HudVitalSprite.FOOD_EMPTY;
            })
            .count();
        assertEquals(
            13,
            previewFoodCount,
            "Expected 10 base food icons + 3 ghosted food-preview overlays for restoring food 15 -> 20"
        );
    }

    @Test
    void hotbarAndConditionalOffhandEmitExactAnchorMarkerBoundsAndSpringSelection() {
        HudView view = new HudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        // 1. Hotbar only (offhand hidden)
        HudState noOffhand = new HudState(
            TelemetryData.EMPTY,
            VitalsData.EMPTY,
            new HotbarData(true, 0, false, false, 0f),
            ContextualBarData.EMPTY,
            List.of(),
            List.of(),
            null,
            CrosshairData.EMPTY,
            MessageOverlayData.EMPTY
        );
        view.update(noOffhand, HudStrings.ENGLISH_DEFAULT);
        RecordingCanvas c1 = new RecordingCanvas();
        ui.render(c1, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Map<String, Rect> anchors1 = anchorBounds(c1);
        assertEquals(9, anchors1.size(), "Expected exactly 9 hotbar anchors when offhand is hidden");
        assertFalse(anchors1.containsKey(HudView.ANCHOR_OFFHAND));

        float expectedSlot0X = (VIEWPORT_W - HudView.CORE_WIDTH) * 0.5f;
        float expectedSlotY = VIEWPORT_H - 12f - 4.0f - HudView.HOTBAR_SLOT_SIZE;
        for (int i = 0; i < 9; i++) {
            Rect slot = anchors1.get(HudView.ANCHOR_HOTBAR_PREFIX + i);
            assertNotNull(slot, "Missing anchor for hotbar slot " + i);
            assertEquals(
                expectedSlot0X + i * (HudView.HOTBAR_SLOT_SIZE + HudView.HOTBAR_SLOT_GAP),
                slot.x(),
                0.5f,
                "Hotbar slot " + i + " X mismatch"
            );
            assertEquals(expectedSlotY, slot.y(), 0.5f, "Hotbar slot " + i + " Y mismatch");
            assertEquals(HudView.HOTBAR_SLOT_SIZE, slot.width(), 0.01f);
            assertEquals(HudView.HOTBAR_SLOT_SIZE, slot.height(), 0.01f);
        }

        // 2. Offhand visible on LEFT — 9 hotbar slots must stay pixel-exact centered!
        HudState leftOffhand = new HudState(
            TelemetryData.EMPTY,
            VitalsData.EMPTY,
            new HotbarData(true, 4, true, false, 0f),
            ContextualBarData.EMPTY,
            List.of(),
            List.of(),
            null,
            CrosshairData.EMPTY,
            MessageOverlayData.EMPTY
        );
        view.update(leftOffhand, HudStrings.ENGLISH_DEFAULT);
        RecordingCanvas c2 = new RecordingCanvas();
        ui.render(c2, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Map<String, Rect> anchors2 = anchorBounds(c2);
        assertEquals(10, anchors2.size());
        Rect offhandLeft = anchors2.get(HudView.ANCHOR_OFFHAND);
        assertNotNull(offhandLeft);
        assertEquals(HudView.HOTBAR_SLOT_SIZE, offhandLeft.width(), 0.01f);
        assertEquals(HudView.HOTBAR_SLOT_SIZE, offhandLeft.height(), 0.01f);
        assertEquals(expectedSlotY, offhandLeft.y(), 0.5f);
        assertTrue(offhandLeft.right() < anchors2.get("hud_hotbar_0").x(), "Left offhand must sit left of slot 0");
        assertEquals(expectedSlot0X, anchors2.get("hud_hotbar_0").x(), 0.5f, "Hotbar must stay dead-center with left offhand");

        // 3. Offhand visible on RIGHT — 9 hotbar slots must STILL stay pixel-exact centered!
        HudState rightOffhand = new HudState(
            TelemetryData.EMPTY,
            VitalsData.EMPTY,
            new HotbarData(true, 4, true, true, 4f),
            ContextualBarData.EMPTY,
            List.of(),
            List.of(),
            null,
            CrosshairData.EMPTY,
            MessageOverlayData.EMPTY
        );
        view.update(rightOffhand, HudStrings.ENGLISH_DEFAULT);
        RecordingCanvas c3 = new RecordingCanvas();
        ui.render(c3, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Map<String, Rect> anchors3 = anchorBounds(c3);
        assertEquals(10, anchors3.size());
        Rect offhandRight = anchors3.get(HudView.ANCHOR_OFFHAND);
        assertNotNull(offhandRight);
        assertEquals(expectedSlotY, offhandRight.y(), 0.5f);
        assertTrue(offhandRight.x() > anchors3.get("hud_hotbar_8").right(), "Right offhand must sit right of slot 8");
        assertEquals(expectedSlot0X, anchors3.get("hud_hotbar_0").x(), 0.5f, "Hotbar must stay dead-center with right offhand");

        // 4. Selection spring glides visually toward new slot across ticks with 0 extra Taffy layouts
        long layoutsBeforeSpring = ui.layoutCount();
        HudState selectSlot8 = new HudState(
            TelemetryData.EMPTY,
            VitalsData.EMPTY,
            new HotbarData(true, 8, true, true, 8f),
            ContextualBarData.EMPTY,
            List.of(),
            List.of(),
            null,
            CrosshairData.EMPTY,
            MessageOverlayData.EMPTY
        );
        assertFalse(view.update(selectSlot8, HudStrings.ENGLISH_DEFAULT));
        RecordingCanvas midSpring = new RecordingCanvas();
        ui.render(midSpring, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect midActive = findRaisedActiveSlotRect(midSpring);
        assertNotNull(midActive);
        assertTrue(
            midActive.x() < anchors3.get("hud_hotbar_8").x(),
            "Active slot bevel should spring progressively rather than teleporting on the first frame"
        );

        for (int i = 0; i < 60; i++) {
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        RecordingCanvas settledSpring = new RecordingCanvas();
        ui.render(settledSpring, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect settledActive = findRaisedActiveSlotRect(settledSpring);
        assertNotNull(settledActive);
        assertEquals(anchors3.get("hud_hotbar_8").x() - 2.0f, settledActive.x(), 0.5f, "Spring must settle centered on slot 8");
        assertEquals(layoutsBeforeSpring, ui.layoutCount(), "Spring animation must trigger 0 extra Taffy layouts");
    }

    @Test
    void hudSourcesContainZeroHardcodedHexColorsAndZeroNonZeroCornerRadius() throws Exception {
        Path hudDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens", "hud");
        assertTrue(Files.isDirectory(hudDir), "Expected HUD source directory: " + hudDir);
        try (Stream<Path> paths = Files.walk(hudDir)) {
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

    private static RecordingCanvas renderVitals(HudView view, UiRoot ui, VitalsData vitals) {
        HudState state = new HudState(
            TelemetryData.EMPTY,
            vitals,
            HotbarData.EMPTY,
            ContextualBarData.EMPTY,
            List.of(),
            List.of(),
            null,
            CrosshairData.EMPTY,
            MessageOverlayData.EMPTY
        );
        view.update(state, HudStrings.ENGLISH_DEFAULT);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        return canvas;
    }

    private static List<Rect> rectsFor(List<DrawCommand.Custom> commands, HudVitalSprite sprite) {
        return commands.stream()
            .filter(c -> ((HudVitalPayload) c.payload()).sprite() == sprite)
            .map(DrawCommand.Custom::bounds)
            .toList();
    }

    private static Rect findRaisedActiveSlotRect(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .filter(s -> s.fillTop() == RodelThemes.DARK.editorialCta().fillTop()
                && Math.abs(s.bounds().width() - (HudView.HOTBAR_SLOT_SIZE + 4f)) < 0.5f
                && Math.abs(s.bounds().height() - 3.0f) < 0.5f)
            .map(DrawCommand.Surface::bounds)
            .findFirst()
            .orElse(null);
    }
}
