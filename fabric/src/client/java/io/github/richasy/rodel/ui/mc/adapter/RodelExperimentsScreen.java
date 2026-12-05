package io.github.richasy.rodel.ui.mc.adapter;

import com.google.common.collect.Lists;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentsState;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentsStrings;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentsView;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.ExperimentsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link ExperimentsScreen} with the
 * frosted Rodel UI Experiments workbench.
 */
public final class RodelExperimentsScreen extends RodelBackdropScreen {
    private final Screen parentScreen;
    private final PackRepository packRepository;
    private final Consumer<PackRepository> output;
    private final Map<String, Pack> packsById = new LinkedHashMap<>();
    private final List<ExperimentsState.ExperimentOption> initialOptions = new ArrayList<>();

    private ExperimentsState state;

    private RodelExperimentsScreen(
        Screen parentScreen,
        PackRepository packRepository,
        Consumer<PackRepository> output,
        Object2BooleanMap<Pack> initialPacks
    ) {
        super(Component.translatable("selectWorld.experiments"), parentScreen);
        this.parentScreen = parentScreen;
        this.packRepository = packRepository;
        this.output = output;
        initialPacks.forEach((pack, enabled) -> {
            String id = pack.getId();
            packsById.put(id, pack);
            initialOptions.add(new ExperimentsState.ExperimentOption(
                id,
                ExperimentsScreen.getHumanReadableTitle(pack).getString(),
                pack.getDescription().getString(),
                enabled
            ));
        });
    }

    public static RodelExperimentsScreen fromVanilla(ExperimentsScreen vanilla) {
        return new RodelExperimentsScreen(
            vanilla.parent,
            vanilla.packRepository,
            vanilla.output,
            vanilla.packs
        );
    }

    public ExperimentsState state() {
        return state;
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new ExperimentsState(
                initialOptions,
                this::onClose,
                this::commitSelection,
                buildStrings()
            );
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = new ExperimentsState(
                initialOptions,
                this::onClose,
                this::commitSelection,
                buildStrings()
            );
        }
        return ExperimentsView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ExperimentsView.playEntrance(root, uiRoot().motion(), isHighContrast(), true);
    }

    @Override
    public void onClose() {
        playClickSound();
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void commitSelection(Map<String, Boolean> enabledById) {
        playClickSound();
        List<Pack> selected = new ArrayList<>(packRepository.getSelectedPacks());
        List<Pack> newlyEnabled = new ArrayList<>();
        for (Map.Entry<String, Pack> entry : packsById.entrySet()) {
            Pack pack = entry.getValue();
            selected.remove(pack);
            if (Boolean.TRUE.equals(enabledById.get(entry.getKey()))) {
                newlyEnabled.add(pack);
            }
        }
        selected.addAll(Lists.reverse(newlyEnabled));
        packRepository.setSelected(selected.stream().map(Pack::getId).toList());
        output.accept(packRepository);
    }

    private static ExperimentsStrings buildStrings() {
        return new ExperimentsStrings(
            tr("selectWorld.experiments"),
            tr("rodel_ui.worlds.experiments.eyebrow"),
            CommonComponents.GUI_BACK.getString(),
            tr("selectWorld.experiments"),
            tr("selectWorld.experiments.info"),
            tr("rodel_ui.worlds.experiments.group.title"),
            tr("rodel_ui.worlds.experiments.group.subtitle"),
            CommonComponents.OPTION_ON.getString(),
            CommonComponents.OPTION_OFF.getString(),
            tr("rodel_ui.worlds.experiments.empty.title"),
            tr("rodel_ui.worlds.experiments.empty.desc"),
            tr("rodel_ui.worlds.experiments.active_count"),
            CommonComponents.GUI_CANCEL.getString(),
            CommonComponents.GUI_DONE.getString()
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
