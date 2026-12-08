package io.github.richasy.rodel.ui.mc.compat.jei;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.adapter.InputMapper;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.common.input.IInternalKeyMappings;
import mezz.jei.common.input.UserInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 100% native Rodel UI right-edge Companion Dock backed by JEI Core ({@link RodelJeiCoreFacade}).
 *
 * <p>Replaces JEI's legacy wall-to-wall grid, detached bottom search field, and floating corner
 * buttons with one cohesive architectural frosted-glass workstation drawer featuring:
 * <ul>
 *   <li>Segmented mode switcher ({@code Catalog} / {@code Saved} / {@code Recent})</li>
 *   <li>Native Rodel {@link TextInput} search bar with FreeType 2 MiSans &amp; SDL 3.4 CJK IME</li>
 *   <li>Live match telemetry and frosted {@code @mod} / prefix autocomplete dropdown</li>
 *   <li>Spacious 20×20 carved Rodel slot wells with 3px breathing rhythm &amp; Reveal hover</li>
 *   <li>Integrated pagination and Cheat-Mode controls inside the drawer footer</li>
 * </ul>
 */
public final class RodelJeiDockOverlay {
    public enum DockTab {
        CATALOG,
        BOOKMARKS,
        HISTORY
    }

    private static final float DESIGN_SCALE = RodelJeiThemeRenderer.DESIGN_SCALE;
    private static final int DOCK_MARGIN_RIGHT = 6;
    private static final int DOCK_MARGIN_V = 8;
    private static final int PAD_X = 7;
    private static final int SLOT_SIZE = 20;
    private static final int SLOT_GAP = 3;
    private static final int HEADER_TABS_H = 20;
    private static final int SEARCH_H = 19;
    private static final int META_H = 12;
    private static final int FOOTER_H = 20;

    private static final RodelJeiDockOverlay INSTANCE = new RodelJeiDockOverlay();

    private final RodelScreenHost searchHost = new RodelScreenHost();
    private final Box searchRoot = Ui.box().id("jei-dock-search-root").fillSize();
    private final TextInput searchInput;
    private boolean searchHostAttached;
    private boolean syncingSearchText;

    private DockTab activeTab = DockTab.CATALOG;
    private int catalogPage;
    private int bookmarksPage;
    private int historyPage;
    private String lastSyncedFilter = "";
    private int selectedSuggestionIndex;
    private List<RodelJeiCoreFacade.SearchSuggestion> activeSuggestions = List.of();

    private @Nullable Screen lastScreen;
    private DockLayout cachedLayout = DockLayout.EMPTY;
    private List<ITypedIngredient<?>> cachedVisibleItems = List.of();
    private int cachedTotalItems;
    private int cachedTotalPages = 1;
    private int cachedPageIndex;

    private record DockLayout(
        boolean visible,
        int screenWidth,
        int screenHeight,
        Rect panelRect,
        Rect tabCatalogRect,
        Rect tabBookmarksRect,
        Rect tabHistoryRect,
        Rect searchRect,
        Rect metaRect,
        Rect clearFilterRect,
        float topDividerY,
        float bottomDividerY,
        Rect gridRect,
        int cols,
        int rows,
        List<Rect> cellRects,
        Rect prevPageRect,
        Rect pageLabelRect,
        Rect nextPageRect,
        Rect cheatButtonRect
    ) {
        static final DockLayout EMPTY = new DockLayout(
            false, 0, 0, Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO,
            Rect.ZERO, Rect.ZERO, 0f, 0f, Rect.ZERO, 0, 0, List.of(),
            Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO
        );
    }

    private RodelJeiDockOverlay() {
        this.searchInput = TextInput.searchBox()
            .id("rodel-jei-dock-search")
            .fontSize(12.0f)
            .frosted(false)
            .chromeless(true)
            .clearable(true)
            .clearOnEscape(false)
            .absolute()
            .left(0f)
            .top(0f)
            .width(200f)
            .height(38f)
            .visible(true)
            .onChange(value -> {
                if (!syncingSearchText) {
                    RodelJeiCoreFacade.get().setFilterText(value);
                    lastSyncedFilter = value;
                    catalogPage = 0;
                    if (activeTab != DockTab.CATALOG && !value.isEmpty()) {
                        activeTab = DockTab.CATALOG;
                    }
                    refreshSuggestions(value);
                }
            });
        this.searchRoot.children(this.searchInput);
    }

    public static RodelJeiDockOverlay get() {
        return INSTANCE;
    }

    /**
     * Computes the calibrated right-edge dock reserve in Rodel logical pixels (2.0x GUI pixels)
     * so Rodel's 23 spatial container screens frame beside this dock with exact 6px breathing gap.
     */
    public static float reservedRightDockLogicalPx(float viewportLogicalWidth) {
        if (!RodelJeiBridge.isOverhaulActive() || viewportLogicalWidth < 940f) {
            return 0f;
        }
        if (!RodelJeiCoreFacade.get().isOverlayEnabled()) {
            return 0f;
        }
        float guiWidth = viewportLogicalWidth * DESIGN_SCALE;
        int cols = preferredColumnCount(guiWidth);
        int dockW = dockWidthForColumns(cols);
        // Dock width + 6px outer right margin + 6px breathing gap beside the container studio.
        return (dockW + DOCK_MARGIN_RIGHT + 6) / DESIGN_SCALE;
    }

    public DockTab activeTab() {
        return activeTab;
    }

    public void setActiveTab(DockTab tab) {
        if (tab != null) {
            this.activeTab = tab;
        }
    }

    public void focusSearch() {
        if (searchHostAttached) {
            searchHost.uiRoot().focus(searchInput);
            refreshSuggestions(searchInput.text());
        }
    }

    public void clearFocus() {
        if (searchHostAttached && searchHost.capturesTextInput()) {
            searchHost.clearFocus();
        }
        activeSuggestions = List.of();
    }

