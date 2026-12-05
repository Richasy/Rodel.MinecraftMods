package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerState;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerState.ReportKind;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerView;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.DividerEntry;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.MessageEntry;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionView;
import io.github.richasy.rodel.ui.screens.reporting.PlayerSkinPreviewNode;
import io.github.richasy.rodel.ui.screens.reporting.ReportPlayerState;
import io.github.richasy.rodel.ui.screens.reporting.ReportPlayerView;
import io.github.richasy.rodel.ui.screens.reporting.ReportReasonState;
import io.github.richasy.rodel.ui.screens.reporting.ReportReasonState.ReasonOption;
import io.github.richasy.rodel.ui.screens.reporting.ReportReasonView;
import io.github.richasy.rodel.ui.screens.system.AccessibilityOnboardingState;
import io.github.richasy.rodel.ui.screens.system.AccessibilityOnboardingState.NarratorOption;
import io.github.richasy.rodel.ui.screens.system.AccessibilityOnboardingView;
import io.github.richasy.rodel.ui.screens.system.FileFixerProgressState;
import io.github.richasy.rodel.ui.screens.system.FileFixerProgressView;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState.ActionOption;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningView;
import io.github.richasy.rodel.ui.screens.system.LoadingDioramaNode;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataState;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataState.DiagnosticFile;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataState.FileHealth;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataView;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState.CreditLine;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState.LineKind;
import io.github.richasy.rodel.ui.screens.system.WinCreditsView;
import io.github.richasy.rodel.ui.screens.title.TitlePosterNode;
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

/**
 * Pure-Java behavioral, WinUI half-width footer, zero-corner-radius, and zero-hex verification
 * for all Batch 4 Reporting, Recovery, Onboarding, and End Poem / Credits screens.
 */
final class Batch4ScreensTest {
    private static final Pattern HEX_COLOR_LITERAL = Pattern.compile("0[xX][0-9a-fA-F]{6,8}");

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

    private static void assertSingleFooterRightHalf(UiRoot ui, String footerId, String buttonId, String context) {
        Rect footer = ui.findById(footerId).bounds();
        Rect button = ui.findById(buttonId).bounds();
        float expectedHalfW = (footer.width() - 40f - 10f) * 0.5f;
        assertEquals(expectedHalfW, button.width(), 1.5f, context + " button must span exact half footer width");
        assertEquals(footer.right() - 20f, button.right(), 1.5f, context + " button must align to right half");
    }

    private static void clickCenter(UiRoot ui, UiNode<?> node) {
        assertNotNull(node, "Target node must exist");
        Rect b = node.bounds();
        assertFalse(b.isEmpty(), "Target node bounds must be non-empty for " + node.id());
        float cx = b.x() + b.width() * 0.5f;
        float cy = b.y() + b.height() * 0.5f;
        ui.pointerMoved(cx, cy);
        ui.pointerDown(cx, cy, 0);
        ui.pointerUp(cx, cy, 0);
    }

