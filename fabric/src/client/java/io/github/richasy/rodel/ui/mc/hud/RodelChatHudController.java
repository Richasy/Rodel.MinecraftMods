package io.github.richasy.rodel.ui.mc.hud;

import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState;
import io.github.richasy.rodel.ui.screens.hud.ChatHudView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Live Minecraft 26.3 gameplay controller for unfocused HUD chat ({@code VanillaHudElements.CHAT})
 * and shared chat feed projection used by {@link RodelChatScreen} and {@link RodelInBedChatScreen}.
 */
public final class RodelChatHudController {
    private static final int FADE_START_TICKS = 180;
    private static final int FADE_END_TICKS = 200;
    private static final float CHAT_FONT_SIZE_LOGICAL = 12.5f;
    private static final RodelChatHudController INSTANCE = new RodelChatHudController();

    /**
     * Version-neutral wrapped chat line preserving exact Minecraft {@link Style} runs and trust tags.
     */
    record WrappedChatLine(
        int addedTime,
        FormattedCharSequence content,
        @Nullable GuiMessageTag tag,
        boolean endOfEntry
    ) {}

    private final RodelHudHost unfocusedHost = new RodelHudHost("hud_chat_unfocused");
    private final ChatHudView unfocusedView = new ChatHudView();
    private boolean mounted;
    private ChatHudState.ChatFeedState lastFeedState = ChatHudState.ChatFeedState.EMPTY;

    // Optional dynamic bottom clearance (logical px) supplied by F3 bottom-left charts.
    private float extraBottomLeftClearanceLogical;

    // Cached FreeType MiSans-wrapped visual lines so steady 60..240 FPS frames do zero re-wrapping.
    private List<WrappedChatLine> cachedWrappedLines = List.of();
    private int cachedSourceCount = -1;
    private @Nullable Object cachedNewestIdentity;
    private int cachedNewestAddedTime = Integer.MIN_VALUE;
    private int cachedOldestAddedTime = Integer.MIN_VALUE;
    private int cachedWrapWidthKey = -1;
    private int cachedDeviceScaleKey = -1;
    private boolean cachedUseFt;
    private boolean cachedFromAllMessages;
    private int lastWrappedTotalLines;

    private RodelChatHudController() {}

    public static RodelChatHudController get() {
        return INSTANCE;
    }

    public boolean isEnabled() {
        return RodelUiConfig.get().ingameHudEnabled();
    }

    public void setExtraBottomLeftClearanceLogical(float clearanceLogical) {
        this.extraBottomLeftClearanceLogical = Math.max(0f, clearanceLogical);
    }

    public float extraBottomLeftClearanceLogical() {
        return extraBottomLeftClearanceLogical;
    }

    public int lastWrappedTotalLines() {
        return lastWrappedTotalLines;
    }

    /**
     * Replaces {@code VanillaHudElements.CHAT} when chat is unfocused.
     */
    public boolean renderUnfocusedChat(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || mc.gui.hud == null || mc.gui.hud.isHidden()) {
            return true;
        }
        ChatComponent chat = mc.gui.hud.getChat();
        if (chat == null || chat.isChatFocused()) {
            lastFeedState = ChatHudState.ChatFeedState.EMPTY;
            return true;
        }
        if (mc.options != null && mc.options.chatVisibility().get() == ChatVisiblity.HIDDEN) {
            lastFeedState = ChatHudState.ChatFeedState.EMPTY;
            return true;
        }

        int tickCount = mc.gui.hud.getGuiTicks();
        ChatHudState.ChatFeedState nextState = captureFeedState(mc, chat, false, tickCount, null, null);
        if (!nextState.hasUnfocusedContent()) {
            lastFeedState = ChatHudState.ChatFeedState.EMPTY;
            return true;
        }

        if (!mounted) {
            unfocusedHost.setRoot(unfocusedView.root());
            mounted = true;
        }
        boolean structural = unfocusedView.update(nextState);
        if (structural) {
            unfocusedHost.markStructuralDirty();
        } else if (!nextState.equals(lastFeedState)) {
            unfocusedHost.markVisualDirty();
        }
        lastFeedState = nextState;

