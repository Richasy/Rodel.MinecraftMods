package io.github.richasy.rodel.ui.mc.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraStyle;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCategory;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveFallbackStrategy;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveTransitionSpeed;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Atomic JSON configuration persisted under {@code config/rodel-ui.json}.
 */
public final class RodelUiConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile RodelUiConfig current;

    private String theme = "dark";
    private String layoutVariant = "SIDEBAR";
    private String backdropMode = "STYLIZED_VISTA";
    private boolean fontSmoothing = true;
    private boolean titleScreenEnabled = true;
    private boolean ingameHudEnabled = true;
    private boolean hudTelemetryEnabled = true;
    private boolean hudVitals3dEnabled = true;
    private boolean hudSaturationEnabled = true;
    private boolean immersiveCameraEnabled = true;
    private boolean immersivePlayerPoseEnabled = true;
    private String immersiveCameraStyle = ImmersiveCameraStyle.HERO_SIDE.name();
    private String immersiveTransitionSpeed = ImmersiveTransitionSpeed.STANDARD.name();
    private String immersiveFallbackStrategy = ImmersiveFallbackStrategy.LIGHT_PUSH_IN.name();
    private boolean immersiveInventoryEnabled = true;
    private boolean immersiveWorkstationsEnabled = true;
    private boolean immersiveContainersEnabled = true;
    private boolean immersiveModdedScreensEnabled = true;

    public static RodelUiConfig get() {
        if (current == null) {
            synchronized (RodelUiConfig.class) {
                if (current == null) {
                    current = load();
                }
            }
        }
        return current;
    }

    public static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("rodel-ui.json");
    }

    public ThemeMode preferredThemeMode() {
        String requested = System.getProperty("rodel.ui.theme");
        if ("light".equalsIgnoreCase(requested)) {
            return ThemeMode.LIGHT;
        }
        if ("dark".equalsIgnoreCase(requested)) {
            return ThemeMode.DARK;
        }
        return "light".equalsIgnoreCase(theme) ? ThemeMode.LIGHT : ThemeMode.DARK;
    }

    public void setThemeMode(ThemeMode mode) {
        if (mode == ThemeMode.LIGHT) {
            this.theme = "light";
        } else if (mode == ThemeMode.DARK) {
            this.theme = "dark";
        }
    }

    public String layoutVariant() {
        return layoutVariant != null ? layoutVariant : "SIDEBAR";
    }

    public void setLayoutVariant(String variant) {
        if (variant != null && !variant.isBlank()) {
            this.layoutVariant = variant;
        }
    }

    public boolean useStylizedBackdrop() {
        return backdropMode == null || !"VANILLA_PANORAMA".equalsIgnoreCase(backdropMode);
    }

    public void setStylizedBackdrop(boolean stylized) {
        this.backdropMode = stylized ? "STYLIZED_VISTA" : "VANILLA_PANORAMA";
    }

    public boolean fontSmoothing() {
        return fontSmoothing;
    }

    public boolean titleScreenEnabled() {
        return titleScreenEnabled;
    }

    public boolean ingameHudEnabled() {
        return ingameHudEnabled;
    }

    public void setIngameHudEnabled(boolean enabled) {
        this.ingameHudEnabled = enabled;
    }

    public boolean hudTelemetryEnabled() {
        return hudTelemetryEnabled;
    }

    public void setHudTelemetryEnabled(boolean enabled) {
        this.hudTelemetryEnabled = enabled;
    }

    public boolean hudVitals3dEnabled() {
        return hudVitals3dEnabled;
    }

    public void setHudVitals3dEnabled(boolean enabled) {
        this.hudVitals3dEnabled = enabled;
    }

    public boolean hudSaturationEnabled() {
        return hudSaturationEnabled;
    }

    public void setHudSaturationEnabled(boolean enabled) {
        this.hudSaturationEnabled = enabled;
    }

    public boolean immersiveCameraEnabled() {
        return immersiveCameraEnabled;
    }

    public void setImmersiveCameraEnabled(boolean enabled) {
        this.immersiveCameraEnabled = enabled;
    }

    public boolean immersivePlayerPoseEnabled() {
        return immersivePlayerPoseEnabled;
    }

    public void setImmersivePlayerPoseEnabled(boolean enabled) {
        this.immersivePlayerPoseEnabled = enabled;
    }

    public ImmersiveCameraStyle immersiveCameraStyle() {
        return ImmersiveCameraStyle.parseOrDefault(immersiveCameraStyle, ImmersiveCameraStyle.HERO_SIDE);
    }

    public void setImmersiveCameraStyle(ImmersiveCameraStyle style) {
        if (style != null) {
            this.immersiveCameraStyle = style.name();
        }
    }

    public ImmersiveTransitionSpeed immersiveTransitionSpeed() {
        return ImmersiveTransitionSpeed.parseOrDefault(immersiveTransitionSpeed, ImmersiveTransitionSpeed.STANDARD);
    }

    public void setImmersiveTransitionSpeed(ImmersiveTransitionSpeed speed) {
        if (speed != null) {
            this.immersiveTransitionSpeed = speed.name();
        }
    }

    public ImmersiveFallbackStrategy immersiveFallbackStrategy() {
        return ImmersiveFallbackStrategy.parseOrDefault(
            immersiveFallbackStrategy,
            ImmersiveFallbackStrategy.LIGHT_PUSH_IN
        );
    }

    public void setImmersiveFallbackStrategy(ImmersiveFallbackStrategy strategy) {
        if (strategy != null) {
            this.immersiveFallbackStrategy = strategy.name();
        }
    }

    public boolean immersiveInventoryEnabled() {
        return immersiveInventoryEnabled;
    }

    public void setImmersiveInventoryEnabled(boolean enabled) {
        this.immersiveInventoryEnabled = enabled;
    }

    public boolean immersiveWorkstationsEnabled() {
        return immersiveWorkstationsEnabled;
    }

    public void setImmersiveWorkstationsEnabled(boolean enabled) {
        this.immersiveWorkstationsEnabled = enabled;
    }

    public boolean immersiveContainersEnabled() {
        return immersiveContainersEnabled;
    }

    public void setImmersiveContainersEnabled(boolean enabled) {
        this.immersiveContainersEnabled = enabled;
    }

    public boolean immersiveModdedScreensEnabled() {
        return immersiveModdedScreensEnabled;
    }

    public void setImmersiveModdedScreensEnabled(boolean enabled) {
        this.immersiveModdedScreensEnabled = enabled;
    }

    public boolean isImmersiveCategoryEnabled(ImmersiveCategory category) {
        if (!immersiveCameraEnabled || category == null) {
            return false;
        }
        return switch (category) {
            case NONE -> false;
            case INVENTORY -> immersiveInventoryEnabled;
            case WORKSTATION -> immersiveWorkstationsEnabled;
            case CONTAINER -> immersiveContainersEnabled;
            case MODDED -> immersiveModdedScreensEnabled;
        };
    }

    public static RodelUiConfig load() {
        Path path = configPath();
        if (!Files.exists(path)) {
            return new RodelUiConfig();
        }
        try {
            String raw = Files.readString(path);
            RodelUiConfig parsed = GSON.fromJson(raw, RodelUiConfig.class);
            if (parsed == null) {
                return new RodelUiConfig();
            }
            if (!"light".equalsIgnoreCase(parsed.theme) && !"dark".equalsIgnoreCase(parsed.theme)) {
                parsed.theme = "dark";
            }
            return parsed;
        } catch (IOException | JsonSyntaxException e) {
            LOGGER.warn("Failed to load Rodel UI config from {}; using defaults", path, e);
            return new RodelUiConfig();
        }
    }

    public void save() throws IOException {
        Path path = configPath();
        Files.createDirectories(path.getParent());
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(tmp, GSON.toJson(this) + "\n");
        Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
    }
}
