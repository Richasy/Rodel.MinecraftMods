package io.github.richasy.rodel.ui.screens.ingame;

import java.util.Arrays;
import java.util.function.BiConsumer;
import java.util.function.IntToDoubleFunction;

/**
 * Pure-Java presentation model shared by {@code SignEditScreen} and {@code HangingSignEditScreen}.
 */
public final class SignEditState {
    public static final int LINE_COUNT = 4;

    public record Strings(
        String eyebrow,
        String title,
        String woodLabel,
        String sideLabel,
        String glowingLabel,
        String linePrefixFormat,
        String linePlaceholder,
        String doneLabel
    ) {}

    private final Strings strings;
    private final String woodTypeName;
    private final boolean hanging;
    private final boolean glowingText;
    private final int dyeTextColorArgb;
    private final String[] lines = new String[LINE_COUNT];
    private final BiConsumer<Integer, String> onLineChanged;
    private final IntToDoubleFunction lineWidthRatioSupplier;
    private final Runnable onDone;
    private int activeLine;

    public SignEditState(
        Strings strings,
        String woodTypeName,
        boolean hanging,
        boolean glowingText,
        int dyeTextColorArgb,
        String[] initialLines,
        BiConsumer<Integer, String> onLineChanged,
        IntToDoubleFunction lineWidthRatioSupplier,
        Runnable onDone
    ) {
        this.strings = strings;
        this.woodTypeName = woodTypeName != null ? woodTypeName : "oak";
        this.hanging = hanging;
        this.glowingText = glowingText;
        this.dyeTextColorArgb = dyeTextColorArgb;
        for (int i = 0; i < LINE_COUNT; i++) {
            String raw = initialLines != null && i < initialLines.length && initialLines[i] != null ? initialLines[i] : "";
            this.lines[i] = raw;
        }
        this.onLineChanged = onLineChanged;
        this.lineWidthRatioSupplier = lineWidthRatioSupplier;
        this.onDone = onDone;
    }

    public Strings strings() {
        return strings;
    }

    public String woodTypeName() {
        return woodTypeName;
    }

    public boolean isHanging() {
        return hanging;
    }

    public boolean isGlowingText() {
        return glowingText;
    }

    public int dyeTextColorArgb() {
        return dyeTextColorArgb;
    }

    public int activeLine() {
        return activeLine;
    }

    public void setActiveLine(int index) {
        this.activeLine = Math.max(0, Math.min(LINE_COUNT - 1, index));
    }

    public String line(int index) {
        return index >= 0 && index < LINE_COUNT ? lines[index] : "";
    }

    public String[] snapshotLines() {
        return Arrays.copyOf(lines, LINE_COUNT);
    }

    public void setLine(int index, String text) {
        if (index < 0 || index >= LINE_COUNT) {
            return;
        }
        String safe = text != null ? text : "";
        if (!safe.equals(lines[index])) {
            lines[index] = safe;
            onLineChanged.accept(index, safe);
        }
    }

    public double lineWidthRatio(int index) {
        double r = lineWidthRatioSupplier.applyAsDouble(index);
        return Math.max(0.0, Math.min(1.0, r));
    }

    public void done() {
        onDone.run();
    }
}
