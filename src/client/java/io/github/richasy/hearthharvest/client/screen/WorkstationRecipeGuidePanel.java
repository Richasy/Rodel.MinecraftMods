package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.content.recipe.KitchenRecipeSync.KitchenRecipeEntry;
import io.github.richasy.hearthharvest.content.recipe.KitchenRecipeSync.KitchenRecipeFillPayload;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.SearchableEntry;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reusable warm-parchment Kitchen Recipe Book side drawer shared across Cooking Pot, Fermentation
 * Keg, and Copper Kettle screens. Supports live search, craftable filtering, Cutting Board lookup,
 * cycling tag ingredient previews, thermal/water metadata badges, and server-side quick-fill.
 */
public final class WorkstationRecipeGuidePanel {
    private static final Identifier PANEL_TEXTURE = HearthHarvestApi.id("textures/gui/recipe_guide_panel.png");
    public static final int PANEL_WIDTH = 148;
    public static final int PANEL_HEIGHT = 166;
    public static final int TOGGLE_BTN_SIZE = 16;

    private static final int GRID_COLS = 5;
    private static final int GRID_ROWS = 3;
    private static final int PAGE_SIZE = GRID_COLS * GRID_ROWS;
    private static final int GRID_OFFSET_X = 14;
    private static final int GRID_OFFSET_Y = 40;
    private static final int CELL_STRIDE_X = 24;
    private static final int CELL_STRIDE_Y = 22;
    private static final int CELL_BOX = 20;

    private final WorkstationRecipeStation homeStation;
    private final int containerId;
    private final Inventory playerInventory;

    private WorkstationRecipeStation activeStation;
    private boolean open;
    private boolean craftableOnly;
    private int panelX;
    private int panelY;
    private int page;
    private EditBox searchBox;
    private Font font;
    private Minecraft minecraft;

    private List<KitchenRecipeEntry> filteredEntries = List.of();
    private Map<String, Integer> lastInventoryCounts = Map.of();
    private KitchenRecipeEntry selectedEntry;
    private long lastRefreshMs;

    public WorkstationRecipeGuidePanel(
        WorkstationRecipeStation homeStation,
        int containerId,
        Inventory playerInventory
    ) {
        this.homeStation = homeStation;
        this.activeStation = homeStation;
        this.containerId = containerId;
        this.playerInventory = playerInventory;
    }

    /** Initializes or updates font, Minecraft handle, and search EditBox geometry on screen init/resize. */
    public void init(Minecraft minecraft, Font font, int screenWidth, int imageWidth, int topPos) {
        this.minecraft = minecraft;
        this.font = font;
        String existingQuery = searchBox != null ? searchBox.getValue() : "";
        boolean wasFocused = searchBox != null && searchBox.isFocused();
        this.searchBox = new EditBox(font, 0, 0, PANEL_WIDTH - 16, 12, Component.translatable("hearthharvest.container.recipe_book.search_hint"));
        this.searchBox.setBordered(false);
        this.searchBox.setMaxLength(48);
        this.searchBox.setTextColor(0xFF3E240E);
        this.searchBox.setTextShadow(false);
        this.searchBox.setHint(Component.translatable("hearthharvest.container.recipe_book.search_hint").withStyle(ChatFormatting.GRAY));
        this.searchBox.setValue(existingQuery);
        this.searchBox.setFocused(wasFocused);
        this.searchBox.setResponder(q -> {
            this.page = 0;
            rebuildFiltered();
        });
        updatePosition(screenWidth, imageWidth, topPos);
        rebuildFiltered();
    }

    /** Computes the container screen's shifted {@code leftPos} so the open drawer and GUI stay centered. */
    public int computeContainerLeft(int screenWidth, int imageWidth) {
        int centered = (screenWidth - imageWidth) / 2;
        if (!open) {
            return centered;
        }
        int combined = PANEL_WIDTH + 2 + imageWidth;
        if (screenWidth >= combined + 8) {
            return (screenWidth - combined) / 2 + PANEL_WIDTH + 2;
        }
        return Math.min(screenWidth - imageWidth - 4, PANEL_WIDTH + 4);
    }

