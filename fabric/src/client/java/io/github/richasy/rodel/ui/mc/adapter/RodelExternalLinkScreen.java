package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.Blaze3D;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.ExternalLinkDialogState;
import io.github.richasy.rodel.ui.screens.system.ExternalLinkDialogView;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.PrivacyConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.net.URI;

/**
 * Unified architectural external-link dialog replacing vanilla {@link ConfirmLinkScreen},
 * {@link PrivacyConfirmLinkScreen}, and {@link NoticeWithLinkScreen} with a dedicated copyable
 * URL well, semantic trust/privacy notices, and seamless full-screen frosted continuity.
 */
public final class RodelExternalLinkScreen extends RodelBackdropScreen {
    private final ExternalLinkDialogState.Tone tone;
    private final IconId icon;
    private final String eyebrow;
    private final String dialogTitle;
    private final @Nullable String message;
    private final String url;
    private final @Nullable String noticeTitle;
    private final @Nullable String noticeMessage;
    private final String openLabel;
    private final String cancelLabel;
    private final Runnable onOpen;
    private final Runnable onCancel;
    private final @Nullable Screen previousScreen;
    private final boolean preserveBackdropCurtain;

    private ExternalLinkDialogState state;
    private boolean shortcutsRegistered;

    private RodelExternalLinkScreen(
        ExternalLinkDialogState.Tone tone,
        IconId icon,
        String eyebrow,
        String dialogTitle,
        @Nullable String message,
        String url,
        @Nullable String noticeTitle,
        @Nullable String noticeMessage,
        String openLabel,
        String cancelLabel,
        Runnable onOpen,
        Runnable onCancel,
        @Nullable Screen previousScreen,
        boolean preserveBackdropCurtain
    ) {
        super(Component.literal(dialogTitle), previousScreen);
        this.tone = tone;
        this.icon = icon;
        this.eyebrow = eyebrow;
        this.dialogTitle = dialogTitle;
        this.message = message;
        this.url = url;
        this.noticeTitle = noticeTitle;
        this.noticeMessage = noticeMessage;
        this.openLabel = openLabel;
        this.cancelLabel = cancelLabel;
        this.onOpen = onOpen;
        this.onCancel = onCancel;
        this.previousScreen = previousScreen;
        this.preserveBackdropCurtain = preserveBackdropCurtain;
    }

    public static RodelExternalLinkScreen fromConfirmLink(
        ConfirmLinkScreen vanilla,
        @Nullable Screen previous
    ) {
        URI uri = vanilla.url;
        String urlStr = uri != null ? uri.toString() : "";
        boolean untrusted = vanilla.showWarning;

        String rawTitle = vanilla.getTitle() != null ? vanilla.getTitle().getString().strip() : "";
        String rawMsg = vanilla.message != null ? vanilla.message.getString().strip() : "";
        String bodyMessage = sanitizeLinkBodyMessage(rawMsg, urlStr);

        String openText = vanilla.yesButtonComponent != null
            ? vanilla.yesButtonComponent.getString()
            : CommonComponents.GUI_OPEN_IN_BROWSER.getString();
        String cancelText = vanilla.noButtonComponent != null
            ? vanilla.noButtonComponent.getString()
            : CommonComponents.GUI_CANCEL.getString();

        return new RodelExternalLinkScreen(
            untrusted ? ExternalLinkDialogState.Tone.UNTRUSTED : ExternalLinkDialogState.Tone.TRUSTED,
            untrusted ? IconId.WARNING : IconId.LINK,
            tr(untrusted ? "rodel_ui.external_link.eyebrow.untrusted" : "rodel_ui.external_link.eyebrow.trusted"),
            rawTitle,
            bodyMessage,
            urlStr,
            untrusted ? tr("rodel_ui.external_link.untrusted_notice_title") : null,
            untrusted ? tr("chat.link.warning") : null,
            openText,
            cancelText,
            () -> vanilla.callback.accept(true),
            () -> vanilla.callback.accept(false),
            previous,
            shouldPreserveBackdropCurtain(previous)
        );
    }

