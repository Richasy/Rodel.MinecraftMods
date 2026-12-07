package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.mc.adapter.InputMapper;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.container.ContainerChromeState;
import io.github.richasy.rodel.ui.screens.container.ContainerScreenView;
import io.github.richasy.rodel.ui.screens.container.ContainerStationStrings;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Composable container screen host reused across every Rodel {@link AbstractContainerScreen}
 * adapter. Manages the shared {@link RodelScreenHost}, retained {@link ContainerScreenView},
 * strict 6-stratum RenderPearl rendering, native 3D {@link ItemStack} + MiSans decoration
 * overlays, SDL 3.4 / CJK IME search focus, and live status-effect capture.
 */
public final class RodelContainerHost {
    public static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost screenHost = new RodelScreenHost();
    private final ContainerScreenView view = new ContainerScreenView();
    private boolean attached;

    public RodelScreenHost screenHost() {
        return screenHost;
    }

    public UiRoot uiRoot() {
        return screenHost.uiRoot();
    }

    public ContainerScreenView view() {
        return view;
    }

    public void attach(
        Minecraft mc,
        int guiWidth,
        int guiHeight,
        @Nullable Runnable onToggleCatalog,
        @Nullable Runnable onToggleCatalogFilter,
        @Nullable Runnable onCatalogPrevPage,
        @Nullable Runnable onCatalogNextPage,
        @Nullable Consumer<String> onCatalogSearchChanged
    ) {
        screenHost.bindMinecraft(mc);
        view.setCallbacks(
            onToggleCatalog,
            onToggleCatalogFilter,
            onCatalogPrevPage,
            onCatalogNextPage,
            onCatalogSearchChanged
        );
        if (!attached) {
            UiTheme initial = screenHost.resolveTheme(mc, RodelUiConfig.get().preferredThemeMode());
            screenHost.attachTree(view.root(), initial, guiWidth / DESIGN_SCALE, guiHeight / DESIGN_SCALE);
            attached = true;
        }
    }

    public void onRemoved(@Nullable Minecraft mc) {
        screenHost.onRemoved(mc);
    }

    public void clearFocus() {
        screenHost.clearFocus();
    }

    public boolean capturesTextInput() {
        return screenHost.capturesTextInput();
    }

    public boolean preeditUpdated(PreeditEvent event) {
        return screenHost.preeditUpdated(event);
    }

    public boolean charTyped(CharacterEvent event) {
        return capturesTextInput() && screenHost.charTyped(event);
    }

    public boolean keyPressed(KeyEvent event) {
        int coreKey = InputMapper.toCoreKeyCode(event.key());
        if (coreKey == KeyCode.F9) {
            screenHost.uiRoot().inspector().toggle();
            return true;
        }
        if (capturesTextInput()) {
            TextInput activeInput = view.activeTextInput();
            if (event.isEscape() && (activeInput == null || !activeInput.isComposingText())) {
                if (activeInput == view.catalogSearchInput() && !activeInput.text().isEmpty()) {
                    return screenHost.keyPressed(event);
                }
                clearFocus();
                return true;
            }
            return screenHost.keyPressed(event);
        }
        return false;
    }

    public boolean keyReleased(KeyEvent event) {
        return capturesTextInput() && screenHost.keyReleased(event);
    }

