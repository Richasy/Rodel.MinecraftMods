package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.gallery.WidgetGalleryState;
import io.github.richasy.rodel.ui.screens.gallery.WidgetGalleryView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Interactive developer &amp; SDK showcase screen presenting the complete Rodel UI v0.2
 * desktop widget library live inside Minecraft 26.3. Opened via {@code Shift+F9} from the Title Screen.
 */
public final class RodelWidgetGalleryScreen extends RodelBackdropScreen {
    private final Screen parentScreen;
    private final WidgetGalleryState state;

    public RodelWidgetGalleryScreen(Screen parent) {
        super(Component.literal("Rodel UI · Desktop Widget Gallery"), parent);
        this.parentScreen = parent;
        this.state = new WidgetGalleryState(
            RodelUiConfig.get().preferredThemeMode(),
            this::toggleTheme,
            this::onClose
        );
    }

    public WidgetGalleryState state() {
        return state;
    }

    public void setThemeMode(ThemeMode mode) {
        if (mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) {
            return;
        }
        state.themeMode().set(mode);
        RodelUiConfig.get().setThemeMode(mode);
        host.transitionTheme(host.resolveTheme(minecraft, mode));
        syncThemeButton();
    }

    public void toggleTheme() {
        setThemeMode(state.themeMode().get() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK);
    }

    private void syncThemeButton() {
        boolean dark = state.themeMode().get() == ThemeMode.DARK;
        String tip = dark ? "Switch to Light theme" : "Switch to Dark theme";
        if (uiRoot().findById("gallery-theme-toggle") instanceof EditorialButton btn) {
            EditorialHeader.syncThemeToggle(btn, dark, tip);
        }
    }

    @Override
    protected ThemeMode themeMode() {
        return state.themeMode().get();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return WidgetGalleryView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        WidgetGalleryView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(parentScreen)
        );
    }

    @Override
    public void onClose() {
        handoffFullscreenBlurReturn(parentScreen, "gallery-backdrop");
        super.onClose();
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (firstInit) {
            uiRoot().shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> {
                if (uiRoot().findById("gallery-search") instanceof TextInput search) {
                    uiRoot().focus(search);
                    search.selectAll();
                }
            });
        }
        syncThemeButton();
    }

    @Override
    protected String inspectorTelemetry() {
        return "RodelWidgetGalleryScreen · Section: " + state.activeSection().get()
            + " · Theme: " + state.themeMode().get();
    }
}
