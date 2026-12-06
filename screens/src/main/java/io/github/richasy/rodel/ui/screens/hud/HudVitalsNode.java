package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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

    private HudState.VitalsData data = HudState.VitalsData.EMPTY;
    private boolean reducedMotion;

    HudVitalsNode() {
        width(HudView.CORE_WIDTH);
    }

    boolean updateData(HudState.VitalsData next) {
        int prevRows = data.visibleRowCount();
        int nextRows = next.visibleRowCount();
        boolean structural = prevRows != nextRows || data.survivalVisible() != next.survivalVisible();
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
        float bottomRowY = bounds().bottom() - ICON_SIZE;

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
