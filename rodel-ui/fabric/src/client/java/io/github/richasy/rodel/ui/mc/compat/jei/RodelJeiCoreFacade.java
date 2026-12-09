package io.github.richasy.rodel.ui.mc.compat.jei;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IScalableDrawable;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IBookmarkManager;
import mezz.jei.api.runtime.IIngredientFilter;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IScreenHelper;
import mezz.jei.common.Internal;
import mezz.jei.common.config.IClientConfigs;
import mezz.jei.common.config.IClientToggleState;
import mezz.jei.common.gui.JeiTooltip;
import mezz.jei.common.input.IInternalKeyMappings;
import mezz.jei.common.transfer.RecipeTransferService;
import mezz.jei.gui.bookmarks.BookmarkList;
import mezz.jei.gui.ingredients.IngredientFilter;
import mezz.jei.gui.ingredients.IngredientFilterApi;
import mezz.jei.gui.overlay.bookmarks.BookmarkOverlay;
import mezz.jei.gui.overlay.bookmarks.history.LookupHistory;
import mezz.jei.gui.overlay.elements.IElement;
import mezz.jei.gui.recipes.RecipeCategoryIconUtil;
import mezz.jei.gui.util.CheatModeUtil;
import mezz.jei.gui.util.CommandUtil;
import mezz.jei.gui.util.GiveAmount;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Typed headless adapter over JEI Core ({@link IJeiRuntime}, {@link mezz.jei.api.recipe.IRecipeManager},
 * {@link IIngredientFilter}, {@link IBookmarkManager}, {@link RecipeTransferService}, and
 * {@link CommandUtil}). Rodel's native companion dock and Recipe Studio build 100% of their own
 * UI on top of this facade while preserving full compatibility with vanilla and modded JEI
 * plugins, search syntax, bookmarks, lookup history, recipe transfer packets, and cheat mode.
 */
public final class RodelJeiCoreFacade {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelJeiCore");
    private static final int MAX_SESSION_HISTORY = 64;
    private static final IScalableDrawable NO_OP_RECIPE_BACKGROUND = (graphics, x, y, w, h) -> {};

    private static final RodelJeiCoreFacade INSTANCE = new RodelJeiCoreFacade();

    public record SearchSuggestion(
        String insertToken,
        String badge,
        String description,
        boolean dynamicValue
    ) {}

    private @Nullable IJeiRuntime cachedRuntime;
    private @Nullable IngredientFilter cachedIngredientFilter;
    private @Nullable LookupHistory cachedLookupHistory;
    private @Nullable RecipeTransferService cachedTransferService;
    private @Nullable CommandUtil cachedCommandUtil;
    private final Deque<ITypedIngredient<?>> sessionHistory = new ArrayDeque<>();
    private final Map<IRecipeType<?>, IDrawable> categoryIconCache = new LinkedHashMap<>();

    private RodelJeiCoreFacade() {}

    public static RodelJeiCoreFacade get() {
        return INSTANCE;
    }

    public @Nullable IJeiRuntime runtime() {
        IJeiRuntime rt = JeiRuntimeHooks.runtime();
        if (rt != cachedRuntime) {
            cachedRuntime = rt;
            cachedIngredientFilter = null;
            cachedLookupHistory = null;
            cachedTransferService = null;
            cachedCommandUtil = null;
            categoryIconCache.clear();
            if (rt != null) {
                resolveInternalCaches(rt);
            }
        }
        return rt;
    }

    public boolean isReady() {
        return runtime() != null;
    }

