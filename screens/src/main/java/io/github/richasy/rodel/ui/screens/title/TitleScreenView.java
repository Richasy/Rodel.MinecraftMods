package io.github.richasy.rodel.ui.screens.title;

import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.List;

/**
 * Pure declarative Title Screen view aligned with Rodel Minecraft Launcher.
 * Strictly decoupled from Minecraft APIs and from :core framework internals.
 */
public final class TitleScreenView {
    public enum Density {
        WIDE,
        COMPACT,
        DENSE
    }

    private TitleScreenView() {}

    public static Density classifyDensity(float logicalWidth, float logicalHeight) {
        if (logicalHeight <= 0f) {
            return Density.WIDE;
        }
        float aspect = logicalWidth / logicalHeight;
        if (aspect < 1.5f) {
            return Density.COMPACT;
        }
        if (logicalWidth < 1040f || logicalHeight < 600f) {
            return Density.DENSE;
        }
        return Density.WIDE;
    }

    public static Box compose(TitleScreenState state, float logicalWidth, float logicalHeight) {
        Density density = classifyDensity(logicalWidth, logicalHeight);
        return switch (density) {
            case WIDE -> buildWide(state, false);
            case DENSE -> buildWide(state, true);
            case COMPACT -> buildCompact(state, logicalHeight < 560f);
        };
    }

