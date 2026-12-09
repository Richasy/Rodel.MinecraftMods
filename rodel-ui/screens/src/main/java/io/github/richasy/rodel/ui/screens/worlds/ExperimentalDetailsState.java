package io.github.richasy.rodel.ui.screens.worlds;

import java.util.List;
import java.util.Objects;

/**
 * Pure-Java presentation model for {@code ConfirmExperimentalFeaturesScreen$DetailsScreen}.
 */
public final class ExperimentalDetailsState {
    public record PackDetail(
        String packId,
        String title,
        String description,
        String featureFlagsLine
    ) {
        public PackDetail {
            Objects.requireNonNull(packId, "packId");
            title = title != null ? title : "";
            description = description != null ? description : "";
            featureFlagsLine = featureFlagsLine != null ? featureFlagsLine : "";
        }
    }

    private final String eyebrow;
    private final String title;
    private final String backLabel;
    private final String summaryCountLabel;
    private final String emptyMessage;
    private final List<PackDetail> packs;
    private final Runnable onBack;

    public ExperimentalDetailsState(
        String eyebrow,
        String title,
        String backLabel,
        String summaryCountLabel,
        String emptyMessage,
        List<PackDetail> packs,
        Runnable onBack
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.backLabel = backLabel != null ? backLabel : "";
        this.summaryCountLabel = summaryCountLabel != null ? summaryCountLabel : "";
        this.emptyMessage = emptyMessage != null ? emptyMessage : "";
        this.packs = packs != null ? List.copyOf(packs) : List.of();
        this.onBack = onBack != null ? onBack : () -> {};
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String backLabel() {
        return backLabel;
    }

    public String summaryCountLabel() {
        return summaryCountLabel;
    }

    public String emptyMessage() {
        return emptyMessage;
    }

    public List<PackDetail> packs() {
        return packs;
    }

    public void invokeBack() {
        onBack.run();
    }
}
