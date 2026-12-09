package io.github.richasy.rodel.ui.screens.social;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState.PlayerModel;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState.Strings;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState.Tab;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-page split-centered frosted workbench replacing vanilla {@code SocialInteractionsScreen},
 * providing instant All / Hidden / Blocked tabs, live search without losing focus, chat mute
 * controls, draft report badges, and Mojang abuse report launch without a redundant bottom bar.
 */
public final class SocialInteractionsView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private SocialInteractionsView() {}

    public static Box compose(SocialInteractionsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        Strings strings = state.strings();

        Box root = Ui.box()
            .id("social-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("social-backdrop");

        Badge serverBadge = Ui.badge(state.serverSummary().get())
            .id("social-server-badge")
            .tone(Badge.Tone.NEUTRAL)
            .icon(IconId.SERVER)
            .shrink(0f);
        serverBadge.visible(!state.serverSummary().get().isBlank());

        BevelButton manageBlockedBtn = Ui.button(strings.manageBlockedLabel())
            .id("social-manage-blocked-btn")
            .subtle()
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .height(32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::invokeManageBlocked);

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "social-header",
                strings.eyebrow(),
                "social-eyebrow",
                strings.title(),
                "social-title",
                serverBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f,
                manageBlockedBtn
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "social-back-anchor",
                "social-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeClose
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("social-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("social-eyebrow")
                .titleId("social-title")
                .badge(serverBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("social-back", strings.backLabel(), state::invokeClose)
                .rightAction(manageBlockedBtn)
                .build();
            floatingBackAnchor = null;
        }

        // --- Controls Bar (Tabs + Stable SearchBox) ---
        TabStrip<Tab> tabs = Ui.tabStrip(buildTabs(state), state.activeTab().get())
            .id("social-tabs")
            .flushStart(true)
            .onSelect(state::setTab);

        TextInput searchBox = TextInput.searchBox()
            .id("social-search")
            .placeholder(strings.searchPlaceholder())
            .text(state.searchQuery().get())
            .clearable(true)
            .clearOnEscape(true)
            .frosted(true)
            .height(34f)
            .width(compact ? 210f : 260f)
            .shrink(0f)
            .onChange(state::setSearchQuery);

        Box controlsRow = ultraNarrow
            ? Ui.column()
                .widthPercent(1f)
                .shrink(0f)
                .gap(10f)
                .children(tabs, searchBox.widthPercent(1f))
            : Ui.row()
                .widthPercent(1f)
                .shrink(0f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.box().grow(1f).minWidth(0f).children(tabs),
                    searchBox
                );

        InfoBar noticeBar = Ui.infoBar(InfoBar.Tone.INFO, "", "")
            .id("social-notice-bar")
            .closable(true)
            .onClose(() -> state.setStatusNotice(""));
        noticeBar.visible(false);

        Box listContainer = Ui.column()
            .id("social-list-body")
            .widthPercent(1f)
            .shrink(0f)
            .gap(14f);

        Box contentColumn = Ui.column()
            .id("social-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(14f)
            .children(controlsRow, noticeBar, listContainer);

        Runnable syncAll = () -> {
            String summary = state.serverSummary().get();
            serverBadge.text(summary);
            serverBadge.visible(!summary.isBlank());

            Tab active = state.activeTab().get();
            tabs.tabs(buildTabs(state));
            tabs.select(active);

            String notice = state.statusNotice().get();
            noticeBar.title(notice);
            noticeBar.visible(!notice.isBlank());

            List<PlayerModel> visiblePlayers = state.filteredPlayers();
            List<UiNode<?>> children = new ArrayList<>();
            if (visiblePlayers.isEmpty()) {
                String emptyDesc = resolveEmptyDesc(state, active);
                EmptyState empty = Ui.emptyState(IconId.PEOPLE, strings.emptyTitle(), emptyDesc)
                    .id("social-empty")
                    .framed(true);
                if (active == Tab.BLOCKED) {
                    empty.action(strings.manageBlockedLabel(), state::invokeManageBlocked)
                        .actionIcon(IconId.OPEN_EXTERNAL);
                }
                children.add(empty);
            } else {
                String groupTitle = switch (active) {
                    case ALL -> strings.allTabLabel() + " (" + visiblePlayers.size() + ")";
                    case HIDDEN -> strings.hiddenTabLabel() + " (" + visiblePlayers.size() + ")";
                    case BLOCKED -> strings.blockedTabLabel() + " (" + visiblePlayers.size() + ")";
                };
                SettingGroupCard card = Ui.settingGroup(groupTitle)
                    .id("social-players-card");
                for (PlayerModel player : visiblePlayers) {
                    card.row(buildPlayerRow(state, player, compact));
                }
                children.add(card);
            }
            listContainer.clearChildren();
            listContainer.children(children);
        };

        state.setViewSyncHook(syncAll);
        syncAll.run();

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("social-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box mainStage = Ui.column()
            .id("social-stage")
            .fillSize()
            .children(headerBar, scrollArea);

        if (floatingBackAnchor != null) {
            return root.children(backdrop, mainStage, floatingBackAnchor);
        }
        return root.children(backdrop, mainStage);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("social-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("social-header"),
            root.findById("social-content-column"),
            null,
            snap
        );
    }

    private static Box buildPlayerRow(SocialInteractionsState state, PlayerModel player, boolean compact) {
        Strings strings = state.strings();
        PlayerAvatarNode.StatusDot dot;
        if (player.blocked()) {
            dot = PlayerAvatarNode.StatusDot.BLOCKED;
        } else if (player.hidden()) {
            dot = PlayerAvatarNode.StatusDot.HIDDEN;
        } else if (player.online()) {
            dot = PlayerAvatarNode.StatusDot.ONLINE;
        } else {
            dot = PlayerAvatarNode.StatusDot.OFFLINE;
        }

        PlayerAvatarNode avatar = new PlayerAvatarNode(player.name(), 36f, dot);

        Box nameRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.label(player.name())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(13.5f)
                    .shrink(1f)
            );
        if (player.hasDraftReport()) {
            nameRow.add(
                Ui.badge(strings.draftReportBadge())
                    .tone(Badge.Tone.WARNING)
                    .icon(IconId.EDIT)
                    .shrink(0f)
            );
        }

        Box infoCol = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f)
            .children(nameRow);
        if (!player.statusLabel().isBlank()) {
            infoCol.add(
                Ui.label(player.statusLabel())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12f)
                    .color(t -> {
                        if (player.blocked()) {
                            return t.semantics().critical();
                        }
                        if (player.hidden()) {
                            return t.semantics().warning();
                        }
                        return player.online() ? t.semantics().success() : t.muted();
                    })
                    .widthPercent(1f)
            );
        }

        Box row = Ui.row()
            .id("social-row-" + player.id())
            .widthPercent(1f)
            .minHeight(56f)
            .shrink(0f)
            .padding(16f, 10f, 16f, 10f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(avatar, infoCol);

        if (!player.self()) {
            boolean isHidden = player.hidden();
            BevelButton hideBtn = Ui.button(compact ? "" : (isHidden ? strings.showActionLabel() : strings.hideActionLabel()))
                .id("social-toggle-hide-" + player.id())
                .subtle()
                .iconOnly(compact)
                .leadingIcon(isHidden ? IconId.EYE : IconId.EYE_OFF)
                .height(32f)
                .fontSize(12.5f)
                .horizontalPadding(compact ? 0f : 12f)
                .shrink(0f)
                .tooltip(isHidden ? strings.showActionTooltip() : strings.hideActionTooltip())
                .onClick(() -> state.invokeToggleHide(player.id()));
            if (compact) {
                hideBtn.width(32f);
            }

            BevelButton reportBtn = Ui.button(compact ? "" : strings.reportActionLabel())
                .id("social-report-" + player.id())
                .subtleCritical()
                .iconOnly(compact)
                .leadingIcon(IconId.WARNING)
                .height(32f)
                .fontSize(12.5f)
                .horizontalPadding(compact ? 0f : 12f)
                .shrink(0f)
                .enabled(player.reportEnabled())
                .tooltip(player.reportEnabled()
                    ? strings.reportActionTooltip()
                    : (player.reportDisabledTooltip() != null ? player.reportDisabledTooltip() : strings.reportActionTooltip()))
                .onClick(() -> state.invokeReportPlayer(player.id()));
            if (compact) {
                reportBtn.width(32f);
            }

            row.add(hideBtn);
            row.add(reportBtn);
        }
        return row;
    }

    private static List<TabStrip.Tab<Tab>> buildTabs(SocialInteractionsState state) {
        Strings strings = state.strings();
        int allCount = state.countForTab(Tab.ALL);
        int hiddenCount = state.countForTab(Tab.HIDDEN);
        int blockedCount = state.countForTab(Tab.BLOCKED);
        return List.of(
            TabStrip.Tab.of(Tab.ALL, strings.allTabLabel() + " (" + allCount + ")", IconId.PEOPLE),
            TabStrip.Tab.of(Tab.HIDDEN, hiddenCount > 0 ? strings.hiddenTabLabel() + " (" + hiddenCount + ")" : strings.hiddenTabLabel(), IconId.EYE_OFF),
            TabStrip.Tab.of(Tab.BLOCKED, blockedCount > 0 ? strings.blockedTabLabel() + " (" + blockedCount + ")" : strings.blockedTabLabel(), IconId.SHIELD)
        );
    }

    private static String resolveEmptyDesc(SocialInteractionsState state, Tab active) {
        Strings strings = state.strings();
        if (!state.searchQuery().get().isBlank()) {
            return strings.emptySearchDesc();
        }
        return switch (active) {
            case HIDDEN -> strings.emptyHiddenDesc();
            case BLOCKED -> strings.emptyBlockedDesc();
            case ALL -> strings.emptySearchDesc();
        };
    }
}
