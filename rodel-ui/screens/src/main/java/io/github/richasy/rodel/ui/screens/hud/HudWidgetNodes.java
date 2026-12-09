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
import io.github.richasy.rodel.ui.core.theme.EditorialCtaPalette;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Shared architectural HUD module primitives (symmetric beveled plate with sealed frosted glass,
 * carved recessed emblem socket with semantic accent strip, and sculpted segmented micro-rail)
 * establishing the unified visual grammar for peripheral HUD widgets, piloted by the Weather &amp;
 * Clock widget.
 */
final class HudWidgetNodes {
    static final float PLATE_OUTLINE_DARK = 1.0f;
    static final float PLATE_OUTLINE_LIGHT = 1.0f;
    static final float PLATE_BEVEL = 1.0f;

    private HudWidgetNodes() {}

    /**
     * Paints the unified Rodel peripheral HUD card shell: sealed interior frosted glass (zero outer
     * fog bleed), soft studio contact shadow, crisp symmetric outer border, translucent architectural
     * stone/porcelain face, and 4-sided raised studio bevels matching Component #1 Hotbar.
     */
    static void paintArchitecturalPlate(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        boolean frostedBackdrop
    ) {
        if (rect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(
                rect,
                radius,
                theme.surface(),
                theme.surface(),
                2.0f,
                theme.edge(),
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            return;
        }

        int inkContour = HudOverlayNodes.boldInkContour(theme, 1.0f);
        EditorialCtaPalette cta = theme.editorialCta();
        float outlinePx = theme.isLight() ? PLATE_OUTLINE_LIGHT : PLATE_OUTLINE_DARK;
        int outerBorder = theme.isLight()
            ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.28f)
            : inkContour;

        // 1. Sealed interior frosted backdrop strictly inside the crisp 0px frame (zero outer smudge).
        if (frostedBackdrop && rect.width() > 6f && rect.height() > 6f) {
            Rect blurBounds = new Rect(
                rect.x() + 2.0f,
                rect.y() + 2.0f,
                Math.max(2f, rect.width() - 4f),
                Math.max(2f, rect.height() - 4f)
            );
            canvas.localBlur(
                blurBounds,
                1.0f,
                0.92f,
                theme.hud().blurTint(),
                theme.isLight() ? 0.22f : 0.18f,
                theme.isLight()
            );
        }

        // 2. True translucent architectural glass face letting the sealed live frosted world shine through.
        int deckTop = theme.isLight()
            ? ColorUtil.withAlpha(theme.surface(), 0.42f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.ink(), 0.14f), 0.40f);
        int deckBot = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.16f), 0.50f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.ink(), 0.02f), 0.50f);
        canvas.surface(rect, radius, deckTop, deckBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        // 3. Hollow 4-edge outer frame border (never fills interior so frosted glass stays truly translucent).
        int perimeterBorder = ColorUtil.withAlpha(outerBorder, theme.isLight() ? 0.78f : 0.88f);
        emitHollowBorder(canvas, rect, outlinePx, radius, perimeterBorder);

        // 4. Crisp underside exterior contact ledge strictly below the bottom border (never muddies glass interior).
        emitFlat(
            canvas,
            new Rect(
                rect.x() - outlinePx,
                rect.bottom() + outlinePx,
                rect.width() + outlinePx * 2f,
                1.5f
            ),
            radius,
            ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.14f : 0.34f)
        );

        // 5. Symmetric 4-sided raised glass specular bevels.
        int topBevel = ColorUtil.withAlpha(
            theme.isLight() ? theme.bevelHighlight() : cta.bevelHi(),
            theme.isLight() ? 0.86f : 0.36f
        );
        int botBevel = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.edge(), theme.ink(), 0.22f), 0.34f)
            : ColorUtil.withAlpha(inkContour, 0.44f);
        emitFlat(canvas, new Rect(rect.x(), rect.y(), rect.width(), PLATE_BEVEL), radius, topBevel);
        emitFlat(canvas, new Rect(rect.x(), rect.y(), PLATE_BEVEL, rect.height()), radius, ColorUtil.withAlpha(topBevel, 0.74f));
        emitFlat(canvas, new Rect(rect.x(), rect.bottom() - PLATE_BEVEL, rect.width(), PLATE_BEVEL), radius, botBevel);
        emitFlat(canvas, new Rect(rect.right() - PLATE_BEVEL, rect.y(), PLATE_BEVEL, rect.height()), radius, ColorUtil.withAlpha(botBevel, 0.82f));
    }

    /**
     * Paints a deeply carved recessed emblem socket matching Hotbar slot wells, accented with a
     * crisp 2.5px semantic vertical bar along its leading edge.
     */
    static void paintRecessedSocket(
        SceneCanvas canvas,
        UiTheme theme,
        Rect wellRect,
        int accentColor
    ) {
        if (wellRect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(
                wellRect,
                radius,
                theme.hud().slotFill(),
                theme.hud().slotFill(),
                1.5f,
                theme.edge(),
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            if (((accentColor >>> 24) & 0xFF) > 0) {
                emitFlat(
                    canvas,
                    new Rect(wellRect.x() + 1.5f, wellRect.y() + 2f, 2.5f, Math.max(2f, wellRect.height() - 4f)),
                    radius,
                    accentColor
                );
            }
            return;
        }

        int ink = HudOverlayNodes.boldInkContour(theme, 1.0f);
        int cavityTop = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.38f), 0.44f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), ink, 0.56f), 0.46f);
        int cavityBot = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.18f), 0.32f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), ink, 0.32f), 0.34f);
        int wellBorder = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.edge(), theme.ink(), 0.22f), 0.58f)
            : ColorUtil.withAlpha(ink, 0.64f);
        int shadowTint = theme.isLight()
            ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.22f)
            : ink;

        canvas.surface(
            wellRect,
            radius,
            cavityTop,
            cavityBot,
            1f,
            wellBorder,
            BevelStyle.INSET,
            ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.85f : 0.22f),
            ColorUtil.withAlpha(shadowTint, theme.isLight() ? 0.30f : 0.64f),
            0
        );

        Rect inner = new Rect(
            wellRect.x() + 1f,
            wellRect.y() + 1f,
            Math.max(0f, wellRect.width() - 2f),
            Math.max(0f, wellRect.height() - 2f)
        );
        int castShadow = ColorUtil.withAlpha(shadowTint, theme.isLight() ? 0.20f : 0.48f);
        int innerCatch = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.90f : 0.24f);
        emitFlat(canvas, new Rect(inner.x(), inner.y(), inner.width(), 2.0f), radius, castShadow);
        emitFlat(canvas, new Rect(inner.x(), inner.y() + 2.0f, 1.5f, Math.max(0f, inner.height() - 2.0f)), radius, ColorUtil.withAlpha(castShadow, 0.70f));
        emitFlat(canvas, new Rect(inner.x(), inner.bottom() - 1.25f, inner.width(), 1.25f), radius, innerCatch);
        emitFlat(canvas, new Rect(inner.right() - 1.25f, inner.y(), 1.25f, inner.height()), radius, ColorUtil.withAlpha(innerCatch, 0.75f));

        // Signature leading-edge semantic accent strip inside the recessed well.
        if (((accentColor >>> 24) & 0xFF) > 0 && inner.height() > 6f) {
            Rect bar = new Rect(inner.x() + 1f, inner.y() + 2f, 2.5f, Math.max(2f, inner.height() - 4f));
            int accentTop = ColorUtil.lerp(accentColor, theme.bevelHighlight(), 0.28f);
            int accentBot = ColorUtil.lerp(accentColor, ink, 0.24f);
            canvas.surface(bar, radius, accentTop, accentBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            emitFlat(canvas, new Rect(bar.x(), bar.y(), bar.width(), 1f), radius, ColorUtil.withAlpha(theme.bevelHighlight(), 0.72f));
        }
    }

    /**
     * Paints a slim vertical semantic accent bar flush inside a card's leading inner edge so icons
     * can float directly on frosted architectural glass without a nested box frame.
     */
    static void paintLeadingAccentBar(
        SceneCanvas canvas,
        UiTheme theme,
        Rect cardRect,
        float bottomY,
        int accentColor
    ) {
        if (cardRect.isEmpty() || ((accentColor >>> 24) & 0xFF) == 0) {
            return;
        }
        float radius = theme.cornerRadius();
        float inset = theme.isHighContrast() ? 2.0f : 1.0f;
        float barHeight = Math.max(0f, bottomY - cardRect.y() - inset * 2f);
        if (barHeight <= 2f) {
            return;
        }
        Rect bar = new Rect(cardRect.x() + inset, cardRect.y() + inset, 3.0f, barHeight);
        if (theme.isHighContrast()) {
            emitFlat(canvas, bar, radius, accentColor);
            return;
        }
        int ink = HudOverlayNodes.boldInkContour(theme, 1.0f);
        int accentTop = ColorUtil.lerp(accentColor, theme.bevelHighlight(), 0.24f);
        int accentBot = ColorUtil.lerp(accentColor, ink, 0.20f);
        canvas.surface(bar, radius, accentTop, accentBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        emitFlat(canvas, new Rect(bar.x(), bar.y(), bar.width(), 1f), radius, ColorUtil.withAlpha(theme.bevelHighlight(), 0.65f));
    }

    /**
     * Paints a crisp segmented sculpted micro-rail matching our Emerald XP &amp; Golden Saturation
     * bar craftsmanship (reusable for day-cycle phase, effect timers, and telemetry gauges).
     */
    static void paintSegmentedMicroRail(
        SceneCanvas canvas,
        UiTheme theme,
        Rect railRect,
        int segmentCount,
        float progress,
        int activeColor
    ) {
        if (railRect.isEmpty() || segmentCount <= 0) {
            return;
        }
        float radius = theme.cornerRadius();
        float gap = 2.5f;
        float segW = Math.max(2f, (railRect.width() - gap * (segmentCount - 1)) / segmentCount);
        float clamped = Math.max(0f, Math.min(1f, progress));
        float scaled = clamped * segmentCount;

        int inkOutline = HudOverlayNodes.boldInkContour(theme, 0.94f);
        int litOutline = theme.isLight()
            ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.34f)
            : inkOutline;
        int emptyOutline = ColorUtil.withAlpha(litOutline, theme.isLight() ? 0.62f : 0.72f);
        int emptyTop = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.42f), 0.70f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkOutline, 0.62f), 0.78f);
        int emptyBot = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.24f), 0.70f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkOutline, 0.44f), 0.78f);

        int gemTop = ColorUtil.lerp(activeColor, theme.bevelHighlight(), theme.isLight() ? 0.22f : 0.30f);
        int gemBot = ColorUtil.lerp(activeColor, inkOutline, theme.isLight() ? 0.28f : 0.36f);
        int gemSpec = ColorUtil.withAlpha(ColorUtil.lerp(activeColor, theme.bevelHighlight(), 0.80f), 0.92f);
        int gemShade = ColorUtil.withAlpha(ColorUtil.lerp(activeColor, inkOutline, 0.54f), 0.86f);

        for (int i = 0; i < segmentCount; i++) {
            float sx = railRect.x() + i * (segW + gap);
            Rect seg = new Rect(sx, railRect.y(), segW, railRect.height());
            float fill = Math.max(0f, Math.min(1f, scaled - i));

            if (theme.isHighContrast()) {
                canvas.surface(seg, radius, theme.surface(), theme.surface(), 1f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                if (fill > 0.02f) {
                    float fw = Math.max(1.5f, (seg.width() - 2f) * fill);
                    emitFlat(canvas, new Rect(seg.x() + 1f, seg.y() + 1f, fw, Math.max(1f, seg.height() - 2f)), radius, activeColor);
                }
                continue;
            }

            boolean lit = fill > 0.02f;
            emitFlat(canvas, seg.outset(1.0f), radius, lit ? litOutline : emptyOutline);
            canvas.surface(seg, radius, emptyTop, emptyBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            if (lit) {
                float fw = Math.min(seg.width(), Math.max(2f, seg.width() * fill));
                Rect gem = new Rect(seg.x(), seg.y(), fw, seg.height());
                canvas.surface(gem, radius, gemTop, gemBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                emitFlat(canvas, new Rect(gem.x(), gem.y(), gem.width(), 1f), radius, gemSpec);
                emitFlat(canvas, new Rect(gem.x(), gem.bottom() - 1f, gem.width(), 1f), radius, gemShade);
            }
        }
    }

    static void emitFlat(SceneCanvas canvas, Rect rect, float radius, int color) {
        if (rect.isEmpty() || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        canvas.surface(rect, radius, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    /**
     * Returns the subtle architectural hairline divider tint shared across peripheral HUD cards.
     */
    static int dividerColor(UiTheme theme) {
        return theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(theme.isLight() ? theme.edge() : theme.ink(), theme.isLight() ? 0.52f : 0.14f);
    }

    /**
     * Resolves crisp high-legibility flat icon color inside a recessed peripheral widget socket.
     */
    static int resolveSocketIconColor(UiTheme theme, int accentColor) {
        if (theme.isHighContrast()) {
            return accentColor;
        }
        return theme.isLight()
            ? ColorUtil.lerp(accentColor, theme.ink(), 0.22f)
            : ColorUtil.lerp(accentColor, theme.bevelHighlight(), 0.16f);
    }

    /**
     * Resolves crisp semantic accent typography tint over translucent frosted architectural glass.
     */
    static int resolveSemanticTextColor(UiTheme theme, int accentColor) {
        if (theme.isHighContrast()) {
            return accentColor;
        }
        return theme.isLight()
            ? ColorUtil.lerp(accentColor, theme.ink(), 0.34f)
            : ColorUtil.lerp(accentColor, theme.bevelHighlight(), 0.26f);
    }

    private static void emitHollowBorder(SceneCanvas canvas, Rect rect, float thickness, float radius, int color) {
        if (rect.isEmpty() || thickness <= 0f || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        float outerW = rect.width() + thickness * 2f;
        emitFlat(canvas, new Rect(rect.x() - thickness, rect.y() - thickness, outerW, thickness), radius, color);
        emitFlat(canvas, new Rect(rect.x() - thickness, rect.bottom(), outerW, thickness), radius, color);
        emitFlat(canvas, new Rect(rect.x() - thickness, rect.y(), thickness, rect.height()), radius, color);
        emitFlat(canvas, new Rect(rect.right(), rect.y(), thickness, rect.height()), radius, color);
    }

    /**
     * Pilot peripheral HUD module showcasing the unified Rodel architectural widget grammar:
     * compact top-left Weather &amp; Clock card featuring a recessed flat-icon emblem socket,
     * crisp semantic typography, and a 4-segment Minecraft day-cycle micro-rail (zero layout churn).
     */
    static final class HudWeatherCardNode extends UiNode<HudWeatherCardNode> {
        static final float CARD_WIDTH = 166f;
        static final float CARD_HEIGHT = 48f;
        private static final float PAD = 5f;
        private static final float WELL_SIZE = 38f;
        private static final float ICON_SIZE = 22f;
        private static final float COLUMN_GAP = 9f;
        private static final float CLOCK_FONT_SIZE = 15.5f;
        private static final float WEATHER_FONT_SIZE = 11.5f;
        private static final float DAY_FONT_SIZE = 11.0f;
        private static final float RAIL_HEIGHT = 4.0f;
        private static final float RAIL_WIDTH = 56f;

        private HudState.TelemetryData telemetry = HudState.TelemetryData.EMPTY;
        private HudStrings strings = HudStrings.ENGLISH_DEFAULT;

        HudWeatherCardNode() {
            size(CARD_WIDTH, CARD_HEIGHT).shrink(0f);
        }

        void updateData(HudState.TelemetryData nextTelemetry, HudStrings nextStrings) {
            HudState.TelemetryData resolvedTele = nextTelemetry != null ? nextTelemetry : HudState.TelemetryData.EMPTY;
            HudStrings resolvedStrings = nextStrings != null ? nextStrings : HudStrings.ENGLISH_DEFAULT;
            if (!resolvedTele.equals(this.telemetry) || !resolvedStrings.equals(this.strings)) {
                this.telemetry = resolvedTele;
                this.strings = resolvedStrings;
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
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : CARD_WIDTH;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : CARD_HEIGHT;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!telemetry.isVisible() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();

            boolean isNight = telemetry.dayProgress() >= 0.5f;
            int weatherAccent = resolveWeatherAccent(theme, telemetry.weather(), isNight);
            paintArchitecturalPlate(canvas, theme, bounds(), true);

            // Left recessed icon socket with leading semantic strip.
            Rect wellRect = new Rect(bounds().x() + PAD, bounds().y() + PAD, WELL_SIZE, WELL_SIZE);
            paintRecessedSocket(canvas, theme, wellRect, weatherAccent);

            // Flat filled Fluent vector weather icon centered slightly right of the 2.5px semantic strip.
            float iconX = wellRect.x() + 2f + (wellRect.width() - 2f - ICON_SIZE) * 0.5f;
            float iconY = wellRect.y() + (wellRect.height() - ICON_SIZE) * 0.5f;
            IconId weatherIcon = resolveWeatherIcon(telemetry.weather(), isNight);
            int iconColor = resolveSocketIconColor(theme, weatherAccent);
            canvas.icon(weatherIcon, iconX, iconY, ICON_SIZE, iconColor, true);

            // Right compact data column.
            float colX = wellRect.right() + COLUMN_GAP;
            float colRight = bounds().right() - 10f;
            float colW = Math.max(40f, colRight - colX);

            // Row 1: Crisp bold clock (left) + semantic weather label (right).
            String clockText = telemetry.clockText().isEmpty() ? "06:00" : telemetry.clockText();
            String weatherLabel = strings.formatWeather(telemetry.weather());
            float clockY = Math.round(wellRect.y() + 1f);
            float weatherY = Math.round(wellRect.y() + 4f);
            int weatherTextColor = resolveSemanticTextColor(theme, weatherAccent);

            canvas.text(
                clockText,
                colX,
                clockY,
                colW,
                FontRole.UI_BOLD,
                CLOCK_FONT_SIZE,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                false
            );
            canvas.text(
                weatherLabel,
                colX,
                weatherY,
                colW,
                FontRole.UI_SEMIBOLD,
                WEATHER_FONT_SIZE,
                weatherTextColor,
                DrawCommand.TextAlign.RIGHT,
                false
            );

            // Subtle architectural divider hairline separating primary clock & bottom metadata strip.
            float divY = Math.round(wellRect.y() + 21f);
            emitFlat(canvas, new Rect(colX, divY, colW, 1f), theme.cornerRadius(), dividerColor(theme));

            // Row 2: Day counter (left) + 4-segment sculpted Day-Cycle micro-rail (right).
            String dayText = strings.formatDay(telemetry.dayNumber());
            float dayY = Math.round(wellRect.y() + 24f);
            canvas.text(
                dayText,
                colX,
                dayY,
                Math.max(20f, colW - RAIL_WIDTH - 4f),
                FontRole.UI_REGULAR,
                DAY_FONT_SIZE,
                theme.muted(),
                DrawCommand.TextAlign.LEFT,
                true
            );

            int railColor = isNight ? hud.vitalAir() : hud.vitalAbsorption();
            float railX = colRight - RAIL_WIDTH;
            float railY = Math.round(wellRect.y() + 28f);
            paintSegmentedMicroRail(
                canvas,
                theme,
                new Rect(railX, railY, RAIL_WIDTH, RAIL_HEIGHT),
                4,
                telemetry.dayProgress(),
                railColor
            );
        }

        private static IconId resolveWeatherIcon(HudState.WeatherKind weather, boolean isNight) {
            return switch (weather) {
                case RAIN -> IconId.WEATHER_RAIN;
                case THUNDER -> IconId.WEATHER_STORM;
                default -> isNight ? IconId.THEME_DARK : IconId.THEME_LIGHT;
            };
        }

        private static int resolveWeatherAccent(UiTheme theme, HudState.WeatherKind weather, boolean isNight) {
            return switch (weather) {
                case RAIN -> theme.hud().vitalAir();
                case THUNDER -> theme.semantics().warning();
                default -> isNight ? theme.hud().vitalAir() : theme.hud().vitalAbsorption();
            };
        }
    }

    /**
     * Top-left companion Coordinates &amp; Biome card docked beside {@link HudWeatherCardNode} on
     * the exact same 48px translucent frosted architectural glass plate and horizontal hairline grid.
     */
    static final class HudCoordsCardNode extends UiNode<HudCoordsCardNode> {
        static final float CARD_WIDTH = 210f;
        static final float CARD_HEIGHT = HudWeatherCardNode.CARD_HEIGHT;
        private static final float PAD = 5f;
        private static final float WELL_SIZE = 38f;
        private static final float COMPASS_ICON_SIZE = 22f;
        private static final float BIOME_ICON_SIZE = 12.5f;
        private static final float COLUMN_GAP = 9f;
        private static final float RIGHT_PAD = 10f;
        private static final float AXIS_LABEL_SIZE = 11.5f;
        private static final float COORD_VALUE_SIZE = 13.5f;
        private static final float COORD_FALLBACK_SIZE = 12.5f;
        private static final float BIOME_FONT_SIZE = 11.5f;
        private static final float KEY_VALUE_GAP = 3f;
        private static final float AXIS_GROUP_GAP = 8f;

        private HudState.TelemetryData telemetry = HudState.TelemetryData.EMPTY;

        HudCoordsCardNode() {
            size(CARD_WIDTH, CARD_HEIGHT).shrink(0f);
        }

        void updateData(HudState.TelemetryData nextTelemetry) {
            HudState.TelemetryData resolved = nextTelemetry != null ? nextTelemetry : HudState.TelemetryData.EMPTY;
            if (!resolved.equals(this.telemetry)) {
                this.telemetry = resolved;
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
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : CARD_WIDTH;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : CARD_HEIGHT;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!telemetry.isCoordinatesVisible() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int accent = theme.semantics().info();
            paintArchitecturalPlate(canvas, theme, bounds(), true);

            // Left recessed icon socket matching Weather card geometry pixel-for-pixel.
            Rect wellRect = new Rect(bounds().x() + PAD, bounds().y() + PAD, WELL_SIZE, WELL_SIZE);
            paintRecessedSocket(canvas, theme, wellRect, accent);

            // Flat filled Fluent compass icon centered slightly right of the 2.5px semantic bar.
            float iconX = wellRect.x() + 2f + (wellRect.width() - 2f - COMPASS_ICON_SIZE) * 0.5f;
            float iconY = wellRect.y() + (wellRect.height() - COMPASS_ICON_SIZE) * 0.5f;
            canvas.icon(IconId.COMPASS, iconX, iconY, COMPASS_ICON_SIZE, resolveSocketIconColor(theme, accent), true);

            // Right data column aligned with Weather card's divider & typography grid.
            float colX = wellRect.right() + COLUMN_GAP;
            float colRight = bounds().right() - RIGHT_PAD;
            float colW = Math.max(40f, colRight - colX);

            // Row 1: Tabular coordinates with muted axis keys and bold integer coordinates.
            String xVal = Integer.toString(telemetry.blockX());
            String yVal = Integer.toString(telemetry.blockY());
            String zVal = Integer.toString(telemetry.blockZ());
            TextMeasurer measurer = ctx.textMeasurer();
            float xKeyW = measurer.measureWidth("X", FontRole.UI_SEMIBOLD, AXIS_LABEL_SIZE);
            float yKeyW = measurer.measureWidth("Y", FontRole.UI_SEMIBOLD, AXIS_LABEL_SIZE);
            float zKeyW = measurer.measureWidth("Z", FontRole.UI_SEMIBOLD, AXIS_LABEL_SIZE);
            float xValW = measurer.measureWidth(xVal, FontRole.UI_BOLD, COORD_VALUE_SIZE);
            float yValW = measurer.measureWidth(yVal, FontRole.UI_BOLD, COORD_VALUE_SIZE);
            float zValW = measurer.measureWidth(zVal, FontRole.UI_BOLD, COORD_VALUE_SIZE);
            float totalW = xKeyW + KEY_VALUE_GAP + xValW
                + AXIS_GROUP_GAP + yKeyW + KEY_VALUE_GAP + yValW
                + AXIS_GROUP_GAP + zKeyW + KEY_VALUE_GAP + zValW;

            float valY = Math.round(wellRect.y() + 2f);
            if (totalW <= colW + 0.5f) {
                float valLineH = measurer.lineHeight(FontRole.UI_BOLD, COORD_VALUE_SIZE);
                float keyLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, AXIS_LABEL_SIZE);
                float keyY = Math.round(valY + (valLineH - keyLineH) * 0.78f);
                float cursorX = colX;

                cursorX = drawAxisPair(canvas, theme, "X", xVal, cursorX, keyY, valY, xKeyW, xValW);
                cursorX += AXIS_GROUP_GAP;
                cursorX = drawAxisPair(canvas, theme, "Y", yVal, cursorX, keyY, valY, yKeyW, yValW);
                cursorX += AXIS_GROUP_GAP;
                drawAxisPair(canvas, theme, "Z", zVal, cursorX, keyY, valY, zKeyW, zValW);
            } else {
                String compact = "X " + xVal + " Y " + yVal + " Z " + zVal;
                canvas.text(
                    compact,
                    colX,
                    valY,
                    colW,
                    FontRole.UI_BOLD,
                    COORD_FALLBACK_SIZE,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }

            // Horizontal architectural hairline aligned on the exact same Y row as Weather card.
            float divY = Math.round(wellRect.y() + 21f);
            emitFlat(canvas, new Rect(colX, divY, colW, 1f), theme.cornerRadius(), dividerColor(theme));

            // Row 2: Flat filled mountain glyph + localized biome name.
            float biomeIconY = Math.round(wellRect.y() + 25f);
            canvas.icon(IconId.MOUNTAIN, colX, biomeIconY, BIOME_ICON_SIZE, theme.muted(), true);
            float biomeTextX = colX + BIOME_ICON_SIZE + 5f;
            float biomeTextY = Math.round(wellRect.y() + 24f);
            canvas.text(
                telemetry.biomeName(),
                biomeTextX,
                biomeTextY,
                Math.max(20f, colRight - biomeTextX),
                FontRole.UI_REGULAR,
                BIOME_FONT_SIZE,
                theme.muted(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        }

        private static float drawAxisPair(
            SceneCanvas canvas,
            UiTheme theme,
            String axisKey,
            String axisValue,
            float x,
            float keyY,
            float valY,
            float keyW,
            float valW
        ) {
            canvas.text(axisKey, x, keyY, keyW + 2f, FontRole.UI_SEMIBOLD, AXIS_LABEL_SIZE, theme.muted(), DrawCommand.TextAlign.LEFT, false);
            float vx = x + keyW + KEY_VALUE_GAP;
            canvas.text(axisValue, vx, valY, valW + 2f, FontRole.UI_BOLD, COORD_VALUE_SIZE, theme.ink(), DrawCommand.TextAlign.LEFT, false);
            return vx + valW;
        }
    }
}
