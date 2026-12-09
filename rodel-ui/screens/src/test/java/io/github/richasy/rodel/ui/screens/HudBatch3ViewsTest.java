package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState.ChatFeedState;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState.ChatLineEntry;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState.ChatScreenState;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState.SuggestionEntry;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState.SuggestionsState;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState.TagTone;
import io.github.richasy.rodel.ui.screens.hud.ChatHudView;
import io.github.richasy.rodel.ui.screens.hud.ChatScreenView;
import io.github.richasy.rodel.ui.screens.hud.HudRichText;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-Java verification for Batch 3 Chat / Console views ({@link ChatHudState},
 * {@link ChatHudView}, {@link ChatScreenView}): unfocused opacity fade, bottom-offset auto-lift,
 * compact unified bottom-left terminal window clear of the hotbar, chromeless prompt without a
 * 2px bottom focus bar, interactive Chat/Command tabs, critically-damped scroll spring, inline
 * docked command suggestions and syntax usage drawer, centered In-Bed Leave Bed button, and
 * Dark/Light/High-Contrast 0px corner invariants.
 */
final class HudBatch3ViewsTest {
    private static final float VIEWPORT_W = 1280f;
    private static final float VIEWPORT_H = 720f;
    private static final float HOTBAR_LEFT_X = 420f;
    private static final float DEFAULT_TERMINAL_W = ChatHudState.DEFAULT_WIDTH_LOGICAL;

