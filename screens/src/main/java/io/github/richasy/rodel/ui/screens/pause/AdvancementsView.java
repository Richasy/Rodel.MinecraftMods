package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java declarative World Progression workbench replacing vanilla {@code AdvancementsScreen}.
 * Uses exclusively semantic {@link UiTheme} tokens with zero hardcoded hex colors.
 */
public final class AdvancementsView {
    private AdvancementsView() {}

    public static Box compose(AdvancementsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        AdvancementsState.Strings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("advancements-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("advancements-backdrop");

        Box headerBar = EditorialHeader.builder(strings.title())
            .id("advancements-header")
            .eyebrow(strings.eyebrow())
            .eyebrowId("advancements-eyebrow")
            .titleId("advancements-title")
            .viewport(logicalWidth, logicalHeight)
            .backButton("advancements-back", strings.backLabel(), state::invokeClose)
            .build();

        if (state.tabs().isEmpty()) {
            Box emptySlot = Ui.column()
                .widthPercent(1f)
                .grow(1f)
                .alignItems(FlexAlign.CENTER)
                .justifyContent(Justify.CENTER)
                .padding(horizPad, 16f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
                .children(Ui.emptyState(IconId.TROPHY, strings.emptyTitle(), strings.emptyDesc()).id("advancements-empty"));

            return root.children(
                backdrop,
                Ui.column().id("advancements-stage").fillSize().children(headerBar, emptySlot)
            );
        }

        // --- 1. Category Tabs + 34px Frosted Toolbar ---
        List<TabStrip.Tab<String>> tabItems = new ArrayList<>(state.tabs().size());
        for (AdvancementsState.TabEntry tab : state.tabs()) {
            tabItems.add(new TabStrip.Tab<>(tab.rootId(), tab.title(), IconId.TROPHY, tab.progressBadge(), true));
        }
        TabStrip<String> tabStrip = Ui.tabStrip(tabItems, state.selectedTabId().get())
            .id("advancements-tabs")
            .flushStart(true)
            .widthPercent(1f)
            .onSelect(tabId -> {
                if (!syncing[0] && tabId != null) {
                    state.selectTab(tabId, true);
                }
            });

        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("advancements-search")
            .frosted(true)
            .height(34f)
            .grow(1f)
            .minWidth(0f)
            .text(state.searchQuery().get())
            .onChange(q -> {
                if (!syncing[0]) {
                    state.updateSearchQuery(q);
                }
            });

        SegmentedControl<AdvancementsState.FilterMode> filterControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(AdvancementsState.FilterMode.ALL, strings.filterAll()),
                SegmentedControl.Item.of(AdvancementsState.FilterMode.DONE, strings.filterDone()),
                SegmentedControl.Item.of(AdvancementsState.FilterMode.LOCKED, strings.filterLocked())
            ),
            state.filterMode().get()
        )
            .id("advancements-filter")
            .height(34f)
            .shrink(0f)
            .onChange(mode -> {
                if (!syncing[0] && mode != null) {
                    state.updateFilterMode(mode);
                }
            });

        AdvancementGraphNode graphNode = new AdvancementGraphNode(state)
            .id("advancements-graph")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(180f);

        BevelButton centerBtn = Ui.button(strings.resetViewLabel())
            .id("advancements-center")
            .leadingIcon(IconId.LOCATE)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(graphNode::requestCenter);

        Box toolbar = Ui.row()
            .id("advancements-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .children(searchBox, filterControl, centerBtn);

        Box ribbon = Ui.column()
            .id("advancements-ribbon")
            .widthPercent(1f)
            .shrink(0f)
            .padding(horizPad, 0f, horizPad, 10f)
            .gap(10f)
            .children(tabStrip, toolbar);

        Box graphSlot = Ui.column()
            .id("advancements-graph-slot")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .padding(horizPad, 0f, horizPad, 0f)
            .children(graphNode);

        // --- 2. Frosted Bottom Detail Inspector ---
        ItemIconNode inspectorIcon = new ItemIconNode("", 28f)
            .id("advancements-inspector-icon");
        InspectorIconFrame iconFrame = new InspectorIconFrame()
            .size(44f, 44f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(inspectorIcon);

        Label inspectorTitle = Ui.label("")
            .id("advancements-inspector-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(14.5f)
            .shrink(1f)
            .minWidth(0f);
        Badge typeBadge = Ui.badge(strings.typeTask(), Badge.Tone.NEUTRAL)
            .id("advancements-inspector-type")
            .shrink(0f);
        Badge statusBadge = Ui.badge(strings.badgeLocked(), Badge.Tone.NEUTRAL)
            .id("advancements-inspector-status")
            .shrink(0f);

        Box titleRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(inspectorTitle, typeBadge, statusBadge);

        WrappedParagraphNode inspectorDesc = new WrappedParagraphNode("", 12f, FontRole.UI_REGULAR, UiTheme::muted)
            .id("advancements-inspector-desc");

        ProgressBar progressBar = Ui.progressBar(0.0)
            .id("advancements-inspector-progress")
            .barHeight(5f)
            .grow(1f)
            .minWidth(80f);
        Label progressText = Ui.label("")
            .id("advancements-inspector-progress-text")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(UiTheme::muted)
            .shrink(0f);
        Box progressRow = Ui.row()
            .id("advancements-inspector-progress-row")
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .children(progressBar, progressText);

        Box infoColumn = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(4f)
            .children(titleRow, inspectorDesc, progressRow);

        FrostedOrnamentSlab inspectorBar = FrostedOrnamentSlab.acrylic()
            .row()
            .shrink(0f)
            .padding(16f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .surfaceOpacity(0.88f, 0.78f)
            .borderAlpha(0.74f)
            .motif(ContainerOrnamentPayload.MOTIF_ADVANCEMENT_STAR, ContainerOrnamentPayload.ROLE_HERO)
            .accent(UiTheme::primary, UiTheme::muted)
            .intensities(0.34f, 0.38f)
            .topCrownBar(true)
            .topCrownThickness(2.0f)
            .id("advancements-inspector")
            .widthPercent(1f)
            .children(iconFrame, infoColumn);

        Box inspectorSlot = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(horizPad, 10f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(inspectorBar);

        Runnable syncInspector = () -> {
            AdvancementsState.NodeEntry node = state.inspectedNode();
            if (node == null) {
                inspectorIcon.itemId("");
                inspectorTitle.text(strings.title());
                inspectorDesc.text("");
                progressRow.visible(false);
                inspectorBar
                    .accent(UiTheme::primary, UiTheme::muted)
                    .intensities(0.28f, 0.34f);
                return;
            }
            inspectorIcon.itemId(node.iconItemId());
            inspectorTitle.text(node.title());
            inspectorDesc.text(node.description());
            switch (node.type()) {
                case CHALLENGE -> typeBadge.text(strings.typeChallenge()).tone(Badge.Tone.WARNING);
                case GOAL -> typeBadge.text(strings.typeGoal()).tone(Badge.Tone.INFO);
                case TASK -> typeBadge.text(strings.typeTask()).tone(Badge.Tone.NEUTRAL);
            }
            if (node.done()) {
                statusBadge.text(strings.badgeDone()).tone(Badge.Tone.SUCCESS);
            } else if (node.hasProgress()) {
                statusBadge.text(strings.badgeProgress()).tone(Badge.Tone.ACCENT);
            } else {
                statusBadge.text(strings.badgeLocked()).tone(Badge.Tone.NEUTRAL);
            }
            if (node.type() == AdvancementsState.NodeType.CHALLENGE) {
                inspectorBar
                    .accent(t -> t.semantics().warning(), UiTheme::primary)
                    .intensities(0.46f, 0.50f);
            } else if (node.type() == AdvancementsState.NodeType.GOAL) {
                inspectorBar
                    .accent(t -> t.semantics().info(), UiTheme::primary)
                    .intensities(0.44f, 0.48f);
            } else if (node.done()) {
                inspectorBar
                    .accent(t -> t.semantics().success(), UiTheme::primary)
                    .intensities(0.42f, 0.46f);
            } else {
                inspectorBar
                    .accent(UiTheme::primary, UiTheme::muted)
                    .intensities(0.28f, 0.34f);
            }
            double pct = node.done() ? 1.0 : node.progressPercent();
            progressBar.progress(pct);
            String pText = node.progressText();
            if (pText == null || pText.isBlank()) {
                pText = Math.round(pct * 100.0) + "%";
            }
            progressText.text(pText);
            progressRow.visible(true);
        };
        syncInspector.run();

        state.setCenterViewHook(graphNode::requestCenter);
        state.setInspectorSyncHook(() -> {
            syncing[0] = true;
            try {
                String selTab = state.selectedTabId().get();
                if (!selTab.isEmpty()) {
                    tabStrip.select(selTab);
                }
                syncInspector.run();
            } finally {
                syncing[0] = false;
            }
        });

        Box mainStage = Ui.column()
            .id("advancements-stage")
            .fillSize()
            .children(headerBar, ribbon, graphSlot, inspectorSlot);

        return root.children(backdrop, mainStage);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("advancements-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("advancements-header"),
            root.findById("advancements-graph-slot"),
            root.findById("advancements-inspector"),
            snap
        );
    }

    private static final class InspectorIconFrame extends UiNode<InspectorIconFrame> {
        private InspectorIconFrame() {
            row();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            int bg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.66f : 0.52f);
            int border = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.46f : 0.38f);
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