    public boolean isOverlayEnabled() {
        if (!isReady()) {
            return false;
        }
        try {
            IClientToggleState state = Internal.getClientToggleState();
            return state != null && state.isOverlayEnabled();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void toggleOverlayEnabled() {
        try {
            IClientToggleState state = Internal.getClientToggleState();
            if (state != null) {
                state.toggleOverlayEnabled();
            }
        } catch (Throwable ignored) {
        }
    }

    public boolean isCheatModeEnabled() {
        try {
            IClientToggleState state = Internal.getClientToggleState();
            return state != null && state.isCheatItemsEnabled();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void toggleCheatMode() {
        try {
            IClientToggleState state = Internal.getClientToggleState();
            if (state != null) {
                CheatModeUtil.toggleCheatMode(state);
            }
        } catch (Throwable t) {
            LOGGER.debug("Unable to toggle JEI cheat mode: {}", t.toString());
        }
    }

    public @Nullable IInternalKeyMappings keyMappings() {
        try {
            return Internal.getKeyMappings();
        } catch (Throwable ignored) {
            return null;
        }
    }

    public String getFilterText() {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return "";
        }
        String value = rt.getIngredientFilter().getFilterText();
        return value != null ? value : "";
    }

    public void setFilterText(String text) {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return;
        }
        String normalized = text != null ? text : "";
        if (!normalized.equals(getFilterText())) {
            rt.getIngredientFilter().setFilterText(normalized);
        }
    }

    public List<ITypedIngredient<?>> getFilteredIngredients() {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return List.of();
        }
        IngredientFilter filter = this.cachedIngredientFilter;
        if (filter != null) {
            List<IElement<?>> elements = filter.getElements();
            List<ITypedIngredient<?>> result = new ArrayList<>(elements.size());
            for (IElement<?> element : elements) {
                if (element != null && element.isVisible()) {
                    result.add(element.getTypedIngredient());
                }
            }
            return result;
        }
        IIngredientManager manager = rt.getIngredientManager();
        List<ItemStack> stacks = rt.getIngredientFilter().getFilteredItemStacks();
        List<ITypedIngredient<?>> fallback = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            manager.createTypedIngredient(VanillaTypes.ITEM_STACK, stack, true).ifPresent(fallback::add);
        }
        return fallback;
    }

