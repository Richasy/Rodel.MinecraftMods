package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.settings.CreditsAndAttributionState;
import io.github.richasy.rodel.ui.screens.settings.CreditsAndAttributionView;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link CreditsAndAttributionScreen}.
 */
public final class RodelCreditsAndAttributionScreen extends RodelBackdropScreen {
    private final @Nullable Screen lastScreen;
    private @Nullable CreditsAndAttributionState state;

    public RodelCreditsAndAttributionScreen(@Nullable Screen lastScreen) {
        super(Component.translatable("credits_and_attribution.screen.title"), lastScreen);
        this.lastScreen = lastScreen;
    }

    public static RodelCreditsAndAttributionScreen fromVanilla(CreditsAndAttributionScreen vanilla) {
        return new RodelCreditsAndAttributionScreen(vanilla.lastScreen);
    }

    public @Nullable CreditsAndAttributionState state() {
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
        return CreditsAndAttributionView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        CreditsAndAttributionView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(lastScreen)
        );
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(lastScreen, "credits-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    private CreditsAndAttributionState buildState() {
        return new CreditsAndAttributionState(
            buildStrings(),
            this::openCredits,
            this::openAttribution,
            this::openLicenses,
            this::onClose
        );
    }

    private void openCredits() {
        playClickSound();
        if (minecraft != null) {
            minecraft.gui.setScreen(new WinScreen(false, () -> minecraft.gui.setScreen(this)));
        }
    }

    private void openAttribution() {
        playClickSound();
        ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.ATTRIBUTION);
    }

    private void openLicenses() {
        playClickSound();
        ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.LICENSES);
    }

    private static CreditsAndAttributionState.Strings buildStrings() {
        return new CreditsAndAttributionState.Strings(
            tr("rodel_ui.credits.eyebrow"),
            tr("credits_and_attribution.screen.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_DONE.getString(),
            tr("rodel_ui.credits.section.title"),
            tr("rodel_ui.credits.section.subtitle"),
            cleanCaption(tr("credits_and_attribution.button.credits")),
            tr("rodel_ui.credits.row.credits.desc"),
            tr("rodel_ui.credits.action.play"),
            cleanCaption(tr("credits_and_attribution.button.attribution")),
            tr("rodel_ui.credits.row.attribution.desc"),
            cleanCaption(tr("credits_and_attribution.button.licenses")),
            tr("rodel_ui.credits.row.licenses.desc"),
            tr("rodel_ui.credits.action.open")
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
