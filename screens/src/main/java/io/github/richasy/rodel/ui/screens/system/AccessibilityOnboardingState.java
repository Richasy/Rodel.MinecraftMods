package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for {@link AccessibilityOnboardingView}, replacing vanilla
 * {@code AccessibilityOnboardingScreen} with a desktop Narrator ComboBox and quick-setup
 * navigation links directly into the Rodel Settings Workbench.
 */
public final class AccessibilityOnboardingState {
    public record NarratorOption(String id, String label) {
        public NarratorOption {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
        }
    }

    private final String eyebrow;
    private final String title;
    private final String welcomeMessage;
    private final String narratorLabel;
    private final @Nullable String narratorUnavailableNote;
    private final boolean narratorAvailable;
    private final List<NarratorOption> narratorOptions;
    private final Signal<String> selectedNarratorId;
    private final Consumer<String> onNarratorChanged;
    private final String soundsLabel;
    private final String soundsSubtitle;
    private final Runnable onOpenSounds;
    private final String accessibilityLabel;
    private final String accessibilitySubtitle;
    private final Runnable onOpenAccessibility;
    private final String languageLabel;
    private final String languageSubtitle;
    private final Runnable onOpenLanguage;
    private final String continueLabel;
    private final Runnable onContinue;

    public AccessibilityOnboardingState(
        String eyebrow,
        String title,
        String welcomeMessage,
        String narratorLabel,
        @Nullable String narratorUnavailableNote,
        boolean narratorAvailable,
        List<NarratorOption> narratorOptions,
        String initialNarratorId,
        Consumer<String> onNarratorChanged,
        String soundsLabel,
        String soundsSubtitle,
        Runnable onOpenSounds,
        String accessibilityLabel,
        String accessibilitySubtitle,
        Runnable onOpenAccessibility,
        String languageLabel,
        String languageSubtitle,
        Runnable onOpenLanguage,
        String continueLabel,
        Runnable onContinue
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.welcomeMessage = welcomeMessage != null ? welcomeMessage : "";
        this.narratorLabel = narratorLabel != null ? narratorLabel : "";
        this.narratorUnavailableNote = (narratorUnavailableNote != null && !narratorUnavailableNote.isBlank())
            ? narratorUnavailableNote.strip()
            : null;
        this.narratorAvailable = narratorAvailable;
        this.narratorOptions = narratorOptions != null ? List.copyOf(narratorOptions) : List.of();
        this.selectedNarratorId = new Signal<>(initialNarratorId != null ? initialNarratorId : "");
        this.onNarratorChanged = onNarratorChanged != null ? onNarratorChanged : ignored -> {};
        this.soundsLabel = soundsLabel != null ? soundsLabel : "";
        this.soundsSubtitle = soundsSubtitle != null ? soundsSubtitle : "";
        this.onOpenSounds = onOpenSounds != null ? onOpenSounds : () -> {};
        this.accessibilityLabel = accessibilityLabel != null ? accessibilityLabel : "";
        this.accessibilitySubtitle = accessibilitySubtitle != null ? accessibilitySubtitle : "";
        this.onOpenAccessibility = onOpenAccessibility != null ? onOpenAccessibility : () -> {};
        this.languageLabel = languageLabel != null ? languageLabel : "";
        this.languageSubtitle = languageSubtitle != null ? languageSubtitle : "";
        this.onOpenLanguage = onOpenLanguage != null ? onOpenLanguage : () -> {};
        this.continueLabel = continueLabel != null ? continueLabel : "";
        this.onContinue = onContinue != null ? onContinue : () -> {};
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String welcomeMessage() {
        return welcomeMessage;
    }

    public String narratorLabel() {
        return narratorLabel;
    }

    public @Nullable String narratorUnavailableNote() {
        return narratorUnavailableNote;
    }

    public boolean narratorAvailable() {
        return narratorAvailable;
    }

    public List<NarratorOption> narratorOptions() {
        return narratorOptions;
    }

    public Signal<String> selectedNarratorId() {
        return selectedNarratorId;
    }

    public void selectNarrator(String id) {
        if (!narratorAvailable || id == null || id.equals(selectedNarratorId.get())) {
            return;
        }
        selectedNarratorId.set(id);
        onNarratorChanged.accept(id);
    }

    public String soundsLabel() {
        return soundsLabel;
    }

    public String soundsSubtitle() {
        return soundsSubtitle;
    }

    public void invokeOpenSounds() {
        onOpenSounds.run();
    }

    public String accessibilityLabel() {
        return accessibilityLabel;
    }

    public String accessibilitySubtitle() {
        return accessibilitySubtitle;
    }

    public void invokeOpenAccessibility() {
        onOpenAccessibility.run();
    }

    public String languageLabel() {
        return languageLabel;
    }

    public String languageSubtitle() {
        return languageSubtitle;
    }

    public void invokeOpenLanguage() {
        onOpenLanguage.run();
    }

    public String continueLabel() {
        return continueLabel;
    }

    public void invokeContinue() {
        onContinue.run();
    }
}
