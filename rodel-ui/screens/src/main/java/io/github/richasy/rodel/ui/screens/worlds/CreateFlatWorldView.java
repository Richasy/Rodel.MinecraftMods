package io.github.richasy.rodel.ui.screens.worlds;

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
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Pure-Java declarative Superflat Generator customizer replacing vanilla
 * {@code CreateFlatWorldScreen}.
 */
public final class CreateFlatWorldView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private CreateFlatWorldView() {}

    public static Box compose(CreateFlatWorldState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        CreateFlatWorldState.Strings strings = state.strings();

        Box root = Ui.box()
            .id("flat-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("flat-backdrop");

        BevelButton presetsBtn = Ui.button(strings.presetsLabel())
            .id("flat-presets-btn")
            .leadingIcon(IconId.GRID)
            .flat(true)
            .frosted(true)
            .height(36f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeOpenPresets);

        EditorialButton doneBtn = Ui.editorialButton(strings.doneLabel())
            .id("flat-done")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .height(36f)
            .fontSize(13f)
            .iconSize(15f)
            .shrink(0f)
            .onClick(state::invokeDone);

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "flat-header",
                strings.eyebrow(),
                "flat-eyebrow",
                strings.title(),
                "flat-title",
                null,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f,
                presetsBtn,
                doneBtn
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "flat-back-anchor",
                "flat-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeCancel
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("flat-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("flat-eyebrow")
                .titleId("flat-title")
                .viewport(logicalWidth, logicalHeight)
                .backButton("flat-back", strings.backLabel(), state::invokeCancel)
                .rightContent(presetsBtn, doneBtn)
                .build();
            floatingBackAnchor = null;
        }

        // --- 1. Summary Bar ---
        Badge biomeBadge = Ui.badge(strings.summaryBiomeLabel() + ": " + state.biomeName(), Badge.Tone.INFO)
            .id("flat-summary-biome")
            .icon(IconId.GLOBE)
            .shrink(0f);
        Badge heightBadge = Ui.badge(strings.formatHeight(state.totalHeight()), Badge.Tone.NEUTRAL)
            .id("flat-summary-height")
            .icon(IconId.LIST)
            .shrink(0f);
        Badge layersBadge = Ui.badge(strings.formatLayerCount(state.layers().size()), Badge.Tone.ACCENT)
            .id("flat-summary-layers")
            .shrink(0f);

        Box summaryBadges = Ui.row()
            .grow(1f)
            .minWidth(0f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(biomeBadge, heightBadge, layersBadge);

        SummaryStrip summaryStrip = new SummaryStrip()
            .id("flat-summary-bar")
            .widthPercent(1f)
            .shrink(0f)
            .padding(18f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(summaryBadges);

        // --- 2. Terrain Layer Stack ---
        Box contentColumn = Ui.column()
            .id("flat-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(16f)
            .children(summaryStrip);

        List<CreateFlatWorldState.LayerEntry> layers = state.layers();
        if (layers.isEmpty()) {
            EmptyState voidState = Ui.emptyState(IconId.WORLD, strings.emptyTitle(), strings.emptyDesc())
                .id("flat-empty-state")
                .action(strings.presetsLabel(), state::invokeOpenPresets);
            contentColumn.add(voidState);
        } else {
            SettingGroupCard layersCard = Ui.settingGroup(strings.layersTitle())
                .id("flat-layers-group")
                .subtitle(strings.layersSubtitle());

            for (int i = 0; i < layers.size(); i++) {
                CreateFlatWorldState.LayerEntry layer = layers.get(i);
                boolean isSurface = i == 0;
                layersCard.row(buildLayerRow(layer, isSurface, strings, state));
            }
            contentColumn.add(layersCard);
        }

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("flat-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box mainStage = Ui.column()
            .id("flat-stage")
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
        ScreenMotion.playBackdropCurtain(root.findById("flat-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("flat-header"),
            root.findById("flat-content-column"),
            null,
            snap
        );
    }

    private static Box buildLayerRow(
        CreateFlatWorldState.LayerEntry layer,
        boolean isSurface,
        CreateFlatWorldState.Strings strings,
        CreateFlatWorldState state
    ) {
        IconFrameNode iconFrame = new IconFrameNode()
            .size(34f, 34f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(new ItemIconNode(layer.itemId(), 24f));

        String yRange = layer.yBottom() == layer.yTop()
            ? ("Y " + layer.yBottom())
            : ("Y " + layer.yBottom() + " → " + layer.yTop());
        String subtitleText = layer.blockId().isBlank() ? yRange : (layer.blockId() + " · " + yRange);

        Label titleLbl = Ui.label(layer.blockName())
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .widthPercent(1f);
        Label subLbl = Ui.label(subtitleText)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .widthPercent(1f)
            .muted();

        Box textCol = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f)
            .children(titleLbl, subLbl);

        Badge thicknessBadge = Ui.badge(
            strings.formatThickness(layer.height()),
            isSurface ? Badge.Tone.ACCENT : Badge.Tone.NEUTRAL
        )
            .id("flat-layer-thickness-" + layer.rawIndex())
            .shrink(0f);

        BevelButton removeBtn = Ui.iconButton(IconId.DELETE, strings.removeTooltip())
            .id("flat-layer-remove-" + layer.rawIndex())
            .subtleCritical()
            .flat(true)
            .size(34f, 34f)
            .shrink(0f)
            .onClick(() -> state.invokeRemoveLayer(layer.rawIndex()));

        return Ui.row()
            .id("flat-layer-row-" + layer.rawIndex())
            .widthPercent(1f)
            .minHeight(54f)
            .shrink(0f)
            .padding(18f, 10f, 18f, 10f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconFrame, textCol, thicknessBadge, removeBtn);
    }

    private static final class SummaryStrip extends UiNode<SummaryStrip> {
        private SummaryStrip() {
            row();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            if (theme.acrylicBlurRadius() > 0f) {
                int tint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.86f : 0.72f);
                canvas.acrylic(r, radius, tint, theme.acrylicBlurRadius());
                canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.68f), BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.92f : 0.86f);
                canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.68f), BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private static final class IconFrameNode extends UiNode<IconFrameNode> {
        private IconFrameNode() {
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
                : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.64f : 0.50f);
            int border = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.44f : 0.36f);
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
