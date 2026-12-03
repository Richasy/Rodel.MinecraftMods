package io.github.richasy.rodel.ui.screens.system;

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
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Centered architectural server-disconnection panel presenting the disconnect reason in a
 * scrollable error well, one-click clipboard copy via {@code PlatformServices.setClipboard},
 * optional report link &amp; report folder actions, and a primary return CTA.
 */
public final class DisconnectedView {
    private DisconnectedView() {}

    public static Box compose(DisconnectedState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 680f;
        float maxPanelW = compact ? Math.max(320f, logicalWidth - 32f) : 560f;

        Box root = Ui.column()
            .id("disconnected-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(UiTheme::surfaceBottomSheen);

        // --- 1. Header ---
        Box headerText = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(3f)
            .children(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("disconnected-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> t.semantics().critical()),
                Ui.label(state.title())
                    .id("disconnected-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(18f)
                    .widthPercent(1f)
            );

        Box header = Ui.row()
            .id("disconnected-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(20f, 0f, 20f, 0f)
            .gap(14f)
            .alignItems(FlexAlign.CENTER)
            .children(new DisconnectIconFrame(), headerText);

        // --- 2. Scrollable Error Reason Well ---
        ConfirmDialogView.WrappedCopyNode reasonText = new ConfirmDialogView.WrappedCopyNode(
            state.reason(),
            13.5f
        );
        reasonText.id("disconnected-reason").widthPercent(1f);

        Box reasonContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(14f, 12f)
            .children(reasonText);

        ScrollArea reasonScroll = Ui.scrollArea()
            .id("disconnected-reason-scroll")
            .widthPercent(1f)
            .minHeight(64f)
            .maxHeight(compact ? 180f : 220f)
            .children(reasonContent);

        ErrorWellNode errorWell = new ErrorWellNode();
        errorWell.id("disconnected-reason-well").widthPercent(1f).children(reasonScroll);

        // --- 3. Secondary Diagnostic Actions (Copy Error / Report Link / Report Folder) ---
        BevelButton copyButton = Ui.button(
            state.copied().get() ? state.copiedErrorLabel() : state.copyErrorLabel()
        )
            .id("disconnected-copy")
            .leadingIcon(state.copied().get() ? IconId.CHECK : IconId.COPY)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .enabled(!state.reason().isBlank())
            .onClick(() -> {
                Consumer<String> override = state.onCopyOverride();
                if (override != null) {
                    override.accept(state.reason());
                } else {
                    UiRoot uiRoot = root.root();
                    if (uiRoot != null) {
                        uiRoot.platform().setClipboard(state.reason());
                    }
                }
                state.markCopied();
            });

        Box secondaryRow = Ui.row()
            .id("disconnected-secondary-actions")
            .widthPercent(1f)
            .wrap()
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(copyButton);

        if (state.hasReportLink()) {
            String reportLabel = state.reportLinkLabel();
            secondaryRow.add(
                Ui.button(reportLabel != null ? reportLabel : "")
                    .id("disconnected-report-link")
                    .leadingIcon(IconId.OPEN_EXTERNAL)
                    .height(34f)
                    .fontSize(12.5f)
                    .horizontalPadding(14f)
                    .onClick(state::invokeReportLink)
            );
        }

        if (state.hasOpenReportDir()) {
            String dirLabel = state.openReportDirLabel();
            secondaryRow.add(
                Ui.button(dirLabel != null ? dirLabel : "")
                    .id("disconnected-report-dir")
                    .leadingIcon(IconId.FOLDER_OPEN)
                    .height(34f)
                    .fontSize(12.5f)
                    .horizontalPadding(14f)
                    .onClick(state::invokeOpenReportDir)
            );
        }

        Box body = Ui.column()
            .id("disconnected-body")
            .widthPercent(1f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f)
            .children(errorWell, secondaryRow);

        // --- 4. Primary Footer CTA ---
        BevelButton backButton = Ui.accentButton(state.backButtonLabel())
            .id("disconnected-back")
            .leadingIcon(IconId.ARROW_LEFT)
            .height(38f)
            .fontSize(14f)
            .horizontalPadding(20f)
            .onClick(state::invokeBack);

        Box footer = Ui.row()
            .id("disconnected-footer")
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 14f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.END)
            .children(backButton);

        state.setViewSyncCallback(() -> {
            boolean isCopied = state.copied().get();
            copyButton
                .leadingIcon(isCopied ? IconId.CHECK : IconId.COPY)
                .label(isCopied ? state.copiedErrorLabel() : state.copyErrorLabel());
        });

        SurfacePanel panel = Ui.panel()
            .id("disconnected-panel")
            .acrylic(true)
            .elevatedShadow(true)
            .column()
            .widthPercent(1f)
            .minWidth(Math.min(360f, maxPanelW))
            .maxWidth(maxPanelW)
            .children(
                header,
                hairline(),
                body,
                hairline(),
                footer
            );

        return root.children(panel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        UiNode<?> panel = root.findById("disconnected-panel");
        if (panel == null) {
            return;
        }
        if (instant) {
            panel.visual().offsetX(0f).offsetY(0f).opacity(1f);
            return;
        }
        motion.animateEntrance(panel, 0f, 12f, 0.26f, 0.0f);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    private static final class DisconnectIconFrame extends UiNode<DisconnectIconFrame> {
        private DisconnectIconFrame() {
            size(40f, 40f);
            shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            int accent = theme.semantics().critical();
            int bg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(accent, 0.16f);
            int border = theme.isHighContrast()
                ? accent
                : ColorUtil.withAlpha(accent, 0.45f);
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            float s = 20f;
            canvas.icon(
                IconId.PLUG,
                bounds().x() + (bounds().width() - s) * 0.5f,
                bounds().y() + (bounds().height() - s) * 0.5f,
                s,
                accent
            );
        }
    }

    private static final class ErrorWellNode extends UiNode<ErrorWellNode> {
        private ErrorWellNode() {
            column();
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
