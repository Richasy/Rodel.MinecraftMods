package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.UiPopTransform;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Retained declarative view graph for Rodel's open-air Spatial Field Studio container screens.
 *
 * <p>Combines a zero-layout-churn {@link ContainerCanvasNode} with an embedded native Rodel
 * {@link TextInput} search field positioned inside the pluggable Left Wing Side Catalog toolbar.
 */
public final class ContainerScreenView {
    private final Box root;
    private final VeilCanvasNode veilNode;
    private final Box studioLayer;
    private final ContainerCanvasNode canvasNode;
    private final TextInput catalogSearchInput;
    private final TextInput stationTextInput;

    private ContainerChromeState state = ContainerChromeState.EMPTY;
    private ContainerStrings strings = ContainerStrings.ENGLISH_DEFAULT;
    private ContainerStationStrings stationStrings = ContainerStationStrings.ENGLISH_DEFAULT;
    private @Nullable Runnable onToggleCatalog;
    private @Nullable Runnable onToggleCatalogFilter;
    private @Nullable Runnable onCatalogPrevPage;
    private @Nullable Runnable onCatalogNextPage;
    private @Nullable Consumer<String> onCatalogSearchChanged;
    private @Nullable Consumer<String> onStationTextChanged;
    private @Nullable StationClickHandler onStationClick;
    private @Nullable StationHoverTooltipProvider onStationHoverTooltip;
    private @Nullable StationHoverChecker onStationHoverInteractive;
    private boolean syncingSearchText;
    private boolean syncingStationText;

    private Rect lastSearchRect = Rect.ZERO;
    private boolean lastSearchVisible;
    private Rect lastStationInputRect = Rect.ZERO;
    private boolean lastStationInputVisible;
    private int lastStationInputMaxLen = 50;
    private UiPopTransform popTransform = UiPopTransform.IDENTITY;
    private float veilAlphaScale = 1f;

    @FunctionalInterface
    public interface StationClickHandler {
        boolean onClick(float logicalX, float logicalY, int coreButton);
    }

    @FunctionalInterface
    public interface StationHoverTooltipProvider {
        @Nullable String tooltipAt(float logicalX, float logicalY);
    }

    @FunctionalInterface
    public interface StationHoverChecker {
        boolean isInteractiveAt(float logicalX, float logicalY);
    }

    public ContainerScreenView() {
        this.root = Ui.box().id("container-root").fillSize();
        this.veilNode = new VeilCanvasNode().id("container-veil");
        this.studioLayer = Ui.box().id("container-studio-layer").absolute().left(0f).top(0f).fillSize();
        this.canvasNode = new ContainerCanvasNode().id("container-canvas");

        this.catalogSearchInput = TextInput.searchBox()
            .id("container-catalog-search")
            .fontSize(12.5f)
            .frosted(false)
            .chromeless(true)
            .absolute()
            .left(0f)
            .top(0f)
            .width(240f)
            .height(34f)
            .visible(false)
            .onChange(value -> {
                if (!syncingSearchText && onCatalogSearchChanged != null) {
                    onCatalogSearchChanged.accept(value);
                }
            });

        this.stationTextInput = Ui.textInput()
            .id("container-station-input")
            .fontSize(13f)
            .frosted(false)
            .chromeless(true)
            .clearable(false)
            .clearOnEscape(false)
            .absolute()
            .left(0f)
            .top(0f)
            .width(240f)
            .height(34f)
            .visible(false)
            .onChange(value -> {
                if (!syncingStationText && onStationTextChanged != null) {
                    onStationTextChanged.accept(value);
                }
            });

        this.studioLayer.children(canvasNode, catalogSearchInput, stationTextInput);
        this.root.children(veilNode, studioLayer);
    }

    public Box root() {
        return root;
    }

