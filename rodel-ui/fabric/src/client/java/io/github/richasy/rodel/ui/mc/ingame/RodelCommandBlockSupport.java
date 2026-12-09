package io.github.richasy.rodel.ui.mc.ingame;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.suggestion.Suggestion;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.CommandBlockState;
import io.github.richasy.rodel.ui.screens.ingame.CommandBlockView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared Rodel host + hidden Brigadier {@link CommandSuggestions} synchronization bridge composed
 * by {@link RodelCommandBlockEditScreen} and {@link RodelMinecartCommandBlockEditScreen}.
 */
final class RodelCommandBlockSupport {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final int MAX_VISIBLE_SUGGESTIONS = 6;

    private final Screen owner;
    private final RodelScreenHost host = new RodelScreenHost();

    private @Nullable CommandBlockState state;
    private @Nullable CommandBlockView view;
    private @Nullable EditBox hiddenCommandEdit;
    private @Nullable CommandSuggestions commandSuggestions;
    private boolean syncingFromVanilla;

    private List<CommandBlockState.SuggestionItem> lastSuggestions = List.of();
    private List<String> lastUsageLines = List.of();

    RodelCommandBlockSupport(Screen owner) {
        this.owner = owner;
    }

    UiRoot uiRoot() {
        return host.uiRoot();
    }

    @Nullable CommandBlockState state() {
        return state;
    }

    @Nullable CommandBlockView view() {
        return view;
    }

