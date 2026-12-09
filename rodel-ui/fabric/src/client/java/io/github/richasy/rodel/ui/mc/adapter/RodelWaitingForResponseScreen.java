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
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.WaitingForResponseScreen;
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
 * Architectural waiting screen extending vanilla {@link WaitingForResponseScreen} so
 * {@code ClientCommonPacketListenerImpl.showDialog} reads {@link #previousScreen()} natively,
 * while preserving the exact 1s button reveal and 5s countdown unlock before Back / Esc enables.
 */
public final class RodelWaitingForResponseScreen extends WaitingForResponseScreen implements FullscreenFrostedScreen {
    private static final int BUTTON_VISIBLE_SECONDS = 1;
    private static final int BUTTON_ACTIVE_SECONDS = 5;

    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen prevScreen;

    private @Nullable StatusProgressState state;
    private int elapsedTicks;
    private boolean unlocked;
    private boolean shortcutsRegistered;
    private boolean playedEntrance;

    public RodelWaitingForResponseScreen(@Nullable Screen previousScreen) {
        super(previousScreen);
        this.prevScreen = previousScreen;
    }

    public static RodelWaitingForResponseScreen fromVanilla(WaitingForResponseScreen vanilla) {
        return new RodelWaitingForResponseScreen(vanilla.previousScreen);
    }

    public @Nullable StatusProgressState state() {
        return state;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return unlocked;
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
        Box tree = StatusProgressView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            StatusProgressView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            StatusProgressView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(prevScreen)
            );
        }
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    public void tick() {
        if (!unlocked) {
            int seconds = elapsedTicks++ / 20;
            if (seconds >= BUTTON_ACTIVE_SECONDS) {
                unlocked = true;
                if (state != null) {
                    state.updateAction(true, true, CommonComponents.GUI_BACK.getString(), "");
                }
                triggerImmediateNarration(true);
            } else if (seconds >= BUTTON_VISIBLE_SECONDS && state != null) {
                int remaining = BUTTON_ACTIVE_SECONDS - seconds;
                String countdownLabel = Component.translatable(
                    "gui.waitingForResponse.button.inactive",
                    remaining
                ).getString();
                state.updateAction(true, false, countdownLabel, "");
            }
        }
    }

    @Override
    public void onClose() {
        if (!unlocked) {
            return;
        }
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), prevScreen, "status-progress-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(prevScreen);
        }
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
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelWaitingForResponseScreen",
            (w, h) -> StatusProgressView.compose(state, w, h)
        );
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

    private StatusProgressState buildState() {
        return new StatusProgressState(
            IconId.SYNC,
            Component.translatable("rodel_ui.dialog.waiting_eyebrow").getString(),
            RodelBackdropScreen.cleanCaption(Component.translatable("gui.waitingForResponse.title").getString()),
            null,
            Component.translatable("rodel_ui.dialog.waiting_subtitle").getString(),
            StatusProgressState.Mode.INDETERMINATE,
            0f,
            false,
            CommonComponents.GUI_BACK.getString(),
            false,
            null,
            true,
            this::onClose
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }
}
