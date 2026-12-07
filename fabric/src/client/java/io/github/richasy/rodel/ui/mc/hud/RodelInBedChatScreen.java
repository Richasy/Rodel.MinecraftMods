package io.github.richasy.rodel.ui.mc.hud;

import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.screens.hud.ChatScreenView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;

/**
 * Rodel frosted architectural replacement for {@link InBedChatScreen}, preserving exact vanilla
 * {@code InBedChatScreen} inheritance (for {@code Gui.tick()}'s {@code onPlayerWokeUp()} transition)
 * and surfacing the centered architectural Leave Bed action button above the chat input bar.
 */
public final class RodelInBedChatScreen extends InBedChatScreen {
    private final RodelChatScreenSupport support;

    public RodelInBedChatScreen(String initial, boolean isDraft) {
        super(initial, isDraft);
        this.support = new RodelChatScreenSupport(this, true, this::sendWakeUp);
    }

    public RodelScreenHost host() {
        return support.host();
    }

    public ChatScreenView chatView() {
        return support.view();
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        if (minecraft != null) {
            support.onInit(minecraft, width, height);
        }
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's ChatScreenView TextInput.
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the live vanilla SLEEP darkening veil unobstructed behind localized frosted chat.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft != null) {
            support.render(minecraft, font, graphics, width, height, mouseX, mouseY);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return minecraft != null && support.keyPressed(minecraft, event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return support.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return support.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return support.preeditUpdated(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return minecraft != null && support.mouseClicked(minecraft, event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return support.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return support.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return minecraft != null && support.mouseScrolled(minecraft, mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void insertText(String text, boolean overwrite) {
        super.insertText(text, overwrite);
        support.syncFromVanillaEditBox();
    }

    @Override
    public boolean capturesInput() {
        return support.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return support.capturesTextInput();
    }

    @Override
    public void clearFocus() {
        support.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        if (minecraft != null) {
            support.onRemoved(minecraft);
        }
        super.removed();
    }
}
