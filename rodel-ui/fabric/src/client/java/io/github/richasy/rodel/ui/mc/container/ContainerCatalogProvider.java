package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Pluggable client-side catalog provider SPI docked into Rodel's Spatial Field Studio Left Wing.
 *
 * <p>Decouples all Rodel container screens ({@link RodelInventoryScreen},
 * {@link RodelCraftingScreen}, and future workstations) from Minecraft's vanilla
 * {@code RecipeBookComponent}. A future Rodel JEI-style item/recipe guide can replace the vanilla
 * Recipe Book across every container simply by registering a higher-priority {@link Factory} in
 * {@link ContainerCatalogRegistry}.
 */
public interface ContainerCatalogProvider {
    /**
     * Unique provider identifier (e.g. {@code "vanilla_recipe_book"} or {@code "rodel_jei"}).
     */
    String id();

    /**
     * Called when the provider is bound to a newly initialized container screen.
     */
    default void onAttached() {}

    /**
     * Called when the owning container screen closes or is replaced.
     */
    default void onDetached() {}

    boolean isVisible();

    void setVisible(boolean visible);

    default void toggleVisible() {
        setVisible(!isVisible());
    }

    /**
     * Number of visible top horizontal category tabs exposed by this provider (1..6).
     */
    int visibleTabCount();

    /**
     * Returns {@code true} when a floating sub-popover (variant picker or recipe preview) is open
     * above the container so underlying slot hover and clicks are suppressed.
     */
    boolean hasOpenOverlay();

    /**
     * Projects the provider's live state into the pure-Java {@link SideCatalogState} for the
     * current frame.
     */
    SideCatalogState captureState(
        Minecraft mc,
        SpatialContainerLayout layout,
        ContainerStrings strings,
        double mouseXGui,
        double mouseYGui,
        float partialTick
    );

    /**
     * Renders Stratum 3 native 3D icons inside the catalog's top category tabs and 5x4 grid tiles.
     */
    void renderCatalogItems(GuiGraphicsExtractor graphics, SpatialContainerLayout layout);

    /**
     * Emits optional Stratum 2 ghost-slot backdrop washes inside active spatial slots.
     */
    default void renderGhostTints(
        GuiGraphicsExtractor graphics,
        Map<Slot, Rect> slotRectsGui,
        UiTheme theme
    ) {}

    /**
     * Renders optional Stratum 3 ghost preview items centered inside active spatial slots.
     */
    default void renderGhostItems(
        GuiGraphicsExtractor graphics,
        Map<Slot, Rect> slotRectsGui
    ) {}

    /**
     * Renders optional Stratum 4 translucent ghost veils and stack counts over ghost items.
     */
    default void renderGhostVeils(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        Map<Slot, Rect> slotRectsGui,
        UiTheme theme
    ) {}

    /**
     * Renders an active Stratum 4 floating popover (multi-variant selector or recipe preview).
     */
    default void renderOverlay(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        SideCatalogState.@Nullable CatalogOverlayState overlayState
    ) {}

    /**
     * Renders Stratum 6 hover tooltips for catalog entries, category tabs, or ghost slots.
     */
    void renderTooltips(
        GuiGraphicsExtractor graphics,
        int mouseXGui,
        int mouseYGui,
        @Nullable Slot hoveredSlot
    );

    /**
     * Handles clicks landing on the catalog tabs, item grid, or floating popover.
     */
    boolean handleMouseClicked(
        Minecraft mc,
        SpatialContainerLayout layout,
        MouseButtonEvent event,
        boolean doubleClick
    );

    /**
     * Optional scroll-wheel handler (e.g. paging through JEI catalog pages).
     */
    default boolean handleMouseScrolled(
        Minecraft mc,
        SpatialContainerLayout layout,
        double mouseXGui,
        double mouseYGui,
        double scrollX,
        double scrollY
    ) {
        return false;
    }

    /**
     * Optional keyboard shortcut hook (e.g. future JEI {@code R} recipes, {@code U} uses,
     * {@code A} bookmark on {@code hoveredSlot}).
     */
    default boolean handleKeyPressed(Minecraft mc, KeyEvent event, @Nullable Slot hoveredSlot) {
        return false;
    }

    void onSearchChanged(String query);

    void onToggleFilter();

    void onStepPage(int delta);

    /**
     * Factory producing a {@link ContainerCatalogProvider} for a given container screen. Higher
     * {@link #priority()} factories win automatically when multiple providers support the same
     * screen.
     */
    interface Factory {
        String id();

        /**
         * Selection priority. Vanilla Recipe Book uses {@code 0}; custom JEI-style replacements
         * should register a positive priority (e.g. {@code 100}).
         */
        int priority();

        @Nullable ContainerCatalogProvider create(AbstractContainerScreen<?> screen);
    }
}
