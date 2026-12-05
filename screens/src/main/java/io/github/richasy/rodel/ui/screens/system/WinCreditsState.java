package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java presentation model for {@link WinCreditsView}, replacing vanilla {@code WinScreen}
 * for both the End Poem + Credits cinema sequence and the menu Credits roll.
 */
public final class WinCreditsState {
    public enum LineKind {
        BLANK,
        POEM_VOICE_A,
        POEM_VOICE_B,
        POEM_NARRATION,
        POEM_CHORUS_A,
        POEM_CHORUS_B,
        POEM_FINALE,
        POEM_EPIGRAPH,
        POEM_STANZA_BREAK,
        SECTION_HEADING,
        DISCIPLINE,
        CREDIT_NAME
    }

    public record CreditLine(LineKind kind, String text, boolean centered) {
        public CreditLine {
            Objects.requireNonNull(kind, "kind");
            text = text != null ? text : "";
        }
    }

    public record Strings(
        String eyebrow,
        String creditsEyebrow,
        String skipLabel,
        String pauseLabel,
        String resumeLabel,
        String speedLabel,
        String hintLabel,
        String chapterOpening,
        String chapterStory,
        String chapterStarlight,
        String chapterChorus,
        String chapterFinale,
        String chapterCredits,
        String chapterEpilogue
    ) {
        public Strings {
            eyebrow = eyebrow != null ? eyebrow : "";
            creditsEyebrow = creditsEyebrow != null ? creditsEyebrow : "";
            skipLabel = skipLabel != null ? skipLabel : "";
            pauseLabel = pauseLabel != null ? pauseLabel : "";
            resumeLabel = resumeLabel != null ? resumeLabel : "";
            speedLabel = speedLabel != null ? speedLabel : "";
            hintLabel = hintLabel != null ? hintLabel : "";
            chapterOpening = chapterOpening != null ? chapterOpening : "";
            chapterStory = chapterStory != null ? chapterStory : "";
            chapterStarlight = chapterStarlight != null ? chapterStarlight : "";
            chapterChorus = chapterChorus != null ? chapterChorus : "";
            chapterFinale = chapterFinale != null ? chapterFinale : "";
            chapterCredits = chapterCredits != null ? chapterCredits : "";
            chapterEpilogue = chapterEpilogue != null ? chapterEpilogue : "";
        }

        public Strings(
            String eyebrow,
            String skipLabel,
            String pauseLabel,
            String resumeLabel,
            String speedLabel,
            String hintLabel
        ) {
            this(eyebrow, "", skipLabel, pauseLabel, resumeLabel, speedLabel, hintLabel, "", "", "", "", "", "", "");
        }
    }

    private static final float[] SPEED_STEPS = {1f, 3f, 8f};

    private final boolean poemMode;
    private final Strings strings;
    private final List<CreditLine> lines;
    private final Runnable onFinish;

    private final Signal<Boolean> paused = new Signal<>(false);
    private final Signal<Integer> speedIndex = new Signal<>(0);
    private final Signal<Float> scrollPixels = new Signal<>(0f);
    private final Signal<Float> progressFraction = new Signal<>(0f);

    private boolean spaceHeld;
    private boolean ctrlHeld;
    private boolean reverseHeld;
    private float totalContentHeight = 1200f;
    private boolean finishedTriggered;
    private final Map<LineKind, Float> sectionAnchors = new EnumMap<>(LineKind.class);
    private float creditsTransitionStartY = -1f;
    private float creditsTransitionEndY = -1f;
    private float creditsTransitionProgress = 0f;
    private @Nullable Runnable viewSyncCallback;

    public WinCreditsState(
        boolean poemMode,
        Strings strings,
        List<CreditLine> lines,
        Runnable onFinish
    ) {
        this.poemMode = poemMode;
        this.strings = Objects.requireNonNull(strings, "strings");
        this.lines = lines != null ? List.copyOf(lines) : List.of();
        this.onFinish = onFinish != null ? onFinish : () -> {};
    }