    void attach(
        Minecraft mc,
        Font font,
        int width,
        int height,
        CommandBlockState nextState
    ) {
        host.bindMinecraft(mc);
        this.state = nextState;
        this.view = new CommandBlockView(nextState);
        this.lastSuggestions = List.of();
        this.lastUsageLines = List.of();

        this.hiddenCommandEdit = new EditBox(font, 0, 0, Math.max(200, width - 40), 20, Component.translatable("advMode.command"));
        this.hiddenCommandEdit.setMaxLength(32500);
        this.hiddenCommandEdit.setValue(nextState.command());
        this.hiddenCommandEdit.moveCursorToEnd(false);

        this.commandSuggestions = new CommandSuggestions(
            mc,
            owner,
            this.hiddenCommandEdit,
            font,
            true,
            true,
            0,
            7,
            false,
            Integer.MIN_VALUE
        );
        this.commandSuggestions.setAllowSuggestions(true);
        this.commandSuggestions.updateCommandInfo();

        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(mc, preferredThemeMode()), w, h);
        host.uiRoot().focus(view.commandInput());
    }

    void onCommandEditedFromUi(String nextCommand) {
        if (syncingFromVanilla) {
            return;
        }
        syncToHiddenEditBox(nextCommand);
        updateSuggestions();
    }

    void syncFromExternal(String nextCommand) {
        syncToHiddenEditBox(nextCommand);
        updateSuggestions();
        if (view != null) {
            view.syncFromState();
        }
    }

    void onSuggestionClicked(int visibleIndex) {
        CommandSuggestions cs = this.commandSuggestions;
        if (cs == null || cs.suggestions == null) {
            return;
        }
        CommandSuggestions.SuggestionsList list = cs.suggestions;
        int actualIndex = list.offset + visibleIndex;
        if (actualIndex >= 0 && actualIndex < list.suggestionList.size()) {
            list.select(actualIndex);
            list.useSuggestion();
            syncFromHiddenEditBox();
            updateSuggestions();
            if (view != null) {
                host.uiRoot().focus(view.commandInput());
            }
        }
    }

    void render(
        Minecraft mc,
        Font font,
        GuiGraphicsExtractor graphics,
        int width,
        int height,
        int mouseX,
        int mouseY,
        String debugTitle
    ) {
        refreshAutocompleteState();
        host.render(
            mc,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> debugTitle,
            null
        );
    }

    boolean keyPressed(KeyEvent event, Runnable onDone, Runnable onCancel) {
        if (host.isComposingText()) {
            return host.keyPressed(event);
        }
        CommandSuggestions cs = this.commandSuggestions;
        boolean suggestionsOpen = cs != null && cs.isVisible();

        if (event.isEscape()) {
            if (suggestionsOpen) {
                cs.hide();
                refreshAutocompleteState();
                return true;
            }
            onCancel.run();
            return true;
        }

        if (suggestionsOpen && (event.isUp() || event.isDown() || event.key() == InputConstants.KEY_TAB)) {
            if (cs.keyPressed(event)) {
                syncFromHiddenEditBox();
                refreshAutocompleteState();
                return true;
            }
        }

        if (event.key() == InputConstants.KEY_TAB && cs != null) {
            cs.showSuggestions(true);
            if (cs.keyPressed(event)) {
                syncFromHiddenEditBox();
            }
            refreshAutocompleteState();
            return true;
        }

        if (event.isConfirmation()) {
            if (suggestionsOpen && cs != null && cs.suggestions != null) {
                cs.suggestions.useSuggestion();
                syncFromHiddenEditBox();
                updateSuggestions();
                return true;
            }
            onDone.run();
            return true;
        }

        boolean handled = host.keyPressed(event);
        if (view != null) {
            syncToHiddenEditBox(view.commandInput().text());
            updateSuggestions();
        }
        return handled;
    }

    boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event);
    }

    boolean charTyped(CharacterEvent event) {
        boolean handled = host.charTyped(event);
        if (view != null) {
            syncToHiddenEditBox(view.commandInput().text());
            updateSuggestions();
        }
        return handled;
    }

    boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    boolean mouseClicked(MouseButtonEvent event) {
        return host.mouseClicked(event);
    }

    boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    boolean mouseDragged(MouseButtonEvent event) {
        return host.mouseDragged(event);
    }

    boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        CommandSuggestions cs = this.commandSuggestions;
        if (view != null && cs != null && cs.isVisible() && cs.suggestions != null) {
            float lx = (float) (mouseX / DESIGN_SCALE);
            float ly = (float) (mouseY / DESIGN_SCALE);
            Rect tray = view.suggestionsBounds();
            if (!tray.isEmpty() && tray.contains(lx, ly)) {
                cs.suggestions.cycle(scrollY > 0 ? -1 : 1);
                refreshAutocompleteState();
                return true;
            }
        }
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    boolean capturesTextInput() {
        return host.capturesTextInput();
    }

    void clearFocus() {
        host.clearFocus();
    }

    void onRemoved(@Nullable Minecraft mc) {
        host.onRemoved(mc);
    }

    private void syncToHiddenEditBox(String text) {
        EditBox box = this.hiddenCommandEdit;
        if (box == null) {
            return;
        }
        String safe = text != null ? text : "";
        if (!safe.equals(box.getValue())) {
            box.setValue(safe);
            box.moveCursorToEnd(false);
        }
    }

    private void syncFromHiddenEditBox() {
        EditBox box = this.hiddenCommandEdit;
        if (box == null || state == null || view == null) {
            return;
        }
        syncingFromVanilla = true;
        try {
            String val = box.getValue();
            state.setCommand(val, false);
            if (!val.equals(view.commandInput().text())) {
                view.commandInput().text(val);
            }
        } finally {
            syncingFromVanilla = false;
        }
    }

    private void updateSuggestions() {
        if (commandSuggestions != null) {
            commandSuggestions.updateCommandInfo();
        }
    }

    private void refreshAutocompleteState() {
        if (state == null || view == null) {
            return;
        }
        List<CommandBlockState.SuggestionItem> nextSuggestions = List.of();
        List<String> nextUsage = List.of();

        CommandSuggestions cs = this.commandSuggestions;
        if (cs != null) {
            CommandSuggestions.SuggestionsList list = cs.suggestions;
            if (list != null && !list.suggestionList.isEmpty()) {
                int total = list.suggestionList.size();
                int offset = Math.max(0, Math.min(list.offset, Math.max(0, total - 1)));
                int count = Math.min(MAX_VISIBLE_SUGGESTIONS, total - offset);
                List<CommandBlockState.SuggestionItem> items = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    int idx = offset + i;
                    Suggestion s = list.suggestionList.get(idx);
                    String tip = s.getTooltip() != null ? s.getTooltip().getString() : null;
                    items.add(new CommandBlockState.SuggestionItem(s.getText(), tip, idx == list.current));
                }
                nextSuggestions = items;
            } else if (cs.commandUsage != null && !cs.commandUsage.isEmpty()) {
                List<String> usage = new ArrayList<>(Math.min(3, cs.commandUsage.size()));
                for (int i = 0; i < Math.min(3, cs.commandUsage.size()); i++) {
                    String plain = flattenSequence(cs.commandUsage.get(i));
                    if (!plain.isBlank()) {
                        usage.add(plain);
                    }
                }
                nextUsage = usage;
            }
        }

        if (!nextSuggestions.equals(lastSuggestions) || !nextUsage.equals(lastUsageLines)) {
            this.lastSuggestions = List.copyOf(nextSuggestions);
            this.lastUsageLines = List.copyOf(nextUsage);
            state.updateAutocomplete(this.lastSuggestions, this.lastUsageLines);
            view.syncFromState();
        }
    }

    private static String flattenSequence(FormattedCharSequence seq) {
        StringBuilder sb = new StringBuilder();
        seq.accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }

    private static ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }
}
