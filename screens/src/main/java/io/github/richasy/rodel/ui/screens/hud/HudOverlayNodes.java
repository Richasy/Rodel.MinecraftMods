package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.hud.HudState.ScoreboardData;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Package-private lightweight HUD nodes designed for zero-layout visual updates across telemetry
 * icons, status effects, boss bars, scoreboard, crosshair, floating banners, and title overlays.
 */
final class HudOverlayNodes {
    private HudOverlayNodes() {}

    /**
     * Returns the consistent bold dark ink contour color across Dark and Light themes (and crisp
     * high-contrast border color in High Contrast), preventing white halos in Light mode.
     */
    static int boldInkContour(UiTheme theme, float alpha) {
        if (theme.isHighContrast()) {
            return theme.edge();
        }
        int base = theme.isLight() ? theme.ink() : theme.hud().textShadow();
        return ColorUtil.withAlpha(base, alpha);
    }

    static void drawShadowedText(
        SceneCanvas canvas,
        String text,
        float x,
        float y,
        float maxWidth,
        FontRole role,
        float size,
        int color,
        int shadowColor,
        DrawCommand.TextAlign align,
        boolean ellipsis
    ) {
        if ((shadowColor >>> 24) > 0) {
            canvas.text(text, x + 1f, y + 1f, maxWidth, role, size, shadowColor, align, ellipsis);
        }
        canvas.text(text, x, y, maxWidth, role, size, color, align, ellipsis);
    }

    /**
     * Fixed-size vector icon node whose icon setters mark only visual dirty state.
     */
    static final class HudIconNode extends UiNode<HudIconNode> {
        private IconId icon;
        private final float iconSize;
        private final Function<UiTheme, Integer> colorResolver;

        HudIconNode(IconId icon, float iconSize, Function<UiTheme, Integer> colorResolver) {
            this.icon = Objects.requireNonNull(icon, "icon");
            this.iconSize = iconSize;
            this.colorResolver = colorResolver != null ? colorResolver : UiTheme::ink;
            size(iconSize, iconSize).shrink(0f);
        }

        void setIcon(IconId nextIcon) {
            if (nextIcon != null && nextIcon != this.icon) {
                this.icon = nextIcon;
                markVisualDirty();
            }
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : iconSize;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : iconSize;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            float drawSize = Math.min(iconSize, Math.min(bounds().width(), bounds().height()));
            float x = bounds().x() + (bounds().width() - drawSize) * 0.5f;
            float y = bounds().y() + (bounds().height() - drawSize) * 0.5f;
            canvas.icon(icon, x, y, drawSize, colorResolver.apply(ctx.theme()), false);
        }
    }

    /**
     * Fixed-size 3D micro-relief miniature emblem rendered via {@link HudVitalPayload} so corner
     * telemetry compass and weather badges share the bold-outlined 3D voxel figurine atlas with
     * survival vitals (zero extra layout recomputation on sprite or 3D toggle updates).
     */
    static final class HudVitalEmblemNode extends UiNode<HudVitalEmblemNode> {
        private HudVitalSprite sprite;
        private boolean use3dAtlas = true;
        private final float emblemSize;
        private final Function<UiTheme, Integer> fallbackColorResolver;

        HudVitalEmblemNode(
            HudVitalSprite sprite,
            float emblemSize,
            Function<UiTheme, Integer> fallbackColorResolver
        ) {
            this.sprite = Objects.requireNonNull(sprite, "sprite");
            this.emblemSize = emblemSize;
            this.fallbackColorResolver = fallbackColorResolver != null ? fallbackColorResolver : UiTheme::primary;
            size(emblemSize, emblemSize).shrink(0f);
        }

        void update(HudVitalSprite nextSprite, boolean nextUse3d) {
            if ((nextSprite != null && nextSprite != this.sprite) || nextUse3d != this.use3dAtlas) {
                if (nextSprite != null) {
                    this.sprite = nextSprite;
                }
                this.use3dAtlas = nextUse3d;
                markVisualDirty();
            }
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : emblemSize;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : emblemSize;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            float drawSize = Math.min(emblemSize, Math.min(bounds().width(), bounds().height()));
            float x = bounds().x() + (bounds().width() - drawSize) * 0.5f;
            float y = bounds().y() + (bounds().height() - drawSize) * 0.5f;
            UiTheme theme = ctx.theme();
            canvas.customEffect(
                new Rect(x, y, drawSize, drawSize),
                HudVitalPayload.EFFECT_ID,
                new HudVitalPayload(sprite, theme.mode(), use3dAtlas, fallbackColorResolver.apply(theme))
            );
        }
    }

