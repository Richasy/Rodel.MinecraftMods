package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.text2speech.Narrator;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.system.AccessibilityOnboardingState;
import io.github.richasy.rodel.ui.screens.system.AccessibilityOnboardingState.NarratorOption;
import io.github.richasy.rodel.ui.screens.system.AccessibilityOnboardingView;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Architectural first-run accessibility welcome screen replacing vanilla
 * {@link AccessibilityOnboardingScreen}. Routes Sound, Accessibility, and Language shortcuts
 * directly into the Rodel Settings Workbench while preserving narrator prompt and
 * {@link Options#onboardingAccessibilityFinished()} semantics.
 */
public final class RodelAccessibilityOnboardingScreen extends RodelBackdropScreen {
    private static final float NARRATION_DELAY_TICKS = 40f;

    private final Options options;
    private final Runnable onCloseCallback;
    private final boolean narratorAvailable;
    private @Nullable AccessibilityOnboardingState state;
    private boolean shortcutsRegistered;
    private boolean hasNarrated;
    private float narrationTicks;

    private RodelAccessibilityOnboardingScreen(Options options, Runnable onCloseCallback, boolean narratorAvailable) {
        super(Component.translatable("accessibility.onboarding.screen.title"));
        this.options = options;
        this.onCloseCallback = onCloseCallback != null ? onCloseCallback : () -> {};
        this.narratorAvailable = narratorAvailable;
    }

    public static RodelAccessibilityOnboardingScreen fromVanilla(AccessibilityOnboardingScreen vanilla) {
        return new RodelAccessibilityOnboardingScreen(
            vanilla.options,
            vanilla.onClose,
            vanilla.narratorAvailable
        );
    }

    public @Nullable AccessibilityOnboardingState state() {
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
        return AccessibilityOnboardingView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            AccessibilityOnboardingView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        AccessibilityOnboardingView.playEntrance(root, uiRoot().motion(), isHighContrast(), false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!hasNarrated && narratorAvailable && minecraft != null && minecraft.isWindowActive()) {
            narrationTicks += 1f;
            if (narrationTicks >= NARRATION_DELAY_TICKS) {
                hasNarrated = true;
                String prompt = Component.translatable("accessibility.onboarding.screen.narrator").getString();
                Narrator.getNarrator().say(prompt, false, options.getFinalSoundSourceVolume(SoundSource.VOICE));
            }
        }
    }

    @Override
    public void onClose() {
        finishOnboarding();
    }

    private void finishOnboarding() {
        playClickSound();
        options.onboardingAccessibilityFinished();
        Narrator.getNarrator().clear();
        onCloseCallback.run();
    }

    private void openSettings(SettingsCategory category) {
        playClickSound();
        Narrator.getNarrator().clear();
        if (minecraft != null) {
            minecraft.gui.setScreen(new RodelSettingsScreen(this, category));
        }
    }

    private AccessibilityOnboardingState buildState() {
        List<NarratorOption> narratorOptions = new ArrayList<>();
        for (NarratorStatus status : NarratorStatus.values()) {
            narratorOptions.add(new NarratorOption(status.name(), status.getName().getString()));
        }
        NarratorStatus current = options.narrator().get();
        String initialId = current != null ? current.name() : NarratorStatus.OFF.name();

        return new AccessibilityOnboardingState(
            Component.translatable("rodel_ui.onboarding.eyebrow").getString(),
            Component.translatable("rodel_ui.onboarding.title").getString(),
            cleanCaption(Component.translatable("accessibility.onboarding.screen.title").getString()),
            Component.translatable("options.narrator").getString(),
            Component.translatable("rodel_ui.onboarding.narrator_unavailable").getString(),
            narratorAvailable,
            narratorOptions,
            initialId,
            selected -> {
                try {
                    NarratorStatus next = NarratorStatus.valueOf(selected);
                    options.narrator().set(next);
                    if (minecraft != null) {
                        minecraft.getNarrator().updateNarratorStatus(next);
                    }
                    options.save();
                } catch (IllegalArgumentException ignored) {
                    // Ignore unknown enum names.
                }
            },
            cleanCaption(Component.translatable("options.sounds").getString()),
            Component.translatable("rodel_ui.onboarding.sounds_subtitle").getString(),
            () -> openSettings(SettingsCategory.AUDIO),
            cleanCaption(Component.translatable("accessibility.onboarding.accessibility.button").getString()),
            Component.translatable("rodel_ui.onboarding.accessibility_subtitle").getString(),
            () -> openSettings(SettingsCategory.ACCESSIBILITY),
            cleanCaption(Component.translatable("options.language").getString()),
            Component.translatable("rodel_ui.onboarding.language_subtitle").getString(),
            () -> openSettings(SettingsCategory.LANGUAGE),
            CommonComponents.GUI_CONTINUE.getString(),
            this::finishOnboarding
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
