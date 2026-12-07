package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Reactive presentation model for the unified 4-tab {@code RealmsConfigureWorldScreen} workbench.
 */
public final class RealmsConfigureState {
    public record Strings(
        String eyebrow,
        String title,
        String backTooltip,
        String tabWorlds,
        String tabPlayers,
        String tabSettings,
        String tabSubscription,
        String activeBadge,
        String emptySlotLabel,
        String activateSlotLabel,
        String slotOptionsLabel,
        String resetSlotLabel,
        String backupsLabel,
        String switchMinigameLabel,
        String playerSearchPlaceholder,
        String invitePlayerLabel,
        String inviteCodesLabel,
        String noPlayersLabel,
        String operatorBadge,
        String onlineBadge,
        String offlineBadge,
        String toggleOpLabel,
        String removePlayerLabel,
        String realmNameLabel,
        String realmDescriptionLabel,
        String realmStateLabel,
        String openRealmLabel,
        String closeRealmLabel,
        String preferredRegionLabel,
        String changeRegionLabel,
        String renderDistanceLabel,
        String simulationDistanceLabel,
        String saveChangesLabel,
        String savedStatusLabel,
        String unsavedStatusLabel,
        String subscriptionStartLabel,
        String subscriptionDaysLeftLabel,
        String subscriptionTypeLabel,
        String extendSubscriptionLabel,
        String dangerZoneLabel,
        String deleteRealmLabel
    ) {}

    private final Strings strings;
    private final Signal<RealmsModels.ConfigureTab> activeTab = new Signal<>(RealmsModels.ConfigureTab.WORLDS);
    private final Signal<String> realmName = new Signal<>("");
    private final Signal<String> realmDescription = new Signal<>("");
    private final Signal<Boolean> realmOpen = new Signal<>(true);
    private final Signal<Boolean> realmExpired = new Signal<>(false);
    private final Signal<String> regionSummary = new Signal<>("");
    private final Signal<Integer> renderDistance = new Signal<>(12);
    private final Signal<Integer> simulationDistance = new Signal<>(10);
    private final Signal<Boolean> tierDistanceConfigurable = new Signal<>(false);
    private final Signal<Boolean> settingsDirty = new Signal<>(false);
    private final Signal<List<RealmsModels.SlotSummary>> slots = new Signal<>(List.of());
    private final Signal<List<RealmsModels.PlayerSummary>> players = new Signal<>(List.of());
    private final Signal<String> playerSearch = new Signal<>("");
    private final Signal<String> subscriptionStart = new Signal<>("-");
    private final Signal<String> subscriptionDaysLeft = new Signal<>("-");
    private final Signal<String> subscriptionType = new Signal<>("-");
    private final Signal<Boolean> canDeleteRealm = new Signal<>(false);

    private @Nullable Runnable onBack;
    private @Nullable IntConsumer onActivateSlot;
    private @Nullable IntConsumer onSlotOptions;
    private @Nullable IntConsumer onResetSlot;
    private @Nullable Runnable onOpenBackups;
    private @Nullable Runnable onSwitchMinigame;
    private @Nullable Runnable onInvitePlayer;
    private @Nullable Runnable onOpenInviteCodes;
    private @Nullable Consumer<String> onToggleOp;
    private @Nullable Consumer<String> onRemovePlayer;
    private @Nullable Runnable onToggleOpenClose;
    private @Nullable Runnable onOpenRegionSelection;
    private @Nullable Runnable onSaveSettings;
    private @Nullable Runnable onExtendSubscription;
    private @Nullable Runnable onDeleteRealm;
    private @Nullable Runnable viewSyncCallback;

    public RealmsConfigureState(Strings strings) {
        this.strings = strings;
    }

    public Strings strings() { return strings; }
    public Signal<RealmsModels.ConfigureTab> activeTab() { return activeTab; }
    public Signal<String> realmName() { return realmName; }
    public Signal<String> realmDescription() { return realmDescription; }
    public Signal<Boolean> realmOpen() { return realmOpen; }
    public Signal<Boolean> realmExpired() { return realmExpired; }
    public Signal<String> regionSummary() { return regionSummary; }
    public Signal<Integer> renderDistance() { return renderDistance; }
    public Signal<Integer> simulationDistance() { return simulationDistance; }
    public Signal<Boolean> tierDistanceConfigurable() { return tierDistanceConfigurable; }
    public Signal<Boolean> settingsDirty() { return settingsDirty; }
    public Signal<List<RealmsModels.SlotSummary>> slots() { return slots; }
    public Signal<List<RealmsModels.PlayerSummary>> players() { return players; }
    public Signal<String> playerSearch() { return playerSearch; }
    public Signal<String> subscriptionStart() { return subscriptionStart; }
    public Signal<String> subscriptionDaysLeft() { return subscriptionDaysLeft; }
    public Signal<String> subscriptionType() { return subscriptionType; }
    public Signal<Boolean> canDeleteRealm() { return canDeleteRealm; }

