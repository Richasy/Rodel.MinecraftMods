package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.RenderPearlCanvas;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import io.github.richasy.rodel.ui.screens.container.ContainerChromePainter;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.recipebook.GhostSlots;
import net.minecraft.client.gui.screens.recipebook.OverlayRecipeComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookPage;
import net.minecraft.client.gui.screens.recipebook.RecipeButton;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bidirectional adapter bridging Minecraft 26.3's live {@link RecipeBookComponent} into Rodel's
 * pure-Java {@link SpatialContainerLayout} Recipe Book Atelier, native 3D recipe icons, spatial
 * ghost slots, frosted multi-variant popover, and server-authoritative recipe placement packets.
 */
public final class RodelRecipeBookBridge {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final int PARKED_COORD = -2000;

    private RodelRecipeBookBridge() {}

    /**
     * Counts how many category tabs Minecraft currently exposes for this container so
     * {@link SpatialContainerLayout} distributes the horizontal tab strip evenly.
     */
    private static List<TabButton> tabButtons(@Nullable RecipeBookComponent<?> component) {
        if (component == null || component.tabBar == null || component.tabBar.tabButtons == null) {
            return List.of();
        }
        return component.tabBar.tabButtons;
    }

    public static int visibleTabCount(@Nullable RecipeBookComponent<?> component) {
        if (component == null) {
            return 5;
        }
        int count = 0;
        for (TabButton tab : tabButtons(component)) {
            if (tab.isVisible()) {
                count++;
            }
        }
        return Math.max(1, count);
    }

    /**
     * Parks vanilla's hidden Recipe Book widgets off-screen so {@code AbstractRecipeBookScreen}
     * never intercepts clicks landing on Rodel's floating Right Wing modules.
     */
    public static void parkVanillaControls(@Nullable RecipeBookComponent<?> component) {
        if (component == null) {
            return;
        }
        component.magnifierIconPlacement = null;
        if (component.searchBox != null) {
            component.searchBox.setVisible(false);
            component.searchBox.active = false;
            component.searchBox.setFocused(false);
            component.searchBox.setPosition(PARKED_COORD, PARKED_COORD);
        }
        if (component.filterButton != null) {
            component.filterButton.setVisible(false);
            component.filterButton.active = false;
            component.filterButton.setPosition(PARKED_COORD, PARKED_COORD);
        }
        RecipeBookPage page = component.recipeBookPage;
        if (page != null) {
            if (page.forwardButton != null) {
                page.forwardButton.setVisible(false);
                page.forwardButton.active = false;
                page.forwardButton.setPosition(PARKED_COORD, PARKED_COORD);
            }
            if (page.backButton != null) {
                page.backButton.setVisible(false);
                page.backButton.active = false;
                page.backButton.setPosition(PARKED_COORD, PARKED_COORD);
            }
        }
        for (TabButton tab : tabButtons(component)) {
            tab.setVisible(false);
            tab.setPosition(PARKED_COORD, PARKED_COORD);
        }
    }

