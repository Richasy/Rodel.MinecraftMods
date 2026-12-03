package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.TokenOverrides;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.RenderPearlCanvas;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.screens.title.TitleAction;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import io.github.richasy.rodel.ui.screens.title.TitleScreenState;
import io.github.richasy.rodel.ui.screens.title.TitleScreenView;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Thin Minecraft 26.3 adapter bridging vanilla/modded {@code TitleScreen} controls to the
 * pure-Java {@link TitleScreenState} ViewModel, {@link TitleScreenView} presentation layer,
 * and {@link RenderPearlCanvas} Vulkan renderer.
 */
public final class TitleScreenAdapter {
    public static final float DESIGN_SCALE = 0.5f;
    private static final float THEME_TRANSITION_SECONDS = 0.22f;
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private final Minecraft minecraft;
    private final List<Button> heroButtons;
    private final List<Button> sideButtons;
    private final List<Button> utilityButtons;

    private final UiRoot uiRoot;
    private TitleScreenState state;
    private float logicalWidth;
    private float logicalHeight;
    private TitleScreenView.Density builtDensity;
    private boolean playedEntrance;
    private long lastFrameNanos;
    private float backdropElapsedSeconds;
    private float smoothBackdropParallaxX;
    private float smoothBackdropParallaxY;

    private TitleScreenAdapter(
        Minecraft minecraft,
        List<Button> heroButtons,
        List<Button> sideButtons,
        List<Button> utilityButtons,
        int guiWidth,
        int guiHeight
    ) {
        this.minecraft = minecraft;
        this.heroButtons = List.copyOf(heroButtons);
        this.sideButtons = List.copyOf(sideButtons);
        this.utilityButtons = List.copyOf(utilityButtons);
        this.logicalWidth = guiWidth / DESIGN_SCALE;
        this.logicalHeight = guiHeight / DESIGN_SCALE;
        this.uiRoot = new UiRoot(null);
        this.lastFrameNanos = System.nanoTime();
        this.state = buildState(RodelUiConfig.get().preferredThemeMode());
        this.uiRoot.setTheme(resolveTheme());
        rebuildView(true);
    }

    /**
     * Projects vanilla/modded controls cleanly, or returns {@code null} to fall back to vanilla
     * when third-party mods inject incompatible non-button widgets.
     */
    public static TitleScreenAdapter tryAttach(
        Minecraft minecraft,
        List<? extends GuiEventListener> children,
        Component copyrightText,
        int guiWidth,
        int guiHeight
    ) {
        List<Button> hero = new ArrayList<>();
        List<Button> side = new ArrayList<>();
        List<Button> utilities = new ArrayList<>();

        for (GuiEventListener child : children) {
            if (!(child instanceof Button button)) {
                return null;
            }
            if (button instanceof PlainTextButton) {
                if (!button.getMessage().equals(copyrightText)) {
                    return null;
                }
                continue;
            }
            String key = translationKey(button);
            if ("menu.singleplayer".equals(key) || "menu.playdemo".equals(key) || "menu.multiplayer".equals(key)) {
                hero.add(button);
            } else if ("options.language".equals(key) || "options.accessibility".equals(key)) {
                utilities.add(button);
            } else {
                side.add(button);
            }
        }

        if (hero.isEmpty() || hero.size() > 2) {
            return null;
        }
        return new TitleScreenAdapter(minecraft, hero, side, utilities, guiWidth, guiHeight);
    }

    public UiRoot uiRoot() {
        return uiRoot;
    }

    public ThemeMode preferredMode() {
        return state.themeMode().get();
    }

    public boolean isHighContrast() {
        return minecraft.options.highContrast().get();
    }

    public boolean usesStylizedBackdrop() {
        return !isHighContrast()
            && RodelUiConfig.get().useStylizedBackdrop()
            && StylizedBackdropRenderer.isAvailable();
    }

    public void toggleBackdropMode(boolean persist) {
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setStylizedBackdrop(!cfg.useStylizedBackdrop());
        if (persist) {
            try {
                cfg.save();
            } catch (IOException e) {
                LOGGER.warn("Failed to persist backdrop mode", e);
            }
        }
    }

    private UiTheme resolveTheme() {
        if (isHighContrast()) {
            return RodelThemes.HIGH_CONTRAST;
        }
        UiTheme base = RodelThemes.of(state.themeMode().get());
        TokenOverrides overrides = TokenHotReloader.poll();
        if (overrides.reducedMotion() != null) {
            uiRoot.motion().setReducedMotion(overrides.reducedMotion());
        }
        return overrides.applyTo(base);
    }

    public TitleLayoutVariant layoutVariant() {
        return state.layoutVariant().get();
    }

