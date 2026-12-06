package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Survival vitals strip rendering 3D micro-relief hearts, absorption, armor, hunger, mount health,
 * and air bubbles via {@link HudVitalPayload} custom draw commands without per-tick layout churn.
 */
final class HudVitalsNode extends UiNode<HudVitalsNode> {
    static final float ICON_SIZE = 20f;
    static final float ICON_GAP = 1f;
    static final float ICON_PITCH = ICON_SIZE + ICON_GAP;
    static final float ROW_GAP = 2f;
    static final float ROW_STEP = ICON_SIZE + ROW_GAP;
    static final int ICONS_PER_ROW = 10;
    static final float SATURATION_GAP_ABOVE = 2f;
    static final float SATURATION_BAR_HEIGHT = 4f;
    static final float SATURATION_OUTLINE_PX = 1f;
    static final float SATURATION_STRIP_HEIGHT =
        SATURATION_GAP_ABOVE + SATURATION_BAR_HEIGHT + SATURATION_OUTLINE_PX;
    private static final float SATURATION_SEG_INSET_X = 1f;

    private HudState.VitalsData data = HudState.VitalsData.EMPTY;
    private boolean reducedMotion;

    HudVitalsNode() {
        width(HudView.CORE_WIDTH);
    }

    boolean updateData(HudState.VitalsData next) {
        int prevRows = data.visibleRowCount();
        int nextRows = next.visibleRowCount();
        boolean structural = prevRows != nextRows
            || data.survivalVisible() != next.survivalVisible()
            || data.hasSaturationBar() != next.hasSaturationBar();
        boolean changed = !data.equals(next);
        this.data = next;
        if (structural) {
            markLayoutDirty();
            return true;
        }
        if (changed) {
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
        int rows = data.visibleRowCount();
        float measuredH = rows <= 0 ? 0f : rows * ICON_SIZE + Math.max(0, rows - 1) * ROW_GAP;
        if (data.hasSaturationBar()) {
            measuredH += SATURATION_STRIP_HEIGHT;
        }
        float w = knownDimensions.hasWidth() ? knownDimensions.width() : HudView.CORE_WIDTH;
        float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        this.reducedMotion = instant;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (!data.survivalVisible() || bounds().isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        HudPalette hud = theme.hud();
        boolean pulseAllowed = data.lowHealthPulse() && !reducedMotion && !theme.isHighContrast();
        int emptyFallback = ColorUtil.withAlpha(hud.slotBorder(), theme.isHighContrast() ? 1f : 0.55f);
        float satReserve = data.hasSaturationBar() ? SATURATION_STRIP_HEIGHT : 0f;
        float bottomRowY = bounds().bottom() - satReserve - ICON_SIZE;

        // Left side: Health + Absorption rows stacked upward (10 icons/row, up to 3 rows).
        int maxHeartIcons = HudState.MAX_HEART_ROWS * ICONS_PER_ROW;
        int normalHearts = Math.min(maxHeartIcons, (data.maxHealth() + 1) / 2);
        int absorptionHearts = Math.min(maxHeartIcons - normalHearts, (data.absorption() + 1) / 2);
        int totalHearts = normalHearts + absorptionHearts;
        int heartRows = totalHearts <= 0 ? 0 : (totalHearts + ICONS_PER_ROW - 1) / ICONS_PER_ROW;
        int heartStyleFallback = resolveHeartFallback(hud, data.heartStyle());
        int flashFallback = ColorUtil.lerp(heartStyleFallback, theme.ink(), 0.45f);

        for (int i = 0; i < totalHearts; i++) {
            int row = i / ICONS_PER_ROW;
            int col = i % ICONS_PER_ROW;
            float bounce = pulseAllowed
                ? (float) Math.sin(data.pulsePhase() + i * 0.85f) * 1.6f
                : 0f;
            float ix = bounds().x() + col * ICON_PITCH;
            float iy = bottomRowY - row * ROW_STEP + bounce;
            Rect iconRect = new Rect(ix, iy, ICON_SIZE, ICON_SIZE);

            HudVitalSprite sprite;
            int fallback;
            if (i < normalHearts) {
                int threshold = (i + 1) * 2;
                if (data.health() >= threshold) {
                    sprite = resolveFullHeart(data.heartStyle());
                    fallback = heartStyleFallback;
                } else if (data.health() == threshold - 1) {
                    sprite = resolveHalfHeart(data.heartStyle());
                    fallback = heartStyleFallback;
                } else if (data.hurtBlink() && data.displayHealth() >= threshold) {
                    sprite = HudVitalSprite.HEART_FULL_FLASH;
                    fallback = flashFallback;
                } else if (data.hurtBlink() && data.displayHealth() == threshold - 1) {
                    sprite = HudVitalSprite.HEART_HALF_FLASH;
                    fallback = flashFallback;
                } else {
                    sprite = data.hurtBlink() ? HudVitalSprite.HEART_BLINKING_EMPTY : HudVitalSprite.HEART_EMPTY;
                    fallback = emptyFallback;
                }
            } else {
                int absIndex = i - normalHearts;
                int threshold = (absIndex + 1) * 2;
                sprite = data.absorption() >= threshold
                    ? HudVitalSprite.HEART_ABSORPTION_FULL
                    : HudVitalSprite.HEART_ABSORPTION_HALF;
                fallback = hud.vitalAbsorption();
            }
            emitVital(canvas, iconRect, sprite, theme, fallback);
        }

        // Left side: Armor row stacked cleanly above hearts when armor > 0.
        if (data.armor() > 0) {
            float armorY = bottomRowY - heartRows * ROW_STEP;
            for (int i = 0; i < ICONS_PER_ROW; i++) {
                int threshold = (i + 1) * 2;
                HudVitalSprite sprite;
                int fallback;
                if (data.armor() >= threshold) {
                    sprite = HudVitalSprite.ARMOR_FULL;
                    fallback = hud.vitalArmor();
                } else if (data.armor() == threshold - 1) {
                    sprite = HudVitalSprite.ARMOR_HALF;
                    fallback = hud.vitalArmor();
                } else {
                    sprite = HudVitalSprite.ARMOR_EMPTY;
                    fallback = emptyFallback;
                }
                Rect iconRect = new Rect(bounds().x() + i * ICON_PITCH, armorY, ICON_SIZE, ICON_SIZE);
                emitVital(canvas, iconRect, sprite, theme, fallback);
            }
        }

        // Right side: Hunger row (right-to-left) at bottom row.
        int rightRowOffset = 0;
        if (data.hasFoodRow()) {
            int foodFallback = data.hungerEffect() ? hud.vitalHunger() : hud.vitalFood();
            boolean hasFoodPreview = data.showSaturation() && data.previewFood() > data.food();
            float previewAlpha = (reducedMotion || theme.isHighContrast())
                ? 0.58f
                : 0.46f + 0.38f * data.foodPreviewPulse();
            for (int i = 0; i < ICONS_PER_ROW; i++) {
                int threshold = (i + 1) * 2;
                HudVitalSprite sprite;
                int fallback;
                if (data.food() >= threshold) {
                    sprite = data.hungerEffect() ? HudVitalSprite.FOOD_HUNGER_FULL : HudVitalSprite.FOOD_FULL;
                    fallback = foodFallback;
                } else if (data.food() == threshold - 1) {
                    sprite = data.hungerEffect() ? HudVitalSprite.FOOD_HUNGER_HALF : HudVitalSprite.FOOD_HALF;
                    fallback = foodFallback;
                } else {
                    sprite = HudVitalSprite.FOOD_EMPTY;
                    fallback = emptyFallback;
                }
                float ix = bounds().right() - ICON_SIZE - i * ICON_PITCH;
                Rect iconRect = new Rect(ix, bottomRowY, ICON_SIZE, ICON_SIZE);
                emitVital(canvas, iconRect, sprite, theme, fallback);

                if (hasFoodPreview && data.food() < threshold && data.previewFood() >= threshold - 1) {
                    HudVitalSprite previewSprite = data.previewFood() >= threshold
                        ? (data.hungerEffect() ? HudVitalSprite.FOOD_HUNGER_FULL : HudVitalSprite.FOOD_FULL)
                        : (data.hungerEffect() ? HudVitalSprite.FOOD_HUNGER_HALF : HudVitalSprite.FOOD_HALF);
                    canvas.pushTransform(0f, 0f, previewAlpha);
                    emitVital(canvas, iconRect, previewSprite, theme, foodFallback);
                    canvas.popTransform();
                }
            }
            if (data.hasSaturationBar()) {
                float satY = bottomRowY + ICON_SIZE + SATURATION_GAP_ABOVE;
                renderSaturationMicroBar(canvas, theme, satY);
            }
            rightRowOffset = 1;
        }

        // Right side: Mount health rows stacked cleanly above hunger (right-to-left).
        if (data.showMount() && data.mountMaxHealth() > 0) {
            int maxMountIcons = HudState.MAX_MOUNT_ROWS * ICONS_PER_ROW;
            int mountHearts = Math.min(maxMountIcons, (data.mountMaxHealth() + 1) / 2);
            for (int i = 0; i < mountHearts; i++) {
                int row = rightRowOffset + (i / ICONS_PER_ROW);
                int col = i % ICONS_PER_ROW;
                int threshold = (i + 1) * 2;
                HudVitalSprite sprite;
                int fallback;
                if (data.mountHealth() >= threshold) {
                    sprite = HudVitalSprite.HEART_MOUNT_FULL;
                    fallback = hud.vitalMount();
                } else if (data.mountHealth() == threshold - 1) {
                    sprite = HudVitalSprite.HEART_MOUNT_HALF;
                    fallback = hud.vitalMount();
                } else {
                    sprite = HudVitalSprite.HEART_EMPTY;
                    fallback = emptyFallback;
                }
                float ix = bounds().right() - ICON_SIZE - col * ICON_PITCH;
                float iy = bottomRowY - row * ROW_STEP;
                emitVital(canvas, new Rect(ix, iy, ICON_SIZE, ICON_SIZE), sprite, theme, fallback);
            }
            rightRowOffset += (mountHearts + ICONS_PER_ROW - 1) / ICONS_PER_ROW;
        }

        // Right side: Air bubbles row stacked cleanly above hunger/mount (right-to-left).
        if (data.hasAirRow()) {
            int clampedAir = Math.max(0, Math.min(data.air(), data.maxAir()));
            int fullBubbles = Math.min(
                ICONS_PER_ROW,
                (int) Math.ceil((double) Math.max(0, clampedAir - 2) * ICONS_PER_ROW / data.maxAir())
            );
            int totalBubbles = Math.min(
                ICONS_PER_ROW,
                (int) Math.ceil((double) clampedAir * ICONS_PER_ROW / data.maxAir())
            );
            float airY = bottomRowY - rightRowOffset * ROW_STEP;
            for (int i = 0; i < totalBubbles; i++) {
                HudVitalSprite sprite = i < fullBubbles ? HudVitalSprite.AIR_FULL : HudVitalSprite.AIR_POPPING;
                float ix = bounds().right() - ICON_SIZE - i * ICON_PITCH;
                emitVital(canvas, new Rect(ix, airY, ICON_SIZE, ICON_SIZE), sprite, theme, hud.vitalAir());
            }
        }
    }

    private void emitVital(
        SceneCanvas canvas,
        Rect rect,
        HudVitalSprite sprite,
        UiTheme theme,
        int fallbackColor
    ) {
        canvas.customEffect(
            rect,
            HudVitalPayload.EFFECT_ID,
            new HudVitalPayload(sprite, theme.mode(), data.vitals3dEnabled(), fallbackColor)
        );
    }

    /**
     * Renders 10 sculpted amber-gold saturation micro-segments aligned 1-to-1 beneath each
     * 3D voxel hunger drumstick (right-to-left, 2.0 saturation per segment), including a luminous
     * breathing restoration preview when holding edible food.
     */
    private void renderSaturationMicroBar(SceneCanvas canvas, UiTheme theme, float satY) {
        HudPalette hud = theme.hud();
        float radius = theme.cornerRadius();
        int inkOutline = HudOverlayNodes.boldInkContour(theme, 0.96f);
        int segOutline = theme.isLight()
            ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.34f)
            : inkOutline;
        int emptyOutline = ColorUtil.withAlpha(segOutline, theme.isLight() ? 0.68f : 0.78f);
        int brightHighlight = theme.bevelHighlight();
        int goldBase = hud.vitalAbsorption();

        int emptyTop = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.38f), 0.60f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkOutline, 0.58f), 0.66f);
        int emptyBot = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.20f), 0.60f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkOutline, 0.40f), 0.66f);

        int goldTop = ColorUtil.lerp(goldBase, brightHighlight, theme.isLight() ? 0.24f : 0.30f);
        int goldBot = ColorUtil.lerp(goldBase, inkOutline, theme.isLight() ? 0.30f : 0.38f);
        int goldSpec = ColorUtil.withAlpha(ColorUtil.lerp(goldBase, brightHighlight, 0.84f), 0.94f);
        int goldShade = ColorUtil.withAlpha(ColorUtil.lerp(goldBase, inkOutline, 0.58f), 0.88f);

        float sat = data.saturation();
        float previewSat = data.previewSaturation();
        boolean hasSatPreview = previewSat > sat + 0.05f;
        float previewAlpha = (reducedMotion || theme.isHighContrast())
            ? 0.76f
            : 0.52f + 0.40f * data.foodPreviewPulse();
        int previewFill = ColorUtil.withAlpha(
            ColorUtil.lerp(goldBase, brightHighlight, 0.34f),
            previewAlpha
        );
        int previewTop = ColorUtil.withAlpha(
            ColorUtil.lerp(goldBase, brightHighlight, 0.80f),
            Math.min(1f, previewAlpha + 0.14f)
        );

        float segW = ICON_SIZE - SATURATION_SEG_INSET_X * 2f;
        for (int i = 0; i < ICONS_PER_ROW; i++) {
            float sx = bounds().right() - ICON_SIZE - i * ICON_PITCH + SATURATION_SEG_INSET_X;
            Rect seg = new Rect(sx, satY, segW, SATURATION_BAR_HEIGHT);
            float segFill = Math.max(0f, Math.min(1f, (sat - i * 2f) * 0.5f));
            float segPreviewFill = hasSatPreview
                ? Math.max(segFill, Math.min(1f, (previewSat - i * 2f) * 0.5f))
                : segFill;

            if (theme.isHighContrast()) {
                canvas.surface(
                    seg,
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
                if (segPreviewFill > segFill + 0.02f) {
                    float pStart = seg.width() * segFill;
                    float pWidth = Math.max(1f, seg.width() * (segPreviewFill - segFill));
                    emitFlat(
                        canvas,
                        new Rect(seg.right() - pStart - pWidth, seg.y() + 1f, pWidth, Math.max(1f, seg.height() - 2f)),
                        radius,
                        ColorUtil.withAlpha(goldBase, 0.65f)
                    );
                }
                if (segFill > 0.02f) {
                    float fw = Math.max(2f, (seg.width() - 2f) * segFill);
                    emitFlat(
                        canvas,
                        new Rect(seg.right() - 1f - fw, seg.y() + 1f, fw, Math.max(1f, seg.height() - 2f)),
                        radius,
                        goldBase
                    );
                }
                continue;
            }

            // 1. Subtle drop shadow + clean 1px theme-calibrated outline (quieter on empty sockets).
            boolean lit = segFill > 0.02f || segPreviewFill > segFill + 0.02f;
            emitFlat(
                canvas,
                new Rect(
                    seg.x() - SATURATION_OUTLINE_PX,
                    seg.y() - SATURATION_OUTLINE_PX + 1f,
                    seg.width() + SATURATION_OUTLINE_PX * 2f,
                    seg.height() + SATURATION_OUTLINE_PX * 2f
                ),
                radius,
                ColorUtil.withAlpha(theme.shadow(), lit ? (theme.isLight() ? 0.16f : 0.40f) : (theme.isLight() ? 0.08f : 0.24f))
            );
            emitFlat(canvas, seg.outset(SATURATION_OUTLINE_PX), radius, lit ? segOutline : emptyOutline);

            // 2. Recessed stone socket bed.
            canvas.surface(seg, radius, emptyTop, emptyBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            emitFlat(
                canvas,
                new Rect(seg.x(), seg.y(), seg.width(), 1f),
                radius,
                ColorUtil.withAlpha(segOutline, theme.isLight() ? 0.20f : 0.44f)
            );

            // 3. Held-food saturation restoration preview (right-to-left delta beyond active fill).
            if (segPreviewFill > segFill + 0.02f) {
                float existingW = seg.width() * segFill;
                float deltaW = Math.min(seg.width() - existingW, Math.max(2f, seg.width() * (segPreviewFill - segFill)));
                Rect previewRect = new Rect(seg.right() - existingW - deltaW, seg.y(), deltaW, seg.height());
                emitFlat(canvas, previewRect, radius, previewFill);
                emitFlat(canvas, new Rect(previewRect.x(), previewRect.y(), previewRect.width(), 1f), radius, previewTop);
            }

            // 4. Sculpted amber-gold gemstone piece for active saturation (right-to-left).
            if (segFill > 0.02f) {
                float fw = Math.min(seg.width(), Math.max(2f, seg.width() * segFill));
                Rect gem = new Rect(seg.right() - fw, seg.y(), fw, seg.height());
                canvas.surface(gem, radius, goldTop, goldBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                emitFlat(canvas, new Rect(gem.x(), gem.y(), gem.width(), 1f), radius, goldSpec);
                emitFlat(canvas, new Rect(gem.x(), gem.bottom() - 1f, gem.width(), 1f), radius, goldShade);
                emitFlat(
                    canvas,
                    new Rect(gem.right() - Math.min(4f, gem.width()), gem.y(), Math.min(4f, gem.width()), 1f),
                    radius,
                    ColorUtil.withAlpha(brightHighlight, 0.90f)
                );
            }
        }
    }

    private static void emitFlat(SceneCanvas canvas, Rect rect, float radius, int color) {
        if (rect.isEmpty() || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        canvas.surface(rect, radius, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }
    private static HudVitalSprite resolveFullHeart(HudState.HeartStyle style) {
        return switch (style) {
            case NORMAL -> HudVitalSprite.HEART_FULL;
            case HARDCORE -> HudVitalSprite.HEART_HARDCORE_FULL;
            case POISON -> HudVitalSprite.HEART_POISON_FULL;
            case WITHER -> HudVitalSprite.HEART_WITHER_FULL;
            case FROZEN -> HudVitalSprite.HEART_FROZEN_FULL;
        };
    }

    private static HudVitalSprite resolveHalfHeart(HudState.HeartStyle style) {
        return switch (style) {
            case NORMAL -> HudVitalSprite.HEART_HALF;
            case HARDCORE -> HudVitalSprite.HEART_HARDCORE_HALF;
            case POISON -> HudVitalSprite.HEART_POISON_HALF;
            case WITHER -> HudVitalSprite.HEART_WITHER_HALF;
            case FROZEN -> HudVitalSprite.HEART_FROZEN_HALF;
        };
    }

    private static int resolveHeartFallback(HudPalette hud, HudState.HeartStyle style) {
        return switch (style) {
            case NORMAL, HARDCORE -> hud.vitalHeart();
            case POISON -> hud.vitalPoison();
            case WITHER -> hud.vitalWither();
            case FROZEN -> hud.vitalFrozen();
        };
    }
}
