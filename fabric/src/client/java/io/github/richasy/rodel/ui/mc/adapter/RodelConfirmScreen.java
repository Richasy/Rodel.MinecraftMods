package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogState;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.FileFixerAbortedScreen;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.client.gui.screens.PrivacyConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.friends.FriendsListConfirmScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.ConfirmExperimentalFeaturesScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Unified architectural confirmation screen wrapping a {@link BooleanConsumer} callback
 * (matching vanilla {@code ConfirmScreen} semantics including optional delay countdowns,
 * optional opt-in checkboxes such as {@link SafetyScreen}, {@code Esc} = cancel, and
 * {@code Enter} = confirm).
 */
public final class RodelConfirmScreen extends RodelBackdropScreen {
    private final BooleanConsumer callback;
    private final @Nullable String eyebrow;
    private final Component message;
    private final Component confirmLabel;
    private final @Nullable Component cancelLabel;
    private final boolean critical;
    private final boolean allowEscapeDismiss;
    private final boolean preserveBackdropCurtain;
    private final ConfirmDialogState.NoticeTone warningTone;
    private final @Nullable Component warningTitle;
    private final @Nullable Component warningMessage;
    private final @Nullable Component checkboxLabel;
    private final @Nullable Screen originScreen;
    private final @Nullable BooleanConsumer onConfirmWithCheckbox;
    private final Map<String, URI> privacyLinks;
    private final boolean standardExternalLinks;
    private final IconId icon;

    private ConfirmDialogState state;
    private int pendingDelayTicks;
    private boolean shortcutsRegistered;

    public RodelConfirmScreen(BooleanConsumer callback, Component title, Component message) {
        this(
            callback,
            title,
            message,
            CommonComponents.GUI_YES,
            CommonComponents.GUI_NO,
            false,
            null,
            null,
            IconId.INFO
        );
    }

    public RodelConfirmScreen(
        BooleanConsumer callback,
        Component title,
        Component message,
        Component confirmLabel,
        Component cancelLabel
    ) {
        this(callback, title, message, confirmLabel, cancelLabel, false, null, null, IconId.INFO);
    }

    public RodelConfirmScreen(
        BooleanConsumer callback,
        Component title,
        Component message,
        Component confirmLabel,
        @Nullable Component cancelLabel,
        boolean critical,
        @Nullable Component warningTitle,
        @Nullable Component warningMessage,
        IconId icon
    ) {
        this(
            callback,
            title,
            message,
            confirmLabel,
            cancelLabel,
            critical,
            true,
            false,
            warningTitle,
            warningMessage,
            icon
        );
    }

    public RodelConfirmScreen(
        BooleanConsumer callback,
        Component title,
        Component message,
        Component confirmLabel,
        @Nullable Component cancelLabel,
        boolean critical,
        boolean allowEscapeDismiss,
        boolean preserveBackdropCurtain,
        @Nullable Component warningTitle,
        @Nullable Component warningMessage,
        IconId icon
    ) {
        this(
            callback,
            null,
            title,
            message,
            confirmLabel,
            cancelLabel,
            critical,
            allowEscapeDismiss,
            preserveBackdropCurtain,
            ConfirmDialogState.NoticeTone.WARNING,
            warningTitle,
            warningMessage,
            null,
            null,
            null,
            icon
        );
    }

    private RodelConfirmScreen(
        BooleanConsumer callback,
        @Nullable String eyebrow,
        Component title,
        Component message,
        Component confirmLabel,
        @Nullable Component cancelLabel,
        boolean critical,
        boolean allowEscapeDismiss,
        boolean preserveBackdropCurtain,
        ConfirmDialogState.NoticeTone warningTone,
        @Nullable Component warningTitle,
        @Nullable Component warningMessage,
        @Nullable Component checkboxLabel,
        @Nullable Screen originScreen,
        @Nullable BooleanConsumer onConfirmWithCheckbox,
        IconId icon
    ) {
        this(
            callback,
            eyebrow,
            title,
            message,
            confirmLabel,
            cancelLabel,
            critical,
            allowEscapeDismiss,
            preserveBackdropCurtain,
            warningTone,
            warningTitle,
            warningMessage,
            checkboxLabel,
            originScreen,
            onConfirmWithCheckbox,
            Map.of(),
            false,
            icon
        );
    }