    public static RodelExternalLinkScreen fromPrivacyConfirmLink(
        PrivacyConfirmLinkScreen vanilla,
        @Nullable Screen previous
    ) {
        URI uri = vanilla.url;
        String urlStr = uri != null ? uri.toString() : "";
        String delayNote = vanilla.getTitle() != null
            ? vanilla.getTitle().getString().replace("\n\n", "\n").strip()
            : "";
        String bodyMessage = vanilla.message != null ? vanilla.message.getString().strip() : "";
        String openText = vanilla.yesButtonComponent != null
            ? vanilla.yesButtonComponent.getString()
            : CommonComponents.GUI_OPEN_IN_BROWSER.getString();
        String cancelText = vanilla.noButtonComponent != null
            ? vanilla.noButtonComponent.getString()
            : CommonComponents.GUI_CANCEL.getString();

        return new RodelExternalLinkScreen(
            ExternalLinkDialogState.Tone.PRIVACY,
            IconId.SHIELD,
            tr("rodel_ui.external_link.eyebrow.privacy"),
            tr("rodel_ui.external_link.privacy_title"),
            bodyMessage,
            urlStr,
            delayNote.isBlank() ? null : tr("rodel_ui.external_link.privacy_notice_title"),
            delayNote.isBlank() ? null : delayNote,
            openText,
            cancelText,
            () -> vanilla.callback.accept(true),
            () -> vanilla.callback.accept(false),
            previous,
            shouldPreserveBackdropCurtain(previous)
        );
    }

    public static RodelExternalLinkScreen fromNoticeWithLink(
        NoticeWithLinkScreen vanilla,
        @Nullable Screen previous
    ) {
        URI uri = vanilla.uri;
        String urlStr = uri != null ? uri.toString() : "";
        String rawTitle = vanilla.getTitle() != null ? vanilla.getTitle().getString().strip() : "";
        String rawMsg = vanilla.message != null ? vanilla.message.getString().strip() : "";

        return new RodelExternalLinkScreen(
            ExternalLinkDialogState.Tone.NOTICE,
            IconId.WARNING,
            tr("rodel_ui.external_link.eyebrow.notice"),
            rawTitle,
            rawMsg,
            urlStr,
            null,
            null,
            CommonComponents.GUI_OPEN_IN_BROWSER.getString(),
            CommonComponents.GUI_BACK.getString(),
            () -> {
                if (uri != null) {
                    Blaze3D.openUri(uri);
                }
            },
            () -> {
                if (vanilla.onClose != null) {
                    vanilla.onClose.run();
                }
            },
            previous,
            shouldPreserveBackdropCurtain(previous)
        );
    }

    public ExternalLinkDialogState state() {
        return state;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return message != null && !message.isBlank()
            ? CommonComponents.joinForNarration(getTitle(), Component.literal(message))
            : super.getNarrationMessage();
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
        return ExternalLinkDialogView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            ExternalLinkDialogView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        ExternalLinkDialogView.playEntrance(root, uiRoot().motion(), isHighContrast(), preserveBackdropCurtain);
    }

    private ExternalLinkDialogState buildState() {
        return new ExternalLinkDialogState(
            tone,
            icon,
            eyebrow,
            dialogTitle,
            message,
            url,
            noticeTitle,
            noticeMessage,
            openLabel,
            tr("rodel_ui.external_link.copy"),
            tr("rodel_ui.external_link.copied"),
            cancelLabel,
            true,
            () -> {
                playClickSound();
                handoffFullscreenBlurReturn(previousScreen, "external-link-backdrop");
                onOpen.run();
            },
            () -> {
                playClickSound();
                handoffFullscreenBlurReturn(previousScreen, "external-link-backdrop");
                onCancel.run();
            },
            null
        );
    }

    private static @Nullable String sanitizeLinkBodyMessage(String rawMsg, String urlStr) {
        if (rawMsg.isBlank() || rawMsg.equals(urlStr)) {
            return null;
        }
        if (!urlStr.isBlank() && rawMsg.endsWith(urlStr)) {
            String stripped = rawMsg.substring(0, rawMsg.length() - urlStr.length()).stripTrailing();
            return stripped.isBlank() ? null : stripped;
        }
        return rawMsg;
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
