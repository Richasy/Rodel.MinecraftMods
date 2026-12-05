package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.worlds.CreateBuffetWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateBuffetWorldView;
import net.minecraft.client.gui.screens.CreateBuffetWorldScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link CreateBuffetWorldScreen}.
 */
public final class RodelCreateBuffetWorldScreen extends RodelBackdropScreen {
    private final @Nullable Screen parent;
    private final Consumer<Holder<Biome>> applySettings;
    private final Registry<Biome> biomes;
    private final @Nullable Holder<Biome> initialBiome;
    private final Map<String, Holder<Biome>> holdersById = new LinkedHashMap<>();
    private @Nullable CreateBuffetWorldState state;

    public RodelCreateBuffetWorldScreen(
        @Nullable Screen parent,
        Consumer<Holder<Biome>> applySettings,
        Registry<Biome> biomes,
        @Nullable Holder<Biome> initialBiome
    ) {
        super(Component.translatable("createWorld.customize.buffet.title"), parent);
        this.parent = parent;
        this.applySettings = applySettings;
        this.biomes = biomes;
        this.initialBiome = initialBiome;
    }

    public static RodelCreateBuffetWorldScreen fromVanilla(CreateBuffetWorldScreen vanilla) {
        return new RodelCreateBuffetWorldScreen(vanilla.parent, vanilla.applySettings, vanilla.biomes, vanilla.biome);
    }

    public @Nullable CreateBuffetWorldState state() {
        return state;
    }

    @Override
    protected void init() {
        state = buildState();
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return CreateBuffetWorldView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        CreateBuffetWorldView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(parent)
        );
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(parent, "buffet-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    private CreateBuffetWorldState buildState() {
        holdersById.clear();
        List<CreateBuffetWorldState.BiomeEntry> entries = new ArrayList<>();
        biomes.listElements().forEach(ref -> {
            Identifier id = ref.key().identifier();
            String idStr = id.toString();
            String langKey = id.toLanguageKey("biome");
            String displayName = Language.getInstance().has(langKey)
                ? Component.translatable(langKey).getString()
                : idStr;
            holdersById.put(idStr, ref);
            entries.add(new CreateBuffetWorldState.BiomeEntry(idStr, displayName, id.getNamespace()));
        });
        Collator collator = Collator.getInstance(Locale.getDefault());
        entries.sort((a, b) -> {
            int c = collator.compare(a.name(), b.name());
            return c != 0 ? c : a.id().compareTo(b.id());
        });

        String initialId = null;
        if (initialBiome != null) {
            initialId = initialBiome.unwrapKey().map(k -> k.identifier().toString()).orElse(null);
        }
        if (initialId == null && !entries.isEmpty()) {
            initialId = entries.getFirst().id();
        }

        return new CreateBuffetWorldState(
            entries,
            initialId,
            buildStrings(),
            this::applySelectedBiome,
            this::onClose
        );
    }

    private void applySelectedBiome(String biomeId) {
        playClickSound();
        Holder<Biome> selected = holdersById.get(biomeId);
        if (selected != null) {
            applySettings.accept(selected);
        }
        handoffFullscreenBlurReturn(parent, "buffet-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }

    private static CreateBuffetWorldState.Strings buildStrings() {
        return new CreateBuffetWorldState.Strings(
            tr("rodel_ui.buffet.eyebrow"),
            tr("createWorld.customize.buffet.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_CANCEL.getString(),
            CommonComponents.GUI_DONE.getString(),
            tr("rodel_ui.buffet.all_namespaces"),
            tr("rodel_ui.buffet.search_placeholder"),
            tr("rodel_ui.buffet.selected_prefix"),
            tr("rodel_ui.buffet.empty.title"),
            tr("rodel_ui.buffet.empty.desc")
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
