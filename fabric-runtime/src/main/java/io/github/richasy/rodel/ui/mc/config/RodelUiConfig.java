package io.github.richasy.rodel.ui.mc.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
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
