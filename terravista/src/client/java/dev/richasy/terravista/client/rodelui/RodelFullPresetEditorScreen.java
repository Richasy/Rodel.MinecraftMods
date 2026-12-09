package dev.richasy.terravista.client.rodelui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.client.PresetFiles;
import dev.richasy.terravista.client.TerrainPreview;
import dev.richasy.terravista.mixin.WorldDataPackAccessor;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.registries.FTFRegistries;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import dev.richasy.terravista.worldgen.full.FullWorldSettings;
import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.render.TextureRegistry;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldOptions;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rodel UI architectural preset editor for Terra Vista worlds, offering live interactive
 * 2D/3D terrain previews across all seven diagnostic layers, starting-island controls,
 * and JSON / datapack preset management.
 */
public final class RodelFullPresetEditorScreen extends RodelScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger(RodelFullPresetEditorScreen.class);
    private static final AtomicInteger NEXT_TEXTURE = new AtomicInteger();

    private final CreateWorldScreen createWorldParent;
    private final WorldCreationContext creation;
    private final PresetFiles files;
    private final MultiNoiseBiomeSource previewBiomes;
    private final int textureSerial = NEXT_TEXTURE.incrementAndGet();
    private final Identifier textureId = TerraVista.id("rodel_preview/" + textureSerial);
    private final String textureKey = "terravista:rodel_preview/" + textureSerial;
    private final AtomicInteger request = new AtomicInteger();
    private final ExecutorService previewWorker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "TerraVista-RodelPreview");
        thread.setDaemon(true);
        return thread;
    });

    private Preset preset;
    private String seed;
    private String name;
    private boolean fileOptions;
    private int fileIndex = -1;
    private float centerX;
    private float centerZ;
    private float zoom = 16f;
    private double yaw = Math.PI / 4.0;
    private boolean perspective = true;
    private TerrainPreview.Mode mode = TerrainPreview.Mode.LANDSCAPE;
    private @Nullable TextureResources texture;
    private @Nullable TextureHandle textureHandle;
    private Component status = Component.empty();
    private boolean closed;
    private long previewAt;

    private @Nullable TerrainPreviewNode previewNode;
    private @Nullable DynamicLabel statusLabel;
    private @Nullable DynamicLabel scaleTelemetryLabel;
    private @Nullable Badge modeBadge;
    private @Nullable TextInput seedInput;

    public RodelFullPresetEditorScreen(CreateWorldScreen parent, WorldCreationContext creation) {
        super(Component.translatable("terravista.editor.title"), parent);
        this.createWorldParent = parent;
        this.creation = creation;
        this.name = tr("terravista.editor.default_name");
        var generator = (NoiseBasedChunkGenerator) creation.selectedDimensions().dimensions().get(LevelStem.OVERWORLD).generator();
        var source = (FullBiomeSource) generator.getBiomeSource();
        this.preset = source.preset().value().copy();
        if (preset.world().properties.startingIsland) {
            frameIslands();
        }
        this.previewBiomes = (MultiNoiseBiomeSource) source.input();
        this.files = new PresetFiles(Minecraft.getInstance().gameDirectory.toPath());
        this.seed = parent.getUiState().getSeed();
        if (this.seed.isBlank()) {
            this.seed = Long.toString(creation.options().seed());
        }
        schedulePreview();
    }

    public TerrainPreview.Mode previewMode() {
        return mode;
    }

    public void setPreviewMode(TerrainPreview.Mode nextMode) {
        if (nextMode != null && nextMode != mode) {
            mode = nextMode;
            schedulePreview();
            rebuildTree();
        }
    }

    public boolean isPerspective() {
        return perspective;
    }

    public void setPerspective(boolean nextPerspective) {
        if (nextPerspective != perspective) {
            perspective = nextPerspective;
            schedulePreview();
            rebuildTree();
        }
    }

    public boolean isPreviewReady() {
        return textureHandle != null;
    }

    @Override
    protected String inspectorTelemetry() {
        return "TerraVista · " + (perspective ? "3D" : "2D") + " · " + mode.name()
            + " · zoom=" + String.format(Locale.ROOT, "%.1f", zoom);
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 960f || logicalHeight < 560f;
        float outerMarginX = compact ? 16f : 36f;
        float outerMarginY = compact ? 14f : 28f;
        float panelW = Math.max(540f, Math.min(1080f, logicalWidth - outerMarginX * 2f));
        float panelH = Math.max(380f, Math.min(680f, logicalHeight - outerMarginY * 2f));
        float pad = compact ? 14f : 20f;
        float leftWidth = Math.max(248f, Math.min(380f, panelW * (compact ? 0.43f : 0.40f)));

        Box root = Ui.box()
            .id("tv-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER);

        // Header row with inline back button beside display title
        BevelButton backBtn = Ui.iconButton(IconId.ARROW_LEFT, CommonComponents.GUI_BACK.getString())
            .id("tv-back")
            .flat(true)
            .size(32f, 32f)
            .shrink(0f)
            .onClick(this::onClose);

        Label titleLabel = Ui.label(tr("terravista.editor.title"))
            .id("tv-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(compact ? 18f : 21f)
            .color(UiTheme::ink)
            .shrink(1f)
            .minWidth(0f);

        Badge activeModeBadge = Ui.badge(formatModeBadgeText(), Badge.Tone.NEUTRAL)
            .id("tv-mode-badge")
            .icon(IconId.COMPASS);
        this.modeBadge = activeModeBadge;

        Box headerRow = Ui.row()
            .id("tv-header")
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .shrink(0f)
            .children(backBtn, titleLabel, Ui.spacer(), activeModeBadge);

        // Left column: Seed, Starting Landscape, and Collapsible Preset Files
        List<UiNode<?>> leftChildren = new ArrayList<>();

        leftChildren.add(sectionTitle(tr("terravista.editor.seed")));

        TextInput seedBox = Ui.textInput(seed)
            .id("tv-seed-input")
            .placeholder(tr("terravista.editor.seed"))
            .maxLength(128)
            .height(32f)
            .grow(1f)
            .minWidth(0f)
            .onChange(value -> {
                seed = value;
                schedulePreview();
            });
        this.seedInput = seedBox;

        BevelButton randomSeedBtn = Ui.iconButton(IconId.REFRESH, "Randomize seed")
            .id("tv-seed-random")
            .size(32f, 32f)
            .shrink(0f)
            .onClick(() -> {
                seed = Long.toString(ThreadLocalRandom.current().nextLong());
                if (this.seedInput != null) {
                    this.seedInput.text(seed);
                }
                schedulePreview();
            });

        leftChildren.add(
            Ui.row()
                .widthPercent(1f)
                .gap(6f)
                .alignItems(FlexAlign.CENTER)
                .children(seedBox, randomSeedBtn)
        );

        leftChildren.add(
            Ui.button(tr("terravista.editor.reset"))
                .id("tv-reset-world")
                .leadingIcon(IconId.RESET)
                .height(30f)
                .fontSize(12.5f)
                .widthPercent(1f)
                .onClick(this::resetPreset)
        );

        var world = preset.world().properties;
        if (preset.terrain().general.landscapeVersion == 1) {
            leftChildren.add(Ui.divider().widthPercent(1f));
            leftChildren.add(sectionTitle(tr("terravista.upstream.gui.button.startingIsland")));

            SegmentedControl<Boolean> startModeControl = Ui.segmented(
                List.of(
                    new SegmentedControl.Item<>(Boolean.FALSE, tr("terravista.editor.start.mainland"), null, true, tr("terravista.upstream.gui.button.startingIsland.tooltip")),
                    new SegmentedControl.Item<>(Boolean.TRUE, tr("terravista.editor.start.island"), null, true, tr("terravista.upstream.gui.button.startingIsland.tooltip"))
                ),
                world.startingIsland
            )
                .id("tv-starting-island")
                .height(32f)
                .fontSize(12f)
                .widthPercent(1f)
                .onChange(enabled -> {
                    boolean next = Boolean.TRUE.equals(enabled);
                    if (world.startingIsland != next) {
                        world.startingIsland = next;
                        frameIslands();
                        schedulePreview();
                        rebuildTree();
                    }
                });
            leftChildren.add(startModeControl);

            if (world.startingIsland) {
                leftChildren.add(fieldLabel(tr("terravista.upstream.gui.button.startingIslandSize")));
                List<SegmentedControl.Item<SurvivalIsland.IslandSize>> sizeItems = new ArrayList<>();
                for (SurvivalIsland.IslandSize sizeOpt : SurvivalIsland.IslandSize.values()) {
                    sizeItems.add(SegmentedControl.Item.of(sizeOpt, enumLabel(sizeOpt)));
                }
                leftChildren.add(
                    Ui.segmented(sizeItems, world.startingIslandSize)
                        .id("tv-island-size")
                        .height(30f)
                        .fontSize(11.5f)
                        .widthPercent(1f)
                        .onChange(selected -> {
                            world.startingIslandSize = selected;
                            frameIslands();
                            schedulePreview();
                        })
                );

                leftChildren.add(fieldLabel(tr("terravista.upstream.gui.button.islandLayout")));
                List<SegmentedControl.Item<SurvivalIsland.IslandLayout>> layoutItems = new ArrayList<>();
                for (SurvivalIsland.IslandLayout layoutOpt : SurvivalIsland.IslandLayout.values()) {
                    layoutItems.add(SegmentedControl.Item.of(layoutOpt, enumLabel(layoutOpt)));
                }
                leftChildren.add(
                    Ui.segmented(layoutItems, world.islandLayout)
                        .id("tv-island-layout")
                        .height(30f)
                        .fontSize(11.5f)
                        .widthPercent(1f)
                        .onChange(selected -> {
                            world.islandLayout = selected;
                            frameIslands();
                            schedulePreview();
                        })
                );
            }
        }

        // Collapsible Preset Files section
        leftChildren.add(Ui.divider().widthPercent(1f));
        leftChildren.add(
            Ui.button(tr("terravista.editor.preset_files"))
                .id("tv-files-toggle")
                .leadingIcon(IconId.FOLDER)
                .trailingIcon(fileOptions ? IconId.CHEVRON_UP : IconId.CHEVRON_DOWN)
                .alignLeft(true)
                .flat(true)
                .height(30f)
                .fontSize(12.5f)
                .widthPercent(1f)
                .onClick(() -> {
                    fileOptions = !fileOptions;
                    rebuildTree();
                })
        );

        if (fileOptions) {
            TextInput nameInput = Ui.textInput(name)
                .id("tv-preset-name")
                .placeholder(tr("terravista.editor.name"))
                .maxLength(80)
                .height(30f)
                .widthPercent(1f)
                .onChange(value -> name = value);

            BevelButton saveBtn = Ui.button(tr("terravista.editor.save"))
                .id("tv-save-json")
                .leadingIcon(IconId.SAVE)
                .height(30f)
                .fontSize(12f)
                .grow(1f)
                .minWidth(0f)
                .onClick(() -> save(false));

            BevelButton loadBtn = Ui.button(tr("terravista.editor.load"))
                .id("tv-load-json")
                .leadingIcon(IconId.FOLDER_OPEN)
                .height(30f)
                .fontSize(12f)
                .grow(1f)
                .minWidth(0f)
                .onClick(this::loadNext);

            BevelButton exportBtn = Ui.button(tr("terravista.editor.export"))
                .id("tv-export-zip")
                .leadingIcon(IconId.PACK)
                .tooltip(tr("terravista.editor.export_hint"))
                .height(30f)
                .fontSize(12f)
                .widthPercent(1f)
                .onClick(() -> save(true));

            Label dropHint = Ui.label(tr("terravista.editor.drop_hint"))
                .id("tv-drop-hint")
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(11f)
                .color(UiTheme::muted)
                .widthPercent(1f);

            leftChildren.add(nameInput);
            leftChildren.add(Ui.row().widthPercent(1f).gap(6f).children(saveBtn, loadBtn));
            leftChildren.add(exportBtn);
            leftChildren.add(dropHint);
        }

        Box leftContent = Ui.column()
            .widthPercent(1f)
            .gap(8f)
            .padding(0f, 0f, 6f, 0f)
            .children(leftChildren);

        ScrollArea leftColumn = Ui.scrollArea()
            .id("tv-left-scroll")
            .width(leftWidth)
            .heightPercent(1f)
            .shrink(0f)
            .children(leftContent);

        // Right column: Preview Toolbar + Interactive 256x256 TerrainPreviewNode + Status telemetry
        SegmentedControl<Boolean> projectionControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(Boolean.FALSE, "2D"),
                SegmentedControl.Item.of(Boolean.TRUE, "3D")
            ),
            perspective
        )
            .id("tv-projection")
            .height(32f)
            .width(92f)
            .fontSize(12f)
            .shrink(0f)
            .onChange(nextPerspective -> {
                perspective = nextPerspective;
                updateTelemetryLabels();
                schedulePreview();
            });

        List<ComboBox.Item<TerrainPreview.Mode>> modeItems = new ArrayList<>();
        for (TerrainPreview.Mode m : TerrainPreview.Mode.values()) {
            modeItems.add(ComboBox.Item.of(m, modeLabel(m), iconForMode(m)));
        }
        ComboBox<TerrainPreview.Mode> modeCombo = Ui.comboBox(modeItems, mode)
            .id("tv-mode-combo")
            .height(32f)
            .fontSize(12f)
            .minWidth(120f)
            .grow(1f)
            .onChange(nextMode -> {
                mode = nextMode;
                updateTelemetryLabels();
                schedulePreview();
            });

        BevelButton zoomOutBtn = Ui.iconButton(IconId.SUBTRACT, "Zoom out")
            .id("tv-zoom-out")
            .size(32f, 32f)
            .shrink(0f)
            .onClick(() -> adjustZoom(2f));

        BevelButton zoomInBtn = Ui.iconButton(IconId.ADD, "Zoom in")
            .id("tv-zoom-in")
            .size(32f, 32f)
            .shrink(0f)
            .onClick(() -> adjustZoom(0.5f));

        BevelButton recenterBtn = Ui.iconButton(IconId.LOCATE, tr("terravista.editor.recenter"))
            .id("tv-recenter")
            .size(32f, 32f)
            .shrink(0f)
            .onClick(() -> {
                frameIslands();
                updateTelemetryLabels();
                schedulePreview();
            });

        Box previewToolbar = Ui.row()
            .id("tv-preview-toolbar")
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .shrink(0f)
            .children(projectionControl, modeCombo, zoomOutBtn, zoomInBtn, recenterBtn);

        TerrainPreviewNode previewFrame = new TerrainPreviewNode()
            .id("tv-preview-canvas")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(140f);
        this.previewNode = previewFrame;

        DynamicLabel liveStatus = Ui.dynamicLabel(formatStatusText())
            .id("tv-status")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .color(UiTheme::muted)
            .widthPercent(1f)
            .shrink(0f);
        this.statusLabel = liveStatus;

        Box rightColumn = Ui.column()
            .id("tv-right-col")
            .grow(1f)
            .minWidth(0f)
            .heightPercent(1f)
            .gap(8f)
            .children(previewToolbar, previewFrame, liveStatus);

        Box bodyRow = Ui.row()
            .id("tv-body")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .gap(compact ? 12f : 18f)
            .children(leftColumn, rightColumn);

        // Footer: Telemetry on left, Primary Done (left) + Secondary Cancel (right)
        DynamicLabel scaleReadout = Ui.dynamicLabel(formatScaleReadout())
            .id("tv-scale-readout")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(UiTheme::muted)
            .shrink(1f)
            .minWidth(0f);
        this.scaleTelemetryLabel = scaleReadout;

        BevelButton doneBtn = Ui.accentButton(CommonComponents.GUI_DONE.getString())
            .id("tv-done")
            .leadingIcon(IconId.CHECK)
            .height(34f)
            .minWidth(108f)
            .fontSize(13f)
            .shrink(0f)
            .onClick(this::apply);

        BevelButton cancelBtn = Ui.button(CommonComponents.GUI_CANCEL.getString())
            .id("tv-cancel")
            .height(34f)
            .minWidth(94f)
            .fontSize(13f)
            .shrink(0f)
            .onClick(this::onClose);

        Box footerRow = Ui.row()
            .id("tv-footer")
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .shrink(0f)
            .children(scaleReadout, Ui.spacer(), doneBtn, cancelBtn);

        SurfacePanel panel = Ui.panel()
            .id("tv-panel")
            .acrylic(true)
            .elevatedShadow(true)
            .topCrownBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTICAL_CHART, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(t -> t.containers().cartographyTeal(), t -> t.containers().brassGold())
            .column()
            .size(panelW, panelH)
            .padding(pad, pad, pad, compact ? 12f : 16f)
            .gap(compact ? 10f : 12f)
            .children(
                headerRow,
                Ui.divider().widthPercent(1f),
                bodyRow,
                Ui.divider().widthPercent(1f),
                footerRow
            );

        return root.children(panel);
    }

    private static Label sectionTitle(String text) {
        return Ui.label(text)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12.5f)
            .color(UiTheme::ink)
            .widthPercent(1f);
    }

    private static Label fieldLabel(String text) {
        return Ui.label(text)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .color(UiTheme::muted)
            .widthPercent(1f);
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String enumLabel(Enum<?> value) {
        return Component.translatable(
            "terravista.editor.enum."
                + value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT)
                + "." + value.name().toLowerCase(Locale.ROOT)
        ).getString();
    }

    private static String modeLabel(TerrainPreview.Mode value) {
        return Component.translatable("terravista.editor.mode." + value.name().toLowerCase(Locale.ROOT)).getString();
    }

    private static IconId iconForMode(TerrainPreview.Mode m) {
        return switch (m) {
            case LANDSCAPE -> IconId.WORLD;
            case TERRAIN -> IconId.MOUNTAIN;
            case HEIGHT -> IconId.SLIDERS;
            case BIOMES -> IconId.COMPASS;
            case TEMPERATURE -> IconId.FLAME;
            case MOISTURE -> IconId.WEATHER_RAIN;
            case RIVERS -> IconId.WATER_DROP;
        };
    }

    private String formatModeBadgeText() {
        return (perspective ? "3D" : "2D") + " · " + modeLabel(mode);
    }

    private String formatStatusText() {
        String raw = status.getString();
        return raw.replace('\n', ' ').replaceAll("\\s+", " ").trim();
    }

    private String formatScaleReadout() {
        return String.format(
            Locale.ROOT,
            "%s · %d×%d",
            perspective ? "3D" : "2D",
            Math.round(128f * zoom),
            Math.round(128f * zoom)
        );
    }

    private void updateTelemetryLabels() {
        if (modeBadge != null) {
            modeBadge.text(formatModeBadgeText());
        }
        if (statusLabel != null) {
            statusLabel.setDynamicText(formatStatusText());
        }
        if (scaleTelemetryLabel != null) {
            scaleTelemetryLabel.setDynamicText(formatScaleReadout());
        }
    }

    private void resetPreset() {
        var holder = creation.worldgenLoadContext().lookupOrThrow(FTFRegistries.PRESET)
            .getOrThrow(ResourceKey.create(FTFRegistries.PRESET, TerraVista.id("perfect_world")));
        preset = holder.value().copy();
        var id = holder.key().identifier();
        name = Component.translatable("generator." + id.getNamespace() + "." + id.getPath()).getString();
        frameIslands();
        schedulePreview();
        rebuildTree();
    }

    private void loadNext() {
        try {
            List<Path> saved = files.list();
            if (saved.isEmpty()) {
                status = Component.translatable("terravista.editor.drop_hint");
                updateTelemetryLabels();
                return;
            }
            fileIndex = (fileIndex + 1) % saved.size();
            load(saved.get(fileIndex));
        } catch (Exception exception) {
            failure(exception);
        }
    }

    private void load(Path path) throws IOException {
        preset = files.load(path);
        name = path.getFileName().toString().replaceFirst("\\.json$", "");
        frameIslands();
        schedulePreview();
        rebuildTree();
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths.size() != 1) {
            return;
        }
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
            updateTelemetryLabels();
        } catch (Exception exception) {
            failure(exception);
        }
    }

    private void apply() {
        try {
            Preset snapshot = preset.copy();
            FullWorldSettings.validate(snapshot);
            createWorldParent.getUiState().setSeed(seed);
            var access = (WorldDataPackAccessor) createWorldParent;
            var packSettings = access.terravista$dataPackSettings(
                createWorldParent.getUiState().getSettings().dataConfiguration()
            );
            if (packSettings == null) {
                throw new IllegalStateException("Cannot create the world's data-pack directory");
            }
            String filename = "terravista-draft-" + java.util.UUID.randomUUID() + ".zip";
            files.exportTo(packSettings.getFirst().resolve(filename), name, snapshot);
            var repository = packSettings.getSecond();
            repository.reload();
            for (String selected : List.copyOf(repository.getSelectedIds())) {
                if (selected.startsWith("file/terravista-draft-")) {
                    repository.removePack(selected);
                }
            }
            if (!repository.addPack("file/" + filename)) {
                throw new IllegalStateException("Cannot select the generated world preset");
            }
            var state = createWorldParent.getUiState();
            var previousRegistries = state.getSettings().worldgenRegistries();
            String selectedSeed = seed;
            AtomicBoolean pending = new AtomicBoolean(true);
            state.addListener(updated -> {
                if (!pending.get() || updated.getSettings().worldgenRegistries() == previousRegistries) {
                    return;
                }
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
        var world = preset.world().properties;
        centerX = 0f;
        centerZ = 0f;
        zoom = world.startingIsland
            ? world.startingIslandSize.scale(world.islandLandformVersion)
                * (world.islandLayout == SurvivalIsland.IslandLayout.ARCHIPELAGO ? 13f : 5f)
            : 16f;
    }

    private void adjustZoom(float factor) {
        zoom = Math.clamp(zoom * factor, 1f, 128f);
        updateTelemetryLabels();
        schedulePreview();
    }

    private void schedulePreview() {
        request.incrementAndGet();
        previewAt = System.nanoTime() + 180_000_000L;
    }

    @Override
    public void tick() {
        super.tick();
        if (previewAt != 0L && System.nanoTime() >= previewAt) {
            previewAt = 0L;
            renderPreview();
        }
    }

    private void renderPreview() {
        int token = request.get();
        Preset snapshot = preset.copy();
        long worldSeed = WorldOptions.parseSeed(seed).orElse(creation.options().seed());
        float x = centerX;
        float z = centerZ;
        float scale = zoom;
        boolean threeD = perspective;
        double rotation = yaw;
        TerrainPreview.Mode renderMode = mode;
        status = Component.translatable("terravista.editor.generating");
        updateTelemetryLabels();
        Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
        previewWorker.submit(() -> {
            try {
                if (closed || request.get() != token) {
                    return;
                }
                GeneratorContext context = GeneratorContext.makeUncached(
                    snapshot,
                    PresetNoiseData.createLookup(snapshot),
                    worldSeed,
                    3,
                    1,
                    2
                );
                var island = context.startingIsland();
                float previewCenterX = island == null ? x : x + island.centerX();
                float previewCenterZ = island == null ? z : z + island.centerZ();
                try (var tile = context.generator.generateZoomed(
                    previewCenterX,
                    previewCenterZ,
                    scale,
                    true,
                    () -> closed || request.get() != token
                ).join()) {
                    NativeImage image = TerrainPreview.render(
                        tile,
                        context,
                        previewBiomes,
                        renderMode,
                        threeD,
                        rotation,
                        scale,
                        previewCenterX,
                        previewCenterZ
                    );
                    mc.execute(() -> {
                        if (closed || request.get() != token) {
                            image.close();
                            return;
                        }
                        if (texture != null) {
                            mc.getTextureManager().release(textureId);
                            texture.close();
                        }
                        try (image) {
                            texture = TextureResources.from2dImage(() -> "Terra Vista Rodel terrain preview", image);
                        }
                        mc.getTextureManager().registerProvider(textureId, new ExternalTextureProvider(texture));
                        TextureRegistry.register(textureKey, textureId);
                        textureHandle = new TextureHandle(textureKey, TerrainPreview.IMAGE_SIZE, TerrainPreview.IMAGE_SIZE);
                        status = Component.translatable(
                            "terravista.editor.preview_ready",
                            (int) previewCenterX,
                            (int) previewCenterZ,
                            (int) (128f * scale)
                        );
                        updateTelemetryLabels();
                        if (previewNode != null) {
                            previewNode.invalidatePreview();
                        }
                    });
                }
            } catch (RuntimeException exception) {
                if (closed || request.get() != token) {
                    return;
                }
                mc.execute(() -> {
                    if (!closed && request.get() == token) {
                        failure(
                            exception instanceof CompletionException && exception.getCause() != null
                                ? exception.getCause()
                                : exception
                        );
                    }
                });
            }
        });
    }

    private void failure(Throwable exception) {
        LOGGER.error("Terra Vista Rodel preset editor operation failed", exception);
        status = Component.translatable("terravista.editor.operation_failed");
        updateTelemetryLabels();
    }

    @Override
    public void removed() {
        closed = true;
        request.incrementAndGet();
        previewWorker.shutdownNow();
        TextureRegistry.unregister(textureKey);
        textureHandle = null;
        if (texture != null) {
            Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
            mc.getTextureManager().release(textureId);
            texture.close();
            texture = null;
        }
        super.removed();
    }

    private final class TerrainPreviewNode extends UiNode<TerrainPreviewNode> {
        private boolean dragging;
        private float lastDragX;
        private float lastDragY;

        private void invalidatePreview() {
            markVisualDirty();
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (button != 0) {
                return false;
            }
            dragging = true;
            lastDragX = x;
            lastDragY = y;
            return true;
        }

        @Override
        public boolean onPointerDrag(float x, float y, int button) {
            if (!dragging || button != 0) {
                return false;
            }
            float dx = x - lastDragX;
            float dy = y - lastDragY;
            lastDragX = x;
            lastDragY = y;
            if (Math.abs(dx) < 0.01f && Math.abs(dy) < 0.01f) {
                return true;
            }
            Rect r = bounds();
            float side = Math.max(64f, Math.min(r.width(), r.height()) - 12f);
            if (perspective) {
                yaw += dx * 0.012;
            } else {
                centerX -= dx * zoom * 128f / side;
                centerZ -= dy * zoom * 128f / side;
            }
            schedulePreview();
            return true;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button == 0 && dragging) {
                dragging = false;
                return true;
            }
            return false;
        }

        @Override
        public boolean onScroll(float x, float y, double deltaX, double deltaY) {
            if (Math.abs(deltaY) < 0.0001) {
                return false;
            }
            adjustZoom(deltaY > 0 ? 0.5f : 2f);
            return true;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int bg = theme.semantics().inputSurface();
            int accent = theme.isHighContrast() ? theme.focus() : theme.containers().cartographyTeal();
            int border = isHovered() || dragging ? accent : ColorUtil.withAlpha(theme.edge(), 0.85f);
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.INSET, theme.bevelHighlight(), theme.bevelShadow(), 0);

            if (!theme.isHighContrast()) {
                int bracketCol = ColorUtil.withAlpha(accent, isHovered() || dragging ? 0.90f : 0.56f);
                float bl = 10f;
                float bt = 1.5f;
                canvas.surface(new Rect(r.x() + 2f, r.y() + 2f, bl, bt), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(r.x() + 2f, r.y() + 2f, bt, bl), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(r.right() - 2f - bl, r.y() + 2f, bl, bt), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(r.right() - 2f - bt, r.y() + 2f, bt, bl), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(r.x() + 2f, r.bottom() - 2f - bt, bl, bt), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(r.x() + 2f, r.bottom() - 2f - bl, bt, bl), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(r.right() - 2f - bl, r.bottom() - 2f - bt, bl, bt), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(r.right() - 2f - bt, r.bottom() - 2f - bl, bt, bl), 0f, bracketCol, bracketCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float inset = 6f;
            float availW = Math.max(1f, r.width() - inset * 2f);
            float availH = Math.max(1f, r.height() - inset * 2f);
            float square = Math.min(availW, availH);
            float sx = r.x() + (r.width() - square) * 0.5f;
            float sy = r.y() + (r.height() - square) * 0.5f;
            Rect imgRect = new Rect(sx, sy, square, square);

            TextureHandle handle = textureHandle;
            if (handle != null) {
                canvas.texture(imgRect, handle, ColorUtil.OPAQUE_WHITE);
                canvas.surface(imgRect, 0f, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.72f), BevelStyle.FLAT, 0, 0, 0);
            } else {
                float iconSize = 26f;
                canvas.icon(
                    IconId.COMPASS,
                    r.x() + (r.width() - iconSize) * 0.5f,
                    r.y() + r.height() * 0.5f - iconSize - 4f,
                    iconSize,
                    theme.muted(),
                    false
                );
                canvas.text(
                    tr("terravista.editor.generating"),
                    r.x() + 12f,
                    r.y() + r.height() * 0.5f + 6f,
                    Math.max(0f, r.width() - 24f),
                    FontRole.UI_REGULAR,
                    12f,
                    theme.muted(),
                    DrawCommand.TextAlign.CENTER,
                    true
                );
            }
        }
    }
}
