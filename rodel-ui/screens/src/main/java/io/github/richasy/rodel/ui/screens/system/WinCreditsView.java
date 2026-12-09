package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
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
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState.DimensionStyle;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState.CreditLine;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState.LineKind;
import io.github.richasy.rodel.ui.screens.title.TitlePosterNode;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Editorial cinema view replacing vanilla {@code WinScreen}.
 *
 * <p>In End Poem mode ({@code poemMode == true}), composes a two-zone illuminated book-spread
 * obeying strict alignment separation: a pinned, strictly centered Left Illustration Folio
 * (floating 3D End Island diorama, 3D sculpted title crest, literary epigraph plate, live movement
 * chapter subtitle, minimal reading progress hairline, and quiet centered playback controls) paired
 * with a pure, strictly left-aligned Right Poetry Page over a procedural deep-space cosmos shader.
 * In Menu Credits mode ({@code poemMode == false}), renders the crisp centered editorial roll over
 * the frosted alpine-fjord vista.
 */
public final class WinCreditsView {
    public static final String END_COSMOS_EFFECT_ID = "rodel_ui:end_cosmos";
    public static final float BOOK_SPREAD_MIN_WIDTH = 760f;

    public record EndCosmosPayload(
        float timeSeconds,
        float splitFraction,
        float progressFraction,
        float haloCenterY,
        float creditsBlend
    ) {}

    private WinCreditsView() {}

    public static float computeLeftFolioWidth(float logicalWidth) {
        if (logicalWidth < BOOK_SPREAD_MIN_WIDTH) {
            return 0f;
        }
        return Math.max(340f, Math.min(496f, logicalWidth * 0.39f));
    }

