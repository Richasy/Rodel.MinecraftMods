package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.ImmersiveScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.screens.container.ContainerKind;
import io.github.richasy.rodel.ui.screens.container.StationLayoutGeometry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link BlastFurnaceScreen}.
 */
public final class RodelBlastFurnaceScreen extends BlastFurnaceScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private final RodelSmeltingSupport<BlastFurnaceMenu> support;

    public RodelBlastFurnaceScreen(BlastFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.support = new RodelSmeltingSupport<>(this, ContainerKind.BLAST_FURNACE, this::onRecipeBookButtonClick);
    }

    public static RodelBlastFurnaceScreen fromVanilla(BlastFurnaceScreen vanilla, Inventory inventory) {
        return new RodelBlastFurnaceScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
    }

    public RodelContainerHost containerHost() {
        return support.containerHost();
    }

    public StationLayoutGeometry activeGeometry() {
        return support.activeGeometry();
    }

    public @Nullable ContainerCatalogProvider catalogProvider() {
        return support.catalogProvider();
    }

    public @Nullable Rect spatialSlotRectGui(int slotIndex) {
        return support.spatialSlotRectGui(slotIndex);
    }

    @Override
    public boolean usesSpatialSlotLayout() {
        return true;
    }

    @Override
    public ImmersiveSceneProfile immersiveSceneProfile() {
        return ImmersiveSceneProfile.WORKSTATION;
    }

    @Override
    public @Nullable Slot hitTestSpatialSlot(double mouseXGui, double mouseYGui) {
        return support.hitTestSpatialSlot(mouseXGui, mouseYGui);
    }

    @Override
    public void init() {
        super.init();
        support.onInit(this.minecraft);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered inside extractRenderState via RodelContainerHost.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Slot previousHovered = this.hoveredSlot;
        this.hoveredSlot = this.getHoveredSlot(mouseX, mouseY);
        if (previousHovered != null && previousHovered != this.hoveredSlot) {
            this.onStopHovering(previousHovered);
        }
        support.render(this.minecraft, graphics, mouseX, mouseY, partialTick, () -> {
            if (this.hoveredSlot != null) {
                this.extractTooltip(graphics, mouseX, mouseY);
            }
        });
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return support.mouseClicked(this.minecraft, event, doubleClick) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return support.mouseScrolled(this.minecraft, mouseX, mouseY, scrollX, scrollY)
            || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return support.mouseDragged(event) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return support.mouseReleased(event) || super.mouseReleased(event);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int leftPos, int topPos) {
        if (support.containsAnyChrome(mouseX, mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, leftPos, topPos);
    }

    @Override
    public boolean isInputCaptured() {
        return support.capturesTextInput() || super.isInputCaptured();
    }

    @Override
    public void clearFocus() {
        support.clearFocus();
        super.clearFocus();
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return support.preeditUpdated(event) || super.preeditUpdated(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return support.charTyped(event) || super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return support.keyPressed(this.minecraft, event) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return support.keyReleased(event) || super.keyReleased(event);
    }

    @Override
    public void removed() {
        support.onRemoved(this.minecraft);
        super.removed();
    }
}
