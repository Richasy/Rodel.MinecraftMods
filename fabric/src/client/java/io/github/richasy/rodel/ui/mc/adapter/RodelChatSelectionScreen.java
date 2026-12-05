package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.DividerEntry;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.Entry;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionState.MessageEntry;
import io.github.richasy.rodel.ui.screens.reporting.ChatSelectionView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.reporting.ChatSelectionLogFiller;
import net.minecraft.client.gui.screens.reporting.ChatSelectionScreen;
import net.minecraft.client.multiplayer.chat.LoggedChatMessage;
import net.minecraft.client.multiplayer.chat.report.ChatReport;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Full-page architectural chat-evidence picker replacing vanilla {@link ChatSelectionScreen},
 * reading real signed chat transcripts via {@link ChatSelectionLogFiller}.
 */
public final class RodelChatSelectionScreen extends RodelBackdropScreen {
    private static final int PAGE_SIZE = 50;

    private final @Nullable Screen lastScreen;
    private final ReportingContext reportingContext;
    private final ChatReport.Builder report;
    private final Consumer<ChatReport.Builder> onSelected;
    private final ChatSelectionLogFiller logFiller;
    private final List<RawItem> loadedNewestFirst = new ArrayList<>();

    private @Nullable ChatSelectionState state;
    private boolean shortcutsRegistered;
    private boolean hasMoreHistory = true;
    private int dividerSeq;

    private sealed interface RawItem permits RawMessage, RawDivider {}

    private record RawMessage(int chatId, LoggedChatMessage.Player playerMessage, boolean reportable) implements RawItem {}

    private record RawDivider(String id, String text) implements RawItem {}

    private RodelChatSelectionScreen(
        @Nullable Screen lastScreen,
        ReportingContext reportingContext,
        ChatReport.Builder report,
        Consumer<ChatReport.Builder> onSelected
    ) {
        super(Component.translatable("gui.chatSelection.title"));
        this.lastScreen = lastScreen;
        this.reportingContext = reportingContext;
        this.report = report;
        this.onSelected = onSelected != null ? onSelected : ignored -> {};
        this.logFiller = new ChatSelectionLogFiller(
            reportingContext,
            msg -> msg.canReport(report.reportedProfileId())
        );
    }

    public static RodelChatSelectionScreen fromVanilla(ChatSelectionScreen vanilla) {
        return new RodelChatSelectionScreen(
            vanilla.lastScreen,
            vanilla.reportingContext,
            vanilla.report,
            vanilla.onSelected
        );
    }

    public @Nullable ChatSelectionState state() {
        return state;
    }

    @Override
    protected void init() {
        if (state == null) {
            state = buildState();
            loadMorePage();
        }
        syncView();
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
            loadMorePage();
        }
        syncView();
        return ChatSelectionView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ChatSelectionView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ChatSelectionView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(lastScreen)
        );
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(lastScreen, "chat-selection-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    private ChatSelectionState buildState() {
        ChatSelectionState.Strings strings = new ChatSelectionState.Strings(
            Component.translatable("rodel_ui.report.eyebrow").getString(),
            cleanCaption(Component.translatable("gui.chatSelection.title").getString()),
            Component.translatable("gui.chatSelection.context").getString(),
            Component.translatable("rodel_ui.report.chat.load_more").getString(),
            Component.translatable("rodel_ui.report.chat.empty_title").getString(),
            Component.translatable("rodel_ui.report.chat.empty_desc").getString(),
            Component.translatable("rodel_ui.report.chat.context_tag").getString(),
            CommonComponents.GUI_DONE.getString(),
            CommonComponents.GUI_BACK.getString()
        );
        return new ChatSelectionState(
            strings,
            chatId -> {
                playClickSound();
                report.toggleReported(chatId);
                syncView();
            },
            () -> {
                playClickSound();
                loadMorePage();
                syncView();
            },
            () -> {
                playClickSound();
                onSelected.accept(report);
                handoffFullscreenBlurReturn(lastScreen, "chat-selection-backdrop");
                if (minecraft != null) {
                    minecraft.gui.setScreen(lastScreen);
                }
            },
            this::onClose
        );
    }

    private void loadMorePage() {
        int before = loadedNewestFirst.size();
        logFiller.fillNextPage(PAGE_SIZE, new ChatSelectionLogFiller.Output() {
            @Override
            public void acceptMessage(int chatId, LoggedChatMessage.Player playerMessage) {
                boolean reportable = playerMessage.canReport(report.reportedProfileId());
                loadedNewestFirst.add(new RawMessage(chatId, playerMessage, reportable));
            }

            @Override
            public void acceptDivider(Component text) {
                loadedNewestFirst.add(new RawDivider("div-" + (dividerSeq++), text.getString()));
            }
        });
        int added = loadedNewestFirst.size() - before;
        hasMoreHistory = added >= PAGE_SIZE;
    }

    private void syncView() {
        if (state == null) {
            return;
        }
        List<Entry> chronological = new ArrayList<>(loadedNewestFirst.size());
        for (int i = loadedNewestFirst.size() - 1; i >= 0; i--) {
            RawItem raw = loadedNewestFirst.get(i);
            if (raw instanceof RawDivider div) {
                chronological.add(new DividerEntry(div.id(), div.text()));
            } else if (raw instanceof RawMessage msg) {
                LoggedChatMessage.Player pm = msg.playerMessage();
                String sender = pm.profile().name();
                String heading = pm.toHeadingComponent().getString();
                String content = pm.toContentComponent().getString();
                var tag = pm.trustLevel().createTag(pm.message());
                String tagLabel = tag != null && tag.text() != null ? tag.text().getString() : null;
                chronological.add(new MessageEntry(
                    msg.chatId(),
                    sender,
                    heading,
                    content,
                    msg.reportable(),
                    report.isReported(msg.chatId()),
                    tagLabel
                ));
            }
        }
        int selectedCount = report.reportedMessages().size();
        int maxCount = reportingContext.sender().reportLimits().maxReportedMessageCount();
        String badgeText = Component.translatable("gui.chatSelection.selected", selectedCount, maxCount).getString();
        state.updateEntries(chronological, badgeText, selectedCount > 0, hasMoreHistory);
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
