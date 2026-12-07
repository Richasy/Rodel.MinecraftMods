package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure-Java declarative workbench for MC 26.3's {@code F3+F6} {@code DebugOptionsScreen}.
 * Rebuilds its inner list in-place to preserve live {@link TextInput} search focus and CJK IME state.
 */
public final class DebugOptionsView {
    private final DebugOptionsState state;
    private final Box root;
    private final TextInput searchBox;
    private final Box listContent;
    private final Box profileBar;

    public DebugOptionsView(DebugOptionsState state) {
        this.state = state;
        this.root = Ui.box()
            .id("debug-options-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f, 20f, 24f, 20f);

        InGameFocusVeil veil = new InGameFocusVeil()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .strength(0.75f);

        Box card = Ui.box()
            .id("debug-options-card")
            .widthPercent(1f)
            .maxWidth(860f)
            .heightPercent(0.88f)
            .maxHeight(760f)
            .column()
            .padding(22f, 20f, 22f, 18f)
            .gap(14f);

        FrostedOrnamentSlab slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_STUDIO_DRAFTING, ContainerOrnamentPayload.ROLE_HERO)
            .accent(theme -> theme.containers().studioAzure(), theme -> theme.containers().cartographyTeal())
            .intensities(0.58f, 0.55f)
            .topCrownBar(true);

        // Editorial header row.
        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(12f);

        Box titleTop = Ui.row().alignItems(FlexAlign.CENTER).gap(8f).children(
            Ui.badge(state.strings().shortcutBadge(), Badge.Tone.INFO).id("debug-options-shortcut"),
            Ui.label(state.strings().title()).fontRole(FontRole.UI_BOLD).fontSize(21f),
            Ui.dynamicLabel(() -> String.format(
                Locale.ROOT,
                state.strings().activeSummaryFormat(),
                state.countEnabled(),
                state.entries().size()
            ))
                .id("debug-options-summary")
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(12f)
                .muted()
        );

        Label subtitle = Ui.label(state.strings().subtitle())
            .id("debug-options-warning")
            .widthPercent(1f)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .muted();

        this.profileBar = Ui.row().alignItems(FlexAlign.CENTER).gap(8f).shrink(0f);

        BevelButton doneBtn = Ui.accentButton(state.strings().doneLabel())
            .id("debug-options-done")
            .height(34f)
            .minWidth(96f)
            .onClick(state::close);

        Box headerActions = Ui.row().alignItems(FlexAlign.CENTER).gap(10f).shrink(0f).children(profileBar, doneBtn);
        headerRow.children(titleTop, headerActions);

        // Single-row filter toolbar (search input + status filter segmented control).
        Box toolbar = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f);

        this.searchBox = Ui.searchBox(state.strings().searchPlaceholder())
            .id("debug-options-search")
            .grow(1f)
            .height(34f)
            .onChange(query -> {
                state.setSearchQuery(query);
                rebuildList();
            });

        List<SegmentedControl.Item<DebugOptionsState.StatusFilter>> filterItems = List.of(
            SegmentedControl.Item.of(DebugOptionsState.StatusFilter.ALL, state.strings().filterAll()),
            SegmentedControl.Item.of(DebugOptionsState.StatusFilter.ALWAYS_ON, state.strings().statusAlwaysOn()),
            SegmentedControl.Item.of(DebugOptionsState.StatusFilter.IN_OVERLAY, state.strings().statusInOverlay()),
            SegmentedControl.Item.of(DebugOptionsState.StatusFilter.NEVER, state.strings().statusNever())
        );
        SegmentedControl<DebugOptionsState.StatusFilter> filterSeg = Ui.segmented(filterItems, state.statusFilter())
            .id("debug-options-filter")
            .height(34f)
            .shrink(0f)
            .onChange(next -> {
                state.setStatusFilter(next);
                rebuildList();
            });

        toolbar.children(searchBox, filterSeg);

        // Scrollable entry list.
        this.listContent = Ui.column()
            .id("debug-options-list-content")
            .widthPercent(1f)
            .gap(6f)
            .padding(0f, 2f, 10f, 6f);

        ScrollArea scroll = Ui.scrollArea()
            .id("debug-options-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f);
        scroll.add(listContent);

        card.children(slab, headerRow, subtitle, toolbar, scroll);
        root.children(veil, card);

        rebuildProfiles();
        rebuildList();
    }

    public Box root() {
        return root;
    }

    public TextInput searchBox() {
        return searchBox;
    }

    public void refreshFromState() {
        rebuildProfiles();
        rebuildList();
    }

    private void rebuildProfiles() {
        profileBar.clearChildren();
        for (DebugOptionsState.ProfileOption profile : state.profiles()) {
            BevelButton btn = profile.active()
                ? Ui.button(profile.label()).accent().flat(true)
                : Ui.button(profile.label()).flat(true);
            btn.id("debug-profile-" + profile.id())
                .height(34f)
                .minWidth(86f)
                .onClick(() -> state.selectProfile(profile.id()));
            profileBar.add(btn);
        }
    }

