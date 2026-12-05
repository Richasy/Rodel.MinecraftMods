package io.github.richasy.rodel.ui.screens.worlds;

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
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.ArrayList;
import java.util.List;

/**
 * Centered frosted architectural confirmation screen replacing vanilla {@code BackupConfirmScreen}.
 * Provides optional cached-data erasure checkbox and explicit footer actions without a top-right
 * close button.
 */
public final class BackupConfirmView {
    private BackupConfirmView() {}

    public static Box compose(BackupConfirmState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 540f;

        Box root = Ui.box()
            .id("backup-confirm-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("backup-confirm-backdrop");

        Box scrimStage = Ui.column()
            .id("backup-confirm-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.52f : 0.64f));

        Box header = Ui.row()
            .id("backup-confirm-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(20f, 0f, 20f, 0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.icon(IconId.BACKUP)
                    .iconSize(20f)
                    .shrink(0f)
                    .color(UiTheme::primary),
                Ui.label(state.title())
                    .id("backup-confirm-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(17f)
                    .grow(1f)
                    .minWidth(0f)
            );

        Box body = Ui.column()
            .id("backup-confirm-body")
            .widthPercent(1f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f)
            .children(
                new WrappedCopyNode(state.description(), 13.5f)
                    .id("backup-confirm-description")
                    .widthPercent(1f)
            );

        if (state.promptForCacheErase()) {
            Checkbox eraseCheckbox = Ui.checkbox(state.eraseCacheLabel(), state.eraseCache().get())
                .id("backup-confirm-erase-cache")
                .onChange(state::setEraseCache);
            body.add(eraseCheckbox);
        }

        EditorialButton backupBtn = Ui.editorialButton(state.backupAndProceedLabel())
            .id("backup-confirm-backup")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.BACKUP)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13f)
            .onClick(state::invokeBackupAndProceed);

        BevelButton skipBtn = Ui.button(state.skipAndProceedLabel())
            .id("backup-confirm-skip")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13f)
            .horizontalPadding(12f)
            .onClick(state::invokeSkipAndProceed);

        BevelButton cancelBtn = Ui.button(state.cancelLabel())
            .id("backup-confirm-cancel")
            .widthPercent(1f)
            .height(36f)
            .fontSize(13f)
            .onClick(state::invokeCancel);

        Box primaryRow = Ui.row()
            .widthPercent(1f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(backupBtn, skipBtn);

        Box footer = Ui.column()
            .id("backup-confirm-footer")
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 14f)
            .gap(8f)
            .children(primaryRow, cancelBtn);

        FrostedCard panel = new FrostedCard()
            .id("backup-confirm-panel")
            .widthPercent(1f)
            .minWidth(Math.min(340f, maxPanelW))
            .maxWidth(maxPanelW)
            .children(header, hairline(), body, hairline(), footer);

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, BackupConfirmState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeCancel);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("backup-confirm-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("backup-confirm-panel"), snap);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    private static final class FrostedCard extends UiNode<FrostedCard> {
        private FrostedCard() {
            column();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, sem.popoverSurface(), sem.popoverSurface(), 1.5f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            canvas.shadow(r, radius, 20f, 0f, 0f, 8f, ColorUtil.withAlpha(theme.shadow(), 0.56f), false, false);
            if (theme.acrylicBlurRadius() > 0f) {
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.90f : 0.84f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.82f), BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.94f : 0.90f);
                canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.82f), BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.78f : 0.38f);
                canvas.surface(new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f), 0f, topSpecular, topSpecular, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private static final class WrappedCopyNode extends UiNode<WrappedCopyNode> {
        private final String text;
        private final float fontSize;

        private WrappedCopyNode(String text, float fontSize) {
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
                : (constraint.definiteWidth() ? Math.max(120f, constraint.availableWidth()) : 460f);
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
            List<String> lines = wrapLines(text, Math.max(40f, bounds().width()), ctx.textMeasurer(), FontRole.UI_REGULAR, fontSize);
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float y = bounds().y();
            int color = ctx.theme().ink();
            for (String line : lines) {
                canvas.text(line, bounds().x(), y, bounds().width(), FontRole.UI_REGULAR, fontSize, color, DrawCommand.TextAlign.LEFT, false);
                y += lineH;
            }
        }

        private static List<String> wrapLines(String raw, float maxWidth, TextMeasurer measurer, FontRole role, float size) {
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

        private static void wrapParagraph(String paragraph, float maxWidth, TextMeasurer measurer, FontRole role, float size, List<String> out) {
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