    private RodelConfirmScreen(
        BooleanConsumer callback,
        @Nullable String eyebrow,
        Component title,
        Component message,
        Component confirmLabel,
        @Nullable Component cancelLabel,
        boolean critical,
        boolean allowEscapeDismiss,
        boolean preserveBackdropCurtain,
        ConfirmDialogState.NoticeTone warningTone,
        @Nullable Component warningTitle,
        @Nullable Component warningMessage,
        @Nullable Component checkboxLabel,
        @Nullable Screen originScreen,
        @Nullable BooleanConsumer onConfirmWithCheckbox,
        Map<String, URI> privacyLinks,
        boolean standardExternalLinks,
        IconId icon
    ) {
        super(title);
        this.callback = callback != null ? callback : accepted -> {};
        this.eyebrow = eyebrow;
        this.message = message != null ? message : CommonComponents.EMPTY;
        this.confirmLabel = confirmLabel != null ? confirmLabel : CommonComponents.GUI_YES;
        this.cancelLabel = cancelLabel;
        this.critical = critical;
        this.allowEscapeDismiss = allowEscapeDismiss;
        this.preserveBackdropCurtain = preserveBackdropCurtain;
        this.warningTone = warningTone != null ? warningTone : ConfirmDialogState.NoticeTone.WARNING;
        this.warningTitle = warningTitle;
        this.warningMessage = warningMessage;
        this.checkboxLabel = checkboxLabel;
        this.originScreen = originScreen;
        this.onConfirmWithCheckbox = onConfirmWithCheckbox;
        this.privacyLinks = privacyLinks != null ? Map.copyOf(privacyLinks) : Map.of();
        this.standardExternalLinks = standardExternalLinks;
        this.icon = icon != null ? icon : (critical ? IconId.WARNING : IconId.INFO);
    }

    public static RodelConfirmScreen fromSafety(SafetyScreen vanilla, @Nullable Minecraft minecraft) {
        Screen previous = vanilla.previous;
        return new RodelConfirmScreen(
            accepted -> {
                if (!accepted && minecraft != null) {
                    minecraft.gui.setScreen(previous);
                }
            },
            Component.translatable("rodel_ui.safety.eyebrow").getString(),
            Component.translatable("multiplayerWarning.header"),
            Component.translatable("multiplayerWarning.message"),
            CommonComponents.GUI_PROCEED,
            CommonComponents.GUI_BACK,
            false,
            true,
            shouldPreserveBackdropCurtain(previous),
            ConfirmDialogState.NoticeTone.WARNING,
            null,
            null,
            Component.translatable("multiplayerWarning.check"),
            previous,
            skipFuture -> {
                if (minecraft == null) {
                    return;
                }
                if (skipFuture) {
                    minecraft.options.skipMultiplayerWarning = true;
                    minecraft.options.save();
                }
                minecraft.gui.setScreen(new JoinMultiplayerScreen(previous));
            },
            IconId.SHIELD
        );
    }

    public static RodelConfirmScreen fromVanilla(ConfirmScreen vanilla) {
        RodelConfirmScreen screen = new RodelConfirmScreen(
            vanilla.callback,
            vanilla.getTitle(),
            vanilla.message,
            vanilla.yesButtonComponent,
            vanilla.noButtonComponent,
            false,
            true,
            true,
            null,
            null,
            IconId.WARNING
        );
        if (vanilla.delayTicker > 0) {
            screen.setDelay(vanilla.delayTicker);
        }
        return screen;
    }

