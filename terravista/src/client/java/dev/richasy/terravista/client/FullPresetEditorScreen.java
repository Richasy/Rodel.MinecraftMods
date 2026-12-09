package dev.richasy.terravista.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.registries.FTFRegistries;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import dev.richasy.terravista.worldgen.full.FullWorldSettings;
import dev.richasy.terravista.mixin.WorldDataPackAccessor;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldOptions;

public final class FullPresetEditorScreen extends Screen {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(FullPresetEditorScreen.class);
    private static final AtomicInteger NEXT_TEXTURE = new AtomicInteger();
    private final CreateWorldScreen parent;
    private final WorldCreationContext creation;
    private final PresetFiles files;
    private final MultiNoiseBiomeSource previewBiomes;
    private final Identifier textureId = TerraVista.id("preview/" + NEXT_TEXTURE.incrementAndGet());
    private final AtomicInteger request = new AtomicInteger();
    private final java.util.concurrent.ExecutorService previewWorker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "TerraVista-Preview");
        thread.setDaemon(true);
        return thread;
    });
    private boolean fileOptions;
    private Preset preset;
    private String seed;
    private String name;
    private int fileIndex = -1;
    private float centerX;
    private float centerZ;
    private float zoom = 16;
    private double yaw = Math.PI / 4;
    private boolean perspective = true;
    private TerrainPreview.Mode mode = TerrainPreview.Mode.LANDSCAPE;
    private TextureResources texture;
    private Component status = Component.empty();
    private boolean closed;
    private long previewAt;
    private int previewX;
    private int previewY;
    private int previewSize;

    public FullPresetEditorScreen(CreateWorldScreen parent, WorldCreationContext creation) {
        super(Component.translatable("terravista.editor.title"));
        this.parent = parent;
        this.creation = creation;
        name = Component.translatable("terravista.editor.default_name").getString();
        var generator = (NoiseBasedChunkGenerator) creation.selectedDimensions().dimensions().get(LevelStem.OVERWORLD).generator();
        var source = (FullBiomeSource) generator.getBiomeSource();
        preset = source.preset().value().copy();
        if (preset.world().properties.startingIsland) frameIslands();
        previewBiomes = (MultiNoiseBiomeSource) source.input();
        files = new PresetFiles(minecraft.gameDirectory.toPath());
        seed = parent.getUiState().getSeed();
        if (seed.isBlank()) seed = Long.toString(creation.options().seed());
        schedulePreview();
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        clearWidgets();

        int margin = 12;
        int leftWidth = Math.max(170, width / 2 - 20);
        previewX = margin + leftWidth + 14;
        previewY = 82;
        previewSize = Math.max(48, Math.min(width - previewX - margin, height - previewY - 68));

        addRenderableWidget(Button.builder(Component.translatable("terravista.editor.reset"), button -> resetPreset())
                .bounds(margin, 28, 105, 20).build());
        EditBox seedBox = new EditBox(font, margin + 111, 28, leftWidth - 111, 20, Component.translatable("terravista.editor.seed"));
        seedBox.setValue(seed);
        seedBox.setMaxLength(128);
        seedBox.setResponder(value -> { seed = value; schedulePreview(); });
        seedBox.setTooltip(Tooltip.create(Component.translatable("terravista.editor.seed")));
        addRenderableWidget(seedBox);
        var world = preset.world().properties;
        if (!fileOptions && preset.terrain().general.landscapeVersion == 1) {
            choice(margin, 55, leftWidth, "startingIsland", Component.translatable(world.startingIsland
                    ? "terravista.editor.start.island" : "terravista.editor.start.mainland"),
                    () -> world.startingIsland = !world.startingIsland);
            if (world.startingIsland) {
                choice(margin, 79, leftWidth, "startingIslandSize", enumLabel(world.startingIslandSize),
                        () -> world.startingIslandSize = next(world.startingIslandSize));
                choice(margin, 103, leftWidth, "islandLayout", enumLabel(world.islandLayout),
                        () -> world.islandLayout = next(world.islandLayout));
            }
        }
        addRenderableWidget(Button.builder(Component.translatable("terravista.editor.preset_files"), button -> {
            fileOptions = !fileOptions;
            rebuild();
        }).bounds(margin, height - (fileOptions ? 99 : 51), leftWidth, 20).build());
        if (fileOptions) addFileControls(margin, leftWidth);
        int rightWidth = width - previewX - margin;
        addRenderableWidget(Button.builder(Component.literal(perspective ? "3D" : "2D"), button -> {
            perspective = !perspective; schedulePreview(); rebuild();
        }).bounds(previewX, 28, 36, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("terravista.editor.mode." + mode.name().toLowerCase(Locale.ROOT)), button -> {
            mode = mode == TerrainPreview.Mode.LANDSCAPE ? TerrainPreview.Mode.BIOMES : TerrainPreview.Mode.LANDSCAPE;
            schedulePreview(); rebuild();
        }).bounds(previewX + 40, 28, Math.max(50, rightWidth - 40), 20).build());
        int zoomWidth = Math.min(40, (rightWidth - 8) / 3);
        addRenderableWidget(Button.builder(Component.literal("−"), button -> adjustZoom(2))
                .bounds(previewX, 54, zoomWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), button -> adjustZoom(0.5f))
                .bounds(previewX + zoomWidth + 4, 54, zoomWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("terravista.editor.recenter"), button -> {
            frameIslands();
            schedulePreview();
        }).bounds(previewX + 2*zoomWidth + 8, 54, rightWidth - 2*zoomWidth - 8, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(width - 172, height - 28, 76, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> apply())
                .bounds(width - 90, height - 28, 78, 20).build());
    }

    private void choice(int x, int y, int width, String setting, Component value, Runnable change) {
        String key = "terravista.upstream.gui.button." + setting;
        addRenderableWidget(Button.builder(Component.translatable(key).append(" · ").append(value), button -> {
            change.run();
            frameIslands();
            schedulePreview();
            rebuild();
        }).bounds(x, y, width, 20).tooltip(Tooltip.create(Component.translatable(key + ".tooltip"))).build());
    }

    private static <T extends Enum<T>> T next(T current) {
        T[] options = current.getDeclaringClass().getEnumConstants();
        return options[(current.ordinal() + 1) % options.length];
    }

    private static Component enumLabel(Enum<?> value) {
        return Component.translatable("terravista.editor.enum." + value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT)
                + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private void addFileControls(int margin, int leftWidth) {
        int nameWidth = (int)(leftWidth * 0.46);
        int fileButtonWidth = (leftWidth - nameWidth - 8) / 2;
        EditBox nameBox = new EditBox(font, margin, height - 77, nameWidth, 20,
                Component.translatable("terravista.editor.name"));
        nameBox.setValue(name);
        nameBox.setMaxLength(80);
        nameBox.setResponder(value -> name = value);
        addRenderableWidget(nameBox);
        addRenderableWidget(Button.builder(Component.translatable("terravista.editor.save"), button -> save(false))
                .bounds(margin + nameWidth + 4, height - 77, fileButtonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("terravista.editor.load"), button -> loadNext())
                .bounds(margin + nameWidth + fileButtonWidth + 8, height - 77, fileButtonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("terravista.editor.export"), button -> save(true))
                .bounds(margin, height - 51, leftWidth, 20)
                .tooltip(Tooltip.create(Component.translatable("terravista.editor.export_hint"))).build());
    }

    private void resetPreset() {
        var holder = creation.worldgenLoadContext().lookupOrThrow(FTFRegistries.PRESET)
                .getOrThrow(ResourceKey.create(FTFRegistries.PRESET, TerraVista.id("perfect_world")));
        preset = holder.value().copy();
        var id = holder.key().identifier();
        name = Component.translatable("generator." + id.getNamespace() + "." + id.getPath()).getString();
        frameIslands();
        schedulePreview();
        rebuild();
    }

    private void loadNext() {
        try {
            List<Path> saved = files.list();
            if (saved.isEmpty()) {
                status = Component.translatable("terravista.editor.drop_hint");
                return;
            }
            fileIndex = (fileIndex + 1) % saved.size();
            load(saved.get(fileIndex));
        } catch (Exception exception) {
            failure(exception);
        }
    }

    private void load(Path path) throws java.io.IOException {
        preset = files.load(path);
        name = path.getFileName().toString().replaceFirst("\\.json$", "");
        frameIslands();
        schedulePreview();
        rebuild();
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths.size() != 1) return;
        try {
            load(paths.getFirst());
        } catch (Exception exception) {
            failure(exception);
        }
    }

    private void save(boolean datapack) {
        try {
            Path path = datapack ? files.export(name, preset) : files.save(name, preset);
            status = Component.translatable("terravista.editor.saved", path.toString());
        } catch (Exception exception) {
            failure(exception);
        }
    }

    private void apply() {
        try {
            Preset snapshot = preset.copy();
            FullWorldSettings.validate(snapshot);
            parent.getUiState().setSeed(seed);
            var access = (WorldDataPackAccessor) parent;
            var packSettings = access.terravista$dataPackSettings(parent.getUiState().getSettings().dataConfiguration());
            if (packSettings == null) throw new IllegalStateException("Cannot create the world's data-pack directory");
            String filename = "terravista-draft-" + java.util.UUID.randomUUID() + ".zip";
            files.exportTo(packSettings.getFirst().resolve(filename), name, snapshot);
            var repository = packSettings.getSecond();
            repository.reload();
            for (String selected : List.copyOf(repository.getSelectedIds())) {
                if (selected.startsWith("file/terravista-draft-")) repository.removePack(selected);
            }
            if (!repository.addPack("file/" + filename)) throw new IllegalStateException("Cannot select the generated world preset");
            var state = parent.getUiState();
            var previousRegistries = state.getSettings().worldgenRegistries();
            String selectedSeed = seed;
            AtomicBoolean pending = new AtomicBoolean(true);
            state.addListener(updated -> {
                if (!pending.get() || updated.getSettings().worldgenRegistries() == previousRegistries) return;
                var custom = updated.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET)
                        .get(ResourceKey.create(Registries.WORLD_PRESET, TerraVista.id("full_custom")));
                if (custom.isPresent() && pending.getAndSet(false)) {
                    updated.setWorldType(new WorldCreationUiState.WorldTypeEntry(custom.get()));
                    updated.setSeed(selectedSeed);
                }
            });
            access.terravista$applyDataPacks(repository, false, configuration -> pending.set(false));
        } catch (Exception exception) {
            failure(exception);
        }
    }

    private void frameIslands() {
        var world=preset.world().properties;
        centerX=centerZ=0;
        zoom=world.startingIsland ? world.startingIslandSize.scale(world.islandLandformVersion) *
                (world.islandLayout==dev.richasy.terravista.terrain.landscape.SurvivalIsland.IslandLayout.ARCHIPELAGO ? 13 : 5) : 16;
    }

    private void adjustZoom(float factor) {
        zoom = Math.clamp(zoom * factor, 1, 128);
        schedulePreview();
    }

    private void schedulePreview() {
        request.incrementAndGet();
        previewAt = System.nanoTime() + 250_000_000;
    }

    @Override
    public void tick() {
        if (previewAt != 0 && System.nanoTime() >= previewAt) {
            previewAt = 0;
            renderPreview();
        }
    }

    private void renderPreview() {
        int token = request.get();
        Preset snapshot = preset.copy();
        long worldSeed = WorldOptions.parseSeed(seed).orElse(creation.options().seed());
        float x = centerX, z = centerZ, scale = zoom;
        boolean threeD = perspective;
        double rotation = yaw;
        var renderMode = mode;
        status = Component.translatable("terravista.editor.generating");
        previewWorker.submit(() -> {
            try {
                if (closed || request.get() != token) return;
                GeneratorContext context = GeneratorContext.makeUncached(snapshot, PresetNoiseData.createLookup(snapshot),
                        worldSeed, 3, 1, 2);
                var island = context.startingIsland();
                float previewCenterX = island == null ? x : x + island.centerX();
                float previewCenterZ = island == null ? z : z + island.centerZ();
                try (var tile = context.generator.generateZoomed(previewCenterX, previewCenterZ, scale, true,
                        () -> closed || request.get() != token).join()) {
                    NativeImage image = TerrainPreview.render(tile, context, previewBiomes, renderMode, threeD, rotation,
                            scale, previewCenterX, previewCenterZ);
                    minecraft.execute(() -> {
                        if (closed || request.get() != token) { image.close(); return; }
                        if (texture != null) {
                            minecraft.getTextureManager().release(textureId);
                            texture.close();
                        }
                        try (image) {
                            texture = TextureResources.from2dImage(() -> "Terra Vista terrain preview", image);
                        }
                        minecraft.getTextureManager().registerProvider(textureId, new ExternalTextureProvider(texture));
                        status = Component.translatable("terravista.editor.preview_ready", (int)previewCenterX, (int)previewCenterZ, (int)(128 * scale));
                    });
                }
            } catch (RuntimeException exception) {
                if (closed || request.get() != token) return;
                minecraft.execute(() -> {
                    if (!closed && request.get() == token) failure(exception instanceof CompletionException && exception.getCause() != null
                            ? exception.getCause() : exception);
                });
            }
        });
    }

    private void failure(Throwable exception) {
        LOGGER.error("Preset editor operation failed", exception);
        status = Component.translatable("terravista.editor.operation_failed");
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (x >= previewX && x <= previewX + previewSize && y >= previewY && y <= previewY + previewSize) {
            adjustZoom(vertical > 0 ? 0.5f : 2);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.x() >= previewX && event.x() <= previewX + previewSize
                && event.y() >= previewY && event.y() <= previewY + previewSize) {
            if (perspective) yaw += dx * 0.015;
            else {
                centerX -= (float)(dx * zoom * 128 / previewSize);
                centerZ -= (float)(dy * zoom * 128 / previewSize);
            }
            schedulePreview();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.centeredText(font, title, width / 2, 10, 0xffffffff);
        if (texture != null) graphics.blit(textureId, previewX, previewY,
                previewX + previewSize, previewY + previewSize, 0, 1, 0, 1);
        graphics.textWithWordWrap(font, status, previewX, previewY + previewSize + 5,
                Math.max(100, width - previewX - 12), 0xffd3dddd);
        if (fileOptions) graphics.text(font, font.plainSubstrByWidth(Component.translatable("terravista.editor.drop_hint").getString(),
                Math.max(0, width - 190)), 12, height - 22, 0xffaebbbb);
        super.extractRenderState(graphics);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        closed = true;
        request.incrementAndGet();
        previewWorker.shutdownNow();
        if (texture != null) {
            minecraft.getTextureManager().release(textureId);
            texture.close();
            texture = null;
        }
    }

}
