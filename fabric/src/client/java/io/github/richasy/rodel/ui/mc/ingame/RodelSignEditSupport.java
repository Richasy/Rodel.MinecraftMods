package io.github.richasy.rodel.ui.mc.ingame;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.SignEditState;
import io.github.richasy.rodel.ui.screens.ingame.SignEditView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Shared client controller composed by {@link RodelSignEditScreen} and
 * {@link RodelHangingSignEditScreen} to preserve concrete vanilla inheritance, exact MC 26.3
 * {@link ServerboundSignUpdatePacket} network sync, real {@link Font} max line-width clamping,
 * and full SDL 3.4 CJK IME support across all 4 sign lines.
 */
final class RodelSignEditSupport {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final AbstractSignEditScreen owner;
    private final SignBlockEntity sign;
    private final SignTextSlot slot;
    private final WoodType woodType;
    private final boolean hanging;
    private final RodelScreenHost host = new RodelScreenHost();

    private @Nullable SignEditState state;
    private @Nullable SignEditView view;
    private final String[] committedLines = {"", "", "", ""};
    private int activeLine;
    private boolean packetSent;

    RodelSignEditSupport(
        AbstractSignEditScreen owner,
        SignBlockEntity sign,
        SignTextSlot slot,
        WoodType woodType,
        boolean hanging,
        String[] initialMessages
    ) {
        this.owner = owner;
        this.sign = sign;
        this.slot = slot;
        this.woodType = woodType;
        this.hanging = hanging;
        for (int i = 0; i < SignEditState.LINE_COUNT; i++) {
            committedLines[i] = initialMessages != null && i < initialMessages.length && initialMessages[i] != null
                ? initialMessages[i]
                : "";
        }
    }

    UiRoot uiRoot() {
        return host.uiRoot();
    }

    @Nullable SignEditState state() {
        return state;
    }

    void onInit(Minecraft mc, Font font, int width, int height) {
        host.bindMinecraft(mc);
        SignText signText = sign.getText(slot);
        boolean glowing = signText != null && signText.hasGlowingText();
        int textColor = signText != null
            ? (glowing ? AbstractSignRenderer.BRIGHT_TEXT_COLORS : AbstractSignRenderer.DARK_TEXT_COLORS)
                .pick(signText.getColor())
            : 0x000000;
        String woodName = woodType != null ? woodType.name() : "oak";

        SignEditState.Strings strings = new SignEditState.Strings(
            hanging
                ? trOrFallback("rodel_ui.sign.eyebrow.hanging", "Hanging Sign")
                : trOrFallback("rodel_ui.sign.eyebrow.standing", "Wooden Sign"),
            owner.getTitle().getString(),
            localizedWoodName(woodName),
            slot == SignTextSlot.FRONT
                ? trOrFallback("rodel_ui.sign.side.front", "Front")
                : trOrFallback("rodel_ui.sign.side.back", "Back"),
            trOrFallback("rodel_ui.sign.glowing", "Glowing"),
            trOrFallback("rodel_ui.sign.line_prefix", "Line %d"),
            trOrFallback("rodel_ui.sign.line_placeholder", "Empty line…"),
            CommonComponents.GUI_DONE.getString()
        );

        this.state = new SignEditState(
            strings,
            woodName,
            hanging,
            glowing,
            textColor,
            committedLines,
            (lineIdx, nextText) -> handleLineEdited(font, lineIdx, nextText),
            lineIdx -> computeLineWidthRatio(font, lineIdx),
            this::finishEditing
        );
        this.view = new SignEditView(state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(mc, RodelUiConfig.get().preferredThemeMode()), w, h);
        focusLine(0);
    }

    void tick(Minecraft mc) {
        if (!isSignStillValid(mc)) {
            finishEditing();
        }
    }