    @Test
    void chatHudViewFadesLinesModulatesPlateLiftsBottomOffsetAndAvoidsExtraLayouts() {
        ChatHudView view = new ChatHudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        // 1. Empty / invisible state renders nothing.
        RecordingCanvas emptyCanvas = new RecordingCanvas();
        ui.render(emptyCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(emptyCanvas.commands().isEmpty(), "Empty unfocused chat must emit zero draw commands");

        // 2. Active lines anchor bottom-left at default offset (left 18, bottom 96).
        ChatFeedState active = new ChatFeedState(
            true,
            false,
            DEFAULT_TERMINAL_W,
            220f,
            ChatHudState.DEFAULT_BOTTOM_OFFSET_LOGICAL,
            List.of(
                new ChatLineEntry(0, HudRichText.Line.plain("<Alex> Ready for the End?"), 1.0f, TagTone.NONE, false, true),
                new ChatLineEntry(1, HudRichText.Line.plain("<Steve> Bringing slow falling potions"), 0.7f, TagTone.NONE, false, true)
            ),
            2,
            0,
            10,
            false,
            null,
            null,
            null
        );
        assertTrue(view.update(active));
        RecordingCanvas activeCanvas = new RecordingCanvas();
        ui.render(activeCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(activeCanvas, "ChatHudView/Active");

        UiNode<?> plateNode = ui.findById("hud-chat-plate");
        assertNotNull(plateNode);
        assertEquals(18f, plateNode.bounds().x(), 0.5f);
        assertEquals(VIEWPORT_H - ChatHudState.DEFAULT_BOTTOM_OFFSET_LOGICAL, plateNode.bounds().bottom(), 0.5f);
        assertTrue(plateNode.bounds().right() < HOTBAR_LEFT_X, "Unfocused chat plate must clear Survival hotbar");
        assertTrue(
            activeCanvas.commands().stream().anyMatch(DrawCommand.LocalBlur.class::isInstance),
            "Unfocused chat plate must emit sealed interior frosted LocalBlur"
        );

        // 3. Opacity-only fade ticks modulate plate & line transforms with 0 extra Taffy layouts.
        long layoutsBeforeFade = ui.layoutCount();
        ChatFeedState fading = new ChatFeedState(
            true,
            false,
            DEFAULT_TERMINAL_W,
            220f,
            ChatHudState.DEFAULT_BOTTOM_OFFSET_LOGICAL,
            List.of(
                new ChatLineEntry(0, HudRichText.Line.plain("<Alex> Ready for the End?"), 0.55f, TagTone.NONE, false, true),
                new ChatLineEntry(1, HudRichText.Line.plain("<Steve> Bringing slow falling potions"), 0.25f, TagTone.NONE, false, true)
            ),
            2,
            0,
            10,
            false,
            null,
            null,
            null
        );
        assertFalse(view.update(fading), "Opacity-only fade must not be treated as a structural change");
        RecordingCanvas fadeCanvas = new RecordingCanvas();
        ui.render(fadeCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(layoutsBeforeFade, ui.layoutCount(), "Fade tick must trigger 0 extra Taffy layouts");

        List<Float> pushedOpacities = fadeCanvas.commands().stream()
            .filter(DrawCommand.PushTransform.class::isInstance)
            .map(DrawCommand.PushTransform.class::cast)
            .map(DrawCommand.PushTransform::opacity)
            .toList();
        assertTrue(
            pushedOpacities.stream().anyMatch(op -> Math.abs(op - 0.55f) < 0.01f),
            "Expected plate and leading line PushTransform at 0.55 opacity"
        );
        assertTrue(
            pushedOpacities.stream().anyMatch(op -> Math.abs(op - 0.25f) < 0.01f),
            "Expected older fading line PushTransform at 0.25 opacity"
        );

        // 4. Bottom offset lifts cleanly when F3 bottom-left charts are active.
        ChatFeedState lifted = new ChatFeedState(
            true,
            false,
            DEFAULT_TERMINAL_W,
            220f,
            188f,
            fading.visibleLines(),
            2,
            0,
            10,
            false,
            null,
            null,
            null
        );
        assertTrue(view.update(lifted), "Changing bottomOffsetLogical must trigger structural relayout");
        RecordingCanvas liftedCanvas = new RecordingCanvas();
        ui.render(liftedCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(VIEWPORT_H - 188f, plateNode.bounds().bottom(), 0.5f);

        // 5. Fully faded lines hide plate cleanly.
        ChatFeedState fullyFaded = new ChatFeedState(
            true,
            false,
            DEFAULT_TERMINAL_W,
            220f,
            188f,
            List.of(new ChatLineEntry(0, HudRichText.Line.plain("Gone"), 0f, TagTone.NONE, false, true)),
            1,
            0,
            10,
            false,
            null,
            null,
            null
        );
        assertTrue(view.update(fullyFaded));
        RecordingCanvas fadedOutCanvas = new RecordingCanvas();
        ui.render(fadedOutCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(fadedOutCanvas.commands().isEmpty(), "Fully faded chat must hide its frosted plate");
    }

    @Test
    void chatHudViewRendersCleanTerminalRowsWithoutPerLineColorBarsAcrossAllThemes() {
        ChatHudView view = new ChatHudView();
        UiRoot ui = new UiRoot(view.root());

        HudRichText.Line richPlayerLine = new HudRichText.Line(List.of(
            new HudRichText.Run("<Alex> ", true, 0x55FFFF, true, false, false, false),
            new HudRichText.Run("First wrapped line", false, 0, false, false, false, false)
        ));
        ChatFeedState feed = new ChatFeedState(
            true,
            false,
            DEFAULT_TERMINAL_W,
            220f,
            96f,
            List.of(
                new ChatLineEntry(0, HudRichText.Line.plain("second wrapped line"), 1f, TagTone.MODIFIED, false, true),
                new ChatLineEntry(1, richPlayerLine, 1f, TagTone.MODIFIED, true, false),
                new ChatLineEntry(2, HudRichText.Line.plain("Server restarting soon"), 1f, TagTone.SYSTEM, false, true),
                new ChatLineEntry(3, HudRichText.Line.plain("Unverified player chat"), 1f, TagTone.NOT_SECURE, true, true),
                new ChatLineEntry(4, HudRichText.Line.plain("Connection notice"), 1f, TagTone.ERROR, false, true)
            ),
            5,
            0,
            10,
            false,
            null,
            null,
            null
        );
        view.update(feed);

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, "ChatHudView/CleanRows/" + theme.mode());

            // Must emit zero arbitrary 3px per-line color indicator bars and zero inline edit icons.
            long strayTagBars = canvas.commands().stream()
                .filter(DrawCommand.Surface.class::isInstance)
                .map(DrawCommand.Surface.class::cast)
                .filter(s -> Math.abs(s.bounds().width() - 3f) < 0.2f && s.bounds().height() >= 12f)
                .count();
            assertEquals(0L, strayTagBars, "Chat rows must not paint per-line color strips in " + theme.mode());
            assertFalse(hasIcon(canvas, IconId.EDIT, 10f), "Chat rows must not paint inline edit badges");
            assertTrue(hasText(canvas, "<Alex> "));
            assertTrue(hasText(canvas, "Server restarting soon"));
        }
    }

    @Test
    void chatScreenViewUnifiedTerminalLayoutTabsChromelessInputAndScrollSpring() {
        ChatScreenView view = new ChatScreenView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        AtomicInteger scrollToBottomCalls = new AtomicInteger();
        AtomicInteger modeSwitchCalls = new AtomicInteger();
        AtomicBoolean lastRequestedCommandMode = new AtomicBoolean(false);
        view.setScrollToBottomAction(scrollToBottomCalls::incrementAndGet);
        view.setModeSwitchAction(cmd -> {
            modeSwitchCalls.incrementAndGet();
            lastRequestedCommandMode.set(cmd);
        });

        List<ChatLineEntry> sixLines = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            sixLines.add(new ChatLineEntry(
                i,
                HudRichText.Line.plain("Chat message #" + i),
                1.0f,
                i == 0 ? TagTone.SYSTEM : TagTone.NONE,
                false,
                true
            ));
        }

        ChatFeedState focusedFeed = new ChatFeedState(
            true,
            true,
            DEFAULT_TERMINAL_W,
            240f,
            16f,
            sixLines,
            30,
            4,
            6,
            true,
            "Chat limited by safety settings",
            "2 delayed messages queued",
            "System broadcast"
        );
        view.update(new ChatScreenState(
            focusedFeed,
            SuggestionsState.EMPTY,
            false,
            "Type a message or /command...",
            "Leave Bed",
            "New messages",
            false,
            "Chat",
            "Command"
        ));
        ui.focus(view.input());

        RecordingCanvas c1 = new RecordingCanvas();
        ui.render(c1, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(c1, "ChatScreenView/UnifiedDark");

        // Compact bottom-left monolithic terminal window clears the Survival hotbar.
        Rect win = view.terminalWindowBounds();
        assertEquals(18f, win.x(), 0.5f);
        assertEquals(DEFAULT_TERMINAL_W, win.width(), 0.5f);
        assertEquals(VIEWPORT_H - 16f, win.bottom(), 0.5f);
        assertTrue(win.right() <= HOTBAR_LEFT_X - 18f, "Terminal window must leave generous breathing room before Survival hotbar");
        assertTrue(view.input().isChromeless(), "Embedded terminal prompt input must be chromeless");

        // Header shows Chat and Command tabs; prompt shows chat chevron glyph.
        assertTrue(hasText(c1, "Chat"));
        assertTrue(hasText(c1, "Command"));
        assertTrue(hasText(c1, "\u203A"));

        // Verify zero 2px dark focus underline bar on focused chromeless input in BOTH Dark and Light modes.
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT)) {
            ui.setTheme(theme);
            RecordingCanvas tc = new RecordingCanvas();
            ui.render(tc, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            Rect inputBounds = view.input().bounds();
            long focusUnderlines = tc.commands().stream()
                .filter(DrawCommand.Surface.class::isInstance)
                .map(DrawCommand.Surface.class::cast)
                .filter(s -> Math.abs(s.bounds().height() - 2f) < 0.1f
                    && s.bounds().y() >= inputBounds.y()
                    && s.bounds().bottom() <= inputBounds.bottom() + 2f
                    && s.fillTop() == theme.semantics().inputBorderFocus())
                .count();
            assertEquals(0L, focusUnderlines, "Chromeless prompt input must emit zero 2px bottom focus bar in " + theme.mode());
            assertTrue(
                tc.commands().stream().noneMatch(DrawCommand.FocusRing.class::isInstance),
                "Chromeless prompt input must not emit an outer FocusRing in " + theme.mode()
            );
        }
        ui.setTheme(RodelThemes.DARK);

        // Clicking the Command tab in the terminal header triggers modeSwitchAction(true).
        UiNode<?> header = ui.findById("chat-terminal-header");
        assertNotNull(header);
        float cmdTabX = header.bounds().x() + 92f;
        float cmdTabY = header.bounds().y() + header.bounds().height() * 0.5f;
        assertTrue(ui.pointerDown(cmdTabX, cmdTabY, 0));
        assertTrue(ui.pointerUp(cmdTabX, cmdTabY, 0));
        assertEquals(1, modeSwitchCalls.get());
        assertTrue(lastRequestedCommandMode.get(), "Clicking Command tab must request commandMode=true");

        // Switching to command mode ("/...") renders '>' prompt indicator and preserves IME preedit.
        view.input().text("/tp @a ");
        view.input().onPreeditUpdated(new PreeditState("nihao", 5, List.of("ni", "hao"), 1));
        RecordingCanvas cmdCanvas = new RecordingCanvas();
        ui.render(cmdCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(hasText(cmdCanvas, ">"), "Command mode must render '>' prompt indicator");
        assertTrue(hasText(cmdCanvas, "Chat limited by safety settings"), "Restricted notice must render");
        assertTrue(hasText(cmdCanvas, "2 delayed messages queued"), "Queue notice must render");
        view.input().onPreeditUpdated(PreeditState.EMPTY);

        // Verify feedContentBounds and lineIndexAt bottom-up mapping.
        Rect feedBounds = view.feedContentBounds();
        assertFalse(feedBounds.isEmpty(), "Focused feed viewport bounds must be non-empty");
        assertEquals(-1, view.lineIndexAt(feedBounds.x() - 10f, feedBounds.y() + 10f));
        for (int i = 0; i < 6; i++) {
            float sampleY = feedBounds.bottom() - i * 18f - 9f;
            assertEquals(i, view.lineIndexAt(feedBounds.x() + 24f, sampleY));
        }

        // Hovering a chat line surfaces hoveredTagTooltip via UiRoot.
        ui.pointerMoved(feedBounds.x() + 24f, feedBounds.bottom() - 9f);
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.activeTooltip(), "Hovering chat line with tooltip should request hoveredTagTooltip");
        assertEquals("System broadcast", ui.activeTooltip().text());

        // Clicking 'New messages' pill invokes scrollToBottomAction and shields underlying chat line.
        float pillClickX = feedBounds.right() - 24f;
        float pillClickY = feedBounds.bottom() - 12f;
        assertEquals(-1, view.lineIndexAt(pillClickX, pillClickY), "New messages pill must shield underlying chat line");
        assertTrue(ui.pointerDown(pillClickX, pillClickY, 0));
        assertTrue(ui.pointerUp(pillClickX, pillClickY, 0));
        assertEquals(1, scrollToBottomCalls.get(), "Clicking New messages pill must trigger scrollToBottomAction");

        // Verify 2px vertical scrollbar inside right rim and zero-layout critically-damped scroll spring.
        int thumbColor = ColorUtil.withAlpha(RodelThemes.DARK.primary(), 0.80f);
        Rect thumbAt4 = findVerticalStrips(c1, 2f, thumbColor).stream().findFirst().orElse(null);
        assertNotNull(thumbAt4, "Expected crisp 2px vertical scrollbar thumb on feed right rim");
        UiNode<?> feedNode = ui.findById("chat-feed-panel");
        assertNotNull(feedNode);
        assertEquals(feedNode.bounds().right() - 1f, thumbAt4.right(), 0.5f, "Scrollbar must sit flush inside right frame");

        long layoutsBeforeScroll = ui.layoutCount();
        ChatFeedState feedAt8 = new ChatFeedState(
            true,
            true,
            DEFAULT_TERMINAL_W,
            240f,
            16f,
            sixLines,
            30,
            8,
            6,
            true,
            "Chat limited by safety settings",
            "2 delayed messages queued",
            null
        );
        view.update(new ChatScreenState(
            feedAt8,
            SuggestionsState.EMPTY,
            false,
            "Type a message or /command...",
            "Leave Bed",
            "New messages",
            false,
            "Chat",
            "Command"
        ));
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        RecordingCanvas midScroll = new RecordingCanvas();
        ui.render(midScroll, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect thumbMid = findVerticalStrips(midScroll, 2f, thumbColor).stream().findFirst().orElse(null);
        assertNotNull(thumbMid);
        assertTrue(thumbMid.y() < thumbAt4.y(), "Scrolling up into history must move scrollbar thumb upward");
        for (int frame = 0; frame < 60; frame++) {
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        RecordingCanvas settledScroll = new RecordingCanvas();
        ui.render(settledScroll, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect thumbSettled = findVerticalStrips(settledScroll, 2f, thumbColor).stream().findFirst().orElse(null);
        assertNotNull(thumbSettled);
        assertTrue(thumbSettled.y() < thumbMid.y(), "Spring scroll must finish above its mid-glide frame");
        assertEquals(layoutsBeforeScroll, ui.layoutCount(), "Scroll spring animation must trigger 0 extra Taffy layouts");

        // High-Contrast mode snaps scroll instantaneously on the first frame.
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        ChatFeedState feedAt12 = new ChatFeedState(
            true,
            true,
            DEFAULT_TERMINAL_W,
            240f,
            16f,
            sixLines,
            30,
            12,
            6,
            true,
            "Chat limited by safety settings",
            "2 delayed messages queued",
            null
        );
        view.update(new ChatScreenState(
            feedAt12,
            SuggestionsState.EMPTY,
            false,
            "Type a message or /command...",
            "Leave Bed",
            "New messages",
            false,
            "Chat",
            "Command"
        ));
        RecordingCanvas hcFirstFrame = new RecordingCanvas();
        ui.render(hcFirstFrame, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect hcThumb1 = findVerticalStrips(hcFirstFrame, 2f, RodelThemes.HIGH_CONTRAST.focus()).stream().findFirst().orElse(null);
        assertNotNull(hcThumb1);
        RecordingCanvas hcLaterFrame = new RecordingCanvas();
        ui.render(hcLaterFrame, VIEWPORT_W, VIEWPORT_H, 0.5f, TextMeasurer.MONOSPACE_TEST);
        Rect hcThumb2 = findVerticalStrips(hcLaterFrame, 2f, RodelThemes.HIGH_CONTRAST.focus()).stream().findFirst().orElse(null);
        assertNotNull(hcThumb2);
        assertEquals(hcThumb1.y(), hcThumb2.y(), 0.01f, "High-Contrast scroll must snap immediately");
    }

    @Test
    void chatScreenViewInlineSuggestionsDrawerClearsFeedAndHotbarAndSupportsUsageLines() {
        ChatScreenView view = new ChatScreenView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);

        AtomicInteger clickedRow = new AtomicInteger(-1);
        view.setSuggestionClickAction(clickedRow::set);

        // 1. Hidden suggestions return Rect.ZERO and -1 hit index.
        view.update(ChatScreenState.EMPTY);
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(Rect.ZERO, view.suggestionsBounds());
        assertEquals(-1, view.suggestionIndexAt(200f, 620f));

        // 2. Open inline drawer docks inside terminal window between scrollback and prompt row.
        ChatFeedState feed = new ChatFeedState(
            true,
            true,
            DEFAULT_TERMINAL_W,
            240f,
            16f,
            List.of(
                new ChatLineEntry(0, HudRichText.Line.plain("<Alex> Ready"), 1f, TagTone.NONE, false, true),
                new ChatLineEntry(1, HudRichText.Line.plain("Welcome to Alpine Fjord SMP"), 1f, TagTone.SYSTEM, false, true)
            ),
            2,
            0,
            10,
            false,
            null,
            null,
            null
        );
        SuggestionsState openDrawer = new SuggestionsState(
            true,
            180f,
            List.of(
                new SuggestionEntry("gamemode", null, false),
                new SuggestionEntry("gamerule", "Modify world rule", true),
                new SuggestionEntry("give", null, false),
                new SuggestionEntry("help", null, false)
            ),
            2,
            12,
            List.of(),
            "Modify world rule"
        );
        view.update(new ChatScreenState(
            feed,
            openDrawer,
            false,
            "/",
            "Leave Bed",
            "New messages",
            false
        ));
        RecordingCanvas drawerCanvas = new RecordingCanvas();
        ui.render(drawerCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(drawerCanvas, "ChatScreenView/InlineSuggestionsDrawer");

        Rect winBounds = view.terminalWindowBounds();
        Rect feedBounds = view.feedContentBounds();
        Rect drawerBounds = view.suggestionsBounds();
        UiNode<?> promptRow = ui.findById("chat-prompt-row");
        assertNotNull(promptRow);

        assertFalse(drawerBounds.isEmpty());
        assertEquals(winBounds.x(), drawerBounds.x(), 0.5f, "Inline drawer must align flush with terminal left edge");
        assertEquals(winBounds.width(), drawerBounds.width(), 0.5f, "Inline drawer must match terminal width");
        assertTrue(drawerBounds.y() >= feedBounds.bottom() - 0.5f, "Inline drawer must not overlap chat output lines");
        assertEquals(promptRow.bounds().y(), drawerBounds.bottom(), 0.5f, "Inline drawer must sit flush above prompt row");
        assertTrue(drawerBounds.right() < HOTBAR_LEFT_X, "Inline drawer must clear Survival hotbar");
        assertTrue(hasText(drawerCanvas, "Modify world rule"), "Tooltip strip must render at top of inline drawer");

        // Hit-testing every 22px row and clicking row 2.
        float rowsTop = drawerBounds.y() + 1f + 20f + 4f;
        for (int i = 0; i < 4; i++) {
            float rowMidY = rowsTop + i * 22f + 11f;
            assertEquals(i, view.suggestionIndexAt(drawerBounds.x() + 24f, rowMidY));
        }
        assertEquals(-1, view.suggestionIndexAt(drawerBounds.x() - 10f, rowsTop + 20f));

        float row2X = drawerBounds.x() + 24f;
        float row2Y = rowsTop + 2 * 22f + 11f;
        assertTrue(ui.pointerDown(row2X, row2Y, 0));
        assertTrue(ui.pointerUp(row2X, row2Y, 0));
        assertEquals(2, clickedRow.get(), "Clicking suggestion row 2 must invoke suggestionClickAction(2)");

        // Selection Indicator bar (2.5px left vertical bar) must appear strictly on selected == true.
        List<Rect> indicatorsWithSelection = findVerticalStripsInBounds(
            drawerCanvas,
            drawerBounds,
            2.5f,
            RodelThemes.DARK.semantics().selectionIndicator()
        );
        assertEquals(1, indicatorsWithSelection.size(), "Expected exactly 1 left selection indicator bar");

        // Unselected drawer (even when hovered) must emit ZERO 2.5px selection indicator bars.
        SuggestionsState unselectedDrawer = new SuggestionsState(
            true,
            180f,
            List.of(
                new SuggestionEntry("gamemode", null, false),
                new SuggestionEntry("gamerule", null, false)
            ),
            0,
            2,
            List.of(),
            null
        );
        view.update(new ChatScreenState(
            feed,
            unselectedDrawer,
            false,
            "/",
            "Leave Bed",
            "New messages",
            false
        ));
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect unselectedBounds = view.suggestionsBounds();
        ui.pointerMoved(unselectedBounds.x() + 24f, unselectedBounds.y() + 15f);
        RecordingCanvas hoverOnlyCanvas = new RecordingCanvas();
        ui.render(hoverOnlyCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(
            findVerticalStripsInBounds(
                hoverOnlyCanvas,
                unselectedBounds,
                2.5f,
                RodelThemes.DARK.semantics().selectionIndicator()
            ).isEmpty(),
            "Selection indicator bar must never appear on non-selected hovered items"
        );

        // 3. Syntax usage lines render cleanly inside inline drawer without stray colored edge bars.
        SuggestionsState usageOnly = new SuggestionsState(
            true,
            48f,
            List.of(),
            0,
            0,
            List.of(
                HudRichText.Line.plain("/tp <targets> <destination>"),
                HudRichText.Line.plain("/tp <targets> <x> <y> <z>")
            ),
            null
        );
        view.update(new ChatScreenState(
            feed,
            usageOnly,
            false,
            "/",
            "Leave Bed",
            "New messages",
            false
        ));
        RecordingCanvas usageCanvas = new RecordingCanvas();
        ui.render(usageCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(usageCanvas, "ChatScreenView/InlineUsageDrawer");
        assertFalse(view.suggestionsBounds().isEmpty(), "Usage drawer must report non-empty bounds");
        assertEquals(-1, view.suggestionIndexAt(view.suggestionsBounds().x() + 10f, view.suggestionsBounds().y() + 10f));
        assertTrue(hasText(usageCanvas, "/tp <targets> <destination>"));
        assertTrue(hasText(usageCanvas, "/tp <targets> <x> <y> <z>"));
        assertTrue(
            findVerticalStripsInBounds(
                usageCanvas,
                view.suggestionsBounds(),
                3f,
                RodelThemes.DARK.semantics().info()
            ).isEmpty(),
            "Usage drawer must not emit stray left-edge accent strips"
        );
    }

    @Test
    void chatScreenViewInBedModeCentersLeaveBedButtonClearOfTerminalAndHotbar() {
        ChatScreenView view = new ChatScreenView();
        UiRoot ui = new UiRoot(view.root());
        AtomicInteger leaveBedClicks = new AtomicInteger();
        view.setLeaveBedAction(leaveBedClicks::incrementAndGet);

        // Normal mode hides Leave Bed button.
        view.update(new ChatScreenState(
            ChatFeedState.EMPTY,
            SuggestionsState.EMPTY,
            false,
            "Chat...",
            "Leave Bed",
            "New messages",
            false
        ));
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(view.leaveBedButton().isVisible(), "Leave Bed button must be hidden outside inBedMode");

        // In-bed mode reveals horizontally centered Leave Bed button above hotbar and clear of terminal.
        ChatFeedState bedFeed = new ChatFeedState(
            true,
            true,
            DEFAULT_TERMINAL_W,
            180f,
            16f,
            List.of(new ChatLineEntry(0, HudRichText.Line.plain("Sleeping through the night..."), 1f, TagTone.SYSTEM, false, true)),
            1,
            0,
            8,
            false,
            null,
            null,
            null
        );
        SuggestionsState bedSuggestions = new SuggestionsState(
            true,
            80f,
            List.of(new SuggestionEntry("time", "Set world time", true)),
            0,
            1,
            List.of(),
            "Set world time"
        );
        view.update(new ChatScreenState(
            bedFeed,
            bedSuggestions,
            true,
            "Chat while sleeping...",
            "Leave Bed",
            "New messages",
            false
        ));

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, "ChatScreenView/InBed/" + theme.mode());

            assertTrue(view.leaveBedButton().isVisible());
            Rect btnBounds = view.leaveBedButton().bounds();
            Rect winBounds = view.terminalWindowBounds();
            assertEquals(
                VIEWPORT_W * 0.5f,
                btnBounds.x() + btnBounds.width() * 0.5f,
                1.5f,
                "Leave Bed button must be horizontally centered"
            );
            assertEquals(
                VIEWPORT_H - 126f,
                btnBounds.bottom(),
                1.0f,
                "Leave Bed button must sit cleanly above the Survival hotbar and vitals"
            );
            assertTrue(
                btnBounds.x() > winBounds.right(),
                "Centered Leave Bed button must not overlap the bottom-left terminal window"
            );
        }

        Rect btnBounds = view.leaveBedButton().bounds();
        float clickX = btnBounds.x() + btnBounds.width() * 0.5f;
        float clickY = btnBounds.y() + btnBounds.height() * 0.5f;
        assertTrue(ui.pointerDown(clickX, clickY, 0));
        assertTrue(ui.pointerUp(clickX, clickY, 0));
        assertEquals(1, leaveBedClicks.get(), "Clicking Leave Bed button must invoke leaveBedAction");
    }

    private static List<Rect> findVerticalStrips(RecordingCanvas canvas, float expectedWidth, int expectedColor) {
        List<Rect> result = new ArrayList<>();
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().width() - expectedWidth) < 0.05f
                && s.fillTop() == expectedColor) {
                result.add(s.bounds());
            }
        }
        return result;
    }

    private static List<Rect> findVerticalStripsInBounds(
        RecordingCanvas canvas,
        Rect container,
        float expectedWidth,
        int expectedColor
    ) {
        List<Rect> result = new ArrayList<>();
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().width() - expectedWidth) < 0.05f
                && s.fillTop() == expectedColor
                && container.contains(s.bounds().x(), s.bounds().y())) {
                result.add(s.bounds());
            }
        }
        return result;
    }

