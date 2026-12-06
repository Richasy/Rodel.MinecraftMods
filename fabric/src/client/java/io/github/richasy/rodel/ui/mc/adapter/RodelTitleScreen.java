package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.realmsclient.RealmsMainScreen;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import io.github.richasy.rodel.ui.screens.settings.LanguageEntryModel;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.title.TitleAction;
import io.github.richasy.rodel.ui.screens.title.TitleLanguageStrings;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import io.github.richasy.rodel.ui.screens.title.TitleScreenState;
import io.github.richasy.rodel.ui.screens.title.TitleScreenView;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Thin standalone replacement Title Screen extending {@link TitleScreen} for mod compatibility
 * without ever executing vanilla layout/rendering. Delegates all UI lifecycle, scaling, theme
 * synchronization, SDL 3.4 input, and rendering to the reusable {@link RodelScreenHost}.
 */
public final class RodelTitleScreen extends TitleScreen {
    public static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static boolean irisLoadHookInvoked;

    private final RodelScreenHost host = new RodelScreenHost();
    private TitleScreenState state;
    private TitleScreenView.Density builtDensity;
    private boolean playedEntrance;
    private float pendingReturnBlurCurtain;

    public RodelTitleScreen() {
        super(false);
    }

    public void prepareReturnFromFullscreenBlur(float startCurtain) {
        this.pendingReturnBlurCurtain = Math.max(0f, Math.min(1f, startCurtain));
    }

    @Override
    public void tick() {
        // Standalone replacement: never run vanilla TitleScreen's Realms/Friends tick logic.
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public ThemeMode preferredMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    public TitleLayoutVariant layoutVariant() {
        return state != null ? state.layoutVariant().get() : TitleLayoutVariant.SIDEBAR;
    }

    public boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    public boolean usesStylizedBackdrop() {
        return !isHighContrast()
            && RodelUiConfig.get().useStylizedBackdrop()
            && StylizedBackdropRenderer.isAvailable();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        TitleEffectsRegistrar.ensureRegistered();
        invokeIrisLoadingCompleteOnce();
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        boolean first = state == null;
        TitleLayoutVariant currentVariant = first ? null : state.layoutVariant().get();
        ThemeMode currentTheme = first ? RodelUiConfig.get().preferredThemeMode() : state.themeMode().get();
        state = buildState(currentTheme);
        if (currentVariant != null) {
            state.layoutVariant().set(currentVariant);
        }
        builtDensity = TitleScreenView.classifyDensity(w, h);
        Box tree = TitleScreenView.compose(state, w, h);
        host.attachTree(tree, first ? host.resolveTheme(minecraft, currentTheme) : null, w, h);
        if (pendingReturnBlurCurtain > 0.01f) {
            float startCurtain = pendingReturnBlurCurtain;
            pendingReturnBlurCurtain = 0f;
            playedEntrance = true;
            TitleScreenView.playReturnFromFullscreenBlur(tree, host.uiRoot().motion(), startCurtain, isHighContrast());
        } else if (!playedEntrance) {
            TitleScreenView.playEntrance(tree, host.uiRoot().motion(), isHighContrast());
            playedEntrance = true;
        }
    }

    private static void invokeIrisLoadingCompleteOnce() {
        if (irisLoadHookInvoked) {
            return;
        }
        irisLoadHookInvoked = true;
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return;
        }
        try {
            Class.forName("net.irisshaders.iris.Iris").getMethod("onLoadingComplete").invoke(null);
        } catch (Throwable ignored) {
            // Optional compatibility hook when Iris is installed.
        }
    }

    public void setLayoutVariant(TitleLayoutVariant variant, boolean persist) {
        if (variant == null || state == null) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setLayoutVariant(variant.name());
        state.layoutVariant().set(variant);
        playedEntrance = false;
        rebuildView(Math.max(1f, width / DESIGN_SCALE), Math.max(1f, height / DESIGN_SCALE), true);
        if (persist) {
            saveConfigQuietly(cfg);
        }
    }

