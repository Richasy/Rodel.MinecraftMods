package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Telemetry Info workbench replacing vanilla
 * {@code TelemetryInfoScreen}.
 */
public final class TelemetryInfoState {
    public record EventEntry(
        String id,
        String title,
        String description,
        boolean optional,
        List<String> properties
    ) {
        public EventEntry {
            id = id != null ? id : "";
            title = title != null ? title : "";
            description = description != null ? description : "";
            properties = properties != null ? List.copyOf(properties) : List.of();
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String doneLabel,
        String description,
        String prefsTitle,
        String prefsSubtitle,
        String optInLabel,
        String unavailableNote,
        String eventsTitle,
        String eventsSubtitle,
        String badgeRequired,
        String badgeOptionalOn,
        String badgeOptionalOff,
        String propertiesPrefix,
        String openDataFolderLabel,
        String privacyStatementLabel,
        String giveFeedbackLabel
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "Privacy & Diagnostics",
                "Telemetry Data Collection",
                "Back",
                "Done",
                "We collect telemetry data to help us improve Minecraft. All data is sent securely and used to diagnose performance and gameplay issues.",
                "Telemetry Preferences",
                "Control optional diagnostic data sent to help improve Minecraft",
                "Include Optional Data",
                "Unavailable in offline mode",
                "Collected Events",
                "Breakdown of required and optional telemetry payloads",
                "Required",
                "Optional · Active",
                "Optional · Off",
                "Properties: ",
                "Open Data Folder",
                "Privacy Statement",
                "Give Feedback"
            );
        }
    }

    private final boolean extraTelemetryAvailable;
    private final Signal<Boolean> optInExtra;
    private final List<EventEntry> events;
    private final Strings strings;
    private final @Nullable Consumer<Boolean> onOptInChanged;
    private final @Nullable Runnable onOpenDataFolder;
    private final @Nullable Runnable onOpenPrivacyStatement;
    private final @Nullable Runnable onGiveFeedback;
    private final @Nullable Runnable onClose;
    private @Nullable Runnable viewSyncHook;

    public TelemetryInfoState(
        boolean extraTelemetryAvailable,
        boolean initialOptInExtra,
        List<EventEntry> events,
        Strings strings,
        @Nullable Consumer<Boolean> onOptInChanged,
        @Nullable Runnable onOpenDataFolder,
        @Nullable Runnable onOpenPrivacyStatement,
        @Nullable Runnable onGiveFeedback,
        @Nullable Runnable onClose
    ) {
        this.extraTelemetryAvailable = extraTelemetryAvailable;
        this.optInExtra = new Signal<>(extraTelemetryAvailable && initialOptInExtra);
        this.events = events != null ? List.copyOf(events) : List.of();
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onOptInChanged = onOptInChanged;
        this.onOpenDataFolder = onOpenDataFolder;
        this.onOpenPrivacyStatement = onOpenPrivacyStatement;
        this.onGiveFeedback = onGiveFeedback;
        this.onClose = onClose;
    }

    public boolean extraTelemetryAvailable() {
        return extraTelemetryAvailable;
    }

    public Signal<Boolean> optInExtra() {
        return optInExtra;
    }

    public List<EventEntry> events() {
        return events;
    }

    public Strings strings() {
        return strings;
    }

    public void setViewSyncHook(@Nullable Runnable hook) {
        this.viewSyncHook = hook;
    }

    public void syncView() {
        if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void toggleOptInExtra(boolean enabled) {
        if (!extraTelemetryAvailable) {
            return;
        }
        optInExtra.set(enabled);
        if (onOptInChanged != null) {
            onOptInChanged.accept(enabled);
        }
        syncView();
    }

    public void invokeOpenDataFolder() {
        if (onOpenDataFolder != null) {
            onOpenDataFolder.run();
        }
    }

    public void invokeOpenPrivacyStatement() {
        if (onOpenPrivacyStatement != null) {
            onOpenPrivacyStatement.run();
        }
    }

    public void invokeGiveFeedback() {
        if (onGiveFeedback != null) {
            onGiveFeedback.run();
        }
    }

    public void invokeClose() {
        if (onClose != null) {
            onClose.run();
        }
    }
}
