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
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.ArrayList;
import java.util.List;

/**
 * Centered recovery sheet for {@code RealmsBrokenWorldScreen}.
 */
public final class RealmsBrokenWorldView {
    private static final float CONTENT_MAX_WIDTH = 840f;

    private RealmsBrokenWorldView() {}

    public static Box compose(RealmsBrokenWorldState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-broken-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-broken-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-broken-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-broken-back", state.backTooltip(), state::back)
            .build();

        Box slotsHost = Ui.column()
            .id("realms-broken-grid-host")
            .widthPercent(1f)
            .shrink(0f);

        Runnable sync = () -> {
            slotsHost.clearChildren();
            List<DialogChrome.FlatInsetCard> cards = new ArrayList<>();
            for (RealmsModels.BrokenSlotItem slot : state.slots().get()) {
                DialogChrome.FlatInsetCard card = new DialogChrome.FlatInsetCard(false)
                    .id("realms-broken-slot-" + slot.slotId())
                    .column()
                    .widthPercent(1f)
                    .padding(14f, 14f, 14f, 14f)
                    .gap(10f);
                card.add(Ui.label(slot.empty() ? state.emptySlotLabel() : slot.name()).fontRole(FontRole.UI_BOLD).fontSize(14f).widthPercent(1f));
                if (slot.downloaded()) {
                    card.add(Ui.row().alignItems(FlexAlign.CENTER).children(Ui.badge(state.downloadedBadge(), Badge.Tone.SUCCESS)));
                }
                if (!slot.empty()) {
                    card.add(
                        Ui.editorialButton(slot.downloaded() ? state.playLabel() : state.downloadLabel())
                            .id("realms-broken-action-" + slot.slotId())
                            .variant(slot.downloaded() ? Variant.PRIMARY_SOLID : Variant.MATTE_OUTLINE)
                            .icon(slot.downloaded() ? IconId.PLAY : IconId.CLOUD)
                            .widthPercent(1f)
                            .height(36f)
                            .onClick(() -> {
                                if (slot.downloaded()) {
                                    state.playSlot(slot.slotId());
                                } else {
                                    state.downloadSlot(slot.slotId());
                                }
                            })
                    );
                }
                cards.add(card);
            }
            slotsHost.add(RealmsChrome.cardGrid("realms-broken-grid", ultraNarrow ? 1 : 3, 12f, cards));
        };
        state.setViewSyncCallback(sync);
        sync.run();

        Box body = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 20f)
            .gap(16f)
            .children(
                Ui.infoBar(InfoBar.Tone.WARNING, state.title(), state.message()).closable(false),
                slotsHost
            );

        ScrollArea scroll = Ui.scrollArea().grow(1f).widthPercent(1f).minHeight(0f).children(body);
        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-broken-pane")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(scroll);

        Box shell = Ui.column().fillSize().children(
            header,
            Ui.column().grow(1f).widthPercent(1f).minHeight(0f).padding(sideInset, 4f, sideInset, bottomInset)
                .alignItems(FlexAlign.CENTER).children(pane)
        );
        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsBrokenWorldState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-broken-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-broken-header"), null, root.findById("realms-broken-pane"), snap);
    }
}
