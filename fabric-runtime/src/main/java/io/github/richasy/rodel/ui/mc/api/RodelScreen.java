package io.github.richasy.rodel.ui.mc.api;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Public SDK base class for third-party Minecraft 26.3 Fabric mods adopting Rodel UI.
 * Subclasses simply implement {@link #compose(float, float)} using the pure-Java {@code Ui} DSL
 * and automatically receive RenderPearl Vulkan/OpenGL shaders, FreeType 2 + Fluent Icons,
 * Taffy Flexbox/Grid layout, SDL 3.4 input translation, theme transitions, and the F9 Inspector.
 */
public abstract class RodelScreen extends Screen implements RodelTooltipStyleMarker {
    protected final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen parent;

    protected RodelScreen(Component title) {
        this(title, null);
    }

    protected RodelScreen(Component title, @Nullable Screen parent) {
        super(title);
        this.parent = parent;
    }

    protected final @Nullable Screen parent() {
        return parent;
    }

    public final UiRoot uiRoot() {
        return host.uiRoot();
    }

    protected ThemeMode themeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    /**
     * When {@code true} (default), skips vanilla's blurred dark curtain while in a live world so
     * Rodel frosted acrylic panels float cleanly over the unobstructed 3D world.
     */
    protected boolean transparentInGameBackground() {
        return true;
    }

    protected abstract Box compose(float logicalWidth, float logicalHeight);

    protected void onTreeBuilt(Box root, boolean firstInit) {}

    protected String inspectorTelemetry() {
        return "RodelScreen · " + getClass().getSimpleName();
    }

    protected final void rebuildTree() {
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = compose(w, h);
        host.setTree(tree);
        onTreeBuilt(tree, false);
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = compose(w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, themeMode()), w, h);
        onTreeBuilt(tree, true);
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public void onClose() {
        if (minecraft != null && parent != null) {
            minecraft.gui.setScreen(parent);
            return;
        }
        super.onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (RodelScreenHost.isHighContrast(minecraft)) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level != null && transparentInGameBackground()) {
            return;
        }
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            themeMode(),
            this::inspectorTelemetry,
            (w, h) -> {
                Box tree = compose(w, h);
                onTreeBuilt(tree, false);
                return tree;
            }
        );
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event) || super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
            || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (host.capturesTextInput()) {
            if (event.isEscape() && shouldCloseOnEsc()) {
                onClose();
                return true;
            }
            return false;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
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
}