    public static RodelConfirmScreen fromFriendsListConfirm(
        FriendsListConfirmScreen vanilla,
        @Nullable Screen previous
    ) {
        Map<String, URI> links = new LinkedHashMap<>();
        if (vanilla.message != null) {
            vanilla.message.visit((style, text) -> {
                ClickEvent clickEvent = style.getClickEvent();
                if (clickEvent instanceof ClickEvent.OpenUrl openUrl) {
                    String label = text != null ? text.strip() : "";
                    if (!label.isEmpty()) {
                        links.putIfAbsent(label, openUrl.uri());
                    }
                }
                return Optional.empty();
            }, Style.EMPTY);
        }
        RodelConfirmScreen screen = new RodelConfirmScreen(
            vanilla.callback,
            Component.translatable("rodel_ui.friends.confirm_eyebrow").getString(),
            vanilla.getTitle(),
            vanilla.message,
            vanilla.yesButtonComponent,
            vanilla.noButtonComponent,
            false,
            true,
            shouldPreserveBackdropCurtain(previous),
            ConfirmDialogState.NoticeTone.INFO,
            null,
            null,
            null,
            previous,
            null,
            links,
            false,
            IconId.PEOPLE
        );
        if (vanilla.delayTicker > 0) {
            screen.setDelay(vanilla.delayTicker);
        }
        return screen;
    }

    public static RodelConfirmScreen fromError(ErrorScreen vanilla, @Nullable Minecraft minecraft, @Nullable Screen previous) {
        return new RodelConfirmScreen(
            ignored -> {
                if (minecraft != null) {
                    minecraft.gui.setScreen(null);
                }
            },
            Component.translatable("rodel_ui.error.eyebrow").getString(),
            vanilla.getTitle(),
            vanilla.messageText,
            CommonComponents.GUI_CANCEL,
            null,
            false,
            false,
            shouldPreserveBackdropCurtain(previous),
            ConfirmDialogState.NoticeTone.CRITICAL,
            null,
            null,
            null,
            previous,
            null,
            Map.of(),
            false,
            IconId.ERROR
        );
    }

    public static RodelConfirmScreen fromOutOfMemory(OutOfMemoryScreen vanilla, @Nullable Minecraft minecraft) {
        return new RodelConfirmScreen(
            accepted -> {
                if (minecraft == null) {
                    return;
                }
                if (accepted) {
                    minecraft.gui.setScreen(new TitleScreen());
                } else {
                    minecraft.stop();
                }
            },
            Component.translatable("rodel_ui.oom.eyebrow").getString(),
            Component.translatable("outOfMemory.title"),
            Component.translatable("outOfMemory.message"),
            CommonComponents.GUI_TO_TITLE,
            Component.translatable("menu.quit"),
            false,
            false,
            false,
            ConfirmDialogState.NoticeTone.CRITICAL,
            null,
            null,
            null,
            null,
            null,
            Map.of(),
            false,
            IconId.WARNING
        );
    }

    public static RodelConfirmScreen fromDatapackLoadFailure(
        DatapackLoadFailureScreen vanilla,
        @Nullable Screen previous
    ) {
        return new RodelConfirmScreen(
            accepted -> {
                if (accepted) {
                    vanilla.safeModeCallback.run();
                } else {
                    vanilla.cancelCallback.run();
                }
            },
            Component.translatable("rodel_ui.datapack_failure.eyebrow").getString(),
            Component.translatable("rodel_ui.datapack_failure.title"),
            Component.translatable("datapackFailure.title"),
            Component.translatable("datapackFailure.safeMode"),
            CommonComponents.GUI_BACK,
            false,
            false,
            shouldPreserveBackdropCurtain(previous),
            ConfirmDialogState.NoticeTone.WARNING,
            null,
            null,
            null,
            previous,
            null,
            Map.of(),
            false,
            IconId.PACK
        );
    }