    public boolean poemMode() {
        return poemMode;
    }

    public Strings strings() {
        return strings;
    }

    public List<CreditLine> lines() {
        return lines;
    }

    public Signal<Boolean> paused() {
        return paused;
    }

    public Signal<Integer> speedIndex() {
        return speedIndex;
    }

    public Signal<Float> scrollPixels() {
        return scrollPixels;
    }

    public Signal<Float> progressFraction() {
        return progressFraction;
    }

    public float currentSpeedMultiplier() {
        float base = SPEED_STEPS[Math.max(0, Math.min(SPEED_STEPS.length - 1, speedIndex.get()))];
        if (ctrlHeld && spaceHeld) {
            return Math.max(base, 15f);
        }
        if (spaceHeld) {
            return Math.max(base, 5f);
        }
        return base;
    }

    public String speedBadgeText() {
        int mult = Math.round(SPEED_STEPS[Math.max(0, Math.min(SPEED_STEPS.length - 1, speedIndex.get()))]);
        return mult + "x";
    }

    public void togglePaused() {
        paused.set(!paused.get());
        syncView();
    }

    public void cycleSpeed() {
        speedIndex.set((speedIndex.get() + 1) % SPEED_STEPS.length);
        syncView();
    }

    public void setSpaceHeld(boolean held) {
        this.spaceHeld = held;
    }

    public void setCtrlHeld(boolean held) {
        this.ctrlHeld = held;
    }

    public void setReverseHeld(boolean held) {
        this.reverseHeld = held;
    }

    public void setTotalContentHeight(float totalHeight) {
        this.totalContentHeight = Math.max(200f, totalHeight);
        if (scrollPixels.get() > 0f) {
            updateProgress();
        }
    }

    public void setSectionAnchors(Map<LineKind, Float> anchors) {
        sectionAnchors.clear();
        if (anchors != null) {
            sectionAnchors.putAll(anchors);
        }
    }

    public @Nullable Float firstYOffsetOf(LineKind kind) {
        return sectionAnchors.get(kind);
    }

    public void setCreditsTransitionRange(float startY, float endY) {
        this.creditsTransitionStartY = startY;
        this.creditsTransitionEndY = endY;
    }

    public float creditsTransitionStartY() {
        return creditsTransitionStartY;
    }

    public float creditsTransitionEndY() {
        return creditsTransitionEndY;
    }

    public void setCreditsTransitionProgress(float progress) {
        this.creditsTransitionProgress = Math.max(0f, Math.min(1f, progress));
    }

    public float creditsTransitionProgress() {
        return creditsTransitionProgress;
    }

    public void scrubBy(float deltaPixels) {
        float next = Math.max(0f, Math.min(totalContentHeight, scrollPixels.get() + deltaPixels));
        scrollPixels.set(next);
        updateProgress();
    }

    public void setScrollPixels(float pixels) {
        scrollPixels.set(Math.max(0f, Math.min(totalContentHeight, pixels)));
        updateProgress();
    }

    public void advance(float deltaSeconds) {
        if (finishedTriggered || paused.get()) {
            return;
        }
        float dt = Math.max(0f, Math.min(deltaSeconds, 0.1f));
        float baseSpeedPxPerSec = poemMode ? 28f : 38f;
        float dir = reverseHeld ? -2.5f : 1f;
        float next = scrollPixels.get() + baseSpeedPxPerSec * currentSpeedMultiplier() * dir * dt;
        if (next < 0f) {
            next = 0f;
        }
        scrollPixels.set(next);
        updateProgress();
        if (next >= totalContentHeight && !reverseHeld) {
            invokeFinish();
        }
    }

    public void invokeFinish() {
        if (finishedTriggered) {
            return;
        }
        finishedTriggered = true;
        onFinish.run();
    }

    private void updateProgress() {
        float frac = totalContentHeight > 1f
            ? Math.max(0f, Math.min(1f, scrollPixels.get() / totalContentHeight))
            : 1f;
        progressFraction.set(frac);
        syncView();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }
}