    /** Updates drawer coordinates relative to the container's current {@code leftPos} and {@code topPos}. */
    public void updatePosition(int screenWidth, int imageWidth, int topPos) {
        int containerLeft = computeContainerLeft(screenWidth, imageWidth);
        this.panelX = Math.max(2, containerLeft - PANEL_WIDTH - 2);
        this.panelY = topPos;
        if (searchBox != null) {
            searchBox.setX(panelX + 9);
            searchBox.setY(panelY + 24);
        }
    }

    /** Returns true when the drawer is currently open. */
    public boolean isOpen() {
        return open;
    }

    /** Toggles open/closed state and recalculates layout position. */
    public int toggle(int screenWidth, int imageWidth, int topPos) {
        this.open = !this.open;
        if (open) {
            rebuildFiltered();
        } else if (searchBox != null) {
            searchBox.setFocused(false);
        }
        updatePosition(screenWidth, imageWidth, topPos);
        playClick();
        return computeContainerLeft(screenWidth, imageWidth);
    }

    /** Returns the currently active station tab (either the host workstation or Cutting Board). */
    public WorkstationRecipeStation activeStation() {
        return activeStation;
    }

    /** Returns the currently displayed filtered recipe list (useful for client tests). */
    public List<KitchenRecipeEntry> filteredEntries() {
        return filteredEntries;
    }

    /** Returns the currently selected recipe entry, if any. */
    public KitchenRecipeEntry selectedEntry() {
        return selectedEntry;
    }

    /** Draws the 16x16 Recipe Book toggle icon button on the host workstation screen. */
    public void renderToggleButton(GuiGraphicsExtractor graphics, int bx, int by, int mouseX, int mouseY) {
        boolean hovered = isInside(mouseX, mouseY, bx, by, TOGGLE_BTN_SIZE, TOGGLE_BTN_SIZE);
        int bg = open
            ? (hovered ? 0xFF4A9462 : 0xFF387A4E)
            : (hovered ? HearthGuiTheme.LEATHER_HOVER : HearthGuiTheme.LEATHER_BG);
        int inner = hovered ? HearthGuiTheme.BRASS_HOVER : (open ? 0xFF8BE0A2 : HearthGuiTheme.BRASS_RIM);
        graphics.fill(bx, by, bx + TOGGLE_BTN_SIZE, by + TOGGLE_BTN_SIZE, bg);
        graphics.outline(bx, by, TOGGLE_BTN_SIZE, TOGGLE_BTN_SIZE, HearthGuiTheme.LEATHER_OUTER);
        graphics.outline(bx + 1, by + 1, TOGGLE_BTN_SIZE - 2, TOGGLE_BTN_SIZE - 2, inner);
        // Crisp pixel-art open recipe book glyph
        graphics.fill(bx + 3, by + 4, bx + 8, by + 12, 0xFFFFF7E6);
        graphics.fill(bx + 9, by + 4, bx + 13, by + 12, 0xFFEADBC0);
        graphics.fill(bx + 8, by + 4, bx + 9, by + 12, 0xFF5A371A);
        graphics.fill(bx + 4, by + 6, bx + 7, by + 7, 0xFFB07D4F);
        graphics.fill(bx + 4, by + 8, bx + 7, by + 9, 0xFFB07D4F);
        graphics.fill(bx + 10, by + 6, bx + 12, by + 7, 0xFFB07D4F);
        graphics.fill(bx + 10, by + 8, bx + 12, by + 9, 0xFFB07D4F);
        graphics.fill(bx + 2, by + 12, bx + 14, by + 13, 0xFF422610);
    }

    /** Renders the warm-parchment drawer, tabs, search bar, recipe grid, and selected recipe detail tray. */
    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (!open || font == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastRefreshMs > 400L) {
            rebuildFiltered();
        }

