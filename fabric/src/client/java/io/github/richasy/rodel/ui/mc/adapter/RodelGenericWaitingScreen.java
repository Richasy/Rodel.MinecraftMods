package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.client.gui.screens.GenericWaitingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Architectural waiting / completion status screen replacing vanilla {@link GenericWaitingScreen}
 * across all three factory modes (waiting without button, waiting with cancel, and completed with
 * 20-tick anti-misclick delay).
 */
public final class RodelGenericWaitingScreen extends RodelBackdropScreen {
    private final boolean showLoadingDots;
    private final Component messageText;
    private final Component buttonLabel;
    private final Runnable buttonCallback;
    private final boolean showButton;
    private final boolean closeOnEscape;
    private final @Nullable Screen previousScreen;
    private final boolean preserveBackdropCurtain;

    private int remainingDisableTicks;
    private StatusProgressState state;
    private boolean shortcutsRegistered;

    private RodelGenericWaitingScreen(
        Component title,
        boolean showLoadingDots,
        Component messageText,
        Component buttonLabel,
        Runnable buttonCallback,
        int disableButtonTicks,
        boolean showButton,
        boolean closeOnEscape,
        @Nullable Screen previousScreen,
        boolean preserveBackdropCurtain
    ) {
        super(title, previousScreen);
        this.showLoadingDots = showLoadingDots;
        this.messageText = messageText != null ? messageText : CommonComponents.EMPTY;
        this.buttonLabel = buttonLabel != null ? buttonLabel : CommonComponents.EMPTY;
        this.buttonCallback = buttonCallback != null ? buttonCallback : () -> {};
        this.remainingDisableTicks = Math.max(0, disableButtonTicks);
        this.showButton = showButton;
        this.closeOnEscape = closeOnEscape;
        this.previousScreen = previousScreen;
        this.preserveBackdropCurtain = preserveBackdropCurtain;
    }

    public static RodelGenericWaitingScreen fromVanilla(
        GenericWaitingScreen vanilla,
        @Nullable Screen previous
    ) {
        return new RodelGenericWaitingScreen(
            vanilla.getTitle(),
            vanilla.showLoadingDots,
            vanilla.messageText,
            vanilla.buttonLabel,
            vanilla.buttonCallback,
            vanilla.disableButtonTicks,
            vanilla.showButton,
            vanilla.closeOnEscape,
            previous,
            shouldPreserveBackdropCurtain(previous)
        );
    }

    public StatusProgressState state() {
        return state;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return CommonComponents.joinForNarration(getTitle(), messageText);
    }

    @Override
    protected void init() {
        if (state == null) {
            state = buildState();
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return StatusProgressView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            StatusProgressView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        StatusProgressView.playEntrance(root, uiRoot().motion(), isHighContrast(), preserveBackdropCurtain);
    }

    @Override
    public void tick() {
        super.tick();
        if (remainingDisableTicks > 0) {
            remainingDisableTicks--;
            if (state != null && remainingDisableTicks == 0) {
                state.updateAction(true, null);
            }
        }
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(previousScreen, "status-progress-backdrop");
        buttonCallback.run();
    }

    private StatusProgressState buildState() {
        StatusProgressState.Mode mode = showLoadingDots
            ? StatusProgressState.Mode.INDETERMINATE
            : StatusProgressState.Mode.COMPLETED;
        String eyebrow = Component.translatable(
            showLoadingDots ? "rodel_ui.status.eyebrow.waiting" : "rodel_ui.status.eyebrow.completed"
        ).getString();
        String msg = messageText.getString().strip();
        return new StatusProgressState(
            showLoadingDots ? IconId.SYNC : IconId.CHECK,
            eyebrow,
            cleanCaption(getTitle().getString()),
            null,
            msg.isBlank() ? null : msg,
            mode,
            0f,
            showButton,
            buttonLabel.getString(),
            remainingDisableTicks == 0,
            null,
            closeOnEscape,
            this::onClose
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
