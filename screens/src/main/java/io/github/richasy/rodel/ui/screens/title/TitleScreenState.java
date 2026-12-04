package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.screens.settings.LanguageEntryModel;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java Title Screen ViewModel separating screen business state from layout and rendering.
 */
public final class TitleScreenState {
    private final String editionText;
    private final String titleText;
    private final String taglineText;
    private final String versionLine;
    private final String panelHeading;
    private final List<TitleAction> heroActions;
    private final List<TitleAction> sideActions;
    private final List<TitleAction> utilityActions;
    private final List<LanguageEntryModel> languages;
    private final Signal<String> selectedLanguageCode;
    private final @Nullable Consumer<String> onSelectLanguage;
    private final @Nullable Runnable onOpenLanguageSettings;
    private final TitleLanguageStrings languageStrings;
    private final Signal<ThemeMode> themeMode;
    private final Signal<Boolean> highContrast;
    private final Signal<TitleLayoutVariant> layoutVariant;

    public TitleScreenState(
        String editionText,
        String titleText,
        String taglineText,
        String versionLine,
        String panelHeading,
        List<TitleAction> heroActions,
        List<TitleAction> sideActions,
        List<TitleAction> utilityActions,
        List<LanguageEntryModel> languages,
        String initialLanguageCode,
        @Nullable Consumer<String> onSelectLanguage,
        @Nullable Runnable onOpenLanguageSettings,
        TitleLanguageStrings languageStrings,
        ThemeMode initialThemeMode,
        boolean initialHighContrast,
        TitleLayoutVariant initialVariant
    ) {
        this.editionText = editionText;
        this.titleText = titleText;
        this.taglineText = taglineText;
        this.versionLine = versionLine;
        this.panelHeading = panelHeading;
        this.heroActions = List.copyOf(heroActions);
        this.sideActions = List.copyOf(sideActions);
        this.utilityActions = List.copyOf(utilityActions);
        this.languages = languages != null ? List.copyOf(languages) : List.of();
        this.selectedLanguageCode = new Signal<>(initialLanguageCode != null && !initialLanguageCode.isBlank() ? initialLanguageCode : "en_us");
        this.onSelectLanguage = onSelectLanguage;
        this.onOpenLanguageSettings = onOpenLanguageSettings;
        this.languageStrings = Objects.requireNonNull(languageStrings, "languageStrings");
        this.themeMode = new Signal<>(initialThemeMode != null ? initialThemeMode : ThemeMode.DARK);
        this.highContrast = new Signal<>(initialHighContrast);
        this.layoutVariant = new Signal<>(initialVariant != null ? initialVariant : TitleLayoutVariant.SIDEBAR);
    }

    public String editionText() { return editionText; }
    public String titleText() { return titleText; }
    public String taglineText() { return taglineText; }
    public String versionLine() { return versionLine; }
    public String panelHeading() { return panelHeading; }
    public List<TitleAction> heroActions() { return heroActions; }
    public List<TitleAction> sideActions() { return sideActions; }
    public List<TitleAction> utilityActions() { return utilityActions; }
    public List<LanguageEntryModel> languages() { return languages; }
    public Signal<String> selectedLanguageCode() { return selectedLanguageCode; }
    public TitleLanguageStrings languageStrings() { return languageStrings; }
    public Signal<ThemeMode> themeMode() { return themeMode; }
    public Signal<Boolean> highContrast() { return highContrast; }
    public Signal<TitleLayoutVariant> layoutVariant() { return layoutVariant; }

    public void invokeSelectLanguage(String code) {
        if (code == null || code.isBlank() || code.equals(selectedLanguageCode.get())) {
            return;
        }
        selectedLanguageCode.set(code);
        if (onSelectLanguage != null) {
            onSelectLanguage.accept(code);
        }
    }

    public void invokeOpenLanguageSettings() {
        if (onOpenLanguageSettings != null) {
            onOpenLanguageSettings.run();
        }
    }
}
