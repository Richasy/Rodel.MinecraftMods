package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.worlds.PresetFlatWorldState;
import io.github.richasy.rodel.ui.screens.worlds.PresetFlatWorldView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.PresetFlatWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FlatLevelGeneratorPresetTags;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorPreset;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Thin Minecraft 26.3 Fabric client adapter extending {@link PresetFlatWorldScreen} for Superflat
 * preset selection and shareable preset code editing.
 */
public final class RodelPresetFlatWorldScreen extends PresetFlatWorldScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final CreateFlatWorldScreen flatParent;
    private @Nullable PresetFlatWorldState state;
    private boolean playedEntrance;

    public RodelPresetFlatWorldScreen(CreateFlatWorldScreen parent) {
        super(parent);
        this.flatParent = parent;
    }

    public static RodelPresetFlatWorldScreen fromVanilla(PresetFlatWorldScreen vanilla) {
        return new RodelPresetFlatWorldScreen(vanilla.parent);
    }

    public @Nullable PresetFlatWorldState state() {
        return state;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildState();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = PresetFlatWorldView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            PresetFlatWorldView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(flatParent)
            );
        }
    }

    @Override
    public void resize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    @Override
    public void onClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), flatParent, "flat-presets-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(flatParent);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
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
                extractPanorama(graphics);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelPresetFlatWorldScreen · presets=" + (state != null ? state.presets().size() : 0),
            (w, h) -> PresetFlatWorldView.compose(state, w, h)
        );
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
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
        if (event.isEscape()) {
            onClose();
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

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private PresetFlatWorldState buildState() {
        FlatLevelGeneratorSettings current = flatParent.settings();
        String initialCode = safeSaveCode(current);
        List<PresetFlatWorldState.PresetEntry> entries = collectPresets();
        return new PresetFlatWorldState(
            initialCode,
            entries,
            buildStrings(),
            this::applyPresetCode,
            this::onClose
        );
    }

    private List<PresetFlatWorldState.PresetEntry> collectPresets() {
        List<PresetFlatWorldState.PresetEntry> out = new ArrayList<>();
        WorldCreationContext worldCtx = resolveWorldCreationContext();
        RegistryAccess registries = worldCtx != null
            ? worldCtx.worldgenLoadContext()
            : (minecraft != null && minecraft.level != null ? minecraft.level.registryAccess() : RegistryAccess.EMPTY);
        FeatureFlagSet enabledFeatures = worldCtx != null
            ? worldCtx.dataConfiguration().enabledFeatures()
            : FeatureFlags.VANILLA_SET;

        Optional<Registry<FlatLevelGeneratorPreset>> presetRegOpt = registries.lookup(Registries.FLAT_LEVEL_GENERATOR_PRESET);
        if (presetRegOpt.isEmpty()) {
            return out;
        }
        Registry<FlatLevelGeneratorPreset> presetReg = presetRegOpt.get();
        for (Holder<FlatLevelGeneratorPreset> holder : presetReg.getTagOrEmpty(FlatLevelGeneratorPresetTags.VISIBLE)) {
            FlatLevelGeneratorPreset preset = holder.value();
            boolean experimentalDisabled = preset.settings().getLayersInfo().stream()
                .map(layer -> layer.getBlockState().getBlock())
                .anyMatch(block -> !block.isEnabled(enabledFeatures));
            if (experimentalDisabled) {
                continue;
            }
            String id = holder.unwrapKey().map(k -> k.identifier().toString()).orElse("unknown");
            String name = holder.unwrapKey()
                .map(k -> Component.translatable(k.identifier().toLanguageKey("flat_world_preset")).getString())
                .orElse(PresetFlatWorldScreen.UNKNOWN_PRESET.getString());
            String iconItemId = BuiltInRegistries.ITEM.getKey(preset.displayItem().value()).toString();
            String biomeName = RodelCreateFlatWorldScreen.resolveBiomeName(preset.settings().getBiome());
            String layerSummary = formatLayerSummary(preset.settings().getLayersInfo());
            String code = safeSaveCode(preset.settings());
            out.add(new PresetFlatWorldState.PresetEntry(id, name, iconItemId, biomeName, layerSummary, code));
        }
        return List.copyOf(out);
    }

    private void applyPresetCode(String code) {
        playClickSound();
        WorldCreationContext worldCtx = resolveWorldCreationContext();
        RegistryAccess registries = worldCtx != null
            ? worldCtx.worldgenLoadContext()
            : (minecraft != null && minecraft.level != null ? minecraft.level.registryAccess() : null);
        if (registries != null) {
            FeatureFlagSet enabledFeatures = worldCtx != null
                ? worldCtx.dataConfiguration().enabledFeatures()
                : FeatureFlags.VANILLA_SET;
            HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK).filterFeatures(enabledFeatures);
            HolderGetter<Biome> biomes = registries.lookupOrThrow(Registries.BIOME);
            HolderGetter<StructureSet> structures = registries.lookupOrThrow(Registries.STRUCTURE_SET);
            HolderGetter<PlacedFeature> features = registries.lookupOrThrow(Registries.PLACED_FEATURE);
            FlatLevelGeneratorSettings parsed = PresetFlatWorldScreen.fromString(
                blocks,
                biomes,
                structures,
                features,
                code,
                flatParent.settings()
            );
            flatParent.setConfig(parsed);
        }
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), flatParent, "flat-presets-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(flatParent);
        }
    }

    private @Nullable WorldCreationContext resolveWorldCreationContext() {
        if (flatParent != null && flatParent.parent != null && flatParent.parent.getUiState() != null) {
            return flatParent.parent.getUiState().getSettings();
        }
        return null;
    }

    private static String safeSaveCode(FlatLevelGeneratorSettings settings) {
        try {
            return PresetFlatWorldScreen.save(settings);
        } catch (Exception e) {
            return "";
        }
    }

    private static String formatLayerSummary(List<FlatLayerInfo> layers) {
        if (layers.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = layers.size() - 1; i >= 0; i--) {
            FlatLayerInfo layer = layers.get(i);
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(layer.getHeight())
                .append("× ")
                .append(layer.getBlockState().getBlock().getName().getString());
        }
        return sb.toString();
    }

    private static PresetFlatWorldState.Strings buildStrings() {
        return new PresetFlatWorldState.Strings(
            tr("rodel_ui.flat_presets.eyebrow"),
            tr("createWorld.customize.presets.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_CANCEL.getString(),
            tr("createWorld.customize.presets.select"),
            tr("rodel_ui.flat_presets.code.title"),
            tr("rodel_ui.flat_presets.code.subtitle"),
            tr("rodel_ui.flat_presets.search_placeholder"),
            tr("rodel_ui.flat_presets.copy"),
            tr("rodel_ui.flat_presets.copied"),
            tr("rodel_ui.flat_presets.status"),
            tr("rodel_ui.buffet.empty.title"),
            tr("rodel_ui.buffet.empty.desc")
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
