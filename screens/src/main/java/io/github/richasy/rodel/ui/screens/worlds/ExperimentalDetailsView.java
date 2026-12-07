package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

/**
 * Frameless architectural detail sheet enumerating every experimental pack and its required
 * Minecraft feature flags for {@code ConfirmExperimentalFeaturesScreen$DetailsScreen}.
 */
public final class ExperimentalDetailsView {
    private static final float CONTENT_MAX_WIDTH = 760f;

    private ExperimentalDetailsView() {}

    public static Box compose(ExperimentalDetailsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(logicalWidth, logicalHeight, CONTENT_MAX_WIDTH);

        Box root = Ui.box()
            .id("experimental-details-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("experimental-details-backdrop");

        Badge countBadge = Ui.badge(state.summaryCountLabel(), Badge.Tone.WARNING);
        Box header = splitHeader
            ? EditorialHeader.createSplitCenteredHeaderSlot(
                "experimental-details-header",
                state.eyebrow(),
                "experimental-details-eyebrow",
                state.title(),
                "experimental-details-title",
                countBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                16f
            )
            : EditorialHeader.builder(state.title())
                .id("experimental-details-header")
                .eyebrow(state.eyebrow())
                .eyebrowId("experimental-details-eyebrow")
                .titleId("experimental-details-title")
                .badge(countBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("experimental-details-back", state.backLabel(), state::invokeBack)
                .build();

        Box listColumn = Ui.column()
            .id("experimental-details-list")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .gap(12f)
            .padding(0f, 4f, 0f, bottomInset);

        if (state.packs().isEmpty()) {
            listColumn.add(
                Ui.emptyState(IconId.SPARKLE, state.title(), state.emptyMessage())
                    .id("experimental-details-empty")
                    .widthPercent(1f)
            );
        } else {
            int idx = 0;
            for (ExperimentalDetailsState.PackDetail pack : state.packs()) {
                Box cardBody = Ui.column()
                    .widthPercent(1f)
                    .padding(18f, 14f, 18f, 14f)
                    .gap(8f);

                Box titleRow = Ui.row()
                    .widthPercent(1f)
                    .alignItems(FlexAlign.CENTER)
                    .gap(10f)
                    .children(
                        Ui.icon(IconId.SPARKLE)
                            .iconSize(16f)
                            .color(t -> t.semantics().warning()),
                        Ui.label(pack.title())
                            .fontRole(FontRole.UI_BOLD)
                            .fontSize(14.5f)
                            .grow(1f)
                            .minWidth(0f),
                        Ui.badge(pack.packId(), Badge.Tone.NEUTRAL).shrink(0f)
                    );
                cardBody.add(titleRow);

                if (!pack.description().isBlank()) {
                    cardBody.add(
                        new ConfirmDialogView.WrappedCopyNode(pack.description(), 12.5f, UiTheme::muted)
                            .widthPercent(1f)
                            .shrink(0f)
                    );
                }

                cardBody.add(DialogChrome.hairline());
                cardBody.add(
                    new ConfirmDialogView.WrappedCopyNode(
                        pack.featureFlagsLine(),
                        12f,
                        t -> t.isHighContrast() ? t.focus() : t.semantics().warning()
                    )
                        .widthPercent(1f)
                        .shrink(0f)
                );

                DialogChrome.FlatInsetCard card = new DialogChrome.FlatInsetCard(false)
                    .id("experimental-pack-" + idx++)
                    .widthPercent(1f)
                    .shrink(0f);
                card.children(cardBody);
                listColumn.add(card);
            }
        }

        Box scrollCenter = Ui.column()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .padding(sideInset, 0f, sideInset, 0f)
            .children(listColumn);

        ScrollArea scroll = Ui.scrollArea()
            .id("experimental-details-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollCenter);

        Box stage = Ui.column()
            .id("experimental-details-stage")
            .fillSize()
            .children(header, scroll);

        if (splitHeader) {
            Box floatingBack = EditorialHeader.createFloatingBackAnchor(
                "experimental-details-back-anchor",
                "experimental-details-back",
                state.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeBack
            );
            return root.children(backdrop, stage, floatingBack);
        }
        return root.children(backdrop, stage);
    }

    public static void registerShortcuts(UiRoot root, ExperimentalDetailsState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeBack);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("experimental-details-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("experimental-details-header"),
            null,
            root.findById("experimental-details-scroll"),
            snap
        );
    }
}