    void render(Minecraft mc, Font font, GuiGraphicsExtractor graphics, int width, int height, int mouseX, int mouseY) {
        // Track which line TextInput currently has focus for live plaque cursor brackets.
        if (view != null) {
            for (int i = 0; i < SignEditState.LINE_COUNT; i++) {
                if (view.lineInput(i).isFocused() && activeLine != i) {
                    activeLine = i;
                    view.notifyActiveLineChanged(i);
                    break;
                }
            }
        }
        host.render(
            mc,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            RodelUiConfig.get().preferredThemeMode(),
            () -> "RodelSignEdit[" + woodType.name() + ", hanging=" + hanging + "]",
            null
        );
    }

    boolean keyPressed(KeyEvent event) {
        if (host.isComposingText()) {
            return host.keyPressed(event);
        }
        if (event.isUp()) {
            focusLine((activeLine - 1 + SignEditState.LINE_COUNT) % SignEditState.LINE_COUNT);
            return true;
        }
        if (event.isDown() || event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            if (activeLine < SignEditState.LINE_COUNT - 1) {
                focusLine(activeLine + 1);
            } else if (event.isDown()) {
                focusLine(0);
            } else {
                finishEditing();
            }
            return true;
        }
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            finishEditing();
            return true;
        }
        return false;
    }

    boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event);
    }

    boolean charTyped(CharacterEvent event) {
        return host.charTyped(event);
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

    boolean capturesTextInput() {
        return host.capturesTextInput();
    }

    void clearFocus() {
        host.clearFocus();
    }

    void onRemoved(@Nullable Minecraft mc) {
        sendSignUpdateIfNeeded(mc);
        host.onRemoved(mc);
    }

    private void focusLine(int index) {
        activeLine = Math.max(0, Math.min(SignEditState.LINE_COUNT - 1, index));
        if (view != null) {
            view.notifyActiveLineChanged(activeLine);
            host.uiRoot().focus(view.lineInput(activeLine));
        }
    }

    private void handleLineEdited(Font font, int lineIdx, String candidate) {
        int maxWidth = Math.max(20, sign.getMaxTextLineWidth());
        String clamped = candidate;
        if (font != null && font.width(clamped) > maxWidth) {
            clamped = font.plainSubstrByWidth(clamped, maxWidth);
        }
        committedLines[lineIdx] = clamped;
        if (owner.messages != null && lineIdx < owner.messages.length) {
            owner.messages[lineIdx] = clamped;
        }
        if (owner.text != null) {
            owner.text.setLine(lineIdx, Component.literal(clamped));
        }
        if (state != null && !clamped.equals(state.line(lineIdx))) {
            state.setLine(lineIdx, clamped);
        }
        if (view != null && !clamped.equals(candidate)) {
            view.syncLineFromAdapter(lineIdx, clamped);
        }
    }

    private double computeLineWidthRatio(Font font, int lineIdx) {
        if (font == null || lineIdx < 0 || lineIdx >= SignEditState.LINE_COUNT) {
            return 0.0;
        }
        int maxWidth = Math.max(1, sign.getMaxTextLineWidth());
        return Math.min(1.0, (double) font.width(committedLines[lineIdx]) / maxWidth);
    }

    private boolean isSignStillValid(@Nullable Minecraft mc) {
        return mc != null
            && mc.player != null
            && !sign.isRemoved()
            && !sign.playerIsTooFarAwayToEdit(mc.player.getUUID());
    }

    private void finishEditing() {
        Minecraft mc = Minecraft.getInstance();
        sendSignUpdateIfNeeded(mc);
        if (mc != null && mc.gui != null) {
            mc.gui.setScreen(null);
        }
    }

    private void sendSignUpdateIfNeeded(@Nullable Minecraft mc) {
        if (packetSent) {
            return;
        }
        packetSent = true;
        if (mc == null) {
            return;
        }
        ClientPacketListener conn = mc.getConnection();
        if (conn != null) {
            conn.send(new ServerboundSignUpdatePacket(sign.getBlockPos(), List.of(committedLines), slot));
        }
    }

    private static String localizedWoodName(String woodName) {
        String key = "block.minecraft." + woodName.toLowerCase(Locale.ROOT) + "_planks";
        if (net.minecraft.locale.Language.getInstance().has(key)) {
            return Component.translatable(key).getString();
        }
        return woodName.replace('_', ' ');
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
