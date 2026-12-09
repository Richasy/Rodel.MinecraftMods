package io.github.richasy.rodel.ui.mc.hud;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.suggestion.Suggestion;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.screens.hud.ChatHudState;
import io.github.richasy.rodel.ui.screens.hud.ChatScreenView;
import io.github.richasy.rodel.ui.screens.hud.HudRichText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared presentation &amp; interaction bridge composed by both {@link RodelChatScreen} and
 * {@link RodelInBedChatScreen} so each preserves exact vanilla inheritance ({@code instanceof ChatScreen}
 * and {@code instanceof InBedChatScreen}) while sharing Rodel's frosted chat UI, SDL 3.4 / IME
 * handling, Brigadier {@link CommandSuggestions}, and rich-text hover/click routing.
 */
final class RodelChatScreenSupport {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final float LINE_TEXT_INSET_LOGICAL = 12f;

    private final ChatScreen owner;
    private final boolean inBedMode;
    private final @Nullable Runnable leaveBedAction;
    private final RodelScreenHost host = new RodelScreenHost();
    private final ChatScreenView view = new ChatScreenView();
    private final List<RodelChatHudController.WrappedChatLine> visibleSourceLines = new ArrayList<>();

    private boolean treeAttached;
    private boolean syncingFromVanilla;
    private double lastMouseX = -1.0;
    private double lastMouseY = -1.0;
    private int wrappedScrollPos;

    RodelChatScreenSupport(
        ChatScreen owner,
        boolean inBedMode,
        @Nullable Runnable leaveBedAction
    ) {
        this.owner = owner;
        this.inBedMode = inBedMode;
        this.leaveBedAction = leaveBedAction;
    }

    RodelScreenHost host() {
        return host;
    }

    ChatScreenView view() {
        return view;
    }

    void onInit(Minecraft mc, int width, int height) {
        host.bindMinecraft(mc);
        if (!treeAttached) {
            view.input().maxLength(256);
            view.input().onChange(this::onRodelTextChanged);
            view.setLeaveBedAction(leaveBedAction);
            view.setScrollToBottomAction(() -> {
                wrappedScrollPos = 0;
                if (mc.gui != null && mc.gui.hud != null) {
                    mc.gui.hud.getChat().resetChatScroll();
                }
            });
            view.setSuggestionClickAction(this::onSuggestionClicked);
            view.setModeSwitchAction(this::onModeTabClicked);
            host.attachTree(
                view.root(),
                host.resolveTheme(mc, preferredMode()),
                width / DESIGN_SCALE,
                height / DESIGN_SCALE
            );
            treeAttached = true;
        }
        syncFromVanillaEditBox();
        wrappedScrollPos = 0;
        host.uiRoot().focus(view.input());
        updateSuggestionsState();
    }

    void render(
        Minecraft mc,
        Font font,
        GuiGraphicsExtractor graphics,
        int width,
        int height,
        int mouseX,
        int mouseY
    ) {
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        if (mc == null || mc.gui == null || mc.gui.hud == null) {
            return;
        }
        EditBox vanillaInput = owner.input;
        if (vanillaInput != null && !view.input().text().equals(vanillaInput.getValue())) {
            syncToVanillaEditBox(view.input().text());
            updateSuggestionsState();
        }
        ChatComponent chat = mc.gui.hud.getChat();
        int tickCount = mc.gui.hud.getGuiTicks();

        String hoveredTooltip = resolveHoverTooltip(mc, mouseX, mouseY);
        ChatHudState.ChatFeedState feed = RodelChatHudController.get().captureFeedState(
            mc,
            chat,
            true,
            tickCount,
            hoveredTooltip,
            visibleSourceLines,
            wrappedScrollPos
        );
        wrappedScrollPos = feed.scrollOffsetLines();
        ChatHudState.SuggestionsState suggestions = captureSuggestions(mc);
        String placeholder = inBedMode
            ? Component.translatable("multiplayer.chat.sleeping_placeholder").getString()
            : translatedOrFallback("rodel_ui.hud.console.placeholder", "Type a message or /command...");
        if (inBedMode && "multiplayer.chat.sleeping_placeholder".equals(placeholder)) {
            placeholder = translatedOrFallback("rodel_ui.hud.console.placeholder", "Type a message or /command...");
        }
        String leaveBedLabel = Component.translatable("multiplayer.stopSleeping").getString();
        String newMessagesLabel = translatedOrFallback("rodel_ui.hud.console.new_messages", "New messages");
        String chatTabLabel = translatedOrFallback("rodel_ui.hud.console.chat", "Chat");
        String commandTabLabel = translatedOrFallback("rodel_ui.hud.console.command", "Command");
        ChatHudState.ChatScreenState screenState = new ChatHudState.ChatScreenState(
            feed,
            suggestions,
            inBedMode,
            placeholder,
            leaveBedLabel,
            newMessagesLabel,
            owner.isDraft,
            chatTabLabel,
            commandTabLabel
        );
        view.update(screenState);

        host.render(
            mc,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredMode(),
            () -> "RodelChatScreen · Backend: " + RodelPipelines.backendName()
                + " · Lines: " + feed.visibleLines().size(),
            (w, h) -> null
        );
    }

