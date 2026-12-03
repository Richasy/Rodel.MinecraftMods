package io.github.richasy.rodel.ui.screens.title;

import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.widget.AtmosphereNode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Three restrained, gallery-grade Title Screen compositions driven by scale contrast,
 * disciplined typography, negative space, 0.0px optical icon-text alignment, and a razor-sharp
 * 3x SSAA procedural 3D carved stone {@code MINECRAFT: JAVA EDITION} wordmark.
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
        return switch (state.layoutVariant().get()) {
            case MONUMENT_CENTER -> buildMonumentCenter(state, density, logicalWidth);
            case SWISS_EDITORIAL -> buildSwissEditorial(state, density, logicalWidth);
            case GALLERY_STAGE -> buildGalleryStage(state, density, logicalWidth);
        };
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        if (root == null || motion == null) {
            return;
        }
        UiNode<?> title = root.findById("title-poster-stage");
        UiNode<?> primary = root.findById("title-primary-surface");
        UiNode<?> util = root.findById("title-utility-bar");
        UiNode<?> meta = root.findById("title-meta-badge");
        if (instant) {
            resetVisual(title);
            resetVisual(primary);
            resetVisual(util);
            resetVisual(meta);
            return;
        }
        motion.animateEntrance(title, 0f, -12f, 0.34f, 0.0f);
        motion.animateEntrance(primary, 0f, 16f, 0.30f, 0.05f);
        motion.animateEntrance(util, 0f, 8f, 0.24f, 0.10f);
        motion.animateEntrance(meta, 0f, 8f, 0.24f, 0.10f);
    }

    private static void resetVisual(UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }

    // =========================================================================
    // PROPOSAL 1 — MONUMENT CENTER (Centered Editorial Poster + Pure Typo Nav)
    // =========================================================================

    private static Box buildMonumentCenter(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float pad = compact ? 28f : 44f;
        float titleW = compact ? Math.min(580f, logicalWidth - 48f) : (dense ? 600f : 780f);
        float titleH = titleW * (640f / 2400f);

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode scrim = Ui.atmosphere().absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xC8090C0F, 0xFFFFFF, 0f);

        // Top-center monumental 3D carved stone MINECRAFT + JAVA EDITION wordmark + quiet hairline tagline.
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .alignItems(AlignItems.CENTER)
            .gap(14f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                Ui.label(state.taglineText())
                    .id("title-tagline")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(compact ? 13f : 14.5f)
                    .color(t -> 0xCCE8E6E0)
            );

        // Primary action pair: crisp warm-ivory solid CTA + restrained 1px matte frosted secondary.
        Box heroRow = Ui.row().alignItems(AlignItems.CENTER).justifyContent(AlignContent.CENTER).gap(12f);
        for (int i = 0; i < state.heroActions().size(); i++) {
            TitleAction spec = state.heroActions().get(i);
            boolean primary = spec.primary();
            heroRow.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(primary ? Variant.PRIMARY_SOLID : Variant.MATTE_OUTLINE)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(primary ? 16f : 15f)
                .iconSize(16f)
                .width(primary ? (compact ? 210f : 244f) : (compact ? 164f : 186f))
                .height(compact ? 46f : 50f)
                .onClick(spec.onInvoke()));
        }

        // Frameless horizontal typographic nav strip — zero redundant boxes!
        Box secondaryRow = Ui.row()
            .id("title-side-actions")
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(compact ? 4f : 8f);
        for (int i = 0; i < state.sideActions().size(); i++) {
            TitleAction spec = state.sideActions().get(i);
            if (i > 0) {
                secondaryRow.add(Ui.box().width(1f).height(14f).background(t -> 0x38FFFFFF));
            }
            secondaryRow.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.TYPO_HORIZONTAL)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 13f : 14f)
                .iconSize(15f)
                .height(38f)
                .onClick(spec.onInvoke()));
        }

        Box commandCluster = Ui.column()
            .id("title-primary-surface")
            .alignItems(AlignItems.CENTER)
            .gap(18f)
            .children(heroRow, secondaryRow);

        Box stage = Ui.column()
            .absolute()
            .left(pad)
            .right(pad)
            .top(compact ? 46f : (dense ? 50f : 72f))
            .bottom(compact ? 64f : 76f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.SPACE_BETWEEN)
            .children(posterStage, commandCluster);

        // Quiet editorial corner metadata & minimal icon utilities.
        Box meta = Ui.row()
            .id("title-meta-badge")
            .absolute()
            .left(pad)
            .bottom(compact ? 20f : 28f)
            .children(
                Ui.label(state.versionLine())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12f)
                    .color(t -> 0x99E5E3DD)
            );

        Box util = buildMinimalUtilityRow(state.utilityActions())
            .absolute()
            .right(pad)
            .bottom(compact ? 14f : 20f);

        return root.children(scrim, stage, meta, util);
    }

    // =========================================================================
    // PROPOSAL 2 — SWISS EDITORIAL (Asymmetric Left Large-Type + Open Vista)
    // =========================================================================

    private static Box buildSwissEditorial(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float leftPad = compact ? 28f : 56f;
        float colW = compact ? 268f : (dense ? 290f : 340f);
        float rightAvail = Math.max(320f, logicalWidth - leftPad - colW - 72f);
        float titleW = Math.min(compact ? 440f : (dense ? 540f : 720f), rightAvail);
        float titleH = titleW * (640f / 2400f);

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode scrim = Ui.atmosphere().absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xD80A0D10, 0xFFFFFF, 1f);

        // Build Swiss editorial vertical menu: solid warm-ivory anchor + large clean SemiBold typographic links.
        TitleAction primary = state.heroActions().getFirst();
        EditorialButton primaryBar = Ui.editorialButton(primary.label())
            .id(primary.id())
            .variant(Variant.PRIMARY_SOLID)
            .icon(primary.icon())
            .metaRight("ENTER WORLD")
            .enabled(primary.enabled())
            .tooltip(primary.tooltip())
            .fontSize(compact ? 16f : 18f)
            .iconSize(17f)
            .height(compact ? 48f : 54f)
            .widthPercent(1f)
            .onClick(primary.onInvoke());

        List<TitleAction> rest = new ArrayList<>();
        for (int i = 1; i < state.heroActions().size(); i++) {
            rest.add(state.heroActions().get(i));
        }
        rest.addAll(state.sideActions());

        Box navStack = Ui.column().id("title-side-actions").widthPercent(1f).gap(compact ? 4f : 6f);
        for (TitleAction spec : rest) {
            navStack.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.TYPO_VERTICAL)
                .icon(spec.icon())
                .metaRight(editorialHint(spec.id()))
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 15f : 17f)
                .iconSize(16f)
                .height(compact ? 40f : 46f)
                .widthPercent(1f)
                .onClick(spec.onInvoke()));
        }

        Box leftCol = Ui.column()
            .id("title-primary-surface")
            .absolute()
            .left(leftPad)
            .top(compact ? 28f : 46f)
            .bottom(compact ? 24f : 38f)
            .width(colW)
            .gap(compact ? 14f : 20f)
            .children(
                Ui.column().id("title-meta-badge").gap(10f).widthPercent(1f).children(
                    Ui.label(state.versionLine().toUpperCase())
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(11f)
                        .color(t -> 0xB8E5E3DD),
                    Ui.box().widthPercent(1f).height(1f).background(t -> 0x33FFFFFF)
                ),
                Ui.spacer(),
                primaryBar,
                Ui.box().widthPercent(1f).height(1f).background(t -> 0x22FFFFFF),
                navStack,
                Ui.spacer(),
                buildMinimalUtilityRow(state.utilityActions())
            );

        // Unobstructed right 62% panoramic gallery hosting the crisp 3D MINECRAFT stone title.
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .absolute()
            .left(leftPad + colW + (compact ? 24f : 48f))
            .right(compact ? 24f : 48f)
            .top(compact ? 28f : 46f)
            .bottom(compact ? 28f : 46f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(16f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                Ui.label(state.taglineText())
                    .id("title-tagline")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(compact ? 13f : 14.5f)
                    .color(t -> 0xCCE8E6E0)
            );

        return root.children(scrim, leftCol, posterStage);
    }

    // =========================================================================
    // PROPOSAL 3 — GALLERY STAGE (82% Unobstructed Vista + Sleek 68px Bottom Bar)
    // =========================================================================

    private static Box buildGalleryStage(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float titleW = compact ? Math.min(580f, logicalWidth - 48f) : (dense ? 620f : 800f);
        float titleH = titleW * (640f / 2400f);

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode scrim = Ui.atmosphere().absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xB8090C0F, 0xFFFFFF, 2f);

        // Full 82% open gallery vista for the live 3D Minecraft world + monumental 3D carved stone wordmark.
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .absolute()
            .left(24f)
            .right(24f)
            .top(compact ? 36f : 56f)
            .bottom(compact ? 128f : 92f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(14f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                Ui.label(state.taglineText())
                    .id("title-tagline")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(compact ? 13f : 14.5f)
                    .color(t -> 0xCCE8E6E0)
            );

        // Sleek full-width frosted charcoal architectural bottom ribbon (Dual-Kawase glass, 1px top hairline).
        SurfacePanel bar = Ui.panel()
            .id("title-primary-surface")
            .cornerRadius(0f)
            .elevatedShadow(false)
            .surfaceAlpha(0.92f)
            .absolute()
            .left(0f)
            .right(0f)
            .bottom(0f)
            .padding(compact ? 10f : 12f, compact ? 18f : 36f);

        Box heroGroup = Ui.row().alignItems(AlignItems.CENTER).gap(10f);
        for (TitleAction spec : state.heroActions()) {
            boolean primary = spec.primary();
            heroGroup.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(primary ? Variant.PRIMARY_SOLID : Variant.MATTE_OUTLINE)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(14.5f)
                .iconSize(15f)
                .width(primary ? (compact ? 150f : 172f) : (compact ? 126f : 140f))
                .height(42f)
                .onClick(spec.onInvoke()));
        }

        Box midNav = Ui.row()
            .id("title-side-actions")
            .grow(1f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(compact ? 2f : 6f);
        for (TitleAction spec : state.sideActions()) {
            midNav.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.TYPO_HORIZONTAL)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 12.5f : 13.5f)
                .iconSize(15f)
                .height(40f)
                .onClick(spec.onInvoke()));
        }

        Box rightGroup = Ui.row().alignItems(AlignItems.CENTER).gap(14f).children(
            Ui.label(state.versionLine())
                .id("title-meta-badge")
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(11.5f)
                .color(t -> 0x99E5E3DD),
            Ui.box().width(1f).height(20f).background(t -> 0x33FFFFFF),
            buildMinimalUtilityRow(state.utilityActions())
        );

        if (compact) {
            bar.column().gap(8f).children(
                Ui.row().widthPercent(1f).justifyContent(AlignContent.SPACE_BETWEEN).alignItems(AlignItems.CENTER).children(heroGroup, buildMinimalUtilityRow(state.utilityActions())),
                midNav
            );
        } else {
            bar.row().height(44f).alignItems(AlignItems.CENTER).gap(18f).children(heroGroup, midNav, rightGroup);
        }

        return root.children(scrim, posterStage, bar);
    }

    private static Box buildMinimalUtilityRow(List<TitleAction> utilities) {
        Box row = Ui.row().id("title-utility-bar").gap(4f).alignItems(AlignItems.CENTER);
        for (TitleAction spec : utilities) {
            row.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.MINIMAL_ICON)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip() != null ? spec.tooltip() : spec.label())
                .size(36f, 36f)
                .iconSize(17f)
                .onClick(spec.onInvoke()));
        }
        return row;
    }

    private static String editorialHint(String id) {
        return switch (id) {
            case "multiplayer" -> "SERVERS";
            case "realms" -> "REALMS";
            case "options" -> "SETTINGS";
            case "quit" -> "EXIT";
            case "mods" -> "MODS";
            default -> "SOCIAL";
        };
    }
}
