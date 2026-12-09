package io.github.richasy.rodel.ui.screens.realms;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Pure-Java presentation model for {@code RealmsResetWorldScreen}.
 */
public final class RealmsResetWorldState {
    private final String eyebrow;
    private final String title;
    private final String subtitle;
    private final String backTooltip;
    private final List<RealmsModels.ActionTile> tiles;

    private @Nullable Consumer<String> onSelectTile;
    private @Nullable Runnable onBack;

    public RealmsResetWorldState(
        String eyebrow,
        String title,
        String subtitle,
        String backTooltip,
        List<RealmsModels.ActionTile> tiles
    ) {
        this.eyebrow = eyebrow;
        this.title = title;
        this.subtitle = subtitle;
        this.backTooltip = backTooltip;
        this.tiles = List.copyOf(tiles);
    }

    public String eyebrow() { return eyebrow; }
    public String title() { return title; }
    public String subtitle() { return subtitle; }
    public String backTooltip() { return backTooltip; }
    public List<RealmsModels.ActionTile> tiles() { return tiles; }

    public void setOnSelectTile(@Nullable Consumer<String> cb) { this.onSelectTile = cb; }
    public void setOnBack(@Nullable Runnable cb) { this.onBack = cb; }

    public void selectTile(String tileId) {
        if (onSelectTile != null) onSelectTile.accept(tileId);
    }

    public void back() {
        if (onBack != null) onBack.run();
    }
}