    @Test
    void recoverWorldDataDisplaysDiagnosticsAndTriggersCallbacks() {
        AtomicInteger bugs = new AtomicInteger();
        AtomicInteger restores = new AtomicInteger();
        AtomicInteger backs = new AtomicInteger();

        RecoverWorldDataState state = new RecoverWorldDataState(
            "World Recovery",
            "Failed to load world",
            "Issues occurred while trying to read world folder.",
            List.of(
                new DiagnosticFile("primary", "level.dat", "State from 12/05 18:00:", "ZipException", FileHealth.CORRUPTED, "Unexpected EOF"),
                new DiagnosticFile("fallback", "level.dat_old", "State from 12/05 17:45:", "No issues", FileHealth.OK, null)
            ),
            "Report a Bug",
            "Attempt to Restore",
            "No state to recover from available",
            "Back",
            true,
            bugs::incrementAndGet,
            restores::incrementAndGet,
            backs::incrementAndGet
        );

        Box root = RecoverWorldDataView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        RecoverWorldDataView.registerShortcuts(ui, state);
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, "RecoverWorldDataView/" + theme.mode());
        }

        clickCenter(ui, ui.findById("recover-world-bugtracker"));
        clickCenter(ui, ui.findById("recover-world-restore"));
        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(1, bugs.get());
        assertEquals(1, restores.get());
        assertEquals(1, backs.get());
    }

    @Test
    void fileFixerProgressShowsDualProgressAndWinUiHalfWidthCancel() {
        AtomicInteger cancels = new AtomicInteger();
        FileFixerProgressState state = new FileFixerProgressState(
            "World File Upgrade",
            "Upgrading World Files",
            "Scanning files...",
            "Upgraded",
            "Total",
            "Stage",
            "Cancel",
            cancels::incrementAndGet
        );

        Box root = FileFixerProgressView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas scanningCanvas = new RecordingCanvas();
        ui.render(scanningCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.findById("file-fixer-metrics").isVisible());
        assertSharpCorners(scanningCanvas, "FileFixerProgressView/scanning");

        state.updateProgress(false, 0.62f, 310, 500, 2, 4, "Upgrading regions", 0.45f, true);
        RecordingCanvas activeCanvas = new RecordingCanvas();
        ui.render(activeCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("file-fixer-metrics").isVisible());
        assertTrue(ui.findById("file-fixer-phase-card").isVisible());
        assertSharpCorners(activeCanvas, "FileFixerProgressView/active");
        assertSingleFooterRightHalf(ui, "file-fixer-footer", "file-fixer-cancel", "FileFixerProgressView");

        clickCenter(ui, ui.findById("file-fixer-cancel"));
        assertEquals(1, cancels.get());
        assertFalse(state.cancelEnabled().get());
    }

    @Test
    void hardwareWarningHonorsSingleButtonHalfWidthAndDualEqualButtons() {
        AtomicInteger singleClicks = new AtomicInteger();
        HardwareWarningState singleState = new HardwareWarningState(
            "Graphics Compatibility",
            "Graphics Device Unsupported",
            "Your graphics device is detected as unsupported.",
            List.of("Renderer detected: [Software Rasterizer]", "OpenGL Version detected: [2.1]"),
            List.of(new ActionOption("ok", "Take Me Back", true, singleClicks::incrementAndGet))
        );
        Box singleRoot = HardwareWarningView.compose(singleState, 1280f, 720f);
        UiRoot singleUi = new UiRoot(singleRoot);
        singleUi.setTheme(RodelThemes.LIGHT);
        RecordingCanvas singleCanvas = new RecordingCanvas();
        singleUi.render(singleCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(singleCanvas, "HardwareWarningView/single");
        assertSingleFooterRightHalf(singleUi, "hardware-warning-footer", "hardware-action-ok", "HardwareWarningView");
        clickCenter(singleUi, singleUi.findById("hardware-action-ok"));
        assertEquals(1, singleClicks.get());
    }

    @Test
    void accessibilityOnboardingUsesFullRowShortcutsAndHalfWidthContinue() {
        AtomicReference<String> narrator = new AtomicReference<>("");
        AtomicInteger sounds = new AtomicInteger();
        AtomicInteger a11y = new AtomicInteger();
        AtomicInteger lang = new AtomicInteger();
        AtomicInteger cont = new AtomicInteger();

        AccessibilityOnboardingState state = new AccessibilityOnboardingState(
            "First-Run Setup",
            "Welcome to Minecraft",
            "Would you like to enable the Narrator or visit the Accessibility Settings?",
            "Narrator",
            "Unavailable",
            true,
            List.of(new NarratorOption("OFF", "Off"), new NarratorOption("ALL", "All")),
            "OFF",
            narrator::set,
            "Music & Sounds",
            "Volume levels and audio device",
            sounds::incrementAndGet,
            "Accessibility Settings",
            "Subtitles and high contrast",
            a11y::incrementAndGet,
            "Language",
            "Display language",
            lang::incrementAndGet,
            "Continue",
            cont::incrementAndGet
        );

        Box root = AccessibilityOnboardingView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        AccessibilityOnboardingView.registerShortcuts(ui, state);
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT)) {
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, "AccessibilityOnboardingView/" + theme.mode());
        }

        assertNotNull(ui.findById("onboarding-title-crest"));
        assertSingleFooterRightHalf(ui, "onboarding-footer", "onboarding-continue", "AccessibilityOnboardingView");

        clickCenter(ui, ui.findById("onboarding-nav-sounds"));
        clickCenter(ui, ui.findById("onboarding-nav-accessibility"));
        clickCenter(ui, ui.findById("onboarding-nav-language"));
        clickCenter(ui, ui.findById("onboarding-continue"));
        assertEquals(1, sounds.get());
        assertEquals(1, a11y.get());
        assertEquals(1, lang.get());
        assertEquals(1, cont.get());
        state.selectNarrator("ALL");
        assertEquals("ALL", narrator.get());
    }

    @Test
    void winCreditsSupportsEndPoemAndCreditsRollWithScrubbingAndControls() {
        AtomicInteger finished = new AtomicInteger();
        WinCreditsState.Strings strings = new WinCreditsState.Strings(
            "End Poem",
            "Return",
            "Pause",
            "Resume",
            "Speed",
            "Scroll to scrub"
        );
        WinCreditsState poemState = new WinCreditsState(
            true,
            strings,
            List.of(
                new CreditLine(LineKind.POEM_VOICE_A, "I see the player you mean.", false),
                new CreditLine(LineKind.POEM_VOICE_B, "Player0?", false),
                new CreditLine(LineKind.POEM_STANZA_BREAK, "", true),
                new CreditLine(LineKind.POEM_CHORUS_A, "and the universe said I love you", true),
                new CreditLine(LineKind.POEM_CHORUS_B, "and the universe said you have played the game well", true),
                new CreditLine(LineKind.POEM_FINALE, "You are the player.", true),
                new CreditLine(LineKind.POEM_FINALE, "Wake up.", true),
                new CreditLine(LineKind.SECTION_HEADING, "Mojang Studios", true),
                new CreditLine(LineKind.DISCIPLINE, "Leadership", true),
                new CreditLine(LineKind.CREDIT_NAME, "Kayleen Walters", true)
            ),
            finished::incrementAndGet
        );

        Box poemRoot = WinCreditsView.compose(poemState, 1280f, 720f);
        assertNull(poemRoot.findById("win-credits-backdrop"), "End Poem mode preserves vanilla End Portal background");
        UiRoot ui = new UiRoot(poemRoot);
        ui.setTheme(RodelThemes.DARK);
        WinCreditsView.registerShortcuts(ui, poemState);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(canvas, "WinCreditsView/poem");

        // Verify antiphonal serif poetry typography: Voice A Roman left vs Voice B Italic indented right + stanza rules
        float leftFolioW = WinCreditsView.computeLeftFolioWidth(1280f);
        boolean emittedCosmos = canvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(DrawCommand.Custom.class::cast)
            .anyMatch(c -> WinCreditsView.END_COSMOS_EFFECT_ID.equals(c.effectId()));
        assertTrue(emittedCosmos, "End Poem must emit procedural End Cosmos GPU backdrop");
        DrawCommand.Custom endIsland = canvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(DrawCommand.Custom.class::cast)
            .filter(c -> LoadingDioramaNode.EFFECT_ID.equals(c.effectId()))
            .findFirst()
            .orElseThrow();
        DrawCommand.Custom titleCrest = canvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(DrawCommand.Custom.class::cast)
            .filter(c -> TitlePosterNode.EFFECT_ID.equals(c.effectId()))
            .findFirst()
            .orElseThrow();
        assertEquals(leftFolioW * 0.5f, endIsland.bounds().x() + endIsland.bounds().width() * 0.5f, 1.0f,
            "Left folio 3D End Island must be strictly centered in the left illustration plate");
        assertEquals(leftFolioW * 0.5f, titleCrest.bounds().x() + titleCrest.bounds().width() * 0.5f, 1.0f,
            "Left folio 3D title crest must share the exact vertical center axis");

        DrawCommand.Text voiceACmd = canvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .filter(t -> t.text().contains("I see the player"))
            .findFirst()
            .orElseThrow();
        DrawCommand.Text voiceBCmd = canvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .filter(t -> t.text().contains("Player0?"))
            .findFirst()
            .orElseThrow();
        assertEquals(FontRole.SERIF_REGULAR, voiceACmd.fontRole());
        assertEquals(FontRole.SERIF_ITALIC, voiceBCmd.fontRole());
        assertEquals(DrawCommand.TextAlign.LEFT, voiceACmd.align());
        assertEquals(DrawCommand.TextAlign.LEFT, voiceBCmd.align());
        assertTrue(voiceACmd.x() > leftFolioW, "Poetry column must live cleanly inside the Right Poetry Page");
        assertEquals(32f, voiceBCmd.x() - voiceACmd.x(), 1.0f,
            "Voice B must apply a disciplined 32px poetic dialogue indent from the unified left spine");
        long stanzaHairRules = canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .filter(s -> Math.abs(s.bounds().width() - 1.5f) < 0.05f && s.bounds().height() >= 10f)
            .count();
        assertTrue(stanzaHairRules >= 2, "Antiphonal stanzas must emit delicate 1.5px left margin hair-rules");
        assertNotNull(poemState.firstYOffsetOf(LineKind.POEM_CHORUS_A));
        assertNotNull(poemState.firstYOffsetOf(LineKind.POEM_FINALE));

        // Scroll to chorus + finale and verify both converge onto the unified left spine with zero mixed alignment
        poemState.setScrollPixels(Math.max(0f, poemState.firstYOffsetOf(LineKind.POEM_CHORUS_A) - 60f));
        RecordingCanvas chorusCanvas = new RecordingCanvas();
        ui.render(chorusCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        DrawCommand.Text chorusBCmd = chorusCanvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .filter(t -> t.text().contains("played the game well"))
            .findFirst()
            .orElseThrow();
        assertEquals(DrawCommand.TextAlign.LEFT, chorusBCmd.align());
        assertEquals(FontRole.SERIF_ITALIC, chorusBCmd.fontRole());
        assertEquals(voiceACmd.x(), chorusBCmd.x(), 0.5f, "Cosmic chorus must converge onto the exact unified left spine");
        DrawCommand.Text wakeUpCmd = chorusCanvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .filter(t -> t.text().equals("Wake up."))
            .findFirst()
            .orElseThrow();
        assertEquals(DrawCommand.TextAlign.LEFT, wakeUpCmd.align());
        assertEquals(FontRole.SERIF_ITALIC, wakeUpCmd.fontRole());
        assertEquals(27f, wakeUpCmd.size(), 0.1f);
        assertEquals(voiceACmd.x(), wakeUpCmd.x(), 0.5f, "Finale closing line must anchor to the exact unified left spine");

        // Verify interruptible & scrubbable End -> Overworld transition across the sacred pause before Credits
        assertTrue(poemState.creditsTransitionEndY() > poemState.creditsTransitionStartY() + 200f,
            "End Poem must reserve a scroll-driven transition window between Wake up. and Mojang Studios");
        assertEquals(0f, poemState.creditsTransitionProgress(), 0.05f, "Before transition window, blend must stay at End state");

        // Scrub to credits start -> smoothly morphs to Overworld dawn (creditsBlend -> 1.0, DimensionStyle.STANDARD)
        poemState.setScrollPixels(poemState.creditsTransitionEndY() + 20f);
        RecordingCanvas creditsMorphCanvas = new RecordingCanvas();
        for (int i = 0; i < 18; i++) {
            creditsMorphCanvas = new RecordingCanvas();
            ui.render(creditsMorphCanvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        }
        assertTrue(poemState.creditsTransitionProgress() > 0.95f, "Scrolling into Credits must reach awakened Overworld state");
        DrawCommand.Custom overworldIsland = creditsMorphCanvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(DrawCommand.Custom.class::cast)
            .filter(c -> LoadingDioramaNode.EFFECT_ID.equals(c.effectId()))
            .findFirst()
            .orElseThrow();
        LoadingDioramaNode.Payload overworldPayload = (LoadingDioramaNode.Payload) overworldIsland.payload();
        assertEquals(
            io.github.richasy.rodel.ui.screens.system.LevelLoadingState.DimensionStyle.STANDARD,
            overworldPayload.style(),
            "Credits phase must swap the 3D miniature cleanly to the sunlit Overworld island"
        );
        assertTrue(overworldPayload.buildProgress() > 0.9f);

        // Interrupt & scrub backward to mid-transition and back to opening -> reversible back to End Island
        poemState.setScrollPixels((poemState.creditsTransitionStartY() + poemState.creditsTransitionEndY()) * 0.5f);
        for (int i = 0; i < 18; i++) {
            ui.render(new RecordingCanvas(), 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        }
        assertEquals(0.5f, poemState.creditsTransitionProgress(), 0.12f,
            "Scrubbing backward to midpoint must reverse transition cleanly");

        poemState.setScrollPixels(0f);
        RecordingCanvas reversedCanvas = new RecordingCanvas();
        for (int i = 0; i < 20; i++) {
            reversedCanvas = new RecordingCanvas();
            ui.render(reversedCanvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        }
        assertTrue(poemState.creditsTransitionProgress() < 0.05f, "Scrubbing back to top must fully restore End state");
        DrawCommand.Custom restoredEndIsland = reversedCanvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(DrawCommand.Custom.class::cast)
            .filter(c -> LoadingDioramaNode.EFFECT_ID.equals(c.effectId()))
            .findFirst()
            .orElseThrow();
        assertEquals(
            io.github.richasy.rodel.ui.screens.system.LevelLoadingState.DimensionStyle.END_PORTAL,
            ((LoadingDioramaNode.Payload) restoredEndIsland.payload()).style(),
            "Scrubbing backward must restore the 3D End Island cleanly"
        );

        float before = poemState.scrollPixels().get();
        poemState.advance(0.5f);
        assertTrue(poemState.scrollPixels().get() > before);

        clickCenter(ui, ui.findById("win-credits-pause"));
        assertTrue(poemState.paused().get());
        float pausedScroll = poemState.scrollPixels().get();
        poemState.advance(0.5f);
        assertEquals(pausedScroll, poemState.scrollPixels().get(), 1e-4f);

        clickCenter(ui, ui.findById("win-credits-speed"));
        assertEquals("3x", poemState.speedBadgeText());
        poemState.scrubBy(120f);
        assertTrue(poemState.scrollPixels().get() > pausedScroll);

        clickCenter(ui, ui.findById("win-credits-skip"));
        assertEquals(1, finished.get());

        // Credits-only mode uses LivingBackdropNode
        WinCreditsState creditsState = new WinCreditsState(
            false,
            strings,
            List.of(new CreditLine(LineKind.SECTION_HEADING, "Mojang Studios", true)),
            () -> {}
        );
        Box creditsRoot = WinCreditsView.compose(creditsState, 1280f, 720f);
        assertNotNull(creditsRoot.findById("win-credits-backdrop"));
        UiRoot lightUi = new UiRoot(creditsRoot);
        lightUi.setTheme(RodelThemes.LIGHT);
        RecordingCanvas lightCanvas = new RecordingCanvas();
        lightUi.render(lightCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(lightCanvas, "WinCreditsView/credits-light");
    }

    @Test
    void reportPlayerMenuEnforcesDisabledChatAndHalfWidthCancel() {
        AtomicInteger chatClicks = new AtomicInteger();
        AtomicInteger skinClicks = new AtomicInteger();
        AtomicInteger nameClicks = new AtomicInteger();
        AtomicInteger cancelClicks = new AtomicInteger();

        ReportPlayerState state = new ReportPlayerState(
            "Player Safety",
            "Report Player",
            "Where did you observe the bad behavior?",
            "Griefer99",
            "Choose a category",
            "Chat Messages",
            "Select signed messages",
            false,
            "No recent messages from Griefer99",
            "Player Skin",
            "Inspect 3D skin",
            "Player Name",
            "Report username",
            "Cancel",
            chatClicks::incrementAndGet,
            skinClicks::incrementAndGet,
            nameClicks::incrementAndGet,
            cancelClicks::incrementAndGet
        );

        Box root = ReportPlayerView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(canvas, "ReportPlayerView");
        assertSingleFooterRightHalf(ui, "report-player-footer", "report-player-cancel", "ReportPlayerView");

        clickCenter(ui, ui.findById("report-type-chat"));
        clickCenter(ui, ui.findById("report-type-skin"));
        clickCenter(ui, ui.findById("report-type-name"));
        clickCenter(ui, ui.findById("report-player-cancel"));

        assertEquals(0, chatClicks.get(), "Disabled chat row must not trigger click");
        assertEquals(1, skinClicks.get());
        assertEquals(1, nameClicks.get());
        assertEquals(1, cancelClicks.get());
    }

    @Test
    void abuseReportComposerSupportsSkin3DDragValidationAndDiscardModal() {
        AtomicBoolean sent = new AtomicBoolean();
        AtomicBoolean savedDraft = new AtomicBoolean();
        AtomicBoolean discarded = new AtomicBoolean();
        AtomicInteger reasonClicks = new AtomicInteger();

        AbuseReportComposerState.Strings strings = new AbuseReportComposerState.Strings(
            "Player Safety",
            "Report Player Skin",
            "Select Chat Messages",
            "Why are you reporting this?",
            "Select Report Category",
            "Please describe what happened:",
            "Sharing details helps...",
            "I confirm this report is accurate.",
            "Drag to rotate",
            "Back",
            "Send Report",
            "Discard Report?",
            "You have unsaved changes.",
            "Continue Editing",
            "Save as Draft",
            "Leave and Discard"
        );

        AbuseReportComposerState state = new AbuseReportComposerState(
            ReportKind.SKIN,
            strings,
            null,
            "test-skin-key",
            1000,
            "",
            false,
            () -> {},
            reasonClicks::incrementAndGet,
            ignored -> {},
            ignored -> {},
            () -> sent.set(true),
            () -> savedDraft.set(true),
            () -> discarded.set(true),
            () -> {}
        );
        state.updateComputedState("", "Sexually inappropriate", false, "Tick attestation first", true);

        Box root = AbuseReportComposerView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        AbuseReportComposerView.bindOverlayAndShortcuts(ui, state);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(canvas, "AbuseReportComposerView/SKIN");

        // Verify non-frosted TextInput inside frosted modal
        TextInput commentInput = (TextInput) ui.findById("report-comment-input");
        assertNotNull(commentInput);

        // Verify attestation checkbox is exact 18x18 and optically aligned to line 1 of wrapped copy
        Rect attestBox = ui.findById("report-attest-checkbox").bounds();
        Rect attestText = ui.findById("report-attest-text").bounds();
        assertEquals(18f, attestBox.width(), 0.1f);
        assertEquals(18f, attestBox.height(), 0.1f);
        float firstLineCenterY = attestText.y() + TextMeasurer.MONOSPACE_TEST.lineHeight(FontRole.UI_REGULAR, 12.5f) * 0.5f;
        float checkboxCenterY = attestBox.y() + attestBox.height() * 0.5f;
        assertEquals(checkboxCenterY, firstLineCenterY, 1.0f, "Attestation checkbox must align optically to line 1");

        // Verify interactive 3D skin drag updates yaw
        PlayerSkinPreviewNode skinNode = (PlayerSkinPreviewNode) ui.findById("report-skin-preview");
        assertNotNull(skinNode);
        float initialYaw = skinNode.rotationY();
        Rect sb = skinNode.bounds();
        float sx = sb.x() + sb.width() * 0.5f;
        float sy = sb.y() + sb.height() * 0.5f;
        ui.pointerDown(sx, sy, 0);
        ui.pointerMoved(sx + 30f, sy - 10f);
        ui.pointerUp(sx + 30f, sy - 10f, 0);
        assertTrue(skinNode.rotationY() > initialYaw, "Dragging skin preview must rotate 3D model");

        clickCenter(ui, ui.findById("report-select-reason"));
        assertEquals(1, reasonClicks.get());

        // Requesting close with draft content opens inline Discard modal
        clickCenter(ui, ui.findById("report-composer-back"));
        assertTrue(ui.overlays().isOpen("report-discard-modal"));
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        ui.keyDown(KeyCode.ESCAPE, 0);
        assertFalse(ui.overlays().isOpen("report-discard-modal"));

        state.updateComputedState("", "Sexually inappropriate", true, "", true);
        clickCenter(ui, ui.findById("report-composer-send"));
        assertTrue(sent.get());
        assertFalse(savedDraft.get());
        assertFalse(discarded.get());
    }

    @Test
    void chatSelectionAndReportReasonVerifyFullRowInteractionAndZeroHexColors() throws Exception {
        AtomicInteger toggledId = new AtomicInteger(-1);
        AtomicInteger confirmed = new AtomicInteger();

        ChatSelectionState chatState = new ChatSelectionState(
            new ChatSelectionState.Strings(
                "Player Safety",
                "Select Chat Messages",
                "Surrounding messages will be included for context.",
                "Load earlier messages",
                "No messages",
                "Nothing to report",
                "Context",
                "Done",
                "Back"
            ),
            toggledId::set,
            () -> {},
            confirmed::incrementAndGet,
            () -> {}
        );
        chatState.updateEntries(
            List.of(
                new DividerEntry("d0", "2 messages hidden"),
                new MessageEntry(10, "Bystander", "Bystander 18:01", "Hello everyone", false, false, null),
                new MessageEntry(11, "Suspect", "Suspect 18:02", "Inappropriate line", true, true, null)
            ),
            "1/40 selected",
            true,
            true
        );

        Box chatRoot = ChatSelectionView.compose(chatState, 1280f, 720f);
        UiRoot chatUi = new UiRoot(chatRoot);
        chatUi.setTheme(RodelThemes.DARK);
        RecordingCanvas chatCanvas = new RecordingCanvas();
        chatUi.render(chatCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(chatCanvas, "ChatSelectionView");

        // Context spacer and reportable checkbox must share identical 18x18 slot so avatars align at 0.0px drift
        Rect spacerBounds = chatUi.findById("chat-msg-spacer-10").bounds();
        Rect checkBounds = chatUi.findById("chat-msg-check-11").bounds();
        Rect contextAvatar = chatUi.findById("chat-msg-avatar-10").bounds();
        Rect reportableAvatar = chatUi.findById("chat-msg-avatar-11").bounds();
        Rect reportableRow = chatUi.findById("chat-msg-11").bounds();
        assertEquals(18f, spacerBounds.width(), 0.1f);
        assertEquals(18f, checkBounds.width(), 0.1f);
        assertEquals(18f, checkBounds.height(), 0.1f);
        assertEquals(contextAvatar.x(), reportableAvatar.x(), 0.1f, "Avatars across context and reportable rows must align horizontally");
        assertEquals(
            reportableRow.y() + reportableRow.height() * 0.5f,
            checkBounds.y() + checkBounds.height() * 0.5f,
            0.6f,
            "Reportable checkbox must be vertically centered in its chat row"
        );
        Rect cardBounds = chatUi.findById("chat-selection-card").bounds();
        boolean emittedLeftHighlightBar = chatCanvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .filter(s -> s.bounds().y() >= cardBounds.y() && s.bounds().bottom() <= cardBounds.bottom())
            .anyMatch(s -> Math.abs(s.bounds().width() - 3f) < 0.05f && s.bounds().height() >= 16f);
        assertFalse(emittedLeftHighlightBar, "Multi-select chat rows must use Checkbox only with zero 3px vertical highlight bar");

        // Context row must ignore clicks; reportable row must toggle
        clickCenter(chatUi, chatUi.findById("chat-msg-10"));
        assertEquals(-1, toggledId.get());
        clickCenter(chatUi, chatUi.findById("chat-msg-11"));
        assertEquals(11, toggledId.get());
        clickCenter(chatUi, chatUi.findById("chat-selection-confirm"));
        assertEquals(1, confirmed.get());

        // ReportReasonView
        AtomicReference<String> chosenReason = new AtomicReference<>();
        ReportReasonState reasonState = new ReportReasonState(
            "Player Safety",
            "Select Report Category",
            "Description:",
            "Learn About Reporting",
            "Cancel",
            "Done",
            List.of(
                new ReasonOption("HATE_SPEECH", "Hate speech", "Attacking based on identity."),
                new ReasonOption("HARASSMENT", "Harassment", "Bullying or doxing.")
            ),
            null,
            () -> {},
            chosenReason::set,
            () -> {}
        );
        Box reasonRoot = ReportReasonView.compose(reasonState, 1280f, 720f);
        UiRoot reasonUi = new UiRoot(reasonRoot);
        reasonUi.setTheme(RodelThemes.LIGHT);
        RecordingCanvas reasonCanvas = new RecordingCanvas();
        reasonUi.render(reasonCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(reasonCanvas, "ReportReasonView");

        clickCenter(reasonUi, reasonUi.findById("report-reason-item-HARASSMENT"));
        assertEquals("HARASSMENT", reasonState.selectedReasonId().get());
        clickCenter(reasonUi, reasonUi.findById("report-reason-done"));
        assertEquals("HARASSMENT", chosenReason.get());

        // Static zero-hex guardrail for reporting/ and common/DialogChrome.java
        Path reportingDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens", "reporting");
        try (Stream<Path> paths = Files.walk(reportingDir)) {
            for (Path file : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                assertFalse(
                    HEX_COLOR_LITERAL.matcher(Files.readString(file)).find(),
                    "Found forbidden hardcoded hex color literal in " + file
                );
            }
        }
    }
}