    public List<ITypedIngredient<?>> getBookmarkedIngredients() {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return List.of();
        }
        if (rt.getBookmarkOverlay() instanceof BookmarkOverlay overlay) {
            BookmarkList list = overlay.getBookmarkList();
            if (list != null) {
                List<IElement<?>> elements = list.getElements();
                List<ITypedIngredient<?>> out = new ArrayList<>(elements.size());
                for (IElement<?> element : elements) {
                    if (element != null && element.isVisible()) {
                        out.add(element.getTypedIngredient());
                    }
                }
                return out;
            }
        }
        return List.of();
    }

    public List<ITypedIngredient<?>> getHistoryIngredients() {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return List.of();
        }
        List<ITypedIngredient<?>> merged = new ArrayList<>();
        Set<Object> seenUids = new LinkedHashSet<>();
        for (ITypedIngredient<?> entry : sessionHistory) {
            Object uid = ingredientUid(rt.getIngredientManager(), entry);
            if (uid != null && seenUids.add(uid)) {
                merged.add(entry);
            }
        }
        LookupHistory jeiHistory = this.cachedLookupHistory;
        if (jeiHistory != null) {
            for (IElement<?> el : jeiHistory.getElements()) {
                if (el == null || !el.isVisible()) {
                    continue;
                }
                ITypedIngredient<?> typed = el.getTypedIngredient();
                Object uid = ingredientUid(rt.getIngredientManager(), typed);
                if (uid != null && seenUids.add(uid)) {
                    merged.add(typed);
                }
            }
        }
        return merged;
    }

    public void recordHistory(@Nullable ITypedIngredient<?> typed) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null) {
            return;
        }
        Object uid = ingredientUid(rt.getIngredientManager(), typed);
        if (uid != null) {
            sessionHistory.removeIf(existing -> uid.equals(ingredientUid(rt.getIngredientManager(), existing)));
        }
        sessionHistory.addFirst(typed);
        while (sessionHistory.size() > MAX_SESSION_HISTORY) {
            sessionHistory.removeLast();
        }
    }

    public boolean isBookmarked(@Nullable ITypedIngredient<?> typed) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null) {
            return false;
        }
        return rt.getBookmarkManager().contains(typed);
    }

    public boolean toggleBookmark(@Nullable ITypedIngredient<?> typed) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null) {
            return false;
        }
        IBookmarkManager manager = rt.getBookmarkManager();
        if (manager.contains(typed)) {
            manager.remove(typed);
            return false;
        }
        manager.add(typed);
        return true;
    }

    public <R> boolean isRecipeBookmarked(IRecipeType<R> type, R recipe) {
        IJeiRuntime rt = runtime();
        if (rt == null || type == null || recipe == null) {
            return false;
        }
        return rt.getBookmarkManager().contains(type, recipe);
    }

    public <R> boolean toggleRecipeBookmark(IRecipeType<R> type, R recipe) {
        IJeiRuntime rt = runtime();
        if (rt == null || type == null || recipe == null) {
            return false;
        }
        IBookmarkManager manager = rt.getBookmarkManager();
        if (manager.contains(type, recipe)) {
            manager.remove(type, recipe);
            return false;
        }
        manager.add(type, recipe);
        return true;
    }

    public List<IRecipeCategory<?>> findCategories(
        List<IFocus<?>> focuses,
        @Nullable Collection<IRecipeType<?>> limitTypes
    ) {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return List.of();
        }
        var lookup = rt.getRecipeManager().createRecipeCategoryLookup();
        if (focuses != null && !focuses.isEmpty()) {
            lookup = lookup.limitFocus(focuses);
        }
        if (limitTypes != null && !limitTypes.isEmpty()) {
            lookup = lookup.limitTypes(limitTypes);
        }
        return lookup.get().toList();
    }

    public <R> List<R> findRecipes(IRecipeCategory<R> category, List<IFocus<?>> focuses) {
        IJeiRuntime rt = runtime();
        if (rt == null || category == null) {
            return List.of();
        }
        var lookup = rt.getRecipeManager().createRecipeLookup(category.getRecipeType());
        if (focuses != null && !focuses.isEmpty()) {
            lookup = lookup.limitFocus(focuses);
        }
        return lookup.get().toList();
    }

    public List<ITypedIngredient<?>> findCatalysts(IRecipeType<?> type) {
        IJeiRuntime rt = runtime();
        if (rt == null || type == null) {
            return List.of();
        }
        List<ITypedIngredient<?>> out = new ArrayList<>();
        Set<Object> seen = new LinkedHashSet<>();
        IIngredientManager manager = rt.getIngredientManager();
        rt.getRecipeManager().createCraftingStationLookup(type).get().forEach(ing -> {
            Object uid = ingredientUid(manager, ing);
            if (uid != null && seen.add(uid)) {
                out.add(ing);
            }
        });
        return out;
    }

    public <R> Optional<IRecipeLayoutDrawable<R>> createLayoutDrawable(
        IRecipeCategory<R> category,
        R recipe,
        IFocusGroup focusGroup
    ) {
        IJeiRuntime rt = runtime();
        if (rt == null || category == null || recipe == null) {
            return Optional.empty();
        }
        return rt.getRecipeManager().createRecipeLayoutDrawable(
            category,
            recipe,
            focusGroup,
            NO_OP_RECIPE_BACKGROUND,
            0
        );
    }

    public IDrawable getCategoryIcon(IRecipeCategory<?> category) {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return category.getIcon();
        }
        return categoryIconCache.computeIfAbsent(
            category.getRecipeType(),
            ignored -> RecipeCategoryIconUtil.create(
                category,
                rt.getRecipeManager(),
                rt.getJeiHelpers().getGuiHelper()
            )
        );
    }

    public <T> IFocus<T> createFocus(RecipeIngredientRole role, ITypedIngredient<T> ingredient) {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            throw new IllegalStateException("JEI runtime is unavailable");
        }
        return rt.getJeiHelpers().getFocusFactory().createFocus(role, ingredient);
    }

    public IFocusGroup createFocusGroup(List<IFocus<?>> focuses) {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            throw new IllegalStateException("JEI runtime is unavailable");
        }
        IFocusFactory factory = rt.getJeiHelpers().getFocusFactory();
        if (focuses == null || focuses.isEmpty()) {
            return factory.getEmptyFocusGroup();
        }
        return factory.createFocusGroup(focuses);
    }

    public Optional<ITypedIngredient<ItemStack>> wrapItemStack(ItemStack stack) {
        IJeiRuntime rt = runtime();
        if (rt == null || stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        return rt.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, stack, true);
    }

    public <R> boolean hasRecipeTransfer(
        @Nullable AbstractContainerScreen<?> parentScreen,
        IRecipeCategory<R> category
    ) {
        RecipeTransferService service = transferService();
        if (service == null || parentScreen == null || category == null) {
            return false;
        }
        return service.hasRecipeTransferHandler(parentScreen.getMenu(), category);
    }

    public Optional<IRecipeTransferError> getTransferError(
        @Nullable AbstractContainerScreen<?> parentScreen,
        IRecipeLayoutDrawable<?> layout,
        @Nullable Player player
    ) {
        RecipeTransferService service = transferService();
        if (service == null || parentScreen == null || layout == null || player == null) {
            return Optional.empty();
        }
        return service.getTransferRecipeError(parentScreen, layout, player);
    }

    public boolean transferRecipe(
        @Nullable AbstractContainerScreen<?> parentScreen,
        IRecipeLayoutDrawable<?> layout,
        @Nullable Player player,
        boolean maxTransfer
    ) {
        RecipeTransferService service = transferService();
        if (service == null || parentScreen == null || layout == null || player == null) {
            return false;
        }
        return service.transferRecipe(parentScreen, layout, player, maxTransfer);
    }

    public <T> void giveIngredient(ITypedIngredient<T> typed, boolean maxStack) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null) {
            return;
        }
        IIngredientHelper<T> helper = rt.getIngredientManager().getIngredientHelper(typed.getType());
        ItemStack cheatStack = helper.getCheatItemStack(typed.getIngredient());
        if (cheatStack == null || cheatStack.isEmpty()) {
            return;
        }
        CommandUtil cmd = commandUtil();
        if (cmd != null) {
            cmd.giveStack(cheatStack, maxStack ? GiveAmount.MAX : GiveAmount.ONE);
        }
    }

    public <T> String getDisplayName(ITypedIngredient<T> typed) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null) {
            return "";
        }
        IIngredientHelper<T> helper = rt.getIngredientManager().getIngredientHelper(typed.getType());
        String name = helper.getDisplayName(typed.getIngredient());
        return name != null ? name : "";
    }

    public <T> String getModName(ITypedIngredient<T> typed) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null) {
            return "";
        }
        IIngredientHelper<T> helper = rt.getIngredientManager().getIngredientHelper(typed.getType());
        String modId = helper.getDisplayModId(typed.getIngredient());
        if (modId == null || modId.isBlank()) {
            return "";
        }
        return rt.getJeiHelpers().getModIdHelper().getModNameForModId(modId);
    }

    public <T> void renderIngredient(
        GuiGraphicsExtractor graphics,
        ITypedIngredient<T> typed,
        int x,
        int y
    ) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null || graphics == null) {
            return;
        }
        IIngredientRenderer<T> renderer = rt.getIngredientManager().getIngredientRenderer(typed.getType());
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        try {
            renderer.render(graphics, typed.getIngredient());
        } finally {
            graphics.pose().popMatrix();
        }
    }

    public <T> void drawIngredientTooltip(
        GuiGraphicsExtractor graphics,
        ITypedIngredient<T> typed,
        int mouseX,
        int mouseY,
        boolean showDockHints
    ) {
        IJeiRuntime rt = runtime();
        if (rt == null || typed == null || graphics == null) {
            return;
        }
        IIngredientManager manager = rt.getIngredientManager();
        IIngredientRenderer<T> renderer = manager.getIngredientRenderer(typed.getType());
        JeiTooltip tooltip = new JeiTooltip();
        Minecraft mc = Minecraft.getInstance();
        TooltipFlag flag = (mc != null && mc.options.advancedItemTooltips)
            ? TooltipFlag.Default.ADVANCED
            : TooltipFlag.Default.NORMAL;
        Item.TooltipContext context = (mc != null && mc.level != null)
            ? Item.TooltipContext.of(mc.level)
            : Item.TooltipContext.EMPTY;
        renderer.getTooltip(tooltip, typed.getIngredient(), context, mc != null ? mc.player : null, flag);
        if (showDockHints) {
            boolean zh = RodelJeiThemeRenderer.isChineseLocale();
            String hint = isCheatModeEnabled()
                ? (zh ? "左键 获取物品 · Shift 整组 · A 收藏" : "L-Click Give · Shift Stack · A Bookmark")
                : (zh ? "左键/R 配方 · 右键/U 用途 · A 收藏" : "L-Click/R Recipes · R-Click/U Uses · A Bookmark");
            tooltip.addIngredientTooltipFooter(footerTooltip(hint));
        }
        tooltip.draw(graphics, mouseX, mouseY, typed, renderer, manager);
    }

    public Optional<ITypedIngredient<?>> findIngredientUnderScreenMouse(
        @Nullable Screen screen,
        double mouseX,
        double mouseY
    ) {
        IJeiRuntime rt = runtime();
        if (rt == null || screen == null) {
            return Optional.empty();
        }
        Optional<ITypedIngredient<?>> fromHelper = rt.getScreenHelper()
            .getClickableIngredientUnderMouse(screen, mouseX, mouseY)
            .<ITypedIngredient<?>>map(clickable -> clickable.getTypedIngredient())
            .findFirst();
        if (fromHelper.isPresent()) {
            return fromHelper;
        }
        if (screen instanceof AbstractContainerScreen<?> container) {
            Slot hovered = findHoveredContainerSlot(container, mouseX, mouseY);
            if (hovered != null && hovered.hasItem()) {
                return wrapItemStack(hovered.getItem()).map(t -> (ITypedIngredient<?>) t);
            }
        }
        return Optional.empty();
    }

    public Optional<IGuiClickableArea> findClickableAreaUnderMouse(
        @Nullable Screen screen,
        double mouseX,
        double mouseY
    ) {
        IJeiRuntime rt = runtime();
        if (rt == null || !(screen instanceof AbstractContainerScreen<?> container)) {
            return Optional.empty();
        }
        return rt.getScreenHelper().getGuiClickableArea(container, mouseX, mouseY).findFirst();
    }

    public boolean supportsOverlay(@Nullable Screen screen) {
        IJeiRuntime rt = runtime();
        if (rt == null || screen == null) {
            return false;
        }
        if (screen instanceof RodelRecipeStudioScreen) {
            return true;
        }
        if (screen instanceof AbstractContainerScreen<?>) {
            return true;
        }
        IScreenHelper helper = rt.getScreenHelper();
        return helper.getGuiProperties(screen).isPresent();
    }

    public List<SearchSuggestion> searchSuggestions(String fullText, int maxCount) {
        if (fullText == null || fullText.isEmpty() || maxCount <= 0) {
            return List.of();
        }
        int lastSpace = fullText.lastIndexOf(' ');
        String token = lastSpace >= 0 ? fullText.substring(lastSpace + 1) : fullText;
        if (token.isEmpty()) {
            return List.of();
        }
        char first = token.charAt(0);
        boolean zh = RodelJeiThemeRenderer.isChineseLocale();
        List<SearchSuggestion> out = new ArrayList<>();
        if (first == '@') {
            String prefix = token.substring(1).toLowerCase(Locale.ROOT);
            Set<String> mods = new LinkedHashSet<>();
            mods.add("minecraft");
            FabricLoader.getInstance().getAllMods().forEach(mc -> {
                String id = mc.getMetadata().getId();
                if (!id.startsWith("fabric-") && !id.equals("java") && !id.equals("mixinextras")) {
                    mods.add(id);
                }
            });
            for (String modId : mods) {
                if (prefix.isEmpty() || modId.toLowerCase(Locale.ROOT).contains(prefix)) {
                    out.add(new SearchSuggestion(
                        "@" + modId + " ",
                        "@" + modId,
                        zh ? "按模组筛选" : "Filter by mod",
                        true
                    ));
                    if (out.size() >= maxCount) {
                        break;
                    }
                }
            }
            return out;
        }
        if (token.length() == 1 && (first == '#' || first == '$' || first == '%' || first == '^' || first == '&' || first == '-')) {
            out.add(new SearchSuggestion("@", "@", zh ? "模组名称 (@minecraft)" : "Mod name (@minecraft)", false));
            out.add(new SearchSuggestion("#", "#", zh ? "提示文本筛选 (#附魔)" : "Tooltip text (#silk)", false));
            out.add(new SearchSuggestion("$", "$", zh ? "物品标签 ($planks)" : "Item tag ($planks)", false));
            out.add(new SearchSuggestion("%", "%", zh ? "创造标签页 (%红石)" : "Creative tab (%redstone)", false));
            out.add(new SearchSuggestion("-", "-", zh ? "排除关键词 (-木)" : "Exclude term (-wood)", false));
            return out.size() > maxCount ? out.subList(0, maxCount) : out;
        }
        return List.of();
    }

    private static JeiTooltip footerTooltip(String text) {
        JeiTooltip footer = new JeiTooltip();
        footer.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
        return footer;
    }

    private @Nullable RecipeTransferService transferService() {
        IJeiRuntime rt = runtime();
        if (rt == null) {
            return null;
        }
        if (cachedTransferService == null) {
            cachedTransferService = new RecipeTransferService(rt.getRecipeTransferManager());
        }
        return cachedTransferService;
    }

    private @Nullable CommandUtil commandUtil() {
        if (cachedCommandUtil == null) {
            try {
                IClientConfigs configs = Internal.getClientConfigs();
                if (configs != null && Internal.getServerConnection() != null) {
                    cachedCommandUtil = new CommandUtil(configs.getClientConfig(), Internal.getServerConnection());
                }
            } catch (Throwable ignored) {
            }
        }
        return cachedCommandUtil;
    }

    private void resolveInternalCaches(IJeiRuntime rt) {
        IIngredientFilter api = rt.getIngredientFilter();
        if (api instanceof IngredientFilterApi filterApi) {
            try {
                Field f = IngredientFilterApi.class.getDeclaredField("ingredientFilter");
                f.setAccessible(true);
                if (f.get(filterApi) instanceof IngredientFilter filter) {
                    this.cachedIngredientFilter = filter;
                }
            } catch (Throwable t) {
                LOGGER.debug("Could not access JEI IngredientFilter field: {}", t.toString());
            }
        }
        if (rt.getBookmarkOverlay() instanceof BookmarkOverlay overlay) {
            try {
                Field f = BookmarkOverlay.class.getDeclaredField("lookupHistoryOverlay");
                f.setAccessible(true);
                Object histOverlay = f.get(overlay);
                if (histOverlay != null) {
                    for (Field hf : histOverlay.getClass().getDeclaredFields()) {
                        if (LookupHistory.class.isAssignableFrom(hf.getType())) {
                            hf.setAccessible(true);
                            this.cachedLookupHistory = (LookupHistory) hf.get(histOverlay);
                            break;
                        }
                    }
                }
            } catch (Throwable t) {
                LOGGER.debug("Could not access JEI LookupHistory field: {}", t.toString());
            }
        }
    }

    private static <T> @Nullable Object ingredientUid(
        IIngredientManager manager,
        ITypedIngredient<T> typed
    ) {
        try {
            IIngredientHelper<T> helper = manager.getIngredientHelper(typed.getType());
            return helper.getUid(typed, UidContext.Ingredient);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static @Nullable Slot findHoveredContainerSlot(
        AbstractContainerScreen<?> screen,
        double mouseX,
        double mouseY
    ) {
        int relX = (int) Math.round(mouseX - screen.leftPos);
        int relY = (int) Math.round(mouseY - screen.topPos);
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) {
                continue;
            }
            if (relX >= slot.x - 1 && relX < slot.x + 17 && relY >= slot.y - 1 && relY < slot.y + 17) {
                return slot;
            }
        }
        return null;
    }
}
