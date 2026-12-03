package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogState;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Unified architectural confirmation screen wrapping a {@link BooleanConsumer} callback
 * (matching vanilla {@code ConfirmScreen} semantics including optional delay countdowns,
 * {@code Esc} = cancel, and {@code Enter} = confirm).
 */
public final class RodelConfirmScreen extends RodelScreen {
    private final BooleanConsumer callback;
    private final Component message;
    private final Component confirmLabel;
    private final Component cancelLabel;
    private final boolean critical;
    private final Component warningTitle;
    private final Component warningMessage;
    private final IconId icon;

    private ConfirmDialogState state;
    private int pendingDelayTicks;
    private boolean shortcutsRegistered;
    private boolean playedEntrance;

    public RodelConfirmScreen(BooleanConsumer callback, Component title, Component message) {
        this(
            callback,
            title,
            message,
            CommonComponents.GUI_YES,
            CommonComponents.GUI_NO,
            false,
            null,
            null,
            IconId.INFO
        );
    }

    public RodelConfirmScreen(
        BooleanConsumer callback,
        Component title,
        Component message,
        Component confirmLabel,
        Component cancelLabel
    ) {
        this(callback, title, message, confirmLabel, cancelLabel, false, null, null, IconId.INFO);
    }

    public RodelConfirmScreen(
        BooleanConsumer callback,
        Component title,
        Component message,
        Component confirmLabel,
        Component cancelLabel,
        boolean critical,
        Component warningTitle,
        Component warningMessage,
        IconId icon
    ) {
        super(title);
        this.callback = callback != null ? callback : accepted -> {};
        this.message = message != null ? message : CommonComponents.EMPTY;
        this.confirmLabel = confirmLabel != null ? confirmLabel : CommonComponents.GUI_YES;
        this.cancelLabel = cancelLabel != null ? cancelLabel : CommonComponents.GUI_NO;
        this.critical = critical;
        this.warningTitle = warningTitle;
        this.warningMessage = warningMessage;
        this.icon = icon != null ? icon : (critical ? IconId.WARNING : IconId.INFO);
    }

    public ConfirmDialogState state() {
        return state;
    }

    public void setDelay(int ticks) {
        this.pendingDelayTicks = Math.max(0, ticks);
        if (state != null) {
            state.setDelayTicks(this.pendingDelayTicks);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return CommonComponents.joinForNarration(super.getNarrationMessage(), message);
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
        return ConfirmDialogView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ConfirmDialogView.registerShortcuts(uiRoot(), state);
        }
        if (!playedEntrance) {
            ConfirmDialogView.playEntrance(root, uiRoot().motion(), RodelScreenHost.isHighContrast(minecraft));
            playedEntrance = true;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (state != null) {
            state.tickDelay();
        }
    }

    private ConfirmDialogState buildState() {
        return new ConfirmDialogState(
            icon,
            getTitle().getString(),
            message.getString(),
            warningTitle != null ? warningTitle.getString() : null,
            warningMessage != null ? warningMessage.getString() : null,
            confirmLabel.getString(),
            cancelLabel.getString(),
            critical,
            pendingDelayTicks,
            () -> {
                playClickSound();
                callback.accept(true);
            },
            () -> {
                playClickSound();
                callback.accept(false);
            }
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
