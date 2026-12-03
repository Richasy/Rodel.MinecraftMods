package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.Blaze3D;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.screens.system.DisconnectedState;
import io.github.richasy.rodel.ui.screens.system.DisconnectedView;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.net.URI;
import java.nio.file.Path;

/**
 * Unified architectural server disconnection screen projecting {@link DisconnectionDetails}
 * (reason, optional report directory button, optional bug report link button, and clipboard copy)
 * while matching vanilla {@code DisconnectedScreen} navigation rules.
 */
public final class RodelDisconnectedScreen extends RodelScreen {
    private static final Component TO_SERVER_LIST = Component.translatable("gui.toMenu");
    private static final Component TO_TITLE = Component.translatable("gui.toTitle");
    private static final Component REPORT_TO_SERVER_TITLE = Component.translatable("gui.report_to_server");
    private static final Component OPEN_REPORT_DIR_TITLE = Component.translatable("gui.open_report_dir");

    private final Screen parentScreen;
    private final DisconnectionDetails details;
    private final Component buttonText;

    private DisconnectedState state;
    private boolean playedEntrance;

    public RodelDisconnectedScreen(Screen parent, Component title, Component reason) {
        this(parent, title, new DisconnectionDetails(reason), TO_SERVER_LIST);
    }

    public RodelDisconnectedScreen(Screen parent, Component title, DisconnectionDetails details) {
        this(parent, title, details, TO_SERVER_LIST);
    }

    public RodelDisconnectedScreen(
        Screen parent,
        Component title,
        DisconnectionDetails details,
        Component buttonText
    ) {
        super(title, parent);
        this.parentScreen = parent;
        this.details = details != null ? details : new DisconnectionDetails(CommonComponents.EMPTY);
        this.buttonText = buttonText != null ? buttonText : TO_SERVER_LIST;
    }

    public DisconnectedState state() {
        return state;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return CommonComponents.joinForNarration(getTitle(), details.reason());
    }

    @Override
    protected void init() {
        state = buildState();
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return DisconnectedView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!playedEntrance) {
            DisconnectedView.playEntrance(root, uiRoot().motion(), RodelScreenHost.isHighContrast(minecraft));
            playedEntrance = true;
        }
    }

    private DisconnectedState buildState() {
        boolean canReturnToParent = minecraft != null && minecraft.allowsMultiplayer() && parentScreen != null;
        String backLabel = (canReturnToParent ? buttonText : TO_TITLE).getString();

        Runnable onBack = () -> {
            playClickSound();
            if (minecraft == null) {
                return;
            }
            if (canReturnToParent) {
                minecraft.gui.setScreen(parentScreen);
            } else {
                minecraft.gui.setScreen(new TitleScreen());
            }
        };

        URI bugUri = details.bugReportLink().orElse(null);
        Runnable onReportLink = bugUri != null
            ? () -> {
                playClickSound();
                ConfirmLinkScreen.confirmLinkNow(this, bugUri, false);
            }
            : null;

        Path reportPath = details.report().orElse(null);
        Runnable onOpenReportDir = reportPath != null
            ? () -> {
                playClickSound();
                Path dir = reportPath.getParent();
                if (dir != null) {
                    Blaze3D.openPath(dir);
                }
            }
            : null;

        return new DisconnectedState(
            Component.translatable("rodel_ui.disconnected.eyebrow").getString(),
            getTitle().getString(),
            details.reason().getString(),
            backLabel,
            Component.translatable("rodel_ui.disconnected.copy_error").getString(),
            Component.translatable("rodel_ui.disconnected.copied").getString(),
            bugUri != null ? REPORT_TO_SERVER_TITLE.getString() : null,
            reportPath != null ? OPEN_REPORT_DIR_TITLE.getString() : null,
            onBack,
            onReportLink,
            onOpenReportDir,
            null
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
