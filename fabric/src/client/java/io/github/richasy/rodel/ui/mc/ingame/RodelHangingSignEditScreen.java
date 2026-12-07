package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.screens.ingame.SignEditState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.jspecify.annotations.Nullable;

/**
 * Rodel hanging sign workshop extending {@link HangingSignEditScreen}.
 */
public final class RodelHangingSignEditScreen extends HangingSignEditScreen {
    private final RodelSignEditSupport support;

    public RodelHangingSignEditScreen(SignBlockEntity sign, SignTextSlot slot, boolean isFiltered, String[] initialMessages) {
        super(sign, slot, isFiltered);
        this.support = new RodelSignEditSupport(this, sign, slot, this.woodType, true, initialMessages);
    }

    public static RodelHangingSignEditScreen fromVanilla(HangingSignEditScreen vanilla, boolean isFiltered) {
        return new RodelHangingSignEditScreen(vanilla.sign, vanilla.slot, isFiltered, vanilla.messages);
    }

    public UiRoot uiRoot() {
        return support.uiRoot();
    }

    public @Nullable SignEditState state() {
        return support.state();
    }

    @Override
    protected void init() {
        if (minecraft != null) {
            support.onInit(minecraft, font, width, height);
        }
    }

    @Override
    public void tick() {
        if (minecraft != null) {
            support.tick(minecraft);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered via InGameFocusVeil + InGameOrnamentSlab.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft != null) {
            support.render(minecraft, font, graphics, width, height, mouseX, mouseY);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return support.keyPressed(event);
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
        return support.mouseClicked(event);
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
        support.onRemoved(minecraft);
    }
}