    public void setLayoutVariant(TitleLayoutVariant variant, boolean persist) {
        if (variant == null) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setLayoutVariant(variant.name());
        state.layoutVariant().set(variant);
        playedEntrance = false;
        rebuildView(true);
        if (persist) {
            try {
                cfg.save();
            } catch (IOException e) {
                LOGGER.warn("Failed to persist layout variant", e);
            }
        }
    }

    public void setThemeMode(ThemeMode mode, boolean persist) {
        if (mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) {
            return;
        }
        // Always update in-memory session preference so window resizes never revert the active theme.
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(mode);
        state.themeMode().set(mode);
        uiRoot.transitionTheme(resolveTheme(), THEME_TRANSITION_SECONDS);
        updateThemeButtonPresentation();

        if (persist) {
            try {
                cfg.save();
            } catch (IOException e) {
                LOGGER.error("Failed to save theme preference", e);
                SystemToast.add(
                    minecraft.gui.toastManager(),
                    SystemToast.SystemToastId.PACK_LOAD_FAILURE,
                    Component.translatable("rodel_ui.theme.error"),
                    Component.literal(e.getMessage() != null ? e.getMessage() : e.toString())
                );
            }
        }
    }

    public void toggleTheme() {
        setThemeMode(preferredMode() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK, true);
    }

    private void updateThemeButtonPresentation() {
        boolean dark = preferredMode() == ThemeMode.DARK;
        String label = Component.translatable(dark ? "rodel_ui.theme.light" : "rodel_ui.theme.dark").getString();
        IconId icon = dark ? IconId.THEME_LIGHT : IconId.THEME_DARK;
        var node = uiRoot.findById("theme");
        if (node instanceof BevelButton themeBtn) {
            themeBtn.leadingIcon(icon);
            themeBtn.label(label);
            themeBtn.tooltip(label);
        } else if (node instanceof io.github.richasy.rodel.ui.core.widget.EditorialButton editorialBtn) {
            editorialBtn.icon(icon);
            editorialBtn.label(label);
            editorialBtn.tooltip(label);
        }
    }

