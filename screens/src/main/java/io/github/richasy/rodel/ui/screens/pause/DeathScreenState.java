package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

/**
 * Pure-Java presentation model for the Living-World Death Screen ({@code DeathScreen}).
 * Preserves Minecraft's 20-tick anti-misclick lockout on both the primary death actions and the
 * non-hardcore Title Screen confirmation prompt, draft-report warning badges, and clickable
 * death-message URLs without any Minecraft or widget dependencies.
 */
public final class DeathScreenState {
    public static final int DEFAULT_LOCKOUT_TICKS = 20;

    private final boolean hardcore;
    private final String eyebrow;
    private final String title;
    private final @Nullable String causeOfDeath;
    private final @Nullable String causeLinkLabel;
    private final String scoreLabel;
    private final String scoreValue;
    private final String respawnLabel;
    private final String titleScreenLabel;
    private final boolean hasDraftReport;
    private final @Nullable String draftReportBadge;
    private final String quitConfirmTitle;
    private final String quitConfirmMessage;
    private final String quitConfirmYesLabel;
    private final String quitConfirmNoLabel;

    private final Signal<Integer> remainingDelayTicks;
    private final Signal<Boolean> respawnPending = new Signal<>(false);
    private final Signal<Integer> confirmDelayTicks = new Signal<>(0);

    private final Runnable onRespawn;
    private final Runnable onExitToTitleRequested;
    private final Runnable onExitToTitleConfirmed;
    private final Runnable onRespawnFromConfirm;
    private final @Nullable Runnable onCauseLinkClick;

    private @Nullable Runnable viewSyncCallback;
    private @Nullable Runnable confirmSyncCallback;

    public DeathScreenState(
        boolean hardcore,
        String eyebrow,
        String title,
        @Nullable String causeOfDeath,
        @Nullable String causeLinkLabel,
        String scoreLabel,
        String scoreValue,
        String respawnLabel,
        String titleScreenLabel,
        boolean hasDraftReport,
        @Nullable String draftReportBadge,
        String quitConfirmTitle,
        String quitConfirmMessage,
        String quitConfirmYesLabel,
        String quitConfirmNoLabel,
        int initialDelayTicks,
        Runnable onRespawn,
        Runnable onExitToTitleRequested,
        Runnable onExitToTitleConfirmed,
        Runnable onRespawnFromConfirm,
        @Nullable Runnable onCauseLinkClick
    ) {
        this.hardcore = hardcore;
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.causeOfDeath = (causeOfDeath != null && !causeOfDeath.isBlank()) ? causeOfDeath : null;
        this.causeLinkLabel = (causeLinkLabel != null && !causeLinkLabel.isBlank()) ? causeLinkLabel : null;
        this.scoreLabel = scoreLabel != null ? scoreLabel : "Score";
        this.scoreValue = scoreValue != null ? scoreValue : "0";
        this.respawnLabel = respawnLabel != null ? respawnLabel : "Respawn";
        this.titleScreenLabel = titleScreenLabel != null ? titleScreenLabel : "Title Screen";
        this.hasDraftReport = hasDraftReport;
        this.draftReportBadge = (draftReportBadge != null && !draftReportBadge.isBlank()) ? draftReportBadge : null;
        this.quitConfirmTitle = quitConfirmTitle != null ? quitConfirmTitle : "Are you sure you want to quit?";
        this.quitConfirmMessage = quitConfirmMessage != null ? quitConfirmMessage : "";
        this.quitConfirmYesLabel = quitConfirmYesLabel != null ? quitConfirmYesLabel : this.titleScreenLabel;
        this.quitConfirmNoLabel = quitConfirmNoLabel != null ? quitConfirmNoLabel : this.respawnLabel;
        this.remainingDelayTicks = new Signal<>(Math.max(0, initialDelayTicks));
        this.onRespawn = onRespawn != null ? onRespawn : () -> {};
        this.onExitToTitleRequested = onExitToTitleRequested != null ? onExitToTitleRequested : () -> {};
        this.onExitToTitleConfirmed = onExitToTitleConfirmed != null ? onExitToTitleConfirmed : () -> {};
        this.onRespawnFromConfirm = onRespawnFromConfirm != null ? onRespawnFromConfirm : () -> {};
        this.onCauseLinkClick = onCauseLinkClick;
    }

    public boolean isHardcore() {
        return hardcore;
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public @Nullable String causeOfDeath() {
        return causeOfDeath;
    }

    public @Nullable String causeLinkLabel() {
        return causeLinkLabel;
    }

    public boolean hasCauseLink() {
        return onCauseLinkClick != null && causeLinkLabel != null;
    }

    public String scoreLabel() {
        return scoreLabel;
    }

    public String scoreValue() {
        return scoreValue;
    }

    public String respawnLabel() {
        return respawnLabel;
    }

    public String titleScreenLabel() {
        return titleScreenLabel;
    }

    public boolean hasDraftReport() {
        return hasDraftReport;
    }

    public @Nullable String draftReportBadge() {
        return draftReportBadge;
    }

    public String quitConfirmTitle() {
        return quitConfirmTitle;
    }

    public String quitConfirmMessage() {
        return quitConfirmMessage;
    }

    public String quitConfirmYesLabel() {
        return quitConfirmYesLabel;
    }

    public String quitConfirmNoLabel() {
        return quitConfirmNoLabel;
    }

    public Signal<Integer> remainingDelayTicks() {
        return remainingDelayTicks;
    }

    public Signal<Boolean> respawnPending() {
        return respawnPending;
    }

    public Signal<Integer> confirmDelayTicks() {
        return confirmDelayTicks;
    }

    public boolean areActionsEnabled() {
        return remainingDelayTicks.get() <= 0;
    }

    public boolean isRespawnEnabled() {
        return areActionsEnabled() && !respawnPending.get();
    }

    public boolean isConfirmActionsEnabled() {
        return confirmDelayTicks.get() <= 0;
    }

    public void tickDelay() {
        int cur = remainingDelayTicks.get();
        if (cur > 0) {
            int next = cur - 1;
            remainingDelayTicks.set(next);
            if (next == 0) {
                syncView();
            }
        }
        int confirmCur = confirmDelayTicks.get();
        if (confirmCur > 0) {
            int nextConfirm = confirmCur - 1;
            confirmDelayTicks.set(nextConfirm);
            if (nextConfirm == 0) {
                syncConfirm();
            }
        }
    }

    public void beginQuitConfirmDelay(int ticks) {
        confirmDelayTicks.set(Math.max(0, ticks));
        syncConfirm();
    }

    public void invokeRespawn() {
        if (!isRespawnEnabled()) {
            return;
        }
        respawnPending.set(true);
        syncView();
        onRespawn.run();
    }

    public void invokeExitToTitle() {
        if (!areActionsEnabled()) {
            return;
        }
        onExitToTitleRequested.run();
    }

    public void invokeConfirmedExitToTitle() {
        if (!isConfirmActionsEnabled()) {
            return;
        }
        onExitToTitleConfirmed.run();
    }

    public void invokeRespawnFromConfirm() {
        if (!isConfirmActionsEnabled()) {
            return;
        }
        onRespawnFromConfirm.run();
    }

    public void invokeCauseLink() {
        if (onCauseLinkClick != null) {
            onCauseLinkClick.run();
        }
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void setConfirmSyncCallback(@Nullable Runnable callback) {
        this.confirmSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }

    public void syncConfirm() {
        Runnable cb = confirmSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }
}
