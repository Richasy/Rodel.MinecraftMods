package io.github.richasy.rodel.ui.screens.realms;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Pure-Java presentation model for {@code RealmsBackupInfoScreen}.
 */
public final class RealmsBackupInfoState {
    private final String eyebrow;
    private final String title;
    private final String backTooltip;
    private final String metadataHeading;
    private final String changesHeading;
    private final String emptyChangesLabel;
    private final List<RealmsModels.KeyValueRow> metadataRows;
    private final List<RealmsModels.KeyValueRow> changeRows;
    private @Nullable Runnable onBack;

    public RealmsBackupInfoState(
        String eyebrow,
        String title,
        String backTooltip,
        String metadataHeading,
        String changesHeading,
        String emptyChangesLabel,
        List<RealmsModels.KeyValueRow> metadataRows,
        List<RealmsModels.KeyValueRow> changeRows
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.backTooltip = backTooltip;
        this.metadataHeading = metadataHeading;
        this.changesHeading = changesHeading;
        this.emptyChangesLabel = emptyChangesLabel;
        this.metadataRows = List.copyOf(metadataRows);
        this.changeRows = List.copyOf(changeRows);
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String backTooltip() { return backTooltip; }
    public String metadataHeading() { return metadataHeading; }
    public String changesHeading() { return changesHeading; }
    public String emptyChangesLabel() { return emptyChangesLabel; }
    public List<RealmsModels.KeyValueRow> metadataRows() { return metadataRows; }
    public List<RealmsModels.KeyValueRow> changeRows() { return changeRows; }

    public void setOnBack(@Nullable Runnable cb) { this.onBack = cb; }
    public void back() { if (onBack != null) onBack.run(); }
}