    /**
     * Active status effects vertical list inside a tight {@code LocalBlurPanel}, showing icon,
     * localized name + Roman amplifier, right-aligned tabular duration, warning tint, and 1px rules.
     */
    static final class HudStatusEffectsNode extends UiNode<HudStatusEffectsNode> {
        private static final float WIDTH = 220f;
        private static final float ROW_HEIGHT = 24f;
        private static final float ROW_GAP = 6f;
        private static final float ICON_SIZE = 14f;
        private static final float NAME_FONT_SIZE = 12.5f;
        private static final float DURATION_FONT_SIZE = 12f;
        private static final float DURATION_RESERVE_WIDTH = 54f;

        private List<HudState.StatusEffectEntry> entries = List.of();
        private HudStrings strings = HudStrings.ENGLISH_DEFAULT;

        HudStatusEffectsNode() {
            width(WIDTH);
        }

        boolean updateEntries(List<HudState.StatusEffectEntry> next, HudStrings nextStrings) {
            boolean countChanged = entries.size() != next.size();
            boolean contentChanged = countChanged || !entries.equals(next) || !strings.equals(nextStrings);
            this.entries = next;
            this.strings = nextStrings;
            if (countChanged) {
                markLayoutDirty();
                return true;
            }
            if (contentChanged) {
                markVisualDirty();
            }
            return false;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            int count = entries.size();
            float measuredH = count == 0 ? 0f : count * ROW_HEIGHT + Math.max(0, count - 1) * ROW_GAP;
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : WIDTH;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (entries.isEmpty() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float radius = theme.cornerRadius();
            int dividerColor = ColorUtil.withAlpha(theme.edge(), theme.isHighContrast() ? 1f : 0.45f);
            float nameLineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, NAME_FONT_SIZE);
            float durLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, DURATION_FONT_SIZE);