    /**
     * Applies a compositor-only 2D pop-in transform (slide, uniform scale around pivot, opacity)
     * onto the container studio layer without triggering Taffy layout recomputation, while keeping
     * the full-viewport atmospheric veil locked to the screen edges.
     */
    public void setPopTransform(@Nullable UiPopTransform transform, float nextVeilAlphaScale) {
        UiPopTransform resolved = transform != null ? transform : UiPopTransform.IDENTITY;
        float clampedVeil = Math.max(0f, Math.min(1f, nextVeilAlphaScale));
        boolean changed = !resolved.equals(this.popTransform) || Math.abs(clampedVeil - this.veilAlphaScale) > 0.002f;
        this.popTransform = resolved;
        this.veilAlphaScale = clampedVeil;
        if (resolved.isIdentity()) {
            studioLayer.visual()
                .offsetX(0f)
                .offsetY(0f)
                .scale(1f)
                .clearPivot()
                .opacity(1f);
        } else {
            studioLayer.visual()
                .offsetX(resolved.offsetX())
                .offsetY(resolved.offsetY())
                .scale(resolved.scale())
                .pivot(resolved.pivotX(), resolved.pivotY())
                .opacity(resolved.opacity());
        }
        if (changed) {
            veilNode.invalidateVisual();
            canvasNode.invalidateVisual();
        }
    }

    public UiPopTransform popTransform() {
        return popTransform;
    }

    public ContainerChromeState state() {
        return state;
    }

    public TextInput catalogSearchInput() {
        return catalogSearchInput;
    }

    public TextInput stationTextInput() {
        return stationTextInput;
    }

    public @Nullable TextInput activeTextInput() {
        if (stationTextInput.isVisible() && stationTextInput.isFocused()) {
            return stationTextInput;
        }
        if (catalogSearchInput.isVisible() && catalogSearchInput.isFocused()) {
            return catalogSearchInput;
        }
        return null;
    }

    public void setCallbacks(
        @Nullable Runnable onToggleCatalog,
        @Nullable Runnable onToggleCatalogFilter,
        @Nullable Runnable onCatalogPrevPage,
        @Nullable Runnable onCatalogNextPage,
        @Nullable Consumer<String> onCatalogSearchChanged
    ) {
        this.onToggleCatalog = onToggleCatalog;
        this.onToggleCatalogFilter = onToggleCatalogFilter;
        this.onCatalogPrevPage = onCatalogPrevPage;
        this.onCatalogNextPage = onCatalogNextPage;
        this.onCatalogSearchChanged = onCatalogSearchChanged;
    }

    public void setStationCallbacks(
        @Nullable Consumer<String> onStationTextChanged,
        @Nullable StationClickHandler onStationClick,
        @Nullable StationHoverTooltipProvider onStationHoverTooltip,
        @Nullable StationHoverChecker onStationHoverInteractive
    ) {
        this.onStationTextChanged = onStationTextChanged;
        this.onStationClick = onStationClick;
        this.onStationHoverTooltip = onStationHoverTooltip;
        this.onStationHoverInteractive = onStationHoverInteractive;
    }

    /**
     * Updates the retained view from a live spatial container snapshot without triggering Taffy
     * layout recomputation unless Side Catalog search visibility or coordinates changed.
     */
    public void update(ContainerChromeState nextState, ContainerStrings nextStrings) {
        update(nextState, nextStrings, ContainerStationStrings.ENGLISH_DEFAULT);
    }

