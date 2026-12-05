package io.github.richasy.seemore.fabric.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lightweight, human-editable configuration for SeeMore stored at {@code config/seemore.properties}.
 */
public final class SeeMoreConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-Config");

    private volatile boolean enabled = true;
    private volatile int lodRenderDistanceChunks = 128;
    private volatile int maxLodLevel = 5;
    private volatile float baseLodSplitDistanceBlocks = 384.0f;
    private volatile float fadeMarginBlocks = 24.0f;
    private volatile boolean diskPersistenceEnabled = true;
    private volatile boolean autoImportAnvilOnJoin = false;
    private volatile int meshWorkerThreads =
            Math.max(2, Math.min(6, Runtime.getRuntime().availableProcessors() / 2));
    private volatile boolean hizOcclusionEnabled = true;
    private volatile boolean meshShaderEnabled = true;
    private volatile Path backingFile;

    // Optional runtime overrides (<= 0 means automatic vanilla-distance matching)
    private volatile float overrideVanillaFadeStartBlocks = -1.0f;
    private volatile float overrideVanillaFadeEndBlocks = -1.0f;

    public static SeeMoreConfig loadOrCreate(Path configDir) {
        SeeMoreConfig cfg = new SeeMoreConfig();
        Path file = configDir.resolve("seemore.properties");
        cfg.backingFile = file;
        if (Files.exists(file)) {
            Properties props = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
                cfg.enabled = parseBool(props, "enabled", cfg.enabled);
                cfg.lodRenderDistanceChunks = clampInt(
                        parseInt(props, "lodRenderDistanceChunks", cfg.lodRenderDistanceChunks), 16, 512);
                cfg.maxLodLevel = clampInt(parseInt(props, "maxLodLevel", cfg.maxLodLevel), 1, 5);
                cfg.baseLodSplitDistanceBlocks = clampFloat(
                        parseFloat(props, "baseLodSplitDistanceBlocks", cfg.baseLodSplitDistanceBlocks),
                        128.0f,
                        1024.0f);
                cfg.fadeMarginBlocks =
                        clampFloat(parseFloat(props, "fadeMarginBlocks", cfg.fadeMarginBlocks), 4.0f, 128.0f);
                cfg.diskPersistenceEnabled = parseBool(props, "diskPersistenceEnabled", cfg.diskPersistenceEnabled);
                cfg.autoImportAnvilOnJoin = parseBool(props, "autoImportAnvilOnJoin", cfg.autoImportAnvilOnJoin);
                cfg.meshWorkerThreads = clampInt(
                        parseInt(props, "meshWorkerThreads", cfg.meshWorkerThreads),
                        1,
                        Math.max(2, Runtime.getRuntime().availableProcessors()));
                cfg.hizOcclusionEnabled = parseBool(props, "hizOcclusionEnabled", cfg.hizOcclusionEnabled);
                cfg.meshShaderEnabled = parseBool(props, "meshShaderEnabled", cfg.meshShaderEnabled);
            } catch (IOException e) {
                LOGGER.warn("Failed reading {}, using defaults: {}", file, e.getMessage());
            }
        } else {
            cfg.save(file);
        }
        return cfg;
    }

    public void saveIfConfigured() {
        Path file = backingFile;
        if (file != null) {
            save(file);
        }
    }

    public void save(Path file) {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Properties props = new Properties();
            props.setProperty("enabled", Boolean.toString(enabled));
            props.setProperty("lodRenderDistanceChunks", Integer.toString(lodRenderDistanceChunks));
            props.setProperty("maxLodLevel", Integer.toString(maxLodLevel));
            props.setProperty("baseLodSplitDistanceBlocks", Float.toString(baseLodSplitDistanceBlocks));
            props.setProperty("fadeMarginBlocks", Float.toString(fadeMarginBlocks));
            props.setProperty("diskPersistenceEnabled", Boolean.toString(diskPersistenceEnabled));
            props.setProperty("autoImportAnvilOnJoin", Boolean.toString(autoImportAnvilOnJoin));
            props.setProperty("meshWorkerThreads", Integer.toString(meshWorkerThreads));
            props.setProperty("hizOcclusionEnabled", Boolean.toString(hizOcclusionEnabled));
            props.setProperty("meshShaderEnabled", Boolean.toString(meshShaderEnabled));
            try (OutputStream out = Files.newOutputStream(file)) {
                props.store(out, "SeeMore pure-Vulkan LOD engine configuration");
            }
        } catch (IOException e) {
            LOGGER.warn("Failed saving {}: {}", file, e.getMessage());
        }
    }

    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int lodRenderDistanceChunks() {
        return lodRenderDistanceChunks;
    }

    public void setLodRenderDistanceChunks(int chunks) {
        this.lodRenderDistanceChunks = clampInt(chunks, 16, 512);
    }

    public float lodRenderDistanceBlocks() {
        return lodRenderDistanceChunks * 16.0f;
    }

    public int maxLodLevel() {
        return maxLodLevel;
    }

    public void setMaxLodLevel(int maxLodLevel) {
        this.maxLodLevel = clampInt(maxLodLevel, 1, 5);
    }

    public float baseLodSplitDistanceBlocks() {
        return baseLodSplitDistanceBlocks;
    }

    public void setBaseLodSplitDistanceBlocks(float blocks) {
        this.baseLodSplitDistanceBlocks = clampFloat(blocks, 64.0f, 1024.0f);
    }

    public float fadeMarginBlocks() {
        return fadeMarginBlocks;
    }

    public void setFadeMarginBlocks(float blocks) {
        this.fadeMarginBlocks = clampFloat(blocks, 0.0f, 128.0f);
    }

    public boolean diskPersistenceEnabled() {
        return diskPersistenceEnabled;
    }

    public void setDiskPersistenceEnabled(boolean diskPersistenceEnabled) {
        this.diskPersistenceEnabled = diskPersistenceEnabled;
    }

    public boolean autoImportAnvilOnJoin() {
        return autoImportAnvilOnJoin;
    }

    public void setAutoImportAnvilOnJoin(boolean autoImportAnvilOnJoin) {
        this.autoImportAnvilOnJoin = autoImportAnvilOnJoin;
    }

    public int meshWorkerThreads() {
        return meshWorkerThreads;
    }

    public boolean hizOcclusionEnabled() {
        return hizOcclusionEnabled;
    }

    public void setHizOcclusionEnabled(boolean enabled) {
        this.hizOcclusionEnabled = enabled;
    }

    public boolean meshShaderEnabled() {
        return meshShaderEnabled;
    }

    public void setMeshShaderEnabled(boolean enabled) {
        this.meshShaderEnabled = enabled;
    }

    public float overrideVanillaFadeStartBlocks() {
        return overrideVanillaFadeStartBlocks;
    }

    public float overrideVanillaFadeEndBlocks() {
        return overrideVanillaFadeEndBlocks;
    }

    public void setVanillaFadeOverride(float startBlocks, float endBlocks) {
        this.overrideVanillaFadeStartBlocks = startBlocks;
        this.overrideVanillaFadeEndBlocks = endBlocks;
    }

    public void clearVanillaFadeOverride() {
        this.overrideVanillaFadeStartBlocks = -1.0f;
        this.overrideVanillaFadeEndBlocks = -1.0f;
    }

    private static boolean parseBool(Properties props, String key, boolean def) {
        String v = props.getProperty(key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    private static int parseInt(Properties props, String key, int def) {
        String v = props.getProperty(key);
        if (v == null) {
            return def;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException ignored) {
            return def;
        }
    }

    private static float parseFloat(Properties props, String key, float def) {
        String v = props.getProperty(key);
        if (v == null) {
            return def;
        }
        try {
            return Float.parseFloat(v.trim());
        } catch (NumberFormatException ignored) {
            return def;
        }
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clampFloat(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
