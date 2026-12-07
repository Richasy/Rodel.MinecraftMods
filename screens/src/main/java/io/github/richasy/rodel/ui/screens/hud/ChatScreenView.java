package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Retained pure-Java terminal-style console view for the focused Chat screen and In-Bed Chat
 * screen. Combines a slim mode-tabbed chrome header, calm translucent scrollback output canvas
 * with critically-damped {@link SpringMotion} scroll interpolation and 2px scrollbar, inline
 * docked Brigadier command suggestions / syntax usage drawer, and a seamless chromeless prompt row
 * inside one compact bottom-left architectural terminal window that stays clear of the hotbar.
 */
public final class ChatScreenView {
    static final float WINDOW_LEFT = 18f;
    static final float WINDOW_BOTTOM = 16f;
    static final float MIN_WINDOW_WIDTH = 280f;
    static final float MAX_WINDOW_WIDTH = 440f;
    static final float HEADER_HEIGHT = 28f;
    static final float PROMPT_HEIGHT = 36f;
    static final float PROMPT_GUTTER_WIDTH = 28f;
    static final float MIN_FEED_HEIGHT = 54f;
    static final float MAX_FEED_HEIGHT_WITH_DRAWER = 220f;
    static final float LEAVE_BED_HEIGHT = 36f;
    static final float LEAVE_BED_BOTTOM = 126f;
    static final float SUGGESTION_ROW_HEIGHT = 22f;
    static final float USAGE_LINE_HEIGHT = 20f;
    static final float TOOLTIP_STRIP_HEIGHT = 20f;
    static final float SUGGESTION_PAD_Y = 4f;
    static final int SUGGESTION_MAX_VISIBLE = 7;
    static final float SELECTION_BAR_WIDTH = 2.5f;
    static final float SCROLLBAR_WIDTH = 2f;
    static final float NEW_MESSAGES_PILL_HEIGHT = 22f;

    private static final float MAX_VISUAL_SCROLL_CLAMP_LINES = 4.0f;
    private static final SpringSpec CRITICAL_SCROLL_SPRING = new SpringSpec(360f, 1.0f, 0.005f);

    private final Box root;
    private final ChatTerminalWindowNode terminalWindow;
    private final ChatTerminalHeaderNode headerNode;
    private final ChatFeedPanelNode feedPanel;
    private final ChatSuggestionsDrawerNode suggestionsDrawer;
    private final ChatPromptRowNode promptRow;
    private final TextInput chatInput;
    private final Box leaveBedWrapper;
    private final BevelButton leaveBedButton;

    private ChatHudState.ChatScreenState currentState = ChatHudState.ChatScreenState.EMPTY;
    private @Nullable Runnable leaveBedAction;
    private @Nullable Runnable scrollToBottomAction;
    private @Nullable IntConsumer suggestionClickAction;
    private @Nullable Consumer<Boolean> modeSwitchAction;

    public ChatScreenView() {
        this.root = Ui.box().id("chat-screen-root").fillSize();

        this.chatInput = Ui.textInput()
            .id("chat-input")
            .chromeless(true)
            .fontSize(13f)
            .height(PROMPT_HEIGHT - 2f)
            .grow(1f)
            .shrink(1f);

        this.headerNode = new ChatTerminalHeaderNode()
            .id("chat-terminal-header")
            .height(HEADER_HEIGHT)
            .shrink(0f);

        this.feedPanel = new ChatFeedPanelNode()
            .id("chat-feed-panel")
            .shrink(0f);

        this.suggestionsDrawer = new ChatSuggestionsDrawerNode()
            .id("chat-suggestions-drawer")
            .shrink(0f)
            .visible(false);

        this.promptRow = new ChatPromptRowNode(chatInput)
            .id("chat-prompt-row")
            .row()
            .alignItems(FlexAlign.CENTER)
            .height(PROMPT_HEIGHT)
            .padding(PROMPT_GUTTER_WIDTH, 1f, 6f, 0f)
            .shrink(0f)
            .children(chatInput);

        this.terminalWindow = new ChatTerminalWindowNode()
            .id("chat-terminal-window")
            .absolute()
            .left(WINDOW_LEFT)
            .bottom(WINDOW_BOTTOM)
            .width(ChatHudState.DEFAULT_WIDTH_LOGICAL)
            .column()
            .alignItems(FlexAlign.STRETCH)
            .children(headerNode, feedPanel, suggestionsDrawer, promptRow);

        this.leaveBedButton = Ui.button("")
            .id("chat-leave-bed-button")
            .accent()
            .height(LEAVE_BED_HEIGHT)
            .minWidth(216f)
            .onClick(() -> {
                if (leaveBedAction != null) {
                    leaveBedAction.run();
                }
            });
        this.leaveBedWrapper = Ui.box()
            .id("chat-leave-bed-wrapper")
            .absolute()
            .left(0f)
            .right(0f)
            .bottom(LEAVE_BED_BOTTOM)
            .height(LEAVE_BED_HEIGHT)
            .row()
            .justifyContent(Justify.CENTER)
            .alignItems(FlexAlign.CENTER)
            .visible(false)
            .children(leaveBedButton);

        this.root.children(leaveBedWrapper, terminalWindow);
    }

    /**
     * Returns the retained root container node of the focused chat screen.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the retained {@link TextInput} embedded inside the terminal prompt row.
     */
    public TextInput input() {
        return chatInput;
    }