    public void update(
        ContainerChromeState nextState,
        ContainerStrings nextStrings,
        @Nullable ContainerStationStrings nextStationStrings
    ) {
        ContainerChromeState resolvedState = Objects.requireNonNull(nextState, "nextState");
        ContainerStrings resolvedStrings = nextStrings != null ? nextStrings : ContainerStrings.ENGLISH_DEFAULT;
        ContainerStationStrings resolvedStationStrings = nextStationStrings != null
            ? nextStationStrings
            : ContainerStationStrings.ENGLISH_DEFAULT;

        boolean visualChanged = !resolvedState.equals(this.state)
            || !resolvedStrings.equals(this.strings)
            || !resolvedStationStrings.equals(this.stationStrings);
        this.state = resolvedState;
        this.strings = resolvedStrings;
        this.stationStrings = resolvedStationStrings;

        SideCatalogState cat = resolvedState.catalog();
        SpatialContainerLayout layout = resolvedState.layout();
        boolean showSearch = cat.visible() && !layout.catalogSearchRect().isEmpty();
        Rect targetSearchRect = Rect.ZERO;
        if (showSearch) {
            Rect base = layout.catalogSearchRect();
            if (!cat.supportsFilterToggle() && !layout.catalogFilterRect().isEmpty()) {
                targetSearchRect = new Rect(
                    base.x(),
                    base.y(),
                    Math.max(base.width(), layout.catalogFilterRect().right() - base.x()),
                    base.height()
                );
            } else {
                targetSearchRect = base;
            }
        }

        if (showSearch != lastSearchVisible || (showSearch && !rectsClose(lastSearchRect, targetSearchRect))) {
            lastSearchVisible = showSearch;
            lastSearchRect = targetSearchRect;
            catalogSearchInput.visible(showSearch);
            if (showSearch) {
                catalogSearchInput
                    .left(targetSearchRect.x())
                    .top(targetSearchRect.y())
                    .width(targetSearchRect.width())
                    .height(targetSearchRect.height());
            }
        }

        if (showSearch) {
            String placeholder = !cat.searchPlaceholder().isBlank()
                ? cat.searchPlaceholder()
                : resolvedStrings.recipeSearchPlaceholder();
            if (!placeholder.equals(catalogSearchInput.placeholder())) {
                catalogSearchInput.placeholder(placeholder);
            }
            if (!catalogSearchInput.isFocused() && !cat.searchQuery().equals(catalogSearchInput.text())) {
                syncingSearchText = true;
                try {
                    catalogSearchInput.text(cat.searchQuery());
                } finally {
                    syncingSearchText = false;
                }
            }
        }

        ContainerStationState st = resolvedState.station();
        Rect stationInputRect = st.showTextInput() ? st.geometry().primaryWidgetRect() : Rect.ZERO;
        boolean showStationInput = st.showTextInput() && !stationInputRect.isEmpty();
        float rightPad = (st.model() instanceof ContainerStationModel.Creative) ? 32f : 8f;
        Rect innerStationRect = showStationInput
            ? new Rect(
                stationInputRect.x() + 8f,
                stationInputRect.y() + 1f,
                Math.max(20f, stationInputRect.width() - 8f - rightPad),
                Math.max(18f, stationInputRect.height() - 2f)
            )
            : Rect.ZERO;
        if (showStationInput != lastStationInputVisible
            || (showStationInput && !rectsClose(lastStationInputRect, innerStationRect))
        ) {
            lastStationInputVisible = showStationInput;
            lastStationInputRect = innerStationRect;
            stationTextInput.visible(showStationInput);
            if (showStationInput) {
                stationTextInput
                    .left(innerStationRect.x())
                    .top(innerStationRect.y())
                    .width(innerStationRect.width())
                    .height(innerStationRect.height());
            }
        }
        if (showStationInput) {
            if (st.textInputMaxLength() != lastStationInputMaxLen) {
                lastStationInputMaxLen = st.textInputMaxLength();
                stationTextInput.maxLength(st.textInputMaxLength());
            }
            if (stationTextInput.isEnabled() != st.textInputEnabled()) {
                stationTextInput.enabled(st.textInputEnabled());
            }
            if (!st.textInputPlaceholder().equals(stationTextInput.placeholder())) {
                stationTextInput.placeholder(st.textInputPlaceholder());
            }
            if (!stationTextInput.isFocused() && !st.textInputValue().equals(stationTextInput.text())) {
                syncingStationText = true;
                try {
                    stationTextInput.text(st.textInputValue());
                } finally {
                    syncingStationText = false;
                }
            }
        }

        if (visualChanged) {
            veilNode.invalidateVisual();
            canvasNode.invalidateVisual();
        }
    }

