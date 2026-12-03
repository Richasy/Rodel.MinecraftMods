package io.github.richasy.rodel.ui.mc.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.richasy.rodel.ui.core.theme.TokenOverrides;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

/**
 * Polls {@code config/rodel-ui-tokens.json} at low overhead (~2 Hz) so designers and modders
 * can live-edit corner radii, blur radii, accent colors, and reduced-motion flags without restarting Minecraft.
 */
public final class TokenHotReloader {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Tokens");
    private static final long POLL_INTERVAL_NANOS = 400_000_000L; // 400ms
    private static final Gson GSON = new Gson();

    private static volatile TokenOverrides current = TokenOverrides.EMPTY;
    private static FileTime lastModified;
    private static long lastCheckNanos;

    private TokenHotReloader() {}

    public static Path tokensPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("rodel-ui-tokens.json");
    }

    public static TokenOverrides poll() {
        long now = System.nanoTime();
        if (now - lastCheckNanos < POLL_INTERVAL_NANOS) {
            return current;
        }
        lastCheckNanos = now;
        Path path = tokensPath();
        if (!Files.isRegularFile(path)) {
            if (lastModified != null) {
                lastModified = null;
                current = TokenOverrides.EMPTY;
            }
            return current;
        }
        try {
            FileTime mtime = Files.getLastModifiedTime(path);
            if (mtime.equals(lastModified)) {
                return current;
            }
            lastModified = mtime;
            String raw = Files.readString(path);
            JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
            Float cornerRadius = obj.has("cornerRadius") ? obj.get("cornerRadius").getAsFloat() : null;
            Float acrylicBlur = obj.has("acrylicBlurRadius") ? obj.get("acrylicBlurRadius").getAsFloat() : null;
            Integer accentPrimary = parseHexColor(obj, "accentPrimary");
            Integer accentHover = parseHexColor(obj, "accentHover");
            Boolean reducedMotion = obj.has("reducedMotion") ? obj.get("reducedMotion").getAsBoolean() : null;
            current = new TokenOverrides(cornerRadius, acrylicBlur, accentPrimary, accentHover, reducedMotion);
            LOGGER.info("Hot-reloaded external design tokens from {}", path);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Ignoring malformed hot-reload token file {}", path, e);
        }
        return current;
    }

    private static Integer parseHexColor(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        String raw = obj.get(key).getAsString().strip();
        if (raw.startsWith("#")) {
            raw = raw.substring(1);
        }
        if (raw.length() == 6) {
            return (int) (0xFF000000L | Long.parseLong(raw, 16));
        }
        if (raw.length() == 8) {
            return (int) Long.parseLong(raw, 16);
        }
        return null;
    }

    public static void ensureSampleTemplate(boolean createIfMissing) {
        if (!createIfMissing) {
            return;
        }
        Path path = tokensPath();
        if (Files.exists(path)) {
            return;
        }
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(new JsonObject()));
        } catch (IOException ignored) {
            // Non-fatal optional helper.
        }
    }
}