    public void setThemeMode(ThemeMode mode, boolean persist) {
        if ((mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) || state == null) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(mode);
        state.themeMode().set(mode);
        host.transitionTheme(host.resolveTheme(minecraft, mode));
        updateThemeButtonPresentation();
        if (persist) {
            saveConfigQuietly(cfg);
        }
    }

    public void toggleTheme() {
        setThemeMode(preferredMode() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK, true);
    }

    public void toggleBackdropMode(boolean persist) {
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setStylizedBackdrop(!cfg.useStylizedBackdrop());
        if (persist) {
            saveConfigQuietly(cfg);
        }
    }

    private void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI config", e);
        }
    }

    private void updateThemeButtonPresentation() {
        boolean dark = preferredMode() == ThemeMode.DARK;
        String label = Component.translatable(dark ? "rodel_ui.theme.light" : "rodel_ui.theme.dark").getString();
        IconId icon = dark ? IconId.THEME_LIGHT : IconId.THEME_DARK;
        var node = uiRoot().findById("theme");
        if (node instanceof EditorialButton editorialBtn) {
            editorialBtn.icon(icon).label(label).tooltip(label);
        } else if (node instanceof BevelButton themeBtn) {
            themeBtn.leadingIcon(icon).label(label).tooltip(label);
        }
    }

    private String resolveMultiplayerDisabledReason() {
        if (minecraft == null || minecraft.allowsMultiplayer()) {
            return null;
        }
        if (minecraft.isNameBanned()) {
            return Component.translatable("title.multiplayer.disabled.banned.name").getString();
        }
        var ban = minecraft.multiplayerBan();
        if (ban != null) {
            return Component.translatable(
                ban.expires() != null
                    ? "title.multiplayer.disabled.banned.temporary"
                    : "title.multiplayer.disabled.banned.permanent"
            ).getString();
        }
        return Component.translatable("title.multiplayer.disabled").getString();
    }

    private TitleScreenState buildState(ThemeMode initialTheme) {
        String mpDisabledReason = resolveMultiplayerDisabledReason();
        boolean mpAllowed = mpDisabledReason == null;
        boolean realmsAllowed = mpAllowed && (minecraft == null || minecraft.allowsRealms());

        List<TitleAction> hero = List.of(
            new TitleAction("singleplayer", cleanCaption(Component.translatable("menu.singleplayer").getString()),
                IconId.PLAY, true, true, null, () -> openScreen(new SelectWorldScreen(this))),
            new TitleAction("multiplayer", cleanCaption(Component.translatable("menu.multiplayer").getString()),
                IconId.SERVER, false, mpAllowed, mpDisabledReason,
                () -> openScreen(minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)))
        );

        List<TitleAction> side = new ArrayList<>();
        side.add(new TitleAction("realms", cleanCaption(Component.translatable("menu.online").getString()),
            IconId.WORLD, false, realmsAllowed, realmsAllowed ? null : mpDisabledReason,
            () -> openScreen(new RealmsMainScreen(this))));
        if (FabricLoader.getInstance().isModLoaded("modmenu")) {
            side.add(new TitleAction("mods", cleanCaption(Component.translatable("modmenu.title").getString()),
                IconId.PACK, false, true, null, this::openModMenuScreen));
        }
        side.add(new TitleAction("friends", cleanCaption(Component.translatable("gui.friends.open").getString()),
            IconId.PEOPLE, false, true, null, () -> {
                playClickSound();
                OnlineOptionsScreen.confirmFriendsListEnabled(minecraft, () -> minecraft.gui.setScreen(new FriendsOverlayScreen(this)), this);
            }));
        side.add(new TitleAction("options", cleanCaption(Component.translatable("menu.options").getString()),
            IconId.SETTINGS, false, true, null, () -> openScreen(new OptionsScreen(this, minecraft.options))));
        side.add(new TitleAction("quit", cleanCaption(Component.translatable("menu.quit").getString()),
            IconId.EXIT, false, true, null, () -> { playClickSound(); minecraft.stop(); }));

        boolean dark = initialTheme == ThemeMode.DARK;
        String themeTip = Component.translatable(dark ? "rodel_ui.theme.light" : "rodel_ui.theme.dark").getString();
        String langLabel = cleanCaption(Component.translatable("options.language").getString());
        String accLabel = cleanCaption(Component.translatable("options.accessibility").getString());
        String layoutTip = Component.translatable("rodel_ui.layout.toggle").getString();

        List<TitleAction> utilities = List.of(
            new TitleAction("language", langLabel, IconId.LANGUAGE, false, true, langLabel, this::playClickSound),
            new TitleAction("accessibility", accLabel, IconId.ACCESSIBILITY, false, true, accLabel,
                () -> openScreen(new AccessibilityOptionsScreen(this, minecraft.options))),
            new TitleAction("theme", themeTip, dark ? IconId.THEME_LIGHT : IconId.THEME_DARK, false, true, themeTip,
                () -> { playClickSound(); toggleTheme(); }),
            new TitleAction("layout-toggle", layoutTip, IconId.LAYOUT, false, true, layoutTip,
                () -> { playClickSound(); setLayoutVariant(layoutVariant().next(), true); })
        );

        List<LanguageEntryModel> languages = buildLanguageEntries();
        String selectedLang = minecraft != null ? minecraft.getLanguageManager().getSelected() : "en_us";
        TitleLanguageStrings languageStrings = new TitleLanguageStrings(
            langLabel,
            Component.translatable("rodel_ui.settings.language.filter_placeholder").getString(),
            Component.translatable("rodel_ui.settings.language.locate_current").getString(),
            Component.translatable("rodel_ui.settings.language.active").getString(),
            Component.translatable("rodel_ui.title.language.more_settings").getString(),
            Component.translatable("rodel_ui.title.language.no_results.title").getString(),
            Component.translatable("rodel_ui.title.language.no_results.desc").getString()
        );

        String versionLine = SharedConstants.getCurrentVersion().name() + "  ·  Fabric  ·  " + detectBackendLabel();
        TitleLayoutVariant initialVariant = TitleLayoutVariant.parseOrDefault(RodelUiConfig.get().layoutVariant(), TitleLayoutVariant.SIDEBAR);
        return new TitleScreenState(
            "JAVA EDITION",
            "Minecraft",
            "",
            versionLine,
            "",
            hero,
            side,
            utilities,
            languages,
            selectedLang,
            this::applyLanguageSelection,
            () -> openScreen(new RodelSettingsScreen(this, SettingsCategory.LANGUAGE)),
            languageStrings,
            initialTheme,
            isHighContrast(),
            initialVariant
        );
    }

    private List<LanguageEntryModel> buildLanguageEntries() {
        if (minecraft == null) {
            return List.of();
        }
        List<LanguageEntryModel> entries = new ArrayList<>();
        Map<String, LanguageInfo> languages = minecraft.getLanguageManager().getLanguages();
        for (Map.Entry<String, LanguageInfo> entry : languages.entrySet()) {
            String code = entry.getKey();
            LanguageInfo info = entry.getValue();
            entries.add(new LanguageEntryModel(
                code,
                info.name(),
                info.region(),
                info.bidirectional(),
                code + " " + info.name() + " " + info.region()
            ));
        }
        return entries;
    }

    private void applyLanguageSelection(String code) {
        if (minecraft == null || code == null || code.isBlank()) {
            return;
        }
        playClickSound();
        if (code.equals(minecraft.getLanguageManager().getSelected())) {
            return;
        }
        minecraft.getLanguageManager().setSelected(code);
        minecraft.options.languageCode = code;
        minecraft.options.save();
        minecraft.reloadResourcePacks().thenRun(() -> minecraft.execute(() -> {
            if (minecraft.gui.screen() == this) {
                reloadLocalizedTitleScreen();
            }
        }));
    }

    private void reloadLocalizedTitleScreen() {
        TitleLayoutVariant currentVariant = layoutVariant();
        ThemeMode currentTheme = preferredMode();
        state = buildState(currentTheme);
        state.layoutVariant().set(currentVariant);
        playedEntrance = true;
        rebuildView(Math.max(1f, width / DESIGN_SCALE), Math.max(1f, height / DESIGN_SCALE), false);
    }

    private void openScreen(Screen target) {
        playClickSound();
        minecraft.gui.setScreen(target);
    }

    private void openModMenuScreen() {
        playClickSound();
        try {
            Class<?> cls = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
            minecraft.gui.setScreen((Screen) cls.getConstructor(Screen.class).newInstance(this));
        } catch (Throwable t) {
            LOGGER.warn("Failed to open ModMenu ModsScreen", t);
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private Box rebuildView(float logicalW, float logicalH, boolean animateEntrance) {
        builtDensity = TitleScreenView.classifyDensity(logicalW, logicalH);
        Box tree = TitleScreenView.compose(state, logicalW, logicalH);
        host.setTree(tree);
        if (animateEntrance && !playedEntrance) {
            TitleScreenView.playEntrance(tree, host.uiRoot().motion(), isHighContrast());
            playedEntrance = true;
        }
        return tree;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (state == null) {
            init();
        }
        if (!isHighContrast() && !usesStylizedBackdrop()) {
            extractPanorama(graphics, partialTick);
        }

        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredMode(),
            () -> String.format(
                "Backend: %s · Style: %s (F8) · Backdrop: %s (F7) · Glyphs: %d · Blur: %s · Poster3D: %s",
                detectBackendLabel(),
                layoutVariant().name(),
                usesStylizedBackdrop() ? "4K-Vista" : "Panorama",
                RodelFontEngine.get().cachedGlyphCount(),
                RodelPipelines.progressiveBlurAvailable() ? "Progressive4L" : "Fallback",
                TitlePipelines.posterResolveAvailable() ? "16xSSAA" : "Off"
            ),
            (w, h) -> {
                TitleScreenView.Density nextDensity = TitleScreenView.classifyDensity(w, h);
                if (nextDensity != builtDensity) {
                    builtDensity = nextDensity;
                    return TitleScreenView.compose(state, w, h);
                }
                return null;
            }
        );

        if (usesStylizedBackdrop()) {
            RodelBackdropScreen.requestLivingStylizedBackdrop(
                host,
                mouseX,
                mouseY,
                width,
                height,
                preferredMode() == ThemeMode.LIGHT
            );
        }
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
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!host.isComposingText()) {
            int coreKey = InputMapper.toCoreKeyCode(event.key());
            int coreMod = InputMapper.toCoreModifiers(event.modifiers());
            if (coreKey == KeyCode.F7) {
                toggleBackdropMode(true);
                return true;
            }
            if (coreKey == KeyCode.F8) {
                setLayoutVariant(layoutVariant().next(), true);
                return true;
            }
            if (coreKey == KeyCode.F9 && (KeyCode.hasShift(coreMod) || (minecraft != null && minecraft.hasShiftDown()))) {
                openScreen(new RodelWidgetGalleryScreen(this));
                return true;
            }
        }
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

    private static String cleanCaption(String raw) {
        return RodelBackdropScreen.cleanCaption(raw);
    }

    private static String detectBackendLabel() {
        String name = RodelPipelines.backendName();
        if (name.toLowerCase().contains("vulkan")) {
            return "Vulkan";
        }
        if (name.toLowerCase().contains("opengl")) {
            return "OpenGL";
        }
        return name;
    }
}
