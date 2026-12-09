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
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Architectural progress screen extending vanilla {@link ProgressScreen} and delegating live
 * {@code ProgressListener} reads to the original vanilla instance so callers retaining the
 * {@code ProgressScreen} reference update status, stage, percentage, and stop signals seamlessly.
 */
public final class RodelProgressScreen extends ProgressScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable ProgressScreen delegate;
    private final boolean clearAfterStop;

    private StatusProgressState state;
    private boolean playedEntrance;

    public RodelProgressScreen(boolean clearScreenAfterStop) {
        this(null, clearScreenAfterStop);
    }

    private RodelProgressScreen(@Nullable ProgressScreen delegate, boolean clearScreenAfterStop) {
        super(clearScreenAfterStop);
        this.delegate = delegate;
        this.clearAfterStop = clearScreenAfterStop;
    }

    public static RodelProgressScreen fromVanilla(ProgressScreen vanilla) {
        return new RodelProgressScreen(vanilla, vanilla.clearScreenAfterStop);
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
    public void progressStartNoAbort(Component title) {
        super.progressStartNoAbort(title);
        if (delegate != null) {
            delegate.progressStartNoAbort(title);
        }
    }

    @Override
    public void progressStart(Component title) {
        super.progressStart(title);
        if (delegate != null) {
            delegate.progressStart(title);
        }
    }

    @Override
    public void progressStage(Component stage) {
        super.progressStage(stage);
        if (delegate != null) {
            delegate.progressStage(stage);
        }
    }

    @Override
    public void progressStagePercentage(int progress) {
        super.progressStagePercentage(progress);
        if (delegate != null) {
            delegate.progressStagePercentage(progress);
        }
    }

    @Override
    public void stop() {
        super.stop();
        if (delegate != null) {
            delegate.stop();
        }
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildInitialState();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = StatusProgressView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            StatusProgressView.playEntrance(tree, host.uiRoot().motion(), isHighContrast(), true);
        }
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
        boolean stopped = this.stop || (delegate != null && delegate.stop);
        if (stopped) {
            if (clearAfterStop && minecraft != null) {
                minecraft.gui.setScreen(null);
            }
            return;
        }
        syncFromLiveFields();
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelProgressScreen",
            (w, h) -> StatusProgressView.compose(state, w, h)
        );
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    private StatusProgressState buildInitialState() {
        String defaultTitle = RodelBackdropScreen.cleanCaption(Component.translatable("menu.working").getString());
        return new StatusProgressState(
            IconId.SYNC,
            Component.translatable("rodel_ui.status.eyebrow.working").getString(),
            defaultTitle,
            null,
            null,
            StatusProgressState.Mode.INDETERMINATE,
            0f,
            false,
            null,
            false,
            null,
            false,
            null
        );
    }

    private void syncFromLiveFields() {
        if (state == null) {
            return;
        }
        Component liveHeader = delegate != null && delegate.header != null ? delegate.header : this.header;
        Component liveStage = delegate != null && delegate.stage != null ? delegate.stage : this.stage;
        int liveProgress = delegate != null && delegate.progress > 0 ? delegate.progress : this.progress;

        String titleText = liveHeader != null
            ? RodelBackdropScreen.cleanCaption(liveHeader.getString())
            : RodelBackdropScreen.cleanCaption(Component.translatable("menu.working").getString());
        String stageText = liveStage != null ? RodelBackdropScreen.cleanCaption(liveStage.getString()) : "";
        boolean determinate = liveProgress > 0;
        state.updateStatus(
            titleText,
            stageText,
            determinate ? StatusProgressState.Mode.DETERMINATE : StatusProgressState.Mode.INDETERMINATE,
            determinate ? Math.max(0f, Math.min(1f, liveProgress / 100f)) : 0f
        );
    }
}
