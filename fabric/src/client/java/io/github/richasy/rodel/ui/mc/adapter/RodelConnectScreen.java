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
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/**
 * Architectural multiplayer connection screen extending vanilla {@link ConnectScreen} and delegating
 * live status, Netty connection ticking, and thread-safe cancellation directly to the original
 * {@link ConnectScreen} instance started by {@code ConnectScreen.startConnecting(...)}.
 */
public final class RodelConnectScreen extends ConnectScreen implements FullscreenFrostedScreen {
    private static final long NARRATION_DELAY_MS = 2000L;

    private final RodelScreenHost host = new RodelScreenHost();
    private final ConnectScreen delegate;
    private final Screen parentScreen;

    private StatusProgressState state;
    private long lastNarrationMs = -1L;
    private boolean playedEntrance;

    private RodelConnectScreen(ConnectScreen delegate) {
        super(delegate.parent, delegate.connectFailedTitle);
        this.delegate = delegate;
        this.parentScreen = delegate.parent;
    }

    public static RodelConnectScreen fromVanilla(ConnectScreen vanilla) {
        return new RodelConnectScreen(vanilla);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public StatusProgressState state() {
        return state;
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
        Box tree = StatusProgressView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            StatusProgressView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parentScreen)
            );
        }
    }

    @Override
    public void tick() {
        delegate.tick();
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
        long now = Util.getMillis();
        if (now - lastNarrationMs > NARRATION_DELAY_MS) {
            lastNarrationMs = now;
            if (minecraft != null) {
                minecraft.getNarrator().saySystemNow(Component.translatable("narrator.joining"));
            }
        }
        if (state != null) {
            Component liveStatus = delegate.status;
            String title = liveStatus != null
                ? RodelBackdropScreen.cleanCaption(liveStatus.getString())
                : RodelBackdropScreen.cleanCaption(Component.translatable("connect.connecting").getString());
            state.updateStatus(title, null, StatusProgressState.Mode.INDETERMINATE, 0f);
        }
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelConnectScreen",
            (w, h) -> StatusProgressView.compose(state, w, h)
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

    private StatusProgressState buildState() {
        Component liveStatus = delegate.status;
        String initialTitle = liveStatus != null
            ? RodelBackdropScreen.cleanCaption(liveStatus.getString())
            : RodelBackdropScreen.cleanCaption(Component.translatable("connect.connecting").getString());
        return new StatusProgressState(
            IconId.SERVER,
            Component.translatable("rodel_ui.status.eyebrow.connecting").getString(),
            initialTitle,
            null,
            null,
            StatusProgressState.Mode.INDETERMINATE,
            0f,
            true,
            CommonComponents.GUI_CANCEL.getString(),
            true,
            null,
            false,
            this::abortAndReturn
        );
    }

    private void abortAndReturn() {
        playClickSound();
        synchronized (delegate) {
            delegate.aborted = true;
            if (delegate.channelFuture != null) {
                delegate.channelFuture.cancel(true);
                delegate.channelFuture = null;
            }
            if (delegate.connection != null) {
                delegate.connection.disconnect(ConnectScreen.ABORT_CONNECTION);
            }
        }
        if (minecraft != null) {
            RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "status-progress-backdrop");
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }
}