    public boolean mouseClicked(MouseButtonEvent event) {
        float logicalX = (float) (event.x() / DESIGN_SCALE);
        float logicalY = (float) (event.y() / DESIGN_SCALE);
        int coreBtn = InputMapper.toCoreMouseButton(event.button());

        // 1. Give Rodel TextInput (Side Catalog search box) priority when clicked inside it.
        if (view.catalogSearchInput().isVisible()
            && (view.catalogSearchInput().transformedBounds().contains(logicalX, logicalY)
                || view.state().layout().catalogSearchRect().contains(logicalX, logicalY))
        ) {
            if (!view.catalogSearchInput().isFocused()) {
                screenHost.uiRoot().focus(view.catalogSearchInput());
            }
            return screenHost.mouseClicked(event);
        }

        // 1b. Give Rodel station TextInput (Anvil rename / Creative search) priority when clicked.
        Rect stationInputBox = view.state().station().showTextInput()
            ? view.state().station().geometry().primaryWidgetRect()
            : Rect.ZERO;
        if (view.stationTextInput().isVisible()
            && view.stationTextInput().isEnabled()
            && (view.stationTextInput().transformedBounds().contains(logicalX, logicalY)
                || stationInputBox.contains(logicalX, logicalY))
        ) {
            if (!view.stationTextInput().isFocused()) {
                screenHost.uiRoot().focus(view.stationTextInput());
            }
            return screenHost.mouseClicked(event);
        }

        // Clicking outside the search box releases text input focus so hotkeys (E, 1-9, Q, F) resume.
        if (capturesTextInput()) {
            clearFocus();
        }

        // 2. Check Rodel header & Recipe Book architectural chrome controls.
        return view.handleChromeClick(logicalX, logicalY, coreBtn);
    }

    public boolean mouseDragged(MouseButtonEvent event) {
        if (capturesTextInput()) {
            return screenHost.mouseDragged(event);
        }
        return false;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (capturesTextInput()) {
            return screenHost.mouseReleased(event);
        }
        return false;
    }

    public boolean containsAnyChrome(double mouseXGui, double mouseYGui) {
        return view.containsAnyChrome((float) (mouseXGui / DESIGN_SCALE), (float) (mouseYGui / DESIGN_SCALE));
    }

    /**
     * Renders the complete 6-stratum Rodel container frame:
     * <ol>
     *   <li>Stratum 0+1: Focus veil + sealed frosted glass slabs + headers + recessed slot wells + Reveal + Recipe Book drawer + Status Effects + SearchBox</li>
     *   <li>Stratum 2: Optional 3D entity showcase (Player / Mount / Armor Stand) + empty slot icons</li>
     *   <li>Stratum 3: Native 3D {@link ItemStack}s for slots, ghost recipe slots, and Recipe Book icons</li>
     *   <li>Stratum 4: FreeType MiSans 8-dir outlined counts, 0px durability bars, cooldowns, and multi-variant Recipe Book popover</li>
     *   <li>Stratum 5: Carried floating {@link ItemStack} under cursor</li>
     *   <li>Stratum 6: Tooltips (slot item, ghost recipe, Recipe Book button, or Rodel chrome control)</li>
     * </ol>
     */
    public void renderContainer(
        Minecraft mc,
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        int guiWidth,
        int guiHeight,
        int mouseX,
        int mouseY,
        ContainerChromeState state,
        ContainerStrings strings,
        Map<Slot, Rect> spatialSlotRectsGui,
        @Nullable ContainerCatalogProvider catalogProvider,
        @Nullable Runnable str2EntityRenderer,
        @Nullable Runnable modWidgetsRenderer,
        @Nullable Runnable tooltipRenderer
    ) {
        renderContainer(
            mc,
            screen,
            graphics,
            guiWidth,
            guiHeight,
            mouseX,
            mouseY,
            state,
            strings,
            null,
            spatialSlotRectsGui,
            catalogProvider,
            str2EntityRenderer,
            null,
            modWidgetsRenderer,
            tooltipRenderer
        );
    }

