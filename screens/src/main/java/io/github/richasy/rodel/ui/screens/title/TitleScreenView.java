package io.github.richasy.rodel.ui.screens.title;

import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.List;

/**
 * Brand-new next-generation Title Screen views featuring real-time 3D sculpted stone
 * promotional typography, Dual-Kawase frosted glass surfaces, device-pixel FreeType fonts,
 * and three selectable art-directed compositions ({@link TitleLayoutVariant}).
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
        TitleLayoutVariant variant = state.layoutVariant().get();
        return switch (variant) {
            case CINEMATIC_HORIZON -> buildCinematicHorizon(state, density, logicalWidth);
            case EDITORIAL_GLASS_RAIL -> buildEditorialGlassRail(state, density, logicalWidth);
            case ARCHITECTURAL_DOCK -> buildArchitecturalDock(state, density, logicalWidth);
        };
    }

    /**
     * Staggered Fluent entrance choreography using compositor-only visual offsets and opacity.
     */
    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        if (root == null || motion == null) {
            return;
        }
        UiNode<?> title = root.findById("title-poster-stage");
        UiNode<?> dock = root.findById("title-primary-surface");
        UiNode<?> util = root.findById("title-utility-bar");
        UiNode<?> meta = root.findById("title-meta-badge");
        if (instant) {
            resetVisual(title);
            resetVisual(dock);
            resetVisual(util);
            resetVisual(meta);
            return;
        }
        motion.animateEntrance(title, 0f, -14f, 0.34f, 0.0f);
        motion.animateEntrance(dock, 0f, 18f, 0.30f, 0.06f);
        motion.animateEntrance(util, 0f, 10f, 0.24f, 0.11f);
        motion.animateEntrance(meta, 0f, 10f, 0.24f, 0.11f);
    }

    private static void resetVisual(UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }

    // =========================================================================
    // PROPOSAL A — CINEMATIC HORIZON (Centered 3D Poster Title + Floating Stage)
    // =========================================================================

    private static Box buildCinematicHorizon(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float pad = compact ? 24f : (dense ? 30f : 38f);
        float titleW = compact ? Math.min(540f, logicalWidth - 48f) : (dense ? 520f : 690f);
        float titleH = titleW / 3.6f;
        float dockW = compact ? Math.min(620f, logicalWidth - 48f) : (dense ? 500f : 600f);

        Box root = Ui.box().id("title-root").fillSize().shadeBackdrop(true);

        // Centered vertical column: 3D Poster Title + tagline pill -> generous sky gap -> frosted Command Stage.
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .alignItems(AlignItems.CENTER)
            .gap(10f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                makeTaglinePill(state.taglineText(), compact ? 12.5f : 14f)
            );

        // Floating frosted acrylic command deck.
        Box heroRow = buildHeroRow(state.heroActions(), compact ? 46f : 54f, compact ? 15f : 16.5f, 10f, compact);

        Box secondaryRow = buildSecondaryHorizontalRow(state.sideActions(), compact ? 36f : 40f, compact ? 12f : 13f);

        SurfacePanel commandStage = Ui.panel()
            .id("title-primary-surface")
            .cornerRadius(6f)
            .width(dockW)
            .padding(compact ? 14f : 18f)
            .gap(compact ? 10f : 12f)
            .children(
                heroRow,
                Ui.divider(),
                secondaryRow
            );

        Box centerColumn = Ui.column()
            .absolute()
            .left(pad)
            .right(pad)
            .top(compact ? 26f : (dense ? 36f : 54f))
            .bottom(compact ? 74f : 86f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.SPACE_BETWEEN)
            .children(posterStage, commandStage);

        // Bottom-left frosted version pill + bottom-right frosted utility dock.
        SurfacePanel metaBadge = makeVersionBadge(state.versionLine())
            .absolute()
            .left(pad)
            .bottom(pad * 0.65f);

        SurfacePanel utilDock = Ui.panel()
            .id("title-utility-bar")
            .cornerRadius(6f)
            .row()
            .padding(6f)
            .gap(6f)
            .alignItems(AlignItems.CENTER)
            .absolute()
            .right(pad)
            .bottom(pad * 0.65f);
        addUtilityIconButtons(utilDock, state.utilityActions(), compact ? 36f : 40f, true);

        return root.children(centerColumn, metaBadge, utilDock);
    }

    // =========================================================================
    // PROPOSAL B — EDITORIAL GLASS RAIL (RMCL Full-Height Frosted Left Sidebar)
    // =========================================================================

    private static Box buildEditorialGlassRail(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float margin = compact ? 16f : 22f;
        float railW = compact ? 236f : (dense ? 248f : 284f);
        float rightAvailW = Math.max(300f, logicalWidth - railW - margin * 3f);
        float titleW = Math.min(compact ? 470f : (dense ? 540f : 690f), rightAvailW - 32f);
        float titleH = titleW / 3.6f;

        Box root = Ui.box().id("title-root").fillSize().shadeBackdrop(true);

        // Left full-height frosted acrylic navigation rail echoing RMCL's sidebar craft.
        Box primaryStack = Ui.column().widthPercent(1f).gap(10f);
        for (int i = 0; i < state.heroActions().size(); i++) {
            TitleAction spec = state.heroActions().get(i);
            primaryStack.add(Ui.button(spec.label())
                .id(spec.id())
                .role(spec.primary() ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .cornerRadius(4f)
                .leadingIcon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(i == 0 ? 16f : 14.5f)
                .iconSize(18f)
                .height(i == 0 ? 52f : 44f)
                .widthPercent(1f)
                .onClick(spec.onInvoke()));
        }

        Box navList = Ui.column().id("title-side-actions").widthPercent(1f).gap(6f);
        for (TitleAction spec : state.sideActions()) {
            navList.add(Ui.subtleButton(spec.label())
                .id(spec.id())
                .cornerRadius(4f)
                .leadingIcon(spec.icon())
                .trailingIcon(IconId.ARROW_RIGHT)
                .alignLeft(true)
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 13f : 14f)
                .iconSize(17f)
                .horizontalPadding(12f)
                .height(compact ? 38f : 44f)
                .widthPercent(1f)
                .onClick(spec.onInvoke()));
        }

        Box railFooter = Ui.row()
            .id("title-utility-bar")
            .widthPercent(1f)
            .justifyContent(AlignContent.SPACE_BETWEEN)
            .alignItems(AlignItems.CENTER)
            .gap(8f);
        Box utilIcons = Ui.row().gap(6f).alignItems(AlignItems.CENTER);
        addUtilityIconButtons(utilIcons, state.utilityActions(), 38f, true);
        railFooter.children(utilIcons);

        SurfacePanel leftRail = Ui.panel()
            .id("title-primary-surface")
            .cornerRadius(6f)
            .absolute()
            .left(margin)
            .top(margin)
            .bottom(margin)
            .width(railW)
            .padding(compact ? 16f : 20f)
            .gap(compact ? 12f : 16f)
            .children(
                Ui.column().gap(4f).children(
                    Ui.label("RODEL UI · MINECRAFT").fontRole(FontRole.UI_BOLD).fontSize(11f).muted(),
                    Ui.label(state.panelHeading()).fontRole(FontRole.UI_BOLD).fontSize(compact ? 16f : 18f)
                ),
                primaryStack,
                Ui.divider(),
                navList,
                Ui.spacer(),
                Ui.divider(),
                railFooter
            );

        // Right 75% unobstructed panoramic canvas with monumental 3D Poster Title centered cleanly.
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .absolute()
            .left(margin * 2f + railW)
            .right(margin)
            .top(margin)
            .bottom(margin + 46f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(16f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                makeTaglinePill(state.taglineText(), compact ? 13f : 14.5f)
            );

        SurfacePanel metaBadge = makeVersionBadge(state.versionLine())
            .absolute()
            .right(margin)
            .bottom(margin);

        return root.children(leftRail, posterStage, metaBadge);
    }

    // =========================================================================
    // PROPOSAL C — ARCHITECTURAL DOCK (Open Panoramic Stage + Bottom Glass Bar)
    // =========================================================================

    private static Box buildArchitecturalDock(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float edge = compact ? 20f : 36f;
        float titleW = compact ? Math.min(540f, logicalWidth - 48f) : (dense ? 560f : 740f);
        float titleH = titleW / 3.6f;

        Box root = Ui.box().id("title-root").fillSize().shadeBackdrop(true);

        // Top-right ultra-clean frosted version & Vulkan badge.
        SurfacePanel metaBadge = makeVersionBadge(state.versionLine())
            .absolute()
            .right(edge)
            .top(compact ? 18f : 26f);

        // Monumental centered 3D Sculpted Poster Title suspended in open panoramic sky.
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .absolute()
            .left(edge)
            .right(edge)
            .top(compact ? 48f : 64f)
            .bottom(compact ? 156f : 136f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(14f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                makeTaglinePill(state.taglineText(), compact ? 13f : 14.5f)
            );

        // Bottom full-span floating Architectural Frosted Glass Dock.
        SurfacePanel dock = Ui.panel()
            .id("title-primary-surface")
            .cornerRadius(6f)
            .absolute()
            .left(edge)
            .right(edge)
            .bottom(compact ? 20f : 28f)
            .padding(compact ? 12f : 14f, compact ? 14f : 18f);

        if (compact) {
            // Compact: clean 2-tier dock (top: hero buttons + utilities; bottom: secondary strip).
            Box topBar = Ui.row().widthPercent(1f).alignItems(AlignItems.CENTER).gap(10f).children(
                buildHeroRow(state.heroActions(), 44f, 14.5f, 8f, true).grow(1f),
                buildUtilityRowNode(state.utilityActions(), 40f, true)
            );
            dock.column().gap(10f).children(
                topBar,
                Ui.divider(),
                buildSecondaryHorizontalRow(state.sideActions(), 36f, 12f)
            );
        } else {
            // Wide / Dense: single serene horizontal architectural ribbon!
            Box heroCluster = Ui.row().gap(10f).alignItems(AlignItems.CENTER);
            for (int i = 0; i < state.heroActions().size(); i++) {
                TitleAction spec = state.heroActions().get(i);
                heroCluster.add(Ui.button(spec.label())
                    .id(spec.id())
                    .role(spec.primary() ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                    .cornerRadius(4f)
                    .leadingIcon(spec.icon())
                    .enabled(spec.enabled())
                    .tooltip(spec.tooltip())
                    .fontSize(dense ? 14f : 15.5f)
                    .iconSize(18f)
                    .horizontalPadding(dense ? 16f : 22f)
                    .height(48f)
                    .minWidth(i == 0 ? (dense ? 150f : 188f) : (dense ? 120f : 142f))
                    .onClick(spec.onInvoke()));
            }

            Box midCluster = Ui.row().id("title-side-actions").grow(1f).gap(6f).alignItems(AlignItems.CENTER).justifyContent(AlignContent.CENTER);
            for (TitleAction spec : state.sideActions()) {
                midCluster.add(Ui.subtleButton(spec.label())
                    .id(spec.id())
                    .cornerRadius(4f)
                    .leadingIcon(spec.icon())
                    .enabled(spec.enabled())
                    .tooltip(spec.tooltip())
                    .fontSize(dense ? 12.5f : 13.5f)
                    .iconSize(16f)
                    .horizontalPadding(dense ? 10f : 14f)
                    .height(44f)
                    .onClick(spec.onInvoke()));
            }

            Box rightCluster = buildUtilityRowNode(state.utilityActions(), 42f, true);

            dock.row()
                .alignItems(AlignItems.CENTER)
                .gap(dense ? 10f : 16f)
                .children(
                    heroCluster,
                    makeVerticalSep(),
                    midCluster,
                    makeVerticalSep(),
                    rightCluster
                );
        }

        return root.children(metaBadge, posterStage, dock);
    }

    // =========================================================================
    // Shared micro-components
    // =========================================================================

    private static Box buildHeroRow(List<TitleAction> actions, float height, float fontSize, float gap, boolean equalSplit) {
        Box row = Ui.row().id("title-hero-actions").widthPercent(1f).gap(gap);
        for (int i = 0; i < actions.size(); i++) {
            TitleAction spec = actions.get(i);
            row.add(Ui.button(spec.label())
                .id(spec.id())
                .role(spec.primary() ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .cornerRadius(4f)
                .leadingIcon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(fontSize)
                .iconSize(Math.min(19f, fontSize + 2f))
                .height(height)
                .grow(equalSplit ? 1f : (i == 0 ? 1.45f : 1f))
                .onClick(spec.onInvoke()));
        }
        return row;
    }

    private static Box buildSecondaryHorizontalRow(List<TitleAction> actions, float height, float fontSize) {
        Box row = Ui.row().id("title-side-actions").widthPercent(1f).gap(6f);
        for (TitleAction spec : actions) {
            row.add(Ui.subtleButton(spec.label())
                .id(spec.id())
                .cornerRadius(4f)
                .leadingIcon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(fontSize)
                .iconSize(15f)
                .horizontalPadding(10f)
                .height(height)
                .grow(1f)
                .onClick(spec.onInvoke()));
        }
        return row;
    }

    private static SurfacePanel makeTaglinePill(String tagline, float fontSize) {
        return Ui.panel()
            .id("title-tagline-pill")
            .cornerRadius(999f)
            .elevatedShadow(false)
            .surfaceAlpha(0.82f)
            .padding(7f, 20f)
            .children(
                Ui.label(tagline)
                    .id("title-tagline")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(fontSize)
                    .align(DrawCommand.TextAlign.CENTER)
            );
    }

    private static SurfacePanel makeVersionBadge(String versionLine) {
        return Ui.panel()
            .id("title-meta-badge")
            .cornerRadius(4f)
            .elevatedShadow(false)
            .surfaceAlpha(0.75f)
            .padding(7f, 12f)
            .children(
                Ui.label(versionLine)
                    .id("title-version")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11.5f)
                    .muted()
            );
    }

    private static Box buildUtilityRowNode(List<TitleAction> utilities, float size, boolean subtle) {
        Box row = Ui.row().id("title-utility-bar").gap(6f).alignItems(AlignItems.CENTER);
        addUtilityIconButtons(row, utilities, size, subtle);
        return row;
    }

    private static void addUtilityIconButtons(UiNode<?> container, List<TitleAction> utilities, float size, boolean subtle) {
        for (TitleAction spec : utilities) {
            BevelButton btn = Ui.iconButton(spec.icon(), spec.tooltip() != null ? spec.tooltip() : spec.label())
                .id(spec.id())
                .role(subtle ? BevelButton.Role.SUBTLE : BevelButton.Role.STANDARD)
                .cornerRadius(4f)
                .enabled(spec.enabled())
                .iconSize(Math.round(size * 0.46f))
                .size(size, size)
                .onClick(spec.onInvoke());
            container.add(btn);
        }
    }

    private static Box makeVerticalSep() {
        return Ui.box().width(1f).height(32f).background(t -> t.edge());
    }
}