    private void rebuildList() {
        listContent.clearChildren();
        String needle = state.searchQuery().trim().toLowerCase(Locale.ROOT);
        DebugOptionsState.StatusFilter filter = state.statusFilter();

        List<UiNode<?>> rows = new ArrayList<>();
        String currentCategoryId = null;

        for (DebugOptionsState.DebugEntryItem item : state.entries()) {
            if (filter != DebugOptionsState.StatusFilter.ALL && !matchesFilter(item.status(), filter)) {
                continue;
            }
            if (!needle.isEmpty()) {
                boolean matches = item.id().toLowerCase(Locale.ROOT).contains(needle)
                    || item.displayName().toLowerCase(Locale.ROOT).contains(needle)
                    || item.categoryLabel().toLowerCase(Locale.ROOT).contains(needle);
                if (!matches) {
                    continue;
                }
            }
            if (!Objects.equals(currentCategoryId, item.categoryId())) {
                currentCategoryId = item.categoryId();
                rows.add(buildCategoryHeader(item.categoryLabel(), !rows.isEmpty()));
            }
            rows.add(buildEntryRow(item));
        }

        if (rows.isEmpty()) {
            rows.add(
                Ui.emptyState(IconId.SEARCH, state.strings().emptyTitle(), state.strings().emptyDesc())
                    .widthPercent(1f)
                    .padding(18f, 24f, 18f, 24f)
            );
        }
        listContent.children(rows);
    }

    private static boolean matchesFilter(
        DebugOptionsState.EntryStatus status,
        DebugOptionsState.StatusFilter filter
    ) {
        return switch (filter) {
            case ALL -> true;
            case ALWAYS_ON -> status == DebugOptionsState.EntryStatus.ALWAYS_ON;
            case IN_OVERLAY -> status == DebugOptionsState.EntryStatus.IN_OVERLAY;
            case NEVER -> status == DebugOptionsState.EntryStatus.NEVER;
        };
    }

    private static Box buildCategoryHeader(String title, boolean topSpace) {
        return Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .padding(2f, topSpace ? 10f : 2f, 2f, 2f)
            .gap(8f)
            .children(
                Ui.label(title.toUpperCase(Locale.ROOT))
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11.5f)
                    .muted(),
                Ui.divider().grow(1f)
            );
    }

    private EntryCardRow buildEntryRow(DebugOptionsState.DebugEntryItem item) {
        DebugOptionsState.Strings s = state.strings();
        List<SegmentedControl.Item<DebugOptionsState.EntryStatus>> segItems = List.of(
            SegmentedControl.Item.of(DebugOptionsState.EntryStatus.ALWAYS_ON, s.statusAlwaysOn()),
            SegmentedControl.Item.of(DebugOptionsState.EntryStatus.IN_OVERLAY, s.statusInOverlay()),
            SegmentedControl.Item.of(DebugOptionsState.EntryStatus.NEVER, s.statusNever())
        );

        SegmentedControl<DebugOptionsState.EntryStatus> statusSeg = Ui.segmented(segItems, item.status())
            .id("debug-entry-seg-" + item.id())
            .height(28f)
            .shrink(0f)
            .enabled(item.allowed())
            .onChange(next -> state.setEntryStatus(item.id(), next));

        Box nameRow = Ui.row().grow(1f).minWidth(0f).alignItems(FlexAlign.CENTER).gap(8f);
        DynamicLabel nameLbl = Ui.dynamicLabel(item.displayName())
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f);
        if (!item.allowed()) {
            nameLbl.muted();
        }
        nameRow.add(nameLbl);
        if (!"minecraft".equals(item.namespace()) && !item.namespace().isBlank()) {
            nameRow.add(Ui.badge(item.namespace(), Badge.Tone.NEUTRAL));
        }

        EntryCardRow row = new EntryCardRow(item.status() != DebugOptionsState.EntryStatus.NEVER, item.allowed());
        row.id("debug-entry-" + item.id())
            .widthPercent(1f)
            .height(42f)
            .row()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .padding(14f, 6f, 10f, 6f)
            .gap(12f)
            .children(nameRow, statusSeg);
        return row;
    }

    private static final class EntryCardRow extends UiNode<EntryCardRow> {
        private final boolean active;
        private final boolean allowed;

        EntryCardRow(boolean active, boolean allowed) {
            this.active = active;
            this.allowed = allowed;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            if (theme.isHighContrast()) {
                canvas.surface(b, 0f, theme.surface(), theme.surface(), 1f, active ? theme.focus() : theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            int fill = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), allowed ? 0.78f : 0.48f)
                : ColorUtil.withAlpha(theme.surface(), allowed ? 0.52f : 0.30f);
            int border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.45f : 0.36f);
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            if (active && allowed) {
                int stripe = theme.containers().studioAzure();
                canvas.surface(new Rect(b.x() + 1f, b.y() + 1f, 3f, Math.max(0f, b.height() - 2f)), 0f, stripe, stripe, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            if (allowed && (!ctx.theme().isHighContrast() && ctx.hasPointer())) {
                int revealBorder = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.38f : 0.48f);
                int revealFill = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.04f : 0.06f);
                canvas.reveal(b, 0f, ctx.pointerX(), ctx.pointerY(), 74f, 118f, 1f, revealBorder, revealFill, 0f);
            }
        }
    }
}
