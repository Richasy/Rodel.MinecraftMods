package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.Flyout;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LanguageRowNode;
import io.github.richasy.rodel.ui.screens.settings.LanguageEntryModel;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Three restrained, gallery-grade Title Screen compositions featuring {@code SWISS_EDITORIAL}
 * as the signature default with true progressive variable-radius side blur, magnetic gliding
 * navigation rail, staggered architectural motion choreography, 0.0px optical icon-text alignment,
 * and a monumental 16x SSAA beveled 3D carved stone {@code MINECRAFT: JAVA EDITION} wordmark.
 */
public final class TitleScreenView {
    public static final String LANGUAGE_FLYOUT_ID = "title-language-flyout";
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
            case SIDEBAR -> buildSidebar(state, density);
            case CENTERED -> buildCentered(state, density, logicalWidth);
        };
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        if (root == null || motion == null) {
            return;
        }
        UiNode<?> atmos = root.findById("title-atmosphere");
        if (atmos instanceof ProgressiveAtmosphereNode an) {
            an.playCurtainEntrance(instant);
        }
        UiNode<?> posterNode = root.findById("title-3d-poster");
        if (posterNode instanceof TitlePosterNode pn) {
            pn.playSpatialEntrance(instant);
        }

        UiNode<?> titleStage = root.findById("title-poster-stage");
        UiNode<?> tagline = root.findById("title-tagline");
        UiNode<?> primary = root.findById("title-primary-surface");
        UiNode<?> meta = root.findById("title-meta-badge");
        UiNode<?> util = root.findById("title-utility-bar");
        UiNode<?> sideNav = root.findById("title-sidebar-nav");
        if (sideNav == null) {
            sideNav = root.findById("title-side-actions");
        }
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

        // Crisp, fast architectural entrance choreography!
        if (sideNav != null && root.findById("title-primary-surface") != null && sideNav.children().size() > 0
            && sideNav.children().getFirst() instanceof EditorialButton) {
            if ("title-sidebar-nav".equals(sideNav.id())) {
                motion.animateEntrance(titleStage, -14f, -4f, 0.34f, 0.0f);
                motion.animateEntrance(meta, -10f, 0f, 0.28f, 0.03f);
                motion.animateEntrance(sp, -16f, 0f, 0.30f, 0.06f);
                float delay = 0.09f;
                for (UiNode<?> child : sideNav.children()) {
                    motion.animateEntrance(child, -14f, 0f, 0.26f, delay);
                    delay += 0.035f;
                }
                motion.animateEntrance(util, 0f, 8f, 0.24f, delay);
                return;
            }
        }
        motion.animateEntrance(titleStage, 0f, -14f, 0.36f, 0.0f);
        motion.animateEntrance(tagline, 0f, 8f, 0.28f, 0.12f);
        motion.animateEntrance(primary, 0f, 14f, 0.30f, 0.06f);
        motion.animateEntrance(util, 0f, 8f, 0.24f, 0.12f);
        motion.animateEntrance(meta, 0f, 8f, 0.24f, 0.12f);
    }

    /**
     * Plays a seamless reverse transition when returning from a full-screen blurred workbench
     * (such as Settings): smoothly retracts the full-screen frost back into the Title layout
     * while softly materializing the 3D title crown and navigation controls.
     */
    public static void playReturnFromFullscreenBlur(
        Box root,
        MotionController motion,
        float startCurtain,
        boolean instant
    ) {
        boolean snap = instant || motion.isReducedMotion();
        UiNode<?> atmos = root.findById("title-atmosphere");
        if (atmos instanceof ProgressiveAtmosphereNode an) {
            an.playRetractFromFullscreen(startCurtain, snap);
        }
        UiNode<?> titleStage = root.findById("title-poster-stage");
        UiNode<?> primary = root.findById("title-primary-surface");
        UiNode<?> meta = root.findById("title-meta-badge");
        UiNode<?> util = root.findById("title-utility-bar");
        boolean isSidebar = root.findById("title-sidebar-nav") != null;
        if (snap) {
            motion.clear();
            resetVisual(titleStage);
            resetVisual(primary);
            resetVisual(meta);
            resetVisual(util);
            return;
        }
        if (isSidebar) {
            // In SIDEBAR layout, title-primary-surface owns the whole left column; animate once to avoid stacked opacity.
            motion.animateEntrance(primary, -8f, 0f, 0.24f, 0.02f);
        } else {
            motion.animateEntrance(titleStage, 0f, -8f, 0.28f, 0.02f);
            motion.animateEntrance(primary, 0f, 10f, 0.26f, 0.04f);
            motion.animateEntrance(meta, 0f, 6f, 0.22f, 0.05f);
            motion.animateEntrance(util, 0f, 6f, 0.22f, 0.05f);
        }
    }

    private static void resetVisual(@Nullable UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }

    // =========================================================================
    // STYLE 1 — SIDEBAR (Default · Top-Anchored 3D Logo + Progressive Blur + 100% Open 4K Vista)
    // =========================================================================

    private static Box buildSidebar(TitleScreenState state, Density density) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float leftPad = compact ? 24f : 44f;
        float colW = compact ? 276f : (dense ? 304f : 356f);
        // Logo sits cleanly atop the sidebar at bold authoritative column width, leaving the entire right 4K vista 100% open!
        float titleW = colW + (compact ? 6f : 16f);
        float titleH = titleW * POSTER_ASPECT_H_OVER_W;

        Box root = Ui.box().id("title-root").fillSize();
        // True 4-level Vulkan Progressive Variable-Radius Blur Gradient smoothly ramping 30px -> 0px across the left rail!
        ProgressiveAtmosphereNode scrim = new ProgressiveAtmosphereNode().id("title-atmosphere").absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xC6080D14, 0xFFFFFF, 1f);

        // Top-of-sidebar 3D carved stone MINECRAFT: JAVA EDITION logo crown.
        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .children(
                new TitlePosterNode().id("title-3d-poster").preferredSize(titleW, titleH)
            );

        Box metaHeader = Ui.column().id("title-meta-badge").gap(8f).widthPercent(1f).alignItems(FlexAlign.CENTER).children(
            Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
            Ui.label(state.versionLine().toUpperCase(Locale.ROOT))
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(11f)
                .color(t -> t.semantics().editorialInk())
        );

        TitleAction primary = state.heroActions().getFirst();
        EditorialButton primaryBar = Ui.editorialButton(primary.label())
            .id(primary.id())
            .variant(Variant.PRIMARY_SOLID)
            .icon(primary.icon())
            .metaRight("ENTER WORLD")
            .enabled(primary.enabled())
            .tooltip(primary.tooltip())
            .fontSize(compact ? 16f : 17.5f)
            .iconSize(17f)
            .height(compact ? 46f : 52f)
            .widthPercent(1f)
            .onClick(primary.onInvoke());

        List<TitleAction> rest = new ArrayList<>();
        for (int i = 1; i < state.heroActions().size(); i++) {
            rest.add(state.heroActions().get(i));
        }
        rest.addAll(state.sideActions());

        // Direct zero-latency vertical navigation stack: every row locks instantly under the pointer!
        Box navStack = Ui.column().id("title-sidebar-nav").widthPercent(1f).gap(compact ? 3f : 5f);
        for (TitleAction spec : rest) {
            navStack.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.TYPO_VERTICAL)
                .critical("quit".equals(spec.id()))
                .icon(spec.icon())
                .metaRight(editorialHint(spec.id()))
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 14.5f : 16.5f)
                .iconSize(16.5f)
                .height(compact ? 38f : 44f)
                .widthPercent(1f)
                .onClick(spec.onInvoke()));
        }

        Box leftCol = Ui.column()
            .id("title-primary-surface")
            .absolute()
            .left(leftPad)
            .top(compact ? 22f : 34f)
            .bottom(compact ? 18f : 28f)
            .width(colW)
            .gap(compact ? 10f : 14f)
            .children(
                posterStage,
                metaHeader,
                Ui.spacer(),
                primaryBar,
                Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
                navStack,
                Ui.spacer(),
                Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).justifyContent(Justify.SPACE_BETWEEN).children(
                    buildMinimalUtilityRow(state, colW),
                    Ui.label("F7 · F8")
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(10.5f)
                        .color(t -> t.semantics().editorialMeta())
                )
            );

        return root.children(scrim, leftCol);
    }

    // =========================================================================
    // STYLE 2 — CENTERED (Monumental Giant 3D Logo + Symmetrical Bottom Commands)
    // =========================================================================

    private static Box buildCentered(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float pad = compact ? 28f : 44f;
        float titleW = compact ? Math.min(680f, logicalWidth - 36f) : (dense ? 740f : Math.min(940f, logicalWidth - 100f));
        float titleH = titleW * POSTER_ASPECT_H_OVER_W;

        Box root = Ui.box().id("title-root").fillSize();
        ProgressiveAtmosphereNode scrim = new ProgressiveAtmosphereNode().id("title-atmosphere").absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xB8090D12, 0xFFFFFF, 0f);

        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .alignItems(FlexAlign.CENTER)
            .children(
                new TitlePosterNode().id("title-3d-poster").preferredSize(titleW, titleH)
            );

        Box heroRow = Ui.row().alignItems(FlexAlign.CENTER).justifyContent(Justify.CENTER).gap(12f);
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
                .iconSize(16.5f)
                .width(primary ? (compact ? 210f : 248f) : (compact ? 164f : 188f))
                .height(compact ? 46f : 50f)
                .onClick(spec.onInvoke()));
        }

        Box secondaryRow = Ui.row()
            .id("title-side-actions")
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(compact ? 4f : 8f);
        for (int i = 0; i < state.sideActions().size(); i++) {
            TitleAction spec = state.sideActions().get(i);
            if (i > 0) {
                secondaryRow.add(Ui.box().width(1f).height(14f).background(t -> t.semantics().divider()));
            }
            secondaryRow.add(Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.TYPO_HORIZONTAL)
                .hoverUnderline(true)
                .critical("quit".equals(spec.id()))
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 13f : 14f)
                .iconSize(15.5f)
                .height(38f)
                .onClick(spec.onInvoke()));
        }

        Box commandCluster = Ui.column()
            .id("title-primary-surface")
            .alignItems(FlexAlign.CENTER)
            .gap(16f)
            .children(heroRow, secondaryRow);

        Box stage = Ui.column()
            .absolute()
            .left(pad)
            .right(pad)
            .top(compact ? 32f : (dense ? 34f : 48f))
            .bottom(compact ? 58f : 70f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(posterStage, commandCluster);

        Box meta = Ui.row()
            .id("title-meta-badge")
            .absolute()
            .left(0f)
            .right(0f)
            .bottom(compact ? 18f : 24f)
            .justifyContent(Justify.CENTER)
            .children(
                Ui.label(state.versionLine().toUpperCase(Locale.ROOT))
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11f)
                    .color(t -> t.semantics().editorialInk())
            );

        Box util = buildMinimalUtilityRow(state, 356f)
            .absolute()
            .right(pad)
            .bottom(compact ? 14f : 18f);

        return root.children(scrim, stage, meta, util);
    }

    private static Box buildMinimalUtilityRow(TitleScreenState state, float preferredFlyoutWidth) {
        Box row = Ui.row().id("title-utility-bar").gap(4f).alignItems(FlexAlign.CENTER);
        for (TitleAction spec : state.utilityActions()) {
            EditorialButton btn = Ui.editorialButton(spec.label())
                .id(spec.id())
                .variant(Variant.MINIMAL_ICON)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip() != null ? spec.tooltip() : spec.label())
                .size(36f, 36f)
                .iconSize(17f);
            if ("language".equals(spec.id()) && !state.languages().isEmpty()) {
                btn.onClick(() -> {
                    if (spec.onInvoke() != null) {
                        spec.onInvoke().run();
                    }
                    openLanguageFlyout(btn, state, preferredFlyoutWidth);
                });
            } else {
                btn.onClick(spec.onInvoke());
            }
            row.add(btn);
        }
        return row;
    }

    private static void openLanguageFlyout(
        UiNode<?> anchorButton,
        TitleScreenState state,
        float preferredWidth
    ) {
        UiRoot uiRoot = anchorButton.root();
        if (uiRoot == null) {
            return;
        }
        if (uiRoot.overlays().isOpen(LANGUAGE_FLYOUT_ID)) {
            uiRoot.overlays().dismiss(LANGUAGE_FLYOUT_ID);
            return;
        }

        TitleLanguageStrings strings = state.languageStrings();
        UiNode<?> rootNode = uiRoot.rootNode();
        float viewportW = rootNode != null && rootNode.bounds().width() > 1f ? rootNode.bounds().width() : 1280f;
        float viewportH = rootNode != null && rootNode.bounds().height() > 1f ? rootNode.bounds().height() : 720f;
        float flyoutW = Math.max(272f, Math.min(preferredWidth, viewportW - 24f));
        float listH = Math.max(176f, Math.min(316f, viewportH - 224f));

        List<LanguageRowNode> languageRows = new ArrayList<>(state.languages().size());
        Box listColumn = Ui.column()
            .id("title-language-list")
            .widthPercent(1f)
            .shrink(0f)
            .gap(4f)
            .padding(0f, 1f, 10f, 1f);

        for (LanguageEntryModel lang : state.languages()) {
            LanguageRowNode rowNode = new LanguageRowNode(
                lang,
                state.selectedLanguageCode()::get,
                code -> {
                    uiRoot.overlays().dismiss(LANGUAGE_FLYOUT_ID);
                    state.invokeSelectLanguage(code);
                },
                strings.activeBadge(),
                true
            );
            rowNode.id("title-language-row-" + sanitizeId(lang.code()));
            listColumn.add(rowNode);
            languageRows.add(rowNode);
        }

        EmptyState emptyState = Ui.emptyState(
            IconId.SEARCH,
            strings.noResultsTitle(),
            strings.noResultsDescription()
        ).id("title-language-empty").framed(false);
        emptyState.visible(false);
        listColumn.add(emptyState);

        ScrollArea listScroll = Ui.scrollArea()
            .id("title-language-scroll")
            .widthPercent(1f)
            .height(listH)
            .shrink(0f)
            .children(listColumn);

        Runnable[] applyFilterRef = new Runnable[1];
        TextInput filterInput = Ui.searchBox(strings.filterPlaceholder())
            .id("title-language-filter")
            .frosted(true)
            .grow(1f)
            .minWidth(0f)
            .height(32f);

        Runnable applyFilter = () -> {
            String query = filterInput.text().trim().toLowerCase(Locale.ROOT);
            int visibleCount = 0;
            for (LanguageRowNode row : languageRows) {
                boolean match = row.model().matchesQuery(query);
                row.visible(match);
                row.highlighted(false);
                if (match) {
                    visibleCount++;
                }
            }
            emptyState.visible(visibleCount == 0);
            listScroll.setScrollY(0f);
        };
        applyFilterRef[0] = applyFilter;
        filterInput.onChange(ignored -> applyFilter.run());

        EditorialButton locateButton = Ui.editorialButton(strings.locateCurrentTooltip())
            .id("title-language-locate")
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.LOCATE)
            .tooltip(strings.locateCurrentTooltip())
            .size(32f, 32f)
            .iconSize(16f)
            .shrink(0f)
            .onClick(() -> {
                LanguageRowNode activeRow = findActiveLanguageRow(languageRows, state.selectedLanguageCode().get());
                if (activeRow == null) {
                    return;
                }
                if (!activeRow.isVisible() || !filterInput.text().isEmpty()) {
                    filterInput.clear();
                    applyFilterRef[0].run();
                }
                listScroll.scrollIntoViewCentered(activeRow, true, 220f);
            });

        Box toolbar = Ui.row()
            .id("title-language-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f)
            .alignItems(FlexAlign.CENTER)
            .children(filterInput, locateButton);

        Box footerRule = Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.isHighContrast() ? t.edge() : t.semantics().divider());

        BevelButton moreSettingsButton = Ui.button(strings.moreSettingsLabel())
            .id("title-language-more-settings")
            .subtle()
            .flat(true)
            .alignLeft(true)
            .leadingIcon(IconId.FONT)
            .trailingIcon(IconId.CHEVRON_RIGHT)
            .fontSize(12.5f)
            .iconSize(14.5f)
            .height(34f)
            .horizontalPadding(10f)
            .widthPercent(1f)
            .shrink(0f)
            .onClick(() -> {
                uiRoot.overlays().dismiss(LANGUAGE_FLYOUT_ID);
                state.invokeOpenLanguageSettings();
            });

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(8f)
            .children(toolbar, listScroll, footerRule, moreSettingsButton);

        Flyout flyout = Ui.flyout()
            .id(LANGUAGE_FLYOUT_ID)
            .title(strings.title())
            .icon(IconId.LANGUAGE)
            .width(flyoutW)
            .padding(12f)
            .gap(8f)
            .body(body);

        Rect anchor = anchorButton.transformedBounds();
        flyout.showAnchored(uiRoot, LANGUAGE_FLYOUT_ID, anchor, false, null);
        uiRoot.focus(filterInput);

        LanguageRowNode initialActive = findActiveLanguageRow(languageRows, state.selectedLanguageCode().get());
        if (initialActive != null) {
            listScroll.scrollIntoViewCentered(initialActive, true, 96f);
        }
    }

    private static @Nullable LanguageRowNode findActiveLanguageRow(
        List<LanguageRowNode> rows,
        @Nullable String selectedCode
    ) {
        if (selectedCode == null || selectedCode.isBlank()) {
            return null;
        }
        for (LanguageRowNode row : rows) {
            if (Objects.equals(row.model().code(), selectedCode)) {
                return row;
            }
        }
        return null;
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else if (c >= 'A' && c <= 'Z') {
                sb.append((char) (c + ('a' - 'A')));
            } else {
                sb.append('-');
            }
        }
        return sb.toString();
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
