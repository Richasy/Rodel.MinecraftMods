package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * Reactive presentation model for {@code RealmsBrokenWorldScreen}.
 */
public final class RealmsBrokenWorldState {
    private final String eyebrow;
    private final String title;
    private final String message;
    private final String backTooltip;
    private final String downloadLabel;
    private final String playLabel;
    private final String downloadedBadge;
    private final String emptySlotLabel;

    private final Signal<List<RealmsModels.BrokenSlotItem>> slots = new Signal<>(List.of());
    private @Nullable IntConsumer onDownloadSlot;
    private @Nullable IntConsumer onPlaySlot;
    private @Nullable Runnable onBack;
    private @Nullable Runnable viewSyncCallback;

    public RealmsBrokenWorldState(
        String eyebrow,
        String title,
        String message,
        String backTooltip,
        String downloadLabel,
        String playLabel,
        String downloadedBadge,
        String emptySlotLabel
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.message = message;
        this.backTooltip = backTooltip;
        this.downloadLabel = downloadLabel;
        this.playLabel = playLabel;
        this.downloadedBadge = downloadedBadge;
        this.emptySlotLabel = emptySlotLabel;
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String message() { return message; }
    public String backTooltip() { return backTooltip; }
    public String downloadLabel() { return downloadLabel; }
    public String playLabel() { return playLabel; }
    public String downloadedBadge() { return downloadedBadge; }
    public String emptySlotLabel() { return emptySlotLabel; }
    public Signal<List<RealmsModels.BrokenSlotItem>> slots() { return slots; }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnDownloadSlot(@Nullable IntConsumer cb) { this.onDownloadSlot = cb; }
    public void setOnPlaySlot(@Nullable IntConsumer cb) { this.onPlaySlot = cb; }
    public void setOnBack(@Nullable Runnable cb) { this.onBack = cb; }

    public void updateSlots(List<RealmsModels.BrokenSlotItem> items) {
        this.slots.set(List.copyOf(items));
        if (viewSyncCallback != null) viewSyncCallback.run();
    }

    public void downloadSlot(int slotId) { if (onDownloadSlot != null) onDownloadSlot.accept(slotId); }
    public void playSlot(int slotId) { if (onPlaySlot != null) onPlaySlot.accept(slotId); }
    public void back() { if (onBack != null) onBack.run(); }
}
