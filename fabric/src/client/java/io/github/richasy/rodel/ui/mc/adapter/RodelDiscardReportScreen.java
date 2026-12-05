package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningState.ActionOption;
import io.github.richasy.rodel.ui.screens.system.HardwareWarningView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.reporting.AbstractReportScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Architectural 3-action confirmation screen replacing vanilla
 * {@link AbstractReportScreen.DiscardReportWarningScreen} when opened directly.
 */
public final class RodelDiscardReportScreen extends RodelBackdropScreen {
    private final @Nullable AbstractReportScreen<?> parentReport;
    private final @Nullable Screen fallbackReturn;
    private @Nullable HardwareWarningState state;

    private RodelDiscardReportScreen(
        @Nullable AbstractReportScreen<?> parentReport,
        @Nullable Screen fallbackReturn
    ) {
        super(Component.translatable("gui.abuseReport.discard.title"));
        this.parentReport = parentReport;
        this.fallbackReturn = fallbackReturn;
    }

    public static RodelDiscardReportScreen fromVanilla(Screen vanillaDiscard, @Nullable Screen currentScreen) {
        AbstractReportScreen<?> outer = extractOuterReportScreen(vanillaDiscard);
        if (outer == null && currentScreen instanceof AbstractReportScreen<?> reportScreen) {
            outer = reportScreen;
        }
        return new RodelDiscardReportScreen(outer, currentScreen);
    }

    private static @Nullable AbstractReportScreen<?> extractOuterReportScreen(Screen screen) {
        try {
            Field outerField = screen.getClass().getDeclaredField("this$0");
            outerField.setAccessible(true);
            Object value = outerField.get(screen);
            if (value instanceof AbstractReportScreen<?> reportScreen) {
                return reportScreen;
            }
        } catch (ReflectiveOperationException ignored) {
            // Fall back to currentScreen if synthetic field lookup is unavailable.
        }
        return null;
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
        List<ActionOption> actions = List.of(
            new ActionOption(
                "return",
                Component.translatable("gui.abuseReport.discard.return").getString(),
                false,
                () -> {
                    playClickSound();
                    if (minecraft != null) {
                        minecraft.gui.setScreen(parentReport != null ? parentReport : fallbackReturn);
                    }
                }
            ),
            new ActionOption(
                "draft",
                Component.translatable("gui.abuseReport.discard.draft").getString(),
                true,
                () -> {
                    playClickSound();
                    if (parentReport != null && parentReport.reportBuilder.hasContent()) {
                        parentReport.reportingContext.setReportDraft(parentReport.reportBuilder.report().copy());
                    }
                    if (minecraft != null) {
                        minecraft.gui.setScreen(parentReport != null ? parentReport.lastScreen : null);
                    }
                }
            ),
            new ActionOption(
                "discard",
                Component.translatable("gui.abuseReport.discard.discard").getString(),
                false,
                () -> {
                    playClickSound();
                    if (parentReport != null) {
                        parentReport.reportingContext.setReportDraft(null);
                    }
                    if (minecraft != null) {
                        minecraft.gui.setScreen(parentReport != null ? parentReport.lastScreen : null);
                    }
                }
            )
        );
        return new HardwareWarningState(
            Component.translatable("rodel_ui.report.eyebrow").getString(),
            cleanCaption(Component.translatable("gui.abuseReport.discard.title").getString()),
            cleanCaption(Component.translatable("gui.abuseReport.discard.content").getString()),
            List.of(),
            actions
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
