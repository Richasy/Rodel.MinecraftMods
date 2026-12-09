package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * Centered architectural frosted external-link confirmation dialog shared across
 * {@code ConfirmLinkScreen}, {@code PrivacyConfirmLinkScreen}, and {@code NoticeWithLinkScreen}.
 *
 * <p>Displays the target URL inside a dedicated recessed copyable well with inline
 * {@code Copy -> Copied} feedback, optional semantic notice {@link InfoBar}, and a clean
 * two-button equal-width footer (Open on the left, Cancel/Back on the right, zero close button).
 */
public final class ExternalLinkDialogView {
    private ExternalLinkDialogView() {}

    public static Box compose(ExternalLinkDialogState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 660f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 548f;

        Box root = Ui.box()
            .id("external-link-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("external-link-backdrop");

        Box scrimStage = Ui.column()
            .id("external-link-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.54f : 0.64f));

        // --- 1. Header ---
        ToIntFunction<UiTheme> iconAccent = switch (state.tone()) {
            case UNTRUSTED, NOTICE -> t -> t.semantics().warning();
            case TRUSTED, PRIVACY -> UiTheme::primary;
        };
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(state.icon(), iconAccent);

        Box headerText = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(3f);
        if (!state.eyebrow().isBlank()) {
            headerText.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("external-link-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> state.tone() == ExternalLinkDialogState.Tone.UNTRUSTED
                        || state.tone() == ExternalLinkDialogState.Tone.NOTICE
                        ? t.semantics().warning()
                        : t.muted())
                    .widthPercent(1f)
            );
        }
        headerText.add(
            new ConfirmDialogView.WrappedCopyNode(state.title(), 17f, FontRole.UI_BOLD, UiTheme::ink)
                .id("external-link-title")
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("external-link-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 14f, 20f, 14f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, headerText);

        // --- 2. Body (optional prose + dedicated recessed URL well + optional semantic notice) ---
        Box body = Ui.column()
            .id("external-link-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f);

        String message = state.message();
        if (message != null && !message.isBlank()) {
            body.add(
                new ConfirmDialogView.WrappedCopyNode(message, 13.5f)
                    .id("external-link-message")
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        BevelButton copyButton = Ui.button(
            state.copied().get() ? state.copiedLabel() : state.copyLabel()
        )
            .id("external-link-copy")
            .flat(true)
            .leadingIcon(state.copied().get() ? IconId.CHECK : IconId.COPY)
            .height(30f)
            .fontSize(12f)
            .horizontalPadding(10f)
            .shrink(0f)
            .enabled(!state.url().isBlank())
            .onClick(() -> {
                Consumer<String> override = state.onCopyOverride();
                if (override != null) {
                    override.accept(state.url());
                } else {
                    UiRoot uiRoot = root.root();
                    if (uiRoot != null) {
                        uiRoot.platform().setClipboard(state.url());
                    }
                }
                state.markCopied();
            });

        UrlWellNode urlWell = new UrlWellNode();
        urlWell
            .id("external-link-url-well")
            .widthPercent(1f)
            .shrink(0f)
            .padding(12f, 10f, 10f, 10f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.icon(IconId.LINK)
                    .iconSize(15f)
                    .shrink(0f)
                    .color(UiTheme::muted),
                new ConfirmDialogView.WrappedCopyNode(state.url(), 12.5f, FontRole.UI_SEMIBOLD, UiTheme::ink)
                    .id("external-link-url")
                    .grow(1f)
                    .minWidth(0f),
                copyButton
            );
        body.add(urlWell);

        if (state.hasNotice()) {
            ConfirmDialogState.NoticeTone noticeTone = (state.tone() == ExternalLinkDialogState.Tone.UNTRUSTED
                || state.tone() == ExternalLinkDialogState.Tone.NOTICE)
                ? ConfirmDialogState.NoticeTone.WARNING
                : ConfirmDialogState.NoticeTone.INFO;
            String nTitle = state.noticeTitle();
            String nMsg = state.noticeMessage();
            body.add(
                new ConfirmDialogView.NoticeCalloutNode(noticeTone, nTitle, nMsg)
                    .id("external-link-notice")
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        // --- 3. Footer (equal-width 2-button bar: Open LEFT, Cancel/Back RIGHT) ---
        EditorialButton openButton = Ui.editorialButton(state.openLabel())
            .id("external-link-open")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.OPEN_EXTERNAL)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .iconSize(15f)
            .onClick(state::invokeOpen);

        BevelButton cancelButton = Ui.button(state.cancelLabel())
            .id("external-link-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .onClick(state::invokeCancel);

        Box footer = Ui.row()
            .id("external-link-footer")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(openButton, cancelButton);

        state.setViewSyncCallback(() -> {
            boolean isCopied = state.copied().get();
            copyButton
                .leadingIcon(isCopied ? IconId.CHECK : IconId.COPY)
                .label(isCopied ? state.copiedLabel() : state.copyLabel());
        });

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("external-link-panel")
            .width(maxPanelW)
            .children(
                header,
                hairline(),
                body,
                hairline(),
                footer
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, ExternalLinkDialogState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeEscape);
        root.shortcuts().register(KeyCode.ENTER, 0, state::invokeOpen);
        root.shortcuts().register(KeyCode.KP_ENTER, 0, state::invokeOpen);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("external-link-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("external-link-panel"), snap);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    private static final class UrlWellNode extends UiNode<UrlWellNode> {
        private UrlWellNode() {
            row();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            int bg = theme.isHighContrast() ? theme.surface() : theme.semantics().inputSurface();
            int border = theme.isHighContrast() ? theme.edge() : theme.semantics().inputBorder();
            canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
