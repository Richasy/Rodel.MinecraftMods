package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.dto.RealmsSlot;
import com.mojang.realmsclient.dto.RealmsWorldOptions;
import com.mojang.realmsclient.gui.screens.configuration.RealmsConfigureWorldScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsSlotOptionsScreen;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsSlotOptionsState;
import io.github.richasy.rodel.ui.screens.realms.RealmsSlotOptionsView;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Rodel adapter for {@link RealmsSlotOptionsScreen}.
 */
public final class RodelRealmsSlotOptionsScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsConfigureWorldScreen parentScreen;
    private final RealmsSlot slot;
    private final RealmsServer.WorldType worldType;
    private final String defaultSlotName;
    private @Nullable RealmsSlotOptionsState state;
    private boolean shortcutsRegistered;

    public RodelRealmsSlotOptionsScreen(
        RealmsConfigureWorldScreen parentScreen,
        RealmsSlot slot,
        RealmsServer.WorldType worldType,
        String defaultSlotName
    ) {
        super(Component.translatable("mco.configure.world.buttons.options"), parentScreen);
        this.parentScreen = parentScreen;
        this.slot = slot;
        this.worldType = worldType;
        this.defaultSlotName = defaultSlotName != null ? defaultSlotName : "";
    }

    public static RodelRealmsSlotOptionsScreen fromVanilla(RealmsSlotOptionsScreen vanilla) {
        return new RodelRealmsSlotOptionsScreen(
            vanilla.parentScreen,
            vanilla.slot,
            vanilla.worldType,
            vanilla.defaultSlotName
        );
    }

    public @Nullable RealmsSlotOptionsState state() { return state; }

    @Override
    protected void init() {
        if (state == null) {
            List<String> gameModes = RealmsSlotOptionsScreen.GAME_MODES.stream()
                .map(gm -> gm.getLongDisplayName().getString())
                .toList();
            List<String> difficulties = RealmsSlotOptionsScreen.DIFFICULTIES.stream()
                .map(d -> d.getDisplayName().getString())
                .toList();
            int gmIdx = Math.max(0, Math.min(gameModes.size() - 1, slot.options.gameMode));
            int diffIdx = Math.max(0, Math.min(difficulties.size() - 1, slot.options.difficulty));
            state = new RealmsSlotOptionsState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.slot.options.eyebrow"),
                RodelRealmsHostHelper.tr("mco.configure.world.buttons.options"),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("mco.configure.world.edit.slot.name"),
                defaultSlotName,
                RodelRealmsHostHelper.tr("selectWorld.gameMode"),
                RodelRealmsHostHelper.tr("options.difficulty"),
                RodelRealmsHostHelper.tr("mco.configure.world.forceGameMode"),
                RodelRealmsHostHelper.tr("mco.configure.world.spawnProtection"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.slot.spawn_protection_off"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.slot.spawn_protection_blocks"),
                RodelRealmsHostHelper.tr("mco.configure.world.buttons.done"),
                CommonComponents.GUI_CANCEL.getString(),
                gameModes,
                difficulties,
                slot.isHardcore(),
                slot.options.getSlotName(slot.slotId),
                gmIdx,
                diffIdx,
                slot.options.forceGameMode,
                slot.options.spawnProtection
            );
            state.setOnCancel(this::onClose);
            state.setOnSave(this::saveAndClose);
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsSlotOptionsView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsSlotOptionsView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsSlotOptionsView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-slot-options-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void saveAndClose() {
        if (state == null) return;
        RodelRealmsHostHelper.playClickSound(minecraft);
        int gmIdx = state.gameModeIndex().get();
        int diffIdx = state.difficultyIndex().get();
        GameType gm = RealmsSlotOptionsScreen.GAME_MODES.get(Math.max(0, Math.min(RealmsSlotOptionsScreen.GAME_MODES.size() - 1, gmIdx)));
        Difficulty diff = RealmsSlotOptionsScreen.DIFFICULTIES.get(Math.max(0, Math.min(RealmsSlotOptionsScreen.DIFFICULTIES.size() - 1, diffIdx)));
        String trimmedName = state.worldName().get().trim();
        String finalName = trimmedName.isEmpty() ? defaultSlotName : trimmedName;
        RealmsWorldOptions updatedOptions = new RealmsWorldOptions(
            state.spawnProtection().get(),
            diff.getId(),
            gm.getId(),
            state.forceGameMode().get(),
            finalName,
            slot.options.version,
            slot.options.compatibility
        );
        RealmsSlot updatedSlot = new RealmsSlot(slot.slotId, updatedOptions, slot.settings);
        if (worldType != RealmsServer.WorldType.MINIGAME) {
            parentScreen.saveSlotSettings(updatedSlot);
        }
        onClose();
    }
}
