package io.github.richasy.rodel.ui.screens.pause;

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
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dramatic Living-World Death Screen keeping the live 3D Minecraft world breathing behind a
 * subtle theme-derived crimson veil and full-screen progressive blur, anchored around a sharp
 * 90-degree architectural dossier card and an inline delayed exit confirmation modal.
 */
public final class DeathScreenView {
    public static final String QUIT_CONFIRM_OVERLAY_ID = "death-quit-confirm-dialog";

    private DeathScreenView() {}

    public static Box compose(DeathScreenState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 480f;

        Box root = Ui.box()
            .id("death-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("death-backdrop");

        DeathAtmosphereVeil veil = new DeathAtmosphereVeil()
            .id("death-atmosphere-veil")
            .fillSize()
            .absolute()
            .left(0f)
            .right(0f)
            .top(0f)
            .bottom(0f);

        Box stage = Ui.column()
            .id("death-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f);

        // --- 1. Hero Header (Eyebrow + Monumental Bold Title + Cause of Death) ---
        Box heroBody = Ui.column()
            .id("death-hero")
            .widthPercent(1f)
            .padding(24f, 22f, 24f, 18f)
            .gap(10f);

        if (!state.eyebrow().isBlank()) {
            heroBody.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("death-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> t.semantics().critical())
                    .widthPercent(1f)
            );
        }

        heroBody.add(
            Ui.label(state.title())
                .id("death-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(compact ? 24f : 28f)
                .widthPercent(1f)
        );

        String cause = state.causeOfDeath();
        if (cause != null && !cause.isBlank()) {
            heroBody.add(
                new WrappedProseNode(cause, 14f)
                    .id("death-cause")
                    .widthPercent(1f)
            );
        }

        if (state.hasCauseLink()) {
            String linkLabel = state.causeLinkLabel();
            heroBody.add(
                Ui.button(linkLabel != null ? linkLabel : "")
                    .id("death-cause-link")
                    .subtle()
                    .flat(true)
                    .leadingIcon(IconId.OPEN_EXTERNAL)
                    .height(30f)
                    .fontSize(12.5f)
                    .horizontalPadding(10f)
                    .onClick(state::invokeCauseLink)
            );
        }

        // --- 2. Recessed Score Well ---
        ScoreWellNode scoreWell = new ScoreWellNode();
        scoreWell
            .id("death-score-well")
            .widthPercent(1f)
            .padding(14f, 11f, 14f, 11f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(
                Ui.label(state.scoreLabel())
                    .id("death-score-label")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12.5f)
                    .muted(),
                Ui.label(state.scoreValue())
                    .id("death-score-value")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(18f)
            );
        heroBody.add(scoreWell);

        if (state.hasDraftReport()) {
            String badgeText = state.draftReportBadge();
            heroBody.add(
                Ui.row()
                    .id("death-draft-report-row")
                    .widthPercent(1f)
                    .alignItems(FlexAlign.CENTER)
                    .children(
                        Ui.badge(badgeText != null ? badgeText : "Draft Report", Badge.Tone.WARNING)
                            .id("death-draft-report-badge")
                            .icon(IconId.WARNING)
                            .shrink(0f)
                    )
            );
        }

        // --- 3. Horizontal Equal-Width Action Buttons (20-tick anti-misclick lockout) ---
        EditorialButton respawnBtn = Ui.editorialButton(state.respawnLabel())
            .id("death-respawn")
            .variant(Variant.PRIMARY_SOLID)
            .icon(state.isHardcore() ? IconId.EYE : IconId.REFRESH)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .iconSize(15.5f)
            .enabled(state.isRespawnEnabled())
            .onClick(state::invokeRespawn);

        BevelButton titleBtn = Ui.button(state.titleScreenLabel())
            .id("death-title-btn")
            .leadingIcon(IconId.HOME)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .iconSize(15.5f)
            .horizontalPadding(14f)
            .enabled(state.areActionsEnabled())
            .onClick(state::invokeExitToTitle);

        Box actions = Ui.row()
            .id("death-actions")
            .widthPercent(1f)
            .padding(24f, 16f, 24f, 18f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(respawnBtn, titleBtn);

        state.setViewSyncCallback(() -> {
            respawnBtn.enabled(state.isRespawnEnabled());
            titleBtn.enabled(state.areActionsEnabled());
        });

        DeathPanelCard panel = new DeathPanelCard()
            .id("death-panel")
            .width(maxPanelW)
            .children(
                heroBody,
                hairline(),
                actions
            );

        stage.children(panel);
        return root.children(backdrop, veil, stage);
    }

    /**
     * Opens the inline non-hardcore exit confirmation dialog inside {@code uiRoot}'s overlay host,
     * preserving vanilla's 20-tick lockout and keeping the active screen an instance of
     * {@code DeathScreen} so server-triggered respawns close cleanly.
     */
    public static void openQuitConfirmModal(UiRoot uiRoot, DeathScreenState state, int delayTicks) {
        state.beginQuitConfirmDelay(delayTicks);

        BevelButton confirmExitBtn = Ui.criticalButton(state.quitConfirmYesLabel())
            .id("death-confirm-exit")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .enabled(state.isConfirmActionsEnabled())
            .onClick(() -> {
                if (!state.isConfirmActionsEnabled()) {
                    return;
                }
                uiRoot.overlays().dismiss(QUIT_CONFIRM_OVERLAY_ID);
                state.invokeConfirmedExitToTitle();
            });

        BevelButton respawnBtn = Ui.button(state.quitConfirmNoLabel())
            .id("death-confirm-respawn")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .horizontalPadding(14f)
            .enabled(state.isConfirmActionsEnabled())
            .onClick(() -> {
                if (!state.isConfirmActionsEnabled()) {
                    return;
                }
                uiRoot.overlays().dismiss(QUIT_CONFIRM_OVERLAY_ID);
                state.invokeRespawnFromConfirm();
            });

        state.setConfirmSyncCallback(() -> {
            boolean enabled = state.isConfirmActionsEnabled();
            confirmExitBtn.enabled(enabled);
            respawnBtn.enabled(enabled);
        });

        Box header = Ui.row()
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 14f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.icon(IconId.WARNING)
                    .iconSize(20f)
                    .shrink(0f)
                    .color(t -> t.semantics().critical()),
                Ui.label(state.quitConfirmTitle())
                    .id("death-confirm-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(16.5f)
                    .grow(1f)
                    .minWidth(0f)
            );

        Box body = Ui.column()
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 16f)
            .children(
                new WrappedProseNode(state.quitConfirmMessage(), 13.5f)
                    .id("death-confirm-message")
                    .widthPercent(1f)
            );

        Box footer = Ui.row()
            .widthPercent(1f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(confirmExitBtn, respawnBtn);

        ConfirmModalCard modal = new ConfirmModalCard()
            .id("death-confirm-card")
            .minWidth(360f)
            .maxWidth(480f)
            .children(header, hairline(), body, hairline(), footer);

        uiRoot.overlays().showModal(
            QUIT_CONFIRM_OVERLAY_ID,
            modal,
            true,
            () -> state.setConfirmSyncCallback(null)
        );
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("death-backdrop"), snap);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("death-panel"), snap);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    private static final class DeathAtmosphereVeil extends UiNode<DeathAtmosphereVeil> {
        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            if (theme.isHighContrast()) {
                canvas.shadeGradient(r, theme.surface(), theme.surface(), false);
                return;
            }
            int scrim = theme.semantics().overlayScrim();
            int crimson = theme.semantics().critical();
            int baseTop = ColorUtil.withAlpha(scrim, theme.isLight() ? 0.34f : 0.44f);
            int baseBot = ColorUtil.withAlpha(scrim, theme.isLight() ? 0.48f : 0.62f);
            canvas.shadeGradient(r, baseTop, baseBot, false);

            int crimsonTop = ColorUtil.withAlpha(crimson, theme.isLight() ? 0.08f : 0.22f);
            int crimsonBot = ColorUtil.withAlpha(crimson, theme.isLight() ? 0.12f : 0.14f);
            canvas.shadeGradient(r, crimsonTop, crimsonBot, false);
        }
    }

    private static final class DeathPanelCard extends UiNode<DeathPanelCard> {
        private DeathPanelCard() {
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
                canvas.surface(r, 0f, sem.popoverSurface(), sem.popoverSurface(), 1.5f, sem.critical(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            canvas.shadow(r, radius, 24f, 0f, 0f, 10f, ColorUtil.withAlpha(theme.shadow(), 0.62f), false, false);
            if (theme.acrylicBlurRadius() > 0f) {
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.90f : 0.84f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.84f), BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.94f : 0.90f);
                canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.84f), BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 3f) {
                int accentBar = sem.critical();
                canvas.surface(
                    new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 2f),
                    0f,
                    accentBar,
                    accentBar,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
        }
    }

    private static final class ConfirmModalCard extends UiNode<ConfirmModalCard> {
        private ConfirmModalCard() {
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
            canvas.shadow(r, radius, 18f, 0f, 0f, 8f, theme.shadow(), false, false);
            if (theme.acrylicBlurRadius() > 0f) {
                int glassTint = ColorUtil.withAlpha(sem.popoverSurface(), theme.isLight() ? 0.88f : 0.82f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                canvas.surface(r, radius, 0, 0, 1f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
            } else {
                canvas.surface(r, radius, sem.popoverSurface(), sem.popoverSurface(), 1f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private static final class ScoreWellNode extends UiNode<ScoreWellNode> {
        private ScoreWellNode() {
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

    private static final class WrappedProseNode extends UiNode<WrappedProseNode> {
        private final String text;
        private final float fontSize;

        private WrappedProseNode(String text, float fontSize) {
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
                : (constraint.definiteWidth() ? Math.max(120f, constraint.availableWidth()) : 420f);
            List<String> lines = wrapLines(text, maxW, measurer, fontSize);
            float lineH = measurer.lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float h = known.hasHeight() ? known.height() : Math.max(lineH, lines.size() * lineH);
            return new Size2f(maxW, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (text.isEmpty() || bounds().isEmpty()) {
                return;
            }
            List<String> lines = wrapLines(text, Math.max(40f, bounds().width()), ctx.textMeasurer(), fontSize);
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

        private static List<String> wrapLines(String raw, float maxWidth, TextMeasurer measurer, float size) {
            List<String> out = new ArrayList<>();
            if (raw.isEmpty()) {
                return out;
            }
            int len = raw.length();
            int start = 0;
            while (start <= len) {
                int nl = raw.indexOf('\n', start);
                String paragraph = nl < 0 ? raw.substring(start) : raw.substring(start, nl);
                wrapParagraph(paragraph.replace("\r", ""), maxWidth, measurer, size, out);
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
            float size,
            List<String> out
        ) {
            if (paragraph.isEmpty()) {
                out.add("");
                return;
            }
            if (measurer.measureWidth(paragraph, FontRole.UI_REGULAR, size) <= maxWidth) {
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
                if (line.length() > 0 && measurer.measureWidth(candidate.stripTrailing(), FontRole.UI_REGULAR, size) > maxWidth) {
                    out.add(line.toString().stripTrailing());
                    line.setLength(0);
                    token = token.stripLeading();
                }
                if (measurer.measureWidth(token.stripTrailing(), FontRole.UI_REGULAR, size) > maxWidth) {
                    for (int c = 0; c < token.length(); c++) {
                        char ch = token.charAt(c);
                        if (line.length() > 0 && measurer.measureWidth(line.toString() + ch, FontRole.UI_REGULAR, size) > maxWidth) {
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
