package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.realmsclient.RealmsMainScreen;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.TokenOverrides;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.RenderPearlCanvas;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.title.TitleAction;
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
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * First-class replacement Title Screen completely superseding vanilla {@code TitleScreen}
 * (zero vanilla widgets, zero vanilla logo, zero overlay bleed-through) while natively
 * dispatching Minecraft 26.3 screens, ModMenu, Iris loading hooks, and SDL 3.4 input.
 */
public final class RodelTitleScreen extends TitleScreen {
    public static final float DESIGN_SCALE = 0.5f;
    private static final float THEME_TRANSITION_SECONDS = 0.22f;
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static boolean irisLoadHookInvoked;

    private final UiRoot uiRoot = new UiRoot(null);
    private TitleScreenState state;
    private float logicalWidth;
    private float logicalHeight;
    private TitleScreenView.Density builtDensity;
    private boolean playedEntrance;
    private long lastFrameNanos = System.nanoTime();
    private float backdropElapsedSeconds;
    private float smoothBackdropParallaxX;
    private float smoothBackdropParallaxY;

    public RodelTitleScreen() {
        super(false);
    }

    @Override
    public void tick() {
        // Standalone replacement: never run vanilla TitleScreen's Realms/Friends tick logic.
    }

    public UiRoot uiRoot() {
        return uiRoot;
    }

    public ThemeMode preferredMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    public TitleLayoutVariant layoutVariant() {
        return state != null ? state.layoutVariant().get() : TitleLayoutVariant.SIDEBAR;
    }

