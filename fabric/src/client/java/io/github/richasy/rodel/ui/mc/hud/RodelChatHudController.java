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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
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

    private final RodelHudHost unfocusedHost = new RodelHudHost("hud_chat_unfocused");
    private final ChatHudView unfocusedView = new ChatHudView();
    private boolean mounted;
    private ChatHudState.ChatFeedState lastFeedState = ChatHudState.ChatFeedState.EMPTY;

    // Optional dynamic bottom clearance (logical px) supplied by F3 bottom-left charts.
    private float extraBottomLeftClearanceLogical;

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
        @Nullable List<GuiMessage.Line> outVisibleSourceLines
    ) {
        if (mc.options != null && mc.options.chatVisibility().get() == ChatVisiblity.HIDDEN && !focused) {
            return ChatHudState.ChatFeedState.EMPTY;
        }
        List<GuiMessage.Line> allTrimmed = chat.trimmedMessages;
        int total = allTrimmed != null ? allTrimmed.size() : 0;
        int linesPerPage = Math.max(4, chat.getLinesPerPage());
        int scrollPos = focused ? Math.max(0, Math.min(chat.chatScrollbarPos, Math.max(0, total - 1))) : 0;

        double chatScale = Math.max(0.5, chat.getScale());
        float widthLogical = Mth.clamp(
            (float) (chat.getWidth() * chatScale * 0.55 / RodelHudHost.DESIGN_SCALE) + 28f,
            320f,
            404f
        );
        float maxHeightLogical = Mth.clamp(
            (float) (chat.getHeight() * chatScale / RodelHudHost.DESIGN_SCALE) + 28f,
            focused ? 180f : 120f,
            focused ? 340f : 240f
        );
        float baseBottom = focused
            ? 16f
            : Math.max(128f, extraBottomLeftClearanceLogical + 28f);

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
            GuiMessage.Line line = allTrimmed.get(idx);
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

    /**
     * Resolves the Minecraft {@link Style} under a logical horizontal offset within a rendered
     * MiSans {@link GuiMessage.Line} so click and hover interactions align to Rodel's exact typography.
     */
    public static @Nullable Style resolveStyleAt(
        Minecraft mc,
        GuiMessage.Line line,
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
        t = Mth.clamp(t, 0f, 1f);
        return t * t;
    }
}