    /**
     * Schedules staggered Fluent entrance choreography using compositor-only visual offsets & opacity.
     */
    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        if (root == null || motion == null) {
            return;
        }
        UiNode<?> hero = root.findById("title-hero");
        UiNode<?> panel = root.findById("title-action-panel");
        UiNode<?> util = root.findById("title-utility-bar");
        if (instant) {
            resetVisual(hero);
            resetVisual(panel);
            resetVisual(util);
            return;
        }
        motion.animateEntrance(hero, 0f, 14f, 0.28f, 0.0f);
        motion.animateEntrance(panel, 18f, 0f, 0.30f, 0.05f);
        motion.animateEntrance(util, 0f, 10f, 0.24f, 0.10f);
    }

    private static void resetVisual(UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }

    private static Box buildWide(TitleScreenState state, boolean dense) {
        float outer = dense ? 44f : 72f;
        float panelWidth = dense ? 250f : 320f;
        float panelPadding = dense ? 18f : 24f;
        float heroWidth = dense ? 360f : 510f;
        float actionHeight = dense ? 46f : 62f;
        float actionFont = dense ? 14f : 18f;
        float sideRowH = dense ? 40f : 52f;
        float sideGap = dense ? 10f : 14f;
        float utilSize = dense ? 40f : 52f;
        float utilGap = dense ? 10f : 12f;

        Box root = Ui.box().id("title-root").fillSize().shadeBackdrop(true);

        Box sideColumn = Ui.column().id("title-side-actions").widthPercent(1f).gap(sideGap);
        for (TitleAction spec : state.sideActions()) {
            sideColumn.add(makeSideButton(spec, sideRowH, dense ? 13f : 15f).widthPercent(1f));
        }

        SurfacePanel actionCard = Ui.panel()
            .id("title-action-panel")
            .width(panelWidth)
            .padding(panelPadding)
            .gap(dense ? 14f : 20f)
            .children(
                Ui.label(state.panelHeading())
                    .id("title-panel-heading")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(dense ? 12f : 14f)
                    .muted(),
                sideColumn
            );

        Box rightTrack = Ui.column()
            .absolute()
            .top(outer)
            .bottom(outer + actionHeight + 20f)
            .right(outer)
            .width(panelWidth)
            .justifyContent(AlignContent.CENTER)
            .alignItems(AlignItems.STRETCH)
            .children(actionCard);

        Box heroActionRow = buildHeroActionRow(state.heroActions(), actionHeight, actionFont, dense ? 10f : 12f, false);
        Box heroBlock = Ui.column()
            .id("title-hero")
            .absolute()
            .left(outer)
            .bottom(outer)
            .width(heroWidth)
            .children(
                Ui.label(state.editionText())
                    .id("title-edition")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(dense ? 10f : 12f)
                    .muted(),
                Ui.label(state.titleText())
                    .id("title-wordmark")
                    .fontRole(FontRole.PIXEL)
                    .fontSize(dense ? 46f : 68f)
                    .margin(0f, dense ? 8f : 14f, 0f, dense ? 8f : 14f),
                Ui.label(state.taglineText())
                    .id("title-tagline")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(dense ? 13.5f : 17f),
                Ui.label(state.versionLine())
                    .id("title-version")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(dense ? 10.5f : 12f)
                    .muted()
                    .margin(0f, dense ? 6f : 10f, 0f, dense ? 16f : 24f),
                heroActionRow
            );

        Box utilityRow = buildUtilityInline(state.utilityActions(), utilSize, utilGap)
            .absolute()
            .right(outer)
            .bottom(outer + (actionHeight - utilSize) * 0.5f);

        return root.children(rightTrack, heroBlock, utilityRow);
    }

    private static Box buildCompact(TitleScreenState state, boolean tight) {
        float outer = 32f;
        float panelPadding = tight ? 16f : 20f;
        float sideRowH = tight ? 38f : 42f;
        float actionHeight = tight ? 46f : 52f;
        float utilSize = tight ? 44f : 52f;
        float utilGap = 10f;

        Box root = Ui.box().id("title-root").fillSize().shadeBackdrop(true);

        // Build explicit paired 2-column flex rows so every button divides the inner panel width 50/50 cleanly.
        Box sideRows = Ui.column().id("title-side-actions").widthPercent(1f).gap(tight ? 10f : 12f);
        List<TitleAction> actions = state.sideActions();
        for (int i = 0; i < actions.size(); i += 2) {
            Box pair = Ui.row().widthPercent(1f).gap(10f);
            pair.add(makeSideButton(actions.get(i), sideRowH, 13f).grow(1f));
            if (i + 1 < actions.size()) {
                pair.add(makeSideButton(actions.get(i + 1), sideRowH, 13f).grow(1f));
            } else {
                pair.add(Ui.box().grow(1f));
            }
            sideRows.add(pair);
        }

        SurfacePanel actionCard = Ui.panel()
            .id("title-action-panel")
            .absolute()
            .left(outer)
            .right(outer)
            .top(outer)
            .padding(panelPadding)
            .gap(tight ? 10f : 14f)
            .children(
                Ui.label(state.panelHeading())
                    .id("title-panel-heading")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(12f)
                    .muted(),
                sideRows
            );

        Box heroActions = buildHeroActionRow(state.heroActions(), actionHeight, 15f, 10f, true);
        Box bottomRow = Ui.row()
            .id("title-bottom-row")
            .widthPercent(1f)
            .alignItems(AlignItems.CENTER)
            .gap(16f)
            .children(
                heroActions.grow(1f),
                buildUtilityInline(state.utilityActions(), utilSize, utilGap)
            );

        Box heroBlock = Ui.column()
            .id("title-hero")
            .absolute()
            .left(outer)
            .right(outer)
            .bottom(outer)
            .children(
                Ui.label(state.editionText())
                    .id("title-edition")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(11f)
                    .muted(),
                Ui.label(state.titleText())
                    .id("title-wordmark")
                    .fontRole(FontRole.PIXEL)
                    .fontSize(tight ? 42f : 50f)
                    .margin(0f, 6f, 0f, 6f),
                Ui.label(state.taglineText())
                    .id("title-tagline")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(14.5f),
                Ui.label(state.versionLine())
                    .id("title-version")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(11f)
                    .muted()
                    .margin(0f, 6f, 0f, tight ? 12f : 16f),
                bottomRow
            );

        return root.children(actionCard, heroBlock);
    }

    private static Box buildHeroActionRow(
        List<TitleAction> heroActions,
        float height,
        float fontSize,
        float gap,
        boolean equalSplit
    ) {
        Box row = Ui.row().id("title-hero-actions").widthPercent(1f).gap(gap);
        for (int i = 0; i < heroActions.size(); i++) {
            TitleAction spec = heroActions.get(i);
            BevelButton btn = Ui.button(spec.label())
                .id(spec.id())
                .role(spec.primary() ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .leadingIcon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(fontSize)
                .iconSize(Math.min(20f, fontSize + 2f))
                .height(height)
                .grow(equalSplit ? 1f : (i == 0 ? 1.5f : 1f))
                .onClick(spec.onInvoke());
            row.add(btn);
        }
        return row;
    }

    private static BevelButton makeSideButton(TitleAction spec, float height, float fontSize) {
        return Ui.button(spec.label())
            .id(spec.id())
            .leadingIcon(spec.icon())
            .trailingIcon(IconId.ARROW_RIGHT)
            .alignLeft(true)
            .enabled(spec.enabled())
            .tooltip(spec.tooltip())
            .fontSize(fontSize)
            .iconSize(Math.min(18f, fontSize + 3f))
            .horizontalPadding(14f)
            .height(height)
            .onClick(spec.onInvoke());
    }

    private static Box buildUtilityInline(List<TitleAction> utilities, float size, float gap) {
        Box row = Ui.row().id("title-utility-bar").gap(gap).alignItems(AlignItems.CENTER);
        for (TitleAction spec : utilities) {
            BevelButton btn = Ui.iconButton(spec.icon(), spec.tooltip() != null ? spec.tooltip() : spec.label())
                .id(spec.id())
                .enabled(spec.enabled())
                .iconSize(Math.round(size * 0.42f))
                .size(size, size)
                .onClick(spec.onInvoke());
            row.add(btn);
        }
        return row;
    }
}
