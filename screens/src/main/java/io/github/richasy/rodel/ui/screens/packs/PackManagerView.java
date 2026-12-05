package io.github.richasy.rodel.ui.screens.packs;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Living Game UI Dual-Pane Resource &amp; Data Pack Manager floating frosted Vulkan Acrylic panes
 * over the breathing 4K Alpine Fjord vista or live 3D Minecraft world. Features frameless
 * editorial chrome, live dual-pane filtering, 44x44 pack thumbnails, micro-gliding pack cards,
 * compatibility &amp; required-pack badges, one-click transfer/priority controls, and sculpted CTA.
 */
public final class PackManagerView {
    private PackManagerView() {}

    /**
     * Plays the 3-layer staggered workbench entrance choreography on initial screen open.
     */
    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        playEntrance(root, motion, instant, false);
    }

    /**
     * Plays the 3-layer staggered workbench entrance choreography. Pass
     * {@code preserveBackdropCurtain = true} when opening from a parent screen that already
     * displays a full-screen frosted backdrop so the background frost remains continuous.
     */
    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("packs-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("packs-header"),
            root.findById("packs-available-pane"),
            root.findById("packs-selected-pane"),
            snap
        );
    }

    public static Box compose(PackManagerState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float outerPadX = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float outerPadBottom = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float paneGap = compact ? 14f : 20f;
        PackManagerStrings strings = state.strings();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("packs-backdrop");

        Box root = Ui.column()
            .id("packs-root")
            .fillSize();

        SyncSlot syncSlot = new SyncSlot();
        boolean[] syncing = {false};

        // --- 1. Frameless Floating Editorial Header ---
        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("packs-search")
            .frosted(true)
            .text(state.searchQuery().get())
            .shortcutHint("Ctrl+F")
            .width(compact ? 152f : 228f)
            .onChange(q -> {
                state.searchQuery().set(q);
                syncSlot.run();
            });

        EditorialButton openFolderBtn = Ui.editorialButton(strings.openFolderLabel())
            .id("packs-open-folder")
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.FOLDER_OPEN)
            .tooltip(strings.openFolderTooltip())
            .size(38f, 38f)
            .iconSize(17.5f)
            .shrink(0f)
            .onClick(state::invokeOpenPackFolder);

        EditorialButton refreshBtn = Ui.editorialButton(strings.refreshLabel())
            .id("packs-refresh")
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.REFRESH)
            .tooltip(strings.refreshLabel())
            .size(38f, 38f)
            .iconSize(17.5f)
            .shrink(0f)
            .onClick(state::invokeRefresh);

        EditorialButton applyButton = Ui.editorialButton(strings.applyLabel())
            .id("packs-apply")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .iconSize(15.5f)
            .fontSize(14f)
            .height(40f)
            .shrink(0f)
            .onClick(state::invokeApply);

        EditorialHeader.Builder headerBuilder = EditorialHeader.builder(state.title())
            .id("packs-header")
            .titleId("packs-title")
            .eyebrow(state.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("packs-back", strings.backLabel(), state::invokeBack)
            .rightContent(searchBox, openFolderBtn, refreshBtn, applyButton);

        if (!state.subtitle().isBlank()) {
            headerBuilder.badge(
                Ui.badge(state.subtitle(), Badge.Tone.NEUTRAL)
                    .id("packs-subtitle")
                    .icon(IconId.FOLDER)
            );
        }

        Box headerBar = headerBuilder.build();

        // --- 2. Floating Translucent Drag-and-Drop InfoBar Hint ---
        InfoBar dropHintBar = Ui.infoBar(
            InfoBar.Tone.INFO,
            strings.dropHintTitle(),
            strings.dropHintMessage()
        )
            .id("packs-drop-hint")
            .closable(true);

        Box hintWrapper = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(outerPadX, 4f, outerPadX, 12f)
            .children(dropHintBar);

        // --- 3. Dual Floating Frosted Acrylic Panes (Available Left, Selected Right) ---
        Badge availableCountBadge = Ui.badge("0", Badge.Tone.NEUTRAL).id("packs-available-count");
        Box availableList = Ui.column()
            .id("packs-available-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 12f, 14f, 14f)
            .gap(10f);
        EmptyState availableEmpty = Ui.emptyState(
            IconId.PACK,
            strings.emptyAvailableTitle(),
            strings.emptyAvailableDescription()
        ).id("packs-available-empty").framed(false);
        availableEmpty.visible(false);

        ScrollArea availableScroll = Ui.scrollArea()
            .id("packs-available-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(Ui.column().widthPercent(1f).shrink(0f).children(availableList, availableEmpty));

        PaneFrame availablePane = new PaneFrame()
            .id("packs-available-pane")
            .children(
                Ui.row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(18f, 14f, 18f, 12f)
                    .gap(8f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.icon(IconId.PACK).iconSize(16.5f).shrink(0f).color(UiTheme::muted),
                        Ui.label(strings.availablePaneTitle()).fontRole(FontRole.UI_SEMIBOLD).fontSize(15f),
                        availableCountBadge
                    ),
                createPaneHairline(),
                availableScroll
            );

        Badge selectedCountBadge = Ui.badge("0", Badge.Tone.ACCENT).id("packs-selected-count");
        Box selectedList = Ui.column()
            .id("packs-selected-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 12f, 14f, 14f)
            .gap(10f);
        EmptyState selectedEmpty = Ui.emptyState(
            IconId.CHECK,
            strings.emptySelectedTitle(),
            strings.emptySelectedDescription()
        ).id("packs-selected-empty").framed(false);
        selectedEmpty.visible(false);

        ScrollArea selectedScroll = Ui.scrollArea()
            .id("packs-selected-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(Ui.column().widthPercent(1f).shrink(0f).children(selectedList, selectedEmpty));

        PaneFrame selectedPane = new PaneFrame()
            .id("packs-selected-pane")
            .children(
                Ui.row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(18f, 14f, 18f, 12f)
                    .gap(8f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.icon(IconId.CHECK).iconSize(16.5f).shrink(0f).color(UiTheme::primary),
                        Ui.label(strings.selectedPaneTitle()).fontRole(FontRole.UI_SEMIBOLD).fontSize(15f),
                        selectedCountBadge,
                        Ui.spacer(),
                        Ui.label(strings.priorityHint()).fontRole(FontRole.UI_REGULAR).fontSize(11.5f).muted()
                    ),
                createPaneHairline(),
                selectedScroll
            );

        Box dualPanes = Ui.row()
            .id("packs-panes")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .padding(outerPadX, 0f, outerPadX, outerPadBottom)
            .gap(paneGap)
            .children(availablePane, selectedPane);

        // --- 4. Live Dual-Pane Sync Coordinator ---
        Runnable updateFocusOnly = () -> {
            String focusedId = state.focusedPackId().get();
            for (UiNode<?> child : availableList.children()) {
                if (child instanceof PackRowNode row) {
                    row.setFocusedEntry(row.packId().equals(focusedId));
                }
            }
            for (UiNode<?> child : selectedList.children()) {
                if (child instanceof PackRowNode row) {
                    row.setFocusedEntry(row.packId().equals(focusedId));
                }
            }
        };

        Runnable syncView = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                boolean searching = !state.searchQuery().get().trim().isEmpty();
                List<PackEntryModel> avail = state.filteredAvailablePacks();
                List<PackEntryModel> sel = state.filteredSelectedPacks();
                String focusedId = state.focusedPackId().get();

                availableCountBadge.text(String.valueOf(avail.size()));
                selectedCountBadge.text(String.valueOf(sel.size()));

                availableList.clearChildren();
                for (PackEntryModel pack : avail) {
                    availableList.add(new PackRowNode(
                        pack,
                        false,
                        pack.id().equals(focusedId),
                        state,
                        strings,
                        updateFocusOnly
                    ));
                }
                availableList.visible(!avail.isEmpty());
                availableEmpty.visible(avail.isEmpty());
                if (avail.isEmpty()) {
                    if (searching) {
                        availableEmpty.icon(IconId.SEARCH)
                            .title(strings.noSearchResultsTitle())
                            .description(strings.noSearchResultsDescription())
                            .action(strings.clearSearchLabel(), () -> {
                                searchBox.clear();
                                state.searchQuery().set("");
                                syncSlot.run();
                            });
                    } else {
                        availableEmpty.icon(IconId.PACK)
                            .title(strings.emptyAvailableTitle())
                            .description(strings.emptyAvailableDescription())
                            .action(null, null);
                    }
                }

                selectedList.clearChildren();
                for (PackEntryModel pack : sel) {
                    selectedList.add(new PackRowNode(
                        pack,
                        true,
                        pack.id().equals(focusedId),
                        state,
                        strings,
                        updateFocusOnly
                    ));
                }
                selectedList.visible(!sel.isEmpty());
                selectedEmpty.visible(sel.isEmpty());
                if (sel.isEmpty()) {
                    if (searching) {
                        selectedEmpty.icon(IconId.SEARCH)
                            .title(strings.noSearchResultsTitle())
                            .description(strings.noSearchResultsDescription())
                            .action(strings.clearSearchLabel(), () -> {
                                searchBox.clear();
                                state.searchQuery().set("");
                                syncSlot.run();
                            });
                    } else {
                        selectedEmpty.icon(IconId.CHECK)
                            .title(strings.emptySelectedTitle())
                            .description(strings.emptySelectedDescription())
                            .action(null, null);
                    }
                }
            } finally {
                syncing[0] = false;
            }
        };
        syncSlot.action = syncView;
        state.setViewSyncCallback(syncView);

        syncView.run();

        return root.children(
            backdrop,
            headerBar,
            hintWrapper,
            dualPanes
        );
    }

    private static Box createPaneHairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .padding(0f, 18f)
            .children(
                Ui.box()
                    .widthPercent(1f)
                    .height(1f)
                    .background(t -> t.isHighContrast()
                        ? t.edge()
                        : ColorUtil.withAlpha(t.semantics().divider(), 0.78f))
            );
    }

    private static final class SyncSlot {
        private @Nullable Runnable action;

        private void run() {
            if (action != null) {
                action.run();
            }
        }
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

    /**
     * Floating Vulkan Acrylic dual-pane glass container with grounded outer shadow,
     * crisp 1px edge, and subtle 1px top specular highlight.
     */
    private static final class PaneFrame extends UiNode<PaneFrame> {
        private PaneFrame() {
            column();
            grow(1f);
            minWidth(0f);
            heightPercent(1f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            float radius = theme.cornerRadius();
            if (theme.acrylicBlurRadius() > 0f) {
                canvas.shadow(r, radius, 14f, 0f, 0f, 5f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, false);
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.85f : 0.72f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                int border = ColorUtil.withAlpha(theme.edge(), 0.75f);
                canvas.surface(r, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), 0.88f);
                int border = ColorUtil.withAlpha(theme.edge(), 0.72f);
                canvas.surface(r, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.70f : 0.32f);
                canvas.surface(
                    new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f),
                    0f,
                    topSpecular,
                    topSpecular,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
        }
    }

    /**
     * Interactive pack card showing a 44x44 framed thumbnail, title, description, semantic status
     * badges, lightweight hover wash with +3px visual micro-glide on the thumbnail/text cluster
     * (keeping outer hitbox, status badges, and action buttons stationary and vertically aligned),
     * and one-click transfer/reorder controls.
     */
    private static final class PackRowNode extends UiNode<PackRowNode> {
        private final PackEntryModel pack;
        private final boolean inSelectedPane;
        private boolean focusedEntry;
        private final PackManagerState state;
        private final Runnable onFocusChanged;
        private final Box contentGroup;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private PackRowNode(
            PackEntryModel pack,
            boolean inSelectedPane,
            boolean focusedEntry,
            PackManagerState state,
            PackManagerStrings strings,
            Runnable onFocusChanged
        ) {
            this.pack = pack;
            this.inSelectedPane = inSelectedPane;
            this.focusedEntry = focusedEntry;
            this.state = state;
            this.onFocusChanged = onFocusChanged;

            String suffix = sanitizeId(pack.id());
            id((inSelectedPane ? "pack-row-selected-" : "pack-row-available-") + suffix);
            row();
            widthPercent(1f);
            minHeight(70f);
            shrink(0f);
            padding(14f, 11f, 14f, 11f);
            gap(12f);
            alignItems(FlexAlign.CENTER);

            ImageView iconView = Ui.image(pack.iconHandle())
                .id("pack-icon-" + suffix)
                .size(44f, 44f)
                .shrink(0f)
                .fallbackIcon(IconId.PACK);

            Box textCol = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(4f)
                .justifyContent(Justify.CENTER)
                .children(
                    Ui.label(pack.title().isBlank() ? pack.id() : pack.title())
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(14f)
                        .widthPercent(1f)
                        .color(t -> this.focusedEntry && t.isHighContrast() ? t.selectionInk() : t.ink())
                );

            if (!pack.description().isBlank()) {
                textCol.add(
                    Ui.label(pack.description())
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(12f)
                        .widthPercent(1f)
                        .color(t -> this.focusedEntry && t.isHighContrast() ? t.selectionInk() : t.muted())
                );
            }

            this.contentGroup = Ui.row()
                .grow(1f)
                .minWidth(0f)
                .gap(12f)
                .alignItems(FlexAlign.CENTER)
                .children(iconView, textCol);

            Box badgeGroup = Ui.row()
                .shrink(0f)
                .gap(6f)
                .alignItems(FlexAlign.CENTER);

            if (pack.required()) {
                badgeGroup.add(
                    Ui.badge(strings.requiredBadgeLabel(), Badge.Tone.INFO)
                        .id("pack-required-badge-" + suffix)
                        .icon(IconId.LOCK)
                );
            }
            if (!pack.compatible()) {
                String compatText = pack.compatibilityHint().isBlank()
                    ? strings.incompatibleBadgeLabel()
                    : pack.compatibilityHint();
                badgeGroup.add(
                    Ui.badge(compatText, Badge.Tone.WARNING)
                        .id("pack-compat-badge-" + suffix)
                        .icon(IconId.WARNING)
                );
            }
            if (!pack.sourceLabel().isBlank()) {
                badgeGroup.add(
                    Ui.badge(pack.sourceLabel(), Badge.Tone.NEUTRAL)
                        .id("pack-source-badge-" + suffix)
                );
            }

            Box actions = Ui.row()
                .shrink(0f)
                .gap(4f)
                .alignItems(FlexAlign.CENTER);

            if (!inSelectedPane) {
                actions.add(
                    Ui.iconButton(IconId.ARROW_RIGHT, strings.addTooltip())
                        .id("pack-add-" + suffix)
                        .size(30f, 30f)
                        .iconSize(14.5f)
                        .enabled(pack.canSelect())
                        .onClick(() -> state.invokeSelectPack(pack.id()))
                );
            } else {
                actions.add(
                    Ui.iconButton(IconId.ARROW_UP, strings.moveUpTooltip())
                        .id("pack-up-" + suffix)
                        .subtle()
                        .size(28f, 28f)
                        .iconSize(14f)
                        .enabled(pack.canMoveUp())
                        .onClick(() -> state.invokeMoveUp(pack.id()))
                );
                actions.add(
                    Ui.iconButton(IconId.ARROW_DOWN, strings.moveDownTooltip())
                        .id("pack-down-" + suffix)
                        .subtle()
                        .size(28f, 28f)
                        .iconSize(14f)
                        .enabled(pack.canMoveDown())
                        .onClick(() -> state.invokeMoveDown(pack.id()))
                );
                actions.add(
                    Ui.iconButton(IconId.CLOSE, strings.removeTooltip())
                        .id("pack-remove-" + suffix)
                        .subtle()
                        .size(28f, 28f)
                        .iconSize(14f)
                        .enabled(pack.canUnselect())
                        .onClick(() -> state.invokeUnselectPack(pack.id()))
                );
            }

            Box trailingCluster = Ui.row()
                .shrink(0f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER);
            if (!badgeGroup.children().isEmpty()) {
                trailingCluster.add(badgeGroup);
            }
            trailingCluster.add(actions);

            children(contentGroup, trailingCluster);
        }

        private String packId() {
            return pack.id();
        }

        private void setFocusedEntry(boolean focusedEntry) {
            this.focusedEntry = focusedEntry;
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isHovered() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            contentGroup.visual().offsetX(instant ? 0f : hoverAnim.value() * 3f);
            super.tick(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button != 0) {
                return false;
            }
            if (!Objects.equals(state.focusedPackId().get(), pack.id())) {
                state.focusedPackId().set(pack.id());
                onFocusChanged.run();
            }
            if (clickCount >= 2) {
                if (!inSelectedPane && pack.canSelect()) {
                    state.invokeSelectPack(pack.id());
                } else if (inSelectedPane && pack.canUnselect()) {
                    state.invokeUnselectPack(pack.id());
                }
            }
            return true;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER) {
                if (!inSelectedPane && pack.canSelect()) {
                    state.invokeSelectPack(pack.id());
                    return true;
                }
                if (inSelectedPane && pack.canUnselect()) {
                    state.invokeUnselectPack(pack.id());
                    return true;
                }
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            boolean light = theme.isLight();
            float hT = hoverAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            Rect r = bounds();

            int fill;
            int border;
            if (theme.isHighContrast()) {
                fill = focusedEntry ? theme.selectionSurface() : (isHovered() ? theme.surfaceHover() : theme.surface());
                border = focusedEntry ? theme.focus() : theme.edge();
            } else if (focusedEntry) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), light ? 0.72f : 0.56f),
                    ColorUtil.withAlpha(theme.surfaceHover(), light ? 0.82f : 0.72f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), 0.62f);
            } else {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.surface(), light ? 0.24f : 0.20f),
                    ColorUtil.withAlpha(theme.surfaceHover(), light ? 0.62f : 0.50f),
                    hT
                );
                border = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.edge(), 0.28f),
                    ColorUtil.withAlpha(theme.edge(), 0.72f),
                    hT
                );
            }

            canvas.surface(r, radius, fill, fill, theme.isHighContrast() ? 1.5f : 1f, border, BevelStyle.FLAT, 0, 0, 0);

            // Strict Fluent Selection Indicator: 3px left pill ONLY when genuinely focused/selected.
            if (focusedEntry) {
                float barH = Math.max(20f, r.height() * 0.54f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillColor = theme.isHighContrast() ? theme.focus() : theme.primary();
                canvas.surface(indicator, 0f, pillColor, pillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }

        @Override
        protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(bounds(), ctx.theme().focus(), 2f, 2f);
            }
        }
    }
}
