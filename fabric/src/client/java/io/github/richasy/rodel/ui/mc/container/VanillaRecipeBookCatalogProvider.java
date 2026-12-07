package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Default {@link ContainerCatalogProvider} adapter backed by Minecraft 26.3's vanilla
 * {@link RecipeBookComponent} (priority {@code 0}), cleanly replaceable by a future higher-priority
 * Rodel JEI provider.
 */
public final class VanillaRecipeBookCatalogProvider implements ContainerCatalogProvider {
    public static final String PROVIDER_ID = "vanilla_recipe_book";

    public static final Factory FACTORY = new Factory() {
        @Override
        public String id() {
            return PROVIDER_ID;
        }

        @Override
        public int priority() {
            return 0;
        }

        @Override
        public @Nullable ContainerCatalogProvider create(AbstractContainerScreen<?> screen) {
            if (screen instanceof AbstractRecipeBookScreen<?> rbScreen && rbScreen.recipeBookComponent != null) {
                return new VanillaRecipeBookCatalogProvider(rbScreen.recipeBookComponent);
            }
            return null;
        }
    };

    private final RecipeBookComponent<?> component;

    public VanillaRecipeBookCatalogProvider(RecipeBookComponent<?> component) {
        this.component = component;
    }

    @Override
    public String id() {
        return PROVIDER_ID;
    }

    @Override
    public void onAttached() {
        RodelRecipeBookBridge.parkVanillaControls(component);
    }

    @Override
    public boolean isVisible() {
        return component.isVisible();
    }

    @Override
    public void setVisible(boolean visible) {
        component.setVisible(visible);
        RodelRecipeBookBridge.parkVanillaControls(component);
    }

    @Override
    public void toggleVisible() {
        component.toggleVisibility();
        RodelRecipeBookBridge.parkVanillaControls(component);
    }

    @Override
    public int visibleTabCount() {
        return RodelRecipeBookBridge.visibleTabCount(component);
    }

    @Override
    public boolean hasOpenOverlay() {
        return component.isVisible()
            && component.recipeBookPage.overlay != null
            && component.recipeBookPage.overlay.isVisible();
    }

    @Override
    public SideCatalogState captureState(
        Minecraft mc,
        SpatialContainerLayout layout,
        ContainerStrings strings,
        double mouseXGui,
        double mouseYGui,
        float partialTick
    ) {
        return RodelRecipeBookBridge.captureState(mc, component, layout, strings, mouseXGui, mouseYGui, partialTick);
    }

    @Override
    public void renderCatalogItems(GuiGraphicsExtractor graphics, SpatialContainerLayout layout) {
        RodelRecipeBookBridge.renderRecipeBookItems(graphics, component, layout);
    }

    @Override
    public void renderGhostTints(GuiGraphicsExtractor graphics, Map<Slot, Rect> slotRectsGui, UiTheme theme) {
        RodelRecipeBookBridge.renderSpatialGhostTints(graphics, component, slotRectsGui, theme);
    }

    @Override
    public void renderGhostItems(GuiGraphicsExtractor graphics, Map<Slot, Rect> slotRectsGui) {
        RodelRecipeBookBridge.renderSpatialGhostItems(graphics, component, slotRectsGui);
    }

    @Override
    public void renderGhostVeils(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        Map<Slot, Rect> slotRectsGui,
        UiTheme theme
    ) {
        RodelRecipeBookBridge.renderSpatialGhostVeils(mc, graphics, component, slotRectsGui, theme);
    }

    @Override
    public void renderOverlay(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        SideCatalogState.@Nullable CatalogOverlayState overlayState
    ) {
        RodelRecipeBookBridge.renderMultiVariantOverlay(mc, graphics, theme, component, overlayState);
    }

    @Override
    public void renderTooltips(
        GuiGraphicsExtractor graphics,
        int mouseXGui,
        int mouseYGui,
        @Nullable Slot hoveredSlot
    ) {
        RodelRecipeBookBridge.renderTooltips(graphics, component, mouseXGui, mouseYGui, hoveredSlot);
    }

    @Override
    public boolean handleMouseClicked(
        Minecraft mc,
        SpatialContainerLayout layout,
        MouseButtonEvent event,
        boolean doubleClick
    ) {
        return RodelRecipeBookBridge.handleMouseClicked(mc, component, layout, event, doubleClick);
    }

    @Override
    public boolean handleMouseScrolled(
        Minecraft mc,
        SpatialContainerLayout layout,
        double mouseXGui,
        double mouseYGui,
        double scrollX,
        double scrollY
    ) {
        if (!component.isVisible() || hasOpenOverlay()) {
            return false;
        }
        Rect wingGui = SpatialContainerLayout.toGuiRect(layout.leftWingRect());
        if (!wingGui.isEmpty() && wingGui.contains((float) mouseXGui, (float) mouseYGui) && Math.abs(scrollY) > 0.01) {
            RodelRecipeBookBridge.stepPage(component, scrollY > 0 ? -1 : 1);
            return true;
        }
        return false;
    }

    @Override
    public void onSearchChanged(String query) {
        RodelRecipeBookBridge.syncSearchQuery(component, query);
    }

    @Override
    public void onToggleFilter() {
        RodelRecipeBookBridge.toggleFiltering(component);
    }

    @Override
    public void onStepPage(int delta) {
        RodelRecipeBookBridge.stepPage(component, delta);
    }
}
