package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerState;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerState.ReportKind;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericWaitingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.reporting.AbstractReportScreen;
import net.minecraft.client.gui.screens.reporting.ChatSelectionScreen;
import net.minecraft.client.gui.screens.reporting.ReportReasonSelectionScreen;
import net.minecraft.client.multiplayer.chat.report.ChatReport;
import net.minecraft.client.multiplayer.chat.report.NameReport;
import net.minecraft.client.multiplayer.chat.report.Report;
import net.minecraft.client.multiplayer.chat.report.ReportReason;
import net.minecraft.client.multiplayer.chat.report.ReportType;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.multiplayer.chat.report.SkinReport;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ThrowingComponent;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;

/**
 * Unified architectural abuse-report composer replacing vanilla {@code ChatReportScreen},
 * {@code SkinReportScreen}, and {@code NameReportScreen}, preserving full Mojang draft saving,
 * live 3D skin preview registration, chat/reason sub-screen round-trips, and async submission.
 */
public final class RodelAbuseReportScreen extends RodelBackdropScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private final @Nullable Screen lastScreen;
    private final ReportingContext reportingContext;
    private final Report.Builder<?> reportBuilder;
    private final ReportKind kind;
    private final @Nullable String skinPreviewKey;

    private @Nullable AbuseReportComposerState state;
    private boolean boundShortcuts;
    private boolean discardDraftOnRemove;

    private RodelAbuseReportScreen(
        Component title,
        @Nullable Screen lastScreen,
        ReportingContext reportingContext,
        Report.Builder<?> reportBuilder,
        ReportKind kind
    ) {
        super(title);
        this.lastScreen = lastScreen;
        this.reportingContext = reportingContext;
        this.reportBuilder = reportBuilder;
        this.kind = kind;
        this.skinPreviewKey = kind == ReportKind.SKIN
            ? "skin-report-" + UUID.randomUUID()
            : null;
    }

    public static RodelAbuseReportScreen fromVanilla(AbstractReportScreen<?> vanilla) {
        Report.Builder<?> builder = vanilla.reportBuilder;
        ReportKind kind;
        if (builder instanceof ChatReport.Builder) {
            kind = ReportKind.CHAT;
        } else if (builder instanceof SkinReport.Builder) {
            kind = ReportKind.SKIN;
        } else {
            kind = ReportKind.NAME;
        }
        return new RodelAbuseReportScreen(
            vanilla.getTitle(),
            vanilla.lastScreen,
            vanilla.reportingContext,
            builder,
            kind
        );
    }

    public @Nullable AbuseReportComposerState state() {
        return state;
    }

    @Override
    protected void init() {
        if (skinPreviewKey != null && reportBuilder instanceof SkinReport.Builder skinBuilder) {
            TitleEffectsRegistrar.registerSkinPreview(skinPreviewKey, skinBuilder.report().getSkinGetter());
        }
        if (state == null) {
            state = buildState();
        }
        syncReportState();
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        syncReportState();
        return AbuseReportComposerView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!boundShortcuts && state != null) {
            boundShortcuts = true;
            AbuseReportComposerView.bindOverlayAndShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        AbuseReportComposerView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(lastScreen)
        );
    }

    @Override
    public void onClose() {
        if (state != null) {
            state.requestClose();
        } else {
            closeWithoutDiscardPrompt();
        }
    }

    @Override
    public void removed() {
        if (skinPreviewKey != null) {
            TitleEffectsRegistrar.unregisterSkinPreview(skinPreviewKey);
        }
        if (!discardDraftOnRemove && reportBuilder.hasContent()) {
            reportingContext.setReportDraft(reportBuilder.report().copy());
        }
        super.removed();
    }

    private AbuseReportComposerState buildState() {
        String reportedBanner = null;
        if (reportBuilder instanceof NameReport.Builder nameBuilder) {
            String reportedName = nameBuilder.report().getReportedName();
            reportedBanner = Component.translatable("gui.abuseReport.name.reporting", reportedName).getString();
        }

        String commentLabel = kind == ReportKind.NAME
            ? Component.translatable("gui.abuseReport.name.comment_box_label").getString()
            : Component.translatable("gui.abuseReport.more_comments").getString();

        AbuseReportComposerState.Strings strings = new AbuseReportComposerState.Strings(
            Component.translatable("rodel_ui.report.eyebrow").getString(),
            cleanCaption(getTitle().getString()),
            Component.translatable("gui.chatReport.select_chat").getString(),
            Component.translatable("gui.abuseReport.observed_what").getString(),
            Component.translatable("gui.abuseReport.select_reason").getString(),
            commentLabel,
            Component.translatable("gui.abuseReport.describe").getString(),
            Component.translatable("gui.abuseReport.attestation").getString(),
            Component.translatable("rodel_ui.report.skin_drag_hint").getString(),
            CommonComponents.GUI_BACK.getString(),
            Component.translatable("gui.abuseReport.send").getString(),
            Component.translatable("gui.abuseReport.discard.title").getString(),
            Component.translatable("gui.abuseReport.discard.content").getString(),
            Component.translatable("gui.abuseReport.discard.return").getString(),
            Component.translatable("gui.abuseReport.discard.draft").getString(),
            Component.translatable("gui.abuseReport.discard.discard").getString()
        );

        int maxComments = reportingContext.sender().reportLimits().maxOpinionCommentsLength();
        return new AbuseReportComposerState(
            kind,
            strings,
            reportedBanner,
            skinPreviewKey,
            maxComments,
            reportBuilder.comments(),
            reportBuilder.attested(),
            this::openChatSelection,
            this::openReasonSelection,
            text -> {
                reportBuilder.setComments(text);
                syncReportState();
            },
            checked -> {
                reportBuilder.setAttested(checked);
                syncReportState();
            },
            this::sendReport,
            this::saveDraftAndClose,
            this::discardDraftAndClose,
            this::closeWithoutDiscardPrompt
        );
    }

    private void syncReportState() {
        if (state == null) {
            return;
        }
        String chatSummary = "";
        if (reportBuilder instanceof ChatReport.Builder chatBuilder) {
            int count = chatBuilder.reportedMessages().size();
            if (count > 0) {
                chatSummary = Component.translatable("gui.chatReport.selected_chat", count).getString();
            }
        }
        ReportReason reason = reportBuilder.reason();
        String reasonTitle = reason != null ? reason.title().getString() : "";
        Report.CannotBuildReason blocker = reportBuilder.checkBuildable();
        boolean buildable = blocker == null && reportBuilder.attested();
        String blockerText = blocker != null
            ? blocker.message().getString()
            : (!reportBuilder.attested() ? Component.translatable("gui.abuseReport.send.not_attested").getString() : "");
        state.updateComputedState(
            chatSummary,
            reasonTitle,
            buildable,
            blockerText,
            reportBuilder.hasContent()
        );
    }

    private void openChatSelection() {
        playClickSound();
        if (minecraft != null && reportBuilder instanceof ChatReport.Builder chatBuilder) {
            minecraft.gui.setScreen(new ChatSelectionScreen(
                this,
                reportingContext,
                chatBuilder,
                updated -> syncReportState()
            ));
        }
    }

    private void openReasonSelection() {
        playClickSound();
        if (minecraft == null) {
            return;
        }
        ReportType reportType = switch (kind) {
            case CHAT -> ReportType.CHAT;
            case SKIN -> ReportType.SKIN;
            case NAME -> ReportType.USERNAME;
        };
        minecraft.gui.setScreen(new ReportReasonSelectionScreen(
            this,
            reportBuilder.reason(),
            reportType,
            selected -> {
                reportBuilder.setReason(selected);
                syncReportState();
            }
        ));
    }

    private void sendReport() {
        playClickSound();
        Minecraft mc = this.minecraft;
        if (mc == null) {
            return;
        }
        reportBuilder.build(reportingContext).ifLeft(result -> {
            CompletableFuture<?> future = reportingContext.sender().send(
                result.id(),
                result.reportType(),
                result.report()
            );
            mc.gui.setScreen(GenericWaitingScreen.createWaiting(
                Component.translatable("gui.abuseReport.sending.title").withStyle(ChatFormatting.BOLD),
                CommonComponents.GUI_CANCEL,
                () -> {
                    mc.gui.setScreen(this);
                    future.cancel(true);
                }
            ));
            future.handleAsync((ok, error) -> {
                if (error == null) {
                    discardDraftOnRemove = true;
                    reportingContext.setReportDraft(null);
                    mc.gui.setScreen(GenericWaitingScreen.createCompleted(
                        Component.translatable("gui.abuseReport.sent.title").withStyle(ChatFormatting.BOLD),
                        Component.translatable("gui.abuseReport.report_sent_msg"),
                        CommonComponents.GUI_DONE,
                        () -> mc.gui.setScreen(null)
                    ));
                } else if (!(error instanceof CancellationException)) {
                    LOGGER.error("Encountered error while sending abuse report", error);
                    Throwable cause = error.getCause();
                    Component errComp = cause instanceof ThrowingComponent tc
                        ? tc.getComponent()
                        : Component.translatable("gui.abuseReport.send.generic_error");
                    displayReportSendError(mc, errComp);
                }
                return null;
            }, mc);
        }).ifRight(reason -> displayReportSendError(mc, reason.message()));
    }

    private void displayReportSendError(Minecraft mc, Component message) {
        mc.gui.setScreen(GenericWaitingScreen.createCompleted(
            Component.translatable("gui.abuseReport.error.title").withStyle(ChatFormatting.BOLD),
            message.copy().withStyle(ChatFormatting.RED),
            CommonComponents.GUI_BACK,
            () -> mc.gui.setScreen(this)
        ));
    }

    private void saveDraftAndClose() {
        playClickSound();
        discardDraftOnRemove = false;
        if (reportBuilder.hasContent()) {
            reportingContext.setReportDraft(reportBuilder.report().copy());
        }
        closeWithoutDiscardPrompt();
    }

    private void discardDraftAndClose() {
        playClickSound();
        discardDraftOnRemove = true;
        reportingContext.setReportDraft(null);
        closeWithoutDiscardPrompt();
    }

    private void closeWithoutDiscardPrompt() {
        handoffFullscreenBlurReturn(lastScreen, "report-composer-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