    public void setViewSyncCallback(@Nullable Runnable callback) { this.viewSyncCallback = callback; }
    public void setOnBack(@Nullable Runnable onBack) { this.onBack = onBack; }
    public void setOnActivateSlot(@Nullable IntConsumer cb) { this.onActivateSlot = cb; }
    public void setOnSlotOptions(@Nullable IntConsumer cb) { this.onSlotOptions = cb; }
    public void setOnResetSlot(@Nullable IntConsumer cb) { this.onResetSlot = cb; }
    public void setOnOpenBackups(@Nullable Runnable cb) { this.onOpenBackups = cb; }
    public void setOnSwitchMinigame(@Nullable Runnable cb) { this.onSwitchMinigame = cb; }
    public void setOnInvitePlayer(@Nullable Runnable cb) { this.onInvitePlayer = cb; }
    public void setOnOpenInviteCodes(@Nullable Runnable cb) { this.onOpenInviteCodes = cb; }
    public void setOnToggleOp(@Nullable Consumer<String> cb) { this.onToggleOp = cb; }
    public void setOnRemovePlayer(@Nullable Consumer<String> cb) { this.onRemovePlayer = cb; }
    public void setOnToggleOpenClose(@Nullable Runnable cb) { this.onToggleOpenClose = cb; }
    public void setOnOpenRegionSelection(@Nullable Runnable cb) { this.onOpenRegionSelection = cb; }
    public void setOnSaveSettings(@Nullable Runnable cb) { this.onSaveSettings = cb; }
    public void setOnExtendSubscription(@Nullable Runnable cb) { this.onExtendSubscription = cb; }
    public void setOnDeleteRealm(@Nullable Runnable cb) { this.onDeleteRealm = cb; }

    public void selectTab(RealmsModels.ConfigureTab tab) {
        this.activeTab.set(tab != null ? tab : RealmsModels.ConfigureTab.WORLDS);
        notifySync();
    }

    public void updateOverview(
        String name,
        String description,
        boolean open,
        boolean expired,
        String regionText,
        int renderDist,
        int simDist,
        boolean distanceEditable,
        boolean deletable
    ) {
        this.realmName.set(name != null ? name : "");
        this.realmDescription.set(description != null ? description : "");
        this.realmOpen.set(open);
        this.realmExpired.set(expired);
        this.regionSummary.set(regionText != null ? regionText : "");
        this.renderDistance.set(Math.max(4, Math.min(32, renderDist)));
        this.simulationDistance.set(Math.max(4, Math.min(32, simDist)));
        this.tierDistanceConfigurable.set(distanceEditable);
        this.canDeleteRealm.set(deletable);
        this.settingsDirty.set(false);
        notifySync();
    }

    public void updateSlots(List<RealmsModels.SlotSummary> items) {
        this.slots.set(List.copyOf(items));
        notifySync();
    }

    public void updatePlayers(List<RealmsModels.PlayerSummary> items) {
        this.players.set(List.copyOf(items));
        notifySync();
    }

    public void updateSubscription(String startDate, String daysLeftText, String typeLabel) {
        this.subscriptionStart.set(startDate != null ? startDate : "-");
        this.subscriptionDaysLeft.set(daysLeftText != null ? daysLeftText : "-");
        this.subscriptionType.set(typeLabel != null ? typeLabel : "-");
        notifySync();
    }

    public void editRealmName(String value) {
        this.realmName.set(value != null ? value : "");
        this.settingsDirty.set(true);
        notifySync();
    }

    public void editRealmDescription(String value) {
        this.realmDescription.set(value != null ? value : "");
        this.settingsDirty.set(true);
        notifySync();
    }

    public void editRenderDistance(int chunks) {
        this.renderDistance.set(Math.max(4, Math.min(32, chunks)));
        this.settingsDirty.set(true);
        notifySync();
    }

    public void editSimulationDistance(int chunks) {
        this.simulationDistance.set(Math.max(4, Math.min(32, chunks)));
        this.settingsDirty.set(true);
        notifySync();
    }

    public void updatePlayerSearch(String query) {
        this.playerSearch.set(query != null ? query : "");
        notifySync();
    }

    public List<RealmsModels.PlayerSummary> filteredPlayers() {
        String q = playerSearch.get().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return players.get();
        }
        List<RealmsModels.PlayerSummary> out = new ArrayList<>();
        for (RealmsModels.PlayerSummary p : players.get()) {
            if (p.name().toLowerCase(Locale.ROOT).contains(q)) {
                out.add(p);
            }
        }
        return out;
    }

    public void back() { if (onBack != null) onBack.run(); }
    public void activateSlot(int slotId) { if (onActivateSlot != null) onActivateSlot.accept(slotId); }
    public void openSlotOptions(int slotId) { if (onSlotOptions != null) onSlotOptions.accept(slotId); }
    public void resetSlot(int slotId) { if (onResetSlot != null) onResetSlot.accept(slotId); }
    public void openBackups() { if (onOpenBackups != null) onOpenBackups.run(); }
    public void switchMinigame() { if (onSwitchMinigame != null) onSwitchMinigame.run(); }
    public void invitePlayer() { if (onInvitePlayer != null) onInvitePlayer.run(); }
    public void openInviteCodes() { if (onOpenInviteCodes != null) onOpenInviteCodes.run(); }
    public void toggleOp(String uuid) { if (onToggleOp != null) onToggleOp.accept(uuid); }
    public void removePlayer(String uuid) { if (onRemovePlayer != null) onRemovePlayer.accept(uuid); }
    public void toggleOpenClose() { if (onToggleOpenClose != null) onToggleOpenClose.run(); }
    public void openRegionSelection() { if (onOpenRegionSelection != null) onOpenRegionSelection.run(); }
    public void saveSettings() {
        if (onSaveSettings != null) {
            onSaveSettings.run();
            this.settingsDirty.set(false);
            notifySync();
        }
    }
    public void extendSubscription() { if (onExtendSubscription != null) onExtendSubscription.run(); }
    public void deleteRealm() { if (onDeleteRealm != null) onDeleteRealm.run(); }

    private void notifySync() {
        if (viewSyncCallback != null) {
            viewSyncCallback.run();
        }
    }
}
