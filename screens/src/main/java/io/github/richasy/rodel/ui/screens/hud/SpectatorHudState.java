package io.github.richasy.rodel.ui.screens.hud;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable pure-Java presentation snapshot representing the Spectator mode HUD
 * (9-slot command tray, fade/slide alpha, active slot selection, centered prompt banner,
 * and center crosshair visibility).
 */
public record SpectatorHudState(
    boolean menuVisible,
    float alpha,
    int selectedSlot,
    String promptText,
    List<SlotEntry> slots,
    boolean crosshairVisible
) {
    public static final int SLOT_COUNT = 9;
    public static final float OPACITY_EPSILON = HudState.OPACITY_EPSILON;
    public static final SpectatorHudState EMPTY = new SpectatorHudState(
        false,
        0f,
        -1,
        "",
        List.of(),
        false
    );

    public record SlotEntry(int slotIndex, String keyLabel, boolean enabled, boolean hasContent) {
        public SlotEntry {
            slotIndex = Math.max(0, Math.min(SLOT_COUNT - 1, slotIndex));
            keyLabel = keyLabel != null ? keyLabel : "";
        }
    }

    public SpectatorHudState {
        alpha = Float.isFinite(alpha) ? Math.max(0f, Math.min(1f, alpha)) : 0f;
        selectedSlot = selectedSlot < 0 ? -1 : Math.min(SLOT_COUNT - 1, selectedSlot);
        promptText = promptText != null ? promptText : "";
        slots = sanitizeSlots(slots);
    }

    /**
     * Returns {@code true} when transitioning between {@code this} and {@code other} preserves
     * tray mount structure, allowing alpha fades, selection glides, prompt edits, slot updates,
     * and crosshair toggles to apply with zero Taffy layout recomputations.
     */
    public boolean isStructurallyCompatible(@Nullable SpectatorHudState other) {
        if (other == null) {
            return false;
        }
        return this.menuVisible == other.menuVisible;
    }

    private static List<SlotEntry> sanitizeSlots(@Nullable List<SlotEntry> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<SlotEntry> cleaned = new ArrayList<>(Math.min(SLOT_COUNT, raw.size()));
        for (SlotEntry entry : raw) {
            if (entry != null) {
                cleaned.add(entry);
            }
        }
        return cleaned.isEmpty() ? List.of() : List.copyOf(cleaned);
    }
}