    public void renderContainer(
        Minecraft mc,
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        int guiWidth,
        int guiHeight,
        int mouseX,
        int mouseY,
        ContainerChromeState state,
        ContainerStrings strings,
        @Nullable ContainerStationStrings stationStrings,
        Map<Slot, Rect> spatialSlotRectsGui,
        @Nullable ContainerCatalogProvider catalogProvider,
        @Nullable Runnable str2EntityRenderer,
        @Nullable Runnable str3StationItemsRenderer,
        @Nullable Runnable modWidgetsRenderer,
        @Nullable Runnable tooltipRenderer
    ) {
        if (mc == null || graphics == null) {
            return;
        }
        ThemeMode preferredMode = RodelUiConfig.get().preferredThemeMode();
        view.update(state, strings, stationStrings);

        // Stratum 0 + 1: Full Rodel declarative container chrome + Side Catalog search input.
        screenHost.render(
            mc,
            mc.font,
            graphics,
            guiWidth,
            guiHeight,
            mouseX,
            mouseY,
            preferredMode,
            () -> "Container[" + state.kind() + "] slots=" + state.slots().size(),
            null
        );
        UiTheme activeTheme = screenHost.uiRoot().theme();
        if (activeTheme == null) {
            activeTheme = screenHost.resolveTheme(mc, preferredMode);
        }

        // Render any third-party mod widgets injected via mixins (excluding vanilla's hidden recipe button).
        if (modWidgetsRenderer != null) {
            modWidgetsRenderer.run();
        }

        // Stratum 2: Live 3D entities inside showcase alcoves + empty slot placeholder icons + ghost tints.
        graphics.nextStratum();
        if (str2EntityRenderer != null
            && (state.layout().showLeftWing() || state.station().isActive())
            && !state.catalogOpen()
        ) {
            str2EntityRenderer.run();
        }
        renderSpatialSlotPass(mc, screen, graphics, activeTheme, spatialSlotRectsGui, catalogProvider);

        // Stratum 3 (station-specific native items, icons, or overlays such as Stonecutter/Merchant/Creative/Beacon).
        if (str3StationItemsRenderer != null) {
            graphics.nextStratum();
            str3StationItemsRenderer.run();
        }

        // Stratum 3 (continued): Side Catalog 3D category tab icons and 5x4 grid icons.
        if (catalogProvider != null && catalogProvider.isVisible()) {
            graphics.nextStratum();
            catalogProvider.renderCatalogItems(graphics, state.layout());
            if (state.catalog().overlay() != null) {
                graphics.nextStratum();
                catalogProvider.renderOverlay(
                    mc,
                    graphics,
                    activeTheme,
                    state.catalog().overlay()
                );
            }
        }

        // Stratum 5: Carried floating ItemStack under the pointer.
        renderCarriedItem(mc, screen, graphics, mouseX, mouseY, activeTheme);

        // Stratum 6: Tooltips (slots, ghost recipes, Recipe Book buttons, or Rodel chrome buttons).
        if (tooltipRenderer != null) {
            tooltipRenderer.run();
        }
        String chromeTip = view.hoverChromeTooltip(mouseX / DESIGN_SCALE, mouseY / DESIGN_SCALE);
        if (chromeTip != null && !chromeTip.isBlank() && screen.getMenu().getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(mc.font, Component.literal(chromeTip), mouseX, mouseY);
        }
    }

    private static void renderSpatialSlotPass(
        Minecraft mc,
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        Map<Slot, Rect> spatialSlotRectsGui,
        @Nullable ContainerCatalogProvider catalogProvider
    ) {
        if (spatialSlotRectsGui.isEmpty()) {
            return;
        }
        AbstractContainerMenu menu = screen.getMenu();
        ItemStack carried = menu.getCarried();
        List<SlotRenderPlan> plans = new ArrayList<>(spatialSlotRectsGui.size());

        // Compute exact slot display stacks including vanilla's quick-craft drag-split preview math.
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) {
                continue;
            }
            Rect slotRectGui = spatialSlotRectsGui.get(slot);
            if (slotRectGui == null || slotRectGui.isEmpty()) {
                continue;
            }
            ItemStack displayStack = slot.getItem();
            String countOverride = null;
            boolean warningCount = false;

            if (screen.isQuickCrafting && screen.quickCraftSlots.contains(slot) && !carried.isEmpty()) {
                if (screen.quickCraftSlots.size() == 1) {
                    continue;
                }
                if (AbstractContainerMenu.canItemQuickReplace(slot, carried, true) && menu.canDragTo(slot)) {
                    int maxStack = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
                    int existingCount = slot.getItem().isEmpty() ? 0 : slot.getItem().getCount();
                    int placed = AbstractContainerMenu.getQuickCraftPlaceCount(
                        screen.quickCraftSlots.size(),
                        screen.quickCraftingType,
                        carried
                    ) + existingCount;
                    if (placed > maxStack) {
                        placed = maxStack;
                        countOverride = Integer.toString(maxStack);
                        warningCount = true;
                    }
                    displayStack = carried.copyWithCount(placed);
                } else {
                    screen.quickCraftSlots.remove(slot);
                    screen.recalculateQuickCraftRemaining();
                }
            }

