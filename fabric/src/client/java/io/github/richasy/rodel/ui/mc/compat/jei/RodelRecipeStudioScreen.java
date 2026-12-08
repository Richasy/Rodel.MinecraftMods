package io.github.richasy.rodel.ui.mc.compat.jei;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.RodelTooltipStyleMarker;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.common.gui.JeiTooltip;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 100% native Rodel UI two-pane architectural Recipe Studio backed by JEI Core's recipe graph,
 * plugin categories, {@link IRecipeLayoutDrawable} rendering, bookmarks, and recipe transfer
 * service.
 *
 * <p>Eliminates JEI's legacy fixed-height empty-space modal, protruding side wings, stacked arrow
 * bars, and tiny mystery tabs in favor of an adaptive frosted-glass studio with:
 * <ul>
 *   <li>Unified header with Back/Forward history, focused item pill, and one-click Recipes/Uses toggle</li>
 *   <li>Left vertical Category Navigation Rail with icons, MiSans labels, counts, and Rodel active indicator</li>
 *   <li>Integrated Workstations strip and Craftable/Saved sort chip inside the stage</li>
 *   <li>Adaptive 1-column / 2-column frosted recipe cards with inside-card Bookmark &amp; Transfer actions</li>
 *   <li>Seamless right-edge {@link RodelJeiDockOverlay} companion drawer</li>
 * </ul>
 */
public final class RodelRecipeStudioScreen extends Screen implements RodelTooltipStyleMarker {
    private static final float DESIGN_SCALE = RodelJeiThemeRenderer.DESIGN_SCALE;
    private static final int HEADER_H = 30;
    private static final int CONTEXT_H = 26;
    private static final int FOOTER_H = 26;
    private static final int CAT_ROW_H = 24;
    private static final int CAT_ROW_GAP = 2;
    private static final int MAX_HISTORY = 32;

    private static final Deque<QueryState> BACK_STACK = new ArrayDeque<>();
    private static final Deque<QueryState> FORWARD_STACK = new ArrayDeque<>();

    private record QueryState(
        List<IFocus<?>> focuses,
        @Nullable List<IRecipeType<?>> limitTypes,
        @Nullable IRecipeCategory<?> explicitCategory,
        @Nullable List<?> explicitRecipes,
        @Nullable ITypedIngredient<?> subject,
        @Nullable RecipeIngredientRole subjectRole,
        int selectedCategoryIndex,
        int pageIndex
    ) {
        QueryState withCategoryAndPage(int catIdx, int pageIdx) {
            return new QueryState(focuses, limitTypes, explicitCategory, explicitRecipes, subject, subjectRole, catIdx, pageIdx);
        }
    }

    private record CategoryEntry(
        IRecipeCategory<?> category,
        List<?> recipes
    ) {}

    private record RecipeCardSlot(
        Rect cardRect,
        int recipeX,
        int recipeY,
        IRecipeLayoutDrawable<?> layout,
        Rect bookmarkBtnRect,
        Rect transferBtnRect,
        boolean hasTransfer,
        @Nullable IRecipeTransferError transferError
    ) {}

    private record CatalystSlot(
        Rect rect,
        ITypedIngredient<?> ingredient
    ) {}

    private record StudioLayout(
        Rect studioRect,
        Rect backBtnRect,
        Rect forwardBtnRect,
        Rect subjectWellRect,
        Rect titleRect,
        Rect modeRecipesRect,
        Rect modeUsesRect,
        Rect bookmarkFocusRect,
        Rect closeBtnRect,
        Rect railRect,
        List<Rect> categoryRowRects,
        int categoryScrollOffset,
        int maxCategoryScroll,
        Rect stageRect,
        Rect contextStripRect,
        List<CatalystSlot> catalystSlots,
        Rect sortChipRect,
        Rect cardsViewportRect,
        int cardsPerPage,
        int totalPages,
        Rect footerRect,
        Rect prevPageRect,
        Rect nextPageRect
    ) {
        static final StudioLayout EMPTY = new StudioLayout(
            Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO,
            Rect.ZERO, Rect.ZERO, Rect.ZERO, List.of(), 0, 0, Rect.ZERO, Rect.ZERO,
            List.of(), Rect.ZERO, Rect.ZERO, 1, 1, Rect.ZERO, Rect.ZERO, Rect.ZERO
        );
    }

    private final @Nullable Screen parentScreen;
    private QueryState currentQuery;
    private List<CategoryEntry> categories = List.of();
    private List<ITypedIngredient<?>> activeCatalysts = List.of();
    private List<IRecipeLayoutDrawable<?>> pageDrawables = List.of();
    private int pageStartRecipeIndex = -1;
    private int pageCategoryIndex = -1;
    private boolean sortCraftableFirst;
    private boolean sortBookmarksFirst;
    private int categoryScroll;

    private StudioLayout layout = StudioLayout.EMPTY;
    private List<RecipeCardSlot> cardSlots = List.of();

    private RodelRecipeStudioScreen(@Nullable Screen parentScreen, QueryState initialQuery) {
        super(Component.literal("Rodel Recipe Studio"));
        this.parentScreen = unwrapParent(parentScreen);
        this.currentQuery = initialQuery;
        rebuildCategories(true);
    }

    // -------------------------------------------------------------------------
    // Public Entrypoints (Called from Dock, Keybinds, and JeiRecipesGuiMixin)
    // -------------------------------------------------------------------------

    public static void openWithFocuses(@Nullable Screen callerScreen, List<IFocus<?>> focuses) {
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        if (!core.isReady()) {
            return;
        }
        List<IFocus<?>> safeFocuses = focuses != null ? List.copyOf(focuses) : List.of();
        ITypedIngredient<?> subject = safeFocuses.isEmpty() ? null : safeFocuses.getFirst().getTypedValue();
        RecipeIngredientRole role = safeFocuses.isEmpty() ? null : safeFocuses.getFirst().getRole();
        if (subject != null) {
            core.recordHistory(subject);
        }
        QueryState next = new QueryState(safeFocuses, null, null, null, subject, role, 0, 0);
        if (core.findCategories(safeFocuses, null).isEmpty()) {
            return;
        }
        openOrNavigate(callerScreen, next);
    }

    public static void openWithTypes(@Nullable Screen callerScreen, List<IRecipeType<?>> recipeTypes) {
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        if (!core.isReady() || recipeTypes == null || recipeTypes.isEmpty()) {
            return;
        }
        List<IRecipeType<?>> types = List.copyOf(recipeTypes);
        if (core.findCategories(List.of(), types).isEmpty()) {
            return;
        }
        QueryState next = new QueryState(List.of(), types, null, null, null, null, 0, 0);
        openOrNavigate(callerScreen, next);
    }

    public static <T> void openWithExplicitRecipes(
        @Nullable Screen callerScreen,
        IRecipeCategory<T> category,
        List<T> recipes,
        List<IFocus<?>> focuses
    ) {
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        if (!core.isReady() || category == null || recipes == null || recipes.isEmpty()) {
            return;
        }
        List<IFocus<?>> safeFocuses = focuses != null ? List.copyOf(focuses) : List.of();
        ITypedIngredient<?> subject = safeFocuses.isEmpty() ? null : safeFocuses.getFirst().getTypedValue();
        RecipeIngredientRole role = safeFocuses.isEmpty() ? null : safeFocuses.getFirst().getRole();
        QueryState next = new QueryState(safeFocuses, null, category, List.copyOf(recipes), subject, role, 0, 0);
        openOrNavigate(callerScreen, next);
    }

