package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldStrings;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.worldselection.CreateWorldCallback;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Single-page flattened Create World Workbench extending {@link CreateWorldScreen} so
 * Minecraft's {@link PresetEditor}, {@link WorldCreationGameRulesScreen}, {@code PackSelectionScreen},
 * {@code ExperimentsScreen}, {@code WorldOpenFlows.confirmWorldCreation}, and third-party mods
 * remain 100% natively compatible without executing vanilla's 3-tab UI layout or rendering.
 */
public final class RodelCreateWorldScreen extends CreateWorldScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private final RodelScreenHost host = new RodelScreenHost();
    private final Map<String, WorldCreationUiState.WorldTypeEntry> worldTypesById = new LinkedHashMap<>();

    private CreateWorldState state;
    private boolean syncingFromUiState;
    private boolean playedEntrance;

    private RodelCreateWorldScreen(
        Minecraft minecraft,
        Runnable onClose,
        WorldCreationContext settings,
        Optional<ResourceKey<WorldPreset>> preset,
        OptionalLong seed,
        CreateWorldCallback createWorldCallback
    ) {
        super(minecraft, onClose, settings, preset, seed, createWorldCallback);
        getUiState().addListener(this::syncFromUiState);
    }

    /**
     * Opens a fresh Create World flow using Minecraft's native {@link CreateWorldScreen#openFresh}
     * bootstrap, which routes through {@code GuiMixin} into {@link #fromVanilla}.
     */
    public static void openFresh(Minecraft minecraft, Runnable onClose) {
        CreateWorldScreen.openFresh(minecraft, onClose);
    }

    /**
     * Wraps a freshly constructed vanilla {@link CreateWorldScreen} (from {@code openFresh} or
     * {@code createFromExisting}) while preserving its complete {@link WorldCreationContext},
     * recreated flags, temp datapack directory, callback, and {@link WorldCreationUiState}.
     */
    public static RodelCreateWorldScreen fromVanilla(Minecraft minecraft, CreateWorldScreen vanilla) {
        WorldCreationUiState src = vanilla.getUiState();
        WorldCreationUiState.WorldTypeEntry srcType = src.getWorldType();
        Optional<ResourceKey<WorldPreset>> presetKey = (srcType != null && srcType.preset() != null)
            ? srcType.preset().unwrapKey()
            : Optional.empty();
        OptionalLong initialSeed = src.getSeed().isEmpty()
            ? OptionalLong.empty()
            : WorldOptions.parseSeed(src.getSeed());

        RodelCreateWorldScreen screen = new RodelCreateWorldScreen(
            minecraft,
            vanilla.onClose,
            src.getSettings(),
            presetKey,
            initialSeed,
            vanilla.createWorldCallback
        );
        screen.recreated = vanilla.recreated;
        screen.tempDataPackDir = vanilla.tempDataPackDir;

        WorldCreationUiState dst = screen.getUiState();
        dst.setName(src.getName());
        dst.setGameMode(src.getGameMode());
        dst.setDifficulty(src.getDifficulty());
        if (vanilla.recreated || src.isAllowCommands() != dst.isAllowCommands()) {
            dst.setAllowCommands(src.isAllowCommands());
        }
        if (!src.getSeed().equals(dst.getSeed())) {
            dst.setSeed(src.getSeed());
        }
        dst.setGenerateStructures(src.isGenerateStructures());
        dst.setBonusChest(src.isBonusChest());
        dst.setGameRules(src.getGameRules());
        return screen;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public CreateWorldState state() {
        return state;
    }

    public void setThemeMode(ThemeMode mode) {
        if (mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(mode);
        saveConfigQuietly(cfg);
        if (state != null) {
            state.themeMode().set(mode);
        }
        host.transitionTheme(host.resolveTheme(minecraft, mode));
        if (state != null) {
            state.syncView();
        }
    }

    public void toggleTheme() {
        ThemeMode cur = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
        setThemeMode(cur == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK);
    }

    private ThemeMode preferredThemeMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        ThemeMode currentTheme = preferredThemeMode();
        if (state == null) {
            state = buildState(currentTheme);
        } else {
            syncFromUiState(getUiState());
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = CreateWorldView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, currentTheme), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            CreateWorldView.playEntrance(tree, host.uiRoot().motion(), isHighContrast());
        }
    }

    @Override
    public void repositionElements() {
        // Resize recalculation is handled automatically inside RodelScreenHost.render(...).
    }

    @Override
    protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                RodelBackdropScreen.requestLivingStylizedBackdrop(
                    host,
                    mouseX,
                    mouseY,
                    width,
                    height,
                    preferredThemeMode() == ThemeMode.LIGHT
                );
            } else {
                extractPanorama(graphics, partialTick);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            this::inspectorTelemetry,
            (w, h) -> CreateWorldView.compose(state, w, h)
        );
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape() && shouldCloseOnEsc()) {
            onClose();
            return true;
        }
        if (event.isConfirmation() && state != null && state.canCreateWorld()) {
            onCreate();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    private String inspectorTelemetry() {
        WorldCreationUiState ui = getUiState();
        return "RodelCreateWorldScreen · Mode: " + ui.getGameMode()
            + " · Folder: " + ui.getTargetFolder()
            + " · Theme: " + preferredThemeMode();
    }

    private CreateWorldState buildState(ThemeMode themeMode) {
        WorldCreationUiState ui = getUiState();
        List<CreateWorldState.WorldTypeOption> worldTypes = collectWorldTypes(ui);
        String activeTypeId = resolveWorldTypeId(ui.getWorldType());
        int packCount = countActiveDataPacks(ui);

        return new CreateWorldState(
            ui.getName(),
            ui.getTargetFolder(),
            toModeId(ui.getGameMode()),
            toDifficultyId(ui.getDifficulty()),
            ui.isAllowCommands(),
            ui.getSeed(),
            activeTypeId,
            worldTypes,
            ui.getPresetEditor() != null,
            ui.isGenerateStructures(),
            ui.isBonusChest(),
            ui.isHardcore(),
            ui.isDebug(),
            packCount,
            true,
            themeMode,
            this::applyWorldName,
            this::applyGameMode,
            this::applyDifficulty,
            this::applyAllowCommands,
            this::applySeed,
            this::applyWorldType,
            this::applyGenerateStructures,
            this::applyBonusChest,
            this::onClose,
            this::toggleTheme,
            this::openPresetCustomizer,
            this::openGameRules,
            this::openDataPacks,
            this::openExperiments,
            this::createWorldNow,
            buildLocalizedStrings()
        );
    }

    private void syncFromUiState(WorldCreationUiState ui) {
        if (state == null || syncingFromUiState) {
            return;
        }
        syncingFromUiState = true;
        try {
            List<CreateWorldState.WorldTypeOption> options = collectWorldTypes(ui);
            state.worldName().set(ui.getName());
            state.targetFolder().set(ui.getTargetFolder());
            state.gameMode().set(toModeId(ui.getGameMode()));
            state.difficulty().set(toDifficultyId(ui.getDifficulty()));
            state.allowCommands().set(ui.isAllowCommands());
            state.seed().set(ui.getSeed());
            state.worldTypes().set(options);
            state.worldTypeId().set(resolveWorldTypeId(ui.getWorldType()));
            state.hasPresetCustomizer().set(ui.getPresetEditor() != null);
            state.generateStructures().set(ui.isGenerateStructures());
            state.bonusChest().set(ui.isBonusChest());
            state.hardcoreLocked().set(ui.isHardcore());
            state.debugMode().set(ui.isDebug());
            state.dataPackCount().set(countActiveDataPacks(ui));
            state.syncView();
        } finally {
            syncingFromUiState = false;
        }
    }

    private void applyWorldName(String name) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setName(name);
    }

    private void applyGameMode(String modeId) {
        if (syncingFromUiState) {
            return;
        }
        WorldCreationUiState.SelectedGameMode mode = switch (modeId) {
            case CreateWorldState.MODE_HARDCORE -> WorldCreationUiState.SelectedGameMode.HARDCORE;
            case CreateWorldState.MODE_CREATIVE -> WorldCreationUiState.SelectedGameMode.CREATIVE;
            default -> WorldCreationUiState.SelectedGameMode.SURVIVAL;
        };
        getUiState().setGameMode(mode);
    }

    private void applyDifficulty(String difficultyId) {
        if (syncingFromUiState) {
            return;
        }
        Difficulty diff = switch (difficultyId) {
            case CreateWorldState.DIFFICULTY_PEACEFUL -> Difficulty.PEACEFUL;
            case CreateWorldState.DIFFICULTY_EASY -> Difficulty.EASY;
            case CreateWorldState.DIFFICULTY_HARD -> Difficulty.HARD;
            default -> Difficulty.NORMAL;
        };
        getUiState().setDifficulty(diff);
    }

    private void applyAllowCommands(boolean allowed) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setAllowCommands(allowed);
    }

    private void applySeed(String seed) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setSeed(seed);
    }

    private void applyWorldType(String typeId) {
        if (syncingFromUiState) {
            return;
        }
        WorldCreationUiState.WorldTypeEntry entry = worldTypesById.get(typeId);
        if (entry != null) {
            getUiState().setWorldType(entry);
        }
    }

    private void applyGenerateStructures(boolean generate) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setGenerateStructures(generate);
    }

    private void applyBonusChest(boolean bonus) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setBonusChest(bonus);
    }

    private void openPresetCustomizer() {
        if (minecraft == null) {
            return;
        }
        WorldCreationUiState ui = getUiState();
        PresetEditor editor = ui.getPresetEditor();
        if (editor != null) {
            minecraft.gui.setScreen(editor.createEditScreen(this, ui.getSettings()));
        }
    }

    private void openGameRules() {
        if (minecraft == null) {
            return;
        }
        WorldCreationUiState ui = getUiState();
        minecraft.gui.setScreen(new WorldCreationGameRulesScreen(
            ui.getGameRules().copy(ui.getSettings().dataConfiguration().enabledFeatures()),
            opt -> {
                minecraft.gui.setScreen(this);
                opt.ifPresent(ui::setGameRules);
            }
        ));
    }

    private void openDataPacks() {
        WorldDataConfiguration dataConfig = getUiState().getSettings().dataConfiguration();
        openDataPackSelectionScreen(dataConfig);
    }

    private void openExperiments() {
        WorldDataConfiguration dataConfig = getUiState().getSettings().dataConfiguration();
        openExperimentsScreen(dataConfig);
    }

    private void createWorldNow() {
        if (state != null && state.canCreateWorld()) {
            onCreate();
        }
    }

    private List<CreateWorldState.WorldTypeOption> collectWorldTypes(WorldCreationUiState ui) {
        worldTypesById.clear();
        List<CreateWorldState.WorldTypeOption> options = new ArrayList<>();
        List<WorldCreationUiState.WorldTypeEntry> rawList = ui.getNormalPresetList();
        if (rawList.isEmpty()) {
            rawList = ui.getAltPresetList();
        }
        for (WorldCreationUiState.WorldTypeEntry entry : rawList) {
            addWorldTypeOption(entry, options);
        }
        WorldCreationUiState.WorldTypeEntry active = ui.getWorldType();
        if (active != null && !worldTypesById.containsKey(resolveWorldTypeId(active))) {
            addWorldTypeOption(active, options);
        }
        return List.copyOf(options);
    }

    private void addWorldTypeOption(
        WorldCreationUiState.WorldTypeEntry entry,
        List<CreateWorldState.WorldTypeOption> out
    ) {
        String id = resolveWorldTypeId(entry);
        if (worldTypesById.containsKey(id)) {
            return;
        }
        worldTypesById.put(id, entry);
        boolean hasCustomizer = entry.preset() != null
            && PresetEditor.EDITORS.containsKey(entry.preset().unwrapKey());
        out.add(new CreateWorldState.WorldTypeOption(
            id,
            entry.describePreset().getString(),
            hasCustomizer,
            entry.isAmplified()
        ));
    }

    private static String resolveWorldTypeId(WorldCreationUiState.WorldTypeEntry entry) {
        if (entry == null || entry.preset() == null) {
            return "custom";
        }
        return entry.preset()
            .unwrapKey()
            .map(key -> key.identifier().toString())
            .orElse("custom");
    }

    private static int countActiveDataPacks(WorldCreationUiState ui) {
        WorldDataConfiguration cfg = ui.getSettings().dataConfiguration();
        return cfg.dataPacks().getEnabled().size();
    }

    private static String toModeId(WorldCreationUiState.SelectedGameMode mode) {
        if (mode == null) {
            return CreateWorldState.MODE_SURVIVAL;
        }
        return switch (mode) {
            case HARDCORE -> CreateWorldState.MODE_HARDCORE;
            case CREATIVE -> CreateWorldState.MODE_CREATIVE;
            case DEBUG -> CreateWorldState.MODE_DEBUG;
            case SURVIVAL -> CreateWorldState.MODE_SURVIVAL;
        };
    }

    private static String toDifficultyId(Difficulty difficulty) {
        if (difficulty == null) {
            return CreateWorldState.DIFFICULTY_NORMAL;
        }
        return switch (difficulty) {
            case PEACEFUL -> CreateWorldState.DIFFICULTY_PEACEFUL;
            case EASY -> CreateWorldState.DIFFICULTY_EASY;
            case HARD -> CreateWorldState.DIFFICULTY_HARD;
            case NORMAL -> CreateWorldState.DIFFICULTY_NORMAL;
        };
    }

    private static CreateWorldStrings buildLocalizedStrings() {
        return new CreateWorldStrings(
            tr("selectWorld.create"),
            tr("gui.cancel"),
            tr("rodel_ui.worlds.folder_path"),
            tr("rodel_ui.theme.light"),
            tr("rodel_ui.theme.dark"),
            tr("options.on"),
            tr("options.off"),
            tr("rodel_ui.create_world.core.title"),
            tr("rodel_ui.create_world.core.subtitle"),
            tr("selectWorld.enterName"),
            tr("selectWorld.newWorld"),
            tr("rodel_ui.worlds.rename.empty_error"),
            tr("selectWorld.gameMode"),
            tr("selectWorld.gameMode.survival"),
            tr("selectWorld.gameMode.hardcore"),
            tr("selectWorld.gameMode.creative"),
            tr("selectWorld.gameMode.debug"),
            tr("selectWorld.gameMode.survival.info"),
            tr("selectWorld.gameMode.hardcore.info"),
            tr("selectWorld.gameMode.creative.info"),
            tr("selectWorld.gameMode.debug.info"),
            tr("options.difficulty"),
            tr("rodel_ui.create_world.difficulty.desc"),
            tr("rodel_ui.create_world.difficulty.hardcore_locked"),
            tr("options.difficulty.peaceful"),
            tr("options.difficulty.easy"),
            tr("options.difficulty.normal"),
            tr("options.difficulty.hard"),
            tr("selectWorld.allowCommands"),
            tr("selectWorld.allowCommands.info"),
            tr("rodel_ui.create_world.commands.hardcore_locked"),
            tr("rodel_ui.create_world.generation.title"),
            tr("rodel_ui.create_world.generation.subtitle"),
            tr("selectWorld.enterSeed"),
            tr("selectWorld.seedInfo"),
            tr("rodel_ui.create_world.seed.random"),
            tr("selectWorld.mapType"),
            tr("rodel_ui.create_world.world_type.desc"),
            tr("selectWorld.customizeType"),
            tr("selectWorld.mapFeatures"),
            tr("selectWorld.mapFeatures.info"),
            tr("selectWorld.bonusItems"),
            tr("rodel_ui.create_world.bonus_chest.desc"),
            tr("rodel_ui.create_world.summary.title"),
            tr("rodel_ui.create_world.summary.subtitle"),
            tr("selectWorld.enterName"),
            tr("rodel_ui.create_world.summary.folder"),
            tr("selectWorld.gameMode"),
            tr("options.difficulty"),
            tr("selectWorld.allowCommands"),
            tr("selectWorld.mapType"),
            tr("rodel_ui.create_world.summary.seed"),
            tr("selectWorld.dataPacks"),
            tr("rodel_ui.create_world.summary.datapacks_count"),
            tr("rodel_ui.create_world.advanced.title"),
            tr("selectWorld.gameRules"),
            tr("rodel_ui.create_world.advanced.gamerules.desc"),
            tr("selectWorld.dataPacks"),
            tr("rodel_ui.create_world.advanced.datapacks.desc"),
            tr("selectWorld.experiments"),
            tr("rodel_ui.create_world.advanced.experiments.desc"),
            tr("rodel_ui.create_world.advanced.configure"),
            tr("selectWorld.create"),
            tr("rodel_ui.settings.combo.filter_placeholder")
        );
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI config", e);
        }
    }
}
