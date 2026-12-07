package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.ArrayList;
import java.util.List;

/**
 * Centered 2-column architectural card grid for {@code RealmsResetWorldScreen}.
 */
public final class RealmsResetWorldView {
    private static final float CONTENT_MAX_WIDTH = 860f;

    private RealmsResetWorldView() {}

    public static Box compose(RealmsResetWorldState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-reset-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-reset-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-reset-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-reset-back", state.backTooltip(), state::back)
            .build();

        Box content = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 20f)
            .gap(16f);
        if (!state.subtitle().isBlank()) {
            content.add(
                new ConfirmDialogView.WrappedCopyNode(state.subtitle(), 13.5f, UiTheme::muted)
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        List<RealmsChrome.SelectableRowCard> cards = new ArrayList<>();
        for (RealmsModels.ActionTile tile : state.tiles()) {
            RealmsChrome.SelectableRowCard card = new RealmsChrome.SelectableRowCard()
                .id("realms-reset-tile-" + tile.id())
                .accentStripe(tile.accented())
                .enabled(tile.enabled())
                .padding(16f, 14f, 16f, 14f)
                .gap(14f)
                .alignItems(FlexAlign.CENTER)
                .onClick(() -> state.selectTile(tile.id()))
                .children(
                    new ConfirmDialogView.FramedIconNode(tile.icon(), false),
                    Ui.column().grow(1f).minWidth(0f).gap(4f).children(
                        Ui.label(tile.title()).fontRole(FontRole.UI_BOLD).fontSize(14.5f).widthPercent(1f),
                        new ConfirmDialogView.WrappedCopyNode(tile.description(), 12f, UiTheme::muted)
                            .widthPercent(1f)
                            .shrink(0f)
                    )
                );
            cards.add(card);
        }
        content.add(RealmsChrome.cardGrid("realms-reset-grid", ultraNarrow ? 1 : 2, 12f, cards));

        ScrollArea scroll = Ui.scrollArea().grow(1f).widthPercent(1f).minHeight(0f).children(content);
        FrostedOrnamentSlab pane = RealmsChrome.frostedPane()
            .id("realms-reset-pane")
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

    public static void registerShortcuts(UiRoot root, RealmsResetWorldState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-reset-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-reset-header"), null, root.findById("realms-reset-pane"), snap);
    }
}
