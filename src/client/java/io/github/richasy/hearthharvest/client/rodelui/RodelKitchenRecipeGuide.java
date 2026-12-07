package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.client.screen.ClientRecipeBookCache;
import io.github.richasy.hearthharvest.content.recipe.KitchenRecipeSync.KitchenRecipeEntry;
import io.github.richasy.hearthharvest.content.recipe.KitchenRecipeSync.KitchenRecipeFillPayload;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.SearchableEntry;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reusable Rodel UI expandable Kitchen Recipe Book drawer shared across Cooking Pot, Fermentation
 * Keg, and Copper Kettle spatial container screens.
 */
final class RodelKitchenRecipeGuide {
    private static final int GRID_COLS = 5;
    private static final int GRID_ROWS = 3;
    private static final int PAGE_SIZE = GRID_COLS * GRID_ROWS;

    private final WorkstationRecipeStation homeStation;
    private final int containerId;
    private final Inventory playerInventory;
    private final int motifId;

    private WorkstationRecipeStation activeStation;
    private boolean open;
    private boolean craftableOnly;
    private String searchQuery = "";
    private int page;

    private List<KitchenRecipeEntry> filteredEntries = List.of();
    private Map<String, Integer> lastInventoryCounts = Map.of();
    private @Nullable KitchenRecipeEntry selectedEntry;
    private long lastRefreshMs;

    private final List<RecipeCellNode> gridCells = new ArrayList<>(PAGE_SIZE);
    private final List<DetailItemCellNode> detailIngCells = new ArrayList<>(6);
    private @Nullable DetailItemCellNode extraCell;
    private @Nullable DetailItemCellNode containerCell;
    private @Nullable Box extraGroup;
    private @Nullable DynamicLabel extraTagLabel;
    private @Nullable Box containerGroup;
    private @Nullable DynamicLabel pageLabel;
    private @Nullable DynamicLabel selectedNameLabel;
    private @Nullable DynamicLabel metaLabel;
    private @Nullable BevelButton fillBtn;
    private @Nullable BevelButton craftableBtn;
    private @Nullable BevelButton prevPageBtn;
    private @Nullable BevelButton nextPageBtn;
    private @Nullable SurfacePanel drawerPanel;

    RodelKitchenRecipeGuide(
        WorkstationRecipeStation homeStation,
        int containerId,
        Inventory playerInventory,
        int motifId
    ) {
        this.homeStation = homeStation;
        this.activeStation = homeStation;
        this.containerId = containerId;
        this.playerInventory = playerInventory;
        this.motifId = motifId;
    }

    boolean isOpen() {
        return open;
    }

    void setOpen(boolean open) {
        if (this.open != open) {
            this.open = open;
            if (open) {
                rebuildFiltered();
            }
        }
    }

    boolean toggle() {
        setOpen(!open);
        return open;
    }

    @Nullable KitchenRecipeEntry selectedEntry() {
        return selectedEntry;
    }

    List<KitchenRecipeEntry> filteredEntries() {
        return filteredEntries;
    }

