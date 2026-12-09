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
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenState.BadgeKind;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenState.IdentityBadge;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.DifficultyOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.GameModeOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.MultiplayerScopeOption;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogState;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import io.github.richasy.rodel.ui.screens.system.DisconnectedState;
import io.github.richasy.rodel.ui.screens.system.DisconnectedView;
import io.github.richasy.rodel.ui.screens.system.ExternalLinkDialogState;
import io.github.richasy.rodel.ui.screens.system.ExternalLinkDialogView;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingView;
import io.github.richasy.rodel.ui.screens.system.LoadingDioramaNode;
import io.github.richasy.rodel.ui.screens.system.PopupDialogState;
import io.github.richasy.rodel.ui.screens.system.PopupDialogView;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import io.github.richasy.rodel.ui.screens.worlds.GameRuleEntryModel;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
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
    void pauseDrawerScrollsAllLeftControlsUniformlyOnShortViewportWithManyModActions() {
        AtomicInteger quitClicks = new AtomicInteger();
        List<PauseAction> modActions = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            modActions.add(PauseAction.of("mod-action-" + i, "Mod Entry " + i, null, IconId.PACK, () -> {}));
        }
        PauseScreenState state = new PauseScreenState(
            true,
            "Singleplayer",
            "Modded Creative World",
            null,
            List.of(new IdentityBadge("Creative", BadgeKind.ACCENT, IconId.SPARKLE)),
            PauseAction.of("pause-return", "Back to Game", "ESC", IconId.PLAY, () -> {}),
            modActions,
            PauseAction.critical("pause-disconnect", "Save & Quit to Title", null, IconId.EXIT, true, null, quitClicks::incrementAndGet),
            0.97,
            v -> {},
            ThemeMode.DARK,
            () -> {},
            PauseStrings.englishDefaults()
        );

        Box root = PauseScreenView.compose(state, 1280f, 560f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        PauseScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 560f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        UiNode<?> scrollNode = ui.findById("pause-drawer-scroll");
        assertInstanceOf(ScrollArea.class, scrollNode);
        ScrollArea scroll = (ScrollArea) scrollNode;
        UiNode<?> disconnect = ui.findById("pause-disconnect");
        assertNotNull(disconnect);
        assertTrue(disconnect.isDescendantOf(scroll), "Quit button must live inside the unified left ScrollArea");
        assertTrue(scroll.maxScrollY() > 0f, "12 mod actions on 560px viewport must engage unified scrolling");

        scroll.setScrollY(scroll.maxScrollY());
        ui.render(new RecordingCanvas(), 1280f, 560f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect discBounds = disconnect.bounds();
        assertTrue(
            discBounds.bottom() <= scroll.bounds().bottom() + 1f,
            "After scrolling to bottom, Quit button must be completely visible inside drawer viewport: "
                + discBounds + " vs " + scroll.bounds()
        );
        clickCenter(ui, disconnect);
        assertEquals(1, quitClicks.get());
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
        LivingBackdropNode woBackdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("world-options-backdrop"));
        assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, woBackdrop.style());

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
        LivingBackdropNode confirmBackdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("confirm-backdrop"));
        assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, confirmBackdrop.style());

        AbstractButtonNode<?> acceptBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("confirm-accept"));
        BevelButton cancelBtn = (BevelButton) ui.findById("confirm-cancel");
        assertNotNull(acceptBtn);
        assertNotNull(cancelBtn);
        assertNotNull(ui.findById("confirm-warning"));
        // Footer buttons must evenly divide full width with Cancel always on the right.
        assertEquals(acceptBtn.bounds().width(), cancelBtn.bounds().width(), 1.5f,
            "ConfirmDialog footer buttons must evenly divide footer width");
        assertTrue(acceptBtn.bounds().right() < cancelBtn.bounds().x(),
            "ConfirmDialog Cancel button must always sit on the right");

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
        LivingBackdropNode discBackdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("disconnected-backdrop"));
        assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, discBackdrop.style());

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

    // =========================================================================
    // 5. Batch 1 — Safety, External Links, Death, Live Game Rules, Restrictions & Status/Loading
    // =========================================================================

    @Test
    void confirmDialogSupportsEyebrowAndOptInCheckboxForSafetyScreen() {
        AtomicInteger confirms = new AtomicInteger();
        AtomicInteger cancels = new AtomicInteger();

        ConfirmDialogState state = new ConfirmDialogState(
            IconId.SHIELD,
            "Online Safety",
            "Caution: Third-Party Online Play",
            "Online play is offered by third-party servers.",
            ConfirmDialogState.NoticeTone.WARNING,
            null,
            null,
            "Do not show this screen again",
            false,
            "Proceed",
            "Back",
            false,
            true,
            0,
            confirms::incrementAndGet,
            cancels::incrementAndGet
        );

        Box root = ConfirmDialogView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.LIGHT);
        ConfirmDialogView.registerShortcuts(ui, state);
        ConfirmDialogView.playEntrance(root, ui.motion(), true, false);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertNotNull(ui.findById("confirm-eyebrow"));
        Checkbox checkbox = assertInstanceOf(Checkbox.class, ui.findById("confirm-checkbox"));
        assertFalse(state.isCheckboxChecked());
        clickCenter(ui, checkbox);
        assertTrue(state.isCheckboxChecked());

        clickCenter(ui, ui.findById("confirm-accept"));
        assertEquals(1, confirms.get());
        clickCenter(ui, ui.findById("confirm-cancel"));
        assertEquals(1, cancels.get());
    }

    @Test
    void externalLinkDialogCopiesWithoutClosingAndDividesFooterEvenly() {
        AtomicReference<String> clipboard = new AtomicReference<>("");
        AtomicInteger openClicks = new AtomicInteger();
        AtomicInteger cancelClicks = new AtomicInteger();

        ExternalLinkDialogState state = new ExternalLinkDialogState(
            ExternalLinkDialogState.Tone.UNTRUSTED,
            IconId.WARNING,
            "Untrusted Link",
            "Are you sure you want to open the following website?",
            null,
            "https://example.invalid/very/long/path?token=abcdef",
            "Verify Destination",
            "Never open links from people that you don't trust!",
            "Yes",
            "Copy Link",
            "Copied",
            "No",
            true,
            openClicks::incrementAndGet,
            cancelClicks::incrementAndGet,
            null
        );

        Box root = ExternalLinkDialogView.compose(state, 1280f, 720f);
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
        ExternalLinkDialogView.registerShortcuts(ui, state);
        ExternalLinkDialogView.playEntrance(root, ui.motion(), true, true);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        AbstractButtonNode<?> openBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("external-link-open"));
        BevelButton cancelBtn = assertInstanceOf(BevelButton.class, ui.findById("external-link-cancel"));
        BevelButton copyBtn = assertInstanceOf(BevelButton.class, ui.findById("external-link-copy"));
        assertEquals(openBtn.bounds().width(), cancelBtn.bounds().width(), 1.5f);
        assertTrue(openBtn.bounds().right() < cancelBtn.bounds().x());
        assertNotNull(ui.findById("external-link-notice"));

        ui.keyDown(KeyCode.ENTER, 0);
        assertEquals(1, openClicks.get());

        clickCenter(ui, copyBtn);
        assertEquals("https://example.invalid/very/long/path?token=abcdef", clipboard.get());
        assertEquals("Copied", copyBtn.label());
        assertEquals(0, cancelClicks.get(), "Copying a link must keep the confirmation dialog open");

        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(1, cancelClicks.get());
    }

    @Test
    void deathScreenHonorsLockoutInlineConfirmModalAndThemes() {
        AtomicInteger respawns = new AtomicInteger();
        AtomicInteger exitRequests = new AtomicInteger();
        AtomicInteger confirmedExits = new AtomicInteger();
        AtomicInteger confirmRespawns = new AtomicInteger();
        AtomicInteger linkClicks = new AtomicInteger();

        DeathScreenState state = new DeathScreenState(
            false,
            "Eliminated",
            "You Died!",
            "Steve fell from a high place",
            "Open Link",
            "Score",
            "1420",
            "Respawn",
            "Title Screen",
            true,
            "Draft Report",
            "Are you sure you want to quit?",
            "Return to title or respawn.",
            "Title Screen",
            "Respawn",
            2,
            respawns::incrementAndGet,
            exitRequests::incrementAndGet,
            confirmedExits::incrementAndGet,
            confirmRespawns::incrementAndGet,
            linkClicks::incrementAndGet
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = DeathScreenView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            DeathScreenView.playEntrance(root, ui.motion(), true);
            ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertNotNull(ui.findById("death-panel"));
            assertNotNull(ui.findById("death-draft-report-badge"));
        }

        Box root = DeathScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        DeathScreenView.playEntrance(root, ui.motion(), true);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        AbstractButtonNode<?> respawnBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("death-respawn"));
        BevelButton titleBtn = assertInstanceOf(BevelButton.class, ui.findById("death-title-btn"));
        assertFalse(respawnBtn.isEnabled());
        assertFalse(titleBtn.isEnabled());
        assertTrue(
            respawnBtn.bounds().right() < titleBtn.bounds().x(),
            "DeathScreen buttons must be arranged side-by-side horizontally, not stacked"
        );
        assertEquals(respawnBtn.bounds().y(), titleBtn.bounds().y(), 0.5f, "DeathScreen buttons must share baseline y");
        assertEquals(respawnBtn.bounds().height(), titleBtn.bounds().height(), 0.5f, "DeathScreen buttons must have equal height");
        assertEquals(respawnBtn.bounds().width(), titleBtn.bounds().width(), 1.0f, "DeathScreen buttons must have equal width");

        clickCenter(ui, ui.findById("death-cause-link"));
        assertEquals(1, linkClicks.get());

        state.tickDelay();
        assertFalse(respawnBtn.isEnabled());
        state.tickDelay();
        assertTrue(respawnBtn.isEnabled());
        assertTrue(titleBtn.isEnabled());

        // Inline delayed quit confirm modal
        DeathScreenView.openQuitConfirmModal(ui, state, 2);
        assertTrue(ui.overlays().isOpen(DeathScreenView.QUIT_CONFIRM_OVERLAY_ID));
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(state.isConfirmActionsEnabled());
        state.tickDelay();
        state.tickDelay();
        assertTrue(state.isConfirmActionsEnabled());
        state.invokeConfirmedExitToTitle();
        assertEquals(1, confirmedExits.get());
        ui.overlays().dismiss(DeathScreenView.QUIT_CONFIRM_OVERLAY_ID);

        // Clicking Respawn disables the button immediately to avoid duplicate packets
        clickCenter(ui, respawnBtn);
        assertEquals(1, respawns.get());
        assertFalse(respawnBtn.isEnabled());
    }

    @Test
    void deathTitleConfirmViewHonorsLockoutOrnamentAndThemes() {
        AtomicInteger accepts = new AtomicInteger();
        AtomicInteger cancels = new AtomicInteger();

        ConfirmDialogState state = new ConfirmDialogState(
            IconId.WARNING,
            "Leave World",
            "Are you sure you want to quit?",
            "Return to the Title Screen now, or respawn directly back into your world.",
            ConfirmDialogState.NoticeTone.CRITICAL,
            null,
            null,
            null,
            false,
            "Title Screen",
            "Respawn",
            true,
            true,
            2,
            accepts::incrementAndGet,
            cancels::incrementAndGet
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = DeathScreenView.composeTitleConfirm(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            DeathScreenView.playTitleConfirmEntrance(root, ui.motion(), true, true);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertNotNull(ui.findById("death-title-confirm-panel"));
            if (theme.isHighContrast()) {
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
            } else {
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Custom c
                        && io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload.EFFECT_ID.equals(c.effectId())
                ));
            }
        }

        Box root = DeathScreenView.composeTitleConfirm(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        ConfirmDialogView.registerShortcuts(ui, state);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        AbstractButtonNode<?> acceptBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("death-title-confirm-accept"));
        BevelButton cancelBtn = assertInstanceOf(BevelButton.class, ui.findById("death-title-confirm-cancel"));
        assertFalse(acceptBtn.isEnabled());
        assertFalse(cancelBtn.isEnabled());
        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(0, cancels.get(), "Esc must remain blocked during 20-tick anti-misclick lockout");

        state.tickDelay();
        state.tickDelay();
        assertTrue(acceptBtn.isEnabled());
        assertTrue(cancelBtn.isEnabled());
        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(1, cancels.get());
        clickCenter(ui, acceptBtn);
        assertEquals(1, accepts.get());
    }

    @Test
    void popupDialogSupportsBannerTextureDynamicButtonsShortcutsAndThemes() {
        AtomicInteger primaryClicks = new AtomicInteger();
        AtomicInteger secondaryClicks = new AtomicInteger();
        AtomicInteger dismisses = new AtomicInteger();

        PopupDialogState bannerState = new PopupDialogState(
            PopupDialogState.Tone.INFO,
            IconId.INFO,
            "Minecraft Realms",
            "Realms Update Available",
            new TextureHandle("test_popup_banner", 130, 64),
            List.of("Explore newly curated templates.", "Your existing realms stay intact."),
            List.of(
                new PopupDialogState.ActionButton("0", "Learn More", PopupDialogState.ButtonStyle.PRIMARY, primaryClicks::incrementAndGet),
                new PopupDialogState.ActionButton("1", "OK", PopupDialogState.ButtonStyle.SECONDARY, secondaryClicks::incrementAndGet)
            ),
            500f,
            dismisses::incrementAndGet
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = PopupDialogView.compose(bannerState, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            PopupDialogView.playEntrance(root, ui.motion(), true, true);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertNotNull(ui.findById("popup-panel"));
            assertNotNull(ui.findById("popup-banner-image"));
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Texture t && "test_popup_banner".equals(t.handle().id())
            ));
        }

        Box root = PopupDialogView.compose(bannerState, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        PopupDialogView.registerShortcuts(ui, bannerState);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        ui.keyDown(KeyCode.ENTER, 0);
        assertEquals(1, primaryClicks.get());
        clickCenter(ui, ui.findById("popup-action-1"));
        assertEquals(1, secondaryClicks.get());
        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(1, dismisses.get());

        // 4-action popup renders cleanly in a 2-column grid without collapsing widths.
        PopupDialogState fourBtnState = new PopupDialogState(
            PopupDialogState.Tone.WARNING,
            IconId.WARNING,
            "Warning",
            "Choose Action",
            null,
            List.of("Pick one of four options."),
            List.of(
                new PopupDialogState.ActionButton("0", "Reset", PopupDialogState.ButtonStyle.CRITICAL, () -> {}),
                new PopupDialogState.ActionButton("1", "Backup", PopupDialogState.ButtonStyle.SECONDARY, () -> {}),
                new PopupDialogState.ActionButton("2", "Export", PopupDialogState.ButtonStyle.SECONDARY, () -> {}),
                new PopupDialogState.ActionButton("3", "Cancel", PopupDialogState.ButtonStyle.SECONDARY, () -> {})
            ),
            480f,
            () -> {}
        );
        Box gridRoot = PopupDialogView.compose(fourBtnState, 1280f, 720f);
        UiRoot gridUi = new UiRoot(gridRoot);
        gridUi.setTheme(RodelThemes.DARK);
        gridUi.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect r0 = gridUi.findById("popup-action-0").bounds();
        Rect r2 = gridUi.findById("popup-action-2").bounds();
        assertTrue(r2.y() > r0.bottom(), "4-button popup must wrap into two balanced rows");
        assertEquals(r0.width(), r2.width(), 1.5f);
    }

    @Test
    void inWorldGameRulesSupportsAsyncLoadValidationDirtyTrackingAndDiscardPrompt() {
        AtomicBoolean keepInv = new AtomicBoolean(false);
        AtomicReference<String> tickSpeed = new AtomicReference<>("3");
        AtomicInteger applied = new AtomicInteger();
        AtomicInteger discarded = new AtomicInteger();

        GameRuleEntryModel boolRule = GameRuleEntryModel.boolRule(
            "keepInventory", "player", "Player", "Keep inventory after death", null, false, false,
            keepInv::get, keepInv::set, () -> !keepInv.get(), () -> keepInv.set(false), "keepInventory"
        );
        GameRuleEntryModel intRule = GameRuleEntryModel.intRule(
            "randomTickSpeed", "updates", "World updates", "Random tick speed", null, false, 3,
            tickSpeed::get,
            s -> s.matches("\\d+") ? null : "Invalid integer",
            tickSpeed::set,
            () -> "3".equals(tickSpeed.get()),
            () -> tickSpeed.set("3"),
            "randomTickSpeed"
        );

        InWorldGameRulesState state = new InWorldGameRulesState(
            true,
            List.of(),
            () -> (keepInv.get() ? 1 : 0) + ("3".equals(tickSpeed.get()) ? 0 : 1),
            () -> keepInv.get() || !"3".equals(tickSpeed.get()),
            applied::incrementAndGet,
            discarded::incrementAndGet,
            () -> {
                keepInv.set(false);
                tickSpeed.set("3");
            },
            InWorldGameRulesStrings.englishDefaults()
        );

        // Loading phase disables Done while keeping Cancel usable
        Box loadingRoot = InWorldGameRulesView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(loadingRoot);
        ui.setTheme(RodelThemes.DARK);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("gamerules-loading-card").isVisible());
        assertFalse(assertInstanceOf(AbstractButtonNode.class, ui.findById("gamerules-done")).isEnabled());

        // Server response loads live rules
        state.setRulesLoaded(List.of(boolRule, intRule));
        Box loadedRoot = InWorldGameRulesView.compose(state, 1280f, 720f);
        ui.setRoot(loadedRoot);
        RecordingCanvas loadedCanvas = new RecordingCanvas();
        ui.render(loadedCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertFalse(ui.findById("gamerules-loading-card").isVisible());
        UiNode<?> catCombo = ui.findById("gamerules-category-combo");
        UiNode<?> searchInput = ui.findById("gamerules-search");
        UiNode<?> revertAllBtn = ui.findById("gamerules-revert-all");
        assertEquals(catCombo.bounds().height(), searchInput.bounds().height(), 0.5f, "ComboBox and SearchBox must share exact height");
        assertEquals(searchInput.bounds().height(), revertAllBtn.bounds().height(), 0.5f, "SearchBox and Reset button must share exact height");
        assertEquals(catCombo.bounds().y(), searchInput.bounds().y(), 0.5f, "Toolbar controls must align on y");
        assertEquals(searchInput.bounds().y(), revertAllBtn.bounds().y(), 0.5f, "Toolbar controls must align on y");
        assertTrue(
            loadedCanvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Acrylic ac && ac.bounds().equals(catCombo.bounds())
            ),
            "Frosted category ComboBox must emit Acrylic matching frosted SearchBox"
        );
        AbstractButtonNode<?> doneBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("gamerules-done"));
        assertTrue(doneBtn.isEnabled());

        // Invalid int disables Done
        state.setRuleInvalid("randomTickSpeed", true);
        assertFalse(doneBtn.isEnabled());
        state.setRuleInvalid("randomTickSpeed", false);
        assertTrue(doneBtn.isEnabled());

        // Pending change triggers inline discard modal on Cancel
        keepInv.set(true);
        state.syncView();
        state.invokeCancelOrBack();
        assertTrue(ui.overlays().isOpen(InWorldGameRulesView.DISCARD_DIALOG_ID));
        assertEquals(0, discarded.get());
        ui.overlays().dismiss(InWorldGameRulesView.DISCARD_DIALOG_ID);

        clickCenter(ui, doneBtn);
        assertEquals(1, applied.get());
    }

    @Test
    void restrictionsViewRendersBothClearAndRestrictedStatesCleanly() {
        AtomicInteger actionClicks = new AtomicInteger();
        AtomicInteger closeClicks = new AtomicInteger();

        RestrictionsState clearState = new RestrictionsState(
            List.of(),
            List.of(
                new RestrictionsState.PermissionEntry("send_messages", "You can send chat messages", true),
                new RestrictionsState.PermissionEntry("send_commands", "You can send commands", true)
            ),
            closeClicks::incrementAndGet,
            RestrictionsStrings.englishDefaults()
        );
        Box clearRoot = RestrictionsView.compose(clearState, 1280f, 720f);
        UiRoot ui = new UiRoot(clearRoot);
        ui.setTheme(RodelThemes.LIGHT);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("restrictions-clear-bar"));
        assertNull(ui.findById("restrictions-active-group"));

        RestrictionsState restrictedState = new RestrictionsState(
            List.of(new RestrictionsState.RestrictionEntry(
                "chat_disabled",
                "Chat is restricted in client settings.",
                "Go to Chat Settings",
                actionClicks::incrementAndGet
            )),
            List.of(
                new RestrictionsState.PermissionEntry("send_messages", "You can't send chat messages", false)
            ),
            closeClicks::incrementAndGet,
            RestrictionsStrings.englishDefaults()
        );
        Box restrictedRoot = RestrictionsView.compose(restrictedState, 1280f, 720f);
        ui.setRoot(restrictedRoot);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas restrictedCanvas = new RecordingCanvas();
        ui.render(restrictedCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        UiNode<?> permsGroup = ui.findById("restrictions-permissions-group");
        assertNotNull(permsGroup);
        Rect cardRect = permsGroup.bounds();
        boolean edgeToEdgeDivider = restrictedCanvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().height() - 1f) < 0.1f
                && Math.abs(s.bounds().x() - (cardRect.x() + 1f)) < 0.5f
                && Math.abs(s.bounds().width() - (cardRect.width() - 2f)) < 0.5f
        );
        assertTrue(edgeToEdgeDivider, "SettingGroupCard dividers must span border-to-border cleanly");

        clickCenter(ui, ui.findById("restriction-action-chat_disabled"));
        assertEquals(1, actionClicks.get());
        assertNotNull(ui.findById("restrictions-status-badge"));
        clickCenter(ui, ui.findById("restrictions-back"));
        assertEquals(1, closeClicks.get());
    }

    @Test
    void statusProgressAndLevelLoadingViewsRenderAcrossModesAndThemes() {
        AtomicInteger cancelClicks = new AtomicInteger();
        StatusProgressState statusState = new StatusProgressState(
            IconId.SERVER,
            "Multiplayer Connection",
            "Connecting to the server",
            null,
            null,
            StatusProgressState.Mode.INDETERMINATE,
            0f,
            true,
            "Cancel",
            true,
            null,
            true,
            cancelClicks::incrementAndGet
        );

        Box statusRoot = StatusProgressView.compose(statusState, 1280f, 720f);
        UiRoot ui = new UiRoot(statusRoot);
        ui.setTheme(RodelThemes.DARK);
        StatusProgressView.registerShortcuts(ui, statusState);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        statusState.updateStatus("Loading", "Preparing chunks", StatusProgressState.Mode.DETERMINATE, 0.65f);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("status-progress-percent").isVisible());
        clickCenter(ui, ui.findById("status-progress-action"));
        assertEquals(1, cancelClicks.get());

        // Level loading with live chunk grid across Dark, Light, and High-Contrast
        LevelLoadingState loadingState = new LevelLoadingState(
            LevelLoadingState.DimensionStyle.STANDARD,
            "World Loading",
            "Loading terrain",
            "Preparing spawn chunks",
            true,
            0.42f
        );
        byte[] stages = new byte[25];
        for (int i = 0; i < stages.length; i++) {
            stages[i] = (byte) (i % 11);
        }
        loadingState.updateFrame(
            LevelLoadingState.DimensionStyle.STANDARD,
            "World Loading",
            "Preparing spawn chunks",
            true,
            0.42f,
            new LevelLoadingState.ChunkGridSnapshot(5, stages, true)
        );
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box loadRoot = LevelLoadingView.compose(loadingState, 1280f, 720f);
            UiRoot loadUi = new UiRoot(loadRoot);
            loadUi.setTheme(theme);
            LevelLoadingView.playEntrance(loadRoot, loadUi.motion(), true, true);
            RecordingCanvas loadCanvas = new RecordingCanvas();
            loadUi.render(loadCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertNull(loadUi.findById("level-loading-panel"), "LevelLoadingView must be frameless without an outer dialog shell");
            UiNode<?> diorama = loadUi.findById("level-loading-diorama");
            assertNotNull(diorama);
            assertTrue(diorama.isVisible());
            assertTrue(loadUi.findById("level-loading-backdrop").isVisible());
            assertEquals(
                640f,
                diorama.bounds().x() + diorama.bounds().width() * 0.5f,
                1.5f,
                "3D loading diorama must be horizontally centered"
            );
            assertTrue(
                loadCanvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Custom custom
                        && LoadingDioramaNode.EFFECT_ID.equals(custom.effectId())
                        && custom.payload() instanceof LoadingDioramaNode.Payload
                ),
                "LevelLoadingView must emit 3D progressive loading diorama custom effect"
            );
        }

        // Portal transit hides LivingBackdropNode so Mojang's Nether/End portal shader shines through
        loadingState.updateFrame(
            LevelLoadingState.DimensionStyle.END_PORTAL,
            "End Transit",
            "Synchronizing world state",
            false,
            0f,
            null
        );
        Box portalRoot = LevelLoadingView.compose(loadingState, 1280f, 720f);
        UiRoot portalUi = new UiRoot(portalRoot);
        portalUi.setTheme(RodelThemes.DARK);
        RecordingCanvas portalCanvas = new RecordingCanvas();
        portalUi.render(portalCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(portalUi.findById("level-loading-backdrop").isVisible());
        assertTrue(portalUi.findById("level-loading-diorama").isVisible());
        assertTrue(
            portalCanvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Custom custom
                    && custom.payload() instanceof LoadingDioramaNode.Payload p
                    && p.style() == LevelLoadingState.DimensionStyle.END_PORTAL
            ),
            "Portal transit must switch 3D diorama style to END_PORTAL"
        );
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
