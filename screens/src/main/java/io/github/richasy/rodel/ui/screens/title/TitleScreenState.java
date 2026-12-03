package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;

import java.util.List;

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
        this.themeMode = new Signal<>(initialThemeMode != null ? initialThemeMode : ThemeMode.DARK);
        this.highContrast = new Signal<>(initialHighContrast);
        this.layoutVariant = new Signal<>(initialVariant != null ? initialVariant : TitleLayoutVariant.CINEMATIC_HORIZON);
    }

    public String editionText() { return editionText; }
    public String titleText() { return titleText; }
    public String taglineText() { return taglineText; }
    public String versionLine() { return versionLine; }
    public String panelHeading() { return panelHeading; }
    public List<TitleAction> heroActions() { return heroActions; }
    public List<TitleAction> sideActions() { return sideActions; }
    public List<TitleAction> utilityActions() { return utilityActions; }
    public Signal<ThemeMode> themeMode() { return themeMode; }
    public Signal<Boolean> highContrast() { return highContrast; }
    public Signal<TitleLayoutVariant> layoutVariant() { return layoutVariant; }
}
