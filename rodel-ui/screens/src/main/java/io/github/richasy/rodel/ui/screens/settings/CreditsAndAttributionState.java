package io.github.richasy.rodel.ui.screens.settings;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Pure-Java presentation state for the Credits &amp; Attribution workbench replacing vanilla
 * {@code CreditsAndAttributionScreen}.
 */
public final class CreditsAndAttributionState {
    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String doneLabel,
        String sectionTitle,
        String sectionSubtitle,
        String creditsTitle,
        String creditsDesc,
        String creditsAction,
        String attributionTitle,
        String attributionDesc,
        String licensesTitle,
        String licensesDesc,
        String openLinkAction
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "About & Legal",
                "Credits & Attribution",
                "Back",
                "Done",
                "Credits & Documentation",
                "View the Minecraft credits roll, third-party attributions, and open-source licenses",
                "Credits",
                "Play the full Minecraft Java Edition credits sequence",
                "View Credits",
                "Attribution",
                "Third-party content attributions and asset acknowledgements",
                "Licenses",
                "Open-source libraries and software license notices",
                "Open Link"
            );
        }
    }

    private final Strings strings;
    private final @Nullable Runnable onOpenCredits;
    private final @Nullable Runnable onOpenAttribution;
    private final @Nullable Runnable onOpenLicenses;
    private final @Nullable Runnable onClose;

    public CreditsAndAttributionState(
        Strings strings,
        @Nullable Runnable onOpenCredits,
        @Nullable Runnable onOpenAttribution,
        @Nullable Runnable onOpenLicenses,
        @Nullable Runnable onClose
    ) {
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onOpenCredits = onOpenCredits;
        this.onOpenAttribution = onOpenAttribution;
        this.onOpenLicenses = onOpenLicenses;
        this.onClose = onClose;
    }

    public Strings strings() {
        return strings;
    }

    public void invokeOpenCredits() {
        if (onOpenCredits != null) {
            onOpenCredits.run();
        }
    }

    public void invokeOpenAttribution() {
        if (onOpenAttribution != null) {
            onOpenAttribution.run();
        }
    }

    public void invokeOpenLicenses() {
        if (onOpenLicenses != null) {
            onOpenLicenses.run();
        }
    }

    public void invokeClose() {
        if (onClose != null) {
            onClose.run();
        }
    }
}
