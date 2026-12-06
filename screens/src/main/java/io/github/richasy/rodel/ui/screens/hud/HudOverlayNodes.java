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
import java.util.Locale;
import java.util.Objects;

/**
 * Package-private lightweight HUD nodes designed for zero-layout visual updates across status
 * effects, boss bars, scoreboard, crosshair, floating banners, and title overlays.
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
     * Active status effects architectural card rendered on the unified translucent frosted glass
     * plate with per-effect recessed sockets, semantic flat filled Fluent icons, and tabular timers.
     */
    static final class HudStatusEffectsNode extends UiNode<HudStatusEffectsNode> {
        static final float WIDTH = 216f;
        private static final float PAD = 5f;
        private static final float ROW_HEIGHT = 28f;
        private static final float ROW_GAP = 7f;
        private static final float SOCKET_SIZE = 28f;
        private static final float ICON_SIZE = 16f;
        private static final float COLUMN_GAP = 8f;
        private static final float RIGHT_PAD = 10f;
        private static final float NAME_FONT_SIZE = 12.5f;
        private static final float DURATION_FONT_SIZE = 12f;
        private static final float DURATION_RESERVE_WIDTH = 46f;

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
            float measuredH = count == 0
                ? 0f
                : PAD * 2f + count * ROW_HEIGHT + Math.max(0, count - 1) * ROW_GAP;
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
            float radius = theme.cornerRadius();
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, bounds(), true);

            int dividerColor = HudWidgetNodes.dividerColor(theme);
            int warningTextColor = HudWidgetNodes.resolveSemanticTextColor(theme, theme.semantics().warning());
            float nameLineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, NAME_FONT_SIZE);
            float durLineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, DURATION_FONT_SIZE);
            float innerLeft = bounds().x() + PAD;
            float innerRight = bounds().right() - PAD;
            float textRight = bounds().right() - RIGHT_PAD;

            for (int i = 0; i < entries.size(); i++) {
                HudState.StatusEffectEntry entry = entries.get(i);
                float rowY = bounds().y() + PAD + i * (ROW_HEIGHT + ROW_GAP);
                if (i > 0) {
                    float divY = Math.round(rowY - ROW_GAP * 0.5f);
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(innerLeft, divY, Math.max(0f, innerRight - innerLeft), 1f),
                        radius,
                        dividerColor
                    );
                }

                String key = normalizeEffectKey(entry.id());
                int accent = resolveEffectAccent(theme, entry, key);
                IconId glyph = resolveEffectIcon(entry, key);

                Rect socketRect = new Rect(innerLeft, rowY, SOCKET_SIZE, SOCKET_SIZE);
                if (entry.lowDurationWarning() && !theme.isHighContrast()) {
                    float washX = socketRect.right() + 2f;
                    float washW = Math.max(0f, innerRight - washX);
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(washX, rowY + 1f, washW, ROW_HEIGHT - 2f),
                        radius,
                        ColorUtil.withAlpha(theme.semantics().warning(), theme.isLight() ? 0.14f : 0.12f)
                    );
                }
                HudWidgetNodes.paintRecessedSocket(canvas, theme, socketRect, accent);

                float iconX = socketRect.x() + 2f + (socketRect.width() - 2f - ICON_SIZE) * 0.5f;
                float iconY = socketRect.y() + (socketRect.height() - ICON_SIZE) * 0.5f;
                canvas.icon(
                    glyph,
                    iconX,
                    iconY,
                    ICON_SIZE,
                    HudWidgetNodes.resolveSocketIconColor(theme, accent),
                    true
                );

                String title = entry.amplifierRoman().isBlank()
                    ? entry.displayName()
                    : entry.displayName() + " " + entry.amplifierRoman();
                String duration = entry.durationText().isBlank()
                    ? strings.infinityDuration()
                    : entry.durationText();

                float nameX = socketRect.right() + COLUMN_GAP;
                float durationX = textRight - DURATION_RESERVE_WIDTH;
                float nameMaxW = Math.max(24f, durationX - nameX - 6f);
                int nameColor = entry.lowDurationWarning() ? warningTextColor : theme.ink();
                int durationColor = entry.lowDurationWarning() ? warningTextColor : theme.muted();

                canvas.text(
                    title,
                    nameX,
                    Math.round(rowY + (ROW_HEIGHT - nameLineH) * 0.5f),
                    nameMaxW,
                    FontRole.UI_SEMIBOLD,
                    NAME_FONT_SIZE,
                    nameColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                canvas.text(
                    duration,
                    durationX,
                    Math.round(rowY + (ROW_HEIGHT - durLineH) * 0.5f),
                    DURATION_RESERVE_WIDTH,
                    FontRole.UI_BOLD,
                    DURATION_FONT_SIZE,
                    durationColor,
                    DrawCommand.TextAlign.RIGHT,
                    false
                );
            }
        }

        private static String normalizeEffectKey(String rawId) {
            if (rawId == null || rawId.isBlank()) {
                return "";
            }
            String lower = rawId.toLowerCase(Locale.ROOT);
            int cut = Math.max(lower.lastIndexOf('.'), lower.lastIndexOf(':'));
            return cut >= 0 && cut + 1 < lower.length() ? lower.substring(cut + 1) : lower;
        }

        private static IconId resolveEffectIcon(HudState.StatusEffectEntry entry, String key) {
            return switch (key) {
                case "speed", "haste", "dolphins_grace" -> IconId.FLASH;
                case "regeneration", "instant_health", "health_boost", "absorption" -> IconId.HEART;
                case "fire_resistance" -> IconId.FLAME;
                case "water_breathing", "conduit_power" -> IconId.WATER_DROP;
                case "night_vision", "glowing" -> IconId.EYE;
                case "invisibility", "blindness", "darkness" -> IconId.EYE_OFF;
                case "resistance" -> IconId.SHIELD;
                case "strength", "hero_of_the_village", "luck" -> IconId.STAR;
                case "jump_boost", "levitation", "slow_falling" -> IconId.ARROW_UP;
                case "slowness", "mining_fatigue" -> IconId.ARROW_DOWN;
                default -> entry.beneficial() ? (entry.ambient() ? IconId.SPARKLE : IconId.POTION) : IconId.WARNING;
            };
        }

        private static int resolveEffectAccent(UiTheme theme, HudState.StatusEffectEntry entry, String key) {
            if (entry.lowDurationWarning()) {
                return theme.semantics().warning();
            }
            if (!entry.beneficial()) {
                return theme.semantics().critical();
            }
            if (entry.ambient()) {
                return theme.hud().vitalAir();
            }
            return switch (key) {
                case "regeneration", "instant_health", "health_boost" -> theme.hud().vitalHeart();
                case "absorption", "luck", "hero_of_the_village" -> theme.hud().vitalAbsorption();
                case "fire_resistance" -> theme.hud().vitalFood();
                case "water_breathing", "conduit_power", "dolphins_grace", "night_vision" -> theme.semantics().info();
                default -> theme.semantics().success();
            };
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
     * Mid-right sidebar scoreboard architectural card rendered on the unified translucent frosted
     * glass plate with a recessed trophy header bar, crisp hairline row rules, and tabular scores.
     */
    static final class HudScoreboardNode extends UiNode<HudScoreboardNode> {
        static final float WIDTH = 212f;
        private static final float PAD = 5f;
        private static final float HEADER_HEIGHT = 28f;
        private static final float HEADER_BOTTOM_GAP = 4f;
        private static final float ROW_HEIGHT = 22f;
        private static final float HEADER_ICON_SIZE = 15f;
        private static final float HEADER_FONT_SIZE = 13f;
        private static final float ROW_FONT_SIZE = 12.5f;
        private static final float ROW_INSET_X = 6f;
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
            float measuredH = rows == 0
                ? 0f
                : PAD * 2f + HEADER_HEIGHT + HEADER_BOTTOM_GAP + rows * ROW_HEIGHT;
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
            float radius = theme.cornerRadius();
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, bounds(), true);

            float innerLeft = bounds().x() + PAD;
            float innerWidth = Math.max(0f, bounds().width() - PAD * 2f);
            Rect headerRect = new Rect(innerLeft, bounds().y() + PAD, innerWidth, HEADER_HEIGHT);
            int headerAccent = theme.hud().vitalAbsorption();
            HudWidgetNodes.paintRecessedSocket(canvas, theme, headerRect, headerAccent);

            float headerLineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, HEADER_FONT_SIZE);
            float rowLineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, ROW_FONT_SIZE);
            float scoreLineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, ROW_FONT_SIZE);

            float iconX = headerRect.x() + 9f;
            float iconY = Math.round(headerRect.y() + (HEADER_HEIGHT - HEADER_ICON_SIZE) * 0.5f);
            canvas.icon(
                IconId.TROPHY,
                iconX,
                iconY,
                HEADER_ICON_SIZE,
                HudWidgetNodes.resolveSocketIconColor(theme, headerAccent),
                true
            );

            float titleX = iconX + HEADER_ICON_SIZE + 6f;
            float titleMaxW = Math.max(24f, headerRect.right() - titleX - 8f);
            canvas.text(
                scoreboard.title(),
                titleX,
                Math.round(headerRect.y() + (HEADER_HEIGHT - headerLineH) * 0.5f),
                titleMaxW,
                FontRole.UI_BOLD,
                HEADER_FONT_SIZE,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );

            float listStartY = headerRect.bottom() + HEADER_BOTTOM_GAP;
            float rowLeft = innerLeft + ROW_INSET_X;
            float rowRight = bounds().right() - PAD - ROW_INSET_X;
            float scoreX = rowRight - SCORE_RESERVE_WIDTH;
            float nameMaxW = Math.max(40f, scoreX - rowLeft - 8f);
            int ruleColor = HudWidgetNodes.dividerColor(theme);
            int scoreColor = theme.isHighContrast()
                ? theme.primary()
                : HudWidgetNodes.resolveSemanticTextColor(
                    theme,
                    theme.isLight() ? theme.semantics().warning() : headerAccent
                );

            for (int i = 0; i < rows; i++) {
                HudState.ScoreboardEntry entry = scoreboard.entries().get(i);
                float rowY = listStartY + i * ROW_HEIGHT;
                if (i > 0) {
                    HudWidgetNodes.emitFlat(
                        canvas,
                        new Rect(innerLeft + 4f, Math.round(rowY), Math.max(0f, innerWidth - 8f), 1f),
                        radius,
                        ruleColor
                    );
                }
                canvas.text(
                    entry.name(),
                    rowLeft,
                    Math.round(rowY + (ROW_HEIGHT - rowLineH) * 0.5f),
                    nameMaxW,
                    FontRole.UI_REGULAR,
                    ROW_FONT_SIZE,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                canvas.text(
                    entry.scoreText(),
                    scoreX,
                    Math.round(rowY + (ROW_HEIGHT - scoreLineH) * 0.5f),
                    SCORE_RESERVE_WIDTH,
                    FontRole.UI_BOLD,
                    ROW_FONT_SIZE,
                    scoreColor,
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
     * Floating single-line HUD banner (Held Item Name or Action Bar) rendered on a slim text-hugging
     * translucent frosted architectural glass plate that fades smoothly via layer opacity.
     */
    static final class HudMessageBannerNode extends UiNode<HudMessageBannerNode> {
        private static final float HEIGHT = 24f;
        private static final float HORIZONTAL_PAD = 12f;

        private final FontRole fontRole;
        private final float fontSize;
        private String text = "";
        private float opacity;

        HudMessageBannerNode(FontRole fontRole, float fontSize) {
            this.fontRole = fontRole;
            this.fontSize = fontSize;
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
            float measuredW = (float) Math.ceil(ctx.textMeasurer().measureWidth(text, fontRole, fontSize));
            float pillW = Math.min(bounds().width(), measuredW + HORIZONTAL_PAD * 2f);
            float pillX = bounds().x() + (bounds().width() - pillW) * 0.5f;
            Rect pillRect = new Rect(Math.round(pillX), Math.round(bounds().y()), Math.round(pillW), bounds().height());

            boolean pushedOpacity = opacity < 0.999f;
            if (pushedOpacity) {
                canvas.pushTransform(0f, 0f, opacity);
            }
            try {
                HudWidgetNodes.paintArchitecturalPlate(canvas, theme, pillRect, true);

                float lineH = ctx.textMeasurer().lineHeight(fontRole, fontSize);
                float textY = Math.round(pillRect.y() + (pillRect.height() - lineH) * 0.5f);
                canvas.text(
                    text,
                    pillRect.x() + HORIZONTAL_PAD,
                    textY,
                    Math.max(0f, pillRect.width() - HORIZONTAL_PAD * 2f),
                    fontRole,
                    fontSize,
                    theme.ink(),
                    DrawCommand.TextAlign.CENTER,
                    true
                );
            } finally {
                if (pushedOpacity) {
                    canvas.popTransform();
                }
            }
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