    /**
     * Routes left-clicks on Rodel's spatial chrome controls (Header Catalog Toggle, Left Wing
     * Loadout/Catalog mode tabs, Catalog close button, filter pill, and pagination).
     */
    public boolean handleChromeClick(float logicalX, float logicalY, int coreButton) {
        if (onStationClick != null && onStationClick.onClick(logicalX, logicalY, coreButton)) {
            return true;
        }
        if (coreButton != 0) {
            return false;
        }
        SpatialContainerLayout layout = state.layout();
        SideCatalogState cat = state.catalog();

        if (state.hasCatalogToggle() && layout.headerCatalogToggleRect().contains(logicalX, logicalY)) {
            if (onToggleCatalog != null) {
                onToggleCatalog.run();
            }
            return true;
        }

        if (state.kind() == ContainerKind.SURVIVAL_INVENTORY && layout.showLeftWing()) {
            if (layout.leftModeEquipTabRect().contains(logicalX, logicalY)) {
                if (state.catalogOpen() && onToggleCatalog != null) {
                    onToggleCatalog.run();
                }
                return true;
            }
            if (state.hasCatalogToggle() && layout.leftModeCatalogTabRect().contains(logicalX, logicalY)) {
                if (!state.catalogOpen() && onToggleCatalog != null) {
                    onToggleCatalog.run();
                }
                return true;
            }
        } else if (cat.visible() && layout.leftCloseCatalogRect().contains(logicalX, logicalY)) {
            if (onToggleCatalog != null) {
                onToggleCatalog.run();
            }
            return true;
        }

        if (cat.visible()) {
            if (cat.overlay() != null) {
                return false;
            }
            if (cat.supportsFilterToggle() && layout.catalogFilterRect().contains(logicalX, logicalY)) {
                if (onToggleCatalogFilter != null) {
                    onToggleCatalogFilter.run();
                }
                return true;
            }
            if (cat.hasPrevPage() && layout.catalogPrevRect().contains(logicalX, logicalY)) {
                if (onCatalogPrevPage != null) {
                    onCatalogPrevPage.run();
                }
                return true;
            }
            if (cat.hasNextPage() && layout.catalogNextRect().contains(logicalX, logicalY)) {
                if (onCatalogNextPage != null) {
                    onCatalogNextPage.run();
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether the given logical coordinate falls inside any visible Rodel spatial studio
     * surface so clicks on chrome or inter-module channels never drop carried items accidentally.
     */
    public boolean containsAnyChrome(float logicalX, float logicalY) {
        SpatialContainerLayout layout = state.layout();
        if (layout.studioBounds().contains(logicalX, logicalY)) {
            return true;
        }
        SideCatalogState cat = state.catalog();
        if (cat.visible() && cat.overlay() != null) {
            Rect raw = cat.overlay().boundsGui();
            Rect popRect = new Rect(
                raw.x() * ContainerChromePainter.LOGICAL_PER_GUI - 4f,
                raw.y() * ContainerChromePainter.LOGICAL_PER_GUI - 4f,
                raw.width() * ContainerChromePainter.LOGICAL_PER_GUI + 8f,
                raw.height() * ContainerChromePainter.LOGICAL_PER_GUI + 8f
            );
            if (popRect.contains(logicalX, logicalY)) {
                return true;
            }
        }
        return false;
    }

    public @Nullable String hoverChromeTooltip(float logicalX, float logicalY) {
        if (onStationHoverTooltip != null) {
            String tip = onStationHoverTooltip.tooltipAt(logicalX, logicalY);
            if (tip != null && !tip.isBlank()) {
                return tip;
            }
        }
        SpatialContainerLayout layout = state.layout();
        SideCatalogState cat = state.catalog();
        if (state.hasCatalogToggle() && layout.headerCatalogToggleRect().contains(logicalX, logicalY)) {
            return strings.recipeBookToggleTooltip();
        }
        if (cat.visible() && cat.overlay() == null) {
            if (cat.supportsFilterToggle() && layout.catalogFilterRect().contains(logicalX, logicalY)) {
                return !cat.filterTooltip().isBlank()
                    ? cat.filterTooltip()
                    : (cat.filterActive() ? strings.recipeFilterCraftableTooltip() : strings.recipeFilterAllTooltip());
            }
            if (cat.hasPrevPage() && layout.catalogPrevRect().contains(logicalX, logicalY)) {
                return strings.previousPageTooltip();
            }
            if (cat.hasNextPage() && layout.catalogNextRect().contains(logicalX, logicalY)) {
                return strings.nextPageTooltip();
            }
        }
        return null;
    }

    private boolean isHoveringInteractiveChrome(float logicalX, float logicalY) {
        if (onStationHoverInteractive != null && onStationHoverInteractive.isInteractiveAt(logicalX, logicalY)) {
            return true;
        }
        SpatialContainerLayout layout = state.layout();
        SideCatalogState cat = state.catalog();
        if (state.hasCatalogToggle() && layout.headerCatalogToggleRect().contains(logicalX, logicalY)) {
            return true;
        }
        if (state.kind() == ContainerKind.SURVIVAL_INVENTORY && layout.showLeftWing()) {
            if (layout.leftModeEquipTabRect().contains(logicalX, logicalY)
                || (state.hasCatalogToggle() && layout.leftModeCatalogTabRect().contains(logicalX, logicalY))
            ) {
                return true;
            }
        } else if (cat.visible() && layout.leftCloseCatalogRect().contains(logicalX, logicalY)) {
            return true;
        }
        if (cat.visible() && cat.overlay() == null) {
            if (cat.supportsFilterToggle() && layout.catalogFilterRect().contains(logicalX, logicalY)) {
                return true;
            }
            if (cat.hasPrevPage() && layout.catalogPrevRect().contains(logicalX, logicalY)) {
                return true;
            }
            if (cat.hasNextPage() && layout.catalogNextRect().contains(logicalX, logicalY)) {
                return true;
            }
        }
        return false;
    }

    private static boolean rectsClose(Rect a, Rect b) {
        return Math.abs(a.x() - b.x()) < 0.25f
            && Math.abs(a.y() - b.y()) < 0.25f
            && Math.abs(a.width() - b.width()) < 0.25f
            && Math.abs(a.height() - b.height()) < 0.25f;
    }

    private final class VeilCanvasNode extends UiNode<VeilCanvasNode> {
        VeilCanvasNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void invalidateVisual() {
            markVisualDirty();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            ContainerChromePainter.paintWorldFocusVeil(
                canvas,
                ctx.theme(),
                bounds(),
                state.layout().framingMode(),
                veilAlphaScale
            );
        }
    }

    private final class ContainerCanvasNode extends UiNode<ContainerCanvasNode> {
        ContainerCanvasNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void invalidateVisual() {
            markVisualDirty();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            SpatialContainerLayout layout = state.layout();
            SideCatalogState cat = state.catalog();
            float px = state.pointerLogicalX();
            float py = state.pointerLogicalY();
            if (isHoveringInteractiveChrome(px, py)) {
                ctx.requestCursor(CursorShape.POINTER);
            }
            boolean reducedMotion = root() != null && root().motion().isReducedMotion();
            boolean overlayOpen = cat.visible() && cat.overlay() != null;

            boolean headerToggleHov = !overlayOpen
                && state.hasCatalogToggle()
                && layout.headerCatalogToggleRect().contains(px, py);
            ContainerChromePainter.paintEditorialHeader(canvas, ctx, state, strings, headerToggleHov, reducedMotion);

            if (layout.showLeftWing()) {
                boolean equipHov = !overlayOpen && layout.leftModeEquipTabRect().contains(px, py);
                boolean catalogHov = !overlayOpen && layout.leftModeCatalogTabRect().contains(px, py);
                if (cat.visible()) {
                    boolean closeHov = !overlayOpen && layout.leftCloseCatalogRect().contains(px, py);
                    boolean filterHov = !overlayOpen && layout.catalogFilterRect().contains(px, py);
                    boolean prevHov = !overlayOpen && layout.catalogPrevRect().contains(px, py);
                    boolean nextHov = !overlayOpen && layout.catalogNextRect().contains(px, py);
                    ContainerChromePainter.paintCatalogAtelierWing(
                        canvas,
                        ctx,
                        state,
                        strings,
                        equipHov,
                        catalogHov,
                        closeHov,
                        filterHov,
                        prevHov,
                        nextHov,
                        reducedMotion,
                        catalogSearchInput.isFocused()
                    );
                } else if (!state.station().isActive()) {
                    ContainerChromePainter.paintCharacterStudioWing(
                        canvas,
                        ctx,
                        state,
                        strings,
                        equipHov,
                        catalogHov,
                        reducedMotion
                    );
                }
            }

            if (state.station().isActive()) {
                ContainerStationPainter.paintStationModules(
                    canvas,
                    ctx,
                    state,
                    strings,
                    stationStrings,
                    stationTextInput.isFocused(),
                    reducedMotion
                );
            } else if (layout.showRightWing()) {
                ContainerChromePainter.paintRightWingModules(canvas, ctx, state, strings);
            }

            for (ContainerSlotModel slot : state.slots()) {
                ContainerChromePainter.paintSlotWell(canvas, ctx, state.kind(), slot, layout.scale(), px, py, reducedMotion);
            }
        }
    }
}
