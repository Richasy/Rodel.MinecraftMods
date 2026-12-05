package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.reporting.ReportReasonState;
import io.github.richasy.rodel.ui.screens.reporting.ReportReasonState.ReasonOption;
import io.github.richasy.rodel.ui.screens.reporting.ReportReasonView;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.reporting.ReportReasonSelectionScreen;
import net.minecraft.client.multiplayer.chat.report.ReportReason;
import net.minecraft.client.multiplayer.chat.report.ReportType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Architectural report-category picker replacing vanilla {@link ReportReasonSelectionScreen},
 * filtering incompatible categories via {@link ReportReason#getIncompatibleCategories(ReportType)}.
 */
public final class RodelReportReasonScreen extends RodelBackdropScreen {
    private final @Nullable Screen lastScreen;
    private final @Nullable ReportReason initialReason;
    private final ReportType reportType;
    private final Consumer<ReportReason> onSelectedReason;
    private @Nullable ReportReasonState state;
    private boolean shortcutsRegistered;

    private RodelReportReasonScreen(
        @Nullable Screen lastScreen,
        @Nullable ReportReason initialReason,
        ReportType reportType,
        Consumer<ReportReason> onSelectedReason
    ) {
        super(Component.translatable("gui.abuseReport.reason.title"));
        this.lastScreen = lastScreen;
        this.initialReason = initialReason;
        this.reportType = reportType;
        this.onSelectedReason = onSelectedReason != null ? onSelectedReason : ignored -> {};
    }

    public static RodelReportReasonScreen fromVanilla(ReportReasonSelectionScreen vanilla) {
        return new RodelReportReasonScreen(
            vanilla.lastScreen,
            vanilla.currentlySelectedReason,
            vanilla.reportType,
            vanilla.onSelectedReason
        );
    }

    public @Nullable ReportReasonState state() {
        return state;
    }

    @Override
    protected void init() {
        if (state == null) {
            state = buildState();
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return ReportReasonView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ReportReasonView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ReportReasonView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(lastScreen)
        );
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(lastScreen, "report-reason-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    private ReportReasonState buildState() {
        List<ReportReason> incompatible = ReportReason.getIncompatibleCategories(reportType);
        List<ReasonOption> options = new ArrayList<>();
        for (ReportReason reason : ReportReason.values()) {
            if (!incompatible.contains(reason)) {
                options.add(new ReasonOption(
                    reason.name(),
                    reason.title().getString(),
                    reason.description().getString()
                ));
            }
        }
        String initialId = initialReason != null ? initialReason.name() : null;
        return new ReportReasonState(
            Component.translatable("rodel_ui.report.eyebrow").getString(),
            cleanCaption(Component.translatable("gui.abuseReport.reason.title").getString()),
            Component.translatable("gui.abuseReport.reason.description").getString(),
            Component.translatable("gui.abuseReport.read_info").getString(),
            CommonComponents.GUI_CANCEL.getString(),
            CommonComponents.GUI_DONE.getString(),
            options,
            initialId,
            () -> {
                playClickSound();
                ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.REPORTING_HELP);
            },
            selectedId -> {
                playClickSound();
                try {
                    ReportReason chosen = ReportReason.valueOf(selectedId);
                    onSelectedReason.accept(chosen);
                } catch (IllegalArgumentException ignored) {
                    // Ignore unknown reason id.
                }
                handoffFullscreenBlurReturn(lastScreen, "report-reason-backdrop");
                if (minecraft != null) {
                    minecraft.gui.setScreen(lastScreen);
                }
            },
            this::onClose
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
