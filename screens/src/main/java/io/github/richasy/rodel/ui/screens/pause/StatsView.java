package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.List;

/**
 * Pure-Java declarative World Statistics workbench replacing vanilla {@code StatsScreen}.
 * Uses exclusively semantic {@link UiTheme} tokens with zero hardcoded hex colors.
 */
public final class StatsView {
    private StatsView() {}

    public static Box compose(StatsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        StatsState.Strings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("stats-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("stats-backdrop");

        Badge statusBadge = Ui.badge(
            state.isLoading() ? strings.loadingMessage() : strings.formatEntries(state.visibleEntryCount()),
            Badge.Tone.NEUTRAL
        )
            .id("stats-status-badge")
            .shrink(0f);

        Box headerBar = EditorialHeader.builder(strings.title())
            .id("stats-header")
            .eyebrow(strings.eyebrow())
            .eyebrowId("stats-eyebrow")
            .titleId("stats-title")
            .badge(statusBadge)
            .viewport(logicalWidth, logicalHeight)
            .backButton("stats-back", strings.backLabel(), state::invokeClose)
            .build();

        // --- 1. Tabs + Uniform 34px Frosted Filter Toolbar ---
        TabStrip<StatsState.Tab> tabStrip = Ui.tabStrip(
            List.of(
                new TabStrip.Tab<>(
                    StatsState.Tab.GENERAL,
                    strings.tabGeneral(),
                    IconId.STATS,
                    state.isLoading() ? null : String.valueOf(state.generalStats().size()),
                    true
                ),
                new TabStrip.Tab<>(
                    StatsState.Tab.ITEMS,
                    strings.tabItems(),
                    IconId.PACK,
                    state.isLoading() ? null : String.valueOf(state.itemStats().size()),
                    true
                ),
                new TabStrip.Tab<>(
                    StatsState.Tab.MOBS,
                    strings.tabMobs(),
                    IconId.SHIELD,
                    state.isLoading() ? null : String.valueOf(state.mobStats().size()),
                    true
                )
            ),
            state.activeTab().get()
        )
            .id("stats-tabs")
            .flushStart(true)
            .widthPercent(1f)
            .onSelect(tab -> {
                if (!syncing[0] && tab != null) {
                    state.selectTab(tab);
                }
            });

        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("stats-search")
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

        ComboBox<StatsState.SortMode> sortCombo = Ui.comboBox(
            List.of(
                ComboBox.Item.of(StatsState.SortMode.VALUE_DESC, strings.sortByValueLabel()),
                ComboBox.Item.of(StatsState.SortMode.NAME_ASC, strings.sortByNameLabel())
            ),
            state.sortMode().get()
        )
            .id("stats-sort-combo")
            .frosted(true)
            .height(34f)
            .width(ultraNarrow ? 148f : 178f)
            .shrink(0f)
            .onChange(mode -> {
                if (!syncing[0] && mode != null) {
                    state.updateSortMode(mode);
                }
            });

        Box toolbar = Ui.row()
            .id("stats-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .children(searchBox, sortCombo);

        Box ribbon = Ui.column()
            .id("stats-ribbon")
            .widthPercent(1f)
            .shrink(0f)
            .padding(horizPad, 0f, horizPad, 10f)
            .gap(10f)
            .children(tabStrip, toolbar);

        // --- 2. Scrollable Dynamic Body ---
        Box bodyColumn = Ui.column()
            .id("stats-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .gap(16f);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("stats-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(bodyColumn);

        Runnable populateBody = () -> {
            bodyColumn.clearChildren();
            if (state.isLoading()) {
                statusBadge.text(strings.loadingMessage());
                bodyColumn.add(buildLoadingCard(strings.loadingMessage()));
                return;
            }

            statusBadge.text(strings.formatEntries(state.visibleEntryCount()));
            switch (state.activeTab().get()) {
                case GENERAL -> populateGeneralTab(bodyColumn, state, compact, ultraNarrow, strings);
                case ITEMS -> populateItemsTab(bodyColumn, state, ultraNarrow, strings);
                case MOBS -> populateMobsTab(bodyColumn, state, strings);
            }
        };
        populateBody.run();

        state.setViewSyncHook(() -> {
            syncing[0] = true;
            try {
                tabStrip.select(state.activeTab().get());
                sortCombo.select(state.sortMode().get());
                populateBody.run();
            } finally {
                syncing[0] = false;
            }
        });

        Box mainStage = Ui.column()
            .id("stats-stage")
            .fillSize()
            .children(headerBar, ribbon, scrollArea);

        return root.children(backdrop, mainStage);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("stats-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("stats-header"),
            root.findById("stats-body"),
            null,
            snap
        );
    }

    private static FrostedCard buildLoadingCard(String message) {
        Label lbl = Ui.label(message)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .widthPercent(1f);
        ProgressBar bar = Ui.indeterminateProgressBar()
            .widthPercent(1f)
            .barHeight(6f);
        return new FrostedCard()
            .id("stats-loading-card")
            .column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f)
            .gap(12f)
            .children(lbl, bar);
    }

    private static void populateGeneralTab(
        Box body,
        StatsState state,
        boolean compact,
        boolean ultraNarrow,
        StatsState.Strings strings
    ) {
        List<StatsState.KpiCard> kpis = state.kpis();
        if (!kpis.isEmpty()) {
            if (compact || ultraNarrow) {
                Box kpiGrid = Ui.column().id("stats-kpi-grid").widthPercent(1f).shrink(0f).gap(12f);
                for (int i = 0; i < kpis.size(); i += 2) {
                    Box pairRow = Ui.row().widthPercent(1f).shrink(0f).gap(12f);
                    pairRow.add(buildKpiCard(kpis.get(i)));
                    if (i + 1 < kpis.size()) {
                        pairRow.add(buildKpiCard(kpis.get(i + 1)));
                    }
                    kpiGrid.add(pairRow);
                }
                body.add(kpiGrid);
            } else {
                Box kpiGrid = Ui.row().id("stats-kpi-grid").widthPercent(1f).shrink(0f).gap(12f);
                for (StatsState.KpiCard kpi : kpis) {
                    kpiGrid.add(buildKpiCard(kpi));
                }
                body.add(kpiGrid);
            }
        }

        List<StatsState.GeneralStatEntry> rows = state.filteredGeneralStats();
        if (rows.isEmpty()) {
            body.add(Ui.emptyState(IconId.STATS, strings.emptyTitle(), strings.emptyDesc()).id("stats-empty"));
            return;
        }
        SettingGroupCard group = Ui.settingGroup(strings.tabGeneral())
            .id("stats-general-group");
        for (StatsState.GeneralStatEntry entry : rows) {
            Label valueLbl = Ui.label(entry.formattedValue())
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(13f)
                .color(UiTheme::primary)
                .shrink(0f);
            SettingRow row = Ui.settingRow(entry.name())
                .id("stats-general-row-" + sanitizeId(entry.id()))
                .control(valueLbl);
            group.row(row);
        }
        body.add(group);
    }

    private static FrostedCard buildKpiCard(StatsState.KpiCard kpi) {
        Label lbl = Ui.label(kpi.label())
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .muted()
            .grow(1f)
            .minWidth(0f);
        Box topRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(Ui.icon(kpi.icon()).iconSize(15f).color(UiTheme::primary).shrink(0f), lbl);
        Label val = Ui.label(kpi.value())
            .fontRole(FontRole.UI_BOLD)
            .fontSize(22f)
            .widthPercent(1f);
        return new FrostedCard()
            .id("stats-kpi-" + kpi.id())
            .column()
            .grow(1f)
            .minWidth(0f)
            .padding(16f, 14f)
            .gap(6f)
            .children(topRow, val);
    }

    private static void populateItemsTab(
        Box body,
        StatsState state,
        boolean ultraNarrow,
        StatsState.Strings strings
    ) {
        List<StatsState.ItemStatEntry> rows = state.filteredItemStats();
        if (rows.isEmpty()) {
            body.add(Ui.emptyState(IconId.PACK, strings.emptyTitle(), strings.emptyDesc()).id("stats-empty"));
            return;
        }

        float colW = ultraNarrow ? 54f : 74f;
        SettingGroupCard tableCard = Ui.settingGroup(strings.tabItems())
            .id("stats-items-group");

        Box headerRow = Ui.row()
            .id("stats-items-header")
            .widthPercent(1f)
            .shrink(0f)
            .padding(18f, 9f, 18f, 9f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.label(strings.tabItems()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11.5f).muted().grow(1f).minWidth(0f),
                colHeader(strings.colMined(), colW),
                colHeader(strings.colBroken(), colW),
                colHeader(strings.colCrafted(), colW),
                colHeader(strings.colUsed(), colW),
                colHeader(strings.colPickedUp(), colW),
                colHeader(strings.colDropped(), colW)
            );
        tableCard.row(headerRow);

        for (StatsState.ItemStatEntry entry : rows) {
            Box itemCluster = Ui.row()
                .grow(1f)
                .minWidth(0f)
                .alignItems(FlexAlign.CENTER)
                .gap(10f)
                .children(
                    new ItemIconNode(entry.itemId(), 22f),
                    Ui.label(entry.name()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f).grow(1f).minWidth(0f)
                );

            Box itemRow = Ui.row()
                .id("stats-item-row-" + sanitizeId(entry.itemId()))
                .widthPercent(1f)
                .minHeight(44f)
                .shrink(0f)
                .padding(18f, 8f, 18f, 8f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    itemCluster,
                    numCell(entry.mined(), colW),
                    numCell(entry.broken(), colW),
                    numCell(entry.crafted(), colW),
                    numCell(entry.used(), colW),
                    numCell(entry.pickedUp(), colW),
                    numCell(entry.dropped(), colW)
                );
            tableCard.row(itemRow);
        }
        body.add(tableCard);
    }

    private static void populateMobsTab(Box body, StatsState state, StatsState.Strings strings) {
        List<StatsState.MobStatEntry> rows = state.filteredMobStats();
        if (rows.isEmpty()) {
            body.add(Ui.emptyState(IconId.SHIELD, strings.emptyTitle(), strings.emptyDesc()).id("stats-empty"));
            return;
        }
        SettingGroupCard group = Ui.settingGroup(strings.tabMobs())
            .id("stats-mobs-group");
        for (StatsState.MobStatEntry entry : rows) {
            Badge killedBadge = Ui.badge(
                strings.colKilled() + ": " + entry.killed(),
                entry.killed() > 0 ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL
            ).shrink(0f);
            Badge killedByBadge = Ui.badge(
                strings.colKilledBy() + ": " + entry.killedBy(),
                entry.killedBy() > 0 ? Badge.Tone.CRITICAL : Badge.Tone.NEUTRAL
            ).shrink(0f);
            Box badges = Ui.row()
                .alignItems(FlexAlign.CENTER)
                .gap(8f)
                .shrink(0f)
                .children(killedBadge, killedByBadge);

            SettingRow row = Ui.settingRow(entry.name())
                .id("stats-mob-row-" + sanitizeId(entry.entityId()))
                .control(badges);
            group.row(row);
        }
        body.add(group);
    }

    private static Label colHeader(String text, float width) {
        return Ui.label(text)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .muted()
            .align(DrawCommand.TextAlign.RIGHT)
            .width(width)
            .shrink(0f);
    }

    private static Label numCell(int value, float width) {
        return Ui.label(value > 0 ? String.valueOf(value) : "—")
            .fontRole(value > 0 ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .color(t -> value > 0 ? t.ink() : t.quiet())
            .align(DrawCommand.TextAlign.RIGHT)
            .width(width)
            .shrink(0f);
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            sb.append(Character.isLetterOrDigit(c) ? Character.toLowerCase(c) : '-');
        }
        return sb.toString();
    }

    private static final class FrostedCard extends UiNode<FrostedCard> {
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
                canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.70f), BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.92f : 0.86f);
                canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.70f), BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpec = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.65f : 0.28f);
                canvas.surface(new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f), 0f, topSpec, topSpec, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
