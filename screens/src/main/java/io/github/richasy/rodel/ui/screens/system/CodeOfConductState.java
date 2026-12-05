package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

/**
 * Pure-Java presentation model for the Server Code of Conduct agreement screen,
 * holding the server identity, scrollable guidelines document, opt-in skip checkbox,
 * and acknowledge / disconnect callbacks without any Minecraft or widget imports.
 */
public final class CodeOfConductState {
    private final String eyebrow;
    private final String title;
    private final @Nullable String serverName;
    private final String documentText;
    private final String checkboxLabel;
    private final Signal<Boolean> stopShowing;
    private final String acknowledgeLabel;
    private final String disconnectLabel;
    private final Runnable onAcknowledge;
    private final Runnable onDisconnect;
    private @Nullable Runnable viewSyncCallback;

    public CodeOfConductState(
        String eyebrow,
        String title,
        @Nullable String serverName,
        String documentText,
        String checkboxLabel,
        boolean initialStopShowing,
        String acknowledgeLabel,
        String disconnectLabel,
        Runnable onAcknowledge,
        Runnable onDisconnect
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.serverName = (serverName != null && !serverName.isBlank()) ? serverName : null;
        this.documentText = documentText != null ? documentText : "";
        this.checkboxLabel = checkboxLabel != null ? checkboxLabel : "";
        this.stopShowing = new Signal<>(initialStopShowing);
        this.acknowledgeLabel = acknowledgeLabel != null ? acknowledgeLabel : "Acknowledge";
        this.disconnectLabel = disconnectLabel != null ? disconnectLabel : "Disconnect";
        this.onAcknowledge = onAcknowledge != null ? onAcknowledge : () -> {};
        this.onDisconnect = onDisconnect != null ? onDisconnect : () -> {};
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public @Nullable String serverName() {
        return serverName;
    }

    public String documentText() {
        return documentText;
    }

    public String checkboxLabel() {
        return checkboxLabel;
    }

    public Signal<Boolean> stopShowing() {
        return stopShowing;
    }

    public boolean isStopShowing() {
        return Boolean.TRUE.equals(stopShowing.get());
    }

    public void setStopShowing(boolean checked) {
        stopShowing.set(checked);
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public String acknowledgeLabel() {
        return acknowledgeLabel;
    }

    public String disconnectLabel() {
        return disconnectLabel;
    }

    public void invokeAcknowledge() {
        onAcknowledge.run();
    }

    public void invokeDisconnect() {
        onDisconnect.run();
    }
}