    public static RodelConfirmScreen fromFileFixerAborted(
        FileFixerAbortedScreen vanilla,
        @Nullable Screen previous
    ) {
        Map<String, URI> links = Map.of(
            Component.translatable("upgradeWorld.aborted.reportBug").getString(),
            CommonLinks.SNAPSHOT_BUGS_FEEDBACK
        );
        return new RodelConfirmScreen(
            ignored -> vanilla.callback.run(),
            Component.translatable("rodel_ui.file_fixer.eyebrow").getString(),
            vanilla.getTitle(),
            vanilla.message,
            CommonComponents.GUI_BACK,
            null,
            false,
            true,
            shouldPreserveBackdropCurtain(previous),
            ConfirmDialogState.NoticeTone.CRITICAL,
            null,
            null,
            null,
            previous,
            null,
            links,
            true,
            IconId.ERROR
        );
    }

    public static RodelConfirmScreen fromAlert(AlertScreen vanilla) {
        return new RodelConfirmScreen(
            ignored -> vanilla.callback.run(),
            vanilla.getTitle(),
            vanilla.messageText,
            vanilla.okButton,
            null,
            false,
            vanilla.shouldCloseOnEsc,
            true,
            null,
            null,
            IconId.WARNING
        );
    }

    public static RodelConfirmScreen fromExperimentalFeatures(ConfirmExperimentalFeaturesScreen vanilla) {
        String packSummary = vanilla.enabledPacks == null
            ? ""
            : vanilla.enabledPacks.stream()
                .map(Pack::getTitle)
                .map(Component::getString)
                .collect(Collectors.joining(", "));
        return new RodelConfirmScreen(
            vanilla.callback,
            Component.translatable("selectWorld.experimental.title"),
            Component.translatable("selectWorld.experimental.message"),
            CommonComponents.GUI_PROCEED,
            CommonComponents.GUI_BACK,
            false,
            true,
            true,
            packSummary.isBlank() ? null : Component.translatable("selectWorld.experimental.details.title"),
            packSummary.isBlank() ? null : Component.literal(packSummary),
            IconId.SPARKLE
        );
    }

    public ConfirmDialogState state() {
        return state;
    }

    public void setDelay(int ticks) {
        this.pendingDelayTicks = Math.max(0, ticks);
        if (state != null) {
            state.setDelayTicks(this.pendingDelayTicks);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return CommonComponents.joinForNarration(super.getNarrationMessage(), message);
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
        return ConfirmDialogView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ConfirmDialogView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ConfirmDialogView.playEntrance(root, uiRoot().motion(), isHighContrast(), preserveBackdropCurtain);
    }

    @Override
    public void tick() {
        super.tick();
        if (state != null) {
            state.tickDelay();
        }
    }

    private ConfirmDialogState buildState() {
        List<ConfirmDialogState.LinkAction> linkActions = new ArrayList<>();
        int linkIdx = 0;
        for (Map.Entry<String, URI> entry : privacyLinks.entrySet()) {
            String label = entry.getKey();
            URI uri = entry.getValue();
            linkActions.add(new ConfirmDialogState.LinkAction(
                "privacy-" + (linkIdx++),
                label,
                () -> {
                    playClickSound();
                    if (standardExternalLinks) {
                        ConfirmLinkScreen.confirmLinkNow(this, uri, true);
                    } else {
                        PrivacyConfirmLinkScreen.confirmLinkNow(this, uri);
                    }
                }
            ));
        }
        return new ConfirmDialogState(
            icon,
            eyebrow,
            getTitle().getString(),
            message.getString(),
            linkActions,
            warningTone,
            warningTitle != null ? warningTitle.getString() : null,
            warningMessage != null ? warningMessage.getString() : null,
            checkboxLabel != null ? checkboxLabel.getString() : null,
            false,
            confirmLabel.getString(),
            cancelLabel != null ? cancelLabel.getString() : null,
            critical,
            allowEscapeDismiss,
            pendingDelayTicks,
            () -> {
                playClickSound();
                if (onConfirmWithCheckbox != null && state != null) {
                    onConfirmWithCheckbox.accept(state.isCheckboxChecked());
                } else {
                    callback.accept(true);
                }
            },
            () -> {
                playClickSound();
                handoffFullscreenBlurReturn(originScreen, "confirm-backdrop");
                callback.accept(false);
            }
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
