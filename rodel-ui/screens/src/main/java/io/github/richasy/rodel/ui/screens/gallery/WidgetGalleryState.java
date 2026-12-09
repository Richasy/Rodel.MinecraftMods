package io.github.richasy.rodel.ui.screens.gallery;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

/**
 * Pure-Java presentation state for the Desktop Widget Gallery screen.
 * Intentionally decoupled from layout and widget nodes.
 */
public final class WidgetGalleryState {
    public enum Section {
        ALL,
        INPUTS,
        SELECTION,
        FEEDBACK,
        OVERLAYS
    }

    private final Signal<Section> activeSection = new Signal<>(Section.ALL);
    private final Signal<String> filterQuery = new Signal<>("");
    private final Signal<ThemeMode> themeMode;
    private final Signal<String> profileName = new Signal<>("Survival Realm");
    private final Signal<String> graphicsQuality = new Signal<>("fancy");
    private final Signal<String> selectedLanguage = new Signal<>("en_us");
    private final Signal<Double> renderDistance = new Signal<>(16.0);
    private final Signal<Double> masterVolume = new Signal<>(0.82);
    private final Signal<Boolean> vsyncEnabled = new Signal<>(true);
    private final Signal<Boolean> rawMouseInput = new Signal<>(true);
    private final Signal<Boolean> indeterminateDemo = new Signal<>(true);
    private final Signal<String> sprintKeybind = new Signal<>("L-Ctrl");
    private final Signal<String> activeTab = new Signal<>("overview");
    private final Signal<Double> progressValue = new Signal<>(0.68);
    private final Signal<Boolean> infoBarVisible = new Signal<>(true);
    private final Signal<Integer> modalConfirmedCount = new Signal<>(0);
    private final Signal<Integer> flyoutActionCount = new Signal<>(0);

    private final @Nullable Runnable onToggleTheme;
    private final @Nullable Runnable onBack;

    public WidgetGalleryState(
        ThemeMode initialTheme,
        @Nullable Runnable onToggleTheme,
        @Nullable Runnable onBack
    ) {
        this.themeMode = new Signal<>(initialTheme != null ? initialTheme : ThemeMode.DARK);
        this.onToggleTheme = onToggleTheme;
        this.onBack = onBack;
    }

    public Signal<Section> activeSection() {
        return activeSection;
    }

    public Signal<String> filterQuery() {
        return filterQuery;
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public Signal<String> profileName() {
        return profileName;
    }

    public Signal<String> graphicsQuality() {
        return graphicsQuality;
    }

    public Signal<String> selectedLanguage() {
        return selectedLanguage;
    }

    public Signal<Double> renderDistance() {
        return renderDistance;
    }

    public Signal<Double> masterVolume() {
        return masterVolume;
    }

    public Signal<Boolean> vsyncEnabled() {
        return vsyncEnabled;
    }

    public Signal<Boolean> rawMouseInput() {
        return rawMouseInput;
    }

    public Signal<Boolean> indeterminateDemo() {
        return indeterminateDemo;
    }

    public Signal<String> sprintKeybind() {
        return sprintKeybind;
    }

    public Signal<String> activeTab() {
        return activeTab;
    }

    public Signal<Double> progressValue() {
        return progressValue;
    }

    public Signal<Boolean> infoBarVisible() {
        return infoBarVisible;
    }

    public Signal<Integer> modalConfirmedCount() {
        return modalConfirmedCount;
    }

    public Signal<Integer> flyoutActionCount() {
        return flyoutActionCount;
    }

    public void invokeToggleTheme() {
        if (onToggleTheme != null) {
            onToggleTheme.run();
        } else {
            ThemeMode next = themeMode.get() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK;
            themeMode.set(next);
        }
    }

    public void invokeBack() {
        if (onBack != null) {
            onBack.run();
        }
    }
}
