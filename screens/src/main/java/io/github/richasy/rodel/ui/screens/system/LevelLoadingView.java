package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.Locale;

/**
 * Frameless centered terrain-loading screen replacing vanilla {@code LevelLoadingScreen}.
 * Floats a sculpted 3D progressive world-construction miniature figurine directly above clean
 * centered typography and an architectural progress bar with zero outer dialog shell, while
 * preserving Mojang's Nether &amp; End portal backdrops during dimensional transitions.
 */
public final class LevelLoadingView {
    private LevelLoadingView() {}

    public static Box compose(LevelLoadingState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        boolean shortViewport = logicalHeight < 520f;
        float contentW = compact ? Math.max(280f, Math.min(340f, logicalWidth - 40f)) : 380f;
        float dioramaSize = (compact || shortViewport) ? 196f : 264f;
        float progressW = compact ? Math.min(248f, contentW) : 316f;

        Box root = Ui.box()
            .id("level-loading-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("level-loading-backdrop");

        Box scrimStage = Ui.column()
            .id("level-loading-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 20f : 32f)
            .background(t -> {
                if (t.isHighContrast()) {
                    return t.surface();
                }
                boolean portal = state.dimensionStyle().get() != LevelLoadingState.DimensionStyle.STANDARD;
                if (t.isLight()) {
                    // Luminous frosted daylight veil so dark slate typography stays crisp without a dialog card.
                    return ColorUtil.withAlpha(t.surface(), portal ? 0.70f : 0.56f);
                }
                return ColorUtil.withAlpha(t.semantics().overlayScrim(), portal ? 0.36f : 0.46f);
            });

        // --- 1. Frameless Sculpted 3D Progressive World-Construction Figurine ---
        LoadingDioramaNode diorama = new LoadingDioramaNode(state, dioramaSize)
            .id("level-loading-diorama");

        // --- 2. Centered Editorial Typography ---
        Label eyebrowLabel = Ui.label(state.eyebrow().get().toUpperCase(Locale.ROOT))
            .id("level-loading-eyebrow")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(10.5f)
            .color(UiTheme::muted)
            .align(DrawCommand.TextAlign.CENTER)
            .widthPercent(1f);

        Label titleLabel = Ui.label(state.title().get())
            .id("level-loading-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(compact ? 20f : 23f)
            .align(DrawCommand.TextAlign.CENTER)
            .widthPercent(1f);

        Label stageLabel = Ui.label(state.stageText().get())
            .id("level-loading-stage-text")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(13f)
            .muted();

        Label percentLabel = Ui.label("")
            .id("level-loading-percent")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .color(UiTheme::primary)
            .shrink(0f);

        Box progressMetaRow = Ui.row()
            .id("level-loading-meta")
            .widthPercent(1f)
            .gap(8f)
            .justifyContent(Justify.CENTER)
            .alignItems(FlexAlign.CENTER)
            .children(stageLabel, percentLabel);

        Box copyStack = Ui.column()
            .id("level-loading-copy")
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(5f)
            .children(eyebrowLabel, titleLabel, progressMetaRow);

        // --- 3. Sleek Centered Progress Bar ---
        ProgressBar progressBar = Ui.progressBar(state.progress().get())
            .id("level-loading-progress")
            .width(progressW)
            .barHeight(6f);

        Box centerStack = Ui.column()
            .id("level-loading-center")
            .width(contentW)
            .alignItems(FlexAlign.CENTER)
            .gap(compact ? 10f : 12f)
            .children(diorama, copyStack, progressBar);

        Runnable syncAll = () -> {
            boolean isStandard = state.dimensionStyle().get() == LevelLoadingState.DimensionStyle.STANDARD;
            backdrop.visible(isStandard);
            eyebrowLabel.text(state.eyebrow().get().toUpperCase(Locale.ROOT));
            titleLabel.text(state.title().get());
            stageLabel.text(state.stageText().get());

            if (state.hasProgress().get()) {
                float p = state.progress().get();
                progressBar.progress(p);
                int pct = Math.max(0, Math.min(100, (int) Math.floor(p * 100f)));
                percentLabel.text(pct + "%");
                percentLabel.visible(true);
            } else {
                progressBar.indeterminate(true);
                percentLabel.visible(false);
            }
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        scrimStage.children(centerStack);
        return root.children(backdrop, scrimStage);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("level-loading-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("level-loading-center"), snap);
    }
}
