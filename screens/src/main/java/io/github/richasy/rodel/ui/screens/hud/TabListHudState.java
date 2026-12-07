package io.github.richasy.rodel.ui.screens.hud;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Immutable pure-Java presentation snapshot for the multiplayer Player Tab List overlay.
 * Structural compatibility checks allow {@link TabListHudView} to perform zero-layout visual
 * refreshes when latency, scores, or health values tick without changing grid geometry.
 */
public record TabListHudState(
    boolean visible,
    List<HudRichText.Line> headerLines,
    List<HudRichText.Line> footerLines,
    List<PlayerEntry> players,
    boolean hasObjective,
    boolean heartsObjective
) {
    public static final int MAX_PLAYERS = 80;
    public static final int MAX_ROWS_PER_COLUMN = 20;
    public static final TabListHudState EMPTY = new TabListHudState(
        false,
        List.of(),
        List.of(),
        List.of(),
        false,
        false
    );

    /**
     * Single player row entry rendered inside the multi-column Tab List grid.
     */
    public record PlayerEntry(
        String anchorId,
        HudRichText.Line displayName,
        boolean hasFace,
        boolean spectator,
        int latencyMs,
        HudRichText.Line scoreText,
        int healthValue,
        int displayedHealthValue,
        boolean healthBlinking
    ) {
        public PlayerEntry {
            anchorId = anchorId != null ? anchorId : "";
            displayName = displayName != null ? displayName : HudRichText.Line.EMPTY;
            scoreText = scoreText != null ? scoreText : HudRichText.Line.EMPTY;
            healthValue = Math.max(0, healthValue);
            displayedHealthValue = Math.max(0, displayedHealthValue);
        }
    }

    public TabListHudState {
        headerLines = headerLines != null ? List.copyOf(headerLines) : List.of();
        footerLines = footerLines != null ? List.copyOf(footerLines) : List.of();
        players = players != null ? List.copyOf(players) : List.of();
    }

    /**
     * Returns the visible player count capped at {@link #MAX_PLAYERS}.
     */
    public int visiblePlayerCount() {
        return Math.min(MAX_PLAYERS, players.size());
    }

    /**
     * Returns the active column count ({@code 0..4}) partitioning visible players into balanced
     * columns of up to {@link #MAX_ROWS_PER_COLUMN} rows.
     */
    public int columnCount() {
        int count = visiblePlayerCount();
        if (count <= 0) {
            return 0;
        }
        return Math.min(4, (count + MAX_ROWS_PER_COLUMN - 1) / MAX_ROWS_PER_COLUMN);
    }

    /**
     * Returns the balanced row count per column ({@code ceil(visiblePlayers / columns)}).
     */
    public int rowsPerColumn() {
        int cols = columnCount();
        if (cols <= 0) {
            return 0;
        }
        return (visiblePlayerCount() + cols - 1) / cols;
    }

    /**
     * Returns {@code true} when the Tab List overlay is visible and carries at least one header
     * line, player entry, or footer line.
     */
    public boolean hasVisibleContent() {
        return visible && (visiblePlayerCount() > 0 || !headerLines.isEmpty() || !footerLines.isEmpty());
    }

    /**
     * Returns {@code true} when transitioning between {@code this} and {@code other} preserves
     * overlay visibility, column/row grid dimensions, header/footer line counts, and objective
     * layout mode so {@link TabListHudView} can refresh visually without dirtying Taffy layout.
     */
    public boolean isStructurallyCompatible(@Nullable TabListHudState other) {
        if (other == null) {
            return false;
        }
        boolean thisVisible = hasVisibleContent();
        boolean otherVisible = other.hasVisibleContent();
        if (thisVisible != otherVisible) {
            return false;
        }
        if (!thisVisible) {
            return true;
        }
        return columnCount() == other.columnCount()
            && rowsPerColumn() == other.rowsPerColumn()
            && headerLines.size() == other.headerLines.size()
            && footerLines.size() == other.footerLines.size()
            && hasObjective == other.hasObjective
            && heartsObjective == other.heartsObjective;
    }
}
