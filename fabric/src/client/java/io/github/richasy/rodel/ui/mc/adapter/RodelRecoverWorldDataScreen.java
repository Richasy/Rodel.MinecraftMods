package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataState;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataState.DiagnosticFile;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataState.FileHealth;
import io.github.richasy.rodel.ui.screens.system.RecoverWorldDataView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.RecoverWorldDataScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.jspecify.annotations.Nullable;

import java.io.FileNotFoundException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;

/**
 * Architectural world-data recovery screen replacing vanilla {@link RecoverWorldDataScreen},
 * keeping exact diagnostic checks and backup-before-restore behavior via the wrapped vanilla logic.
 */
public final class RodelRecoverWorldDataScreen extends RodelBackdropScreen {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault());

    private final RecoverWorldDataScreen vanilla;
    private final @Nullable Screen previousScreen;
    private @Nullable RecoverWorldDataState state;
    private boolean shortcutsRegistered;

    private RodelRecoverWorldDataScreen(RecoverWorldDataScreen vanilla, @Nullable Screen previousScreen) {
        super(vanilla.getTitle());
        this.vanilla = vanilla;
        this.previousScreen = previousScreen;
    }

    public static RodelRecoverWorldDataScreen fromVanilla(
        RecoverWorldDataScreen vanilla,
        @Nullable Screen previousScreen
    ) {
        return new RodelRecoverWorldDataScreen(vanilla, previousScreen);
    }

    public @Nullable RecoverWorldDataState state() {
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
        return RecoverWorldDataView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RecoverWorldDataView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RecoverWorldDataView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(previousScreen)
        );
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(previousScreen, "recover-world-backdrop");
        vanilla.callback.accept(false);
    }

    private RecoverWorldDataState buildState() {
        LevelStorageSource.LevelStorageAccess access = vanilla.storageAccess;
        Exception primaryIssue = vanilla.collectIssue(access, false);
        Exception fallbackIssue = vanilla.collectIssue(access, true);
        boolean canRestore = primaryIssue != null && fallbackIssue == null;

        DiagnosticFile primaryDiag = buildDiagnostic("primary", "level.dat", access, false, primaryIssue);
        DiagnosticFile fallbackDiag = buildDiagnostic("fallback", "level.dat_old", access, true, fallbackIssue);

        return new RecoverWorldDataState(
            Component.translatable("rodel_ui.recover_world.eyebrow").getString(),
            cleanCaption(vanilla.getTitle().getString()),
            cleanCaption(vanilla.message != null ? vanilla.message.getString() : ""),
            List.of(primaryDiag, fallbackDiag),
            Component.translatable("recover_world.bug_tracker").getString(),
            Component.translatable("recover_world.restore").getString(),
            Component.translatable("recover_world.no_fallback").getString(),
            CommonComponents.GUI_BACK.getString(),
            canRestore,
            () -> {
                playClickSound();
                ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.SNAPSHOT_BUGS_FEEDBACK, true);
            },
            () -> {
                playClickSound();
                Minecraft mc = this.minecraft;
                if (mc != null) {
                    vanilla.attemptRestore(mc);
                }
            },
            this::onClose
        );
    }

    private static DiagnosticFile buildDiagnostic(
        String id,
        String fileName,
        LevelStorageSource.LevelStorageAccess access,
        boolean fallback,
        @Nullable Exception issue
    ) {
        Instant modTime = access.getFileModificationTime(fallback);
        String formattedTime = modTime != null
            ? DATE_FORMAT.format(modTime)
            : Component.translatable("recover_world.state_entry.unknown").getString();
        String timeLabel = stripTrailingColon(Component.translatable("recover_world.state_entry", formattedTime).getString());

        if (issue == null) {
            return new DiagnosticFile(
                id,
                fileName,
                timeLabel,
                Component.translatable("recover_world.issue.none").getString(),
                FileHealth.OK,
                null
            );
        }
        if (issue instanceof FileNotFoundException) {
            return new DiagnosticFile(
                id,
                fileName,
                timeLabel,
                Component.translatable("recover_world.issue.missing_file").getString(),
                FileHealth.MISSING,
                null
            );
        }
        String msg = issue.getMessage();
        return new DiagnosticFile(
            id,
            fileName,
            timeLabel,
            issue.getClass().getSimpleName(),
            FileHealth.CORRUPTED,
            msg != null && !msg.isBlank() ? msg : issue.toString()
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static String stripTrailingColon(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.strip();
        while (trimmed.endsWith(":") || trimmed.endsWith("\uFF1A")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).stripTrailing();
        }
        return trimmed;
    }
}
