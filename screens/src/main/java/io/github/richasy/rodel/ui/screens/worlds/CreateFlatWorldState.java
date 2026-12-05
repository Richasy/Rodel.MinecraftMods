package io.github.richasy.rodel.ui.screens.worlds;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * Pure-Java presentation state for the Superflat Generator customizer replacing vanilla
 * {@code CreateFlatWorldScreen}.
 */
public final class CreateFlatWorldState {
    public record LayerEntry(
        int rawIndex,
        String itemId,
        String blockName,
        String blockId,
        int height,
        int yBottom,
        int yTop
    ) {
        public LayerEntry {
            itemId = itemId != null ? itemId : "";
            blockName = blockName != null ? blockName : "";
            blockId = blockId != null ? blockId : "";
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String cancelLabel,
        String doneLabel,
        String presetsLabel,
        String layersTitle,
        String layersSubtitle,
        String summaryBiomeLabel,
        String summaryHeightFormat,
        String summaryLayersFormat,
        String layerThicknessFormat,
        String layerSingle,
        String removeTooltip,
        String emptyTitle,
        String emptyDesc
    ) {
        public String formatHeight(int totalBlocks) {
            return safeFormat(summaryHeightFormat, totalBlocks);
        }

        public String formatLayerCount(int count) {
            return safeFormat(summaryLayersFormat, count);
        }

        public String formatThickness(int height) {
            return height == 1 ? layerSingle : safeFormat(layerThicknessFormat, height);
        }

        private static String safeFormat(String fmt, int value) {
            try {
                return String.format(fmt, value);
            } catch (Exception e) {
                return fmt + " " + value;
            }
        }

        public static Strings englishDefaults() {
            return new Strings(
                "Superflat Generator",
                "Superflat Customization",
                "Back",
                "Cancel",
                "Done",
                "Presets",
                "Terrain Layers",
                "Ordered from top surface down to bedrock",
                "Biome",
                "%d blocks tall",
                "%d layers",
                "%d layers",
                "1 layer",
                "Remove layer",
                "Void World",
                "All terrain layers were removed. Apply a preset to restore layers."
            );
        }
    }

    private String biomeName;
    private List<LayerEntry> layers;
    private int totalHeight;
    private final Strings strings;
    private final @Nullable IntConsumer onRemoveLayer;
    private final @Nullable Runnable onOpenPresets;
    private final @Nullable Runnable onDone;
    private final @Nullable Runnable onCancel;
    private @Nullable Runnable rebuildHook;

    public CreateFlatWorldState(
        String biomeName,
        List<LayerEntry> layers,
        int totalHeight,
        Strings strings,
        @Nullable IntConsumer onRemoveLayer,
        @Nullable Runnable onOpenPresets,
        @Nullable Runnable onDone,
        @Nullable Runnable onCancel
    ) {
        this.biomeName = biomeName != null ? biomeName : "";
        this.layers = layers != null ? List.copyOf(layers) : List.of();
        this.totalHeight = Math.max(0, totalHeight);
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onRemoveLayer = onRemoveLayer;
        this.onOpenPresets = onOpenPresets;
        this.onDone = onDone;
        this.onCancel = onCancel;
    }

    public String biomeName() {
        return biomeName;
    }

    public List<LayerEntry> layers() {
        return layers;
    }

    public int totalHeight() {
        return totalHeight;
    }

    public Strings strings() {
        return strings;
    }

    public void setRebuildHook(@Nullable Runnable rebuildHook) {
        this.rebuildHook = rebuildHook;
    }

    public void updateSnapshot(String biomeName, List<LayerEntry> layers, int totalHeight) {
        this.biomeName = biomeName != null ? biomeName : "";
        this.layers = layers != null ? List.copyOf(layers) : List.of();
        this.totalHeight = Math.max(0, totalHeight);
        if (rebuildHook != null) {
            rebuildHook.run();
        }
    }

    public void invokeRemoveLayer(int rawIndex) {
        if (onRemoveLayer != null) {
            onRemoveLayer.accept(rawIndex);
        }
    }

    public void invokeOpenPresets() {
        if (onOpenPresets != null) {
            onOpenPresets.run();
        }
    }

    public void invokeDone() {
        if (onDone != null) {
            onDone.run();
        }
    }

    public void invokeCancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }
}