    /**
     * Returns the retained In-Bed Leave Bed action button.
     */
    public BevelButton leaveBedButton() {
        return leaveBedButton;
    }

    /**
     * Returns the last applied chat screen state snapshot.
     */
    public ChatHudState.ChatScreenState state() {
        return currentState;
    }

    /**
     * Returns the logical viewport bounds of the focused chat feed content area (for click and
     * hover hit-testing in {@code RodelChatScreenSupport}).
     */
    public Rect feedContentBounds() {
        return feedPanel.viewportBounds();
    }

    /**
     * Returns the logical bounds of the inline command suggestions or usage drawer, or
     * {@link Rect#ZERO} when hidden.
     */
    public Rect suggestionsBounds() {
        return suggestionsDrawer.activeBounds();
    }

    /**
     * Returns the logical bounds of the unified bottom-left terminal window.
     */
    public Rect terminalWindowBounds() {
        return terminalWindow.bounds();
    }

    /**
     * Maps a logical pointer coordinate into a bottom-up visible chat line index
     * ({@code 0 .. visibleLines.size() - 1}), or {@code -1} when outside the feed or over the
     * clickable "New messages" pill.
     */
    public int lineIndexAt(float logicalX, float logicalY) {
        return feedPanel.lineIndexAt(logicalX, logicalY);
    }

    /**
     * Maps a logical pointer coordinate into a visible suggestion row index
     * ({@code 0 .. visibleItems - 1}), or {@code -1} when outside the popup rows.
     */
    public int suggestionIndexAt(float logicalX, float logicalY) {
        return suggestionsDrawer.suggestionIndexAt(logicalX, logicalY);
    }

    /**
     * Registers the callback invoked when the In-Bed Leave Bed button is pressed.
     */
    public void setLeaveBedAction(@Nullable Runnable action) {
        this.leaveBedAction = action;
    }

    /**
     * Registers the callback invoked when the clickable "New messages" pill is pressed.
     */
    public void setScrollToBottomAction(@Nullable Runnable action) {
        this.scrollToBottomAction = action;
    }

    /**
     * Registers the callback invoked when a visible suggestion row is clicked.
     */
    public void setSuggestionClickAction(@Nullable IntConsumer action) {
        this.suggestionClickAction = action;
    }

    /**
     * Registers the callback invoked when the user clicks the Chat ({@code false}) or Command
     * ({@code true}) tab in the terminal header.
     */
    public void setModeSwitchAction(@Nullable Consumer<Boolean> action) {
        this.modeSwitchAction = action;
    }

    /**
     * Applies {@code nextState} to the retained focused chat screen nodes without rebuilding the
     * widget tree or interrupting IME composition in {@link #input()}.
     */
    public void update(ChatHudState.ChatScreenState nextState) {
        ChatHudState.ChatScreenState resolved = Objects.requireNonNull(nextState, "nextState");
        ChatHudState.ChatFeedState feed = resolved.feed();
        ChatHudState.SuggestionsState suggestions = resolved.suggestions();

        float targetWidth = clampWindowWidth(feed.widthLogical());
        if (Math.abs(clampWindowWidth(currentState.feed().widthLogical()) - targetWidth) > 0.01f) {
            terminalWindow.width(targetWidth);
        }

        boolean drawerActive = suggestions.hasPopupItems() || suggestions.hasUsageBar();
        boolean structuralFeed = !currentState.feed().isStructurallyCompatible(feed)
            || (currentState.suggestions().hasPopupItems() || currentState.suggestions().hasUsageBar()) != drawerActive;

        headerNode.updateTabs(resolved.chatTabLabel(), resolved.commandTabLabel(), isCommandMode());
        feedPanel.updateFeed(feed, resolved.newMessagesLabel(), drawerActive, structuralFeed);

        if (!Objects.equals(chatInput.placeholder(), resolved.inputPlaceholder())) {
            chatInput.placeholder(resolved.inputPlaceholder());
        }
        promptRow.setCommandMode(isCommandMode());

        boolean showLeaveBed = resolved.inBedMode() && !resolved.leaveBedLabel().isBlank();
        leaveBedWrapper.visible(showLeaveBed);
        leaveBedButton.visible(showLeaveBed);
        if (showLeaveBed && !resolved.leaveBedLabel().equals(leaveBedButton.label())) {
            leaveBedButton.label(resolved.leaveBedLabel());
        }

        suggestionsDrawer.updateSuggestions(suggestions);

        this.currentState = resolved;
    }

    private boolean isCommandMode() {
        return chatInput.text().startsWith("/");
    }

    private static float clampWindowWidth(float rawWidth) {
        if (!Float.isFinite(rawWidth)) {
            return ChatHudState.DEFAULT_WIDTH_LOGICAL;
        }
        return Math.max(MIN_WINDOW_WIDTH, Math.min(MAX_WINDOW_WIDTH, rawWidth));
    }

    private static int chromeFillColor(UiTheme theme) {
        if (theme.isHighContrast()) {
            return theme.surface();
        }
        int elevated = ColorUtil.lerp(theme.surface(), theme.surfaceHover(), theme.isLight() ? 0.35f : 0.55f);
        return ColorUtil.withAlpha(elevated, theme.isLight() ? 0.62f : 0.52f);
    }

    private static int secondaryTextColor(UiTheme theme) {
        return theme.isHighContrast() ? theme.ink() : ColorUtil.lerp(theme.ink(), theme.muted(), 0.38f);
    }