    public boolean isHighContrast() {
        return minecraft != null && minecraft.options.highContrast().get();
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
        TitleEffectsRegistrar.ensureRegistered();
        invokeIrisLoadingCompleteOnce();
        logicalWidth = Math.max(1f, width / DESIGN_SCALE);
        logicalHeight = Math.max(1f, height / DESIGN_SCALE);
        if (state == null) {
            state = buildState(RodelUiConfig.get().preferredThemeMode());
            uiRoot.setTheme(resolveTheme());
        } else {
            // Refresh translated labels cleanly if the user changed language and returned!
            TitleLayoutVariant currentVariant = state.layoutVariant().get();
            ThemeMode currentTheme = state.themeMode().get();
            state = buildState(currentTheme);
            state.layoutVariant().set(currentVariant);
        }
        rebuildView(!playedEntrance);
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
            Class<?> irisCls = Class.forName("net.irisshaders.iris.Iris");
            irisCls.getMethod("onLoadingComplete").invoke(null);
        } catch (Throwable ignored) {
            // Optional compatibility hook when Iris is installed.
        }
    }

    private UiTheme resolveTheme() {
        if (isHighContrast()) {
            return RodelThemes.HIGH_CONTRAST;
        }
        UiTheme base = RodelThemes.of(preferredMode());
        TokenOverrides overrides = TokenHotReloader.poll();
        if (overrides.reducedMotion() != null) {
            uiRoot.motion().setReducedMotion(overrides.reducedMotion());
        }
        return overrides.applyTo(base);
    }

    public void setLayoutVariant(TitleLayoutVariant variant, boolean persist) {
        if (variant == null || state == null) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setLayoutVariant(variant.name());
        state.layoutVariant().set(variant);
        playedEntrance = false;
        rebuildView(true);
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
        uiRoot.transitionTheme(resolveTheme(), THEME_TRANSITION_SECONDS);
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
        var node = uiRoot.findById("theme");
        if (node instanceof EditorialButton editorialBtn) {
            editorialBtn.icon(icon);
            editorialBtn.label(label);
            editorialBtn.tooltip(label);
        } else if (node instanceof BevelButton themeBtn) {
            themeBtn.leadingIcon(icon);
            themeBtn.label(label);
            themeBtn.tooltip(label);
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
            new TitleAction(
                "singleplayer",
                cleanCaption(Component.translatable("menu.singleplayer").getString()),
                IconId.PLAY,
                true,
                true,
                null,
                () -> openScreen(new SelectWorldScreen(this))
            ),
            new TitleAction(
                "multiplayer",
                cleanCaption(Component.translatable("menu.multiplayer").getString()),
                IconId.SERVER,
                false,
                mpAllowed,
                mpDisabledReason,
                () -> openScreen(minecraft.options.skipMultiplayerWarning
                    ? new JoinMultiplayerScreen(this)
                    : new SafetyScreen(this))
            )
        );

        List<TitleAction> side = new ArrayList<>();
        side.add(new TitleAction(
            "realms",
            cleanCaption(Component.translatable("menu.online").getString()),
            IconId.WORLD,
            false,
            realmsAllowed,
            realmsAllowed ? null : mpDisabledReason,
            () -> openScreen(new RealmsMainScreen(this))
        ));

        if (FabricLoader.getInstance().isModLoaded("modmenu")) {
            side.add(new TitleAction(
                "mods",
                cleanCaption(Component.translatable("modmenu.title").getString()),
                IconId.PACK,
                false,
                true,
                null,
                this::openModMenuScreen
            ));
        }

        side.add(new TitleAction(
            "friends",
            cleanCaption(Component.translatable("gui.friends.open").getString()),
            IconId.PEOPLE,
            false,
            true,
            null,
            () -> {
                playClickSound();
                OnlineOptionsScreen.confirmFriendsListEnabled(
                    minecraft,
                    () -> minecraft.gui.setScreen(new FriendsOverlayScreen(this)),
                    this
                );
            }
        ));

        side.add(new TitleAction(
            "options",
            cleanCaption(Component.translatable("menu.options").getString()),
            IconId.SETTINGS,
            false,
            true,
            null,
            () -> openScreen(new OptionsScreen(this, minecraft.options))
        ));

        side.add(new TitleAction(
            "quit",
            cleanCaption(Component.translatable("menu.quit").getString()),
            IconId.EXIT,
            false,
            true,
            null,
            () -> {
                playClickSound();
                minecraft.stop();
            }
        ));

        boolean dark = initialTheme == ThemeMode.DARK;
        String themeTip = Component.translatable(dark ? "rodel_ui.theme.light" : "rodel_ui.theme.dark").getString();
        String langLabel = cleanCaption(Component.translatable("options.language").getString());
        String accLabel = cleanCaption(Component.translatable("options.accessibility").getString());
        String layoutTip = Component.translatable("rodel_ui.layout.toggle").getString();

        List<TitleAction> utilities = List.of(
            new TitleAction(
                "language",
                langLabel,
                IconId.LANGUAGE,
                false,
                true,
                langLabel,
                () -> openScreen(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()))
            ),
            new TitleAction(
                "accessibility",
                accLabel,
                IconId.ACCESSIBILITY,
                false,
                true,
                accLabel,
                () -> openScreen(new AccessibilityOptionsScreen(this, minecraft.options))
            ),
            new TitleAction(
                "theme",
                themeTip,
                dark ? IconId.THEME_LIGHT : IconId.THEME_DARK,
                false,
                true,
                themeTip,
                () -> {
                    playClickSound();
                    toggleTheme();
                }
            ),
            new TitleAction(
                "layout-toggle",
                layoutTip,
                IconId.LAYOUT,
                false,
                true,
                layoutTip,
                () -> {
                    playClickSound();
                    setLayoutVariant(layoutVariant().next(), true);
                }
            )
        );

        String versionLine = SharedConstants.getCurrentVersion().name() + "  ·  Fabric  ·  " + detectBackendLabel();
        TitleLayoutVariant initialVariant = TitleLayoutVariant.parseOrDefault(
            RodelUiConfig.get().layoutVariant(),
            TitleLayoutVariant.SIDEBAR
        );

        return new TitleScreenState(
            "JAVA EDITION",
            "Minecraft",
            "",
            versionLine,
            "",
            hero,
            side,
            utilities,
            initialTheme,
            isHighContrast(),
            initialVariant
        );
    }

    private void openScreen(Screen target) {
        playClickSound();
        minecraft.gui.setScreen(target);
    }

    private void openModMenuScreen() {
        playClickSound();
        try {
            Class<?> cls = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
            Screen modsScreen = (Screen) cls.getConstructor(Screen.class).newInstance(this);
            minecraft.gui.setScreen(modsScreen);
        } catch (Throwable t) {
            LOGGER.warn("Failed to open ModMenu ModsScreen", t);
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private void rebuildView(boolean animateEntrance) {
        builtDensity = TitleScreenView.classifyDensity(logicalWidth, logicalHeight);
        Box tree = TitleScreenView.compose(state, logicalWidth, logicalHeight);
        uiRoot.setRoot(tree);
        if (animateEntrance && !playedEntrance) {
            TitleScreenView.playEntrance(tree, uiRoot.motion(), isHighContrast());
            playedEntrance = true;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered cleanly via StylizedBackdropRenderer or extractPanorama inside extractRenderState.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (state == null) {
            init();
        }
        if (!isHighContrast() && !usesStylizedBackdrop()) {
            extractPanorama(graphics, partialTick);
        }

        float nextW = Math.max(1f, width / DESIGN_SCALE);
        float nextH = Math.max(1f, height / DESIGN_SCALE);
        TitleScreenView.Density nextDensity = TitleScreenView.classifyDensity(nextW, nextH);
        if (nextDensity != builtDensity || Math.abs(nextW - logicalWidth) > 1f || Math.abs(nextH - logicalHeight) > 1f) {
            logicalWidth = nextW;
            logicalHeight = nextH;
            if (nextDensity != builtDensity) {
                rebuildView(false);
            }
        }

        UiTheme desired = resolveTheme();
        if (!desired.equals(uiRoot.targetTheme())) {
            uiRoot.transitionTheme(desired, THEME_TRANSITION_SECONDS);
        }

        if (uiRoot.inspector().isEnabled()) {
            uiRoot.inspector().setExtraTelemetry(String.format(
                "Backend: %s · Style: %s (F8) · Backdrop: %s (F7) · Glyphs: %d · Blur: %s · Poster3D: %s",
                detectBackendLabel(),
                layoutVariant().name(),
                usesStylizedBackdrop() ? "4K-Vista" : "Panorama",
                RodelFontEngine.get().cachedGlyphCount(),
                RodelPipelines.progressiveBlurAvailable() ? "Progressive4L" : "Fallback",
                RodelPipelines.posterResolveAvailable() ? "16xSSAA" : "Off"
            ));
        }

        uiRoot.pointerMoved(mouseX / DESIGN_SCALE, mouseY / DESIGN_SCALE);

        long now = System.nanoTime();
        float dt = Math.max(0.001f, Math.min(0.1f, (now - lastFrameNanos) / 1_000_000_000f));
        lastFrameNanos = now;
        backdropElapsedSeconds += dt;

        float targetPx = width > 0 ? Math.max(-1f, Math.min(1f, (mouseX / (float) width) * 2f - 1f)) : 0f;
        float targetPy = height > 0 ? Math.max(-1f, Math.min(1f, (mouseY / (float) height) * 2f - 1f)) : 0f;
        float lerpAlpha = Math.min(1f, dt * 4.5f);
        smoothBackdropParallaxX += (targetPx - smoothBackdropParallaxX) * lerpAlpha;
        smoothBackdropParallaxY += (targetPy - smoothBackdropParallaxY) * lerpAlpha;

        if (usesStylizedBackdrop()) {
            StylizedBackdropRenderer.requestFrame(
                backdropElapsedSeconds,
                smoothBackdropParallaxX,
                smoothBackdropParallaxY,
                preferredMode() == ThemeMode.LIGHT
            );
        }

        RenderPearlCanvas canvas = new RenderPearlCanvas(graphics, font, DESIGN_SCALE);
        canvas.begin();
        uiRoot.render(canvas, logicalWidth, logicalHeight, dt, canvas.measurer());
        canvas.end();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        if (coreBtn < 0) {
            return false;
        }
        return uiRoot.pointerDown((float) (event.x() / DESIGN_SCALE), (float) (event.y() / DESIGN_SCALE), coreBtn);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        if (coreBtn < 0) {
            return false;
        }
        return uiRoot.pointerUp((float) (event.x() / DESIGN_SCALE), (float) (event.y() / DESIGN_SCALE), coreBtn);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return uiRoot.mouseScrolled((float) (mouseX / DESIGN_SCALE), (float) (mouseY / DESIGN_SCALE), scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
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
        if (coreKey >= 0 && uiRoot.keyDown(coreKey, coreMod)) {
            return true;
        }
        return super.keyPressed(event);
    }

    private static String cleanCaption(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.strip();
        if (trimmed.endsWith("...")) {
            return trimmed.substring(0, trimmed.length() - 3).stripTrailing();
        }
        if (trimmed.endsWith("…")) {
            return trimmed.substring(0, trimmed.length() - 1).stripTrailing();
        }
        return trimmed;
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
