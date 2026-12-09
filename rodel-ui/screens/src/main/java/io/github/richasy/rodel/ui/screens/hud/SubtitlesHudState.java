package io.github.richasy.rodel.ui.screens.hud;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable pure-Java presentation snapshot representing the bottom-right spatial sound
 * subtitles overlay, with bounded row count and clamped per-row fade intensities.
 */
public record SubtitlesHudState(
    List<SubtitleEntry> entries,
    float bottomOffsetLogical
) {
    public static final float DEFAULT_BOTTOM_OFFSET = 58f;
    public static final int MAX_VISIBLE_ENTRIES = 12;
    public static final float MIN_INTENSITY = 0.2f;
    public static final float MAX_INTENSITY = 1.0f;
    public static final SubtitlesHudState EMPTY = new SubtitlesHudState(List.of(), DEFAULT_BOTTOM_OFFSET);

    public enum Direction {
        LEFT,
        CENTER,
        RIGHT
    }

    public record SubtitleEntry(String text, float intensity, Direction direction) {
        public SubtitleEntry {
            text = text != null ? text : "";
            intensity = Float.isFinite(intensity)
                ? Math.max(MIN_INTENSITY, Math.min(MAX_INTENSITY, intensity))
                : MAX_INTENSITY;
            direction = direction != null ? direction : Direction.CENTER;
        }
    }

    public SubtitlesHudState {
        entries = sanitizeEntries(entries);
        bottomOffsetLogical = Float.isFinite(bottomOffsetLogical)
            ? Math.max(0f, bottomOffsetLogical)
            : DEFAULT_BOTTOM_OFFSET;
    }

    /**
     * Returns {@code true} when visibility, entry count, bottom anchor offset, and text labels all
     * match so intensity decay and directional heading updates execute with zero Taffy layouts.
     */
    public boolean isStructurallyCompatible(@Nullable SubtitlesHudState other) {
        if (other == null) {
            return false;
        }
        if (this.entries.size() != other.entries.size()) {
            return false;
        }
        if (Math.abs(this.bottomOffsetLogical - other.bottomOffsetLogical) > 0.01f) {
            return false;
        }
        for (int i = 0; i < this.entries.size(); i++) {
            if (!this.entries.get(i).text().equals(other.entries.get(i).text())) {
                return false;
            }
        }
        return true;
    }

    private static List<SubtitleEntry> sanitizeEntries(@Nullable List<SubtitleEntry> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<SubtitleEntry> cleaned = new ArrayList<>(Math.min(MAX_VISIBLE_ENTRIES, raw.size()));
        for (SubtitleEntry entry : raw) {
            if (entry != null && !entry.text().isBlank()) {
                cleaned.add(entry);
                if (cleaned.size() >= MAX_VISIBLE_ENTRIES) {
                    break;
                }
            }
        }
        return cleaned.isEmpty() ? List.of() : List.copyOf(cleaned);
    }
}
