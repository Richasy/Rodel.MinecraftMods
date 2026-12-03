package io.github.richasy.rodel.ui.screens.packs;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Declarative Dual-Pane Resource &amp; Data Pack Manager desktop workbench featuring live dual-pane
 * filtering, 40x40 pack thumbnails, compatibility &amp; required-pack badges, one-click transfer &amp;
 * priority reordering, and drag-and-drop guidance.
 */
public final class PackManagerView {
    private PackManagerView() {}

    public static Box compose(PackManagerState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 960f;
        PackManagerStrings strings = state.strings();

        Box root = Ui.column()
            .id("packs-root")
            .fillSize()
            .background(UiTheme::surfaceBottomSheen);

        SyncSlot syncSlot = new SyncSlot();
        boolean[] syncing = {false};

        // --- 1. Header Bar (56px) ---
        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("packs-search")
            .text(state.searchQuery().get())
            .shortcutHint("Ctrl+F")
            .width(compact ? 176f : 244f)
            .onChange(q -> {
                state.searchQuery().set(q);
                syncSlot.run();
            });

        BevelButton openFolderBtn = compact
            ? Ui.iconButton(IconId.FOLDER_OPEN, strings.openFolderTooltip())
                .id("packs-open-folder")
                .size(34f, 34f)
                .iconSize(16f)
                .onClick(state::invokeOpenPackFolder)
            : Ui.button(strings.openFolderLabel())
                .id("packs-open-folder")
                .leadingIcon(IconId.FOLDER_OPEN)
                .tooltip(strings.openFolderTooltip())
                .height(34f)
                .fontSize(13f)
                .horizontalPadding(12f)
                .onClick(state::invokeOpenPackFolder);

        BevelButton refreshBtn = Ui.iconButton(IconId.REFRESH, strings.refreshLabel())
            .id("packs-refresh")
            .size(34f, 34f)
            .iconSize(16f)
            .onClick(state::invokeRefresh);

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        BevelButton themeButton = Ui.iconButton(
            initialDark ? IconId.THEME_LIGHT : IconId.THEME_DARK,
            initialThemeTip
        )
            .id("packs-theme-toggle")
            .subtle()
            .size(34f, 34f)
            .onClick(state::invokeToggleTheme);

        BevelButton applyButton = Ui.accentButton(strings.applyLabel())
            .id("packs-apply")
            .leadingIcon(IconId.CHECK)
            .height(34f)
            .fontSize(13.5f)
            .horizontalPadding(16f)
            .onClick(state::invokeApply);

        Box titleColumn = Ui.column().shrink(0f).gap(1f).children(
            Ui.label(state.title())
                .id("packs-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(16f)
        );
        if (!state.subtitle().isBlank()) {
            titleColumn.add(
                Ui.label(state.subtitle())
                    .id("packs-subtitle")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(11.5f)
                    .muted()
            );
        }

        Box headerBar = Ui.row()
            .id("packs-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(16f, 0f, 16f, 0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .background(UiTheme::surfaceTopSheen)
            .children(
                Ui.subtleButton(strings.backLabel())
                    .id("packs-back")
                    .leadingIcon(IconId.ARROW_LEFT)
                    .height(34f)
                    .horizontalPadding(12f)
                    .onClick(state::invokeBack),
                titleColumn,
                Ui.spacer(),
                searchBox,
                openFolderBtn,
                refreshBtn,
                themeButton,
                applyButton
            );

        // --- 2. Subtle Drag-and-Drop InfoBar Hint ---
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
            .padding(16f, 10f, 16f, 0f)
            .children(dropHintBar);

        // --- 3. Left Pane (Available Packs) & Right Pane (Selected Packs) ---
        Badge availableCountBadge = Ui.badge("0", Badge.Tone.NEUTRAL).id("packs-available-count");
        Box availableList = Ui.column()
            .id("packs-available-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(12f, 10f, 12f, 12f)
            .gap(8f);
        EmptyState availableEmpty = Ui.emptyState(
            IconId.PACK,
            strings.emptyAvailableTitle(),
            strings.emptyAvailableDescription()
        ).id("packs-available-empty");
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
                    .padding(14f, 12f, 14f, 10f)
                    .gap(8f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.icon(IconId.PACK).iconSize(16f).shrink(0f).color(UiTheme::muted),
                        Ui.label(strings.availablePaneTitle()).fontRole(FontRole.UI_BOLD).fontSize(14f),
                        availableCountBadge
                    ),
                Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
                availableScroll
            );

        Badge selectedCountBadge = Ui.badge("0", Badge.Tone.ACCENT).id("packs-selected-count");
        Box selectedList = Ui.column()
            .id("packs-selected-list")
            .widthPercent(1f)
            .shrink(0f)
            .padding(12f, 10f, 12f, 12f)
            .gap(8f);
        EmptyState selectedEmpty = Ui.emptyState(
            IconId.CHECK,
            strings.emptySelectedTitle(),
            strings.emptySelectedDescription()
        ).id("packs-selected-empty");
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
                    .padding(14f, 12f, 14f, 10f)
                    .gap(8f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.icon(IconId.CHECK).iconSize(16f).shrink(0f).color(UiTheme::primary),
                        Ui.label(strings.selectedPaneTitle()).fontRole(FontRole.UI_BOLD).fontSize(14f),
                        selectedCountBadge,
                        Ui.spacer(),
                        Ui.label(strings.priorityHint()).fontRole(FontRole.UI_REGULAR).fontSize(11.5f).quiet()
                    ),
                Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
                selectedScroll
            );

        Box dualPanes = Ui.row()
            .id("packs-panes")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .padding(16f, 12f, 16f, 16f)
            .gap(16f)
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
                boolean dark = state.themeMode().get() == ThemeMode.DARK;
                String tip = dark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
                themeButton.leadingIcon(dark ? IconId.THEME_LIGHT : IconId.THEME_DARK).label(tip).tooltip(tip);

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
            headerBar,
            Ui.box().widthPercent(1f).height(1f).background(t -> t.semantics().divider()),
            hintWrapper,
            dualPanes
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
     * Architectural dual-pane container frame with crisp 1px structural border.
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
            SemanticPalette sem = theme.semantics();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            int bg = theme.isHighContrast() ? theme.surface() : theme.surfaceTopSheen();
            int border = theme.isHighContrast() ? theme.edge() : sem.divider();
            canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Interactive pack card showing a 40x40 thumbnail, title, description, semantic status badges,
     * and one-click transfer/reorder controls respecting Minecraft's required/fixed-position locks.
     */
    private static final class PackRowNode extends UiNode<PackRowNode> {
        private final PackEntryModel pack;
        private final boolean inSelectedPane;
        private boolean focusedEntry;
        private final PackManagerState state;
        private final Runnable onFocusChanged;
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
            minHeight(64f);
            shrink(0f);
            padding(12f, 10f, 12f, 10f);
            gap(10f);
            alignItems(FlexAlign.CENTER);

            ImageView iconView = Ui.image(pack.iconHandle())
                .id("pack-icon-" + suffix)
                .size(40f, 40f)
                .shrink(0f)
                .fallbackIcon(IconId.PACK);

            Box titleRow = Ui.row()
                .widthPercent(1f)
                .gap(6f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    Ui.label(pack.title().isBlank() ? pack.id() : pack.title())
                        .fontRole(inSelectedPane ? FontRole.UI_BOLD : FontRole.UI_SEMIBOLD)
                        .fontSize(13.5f)
                        .grow(1f)
                        .minWidth(0f)
                        .color(t -> this.focusedEntry && t.isHighContrast() ? t.selectionInk() : t.ink())
                );

            if (pack.required()) {
                titleRow.add(
                    Ui.badge(strings.requiredBadgeLabel(), Badge.Tone.INFO)
                        .id("pack-required-badge-" + suffix)
                        .icon(IconId.LOCK)
                );
            }
            if (!pack.compatible()) {
                String compatText = pack.compatibilityHint().isBlank()
                    ? strings.incompatibleBadgeLabel()
                    : pack.compatibilityHint();
                titleRow.add(
                    Ui.badge(compatText, Badge.Tone.WARNING)
                        .id("pack-compat-badge-" + suffix)
                        .icon(IconId.WARNING)
                );
            }
            if (!pack.sourceLabel().isBlank()) {
                titleRow.add(
                    Ui.badge(pack.sourceLabel(), Badge.Tone.NEUTRAL)
                        .id("pack-source-badge-" + suffix)
                );
            }

            Box textCol = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(3f)
                .justifyContent(Justify.CENTER)
                .children(titleRow);

            if (!pack.description().isBlank()) {
                textCol.add(
                    Ui.label(pack.description())
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(12f)
                        .widthPercent(1f)
                        .color(t -> this.focusedEntry && t.isHighContrast() ? t.selectionInk() : t.muted())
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

            children(iconView, textCol, actions);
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
            SemanticPalette sem = theme.semantics();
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
                    ColorUtil.withAlpha(theme.selectionSurface(), 0.56f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.78f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), 0.62f);
            } else {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.surface(), 0.65f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.70f),
                    hT
                );
                border = ColorUtil.lerp(sem.divider(), theme.edge(), hT);
            }

            canvas.surface(r, radius, fill, fill, theme.isHighContrast() ? 1.5f : 1f, border, BevelStyle.FLAT, 0, 0, 0);

            // Strict Fluent Selection Indicator: 3px left pill ONLY when genuinely focused/selected.
            if (focusedEntry) {
                float barH = Math.max(18f, r.height() * 0.54f);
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