    SurfacePanel buildDrawer(boolean compact, Runnable onToggleFilterRebuild) {
        rebuildFiltered();
        gridCells.clear();
        detailIngCells.clear();

        float drawerW = compact ? 250f : 276f;
        float cellSize = compact ? 40f : 44f;
        float cellGap = compact ? 4f : 5f;

        Label titleLbl = Ui.label(RodelHearthUi.tr(activeStation.titleKey()))
            .id("hh-guide-title")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .color(UiTheme::ink)
            .shrink(1f)
            .minWidth(0f);

        BevelButton filterBtn = Ui.button(RodelHearthUi.tr(
            craftableOnly ? "hearthharvest.container.recipe_book.filter_craftable" : "hearthharvest.container.recipe_book.filter_all"
        ))
            .id("hh-guide-craftable")
            .leadingIcon(IconId.FILTER)
            .role(craftableOnly ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
            .height(26f)
            .fontSize(11f)
            .horizontalPadding(8f)
            .shrink(0f)
            .tooltip(RodelHearthUi.tr("hearthharvest.container.recipe_book.filter_hint"))
            .onClick(() -> {
                craftableOnly = !craftableOnly;
                page = 0;
                rebuildFiltered();
                syncVisualControls();
                RodelHearthUi.playClick(Minecraft.getInstance());
            });
        this.craftableBtn = filterBtn;

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(titleLbl, Ui.spacer(), filterBtn);

        SegmentedControl<WorkstationRecipeStation> stationTabs = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(homeStation, RodelHearthUi.tr("hearthharvest.container.recipe_book.tab_station")),
                SegmentedControl.Item.of(WorkstationRecipeStation.CUTTING_BOARD, RodelHearthUi.tr("hearthharvest.container.recipe_book.tab_cutting"))
            ),
            activeStation
        )
            .id("hh-guide-station-tabs")
            .height(28f)
            .fontSize(11.5f)
            .widthPercent(1f)
            .onChange(nextStation -> {
                if (activeStation != nextStation) {
                    activeStation = nextStation;
                    page = 0;
                    selectedEntry = null;
                    rebuildFiltered();
                    RodelHearthUi.playClick(Minecraft.getInstance());
                    onToggleFilterRebuild.run();
                }
            });

        TextInput searchInput = Ui.searchBox(RodelHearthUi.tr("hearthharvest.container.recipe_book.search_hint"))
            .id("hh-guide-search")
            .text(searchQuery)
            .height(28f)
            .widthPercent(1f)
            .onChange(query -> {
                searchQuery = query != null ? query : "";
                page = 0;
                rebuildFiltered();
                syncVisualControls();
            });

        Box gridCol = Ui.column()
            .id("hh-guide-grid")
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(cellGap);

        for (int row = 0; row < GRID_ROWS; row++) {
            Box rowBox = Ui.row().gap(cellGap);
            for (int col = 0; col < GRID_COLS; col++) {
                int relIdx = row * GRID_COLS + col;
                RecipeCellNode cell = new RecipeCellNode(relIdx)
                    .id("hh-guide-cell-" + relIdx)
                    .size(cellSize, cellSize);
                gridCells.add(cell);
                rowBox.children(cell);
            }
            gridCol.children(rowBox);
        }

        BevelButton prevBtn = Ui.iconButton(IconId.CHEVRON_LEFT, "Previous page")
            .id("hh-guide-prev")
            .flat(true)
            .size(26f, 24f)
            .onClick(() -> {
                if (page > 0) {
                    page--;
                    syncVisualControls();
                    RodelHearthUi.playClick(Minecraft.getInstance());
                }
            });
        this.prevPageBtn = prevBtn;