    @Test
    void unfocusedChatPlacementClearsActionBarOnStandardAndNarrowViewports() {
        // Standard 4K maximized (guiScale 6 -> 1280x673 logical): center column starts at (1280 - 428) / 2 = 426.
        ChatHudView.UnfocusedPlacement standard = ChatHudView.resolveUnfocusedPlacement(
            438f,
            1280f,
            128f,
            188f
        );
        float standardRightEdge = 18f + standard.widthLogical();
        float centerLeft = (1280f - 428f) * 0.5f;
        assertTrue(
            standardRightEdge <= centerLeft - 16f + 0.01f,
            "Unfocused chat right edge (" + standardRightEdge + ") must leave >= 16px gutter before center ActionBar (" + centerLeft + ")"
        );
        assertEquals(128f, standard.bottomOffsetLogical(), 0.01f);

        // Narrow viewport (854x480 logical): chat keeps comfortable width and lifts cleanly above bottom-center stack.
        ChatHudView.UnfocusedPlacement narrow = ChatHudView.resolveUnfocusedPlacement(
            438f,
            854f,
            128f,
            188f
        );
        assertTrue(narrow.widthLogical() >= 300f, "Narrow viewport chat must remain comfortably readable");
        assertTrue(
            narrow.bottomOffsetLogical() >= 200f,
            "Narrow viewport chat must lift cleanly above ActionBar + Vitals stack"
        );
    }

    private static boolean hasIcon(RecordingCanvas canvas, IconId icon, float expectedSize) {
        return canvas.commands().stream()
            .filter(DrawCommand.Icon.class::isInstance)
            .map(DrawCommand.Icon.class::cast)
            .anyMatch(ic -> ic.icon() == icon && Math.abs(ic.size() - expectedSize) < 0.5f);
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