    /**
     * Advances the recipe book animation timer (matching vanilla {@code RecipeBookComponent}) and
     * projects its full live state onto {@link SpatialContainerLayout}'s Left Wing Atelier.
     */
    public static SideCatalogState captureState(
        Minecraft mc,
        @Nullable RecipeBookComponent<?> component,
        SpatialContainerLayout layout,
        ContainerStrings strings,
        double mouseXGui,
        double mouseYGui,
        float partialTick
    ) {
        if (component == null || !component.isVisible()) {
            return SideCatalogState.HIDDEN;
        }
        parkVanillaControls(component);
        if (mc != null && !mc.hasControlDown()) {
            component.time += partialTick;
        }

        RecipeBookPage page = component.recipeBookPage;
        OverlayRecipeComponent overlay = component.overlay;
        boolean overlayOpen = overlay != null && overlay.isVisible();

        List<SideCatalogState.CatalogTab> tabs = new ArrayList<>();
        List<TabButton> rawTabs = tabButtons(component);
        List<Rect> tabRectsLogical = layout.catalogTabRects();
        int visibleIdx = 0;
        for (int i = 0; i < rawTabs.size(); i++) {
            TabButton tab = rawTabs.get(i);
            if (!(tab.tab() instanceof RecipeBookComponent.TabInfo)) {
                continue;
            }
            if (visibleIdx >= tabRectsLogical.size()) {
                break;
            }
            Rect tabLogical = tabRectsLogical.get(visibleIdx++);
            Rect tabGui = SpatialContainerLayout.toGuiRect(tabLogical);
            boolean hovered = !overlayOpen
                && tabGui.contains((float) mouseXGui, (float) mouseYGui);
            tabs.add(new SideCatalogState.CatalogTab(
                i,
                "",
                tabLogical,
                tab.isSelected(),
                hovered
            ));
        }

        List<SideCatalogState.CatalogEntry> entries = new ArrayList<>();
        List<RecipeButton> rawButtons = page.buttons;
        List<Rect> tileRectsLogical = layout.catalogTileRects();
        int tileLimit = Math.min(rawButtons.size(), tileRectsLogical.size());
        for (int i = 0; i < tileLimit; i++) {
            RecipeButton btn = rawButtons.get(i);
            if (!btn.isVisible()) {
                btn.setPosition(PARKED_COORD, PARKED_COORD);
                continue;
            }
            Rect tileLogical = tileRectsLogical.get(i);
            Rect tileGui = SpatialContainerLayout.toGuiRect(tileLogical);
            btn.setPosition(
                Math.round(tileGui.x() + (tileGui.width() - btn.getWidth()) * 0.5f),
                Math.round(tileGui.y() + (tileGui.height() - btn.getHeight()) * 0.5f)
            );
            boolean hovered = !overlayOpen
                && tileGui.contains((float) mouseXGui, (float) mouseYGui);
            boolean craftable = btn.getCollection() != null && btn.getCollection().hasCraftable();
            boolean multi = !btn.isOnlyOption();
            entries.add(new SideCatalogState.CatalogEntry(
                i,
                tileLogical,
                craftable,
                multi,
                false,
                hovered
            ));
        }

        SideCatalogState.CatalogOverlayState overlayState = null;
        if (overlayOpen) {
            overlayState = captureOverlayState(overlay, mouseXGui, mouseYGui);
        }

        String searchQuery = component.searchBox != null ? component.searchBox.getValue() : "";
        boolean filtering = component.isFiltering();
        String filterLabel = filtering
            ? strings.craftableShortLabel()
            : strings.allRecipesShortLabel();
        String filterTip = filtering
            ? component.getRecipeFilterName().getString()
            : strings.recipeFilterAllTooltip();

        return new SideCatalogState(
            VanillaRecipeBookCatalogProvider.PROVIDER_ID,
            strings.recipeBookTitle(),
            IconId.BOOK_OPEN,
            true,
            layout.narrowCollapse(),
            searchQuery,
            strings.recipeSearchPlaceholder(),
            true,
            filtering,
            filterLabel,
            filterTip,
            page.currentPage,
            page.totalPages,
            page.currentPage > 0,
            page.currentPage < page.totalPages - 1,
            tabs,
            entries,
            overlayState
        );
    }

