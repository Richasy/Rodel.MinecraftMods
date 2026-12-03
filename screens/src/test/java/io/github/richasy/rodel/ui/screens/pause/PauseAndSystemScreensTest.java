package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenState.BadgeKind;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenState.IdentityBadge;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.DifficultyOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.GameModeOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.MultiplayerScopeOption;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogState;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import io.github.richasy.rodel.ui.screens.system.DisconnectedState;
import io.github.richasy.rodel.ui.screens.system.DisconnectedView;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

final class PauseAndSystemScreensTest {
    private static final Pattern HEX_COLOR_LITERAL = Pattern.compile("0[xX][0-9a-fA-F]{6,8}");

    private static void clickCenter(UiRoot ui, UiNode<?> node) {
        Rect b = node.bounds();
        assertFalse(b.isEmpty(), "Expected non-empty bounds for node " + node.id());
        float cx = b.x() + b.width() * 0.5f;
        float cy = b.y() + b.height() * 0.5f;
        ui.pointerMoved(cx, cy);
        ui.pointerDown(cx, cy, 0);
        ui.pointerUp(cx, cy, 0);
    }

    // =========================================================================
    // 1. In-Game Pause Drawer Tests
    // =========================================================================

    @Test
    void pauseDrawerRendersAcrossThemesAndLeavesLiveWorldClear() {
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            PauseScreenState state = samplePauseState(
                true,
                0.75,
                new AtomicReference<>(0.75),
                new AtomicInteger(),
                new AtomicInteger(),
                new AtomicInteger(),
                theme.mode() == ThemeMode.LIGHT ? ThemeMode.LIGHT : ThemeMode.DARK
            );

            Box root = PauseScreenView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            PauseScreenView.playEntrance(root, ui.motion(), theme.isHighContrast());

            RecordingCanvas canvas = new RecordingCanvas();
            for (int i = 0; i < 30; i++) {
                canvas.clear();
                ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            }

            UiNode<?> drawer = ui.findById("pause-drawer");
            assertNotNull(drawer);
            assertTrue(drawer.bounds().right() < 1280f * 0.40f,
                "Drawer should keep right ~70% of live world unobstructed: " + drawer.bounds());

            if (theme.isHighContrast()) {
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));
                assertTrue(canvas.commands().stream().noneMatch(
                    cmd -> cmd instanceof DrawCommand.Custom c && ProgressiveAtmosphereNode.EFFECT_ID.equals(c.effectId())
                ));
            } else {
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Custom c && ProgressiveAtmosphereNode.EFFECT_ID.equals(c.effectId())
                ), "Expected 4-level Vulkan progressive blur veil for " + theme.mode());
            }
        }
    }

    @Test
    void pauseDrawerVolumeSliderMuteToggleAndActionCallbacksWork() {
        AtomicReference<Double> observedVolume = new AtomicReference<>(0.8);
        AtomicInteger returnClicks = new AtomicInteger();
        AtomicInteger quitClicks = new AtomicInteger();
        AtomicInteger settingsClicks = new AtomicInteger();

        PauseScreenState state = samplePauseState(
            true,
            0.8,
            observedVolume,
            returnClicks,
            quitClicks,
            settingsClicks,
            ThemeMode.DARK
        );

        Box root = PauseScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        PauseScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Return to Game & Quit & Settings callbacks
        clickCenter(ui, ui.findById("pause-return"));
        assertEquals(1, returnClicks.get());

        clickCenter(ui, ui.findById("pause-settings"));
        assertEquals(1, settingsClicks.get());

        clickCenter(ui, ui.findById("pause-disconnect"));
        assertEquals(1, quitClicks.get());

        // Mute button toggles to 0.0 and restores previous non-zero volume on second click
        UiNode<?> muteBtn = ui.findById("pause-volume-mute");
        Slider slider = (Slider) ui.findById("pause-volume-slider");
        assertNotNull(muteBtn);
        assertNotNull(slider);
        assertEquals(0.8, slider.value(), 1e-4);

        clickCenter(ui, muteBtn);
        assertTrue(state.isMuted());
        assertEquals(0.0, observedVolume.get(), 1e-4);
        assertEquals(0.0, slider.value(), 1e-4);

        clickCenter(ui, muteBtn);
        assertFalse(state.isMuted());
        assertEquals(0.8, observedVolume.get(), 1e-4);
        assertEquals(0.8, slider.value(), 1e-4);

        // Direct slider interaction updates state & callback
        Rect sr = slider.bounds();
        ui.pointerDown(sr.x() + 40f, sr.y() + sr.height() * 0.5f, 0);
        ui.pointerUp(sr.x() + 40f, sr.y() + sr.height() * 0.5f, 0);
        assertTrue(observedVolume.get() > 0.0 && observedVolume.get() < 0.8);
    }

    @Test
    void pauseOnlyModeRendersUnobtrusiveMinimalBadge() {
        PauseScreenState state = samplePauseState(
            false,
            1.0,
            new AtomicReference<>(1.0),
            new AtomicInteger(),
            new AtomicInteger(),
            new AtomicInteger(),
            ThemeMode.DARK
        );
        Box root = PauseScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertNotNull(ui.findById("pause-minimal-badge"));
        assertNull(ui.findById("pause-drawer"));
        assertFalse(ui.findById("pause-minimal-badge").bounds().isEmpty());
    }

    @Test
    void pauseAndSystemScreensContainZeroHardcodedHexColors() throws Exception {
        Path pauseDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens", "pause");
        Path systemDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens", "system");

        for (Path dir : List.of(pauseDir, systemDir)) {
            assertTrue(Files.isDirectory(dir), "Expected source directory " + dir.toAbsolutePath());
            try (Stream<Path> files = Files.list(dir)) {
                List<Path> javaFiles = files.filter(p -> p.toString().endsWith(".java")).toList();
                assertFalse(javaFiles.isEmpty());
                for (Path file : javaFiles) {
                    String content = Files.readString(file);
                    assertFalse(
                        HEX_COLOR_LITERAL.matcher(content).find(),
                        "Hardcoded hex color literal forbidden in " + file.getFileName()
                    );
                }
            }
        }
    }

    // =========================================================================
    // 2. World Options Screen Tests
    // =========================================================================

    @Test
    void worldOptionsSegmentedControlsPortValidationAndLockModalDriveApplyButton() {
        AtomicInteger applyClicks = new AtomicInteger();
        AtomicInteger gameRulesClicks = new AtomicInteger();
        WorldOptionsState state = new WorldOptionsState(
            "Alpine Valley",
            true,
            true,
            false,
            false,
            true,
            true,
            true,
            DifficultyOption.NORMAL,
            false,
            GameModeOption.SURVIVAL,
            GameModeOption.SURVIVAL,
            true,
            MultiplayerScopeOption.OFF,
            -1,
            25565,
            false,
            false,
            port -> port != 25566, // simulate port 25566 already in use
            () -> 25565,
            ThemeMode.DARK,
            () -> {},
            () -> {},
            applyClicks::incrementAndGet,
            gameRulesClicks::incrementAndGet,
            () -> {},
            WorldOptionsStrings.englishDefaults()
        );

        Box root = WorldOptionsView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        WorldOptionsView.playEntrance(root, ui.motion(), true);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        AbstractButtonNode<?> applyBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("world-options-apply"));
        TextInput portInput = (TextInput) ui.findById("world-options-port");
        ToggleSwitch guestCmds = (ToggleSwitch) ui.findById("world-options-guest-commands");
        @SuppressWarnings("unchecked")
        SegmentedControl<DifficultyOption> diffSeg = (SegmentedControl<DifficultyOption>) ui.findById("world-options-difficulty");
        assertNotNull(applyBtn);
        assertNotNull(portInput);
        assertNotNull(guestCmds);
        assertNotNull(diffSeg);

        // Initially clean -> Apply Changes disabled, port disabled because scope == OFF
        assertFalse(applyBtn.isEnabled());
        assertFalse(portInput.isEnabled());

        // Switching difficulty marks dirty -> Apply Changes enabled
        state.setWantedDifficulty(DifficultyOption.HARD);
        assertEquals(DifficultyOption.HARD, diffSeg.value());
        assertTrue(applyBtn.isEnabled());

        // Switching back to initial value clears dirty flag -> Apply disabled
        state.setWantedDifficulty(DifficultyOption.NORMAL);
        assertFalse(applyBtn.isEnabled());

        // Switching scope to LAN enables port & guest commands and makes form dirty
        state.setWantedMultiplayerScope(MultiplayerScopeOption.LAN);
        assertTrue(portInput.isEnabled());
        assertTrue(state.canEditGuestCommands());
        assertTrue(applyBtn.isEnabled());

        // Invalid port out of range -> red error & disables Apply
        state.setPortText("80");
        assertFalse(state.isPortValid());
        assertNotNull(portInput.effectiveError());
        assertFalse(applyBtn.isEnabled());

        // Non-numeric port -> invalid & disables Apply
        state.setPortText("abc");
        assertFalse(state.isPortValid());
        assertFalse(applyBtn.isEnabled());

        // Occupied port (25566) -> port unavailable error & disables Apply
        state.setPortText("25566");
        assertFalse(state.isPortValid());
        assertNotNull(portInput.effectiveError());
        assertFalse(applyBtn.isEnabled());

        // Valid available port -> clears error & re-enables Apply
        state.setPortText("25570");
        assertTrue(state.isPortValid());
        assertNull(portInput.effectiveError());
        assertEquals(25570, state.resolvedPort());
        assertTrue(applyBtn.isEnabled());

        // Clicking Lock Difficulty opens confirmation ModalDialog
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        clickCenter(ui, ui.findById("world-options-lock-difficulty"));
        assertTrue(ui.overlays().isOpen("world-options-lock-dialog"));

        // Confirming inside modal locks difficulty
        state.confirmLockDifficulty();
        ui.overlays().dismiss("world-options-lock-dialog");
        assertTrue(state.wantedDifficultyLocked());

        // Clicking Apply Changes fires callback
        clickCenter(ui, applyBtn);
        assertEquals(1, applyClicks.get());

        // Clicking Game Rules fires callback
        clickCenter(ui, ui.findById("world-options-gamerules"));
        assertEquals(1, gameRulesClicks.get());
    }

    // =========================================================================
    // 3. Unified Confirm Dialog Tests
    // =========================================================================

    @Test
    void confirmDialogSupportsDelayShortcutsWarningBannerAndCallbacks() {
        AtomicInteger confirms = new AtomicInteger();
        AtomicInteger cancels = new AtomicInteger();

        ConfirmDialogState state = new ConfirmDialogState(
            IconId.WARNING,
            "Delete World?",
            "\"Alpine Valley\" will be lost forever!\n(A long time!)",
            "Permanent Action",
            "Backups are not created automatically before deletion.",
            "Delete",
            "Cancel",
            true,
            2,
            confirms::incrementAndGet,
            cancels::incrementAndGet
        );

        Box root = ConfirmDialogView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        ConfirmDialogView.registerShortcuts(ui, state);
        ConfirmDialogView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        AbstractButtonNode<?> acceptBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("confirm-accept"));
        BevelButton cancelBtn = (BevelButton) ui.findById("confirm-cancel");
        assertNotNull(acceptBtn);
        assertNotNull(cancelBtn);
        assertNotNull(ui.findById("confirm-warning"));

        // While delayed, buttons and shortcuts are gated
        assertFalse(acceptBtn.isEnabled());
        assertFalse(cancelBtn.isEnabled());
        ui.keyDown(KeyCode.ENTER, 0);
        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(0, confirms.get());
        assertEquals(0, cancels.get());

        // After delay expires, buttons unlock and Enter/Esc work cleanly
        state.tickDelay();
        assertFalse(acceptBtn.isEnabled());
        state.tickDelay();
        assertTrue(acceptBtn.isEnabled());
        assertTrue(cancelBtn.isEnabled());

        ui.keyDown(KeyCode.ENTER, 0);
        assertEquals(1, confirms.get());

        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(1, cancels.get());

        clickCenter(ui, acceptBtn);
        assertEquals(2, confirms.get());

        clickCenter(ui, cancelBtn);
        assertEquals(2, cancels.get());
    }

    // =========================================================================
    // 4. Unified Disconnected Screen Tests
    // =========================================================================

    @Test
    void disconnectedViewCopiesErrorViaPlatformServicesAndInvokesActions() {
        AtomicReference<String> clipboard = new AtomicReference<>("");
        AtomicInteger backClicks = new AtomicInteger();
        AtomicInteger reportLinkClicks = new AtomicInteger();
        AtomicInteger openDirClicks = new AtomicInteger();

        String errorReason = "Internal Exception: java.io.IOException: Connection reset by peer\nPlease reconnect to the server.";
        DisconnectedState state = new DisconnectedState(
            "CONNECTION INTERRUPTED",
            "Connection Lost",
            errorReason,
            "Back to Server List",
            "Copy Error",
            "Copied",
            "Report to Server",
            "Open Report Directory",
            backClicks::incrementAndGet,
            reportLinkClicks::incrementAndGet,
            openDirClicks::incrementAndGet,
            null
        );

        Box root = DisconnectedView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setPlatformServices(new PlatformServices() {
            @Override
            public String getClipboard() {
                return clipboard.get();
            }

            @Override
            public void setClipboard(String text) {
                clipboard.set(text);
            }

            @Override
            public void setCursor(CursorShape shape) {}

            @Override
            public void updateTextInput(boolean active, @Nullable Rect logicalBounds) {}
        });
        ui.setTheme(RodelThemes.DARK);
        DisconnectedView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        BevelButton copyBtn = (BevelButton) ui.findById("disconnected-copy");
        assertNotNull(copyBtn);
        assertEquals("Copy Error", copyBtn.label());

        clickCenter(ui, copyBtn);
        assertEquals(errorReason, clipboard.get());
        assertTrue(state.copied().get());
        assertEquals("Copied", copyBtn.label());

        clickCenter(ui, ui.findById("disconnected-report-link"));
        assertEquals(1, reportLinkClicks.get());

        clickCenter(ui, ui.findById("disconnected-report-dir"));
        assertEquals(1, openDirClicks.get());

        clickCenter(ui, ui.findById("disconnected-back"));
        assertEquals(1, backClicks.get());
    }

    private static PauseScreenState samplePauseState(
        boolean showPauseMenu,
        double initialVolume,
        AtomicReference<Double> observedVolume,
        AtomicInteger returnClicks,
        AtomicInteger quitClicks,
        AtomicInteger settingsClicks,
        ThemeMode themeMode
    ) {
        return new PauseScreenState(
            showPauseMenu,
            "SINGLEPLAYER",
            "Alpine Valley",
            null,
            List.of(
                new IdentityBadge("Survival", BadgeKind.NEUTRAL, IconId.GAMEPAD),
                new IdentityBadge("Normal", BadgeKind.NEUTRAL, IconId.SHIELD),
                new IdentityBadge("Local", BadgeKind.SUCCESS, IconId.HOME)
            ),
            PauseAction.of("pause-return", "Back to Game", "ESC", IconId.PLAY, returnClicks::incrementAndGet),
            List.of(
                PauseAction.of("pause-settings", "Options", null, IconId.SETTINGS, settingsClicks::incrementAndGet),
                PauseAction.of("pause-world-options", "World Options", null, IconId.WORLD, () -> {}),
                PauseAction.of("pause-advancements", "Advancements", null, IconId.TROPHY, () -> {}),
                PauseAction.of("pause-stats", "Statistics", null, IconId.STATS, () -> {})
            ),
            PauseAction.critical("pause-disconnect", "Save & Quit to Title", null, IconId.EXIT, true, null, quitClicks::incrementAndGet),
            initialVolume,
            observedVolume::set,
            themeMode,
            () -> {},
            PauseStrings.englishDefaults()
        );
    }
}
