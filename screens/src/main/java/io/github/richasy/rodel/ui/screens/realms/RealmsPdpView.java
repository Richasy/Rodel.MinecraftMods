package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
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
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.ArrayList;
import java.util.List;

/**
 * Sovereign Realms product showcase screen for {@code RealmsPdpScreen}.
 */
public final class RealmsPdpView {
    private static final float CONTENT_MAX_WIDTH = 900f;

    private RealmsPdpView() {}

    public static Box compose(RealmsPdpState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(300f, logicalWidth - sideInset * 2f));

        Box root = Ui.box().id("realms-pdp-root").fillSize();
        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand().id("realms-pdp-backdrop");

        Box header = EditorialHeader.builder(state.title())
            .id("realms-pdp-header")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-pdp-back", state.backTooltip(), state::back)
            .rightContent(
                Ui.editorialButton(state.joinCodeLabel())
                    .id("realms-pdp-join-code")
                    .variant(Variant.MATTE_OUTLINE)
                    .icon(IconId.LINK)
                    .height(36f)
                    .fontSize(12.5f)
                    .onClick(state::joinCode)
            )
            .build();

        Box heroCopy = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.START)
            .gap(10f);
        if (state.trialAvailable()) {
            heroCopy.add(Ui.badge(state.primaryCtaLabel(), Badge.Tone.SUCCESS).id("realms-pdp-trial-badge"));
        }
        heroCopy.add(
            new ConfirmDialogView.WrappedCopyNode(state.subtitle(), 14f, UiTheme::ink)
                .id("realms-pdp-subtitle")
                .widthPercent(1f)
                .shrink(0f)
        );

        Box ctaRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.editorialButton(state.primaryCtaLabel())
                    .id("realms-pdp-cta")
                    .variant(Variant.PRIMARY_SOLID)
                    .icon(IconId.CROWN)
                    .height(42f)
                    .fontSize(14f)
                    .onClick(state::primaryCta),
                Ui.button(state.learnMoreLabel())
                    .id("realms-pdp-learn-more")
                    .leadingIcon(IconId.OPEN_EXTERNAL)
                    .height(42f)
                    .horizontalPadding(16f)
                    .onClick(state::learnMore)
            );

        List<DialogChrome.FlatInsetCard> featureCards = new ArrayList<>();
        for (RealmsModels.FeatureItem feat : state.features()) {
            DialogChrome.FlatInsetCard card = new DialogChrome.FlatInsetCard(false)
                .row()
                .widthPercent(1f)
                .padding(14f, 12f, 14f, 12f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    new ConfirmDialogView.FramedIconNode(feat.icon(), false),
                    Ui.column().grow(1f).minWidth(0f).gap(3f).children(
                        Ui.label(feat.title()).fontRole(FontRole.UI_BOLD).fontSize(13.5f).widthPercent(1f),
                        new ConfirmDialogView.WrappedCopyNode(feat.description(), 12f, UiTheme::muted)
                            .widthPercent(1f)
                            .shrink(0f)
                    )
                );
            featureCards.add(card);
        }
        Box featureGrid = RealmsChrome.cardGrid("realms-pdp-features", ultraNarrow ? 1 : 2, 12f, featureCards);

        Box content = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(24f, 22f, 24f, 22f)
            .gap(18f)
            .children(
                heroCopy,
                ctaRow,
                DialogChrome.hairline(),
                Ui.label(state.featuresHeading()).fontRole(FontRole.UI_BOLD).fontSize(14.5f),
                featureGrid
            );

        ScrollArea scroll = Ui.scrollArea().grow(1f).widthPercent(1f).minHeight(0f).children(content);
        FrostedOrnamentSlab slab = RealmsChrome.crownSlab(ContainerOrnamentPayload.ROLE_HERO)
            .id("realms-pdp-slab")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(scroll);

        Box shell = Ui.column().fillSize().children(
            header,
            Ui.column().grow(1f).widthPercent(1f).minHeight(0f).padding(sideInset, 4f, sideInset, bottomInset)
                .alignItems(FlexAlign.CENTER).children(slab)
        );
        return root.children(backdrop, shell);
    }

    public static void registerShortcuts(UiRoot root, RealmsPdpState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-pdp-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-pdp-header"), null, root.findById("realms-pdp-slab"), snap);
    }
}