    private static SideCatalogState.CatalogOverlayState captureOverlayState(
        OverlayRecipeComponent overlay,
        double mouseXGui,
        double mouseYGui
    ) {
        List<OverlayRecipeComponent.OverlayRecipeButton> buttons = overlay.recipeButtons;
        int maxCols = buttons.size() <= 16 ? 4 : 5;
        int cols = Math.max(1, Math.min(buttons.size(), maxCols));
        int rows = Math.max(1, Mth.ceil((float) buttons.size() / (float) maxCols));
        Rect boundsGui = new Rect(overlay.getX(), overlay.getY(), cols * 25 + 8, rows * 25 + 8);

        List<SideCatalogState.CatalogOverlayEntry> variants = new ArrayList<>(buttons.size());
        for (int i = 0; i < buttons.size(); i++) {
            OverlayRecipeComponent.OverlayRecipeButton btn = buttons.get(i);
            boolean hovered = mouseXGui >= btn.getX()
                && mouseXGui < btn.getX() + btn.getWidth()
                && mouseYGui >= btn.getY()
                && mouseYGui < btn.getY() + btn.getHeight();
            variants.add(new SideCatalogState.CatalogOverlayEntry(
                i,
                btn.getX(),
                btn.getY(),
                btn.getWidth(),
                btn.getHeight(),
                btn.isCraftable,
                hovered
            ));
        }
        return new SideCatalogState.CatalogOverlayState(boundsGui, variants);
    }

    /**
     * Renders Stratum 3 native 3D {@link ItemStack} icons centered inside the horizontal top
     * category tabs and spacious 5x4 Recipe Book Atelier tiles.
     */
    public static void renderRecipeBookItems(
        GuiGraphicsExtractor graphics,
        @Nullable RecipeBookComponent<?> component,
        SpatialContainerLayout layout
    ) {
        if (component == null || !component.isVisible()) {
            return;
        }

        // 1. Horizontal category tab 3D item icons centered inside each top tab.
        List<Rect> tabRectsLogical = layout.catalogTabRects();
        int visibleIdx = 0;
        for (TabButton tab : tabButtons(component)) {
            if (!(tab.tab() instanceof RecipeBookComponent.TabInfo info)) {
                continue;
            }
            if (visibleIdx >= tabRectsLogical.size()) {
                break;
            }
            Rect tabGui = SpatialContainerLayout.toGuiRect(tabRectsLogical.get(visibleIdx++));
            if (tabGui.isEmpty()) {
                continue;
            }
            int iconX = RodelItemSlotRenderer.centeredItemX(tabGui);
            int iconY = RodelItemSlotRenderer.centeredItemY(tabGui);
            if (info.secondaryIcon().isPresent()) {
                graphics.fakeItem(info.primaryIcon(), iconX - 3, iconY);
                graphics.fakeItem(info.secondaryIcon().get(), iconX + 3, iconY);
            } else {
                graphics.fakeItem(info.primaryIcon(), iconX, iconY);
            }
        }

        // 2. Spacious 5x4 Recipe Book Atelier 3D result item icons.
        List<RecipeButton> rawButtons = component.recipeBookPage.buttons;
        List<Rect> tileRectsLogical = layout.catalogTileRects();
        int limit = Math.min(rawButtons.size(), tileRectsLogical.size());
        for (int i = 0; i < limit; i++) {
            RecipeButton btn = rawButtons.get(i);
            if (!btn.isVisible()) {
                continue;
            }
            ItemStack display = btn.getDisplayStack();
            Rect tileGui = SpatialContainerLayout.toGuiRect(tileRectsLogical.get(i));
            if (!display.isEmpty() && !tileGui.isEmpty()) {
                RodelItemSlotRenderer.renderNativeItem(graphics, display, tileGui, true, 0);
            }
        }
    }

    /**
     * Emits Stratum 2 tinted backdrop washes behind active ghost recipe slots mapped to spatial
     * screen-space coordinates.
     */
    public static void renderSpatialGhostTints(
        GuiGraphicsExtractor graphics,
        @Nullable RecipeBookComponent<?> component,
        Map<Slot, Rect> slotRectsGui,
        UiTheme theme
    ) {
        if (component == null || component.ghostSlots == null || component.ghostSlots.ingredients.isEmpty()) {
            return;
        }
        for (Reference2ObjectMap.Entry<Slot, GhostSlots.GhostSlot> entry : component.ghostSlots.ingredients.reference2ObjectEntrySet()) {
            Rect slotRectGui = slotRectsGui.get(entry.getKey());
            if (slotRectGui != null && !slotRectGui.isEmpty()) {
                RodelItemSlotRenderer.renderSpatialGhostTint(
                    graphics,
                    slotRectGui,
                    entry.getValue().isResultSlot(),
                    theme
                );
            }
        }
    }

