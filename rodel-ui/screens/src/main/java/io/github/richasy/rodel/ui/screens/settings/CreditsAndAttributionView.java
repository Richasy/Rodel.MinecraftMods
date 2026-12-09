package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

/**
 * Pure-Java declarative workbench replacing vanilla {@code CreditsAndAttributionScreen}.
 */
public final class CreditsAndAttributionView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private CreditsAndAttributionView() {}

    public static Box compose(CreditsAndAttributionState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        CreditsAndAttributionState.Strings strings = state.strings();

        Box root = Ui.box()
            .id("credits-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("credits-backdrop");

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "credits-header",
                strings.eyebrow(),
                "credits-eyebrow",
                strings.title(),
                "credits-title",
                null,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "credits-back-anchor",
                "credits-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeClose
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("credits-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("credits-eyebrow")
                .titleId("credits-title")
                .viewport(logicalWidth, logicalHeight)
                .backButton("credits-back", strings.backLabel(), state::invokeClose)
                .build();
            floatingBackAnchor = null;
        }

        BevelButton creditsBtn = Ui.button(strings.creditsAction())
            .id("credits-btn-credits")
            .leadingIcon(IconId.PLAY)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeOpenCredits);

        BevelButton attributionBtn = Ui.button(strings.openLinkAction())
            .id("credits-btn-attribution")
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeOpenAttribution);

        BevelButton licensesBtn = Ui.button(strings.openLinkAction())
            .id("credits-btn-licenses")
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeOpenLicenses);

        SettingRow creditsRow = Ui.settingRow(strings.creditsTitle(), strings.creditsDesc())
            .id("credits-row-credits")
            .icon(IconId.SPARKLE)
            .control(creditsBtn);

        SettingRow attributionRow = Ui.settingRow(strings.attributionTitle(), strings.attributionDesc())
            .id("credits-row-attribution")
            .icon(IconId.INFO)
            .control(attributionBtn);

        SettingRow licensesRow = Ui.settingRow(strings.licensesTitle(), strings.licensesDesc())
            .id("credits-row-licenses")
            .icon(IconId.SHIELD)
            .control(licensesBtn);

        SettingGroupCard groupCard = Ui.settingGroup(strings.sectionTitle())
            .id("credits-group")
            .subtitle(strings.sectionSubtitle())
            .row(creditsRow)
            .row(attributionRow)
            .row(licensesRow);

        Box contentColumn = Ui.column()
            .id("credits-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(16f)
            .children(groupCard);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("credits-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box mainStage = Ui.column()
            .id("credits-stage")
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
        ScreenMotion.playBackdropCurtain(root.findById("credits-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("credits-header"),
            root.findById("credits-content-column"),
            null,
            snap
        );
    }
}
