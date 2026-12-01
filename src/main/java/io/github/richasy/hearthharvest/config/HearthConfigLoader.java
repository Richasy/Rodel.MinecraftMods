package io.github.richasy.hearthharvest.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.github.richasy.hearthharvest.HearthAndHarvest;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads and persists {@link HearthConfig} from {@code config/hearthharvest-common.json}
 * with resilient fallback to defaults on corrupt or missing files.
 */
public final class HearthConfigLoader {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "hearthharvest-common.json";
    private static volatile HearthConfig current = HearthConfig.DEFAULTS;

    private HearthConfigLoader() {}

    /** Returns the active immutable configuration snapshot. */
    public static HearthConfig current() {
        return current;
    }

    /** Overrides the active configuration in-memory (intended for tests). */
    public static void overrideForTest(HearthConfig config) {
        current = config == null ? HearthConfig.DEFAULTS : config.validated();
    }

    /** Loads from the standard Fabric config directory, writing defaults if absent. */
    public static HearthConfig loadDefault() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        current = loadFrom(path);
        return current;
    }

    /** Loads and validates configuration from an explicit file path. */
    public static HearthConfig loadFrom(Path path) {
        if (!Files.exists(path)) {
            saveTo(path, HearthConfig.DEFAULTS);
            return HearthConfig.DEFAULTS;
        }
        try {
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            HearthConfig parsed = GSON.fromJson(raw, HearthConfig.class);
            if (parsed == null) {
                return HearthConfig.DEFAULTS;
            }
            return parsed.validated();
        } catch (IOException | JsonParseException ex) {
            HearthAndHarvest.LOGGER.warn("Failed to read {}, falling back to defaults: {}", path, ex.getMessage());
            return HearthConfig.DEFAULTS;
        }
    }

    /** Persists a configuration snapshot via UTF-8 JSON. */
    public static void saveTo(Path path, HearthConfig config) {
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, GSON.toJson(config.validated()) + "\n", StandardCharsets.UTF_8);
        } catch (IOException ex) {
            HearthAndHarvest.LOGGER.warn("Failed to save {}: {}", path, ex.getMessage());
        }
    }
}