    /**
     * Renders Stratum 3 centered 3D ghost recipe preview items inside Rodel's spatial slot wells.
     */
    public static void renderSpatialGhostItems(
        GuiGraphicsExtractor graphics,
        @Nullable RecipeBookComponent<?> component,
        Map<Slot, Rect> slotRectsGui
    ) {
        if (component == null || component.ghostSlots == null || component.ghostSlots.ingredients.isEmpty()) {
            return;
        }
        int selectIndex = component.ghostSlots.slotSelectTime.currentIndex();
        for (Reference2ObjectMap.Entry<Slot, GhostSlots.GhostSlot> entry : component.ghostSlots.ingredients.reference2ObjectEntrySet()) {
            Rect slotRectGui = slotRectsGui.get(entry.getKey());
            if (slotRectGui == null || slotRectGui.isEmpty()) {
                continue;
            }
            ItemStack stack = entry.getValue().getItem(selectIndex);
            if (!stack.isEmpty()) {
                RodelItemSlotRenderer.renderNativeItem(graphics, stack, slotRectGui, true, 0);
            }
        }
    }

    /**
     * Renders Stratum 4 translucent ghost veils and optional output stack counts over spatial
     * ghost recipe items.
     */
    public static void renderSpatialGhostVeils(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        @Nullable RecipeBookComponent<?> component,
        Map<Slot, Rect> slotRectsGui,
        UiTheme theme
    ) {
        if (component == null || component.ghostSlots == null || component.ghostSlots.ingredients.isEmpty()) {
            return;
        }
        int selectIndex = component.ghostSlots.slotSelectTime.currentIndex();
        for (Reference2ObjectMap.Entry<Slot, GhostSlots.GhostSlot> entry : component.ghostSlots.ingredients.reference2ObjectEntrySet()) {
            Rect slotRectGui = slotRectsGui.get(entry.getKey());
            if (slotRectGui == null || slotRectGui.isEmpty()) {
                continue;
            }
            GhostSlots.GhostSlot ghost = entry.getValue();
            ItemStack stack = ghost.getItem(selectIndex);
            if (stack.isEmpty()) {
                continue;
            }
            RodelItemSlotRenderer.renderSpatialGhostVeil(graphics, slotRectGui, theme);
            if (ghost.isResultSlot() && stack.getCount() > 1) {
                RodelItemSlotRenderer.renderItemDecorations(
                    mc,
                    graphics,
                    mc.player,
                    stack,
                    slotRectGui,
                    null,
                    false,
                    theme
                );
            }
        }
    }