    public boolean capturesTextInput() {
        return RodelJeiBridge.isOverhaulActive()
            && cachedLayout.visible()
            && searchHostAttached
            && searchHost.capturesTextInput();
    }

    public boolean isVisible() {
        return cachedLayout.visible();
    }

    public Rect panelRectGui() {
        return cachedLayout.panelRect();
    }

    public void onScreenChanged(@Nullable Screen nextScreen) {
        if (nextScreen != lastScreen) {
            clearFocus();
            lastScreen = nextScreen;
            if (nextScreen == null) {
                cachedLayout = DockLayout.EMPTY;
            }
        }
    }

    public void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null) {
            return;
        }
        Screen cur = mc.gui.screen();
        if (cur != lastScreen) {
            onScreenChanged(cur);
        }
        if (cur == null || !RodelJeiBridge.isOverhaulActive() || !RodelJeiCoreFacade.get().isReady()) {
            return;
        }
        syncFilterFromCore();
    }

    public boolean preeditUpdated(PreeditEvent event) {
        return capturesTextInput() && searchHost.preeditUpdated(event);
    }

    public boolean charTyped(CharacterEvent event) {
        if (!capturesTextInput()) {
            return false;
        }
        return searchHost.charTyped(event);
    }

    public boolean keyReleased(KeyEvent event) {
        return capturesTextInput() && searchHost.keyReleased(event);
    }

    public boolean keyPressed(Screen screen, KeyEvent event, double mouseX, double mouseY) {
        if (!RodelJeiBridge.isOverhaulActive() || !RodelJeiCoreFacade.get().isReady()) {
            return false;
        }
        if (capturesTextInput()) {
            if (!activeSuggestions.isEmpty()) {
                int coreKey = InputMapper.toCoreKeyCode(event.key());
                if (coreKey == KeyCode.DOWN) {
                    selectedSuggestionIndex = (selectedSuggestionIndex + 1) % activeSuggestions.size();
                    return true;
                }
                if (coreKey == KeyCode.UP) {
                    selectedSuggestionIndex = (selectedSuggestionIndex - 1 + activeSuggestions.size()) % activeSuggestions.size();
                    return true;
                }
                if (coreKey == KeyCode.TAB || coreKey == KeyCode.ENTER) {
                    acceptSuggestion(selectedSuggestionIndex);
                    return true;
                }
            }
            if (event.isEscape()) {
                if (!searchInput.isComposingText()) {
                    if (!activeSuggestions.isEmpty()) {
                        activeSuggestions = List.of();
                    } else {
                        clearFocus();
                    }
                    return true;
                }
            }
            return searchHost.keyPressed(event);
        }

        // Global JEI keybindings when no text box is focused.
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        IInternalKeyMappings keys = core.keyMappings();
        UserInput userInput = UserInput.fromVanilla(event);

        if (keys != null) {
            if (userInput.is(keys.getToggleOverlay())) {
                core.toggleOverlayEnabled();
                clearFocus();
                return true;
            }
            if (cachedLayout.visible() && userInput.is(keys.getFocusSearch())) {
                focusSearch();
                return true;
            }
            if (cachedLayout.visible() && userInput.is(keys.getToggleBookmarkOverlay())) {
                activeTab = activeTab == DockTab.BOOKMARKS ? DockTab.CATALOG : DockTab.BOOKMARKS;
                return true;
            }
            if (userInput.is(keys.getToggleCheatMode())) {
                core.toggleCheatMode();
                return true;
            }
        }

        // Hover-sensitive R (Recipes), U (Uses), A (Bookmark) across both our Dock & Container slots!
        ITypedIngredient<?> hovered = findIngredientAt(screen, mouseX, mouseY);
        if (hovered != null && keys != null) {
            if (userInput.is(keys.getShowRecipe())) {
                openRecipesFor(screen, hovered, RecipeIngredientRole.OUTPUT);
                return true;
            }
            if (userInput.is(keys.getShowUses())) {
                openRecipesFor(screen, hovered, RecipeIngredientRole.INPUT);
                return true;
            }
            if (userInput.is(keys.getBookmark())) {
                core.toggleBookmark(hovered);
                return true;
            }
        }

        // Page navigation hotkeys when pointer is over the dock.
        if (cachedLayout.visible() && cachedLayout.panelRect().contains((float) mouseX, (float) mouseY) && keys != null) {
            if (userInput.is(keys.getNextPage())) {
                stepPage(1);
                return true;
            }
            if (userInput.is(keys.getPreviousPage())) {
                stepPage(-1);
                return true;
            }
        }
        return false;
    }

    public boolean mouseClicked(Screen screen, MouseButtonEvent event) {
        if (!RodelJeiBridge.isOverhaulActive() || !RodelJeiCoreFacade.get().isReady()) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        boolean shift = event.hasShiftDown();
        boolean ctrl = event.hasControlDown();

        if (cachedLayout.visible()) {
            // 1. Autocomplete popover clicks take top priority.
            if (!activeSuggestions.isEmpty()) {
                Rect pop = suggestionPopoverRect(cachedLayout, activeSuggestions.size());
                if (pop.contains((float) mx, (float) my)) {
                    int row = (int) ((my - pop.y() - 3f) / 16f);
                    if (row >= 0 && row < activeSuggestions.size()) {
                        acceptSuggestion(row);
                    }
                    return true;
                }
            }

            // 2. Search input click.
            if (cachedLayout.searchRect().contains((float) mx, (float) my)) {
                if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                    setSearchTextAndSync("");
                    focusSearch();
                    return true;
                }
                focusSearch();
                searchHost.mouseClicked(event);
                return true;
            }

            // Clicking anywhere outside the search bar releases search focus cleanly.
            if (capturesTextInput()) {
                clearFocus();
            }

            // 3. Dock panel interactions.
            if (cachedLayout.panelRect().contains((float) mx, (float) my)) {
                if (cachedLayout.tabCatalogRect().contains((float) mx, (float) my)) {
                    activeTab = DockTab.CATALOG;
                    return true;
                }
                if (cachedLayout.tabBookmarksRect().contains((float) mx, (float) my)) {
                    activeTab = DockTab.BOOKMARKS;
                    return true;
                }
                if (cachedLayout.tabHistoryRect().contains((float) mx, (float) my)) {
                    activeTab = DockTab.HISTORY;
                    return true;
                }
                if (!lastSyncedFilter.isEmpty() && cachedLayout.clearFilterRect().contains((float) mx, (float) my)) {
                    setSearchTextAndSync("");
                    return true;
                }
                if (cachedLayout.prevPageRect().contains((float) mx, (float) my)) {
                    stepPage(-1);
                    return true;
                }
                if (cachedLayout.nextPageRect().contains((float) mx, (float) my)) {
                    stepPage(1);
                    return true;
                }
                if (cachedLayout.cheatButtonRect().contains((float) mx, (float) my)) {
                    if (ctrl || button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT) {
                        RodelJeiCoreFacade.get().toggleCheatMode();
                    }
                    return true;
                }

                int cellIdx = findCellIndexAt(mx, my);
                if (cellIdx >= 0 && cellIdx < cachedVisibleItems.size()) {
                    ITypedIngredient<?> clicked = cachedVisibleItems.get(cellIdx);
                    RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
                    if (core.isCheatModeEnabled()) {
                        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                            core.giveIngredient(clicked, !shift);
                            return true;
                        }
                        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                            core.giveIngredient(clicked, false);
                            return true;
                        }
                    } else {
                        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                            openRecipesFor(screen, clicked, RecipeIngredientRole.OUTPUT);
                            return true;
                        }
                        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                            openRecipesFor(screen, clicked, RecipeIngredientRole.INPUT);
                            return true;
                        }
                    }
                    if (button == InputConstants.MOUSE_BUTTON_MIDDLE) {
                        core.toggleBookmark(clicked);
                        return true;
                    }
                    return true;
                }
                return true;
            }
        } else if (capturesTextInput()) {
            clearFocus();
        }

        // 4. Container clickable recipe areas (e.g. Furnace / modded machine arrow).
        if (button == InputConstants.MOUSE_BUTTON_LEFT && screen instanceof AbstractContainerScreen<?>) {
            Optional<IGuiClickableArea> areaOpt = RodelJeiCoreFacade.get().findClickableAreaUnderMouse(screen, mx, my);
            if (areaOpt.isPresent()) {
                var rt = RodelJeiCoreFacade.get().runtime();
                if (rt != null) {
                    areaOpt.get().onClick(rt.getJeiHelpers().getFocusFactory(), rt.getRecipesGui());
                    return true;
                }
            }
        }
        return false;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (capturesTextInput()) {
            return searchHost.mouseReleased(event);
        }
        return false;
    }

    public boolean mouseDragged(MouseButtonEvent event) {
        if (capturesTextInput()) {
            return searchHost.mouseDragged(event);
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollDeltaY) {
        if (!RodelJeiBridge.isOverhaulActive() || !cachedLayout.visible() || scrollDeltaY == 0.0) {
            return false;
        }
        if (cachedLayout.panelRect().contains((float) mouseX, (float) mouseY)) {
            stepPage(scrollDeltaY < 0.0 ? 1 : -1);
            return true;
        }
        return false;
    }

    public void render(
        Screen screen,
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || screen == null || graphics == null || !RodelJeiBridge.isOverhaulActive()) {
            cachedLayout = DockLayout.EMPTY;
            return;
        }
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        if (!core.isReady() || !core.isOverlayEnabled() || !core.supportsOverlay(screen)) {
            cachedLayout = DockLayout.EMPTY;
            return;
        }
        if (screen != lastScreen) {
            onScreenChanged(screen);
        }

        syncFilterFromCore();
        DockLayout layout = solveLayout(screen);
        cachedLayout = layout;
        if (!layout.visible()) {
            return;
        }

        // Gather active tab's item list and resolve current page slice.
        List<ITypedIngredient<?>> sourceList = switch (activeTab) {
            case CATALOG -> core.getFilteredIngredients();
            case BOOKMARKS -> filterBySearchText(core, core.getBookmarkedIngredients(), lastSyncedFilter);
            case HISTORY -> filterBySearchText(core, core.getHistoryIngredients(), lastSyncedFilter);
        };
        int pageCapacity = Math.max(1, layout.cols() * layout.rows());
        int totalPages = Math.max(1, (sourceList.size() + pageCapacity - 1) / pageCapacity);
        int page = clampActivePage(totalPages);
        int startIdx = page * pageCapacity;
        int endIdx = Math.min(sourceList.size(), startIdx + pageCapacity);
        List<ITypedIngredient<?>> visibleItems = startIdx < endIdx
            ? sourceList.subList(startIdx, endIdx)
            : List.of();
        cachedVisibleItems = visibleItems;
        cachedTotalItems = sourceList.size();
        cachedTotalPages = totalPages;
        cachedPageIndex = page;

        UiTheme theme = RodelJeiThemeRenderer.activeTheme();
        RodelJeiThemeRenderer.JeiSurfaceStyle studioStyle = screen instanceof RodelRecipeStudioScreen studio
            ? studio.activeSurfaceStyle(theme)
            : null;
        RodelJeiThemeRenderer.JeiSurfaceStyle dockStyle = RodelJeiThemeRenderer.resolveDockStyle(theme, screen, activeTab, studioStyle);
        int accent = dockStyle.accentColor();
        boolean zh = RodelJeiThemeRenderer.isChineseLocale();
        boolean filterNoMatches = !lastSyncedFilter.isEmpty() && sourceList.isEmpty();
        int prevScopedAccent = RodelJeiThemeRenderer.pushScopedAccent(accent);
        try {

        // Sync native Rodel search TextInput geometry.
        ensureSearchHostAttached(mc, screen.width, screen.height);
        searchInput
            .placeholder(zh ? "搜索物品、@模组、#标签..." : "Search items, @mod, #tag...")
            .left(layout.searchRect().x() / DESIGN_SCALE)
            .top(layout.searchRect().y() / DESIGN_SCALE)
            .width(layout.searchRect().width() / DESIGN_SCALE)
            .height(layout.searchRect().height() / DESIGN_SCALE);

        // Stratum A: Main sealed frosted glass dock panel with GPU ambient aura & engraved SDF motif.
        RodelJeiThemeRenderer.drawStudioSlab(graphics, theme, layout.panelRect(), dockStyle, SurfaceOrnamentPayload.ROLE_HERO, true);
        graphics.nextStratum();

        // Stratum B: Header tabs, Search box frame, Telemetry row, Hairlines, Carved slot wells, Footer buttons.
        int bookmarkCount = core.getBookmarkedIngredients().size();
        int catalogTabAccent = studioStyle != null ? studioStyle.accentColor() : (theme.isHighContrast() ? theme.focus() : RodelJeiThemeRenderer.resolveDockStyle(theme, screen, DockTab.CATALOG, null).accentColor());
        int bookmarkTabAccent = theme.isHighContrast() ? theme.focus() : theme.containers().brassGold();
        int historyTabAccent = theme.isHighContrast() ? theme.focus() : theme.containers().cartographyTeal();
        drawHeaderTab(graphics, mc, theme, dockStyle, layout.tabCatalogRect(), IconId.GRID, zh ? "物品" : "Items", 0, activeTab == DockTab.CATALOG, mouseX, mouseY, catalogTabAccent);
        drawHeaderTab(graphics, mc, theme, dockStyle, layout.tabBookmarksRect(), IconId.STAR, zh ? "收藏" : "Saved", bookmarkCount, activeTab == DockTab.BOOKMARKS, mouseX, mouseY, bookmarkTabAccent);
        drawHeaderTab(graphics, mc, theme, dockStyle, layout.tabHistoryRect(), IconId.CLOCK, zh ? "历史" : "Recent", 0, activeTab == DockTab.HISTORY, mouseX, mouseY, historyTabAccent);

        drawSearchInputBackdrop(graphics, theme, dockStyle, layout.searchRect(), searchInput.isFocused(), filterNoMatches, mouseX, mouseY);

        // Live telemetry strip below search bar.
        String countLabel = formatTelemetryCount(sourceList.size(), activeTab, !lastSyncedFilter.isEmpty(), zh);
        RodelJeiThemeRenderer.drawLeftText(
            graphics, mc.font, countLabel,
            layout.metaRect().x(), layout.metaRect().y(),
            layout.metaRect().width() - 34f, layout.metaRect().height(),
            FontRole.UI_REGULAR, 10.5f,
            filterNoMatches ? (theme.isHighContrast() ? theme.focus() : theme.semantics().critical()) : theme.muted()
        );
        if (!lastSyncedFilter.isEmpty()) {
            boolean clearHot = layout.clearFilterRect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawRightText(
                graphics, mc.font, zh ? "清空" : "Clear",
                layout.clearFilterRect().x(), layout.clearFilterRect().y(),
                layout.clearFilterRect().width(), layout.clearFilterRect().height(),
                FontRole.UI_SEMIBOLD, 10.5f,
                clearHot ? accent : theme.muted()
            );
        } else {
            RodelJeiThemeRenderer.drawRightText(
                graphics, mc.font, "@mod  #tag",
                layout.metaRect().x() + layout.metaRect().width() - 56f, layout.metaRect().y(),
                56f, layout.metaRect().height(),
                FontRole.UI_REGULAR, 10.0f,
                ColorUtil.withAlpha(theme.muted(), theme.isHighContrast() ? 0.90f : 0.65f)
            );
        }

        // Clean architectural hairlines separating header -> grid -> footer.
        RodelJeiThemeRenderer.drawHairline(
            graphics, theme,
            layout.panelRect().x() + PAD_X, layout.topDividerY(),
            layout.panelRect().width() - PAD_X * 2f, 0.75f
        );
        RodelJeiThemeRenderer.drawHairline(
            graphics, theme,
            layout.panelRect().x() + PAD_X, layout.bottomDividerY(),
            layout.panelRect().width() - PAD_X * 2f, 0.75f
        );

        // Carved slot wells (only for occupied slots so partial last pages look clean and balanced!).
        int hoveredCell = (!activeSuggestions.isEmpty() && suggestionPopoverRect(layout, activeSuggestions.size()).contains(mouseX, mouseY))
            ? -1
            : findCellIndexAt(mouseX, mouseY);
        for (int i = 0; i < visibleItems.size() && i < layout.cellRects().size(); i++) {
            Rect cell = layout.cellRects().get(i);
            ITypedIngredient<?> item = visibleItems.get(i);
            boolean isHovered = (i == hoveredCell);
            boolean showPin = activeTab != DockTab.BOOKMARKS && core.isBookmarked(item);
            RodelJeiThemeRenderer.drawCarvedSlotWell(graphics, theme, cell, false, isHovered, showPin);
            RodelJeiThemeRenderer.drawSlotReveal(graphics, theme, cell, mouseX, mouseY, dockStyle, isHovered);
        }

        // Empty state message when list has zero entries.
        if (visibleItems.isEmpty()) {
            drawEmptyState(graphics, mc, theme, layout.gridRect(), activeTab, filterNoMatches, zh);
        }

        // Integrated footer: Prev · 1 / 26 · Next + Cheat Mode toggle.
        boolean canPage = totalPages > 1;
        boolean prevHot = canPage && layout.prevPageRect().contains(mouseX, mouseY);
        boolean nextHot = canPage && layout.nextPageRect().contains(mouseX, mouseY);
        boolean cheatOn = core.isCheatModeEnabled();
        boolean cheatHot = layout.cheatButtonRect().contains(mouseX, mouseY);

        RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.prevPageRect(), prevHot, false, !canPage, accent);
        if (canPage) {
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.prevPageRect(), mouseX, mouseY, dockStyle, prevHot);
        }
        RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.nextPageRect(), nextHot, false, !canPage, accent);
        if (canPage) {
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.nextPageRect(), mouseX, mouseY, dockStyle, nextHot);
        }
        int cheatAccent = theme.isHighContrast() ? theme.focus() : theme.semantics().warning();
        RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.cheatButtonRect(), cheatHot, cheatOn, false, cheatAccent);
        RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.cheatButtonRect(), mouseX, mouseY, dockStyle, cheatHot);
        graphics.nextStratum();

        // Footer icons & page counter.
        int disabledInk = ColorUtil.withAlpha(theme.muted(), 0.45f);
        RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.CHEVRON_LEFT, layout.prevPageRect(), 0.56f, canPage ? theme.ink() : disabledInk, false);
        RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.CHEVRON_RIGHT, layout.nextPageRect(), 0.56f, canPage ? theme.ink() : disabledInk, false);
        int cheatInk = cheatOn
            ? (theme.isHighContrast() ? theme.surface() : cheatAccent)
            : (cheatHot ? theme.ink() : theme.muted());
        RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.WRENCH, layout.cheatButtonRect(), 0.54f, cheatInk, cheatOn);

        String pageLabel = (page + 1) + " / " + totalPages;
        RodelJeiThemeRenderer.drawCenteredText(
            graphics, mc.font, pageLabel,
            layout.pageLabelRect().x(), layout.pageLabelRect().y(),
            layout.pageLabelRect().width(), layout.pageLabelRect().height(),
            FontRole.UI_SEMIBOLD, 11.5f, theme.ink()
        );

        // Stratum C: Native Rodel TextInput (FreeType 2 MiSans + SDL 3.4 CJK IME + Search icon + Clear button).
        graphics.nextStratum();
        ThemeMode preferredMode = RodelUiConfig.get().preferredThemeMode();
        searchHost.render(
            mc, mc.font, graphics,
            screen.width, screen.height,
            mouseX, mouseY,
            preferredMode,
            () -> "JeiDockSearch",
            null
        );

        // Stratum D: Render 3D/2D JEI ingredients cleanly centered inside each carved slot well.
        graphics.nextStratum();
        for (int i = 0; i < visibleItems.size() && i < layout.cellRects().size(); i++) {
            Rect cell = layout.cellRects().get(i);
            int ix = Math.round(cell.x() + (cell.width() - 16f) * 0.5f);
            int iy = Math.round(cell.y() + (cell.height() - 16f) * 0.5f);
            core.renderIngredient(graphics, visibleItems.get(i), ix, iy);
        }

        // Stratum E: Frosted Search Autocomplete Popover (when typing @mod or prefix triggers).
        if (searchInput.isFocused() && !activeSuggestions.isEmpty()) {
            graphics.nextStratum();
            drawSuggestionsPopover(graphics, mc, theme, dockStyle, layout, mouseX, mouseY);
        }

        // Stratum F: Deferred tooltips (rendered via RodelTooltipRenderer automatically!).
        boolean holdingItem = screen instanceof AbstractContainerScreen<?> cs && !cs.getMenu().getCarried().isEmpty();
        if (!holdingItem) {
            if (hoveredCell >= 0 && hoveredCell < visibleItems.size()) {
                core.drawIngredientTooltip(graphics, visibleItems.get(hoveredCell), mouseX, mouseY, true);
            } else if (cheatHot) {
                String tip = cheatOn
                    ? (zh ? "作弊获取模式：已开启（点击切换）" : "Cheat Give Mode: ON (Click to toggle)")
                    : (zh ? "作弊获取模式：已关闭（点击切换）" : "Cheat Give Mode: OFF (Click to toggle)");
                graphics.setTooltipForNextFrame(mc.font, Component.literal(tip), mouseX, mouseY);
            }
        }
        } finally {
            RodelJeiThemeRenderer.popScopedAccent(prevScopedAccent);
        }
    }

    private void drawHeaderTab(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        UiTheme theme,
        RodelJeiThemeRenderer.JeiSurfaceStyle dockStyle,
        Rect rect,
        IconId icon,
        String label,
        int badgeCount,
        boolean active,
        int mouseX,
        int mouseY,
        int activeColor
    ) {
        boolean hovered = rect.contains(mouseX, mouseY);
        if (theme.isHighContrast()) {
            int fill = active ? theme.focus() : theme.surface();
            int border = (active || hovered) ? theme.focus() : theme.edge();
            RodelJeiThemeRenderer.drawFlatRect(graphics, rect, fill);
            RodelJeiThemeRenderer.drawBorderRect(graphics, rect, active ? 1.5f : 1.0f, border);
        } else {
            if (active) {
                int wash = ColorUtil.withAlpha(activeColor, theme.isLight() ? 0.13f : 0.16f);
                RodelJeiThemeRenderer.drawFlatRect(graphics, rect, wash);
                RodelJeiThemeRenderer.drawFlatRect(
                    graphics,
                    new Rect(rect.x() + 2f, rect.bottom() - 1.75f, Math.max(0f, rect.width() - 4f), 1.75f),
                    activeColor
                );
            } else if (hovered) {
                int hoverWash = ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.06f : 0.08f);
                RodelJeiThemeRenderer.drawFlatRect(graphics, rect, hoverWash);
            }
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, rect, mouseX, mouseY, dockStyle, hovered);
        }

        int ink = theme.isHighContrast()
            ? (active ? theme.surface() : theme.ink())
            : (active ? theme.ink() : (hovered ? theme.ink() : theme.muted()));
        int iconColor = theme.isHighContrast()
            ? ink
            : (active ? activeColor : (hovered ? theme.ink() : theme.muted()));

        String fullLabel = badgeCount > 0 ? (label + " " + badgeCount) : label;
        float textW = RodelJeiThemeRenderer.measureTextGuiWidth(fullLabel, FontRole.UI_SEMIBOLD, 11.0f);
        float iconSz = 8.5f;
        float gap = 2.5f;
        float contentW = iconSz + gap + textW;
        float startX = rect.x() + Math.max(2f, (rect.width() - contentW) * 0.5f);
        float iconY = rect.y() + (rect.height() - iconSz) * 0.5f;
        RodelJeiThemeRenderer.drawFluentIconInBox(graphics, icon, new Rect(startX, iconY, iconSz, iconSz), 1.0f, iconColor, active);
        RodelJeiThemeRenderer.drawLeftText(
            graphics, mc.font, fullLabel,
            startX + iconSz + gap, rect.y(),
            Math.max(8f, rect.right() - (startX + iconSz + gap) - 1f), rect.height(),
            FontRole.UI_SEMIBOLD, 11.0f, ink
        );
    }

    private void drawSearchInputBackdrop(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        RodelJeiThemeRenderer.JeiSurfaceStyle dockStyle,
        Rect rect,
        boolean focused,
        boolean error,
        int mouseX,
        int mouseY
    ) {
        if (theme.isHighContrast()) {
            int border = (error || focused) ? theme.focus() : theme.edge();
            RodelJeiThemeRenderer.drawFlatRect(graphics, rect, theme.surface());
            RodelJeiThemeRenderer.drawBorderRect(graphics, rect, focused ? 1.5f : 1.0f, border);
            return;
        }
        int fill = focused ? theme.semantics().inputSurfaceFocus() : theme.semantics().inputSurface();
        int border = error
            ? theme.semantics().critical()
            : (focused ? theme.semantics().inputBorderFocus() : theme.semantics().inputBorder());
        RodelJeiThemeRenderer.drawFlatRect(graphics, rect, fill);
        RodelJeiThemeRenderer.drawBorderRect(graphics, rect, 0.75f, border);
        RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, rect, mouseX, mouseY, dockStyle, rect.contains(mouseX, mouseY));
        if (focused || error) {
            int rail = error ? theme.semantics().critical() : RodelJeiThemeRenderer.accentColor(theme);
            RodelJeiThemeRenderer.drawFlatRect(
                graphics,
                new Rect(rect.x() + 0.75f, rect.bottom() - 1.5f, Math.max(0f, rect.width() - 1.5f), 1.5f),
                rail
            );
        }
    }

    private void drawEmptyState(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        UiTheme theme,
        Rect gridRect,
        DockTab tab,
        boolean filterNoMatches,
        boolean zh
    ) {
        IconId icon = switch (tab) {
            case CATALOG -> IconId.SEARCH;
            case BOOKMARKS -> IconId.STAR;
            case HISTORY -> IconId.CLOCK;
        };
        String title;
        String subtitle;
        if (tab == DockTab.CATALOG) {
            title = filterNoMatches ? (zh ? "未找到匹配物品" : "No Matching Items") : (zh ? "物品库为空" : "Catalog Empty");
            subtitle = filterNoMatches ? (zh ? "尝试更换关键词或清空筛选" : "Try another query or clear filter") : "";
        } else if (tab == DockTab.BOOKMARKS) {
            title = zh ? "暂无收藏物品" : "No Bookmarks Yet";
            subtitle = zh ? "悬停物品按 A 快速收藏" : "Hover any item and press A";
        } else {
            title = zh ? "暂无浏览记录" : "No Recent Lookups";
            subtitle = zh ? "点击物品查看配方后自动记录" : "Inspected recipes appear here";
        }
        float cx = gridRect.x() + gridRect.width() * 0.5f;
        float cy = gridRect.y() + gridRect.height() * 0.42f;
        RodelJeiThemeRenderer.drawFluentIconInBox(
            graphics, icon, new Rect(cx - 10f, cy - 18f, 20f, 20f), 0.85f,
            ColorUtil.withAlpha(theme.muted(), theme.isHighContrast() ? 0.90f : 0.55f), false
        );
        RodelJeiThemeRenderer.drawCenteredText(
            graphics, mc.font, title,
            gridRect.x() + 4f, cy + 6f, gridRect.width() - 8f, 14f,
            FontRole.UI_SEMIBOLD, 12.0f, theme.muted()
        );
        if (!subtitle.isEmpty()) {
            RodelJeiThemeRenderer.drawCenteredText(
                graphics, mc.font, subtitle,
                gridRect.x() + 4f, cy + 21f, gridRect.width() - 8f, 14f,
                FontRole.UI_REGULAR, 10.5f, ColorUtil.withAlpha(theme.muted(), theme.isHighContrast() ? 0.90f : 0.72f)
            );
        }
    }

    private void drawSuggestionsPopover(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        UiTheme theme,
        RodelJeiThemeRenderer.JeiSurfaceStyle dockStyle,
        DockLayout layout,
        int mouseX,
        int mouseY
    ) {
        Rect pop = suggestionPopoverRect(layout, activeSuggestions.size());
        RodelJeiThemeRenderer.drawFloatingPopover(graphics, theme, pop, dockStyle);
        graphics.nextStratum();
        int accent = dockStyle.accentColor();
        for (int i = 0; i < activeSuggestions.size(); i++) {
            RodelJeiCoreFacade.SearchSuggestion s = activeSuggestions.get(i);
            Rect row = new Rect(pop.x() + 2f, pop.y() + 3f + i * 16f, pop.width() - 4f, 15f);
            boolean hot = i == selectedSuggestionIndex || row.contains(mouseX, mouseY);
            if (hot) {
                int sel = theme.isHighContrast()
                    ? ColorUtil.withAlpha(theme.focus(), 0.34f)
                    : ColorUtil.withAlpha(accent, theme.isLight() ? 0.16f : 0.24f);
                RodelJeiThemeRenderer.drawFlatRect(graphics, row, sel);
            }
            int badgeColor = theme.isHighContrast()
                ? theme.focus()
                : (s.dynamicValue() ? accent : theme.containers().brassGold());
            RodelJeiThemeRenderer.drawLeftText(
                graphics, mc.font, s.badge(),
                row.x() + 4f, row.y(), Math.min(58f, row.width() * 0.48f), row.height(),
                FontRole.UI_SEMIBOLD, 11.0f, badgeColor
            );
            RodelJeiThemeRenderer.drawRightText(
                graphics, mc.font, s.description(),
                row.x() + 4f, row.y(), row.width() - 8f, row.height(),
                FontRole.UI_REGULAR, 10.0f, theme.muted()
            );
        }
    }

    private static Rect suggestionPopoverRect(DockLayout layout, int count) {
        float h = 6f + count * 16f;
        return new Rect(layout.searchRect().x(), layout.searchRect().bottom() + 2f, layout.searchRect().width(), h);
    }

    private void ensureSearchHostAttached(Minecraft mc, int guiWidth, int guiHeight) {
        searchHost.bindMinecraft(mc);
        if (!searchHostAttached) {
            UiTheme initial = searchHost.resolveTheme(mc, RodelUiConfig.get().preferredThemeMode());
            searchHost.attachTree(searchRoot, initial, guiWidth / DESIGN_SCALE, guiHeight / DESIGN_SCALE);
            searchHostAttached = true;
        }
    }

    private void syncFilterFromCore() {
        String coreFilter = RodelJeiCoreFacade.get().getFilterText();
        if (!coreFilter.equals(lastSyncedFilter)) {
            lastSyncedFilter = coreFilter;
            syncingSearchText = true;
            try {
                searchInput.text(coreFilter);
            } finally {
                syncingSearchText = false;
            }
            catalogPage = 0;
        }
    }

    private void setSearchTextAndSync(String value) {
        String normalized = value != null ? value : "";
        lastSyncedFilter = normalized;
        syncingSearchText = true;
        try {
            searchInput.text(normalized);
        } finally {
            syncingSearchText = false;
        }
        RodelJeiCoreFacade.get().setFilterText(normalized);
        catalogPage = 0;
        refreshSuggestions(normalized);
    }

    private void refreshSuggestions(String query) {
        if (searchInput.isFocused()) {
            activeSuggestions = RodelJeiCoreFacade.get().searchSuggestions(query, 5);
            selectedSuggestionIndex = 0;
        } else {
            activeSuggestions = List.of();
        }
    }

    private void acceptSuggestion(int index) {
        if (index < 0 || index >= activeSuggestions.size()) {
            return;
        }
        RodelJeiCoreFacade.SearchSuggestion s = activeSuggestions.get(index);
        String cur = searchInput.text();
        int lastSpace = cur.lastIndexOf(' ');
        String prefix = lastSpace >= 0 ? cur.substring(0, lastSpace + 1) : "";
        setSearchTextAndSync(prefix + s.insertToken());
        activeSuggestions = List.of();
    }

    private @Nullable ITypedIngredient<?> findIngredientAt(Screen screen, double mouseX, double mouseY) {
        if (cachedLayout.visible() && cachedLayout.panelRect().contains((float) mouseX, (float) mouseY)) {
            int idx = findCellIndexAt(mouseX, mouseY);
            if (idx >= 0 && idx < cachedVisibleItems.size()) {
                return cachedVisibleItems.get(idx);
            }
            return null;
        }
        return RodelJeiCoreFacade.get().findIngredientUnderScreenMouse(screen, mouseX, mouseY).orElse(null);
    }

    private int findCellIndexAt(double mouseX, double mouseY) {
        List<Rect> cells = cachedLayout.cellRects();
        for (int i = 0; i < cells.size(); i++) {
            if (cells.get(i).contains((float) mouseX, (float) mouseY)) {
                return i;
            }
        }
        return -1;
    }

    private void openRecipesFor(Screen parentScreen, ITypedIngredient<?> ingredient, RecipeIngredientRole role) {
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        if (!core.isReady() || ingredient == null) {
            return;
        }
        IFocus<?> focus = core.createFocus(role, ingredient);
        core.recordHistory(ingredient);
        RodelRecipeStudioScreen.openWithFocuses(parentScreen, List.of(focus));
    }

    private int clampActivePage(int totalPages) {
        int cur = switch (activeTab) {
            case CATALOG -> catalogPage;
            case BOOKMARKS -> bookmarksPage;
            case HISTORY -> historyPage;
        };
        int clamped = Math.max(0, Math.min(totalPages - 1, cur));
        switch (activeTab) {
            case CATALOG -> catalogPage = clamped;
            case BOOKMARKS -> bookmarksPage = clamped;
            case HISTORY -> historyPage = clamped;
        }
        return clamped;
    }

    private void stepPage(int delta) {
        int pages = Math.max(1, cachedTotalPages);
        int next = (cachedPageIndex + delta) % pages;
        if (next < 0) {
            next += pages;
        }
        switch (activeTab) {
            case CATALOG -> catalogPage = next;
            case BOOKMARKS -> bookmarksPage = next;
            case HISTORY -> historyPage = next;
        }
    }

    private static int preferredColumnCount(float guiWidth) {
        if (guiWidth >= 820f) {
            return 6;
        }
        if (guiWidth >= 560f) {
            return 5;
        }
        return 4;
    }

    private static int dockWidthForColumns(int cols) {
        return PAD_X * 2 + cols * SLOT_SIZE + Math.max(0, cols - 1) * SLOT_GAP;
    }

    private static DockLayout solveLayout(Screen screen) {
        int sw = screen.width;
        int sh = screen.height;
        if (sw < 360 || sh < 200) {
            return DockLayout.EMPTY;
        }

        int maxAllowedW;
        if (screen instanceof AbstractContainerScreen<?> container) {
            int containerRight = container.leftPos + container.imageWidth;
            maxAllowedW = sw - containerRight - DOCK_MARGIN_RIGHT - 5;
        } else {
            maxAllowedW = Math.round(sw * 0.28f);
        }

        int preferredCols = preferredColumnCount(sw);
        int cols = preferredCols;
        while (cols >= 3 && dockWidthForColumns(cols) > maxAllowedW) {
            cols--;
        }
        if (cols < 3) {
            return DockLayout.EMPTY;
        }

        int dockW = dockWidthForColumns(cols);
        int dockH = Math.max(160, sh - DOCK_MARGIN_V * 2);
        int dockX = sw - dockW - DOCK_MARGIN_RIGHT;
        int dockY = DOCK_MARGIN_V;
        Rect panel = new Rect(dockX, dockY, dockW, dockH);

        float innerX = dockX + PAD_X;
        float innerW = dockW - PAD_X * 2f;

        // Segmented 3-tab header bar.
        float tabsY = dockY + 5f;
        float tabW = innerW / 3f;
        Rect tabCatalog = new Rect(innerX, tabsY, tabW, HEADER_TABS_H);
        Rect tabBookmarks = new Rect(innerX + tabW, tabsY, tabW, HEADER_TABS_H);
        Rect tabHistory = new Rect(innerX + tabW * 2f, tabsY, innerW - tabW * 2f, HEADER_TABS_H);

        // Integrated native search input + telemetry strip.
        float searchY = tabsY + HEADER_TABS_H + 5f;
        Rect searchRect = new Rect(innerX, searchY, innerW, SEARCH_H);
        float metaY = searchY + SEARCH_H + 3f;
        Rect metaRect = new Rect(innerX, metaY, innerW, META_H);
        Rect clearRect = new Rect(innerX + innerW - 30f, metaY, 30f, META_H);

        float topDividerY = metaY + META_H + 3f;
        float footerY = panel.bottom() - FOOTER_H - 5f;
        float bottomDividerY = footerY - 4f;

        // Spacious grid area between the two hairlines.
        float gridTop = topDividerY + 5f;
        float gridBottom = bottomDividerY - 4f;
        float gridAvailH = Math.max(SLOT_SIZE, gridBottom - gridTop);
        int rows = Math.max(1, (int) ((gridAvailH + SLOT_GAP) / (SLOT_SIZE + SLOT_GAP)));
        float usedGridH = rows * SLOT_SIZE + Math.max(0, rows - 1) * SLOT_GAP;
        float startY = gridTop + Math.max(0f, (gridAvailH - usedGridH) * 0.5f);

        List<Rect> cells = new ArrayList<>(cols * rows);
        for (int r = 0; r < rows; r++) {
            float cy = startY + r * (SLOT_SIZE + SLOT_GAP);
            for (int c = 0; c < cols; c++) {
                float cx = innerX + c * (SLOT_SIZE + SLOT_GAP);
                cells.add(new Rect(cx, cy, SLOT_SIZE, SLOT_SIZE));
            }
        }
        Rect gridRect = new Rect(innerX, gridTop, innerW, Math.max(1f, gridBottom - gridTop));

        // Integrated footer: [<]  [1 / 26]  [>]  [wrench]
        float btnS = 18f;
        float btnY = footerY + (FOOTER_H - btnS) * 0.5f;
        Rect cheatRect = new Rect(innerX + innerW - btnS, btnY, btnS, btnS);
        float navRight = cheatRect.x() - 4f;
        Rect nextRect = new Rect(navRight - btnS, btnY, btnS, btnS);
        Rect prevRect = new Rect(innerX, btnY, btnS, btnS);
        Rect pageLabel = new Rect(prevRect.right() + 2f, btnY, Math.max(16f, nextRect.x() - prevRect.right() - 4f), btnS);

        return new DockLayout(
            true, sw, sh, panel,
            tabCatalog, tabBookmarks, tabHistory,
            searchRect, metaRect, clearRect,
            topDividerY, bottomDividerY, gridRect,
            cols, rows, cells,
            prevRect, pageLabel, nextRect, cheatRect
        );
    }

    private static String formatTelemetryCount(int count, DockTab tab, boolean filtering, boolean zh) {
        String num = NumberFormat.getIntegerInstance(Locale.ROOT).format(count);
        if (zh) {
            return switch (tab) {
                case CATALOG -> filtering ? (num + " 项匹配") : ("共 " + num + " 项");
                case BOOKMARKS -> filtering ? (num + " 项收藏匹配") : (num + " 个收藏");
                case HISTORY -> filtering ? (num + " 条记录匹配") : (num + " 条记录");
            };
        }
        return switch (tab) {
            case CATALOG -> filtering ? (num + " matched") : (num + " items");
            case BOOKMARKS -> filtering ? (num + " saved matched") : (num + " saved");
            case HISTORY -> filtering ? (num + " recent matched") : (num + " recent");
        };
    }

    private static List<ITypedIngredient<?>> filterBySearchText(
        RodelJeiCoreFacade core,
        List<ITypedIngredient<?>> list,
        String query
    ) {
        if (query == null || query.isBlank() || list.isEmpty()) {
            return list;
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<ITypedIngredient<?>> out = new ArrayList<>(list.size());
        for (ITypedIngredient<?> ing : list) {
            String name = core.getDisplayName(ing).toLowerCase(Locale.ROOT);
            String mod = core.getModName(ing).toLowerCase(Locale.ROOT);
            if (name.contains(needle) || ("@" + mod).contains(needle)) {
                out.add(ing);
            }
        }
        return out;
    }
}
