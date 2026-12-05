package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.Blaze3D;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.settings.TelemetryInfoState;
import io.github.richasy.rodel.ui.screens.settings.TelemetryInfoView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.telemetry.TelemetryEventType;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link TelemetryInfoScreen}.
 */
public final class RodelTelemetryInfoScreen extends RodelBackdropScreen {
    private final @Nullable Screen lastScreen;
    private final Options options;
    private @Nullable TelemetryInfoState state;

    public RodelTelemetryInfoScreen(@Nullable Screen lastScreen, Options options) {
        super(Component.translatable("telemetry_info.screen.title"), lastScreen);
        this.lastScreen = lastScreen;
        this.options = options;
    }

    public static RodelTelemetryInfoScreen fromVanilla(TelemetryInfoScreen vanilla) {
        return new RodelTelemetryInfoScreen(vanilla.lastScreen, vanilla.options);
    }

    public @Nullable TelemetryInfoState state() {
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
        return TelemetryInfoView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        TelemetryInfoView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(lastScreen)
        );
    }

    @Override
    public void removed() {
        options.save();
        super.removed();
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(lastScreen, "telemetry-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    private TelemetryInfoState buildState() {
        Minecraft mc = minecraft != null ? minecraft : Minecraft.getInstance();
        boolean extraAvailable = mc.extraTelemetryAvailable();
        boolean optIn = extraAvailable && Boolean.TRUE.equals(options.telemetryOptInExtra().get());

        List<TelemetryInfoState.EventEntry> events = new ArrayList<>();
        for (TelemetryEventType type : TelemetryEventType.values()) {
            List<String> props = type.properties().stream()
                .map(p -> p.title().getString())
                .toList();
            events.add(new TelemetryInfoState.EventEntry(
                type.id(),
                type.title().getString(),
                type.description().getString(),
                type.isOptIn(),
                props
            ));
        }

        return new TelemetryInfoState(
            extraAvailable,
            optIn,
            events,
            buildStrings(),
            this::applyOptInChanged,
            this::openDataFolder,
            this::openPrivacyStatement,
            this::openFeedback,
            this::onClose
        );
    }

    private void applyOptInChanged(boolean enabled) {
        playClickSound();
        options.telemetryOptInExtra().set(enabled);
        options.save();
    }

    private void openDataFolder() {
        playClickSound();
        if (minecraft != null) {
            Blaze3D.openPath(minecraft.getTelemetryManager().getLogDirectory());
        }
    }

    private void openPrivacyStatement() {
        playClickSound();
        ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.PRIVACY_STATEMENT);
    }

    private void openFeedback() {
        playClickSound();
        ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.RELEASE_FEEDBACK);
    }

    private static TelemetryInfoState.Strings buildStrings() {
        return new TelemetryInfoState.Strings(
            tr("rodel_ui.telemetry.eyebrow"),
            tr("telemetry_info.screen.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_DONE.getString(),
            tr("telemetry_info.screen.description"),
            tr("rodel_ui.telemetry.section.prefs"),
            tr("rodel_ui.telemetry.section.prefs.subtitle"),
            tr("telemetry_info.opt_in.description"),
            tr("rodel_ui.telemetry.unavailable"),
            tr("rodel_ui.telemetry.section.events"),
            tr("rodel_ui.telemetry.section.events.subtitle"),
            tr("rodel_ui.telemetry.badge.required"),
            tr("rodel_ui.telemetry.badge.optional_on"),
            tr("rodel_ui.telemetry.badge.optional_off"),
            tr("rodel_ui.telemetry.properties_prefix"),
            cleanCaption(tr("telemetry_info.button.show_data")),
            cleanCaption(tr("telemetry_info.button.privacy_statement")),
            cleanCaption(tr("telemetry_info.button.give_feedback"))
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
