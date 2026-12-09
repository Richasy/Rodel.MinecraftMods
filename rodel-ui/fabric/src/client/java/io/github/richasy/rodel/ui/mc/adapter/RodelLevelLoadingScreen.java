package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState.ChunkGridSnapshot;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState.DimensionStyle;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.ChunkLoadStatusView;
import net.minecraft.util.Util;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;

/**
 * Architectural level-loading screen extending vanilla {@link LevelLoadingScreen} so
 * {@code ClientPacketListener.startWaitingForNewLevel}'s {@code instanceof LevelLoadingScreen}
 * check and {@link #update(LevelLoadTracker, LevelLoadingScreen.Reason)} work natively, while
 * rendering a theme-adapted live chunk-generation visualizer and preserving Nether/End portal
 * transition backdrops.
 */
public final class RodelLevelLoadingScreen extends LevelLoadingScreen implements FullscreenFrostedScreen {
    private static final long NARRATION_DELAY_MS = 2000L;

    private final RodelScreenHost host = new RodelScreenHost();
    private LevelLoadTracker activeTracker;
    private LevelLoadingScreen.Reason activeReason;

    private LevelLoadingState state;
    private float smoothedProgress;
    private long lastProgressNanos = System.nanoTime();
    private long lastNarrationMs = -1L;
    private boolean playedEntrance;

    public RodelLevelLoadingScreen(LevelLoadTracker loadTracker, LevelLoadingScreen.Reason reason) {
        super(loadTracker, reason);
        this.activeTracker = loadTracker;
        this.activeReason = reason != null ? reason : LevelLoadingScreen.Reason.OTHER;
    }

    public static RodelLevelLoadingScreen fromVanilla(LevelLoadingScreen vanilla) {
        return new RodelLevelLoadingScreen(vanilla.loadTracker, vanilla.reason);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public LevelLoadingState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    public void update(LevelLoadTracker loadTracker, LevelLoadingScreen.Reason reason) {
        super.update(loadTracker, reason);
        this.activeTracker = loadTracker;
        this.activeReason = reason != null ? reason : LevelLoadingScreen.Reason.OTHER;
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildInitialState();
            smoothedProgress = state.hasProgress().get() ? state.progress().get() : 0f;
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = LevelLoadingView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            LevelLoadingView.playEntrance(tree, host.uiRoot().motion(), isHighContrast(), true);
        }
    }

    @Override
    public void tick() {
        if (activeTracker != null && activeTracker.isLevelReady()) {
            onClose();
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
        if (activeReason == LevelLoadingScreen.Reason.NETHER_PORTAL
            || activeReason == LevelLoadingScreen.Reason.END_PORTAL
        ) {
            super.extractBackground(graphics);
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
        long nowMs = Util.getMillis();
        if (nowMs - lastNarrationMs > NARRATION_DELAY_MS) {
            lastNarrationMs = nowMs;
            triggerImmediateNarration(true);
        }

        // Smooth progress per render frame so blocking singleplayer doWorldLoad loops remain silky smooth.
        long nowNs = System.nanoTime();
        float dt = Math.max(0.001f, Math.min(0.05f, (nowNs - lastProgressNanos) / 1_000_000_000f));
        lastProgressNanos = nowNs;

        boolean hasProgress = activeTracker != null && activeTracker.hasProgress();
        float target = hasProgress ? activeTracker.serverProgress() : 0f;
        smoothedProgress += (target - smoothedProgress) * Math.min(1f, dt * 12f);

        ChunkLoadStatusView statusView = activeTracker != null ? activeTracker.statusView() : null;
        ChunkGridSnapshot grid = extractChunkGrid(statusView);

        if (state != null) {
            DimensionStyle style = toDimensionStyle(activeReason);
            String eyebrow = eyebrowFor(style);
            String stageText = grid != null
                ? tr("rodel_ui.loading.stage.chunks")
                : tr("rodel_ui.loading.stage.sync");
            state.updateFrame(style, eyebrow, stageText, hasProgress, smoothedProgress, grid);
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
            () -> "RodelLevelLoadingScreen · reason=" + activeReason,
            (w, h) -> LevelLoadingView.compose(state, w, h)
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

    private LevelLoadingState buildInitialState() {
        DimensionStyle style = toDimensionStyle(activeReason);
        boolean hasProgress = activeTracker != null && activeTracker.hasProgress();
        return new LevelLoadingState(
            style,
            eyebrowFor(style),
            RodelBackdropScreen.cleanCaption(tr("multiplayer.downloadingTerrain")),
            tr("rodel_ui.loading.stage.sync"),
            hasProgress,
            hasProgress ? activeTracker.serverProgress() : 0f
        );
    }

    private @Nullable ChunkGridSnapshot extractChunkGrid(@Nullable ChunkLoadStatusView statusView) {
        if (statusView == null) {
            return null;
        }
        int radius = statusView.radius();
        int size = radius * 2 + 1;
        if (size <= 0 || size > 65) {
            return null;
        }
        byte[] stages = new byte[size * size];
        for (int x = 0; x < size; x++) {
            int rowOffset = x * size;
            for (int z = 0; z < size; z++) {
                stages[rowOffset + z] = encodeChunkStatus(statusView.get(x, z));
            }
        }
        boolean debugCenter = minecraft != null
            && minecraft.debugEntries != null
            && minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.VISUALIZE_CHUNKS_ON_SERVER);
        return new ChunkGridSnapshot(size, stages, debugCenter);
    }

    private static byte encodeChunkStatus(@Nullable ChunkStatus status) {
        if (status == null) {
            return 0;
        }
        if (status == ChunkStatus.FULL) {
            return 10;
        }
        if (status == ChunkStatus.SPAWN) {
            return 9;
        }
        if (status == ChunkStatus.LIGHT) {
            return 8;
        }
        if (status == ChunkStatus.INITIALIZE_LIGHT) {
            return 7;
        }
        if (status == ChunkStatus.FEATURES) {
            return 6;
        }
        if (status == ChunkStatus.TERRAIN) {
            return 5;
        }
        if (status == ChunkStatus.BIOMES) {
            return 4;
        }
        if (status == ChunkStatus.STRUCTURE_REFERENCES) {
            return 3;
        }
        if (status == ChunkStatus.STRUCTURE_STARTS) {
            return 2;
        }
        return 1;
    }

    private static DimensionStyle toDimensionStyle(LevelLoadingScreen.Reason reason) {
        return switch (reason) {
            case NETHER_PORTAL -> DimensionStyle.NETHER_PORTAL;
            case END_PORTAL -> DimensionStyle.END_PORTAL;
            case OTHER -> DimensionStyle.STANDARD;
        };
    }

    private static String eyebrowFor(DimensionStyle style) {
        return switch (style) {
            case NETHER_PORTAL -> tr("rodel_ui.loading.eyebrow.nether");
            case END_PORTAL -> tr("rodel_ui.loading.eyebrow.end");
            case STANDARD -> tr("rodel_ui.loading.eyebrow.world");
        };
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
