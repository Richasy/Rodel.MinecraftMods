package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentalDetailsState;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentalDetailsView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.ConfirmExperimentalFeaturesScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.flag.FeatureFlags;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Architectural experimental pack breakdown screen backing
 * {@link ConfirmExperimentalFeaturesScreen.DetailsScreen}.
 */
public final class RodelExperimentalDetailsScreen extends RodelBackdropScreen {
    private final @Nullable Screen parentScreen;
    private final Collection<Pack> enabledPacks;
    private ExperimentalDetailsState state;
    private boolean shortcutsRegistered;

    public RodelExperimentalDetailsScreen(
        @Nullable Screen parentScreen,
        @Nullable Collection<Pack> enabledPacks
    ) {
        super(Component.translatable("selectWorld.experimental.details.title"), parentScreen);
        this.parentScreen = parentScreen;
        this.enabledPacks = enabledPacks != null ? List.copyOf(enabledPacks) : List.of();
    }

    public static RodelExperimentalDetailsScreen fromVanilla(
        ConfirmExperimentalFeaturesScreen.DetailsScreen vanilla,
        @Nullable Screen fallbackParent
    ) {
        ConfirmExperimentalFeaturesScreen outer = extractOuter(vanilla);
        Screen returnTarget = outer != null ? outer : fallbackParent;
        Collection<Pack> packs = outer != null ? outer.enabledPacks : List.of();
        return new RodelExperimentalDetailsScreen(returnTarget, packs);
    }

    private static @Nullable ConfirmExperimentalFeaturesScreen extractOuter(
        ConfirmExperimentalFeaturesScreen.DetailsScreen vanilla
    ) {
        try {
            var field = ConfirmExperimentalFeaturesScreen.DetailsScreen.class.getDeclaredField("this$0");
            field.setAccessible(true);
            Object val = field.get(vanilla);
            return val instanceof ConfirmExperimentalFeaturesScreen outer ? outer : null;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    public ExperimentalDetailsState state() {
        return state;
    }

    @Override
    protected void init() {
        if (state == null) {
            state = buildState();
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return ExperimentalDetailsView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ExperimentalDetailsView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ExperimentalDetailsView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(parentScreen)
        );
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        handoffFullscreenBlurReturn(parentScreen, "experimental-details-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private ExperimentalDetailsState buildState() {
        List<ExperimentalDetailsState.PackDetail> details = new ArrayList<>();
        for (Pack pack : enabledPacks) {
            if (pack == null) {
                continue;
            }
            String missingFlags = FeatureFlags.printMissingFlags(
                FeatureFlags.VANILLA_SET,
                pack.getRequestedFeatures()
            );
            String flagsLine = missingFlags.isBlank()
                ? Component.translatable("rodel_ui.experimental.details.flags_none").getString()
                : Component.translatable("selectWorld.experimental.details.entry", missingFlags).getString();
            details.add(new ExperimentalDetailsState.PackDetail(
                pack.getId(),
                pack.getTitle().getString(),
                pack.getDescription().getString(),
                flagsLine
            ));
        }
        String countLabel = String.format(
            Component.translatable("rodel_ui.experimental.details.packs_count").getString(),
            details.size()
        );
        return new ExperimentalDetailsState(
            Component.translatable("rodel_ui.experimental.details.eyebrow").getString(),
            Component.translatable("selectWorld.experimental.details.title").getString(),
            CommonComponents.GUI_BACK.getString(),
            countLabel,
            Component.translatable("rodel_ui.experimental.details.empty").getString(),
            details,
            this::onClose
        );
    }
}
