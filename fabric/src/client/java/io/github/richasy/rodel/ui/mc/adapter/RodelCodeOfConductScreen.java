package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.CodeOfConductState;
import io.github.richasy.rodel.ui.screens.system.CodeOfConductView;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.CodeOfConductScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Architectural server Code of Conduct dialog replacing vanilla {@link CodeOfConductScreen},
 * preserving {@code shouldCloseOnEsc() == false}, background connection ticking when hosted
 * over {@link ConnectScreen} or {@link ServerReconfigScreen}, and persistent server acceptance.
 */
public final class RodelCodeOfConductScreen extends RodelBackdropScreen {
    private final @Nullable ServerData serverData;
    private final @Nullable Screen parentScreen;
    private final String codeOfConductText;
    private final BooleanConsumer resultConsumer;
    private @Nullable CodeOfConductState state;

    private RodelCodeOfConductScreen(
        @Nullable ServerData serverData,
        @Nullable Screen parentScreen,
        String codeOfConductText,
        BooleanConsumer resultConsumer
    ) {
        super(Component.translatable("multiplayer.codeOfConduct.title"), parentScreen);
        this.serverData = serverData;
        this.parentScreen = parentScreen;
        this.codeOfConductText = codeOfConductText != null ? codeOfConductText : "";
        this.resultConsumer = resultConsumer != null ? resultConsumer : accepted -> {};
    }

    public static RodelCodeOfConductScreen fromVanilla(CodeOfConductScreen vanilla) {
        return new RodelCodeOfConductScreen(
            vanilla.serverData,
            vanilla.parent,
            vanilla.codeOfConductText,
            vanilla.resultConsumer
        );
    }

    public @Nullable CodeOfConductState state() {
        return state;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return CommonComponents.joinForNarration(getTitle(), Component.literal(codeOfConductText));
    }

    @Override
    public void tick() {
        super.tick();
        if (parentScreen instanceof ConnectScreen || parentScreen instanceof ServerReconfigScreen) {
            parentScreen.tick();
        }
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
        return CodeOfConductView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        CodeOfConductView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(parentScreen)
        );
    }

    private CodeOfConductState buildState() {
        String serverName = serverData != null && serverData.name != null && !serverData.name.isBlank()
            ? serverData.name
            : (serverData != null ? serverData.ip : null);
        return new CodeOfConductState(
            Component.translatable("rodel_ui.code_of_conduct.eyebrow").getString(),
            Component.translatable("multiplayer.codeOfConduct.title").getString(),
            serverName,
            codeOfConductText,
            Component.translatable("multiplayer.codeOfConduct.check").getString(),
            false,
            CommonComponents.GUI_ACKNOWLEDGE.getString(),
            CommonComponents.GUI_DISCONNECT.getString(),
            () -> onResult(true),
            () -> onResult(false)
        );
    }

    private void onResult(boolean accepted) {
        playClickSound();
        resultConsumer.accept(accepted);
        if (serverData != null) {
            if (accepted && state != null && state.isStopShowing()) {
                serverData.acceptCodeOfConduct(codeOfConductText);
            } else {
                serverData.clearCodeOfConduct();
            }
            ServerList.saveSingleServer(serverData);
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