    private TitleScreenState buildState(ThemeMode initialTheme) {
        List<TitleAction> heroSpecs = new ArrayList<>(heroButtons.size());
        for (int i = 0; i < heroButtons.size(); i++) {
            Button btn = heroButtons.get(i);
            String key = translationKey(btn);
            heroSpecs.add(new TitleAction(
                actionId(key, "hero-" + i),
                cleanCaption(btn.getMessage().getString()),
                i == 0 ? IconId.PLAY : IconId.SERVER,
                i == 0,
                btn.active,
                extractTooltipText(btn),
                () -> invokeNativeButton(btn)
            ));
        }

        List<TitleAction> sideSpecs = new ArrayList<>(sideButtons.size());
        for (int i = 0; i < sideButtons.size(); i++) {
            Button btn = sideButtons.get(i);
            String key = translationKey(btn);
            sideSpecs.add(new TitleAction(
                actionId(key, "side-" + i),
                cleanCaption(btn.getMessage().getString()),
                iconForKey(key),
                false,
                btn.active,
                extractTooltipText(btn),
                () -> invokeNativeButton(btn)
            ));
        }

        List<TitleAction> utilitySpecs = new ArrayList<>(utilityButtons.size() + 1);
        for (int i = 0; i < utilityButtons.size(); i++) {
            Button btn = utilityButtons.get(i);
            String key = translationKey(btn);
            utilitySpecs.add(new TitleAction(
                actionId(key, "util-" + i),
                cleanCaption(btn.getMessage().getString()),
                iconForKey(key),
                false,
                btn.active,
                cleanCaption(btn.getMessage().getString()),
                () -> invokeNativeButton(btn)
            ));
        }

        boolean dark = initialTheme == ThemeMode.DARK;
        String themeTip = Component.translatable(dark ? "rodel_ui.theme.light" : "rodel_ui.theme.dark").getString();
        utilitySpecs.add(new TitleAction(
            "theme",
            themeTip,
            dark ? IconId.THEME_LIGHT : IconId.THEME_DARK,
            false,
            true,
            themeTip,
            this::onThemeButtonPressed
        ));

        String layoutTip = "F8 · Sidebar / Centered";
        utilitySpecs.add(new TitleAction(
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
        ));

        String backendLabel = detectBackendLabel();
        String versionLine = SharedConstants.getCurrentVersion().name() + "  ·  Fabric  ·  " + backendLabel;
        TitleLayoutVariant initialVariant = TitleLayoutVariant.parseOrDefault(
            RodelUiConfig.get().layoutVariant(),
            TitleLayoutVariant.SIDEBAR
        );

        return new TitleScreenState(
            "JAVA EDITION",
            "Minecraft",
            Component.translatable("rodel_ui.title.tagline").getString(),
            versionLine,
            Component.translatable("rodel_ui.title.actions").getString(),
            heroSpecs,
            sideSpecs,
            utilitySpecs,
            initialTheme,
            isHighContrast(),
            initialVariant
        );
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

    private void onThemeButtonPressed() {
        playClickSound();
        toggleTheme();
    }

    private void invokeNativeButton(Button button) {
        if (!button.active) {
            return;
        }
        playClickSound();
        button.onPress.onPress(button);
    }

    private void playClickSound() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    public void render(GuiGraphicsExtractor graphics, int guiWidth, int guiHeight, int mouseX, int mouseY, float partialTick) {
        float nextW = guiWidth / DESIGN_SCALE;
        float nextH = guiHeight / DESIGN_SCALE;
        TitleScreenView.Density nextDensity = TitleScreenView.classifyDensity(nextW, nextH);
        if (nextDensity != builtDensity || Math.abs(nextW - logicalWidth) > 1f || Math.abs(nextH - logicalHeight) > 1f) {
            logicalWidth = nextW;
            logicalHeight = nextH;
            if (nextDensity != builtDensity) {
                rebuildView(false);
            }
        }

        // Sync live High-Contrast and external hot-reloaded token changes immediately.
        UiTheme desired = resolveTheme();
        if (!desired.equals(uiRoot.targetTheme())) {
            uiRoot.transitionTheme(desired, THEME_TRANSITION_SECONDS);
        }

        if (uiRoot.inspector().isEnabled()) {
            uiRoot.inspector().setExtraTelemetry(String.format(
                "Backend: %s · Variant: %s (F8) · Backdrop: %s (F7) · Glyphs: %d · Blur: %s · Poster3D: %s",
                detectBackendLabel(),
                layoutVariant().name(),
                usesStylizedBackdrop() ? "StylizedVista" : "VanillaPanorama",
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

        // Smooth 2.5D pointer parallax for our stylized alpine-fjord living backdrop.
        float targetPx = guiWidth > 0 ? Math.max(-1f, Math.min(1f, (mouseX / (float) guiWidth) * 2f - 1f)) : 0f;
        float targetPy = guiHeight > 0 ? Math.max(-1f, Math.min(1f, (mouseY / (float) guiHeight) * 2f - 1f)) : 0f;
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

        RenderPearlCanvas canvas = new RenderPearlCanvas(graphics, minecraft.font, DESIGN_SCALE);
        canvas.begin();
        uiRoot.render(canvas, logicalWidth, logicalHeight, dt, canvas.measurer());
        canvas.end();
    }

    public boolean mouseClicked(double guiX, double guiY, int button) {
        return uiRoot.pointerDown((float) (guiX / DESIGN_SCALE), (float) (guiY / DESIGN_SCALE), button);
    }

    public boolean mouseReleased(double guiX, double guiY, int button) {
        return uiRoot.pointerUp((float) (guiX / DESIGN_SCALE), (float) (guiY / DESIGN_SCALE), button);
    }

    public boolean mouseScrolled(double guiX, double guiY, double deltaX, double deltaY) {
        return uiRoot.mouseScrolled((float) (guiX / DESIGN_SCALE), (float) (guiY / DESIGN_SCALE), deltaX, deltaY);
    }

    public boolean keyPressed(int keyCode, int modifiers) {
        if (keyCode == KeyCode.F7) {
            toggleBackdropMode(true);
            return true;
        }
        if (keyCode == KeyCode.F8) {
            setLayoutVariant(layoutVariant().next(), true);
            return true;
        }
        return uiRoot.keyDown(keyCode, modifiers);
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

    private static String translationKey(Button button) {
        return button.getMessage().getContents() instanceof TranslatableContents tc ? tc.getKey() : "";
    }

    private static String extractTooltipText(Button button) {
        Tooltip tip = button.tooltip.get();
        return tip != null ? tip.toString() : null;
    }

    private static String actionId(String key, String fallback) {
        return switch (key) {
            case "menu.singleplayer", "menu.playdemo" -> "singleplayer";
            case "menu.multiplayer" -> "multiplayer";
            case "menu.online" -> "realms";
            case "menu.options" -> "options";
            case "menu.quit" -> "quit";
            case "modmenu.title" -> "mods";
            case "options.language" -> "language";
            case "options.accessibility" -> "accessibility";
            default -> fallback;
        };
    }

    private static IconId iconForKey(String key) {
        return switch (key) {
            case "menu.online" -> IconId.WORLD;
            case "menu.options" -> IconId.SETTINGS;
            case "menu.quit" -> IconId.EXIT;
            case "options.language" -> IconId.LANGUAGE;
            case "options.accessibility" -> IconId.ACCESSIBILITY;
            case "modmenu.title" -> IconId.PACK;
            default -> IconId.PEOPLE;
        };
    }
}
