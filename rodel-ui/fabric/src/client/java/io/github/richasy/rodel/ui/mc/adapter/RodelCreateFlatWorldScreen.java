package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.worlds.CreateFlatWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateFlatWorldView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.PresetFlatWorldScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Thin Minecraft 26.3 Fabric client adapter extending {@link CreateFlatWorldScreen} so
 * {@link PresetFlatWorldScreen} and {@code PresetEditor} remain 100% natively compatible while
 * presenting the Living Game UI Superflat Generator customizer.
 */
public final class RodelCreateFlatWorldScreen extends CreateFlatWorldScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final Consumer<FlatLevelGeneratorSettings> settingsCallback;
    private @Nullable CreateFlatWorldState state;
    private boolean playedEntrance;

    public RodelCreateFlatWorldScreen(
        CreateWorldScreen parent,
        Consumer<FlatLevelGeneratorSettings> applySettings,
        FlatLevelGeneratorSettings generator
    ) {
        super(parent, applySettings, generator);
        this.settingsCallback = applySettings;
    }

    public static RodelCreateFlatWorldScreen fromVanilla(CreateFlatWorldScreen vanilla) {
        return new RodelCreateFlatWorldScreen(vanilla.parent, vanilla.applySettings, vanilla.settings());
    }

    public @Nullable CreateFlatWorldState state() {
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
            state.setRebuildHook(this::rebuildTreeInPlace);
        } else {
            refreshStateSnapshot();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = CreateFlatWorldView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            CreateFlatWorldView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parent)
            );
        }
    }

    @Override
    public void setConfig(FlatLevelGeneratorSettings config) {
        super.setConfig(config);
        refreshStateSnapshot();
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    public void onClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parent, "flat-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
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
            () -> "RodelCreateFlatWorldScreen · layers=" + settings().getLayersInfo().size(),
            (w, h) -> CreateFlatWorldView.compose(state, w, h)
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

    private CreateFlatWorldState buildState() {
        Snapshot snap = buildSnapshot(settings());
        return new CreateFlatWorldState(
            snap.biomeName(),
            snap.layers(),
            snap.totalHeight(),
            buildStrings(),
            this::removeLayerAt,
            this::openPresets,
            this::applyAndClose,
            this::onClose
        );
    }

    private void refreshStateSnapshot() {
        if (state == null) {
            return;
        }
        Snapshot snap = buildSnapshot(settings());
        state.updateSnapshot(snap.biomeName(), snap.layers(), snap.totalHeight());
    }

    private void rebuildTreeInPlace() {
        if (state == null) {
            return;
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        host.setTree(CreateFlatWorldView.compose(state, w, h));
    }

    private void removeLayerAt(int rawIndex) {
        playClickSound();
        FlatLevelGeneratorSettings current = settings();
        List<FlatLayerInfo> rawLayers = current.getLayersInfo();
        if (rawIndex < 0 || rawIndex >= rawLayers.size()) {
            return;
        }
        try {
            rawLayers.remove(rawIndex);
            current.updateLayers();
            refreshStateSnapshot();
        } catch (UnsupportedOperationException e) {
            List<FlatLayerInfo> copy = new ArrayList<>(rawLayers);
            copy.remove(rawIndex);
            FlatLevelGeneratorSettings updated = current.withBiomeAndLayers(
                copy,
                current.structureOverrides(),
                current.getBiome()
            );
            setConfig(updated);
        }
    }

    private void openPresets() {
        playClickSound();
        if (minecraft != null) {
            minecraft.gui.setScreen(new PresetFlatWorldScreen(this));
        }
    }

    private void applyAndClose() {
        playClickSound();
        settingsCallback.accept(settings());
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parent, "flat-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    private record Snapshot(String biomeName, List<CreateFlatWorldState.LayerEntry> layers, int totalHeight) {}

    private static Snapshot buildSnapshot(FlatLevelGeneratorSettings gen) {
        List<FlatLayerInfo> raw = gen.getLayersInfo();
        int[] bottomY = new int[raw.size()];
        int acc = 0;
        for (int i = 0; i < raw.size(); i++) {
            bottomY[i] = acc;
            acc += Math.max(0, raw.get(i).getHeight());
        }

        List<CreateFlatWorldState.LayerEntry> topDown = new ArrayList<>(raw.size());
        for (int i = raw.size() - 1; i >= 0; i--) {
            FlatLayerInfo info = raw.get(i);
            Block block = info.getBlockState().getBlock();
            Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
            int h = Math.max(1, info.getHeight());
            int yBot = bottomY[i];
            int yTop = yBot + h - 1;
            topDown.add(new CreateFlatWorldState.LayerEntry(
                i,
                resolveBlockIconItemId(block),
                block.getName().getString(),
                blockId.toString(),
                h,
                yBot,
                yTop
            ));
        }
        return new Snapshot(resolveBiomeName(gen.getBiome()), List.copyOf(topDown), acc);
    }

    static String resolveBlockIconItemId(Block block) {
        Item item = block.asItem();
        if (item == Items.AIR) {
            if (block == Blocks.WATER) {
                item = Items.WATER_BUCKET;
            } else if (block == Blocks.LAVA) {
                item = Items.LAVA_BUCKET;
            } else {
                return "";
            }
        }
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    static String resolveBiomeName(@Nullable Holder<Biome> biome) {
        if (biome == null) {
            return "Plains";
        }
        return biome.unwrapKey()
            .map(key -> {
                Identifier id = key.identifier();
                String langKey = id.toLanguageKey("biome");
                return Language.getInstance().has(langKey)
                    ? Component.translatable(langKey).getString()
                    : id.toString();
            })
            .orElse("Unknown");
    }

    private static CreateFlatWorldState.Strings buildStrings() {
        return new CreateFlatWorldState.Strings(
            tr("rodel_ui.flat.eyebrow"),
            tr("createWorld.customize.flat.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_CANCEL.getString(),
            CommonComponents.GUI_DONE.getString(),
            RodelBackdropScreen.cleanCaption(tr("createWorld.customize.presets")),
            tr("rodel_ui.flat.layers.title"),
            tr("rodel_ui.flat.layers.subtitle"),
            tr("rodel_ui.flat.summary.biome"),
            tr("rodel_ui.flat.summary.height"),
            tr("rodel_ui.flat.summary.layers"),
            tr("rodel_ui.flat.layer.thickness"),
            tr("rodel_ui.flat.layer.single"),
            tr("rodel_ui.flat.remove_tooltip"),
            tr("rodel_ui.flat.empty.title"),
            tr("rodel_ui.flat.empty.desc")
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
