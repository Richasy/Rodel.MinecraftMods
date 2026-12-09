package io.github.richasy.rodel.ui.mc.api;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.UiPopTransform;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.SlotWellNode;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.adapter.InputMapper;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveUiFraming;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.MinecraftTextMeasurer;
import io.github.richasy.rodel.ui.mc.mixin.AbstractContainerScreenAccessor;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Reusable declarative Spatial Field Studio base class for third-party Minecraft 26.3 Fabric mods
 * authoring custom {@link AbstractContainerScreen} workstations powered by {@code :fabric-runtime}.
 *
 * <p>Provides automatic {@link SlotWellNode} binding and screen-space GUI rect collection, strict
 * 6-stratum RenderPearl rendering (localized blur chrome, native 3D {@code ItemStack}s, MiSans
 * counts/durability/cooldowns, carried stack, architectural tooltips), {@code hasClickedOutside}
 * panel drop protection, SDL 3.4 / CJK IME search focus management, and a standard 9x3 + 9x1
 * player inventory wing builder.
 */
public abstract class RodelSpatialContainerScreen<T extends AbstractContainerMenu>
    extends AbstractContainerScreen<T>
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    public static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    /**
     * Handle returned by {@link #buildStandardPlayerInventoryWing} allowing automatic live backpack
     * occupancy readout updates.
     */
    protected record PlayerInventoryWing(
        Box root,
        SurfacePanel backpackCard,
        SurfacePanel quickbarCard,
        int backpackStartSlotIndex,
        Label capacityLabel,
        ProgressBar capacityBar
    ) {}

    private record BoundSlot(Slot slot, SlotWellNode well, int hotbarIndex) {}

    protected final RodelScreenHost host = new RodelScreenHost();
    private final List<BoundSlot> boundSlots = new ArrayList<>();
    private final List<UiNode<?>> chromePanels = new ArrayList<>();
    private final Map<Slot, Rect> activeSlotRectsGui = new LinkedHashMap<>();
    private final List<PlayerInventoryWing> inventoryWings = new ArrayList<>();

    private int lastBuiltGuiWidth = -1;
    private int lastBuiltGuiHeight = -1;
    private @Nullable SlotWidget lastHoveredSlotWidget;

    protected RodelSpatialContainerScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    public final UiRoot uiRoot() {
        return host.uiRoot();
    }

    /**
     * Returns the live immersive camera &amp; composition framing snapshot for this screen so
     * subclasses opting into {@link #immersiveSceneProfile()} can reserve left showcase space.
     */
    protected final ImmersiveUiFraming immersiveFraming() {
        return RodelUiExtensions.immersiveUiFraming();
    }

    @Override
    public ImmersiveSceneProfile immersiveSceneProfile() {
        return ImmersiveSceneProfile.NONE;
    }

    protected ThemeMode themeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    protected String inspectorTelemetry() {
        return "RodelSpatialContainerScreen · " + getClass().getSimpleName() + " slots=" + boundSlots.size();
    }

    /**
     * Builds the declarative spatial container tree in logical pixels (2.0x GUI pixels). Subclasses
     * bind live menu slots with {@link #bindSlot} and register non-slot container panels with
     * {@link #registerChromePanel} so click-outside drop checks protect all surfaces.
     */
    protected abstract Box compose(float logicalWidth, float logicalHeight);

    /** Called immediately after {@link #compose} attaches the new tree. */
    protected void onTreeBuilt(Box root, boolean firstInit) {}

    /**
     * Called once per frame after standard slot hover, active, quick-craft, and hotbar states are
     * synced onto bound {@link SlotWellNode}s and before painting Stratum 0+1.
     */
    protected void onSyncFrame(float partialTick) {}

    /** Optional Stratum 2 hook executed immediately after empty-slot icons and before slot items. */
    protected void renderStratum2UnderItems(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        int mouseX,
        int mouseY,
        float partialTick
    ) {}

    /** Optional Stratum 3 hook executed alongside native slot items (e.g. recipe drawer icons). */
    protected void renderStratum3ExtraItems(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        int mouseX,
        int mouseY,
        float partialTick
    ) {}

    /** Optional Stratum 4 hook executed above slot decorations and below carried floating item. */
    protected void renderStratum4OverItems(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        int mouseX,
        int mouseY,
        float partialTick
    ) {}

    /**
     * Optional Stratum 6 tooltip hook invoked before vanilla's {@code extractTooltip}. Return
     * {@code true} when a custom tooltip was emitted so vanilla slot tooltip is suppressed.
     */
    protected boolean renderCustomTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        return false;
    }

    /**
     * Optional slot-click interception hook invoked before vanilla {@code AbstractContainerScreen}
     * handles a click on a spatial slot (e.g. for Alt+Click / lock-edit-mode slot locking).
     */
    protected boolean handleCustomSlotClick(Slot slot, MouseButtonEvent event) {
        return false;
    }

    /**
     * Binds a {@link SlotWellNode} to {@code menu.slots.get(menuSlotIndex)} so its screen-space
     * bounds automatically drive spatial hit-testing, hover/quick-craft sync, and 3D item rendering.
     */
    protected final SlotWellNode bindSlot(int menuSlotIndex, SlotWellNode well) {
        return bindSlot(menuSlotIndex, well, -1);
    }

    protected final SlotWellNode bindSlot(int menuSlotIndex, SlotWellNode well, int hotbarIndex) {
        if (menuSlotIndex >= 0 && menuSlotIndex < this.menu.slots.size()) {
            boundSlots.add(new BoundSlot(this.menu.slots.get(menuSlotIndex), well, hotbarIndex));
        }
        return well;
    }

    /**
     * Registers a panel, header, or expandable drawer whose visible bounds count as inside the
     * container UI for {@link #hasClickedOutside}.
     */
    protected final <N extends UiNode<?>> N registerChromePanel(N panel) {
        if (panel != null) {
            chromePanels.add(panel);
        }
        return panel;
    }

    /** Returns an unmodifiable view of live GUI-pixel rectangles for all visible bound slots. */
    public final Map<Slot, Rect> activeSlotRectsGui() {
        return Collections.unmodifiableMap(activeSlotRectsGui);
    }

    /** Returns the live GUI-pixel rect of {@code menuSlotIndex}, or {@code null} if not visible. */
    public final @Nullable Rect spatialSlotRectGui(int menuSlotIndex) {
        if (menuSlotIndex < 0 || menuSlotIndex >= this.menu.slots.size()) {
            return null;
        }
        return activeSlotRectsGui.get(this.menu.slots.get(menuSlotIndex));
    }

    /**
     * Builds Rodel's standard 9x3 Backpack + 9x1 Quickbar architectural twin-slab inventory wing,
     * automatically binding all 36 player inventory slots and registering both panels for drop guard.
     */
    protected final PlayerInventoryWing buildStandardPlayerInventoryWing(
        int backpackStartSlotIndex,
        float slotSize,
        float slotGap,
        int ornamentMotifId
    ) {
        return buildStandardPlayerInventoryWing(backpackStartSlotIndex, slotSize, slotGap, ornamentMotifId, null, null);
    }

    /**
     * Builds Rodel's standard 9x3 Backpack + 9x1 Quickbar architectural twin-slab inventory wing
     * tinted with the workstation's dual-tone chromatic aura tokens.
     */
    protected final PlayerInventoryWing buildStandardPlayerInventoryWing(
        int backpackStartSlotIndex,
        float slotSize,
        float slotGap,
        int ornamentMotifId,
        @Nullable Function<UiTheme, Integer> auraPrimary,
        @Nullable Function<UiTheme, Integer> auraSecondary
    ) {
        String invTitle = this.playerInventoryTitle != null
            ? this.playerInventoryTitle.getString()
            : Component.translatable("container.inventory").getString();

        Label capLabel = Ui.label("0 / 27")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::muted);
        ProgressBar capBar = Ui.progressBar(0.0)
            .width(68f)
            .height(5f);

        Box bagHeader = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(
                Ui.row()
                    .alignItems(FlexAlign.CENTER)
                    .gap(6f)
                    .children(
                        Ui.icon(IconId.BACKPACK).size(13f, 13f),
                        Ui.label(invTitle)
                            .fontRole(FontRole.UI_SEMIBOLD)
                            .fontSize(12f)
                            .color(UiTheme::ink)
                    ),
                Ui.row()
                    .alignItems(FlexAlign.CENTER)
                    .gap(8f)
                    .children(capLabel, capBar)
            );

        Box bagGrid = Ui.column().gap(slotGap);
        for (int row = 0; row < 3; row++) {
            Box rowBox = Ui.row().gap(slotGap);
            for (int col = 0; col < 9; col++) {
                int slotIdx = backpackStartSlotIndex + row * 9 + col;
                SlotWellNode well = Ui.slotWell(slotIdx, SlotWellNode.Variant.STANDARD)
                    .id("slot-" + slotIdx)
                    .accentColor(auraPrimary)
                    .size(slotSize, slotSize);
                bindSlot(slotIdx, well);
                rowBox.children(well);
            }
            bagGrid.children(rowBox);
        }

        SurfacePanel backpackCard = registerChromePanel(
            Ui.panel()
                .id("inv-backpack-card")
                .localBlur(true)
                .ornament(ornamentMotifId, SurfaceOrnamentPayload.ROLE_SUPPORT)
                .ornamentColors(auraPrimary, auraSecondary)
                .column()
                .padding(14f, 10f, 14f, 12f)
                .gap(8f)
                .children(bagHeader, bagGrid)
        );

        Box hotbarRow = Ui.row().gap(slotGap);
        int hotbarStart = backpackStartSlotIndex + 27;
        for (int col = 0; col < 9; col++) {
            int slotIdx = hotbarStart + col;
            SlotWellNode well = Ui.slotWell(slotIdx, SlotWellNode.Variant.HOTBAR)
                .id("slot-" + slotIdx)
                .accentColor(auraPrimary)
                .microBadge(Integer.toString(col + 1))
                .size(slotSize, slotSize);
            bindSlot(slotIdx, well, col);
            hotbarRow.children(well);
        }

        SurfacePanel quickbarCard = registerChromePanel(
            Ui.panel()
                .id("inv-quickbar-card")
                .localBlur(true)
                .ornament(ornamentMotifId, SurfaceOrnamentPayload.ROLE_SUPPORT)
                .ornamentColors(auraPrimary, auraSecondary)
                .column()
                .padding(14f, 9f, 14f, 10f)
                .children(hotbarRow)
        );

        Box wingRoot = Ui.column()
            .id("player-inventory-wing")
            .gap(8f)
            .children(backpackCard, quickbarCard);

        PlayerInventoryWing wing = new PlayerInventoryWing(
            wingRoot,
            backpackCard,
            quickbarCard,
            backpackStartSlotIndex,
            capLabel,
            capBar
        );
        inventoryWings.add(wing);
        return wing;
    }

    /** Rebuilds the entire declarative tree (e.g. on resize or major structural toggle). */
    protected final void rebuildTree() {
        buildAndAttachTree(false);
    }

    private void buildAndAttachTree(boolean firstInit) {
        if (this.minecraft == null) {
            return;
        }
        host.bindMinecraft(this.minecraft);
        boundSlots.clear();
        chromePanels.clear();
        inventoryWings.clear();
        activeSlotRectsGui.clear();

        float logicalW = Math.max(1f, this.width / DESIGN_SCALE);
        float logicalH = Math.max(1f, this.height / DESIGN_SCALE);
        lastBuiltGuiWidth = this.width;
        lastBuiltGuiHeight = this.height;

        Box tree = compose(logicalW, logicalH);
        if (firstInit) {
            host.attachTree(tree, host.resolveTheme(this.minecraft, themeMode()), logicalW, logicalH);
        } else {
            host.setTree(tree);
        }
        onTreeBuilt(tree, firstInit);

        // Compute Frame 0 layout immediately so spatial slot rects exist before first pointer event.
        if (this.font != null) {
            host.uiRoot().layoutIfNeeded(logicalW, logicalH, new MinecraftTextMeasurer(this.font, DESIGN_SCALE));
        }
        refreshActiveSlotRectsGui();
    }

    private void refreshActiveSlotRectsGui() {
        activeSlotRectsGui.clear();
        for (BoundSlot b : boundSlots) {
            if (!b.slot.isActive() || !isNodeEffectivelyVisible(b.well)) {
                continue;
            }
            Rect logical = b.well.transformedBounds();
            if (logical.isEmpty()) {
                continue;
            }
            activeSlotRectsGui.put(
                b.slot,
                new Rect(
                    logical.x() * DESIGN_SCALE,
                    logical.y() * DESIGN_SCALE,
                    logical.width() * DESIGN_SCALE,
                    logical.height() * DESIGN_SCALE
                )
            );
        }
        RodelItemSlotRenderer.syncSlotWidgetBounds(this, activeSlotRectsGui);
    }

    private static boolean isNodeEffectivelyVisible(UiNode<?> node) {
        UiNode<?> cur = node;
        while (cur != null) {
            if (!cur.isVisible()) {
                return false;
            }
            cur = cur.parent();
        }
        return true;
    }

    @Override
    public boolean usesSpatialSlotLayout() {
        return true;
    }

    @Override
    public @Nullable Slot hitTestSpatialSlot(double mouseXGui, double mouseYGui) {
        float x = (float) mouseXGui;
        float y = (float) mouseYGui;
        for (Map.Entry<Slot, Rect> entry : activeSlotRectsGui.entrySet()) {
            Slot slot = entry.getKey();
            if (!slot.isActive()) {
                continue;
            }
            if (entry.getValue().contains(x, y)) {
                return slot;
            }
        }
        return null;
    }

    protected boolean isPointInsideChrome(double mouseXGui, double mouseYGui) {
        float lx = (float) (mouseXGui / DESIGN_SCALE);
        float ly = (float) (mouseYGui / DESIGN_SCALE);
        for (UiNode<?> panel : chromePanels) {
            if (isNodeEffectivelyVisible(panel) && panel.transformedBounds().contains(lx, ly)) {
                return true;
            }
        }
        return hitTestSpatialSlot(mouseXGui, mouseYGui) != null;
    }

    @Override
    protected void init() {
        super.init();
        buildAndAttachTree(true);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Rendered inside extractRenderState via RodelScreenHost.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (this.minecraft == null) {
            return;
        }
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        if (this.width != lastBuiltGuiWidth || this.height != lastBuiltGuiHeight) {
            rebuildTree();
        }

        if (RodelScreenHost.isHighContrast(this.minecraft)) {
            graphics.fill(0, 0, this.width, this.height, RodelThemes.HIGH_CONTRAST.surface());
        }

        applyImmersivePopTransform();
        refreshActiveSlotRectsGui();

        AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) this;
        SlotWidget prevHoveredWidget = lastHoveredSlotWidget;
        Slot nextHovered = hitTestSpatialSlot(mouseX, mouseY);
        SlotWidget nextHoveredWidget = RodelItemSlotRenderer.findSlotWidget(this, nextHovered);
        lastHoveredSlotWidget = nextHoveredWidget;
        if (prevHoveredWidget != null && prevHoveredWidget != nextHoveredWidget) {
            prevHoveredWidget.onStopHovering();
        }

        boolean quickCrafting = acc.rodelRuntime$isQuickCrafting();
        Set<SlotWidget> quickCraftSlots = acc.rodelRuntime$quickCraftSlots();
        int selectedHotbar = this.minecraft.player != null
            ? this.minecraft.player.getInventory().getSelectedSlot()
            : -1;
        for (BoundSlot b : boundSlots) {
            Slot slot = b.slot;
            SlotWellNode well = b.well;
            well.slotActive(slot.isActive());
            well.highlightable(slot.isHighlightable());
            well.hasItem(slot.hasItem());
            well.slotHovered(slot == nextHovered);
            well.quickCraftTarget(
                quickCrafting
                    && quickCraftSlots.size() > 1
                    && RodelItemSlotRenderer.containsQuickCraftSlot(quickCraftSlots, slot)
            );
            if (b.hotbarIndex >= 0) {
                well.selectedHotbar(b.hotbarIndex == selectedHotbar);
            }
        }

        for (PlayerInventoryWing wing : inventoryWings) {
            int used = 0;
            int end = Math.min(this.menu.slots.size(), wing.backpackStartSlotIndex() + 27);
            for (int i = wing.backpackStartSlotIndex(); i < end; i++) {
                if (this.menu.slots.get(i).hasItem()) {
                    used++;
                }
            }
            wing.capacityLabel().text(used + " / 27");
            wing.capacityBar().progress(used / 27.0);
        }

        onSyncFrame(partialTick);

        // Stratum 0 + 1: Full declarative Rodel chrome, SurfacePanels, SlotWellNodes, and widgets.
        host.render(
            this.minecraft,
            this.font,
            graphics,
            this.width,
            this.height,
            mouseX,
            mouseY,
            themeMode(),
            this::inspectorTelemetry,
            null
        );

        // Re-sync live slot rects immediately after layout/paint so drawer toggles have zero 1-frame lag.
        refreshActiveSlotRectsGui();

        UiTheme activeTheme = host.uiRoot().theme();
        if (activeTheme == null) {
            activeTheme = host.resolveTheme(this.minecraft, themeMode());
        }

        // Render any third-party mod widgets injected onto the screen.
        for (GuiEventListener child : this.children()) {
            if (child instanceof SlotGroup) {
                continue;
            }
            if (child instanceof Renderable renderable) {
                renderable.extractRenderState(graphics);
            }
        }

        // Strata 2, 3, 4: Empty icons + native 3D slot items + MiSans counts/durability + subclass hooks.
        graphics.nextStratum();
        RodelItemSlotRenderer.renderSpatialSlots(
            this.minecraft,
            this,
            graphics,
            activeTheme,
            activeSlotRectsGui,
            new RodelItemSlotRenderer.SlotPassHooks() {
                @Override
                public void onStratum2AfterEmptyIcons(
                    GuiGraphicsExtractor g,
                    UiTheme theme,
                    Map<Slot, Rect> slotRectsGui
                ) {
                    renderStratum2UnderItems(g, theme, mouseX, mouseY, partialTick);
                }

                @Override
                public void onStratum3AfterSlotItems(
                    GuiGraphicsExtractor g,
                    UiTheme theme,
                    Map<Slot, Rect> slotRectsGui
                ) {
                    renderStratum3ExtraItems(g, theme, mouseX, mouseY, partialTick);
                }

                @Override
                public void onStratum4AfterDecorations(
                    net.minecraft.client.Minecraft mc,
                    GuiGraphicsExtractor g,
                    UiTheme theme,
                    Map<Slot, Rect> slotRectsGui
                ) {
                    renderStratum4OverItems(g, theme, mouseX, mouseY, partialTick);
                }
            }
        );

        // Stratum 5: Carried floating ItemStack under cursor.
        RodelItemSlotRenderer.renderCarriedItem(
            this.minecraft,
            this,
            graphics,
            mouseX,
            mouseY,
            activeTheme
        );

        // Stratum 6: Custom tooltips or native slot item tooltip.
        if (!renderCustomTooltip(graphics, mouseX, mouseY) && nextHovered != null) {
            RodelItemSlotRenderer.extractSlotTooltip(this.minecraft, this, graphics, nextHovered, mouseX, mouseY);
        }
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY) {
        return !isPointInsideChrome(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (host.mouseClicked(event)) {
            return true;
        }
        if (host.capturesTextInput()) {
            host.clearFocus();
        }
        Slot clickedSlot = hitTestSpatialSlot(event.x(), event.y());
        if (clickedSlot != null) {
            RodelUiExtensions.pulseImmersiveInteraction();
        }
        if (clickedSlot != null && handleCustomSlotClick(clickedSlot, event)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void applyImmersivePopTransform() {
        UiNode<?> root = host.uiRoot().rootNode();
        if (root == null) {
            return;
        }
        ImmersiveUiFraming framing = immersiveFraming();
        if (!framing.activeProfile().isEnabledProfile()) {
            root.visual().offsetX(0f).offsetY(0f).scale(1f).clearPivot().opacity(1f);
            return;
        }
        boolean reduced = host.uiRoot().motion().isReducedMotion()
            || RodelScreenHost.isHighContrast(this.minecraft);
        Rect pivotBounds = computeChromeUnionBounds();
        if (pivotBounds.isEmpty()) {
            pivotBounds = new Rect(0f, 0f, this.width / DESIGN_SCALE, this.height / DESIGN_SCALE);
        }
        UiPopTransform pop = framing.evaluatePopTransform(pivotBounds, reduced);
        if (pop.isIdentity()) {
            root.visual().offsetX(0f).offsetY(0f).scale(1f).clearPivot().opacity(1f);
        } else {
            root.visual()
                .offsetX(pop.offsetX())
                .offsetY(pop.offsetY())
                .scale(pop.scale())
                .pivot(pop.pivotX(), pop.pivotY())
                .opacity(pop.opacity());
        }
    }

    private Rect computeChromeUnionBounds() {
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (UiNode<?> panel : chromePanels) {
            if (!isNodeEffectivelyVisible(panel) || panel.bounds().isEmpty()) {
                continue;
            }
            Rect b = panel.bounds();
            if (b.x() < minX) minX = b.x();
            if (b.y() < minY) minY = b.y();
            if (b.right() > maxX) maxX = b.right();
            if (b.bottom() > maxY) maxY = b.bottom();
        }
        if (!Float.isFinite(minX) || maxX <= minX || maxY <= minY) {
            return Rect.ZERO;
        }
        return new Rect(minX, minY, maxX - minX, maxY - minY);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (host.uiRoot().hasPressedNode()) {
            return host.mouseDragged(event);
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (host.uiRoot().hasPressedNode()) {
            return host.mouseReleased(event);
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (host.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int coreKey = InputMapper.toCoreKeyCode(event.key());
        if (coreKey == KeyCode.F9) {
            host.uiRoot().inspector().toggle();
            return true;
        }
        if (host.capturesTextInput()) {
            if (event.isEscape() && !host.isComposingText()) {
                host.clearFocus();
                return true;
            }
            host.keyPressed(event);
            return true;
        }
        return host.keyPressed(event) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (host.capturesTextInput()) {
            return host.keyReleased(event);
        }
        return host.keyReleased(event) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (host.capturesTextInput()) {
            return host.charTyped(event);
        }
        return host.charTyped(event) || super.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event) || super.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput() || super.capturesInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        host.onRemoved(this.minecraft);
        super.removed();
    }
}
