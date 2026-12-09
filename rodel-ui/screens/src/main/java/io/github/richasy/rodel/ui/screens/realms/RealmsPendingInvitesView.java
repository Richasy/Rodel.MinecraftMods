package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.social.PlayerAvatarNode;

import java.util.List;

/**
 * Centered architectural sheet for {@code RealmsPendingInvitesScreen}.
 */
public final class RealmsPendingInvitesView {
    private static final float CONTENT_MAX_WIDTH = 760f;

    private RealmsPendingInvitesView() {}

    public static Box compose(RealmsPendingInvitesState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box()
            .id("realms-invites-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("realms-invites-backdrop");

        Badge countBadge = Ui.badge("0", Badge.Tone.ACCENT).id("realms-invites-badge");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-invites-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .badge(countBadge)
            .backButton("realms-invites-back", state.backTooltip(), state::back)
            .build();

        Box listContainer = Ui.column()
            .id("realms-invites-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 16f, 16f, 16f)
            .gap(10f);

        ScrollArea scroll = Ui.scrollArea()
            .id("realms-invites-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(listContainer);

        FrostedOrnamentSlab card = RealmsChrome.frostedPane()
            .id("realms-invites-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(scroll);

        Runnable sync = () -> {
            listContainer.clearChildren();
            List<RealmsModels.PendingInviteItem> items = state.invites().get();
            countBadge.text(String.valueOf(items.size()));
            countBadge.tone(items.isEmpty() ? Badge.Tone.NEUTRAL : Badge.Tone.ACCENT);

            if (state.loading().get() && items.isEmpty()) {
                listContainer.add(
                    Ui.column()
                        .widthPercent(1f)
                        .padding(16f, 28f, 16f, 28f)
                        .gap(10f)
                        .alignItems(FlexAlign.CENTER)
                        .children(
                            Ui.label(state.loadingLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f).muted(),
                            Ui.indeterminateProgressBar().width(180f).barHeight(4f)
                        )
                );
                return;
            }

            if (items.isEmpty()) {
                listContainer.add(
                    Ui.emptyState(IconId.PEOPLE, state.emptyTitle(), state.emptyDescription()).framed(false)
                );
                return;
            }

            for (RealmsModels.PendingInviteItem inv : items) {
                String subtitle = state.ownerPrefix() + " · " + inv.ownerName()
                    + (inv.dateText().isBlank() ? "" : " · " + inv.dateText());
                DialogChrome.FlatInsetCard rowCard = new DialogChrome.FlatInsetCard(false)
                    .id("realms-invite-" + inv.invitationId())
                    .row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(14f, 12f, 14f, 12f)
                    .gap(12f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        new PlayerAvatarNode(inv.ownerName(), 38f, PlayerAvatarNode.StatusDot.NONE),
                        Ui.column()
                            .grow(1f)
                            .minWidth(0f)
                            .gap(3f)
                            .children(
                                Ui.label(inv.realmName())
                                    .fontRole(FontRole.UI_BOLD)
                                    .fontSize(14f)
                                    .widthPercent(1f),
                                Ui.label(subtitle)
                                    .fontRole(FontRole.UI_REGULAR)
                                    .fontSize(12f)
                                    .muted()
                                    .widthPercent(1f)
                            ),
                        Ui.button(state.rejectLabel())
                            .id("realms-invite-reject-" + inv.invitationId())
                            .height(34f)
                            .horizontalPadding(12f)
                            .onClick(() -> state.reject(inv.invitationId())),
                        Ui.editorialButton(state.acceptLabel())
                            .id("realms-invite-accept-" + inv.invitationId())
                            .variant(Variant.PRIMARY_SOLID)
                            .icon(IconId.CHECK)
                            .height(34f)
                            .onClick(() -> state.accept(inv.invitationId()))
                    );
                listContainer.add(rowCard);
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

        Box shell = Ui.column()
            .fillSize()
            .children(
                header,
                Ui.column()
                    .grow(1f)
                    .widthPercent(1f)
                    .minHeight(0f)
                    .padding(sideInset, 4f, sideInset, bottomInset)
                    .alignItems(FlexAlign.CENTER)
                    .children(card)
            );

        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsPendingInvitesState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-invites-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-invites-header"), null, root.findById("realms-invites-pane"), snap);
    }
}