    private static void openOrNavigate(@Nullable Screen callerScreen, QueryState next) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null) {
            return;
        }
        Screen current = mc.gui.screen();
        if (current instanceof RodelRecipeStudioScreen studio) {
            studio.navigateTo(next, true);
            return;
        }
        Screen parent = callerScreen != null ? callerScreen : current;
        FORWARD_STACK.clear();
        mc.gui.setScreen(new RodelRecipeStudioScreen(parent, next));
    }

    private static @Nullable Screen unwrapParent(@Nullable Screen candidate) {
        if (candidate instanceof RodelRecipeStudioScreen studio) {
            return studio.parentScreen;
        }
        return candidate;
    }

    // -------------------------------------------------------------------------
    // Public Inspection / Control Helpers (Useful for API callers & E2E)
    // -------------------------------------------------------------------------

    public @Nullable Screen parentScreen() {
        return parentScreen;
    }

    public @Nullable AbstractContainerScreen<?> parentContainerScreen() {
        return parentScreen instanceof AbstractContainerScreen<?> cs ? cs : null;
    }

    public @Nullable IRecipeCategory<?> selectedCategory() {
        if (categories.isEmpty()) {
            return null;
        }
        int idx = Math.max(0, Math.min(categories.size() - 1, currentQuery.selectedCategoryIndex()));
        return categories.get(idx).category();
    }

    public boolean selectCategoryByUidFragment(String fragment) {
        if (fragment == null || fragment.isBlank() || categories.isEmpty()) {
            return false;
        }
        String needle = fragment.toLowerCase(Locale.ROOT);
        for (int i = 0; i < categories.size(); i++) {
            var uid = categories.get(i).category().getRecipeType().getUid();
            if (uid != null && uid.toString().toLowerCase(Locale.ROOT).contains(needle)) {
                selectCategory(i);
                return true;
            }
        }
        return false;
    }

    public int categoryCount() {
        return categories.size();
    }

    public Rect studioRectGui() {
        return layout.studioRect();
    }

    public RodelJeiThemeRenderer.JeiSurfaceStyle activeSurfaceStyle(UiTheme theme) {
        IRecipeCategory<?> cat = selectedCategory();
        return RodelJeiThemeRenderer.resolveCategoryStyle(theme, cat != null ? cat.getRecipeType().getUid() : null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    protected void init() {
        super.init();
        invalidatePageDrawables();
        solveLayoutAndCards();
    }

    @Override
    public void tick() {
        super.tick();
        for (IRecipeLayoutDrawable<?> drawable : pageDrawables) {
            drawable.tick();
        }
    }

    @Override
    public void onClose() {
        RodelJeiDockOverlay.get().clearFocus();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parentScreen);
        }
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return RodelJeiDockOverlay.get().preeditUpdated(event) || super.preeditUpdated(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (RodelJeiDockOverlay.get().charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (RodelJeiDockOverlay.get().keyReleased(event)) {
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Minecraft mc = this.minecraft;
        double mx = mc != null ? mc.mouseHandler.getScaledXPos(mc.getWindow()) : 0.0;
        double my = mc != null ? mc.mouseHandler.getScaledYPos(mc.getWindow()) : 0.0;

        // 1. Dock search box gets priority when focused.
        if (RodelJeiDockOverlay.get().capturesTextInput()) {
            return RodelJeiDockOverlay.get().keyPressed(this, event, mx, my);
        }

        // 2. Escape closes the studio back to parent screen.
        if (event.isEscape()) {
            onClose();
            return true;
        }

        // 3. JEI navigation & recipe hover hotkeys.
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        IInternalKeyMappings keys = core.keyMappings();
        UserInput input = UserInput.fromVanilla(event);
        if (keys != null) {
            if (input.is(keys.getCloseRecipeGui())) {
                onClose();
                return true;
            }
            if (input.is(keys.getRecipeBack())) {
                if (navigateBack()) {
                    return true;
                }
            }
            if (input.is(keys.getRecipeForward())) {
                if (navigateForward()) {
                    return true;
                }
            }
            if (input.is(keys.getNextCategory())) {
                stepCategory(1);
                return true;
            }
            if (input.is(keys.getPreviousCategory())) {
                stepCategory(-1);
                return true;
            }
            if (input.is(keys.getNextRecipePage())) {
                stepPage(1);
                return true;
            }
            if (input.is(keys.getPreviousRecipePage())) {
                stepPage(-1);
                return true;
            }
            // Hover R/U/A over any slot inside our Studio (recipe slots, catalysts, subject well).
            ITypedIngredient<?> studioHovered = findStudioIngredientUnderMouse(mx, my);
            if (studioHovered != null) {
                if (input.is(keys.getShowRecipe())) {
                    openWithFocuses(this, List.of(core.createFocus(RecipeIngredientRole.OUTPUT, studioHovered)));
                    return true;
                }
                if (input.is(keys.getShowUses())) {
                    openWithFocuses(this, List.of(core.createFocus(RecipeIngredientRole.INPUT, studioHovered)));
                    return true;
                }
                if (input.is(keys.getBookmark())) {
                    core.toggleBookmark(studioHovered);
                    return true;
                }
            }
        }

        // 4. Delegate remaining keys (Ctrl+F, Ctrl+O, dock hover R/U/A) to companion dock.
        if (RodelJeiDockOverlay.get().keyPressed(this, event, mx, my)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        boolean shift = event.hasShiftDown();

        // 1. Companion Dock interactions on the right edge.
        if (RodelJeiDockOverlay.get().isVisible()
            && (RodelJeiDockOverlay.get().capturesTextInput()
                || RodelJeiDockOverlay.get().panelRectGui().contains((float) mx, (float) my))
        ) {
            if (RodelJeiDockOverlay.get().mouseClicked(this, event)) {
                return true;
            }
        }

        // 2. Clicking outside the studio card closes back to parent screen cleanly.
        if (!layout.studioRect().contains((float) mx, (float) my)) {
            if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                onClose();
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        // 3. Header controls.
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            if (layout.closeBtnRect().contains((float) mx, (float) my)) {
                onClose();
                return true;
            }
            if (layout.backBtnRect().contains((float) mx, (float) my)) {
                navigateBack();
                return true;
            }
            if (layout.forwardBtnRect().contains((float) mx, (float) my)) {
                navigateForward();
                return true;
            }
            if (currentQuery.subject() != null) {
                if (layout.modeRecipesRect().contains((float) mx, (float) my)) {
                    switchSubjectRole(RecipeIngredientRole.OUTPUT);
                    return true;
                }
                if (layout.modeUsesRect().contains((float) mx, (float) my)) {
                    switchSubjectRole(RecipeIngredientRole.INPUT);
                    return true;
                }
                if (layout.bookmarkFocusRect().contains((float) mx, (float) my)) {
                    RodelJeiCoreFacade.get().toggleBookmark(currentQuery.subject());
                    return true;
                }
            }
            if (layout.sortChipRect().contains((float) mx, (float) my)) {
                toggleSortChip();
                return true;
            }
            if (layout.totalPages() > 1) {
                if (layout.prevPageRect().contains((float) mx, (float) my)) {
                    stepPage(-1);
                    return true;
                }
                if (layout.nextPageRect().contains((float) mx, (float) my)) {
                    stepPage(1);
                    return true;
                }
            }
            // Category navigation rail click.
            List<Rect> rows = layout.categoryRowRects();
            for (int i = 0; i < rows.size(); i++) {
                int catIdx = layout.categoryScrollOffset() + i;
                if (catIdx < categories.size() && rows.get(i).contains((float) mx, (float) my)) {
                    selectCategory(catIdx);
                    return true;
                }
            }
        }

        // 4. Workstation / Catalyst icon clicks.
        for (CatalystSlot cat : layout.catalystSlots()) {
            if (cat.rect().contains((float) mx, (float) my)) {
                handleIngredientClick(cat.ingredient(), button);
                return true;
            }
        }

        // 5. Recipe card actions (Bookmark, Transfer) and interactive recipe slots.
        for (RecipeCardSlot card : cardSlots) {
            if (button == InputConstants.MOUSE_BUTTON_LEFT && card.bookmarkBtnRect().contains((float) mx, (float) my)) {
                toggleRecipeBookmarkUnchecked(card.layout());
                return true;
            }
            if (button == InputConstants.MOUSE_BUTTON_LEFT && card.hasTransfer() && card.transferBtnRect().contains((float) mx, (float) my)) {
                executeRecipeTransfer(card, shift);
                return true;
            }
            if (card.cardRect().contains((float) mx, (float) my)) {
                Optional<RecipeSlotUnderMouse> slotOpt = card.layout().getSlotUnderMouse(mx, my);
                if (slotOpt.isPresent()) {
                    Optional<ITypedIngredient<?>> ing = slotOpt.get().slot().getDisplayedIngredient();
                    if (ing.isPresent()) {
                        handleIngredientClick(ing.get(), button);
                        return true;
                    }
                }
            }
        }

        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (RodelJeiDockOverlay.get().mouseReleased(event)) {
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (RodelJeiDockOverlay.get().mouseDragged(event)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (RodelJeiDockOverlay.get().mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (scrollY != 0.0 && layout.railRect().contains((float) mouseX, (float) mouseY)) {
            if (layout.maxCategoryScroll() > 0) {
                categoryScroll = Math.max(0, Math.min(layout.maxCategoryScroll(), categoryScroll + (scrollY < 0 ? 1 : -1)));
                solveLayoutAndCards();
                return true;
            }
            stepCategory(scrollY < 0 ? 1 : -1);
            return true;
        }
        if (scrollY != 0.0 && layout.stageRect().contains((float) mouseX, (float) mouseY)) {
            if (layout.totalPages() > 1) {
                stepPage(scrollY < 0 ? 1 : -1);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        RodelJeiThemeRenderer.drawModalFocusVeil(graphics, this.width, this.height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = this.minecraft;
        if (mc == null) {
            return;
        }
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        if (!core.isReady() || categories.isEmpty()) {
            onClose();
            return;
        }

        solveLayoutAndCards();
        UiTheme theme = RodelJeiThemeRenderer.activeTheme();
        RodelJeiThemeRenderer.JeiSurfaceStyle style = activeSurfaceStyle(theme);
        int accent = style.accentColor();
        boolean zh = RodelJeiThemeRenderer.isChineseLocale();
        int prevScopedAccent = RodelJeiThemeRenderer.pushScopedAccent(accent);
        try {

        // Stratum 0: Focus veil.
        extractBackground(graphics, mouseX, mouseY, partialTick);

        // Stratum 1: Main sealed frosted Studio Card with workstation ambient aura & engraved SDF motif.
        RodelJeiThemeRenderer.drawStudioSlab(graphics, theme, layout.studioRect(), style, SurfaceOrnamentPayload.ROLE_HERO, true);
        graphics.nextStratum();

        // Stratum 2: Recessed left rail tint, hairlines, header buttons, category rows, context strip, inner recipe cards.
        if (!theme.isHighContrast()) {
            int railTint = theme.isLight()
                ? ColorUtil.withAlpha(theme.ink(), 0.032f)
                : ColorUtil.withAlpha(theme.shadow(), 0.22f);
            RodelJeiThemeRenderer.drawFlatRect(graphics, layout.railRect(), railTint);
        }
        RodelJeiThemeRenderer.drawHairline(
            graphics, theme,
            layout.studioRect().x() + 1f, layout.studioRect().y() + HEADER_H,
            layout.studioRect().width() - 2f, 0.75f
        );
        RodelJeiThemeRenderer.drawHairline(
            graphics, theme,
            layout.railRect().right(), layout.railRect().y(),
            0.75f, layout.railRect().height()
        );
        RodelJeiThemeRenderer.drawHairline(
            graphics, theme,
            layout.stageRect().x() + 8f, layout.contextStripRect().bottom(),
            layout.stageRect().width() - 16f, 0.75f
        );
        if (layout.totalPages() > 1) {
            RodelJeiThemeRenderer.drawHairline(
                graphics, theme,
                layout.stageRect().x() + 8f, layout.footerRect().y(),
                layout.stageRect().width() - 16f, 0.75f
            );
        }

        // Header buttons & focus subject well.
        boolean canBack = !BACK_STACK.isEmpty();
        boolean canForward = !FORWARD_STACK.isEmpty();
        boolean backHot = canBack && layout.backBtnRect().contains(mouseX, mouseY);
        boolean fwdHot = canForward && layout.forwardBtnRect().contains(mouseX, mouseY);
        RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.backBtnRect(), backHot, false, !canBack, accent);
        if (canBack) {
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.backBtnRect(), mouseX, mouseY, style, backHot);
        }
        RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.forwardBtnRect(), fwdHot, false, !canForward, accent);
        if (canForward) {
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.forwardBtnRect(), mouseX, mouseY, style, fwdHot);
        }

        if (currentQuery.subject() != null) {
            boolean subjectHot = layout.subjectWellRect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawCarvedSlotWell(graphics, theme, layout.subjectWellRect(), false, subjectHot, false);
            RodelJeiThemeRenderer.drawSlotReveal(graphics, theme, layout.subjectWellRect(), mouseX, mouseY, style, subjectHot);
            boolean isRecipesMode = currentQuery.subjectRole() == RecipeIngredientRole.OUTPUT;
            boolean recHot = layout.modeRecipesRect().contains(mouseX, mouseY);
            boolean useHot = layout.modeUsesRect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.modeRecipesRect(), recHot, isRecipesMode, false, accent);
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.modeRecipesRect(), mouseX, mouseY, style, recHot);
            RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.modeUsesRect(), useHot, !isRecipesMode, false, accent);
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.modeUsesRect(), mouseX, mouseY, style, useHot);

            boolean focusSaved = core.isBookmarked(currentQuery.subject());
            int gold = theme.isHighContrast() ? theme.focus() : theme.containers().brassGold();
            boolean bmHot = layout.bookmarkFocusRect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.bookmarkFocusRect(), bmHot, focusSaved, false, gold);
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.bookmarkFocusRect(), mouseX, mouseY, style, bmHot);
        }
        boolean closeHot = layout.closeBtnRect().contains(mouseX, mouseY);
        RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.closeBtnRect(), closeHot, false, false, accent);
        RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.closeBtnRect(), mouseX, mouseY, style, closeHot);

        // Left Category Rail rows.
        int activeCatIdx = Math.max(0, Math.min(categories.size() - 1, currentQuery.selectedCategoryIndex()));
        for (int i = 0; i < layout.categoryRowRects().size(); i++) {
            int catIdx = layout.categoryScrollOffset() + i;
            if (catIdx >= categories.size()) {
                break;
            }
            Rect row = layout.categoryRowRects().get(i);
            boolean active = catIdx == activeCatIdx;
            boolean hot = row.contains(mouseX, mouseY);
            if (theme.isHighContrast()) {
                int fill = active ? theme.focus() : theme.surface();
                int border = (active || hot) ? theme.focus() : theme.edge();
                RodelJeiThemeRenderer.drawFlatRect(graphics, row, fill);
                RodelJeiThemeRenderer.drawBorderRect(graphics, row, active ? 1.5f : 0.75f, border);
            } else if (active) {
                int activeFill = ColorUtil.withAlpha(accent, theme.isLight() ? 0.14f : 0.18f);
                RodelJeiThemeRenderer.drawFlatRect(graphics, row, activeFill);
                RodelJeiThemeRenderer.drawFlatRect(graphics, new Rect(row.x(), row.y() + 2f, 2.25f, row.height() - 4f), accent);
                RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, row, mouseX, mouseY, style, hot);
            } else if (hot) {
                RodelJeiThemeRenderer.drawFlatRect(graphics, row, ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.055f : 0.075f));
                RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, row, mouseX, mouseY, style, true);
            } else {
                RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, row, mouseX, mouseY, style, false);
            }
        }

        // Workstation / Catalyst wells & Sort chip inside Context Strip.
        for (CatalystSlot catSlot : layout.catalystSlots()) {
            boolean catHot = catSlot.rect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawCarvedSlotWell(graphics, theme, catSlot.rect(), false, catHot, false);
            RodelJeiThemeRenderer.drawSlotReveal(graphics, theme, catSlot.rect(), mouseX, mouseY, style, catHot);
        }
        boolean hasTransferSupport = hasActiveTransferSupport();
        boolean sortActive = hasTransferSupport ? sortCraftableFirst : sortBookmarksFirst;
        boolean sortHot = layout.sortChipRect().contains(mouseX, mouseY);
        RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.sortChipRect(), sortHot, sortActive, false, accent);
        RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.sortChipRect(), mouseX, mouseY, style, sortHot);

        // Inner Recipe Card frames + inside-card action buttons.
        for (RecipeCardSlot card : cardSlots) {
            boolean cardHot = card.cardRect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawInnerCard(graphics, theme, card.cardRect(), style, cardHot, mouseX, mouseY);

            boolean saved = isRecipeBookmarkedUnchecked(card.layout());
            int gold = theme.isHighContrast() ? theme.focus() : theme.containers().brassGold();
            boolean cardBmHot = card.bookmarkBtnRect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawActionSurface(graphics, theme, card.bookmarkBtnRect(), cardBmHot, saved, false, gold);
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, card.bookmarkBtnRect(), mouseX, mouseY, style, cardBmHot);

            if (card.hasTransfer()) {
                boolean transferErr = card.transferError() != null;
                int tAccent = transferErr
                    ? (theme.isHighContrast() ? theme.focus() : theme.semantics().warning())
                    : (theme.isHighContrast() ? theme.focus() : theme.semantics().success());
                boolean tfHot = card.transferBtnRect().contains(mouseX, mouseY);
                RodelJeiThemeRenderer.drawActionSurface(
                    graphics, theme, card.transferBtnRect(),
                    tfHot,
                    !transferErr,
                    false,
                    tAccent
                );
                RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, card.transferBtnRect(), mouseX, mouseY, style, tfHot);
            }
        }

        // Pagination buttons (only when multi-page).
        if (layout.totalPages() > 1) {
            boolean prevHot = layout.prevPageRect().contains(mouseX, mouseY);
            boolean nextHot = layout.nextPageRect().contains(mouseX, mouseY);
            RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.prevPageRect(), prevHot, false, false, accent);
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.prevPageRect(), mouseX, mouseY, style, prevHot);
            RodelJeiThemeRenderer.drawActionSurface(graphics, theme, layout.nextPageRect(), nextHot, false, false, accent);
            RodelJeiThemeRenderer.drawChromeReveal(graphics, theme, layout.nextPageRect(), mouseX, mouseY, style, nextHot);
        }

        graphics.nextStratum();

        // Stratum 3: Icons & FreeType MiSans labels across header, category rail, context strip, cards, and footer.
        int disabledInk = ColorUtil.withAlpha(theme.muted(), 0.42f);
        RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.ARROW_LEFT, layout.backBtnRect(), 0.54f, canBack ? theme.ink() : disabledInk, false);
        RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.ARROW_RIGHT, layout.forwardBtnRect(), 0.54f, canForward ? theme.ink() : disabledInk, false);
        RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.CLOSE, layout.closeBtnRect(), 0.52f, theme.ink(), false);

        String headerTitle = resolveHeaderTitle(zh);
        RodelJeiThemeRenderer.drawLeftText(
            graphics, mc.font, headerTitle,
            layout.titleRect().x(), layout.titleRect().y(),
            layout.titleRect().width(), layout.titleRect().height(),
            FontRole.UI_SEMIBOLD, 14.5f, theme.ink()
        );

        if (currentQuery.subject() != null) {
            boolean isRecipesMode = currentQuery.subjectRole() == RecipeIngredientRole.OUTPUT;
            int recInk = theme.isHighContrast() ? (isRecipesMode ? theme.surface() : theme.ink()) : (isRecipesMode ? theme.ink() : theme.muted());
            int useInk = theme.isHighContrast() ? (!isRecipesMode ? theme.surface() : theme.ink()) : (!isRecipesMode ? theme.ink() : theme.muted());
            RodelJeiThemeRenderer.drawCenteredText(
                graphics, mc.font, zh ? "配方" : "Recipes",
                layout.modeRecipesRect().x(), layout.modeRecipesRect().y(),
                layout.modeRecipesRect().width(), layout.modeRecipesRect().height(),
                FontRole.UI_SEMIBOLD, 11.0f, recInk
            );
            RodelJeiThemeRenderer.drawCenteredText(
                graphics, mc.font, zh ? "用途" : "Uses",
                layout.modeUsesRect().x(), layout.modeUsesRect().y(),
                layout.modeUsesRect().width(), layout.modeUsesRect().height(),
                FontRole.UI_SEMIBOLD, 11.0f, useInk
            );
            boolean focusSaved = core.isBookmarked(currentQuery.subject());
            int starInk = focusSaved
                ? (theme.isHighContrast() ? theme.surface() : theme.containers().brassGold())
                : theme.muted();
            RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.STAR, layout.bookmarkFocusRect(), 0.54f, starInk, focusSaved);
        }

        // Category Rail heading + row labels & counts.
        String railHeading = (zh ? "分类 · " : "CATEGORIES · ") + categories.size();
        RodelJeiThemeRenderer.drawLeftText(
            graphics, mc.font, railHeading,
            layout.railRect().x() + 8f, layout.railRect().y() + 6f,
            layout.railRect().width() - 16f, 12f,
            FontRole.UI_SEMIBOLD, 10.5f, theme.muted()
        );
        for (int i = 0; i < layout.categoryRowRects().size(); i++) {
            int catIdx = layout.categoryScrollOffset() + i;
            if (catIdx >= categories.size()) {
                break;
            }
            CategoryEntry entry = categories.get(catIdx);
            Rect row = layout.categoryRowRects().get(i);
            boolean active = catIdx == activeCatIdx;
            int labelInk = theme.isHighContrast()
                ? (active ? theme.surface() : theme.ink())
                : (active ? theme.ink() : theme.muted());
            int countInk = theme.isHighContrast()
                ? labelInk
                : (active ? accent : ColorUtil.withAlpha(theme.muted(), 0.78f));

            String catTitle = entry.category().getTitle().getString();
            String countStr = Integer.toString(entry.recipes().size());
            float countW = Math.max(14f, RodelJeiThemeRenderer.measureTextGuiWidth(countStr, FontRole.UI_SEMIBOLD, 10.5f) + 4f);
            RodelJeiThemeRenderer.drawLeftText(
                graphics, mc.font, catTitle,
                row.x() + 24f, row.y(),
                Math.max(12f, row.width() - 26f - countW), row.height(),
                active ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR, 11.5f, labelInk
            );
            RodelJeiThemeRenderer.drawRightText(
                graphics, mc.font, countStr,
                row.right() - countW - 4f, row.y(), countW, row.height(),
                FontRole.UI_SEMIBOLD, 10.5f, countInk
            );
        }

        // Context strip label & sort chip text.
        if (!layout.catalystSlots().isEmpty()) {
            RodelJeiThemeRenderer.drawLeftText(
                graphics, mc.font, zh ? "工作站" : "Stations",
                layout.contextStripRect().x() + 10f, layout.contextStripRect().y(),
                36f, layout.contextStripRect().height(),
                FontRole.UI_SEMIBOLD, 10.5f, theme.muted()
            );
        } else {
            IRecipeCategory<?> activeCat = categories.get(activeCatIdx).category();
            RodelJeiThemeRenderer.drawLeftText(
                graphics, mc.font, activeCat.getTitle().getString(),
                layout.contextStripRect().x() + 10f, layout.contextStripRect().y(),
                layout.sortChipRect().x() - layout.contextStripRect().x() - 16f, layout.contextStripRect().height(),
                FontRole.UI_SEMIBOLD, 11.5f, theme.ink()
            );
        }
        String sortLabel = hasTransferSupport
            ? (zh ? "可合成优先" : "Craftable")
            : (zh ? "收藏优先" : "Saved First");
        int sortInk = theme.isHighContrast()
            ? (sortActive ? theme.surface() : theme.ink())
            : (sortActive ? accent : theme.muted());
        RodelJeiThemeRenderer.drawCenteredText(
            graphics, mc.font, sortLabel,
            layout.sortChipRect().x() + 2f, layout.sortChipRect().y(),
            layout.sortChipRect().width() - 4f, layout.sortChipRect().height(),
            FontRole.UI_SEMIBOLD, 10.5f, sortInk
        );

        // Inside-card Bookmark & Transfer icons.
        for (RecipeCardSlot card : cardSlots) {
            boolean saved = isRecipeBookmarkedUnchecked(card.layout());
            int starInk = saved
                ? (theme.isHighContrast() ? theme.surface() : theme.containers().brassGold())
                : theme.muted();
            RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.STAR, card.bookmarkBtnRect(), 0.56f, starInk, saved);

            if (card.hasTransfer()) {
                boolean err = card.transferError() != null;
                int plusInk = err
                    ? (theme.isHighContrast() ? theme.focus() : theme.semantics().warning())
                    : (theme.isHighContrast() ? theme.surface() : theme.semantics().success());
                RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.ADD, card.transferBtnRect(), 0.62f, plusInk, true);
            }
        }

        // Pagination footer labels.
        if (layout.totalPages() > 1) {
            RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.CHEVRON_LEFT, layout.prevPageRect(), 0.56f, theme.ink(), false);
            RodelJeiThemeRenderer.drawFluentIconInBox(graphics, IconId.CHEVRON_RIGHT, layout.nextPageRect(), 0.56f, theme.ink(), false);
            String pageStr = (currentQuery.pageIndex() + 1) + " / " + layout.totalPages();
            RodelJeiThemeRenderer.drawCenteredText(
                graphics, mc.font, pageStr,
                layout.prevPageRect().right() + 4f, layout.footerRect().y(),
                Math.max(24f, layout.nextPageRect().x() - layout.prevPageRect().right() - 8f),
                layout.footerRect().height(),
                FontRole.UI_SEMIBOLD, 11.5f, theme.ink()
            );
        }

        // Stratum 4: Native 3D/2D icons & JEI IRecipeLayoutDrawable diagrams (vanilla + modded!).
        graphics.nextStratum();
        if (currentQuery.subject() != null) {
            int sx = Math.round(layout.subjectWellRect().x() + (layout.subjectWellRect().width() - 16f) * 0.5f);
            int sy = Math.round(layout.subjectWellRect().y() + (layout.subjectWellRect().height() - 16f) * 0.5f);
            core.renderIngredient(graphics, currentQuery.subject(), sx, sy);
        }
        for (int i = 0; i < layout.categoryRowRects().size(); i++) {
            int catIdx = layout.categoryScrollOffset() + i;
            if (catIdx >= categories.size()) {
                break;
            }
            Rect row = layout.categoryRowRects().get(i);
            IDrawable icon = core.getCategoryIcon(categories.get(catIdx).category());
            if (icon != null) {
                int ix = Math.round(row.x() + 5f + (16f - icon.getWidth()) * 0.5f);
                int iy = Math.round(row.y() + (row.height() - icon.getHeight()) * 0.5f);
                icon.draw(graphics, ix, iy);
            }
        }
        for (CatalystSlot catSlot : layout.catalystSlots()) {
            int cx = Math.round(catSlot.rect().x() + (catSlot.rect().width() - 16f) * 0.5f);
            int cy = Math.round(catSlot.rect().y() + (catSlot.rect().height() - 16f) * 0.5f);
            core.renderIngredient(graphics, catSlot.ingredient(), cx, cy);
        }

        RecipeSlotUnderMouse hoveredRecipeSlot = null;
        RecipeCardSlot hoveredTransferErrorCard = null;
        for (RecipeCardSlot card : cardSlots) {
            card.layout().setPosition(card.recipeX(), card.recipeY());
            card.layout().drawRecipe(graphics, mouseX, mouseY);
            if (card.hasTransfer() && card.transferError() != null && card.transferBtnRect().contains(mouseX, mouseY)) {
                hoveredTransferErrorCard = card;
            }
            if (hoveredRecipeSlot == null && card.cardRect().contains(mouseX, mouseY)) {
                hoveredRecipeSlot = card.layout().getSlotUnderMouse(mouseX, mouseY).orElse(null);
            }
        }

        // Stratum 5: Recipe overlays (slot hover highlights + missing-ingredient transfer highlights).
        graphics.nextStratum();
        for (RecipeCardSlot card : cardSlots) {
            card.layout().drawOverlays(graphics, mouseX, mouseY);
        }
        if (hoveredTransferErrorCard != null && hoveredTransferErrorCard.transferError() != null) {
            hoveredTransferErrorCard.transferError().showError(
                graphics, mouseX, mouseY,
                hoveredTransferErrorCard.layout().getRecipeSlotsView(),
                hoveredTransferErrorCard.recipeX(),
                hoveredTransferErrorCard.recipeY()
            );
        }

        // Stratum 6: Right-edge Companion Dock (stays live beside Recipe Studio!).
        graphics.nextStratum();
        RodelJeiDockOverlay.get().render(this, graphics, mouseX, mouseY);

        // Stratum 7: Deferred Tooltips (all rendered via RodelTooltipRenderer!).
        if (!RodelJeiDockOverlay.get().isVisible()
            || !RodelJeiDockOverlay.get().panelRectGui().contains(mouseX, mouseY)
        ) {
            drawStudioTooltips(graphics, mc, core, hoveredRecipeSlot, hoveredTransferErrorCard, mouseX, mouseY, zh);
        }
        } finally {
            RodelJeiThemeRenderer.popScopedAccent(prevScopedAccent);
        }
    }

    private void drawStudioTooltips(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        RodelJeiCoreFacade core,
        @Nullable RecipeSlotUnderMouse hoveredRecipeSlot,
        @Nullable RecipeCardSlot hoveredTransferErrorCard,
        int mouseX,
        int mouseY,
        boolean zh
    ) {
        if (hoveredTransferErrorCard != null && hoveredTransferErrorCard.transferError() != null) {
            JeiTooltip tip = new JeiTooltip();
            hoveredTransferErrorCard.transferError().getTooltip(tip);
            if (!tip.isEmpty()) {
                tip.draw(graphics, mouseX, mouseY);
                return;
            }
        }
        if (hoveredRecipeSlot != null) {
            hoveredRecipeSlot.slot().drawTooltip(graphics, mouseX, mouseY);
            return;
        }
        for (CatalystSlot cat : layout.catalystSlots()) {
            if (cat.rect().contains(mouseX, mouseY)) {
                core.drawIngredientTooltip(graphics, cat.ingredient(), mouseX, mouseY, false);
                return;
            }
        }
        if (currentQuery.subject() != null && layout.subjectWellRect().contains(mouseX, mouseY)) {
            core.drawIngredientTooltip(graphics, currentQuery.subject(), mouseX, mouseY, false);
            return;
        }
        for (RecipeCardSlot card : cardSlots) {
            if (card.bookmarkBtnRect().contains(mouseX, mouseY)) {
                boolean saved = isRecipeBookmarkedUnchecked(card.layout());
                graphics.setTooltipForNextFrame(
                    mc.font,
                    Component.literal(saved ? (zh ? "取消收藏此配方" : "Remove Recipe Bookmark") : (zh ? "收藏此配方" : "Bookmark Recipe")),
                    mouseX, mouseY
                );
                return;
            }
            if (card.hasTransfer() && card.transferBtnRect().contains(mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(
                    mc.font,
                    Component.literal(zh ? "填充材料到工作台（Shift 批量填充）" : "Fill Ingredients (Shift for Max)"),
                    mouseX, mouseY
                );
                return;
            }
        }
        if (layout.backBtnRect().contains(mouseX, mouseY) && !BACK_STACK.isEmpty()) {
            graphics.setTooltipForNextFrame(mc.font, Component.literal(zh ? "后退 (Backspace)" : "Back (Backspace)"), mouseX, mouseY);
        } else if (layout.forwardBtnRect().contains(mouseX, mouseY) && !FORWARD_STACK.isEmpty()) {
            graphics.setTooltipForNextFrame(mc.font, Component.literal(zh ? "前进" : "Forward"), mouseX, mouseY);
        } else if (layout.closeBtnRect().contains(mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(mc.font, Component.literal(zh ? "关闭 (Esc)" : "Close (Esc)"), mouseX, mouseY);
        }
    }

    // -------------------------------------------------------------------------
    // Navigation, Sorting, Layout & Recipe Card Synthesis
    // -------------------------------------------------------------------------

    private void navigateTo(QueryState next, boolean pushBack) {
        if (pushBack) {
            BACK_STACK.addFirst(this.currentQuery);
            while (BACK_STACK.size() > MAX_HISTORY) {
                BACK_STACK.removeLast();
            }
            FORWARD_STACK.clear();
        }
        this.currentQuery = next;
        this.categoryScroll = 0;
        rebuildCategories(true);
        solveLayoutAndCards();
    }

    private boolean navigateBack() {
        if (BACK_STACK.isEmpty()) {
            return false;
        }
        FORWARD_STACK.addFirst(this.currentQuery);
        this.currentQuery = BACK_STACK.removeFirst();
        rebuildCategories(false);
        solveLayoutAndCards();
        return true;
    }

    private boolean navigateForward() {
        if (FORWARD_STACK.isEmpty()) {
            return false;
        }
        BACK_STACK.addFirst(this.currentQuery);
        this.currentQuery = FORWARD_STACK.removeFirst();
        rebuildCategories(false);
        solveLayoutAndCards();
        return true;
    }

    private void switchSubjectRole(RecipeIngredientRole targetRole) {
        ITypedIngredient<?> subject = currentQuery.subject();
        if (subject == null) {
            return;
        }
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        List<IFocus<?>> focuses = List.of(core.createFocus(targetRole, subject));
        if (core.findCategories(focuses, null).isEmpty()) {
            return;
        }
        navigateTo(new QueryState(focuses, null, null, null, subject, targetRole, 0, 0), true);
    }

    private void selectCategory(int index) {
        if (categories.isEmpty()) {
            return;
        }
        int clamped = Math.max(0, Math.min(categories.size() - 1, index));
        if (clamped != currentQuery.selectedCategoryIndex()) {
            this.currentQuery = currentQuery.withCategoryAndPage(clamped, 0);
            refreshActiveCatalysts();
            invalidatePageDrawables();
            solveLayoutAndCards();
        }
    }

    private void stepCategory(int delta) {
        if (categories.size() <= 1) {
            return;
        }
        int next = (currentQuery.selectedCategoryIndex() + delta) % categories.size();
        if (next < 0) {
            next += categories.size();
        }
        selectCategory(next);
    }

    private void stepPage(int delta) {
        int pages = Math.max(1, layout.totalPages());
        if (pages <= 1) {
            return;
        }
        int next = (currentQuery.pageIndex() + delta) % pages;
        if (next < 0) {
            next += pages;
        }
        this.currentQuery = currentQuery.withCategoryAndPage(currentQuery.selectedCategoryIndex(), next);
        invalidatePageDrawables();
        solveLayoutAndCards();
    }

    private void toggleSortChip() {
        if (hasActiveTransferSupport()) {
            sortCraftableFirst = !sortCraftableFirst;
        } else {
            sortBookmarksFirst = !sortBookmarksFirst;
        }
        rebuildCategories(false);
        solveLayoutAndCards();
    }

    private boolean hasActiveTransferSupport() {
        if (categories.isEmpty()) {
            return false;
        }
        int idx = Math.max(0, Math.min(categories.size() - 1, currentQuery.selectedCategoryIndex()));
        return RodelJeiCoreFacade.get().hasRecipeTransfer(parentContainerScreen(), categories.get(idx).category());
    }

    private void handleIngredientClick(ITypedIngredient<?> ingredient, int button) {
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            openWithFocuses(this, List.of(core.createFocus(RecipeIngredientRole.OUTPUT, ingredient)));
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            openWithFocuses(this, List.of(core.createFocus(RecipeIngredientRole.INPUT, ingredient)));
        } else if (button == InputConstants.MOUSE_BUTTON_MIDDLE) {
            core.toggleBookmark(ingredient);
        }
    }

    private @Nullable ITypedIngredient<?> findStudioIngredientUnderMouse(double mx, double my) {
        if (currentQuery.subject() != null && layout.subjectWellRect().contains((float) mx, (float) my)) {
            return currentQuery.subject();
        }
        for (CatalystSlot cat : layout.catalystSlots()) {
            if (cat.rect().contains((float) mx, (float) my)) {
                return cat.ingredient();
            }
        }
        for (RecipeCardSlot card : cardSlots) {
            Optional<RecipeSlotUnderMouse> slot = card.layout().getSlotUnderMouse(mx, my);
            if (slot.isPresent()) {
                Optional<ITypedIngredient<?>> ing = slot.get().slot().getDisplayedIngredient();
                if (ing.isPresent()) {
                    return ing.get();
                }
            }
        }
        return null;
    }

    private void executeRecipeTransfer(RecipeCardSlot card, boolean maxTransfer) {
        Minecraft mc = this.minecraft;
        AbstractContainerScreen<?> parent = parentContainerScreen();
        if (mc == null || mc.player == null || parent == null) {
            return;
        }
        boolean ok = RodelJeiCoreFacade.get().transferRecipe(parent, card.layout(), mc.player, maxTransfer);
        if (ok) {
            onClose();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean isRecipeBookmarkedUnchecked(IRecipeLayoutDrawable<?> layout) {
        IRecipeType type = layout.getRecipeCategory().getRecipeType();
        return RodelJeiCoreFacade.get().isRecipeBookmarked(type, layout.getRecipe());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void toggleRecipeBookmarkUnchecked(IRecipeLayoutDrawable<?> layout) {
        IRecipeType type = layout.getRecipeCategory().getRecipeType();
        RodelJeiCoreFacade.get().toggleRecipeBookmark(type, layout.getRecipe());
    }

    private void rebuildCategories(boolean resetSelection) {
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        List<CategoryEntry> built = new ArrayList<>();
        if (currentQuery.explicitCategory() != null && currentQuery.explicitRecipes() != null) {
            built.add(new CategoryEntry(currentQuery.explicitCategory(), sortRecipes(currentQuery.explicitCategory(), currentQuery.explicitRecipes())));
        } else {
            List<IRecipeCategory<?>> cats = core.findCategories(currentQuery.focuses(), currentQuery.limitTypes());
            for (IRecipeCategory<?> cat : cats) {
                List<?> found = core.findRecipes(cat, currentQuery.focuses());
                if (!found.isEmpty()) {
                    built.add(new CategoryEntry(cat, sortRecipes(cat, found)));
                }
            }
        }
        this.categories = built;
        if (resetSelection || currentQuery.selectedCategoryIndex() >= built.size()) {
            this.currentQuery = currentQuery.withCategoryAndPage(0, 0);
        }
        refreshActiveCatalysts();
        invalidatePageDrawables();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<?> sortRecipes(IRecipeCategory<?> category, List<?> recipes) {
        if (recipes.size() <= 1 || (!sortBookmarksFirst && !sortCraftableFirst)) {
            return recipes;
        }
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        List<Object> prioritized = new ArrayList<>(recipes.size());
        List<Object> rest = new ArrayList<>(recipes.size());
        IRecipeType type = category.getRecipeType();
        AbstractContainerScreen<?> parent = parentContainerScreen();
        Minecraft mc = Minecraft.getInstance();
        boolean checkCraft = sortCraftableFirst && parent != null && mc != null && mc.player != null
            && core.hasRecipeTransfer(parent, category);
        IFocusGroup focusGroup = checkCraft ? core.createFocusGroup(currentQuery.focuses()) : null;

        for (Object r : recipes) {
            boolean promote = false;
            if (sortBookmarksFirst && core.isRecipeBookmarked(type, r)) {
                promote = true;
            } else if (checkCraft && focusGroup != null) {
                Optional<IRecipeLayoutDrawable<Object>> opt = core.createLayoutDrawable((IRecipeCategory) category, r, focusGroup);
                if (opt.isPresent() && core.getTransferError(parent, opt.get(), mc.player).isEmpty()) {
                    promote = true;
                }
            }
            if (promote) {
                prioritized.add(r);
            } else {
                rest.add(r);
            }
        }
        prioritized.addAll(rest);
        return prioritized;
    }

    private void refreshActiveCatalysts() {
        if (categories.isEmpty()) {
            activeCatalysts = List.of();
            return;
        }
        int idx = Math.max(0, Math.min(categories.size() - 1, currentQuery.selectedCategoryIndex()));
        activeCatalysts = RodelJeiCoreFacade.get().findCatalysts(categories.get(idx).category().getRecipeType());
    }

    private void invalidatePageDrawables() {
        pageDrawables = List.of();
        pageStartRecipeIndex = -1;
        pageCategoryIndex = -1;
    }

    private String resolveHeaderTitle(boolean zh) {
        if (currentQuery.subject() != null) {
            String name = RodelJeiCoreFacade.get().getDisplayName(currentQuery.subject());
            if (!name.isBlank()) {
                return name;
            }
        }
        if (!categories.isEmpty()) {
            int idx = Math.max(0, Math.min(categories.size() - 1, currentQuery.selectedCategoryIndex()));
            return categories.get(idx).category().getTitle().getString();
        }
        return zh ? "配方工坊" : "Recipe Studio";
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void solveLayoutAndCards() {
        if (this.width <= 0 || this.height <= 0 || categories.isEmpty()) {
            layout = StudioLayout.EMPTY;
            cardSlots = List.of();
            return;
        }
        RodelJeiCoreFacade core = RodelJeiCoreFacade.get();
        int activeCatIdx = Math.max(0, Math.min(categories.size() - 1, currentQuery.selectedCategoryIndex()));
        CategoryEntry active = categories.get(activeCatIdx);
        IRecipeCategory<?> category = active.category();
        List<?> recipes = active.recipes();

        float dockReserveGui = RodelJeiDockOverlay.reservedRightDockLogicalPx(this.width / DESIGN_SCALE) * DESIGN_SCALE;
        float availW = Math.max(250f, this.width - dockReserveGui);
        float studioW = Math.min(466f, availW - 22f);
        float railW = studioW >= 380f ? 114f : 92f;
        float stageW = studioW - railW;

        int recipeW = Math.max(64, category.getWidth());
        int recipeH = Math.max(40, category.getHeight());
        boolean hasTransfer = core.hasRecipeTransfer(parentContainerScreen(), category);

        float stagePadX = 12f;
        float stagePadY = 10f;
        float cardsAvailW = Math.max(120f, stageW - stagePadX * 2f);
        float cardMinW = recipeW + 44f;
        int cardCols = (recipes.size() >= 2 && (cardsAvailW - 8f) * 0.5f >= cardMinW) ? 2 : 1;
        float cardGap = 8f;
        float cardW = cardCols == 2
            ? (float) Math.floor((cardsAvailW - cardGap) * 0.5f)
            : Math.min(cardsAvailW, Math.max(cardMinW + 18f, Math.min(cardsAvailW, 290f)));
        float cardH = Math.max(66f, recipeH + 20f);

        float maxStudioH = Math.min(326f, this.height - 26f);
        float maxCardsViewportNoFooter = Math.max(cardH, maxStudioH - HEADER_H - CONTEXT_H - stagePadY * 2f);
        int maxRowsNoFooter = Math.max(1, (int) ((maxCardsViewportNoFooter + cardGap) / (cardH + cardGap)));
        int capacityNoFooter = maxRowsNoFooter * cardCols;
        boolean needsPagination = recipes.size() > capacityNoFooter;

        float maxCardsViewport = needsPagination
            ? Math.max(cardH, maxStudioH - HEADER_H - CONTEXT_H - FOOTER_H - stagePadY * 2f)
            : maxCardsViewportNoFooter;
        int maxRows = Math.max(1, (int) ((maxCardsViewport + cardGap) / (cardH + cardGap)));
        int cardsPerPage = Math.max(1, maxRows * cardCols);
        int totalPages = Math.max(1, (recipes.size() + cardsPerPage - 1) / cardsPerPage);
        int clampedPage = Math.max(0, Math.min(totalPages - 1, currentQuery.pageIndex()));
        if (clampedPage != currentQuery.pageIndex()) {
            currentQuery = currentQuery.withCategoryAndPage(activeCatIdx, clampedPage);
        }

        int startIdx = clampedPage * cardsPerPage;
        int endIdx = Math.min(recipes.size(), startIdx + cardsPerPage);
        int visibleCount = Math.max(1, endIdx - startIdx);
        int usedRows = Math.max(1, (visibleCount + cardCols - 1) / cardCols);

        // Adaptive studio height: fits recipes cleanly with zero giant empty void!
        float cardsNeededH = usedRows * cardH + Math.max(0, usedRows - 1) * cardGap;
        float railNeededH = 22f + Math.min(categories.size(), 9) * (CAT_ROW_H + CAT_ROW_GAP) + 8f;
        float bodyNeededH = Math.max(
            CONTEXT_H + stagePadY * 2f + cardsNeededH + (totalPages > 1 ? FOOTER_H : 0f),
            Math.max(154f, railNeededH)
        );
        float studioH = Math.min(maxStudioH, HEADER_H + bodyNeededH);

        float studioX = Math.round((availW - studioW) * 0.5f);
        float studioY = Math.round((this.height - studioH) * 0.5f);
        Rect studioRect = new Rect(studioX, studioY, studioW, studioH);

        // Top Header controls.
        float btnS = 18f;
        float btnY = studioY + (HEADER_H - btnS) * 0.5f;
        Rect backRect = new Rect(studioX + 8f, btnY, btnS, btnS);
        Rect fwdRect = new Rect(backRect.right() + 3f, btnY, btnS, btnS);
        Rect closeRect = new Rect(studioRect.right() - 8f - btnS, btnY, btnS, btnS);

        Rect subjectWell = Rect.ZERO;
        Rect bookmarkFocus = Rect.ZERO;
        Rect modeRecipes = Rect.ZERO;
        Rect modeUses = Rect.ZERO;
        float titleLeft = fwdRect.right() + 8f;
        float titleRight = closeRect.x() - 8f;
        if (currentQuery.subject() != null) {
            subjectWell = new Rect(fwdRect.right() + 8f, studioY + (HEADER_H - 20f) * 0.5f, 20f, 20f);
            titleLeft = subjectWell.right() + 7f;
            bookmarkFocus = new Rect(closeRect.x() - 4f - btnS, btnY, btnS, btnS);
            float modeBtnW = RodelJeiThemeRenderer.isChineseLocale() ? 34f : 44f;
            modeUses = new Rect(bookmarkFocus.x() - 6f - modeBtnW, btnY, modeBtnW, btnS);
            modeRecipes = new Rect(modeUses.x() - 2f - modeBtnW, btnY, modeBtnW, btnS);
            titleRight = modeRecipes.x() - 8f;
        }
        Rect titleRect = new Rect(titleLeft, studioY, Math.max(36f, titleRight - titleLeft), HEADER_H);

        // Left Category Navigation Rail.
        Rect railRect = new Rect(studioX + 1f, studioY + HEADER_H + 1f, railW - 1f, studioH - HEADER_H - 2f);
        float catListTop = railRect.y() + 21f;
        float catListAvailH = Math.max(CAT_ROW_H, railRect.bottom() - catListTop - 6f);
        int visibleCatRows = Math.max(1, (int) ((catListAvailH + CAT_ROW_GAP) / (CAT_ROW_H + CAT_ROW_GAP)));
        int maxCatScroll = Math.max(0, categories.size() - visibleCatRows);
        categoryScroll = Math.max(0, Math.min(maxCatScroll, categoryScroll));
        List<Rect> catRows = new ArrayList<>(Math.min(visibleCatRows, categories.size()));
        for (int i = 0; i < visibleCatRows && (categoryScroll + i) < categories.size(); i++) {
            catRows.add(new Rect(
                railRect.x() + 5f,
                catListTop + i * (CAT_ROW_H + CAT_ROW_GAP),
                railRect.width() - 10f,
                CAT_ROW_H
            ));
        }

        // Right Stage: Context Strip (Workstations + Sort Chip), Recipe Cards, Optional Footer.
        Rect stageRect = new Rect(studioX + railW, studioY + HEADER_H + 1f, stageW - 1f, studioH - HEADER_H - 2f);
        Rect contextStrip = new Rect(stageRect.x(), stageRect.y(), stageRect.width(), CONTEXT_H);
        float chipW = RodelJeiThemeRenderer.isChineseLocale() ? 58f : 62f;
        Rect sortChip = new Rect(contextStrip.right() - 10f - chipW, contextStrip.y() + (CONTEXT_H - 16f) * 0.5f, chipW, 16f);

        List<CatalystSlot> catalystSlots = new ArrayList<>();
        float catX = contextStrip.x() + 44f;
        float catY = contextStrip.y() + (CONTEXT_H - 18f) * 0.5f;
        for (ITypedIngredient<?> ing : activeCatalysts) {
            if (catX + 18f > sortChip.x() - 6f) {
                break;
            }
            catalystSlots.add(new CatalystSlot(new Rect(catX, catY, 18f, 18f), ing));
            catX += 21f;
        }

        Rect footerRect = totalPages > 1
            ? new Rect(stageRect.x(), stageRect.bottom() - FOOTER_H, stageRect.width(), FOOTER_H)
            : Rect.ZERO;
        Rect prevPage = Rect.ZERO;
        Rect nextPage = Rect.ZERO;
        if (totalPages > 1) {
            float midX = footerRect.x() + footerRect.width() * 0.5f;
            float fy = footerRect.y() + (FOOTER_H - 18f) * 0.5f;
            prevPage = new Rect(midX - 50f, fy, 18f, 18f);
            nextPage = new Rect(midX + 32f, fy, 18f, 18f);
        }

        float cardsTop = contextStrip.bottom() + stagePadY;
        float cardsBot = (totalPages > 1 ? footerRect.y() : stageRect.bottom()) - stagePadY;
        Rect cardsViewport = new Rect(stageRect.x() + stagePadX, cardsTop, cardsAvailW, Math.max(cardH, cardsBot - cardsTop));

        // Lazily instantiate IRecipeLayoutDrawables for the active page slice.
        if (pageCategoryIndex != activeCatIdx || pageStartRecipeIndex != startIdx || pageDrawables.size() != (endIdx - startIdx)) {
            IFocusGroup focusGroup = core.createFocusGroup(currentQuery.focuses());
            List<IRecipeLayoutDrawable<?>> created = new ArrayList<>(endIdx - startIdx);
            for (int i = startIdx; i < endIdx; i++) {
                Optional<IRecipeLayoutDrawable<Object>> opt = core.createLayoutDrawable((IRecipeCategory) category, recipes.get(i), focusGroup);
                opt.ifPresent(created::add);
            }
            pageDrawables = created;
            pageCategoryIndex = activeCatIdx;
            pageStartRecipeIndex = startIdx;
        }

        // Compute centered card slots & live transfer error status.
        float gridTotalW = cardCols == 2 ? (cardW * 2f + cardGap) : cardW;
        float gridStartX = cardsViewport.x() + Math.max(0f, (cardsViewport.width() - gridTotalW) * 0.5f);
        float gridTotalH = usedRows * cardH + Math.max(0, usedRows - 1) * cardGap;
        float gridStartY = cardsViewport.y() + Math.max(0f, (cardsViewport.height() - gridTotalH) * 0.5f);

        List<RecipeCardSlot> slots = new ArrayList<>(pageDrawables.size());
        AbstractContainerScreen<?> parentContainer = parentContainerScreen();
        Minecraft mc = this.minecraft;
        for (int i = 0; i < pageDrawables.size(); i++) {
            int row = i / cardCols;
            int col = i % cardCols;
            float cx = gridStartX + col * (cardW + cardGap);
            float cy = gridStartY + row * (cardH + cardGap);
            Rect cardRect = new Rect(cx, cy, cardW, cardH);

            float actionBtnS = 16f;
            float actionX = cardRect.right() - 8f - actionBtnS;
            float actionCenterY = cardRect.y() + cardRect.height() * 0.5f;
            Rect bookmarkBtn;
            Rect transferBtn;
            if (hasTransfer) {
                bookmarkBtn = new Rect(actionX, actionCenterY - actionBtnS - 2f, actionBtnS, actionBtnS);
                transferBtn = new Rect(actionX, actionCenterY + 2f, actionBtnS, actionBtnS);
            } else {
                bookmarkBtn = new Rect(actionX, actionCenterY - actionBtnS * 0.5f, actionBtnS, actionBtnS);
                transferBtn = Rect.ZERO;
            }

            // Center recipe diagram horizontally in the space to the left of the inside-card action rail.
            float diagramAvailW = actionX - cardRect.x() - 10f;
            int rx = Math.round(cardRect.x() + 8f + Math.max(0f, (diagramAvailW - recipeW) * 0.5f));
            int ry = Math.round(cardRect.y() + Math.max(6f, (cardRect.height() - recipeH) * 0.5f));

            IRecipeLayoutDrawable<?> drawable = pageDrawables.get(i);
            IRecipeTransferError err = (hasTransfer && parentContainer != null && mc != null && mc.player != null)
                ? core.getTransferError(parentContainer, drawable, mc.player).orElse(null)
                : null;
            slots.add(new RecipeCardSlot(cardRect, rx, ry, drawable, bookmarkBtn, transferBtn, hasTransfer, err));
        }

        this.layout = new StudioLayout(
            studioRect, backRect, fwdRect, subjectWell, titleRect,
            modeRecipes, modeUses, bookmarkFocus, closeRect,
            railRect, catRows, categoryScroll, maxCatScroll,
            stageRect, contextStrip, catalystSlots, sortChip,
            cardsViewport, cardsPerPage, totalPages,
            footerRect, prevPage, nextPage
        );
        this.cardSlots = slots;
    }
}
