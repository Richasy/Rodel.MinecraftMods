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
import io.github.richasy.rodel.ui.core.widget.EditorialNavGroup;
import io.github.richasy.rodel.ui.core.widget.PosterTitleNode;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Three restrained, gallery-grade Title Screen compositions featuring {@code SWISS_EDITORIAL}
 * as the signature default with true progressive variable-radius side blur, magnetic gliding
 * navigation rail, staggered architectural motion choreography, 0.0px optical icon-text alignment,
 * and a monumental 16x SSAA beveled 3D carved stone {@code MINECRAFT: JAVA EDITION} wordmark.
 */
public final class TitleScreenView {
    private static final float POSTER_ASPECT_H_OVER_W = 840f / 2880f;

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
        UiNode<?> atmos = root.findById("title-atmosphere");
        if (atmos instanceof AtmosphereNode an) {
            an.playCurtainEntrance(instant);
        }
        UiNode<?> posterNode = root.findById("title-3d-poster");
        if (posterNode instanceof PosterTitleNode pn) {
            pn.playSpatialEntrance(instant);
        }

        UiNode<?> titleStage = root.findById("title-poster-stage");
        UiNode<?> tagline = root.findById("title-tagline");
        UiNode<?> primary = root.findById("title-primary-surface");
        UiNode<?> meta = root.findById("title-meta-badge");
        UiNode<?> util = root.findById("title-utility-bar");
        UiNode<?> sideNav = root.findById("title-side-actions");
        UiNode<?> sp = root.findById("singleplayer");

        if (instant) {
            resetVisual(titleStage);
            resetVisual(tagline);
            resetVisual(primary);
            resetVisual(meta);
            resetVisual(util);
            resetVisual(sp);
            if (sideNav != null) {
                for (UiNode<?> child : sideNav.children()) {
                    resetVisual(child);
                }
            }
            return;
        }

