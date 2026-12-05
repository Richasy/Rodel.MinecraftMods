package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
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
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.worlds.GameRuleEntryModel;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Split-centered Living Game UI workbench replacing vanilla {@code InWorldGameRulesScreen}.
 * Aligns pixel-for-pixel with {@link WorldOptionsView} ({@code CONTENT_MAX_WIDTH = 860px}),
 * renders an unobtrusive async loading state while waiting for server values, and provides
 * single-row category + keyword filtering, per-row revert controls, and inline discard confirmation.
 */
public final class InWorldGameRulesView {
    public static final String DISCARD_DIALOG_ID = "in-world-gamerules-discard-dialog";
    private static final float CONTENT_MAX_WIDTH = 860f;

    private InWorldGameRulesView() {}

    public static Box compose(InWorldGameRulesState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        InWorldGameRulesStrings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("gamerules-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("gamerules-backdrop");

        // --- 1. Header (exact split-centered sibling of WorldOptionsView) ---
        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "gamerules-header",
                strings.eyebrow(),
                "gamerules-eyebrow",
                strings.title(),
                "gamerules-title",
                null,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "gamerules-back-anchor",
                "gamerules-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeCancelOrBack
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("gamerules-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("gamerules-eyebrow")
                .titleId("gamerules-title")
                .viewport(logicalWidth, logicalHeight)
                .backButton("gamerules-back", strings.backLabel(), state::invokeCancelOrBack)
                .build();
            floatingBackAnchor = null;
        }

        // --- 2. Async Loading Card ---
        ProgressBar loadingBar = Ui.progressBar(0.0)
            .id("gamerules-loading-bar")
            .indeterminate(true)
            .widthPercent(1f)
            .barHeight(6f);

        LoadingCardNode loadingCard = new LoadingCardNode();
        loadingCard
            .id("gamerules-loading-card")
            .widthPercent(1f)
            .padding(24f, 22f)
            .gap(14f)
            .children(
                Ui.row()
                    .widthPercent(1f)
                    .gap(10f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.icon(IconId.SYNC)
                            .iconSize(18f)
                            .shrink(0f)
                            .color(UiTheme::primary),
                        Ui.label(strings.loadingStatus())
                            .id("gamerules-loading-text")
                            .fontRole(FontRole.UI_SEMIBOLD)
                            .fontSize(14f)
                            .grow(1f)
                            .minWidth(0f)
                    ),
                loadingBar
            );

        // --- 3. Toolbar + Grouped Rules Stage ---
        List<Runnable> rowSyncers = new ArrayList<>();
        Runnable[] syncAllRef = {null};

        Map<String, String> categories = new LinkedHashMap<>();
        Map<String, List<GameRuleEntryModel>> grouped = new LinkedHashMap<>();
        for (GameRuleEntryModel rule : state.rules()) {
            categories.putIfAbsent(rule.categoryId(), rule.categoryLabel());
            grouped.computeIfAbsent(rule.categoryId(), ignored -> new ArrayList<>()).add(rule);
        }

        List<ComboBox.Item<String>> catItems = new ArrayList<>(categories.size() + 1);
        catItems.add(ComboBox.Item.of(
            InWorldGameRulesState.CATEGORY_ALL,
            strings.allCategoriesLabel(),
            String.valueOf(state.rules().size()),
            null
        ));
        for (Map.Entry<String, String> entry : categories.entrySet()) {
            int count = grouped.getOrDefault(entry.getKey(), List.of()).size();
            catItems.add(ComboBox.Item.of(entry.getKey(), entry.getValue(), String.valueOf(count), null));
        }

        ComboBox<String> categoryCombo = Ui.comboBox(catItems, state.categoryFilter().get())
            .id("gamerules-category-combo")
            .frosted(true)
            .searchPlaceholder(strings.comboFilterPlaceholder())
            .searchable(catItems.size() > 6)
            .width(compact ? 172f : 228f)
            .height(34f)
            .fontSize(13f)
            .iconSize(15f)
            .shrink(0f)
            .onChange(catId -> {
                state.categoryFilter().set(catId);
                if (syncAllRef[0] != null) {
                    syncAllRef[0].run();
                }
            });

        TextInput filterInput = Ui.searchBox(strings.searchPlaceholder())
            .id("gamerules-search")
            .frosted(true)
            .text(state.filterQuery().get())
            .fontSize(13f)
            .grow(1f)
            .minWidth(120f)
            .height(34f)
            .onChange(q -> {
                state.filterQuery().set(q);
                if (syncAllRef[0] != null) {
                    syncAllRef[0].run();
                }
            });

        BevelButton revertAllBtn = Ui.criticalButton(strings.revertPendingLabel())
            .id("gamerules-revert-all")
            .flat(true)
            .frosted(true)
            .leadingIcon(IconId.RESET)
            .fontSize(13f)
            .iconSize(15f)
            .height(34f)
            .horizontalPadding(12f)
            .shrink(0f)
            .enabled(state.hasPendingChanges())
            .onClick(state::invokeRevertPending);

        Box toolbar = Ui.row()
            .id("gamerules-toolbar")
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(categoryCombo, filterInput, revertAllBtn);

        List<RuleGroupEntry> ruleGroups = new ArrayList<>();
        Box groupsContainer = Ui.column()
            .id("gamerules-groups")
            .widthPercent(1f)
            .shrink(0f)
            .gap(22f);

        for (Map.Entry<String, List<GameRuleEntryModel>> entry : grouped.entrySet()) {
            String catId = entry.getKey();
            String catLabel = categories.getOrDefault(catId, catId);
            Box section = Ui.column()
                .id("gamerules-group-" + sanitizeId(catId))
                .widthPercent(1f)
                .shrink(0f)
                .gap(8f);
            section.add(
                Ui.column()
                    .widthPercent(1f)
                    .gap(6f)
                    .children(
                        Ui.label(catLabel)
                            .fontRole(FontRole.UI_SEMIBOLD)
                            .fontSize(13.5f)
                            .color(UiTheme::ink),
                        Ui.box()
                            .widthPercent(1f)
                            .height(1f)
                            .background(t -> t.isHighContrast()
                                ? t.edge()
                                : ColorUtil.withAlpha(t.semantics().divider(), 0.65f))
                    )
            );

            Box rowsBox = Ui.column().widthPercent(1f).gap(6f);
            List<IndexedRow> rows = new ArrayList<>();
            for (GameRuleEntryModel rule : entry.getValue()) {
                SettingRow row = buildRuleRow(rule, state, strings, syncing, rowSyncers);
                rowsBox.add(row);
                rows.add(new IndexedRow(rule, row));
            }
            section.add(rowsBox);
            groupsContainer.add(section);
            ruleGroups.add(new RuleGroupEntry(catId, section, rows));
        }

        EmptyState emptyState = Ui.emptyState(
            IconId.SEARCH,
            strings.noResultsTitle(),
            strings.noResultsDesc()
        )
            .id("gamerules-empty")
            .actionIcon(IconId.CLOSE)
            .actionRole(BevelButton.Role.STANDARD)
            .action(strings.clearFilterLabel(), () -> {
                filterInput.clear();
                state.filterQuery().set("");
                state.categoryFilter().set(InWorldGameRulesState.CATEGORY_ALL);
                categoryCombo.select(InWorldGameRulesState.CATEGORY_ALL);
                if (syncAllRef[0] != null) {
                    syncAllRef[0].run();
                }
            });
        emptyState.visible(false);

        Box loadedStage = Ui.column()
            .id("gamerules-loaded-stage")
            .widthPercent(1f)
            .shrink(0f)
            .gap(16f)
            .children(toolbar, groupsContainer, emptyState);

        Box centeredColumn = Ui.column()
            .id("gamerules-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(16f)
            .children(loadingCard, loadedStage);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, 24f)
            .children(centeredColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("gamerules-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        // --- 4. Sticky Frosted Bottom Action Strip ---
        Label statusLabel = Ui.label("")
            .id("gamerules-status")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f)
            .color(t -> {
                if (state.hasInvalidRules()) {
                    return t.semantics().critical();
                }
                return state.hasPendingChanges() ? t.ink() : t.muted();
            })
            .grow(1f)
            .minWidth(0f);

        BevelButton cancelBtn = Ui.button(strings.cancelLabel())
            .id("gamerules-cancel")
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(18f)
            .shrink(0f)
            .onClick(state::invokeCancelOrBack);

        EditorialButton doneBtn = Ui.editorialButton(strings.doneLabel())
            .id("gamerules-done")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .height(38f)
            .fontSize(13.5f)
            .iconSize(15f)
            .shrink(0f)
            .enabled(state.canApply())
            .onClick(state::invokeApply);

        FrostedActionBar actionBar = new FrostedActionBar();
        actionBar
            .id("gamerules-action-bar")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .padding(16f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(statusLabel, cancelBtn, doneBtn);

        Box actionBarSlot = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 10f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(actionBar);

        Runnable syncAll = () -> {
            syncing[0] = true;
            try {
                boolean isLoading = state.loading().get();
                loadingCard.visible(isLoading);
                loadedStage.visible(!isLoading);

                if (!isLoading) {
                    for (Runnable syncer : rowSyncers) {
                        syncer.run();
                    }
                    String selectedCat = state.categoryFilter().get();
                    String query = state.filterQuery().get().trim().toLowerCase(Locale.ROOT);
                    int visibleCount = 0;
                    for (RuleGroupEntry group : ruleGroups) {
                        boolean catMatches = InWorldGameRulesState.CATEGORY_ALL.equals(selectedCat)
                            || group.categoryId().equals(selectedCat);
                        int groupVisible = 0;
                        for (IndexedRow indexed : group.rows()) {
                            boolean show = catMatches && indexed.rule().matchesQuery(query);
                            indexed.row().visible(show);
                            if (show) {
                                groupVisible++;
                                visibleCount++;
                            }
                        }
                        group.section().visible(groupVisible > 0);
                    }
                    groupsContainer.visible(visibleCount > 0);
                    emptyState.visible(visibleCount == 0);
                }

                int pending = state.pendingChanges();
                boolean invalid = state.hasInvalidRules();
                revertAllBtn.enabled(!isLoading && (pending > 0 || invalid));
                doneBtn.enabled(state.canApply());

                if (isLoading) {
                    statusLabel.text(strings.loadingStatus());
                } else if (invalid) {
                    statusLabel.text(strings.invalidStatus());
                } else if (pending > 0) {
                    statusLabel.text(strings.formatPendingStatus(pending));
                } else {
                    statusLabel.text(strings.cleanStatus());
                }
            } finally {
                syncing[0] = false;
            }
        };
        syncAllRef[0] = syncAll;
        state.setViewSyncCallback(syncAll);
        state.setDiscardPromptCallback(() -> {
            UiRoot uiRoot = root.root();
            if (uiRoot != null) {
                openDiscardConfirmModal(uiRoot, state);
            } else {
                state.invokeDiscardAndClose();
            }
        });
        syncAll.run();

        Box mainStage = Ui.column()
            .id("gamerules-stage")
            .fillSize()
            .children(headerBar, scrollArea, actionBarSlot);

        if (floatingBackAnchor != null) {
            return root.children(backdrop, mainStage, floatingBackAnchor);
        }
        return root.children(backdrop, mainStage);
    }

    public static void openDiscardConfirmModal(UiRoot uiRoot, InWorldGameRulesState state) {
        InWorldGameRulesStrings strings = state.strings();
        ModalDialog dialog = Ui.modalDialog(strings.discardTitle())
            .icon(IconId.WARNING)
            .body(
                Ui.label(strings.discardMessage())
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(13.5f)
            )
            .criticalAction(strings.discardConfirmLabel(), state::invokeDiscardAndClose)
            .secondaryAction(strings.discardCancelLabel(), null);
        dialog.openOn(uiRoot, DISCARD_DIALOG_ID, true, null);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("gamerules-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("gamerules-header"),
            root.findById("gamerules-content-column"),
            root.findById("gamerules-action-bar"),
            snap
        );
    }

    private static SettingRow buildRuleRow(
        GameRuleEntryModel rule,
        InWorldGameRulesState state,
        InWorldGameRulesStrings strings,
        boolean[] syncing,
        List<Runnable> rowSyncers
    ) {
        String idSuffix = sanitizeId(rule.id());
        Badge modifiedBadge = Ui.badge(strings.modifiedBadge(), Badge.Tone.WARNING)
            .id("gamerule-mod-" + idSuffix);
        modifiedBadge.visible(!rule.isDefault().getAsBoolean());

        EditorialButton revertBtn = Ui.editorialButton(strings.revertTooltip())
            .id("gamerule-revert-" + idSuffix)
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.UNDO)
            .tooltip(strings.revertTooltip())
            .size(30f, 30f)
            .iconSize(14f)
            .shrink(0f)
            .onClick(() -> {
                rule.onReset().run();
                state.setRuleInvalid(rule.id(), false);
                state.syncView();
            });
        revertBtn.visible(!rule.isDefault().getAsBoolean());

        UiNode<?> valueControl;
        if (rule.valueKind() == GameRuleEntryModel.ValueKind.BOOLEAN) {
            ToggleSwitch toggle = Ui.toggle(rule.booleanGetter().getAsBoolean())
                .id("gamerule-toggle-" + idSuffix)
                .stateLabels(strings.onLabel(), strings.offLabel())
                .onChange(val -> {
                    if (!syncing[0]) {
                        rule.booleanSetter().accept(val);
                        state.syncView();
                    }
                });
            valueControl = toggle;
            rowSyncers.add(() -> {
                boolean current = rule.booleanGetter().getAsBoolean();
                if (toggle.isChecked() != current) {
                    toggle.checked(current);
                }
                boolean changed = !rule.isDefault().getAsBoolean();
                modifiedBadge.visible(changed);
                revertBtn.visible(changed);
            });
        } else {
            TextInput intInput = Ui.textInput(rule.integerGetter().get())
                .id("gamerule-int-" + idSuffix)
                .width(108f)
                .height(32f)
                .validator(text -> rule.integerValidator().apply(text))
                .onChange(text -> {
                    if (syncing[0]) {
                        return;
                    }
                    String err = rule.integerValidator().apply(text);
                    if (err == null) {
                        rule.integerSetter().accept(text);
                        state.setRuleInvalid(rule.id(), false);
                    } else {
                        state.setRuleInvalid(rule.id(), true);
                    }
                });
            valueControl = intInput;
            rowSyncers.add(() -> {
                String current = rule.integerGetter().get();
                if (!state.hasInvalidRules() && !intInput.text().equals(current)) {
                    intInput.text(current);
                }
                boolean changed = !rule.isDefault().getAsBoolean();
                modifiedBadge.visible(changed);
                revertBtn.visible(changed);
            });
        }

        Box trailingCluster = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .shrink(0f)
            .children(modifiedBadge, revertBtn, valueControl);

        String desc = rule.description();
        String subtitle = desc != null && !desc.isBlank()
            ? desc
            : strings.formatDefault(rule.defaultValueText());

        return Ui.settingRow(rule.title(), subtitle)
            .id("gamerule-row-" + idSuffix)
            .cardStyle(true)
            .control(trailingCluster);
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) {
                sb.append(Character.toLowerCase(ch));
            } else {
                sb.append('-');
            }
        }
        return sb.toString();
    }

    private record IndexedRow(GameRuleEntryModel rule, SettingRow row) {}

    private record RuleGroupEntry(String categoryId, Box section, List<IndexedRow> rows) {}

    private static final class LoadingCardNode extends UiNode<LoadingCardNode> {
        private LoadingCardNode() {
            column();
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
            int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.86f : 0.72f);
            int border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.65f : 0.45f);
            canvas.surface(r, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    private static final class FrostedActionBar extends UiNode<FrostedActionBar> {
        private FrostedActionBar() {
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
            canvas.shadow(r, radius, 14f, 0f, 0f, 5f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, false);
            if (theme.acrylicBlurRadius() > 0f) {
                int tint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.88f : 0.78f);
                canvas.acrylic(r, radius, tint, theme.acrylicBlurRadius());
                canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.72f), BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.94f : 0.90f);
                canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.72f), BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpec = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.34f);
                canvas.surface(
                    new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f),
                    0f,
                    topSpec,
                    topSpec,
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
}