        graphics.nextStratum();
        PublishedHudFrame frame = unfocusedHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            unfocusedHost.emitForeground(graphics, frame, 1.0f);
        }
        return true;
    }

    /**
     * Projects Minecraft 26.3's live {@link ChatComponent} lines, scroll position, signature trust
     * tags, and queue/restriction banners into {@link ChatHudState.ChatFeedState}.
     */
    public ChatHudState.ChatFeedState captureFeedState(
        Minecraft mc,
        ChatComponent chat,
        boolean focused,
        int tickCount,
        @Nullable String hoveredTagTooltip,
        @Nullable List<WrappedChatLine> outVisibleSourceLines
    ) {
        return captureFeedState(mc, chat, focused, tickCount, hoveredTagTooltip, outVisibleSourceLines, -1);
    }

    /**
     * Projects Minecraft 26.3's live {@link ChatComponent} messages wrapped accurately to Rodel's
     * FreeType MiSans glyph metrics (eliminating CJK ellipsis truncation), plus scroll state,
     * signature trust tags, and queue/restriction banners into {@link ChatHudState.ChatFeedState}.
     */
    public ChatHudState.ChatFeedState captureFeedState(
        Minecraft mc,
        ChatComponent chat,
        boolean focused,
        int tickCount,
        @Nullable String hoveredTagTooltip,
        @Nullable List<WrappedChatLine> outVisibleSourceLines,
        int explicitScrollPos
    ) {
        if (mc.options != null && mc.options.chatVisibility().get() == ChatVisiblity.HIDDEN && !focused) {
            return ChatHudState.ChatFeedState.EMPTY;
        }
        double chatScale = Math.max(0.5, chat.getScale());
        float widthLogical;
        float baseBottom;
        if (focused) {
            widthLogical = Math.clamp(
                (float) (chat.getWidth() * chatScale * 0.55 / RodelHudHost.DESIGN_SCALE) + 28f,
                320f,
                384f
            );
            baseBottom = 16f;
        } else {
            float desiredWidthLogical = Math.clamp(
                (float) (chat.getWidth() * chatScale * 0.64 / RodelHudHost.DESIGN_SCALE) + 28f,
                352f,
                444f
            );
            float rawBottom = Math.max(128f, extraBottomLeftClearanceLogical + 28f);
            float viewportWidthLogical = mc.getWindow() != null
                ? mc.getWindow().getGuiScaledWidth() / RodelHudHost.DESIGN_SCALE
                : 1280f;
            ChatHudView.UnfocusedPlacement placement = ChatHudView.resolveUnfocusedPlacement(
                desiredWidthLogical,
                viewportWidthLogical,
                rawBottom,
                RodelHudController.get().activeBottomCenterStackHeightLogical()
            );
            widthLogical = placement.widthLogical();
            baseBottom = placement.bottomOffsetLogical();
        }
        float maxHeightLogical = Math.clamp(
            (float) (chat.getHeight() * chatScale / RodelHudHost.DESIGN_SCALE) + 28f,
            focused ? 180f : 120f,
            focused ? 340f : 240f
        );
        // Reserve exact left/right insets (12 + 10) + optional scrollbar gutter (6) + 2px AA safety.
        float wrapWidthLogical = Math.max(80f, widthLogical - (focused ? 30f : 26f));
        List<WrappedChatLine> allWrapped = resolveWrappedLines(mc, chat, wrapWidthLogical);
        int total = allWrapped.size();
        this.lastWrappedTotalLines = total;

        int linesPerPage = Math.max(4, chat.getLinesPerPage());
        int rawScroll = explicitScrollPos >= 0 ? explicitScrollPos : chat.chatScrollbarPos;
        int maxScroll = Math.max(0, total - linesPerPage);
        int scrollPos = focused ? Math.max(0, Math.min(rawScroll, maxScroll)) : 0;

        List<ChatHudState.ChatLineEntry> entries = new ArrayList<>(Math.min(linesPerPage, total));
        if (outVisibleSourceLines != null) {
            outVisibleSourceLines.clear();
        }

        int maxVisible = focused ? Math.min(linesPerPage, total - scrollPos) : Math.min(linesPerPage, total);
        for (int i = 0; i < maxVisible; i++) {
            int idx = i + scrollPos;
            if (idx < 0 || idx >= total) {
                break;
            }
            WrappedChatLine line = allWrapped.get(idx);
            float opacity;
            if (focused) {
                opacity = 1.0f;
            } else {
                int age = tickCount - line.addedTime();
                if (age >= FADE_END_TICKS) {
                    continue;
                }
                opacity = computeTimeFactor(age);
                if (opacity <= ChatHudState.OPACITY_EPSILON) {
                    continue;
                }
            }
            GuiMessageTag tag = line.tag();
            ChatHudState.TagTone tone = mapTagTone(tag);
            boolean modifiedIcon = tag != null && tag.icon() != null && line.endOfEntry();
            entries.add(new ChatHudState.ChatLineEntry(
                idx,
                RodelRichTextConverter.fromSequence(line.content()),
                opacity,
                tone,
                modifiedIcon,
                line.endOfEntry()
            ));
            if (outVisibleSourceLines != null) {
                outVisibleSourceLines.add(line);
            }
        }

        String queueNotice = null;
        long queueSize = mc.gui != null && mc.gui.chatListener() != null ? mc.gui.chatListener().queueSize() : 0L;
        if (queueSize > 0L) {
            queueNotice = Component.translatable("chat.queue", queueSize).getString();
        }

        String restrictedNotice = null;
        if (focused && mc.options != null && mc.options.chatVisibility().get() != ChatVisiblity.FULL) {
            restrictedNotice = Component.translatable("chat.disabled.options").getString();
        }

        return new ChatHudState.ChatFeedState(
            true,
            focused,
            widthLogical,
            maxHeightLogical,
            baseBottom,
            entries,
            total,
            scrollPos,
            linesPerPage,
            focused && scrollPos > 0 && chat.newMessageSinceScroll,
            restrictedNotice,
            queueNotice,
            hoveredTagTooltip
        );
    }

    private List<WrappedChatLine> resolveWrappedLines(
        Minecraft mc,
        ChatComponent chat,
        float wrapWidthLogical
    ) {
        List<GuiMessage> allMessages = chat.allMessages;
        boolean useAll = allMessages != null && !allMessages.isEmpty();
        List<GuiMessage.Line> fallbackTrimmed = chat.trimmedMessages;
        if (!useAll && (fallbackTrimmed == null || fallbackTrimmed.isEmpty())) {
            cachedWrappedLines = List.of();
            cachedSourceCount = 0;
            cachedNewestIdentity = null;
            return cachedWrappedLines;
        }

        RodelFontEngine ft = RodelFontEngine.get();
        boolean useFt = ft.isAvailable();
        float deviceScale = useFt ? ft.currentDeviceScale(RodelHudHost.DESIGN_SCALE) : 1f;
        int wrapKey = Math.round(wrapWidthLogical);
        int scaleKey = Math.round(deviceScale * 100f);

        int sourceCount = useAll ? allMessages.size() : fallbackTrimmed.size();
        Object newestId = useAll ? allMessages.getFirst() : fallbackTrimmed.getFirst();
        int newestTime = useAll ? allMessages.getFirst().addedTime() : fallbackTrimmed.getFirst().addedTime();
        int oldestTime = useAll ? allMessages.getLast().addedTime() : fallbackTrimmed.getLast().addedTime();

        if (cachedSourceCount == sourceCount
            && cachedFromAllMessages == useAll
            && cachedNewestIdentity == newestId
            && cachedNewestAddedTime == newestTime
            && cachedOldestAddedTime == oldestTime
            && cachedWrapWidthKey == wrapKey
            && cachedDeviceScaleKey == scaleKey
            && cachedUseFt == useFt
        ) {
            return cachedWrappedLines;
        }

        List<WrappedChatLine> wrapped = new ArrayList<>(Math.max(16, sourceCount * 2));
        if (useAll) {
            for (GuiMessage msg : allMessages) {
                List<FormattedCharSequence> lines = wrapSequence(
                    mc,
                    ft,
                    useFt,
                    deviceScale,
                    msg.content().getVisualOrderText(),
                    wrapWidthLogical
                );
                // ChatComponent stores newest visual line at index 0, so append each message's
                // wrapped lines bottom-up (last wrapped visual line first, first line marked endOfEntry).
                for (int i = lines.size() - 1; i >= 0; i--) {
                    wrapped.add(new WrappedChatLine(
                        msg.addedTime(),
                        lines.get(i),
                        msg.tag(),
                        i == 0
                    ));
                }
            }
        } else {
            for (GuiMessage.Line src : fallbackTrimmed) {
                List<FormattedCharSequence> lines = wrapSequence(
                    mc,
                    ft,
                    useFt,
                    deviceScale,
                    src.content(),
                    wrapWidthLogical
                );
                for (int i = lines.size() - 1; i >= 0; i--) {
                    wrapped.add(new WrappedChatLine(
                        src.addedTime(),
                        lines.get(i),
                        src.tag(),
                        i == 0 && src.endOfEntry()
                    ));
                }
            }
        }

        cachedWrappedLines = wrapped;
        cachedSourceCount = sourceCount;
        cachedFromAllMessages = useAll;
        cachedNewestIdentity = newestId;
        cachedNewestAddedTime = newestTime;
        cachedOldestAddedTime = oldestTime;
        cachedWrapWidthKey = wrapKey;
        cachedDeviceScaleKey = scaleKey;
        cachedUseFt = useFt;
        return wrapped;
    }

    private static List<FormattedCharSequence> wrapSequence(
        Minecraft mc,
        RodelFontEngine ft,
        boolean useFt,
        float deviceScale,
        FormattedCharSequence source,
        float maxWidthLogical
    ) {
        int[] cps = new int[64];
        Style[] styles = new Style[64];
        final int[] count = {0};
        final int[][] cpBox = {cps};
        final Style[][] stBox = {styles};
        source.accept((index, style, codePoint) -> {
            int n = count[0];
            if (n >= cpBox[0].length) {
                int nextCap = cpBox[0].length * 2;
                cpBox[0] = Arrays.copyOf(cpBox[0], nextCap);
                stBox[0] = Arrays.copyOf(stBox[0], nextCap);
            }
            cpBox[0][n] = codePoint;
            stBox[0][n] = style;
            count[0] = n + 1;
            return true;
        });
        int total = count[0];
        if (total == 0) {
            return List.of(FormattedCharSequence.EMPTY);
        }
        cps = cpBox[0];
        styles = stBox[0];

        List<FormattedCharSequence> result = new ArrayList<>(2);
        StringBuilder chBuf = new StringBuilder(2);
        int lineStart = 0;
        float lineW = 0f;
        int lastBreakAfter = -1;
        float widthAtBreak = 0f;

        int i = 0;
        while (i < total) {
            int cp = cps[i];
            if (cp == '\n') {
                result.add(new StyledCharSlice(cps, styles, lineStart, i));
                i++;
                lineStart = i;
                lineW = 0f;
                lastBreakAfter = -1;
                widthAtBreak = 0f;
                continue;
            }
            if (cp == '\r') {
                i++;
                continue;
            }

            Style st = styles[i];
            chBuf.setLength(0);
            chBuf.appendCodePoint(cp);
            String glyph = chBuf.toString();
            float cw;
            if (useFt) {
                FontRole role = st.isBold() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
                cw = ft.measureWidth(glyph, role, CHAT_FONT_SIZE_LOGICAL, deviceScale);
            } else {
                cw = mc.font.width(glyph) / RodelHudHost.DESIGN_SCALE;
            }

            if (i > lineStart && lineW + cw > maxWidthLogical) {
                int splitAt;
                if (lastBreakAfter > lineStart && widthAtBreak >= maxWidthLogical * 0.35f) {
                    splitAt = lastBreakAfter;
                } else {
                    splitAt = i;
                }
                int trimmedEnd = splitAt;
                while (trimmedEnd > lineStart && cps[trimmedEnd - 1] == ' ') {
                    trimmedEnd--;
                }
                result.add(new StyledCharSlice(cps, styles, lineStart, trimmedEnd));

                int nextStart = splitAt;
                while (nextStart < total && cps[nextStart] == ' ') {
                    nextStart++;
                }
                lineStart = nextStart;
                i = nextStart;
                lineW = 0f;
                lastBreakAfter = -1;
                widthAtBreak = 0f;
                continue;
            }

            lineW += cw;
            if (isWordBreakChar(cp)) {
                lastBreakAfter = i + 1;
                widthAtBreak = lineW;
            }
            i++;
        }

        if (lineStart < total || result.isEmpty()) {
            result.add(new StyledCharSlice(cps, styles, lineStart, total));
        }
        return result;
    }

    private static boolean isWordBreakChar(int cp) {
        return cp == ' '
            || cp == '\t'
            || cp == '/'
            || cp == '-'
            || cp == '?'
            || cp == '&'
            || cp == '='
            || cp == '，'
            || cp == '。'
            || cp == '；'
            || cp == '：'
            || cp == '、'
            || cp == '！'
            || cp == '？'
            || cp == '）'
            || cp == '】'
            || cp == '》';
    }

    private static final class StyledCharSlice implements FormattedCharSequence {
        private final int[] codePoints;
        private final Style[] styles;
        private final int start;
        private final int end;

        StyledCharSlice(int[] codePoints, Style[] styles, int start, int end) {
            this.codePoints = codePoints;
            this.styles = styles;
            this.start = start;
            this.end = end;
        }

        @Override
        public boolean accept(FormattedCharSink sink) {
            for (int i = start; i < end; i++) {
                if (!sink.accept(i - start, styles[i], codePoints[i])) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * Resolves the Minecraft {@link Style} under a logical horizontal offset within a rendered
     * MiSans {@link GuiMessage.Line} so click and hover interactions align to Rodel's exact typography.
     */
    public static @Nullable Style resolveStyleAt(
        Minecraft mc,
        WrappedChatLine line,
        float localXLogical
    ) {
        if (line == null || localXLogical < 0f) {
            return null;
        }
        FormattedCharSequence seq = line.content();
        RodelFontEngine ft = RodelFontEngine.get();
        boolean useFt = ft.isAvailable();
        float deviceScale = useFt ? ft.currentDeviceScale(RodelHudHost.DESIGN_SCALE) : 1f;
        final float[] cursor = {0f};
        final Style[] found = {null};
        final StringBuilder ch = new StringBuilder(2);

        seq.accept((index, style, codePoint) -> {
            ch.setLength(0);
            ch.appendCodePoint(codePoint);
            String s = ch.toString();
            float w;
            if (useFt) {
                FontRole role = style.isBold() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
                w = ft.measureWidth(s, role, CHAT_FONT_SIZE_LOGICAL, deviceScale);
            } else {
                w = mc.font.width(s) / RodelHudHost.DESIGN_SCALE;
            }
            if (localXLogical >= cursor[0] && localXLogical <= cursor[0] + w) {
                found[0] = style;
                return false;
            }
            cursor[0] += w;
            return true;
        });
        return found[0];
    }

    public static ChatHudState.TagTone mapTagTone(@Nullable GuiMessageTag tag) {
        if (tag == null) {
            return ChatHudState.TagTone.NONE;
        }
        if (Objects.equals(tag, GuiMessageTag.chatError())) {
            return ChatHudState.TagTone.ERROR;
        }
        if (Objects.equals(tag, GuiMessageTag.chatNotSecure())) {
            return ChatHudState.TagTone.NOT_SECURE;
        }
        if (tag.icon() != null || "Modified".equalsIgnoreCase(tag.logTag())) {
            return ChatHudState.TagTone.MODIFIED;
        }
        if (Objects.equals(tag, GuiMessageTag.system())
            || Objects.equals(tag, GuiMessageTag.systemSinglePlayer())
            || "System".equalsIgnoreCase(tag.logTag())
        ) {
            return ChatHudState.TagTone.SYSTEM;
        }
        return ChatHudState.TagTone.SYSTEM;
    }

    public void onDisconnect() {
        extraBottomLeftClearanceLogical = 0f;
        lastFeedState = ChatHudState.ChatFeedState.EMPTY;
        unfocusedView.update(ChatHudState.ChatFeedState.EMPTY);
    }

    private static float computeTimeFactor(int ageTicks) {
        if (ageTicks < FADE_START_TICKS) {
            return 1.0f;
        }
        float t = 1.0f - (float) (ageTicks - FADE_START_TICKS) / (float) (FADE_END_TICKS - FADE_START_TICKS);
        t = Math.clamp(t, 0f, 1f);
        return t * t;
    }
}