        int x = panelX;
        int y = panelY;
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_TEXTURE, x, y, 0.0F, 0.0F, PANEL_WIDTH, PANEL_HEIGHT, 256, 256);

        // Top tab & craftable filter pills
        renderPill(graphics, x + 6, y + 6, 42, 13, Component.translatable("hearthharvest.container.recipe_book.tab_station"),
            activeStation == homeStation, mouseX, mouseY);
        renderPill(graphics, x + 50, y + 6, 42, 13, Component.translatable("hearthharvest.container.recipe_book.tab_cutting"),
            activeStation == WorkstationRecipeStation.CUTTING_BOARD, mouseX, mouseY);
        renderPill(graphics, x + 96, y + 6, 46, 13,
            Component.translatable(craftableOnly
                ? "hearthharvest.container.recipe_book.filter_craftable"
                : "hearthharvest.container.recipe_book.filter_all"),
            craftableOnly, mouseX, mouseY);

        // Search input box frame + widget
        graphics.fill(x + 6, y + 21, x + PANEL_WIDTH - 6, y + 35, 0xFFFCF7EC);
        graphics.outline(x + 6, y + 21, PANEL_WIDTH - 12, 14, searchBox != null && searchBox.isFocused() ? 0xFFB87328 : 0xFF9C7B52);
        if (searchBox != null) {
            searchBox.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
        }

        // Recipe grid (5 cols x 3 rows)
        int total = filteredEntries.size();
        int totalPages = RecipeGuideFilter.totalPages(total, PAGE_SIZE);
        page = RecipeGuideFilter.clampPage(page, total, PAGE_SIZE);
        if (total == 0) {
            Component empty = Component.translatable("hearthharvest.container.recipe_book.empty");
            drawCenteredNoShadow(graphics, empty, x + PANEL_WIDTH / 2, y + 68, 0xFF7A5E42);
        } else {
            int startIdx = page * PAGE_SIZE;
            int endIdx = Math.min(total, startIdx + PAGE_SIZE);
            for (int i = startIdx; i < endIdx; i++) {
                int rel = i - startIdx;
                int col = rel % GRID_COLS;
                int row = rel / GRID_COLS;
                int cx = x + GRID_OFFSET_X + col * CELL_STRIDE_X;
                int cy = y + GRID_OFFSET_Y + row * CELL_STRIDE_Y;
                KitchenRecipeEntry entry = filteredEntries.get(i);
                boolean craftable = isCraftable(entry);
                boolean selected = selectedEntry != null && selectedEntry.recipeId().equals(entry.recipeId());
                boolean hovered = isInside(mouseX, mouseY, cx, cy, CELL_BOX, CELL_BOX);
                int fillColor = selected
                    ? 0xFFFFF3D4
                    : (hovered ? 0xFFFFFBF0 : (craftable ? 0xFFEBF5DF : 0xFFFAF2E1));
                int borderColor = selected
                    ? 0xFFD4902A
                    : (hovered ? 0xFFC9781E : (craftable ? 0xFF529E63 : 0xFFC2A378));
                graphics.fill(cx, cy, cx + CELL_BOX, cy + CELL_BOX, fillColor);
                graphics.outline(cx, cy, CELL_BOX, CELL_BOX, borderColor);
                graphics.item(entry.result(), cx + 2, cy + 2);
            }
        }

        // Pagination bar
        renderSmallButton(graphics, x + 8, y + 107, 18, 11, Component.literal("<"), page > 0, mouseX, mouseY);
        drawCenteredNoShadow(graphics, Component.literal((page + 1) + " / " + totalPages), x + PANEL_WIDTH / 2, y + 109, 0xFF5A3D22);
        renderSmallButton(graphics, x + PANEL_WIDTH - 26, y + 107, 18, 11, Component.literal(">"), page + 1 < totalPages, mouseX, mouseY);

        // Divider & selected recipe detail tray
        graphics.fill(x + 6, y + 121, x + PANEL_WIDTH - 6, y + 122, 0x66A8885C);
        renderDetailTray(graphics, x, y, mouseX, mouseY);
    }

    private void renderDetailTray(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
        if (selectedEntry == null) {
            drawCenteredNoShadow(
                graphics,
                Component.translatable("hearthharvest.container.recipe_book.select_hint"),
                x + PANEL_WIDTH / 2,
                y + 138,
                0xFF7A5E42
            );
            return;
        }
        long cycleIndex = System.currentTimeMillis() / 1200L;
        int slotY = y + 125;
        int count = Math.min(6, selectedEntry.ingredients().size());
        for (int i = 0; i < count; i++) {
            int ix = x + 7 + i * 18;
            graphics.fill(ix, slotY, ix + 16, slotY + 16, 0x448B6B44);
            graphics.outline(ix, slotY, 16, 16, 0x888B6B44);
            ItemStack shown = pickCycleStack(selectedEntry.ingredients().get(i), cycleIndex);
            if (!shown.isEmpty()) {
                graphics.item(shown, ix, slotY);
            }
        }
        // Extra slot (Keg fluid base or Cutting Board tool)
        if (!selectedEntry.extraSlot().isEmpty()) {
            int ex = x + 7 + count * 18 + 4;
            if (ex + 16 <= x + 120) {
                graphics.fill(ex, slotY, ex + 16, slotY + 16, 0x444A8CC7);
                graphics.outline(ex, slotY, 16, 16, 0xAA3A76AD);
                graphics.item(selectedEntry.extraSlot(), ex, slotY);
            }
        }
        // Serving container slot on the right
        if (!selectedEntry.container().isEmpty()) {
            int cx = x + PANEL_WIDTH - 23;
            graphics.fill(cx, slotY, cx + 16, slotY + 16, 0x44B5653B);
            graphics.outline(cx, slotY, 16, 16, 0xAA8C4A26);
            graphics.item(selectedEntry.container(), cx, slotY);
        }

        // Bottom metadata summary & Fill button
        Component meta = buildMetaLine(selectedEntry);
        graphics.text(font, meta, x + 7, y + 148, 0xFF5A3D22, false);

        if (activeStation == homeStation && homeStation.supportsQuickFill()) {
            renderSmallButton(
                graphics,
                x + PANEL_WIDTH - 42,
                y + 145,
                36,
                14,
                Component.translatable("hearthharvest.container.recipe_book.fill"),
                true,
                mouseX,
                mouseY
            );
        }
    }

    /** Renders tooltips for hovered recipe icons, ingredient slots, or buttons inside the drawer. */
    public boolean renderTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!open || font == null) {
            return false;
        }
        int x = panelX;
        int y = panelY;
        if (!isInside(mouseX, mouseY, x, y, PANEL_WIDTH, PANEL_HEIGHT)) {
            return false;
        }
        if (isInside(mouseX, mouseY, x + 96, y + 6, 46, 13)) {
            graphics.setTooltipForNextFrame(font, Component.translatable("hearthharvest.container.recipe_book.filter_hint"), mouseX, mouseY);
            return true;
        }
        // Hovered grid recipe
        int startIdx = page * PAGE_SIZE;
        int endIdx = Math.min(filteredEntries.size(), startIdx + PAGE_SIZE);
        for (int i = startIdx; i < endIdx; i++) {
            int rel = i - startIdx;
            int cx = x + GRID_OFFSET_X + (rel % GRID_COLS) * CELL_STRIDE_X;
            int cy = y + GRID_OFFSET_Y + (rel / GRID_COLS) * CELL_STRIDE_Y;
            if (isInside(mouseX, mouseY, cx, cy, CELL_BOX, CELL_BOX)) {
                KitchenRecipeEntry entry = filteredEntries.get(i);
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
        // Hovered detail tray icons & Fill button
        if (selectedEntry != null) {
            long cycleIndex = System.currentTimeMillis() / 1200L;
            int slotY = y + 125;
            int count = Math.min(6, selectedEntry.ingredients().size());
            for (int i = 0; i < count; i++) {
                int ix = x + 7 + i * 18;
                if (isInside(mouseX, mouseY, ix, slotY, 16, 16)) {
                    ItemStack shown = pickCycleStack(selectedEntry.ingredients().get(i), cycleIndex);
                    if (!shown.isEmpty()) {
                        graphics.setTooltipForNextFrame(font, shown, mouseX, mouseY);
                        return true;
                    }
                }
            }
            if (!selectedEntry.extraSlot().isEmpty()) {
                int ex = x + 7 + count * 18 + 4;
                if (isInside(mouseX, mouseY, ex, slotY, 16, 16)) {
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
            }
            if (!selectedEntry.container().isEmpty()) {
                int cx = x + PANEL_WIDTH - 23;
                if (isInside(mouseX, mouseY, cx, slotY, 16, 16)) {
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
            if (activeStation == homeStation && homeStation.supportsQuickFill()
                && isInside(mouseX, mouseY, x + PANEL_WIDTH - 42, y + 145, 36, 14)) {
                graphics.setTooltipForNextFrame(font, Component.translatable("hearthharvest.container.recipe_book.fill_hint"), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    /** Handles mouse clicks inside the drawer; returns {@code true} if the click was consumed. */
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (!open) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        int x = panelX;
        int y = panelY;
        boolean insidePanel = isInside(mx, my, x, y, PANEL_WIDTH, PANEL_HEIGHT);
        if (!insidePanel) {
            if (searchBox != null) {
                searchBox.setFocused(false);
            }
            return false;
        }

        // Search box focus & click
        if (searchBox != null) {
            boolean inSearch = isInside(mx, my, x + 6, y + 21, PANEL_WIDTH - 12, 14);
            searchBox.setFocused(inSearch);
            if (inSearch) {
                searchBox.mouseClicked(event, isDoubleClick);
                return true;
            }
        }

        if (event.button() != 0) {
            return true;
        }

        // Tabs & craftable filter
        if (isInside(mx, my, x + 6, y + 6, 42, 13)) {
            if (activeStation != homeStation) {
                activeStation = homeStation;
                page = 0;
                selectedEntry = null;
                rebuildFiltered();
                playClick();
            }
            return true;
        }
        if (isInside(mx, my, x + 50, y + 6, 42, 13)) {
            if (activeStation != WorkstationRecipeStation.CUTTING_BOARD) {
                activeStation = WorkstationRecipeStation.CUTTING_BOARD;
                page = 0;
                selectedEntry = null;
                rebuildFiltered();
                playClick();
            }
            return true;
        }
        if (isInside(mx, my, x + 96, y + 6, 46, 13)) {
            craftableOnly = !craftableOnly;
            page = 0;
            rebuildFiltered();
            playClick();
            return true;
        }

        // Pagination buttons
        int totalPages = RecipeGuideFilter.totalPages(filteredEntries.size(), PAGE_SIZE);
        if (isInside(mx, my, x + 8, y + 107, 18, 11) && page > 0) {
            page--;
            playClick();
            return true;
        }
        if (isInside(mx, my, x + PANEL_WIDTH - 26, y + 107, 18, 11) && page + 1 < totalPages) {
            page++;
            playClick();
            return true;
        }

        // Fill button
        if (selectedEntry != null && activeStation == homeStation && homeStation.supportsQuickFill()
            && isInside(mx, my, x + PANEL_WIDTH - 42, y + 145, 36, 14)) {
            requestFill(selectedEntry, event.hasShiftDown());
            return true;
        }

        // Grid recipe click (select; clicking an already-selected station recipe also fills it)
        int startIdx = page * PAGE_SIZE;
        int endIdx = Math.min(filteredEntries.size(), startIdx + PAGE_SIZE);
        for (int i = startIdx; i < endIdx; i++) {
            int rel = i - startIdx;
            int cx = x + GRID_OFFSET_X + (rel % GRID_COLS) * CELL_STRIDE_X;
            int cy = y + GRID_OFFSET_Y + (rel / GRID_COLS) * CELL_STRIDE_Y;
            if (isInside(mx, my, cx, cy, CELL_BOX, CELL_BOX)) {
                KitchenRecipeEntry clicked = filteredEntries.get(i);
                boolean alreadySelected = selectedEntry != null && selectedEntry.recipeId().equals(clicked.recipeId());
                selectedEntry = clicked;
                if ((alreadySelected || isDoubleClick || event.hasShiftDown())
                    && activeStation == homeStation && homeStation.supportsQuickFill()) {
                    requestFill(clicked, event.hasShiftDown());
                } else {
                    playClick();
                }
                return true;
            }
        }
        return true;
    }

    /** Handles mouse wheel scrolling over the drawer to switch pages cleanly. */
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!open || !isInside(mouseX, mouseY, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT)) {
            return false;
        }
        int totalPages = RecipeGuideFilter.totalPages(filteredEntries.size(), PAGE_SIZE);
        if (scrollY < 0 && page + 1 < totalPages) {
            page++;
            playClick();
            return true;
        }
        if (scrollY > 0 && page > 0) {
            page--;
            playClick();
            return true;
        }
        return true;
    }

    /** Forwards key presses to the focused search box so typing 'E' does not close the screen. */
    public boolean keyPressed(KeyEvent event) {
        if (!open || searchBox == null || !searchBox.isFocused()) {
            return false;
        }
        if (event.isEscape()) {
            searchBox.setFocused(false);
            return true;
        }
        searchBox.keyPressed(event);
        return true;
    }

    /** Forwards typed characters to the focused search box. */
    public boolean charTyped(CharacterEvent event) {
        if (!open || searchBox == null || !searchBox.isFocused()) {
            return false;
        }
        return searchBox.charTyped(event);
    }

    /** Sends a C2S quick-fill packet for {@code entry}. */
    public void requestFill(KitchenRecipeEntry entry, boolean fillMax) {
        if (entry == null || activeStation != homeStation || !homeStation.supportsQuickFill()) {
            return;
        }
        ClientPlayNetworking.send(new KitchenRecipeFillPayload(containerId, homeStation.id(), entry.recipeId(), fillMax));
        playClick();
    }

    private void rebuildFiltered() {
        lastRefreshMs = System.currentTimeMillis();
        lastInventoryCounts = snapshotInventoryCounts();
        List<KitchenRecipeEntry> raw = ClientRecipeBookCache.entriesFor(activeStation);
        List<SearchableEntry> searchable = new ArrayList<>(raw.size());
        for (KitchenRecipeEntry entry : raw) {
            searchable.add(toSearchable(entry));
        }
        String query = searchBox != null ? searchBox.getValue() : "";
        List<Integer> indices = RecipeGuideFilter.filterIndices(searchable, query, craftableOnly, lastInventoryCounts);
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

    private Component buildMetaLine(KitchenRecipeEntry entry) {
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

    private void renderPill(
        GuiGraphicsExtractor graphics,
        int bx,
        int by,
        int bw,
        int bh,
        Component label,
        boolean active,
        int mouseX,
        int mouseY
    ) {
        boolean hovered = isInside(mouseX, mouseY, bx, by, bw, bh);
        int bg = active ? HearthGuiTheme.LEATHER_BG : (hovered ? 0xFFEEE0C4 : 0xFFE3D0AE);
        int border = active ? HearthGuiTheme.LEATHER_OUTER : (hovered ? 0xFF8C5D30 : 0xFFB08D60);
        int textColor = active ? HearthGuiTheme.IVORY_TEXT : HearthGuiTheme.LABEL_INK;
        graphics.fill(bx, by, bx + bw, by + bh, bg);
        if (active) {
            graphics.fill(bx + 1, by + 1, bx + bw - 1, by + 2, 0xFFE8BA5A);
        }
        graphics.outline(bx, by, bw, bh, border);
        drawCenteredNoShadow(graphics, label, bx + bw / 2, by + 3, textColor);
    }

    private void renderSmallButton(
        GuiGraphicsExtractor graphics,
        int bx,
        int by,
        int bw,
        int bh,
        Component label,
        boolean enabled,
        int mouseX,
        int mouseY
    ) {
        boolean hovered = enabled && isInside(mouseX, mouseY, bx, by, bw, bh);
        HearthGuiTheme.drawLeatherButton(graphics, font, bx, by, bw, bh, label, enabled, hovered);
    }

    private void drawCenteredNoShadow(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        graphics.text(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    private void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