            plans.add(new SlotRenderPlan(slot, slotRectGui, displayStack, countOverride, warningCount));
        }

        // Empty slot icons + ghost recipe backdrop tints (Stratum 2).
        for (SlotRenderPlan plan : plans) {
            if (plan.displayStack.isEmpty()) {
                Identifier emptySprite = plan.slot.getNoItemIcon();
                if (emptySprite != null) {
                    RodelContainerItemRenderer.renderEmptySlotIcon(
                        graphics,
                        emptySprite,
                        plan.slotRectGui,
                        theme
                    );
                }
            }
        }
        if (catalogProvider != null) {
            catalogProvider.renderGhostTints(graphics, spatialSlotRectsGui, theme);
        }

        // Native 3D ItemStacks + spatial ghost recipe items (Stratum 3).
        graphics.nextStratum();
        for (SlotRenderPlan plan : plans) {
            if (!plan.displayStack.isEmpty()) {
                int seed = plan.slot.index * 31 + 17;
                RodelContainerItemRenderer.renderNativeItem(
                    graphics,
                    plan.displayStack,
                    plan.slotRectGui,
                    plan.slot.isFake(),
                    seed
                );
            }
        }
        if (catalogProvider != null) {
            catalogProvider.renderGhostItems(graphics, spatialSlotRectsGui);
        }

        // Over-item decorations + translucent ghost veils (Stratum 4).
        graphics.nextStratum();
        for (SlotRenderPlan plan : plans) {
            if (!plan.displayStack.isEmpty()) {
                RodelContainerItemRenderer.renderItemDecorations(
                    mc,
                    graphics,
                    mc.player,
                    plan.displayStack,
                    plan.slotRectGui,
                    plan.countOverride,
                    plan.warningCount,
                    theme
                );
            }
        }
        if (catalogProvider != null) {
            catalogProvider.renderGhostVeils(mc, graphics, spatialSlotRectsGui, theme);
        }
    }

    private static void renderCarriedItem(
        Minecraft mc,
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        UiTheme theme
    ) {
        ItemStack carried = screen.getMenu().getCarried();
        if (carried.isEmpty()) {
            return;
        }
        String countOverride = null;
        boolean warningCount = false;
        ItemStack display = carried;
        if (screen.isQuickCrafting && screen.quickCraftSlots.size() > 1) {
            display = carried.copyWithCount(screen.quickCraftingRemainder);
            if (display.isEmpty()) {
                countOverride = "0";
                warningCount = true;
            }
        }
        int drawX = mouseX - 8;
        int drawY = mouseY - 8;
        Rect carriedBox = new Rect(drawX, drawY, 16f, 16f);
        graphics.nextStratum();
        RodelContainerItemRenderer.renderNativeItemAt(
            graphics,
            display.isEmpty() ? carried : display,
            drawX,
            drawY,
            false,
            0
        );
        graphics.nextStratum();
        RodelContainerItemRenderer.renderItemDecorations(
            mc,
            graphics,
            mc.player,
            display,
            carriedBox,
            countOverride,
            warningCount,
            theme
        );
    }

    /**
     * Captures live survival telemetry for the frameless header, character studio vitals bar,
     * backpack occupancy meter, and Crafting Table output readout.
     */
    public static ContainerChromeState.PlayerTelemetry captureTelemetry(
        @Nullable Minecraft mc,
        AbstractContainerMenu menu,
        int backpackStartIndex,
        int resultSlotIndex
    ) {
        LocalPlayer player = mc != null ? mc.player : null;
        String playerName = player != null ? player.getName().getString() : "";
        int health = player != null ? Mth.ceil(player.getHealth()) : 20;
        int maxHealth = player != null ? Math.max(1, Mth.ceil(player.getMaxHealth())) : 20;
        int armor = player != null ? Math.max(0, player.getArmorValue()) : 0;
        int food = player != null ? Math.max(0, player.getFoodData().getFoodLevel()) : 20;
        int level = player != null ? Math.max(0, player.experienceLevel) : 0;
        int selectedHotbar = player != null ? player.getInventory().getSelectedSlot() : 0;

        int used = 0;
        int bagEnd = Math.min(menu.slots.size(), backpackStartIndex + 27);
        for (int i = backpackStartIndex; i < bagEnd; i++) {
            if (menu.slots.get(i).hasItem()) {
                used++;
            }
        }

        String resultName = "";
        int resultCount = 0;
        if (resultSlotIndex >= 0 && resultSlotIndex < menu.slots.size()) {
            ItemStack result = menu.slots.get(resultSlotIndex).getItem();
            if (!result.isEmpty()) {
                resultName = result.getHoverName().getString();
                resultCount = result.getCount();
            }
        }

        return new ContainerChromeState.PlayerTelemetry(
            playerName,
            health,
            maxHealth,
            armor,
            food,
            level,
            used,
            27,
            selectedHotbar,
            resultName,
            resultCount
        );
    }

    /**
     * Captures localized labels from Minecraft's active language table for Rodel's Spatial Field
     * Studio modules and shared Recipe Book Atelier.
     */
    public static ContainerStrings buildLocalizedStrings() {
        Minecraft mc = Minecraft.getInstance();
        String lang = (mc != null && mc.getLanguageManager() != null)
            ? mc.getLanguageManager().getSelected().toLowerCase(Locale.ROOT)
            : "";
        boolean zh = lang.startsWith("zh");

        String inventoryTitle = I18n.get("container.inventory");
        String craftingTitle = I18n.get("container.crafting");
        String searchHint = I18n.get("gui.recipebook.search_hint");
        String craftableTip = I18n.get("gui.recipebook.toggleRecipes.craftable");
        String allTip = I18n.get("gui.recipebook.toggleRecipes.all");
        String inf = I18n.get("effect.duration.infinite");

        if (zh) {
            return new ContainerStrings(
                "背包",
                craftingTitle,
                "快速工作台",
                "合成工坊",
                "快捷栏",
                "角色装备",
                "副手",
                "状态效果",
                "生命",
                "护甲",
                "饥饿",
                "等级",
                "放入材料开始合成",
                "可合成",
                "浏览配方书",
                "可合成",
                "全部",
                "Shift 快速移动 · 右键拆分",
                "Shift 快速移动",
                "右键 拆分",
                "F 切换副手",
                "配方书",
                "切换配方书",
                searchHint,
                craftableTip,
                allTip,
                "上一页",
                "下一页",
                inf
            );
        }

        return new ContainerStrings(
            inventoryTitle,
            craftingTitle,
            "Quick Craft",
            "Crafting Bench",
            "Quickbar",
            "Loadout",
            "Offhand",
            "Effects",
            "Health",
            "Armor",
            "Hunger",
            "Level",
            "Place ingredients",
            "Ready",
            "Browse Recipes",
            "Craftable",
            "All",
            "Shift Quick Move · R-Click Split",
            "Shift Move",
            "R-Click Split",
            "F Offhand",
            "Recipe Book",
            "Toggle Recipe Book",
            searchHint,
            craftableTip,
            allTip,
            translateWithFallback("spectatorMenu.previous_page", "Previous Page"),
            translateWithFallback("spectatorMenu.next_page", "Next Page"),
            inf
        );
    }

    /**
     * Captures the player's active visible status effects for the frosted Survival Inventory side
     * card.
     */
    public static List<ContainerChromeState.StatusEffectItem> captureStatusEffects(@Nullable LocalPlayer player) {
        if (player == null) {
            return List.of();
        }
        Collection<MobEffectInstance> raw = player.getActiveEffects();
        if (raw.isEmpty()) {
            return List.of();
        }
        List<MobEffectInstance> visible = new ArrayList<>(raw.size());
        for (MobEffectInstance effect : raw) {
            if (effect.showIcon()) {
                visible.add(effect);
            }
        }
        if (visible.isEmpty()) {
            return List.of();
        }
        visible.sort(Comparator.reverseOrder());

        List<ContainerChromeState.StatusEffectItem> result = new ArrayList<>(visible.size());
        for (MobEffectInstance effect : visible) {
            boolean infinite = effect.isInfiniteDuration();
            int ticks = Math.max(0, effect.getDuration());
            result.add(new ContainerChromeState.StatusEffectItem(
                effect.getDescriptionId(),
                effect.getEffect().value().getDisplayName().getString(),
                formatRomanAmplifier(effect.getAmplifier()),
                infinite ? "" : formatDurationTicks(ticks),
                !infinite && ticks <= 200,
                effect.getEffect().value().isBeneficial(),
                effect.isAmbient()
            ));
        }
        return result;
    }

    private static String translateWithFallback(String key, String fallback) {
        return Language.getInstance().has(key) ? I18n.get(key) : fallback;
    }

    /**
     * Captures localized labels for Batch 2–6 Spatial Field Studio workstations.
     */
    public static ContainerStationStrings buildLocalizedStationStrings() {
        Minecraft mc = Minecraft.getInstance();
        String lang = (mc != null && mc.getLanguageManager() != null)
            ? mc.getLanguageManager().getSelected().toLowerCase(Locale.ROOT)
            : "";
        if (lang.startsWith("zh")) {
            return new ContainerStationStrings(
                "储物格",
                "潜影盒",
                "3×3 机械槽",
                "漏斗传输轨",
                "自动合成矩阵",
                "已充能",
                "待机",
                "点击空槽锁定",
                "已锁定 %d 格",
                "放入材料开始",
                "烧炼炉膛",
                "高炉冶炼室",
                "烟熏烤室",
                "燃料",
                "烧炼中",
                "待机",
                "炼药蒸馏台",
                "烈焰粉充能",
                "酿造中",
                "需要烈焰粉",
                "就绪",
                "输入物品名称...",
                "修复与重命名",
                "锻造升级与纹饰",
                "3D 盔甲架预览",
                "放入锻造模板、装备底材与材料",
                "奥术书台",
                "附魔方案",
                "放入装备与青金石",
                "青金石",
                "Lv.%d",
                "修复与去魔",
                "合并耐久或去除非诅咒附魔",
                "切石配方",
                "石材切制台",
                "放入石材方块",
                "旗帜实时预览",
                "图案样式",
                "织布槽位",
                "已达最大 6 层图案上限",
                "放入旗帜与染料",
                "制图预览台",
                "地图加工",
                "缩放地图",
                "复制地图 ×2",
                "锁定地图",
                "地图预览",
                "地图已锁定，无法继续操作",
                "放入地图 + 纸 / 玻璃板",
                "主要效果",
                "辅助效果",
                "层级 %d",
                "确认",
                "取消",
                "激活供品",
                "交易账本",
                "交易台",
                "从左侧选择交易项目",
                "已售罄，等待补货",
                "暂无可用交易",
                "坐骑预览",
                "鞍囊储物",
                "坐骑装备",
                "已装备",
                "空槽",
                "鞍具",
                "护甲",
                "生命",
                "移速",
                "跳跃",
                "冲刺",
                "水生坐骑",
                "物品分类",
                "搜索物品或 #标签...",
                "保存: C + 1–9  ·  读取: X + 1–9",
                "摧毁物品",
                "共 %d 项",
                "未找到匹配物品"
            );
        }
        return ContainerStationStrings.ENGLISH_DEFAULT;
    }

    private static String formatRomanAmplifier(int amplifier) {
        return switch (amplifier) {
            case 0 -> "";
            case 1 -> "II";
            case 2 -> "III";
            case 3 -> "IV";
            case 4 -> "V";
            case 5 -> "VI";
            case 6 -> "VII";
            case 7 -> "VIII";
            case 8 -> "IX";
            case 9 -> "X";
            default -> amplifier > 9 ? Integer.toString(amplifier + 1) : "";
        };
    }

    private static String formatDurationTicks(int ticks) {
        int totalSeconds = Math.max(0, ticks / 20);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }

    private record SlotRenderPlan(
        Slot slot,
        Rect slotRectGui,
        ItemStack displayStack,
        @Nullable String countOverride,
        boolean warningCount
    ) {}
}
