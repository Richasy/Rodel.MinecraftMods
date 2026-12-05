package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

/**
 * Centered frosted architectural progress screen replacing vanilla {@code OptimizeWorldScreen}.
 * Displays live WorldUpgrader status, determinate progress bar, chunk metrics, and a Cancel footer
 * action (no top-right close button).
 */
public final class OptimizeWorldView {
    private OptimizeWorldView() {}

    public static Box compose(OptimizeWorldState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 540f;
        OptimizeWorldStrings strings = state.strings();

        Box root = Ui.box()
            .id("optimize-world-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("optimize-world-backdrop");

        Box scrimStage = Ui.column()
            .id("optimize-world-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.50f : 0.62f));

        // --- Header ---
        Box header = Ui.row()
            .id("optimize-world-header")
            .widthPercent(1f)
            .height(56f)
            .shrink(0f)
            .padding(20f, 0f, 20f, 0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.icon(IconId.WRENCH)
                    .iconSize(20f)
                    .shrink(0f)
                    .color(UiTheme::primary),
                Ui.label(strings.title())
                    .id("optimize-world-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(16.5f)
                    .grow(1f)
                    .minWidth(0f)
            );

        // --- Progress & Live Metrics Body ---
        Label statusLabel = Ui.label(state.statusText().get())
            .id("optimize-world-status")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .grow(1f)
            .minWidth(0f);

        Label percentLabel = Ui.label(strings.formatPercent(0))
            .id("optimize-world-percent")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .color(UiTheme::primary)
            .shrink(0f);

        Box statusRow = Ui.row()
            .widthPercent(1f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(statusLabel, percentLabel);

        ProgressBar progressBar = Ui.progressBar(0.0)
            .id("optimize-world-progress")
            .widthPercent(1f)
            .barHeight(8f);

        Label counterLabel = Ui.label("")
            .id("optimize-world-counter")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .muted()
            .widthPercent(1f);

        Label convertedVal = Ui.label("0")
            .id("optimize-world-converted-val")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(16f);
        Label skippedVal = Ui.label("0")
            .id("optimize-world-skipped-val")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(16f);
        Label totalVal = Ui.label("0")
            .id("optimize-world-total-val")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(16f);

        Box metricsRow = Ui.row()
            .id("optimize-world-metrics")
            .widthPercent(1f)
            .gap(10f)
            .children(
                metricTile(strings.convertedLabel(), convertedVal),
                metricTile(strings.skippedLabel(), skippedVal),
                metricTile(strings.totalLabel(), totalVal)
            );

        Box body = Ui.column()
            .id("optimize-world-body")
            .widthPercent(1f)
            .padding(20f, 18f, 20f, 18f)
            .gap(12f)
            .children(statusRow, progressBar, counterLabel, metricsRow);

        // --- Footer ---
        BevelButton cancelBtn = Ui.button(strings.cancelLabel())
            .id("optimize-world-cancel")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::invokeCancel);

        Box footer = Ui.row()
            .id("optimize-world-footer")
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(Ui.box().grow(1f).minWidth(0f), cancelBtn);

        Runnable syncAll = () -> {
            statusLabel.text(state.statusText().get());
            int total = state.totalChunks().get();
            int converted = state.convertedChunks().get();
            int skipped = state.skippedChunks().get();
            float p = state.progress().get();
            if (total <= 0 && !state.finished().get()) {
                progressBar.indeterminate(true);
                percentLabel.text("");
                counterLabel.visible(false);
            } else {
                progressBar.progress(p);
                int pct = Math.max(0, Math.min(100, (int) Math.floor(p * 100f)));
                percentLabel.text(strings.formatPercent(pct));
                counterLabel.text(strings.formatCounter(converted + skipped, total));
                counterLabel.visible(true);
            }
            convertedVal.text(String.valueOf(converted));
            skippedVal.text(String.valueOf(skipped));
            totalVal.text(String.valueOf(total));
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        FrostedCard panel = new FrostedCard()
            .id("optimize-world-panel")
            .widthPercent(1f)
            .minWidth(Math.min(340f, maxPanelW))
            .maxWidth(maxPanelW)
            .children(header, hairline(), body, hairline(), footer);

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("optimize-world-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("optimize-world-panel"), snap);
    }

    private static Box metricTile(String label, Label valueLabel) {
        return Ui.column()
            .grow(1f)
            .minWidth(0f)
            .padding(12f, 10f)
            .gap(4f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.ink(), t.isLight() ? 0.045f : 0.055f))
            .children(
                Ui.label(label)
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(11f)
                    .muted(),
                valueLabel
            );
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
}
