package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerHubState;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerHubView;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerStrings;
import io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsState;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsView;
import io.github.richasy.rodel.ui.screens.pause.DeathScreenState;
import io.github.richasy.rodel.ui.screens.pause.DeathScreenView;
import io.github.richasy.rodel.ui.screens.pause.StatsState;
import io.github.richasy.rodel.ui.screens.pause.StatsView;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import io.github.richasy.rodel.ui.screens.worlds.WorldEntryModel;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubState;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubStrings;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class CommonStageTest {

    @Test
    void livingBackdropEmitsCalibratedPayloadsAndHonorsHighContrastAndReducedMotion() {
        for (LivingBackdropNode.Style style : LivingBackdropNode.Style.values()) {
            LivingBackdropNode backdrop = new LivingBackdropNode(style).id("stage-bg");
            UiRoot ui = new UiRoot(Ui.box().fillSize().children(backdrop));
            ui.setTheme(RodelThemes.DARK);
            ui.pointerMoved(1100f, 600f);

            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
            ui.render(canvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);

            DrawCommand.Custom custom = canvas.commands().stream()
                .filter(DrawCommand.Custom.class::isInstance)
                .map(DrawCommand.Custom.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing custom atmosphere command for " + style));
            assertEquals(ProgressiveAtmosphereNode.EFFECT_ID, custom.effectId());
            ProgressiveAtmosphereNode.Payload payload = assertInstanceOf(ProgressiveAtmosphereNode.Payload.class, custom.payload());
            assertFalse(payload.lightTheme());
            float expectedMode = switch (style) {
                case LEFT_RAIL -> 1f;
                case CINEMATIC_STAGE -> 2f;
                case FULLSCREEN_EXPAND -> 3f;
            };
            assertEquals(expectedMode, payload.styleMode());
            assertTrue(payload.timeSeconds() > 0f);

            // LEFT_RAIL and FULLSCREEN_EXPAND must emit ZERO full-width top ShadeGradient veil,
            // whereas CINEMATIC_STAGE renders the top atmospheric veil behind frameless top headers.
            boolean hasTopVeil = canvas.commands().stream().anyMatch(DrawCommand.ShadeGradient.class::isInstance);
            assertEquals(
                style == LivingBackdropNode.Style.CINEMATIC_STAGE,
                hasTopVeil,
                "Unexpected top ShadeGradient veil presence for " + style
            );

            // Light theme switches payload cleanly.
            ui.setTheme(RodelThemes.LIGHT);
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            ProgressiveAtmosphereNode.Payload lightPayload = canvas.commands().stream()
                .filter(DrawCommand.Custom.class::isInstance)
                .map(c -> (ProgressiveAtmosphereNode.Payload) ((DrawCommand.Custom) c).payload())
                .findFirst()
                .orElseThrow();
            assertTrue(lightPayload.lightTheme());

            // Reduced motion: zero parallax and zero breathing clock advance.
            LivingBackdropNode reducedBackdrop = new LivingBackdropNode(style);
            UiRoot reducedUi = new UiRoot(Ui.box().fillSize().children(reducedBackdrop));
            reducedUi.motion().setReducedMotion(true);
            reducedUi.setTheme(RodelThemes.DARK);
            reducedUi.pointerMoved(1200f, 680f);
            RecordingCanvas reducedCanvas = new RecordingCanvas();
            reducedUi.render(reducedCanvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
            reducedUi.render(reducedCanvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
            ProgressiveAtmosphereNode.Payload reducedPayload = reducedCanvas.commands().stream()
                .filter(DrawCommand.Custom.class::isInstance)
                .map(c -> (ProgressiveAtmosphereNode.Payload) ((DrawCommand.Custom) c).payload())
                .findFirst()
                .orElseThrow();
            assertEquals(0f, reducedPayload.timeSeconds(), 1e-5f);
            assertEquals(0f, reducedPayload.parallaxX(), 1e-5f);
            assertEquals(0f, reducedPayload.parallaxY(), 1e-5f);

            // High Contrast: solid theme.surface() with ZERO custom effect commands.
            ui.setTheme(RodelThemes.HIGH_CONTRAST);
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Custom.class::isInstance));
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.ShadeGradient g
                    && g.startColor() == RodelThemes.HIGH_CONTRAST.surface()
                    && g.endColor() == RodelThemes.HIGH_CONTRAST.surface()
            ));
        }
    }

    @Test
    void fullscreenExpandCurtainAnimatesMonotonicallyWithoutOvershootAndSnapsInHighContrast() {
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("expand-bg");
        UiRoot ui = new UiRoot(Ui.box().fillSize().children(backdrop));
        ui.setTheme(RodelThemes.DARK);

        backdrop.playCurtainEntrance(false);
        assertEquals(0f, backdrop.curtainProgress(), 1e-4f);

        RecordingCanvas canvas = new RecordingCanvas();
        float prev = 0f;
        for (int i = 0; i < 35; i++) {
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            ProgressiveAtmosphereNode.Payload payload = canvas.commands().stream()
                .filter(DrawCommand.Custom.class::isInstance)
                .map(c -> (ProgressiveAtmosphereNode.Payload) ((DrawCommand.Custom) c).payload())
                .findFirst()
                .orElseThrow();
            assertEquals(3f, payload.styleMode());
            assertTrue(payload.curtainProgress() >= prev - 1e-4f, "Curtain expansion must be monotonic");
            assertTrue(payload.curtainProgress() <= 1.0001f, "Critically damped curtain must never overshoot 1.0");
            prev = payload.curtainProgress();
        }
        assertEquals(1f, backdrop.curtainProgress(), 0.005f, "Curtain must settle to 1.0 cleanly");

        // High Contrast immediately snaps curtain to 1.0.
        backdrop.playCurtainEntrance(false);
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1f, backdrop.curtainProgress(), 1e-4f);

        // Return retraction on ProgressiveAtmosphereNode (SIDEBAR) sweeps mode 3.0 smoothly 1 -> 0 then lands on mode 1.0.
        ProgressiveAtmosphereNode sidebarAtmos = new ProgressiveAtmosphereNode().palette(0xC6080D14, 0xFFFFFF, 1f);
        UiRoot titleUi = new UiRoot(Ui.box().fillSize().children(sidebarAtmos));
        titleUi.setTheme(RodelThemes.DARK);
        sidebarAtmos.playRetractFromFullscreen(1f, false);
        assertTrue(sidebarAtmos.isRetractingFromFullscreen());

        float prevRetract = 1f;
        for (int i = 0; i < 12; i++) {
            canvas.clear();
            titleUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            ProgressiveAtmosphereNode.Payload p = canvas.commands().stream()
                .filter(DrawCommand.Custom.class::isInstance)
                .map(c -> (ProgressiveAtmosphereNode.Payload) ((DrawCommand.Custom) c).payload())
                .findFirst()
                .orElseThrow();
            assertEquals(3f, p.styleMode(), "SIDEBAR return retraction must sweep FULLSCREEN_EXPAND mode 3.0");
            assertTrue(p.curtainProgress() <= prevRetract + 1e-4f, "Retraction curtain must decrease monotonically");
            prevRetract = p.curtainProgress();
        }
        for (int i = 0; i < 20; i++) {
            canvas.clear();
            titleUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertFalse(sidebarAtmos.isRetractingFromFullscreen(), "Retraction must settle cleanly back to resting SIDEBAR");
        ProgressiveAtmosphereNode.Payload settled = canvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(c -> (ProgressiveAtmosphereNode.Payload) ((DrawCommand.Custom) c).payload())
            .findFirst()
            .orElseThrow();
        assertEquals(1f, settled.styleMode(), "Settled SIDEBAR backdrop must return cleanly to mode 1.0");
        assertEquals(1f, settled.curtainProgress(), 1e-4f);
    }

    @Test
    void screenMotionPlayWorkbenchEntranceChoreographsThreeLayersAndSnapsWhenInstant() {
        Box header = Ui.box().height(68f);
        Box leftPane = Ui.box().width(220f);
        Box mainStage = Ui.box().grow(1f);
        UiRoot ui = new UiRoot(Ui.column().fillSize().children(header, Ui.row().grow(1f).children(leftPane, mainStage)));

        ScreenMotion.playWorkbenchEntrance(ui.motion(), header, leftPane, mainStage, false);
        assertEquals(0f, header.visual().offsetX(), 1e-4f);
        assertEquals(-8f, header.visual().offsetY(), 1e-4f);
        assertEquals(0f, header.visual().opacity(), 1e-4f);

        assertEquals(-14f, leftPane.visual().offsetX(), 1e-4f);
        assertEquals(0f, leftPane.visual().offsetY(), 1e-4f);
        assertEquals(0f, leftPane.visual().opacity(), 1e-4f);

        assertEquals(0f, mainStage.visual().offsetX(), 1e-4f);
        assertEquals(12f, mainStage.visual().offsetY(), 1e-4f);
        assertEquals(0f, mainStage.visual().opacity(), 1e-4f);

        RecordingCanvas canvas = new RecordingCanvas();
        for (int i = 0; i < 40; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertFalse(ui.motion().isAnimating());
        assertEquals(0f, header.visual().offsetY(), 1e-3f);
        assertEquals(0f, leftPane.visual().offsetX(), 1e-3f);
        assertEquals(0f, mainStage.visual().offsetY(), 1e-3f);
        assertEquals(1f, mainStage.visual().opacity(), 1e-3f);

        // Instant mode snaps everything immediately to identity.
        ScreenMotion.playWorkbenchEntrance(ui.motion(), header, leftPane, mainStage, true);
        assertFalse(ui.motion().isAnimating());
        assertEquals(0f, header.visual().offsetY(), 1e-5f);
        assertEquals(0f, leftPane.visual().offsetX(), 1e-5f);
        assertEquals(0f, mainStage.visual().offsetY(), 1e-5f);
        assertEquals(1f, header.visual().opacity(), 1e-5f);
    }

    @Test
    void editorialHeaderBuildsFramelessFloatingHeaderInWideAndCompactModes() {
        AtomicInteger backClicks = new AtomicInteger();
        AtomicInteger themeClicks = new AtomicInteger();

        for (boolean compact : List.of(false, true)) {
            TextInput search = Ui.searchBox("Filter...").frosted(true).width(220f);
            Box header = EditorialHeader.builder("Settings")
                .id("test-header")
                .compact(compact)
                .eyebrow("Minecraft · Preferences")
                .badge(Ui.badge("Vulkan", Badge.Tone.ACCENT))
                .backButton("hdr-back", "Back", backClicks::incrementAndGet)
                .rightAction(search)
                .themeToggle("hdr-theme", true, "Light theme", themeClicks::incrementAndGet)
                .bottomHairline(true)
                .build();

            UiRoot ui = new UiRoot(Ui.column().fillSize().children(header));
            ui.setTheme(RodelThemes.DARK);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

            float expectedHeight = (compact ? EditorialHeader.COMPACT_HEIGHT : EditorialHeader.WIDE_HEIGHT) + 1f;
            assertEquals(expectedHeight, header.bounds().height(), 0.5f);

            // Header wrapper must remain transparent (no solid opaque top bar slab covering header bounds).
            assertTrue(canvas.commands().stream().noneMatch(
                cmd -> cmd instanceof DrawCommand.Surface s && s.bounds().equals(header.bounds())
            ), "EditorialHeader must float transparently without an opaque background slab");

            // Uppercase eyebrow in full theme.muted() color + bold headline.
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Text t
                    && "MINECRAFT · PREFERENCES".equals(t.text())
                    && t.color() == RodelThemes.DARK.muted()
            ));
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Text t && "Settings".equals(t.text())
            ));

            // Frosted SearchBox emits Acrylic.
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Acrylic ac && ac.bounds().equals(search.bounds())
            ));

            // Back button and theme toggle are 38x38 lifting MINIMAL_ICON EditorialButtons.
            EditorialButton backBtn = assertInstanceOf(EditorialButton.class, ui.findById("hdr-back"));
            EditorialButton themeBtn = assertInstanceOf(EditorialButton.class, ui.findById("hdr-theme"));
            assertEquals(38f, backBtn.bounds().width(), 0.5f);
            assertEquals(38f, backBtn.bounds().height(), 0.5f);
            assertEquals(38f, themeBtn.bounds().width(), 0.5f);
            assertEquals(38f, themeBtn.bounds().height(), 0.5f);

            backBtn.triggerClick();
            themeBtn.triggerClick();
            EditorialHeader.syncThemeToggle(themeBtn, false, "Dark theme");
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Icon ic && ic.icon() == IconId.THEME_DARK
            ));
        }

        assertEquals(2, backClicks.get());
        assertEquals(2, themeClicks.get());
    }

    @Test
    void frostedOrnamentSlabUnifiesBothGlassModesAndSuppressesOrnamentsInHighContrast() {
        for (FrostedOrnamentSlab.GlassMode mode : FrostedOrnamentSlab.GlassMode.values()) {
            FrostedOrnamentSlab slab = new FrostedOrnamentSlab()
                .glassMode(mode)
                .motif(ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL, ContainerOrnamentPayload.ROLE_HERO)
                .topCrownBar(true)
                .size(320f, 180f);
            UiRoot ui = new UiRoot(Ui.box().fillSize().children(slab));
            RecordingCanvas canvas = new RecordingCanvas();

            ui.setTheme(RodelThemes.DARK);
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(hasOrnamentMotif(canvas, ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL));
            if (mode == FrostedOrnamentSlab.GlassMode.ACRYLIC) {
                assertTrue(canvas.commands().stream().anyMatch(DrawCommand.Acrylic.class::isInstance));
            } else {
                assertTrue(canvas.commands().stream().anyMatch(DrawCommand.LocalBlur.class::isInstance));
            }

            ui.setTheme(RodelThemes.LIGHT);
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(hasOrnamentMotif(canvas, ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL));

            ui.setTheme(RodelThemes.HIGH_CONTRAST);
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertFalse(hasAnyOrnament(canvas), "High-Contrast must emit zero decorative ornaments");
            assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));
            assertTrue(canvas.commands().stream().noneMatch(DrawCommand.LocalBlur.class::isInstance));
        }
    }

    @Test
    void pregameAndProgressionHeroSurfacesEmitExpectedMotifsAndRespectHighContrast() {
        // 1. MultiplayerHub showcase pane -> MOTIF_NETWORK_SIGNAL
        MultiplayerHubState mpState = new MultiplayerHubState(
            List.of(new ServerEntryModel(
                "srv-1",
                "Alpine SMP",
                "play.alpine.invalid",
                "Architectural Survival",
                "Online",
                "26.3",
                false,
                ServerEntryModel.PingState.SUCCESSFUL,
                24L,
                18,
                100,
                List.of("Richasy", "Alex"),
                ServerEntryModel.PACK_POLICY_PROMPT,
                0,
                null,
                "alpine"
            )),
            "srv-1",
            "26.3",
            false,
            ThemeMode.DARK,
            () -> {},
            () -> {},
            () -> {},
            id -> {},
            addr -> {},
            form -> {},
            edit -> {},
            id -> {},
            (id, pol) -> {},
            (id, delta) -> {},
            MultiplayerStrings.englishDefaults()
        );
        assertViewMotifAndHcSuppression(
            MultiplayerHubView.compose(mpState, 1280f, 720f),
            ContainerOrnamentPayload.MOTIF_NETWORK_SIGNAL
        );

        // 2. WorldHub Continue Spotlight hero card -> MOTIF_STUDIO_DRAFTING (ROLE_SUPPORT)
        WorldHubState worldState = new WorldHubState(
            List.of(new WorldEntryModel(
                "fjord-hc",
                "Fjord Hardcore",
                1_750_000_000_000L,
                "Today",
                "26.3",
                "hardcore",
                "Hardcore",
                true,
                false,
                false,
                false,
                false,
                true,
                false,
                false,
                "Play",
                true,
                true,
                true,
                true,
                null,
                "fjord hardcore"
            )),
            "fjord-hc",
            false,
            ThemeMode.DARK,
            "26.3",
            () -> {},
            () -> {},
            () -> {},
            id -> {},
            (id, name) -> {},
            id -> {},
            id -> {},
            id -> {},
            id -> {},
            id -> {},
            WorldHubStrings.englishDefaults()
        );
        assertViewMotifAndHcSuppression(
            WorldHubView.compose(worldState, 1280f, 720f),
            ContainerOrnamentPayload.MOTIF_STUDIO_DRAFTING
        );

        // 3. AdvancementsView -> MOTIF_ADVANCEMENT_STAR
        AdvancementsState advState = new AdvancementsState(
            List.of(new AdvancementsState.TabEntry(
                "story",
                "Story",
                "minecraft:grass_block",
                1,
                1,
                List.of(new AdvancementsState.NodeEntry(
                    "story/root",
                    null,
                    "Minecraft",
                    "The heart of the game",
                    "minecraft:grass_block",
                    AdvancementsState.NodeType.CHALLENGE,
                    0f,
                    0f,
                    true,
                    true,
                    1.0f,
                    "1/1",
                    false
                ))
            )),
            "story",
            AdvancementsState.Strings.englishDefaults(),
            id -> {},
            () -> {}
        );
        assertViewMotifAndHcSuppression(
            AdvancementsView.compose(advState, 1280f, 720f),
            ContainerOrnamentPayload.MOTIF_ADVANCEMENT_STAR
        );

        // 4. StatsView KPI cards -> MOTIF_ADVANCEMENT_STAR
        StatsState statsState = new StatsState(
            false,
            List.of(new StatsState.KpiCard("play", IconId.CLOCK, "Play Time", "42h")),
            List.of(new StatsState.GeneralStatEntry("stat.play", "Time Played", "42h", 42)),
            List.of(),
            List.of(),
            StatsState.Strings.englishDefaults(),
            () -> {}
        );
        assertViewMotifAndHcSuppression(
            StatsView.compose(statsState, 1280f, 720f),
            ContainerOrnamentPayload.MOTIF_ADVANCEMENT_STAR
        );

        // 5. DeathScreenView dossier panel -> MOTIF_DEATH_OBELISK
        DeathScreenState deathState = new DeathScreenState(
            false,
            "GAME OVER",
            "YOU DIED",
            "Player fell from a high place",
            null,
            "Score",
            "1280",
            "Respawn",
            "Title Screen",
            false,
            null,
            "Confirm Exit",
            "Return to Title?",
            "Title Screen",
            "Respawn",
            0,
            () -> {},
            () -> {},
            () -> {},
            () -> {},
            null
        );
        assertViewMotifAndHcSuppression(
            DeathScreenView.compose(deathState, 1280f, 720f),
            ContainerOrnamentPayload.MOTIF_DEATH_OBELISK
        );
    }

    private static void assertViewMotifAndHcSuppression(Box view, int expectedMotifId) {
        UiRoot ui = new UiRoot(view);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.setTheme(RodelThemes.DARK);
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(
            hasOrnamentMotif(canvas, expectedMotifId),
            "Expected ornament motif " + expectedMotifId + " in Dark theme"
        );

        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        canvas.clear();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(hasAnyOrnament(canvas), "High-Contrast must suppress all ornament payloads");
    }

    private static boolean hasOrnamentMotif(RecordingCanvas canvas, int motifId) {
        return canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Custom c
                && ContainerOrnamentPayload.EFFECT_ID.equals(c.effectId())
                && c.payload() instanceof ContainerOrnamentPayload p
                && p.motifId() == motifId
        );
    }

    private static boolean hasAnyOrnament(RecordingCanvas canvas) {
        return canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Custom c
                && ContainerOrnamentPayload.EFFECT_ID.equals(c.effectId())
        );
    }
}
