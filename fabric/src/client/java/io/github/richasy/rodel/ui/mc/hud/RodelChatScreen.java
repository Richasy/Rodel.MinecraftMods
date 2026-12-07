package io.github.richasy.rodel.ui.mc.hud;

import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.screens.hud.ChatScreenView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;

/**
 * Rodel frosted architectural replacement for vanilla {@link ChatScreen}, extending
 * {@code ChatScreen} directly so {@code ChatComponent.isChatFocused()} and third-party chat mods
 * continue working seamlessly.
 */
public final class RodelChatScreen extends ChatScreen {
    private final RodelChatScreenSupport support;

    public RodelChatScreen(String initial, boolean isDraft) {
        super(initial, isDraft);
        this.support = new RodelChatScreenSupport(this, false, null);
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
        // Focus belongs to Rodel's ChatScreenView TextInput rather than vanilla's detached EditBox.
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the live 3D Minecraft world unobstructed behind localized frosted chat panels.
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