            for (int i = 0; i < entries.size(); i++) {
                HudState.StatusEffectEntry entry = entries.get(i);
                float rowY = bounds().y() + i * (ROW_HEIGHT + ROW_GAP);
                if (i > 0) {
                    float divY = rowY - ROW_GAP * 0.5f;
                    Rect divRect = new Rect(bounds().x(), divY, bounds().width(), 1f);
                    canvas.surface(divRect, radius, dividerColor, dividerColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }

                int iconColor;
                if (entry.lowDurationWarning()) {
                    iconColor = theme.semantics().warning();
                } else if (entry.beneficial()) {
                    iconColor = entry.ambient()
                        ? ColorUtil.withAlpha(theme.semantics().info(), 0.78f)
                        : theme.semantics().info();
                } else {
                    iconColor = theme.semantics().critical();
                }
                IconId glyph = entry.beneficial() ? IconId.POTION : IconId.WARNING;
                canvas.icon(
                    glyph,
                    bounds().x(),
                    rowY + (ROW_HEIGHT - ICON_SIZE) * 0.5f,
                    ICON_SIZE,
                    iconColor,
                    false
                );

                String title = entry.amplifierRoman().isBlank()
                    ? entry.displayName()
                    : entry.displayName() + " " + entry.amplifierRoman();
                String duration = entry.durationText().isBlank()
                    ? strings.infinityDuration()
                    : entry.durationText();

                float nameX = bounds().x() + ICON_SIZE + 8f;
                float nameMaxW = Math.max(24f, bounds().width() - (ICON_SIZE + 8f) - DURATION_RESERVE_WIDTH - 6f);
                int nameColor = entry.lowDurationWarning() ? theme.semantics().warning() : theme.ink();
                int durationColor = entry.lowDurationWarning() ? theme.semantics().warning() : theme.muted();

                drawShadowedText(
                    canvas,
                    title,
                    nameX,
                    rowY + (ROW_HEIGHT - nameLineH) * 0.5f,
                    nameMaxW,
                    FontRole.UI_SEMIBOLD,
                    NAME_FONT_SIZE,
                    nameColor,
                    hud.textShadow(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                drawShadowedText(
                    canvas,
                    duration,
                    bounds().right() - DURATION_RESERVE_WIDTH,
                    rowY + (ROW_HEIGHT - durLineH) * 0.5f,
                    DURATION_RESERVE_WIDTH,
                    FontRole.UI_REGULAR,
                    DURATION_FONT_SIZE,
                    durationColor,
                    hud.textShadow(),
                    DrawCommand.TextAlign.RIGHT,
                    false
                );
            }
        }
    }

    /**
     * Top-center boss health bar cluster rendering up to 3 active bars with sharp 0px tracks and
     * notch dividers.
     */
    static final class HudBossBarsNode extends UiNode<HudBossBarsNode> {
        static final float WIDTH = 420f;
        private static final float BAR_ENTRY_HEIGHT = 34f;
        private static final float BAR_GAP = 8f;
        private static final float TRACK_HEIGHT = 8f;
        private static final float OUTLINE_PX = 1.5f;
        private static final float TITLE_FONT_SIZE = 13.5f;

        private List<HudState.BossBarEntry> bars = List.of();

        HudBossBarsNode() {
            width(WIDTH);
        }

        boolean updateBars(List<HudState.BossBarEntry> next) {
            int prevCount = Math.min(HudState.MAX_BOSS_BARS, bars.size());
            int nextCount = Math.min(HudState.MAX_BOSS_BARS, next.size());
            boolean countChanged = prevCount != nextCount;
            boolean contentChanged = countChanged || !bars.equals(next);
            this.bars = next;
            if (countChanged) {
                markLayoutDirty();
                return true;
            }
            if (contentChanged) {
                markVisualDirty();
            }
            return false;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            int count = Math.min(HudState.MAX_BOSS_BARS, bars.size());
            float measuredH = count == 0 ? 0f : count * BAR_ENTRY_HEIGHT + Math.max(0, count - 1) * BAR_GAP;
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : WIDTH;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            int count = Math.min(HudState.MAX_BOSS_BARS, bars.size());
            if (count == 0 || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float radius = theme.cornerRadius();
            float titleLineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, TITLE_FONT_SIZE);

            for (int i = 0; i < count; i++) {
                HudState.BossBarEntry bar = bars.get(i);
                float entryY = bounds().y() + i * (BAR_ENTRY_HEIGHT + BAR_GAP);
                drawShadowedText(
                    canvas,
                    bar.title(),
                    bounds().x(),
                    entryY,
                    bounds().width(),
                    FontRole.UI_SEMIBOLD,
                    TITLE_FONT_SIZE,
                    theme.ink(),
                    hud.textShadow(),
                    DrawCommand.TextAlign.CENTER,
                    true
                );

                float barY = entryY + Math.max(titleLineH + 4f, BAR_ENTRY_HEIGHT - TRACK_HEIGHT);
                Rect trackRect = new Rect(bounds().x(), barY, bounds().width(), TRACK_HEIGHT);
                int outerInk = boldInkContour(theme, 0.94f);
                canvas.surface(
                    trackRect.outset(OUTLINE_PX),
                    radius,
                    outerInk,
                    outerInk,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                canvas.surface(
                    trackRect,
                    radius,
                    hud.barTrack(),
                    hud.barTrack(),
                    1f,
                    hud.barBorder(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );

                float fillW = Math.round(trackRect.width() * bar.progress());
                if (fillW > 0.5f) {
                    int fillColor = resolveBossColor(theme, bar.tone());
                    Rect fillRect = new Rect(trackRect.x(), trackRect.y(), fillW, trackRect.height());
                    canvas.surface(fillRect, radius, fillColor, fillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    if (!theme.isHighContrast()) {
                        int spec = ColorUtil.withAlpha(theme.ink(), 0.25f);
                        canvas.surface(
                            new Rect(fillRect.x(), fillRect.y(), fillRect.width(), 2f),
                            radius,
                            spec,
                            spec,
                            0f,
                            0,
                            BevelStyle.FLAT,
                            0,
                            0,
                            0
                        );
                    }
                }

                int segments = notchSegments(bar.style());
                if (segments > 1) {
                    int notchColor = theme.isHighContrast() ? theme.surface() : outerInk;
                    for (int s = 1; s < segments; s++) {
                        float nx = Math.round(trackRect.x() + trackRect.width() * s / segments);
                        Rect notchRect = new Rect(nx, trackRect.y(), 1.5f, trackRect.height());
                        canvas.surface(notchRect, radius, notchColor, notchColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    }
                }
            }
        }

        private static int resolveBossColor(UiTheme theme, HudState.BossColorTone tone) {
            HudPalette hud = theme.hud();
            return switch (tone) {
                case RED -> hud.vitalHeart();
                case GREEN -> hud.xpFill();
                case BLUE -> hud.vitalAir();
                case YELLOW -> hud.vitalAbsorption();
                case PINK -> ColorUtil.lerp(hud.vitalHeart(), theme.ink(), theme.isLight() ? 0.18f : 0.30f);
                case PURPLE -> ColorUtil.lerp(hud.vitalHeart(), hud.vitalAir(), 0.48f);
                case WHITE -> theme.primary();
            };
        }

        private static int notchSegments(HudState.BossOverlayStyle style) {
            return switch (style) {
                case PROGRESS -> 0;
                case NOTCHED_6 -> 6;
                case NOTCHED_10 -> 10;
                case NOTCHED_12 -> 12;
                case NOTCHED_20 -> 20;
            };
        }
    }

    /**
     * Mid-right sidebar scoreboard rendering header title, 1px divider, left-aligned entry names,
     * and right-aligned tabular scores.
     */
    static final class HudScoreboardNode extends UiNode<HudScoreboardNode> {
        private static final float WIDTH = 216f;
        private static final float HEADER_HEIGHT = 20f;
        private static final float DIVIDER_BLOCK = 9f;
        private static final float ROW_HEIGHT = 20f;
        private static final float HEADER_FONT_SIZE = 13.5f;
        private static final float ROW_FONT_SIZE = 12.5f;
        private static final float SCORE_RESERVE_WIDTH = 56f;

        private @Nullable ScoreboardData data;

        HudScoreboardNode() {
            width(WIDTH);
        }

        boolean updateScoreboard(@Nullable ScoreboardData next) {
            int prevRows = visibleRows(data);
            int nextRows = visibleRows(next);
            boolean countChanged = prevRows != nextRows;
            boolean contentChanged = countChanged || !Objects.equals(data, next);
            this.data = next;
            if (countChanged) {
                markLayoutDirty();
                return true;
            }
            if (contentChanged) {
                markVisualDirty();
            }
            return false;
        }

        private static int visibleRows(@Nullable ScoreboardData scoreboard) {
            return scoreboard == null ? 0 : Math.min(HudState.MAX_SCOREBOARD_ENTRIES, scoreboard.entries().size());
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            int rows = visibleRows(data);
            float measuredH = rows == 0 ? 0f : HEADER_HEIGHT + DIVIDER_BLOCK + rows * ROW_HEIGHT;
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : WIDTH;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            HudState.ScoreboardData scoreboard = data;
            int rows = visibleRows(scoreboard);
            if (scoreboard == null || rows == 0 || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float radius = theme.cornerRadius();
            float headerLineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, HEADER_FONT_SIZE);
            float rowLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, ROW_FONT_SIZE);

            drawShadowedText(
                canvas,
                scoreboard.title(),
                bounds().x(),
                bounds().y() + (HEADER_HEIGHT - headerLineH) * 0.5f,
                bounds().width(),
                FontRole.UI_SEMIBOLD,
                HEADER_FONT_SIZE,
                theme.ink(),
                hud.textShadow(),
                DrawCommand.TextAlign.CENTER,
                true
            );

            int ruleColor = ColorUtil.withAlpha(theme.edge(), theme.isHighContrast() ? 1f : 0.60f);
            float ruleY = bounds().y() + HEADER_HEIGHT + DIVIDER_BLOCK * 0.5f;
            canvas.surface(
                new Rect(bounds().x(), ruleY, bounds().width(), 1f),
                radius,
                ruleColor,
                ruleColor,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );

            float listStartY = bounds().y() + HEADER_HEIGHT + DIVIDER_BLOCK;
            float nameMaxW = Math.max(40f, bounds().width() - SCORE_RESERVE_WIDTH - 8f);
            int scoreColor = theme.primary();

            for (int i = 0; i < rows; i++) {
                HudState.ScoreboardEntry entry = scoreboard.entries().get(i);
                float rowY = listStartY + i * ROW_HEIGHT;
                float textY = rowY + (ROW_HEIGHT - rowLineH) * 0.5f;
                drawShadowedText(
                    canvas,
                    entry.name(),
                    bounds().x(),
                    textY,
                    nameMaxW,
                    FontRole.UI_REGULAR,
                    ROW_FONT_SIZE,
                    theme.ink(),
                    hud.textShadow(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                drawShadowedText(
                    canvas,
                    entry.scoreText(),
                    bounds().right() - SCORE_RESERVE_WIDTH,
                    textY,
                    SCORE_RESERVE_WIDTH,
                    FontRole.UI_SEMIBOLD,
                    ROW_FONT_SIZE,
                    scoreColor,
                    hud.textShadow(),
                    DrawCommand.TextAlign.RIGHT,
                    false
                );
            }
        }
    }

    /**
     * Full-viewport center crosshair and attack-cooldown bar/ready-dot rendered strictly with 0px
     * architectural geometry and zero layout churn.
     */
    static final class HudCrosshairNode extends UiNode<HudCrosshairNode> {
        private static final float ARM_LENGTH = 6f;
        private static final float ARM_THICKNESS = 2f;
        private static final float CENTER_GAP = 3f;
        private static final float COOLDOWN_WIDTH = 28f;
        private static final float COOLDOWN_HEIGHT = 3f;
        private static final float COOLDOWN_OFFSET_Y = 16f;
        private static final float READY_DOT_SIZE = 4f;

        private HudState.CrosshairData data = HudState.CrosshairData.EMPTY;

        HudCrosshairNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void updateData(HudState.CrosshairData next) {
            if (!data.equals(next)) {
                this.data = next;
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!data.visible() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float radius = theme.cornerRadius();
            float cx = Math.round(bounds().x() + bounds().width() * 0.5f);
            float cy = Math.round(bounds().y() + bounds().height() * 0.5f);
            int haloColor = theme.isHighContrast()
                ? theme.surface()
                : (theme.isLight()
                    ? ColorUtil.withAlpha(hud.blurTint(), 0.90f)
                    : boldInkContour(theme, 0.86f));
            int crossColor = hud.crosshairColor();

            Rect leftArm = new Rect(cx - CENTER_GAP - ARM_LENGTH, cy - ARM_THICKNESS * 0.5f, ARM_LENGTH, ARM_THICKNESS);
            Rect rightArm = new Rect(cx + CENTER_GAP, cy - ARM_THICKNESS * 0.5f, ARM_LENGTH, ARM_THICKNESS);
            Rect topArm = new Rect(cx - ARM_THICKNESS * 0.5f, cy - CENTER_GAP - ARM_LENGTH, ARM_THICKNESS, ARM_LENGTH);
            Rect bottomArm = new Rect(cx - ARM_THICKNESS * 0.5f, cy + CENTER_GAP, ARM_THICKNESS, ARM_LENGTH);

            drawHaloedRect(canvas, leftArm, radius, crossColor, haloColor);
            drawHaloedRect(canvas, rightArm, radius, crossColor, haloColor);
            drawHaloedRect(canvas, topArm, radius, crossColor, haloColor);
            drawHaloedRect(canvas, bottomArm, radius, crossColor, haloColor);

            if (data.showAttackBar()) {
                Rect track = new Rect(
                    cx - COOLDOWN_WIDTH * 0.5f,
                    cy + COOLDOWN_OFFSET_Y,
                    COOLDOWN_WIDTH,
                    COOLDOWN_HEIGHT
                );
                canvas.surface(track.outset(1f), radius, haloColor, haloColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(track, radius, hud.cooldownTrack(), hud.cooldownTrack(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                float fillW = Math.round(track.width() * data.attackChargeProgress());
                if (fillW > 0.5f) {
                    Rect fill = new Rect(track.x(), track.y(), fillW, track.height());
                    canvas.surface(fill, radius, hud.cooldownFill(), hud.cooldownFill(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            } else if (data.targetReadyIndicator()) {
                Rect readyDot = new Rect(
                    cx - READY_DOT_SIZE * 0.5f,
                    cy + COOLDOWN_OFFSET_Y,
                    READY_DOT_SIZE,
                    READY_DOT_SIZE
                );
                drawHaloedRect(canvas, readyDot, radius, hud.cooldownFill(), haloColor);
            }
        }

        private static void drawHaloedRect(
            SceneCanvas canvas,
            Rect rect,
            float radius,
            int fillColor,
            int haloColor
        ) {
            if ((haloColor >>> 24) > 0) {
                canvas.surface(rect.outset(1.5f), radius, haloColor, haloColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            canvas.surface(rect, radius, fillColor, fillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Floating single-line HUD banner (Held Item Name or Action Bar) emitting a tight text-hugging
     * feathered {@code LocalBlur} only when text is non-empty and opacity exceeds threshold.
     */
    static final class HudMessageBannerNode extends UiNode<HudMessageBannerNode> {
        private static final float HEIGHT = 26f;
        private static final float HORIZONTAL_PAD = 12f;

        private final FontRole fontRole;
        private final float fontSize;
        private final float featherPx;
        private String text = "";
        private float opacity;

        HudMessageBannerNode(FontRole fontRole, float fontSize, float featherPx) {
            this.fontRole = fontRole;
            this.fontSize = fontSize;
            this.featherPx = featherPx;
            size(HudView.CORE_WIDTH, HEIGHT);
        }

        void updateMessage(String nextText, float nextOpacity) {
            boolean changed = !text.equals(nextText) || Math.abs(opacity - nextOpacity) > 0.001f;
            this.text = nextText;
            this.opacity = nextOpacity;
            if (changed) {
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (text.isBlank() || opacity <= HudState.OPACITY_EPSILON || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float radius = theme.cornerRadius();
            float measuredW = (float) Math.ceil(ctx.textMeasurer().measureWidth(text, fontRole, fontSize));
            float pillW = Math.min(bounds().width(), measuredW + HORIZONTAL_PAD * 2f);
            float pillX = bounds().x() + (bounds().width() - pillW) * 0.5f;
            Rect pillRect = new Rect(Math.round(pillX), bounds().y(), Math.round(pillW), bounds().height());

            if (theme.isHighContrast()) {
                canvas.surface(
                    pillRect,
                    radius,
                    ColorUtil.withAlpha(theme.surface(), opacity),
                    ColorUtil.withAlpha(theme.surface(), opacity),
                    1f,
                    ColorUtil.withAlpha(theme.edge(), opacity),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            } else {
                canvas.localBlur(
                    pillRect,
                    featherPx,
                    opacity,
                    hud.blurTint(),
                    hud.blurMaxTintOpacity() * opacity,
                    theme.isLight()
                );
            }

            float lineH = ctx.textMeasurer().lineHeight(fontRole, fontSize);
            float textY = pillRect.y() + (pillRect.height() - lineH) * 0.5f;
            drawShadowedText(
                canvas,
                text,
                pillRect.x() + HORIZONTAL_PAD,
                textY,
                Math.max(0f, pillRect.width() - HORIZONTAL_PAD * 2f),
                fontRole,
                fontSize,
                ColorUtil.withAlpha(theme.ink(), opacity),
                ColorUtil.withAlpha(hud.textShadow(), opacity),
                DrawCommand.TextAlign.CENTER,
                true
            );
        }
    }

    /**
     * Full-viewport centered editorial display title and muted subtitle overlay with fade opacity.
     */
    static final class HudTitleOverlayNode extends UiNode<HudTitleOverlayNode> {
        private static final float TITLE_FONT_SIZE = 34f;
        private static final float SUBTITLE_FONT_SIZE = 16f;
        private static final float SUBTITLE_GAP = 10f;
        private static final float MAX_TEXT_WIDTH = 760f;

        private String title = "";
        private String subtitle = "";
        private float opacity;

        HudTitleOverlayNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void updateTitle(String nextTitle, String nextSubtitle, float nextOpacity) {
            boolean changed = !title.equals(nextTitle)
                || !subtitle.equals(nextSubtitle)
                || Math.abs(opacity - nextOpacity) > 0.001f;
            this.title = nextTitle;
            this.subtitle = nextSubtitle;
            this.opacity = nextOpacity;
            if (changed) {
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if ((title.isBlank() && subtitle.isBlank()) || opacity <= HudState.OPACITY_EPSILON || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float maxW = Math.max(120f, Math.min(MAX_TEXT_WIDTH, bounds().width() - 96f));
            float startX = bounds().x() + (bounds().width() - maxW) * 0.5f;
            float baseY = bounds().y() + bounds().height() * 0.34f;
            int shadowColor = ColorUtil.withAlpha(hud.textShadow(), opacity);

            float titleLineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, TITLE_FONT_SIZE);
            if (!title.isBlank()) {
                drawShadowedText(
                    canvas,
                    title,
                    startX,
                    baseY,
                    maxW,
                    FontRole.UI_BOLD,
                    TITLE_FONT_SIZE,
                    ColorUtil.withAlpha(theme.ink(), opacity),
                    shadowColor,
                    DrawCommand.TextAlign.CENTER,
                    true
                );
            }
            if (!subtitle.isBlank()) {
                float subY = title.isBlank() ? baseY : (baseY + titleLineH + SUBTITLE_GAP);
                drawShadowedText(
                    canvas,
                    subtitle,
                    startX,
                    subY,
                    maxW,
                    FontRole.UI_SEMIBOLD,
                    SUBTITLE_FONT_SIZE,
                    ColorUtil.withAlpha(theme.muted(), opacity),
                    shadowColor,
                    DrawCommand.TextAlign.CENTER,
                    true
                );
            }
        }
    }
}
