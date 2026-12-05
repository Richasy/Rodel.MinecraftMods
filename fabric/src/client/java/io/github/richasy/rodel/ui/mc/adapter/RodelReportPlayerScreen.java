package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.reporting.ReportPlayerState;
import io.github.richasy.rodel.ui.screens.reporting.ReportPlayerView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.reporting.ChatReportScreen;
import net.minecraft.client.gui.screens.reporting.NameReportScreen;
import net.minecraft.client.gui.screens.reporting.ReportPlayerScreen;
import net.minecraft.client.gui.screens.reporting.SkinReportScreen;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Architectural player-report type picker replacing vanilla {@link ReportPlayerScreen}.
 */
public final class RodelReportPlayerScreen extends RodelBackdropScreen {
    private final @Nullable Screen lastScreen;
    private final ReportingContext context;
    private final PlayerEntry player;
    private final boolean chatDisabledOrBlocked;
    private @Nullable ReportPlayerState state;
    private boolean shortcutsRegistered;

    private RodelReportPlayerScreen(
        @Nullable Screen lastScreen,
        ReportingContext context,
        PlayerEntry player,
        boolean chatDisabledOrBlocked
    ) {
        super(Component.translatable("gui.abuseReport.title"));
        this.lastScreen = lastScreen;
        this.context = context;
        this.player = player;
        this.chatDisabledOrBlocked = chatDisabledOrBlocked;
    }

    public static RodelReportPlayerScreen fromVanilla(ReportPlayerScreen vanilla) {
        return new RodelReportPlayerScreen(
            vanilla.lastScreen,
            vanilla.context,
            vanilla.player,
            vanilla.chatDisabledOrBlocked
        );
    }

    public @Nullable ReportPlayerState state() {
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
        return ReportPlayerView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ReportPlayerView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ReportPlayerView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(lastScreen)
        );
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(lastScreen, "report-player-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    private ReportPlayerState buildState() {
        boolean chatEnabled = true;
        String chatDisabledReason = null;
        if (chatDisabledOrBlocked) {
            chatEnabled = false;
            chatDisabledReason = Component.translatable("gui.socialInteractions.tooltip.report.chat_disabled_or_blocked").getString();
        } else if (!player.isChatReportable()) {
            chatEnabled = false;
            chatDisabledReason = Component.translatable("gui.socialInteractions.tooltip.report.not_reportable").getString();
        } else if (!player.hasRecentMessages()) {
            chatEnabled = false;
            chatDisabledReason = Component.translatable(
                "gui.socialInteractions.tooltip.report.no_messages",
                player.getPlayerName()
            ).getString();
        }

        return new ReportPlayerState(
            Component.translatable("rodel_ui.report.eyebrow").getString(),
            cleanCaption(Component.translatable("gui.abuseReport.title").getString()),
            cleanCaption(Component.translatable("gui.abuseReport.message").getString()),
            player.getPlayerName(),
            Component.translatable("rodel_ui.report.target_subtitle").getString(),
            Component.translatable("gui.abuseReport.type.chat").getString(),
            Component.translatable("rodel_ui.report.type.chat_desc").getString(),
            chatEnabled,
            chatDisabledReason,
            Component.translatable("gui.abuseReport.type.skin").getString(),
            Component.translatable("rodel_ui.report.type.skin_desc").getString(),
            Component.translatable("gui.abuseReport.type.name").getString(),
            Component.translatable("rodel_ui.report.type.name_desc").getString(),
            CommonComponents.GUI_CANCEL.getString(),
            () -> {
                playClickSound();
                if (minecraft != null) {
                    minecraft.gui.setScreen(new ChatReportScreen(lastScreen, context, player.getPlayerId()));
                }
            },
            () -> {
                playClickSound();
                if (minecraft != null) {
                    minecraft.gui.setScreen(
                        new SkinReportScreen(lastScreen, context, player.getPlayerId(), player.getSkinGetter())
                    );
                }
            },
            () -> {
                playClickSound();
                if (minecraft != null) {
                    minecraft.gui.setScreen(
                        new NameReportScreen(lastScreen, context, player.getPlayerId(), player.getPlayerName())
                    );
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