    /**
     * Renders the floating right-click multi-variant recipe popover on Stratum 4 (strictly above
     * Stratum 3 recipe grid items): frosted 0px architectural popover chrome followed by the crisp
     * 0.375x mini 3D ingredient grid inside each variant cell.
     */
    public static void renderMultiVariantOverlay(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        @Nullable RecipeBookComponent<?> component,
        SideCatalogState.@Nullable CatalogOverlayState overlayState
    ) {
        if (component == null || !component.isVisible() || overlayState == null) {
            return;
        }
        OverlayRecipeComponent overlay = component.overlay;
        if (overlay == null || !overlay.isVisible()) {
            return;
        }

        // 1. Frosted 0px architectural popover frame + recessed variant cells.
        RenderPearlCanvas canvas = new RenderPearlCanvas(graphics, mc.font, DESIGN_SCALE);
        canvas.begin();
        try {
            ContainerChromePainter.paintRecipeOverlayPopover(canvas, theme, overlayState);
        } finally {
            canvas.end();
        }

        // 2. Crisp 0.375x 3D ingredient items inside each variant cell on the next stratum.
        graphics.nextStratum();
        int selectIndex = overlay.slotSelectTime.currentIndex();
        for (OverlayRecipeComponent.OverlayRecipeButton btn : overlay.recipeButtons) {
            float baseX = btn.getX() + 2f;
            float baseY = btn.getY() + 2f;
            for (OverlayRecipeComponent.Pos pos : btn.slots) {
                ItemStack stack = pos.selectIngredient(selectIndex);
                if (stack.isEmpty()) {
                    continue;
                }
                graphics.pose().pushMatrix();
                graphics.pose().translate(baseX + pos.x(), baseY + pos.y());
                graphics.pose().scale(0.375f, 0.375f);
                graphics.pose().translate(-8.0f, -8.0f);
                graphics.fakeItem(stack, 0, 0);
                graphics.pose().popMatrix();
            }
        }
    }

    /**
     * Renders recipe button hover tooltips and ghost-slot tooltips via Minecraft's native tooltip
     * pipeline (styled automatically by {@code TooltipRenderUtilMixin}).
     */
    public static void renderTooltips(
        GuiGraphicsExtractor graphics,
        @Nullable RecipeBookComponent<?> component,
        int mouseXGui,
        int mouseYGui,
        @Nullable Slot hoveredSlot
    ) {
        if (component == null || !component.isVisible()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        if (hoveredSlot != null) {
            Tooltip ghostTip = component.getGhostSlotTooltip(hoveredSlot);
            if (ghostTip != null) {
                graphics.setTooltipForNextFrame(mc.font, ghostTip.toCharSequence(mc), mouseXGui, mouseYGui);
                return;
            }
        }
        OverlayRecipeComponent overlay = component.overlay;
        if (overlay != null && overlay.isVisible()) {
            return;
        }
        for (RecipeButton btn : component.recipeBookPage.buttons) {
            if (!btn.isVisible() || !btn.isMouseOver(mouseXGui, mouseYGui)) {
                continue;
            }
            ItemStack stack = btn.getDisplayStack();
            if (!stack.isEmpty()) {
                List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(mc, stack));
                if (!btn.isOnlyOption()) {
                    lines.add(Component.translatable("gui.recipebook.moreRecipes"));
                }
                graphics.setComponentTooltipForNextFrame(mc.font, lines, mouseXGui, mouseYGui);
            }
            return;
        }
    }

