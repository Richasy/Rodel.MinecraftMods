package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Pure-Java presentation model for {@code LevelLoadingScreen}, decoupling live chunk-generation
 * visualization, progress percentage, and dimension-transit mode from Minecraft's
 * {@code ChunkStatus} and {@code LevelLoadTracker}.
 */
public final class LevelLoadingState {
    public enum DimensionStyle {
        STANDARD,
        NETHER_PORTAL,
        END_PORTAL
    }

    /**
     * Pure-Java snapshot of a square chunk-loading grid where each cell holds a normalized
     * generation stage ordinal in {@code [0..10]} ({@code 0 = unloaded}, {@code 10 = FULL}).
     */
    public static final class ChunkGridSnapshot {
        public static final ChunkGridSnapshot EMPTY = new ChunkGridSnapshot(0, new byte[0], false);

        private final int size;
        private final byte[] stages;
        private final boolean showDebugCenter;

        public ChunkGridSnapshot(int size, byte[] stages, boolean showDebugCenter) {
            this.size = Math.max(0, size);
            this.stages = stages != null ? stages : new byte[0];
            this.showDebugCenter = showDebugCenter;
        }

        public int size() {
            return size;
        }

        public int stageAt(int x, int z) {
            int idx = x * size + z;
            if (idx < 0 || idx >= stages.length) {
                return 0;
            }
            return stages[idx] & 0xFF;
        }

        public boolean showDebugCenter() {
            return showDebugCenter;
        }

        public boolean isEmpty() {
            return size <= 0;
        }
    }

    private final Signal<DimensionStyle> dimensionStyle;
    private final Signal<String> eyebrow;
    private final Signal<String> title;
    private final Signal<String> stageText;
    private final Signal<Boolean> hasProgress;
    private final Signal<Float> progress;
    private final Signal<ChunkGridSnapshot> chunkGrid = new Signal<>(ChunkGridSnapshot.EMPTY);

    private @Nullable Runnable viewSyncCallback;

    public LevelLoadingState(
        DimensionStyle initialStyle,
        String initialEyebrow,
        String initialTitle,
        String initialStageText,
        boolean hasProgress,
        float initialProgress
    ) {
        this.dimensionStyle = new Signal<>(Objects.requireNonNull(initialStyle, "initialStyle"));
        this.eyebrow = new Signal<>(initialEyebrow != null ? initialEyebrow : "WORLD LOADING");
        this.title = new Signal<>(initialTitle != null ? initialTitle : "Loading terrain");
        this.stageText = new Signal<>(initialStageText != null ? initialStageText : "");
        this.hasProgress = new Signal<>(hasProgress);
        this.progress = new Signal<>(clamp01(initialProgress));
    }

    public Signal<DimensionStyle> dimensionStyle() {
        return dimensionStyle;
    }

    public Signal<String> eyebrow() {
        return eyebrow;
    }

    public Signal<String> title() {
        return title;
    }

    public Signal<String> stageText() {
        return stageText;
    }

    public Signal<Boolean> hasProgress() {
        return hasProgress;
    }

    public Signal<Float> progress() {
        return progress;
    }

    public Signal<ChunkGridSnapshot> chunkGrid() {
        return chunkGrid;
    }

    public void updateFrame(
        DimensionStyle style,
        String nextEyebrow,
        String nextStageText,
        boolean nextHasProgress,
        float nextProgress,
        @Nullable ChunkGridSnapshot nextGrid
    ) {
        dimensionStyle.set(Objects.requireNonNull(style, "style"));
        eyebrow.set(nextEyebrow != null ? nextEyebrow : "");
        stageText.set(nextStageText != null ? nextStageText : "");
        hasProgress.set(nextHasProgress);
        progress.set(clamp01(nextProgress));
        chunkGrid.set(nextGrid != null ? nextGrid : ChunkGridSnapshot.EMPTY);
        syncView();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value)) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, value));
    }
}
