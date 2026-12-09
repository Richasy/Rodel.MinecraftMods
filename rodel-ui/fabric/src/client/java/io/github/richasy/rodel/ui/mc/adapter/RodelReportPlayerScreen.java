package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.reporting.ReportPlayerState;
import io.github.richasy.rodel.ui.screens.reporting.ReportPlayerView;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.reporting.ReportPlayerScreen;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Architectural player-report type picker replacing vanilla {@link ReportPlayerScreen}.
 */
public final class RodelReportPlayerScreen extends RodelBackdropScreen {
    private final @Nullable Screen lastScreen;
    private final String playerName;
    private final Button chatButton;
    private final Button skinButton;
    private final Button nameButton;
    private @Nullable ReportPlayerState state;
    private boolean shortcutsRegistered;

    private RodelReportPlayerScreen(
        @Nullable Screen lastScreen,
        String playerName,
        Button chatButton,
        Button skinButton,
        Button nameButton
    ) {
        super(Component.translatable("gui.abuseReport.title"));
        this.lastScreen = lastScreen;
        this.playerName = playerName != null ? playerName : "";
        this.chatButton = chatButton;
        this.skinButton = skinButton;
        this.nameButton = nameButton;
    }

    public static RodelReportPlayerScreen fromVanilla(ReportPlayerScreen vanilla) {
        return new RodelReportPlayerScreen(
            vanilla.lastScreen,
            "",
            vanilla.chatButton,
            vanilla.skinButton,
            vanilla.nameButton
        );
    }

    public static RodelReportPlayerScreen forPlayer(
        @Nullable Screen lastScreen,
        ReportingContext context,
        UUID playerId,
        String playerName,
        Supplier<PlayerSkin> skinGetter,
        boolean skinReportable,
        boolean chatDisabledOrBlocked,
        boolean chatReportable,
        boolean hasRecentMessages
    ) {
        ReportPlayerScreen delegate = new ReportPlayerScreen(
            lastScreen,
            context,
            playerId,
            playerName,
            skinGetter,
            skinReportable,
            chatDisabledOrBlocked,
            chatReportable,
            hasRecentMessages
        );
        return new RodelReportPlayerScreen(
            lastScreen,
            playerName,
            delegate.chatButton,
            delegate.skinButton,
            delegate.nameButton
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
        boolean chatEnabled = chatButton.active;
        String chatDisabledReason = chatEnabled
            ? null
            : OptionInstanceAdapter.extractTooltipText(chatButton.tooltip != null ? chatButton.tooltip.get() : null);
        String targetLabel = !playerName.isBlank()
            ? playerName
            : cleanCaption(Component.translatable("gui.abuseReport.title").getString());

        return new ReportPlayerState(
            Component.translatable("rodel_ui.report.eyebrow").getString(),
            cleanCaption(Component.translatable("gui.abuseReport.title").getString()),
            cleanCaption(Component.translatable("gui.abuseReport.message").getString()),
            targetLabel,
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
                if (chatButton.active && chatButton.onPress != null) {
                    chatButton.onPress.onPress(chatButton);
                }
            },
            () -> {
                playClickSound();
                if (skinButton.active && skinButton.onPress != null) {
                    skinButton.onPress.onPress(skinButton);
                }
            },
            () -> {
                playClickSound();
                if (nameButton.active && nameButton.onPress != null) {
                    nameButton.onPress.onPress(nameButton);
                }
            },
            this::onClose
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }
}