    /**
     * Handles clicks on the Recipe Book's category tabs, 5x4 recipe grid, and multi-variant
     * popover while routing all recipe placements through vanilla's authoritative methods.
     */
    public static boolean handleMouseClicked(
        Minecraft mc,
        @Nullable RecipeBookComponent<?> component,
        SpatialContainerLayout layout,
        MouseButtonEvent event,
        boolean doubleClick
    ) {
        if (component == null || !component.isVisible() || mc.player == null || mc.player.isSpectator()) {
            return false;
        }

        RecipeBookPage page = component.recipeBookPage;
        OverlayRecipeComponent overlay = component.overlay;
        Rect wingGui = SpatialContainerLayout.toGuiRect(layout.leftWingRect());
        int wingX = Math.round(wingGui.x());
        int wingY = Math.round(wingGui.y());
        int wingW = Math.round(wingGui.width());
        int wingH = Math.round(wingGui.height());

        // 1. When multi-variant overlay is open, delegate directly so clicking a variant places it
        //    and clicking outside dismisses the popover cleanly.
        if (overlay != null && overlay.isVisible()) {
            overlay.mouseClicked(event, doubleClick);
            component.closeOverlay();
            return true;
        }

        // 2. Horizontal top category tabs across the Recipe Book Atelier.
        double mx = event.x();
        double my = event.y();
        List<Rect> tabRectsLogical = layout.catalogTabRects();
        int visibleIdx = 0;
        List<TabButton> rawTabs = tabButtons(component);
        for (int i = 0; i < rawTabs.size(); i++) {
            TabButton tab = rawTabs.get(i);
            if (!(tab.tab() instanceof RecipeBookComponent.TabInfo)) {
                continue;
            }
            if (visibleIdx >= tabRectsLogical.size()) {
                break;
            }
            Rect tabGui = SpatialContainerLayout.toGuiRect(tabRectsLogical.get(visibleIdx++));
            if (tabGui.contains((float) mx, (float) my) && event.button() == 1) {
                if (component.tabBar != null) {
                    component.tabBar.selectTab(i, false);
                }
                AbstractWidget.playButtonClickSound(mc.getSoundManager());
                return true;
            }
        }

        // 3. Spacious 5x4 Recipe Atelier tile clicks (left = place, shift+left = max, right = variants).
        List<RecipeButton> rawButtons = page.buttons;
        List<Rect> tileRectsLogical = layout.catalogTileRects();
        int limit = Math.min(rawButtons.size(), tileRectsLogical.size());
        for (int i = 0; i < limit; i++) {
            RecipeButton btn = rawButtons.get(i);
            if (!btn.isVisible()) {
                continue;
            }
            Rect tileGui = SpatialContainerLayout.toGuiRect(tileRectsLogical.get(i));
            if (!tileGui.contains((float) mx, (float) my)) {
                continue;
            }
            if (event.button() == 1) { // SDL 3.4 MOUSE_BUTTON_LEFT == 1
                RecipeDisplayId recipe = btn.getCurrentRecipe();
                RecipeCollection collection = btn.getCollection();
                if (recipe != null && collection != null) {
                    placeRecipe(component, collection, recipe, event.hasShiftDown());
                }
                AbstractWidget.playButtonClickSound(mc.getSoundManager());
                return true;
            }
            if (event.button() == 3 && !btn.isOnlyOption() && mc.level != null && overlay != null) {
                ContextMap ctx = SlotDisplayContext.fromLevel(mc.level);
                overlay.init(
                    btn,
                    ctx,
                    component.isFiltering(),
                    wingX + wingW / 2,
                    wingY + wingH / 2
                );
                overlay.setVisible(true);
                AbstractWidget.playButtonClickSound(mc.getSoundManager());
                return true;
            }
            return true;
        }

        // 4. Consume clicks on empty space inside the Recipe Book Atelier wing so vanilla's hidden
        //    widgets never intercept input and carried items are never dropped accidentally.
        return !wingGui.isEmpty() && wingGui.contains((float) mx, (float) my);
    }

    private static void placeRecipe(
        RecipeBookComponent<?> component,
        RecipeCollection collection,
        RecipeDisplayId recipe,
        boolean shiftDown
    ) {
        component.tryPlaceRecipe(collection, recipe, shiftDown);
    }

    public static void syncSearchQuery(@Nullable RecipeBookComponent<?> component, String query) {
        if (component == null || component.searchBox == null) {
            return;
        }
        String safe = query != null ? query : "";
        if (!safe.equals(component.searchBox.getValue())) {
            component.searchBox.setValue(safe);
            component.checkSearchStringUpdate(safe);
        }
    }

    public static void toggleFiltering(@Nullable RecipeBookComponent<?> component) {
        if (component != null) {
            component.toggleFiltering();
        }
    }

    public static void stepPage(@Nullable RecipeBookComponent<?> component, int delta) {
        if (component == null) {
            return;
        }
        RecipeBookPage page = component.recipeBookPage;
        int maxPage = Math.max(0, page.totalPages - 1);
        int next = Math.max(0, Math.min(maxPage, page.currentPage + delta));
        if (next != page.currentPage) {
            page.currentPage = next;
            page.updateButtonsForPage();
            page.updateArrowButtons();
        }
    }
}
