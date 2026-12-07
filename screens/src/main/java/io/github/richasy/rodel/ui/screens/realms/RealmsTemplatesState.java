package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Reactive presentation model for {@code RealmsSelectWorldTemplateScreen}.
 */
public final class RealmsTemplatesState {
    private final String eyebrow;
    private final String title;
    private final String subtitle;
    private final String backTooltip;
    private final String searchPlaceholder;
    private final String selectLabel;
    private final String cancelLabel;
    private final String loadMoreLabel;
    private final String websiteLabel;
    private final String trailerLabel;
    private final String emptyTitle;

    private final Signal<List<RealmsModels.TemplateItem>> templates = new Signal<>(List.of());
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<String> selectedId = new Signal<>("");
    private final Signal<Boolean> hasMore = new Signal<>(false);

    private @Nullable Consumer<String> onSelectConfirm;
    private @Nullable Consumer<String> onOpenUrl;
    private @Nullable Runnable onLoadMore;
    private @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncCallback;

    public RealmsTemplatesState(
        String eyebrow,
        String title,
        String subtitle,
        String backTooltip,
        String searchPlaceholder,
        String selectLabel,
        String cancelLabel,
        String loadMoreLabel,
        String websiteLabel,
        String trailerLabel,
        String emptyTitle
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.subtitle = subtitle;
        this.backTooltip = backTooltip;
        this.searchPlaceholder = searchPlaceholder;
        this.selectLabel = selectLabel;
        this.cancelLabel = cancelLabel;
        this.loadMoreLabel = loadMoreLabel;
        this.websiteLabel = websiteLabel;
        this.trailerLabel = trailerLabel;
        this.emptyTitle = emptyTitle;
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String subtitle() { return subtitle; }
    public String backTooltip() { return backTooltip; }
    public String searchPlaceholder() { return searchPlaceholder; }
    public String selectLabel() { return selectLabel; }
    public String cancelLabel() { return cancelLabel; }
    public String loadMoreLabel() { return loadMoreLabel; }
    public String websiteLabel() { return websiteLabel; }
    public String trailerLabel() { return trailerLabel; }
    public String emptyTitle() { return emptyTitle; }
    public Signal<List<RealmsModels.TemplateItem>> templates() { return templates; }
    public Signal<String> searchQuery() { return searchQuery; }
    public Signal<String> selectedId() { return selectedId; }
    public Signal<Boolean> hasMore() { return hasMore; }

    public void setViewSyncCallback(@Nullable Runnable cb) { this.viewSyncCallback = cb; }
    public void setOnSelectConfirm(@Nullable Consumer<String> cb) { this.onSelectConfirm = cb; }
    public void setOnOpenUrl(@Nullable Consumer<String> cb) { this.onOpenUrl = cb; }
    public void setOnLoadMore(@Nullable Runnable cb) { this.onLoadMore = cb; }
    public void setOnCancel(@Nullable Runnable cb) { this.onCancel = cb; }

    public void updateTemplates(List<RealmsModels.TemplateItem> items, boolean canLoadMore) {
        this.templates.set(List.copyOf(items));
        this.hasMore.set(canLoadMore);
        if (selectedId.get().isEmpty() && !items.isEmpty()) {
            selectedId.set(items.get(0).id());
        }
        notifySync();
    }

    public void updateSearch(String q) {
        searchQuery.set(q != null ? q : "");
        notifySync();
    }

    public void select(String id) {
        selectedId.set(id != null ? id : "");
        notifySync();
    }

    public List<RealmsModels.TemplateItem> filtered() {
        String q = searchQuery.get().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return templates.get();
        }
        List<RealmsModels.TemplateItem> out = new ArrayList<>();
        for (RealmsModels.TemplateItem t : templates.get()) {
            if (t.name().toLowerCase(Locale.ROOT).contains(q)
                || t.author().toLowerCase(Locale.ROOT).contains(q)) {
                out.add(t);
            }
        }
        return out;
    }

    public void confirmSelection() {
        String id = selectedId.get();
        if (!id.isBlank() && onSelectConfirm != null) {
            onSelectConfirm.accept(id);
        }
    }

    public void openUrl(@Nullable String url) {
        if (url != null && !url.isBlank() && onOpenUrl != null) {
            onOpenUrl.accept(url);
        }
    }

    public void loadMore() { if (onLoadMore != null) onLoadMore.run(); }
    public void cancel() { if (onCancel != null) onCancel.run(); }

    private void notifySync() {
        if (viewSyncCallback != null) viewSyncCallback.run();
    }
}
