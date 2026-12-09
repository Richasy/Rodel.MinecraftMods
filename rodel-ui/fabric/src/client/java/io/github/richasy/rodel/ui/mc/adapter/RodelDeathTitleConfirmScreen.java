package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.pause.DeathScreenView;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogState;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Standalone crimson-veiled exit confirmation screen extending vanilla
 * {@link DeathScreen.TitleConfirmScreen} directly so {@code ClientPacketListener.handleRespawn}'s
 * {@code instanceof DeathScreen.TitleConfirmScreen} check closes the screen cleanly on server-forced
 * respawn while preserving 20-tick lockout forwarding via {@link ConfirmScreenDelayBridge}.
 */
public final class RodelDeathTitleConfirmScreen extends DeathScreen.TitleConfirmScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final BooleanConsumer vanillaCallback;
    private final Component dialogTitle;
    private final Component dialogMessage;
    private final Component confirmLabel;
    private final Component cancelLabel;

    private @Nullable ConfirmDialogState state;
    private int pendingDelayTicks;
    private boolean shortcutsRegistered;
    private boolean playedEntrance;

    private RodelDeathTitleConfirmScreen(
        @Nullable Screen previousScreen,
        BooleanConsumer callback,
        Component title,
        Component message,
        Component yesLabel,
        Component noLabel
    ) {
        super(
            previousScreen,
            callback != null ? callback : accepted -> {},
            title != null ? title : Component.translatable("deathScreen.quit.confirm"),
            message != null ? message : CommonComponents.EMPTY,
            yesLabel != null ? yesLabel : Component.translatable("deathScreen.titleScreen"),
            noLabel != null ? noLabel : Component.translatable("deathScreen.respawn")
        );
        this.vanillaCallback = callback != null ? callback : accepted -> {};
        this.dialogTitle = title != null ? title : Component.translatable("deathScreen.quit.confirm");
        this.dialogMessage = (message != null && !message.getString().isBlank())
            ? message
            : Component.translatable("rodel_ui.death.quit_confirm.message");
        this.confirmLabel = yesLabel != null ? yesLabel : Component.translatable("deathScreen.titleScreen");
        this.cancelLabel = noLabel != null ? noLabel : Component.translatable("deathScreen.respawn");
    }

    public static RodelDeathTitleConfirmScreen fromVanilla(DeathScreen.TitleConfirmScreen vanilla) {
        RodelDeathTitleConfirmScreen screen = new RodelDeathTitleConfirmScreen(
            vanilla.previousScreen,
            vanilla.callback,
            vanilla.getTitle(),
            vanilla.message,
            vanilla.yesButtonComponent,
            vanilla.noButtonComponent
        );
        if (vanilla.delayTicker > 0) {
            screen.setDelay(vanilla.delayTicker);
        }
        if (vanilla instanceof ConfirmScreenDelayBridge bridge) {
            bridge.rodel$setDelayForwarder(screen::setDelay);
        }
        return screen;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable ConfirmDialogState state() {
        return state;
    }

    @Override
    public void setDelay(int ticks) {
        this.pendingDelayTicks = Math.max(0, ticks);
        if (state != null) {
            state.setDelayTicks(this.pendingDelayTicks);
        }
    }

    @Override
    public void tick() {
        // Do NOT call super.tick(): vanilla ConfirmScreen.tick() mutates uninitialized yesButton/noButton.
        if (state != null) {
            state.tickDelay();
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return CommonComponents.joinForNarration(dialogTitle, dialogMessage);
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildState();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = DeathScreenView.composeTitleConfirm(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            ConfirmDialogView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            DeathScreenView.playTitleConfirmEntrance(tree, host.uiRoot().motion(), isHighContrast(), true);
        }
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                RodelBackdropScreen.requestLivingStylizedBackdrop(
                    host,
                    mouseX,
                    mouseY,
                    width,
                    height,
                    preferredThemeMode() == ThemeMode.LIGHT
                );
            } else {
                extractPanorama(graphics);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (state == null) {
            init();
        }
        ConfirmDialogState current = state;
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelDeathTitleConfirmScreen · delay=" + current.remainingDelayTicks().get(),
            (w, h) -> DeathScreenView.composeTitleConfirm(current, w, h)
        );
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return host.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private ConfirmDialogState buildState() {
        return new ConfirmDialogState(
            IconId.WARNING,
            Component.translatable("rodel_ui.death.title_confirm.eyebrow").getString(),
            dialogTitle.getString(),
            dialogMessage.getString(),
            ConfirmDialogState.NoticeTone.CRITICAL,
            null,
            null,
            null,
            false,
            confirmLabel.getString(),
            cancelLabel.getString(),
            true,
            true,
            pendingDelayTicks,
            () -> {
                playClickSound();
                vanillaCallback.accept(true);
            },
            () -> {
                playClickSound();
                vanillaCallback.accept(false);
            }
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }
}
