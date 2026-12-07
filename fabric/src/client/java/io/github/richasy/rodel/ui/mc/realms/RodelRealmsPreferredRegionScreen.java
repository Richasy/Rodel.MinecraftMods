package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.RealmsRegion;
import com.mojang.realmsclient.dto.RegionSelectionPreference;
import com.mojang.realmsclient.dto.ServiceQuality;
import com.mojang.realmsclient.gui.screens.configuration.RealmsPreferredRegionSelectionScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsSettingsTab;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import io.github.richasy.rodel.ui.screens.realms.RealmsPreferredRegionState;
import io.github.richasy.rodel.ui.screens.realms.RealmsPreferredRegionView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Rodel adapter for {@link RealmsPreferredRegionSelectionScreen}.
 */
public final class RodelRealmsPreferredRegionScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private static final String AUTO_PLAYER_ID = "AUTO_PLAYER";
    private static final String AUTO_OWNER_ID = "AUTO_OWNER";

    private final @Nullable Screen parentScreen;
    private final BiConsumer<RegionSelectionPreference, @Nullable RealmsRegion> applySettings;
    private final Map<RealmsRegion, ServiceQuality> qualityMap;
    private final RealmsSettingsTab.RegionSelection initialSelection;
    private @Nullable RealmsPreferredRegionState state;
    private boolean shortcutsRegistered;

    public RodelRealmsPreferredRegionScreen(
        @Nullable Screen parentScreen,
        BiConsumer<RegionSelectionPreference, @Nullable RealmsRegion> applySettings,
        Map<RealmsRegion, ServiceQuality> qualityMap,
        RealmsSettingsTab.RegionSelection initialSelection
    ) {
        super(Component.translatable("mco.configure.world.region_preference.title"), parentScreen);
        this.parentScreen = parentScreen;
        this.applySettings = applySettings;
        this.qualityMap = qualityMap != null ? qualityMap : Map.of();
        this.initialSelection = initialSelection != null
            ? initialSelection
            : new RealmsSettingsTab.RegionSelection(RegionSelectionPreference.AUTOMATIC_PLAYER, null);
    }

    public static RodelRealmsPreferredRegionScreen fromVanilla(RealmsPreferredRegionSelectionScreen vanilla) {
        return new RodelRealmsPreferredRegionScreen(
            vanilla.parent,
            vanilla.applySettings,
            vanilla.regionServiceQuality,
            vanilla.selection
        );
    }

    @Override
    protected void init() {
        if (state == null) {
            List<RealmsModels.RegionOption> options = new ArrayList<>();
            options.add(new RealmsModels.RegionOption(
                AUTO_PLAYER_ID,
                Component.translatable(RegionSelectionPreference.AUTOMATIC_PLAYER.translationKey).getString(),
                RealmsModels.RegionQuality.UNKNOWN,
                true
            ));
            options.add(new RealmsModels.RegionOption(
                AUTO_OWNER_ID,
                Component.translatable(RegionSelectionPreference.AUTOMATIC_OWNER.translationKey).getString(),
                RealmsModels.RegionQuality.UNKNOWN,
                true
            ));
            for (RealmsRegion region : RealmsRegion.values()) {
                if (region == RealmsRegion.INVALID_REGION) continue;
                ServiceQuality q = qualityMap.getOrDefault(region, ServiceQuality.UNKNOWN);
                options.add(new RealmsModels.RegionOption(
                    region.nameId,
                    Component.translatable(region.translationKey).getString(),
                    mapQuality(q),
                    false
                ));
            }
            String initialId = switch (initialSelection.preference()) {
                case AUTOMATIC_OWNER -> AUTO_OWNER_ID;
                case MANUAL -> initialSelection.region() != null ? initialSelection.region().nameId : AUTO_PLAYER_ID;
                default -> AUTO_PLAYER_ID;
            };
            state = new RealmsPreferredRegionState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.eyebrow"),
                RodelRealmsHostHelper.tr("mco.configure.world.region_preference.title"),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.automatic_group"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.manual_group"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.quality.great"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.quality.good"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.quality.okay"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.quality.poor"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.regions.quality.unknown"),
                CommonComponents.GUI_DONE.getString(),
                CommonComponents.GUI_CANCEL.getString(),
                options,
                initialId
            );
            state.setOnCancel(this::onClose);
            state.setOnDone(selectedId -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (AUTO_PLAYER_ID.equals(selectedId)) {
                    applySettings.accept(RegionSelectionPreference.AUTOMATIC_PLAYER, null);
                } else if (AUTO_OWNER_ID.equals(selectedId)) {
                    applySettings.accept(RegionSelectionPreference.AUTOMATIC_OWNER, null);
                } else {
                    RealmsRegion reg = RealmsRegion.findByNameId(selectedId);
                    applySettings.accept(RegionSelectionPreference.MANUAL, reg != RealmsRegion.INVALID_REGION ? reg : null);
                }
                onClose();
            });
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsPreferredRegionView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsPreferredRegionView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsPreferredRegionView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-region-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private static RealmsModels.RegionQuality mapQuality(ServiceQuality q) {
        return switch (q) {
            case GREAT -> RealmsModels.RegionQuality.GREAT;
            case GOOD -> RealmsModels.RegionQuality.GOOD;
            case OKAY -> RealmsModels.RegionQuality.OKAY;
            case POOR -> RealmsModels.RegionQuality.POOR;
            default -> RealmsModels.RegionQuality.UNKNOWN;
        };
    }
}