        DynamicLabel pageLbl = Ui.dynamicLabel("1 / 1")
            .id("hh-guide-page")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::muted)
            .align(DrawCommand.TextAlign.CENTER)
            .grow(1f);
        this.pageLabel = pageLbl;

        BevelButton nextBtn = Ui.iconButton(IconId.CHEVRON_RIGHT, "Next page")
            .id("hh-guide-next")
            .flat(true)
            .size(26f, 24f)
            .onClick(() -> {
                int totalPages = RecipeGuideFilter.totalPages(filteredEntries.size(), PAGE_SIZE);
                if (page + 1 < totalPages) {
                    page++;
                    syncVisualControls();
                    RodelHearthUi.playClick(Minecraft.getInstance());
                }
            });
        this.nextPageBtn = nextBtn;

        Box pagerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(prevBtn, pageLbl, nextBtn);

        DynamicLabel selName = Ui.dynamicLabel(RodelHearthUi.tr("hearthharvest.container.recipe_book.select_hint"))
            .id("hh-guide-selected-name")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(UiTheme::ink)
            .widthPercent(1f);
        this.selectedNameLabel = selName;

        float miniSize = compact ? 30f : 32f;
        Box ingRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(4f);
        for (int i = 0; i < 6; i++) {
            DetailItemCellNode cell = new DetailItemCellNode(DetailRole.INGREDIENT, i).size(miniSize, miniSize);
            detailIngCells.add(cell);
            ingRow.children(cell);
        }
        this.extraCell = new DetailItemCellNode(DetailRole.EXTRA, 0).size(miniSize, miniSize);
        this.containerCell = new DetailItemCellNode(DetailRole.CONTAINER, 0).size(miniSize, miniSize);

        DynamicLabel extraLbl = Ui.dynamicLabel(RodelHearthUi.tr(
            activeStation == WorkstationRecipeStation.CUTTING_BOARD
                ? "hearthharvest.container.recipe_book.tool_label"
                : "hearthharvest.container.recipe_book.fluid_label"
        ))
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(10.5f)
            .color(UiTheme::muted)
            .shrink(0f);
        this.extraTagLabel = extraLbl;
        Box exGrp = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(5f)
            .children(extraCell, extraLbl);
        this.extraGroup = exGrp;

        Box contGrp = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(5f)
            .children(
                containerCell,
                Ui.label(RodelHearthUi.tr("hearthharvest.container.recipe_book.container_label"))
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .shrink(0f)
            );
        this.containerGroup = contGrp;

        Box auxDetailRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .children(
                exGrp,
                contGrp,
                Ui.spacer()
            );

        DynamicLabel metaLbl = Ui.dynamicLabel("")
            .id("hh-guide-meta")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(10.5f)
            .color(UiTheme::muted)
            .grow(1f)
            .minWidth(0f);
        this.metaLabel = metaLbl;

        BevelButton quickFillBtn = Ui.accentButton(RodelHearthUi.tr("hearthharvest.container.recipe_book.fill"))
            .id("hh-guide-fill")
            .leadingIcon(IconId.SPARKLE)
            .height(26f)
            .fontSize(11f)
            .horizontalPadding(10f)
            .shrink(0f)
            .tooltip(RodelHearthUi.tr("hearthharvest.container.recipe_book.fill_hint"))
            .onClick(() -> {
                if (selectedEntry != null) {
                    requestFill(selectedEntry, false);
                }
            });
        this.fillBtn = quickFillBtn;

        Box footerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(metaLbl, quickFillBtn);

        SurfacePanel panel = Ui.panel()
            .id("hh-recipe-guide-drawer")
            .localBlur(true)
            .elevatedShadow(true)
            .ornament(motifId, SurfaceOrnamentPayload.ROLE_SUPPORT)
            .ornamentIntensities(0.30f, 0.20f)
            .column()
            .width(drawerW)
            .padding(12f, 12f, 12f, 12f)
            .gap(8f)
            .visible(open)
            .children(
                headerRow,
                stationTabs,
                searchInput,
                gridCol,
                pagerRow,
                Ui.divider().widthPercent(1f),
                selName,
                ingRow,
                auxDetailRow,
                footerRow
            );
        this.drawerPanel = panel;
        syncVisualControls();
        return panel;
    }

    void syncFrame() {
        if (!open) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastRefreshMs >= 250L) {
            rebuildFiltered();
        }
        syncVisualControls();
    }

    void renderStratum3Items(GuiGraphicsExtractor graphics) {
        if (!open || drawerPanel == null || !drawerPanel.isVisible()) {
            return;
        }
        int startIdx = page * PAGE_SIZE;
        for (int rel = 0; rel < gridCells.size(); rel++) {
            int idx = startIdx + rel;
            if (idx >= filteredEntries.size()) {
                continue;
            }
            RecipeCellNode cell = gridCells.get(rel);
            Rect guiRect = RodelHearthUi.toGuiRect(cell.transformedBounds());
            if (!guiRect.isEmpty()) {
                RodelItemSlotRenderer.renderNativeItem(graphics, filteredEntries.get(idx).result(), guiRect, false, 300 + rel);
            }
        }

        if (selectedEntry != null) {
            long cycleIndex = System.currentTimeMillis() / 1200L;
            int ingCount = Math.min(detailIngCells.size(), selectedEntry.ingredients().size());
            for (int i = 0; i < ingCount; i++) {
                ItemStack shown = pickCycleStack(selectedEntry.ingredients().get(i), cycleIndex);
                if (!shown.isEmpty()) {
                    Rect guiRect = RodelHearthUi.toGuiRect(detailIngCells.get(i).transformedBounds());
                    if (!guiRect.isEmpty()) {
                        RodelItemSlotRenderer.renderNativeItem(graphics, shown, guiRect, false, 400 + i);
                    }
                }
            }
            if (extraCell != null && !selectedEntry.extraSlot().isEmpty()) {
                Rect guiRect = RodelHearthUi.toGuiRect(extraCell.transformedBounds());
                if (!guiRect.isEmpty()) {
                    RodelItemSlotRenderer.renderNativeItem(graphics, selectedEntry.extraSlot(), guiRect, false, 420);
                }
            }
            if (containerCell != null && !selectedEntry.container().isEmpty()) {
                Rect guiRect = RodelHearthUi.toGuiRect(containerCell.transformedBounds());
                if (!guiRect.isEmpty()) {
                    RodelItemSlotRenderer.renderNativeItem(graphics, selectedEntry.container(), guiRect, false, 421);
                }
            }
        }
    }

    boolean renderTooltip(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        if (!open || drawerPanel == null || !RodelHearthUi.containsGui(drawerPanel, mouseX, mouseY)) {
            return false;
        }
        int startIdx = page * PAGE_SIZE;
        for (int rel = 0; rel < gridCells.size(); rel++) {
            int idx = startIdx + rel;
            if (idx >= filteredEntries.size()) {
                continue;
            }
            if (RodelHearthUi.containsGui(gridCells.get(rel), mouseX, mouseY)) {
                KitchenRecipeEntry entry = filteredEntries.get(idx);
                List<Component> lines = new ArrayList<>();
                lines.add(entry.result().getHoverName().copy().withStyle(ChatFormatting.GOLD));
                lines.add(buildMetaLine(entry).copy().withStyle(ChatFormatting.GRAY));
                if (activeStation == homeStation && homeStation.supportsQuickFill()) {
                    lines.add(Component.translatable("hearthharvest.container.recipe_book.fill_hint").withStyle(ChatFormatting.DARK_GRAY));
                }
                graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
                return true;
            }
        }
        if (selectedEntry != null) {
            long cycleIndex = System.currentTimeMillis() / 1200L;
            int ingCount = Math.min(detailIngCells.size(), selectedEntry.ingredients().size());
            for (int i = 0; i < ingCount; i++) {
                if (RodelHearthUi.containsGui(detailIngCells.get(i), mouseX, mouseY)) {
                    ItemStack shown = pickCycleStack(selectedEntry.ingredients().get(i), cycleIndex);
                    if (!shown.isEmpty()) {
                        graphics.setTooltipForNextFrame(font, shown, mouseX, mouseY);
                        return true;
                    }
                }
            }
            if (extraCell != null && !selectedEntry.extraSlot().isEmpty()
                && RodelHearthUi.containsGui(extraCell, mouseX, mouseY)) {
                String labelKey = activeStation == WorkstationRecipeStation.CUTTING_BOARD
                    ? "hearthharvest.container.recipe_book.tool_label"
                    : "hearthharvest.container.recipe_book.fluid_label";
                graphics.setComponentTooltipForNextFrame(
                    font,
                    List.of(
                        Component.translatable(labelKey).withStyle(ChatFormatting.AQUA),
                        selectedEntry.extraSlot().getHoverName()
                    ),
                    mouseX,
                    mouseY
                );
                return true;
            }
            if (containerCell != null && !selectedEntry.container().isEmpty()
                && RodelHearthUi.containsGui(containerCell, mouseX, mouseY)) {
                graphics.setComponentTooltipForNextFrame(
                    font,
                    List.of(
                        Component.translatable("hearthharvest.container.recipe_book.container_label").withStyle(ChatFormatting.GOLD),
                        selectedEntry.container().getHoverName()
                    ),
                    mouseX,
                    mouseY
                );
                return true;
            }
        }
        return false;
    }

    boolean handleScroll(double mouseXGui, double mouseYGui, double scrollY) {
        if (!open || drawerPanel == null || !RodelHearthUi.containsGui(drawerPanel, mouseXGui, mouseYGui)) {
            return false;
        }
        int totalPages = RecipeGuideFilter.totalPages(filteredEntries.size(), PAGE_SIZE);
        if (scrollY < 0 && page + 1 < totalPages) {
            page++;
            syncVisualControls();
            RodelHearthUi.playClick(Minecraft.getInstance());
            return true;
        }
        if (scrollY > 0 && page > 0) {
            page--;
            syncVisualControls();
            RodelHearthUi.playClick(Minecraft.getInstance());
            return true;
        }
        return true;
    }

    void requestFill(KitchenRecipeEntry entry, boolean fillMax) {
        if (entry == null || activeStation != homeStation || !homeStation.supportsQuickFill()) {
            return;
        }
        if (ClientPlayNetworking.canSend(KitchenRecipeFillPayload.TYPE)) {
            ClientPlayNetworking.send(new KitchenRecipeFillPayload(containerId, homeStation.id(), entry.recipeId(), fillMax));
        }
        RodelHearthUi.playClick(Minecraft.getInstance());
    }

    private void syncVisualControls() {
        int totalPages = RecipeGuideFilter.totalPages(filteredEntries.size(), PAGE_SIZE);
        page = RecipeGuideFilter.clampPage(page, filteredEntries.size(), PAGE_SIZE);
        if (pageLabel != null) {
            pageLabel.setDynamicText((page + 1) + " / " + totalPages);
        }
        if (prevPageBtn != null) {
            prevPageBtn.enabled(page > 0);
        }
        if (nextPageBtn != null) {
            nextPageBtn.enabled(page + 1 < totalPages);
        }
        if (craftableBtn != null) {
            craftableBtn.label(RodelHearthUi.tr(
                craftableOnly ? "hearthharvest.container.recipe_book.filter_craftable" : "hearthharvest.container.recipe_book.filter_all"
            ));
            craftableBtn.role(craftableOnly ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD);
        }
        if (selectedNameLabel != null) {
            selectedNameLabel.setDynamicText(
                selectedEntry != null
                    ? selectedEntry.result().getHoverName().getString()
                    : (filteredEntries.isEmpty()
                        ? RodelHearthUi.tr("hearthharvest.container.recipe_book.empty")
                        : RodelHearthUi.tr("hearthharvest.container.recipe_book.select_hint"))
            );
        }
        if (metaLabel != null) {
            metaLabel.setDynamicText(selectedEntry != null ? buildMetaLine(selectedEntry).getString() : "");
        }
        boolean canFill = selectedEntry != null && activeStation == homeStation && homeStation.supportsQuickFill();
        if (fillBtn != null) {
            fillBtn.visible(canFill);
            fillBtn.enabled(canFill);
        }
        boolean hasExtra = selectedEntry != null && !selectedEntry.extraSlot().isEmpty();
        if (extraGroup != null) {
            extraGroup.visible(hasExtra);
        }
        if (extraCell != null) {
            extraCell.visible(hasExtra);
        }
        if (extraTagLabel != null) {
            extraTagLabel.setDynamicText(RodelHearthUi.tr(
                activeStation == WorkstationRecipeStation.CUTTING_BOARD
                    ? "hearthharvest.container.recipe_book.tool_label"
                    : "hearthharvest.container.recipe_book.fluid_label"
            ));
        }
        boolean hasContainer = selectedEntry != null && !selectedEntry.container().isEmpty();
        if (containerGroup != null) {
            containerGroup.visible(hasContainer);
        }
        if (containerCell != null) {
            containerCell.visible(hasContainer);
        }
    }

    private void rebuildFiltered() {
        lastRefreshMs = System.currentTimeMillis();
        lastInventoryCounts = snapshotInventoryCounts();
        List<KitchenRecipeEntry> raw = ClientRecipeBookCache.entriesFor(activeStation);
        List<SearchableEntry> searchable = new ArrayList<>(raw.size());
        for (KitchenRecipeEntry entry : raw) {
            searchable.add(toSearchable(entry));
        }
        List<Integer> indices = RecipeGuideFilter.filterIndices(searchable, searchQuery, craftableOnly, lastInventoryCounts);
        List<KitchenRecipeEntry> next = new ArrayList<>(indices.size());
        for (int idx : indices) {
            next.add(raw.get(idx));
        }
        filteredEntries = List.copyOf(next);
        page = RecipeGuideFilter.clampPage(page, filteredEntries.size(), PAGE_SIZE);
        if (selectedEntry != null) {
            boolean stillPresent = filteredEntries.stream().anyMatch(e -> e.recipeId().equals(selectedEntry.recipeId()));
            if (!stillPresent) {
                selectedEntry = filteredEntries.isEmpty() ? null : filteredEntries.getFirst();
            }
        } else if (!filteredEntries.isEmpty()) {
            selectedEntry = filteredEntries.getFirst();
        }
    }

    private boolean isCraftable(KitchenRecipeEntry entry) {
        return RecipeGuideFilter.canCraftFromInventory(toSearchable(entry).requiredIngredientChoices(), lastInventoryCounts);
    }

    private SearchableEntry toSearchable(KitchenRecipeEntry entry) {
        StringBuilder text = new StringBuilder();
        text.append(entry.result().getHoverName().getString()).append(' ');
        text.append(entry.recipeId().getPath().replace('_', ' ')).append(' ');
        List<Set<String>> choices = new ArrayList<>();
        for (List<ItemStack> ing : entry.ingredients()) {
            Set<String> ids = new HashSet<>();
            for (ItemStack s : ing) {
                if (!s.isEmpty()) {
                    ids.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
                    text.append(s.getHoverName().getString()).append(' ');
                }
            }
            choices.add(ids);
        }
        if (!entry.extraSlot().isEmpty()) {
            text.append(entry.extraSlot().getHoverName().getString()).append(' ');
            if (activeStation == WorkstationRecipeStation.FERMENTING_KEG) {
                choices.add(Set.of(BuiltInRegistries.ITEM.getKey(entry.extraSlot().getItem()).toString()));
            }
        }
        return new SearchableEntry(text.toString(), choices);
    }

    private Map<String, Integer> snapshotInventoryCounts() {
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = playerInventory.getItem(i);
            if (!stack.isEmpty()) {
                String key = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                counts.merge(key, stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    private static Component buildMetaLine(KitchenRecipeEntry entry) {
        if (entry.station() == WorkstationRecipeStation.CUTTING_BOARD) {
            return entry.extraSlot().isEmpty()
                ? Component.translatable("hearthharvest.container.recipe_book.title.cutting_board")
                : entry.extraSlot().getHoverName();
        }
        int secs = Math.max(1, Math.round(entry.processTicks() / 20.0F));
        Component timePart = Component.translatable("hearthharvest.container.recipe_book.time", secs);
        if (entry.station() == WorkstationRecipeStation.FERMENTING_KEG) {
            ThermalTier min = ThermalTier.fromLevel(entry.minTierLevel());
            ThermalTier max = ThermalTier.fromLevel(entry.maxTierLevel());
            Component range = min == max
                ? Component.translatable(min.translationKey())
                : Component.translatable(
                    "hearthharvest.container.recipe_book.temp_range",
                    Component.translatable(min.translationKey()),
                    Component.translatable(max.translationKey())
                );
            return timePart.copy().append(Component.literal(" · ")).append(range);
        }
        if (entry.station() == WorkstationRecipeStation.COPPER_KETTLE && entry.needWater()) {
            return timePart.copy().append(Component.literal(" · "))
                .append(Component.translatable("hearthharvest.container.recipe_book.needs_water"));
        }
        return timePart.copy().append(Component.literal(" · "))
            .append(Component.translatable("hearthharvest.container.recipe_book.needs_heat"));
    }

    private static ItemStack pickCycleStack(List<ItemStack> choices, long cycleIndex) {
        if (choices == null || choices.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int idx = (int) Math.floorMod(cycleIndex, choices.size());
        return choices.get(idx);
    }

    private enum DetailRole {
        INGREDIENT,
        EXTRA,
        CONTAINER
    }

    private final class RecipeCellNode extends UiNode<RecipeCellNode> {
        private final int relIndex;

        private RecipeCellNode(int relIndex) {
            this.relIndex = relIndex;
        }

        private @Nullable KitchenRecipeEntry entry() {
            int idx = page * PAGE_SIZE + relIndex;
            return idx >= 0 && idx < filteredEntries.size() ? filteredEntries.get(idx) : null;
        }

        @Override
        public boolean isInteractive() {
            return entry() != null;
        }

        @Override
        public CursorShape preferredCursor() {
            return entry() != null ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            KitchenRecipeEntry clicked = entry();
            if (button != 0 || clicked == null) {
                return false;
            }
            boolean alreadySelected = selectedEntry != null && selectedEntry.recipeId().equals(clicked.recipeId());
            selectedEntry = clicked;
            syncVisualControls();
            if ((alreadySelected || clickCount >= 2) && activeStation == homeStation && homeStation.supportsQuickFill()) {
                requestFill(clicked, false);
            } else {
                RodelHearthUi.playClick(Minecraft.getInstance());
            }
            return true;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            KitchenRecipeEntry e = entry();
            if (e == null) {
                int emptyBg = ColorUtil.withAlpha(theme.semantics().inputSurface(), 0.35f);
                int emptyEdge = ColorUtil.withAlpha(theme.edge(), 0.25f);
                canvas.surface(r, 0f, emptyBg, emptyBg, 1f, emptyEdge, BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            boolean selected = selectedEntry != null && selectedEntry.recipeId().equals(e.recipeId());
            boolean craftable = isCraftable(e);
            int bg = selected
                ? ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.85f : 0.78f)
                : (isHovered() ? theme.surfaceHover() : theme.semantics().inputSurface());
            int border = selected
                ? theme.primary()
                : (isHovered() ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.56f));
            canvas.surface(r, 0f, bg, bg, selected ? 1.5f : 1f, border, BevelStyle.INSET, theme.bevelHighlight(), theme.bevelShadow(), 0);
            if (craftable) {
                int dot = theme.semantics().success();
                canvas.surface(new Rect(r.right() - 6f, r.y() + 3f, 3f, 3f), 0f, dot, dot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private final class DetailItemCellNode extends UiNode<DetailItemCellNode> {
        private final DetailRole role;
        private final int index;

        private DetailItemCellNode(DetailRole role, int index) {
            this.role = role;
            this.index = index;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            boolean hasContent = switch (role) {
                case INGREDIENT -> selectedEntry != null && index < selectedEntry.ingredients().size();
                case EXTRA -> selectedEntry != null && !selectedEntry.extraSlot().isEmpty();
                case CONTAINER -> selectedEntry != null && !selectedEntry.container().isEmpty();
            };
            int border = switch (role) {
                case INGREDIENT -> hasContent ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.25f);
                case EXTRA -> theme.semantics().info();
                case CONTAINER -> theme.semantics().warning();
            };
            int bg = hasContent ? theme.semantics().inputSurface() : ColorUtil.withAlpha(theme.semantics().inputSurface(), 0.30f);
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.INSET, theme.bevelHighlight(), theme.bevelShadow(), 0);
        }
    }
}
