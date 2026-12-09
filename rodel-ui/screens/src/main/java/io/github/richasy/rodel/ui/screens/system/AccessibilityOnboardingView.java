package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.system.AccessibilityOnboardingState.NarratorOption;
import io.github.richasy.rodel.ui.screens.title.TitlePosterNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * First-run accessibility welcome screen replacing vanilla {@code AccessibilityOnboardingScreen}.
 * Pairs the sculpted 3D {@link TitlePosterNode} crest with a sharp 90-degree frosted welcome card,
 * a modern Narrator {@link ComboBox}, full-row quick-setup shortcuts into Rodel Settings Workbench,
 * and a WinUI 3 right-half-width Continue CTA.
 */
public final class AccessibilityOnboardingView {
    private AccessibilityOnboardingView() {}

    public static Box compose(AccessibilityOnboardingState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 700f || logicalHeight < 580f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 580f;

        Box root = Ui.box()
            .id("onboarding-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("onboarding-backdrop");

        Box scrimStage = Ui.column()
            .id("onboarding-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 14f : 24f)
            .gap(compact ? 12f : 18f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.44f : 0.56f));

        TitlePosterNode crest = new TitlePosterNode()
            .id("onboarding-title-crest")
            .preferredSize(compact ? 300f : 420f, compact ? 88f : 122f)
            .shrink(0f);

        // --- Header ---
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(IconId.ACCESSIBILITY, false);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("onboarding-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("onboarding-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("onboarding-header")
            .widthPercent(1f)
            .minHeight(60f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        // --- Body ---
        Box body = Ui.column()
            .id("onboarding-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f);

        if (!state.welcomeMessage().isBlank()) {
            body.add(new WrappedParagraphNode(state.welcomeMessage(), 13.5f).id("onboarding-welcome-message"));
        }

        DialogChrome.FlatInsetCard optionsCard = new DialogChrome.FlatInsetCard(false)
            .id("onboarding-options-card")
            .widthPercent(1f)
            .shrink(0f);

        List<ComboBox.Item<String>> narratorItems = new ArrayList<>();
        for (NarratorOption opt : state.narratorOptions()) {
            narratorItems.add(ComboBox.Item.of(opt.id(), opt.label()));
        }
        ComboBox<String> narratorCombo = Ui.comboBox(narratorItems, state.selectedNarratorId().get())
            .id("onboarding-narrator-combo")
            .frosted(false)
            .height(34f)
            .width(compact ? 156f : 196f)
            .enabled(state.narratorAvailable())
            .onChange(val -> {
                if (val != null) {
                    state.selectNarrator(val);
                }
            });

        SettingRow narratorRow = Ui.settingRow(state.narratorLabel())
            .id("onboarding-narrator-row")
            .control(narratorCombo);
        if (!state.narratorAvailable() && state.narratorUnavailableNote() != null) {
            narratorRow.description(state.narratorUnavailableNote());
        }
        optionsCard.add(narratorRow);

        optionsCard.add(DialogChrome.hairline());
        optionsCard.add(
            new DialogChrome.DialogNavRow(
                "onboarding-nav-sounds",
                IconId.VOLUME,
                state.soundsLabel(),
                state.soundsSubtitle(),
                IconId.CHEVRON_RIGHT,
                true,
                state::invokeOpenSounds
            )
        );
        optionsCard.add(DialogChrome.hairline());
        optionsCard.add(
            new DialogChrome.DialogNavRow(
                "onboarding-nav-accessibility",
                IconId.ACCESSIBILITY,
                state.accessibilityLabel(),
                state.accessibilitySubtitle(),
                IconId.CHEVRON_RIGHT,
                true,
                state::invokeOpenAccessibility
            )
        );
        optionsCard.add(DialogChrome.hairline());
        optionsCard.add(
            new DialogChrome.DialogNavRow(
                "onboarding-nav-language",
                IconId.LANGUAGE,
                state.languageLabel(),
                state.languageSubtitle(),
                IconId.CHEVRON_RIGHT,
                true,
                state::invokeOpenLanguage
            )
        );
        body.add(optionsCard);

        // --- Footer (WinUI single right-half-width Continue button) ---
        EditorialButton continueBtn = Ui.editorialButton(state.continueLabel())
            .id("onboarding-continue")
            .variant(Variant.PRIMARY_SOLID)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::invokeContinue);

        Box footer = DialogChrome.dialogFooter("onboarding-footer", List.of(continueBtn));

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("onboarding-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                body,
                DialogChrome.hairline(),
                footer
            );

        scrimStage.children(crest, panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, AccessibilityOnboardingState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeContinue);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("onboarding-backdrop"), snap || preserveBackdropCurtain);
        if (root.findById("onboarding-title-crest") instanceof TitlePosterNode poster) {
            poster.playSpatialEntrance(snap);
        }
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("onboarding-panel"), snap);
    }
}