    public static Box compose(WinCreditsState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 700f;
        boolean poem = state.poemMode();
        boolean bookSpread = poem && logicalWidth >= BOOK_SPREAD_MIN_WIDTH;
        float leftFolioW = bookSpread ? computeLeftFolioWidth(logicalWidth) : 0f;
        WinCreditsState.Strings strings = state.strings();

        Box root = Ui.box()
            .id("win-credits-root")
            .fillSize();

        if (!poem) {
            LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
                .id("win-credits-backdrop");
            root.add(backdrop);

            Box veil = Ui.box()
                .id("win-credits-veil")
                .absolute()
                .left(0f)
                .top(0f)
                .fillSize()
                .background(t -> {
                    if (t.isHighContrast()) {
                        return t.surface();
                    }
                    return t.isLight()
                        ? ColorUtil.withAlpha(t.surface(), 0.76f)
                        : ColorUtil.withAlpha(t.semantics().overlayScrim(), 0.72f);
                });
            root.add(veil);
        }

        CreditsScrollCanvas scrollCanvas = new CreditsScrollCanvas(state)
            .id("win-credits-canvas")
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize();
        root.add(scrollCanvas);

        // --- Quiet Top-Left Return Anchor ---
        BevelButton skipBtn = Ui.button(strings.skipLabel())
            .id("win-credits-skip")
            .leadingIcon(IconId.ARROW_LEFT)
            .frosted(!poem)
            .height(34f)
            .fontSize(13f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(state::invokeFinish);

        Badge progressBadge = Ui.badge("0%")
            .id("win-credits-progress-badge")
            .tone(Badge.Tone.NEUTRAL)
            .shrink(0f);

        Box topLeftHud = Ui.row()
            .id("win-credits-top-hud")
            .absolute()
            .left(compact ? 16f : 28f)
            .top(compact ? 14f : 22f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(skipBtn, progressBadge);
        if (bookSpread) {
            progressBadge.visible(false);
        }

        // --- Quiet Playback Controls ---
        BevelButton pauseBtn = Ui.button(strings.pauseLabel())
            .id("win-credits-pause")
            .frosted(!poem)
            .height(bookSpread ? 30f : 32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::togglePaused);

        BevelButton speedBtn = Ui.button(strings.speedLabel() + " · " + state.speedBadgeText())
            .id("win-credits-speed")
            .frosted(!poem)
            .height(bookSpread ? 30f : 32f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::cycleSpeed);

        Label hintLabel = Ui.label(strings.hintLabel())
            .id("win-credits-hint")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(bookSpread ? 11f : 11.5f)
            .color(t -> poem ? ColorUtil.withAlpha(RodelThemes.DARK.ink(), bookSpread ? 0.56f : 0.74f) : t.muted())
            .shrink(0f);

        Box bottomBar;
        if (bookSpread) {
            bottomBar = Ui.column()
                .id("win-credits-controls")
                .absolute()
                .left(0f)
                .bottom(22f)
                .width(leftFolioW)
                .alignItems(FlexAlign.CENTER)
                .gap(9f)
                .children(
                    Ui.row()
                        .gap(8f)
                        .alignItems(FlexAlign.CENTER)
                        .children(pauseBtn, speedBtn),
                    hintLabel
                );
        } else {
            bottomBar = Ui.row()
                .id("win-credits-controls")
                .widthPercent(1f)
                .absolute()
                .left(0f)
                .bottom(compact ? 14f : 22f)
                .padding(compact ? 16f : 28f, 0f, compact ? 16f : 28f, 0f)
                .justifyContent(Justify.SPACE_BETWEEN)
                .alignItems(FlexAlign.CENTER)
                .children(
                    hintLabel,
                    Ui.row()
                        .gap(8f)
                        .alignItems(FlexAlign.CENTER)
                        .children(pauseBtn, speedBtn)
                );
            if (compact) {
                hintLabel.visible(false);
            }
        }

        Runnable syncHud = () -> {
            int pct = Math.max(0, Math.min(100, Math.round(state.progressFraction().get() * 100f)));
            progressBadge.text(pct + "%");
            pauseBtn.label(state.paused().get() ? strings.resumeLabel() : strings.pauseLabel());
            speedBtn.label(strings.speedLabel() + " · " + state.speedBadgeText());
        };
        state.setViewSyncCallback(syncHud);
        syncHud.run();

        root.add(topLeftHud);
        root.add(bottomBar);
        return root;
    }

    public static void registerShortcuts(UiRoot root, WinCreditsState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeFinish);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        var backdrop = root.findById("win-credits-backdrop");
        if (backdrop != null) {
            ScreenMotion.playBackdropCurtain(backdrop, snap || preserveBackdropCurtain);
        }
    }

    /**
     * Custom smooth-scrolling editorial canvas rendering the 3D title crest, literary two-voice
     * serif End Poem typography (with feathered cosmic reading stage, antiphonal Roman/Italic
     * stanzas, stanza margin hair-rules, centered cosmic chorus, and solemn finale), and
     * structured Credits sections with soft top/bottom cinema fades and mouse-wheel scrubbing.
     */
    private static final class CreditsScrollCanvas extends UiNode<CreditsScrollCanvas> {
        private record LaidOutLine(
            LineKind kind,
            String text,
            float xOffset,
            float maxWidth,
            DrawCommand.TextAlign align,
            float yOffset,
            float fontSize,
            FontRole role,
            boolean finaleClosing,
            boolean epigraphAttribution
        ) {}

        private record StanzaRule(
            LineKind kind,
            float xOffset,
            float topY,
            float bottomY
        ) {}

        private record ChapterAnchor(
            float yOffset,
            String title
        ) {}

        private final WinCreditsState state;
        private float elapsedSeconds;
        private float cachedColumnWidth = -1f;
        private boolean cachedBookSpread;
        private List<LaidOutLine> laidOut = List.of();
        private List<StanzaRule> stanzaRules = List.of();
        private List<ChapterAnchor> chapterAnchors = List.of();
        private float crestHeight = 148f;
        private float totalHeight = 1000f;
        private float creditsTransStart = -1f;
        private float creditsTransEnd = -1f;
        private float displayCreditsBlend = 0f;
        private boolean blendInitialized;

        CreditsScrollCanvas(WinCreditsState state) {
            this.state = state;
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean onScroll(float x, float y, double deltaX, double deltaY) {
            state.scrubBy((float) (-deltaY * 72.0));
            return true;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            if (!instant) {
                elapsedSeconds += Math.max(0f, Math.min(deltaSeconds, 0.1f));
                state.advance(deltaSeconds);
            }
            if (state.poemMode() && creditsTransEnd > creditsTransStart + 1f) {
                float target = computeTargetCreditsBlend(state.scrollPixels().get());
                if (instant || !blendInitialized) {
                    displayCreditsBlend = target;
                    blendInitialized = true;
                } else {
                    float dt = Math.max(0f, Math.min(deltaSeconds, 0.1f));
                    float k = 1f - (float) Math.exp(-dt * 10.0f);
                    displayCreditsBlend += (target - displayCreditsBlend) * k;
                    if (Math.abs(target - displayCreditsBlend) < 0.001f) {
                        displayCreditsBlend = target;
                    }
                }
                state.setCreditsTransitionProgress(displayCreditsBlend);
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            boolean poem = state.poemMode();
            if (!poem) {
                renderMenuCredits(canvas, ctx, r, theme);
                return;
            }
            renderEndPoemSpread(canvas, ctx, r, theme);
        }

        private void renderMenuCredits(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
            float stageW = Math.max(260f, Math.min(620f, r.width() - 80f));
            float stageX = r.x() + (r.width() - stageW) * 0.5f;
            ensureLaidOut(stageW, false, ctx.textMeasurer());

            float startY = r.y() + Math.min(r.height() * 0.36f, 220f);
            float baseY = startY - state.scrollPixels().get();
            float crestW = Math.min(480f, stageW);
            float crestH = crestW * (840f / 2880f);
            if (baseY + crestH > r.y() - 40f && baseY < r.bottom() + 40f) {
                Rect crestRect = new Rect(r.x() + (r.width() - crestW) * 0.5f, baseY, crestW, crestH);
                canvas.customEffect(
                    crestRect,
                    TitlePosterNode.EFFECT_ID,
                    new TitlePosterNode.Payload(
                        0f,
                        0f,
                        theme.isHighContrast() ? 0f : elapsedSeconds,
                        1f,
                        theme.isLight(),
                        theme.isHighContrast()
                    )
                );
            }

            for (LaidOutLine line : laidOut) {
                float y = baseY + line.yOffset();
                if (y + 36f < r.y() || y > r.bottom()) {
                    continue;
                }
                float alpha = computeFadeAlpha(y, r, false);
                if (alpha <= 0.02f) {
                    continue;
                }
                if (line.kind() == LineKind.SECTION_HEADING) {
                    int ruleCol = ColorUtil.withAlpha(theme.primary(), alpha * 0.42f);
                    float ruleW = Math.min(220f, stageW * 0.46f);
                    canvas.surface(
                        new Rect(r.x() + (r.width() - ruleW) * 0.5f, y - 10f, ruleW, 1f),
                        0f,
                        ruleCol,
                        ruleCol,
                        0f,
                        0,
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    );
                }
                int baseColor = resolveLineColor(line.kind(), theme, false, false);
                int finalColor = alpha < 0.99f ? ColorUtil.withAlpha(baseColor, alpha) : baseColor;
                canvas.text(
                    line.text(),
                    stageX + line.xOffset(),
                    y,
                    line.maxWidth(),
                    line.role(),
                    line.fontSize(),
                    finalColor,
                    line.align(),
                    false
                );
            }
        }

        private void renderEndPoemSpread(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
            boolean bookSpread = r.width() >= BOOK_SPREAD_MIN_WIDTH;
            float leftW = bookSpread ? computeLeftFolioWidth(r.width()) : 0f;
            float scrollY = state.scrollPixels().get();
            float progress = state.progressFraction().get();

            // Lay out poetry & credits columns first so transition bounds [creditsTransStart, creditsTransEnd]
            // are exact before rendering the cosmos shader and the morphing 3D diorama frontispiece.
            float rightX = bookSpread ? (r.x() + leftW) : r.x();
            float rightW = bookSpread ? (r.width() - leftW) : r.width();
            float poemColW = Math.max(260f, Math.min(580f, rightW - (bookSpread ? 96f : 64f)));
            float poemX = rightX + (rightW - poemColW) * 0.5f;
            ensureLaidOut(poemColW, bookSpread, ctx.textMeasurer());

            float targetBlend = computeTargetCreditsBlend(scrollY);
            if (!blendInitialized || theme.isHighContrast()) {
                displayCreditsBlend = targetBlend;
                blendInitialized = true;
                state.setCreditsTransitionProgress(displayCreditsBlend);
            }
            float creditsBlend = displayCreditsBlend;

            float topSafe = 64f;
            float botSafe = r.height() - 96f;
            float availH = Math.max(240f, botSafe - topSafe);
            float dioramaSize = bookSpread
                ? Math.max(148f, Math.min(220f, Math.min(leftW - 120f, availH * 0.44f)))
                : 0f;
            float leftCrestW = bookSpread ? Math.max(220f, Math.min(296f, leftW - 92f)) : 0f;
            float leftCrestH = leftCrestW * (840f / 2880f);
            float plateStackH = dioramaSize + 10f + leftCrestH + 22f + 18f + 12f + 16f + 22f + 22f;
            float stackTop = topSafe + Math.max(0f, (availH - plateStackH) * 0.44f);
            float dioramaCenterY = stackTop + dioramaSize * 0.5f;

            // 1. Full-viewport procedural cosmos shader morphing smoothly from End Night -> Overworld Dawn
            if (theme.isHighContrast()) {
                int hc = RodelThemes.HIGH_CONTRAST.surface();
                canvas.surface(r, 0f, hc, hc, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            } else {
                canvas.customEffect(
                    r,
                    END_COSMOS_EFFECT_ID,
                    new EndCosmosPayload(
                        elapsedSeconds,
                        bookSpread ? (leftW / Math.max(1f, r.width())) : 0f,
                        progress,
                        bookSpread ? (dioramaCenterY / Math.max(1f, r.height())) : 0.36f,
                        creditsBlend
                    )
                );
            }

            // 2. Left Illuminated Frontispiece Plate (100% strictly center-aligned on its own axis)
            if (bookSpread) {
                renderLeftFrontispiece(
                    canvas,
                    ctx,
                    r,
                    theme,
                    leftW,
                    stackTop,
                    dioramaSize,
                    leftCrestW,
                    leftCrestH,
                    scrollY,
                    progress,
                    creditsBlend
                );
            }

            // 4. Right Pure Left-Aligned Poetry Page (one unified typographic spine)
            float startY = r.y() + Math.min(r.height() * (bookSpread ? 0.20f : 0.22f), bookSpread ? 140f : 148f);
            float baseY = startY - scrollY;
            float spineAbsX = poemX + 18f;

            if (!bookSpread) {
                float cW = Math.min(340f, poemColW - 20f);
                float cH = cW * (840f / 2880f);
                if (baseY + cH > r.y() - 40f && baseY < r.bottom() + 40f) {
                    canvas.customEffect(
                        new Rect(spineAbsX, baseY, cW, cH),
                        TitlePosterNode.EFFECT_ID,
                        new TitlePosterNode.Payload(
                            0f,
                            0f,
                            theme.isHighContrast() ? 0f : elapsedSeconds,
                            1f,
                            false,
                            theme.isHighContrast()
                        )
                    );
                }
                if (!state.strings().eyebrow().isBlank()) {
                    float plateY = baseY + cH + 18f;
                    float plateAlpha = computeFadeAlpha(plateY, r, true);
                    if (plateAlpha > 0.02f && plateY + 24f >= r.y() && plateY <= r.bottom()) {
                        int inkBase = theme.isHighContrast() ? theme.ink() : RodelThemes.DARK.ink();
                        canvas.text(
                            "◇  " + state.strings().eyebrow().toUpperCase(Locale.ROOT),
                            spineAbsX,
                            plateY,
                            poemColW - 20f,
                            FontRole.SERIF_REGULAR,
                            12.5f,
                            ColorUtil.withAlpha(inkBase, (theme.isHighContrast() ? 1f : 0.76f) * plateAlpha),
                            DrawCommand.TextAlign.LEFT,
                            false
                        );
                    }
                }
            }

            for (StanzaRule rule : stanzaRules) {
                float topY = baseY + rule.topY();
                float botY = baseY + rule.bottomY();
                if (botY < r.y() || topY > r.bottom()) {
                    continue;
                }
                float alpha = computeFadeAlpha((topY + botY) * 0.5f, r, true);
                if (alpha <= 0.02f) {
                    continue;
                }
                float drawTop = Math.max(r.y(), topY);
                float drawBot = Math.min(r.bottom(), botY);
                if (drawBot - drawTop < 2f) {
                    continue;
                }
                int voiceColor = resolveLineColor(rule.kind(), theme, true, false);
                int ruleCol = ColorUtil.withAlpha(voiceColor, (theme.isHighContrast() ? 0.85f : 0.38f) * alpha);
                canvas.surface(
                    new Rect(poemX + rule.xOffset(), drawTop, 1.5f, drawBot - drawTop),
                    0f,
                    ruleCol,
                    ruleCol,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }

            for (LaidOutLine line : laidOut) {
                float y = baseY + line.yOffset();
                if (y + 44f < r.y() || y > r.bottom()) {
                    continue;
                }
                float alpha = computeFadeAlpha(y, r, true);
                if (alpha <= 0.02f) {
                    continue;
                }

                if (line.kind() == LineKind.POEM_STANZA_BREAK) {
                    int inkBase = theme.isHighContrast() ? theme.ink() : RodelThemes.DARK.ink();
                    int ornCol = ColorUtil.withAlpha(inkBase, (theme.isHighContrast() ? 0.90f : 0.56f) * alpha);
                    int ruleCol = ColorUtil.withAlpha(inkBase, (theme.isHighContrast() ? 0.65f : 0.22f) * alpha);
                    float ornW = ctx.textMeasurer().measureWidth("◇", line.role(), line.fontSize());
                    float ornH = ctx.textMeasurer().lineHeight(line.role(), line.fontSize());
                    float ruleY = y + ornH * 0.5f;
                    canvas.text(
                        "◇",
                        poemX + line.xOffset(),
                        y,
                        24f,
                        line.role(),
                        line.fontSize(),
                        ornCol,
                        DrawCommand.TextAlign.LEFT,
                        false
                    );
                    canvas.surface(
                        new Rect(poemX + line.xOffset() + ornW + 12f, ruleY, 136f, 1f),
                        0f,
                        ruleCol,
                        ruleCol,
                        0f,
                        0,
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    );
                    continue;
                }

                if (line.kind() == LineKind.SECTION_HEADING) {
                    int ruleCol = ColorUtil.withAlpha(
                        theme.isHighContrast() ? theme.primary() : RodelThemes.DARK.semantics().warning(),
                        alpha * 0.44f
                    );
                    canvas.surface(
                        new Rect(poemX + line.xOffset(), y - 10f, 168f, 1f),
                        0f,
                        ruleCol,
                        ruleCol,
                        0f,
                        0,
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    );
                }

                int baseColor = resolveLineColor(line.kind(), theme, true, line.epigraphAttribution());
                int finalColor = alpha < 0.99f ? ColorUtil.withAlpha(baseColor, alpha) : baseColor;
                canvas.text(
                    line.text(),
                    poemX + line.xOffset(),
                    y,
                    line.maxWidth(),
                    line.role(),
                    line.fontSize(),
                    finalColor,
                    line.align(),
                    false
                );

                if (line.finaleClosing()) {
                    float lineH = ctx.textMeasurer().lineHeight(line.role(), line.fontSize());
                    int inkBase = theme.isHighContrast() ? theme.ink() : RodelThemes.DARK.ink();
                    int closeRuleCol = ColorUtil.withAlpha(inkBase, (theme.isHighContrast() ? 0.85f : 0.36f) * alpha);
                    canvas.surface(
                        new Rect(poemX + line.xOffset(), y + lineH + 14f, 124f, 1f),
                        0f,
                        closeRuleCol,
                        closeRuleCol,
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

        private void renderLeftFrontispiece(
            SceneCanvas canvas,
            UiContext ctx,
            Rect r,
            UiTheme theme,
            float leftW,
            float stackTop,
            float dioramaSize,
            float crestW,
            float crestH,
            float scrollY,
            float progress,
            float creditsBlend
        ) {
            UiTheme dark = RodelThemes.DARK;
            int inkBase = theme.isHighContrast() ? theme.ink() : dark.ink();
            float centerX = r.x() + leftW * 0.5f;
            float t = Math.max(0f, Math.min(1f, creditsBlend));

            // Interruptible & scrubbable brick-by-brick metamorphosis:
            // t in [0.00..0.44]: End Island disassembles brick-by-brick down to its display baseplate;
            // t around 0.50: weightless dawn breath swaps baseplate seamlessly to Overworld;
            // t in [0.56..0.98]: Sunlit Overworld Island builds brick-by-brick onto the baseplate.
            DimensionStyle dioramaStyle = t < 0.50f ? DimensionStyle.END_PORTAL : DimensionStyle.STANDARD;
            float dioramaBuild = t < 0.50f
                ? (1f - smoothstep(0.02f, 0.44f, t))
                : smoothstep(0.56f, 0.98f, t);
            float dioramaOpacity = 1f;
            float dioramaLiftY = 0f;
            if (!theme.isHighContrast() && t > 0.40f && t < 0.60f) {
                float distMid = Math.abs(t - 0.50f) / 0.10f;
                float dip = distMid * distMid * (3f - 2f * distMid);
                dioramaOpacity = 0.30f + 0.70f * dip;
                dioramaLiftY = -(1f - dip) * 8f;
            }

            Rect dioramaRect = new Rect(centerX - dioramaSize * 0.5f, stackTop, dioramaSize, dioramaSize);
            boolean useTransform = dioramaOpacity < 0.999f || Math.abs(dioramaLiftY) > 0.05f;
            if (useTransform) {
                canvas.pushTransform(0f, dioramaLiftY, dioramaOpacity);
            }
            canvas.customEffect(
                dioramaRect,
                LoadingDioramaNode.EFFECT_ID,
                new LoadingDioramaNode.Payload(
                    dioramaStyle,
                    dioramaBuild,
                    false,
                    theme.isHighContrast() ? 0f : elapsedSeconds,
                    false,
                    theme.isHighContrast(),
                    null
                )
            );
            if (useTransform) {
                canvas.popTransform();
            }

            float crestY = stackTop + dioramaSize + 10f;
            Rect crestRect = new Rect(centerX - crestW * 0.5f, crestY, crestW, crestH);
            canvas.customEffect(
                crestRect,
                TitlePosterNode.EFFECT_ID,
                new TitlePosterNode.Payload(
                    0f,
                    0f,
                    theme.isHighContrast() ? 0f : elapsedSeconds,
                    1f,
                    false,
                    theme.isHighContrast()
                )
            );

            float curY = crestY + crestH + 22f;
            String poemEyebrow = state.strings().eyebrow();
            String creditsEyebrow = state.strings().creditsEyebrow().isBlank()
                ? poemEyebrow
                : state.strings().creditsEyebrow();
            boolean showCreditsPlate = t >= 0.50f && !creditsEyebrow.isBlank();
            String activeEyebrow = showCreditsPlate ? creditsEyebrow : poemEyebrow;
            float plateFade = 1f;
            float plateDriftY = 0f;
            if (!poemEyebrow.equals(creditsEyebrow) && t > 0.32f && t < 0.68f) {
                if (t < 0.50f) {
                    float u = (t - 0.32f) / 0.18f;
                    plateFade = 1f - u * u * (3f - 2f * u);
                    plateDriftY = -5f * u;
                } else {
                    float u = (t - 0.50f) / 0.18f;
                    plateFade = u * u * (3f - 2f * u);
                    plateDriftY = 5f * (1f - u);
                }
            }
            if (!activeEyebrow.isBlank()) {
                String plateLabel = "◇  " + activeEyebrow.toUpperCase(Locale.ROOT) + "  ◇";
                float labelW = ctx.textMeasurer().measureWidth(plateLabel, FontRole.SERIF_REGULAR, 13.5f);
                float labelH = ctx.textMeasurer().lineHeight(FontRole.SERIF_REGULAR, 13.5f);
                if (plateFade > 0.02f) {
                    int plateInk = ColorUtil.withAlpha(inkBase, (theme.isHighContrast() ? 1f : 0.88f) * plateFade);
                    int ruleCol = ColorUtil.withAlpha(inkBase, (theme.isHighContrast() ? 0.72f : 0.28f) * plateFade);
                    float ruleW = Math.min(46f, Math.max(18f, (leftW - labelW - 72f) * 0.35f));
                    float ruleY = curY + plateDriftY + labelH * 0.5f;
                    if (ruleW >= 18f) {
                        canvas.surface(
                            new Rect(centerX - labelW * 0.5f - 12f - ruleW, ruleY, ruleW, 1f),
                            0f, ruleCol, ruleCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0
                        );
                        canvas.surface(
                            new Rect(centerX + labelW * 0.5f + 12f, ruleY, ruleW, 1f),
                            0f, ruleCol, ruleCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0
                        );
                    }
                    canvas.text(
                        plateLabel,
                        r.x() + 24f,
                        curY + plateDriftY,
                        leftW - 48f,
                        FontRole.SERIF_REGULAR,
                        13.5f,
                        plateInk,
                        DrawCommand.TextAlign.CENTER,
                        false
                    );
                }
                curY += labelH + 12f;
            }

            String activeChapter = resolveActiveChapter(scrollY, t);
            float metaFade = 1f;
            if (t > 0.38f && t < 0.62f) {
                float distMid = Math.abs(t - 0.50f) / 0.12f;
                metaFade = distMid * distMid * (3f - 2f * distMid);
            }
            int poemAccent = ColorUtil.lerp(dark.semantics().info(), dark.ink(), 0.52f);
            int dawnAccent = ColorUtil.lerp(dark.semantics().warning(), dark.ink(), 0.42f);
            int blendedAccent = ColorUtil.lerp(poemAccent, dawnAccent, t);
            if (!activeChapter.isBlank()) {
                int chapCol = theme.isHighContrast()
                    ? ColorUtil.withAlpha(theme.semantics().info(), metaFade)
                    : ColorUtil.withAlpha(blendedAccent, 0.84f * metaFade);
                float chapH = ctx.textMeasurer().lineHeight(FontRole.SERIF_ITALIC, 13f);
                if (metaFade > 0.02f) {
                    canvas.text(
                        activeChapter,
                        r.x() + 24f,
                        curY,
                        leftW - 48f,
                        FontRole.SERIF_ITALIC,
                        13f,
                        chapCol,
                        DrawCommand.TextAlign.CENTER,
                        true
                    );
                }
                curY += chapH + 22f;
            } else {
                curY += 16f;
            }

            // Phase-aware segmented progress hairline: tracks End Poem 0..100%, then morphs smoothly
            // into Dawn-gold Credits 0..100% once the Overworld transition crosses t = 0.50.
            float displayProgress = progress;
            if (creditsTransEnd > creditsTransStart + 1f) {
                if (t < 0.50f) {
                    displayProgress = Math.max(0f, Math.min(1f, scrollY / Math.max(1f, creditsTransStart)));
                } else {
                    displayProgress = Math.max(
                        0f,
                        Math.min(1f, (scrollY - creditsTransEnd) / Math.max(1f, totalHeight - creditsTransEnd))
                    );
                }
            }
            float trackW = Math.min(176f, leftW - 120f);
            float trackX = centerX - trackW * 0.5f;
            int trackCol = ColorUtil.withAlpha(inkBase, theme.isHighContrast() ? 0.45f : 0.16f);
            int fillCol = theme.isHighContrast()
                ? ColorUtil.withAlpha(theme.primary(), metaFade)
                : ColorUtil.withAlpha(blendedAccent, 0.88f * metaFade);
            canvas.surface(new Rect(trackX, curY, trackW, 1.5f), 0f, trackCol, trackCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            float fillW = Math.max(0f, Math.min(trackW, trackW * displayProgress));
            if (fillW >= 1f && metaFade > 0.02f) {
                canvas.surface(new Rect(trackX, curY, fillW, 1.5f), 0f, fillCol, fillCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            int pct = Math.max(0, Math.min(100, Math.round(displayProgress * 100f)));
            if (metaFade > 0.02f) {
                canvas.text(
                    pct + "%",
                    r.x() + 24f,
                    curY + 9f,
                    leftW - 48f,
                    FontRole.SERIF_REGULAR,
                    11.5f,
                    ColorUtil.withAlpha(inkBase, (theme.isHighContrast() ? 0.90f : 0.56f) * metaFade),
                    DrawCommand.TextAlign.CENTER,
                    false
                );
            }

            float seamX = r.x() + leftW;
            float seamTop = r.y() + 48f;
            float seamBot = r.bottom() - 48f;
            float seamH = Math.max(0f, seamBot - seamTop);
            if (seamH > 120f) {
                float fadeSeg = 64f;
                int edgeCol = ColorUtil.withAlpha(inkBase, theme.isHighContrast() ? 0.35f : 0.05f);
                int midCol = ColorUtil.withAlpha(inkBase, theme.isHighContrast() ? 0.65f : 0.13f);
                canvas.surface(new Rect(seamX, seamTop, 1f, fadeSeg), 0f, edgeCol, edgeCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(
                    new Rect(seamX, seamTop + fadeSeg, 1f, seamH - fadeSeg * 2f),
                    0f, midCol, midCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0
                );
                canvas.surface(
                    new Rect(seamX, seamBot - fadeSeg, 1f, fadeSeg),
                    0f, edgeCol, edgeCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0
                );
            }
        }

        private String resolveActiveChapter(float scrollY, float creditsBlend) {
            if (creditsTransEnd > creditsTransStart + 1f && creditsBlend >= 0.50f) {
                String epilogue = state.strings().chapterEpilogue();
                Float epiY = state.firstYOffsetOf(LineKind.POEM_EPIGRAPH);
                if (epiY != null && !epilogue.isBlank() && scrollY + 220f >= epiY) {
                    return epilogue;
                }
                if (!state.strings().chapterCredits().isBlank()) {
                    return state.strings().chapterCredits();
                }
            }
            String active = state.strings().chapterOpening();
            float triggerY = scrollY + 180f;
            for (ChapterAnchor anchor : chapterAnchors) {
                if (creditsTransEnd > creditsTransStart + 1f
                    && creditsBlend < 0.50f
                    && anchor.yOffset() >= creditsTransEnd - 40f) {
                    continue;
                }
                if (triggerY >= anchor.yOffset() && !anchor.title().isBlank()) {
                    active = anchor.title();
                }
            }
            return active;
        }

        private float computeTargetCreditsBlend(float scrollY) {
            if (creditsTransEnd <= creditsTransStart + 1f) {
                return 0f;
            }
            float raw = (scrollY - creditsTransStart) / (creditsTransEnd - creditsTransStart);
            return Math.max(0f, Math.min(1f, raw));
        }

        private static float smoothstep(float edge0, float edge1, float x) {
            float u = Math.max(0f, Math.min(1f, (x - edge0) / Math.max(1e-4f, edge1 - edge0)));
            return u * u * (3f - 2f * u);
        }

        private static float computeFadeAlpha(float y, Rect r, boolean poem) {
            float fadeTop = r.y() + (poem ? 92f : 68f);
            float fadeBottom = r.bottom() - (poem ? 86f : 68f);
            float fadeBand = poem ? 104f : 78f;
            float t = 1f;
            if (y < fadeTop) {
                t = Math.max(0f, Math.min(1f, (y - (fadeTop - fadeBand)) / fadeBand));
            } else if (y > fadeBottom) {
                t = Math.max(0f, Math.min(1f, ((fadeBottom + fadeBand) - y) / fadeBand));
            }
            return poem ? (t * t * (3f - 2f * t)) : t;
        }

        private int resolveLineColor(LineKind kind, UiTheme theme, boolean poem, boolean epigraphAttribution) {
            if (theme.isHighContrast()) {
                return switch (kind) {
                    case SECTION_HEADING -> theme.primary();
                    case POEM_VOICE_A, POEM_CHORUS_A -> theme.semantics().info();
                    case POEM_VOICE_B, POEM_CHORUS_B -> theme.semantics().success();
                    case POEM_EPIGRAPH -> epigraphAttribution ? theme.muted() : theme.ink();
                    default -> theme.ink();
                };
            }
            if (poem) {
                UiTheme dark = RodelThemes.DARK;
                return switch (kind) {
                    case POEM_VOICE_A -> ColorUtil.lerp(dark.semantics().info(), dark.ink(), 0.42f);
                    case POEM_VOICE_B -> ColorUtil.lerp(dark.semantics().success(), dark.ink(), 0.42f);
                    case POEM_CHORUS_A -> ColorUtil.lerp(dark.semantics().info(), dark.ink(), 0.48f);
                    case POEM_CHORUS_B -> ColorUtil.lerp(dark.semantics().success(), dark.ink(), 0.48f);
                    case POEM_FINALE -> dark.ink();
                    case POEM_EPIGRAPH -> epigraphAttribution
                        ? dark.muted()
                        : ColorUtil.withAlpha(dark.ink(), 0.90f);
                    case POEM_NARRATION -> ColorUtil.withAlpha(dark.ink(), 0.94f);
                    case POEM_STANZA_BREAK -> ColorUtil.withAlpha(dark.ink(), 0.54f);
                    case SECTION_HEADING -> ColorUtil.lerp(dark.semantics().warning(), dark.ink(), 0.25f);
                    case DISCIPLINE -> dark.muted();
                    case CREDIT_NAME -> dark.ink();
                    case BLANK -> 0;
                };
            }
            return switch (kind) {
                case POEM_VOICE_A, POEM_CHORUS_A -> theme.semantics().info();
                case POEM_VOICE_B, POEM_CHORUS_B -> theme.semantics().success();
                case SECTION_HEADING -> theme.primary();
                case DISCIPLINE, POEM_STANZA_BREAK -> theme.muted();
                case POEM_EPIGRAPH -> epigraphAttribution ? theme.muted() : theme.ink();
                case CREDIT_NAME, POEM_NARRATION, POEM_FINALE -> theme.ink();
                case BLANK -> 0;
            };
        }

        private void ensureLaidOut(float stageW, boolean bookSpread, TextMeasurer measurer) {
            if (Math.abs(stageW - cachedColumnWidth) < 2f && bookSpread == cachedBookSpread && !laidOut.isEmpty()) {
                return;
            }
            cachedColumnWidth = stageW;
            cachedBookSpread = bookSpread;
            boolean poem = state.poemMode();
            crestHeight = Math.min(480f, stageW) * (840f / 2880f);
            List<LaidOutLine> out = new ArrayList<>();
            List<StanzaRule> rules = new ArrayList<>();
            List<ChapterAnchor> chapters = new ArrayList<>();
            Map<LineKind, Float> anchors = new EnumMap<>(LineKind.class);

            if (!poem) {
                float y = crestHeight + 48f;
                for (CreditLine raw : state.lines()) {
                    if (raw.kind() == LineKind.BLANK || raw.text().isBlank()) {
                        y += 18f;
                        continue;
                    }
                    FontRole role;
                    float fontSize;
                    float spacingAfter;
                    switch (raw.kind()) {
                        case SECTION_HEADING -> {
                            y += 28f;
                            role = FontRole.UI_BOLD;
                            fontSize = 18.5f;
                            spacingAfter = 14f;
                        }
                        case DISCIPLINE -> {
                            y += 14f;
                            role = FontRole.UI_SEMIBOLD;
                            fontSize = 13f;
                            spacingAfter = 8f;
                        }
                        default -> {
                            role = FontRole.UI_REGULAR;
                            fontSize = 14f;
                            spacingAfter = 6f;
                        }
                    }
                    anchors.putIfAbsent(raw.kind(), y);
                    String text = raw.kind() == LineKind.SECTION_HEADING
                        ? raw.text().toUpperCase(Locale.ROOT)
                        : raw.text();
                    List<String> wrapped = wrapSimple(text, stageW, measurer, role, fontSize);
                    float lineH = measurer.lineHeight(role, fontSize) + 4f;
                    DrawCommand.TextAlign align = raw.centered()
                        ? DrawCommand.TextAlign.CENTER
                        : DrawCommand.TextAlign.LEFT;
                    for (String seg : wrapped) {
                        out.add(new LaidOutLine(raw.kind(), seg, 0f, stageW, align, y, fontSize, role, false, false));
                        y += lineH;
                    }
                    y += spacingAfter;
                }
                laidOut = out;
                stanzaRules = List.of();
                chapterAnchors = List.of();
                creditsTransStart = -1f;
                creditsTransEnd = -1f;
                totalHeight = Math.max(400f, y + 260f);
                state.setSectionAnchors(anchors);
                state.setCreditsTransitionRange(-1f, -1f);
                state.setTotalContentHeight(totalHeight);
                return;
            }

            // --- Pure Left-Aligned Literary Poetry Column (End Poem Mode) ---
            float spineX = 18f;
            float dialogueIndent = stageW >= 420f ? 32f : 22f;
            int totalFinaleLines = 0;
            for (CreditLine raw : state.lines()) {
                if (raw.kind() == LineKind.POEM_FINALE && !raw.text().isBlank()) {
                    totalFinaleLines++;
                }
            }

            float compactHeaderH = Math.min(340f, stageW - 20f) * (840f / 2880f);
            float y = bookSpread
                ? 0f
                : (compactHeaderH + (state.strings().eyebrow().isBlank() ? 36f : 62f));
            LineKind prevKind = null;
            int finaleSeen = 0;
            float poemEndY = -1f;
            float creditsStartY = -1f;

            for (CreditLine raw : state.lines()) {
                LineKind kind = raw.kind();
                if (kind == LineKind.BLANK) {
                    y += 18f;
                    prevKind = LineKind.BLANK;
                    continue;
                }
                if (kind == LineKind.POEM_STANZA_BREAK) {
                    y += 34f;
                    anchors.putIfAbsent(LineKind.POEM_STANZA_BREAK, y);
                    if (!raw.text().isBlank()) {
                        chapters.add(new ChapterAnchor(y, raw.text()));
                    }
                    out.add(new LaidOutLine(
                        LineKind.POEM_STANZA_BREAK,
                        "◇",
                        spineX,
                        stageW - spineX,
                        DrawCommand.TextAlign.LEFT,
                        y,
                        12.5f,
                        FontRole.SERIF_REGULAR,
                        false,
                        false
                    ));
                    y += measurer.lineHeight(FontRole.SERIF_REGULAR, 12.5f) + 36f;
                    prevKind = LineKind.POEM_STANZA_BREAK;
                    continue;
                }
                if (raw.text().isBlank()) {
                    y += 16f;
                    prevKind = LineKind.BLANK;
                    continue;
                }

                float xOff;
                float maxW;
                DrawCommand.TextAlign align;
                FontRole role;
                float fontSize;
                float leadingExtra;
                float spacingAfter = 0f;
                boolean finaleClosing = false;
                boolean epigraphAttribution = false;

                switch (kind) {
                    case POEM_VOICE_A -> {
                        if (prevKind == LineKind.POEM_VOICE_B) {
                            y += 26f;
                        } else if (prevKind == LineKind.POEM_VOICE_A) {
                            y += 20f;
                        } else if (prevKind != null && prevKind != LineKind.POEM_STANZA_BREAK && prevKind != LineKind.BLANK) {
                            y += 22f;
                        }
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = FontRole.SERIF_REGULAR;
                        fontSize = 16.5f;
                        leadingExtra = 9f;
                    }
                    case POEM_VOICE_B -> {
                        if (prevKind == LineKind.POEM_VOICE_A) {
                            y += 26f;
                        } else if (prevKind == LineKind.POEM_VOICE_B) {
                            y += 20f;
                        } else if (prevKind != null && prevKind != LineKind.POEM_STANZA_BREAK && prevKind != LineKind.BLANK) {
                            y += 22f;
                        }
                        xOff = spineX + dialogueIndent;
                        maxW = stageW - xOff - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = FontRole.SERIF_ITALIC;
                        fontSize = 16.5f;
                        leadingExtra = 9f;
                    }
                    case POEM_CHORUS_A, POEM_CHORUS_B -> {
                        if (prevKind == LineKind.POEM_CHORUS_A || prevKind == LineKind.POEM_CHORUS_B) {
                            y += 14f;
                        } else if (prevKind != null && prevKind != LineKind.POEM_STANZA_BREAK && prevKind != LineKind.BLANK) {
                            y += 24f;
                        }
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = kind == LineKind.POEM_CHORUS_B ? FontRole.SERIF_ITALIC : FontRole.SERIF_REGULAR;
                        fontSize = 18f;
                        leadingExtra = 9f;
                    }
                    case POEM_NARRATION -> {
                        if (prevKind != null && prevKind != LineKind.POEM_STANZA_BREAK && prevKind != LineKind.BLANK) {
                            y += 24f;
                        }
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = FontRole.SERIF_REGULAR;
                        fontSize = 17f;
                        leadingExtra = 9f;
                    }
                    case POEM_FINALE -> {
                        y += finaleSeen == 0 ? 28f : 26f;
                        finaleClosing = totalFinaleLines >= 2 && finaleSeen == totalFinaleLines - 1;
                        finaleSeen++;
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = finaleClosing ? FontRole.SERIF_ITALIC : FontRole.SERIF_REGULAR;
                        fontSize = finaleClosing ? 27f : 21f;
                        leadingExtra = 10f;
                        // Generous silent breath after "Wake up." so the finale owns the viewport
                        // while the 3D End Island deconstructs and the Overworld dawns before Credits rise.
                        spacingAfter = finaleClosing ? 440f : 0f;
                    }
                    case POEM_EPIGRAPH -> {
                        epigraphAttribution = raw.text().startsWith("—") || raw.text().startsWith("-");
                        if (epigraphAttribution) {
                            y += 12f;
                        } else if (prevKind != null && prevKind != LineKind.POEM_STANZA_BREAK && prevKind != LineKind.BLANK) {
                            y += 20f;
                        }
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = epigraphAttribution ? FontRole.SERIF_REGULAR : FontRole.SERIF_ITALIC;
                        fontSize = epigraphAttribution ? 13.5f : 16f;
                        leadingExtra = 8f;
                    }
                    case SECTION_HEADING -> {
                        y += 30f;
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = FontRole.UI_BOLD;
                        fontSize = 18.5f;
                        leadingExtra = 4f;
                        spacingAfter = 14f;
                    }
                    case DISCIPLINE -> {
                        y += 14f;
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = FontRole.UI_SEMIBOLD;
                        fontSize = 13f;
                        leadingExtra = 4f;
                        spacingAfter = 8f;
                    }
                    default -> {
                        xOff = spineX;
                        maxW = stageW - spineX - 8f;
                        align = DrawCommand.TextAlign.LEFT;
                        role = FontRole.UI_REGULAR;
                        fontSize = 14f;
                        leadingExtra = 4f;
                        spacingAfter = 6f;
                    }
                }

                anchors.putIfAbsent(kind, y);
                String text = kind == LineKind.SECTION_HEADING
                    ? raw.text().toUpperCase(Locale.ROOT)
                    : raw.text();
                List<String> wrapped = wrapSimple(text, maxW, measurer, role, fontSize);
                float glyphH = measurer.lineHeight(role, fontSize);
                float lineStep = glyphH + leadingExtra;
                float stanzaTopY = y;
                for (String seg : wrapped) {
                    out.add(new LaidOutLine(
                        kind,
                        seg,
                        xOff,
                        maxW,
                        align,
                        y,
                        fontSize,
                        role,
                        finaleClosing,
                        epigraphAttribution
                    ));
                    y += lineStep;
                }
                float stanzaBotY = y - leadingExtra;
                if (kind == LineKind.POEM_VOICE_A
                    || kind == LineKind.POEM_VOICE_B
                    || (kind == LineKind.POEM_EPIGRAPH && !epigraphAttribution)) {
                    rules.add(new StanzaRule(kind, xOff - 16f, stanzaTopY + 3f, Math.max(stanzaTopY + 12f, stanzaBotY - 2f)));
                }
                if (finaleClosing) {
                    poemEndY = stanzaBotY + 24f;
                }
                if (kind == LineKind.SECTION_HEADING && creditsStartY < 0f) {
                    creditsStartY = stanzaTopY;
                }
                y += spacingAfter;
                prevKind = kind;
            }

            laidOut = out;
            stanzaRules = rules;
            chapterAnchors = chapters;
            if (poemEndY > 0f && creditsStartY > poemEndY + 80f) {
                creditsTransStart = Math.max(0f, poemEndY - 110f);
                creditsTransEnd = Math.max(creditsTransStart + 240f, creditsStartY - 120f);
            } else {
                creditsTransStart = -1f;
                creditsTransEnd = -1f;
            }
            totalHeight = Math.max(400f, y + 260f);
            state.setSectionAnchors(anchors);
            state.setCreditsTransitionRange(creditsTransStart, creditsTransEnd);
            state.setTotalContentHeight(totalHeight);
        }

        private static List<String> wrapSimple(
            String text,
            float maxW,
            TextMeasurer measurer,
            FontRole role,
            float size
        ) {
            List<String> result = new ArrayList<>();
            if (measurer.measureWidth(text, role, size) <= maxW) {
                result.add(text);
                return result;
            }
            StringBuilder current = new StringBuilder();
            int idx = 0;
            int len = text.length();
            while (idx < len) {
                char ch = text.charAt(idx);
                String token;
                if (Character.isWhitespace(ch)) {
                    int start = idx;
                    while (idx < len && Character.isWhitespace(text.charAt(idx))) {
                        idx++;
                    }
                    token = text.substring(start, idx);
                } else if (Character.isIdeographic(ch)) {
                    int start = idx++;
                    while (idx < len && isClosingPunctuation(text.charAt(idx))) {
                        idx++;
                    }
                    token = text.substring(start, idx);
                } else {
                    int start = idx;
                    while (idx < len
                        && !Character.isWhitespace(text.charAt(idx))
                        && !Character.isIdeographic(text.charAt(idx))) {
                        idx++;
                    }
                    token = text.substring(start, idx);
                }
                String cand = current + token;
                if (current.length() > 0 && measurer.measureWidth(cand.stripTrailing(), role, size) > maxW) {
                    result.add(current.toString().stripTrailing());
                    current.setLength(0);
                    current.append(token.stripLeading());
                } else {
                    current.append(token);
                }
            }
            if (current.length() > 0) {
                result.add(current.toString().stripTrailing());
            }
            return result;
        }

        private static boolean isClosingPunctuation(char ch) {
            return ch == '，' || ch == '。' || ch == '！' || ch == '？' || ch == '、'
                || ch == '：' || ch == '；' || ch == '）' || ch == '】' || ch == '》'
                || ch == '”' || ch == '’' || ch == ',' || ch == '.' || ch == '!'
                || ch == '?' || ch == ')' || ch == ']' || ch == ':' || ch == ';';
        }
    }
}
