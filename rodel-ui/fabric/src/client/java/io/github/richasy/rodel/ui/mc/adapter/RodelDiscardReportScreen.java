package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState.ActionOption;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningView;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.reporting.DiscardReportWarningScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Architectural 3-action confirmation screen replacing vanilla
 * {@link DiscardReportWarningScreen} when opened directly.
 */
public final class RodelDiscardReportScreen extends RodelBackdropScreen {
    private final DiscardReportWarningScreen vanilla;
    private @Nullable HardwareWarningState state;

    private RodelDiscardReportScreen(DiscardReportWarningScreen vanilla) {
        super(vanilla.getTitle());
        this.vanilla = vanilla;
    }

    public static RodelDiscardReportScreen fromVanilla(DiscardReportWarningScreen vanillaDiscard) {
        return new RodelDiscardReportScreen(vanillaDiscard);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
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
        return HardwareWarningView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        HardwareWarningView.playEntrance(root, uiRoot().motion(), isHighContrast(), true);
    }

    private HardwareWarningState buildState() {
        List<ActionOption> actions = new ArrayList<>();
        int[] index = {0};
        if (vanilla.buttonBuilder != null) {
            vanilla.buttonBuilder.accept((label, primary, onPress) -> {
                Button stub = Button.builder(label, onPress).build();
                int idx = index[0]++;
                actions.add(new ActionOption(
                    "action-" + idx,
                    label != null ? label.getString() : "",
                    primary,
                    () -> {
                        playClickSound();
                        if (onPress != null) {
                            onPress.onPress(stub);
                        }
                    }
                ));
                return stub;
            });
        }
        if (actions.isEmpty()) {
            actions.add(new ActionOption(
                "return",
                Component.translatable("gui.abuseReport.discard.return").getString(),
                true,
                () -> {
                    playClickSound();
                    if (minecraft != null) {
                        minecraft.gui.setScreen(vanilla.lastScreen);
                    }
                }
            ));
        }
        String titleStr = vanilla.getTitle() != null
            ? cleanCaption(vanilla.getTitle().getString())
            : cleanCaption(Component.translatable("gui.abuseReport.discard.title").getString());
        String msgStr = vanilla.message != null
            ? cleanCaption(vanilla.message.getString())
            : cleanCaption(Component.translatable("gui.abuseReport.discard.content").getString());
        return new HardwareWarningState(
            Component.translatable("rodel_ui.report.eyebrow").getString(),
            titleStr,
            msgStr,
            List.of(),
            actions
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }
}
