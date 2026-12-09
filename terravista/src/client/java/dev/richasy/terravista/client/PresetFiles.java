package dev.richasy.terravista.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.worldgen.full.FullWorldSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.util.InclusiveRange;

public final class PresetFiles {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Path directory;

    public PresetFiles(Path gameDirectory) {
        directory = gameDirectory.toAbsolutePath().resolve("config\\terravista\\presets");
    }

    public Path directory() { return directory; }

    public List<Path> list() throws IOException {
        Files.createDirectories(directory);
        try (var files = Files.list(directory)) {
            return files.filter(path -> path.getFileName().toString().endsWith(".json")).sorted().toList();
        }
    }

    public Preset load(Path path) throws IOException {
        if (Files.size(path) > 1_048_576) throw new IOException("Preset exceeds 1 MiB");
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Preset preset = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
            FullWorldSettings.validate(preset);
            return preset;
        }
    }

    public Path save(String name, Preset preset) throws IOException {
        Path path = resolve(name, ".json");
        Preset snapshot = preset.copy();
        snapshot.presentation().updateLastModified();
        writeAtomic(path, GSON.toJson(Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, snapshot).getOrThrow()) + "\n");
        return path;
    }

    public Path export(String name, Preset preset) throws IOException {
        return exportTo(resolve(name, ".zip"), name, preset);
    }

    public Path exportTo(Path target, String name, Preset preset) throws IOException {
        FullWorldSettings.validate(preset);
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), "export-", ".tmp");
        JsonElement settings = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset.copy()).getOrThrow();
        try {
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temporary))) {
                var format = SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA);
                var pack = new PackMetadataSection(Component.literal("Terra Vista - " + name), new InclusiveRange<>(format, format));
                JsonObject metadata = new JsonObject();
                metadata.add("pack", PackMetadataSection.SERVER_TYPE.codec().encodeStart(JsonOps.INSTANCE, pack).getOrThrow());
                entry(zip, "pack.mcmeta", metadata);
                entry(zip, "data/terravista/dimension_type/full_custom.json", FullWorldSettings.dimension(preset));
                entry(zip, "data/terravista/worldgen/noise_settings/full_custom.json", FullWorldSettings.noise(preset, settings));
                JsonObject world = FullWorldSettings.vanilla("worldgen/world_preset/normal");
                JsonObject overworld = world.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld");
                overworld.addProperty("type", "terravista:full_custom");
                var generator = overworld.getAsJsonObject("generator");
                generator.addProperty("settings", "terravista:full_custom");
                generator.add("biome_source", FullWorldSettings.biomes(settings));
                entry(zip, "data/terravista/worldgen/world_preset/full_custom.json", world);
                JsonObject tag = new JsonObject();
                JsonArray values = new JsonArray();
                values.add("terravista:full_custom");
                tag.addProperty("replace", false);
                tag.add("values", values);
                entry(zip, "data/minecraft/tags/worldgen/world_preset/normal.json", tag);
            }
            replace(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return target;
    }

    private Path resolve(String name, String extension) throws IOException {
        String filename = name.trim();
        if (filename.isEmpty() || filename.equals(".") || filename.equals("..")
                || filename.chars().anyMatch(c -> c < 32 || "<>:\"/\\|?*".indexOf(c) >= 0)) {
            throw new IOException("Enter a valid preset file name");
        }
        Files.createDirectories(directory);
        Path target = directory.resolve(filename + extension).normalize();
        if (!target.getParent().equals(directory)) throw new IOException("Invalid preset path");
        return target;
    }

    private static void entry(ZipOutputStream zip, String path, JsonElement json) throws IOException {
        ZipEntry entry = new ZipEntry(path);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(GSON.toJson(json).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static void writeAtomic(Path path, String contents) throws IOException {
        Path temporary = Files.createTempFile(path.getParent(), "preset-", ".tmp");
        try {
            Files.writeString(temporary, contents, StandardCharsets.UTF_8);
            replace(temporary, path);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void replace(Path temporary, Path target) throws IOException {
        if (Files.exists(target)) Files.copy(target, target.resolveSibling(target.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
