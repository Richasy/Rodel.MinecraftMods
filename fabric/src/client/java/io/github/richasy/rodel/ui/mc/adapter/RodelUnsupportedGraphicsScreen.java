package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState.ActionOption;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningView;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Architectural graphics-compatibility warning dialog replacing vanilla
 * {@link UnsupportedGraphicsWarningScreen}.
 */
public final class RodelUnsupportedGraphicsScreen extends RodelBackdropScreen {
    private final UnsupportedGraphicsWarningScreen vanilla;
    private final @Nullable Screen previousScreen;
    private @Nullable HardwareWarningState state;

    private RodelUnsupportedGraphicsScreen(
        UnsupportedGraphicsWarningScreen vanilla,
        @Nullable Screen previousScreen
    ) {
        super(vanilla.getTitle());
        this.vanilla = vanilla;
        this.previousScreen = previousScreen;
    }

    public static RodelUnsupportedGraphicsScreen fromVanilla(
        UnsupportedGraphicsWarningScreen vanilla,
        @Nullable Screen previousScreen
    ) {
        return new RodelUnsupportedGraphicsScreen(vanilla, previousScreen);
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
        HardwareWarningView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(previousScreen)
        );
    }

    private HardwareWarningState buildState() {
        StringBuilder prose = new StringBuilder();
        List<String> specs = new ArrayList<>();
        List<Component> parts = vanilla.message;
        if (parts != null) {
            for (Component part : parts) {
                if (part == null) {
                    continue;
                }
                String text = cleanCaption(part.getString());
                if (text.isBlank()) {
                    continue;
                }
                for (String rawLine : text.lines().toList()) {
                    String trimmed = rawLine.strip();
                    if (trimmed.isEmpty()) {
                        continue;
                    }
                    if (trimmed.contains("[") && trimmed.contains("]") && (trimmed.contains(":") || trimmed.contains("\uFF1A"))) {
                        specs.add(trimmed);
                    } else {
                        if (!prose.isEmpty()) {
                            prose.append("\n\n");
                        }
                        prose.append(trimmed);
                    }
                }
            }
        }

        List<ActionOption> actions = new ArrayList<>();
        var options = vanilla.buttonOptions;
        if (options != null) {
            int count = options.size();
            for (int i = 0; i < count; i++) {
                UnsupportedGraphicsWarningScreen.ButtonOption opt = options.get(i);
                Component msg = opt.message;
                Button.OnPress onPress = opt.onPress;
                boolean primary = (count == 1) || (i == count - 1);
                actions.add(new ActionOption(
                    "opt-" + i,
                    cleanCaption(msg.getString()),
                    primary,
                    () -> {
                        playClickSound();
                        Button synthetic = Button.builder(msg, onPress).build();
                        onPress.onPress(synthetic);
                    }
                ));
            }
        }

        return new HardwareWarningState(
            Component.translatable("rodel_ui.graphics_warning.eyebrow").getString(),
            cleanCaption(vanilla.getTitle().getString()),
            prose.toString(),
            specs,
            actions
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