        // Rich staggered architectural entrance choreography!
        if (sideNav instanceof EditorialNavGroup) {
            // Swiss Editorial cascade: header -> CTA -> staggered nav rows -> utilities + spatial 3D logo settle.
            motion.animateEntrance(meta, -14f, 0f, 0.36f, 0.03f);
            motion.animateEntrance(sp, -24f, 0f, 0.42f, 0.08f);
            float delay = 0.13f;
            for (UiNode<?> child : sideNav.children()) {
                motion.animateEntrance(child, -20f, 0f, 0.38f, delay);
                delay += 0.055f;
            }
            motion.animateEntrance(util, 0f, 10f, 0.34f, delay + 0.02f);
            motion.animateEntrance(titleStage, 18f, -10f, 0.56f, 0.06f);
            motion.animateEntrance(tagline, 0f, 12f, 0.40f, 0.28f);
        } else {
            motion.animateEntrance(titleStage, 0f, -14f, 0.44f, 0.0f);
            motion.animateEntrance(tagline, 0f, 10f, 0.36f, 0.16f);
            motion.animateEntrance(primary, 0f, 18f, 0.38f, 0.08f);
            motion.animateEntrance(util, 0f, 10f, 0.30f, 0.16f);
            motion.animateEntrance(meta, 0f, 10f, 0.30f, 0.16f);
        }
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
        float titleW = compact ? Math.min(660f, logicalWidth - 36f) : (dense ? 720f : Math.min(920f, logicalWidth - 120f));
        float titleH = titleW * POSTER_ASPECT_H_OVER_W;

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode scrim = Ui.atmosphere().id("title-atmosphere").absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xB8090D12, 0xFFFFFF, 0f);

        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .alignItems(AlignItems.CENTER)
            .gap(6f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                Ui.panel()
                    .id("title-tagline")
                    .padding(5f, 16f)
                    .cornerRadius(999f)
                    .elevatedShadow(false)
                    .surfaceAlpha(0.58f)
                    .children(
                        Ui.label(state.taglineText())
                            .fontRole(FontRole.UI_REGULAR)
                            .fontSize(compact ? 12.5f : 13.5f)
                            .color(t -> t.isLight() ? 0xEE141B22 : 0xF0F4F2EC)
                    )
            );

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
                .width(primary ? (compact ? 210f : 248f) : (compact ? 164f : 188f))
                .height(compact ? 46f : 50f)
                .onClick(spec.onInvoke()));
        }

        Box secondaryRow = Ui.row()
            .id("title-side-actions")
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(compact ? 4f : 8f);
        for (int i = 0; i < state.sideActions().size(); i++) {
            TitleAction spec = state.sideActions().get(i);
            if (i > 0) {
                secondaryRow.add(Ui.box().width(1f).height(14f).background(t -> t.isLight() ? 0x33141B22 : 0x38FFFFFF));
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
            .gap(16f)
            .children(heroRow, secondaryRow);

        Box stage = Ui.column()
            .absolute()
            .left(pad)
            .right(pad)
            .top(compact ? 34f : (dense ? 36f : 52f))
            .bottom(compact ? 60f : 72f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.SPACE_BETWEEN)
            .children(posterStage, commandCluster);

        Box meta = Ui.row()
            .id("title-meta-badge")
            .absolute()
            .left(pad)
            .bottom(compact ? 20f : 26f)
            .children(
                Ui.label(state.versionLine())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12f)
                    .color(t -> t.isLight() ? 0xAA182028 : 0xAAE5E3DD)
            );

        Box util = buildMinimalUtilityRow(state.utilityActions())
            .absolute()
            .right(pad)
            .bottom(compact ? 14f : 18f);

        return root.children(scrim, stage, meta, util);
    }

    // =========================================================================
    // PROPOSAL 2 — SWISS EDITORIAL (Signature Default · Progressive Blur + Rich Motion)
    // =========================================================================

    private static Box buildSwissEditorial(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float leftPad = compact ? 24f : 50f;
        float colW = compact ? 256f : (dense ? 276f : 326f);
        float stageGap = compact ? 16f : 28f;
        float rightMargin = compact ? 18f : 36f;
        float rightAvail = Math.max(360f, logicalWidth - leftPad - colW - stageGap - rightMargin);
        // Monumental, commanding 3D carved stone wordmark spanning nearly the entire right panoramic stage!
        float titleW = Math.min(compact ? 520f : (dense ? 620f : 860f), rightAvail * 0.96f);
        float titleH = titleW * POSTER_ASPECT_H_OVER_W;

        Box root = Ui.box().id("title-root").fillSize();
        // Drives the true 4-level Vulkan Progressive Variable-Radius Blur Gradient across x ∈ [0.00 .. 0.56]!
        AtmosphereNode scrim = Ui.atmosphere().id("title-atmosphere").absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xC4080D14, 0xFFFFFF, 1f);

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

        // Shared magnetic gliding spring rail + frosted slab behind the vertical Swiss navigation stack!
        EditorialNavGroup navStack = Ui.editorialNavGroup().id("title-side-actions").widthPercent(1f).gap(compact ? 4f : 6f);
        for (TitleAction spec : rest) {
            navStack.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.TYPO_VERTICAL)
                .managedRail(true)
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
            .top(compact ? 26f : 42f)
            .bottom(compact ? 22f : 34f)
            .width(colW)
            .gap(compact ? 14f : 18f)
            .children(
                Ui.column().id("title-meta-badge").gap(8f).widthPercent(1f).children(
                    Ui.label(state.versionLine().toUpperCase())
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(11f)
                        .color(t -> t.isLight() ? 0xBB161E26 : 0xCCF0EDE6),
                    Ui.box().widthPercent(1f).height(1f).background(t -> t.isLight() ? 0x33141B22 : 0x40FFFFFF),
                    Ui.label(state.taglineText())
                        .id("title-tagline")
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(compact ? 12.5f : 13.5f)
                        .color(t -> t.isLight() ? 0xAA182028 : 0xBBE8E5DD)
                ),
                Ui.spacer(),
                primaryBar,
                Ui.box().widthPercent(1f).height(1f).background(t -> t.isLight() ? 0x22141B22 : 0x26FFFFFF),
                navStack,
                Ui.spacer(),
                Ui.row().widthPercent(1f).alignItems(AlignItems.CENTER).justifyContent(AlignContent.SPACE_BETWEEN).children(
                    buildMinimalUtilityRow(state.utilityActions()),
                    Ui.label("F7 · F8")
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(10.5f)
                        .color(t -> t.isLight() ? 0x77161E26 : 0x77E8E5DD)
                )
            );

        // Open scenic alpine-fjord gallery stage crowning the monumental 16x SSAA 3D stone MINECRAFT wordmark
        // high across the sunlit peaks so the entire cascading waterfall, lake, and cozy cottage remain unobstructed!
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .absolute()
            .left(leftPad + colW + stageGap)
            .right(rightMargin)
            .top(compact ? 18f : 28f)
            .bottom(compact ? 24f : 44f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.FLEX_START)
            .padding(compact ? 12f : 24f, 0f, 0f, 0f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH)
            );

        return root.children(scrim, leftCol, posterStage);
    }

    // =========================================================================
    // PROPOSAL 3 — GALLERY STAGE (82% Unobstructed Vista + Sleek 68px Bottom Bar)
    // =========================================================================

    private static Box buildGalleryStage(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float titleW = compact ? Math.min(660f, logicalWidth - 36f) : (dense ? 740f : Math.min(940f, logicalWidth - 100f));
        float titleH = titleW * POSTER_ASPECT_H_OVER_W;

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode scrim = Ui.atmosphere().id("title-atmosphere").absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xA8090C0F, 0xFFFFFF, 2f);

        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .absolute()
            .left(20f)
            .right(20f)
            .top(compact ? 24f : 34f)
            .bottom(compact ? 124f : 90f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.FLEX_START)
            .padding(compact ? 16f : 28f, 0f, 0f, 0f)
            .gap(6f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                Ui.panel()
                    .id("title-tagline")
                    .padding(5f, 16f)
                    .cornerRadius(999f)
                    .elevatedShadow(false)
                    .surfaceAlpha(0.58f)
                    .children(
                        Ui.label(state.taglineText())
                            .fontRole(FontRole.UI_REGULAR)
                            .fontSize(compact ? 12.5f : 13.5f)
                            .color(t -> t.isLight() ? 0xEE141B22 : 0xF0F4F2EC)
                    )
            );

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
                .color(t -> t.isLight() ? 0xAA161E26 : 0x99E5E3DD),
            Ui.box().width(1f).height(20f).background(t -> t.isLight() ? 0x33141B22 : 0x33FFFFFF),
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