    boolean keyPressed(Minecraft mc, KeyEvent event) {
        if (host.isComposingText()) {
            return host.keyPressed(event);
        }
        CommandSuggestions cs = owner.commandSuggestions;
        boolean suggestionsOpen = cs != null && cs.isVisible();

        if (event.isEscape()) {
            if (suggestionsOpen) {
                cs.hide();
                return true;
            }
            owner.onClose();
            return true;
        }

        if (suggestionsOpen && (event.isUp() || event.isDown() || event.key() == InputConstants.KEY_TAB)) {
            if (cs.keyPressed(event)) {
                syncFromVanillaEditBox();
                return true;
            }
        }

        if (event.key() == InputConstants.KEY_TAB && cs != null) {
            cs.showSuggestions(true);
            if (cs.keyPressed(event)) {
                syncFromVanillaEditBox();
                return true;
            }
            return true;
        }

        if (event.isConfirmation()) {
            if (suggestionsOpen && cs != null && cs.suggestions != null) {
                cs.suggestions.useSuggestion();
                syncFromVanillaEditBox();
                return true;
            }
            if (cs != null && !cs.hasAllowedInput()) {
                return true;
            }
            String msg = view.input().text();
            boolean keepOpen = inBedMode || RodelUiExtensions.shouldKeepChatOpen(msg);
            owner.handleChatInput(msg, true);
            if (mc.gui.screen() != owner) {
                return true;
            }
            if (keepOpen) {
                view.input().text("");
                syncToVanillaEditBox("");
                updateSuggestionsState();
            } else {
                owner.exitReason = ChatScreen.ExitReason.DONE;
                mc.gui.setScreen(null);
            }
            return true;
        }

        if (!suggestionsOpen) {
            if (event.isUp()) {
                owner.moveInHistory(-1);
                syncFromVanillaEditBox();
                return true;
            }
            if (event.isDown()) {
                owner.moveInHistory(1);
                syncFromVanillaEditBox();
                return true;
            }
            if (event.key() == InputConstants.KEY_PAGEUP) {
                scrollWrappedChat(mc, mc.gui.hud.getChat().getLinesPerPage() - 1);
                return true;
            }
            if (event.key() == InputConstants.KEY_PAGEDOWN) {
                scrollWrappedChat(mc, -(mc.gui.hud.getChat().getLinesPerPage() - 1));
                return true;
            }
        }

        boolean handled = host.keyPressed(event);
        syncToVanillaEditBox(view.input().text());
        return handled;
    }

    boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event);
    }

    boolean charTyped(CharacterEvent event) {
        boolean handled = host.charTyped(event);
        syncToVanillaEditBox(view.input().text());
        return handled;
    }

    boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    boolean mouseClicked(Minecraft mc, MouseButtonEvent event) {
        float logicalX = (float) (event.x() / DESIGN_SCALE);
        float logicalY = (float) (event.y() / DESIGN_SCALE);

        if (host.mouseClicked(event)) {
            return true;
        }

        // Left-click on a rendered rich chat message invokes vanilla ClickEvent / Insertion handling.
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int visibleIdx = view.lineIndexAt(logicalX, logicalY);
            if (visibleIdx >= 0 && visibleIdx < visibleSourceLines.size()) {
                RodelChatHudController.WrappedChatLine line = visibleSourceLines.get(visibleIdx);
                Rect feedBounds = view.feedContentBounds();
                float localX = logicalX - (feedBounds.x() + LINE_TEXT_INSET_LOGICAL);
                Style style = RodelChatHudController.resolveStyleAt(mc, line, localX);
                if (style != null && owner.handleComponentClicked(style, owner.insertionClickMode())) {
                    syncFromVanillaEditBox();
                    return true;
                }
            }
        }
        host.uiRoot().focus(view.input());
        return false;
    }

    boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    boolean mouseDragged(MouseButtonEvent event) {
        return host.mouseDragged(event);
    }

    boolean mouseScrolled(Minecraft mc, double mouseX, double mouseY, double scrollX, double scrollY) {
        float logicalX = (float) (mouseX / DESIGN_SCALE);
        float logicalY = (float) (mouseY / DESIGN_SCALE);
        CommandSuggestions cs = owner.commandSuggestions;
        if (cs != null && cs.isVisible() && cs.suggestions != null) {
            Rect sugBounds = view.suggestionsBounds();
            if (!sugBounds.isEmpty() && sugBounds.contains(logicalX, logicalY)) {
                cs.suggestions.cycle(scrollY > 0 ? -1 : 1);
                return true;
            }
        }
        if (mc != null && mc.gui != null && mc.gui.hud != null) {
            int delta = (int) Math.round(scrollY * 3.0);
            if (delta == 0 && scrollY != 0.0) {
                delta = scrollY > 0.0 ? 1 : -1;
            }
            if (delta != 0) {
                scrollWrappedChat(mc, delta);
                return true;
            }
        }
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void scrollWrappedChat(Minecraft mc, int delta) {
        ChatComponent chat = mc.gui.hud.getChat();
        int total = RodelChatHudController.get().lastWrappedTotalLines();
        int linesPerPage = Math.max(4, chat.getLinesPerPage());
        int maxScroll = Math.max(0, total - linesPerPage);
        wrappedScrollPos = Math.max(0, Math.min(maxScroll, wrappedScrollPos + delta));
        chat.scrollChat(delta);
        if (wrappedScrollPos == 0) {
            chat.resetChatScroll();
        }
    }

    void onRemoved(Minecraft mc) {
        syncToVanillaEditBox(view.input().text());
        host.onRemoved(mc);
    }

    void clearFocus() {
        host.clearFocus();
    }

    boolean capturesTextInput() {
        return host.capturesTextInput();
    }

    void syncFromVanillaEditBox() {
        EditBox vanillaInput = owner.input;
        if (vanillaInput == null) {
            return;
        }
        syncingFromVanilla = true;
        try {
            String value = vanillaInput.getValue();
            if (!value.equals(view.input().text())) {
                view.input().text(value);
            }
        } finally {
            syncingFromVanilla = false;
        }
    }

    private void onRodelTextChanged(String nextText) {
        if (syncingFromVanilla) {
            return;
        }
        syncToVanillaEditBox(nextText);
        updateSuggestionsState();
    }

    private void syncToVanillaEditBox(String text) {
        EditBox vanillaInput = owner.input;
        if (vanillaInput == null) {
            return;
        }
        String safe = text != null ? text : "";
        if (!safe.equals(vanillaInput.getValue())) {
            vanillaInput.setValue(safe);
        }
    }

    private void updateSuggestionsState() {
        CommandSuggestions cs = owner.commandSuggestions;
        if (cs != null) {
            cs.updateCommandInfo();
        }
    }

    private void onModeTabClicked(boolean commandMode) {
        String current = view.input().text();
        if (commandMode) {
            if (!current.startsWith("/")) {
                String next = "/" + current;
                view.input().text(next);
                syncToVanillaEditBox(next);
            }
            updateSuggestionsState();
            CommandSuggestions cs = owner.commandSuggestions;
            if (cs != null) {
                cs.showSuggestions(true);
            }
        } else {
            if (current.startsWith("/")) {
                String next = current.substring(1);
                view.input().text(next);
                syncToVanillaEditBox(next);
                updateSuggestionsState();
            }
            CommandSuggestions cs = owner.commandSuggestions;
            if (cs != null) {
                cs.hide();
            }
        }
        host.uiRoot().focus(view.input());
    }

    private void onSuggestionClicked(int visibleRowIndex) {
        CommandSuggestions cs = owner.commandSuggestions;
        if (cs == null || cs.suggestions == null) {
            return;
        }
        CommandSuggestions.SuggestionsList list = cs.suggestions;
        int actualIndex = list.offset + visibleRowIndex;
        if (actualIndex >= 0 && actualIndex < list.suggestionList.size()) {
            list.select(actualIndex);
            list.useSuggestion();
            syncFromVanillaEditBox();
            updateSuggestionsState();
        }
    }

    private ChatHudState.SuggestionsState captureSuggestions(Minecraft mc) {
        CommandSuggestions cs = owner.commandSuggestions;
        if (cs == null) {
            return ChatHudState.SuggestionsState.EMPTY;
        }
        CommandSuggestions.SuggestionsList list = cs.suggestions;
        if (list != null && !list.suggestionList.isEmpty()) {
            int total = list.suggestionList.size();
            int offset = Math.max(0, Math.min(list.offset, Math.max(0, total - 1)));
            int count = Math.min(10, total - offset);
            List<ChatHudState.SuggestionEntry> entries = new ArrayList<>(count);
            String activeTooltip = null;
            for (int i = 0; i < count; i++) {
                int idx = offset + i;
                Suggestion s = list.suggestionList.get(idx);
                boolean selected = idx == list.current;
                String tip = s.getTooltip() != null ? s.getTooltip().getString() : null;
                if (selected && tip != null && !tip.isBlank()) {
                    activeTooltip = tip;
                }
                entries.add(new ChatHudState.SuggestionEntry(s.getText(), tip, selected));
            }
            float anchorX = list.rect != null ? (list.rect.getX() / DESIGN_SCALE) : 18f;
            return new ChatHudState.SuggestionsState(true, anchorX, entries, offset, total, List.of(), activeTooltip);
        }
        if (cs.commandUsage != null && !cs.commandUsage.isEmpty()) {
            List<HudRichText.Line> usage = RodelRichTextConverter.fromSequences(cs.commandUsage);
            float anchorX = Math.max(18f, cs.commandUsagePosition / DESIGN_SCALE);
            return new ChatHudState.SuggestionsState(true, anchorX, List.of(), 0, 0, usage, null);
        }
        return ChatHudState.SuggestionsState.EMPTY;
    }

    private @Nullable String resolveHoverTooltip(Minecraft mc, double mouseX, double mouseY) {
        if (mouseX < 0.0 || mouseY < 0.0) {
            return null;
        }
        float logicalX = (float) (mouseX / DESIGN_SCALE);
        float logicalY = (float) (mouseY / DESIGN_SCALE);
        int idx = view.lineIndexAt(logicalX, logicalY);
        if (idx < 0 || idx >= visibleSourceLines.size()) {
            return null;
        }
        RodelChatHudController.WrappedChatLine line = visibleSourceLines.get(idx);
        Rect feedBounds = view.feedContentBounds();
        float localX = logicalX - feedBounds.x();
        Style style = RodelChatHudController.resolveStyleAt(mc, line, localX - LINE_TEXT_INSET_LOGICAL);
        if (style != null && style.getHoverEvent() != null) {
            HoverEvent hover = style.getHoverEvent();
            if (hover instanceof HoverEvent.ShowText showText) {
                return showText.value().getString();
            }
            if (hover instanceof HoverEvent.ShowItem showItem) {
                return showItem.item().create().getHoverName().getString();
            }
            if (hover instanceof HoverEvent.ShowEntity showEntity && showEntity.entity().name.isPresent()) {
                return showEntity.entity().name.get().getString();
            }
        }
        GuiMessageTag tag = line.tag();
        if (tag != null && tag.text() != null) {
            ChatHudState.TagTone tone = RodelChatHudController.mapTagTone(tag);
            if (tone != ChatHudState.TagTone.NONE && tone != ChatHudState.TagTone.SYSTEM) {
                return tag.text().getString();
            }
        }
        return null;
    }

    private static String translatedOrFallback(String key, String fallback) {
        String value = Component.translatable(key).getString();
        return (value == null || value.isBlank() || key.equals(value)) ? fallback : value;
    }

    private static ThemeMode preferredMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }
}
