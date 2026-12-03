package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Centered architectural frosted confirmation dialog matching {@code ModalDialog} craft,
 * with leading framed icon, wrapped body copy, optional secondary warning {@link InfoBar},
 * delay-aware buttons, and {@code Esc}/{@code Enter} keyboard shortcuts.
 */
public final class ConfirmDialogView {
    private ConfirmDialogView() {}

    public static Box compose(ConfirmDialogState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 520f;

        Box root = Ui.column()
            .id("confirm-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast() ? t.surface() : t.semantics().overlayScrim());

        // --- 1. Header ---
        FramedIconNode iconBadge = new FramedIconNode(state.icon(), state.isCritical());
        Box header = Ui.row()
            .id("confirm-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(20f, 0f, 20f, 0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                iconBadge,
                Ui.label(state.title())
                    .id("confirm-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(17f)
                    .grow(1f)
                    .minWidth(0f)
            );

        // --- 2. Body ---
        Box body = Ui.column()
            .id("confirm-body")
            .widthPercent(1f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f)
            .children(
                new WrappedCopyNode(state.message(), 13.5f)
                    .id("confirm-message")
                    .widthPercent(1f)
            );

        if (state.hasWarning()) {
            String rawWarnTitle = state.warningTitle();
            String warnTitle = rawWarnTitle != null ? rawWarnTitle : "";
            String warnMsg = state.warningMessage();
            body.add(
                Ui.infoBar(InfoBar.Tone.WARNING, warnTitle, warnMsg)
                    .id("confirm-warning")
                    .closable(false)
            );
        }

        // --- 3. Footer ---
        boolean initialEnabled = state.actionsEnabled().get();
        BevelButton cancelButton = Ui.button(state.cancelLabel())
            .id("confirm-cancel")
            .height(36f)
            .fontSize(13.5f)
            .horizontalPadding(18f)
            .enabled(initialEnabled)
            .onClick(state::invokeCancel);

        BevelButton confirmButton = Ui.button(state.confirmLabel())
            .id("confirm-accept")
            .role(state.isCritical() ? BevelButton.Role.CRITICAL : BevelButton.Role.ACCENT)
            .height(36f)
            .fontSize(13.5f)
            .horizontalPadding(18f)
            .enabled(initialEnabled)
            .onClick(state::invokeConfirm);

        Box footer = Ui.row()
            .id("confirm-footer")
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.END)
            .children(cancelButton, confirmButton);

        state.setViewSyncCallback(() -> {
            boolean enabled = state.actionsEnabled().get();
            cancelButton.enabled(enabled);
            confirmButton.enabled(enabled);
        });

        SurfacePanel panel = Ui.panel()
            .id("confirm-panel")
            .acrylic(true)
            .elevatedShadow(true)
            .column()
            .widthPercent(1f)
            .minWidth(Math.min(340f, maxPanelW))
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

    public static void registerShortcuts(UiRoot root, ConfirmDialogState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeCancel);
        root.shortcuts().register(KeyCode.ENTER, 0, state::invokeConfirm);
        root.shortcuts().register(KeyCode.KP_ENTER, 0, state::invokeConfirm);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        UiNode<?> panel = root.findById("confirm-panel");
        if (panel == null) {
            return;
        }
        if (instant) {
            panel.visual().offsetX(0f).offsetY(0f).opacity(1f);
            return;
        }
        motion.animateEntrance(panel, 0f, 10f, 0.24f, 0.0f);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    private static final class FramedIconNode extends UiNode<FramedIconNode> {
        private final IconId icon;
        private final boolean critical;

        private FramedIconNode(IconId icon, boolean critical) {
            this.icon = icon;
            this.critical = critical;
            size(36f, 36f);
            shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            int accent = critical ? theme.semantics().critical() : theme.primary();
            int bg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(accent, 0.16f);
            int border = theme.isHighContrast()
                ? accent
                : ColorUtil.withAlpha(accent, 0.45f);
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            float s = 18f;
            canvas.icon(
                icon,
                bounds().x() + (bounds().width() - s) * 0.5f,
                bounds().y() + (bounds().height() - s) * 0.5f,
                s,
                accent
            );
        }
    }

    static final class WrappedCopyNode extends UiNode<WrappedCopyNode> {
        private final String text;
        private final float fontSize;

        WrappedCopyNode(String text, float fontSize) {
            this.text = text != null ? text : "";
            this.fontSize = fontSize;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
            float maxW = known.hasWidth()
                ? known.width()
                : (constraint.definiteWidth() ? Math.max(120f, constraint.availableWidth()) : 440f);
            List<String> lines = wrapLines(text, maxW, measurer, FontRole.UI_REGULAR, fontSize);
            float lineH = measurer.lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float h = known.hasHeight() ? known.height() : Math.max(lineH, lines.size() * lineH);
            return new Size2f(maxW, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (text.isEmpty() || bounds().isEmpty()) {
                return;
            }
            List<String> lines = wrapLines(
                text,
                Math.max(40f, bounds().width()),
                ctx.textMeasurer(),
                FontRole.UI_REGULAR,
                fontSize
            );
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float y = bounds().y();
            int color = ctx.theme().ink();
            for (String line : lines) {
                canvas.text(
                    line,
                    bounds().x(),
                    y,
                    bounds().width(),
                    FontRole.UI_REGULAR,
                    fontSize,
                    color,
                    DrawCommand.TextAlign.LEFT,
                    false
                );
                y += lineH;
            }
        }

        private static List<String> wrapLines(
            String raw,
            float maxWidth,
            TextMeasurer measurer,
            FontRole role,
            float size
        ) {
            List<String> out = new ArrayList<>();
            if (raw.isEmpty()) {
                return out;
            }
            int len = raw.length();
            int start = 0;
            while (start <= len) {
                int nl = raw.indexOf('\n', start);
                String paragraph = nl < 0 ? raw.substring(start) : raw.substring(start, nl);
                wrapParagraph(paragraph.replace("\r", ""), maxWidth, measurer, role, size, out);
                if (nl < 0) {
                    break;
                }
                start = nl + 1;
            }
            return out;
        }

        private static void wrapParagraph(
            String paragraph,
            float maxWidth,
            TextMeasurer measurer,
            FontRole role,
            float size,
            List<String> out
        ) {
            if (paragraph.isEmpty()) {
                out.add("");
                return;
            }
            if (measurer.measureWidth(paragraph, role, size) <= maxWidth) {
                out.add(paragraph);
                return;
            }
            StringBuilder line = new StringBuilder();
            int i = 0;
            int n = paragraph.length();
            while (i < n) {
                int nextSpace = paragraph.indexOf(' ', i);
                String token = nextSpace < 0 ? paragraph.substring(i) : paragraph.substring(i, nextSpace + 1);
                String candidate = line + token;
                if (line.length() > 0 && measurer.measureWidth(candidate.stripTrailing(), role, size) > maxWidth) {
                    out.add(line.toString().stripTrailing());
                    line.setLength(0);
                    token = token.stripLeading();
                }
                if (measurer.measureWidth(token.stripTrailing(), role, size) > maxWidth) {
                    for (int c = 0; c < token.length(); c++) {
                        char ch = token.charAt(c);
                        if (line.length() > 0 && measurer.measureWidth(line.toString() + ch, role, size) > maxWidth) {
                            out.add(line.toString().stripTrailing());
                            line.setLength(0);
                        }
                        line.append(ch);
                    }
                } else {
                    line.append(token);
                }
                if (nextSpace < 0) {
                    break;
                }
                i = nextSpace + 1;
            }
            if (line.length() > 0) {
                out.add(line.toString().stripTrailing());
            }
        }
    }
}