    private static int hairlineColor(UiTheme theme) {
        if (theme.isHighContrast()) {
            return theme.edge();
        }
        return ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.52f : 0.44f);
    }

    private static int activeAccentColor(UiTheme theme) {
        if (theme.isHighContrast()) {
            return theme.focus();
        }
        return theme.isLight() ? theme.focus() : theme.primary();
    }

    private static final class ChatTerminalWindowNode extends UiNode<ChatTerminalWindowNode> {
        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            ChatHudView.paintTerminalBackdrop(canvas, ctx.theme(), bounds(), true);
        }

        @Override
        protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            ChatHudView.paintTerminalFrame(canvas, ctx.theme(), bounds(), true);
        }
    }

    private final class ChatTerminalHeaderNode extends UiNode<ChatTerminalHeaderNode> {
        private static final float TAB_FONT_SIZE = 11.5f;
        private static final float TAB_PAD_X = 10f;
        private static final float TAB_START_X = 6f;
        private static final float TAB_GAP = 4f;
        private static final float TAB_ICON_SIZE = 11.5f;
        private static final float TAB_ICON_GAP = 5f;
        private static final float TAB_ACCENT_HEIGHT = 2f;

        private String chatLabel = "Chat";
        private String commandLabel = "Command";
        private boolean cachedCommandMode;
        private Rect chatTabRect = Rect.ZERO;
        private Rect commandTabRect = Rect.ZERO;
        private int hoveredTab = -1;
        private int pressedTab = -1;

        void updateTabs(String nextChatLabel, String nextCommandLabel, boolean commandMode) {
            boolean changed = !Objects.equals(this.chatLabel, nextChatLabel)
                || !Objects.equals(this.commandLabel, nextCommandLabel)
                || this.cachedCommandMode != commandMode;
            this.chatLabel = nextChatLabel;
            this.commandLabel = nextCommandLabel;
            this.cachedCommandMode = commandMode;
            if (changed) {
                markVisualDirty();
            }
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return hoveredTab >= 0 ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (button != 0) {
                return false;
            }
            int tab = tabIndexAt(x, y);
            if (tab >= 0) {
                pressedTab = tab;
                markVisualDirty();
                return true;
            }
            return false;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button != 0) {
                return false;
            }
            int started = pressedTab;
            pressedTab = -1;
            if (started >= 0 && inside && tabIndexAt(x, y) == started) {
                if (modeSwitchAction != null) {
                    modeSwitchAction.accept(started == 1);
                }
                markVisualDirty();
                return true;
            }
            markVisualDirty();
            return false;
        }

        private int tabIndexAt(float x, float y) {
            if (!chatTabRect.isEmpty() && chatTabRect.contains(x, y)) {
                return 0;
            }
            if (!commandTabRect.isEmpty() && commandTabRect.contains(x, y)) {
                return 1;
            }
            return -1;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                chatTabRect = Rect.ZERO;
                commandTabRect = Rect.ZERO;
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();
            float radius = theme.cornerRadius();
            boolean commandActive = isCommandMode();

            HudWidgetNodes.emitFlat(canvas, bounds(), radius, chromeFillColor(theme));
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(bounds().x(), bounds().bottom() - 1f, bounds().width(), 1f),
                radius,
                hairlineColor(theme)
            );

            float tabH = Math.max(18f, bounds().height() - 1f);
            float chatTextW = measurer.measureWidth(chatLabel, FontRole.UI_SEMIBOLD, TAB_FONT_SIZE);
            float chatTabW = TAB_PAD_X * 2f + TAB_ICON_SIZE + TAB_ICON_GAP + chatTextW;

            float cmdPrefixW = measurer.measureWidth(">_", FontRole.UI_SEMIBOLD, TAB_FONT_SIZE);
            float cmdTextW = measurer.measureWidth(commandLabel, FontRole.UI_SEMIBOLD, TAB_FONT_SIZE);
            float cmdTabW = TAB_PAD_X * 2f + cmdPrefixW + TAB_ICON_GAP + cmdTextW;

            chatTabRect = new Rect(bounds().x() + TAB_START_X, bounds().y(), chatTabW, tabH);
            commandTabRect = new Rect(chatTabRect.right() + TAB_GAP, bounds().y(), cmdTabW, tabH);

            hoveredTab = (isHovered() && ctx.hasPointer()) ? tabIndexAt(ctx.pointerX(), ctx.pointerY()) : -1;
            if (hoveredTab >= 0) {
                ctx.requestCursor(CursorShape.POINTER);
            }

            paintTab(canvas, measurer, theme, chatTabRect, true, !commandActive, hoveredTab == 0, chatLabel);
            paintTab(canvas, measurer, theme, commandTabRect, false, commandActive, hoveredTab == 1, commandLabel);
        }

        private void paintTab(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            Rect tabRect,
            boolean isChatTab,
            boolean active,
            boolean hovered,
            String label
        ) {
            float radius = theme.cornerRadius();
            int accent = activeAccentColor(theme);
            if (active) {
                int activeFill = theme.isHighContrast()
                    ? theme.surfaceHover()
                    : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.50f : 0.36f);
                HudWidgetNodes.emitFlat(canvas, tabRect, radius, activeFill);
                HudWidgetNodes.emitFlat(
                    canvas,
                    new Rect(tabRect.x(), tabRect.bottom() - TAB_ACCENT_HEIGHT, tabRect.width(), TAB_ACCENT_HEIGHT),
                    radius,
                    accent
                );
            } else if (hovered) {
                int hoverFill = theme.isHighContrast()
                    ? theme.surfaceHover()
                    : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.46f : 0.30f);
                HudWidgetNodes.emitFlat(canvas, tabRect, radius, hoverFill);
            }

            FontRole role = active ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
            float lineH = measurer.lineHeight(role, TAB_FONT_SIZE);
            float textY = Math.round(tabRect.y() + (tabRect.height() - lineH) * 0.5f);
            int labelColor = active
                ? (theme.isHighContrast() ? theme.focus() : theme.ink())
                : (hovered ? theme.ink() : theme.muted());
            int glyphColor = active ? accent : (hovered ? secondaryTextColor(theme) : theme.muted());

            float cursorX = tabRect.x() + TAB_PAD_X;
            if (isChatTab) {
                float iconY = Math.round(tabRect.y() + (tabRect.height() - TAB_ICON_SIZE) * 0.5f);
                canvas.icon(IconId.CHAT, cursorX, iconY, TAB_ICON_SIZE, glyphColor, true);
                cursorX += TAB_ICON_SIZE + TAB_ICON_GAP;
            } else {
                float prefixW = measurer.measureWidth(">_", FontRole.UI_SEMIBOLD, TAB_FONT_SIZE);
                canvas.text(
                    ">_",
                    cursorX,
                    textY,
                    prefixW + 2f,
                    FontRole.UI_SEMIBOLD,
                    TAB_FONT_SIZE,
                    glyphColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                cursorX += prefixW + TAB_ICON_GAP;
            }

            float availW = Math.max(12f, tabRect.right() - cursorX - TAB_PAD_X * 0.5f);
            canvas.text(
                label,
                cursorX,
                textY,
                availW,
                role,
                TAB_FONT_SIZE,
                labelColor,
                DrawCommand.TextAlign.LEFT,
                true
            );
        }
    }

    private final class ChatFeedPanelNode extends UiNode<ChatFeedPanelNode> {
        private ChatHudState.ChatFeedState feed = ChatHudState.ChatFeedState.EMPTY;
        private String newMessagesLabel = "New messages";
        private boolean drawerActive;
        private final SpringMotion scrollSpring = new SpringMotion(0f, CRITICAL_SCROLL_SPRING);
        private boolean scrollInitialized;
        private Rect lastViewportBounds = Rect.ZERO;
        private Rect lastPillBounds = Rect.ZERO;
        private float lastBottomCursor;
        private int lastRenderedCount;
        private boolean pillPressed;

        void updateFeed(
            ChatHudState.ChatFeedState next,
            String nextNewMessagesLabel,
            boolean nextDrawerActive,
            boolean structural
        ) {
            boolean changed = !this.feed.equals(next)
                || !Objects.equals(this.newMessagesLabel, nextNewMessagesLabel)
                || this.drawerActive != nextDrawerActive;
            this.feed = next;
            this.newMessagesLabel = nextNewMessagesLabel != null && !nextNewMessagesLabel.isBlank()
                ? nextNewMessagesLabel
                : "New messages";
            this.drawerActive = nextDrawerActive;

            float targetScroll = next.scrollOffsetLines();
            if (!scrollInitialized) {
                scrollSpring.snap(targetScroll);
                scrollInitialized = true;
            } else if (Math.abs(scrollSpring.target() - targetScroll) > 0.001f) {
                scrollSpring.setTarget(targetScroll);
            }

            if (structural) {
                markLayoutDirty();
            } else if (changed) {
                markVisualDirty();
            }
        }

        Rect viewportBounds() {
            return lastViewportBounds;
        }

        int lineIndexAt(float logicalX, float logicalY) {
            if (!isVisible() || lastViewportBounds.isEmpty() || lastRenderedCount <= 0) {
                return -1;
            }
            if (!lastPillBounds.isEmpty() && lastPillBounds.contains(logicalX, logicalY)) {
                return -1;
            }
            if (!lastViewportBounds.contains(logicalX, logicalY)) {
                return -1;
            }
            float deltaFromBottom = lastBottomCursor - logicalY;
            if (deltaFromBottom < 0f) {
                return -1;
            }
            int idx = (int) Math.floor(deltaFromBottom / ChatHudView.LINE_HEIGHT);
            return (idx >= 0 && idx < lastRenderedCount) ? idx : -1;
        }

        private float effectiveMaxHeight() {
            float raw = feed.maxHeightLogical();
            return drawerActive ? Math.min(raw, MAX_FEED_HEIGHT_WITH_DRAWER) : raw;
        }

        private float extraNoticeHeight() {
            float extra = 0f;
            if (feed.restrictedNotice() != null) {
                extra += ChatHudView.NOTICE_HEIGHT
                    + (feed.visibleLines().isEmpty() && feed.queueNotice() == null ? 0f : ChatHudView.NOTICE_GAP);
            }
            if (feed.queueNotice() != null) {
                extra += ChatHudView.NOTICE_HEIGHT
                    + (feed.visibleLines().isEmpty() ? 0f : ChatHudView.NOTICE_GAP);
            }
            return extra;
        }

        private int renderedLineCount() {
            int count = feed.visibleLines().size();
            if (count == 0) {
                return 0;
            }
            float availH = Math.max(
                ChatHudView.LINE_HEIGHT,
                effectiveMaxHeight() - ChatHudView.PAD_Y * 2f - extraNoticeHeight()
            );
            int maxFit = Math.max(1, (int) Math.floor(availH / ChatHudView.LINE_HEIGHT));
            return Math.min(count, maxFit);
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            int lines = renderedLineCount();
            float contentH = ChatHudView.PAD_Y * 2f + extraNoticeHeight() + lines * ChatHudView.LINE_HEIGHT;
            float desiredH = Math.min(effectiveMaxHeight(), Math.max(MIN_FEED_HEIGHT, contentH));
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : clampWindowWidth(feed.widthLogical());
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : desiredH;
            return new Size2f(w, h);
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            if (scrollSpring.isActive()) {
                scrollSpring.advance(deltaSeconds, instant);
                markVisualDirty();
            }
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (button == 0 && !lastPillBounds.isEmpty() && lastPillBounds.contains(x, y)) {
                pillPressed = true;
                markVisualDirty();
                return true;
            }
            return false;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (pillPressed && button == 0) {
                pillPressed = false;
                boolean hitPill = inside && !lastPillBounds.isEmpty() && lastPillBounds.contains(x, y);
                if (hitPill && scrollToBottomAction != null) {
                    scrollToBottomAction.run();
                }
                markVisualDirty();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                lastViewportBounds = Rect.ZERO;
                lastPillBounds = Rect.ZERO;
                lastRenderedCount = 0;
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();

            if (theme.isHighContrast() && scrollSpring.isActive()) {
                scrollSpring.snap(feed.scrollOffsetLines());
            }

            float innerX = bounds().x() + 4f;
            float innerW = Math.max(0f, bounds().width() - 8f);
            float topCursor = bounds().y() + ChatHudView.PAD_Y;
            float bottomCursor = bounds().bottom() - ChatHudView.PAD_Y;

            String restricted = feed.restrictedNotice();
            if (restricted != null) {
                Rect noticeRect = new Rect(innerX, topCursor, innerW, ChatHudView.NOTICE_HEIGHT);
                ChatHudView.paintNoticeStrip(
                    canvas,
                    measurer,
                    theme,
                    noticeRect,
                    IconId.WARNING,
                    restricted,
                    theme.semantics().warning(),
                    theme.semantics().warningSurface()
                );
                topCursor += ChatHudView.NOTICE_HEIGHT + ChatHudView.NOTICE_GAP;
            }

            String queue = feed.queueNotice();
            if (queue != null) {
                Rect queueRect = new Rect(innerX, bottomCursor - ChatHudView.NOTICE_HEIGHT, innerW, ChatHudView.NOTICE_HEIGHT);
                ChatHudView.paintNoticeStrip(
                    canvas,
                    measurer,
                    theme,
                    queueRect,
                    IconId.INFO,
                    queue,
                    theme.semantics().info(),
                    ColorUtil.withAlpha(theme.semantics().infoSurface(), theme.isLight() ? 0.85f : 0.78f)
                );
                bottomCursor -= ChatHudView.NOTICE_HEIGHT + ChatHudView.NOTICE_GAP;
            }

            float viewportH = Math.max(0f, bottomCursor - topCursor);
            lastViewportBounds = viewportH > 1f
                ? new Rect(bounds().x() + 1f, topCursor, Math.max(0f, bounds().width() - 2f), viewportH)
                : Rect.ZERO;
            lastBottomCursor = bottomCursor;

            List<ChatHudState.ChatLineEntry> visibleLines = feed.visibleLines();
            int count = renderedLineCount();
            lastRenderedCount = count;

            if (count > 0 && !lastViewportBounds.isEmpty()) {
                float lineTextH = measurer.lineHeight(FontRole.UI_REGULAR, ChatHudView.CHAT_FONT_SIZE);
                boolean showScrollbar = feed.totalLines() > Math.max(1, feed.visibleCapacityLines());
                float rightEdge = bounds().right() - ChatHudView.RIGHT_PAD - (showScrollbar ? 5f : 0f);

                float deltaLines = scrollSpring.value() - feed.scrollOffsetLines();
                float clampedDelta = Math.max(-MAX_VISUAL_SCROLL_CLAMP_LINES, Math.min(MAX_VISUAL_SCROLL_CLAMP_LINES, deltaLines));
                float scrollShiftY = theme.isHighContrast() ? 0f : -clampedDelta * ChatHudView.LINE_HEIGHT;

                canvas.pushClip(lastViewportBounds);
                try {
                    for (int i = 0; i < count; i++) {
                        float rowY = bottomCursor - (i + 1) * ChatHudView.LINE_HEIGHT + scrollShiftY;
                        ChatHudView.paintChatRow(
                            canvas,
                            measurer,
                            theme,
                            visibleLines,
                            i,
                            count,
                            bounds().x(),
                            rightEdge,
                            rowY,
                            ChatHudView.LINE_HEIGHT,
                            lineTextH,
                            false
                        );
                    }
                } finally {
                    canvas.popClip();
                }

                if (showScrollbar) {
                    paintEdgeScrollbar(canvas, theme, topCursor, viewportH);
                }
            }

            if (feed.newMessagesBelow() && !lastViewportBounds.isEmpty()) {
                paintNewMessagesPill(canvas, measurer, theme, ctx);
            } else {
                lastPillBounds = Rect.ZERO;
            }

            if (feed.hoveredTagTooltip() != null && isHovered() && !lastViewportBounds.isEmpty()) {
                ctx.requestTooltip(new TooltipRequest(feed.hoveredTagTooltip(), lastViewportBounds));
            }
        }

        private void paintEdgeScrollbar(SceneCanvas canvas, UiTheme theme, float trackY, float trackH) {
            if (trackH <= 4f) {
                return;
            }
            int total = Math.max(1, feed.totalLines());
            int capacity = Math.max(1, Math.min(total, feed.visibleCapacityLines()));
            float maxScroll = Math.max(1f, total - capacity);
            float visualScroll = Math.max(0f, Math.min(maxScroll, scrollSpring.value()));
            float scrollFraction = visualScroll / maxScroll;

            float thumbH = Math.max(18f, trackH * ((float) capacity / (float) total));
            float travel = Math.max(0f, trackH - thumbH);
            float thumbY = trackY + travel * (1f - scrollFraction);
            float thumbX = bounds().right() - 1f - SCROLLBAR_WIDTH;
            float radius = theme.cornerRadius();

            int trackColor = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.25f : 0.20f);
            HudWidgetNodes.emitFlat(canvas, new Rect(thumbX, trackY, SCROLLBAR_WIDTH, trackH), radius, trackColor);

            int thumbColor = theme.isHighContrast()
                ? theme.focus()
                : ColorUtil.withAlpha(activeAccentColor(theme), theme.isLight() ? 0.85f : 0.80f);
            HudWidgetNodes.emitFlat(canvas, new Rect(thumbX, thumbY, SCROLLBAR_WIDTH, thumbH), radius, thumbColor);
        }

        private void paintNewMessagesPill(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            UiContext ctx
        ) {
            float fontSize = 11.5f;
            float iconSize = 11f;
            float textW = measurer.measureWidth(newMessagesLabel, FontRole.UI_SEMIBOLD, fontSize);
            float pillW = 8f + iconSize + 4f + textW + 10f;
            float pillX = lastViewportBounds.right() - pillW - 6f;
            float pillY = lastViewportBounds.bottom() - NEW_MESSAGES_PILL_HEIGHT - 2f;
            lastPillBounds = new Rect(pillX, pillY, pillW, NEW_MESSAGES_PILL_HEIGHT);

            boolean pillHovered = isHovered() && ctx.hasPointer() && lastPillBounds.contains(ctx.pointerX(), ctx.pointerY());
            if (pillHovered) {
                ctx.requestCursor(CursorShape.POINTER);
            }

            float radius = theme.cornerRadius();
            int fill = theme.isHighContrast()
                ? (pillHovered ? theme.surfaceHover() : theme.surface())
                : ColorUtil.withAlpha(
                    pillPressed ? theme.primaryPressed() : (pillHovered ? theme.primaryHover() : activeAccentColor(theme)),
                    0.92f
                );
            int border = theme.isHighContrast() ? theme.focus() : activeAccentColor(theme);
            canvas.surface(lastPillBounds, radius, fill, fill, 1.0f, border, BevelStyle.FLAT, 0, 0, 0);

            int fg = theme.isHighContrast() ? theme.ink() : theme.primaryInk();
            float iconX = pillX + 8f;
            float iconY = Math.round(pillY + (NEW_MESSAGES_PILL_HEIGHT - iconSize) * 0.5f);
            canvas.icon(IconId.CHEVRON_DOWN, iconX, iconY, iconSize, fg, true);

            float lineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            canvas.text(
                newMessagesLabel,
                iconX + iconSize + 4f,
                Math.round(pillY + (NEW_MESSAGES_PILL_HEIGHT - lineH) * 0.5f),
                textW + 2f,
                FontRole.UI_SEMIBOLD,
                fontSize,
                fg,
                DrawCommand.TextAlign.LEFT,
                true
            );
        }
    }

    private final class ChatSuggestionsDrawerNode extends UiNode<ChatSuggestionsDrawerNode> {
        private ChatHudState.SuggestionsState suggestions = ChatHudState.SuggestionsState.EMPTY;
        private Rect lastRowsRect = Rect.ZERO;
        private int lastVisibleRowCount;
        private int pressedRow = -1;

        void updateSuggestions(ChatHudState.SuggestionsState next) {
            boolean wasVisible = isVisible();
            boolean nowVisible = next.hasPopupItems() || next.hasUsageBar();
            int prevRows = visibleItemCount(this.suggestions);
            int nextRows = visibleItemCount(next);
            boolean prevTip = this.suggestions.activeTooltip() != null && this.suggestions.hasPopupItems();
            boolean nextTip = next.activeTooltip() != null && next.hasPopupItems();
            int prevUsage = this.suggestions.hasUsageBar() ? this.suggestions.usageLines().size() : 0;
            int nextUsage = next.hasUsageBar() ? next.usageLines().size() : 0;
            boolean structural = wasVisible != nowVisible
                || prevRows != nextRows
                || prevTip != nextTip
                || prevUsage != nextUsage;
            boolean changed = !this.suggestions.equals(next);

            this.suggestions = next;
            visible(nowVisible);
            if (!nowVisible) {
                lastRowsRect = Rect.ZERO;
                lastVisibleRowCount = 0;
                pressedRow = -1;
            }
            if (structural) {
                markLayoutDirty();
            } else if (changed) {
                markVisualDirty();
            }
        }

        Rect activeBounds() {
            return isVisible() ? bounds() : Rect.ZERO;
        }

        int suggestionIndexAt(float logicalX, float logicalY) {
            if (!isVisible() || !suggestions.hasPopupItems() || lastRowsRect.isEmpty() || lastVisibleRowCount <= 0) {
                return -1;
            }
            if (!lastRowsRect.contains(logicalX, logicalY)) {
                return -1;
            }
            int idx = (int) Math.floor((logicalY - lastRowsRect.y()) / SUGGESTION_ROW_HEIGHT);
            return (idx >= 0 && idx < lastVisibleRowCount) ? idx : -1;
        }

        private static int visibleItemCount(ChatHudState.SuggestionsState state) {
            return state.hasPopupItems() ? Math.min(SUGGESTION_MAX_VISIBLE, state.items().size()) : 0;
        }

        @Override
        public boolean isInteractive() {
            return isVisible() && suggestions.hasPopupItems();
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            if (!isVisible()) {
                return Size2f.ZERO;
            }
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : ChatHudState.DEFAULT_WIDTH_LOGICAL;
            float h;
            if (suggestions.hasPopupItems()) {
                int count = visibleItemCount(suggestions);
                float tipH = suggestions.activeTooltip() != null ? TOOLTIP_STRIP_HEIGHT : 0f;
                h = 1f + tipH + SUGGESTION_PAD_Y * 2f + count * SUGGESTION_ROW_HEIGHT;
            } else if (suggestions.hasUsageBar()) {
                h = 1f + SUGGESTION_PAD_Y * 2f + suggestions.usageLines().size() * USAGE_LINE_HEIGHT;
            } else {
                h = 0f;
            }
            return new Size2f(w, knownDimensions.hasHeight() ? knownDimensions.height() : h);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (button != 0 || !suggestions.hasPopupItems()) {
                return false;
            }
            int idx = suggestionIndexAt(x, y);
            if (idx >= 0) {
                pressedRow = idx;
                markVisualDirty();
                return true;
            }
            return false;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button != 0) {
                return false;
            }
            int started = pressedRow;
            pressedRow = -1;
            if (started >= 0 && inside && suggestionIndexAt(x, y) == started) {
                if (suggestionClickAction != null) {
                    suggestionClickAction.accept(started);
                }
                markVisualDirty();
                return true;
            }
            markVisualDirty();
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!isVisible() || bounds().isEmpty()) {
                lastRowsRect = Rect.ZERO;
                lastVisibleRowCount = 0;
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();
            float radius = theme.cornerRadius();

            int drawerBg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(
                    theme.isLight() ? ColorUtil.lerp(theme.surface(), theme.surfaceHover(), 0.25f) : theme.surface(),
                    theme.isLight() ? 0.40f : 0.46f
                );
            HudWidgetNodes.emitFlat(canvas, bounds(), radius, drawerBg);
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(bounds().x(), bounds().y(), bounds().width(), 1f),
                radius,
                hairlineColor(theme)
            );

            if (suggestions.hasPopupItems()) {
                renderPopupItems(canvas, measurer, theme, ctx);
            } else if (suggestions.hasUsageBar()) {
                lastRowsRect = Rect.ZERO;
                lastVisibleRowCount = 0;
                renderUsageLines(canvas, measurer, theme);
            }
        }

        private void renderPopupItems(
            SceneCanvas canvas,
            TextMeasurer measurer,
            UiTheme theme,
            UiContext ctx
        ) {
            float radius = theme.cornerRadius();
            float cursorY = bounds().y() + 1f;

            String tip = suggestions.activeTooltip();
            if (tip != null) {
                Rect tipRect = new Rect(bounds().x(), cursorY, bounds().width(), TOOLTIP_STRIP_HEIGHT);
                int tipBg = theme.isHighContrast()
                    ? theme.surface()
                    : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.34f : 0.28f);
                HudWidgetNodes.emitFlat(canvas, tipRect, radius, tipBg);
                float tipFont = 11.5f;
                float tipH = measurer.lineHeight(FontRole.UI_REGULAR, tipFont);
                canvas.text(
                    tip,
                    tipRect.x() + ChatHudView.LEFT_TEXT_INSET,
                    Math.round(tipRect.y() + (TOOLTIP_STRIP_HEIGHT - tipH) * 0.5f),
                    Math.max(24f, tipRect.width() - ChatHudView.LEFT_TEXT_INSET * 2f),
                    FontRole.UI_REGULAR,
                    tipFont,
                    secondaryTextColor(theme),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                HudWidgetNodes.emitFlat(
                    canvas,
                    new Rect(tipRect.x() + 1f, tipRect.bottom() - 1f, Math.max(0f, tipRect.width() - 2f), 1f),
                    radius,
                    ColorUtil.withAlpha(hairlineColor(theme), 0.7f)
                );
                cursorY += TOOLTIP_STRIP_HEIGHT;
            }

            List<ChatHudState.SuggestionEntry> items = suggestions.items();
            int count = visibleItemCount(suggestions);
            lastVisibleRowCount = count;
            float rowsTop = cursorY + SUGGESTION_PAD_Y;
            float rowsH = count * SUGGESTION_ROW_HEIGHT;
            lastRowsRect = new Rect(bounds().x() + 1f, rowsTop, Math.max(0f, bounds().width() - 2f), rowsH);

            int hoveredRow = (isHovered() && ctx.hasPointer()) ? suggestionIndexAt(ctx.pointerX(), ctx.pointerY()) : -1;
            if (hoveredRow >= 0) {
                ctx.requestCursor(CursorShape.POINTER);
            }

            boolean showScrollbar = suggestions.totalCount() > count && count > 0;
            float fontSize = 12.5f;
            float regularH = measurer.lineHeight(FontRole.UI_REGULAR, fontSize);
            float semiboldH = measurer.lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            int selectionColor = theme.isHighContrast()
                ? theme.focus()
                : (theme.isLight() ? theme.focus() : theme.semantics().selectionIndicator());

            for (int i = 0; i < count; i++) {
                ChatHudState.SuggestionEntry entry = items.get(i);
                float rowY = rowsTop + i * SUGGESTION_ROW_HEIGHT;
                Rect rowRect = new Rect(lastRowsRect.x(), rowY, lastRowsRect.width(), SUGGESTION_ROW_HEIGHT);

                if (entry.selected()) {
                    int selBg = theme.isHighContrast()
                        ? theme.surfaceHover()
                        : ColorUtil.withAlpha(activeAccentColor(theme), theme.isLight() ? 0.14f : 0.22f);
                    HudWidgetNodes.emitFlat(canvas, rowRect, radius, selBg);
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(rowRect.x(), rowY + 2f, SELECTION_BAR_WIDTH, SUGGESTION_ROW_HEIGHT - 4f),
                        radius,
                        selectionColor
                    );
                } else if (i == hoveredRow) {
                    int hoverBg = theme.isHighContrast()
                        ? theme.surfaceHover()
                        : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.52f : 0.34f);
                    HudWidgetNodes.emitFlat(canvas, rowRect, radius, hoverBg);
                }

                FontRole role = entry.selected() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
                float textH = entry.selected() ? semiboldH : regularH;
                int textColor = theme.isHighContrast()
                    ? (entry.selected() ? theme.focus() : theme.ink())
                    : (entry.selected() ? theme.ink() : (i == hoveredRow ? theme.ink() : secondaryTextColor(theme)));
                float textX = bounds().x() + ChatHudView.LEFT_TEXT_INSET;
                float textMaxW = Math.max(24f, bounds().right() - textX - ChatHudView.RIGHT_PAD - (showScrollbar ? 5f : 0f));

                canvas.text(
                    entry.text(),
                    textX,
                    Math.round(rowY + (SUGGESTION_ROW_HEIGHT - textH) * 0.5f),
                    textMaxW,
                    role,
                    fontSize,
                    textColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }

            if (showScrollbar) {
                int total = Math.max(count, suggestions.totalCount());
                float maxOffset = Math.max(1f, total - count);
                float frac = Math.max(0f, Math.min(1f, suggestions.scrollOffset() / maxOffset));
                float thumbH = Math.max(14f, rowsH * ((float) count / (float) total));
                float thumbY = rowsTop + (rowsH - thumbH) * frac;
                float thumbX = bounds().right() - 1f - SCROLLBAR_WIDTH;
                int thumbColor = theme.isHighContrast()
                    ? theme.focus()
                    : ColorUtil.withAlpha(activeAccentColor(theme), theme.isLight() ? 0.72f : 0.68f);
                HudWidgetNodes.emitFlat(canvas, new Rect(thumbX, thumbY, SCROLLBAR_WIDTH, thumbH), radius, thumbColor);
            }
        }

        private void renderUsageLines(SceneCanvas canvas, TextMeasurer measurer, UiTheme theme) {
            List<HudRichText.Line> usage = suggestions.usageLines();
            float fontSize = 12f;
            float lineH = measurer.lineHeight(FontRole.UI_REGULAR, fontSize);
            float textX = bounds().x() + ChatHudView.LEFT_TEXT_INSET;
            float textMaxW = Math.max(24f, bounds().right() - textX - ChatHudView.RIGHT_PAD);
            float startY = bounds().y() + 1f + SUGGESTION_PAD_Y;
            for (int i = 0; i < usage.size(); i++) {
                float rowY = startY + i * USAGE_LINE_HEIGHT;
                HudRichText.renderLine(
                    canvas,
                    measurer,
                    theme,
                    usage.get(i),
                    textX,
                    Math.round(rowY + (USAGE_LINE_HEIGHT - lineH) * 0.5f),
                    textMaxW,
                    fontSize,
                    secondaryTextColor(theme),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }
        }
    }

    private static final class ChatPromptRowNode extends UiNode<ChatPromptRowNode> {
        private final TextInput inputNode;
        private boolean cachedCommandMode;

        ChatPromptRowNode(TextInput inputNode) {
            this.inputNode = inputNode;
        }

        void setCommandMode(boolean commandMode) {
            if (this.cachedCommandMode != commandMode) {
                this.cachedCommandMode = commandMode;
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            TextMeasurer measurer = ctx.textMeasurer();
            float radius = theme.cornerRadius();
            boolean commandMode = inputNode.text().startsWith("/");

            HudWidgetNodes.emitFlat(canvas, bounds(), radius, chromeFillColor(theme));
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(bounds().x(), bounds().y(), bounds().width(), 1f),
                radius,
                hairlineColor(theme)
            );

            String glyph = commandMode ? ">" : "\u203A";
            float glyphSize = commandMode ? 13.5f : 15f;
            float lineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, glyphSize);
            int glyphColor = commandMode
                ? activeAccentColor(theme)
                : (theme.isHighContrast() ? theme.ink() : theme.muted());
            canvas.text(
                glyph,
                bounds().x() + 2f,
                Math.round(bounds().y() + 1f + (bounds().height() - 1f - lineH) * 0.5f),
                PROMPT_GUTTER_WIDTH - 4f,
                FontRole.UI_SEMIBOLD,
                glyphSize,
                glyphColor,
                DrawCommand.TextAlign.CENTER,
                true
            );
        }
    }
}
