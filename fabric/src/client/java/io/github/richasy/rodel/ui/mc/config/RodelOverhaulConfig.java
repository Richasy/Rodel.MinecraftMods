package io.github.richasy.rodel.ui.mc.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Per-screen vanilla overhaul feature toggles persisted under {@code config/rodel-ui-screens.json}.
 * Kept strictly inside {@code :fabric} so the reusable {@code :fabric-runtime} SDK never leaks
 * opinionated vanilla-screen replacement policies.
 */
public final class RodelOverhaulConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile RodelOverhaulConfig current;

    private boolean settingsWorkbenchEnabled = true;
    private boolean pauseMenuEnabled = true;
    private boolean worldHubEnabled = true;
    private boolean multiplayerHubEnabled = true;
    private boolean packManagerEnabled = true;
    private boolean worldOptionsEnabled = true;

    public static RodelOverhaulConfig get() {
        if (current == null) {
            synchronized (RodelOverhaulConfig.class) {
                if (current == null) {
                    current = load();
                }
            }
        }
        return current;
    }

    public static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("rodel-ui-screens.json");
    }

    public boolean settingsWorkbenchEnabled() {
        return settingsWorkbenchEnabled;
    }

    public void setSettingsWorkbenchEnabled(boolean enabled) {
        this.settingsWorkbenchEnabled = enabled;
    }

    public boolean pauseMenuEnabled() {
        return pauseMenuEnabled;
    }

    public void setPauseMenuEnabled(boolean enabled) {
        this.pauseMenuEnabled = enabled;
    }

    public boolean worldHubEnabled() {
        return worldHubEnabled;
    }

    public void setWorldHubEnabled(boolean enabled) {
        this.worldHubEnabled = enabled;
    }

    public boolean multiplayerHubEnabled() {
        return multiplayerHubEnabled;
    }

    public void setMultiplayerHubEnabled(boolean enabled) {
        this.multiplayerHubEnabled = enabled;
    }

    public boolean packManagerEnabled() {
        return packManagerEnabled;
    }

    public void setPackManagerEnabled(boolean enabled) {
        this.packManagerEnabled = enabled;
    }

    public boolean worldOptionsEnabled() {
        return worldOptionsEnabled;
    }

    public void setWorldOptionsEnabled(boolean enabled) {
        this.worldOptionsEnabled = enabled;
    }

    public static RodelOverhaulConfig load() {
        Path path = configPath();
        if (!Files.exists(path)) {
            return new RodelOverhaulConfig();
        }
        try {
            String raw = Files.readString(path);
            RodelOverhaulConfig parsed = GSON.fromJson(raw, RodelOverhaulConfig.class);
            return parsed != null ? parsed : new RodelOverhaulConfig();
        } catch (IOException | JsonSyntaxException e) {
            LOGGER.warn("Failed to load Rodel UI overhaul config from {}; using defaults", path, e);
            return new RodelOverhaulConfig();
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
