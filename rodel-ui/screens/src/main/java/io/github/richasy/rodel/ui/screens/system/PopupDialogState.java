package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure-Java presentation model for {@link PopupDialogView}, replacing vanilla
 * {@code net.minecraft.client.gui.components.PopupScreen} with support for semantic tones,
 * optional 130x64 banner textures, multi-paragraph wrapped copy, 1..N dynamic action buttons,
 * custom width hints, and dismiss callbacks.
 */
public final class PopupDialogState {
    public enum Tone {
        NEUTRAL,
        INFO,
        WARNING,
        CRITICAL
    }

    public enum ButtonStyle {
        PRIMARY,
        SECONDARY,
        CRITICAL
    }

    public record ActionButton(String id, String label, ButtonStyle style, Runnable onClick) {
        public ActionButton {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
            style = style != null ? style : ButtonStyle.SECONDARY;
            onClick = onClick != null ? onClick : () -> {};
        }
    }

    private final Tone tone;
    private final IconId icon;
    private final @Nullable String eyebrow;
    private final String title;
    private final @Nullable TextureHandle bannerImage;
    private final List<String> messages;
    private final List<ActionButton> actions;
    private final float preferredWidth;
    private final Runnable onDismiss;

    public PopupDialogState(
        Tone tone,
        IconId icon,
        @Nullable String eyebrow,
        String title,
        @Nullable TextureHandle bannerImage,
        List<String> messages,
        List<ActionButton> actions,
        float preferredWidth,
        Runnable onDismiss
    ) {
        this.tone = tone != null ? tone : Tone.NEUTRAL;
        this.icon = Objects.requireNonNull(icon, "icon");
        this.eyebrow = (eyebrow != null && !eyebrow.isBlank()) ? eyebrow.strip() : null;
        this.title = title != null ? title : "";
        this.bannerImage = bannerImage;
        List<String> cleanMessages = new ArrayList<>();
        if (messages != null) {
            for (String msg : messages) {
                if (msg != null && !msg.isBlank()) {
                    cleanMessages.add(msg);
                }
            }
        }
        this.messages = List.copyOf(cleanMessages);
        this.actions = actions != null ? List.copyOf(actions) : List.of();
        this.preferredWidth = preferredWidth > 0f ? preferredWidth : 480f;
        this.onDismiss = onDismiss != null ? onDismiss : () -> {};
    }

    public Tone tone() {
        return tone;
    }

    public IconId icon() {
        return icon;
    }

    public @Nullable String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public @Nullable TextureHandle bannerImage() {
        return bannerImage;
    }

    public List<String> messages() {
        return messages;
    }

    public List<ActionButton> actions() {
        return actions;
    }

    public float preferredWidth() {
        return preferredWidth;
    }

    public void invokeAction(int index) {
        if (index >= 0 && index < actions.size()) {
            actions.get(index).onClick().run();
        }
    }

    public void invokePrimaryAction() {
        if (actions.isEmpty()) {
            return;
        }
        for (ActionButton action : actions) {
            if (action.style() == ButtonStyle.PRIMARY || action.style() == ButtonStyle.CRITICAL) {
                action.onClick().run();
                return;
            }
        }
        actions.getFirst().onClick().run();
    }

    public void invokeDismiss() {
        onDismiss.run();
    }
}
