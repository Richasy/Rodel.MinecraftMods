package io.github.richasy.rodel.ui.core.widget;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Next-generation game-grade interactive button supporting:
 * <ul>
 *   <li>45-degree chamfered octagonal cut corners or smooth rounded pills</li>
 *   <li>Standalone Dual-Kawase frosted obsidian glass surfaces</li>
 *   <li>Emerald/gold glowing hero gem style with inner ornamental hairline frame</li>
 *   <li>Editorial numbered cyber-rail items ({@code 01  SINGLEPLAYER}) with spring slide-right &amp; vertical glow bar</li>
 * </ul>
 */
public final class GameButton extends UiNode<GameButton> {
    public enum Style {
        /** Hero glowing chamfered emerald/gold gem CTA. */
        HERO_GEM,
        /** Standalone frosted dark glass chamfered button with crisp rim highlight. */
        FROSTED_GLASS,
        /** Sharp cyber/editorial rail entry with glowing left energy blade and hover slide. */
        CYBER_BLADE,
        /** Ornate gilded relic card with icon + label + optional subtitle. */
        RELIC_CARD,
        /** Compact frosted icon-only orb/octagon utility button. */
        ICON_ORB
    }

    private String label;
    private String subtitle = "";
    private String indexTag = "";
    private Style buttonStyle = Style.FROSTED_GLASS;
    private IconId icon;
    private IconId trailingIcon;
    private boolean enabled = true;
    private float fontSize = 15f;
    private float iconSize = 18f;
    private float chamfer = -9f; // negative = 45-degree octagonal cut corner!
    private int accentColor = 0xFF42D674;
    private int borderColor = 0x88E6C87A;
    private int glassTint = 0xA80B1319;
    private String tooltip;
    private Runnable onClick;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.SNAPPY);
    private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public GameButton(String label) {
        this.label = label != null ? label : "";
    }

    public GameButton label(String label) {
        this.label = label != null ? label : "";
        markLayoutDirty();
        return this;
    }

    public GameButton subtitle(String subtitle) {
        this.subtitle = subtitle != null ? subtitle : "";
        return this;
    }

    public GameButton indexTag(String tag) {
        this.indexTag = tag != null ? tag : "";
        return this;
    }

    public GameButton buttonStyle(Style style) {
        this.buttonStyle = style != null ? style : Style.FROSTED_GLASS;
        return this;
    }

    public GameButton icon(IconId icon) {
        this.icon = icon;
        return this;
    }

    public GameButton trailingIcon(IconId icon) {
        this.trailingIcon = icon;
        return this;
    }

    public GameButton enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public GameButton fontSize(float size) {
        this.fontSize = size;
        markLayoutDirty();
        return this;
    }

    public GameButton iconSize(float size) {
        this.iconSize = size;
        return this;
    }

    public GameButton chamfer(float cut) {
        this.chamfer = cut;
        return this;
    }

    public GameButton palette(int accentColor, int borderColor, int glassTint) {
        this.accentColor = accentColor;
        this.borderColor = borderColor;
        this.glassTint = glassTint;
        return this;
    }

    public GameButton tooltip(String tip) {
        this.tooltip = tip;
        return this;
    }

    public GameButton onClick(Runnable onClick) {
        this.onClick = onClick;
        return this;
    }

    @Override
    public boolean isInteractive() {
        return true;
    }

    @Override
    public boolean isFocusable() {
        return enabled;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public FloatSize measureIntrinsic(FloatSize known, TaffySize<AvailableSpace> avail, TextMeasurer measurer) {
        if (buttonStyle == Style.ICON_ORB) {
            float s = !Float.isNaN(known.width) ? known.width : 42f;
            return new FloatSize(s, !Float.isNaN(known.height) ? known.height : s);
        }
        float w = !Float.isNaN(known.width) ? known.width
            : measurer.measureWidth(label, FontRole.UI_BOLD, fontSize) + 56f;
        float h = !Float.isNaN(known.height) ? known.height : 48f;
        return new FloatSize(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        pressAnim.setTarget(enabled && isPressed() ? 1f : 0f);
        hoverAnim.advance(deltaSeconds, instant);
        pressAnim.advance(deltaSeconds, instant);
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        return enabled && button == 0;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (enabled && button == 0 && inside && onClick != null) {
            onClick.run();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (enabled && (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE)) {
            if (onClick != null) {
                onClick.run();
            }
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        boolean hc = theme.isHighContrast();
        float hT = hoverAnim.value();
        float pT = pressAnim.value();
        float radius = hc ? 0f : chamfer;

        // Subtle tactile micro-lift on hover for floating game buttons (compositor-only, zero layout cost!).
        float liftY = hc ? 0f : (buttonStyle == Style.CYBER_BLADE ? 0f : (-hT * 2.2f + pT * 1.8f));
        float slideX = hc ? 0f : (buttonStyle == Style.CYBER_BLADE ? hT * 8f : 0f);
        Rect r = new Rect(bounds().x() + slideX, bounds().y() + liftY, bounds().width(), bounds().height());

        if (hc) {
            renderHighContrast(canvas, ctx, r, theme);
            return;
        }

        switch (buttonStyle) {
            case HERO_GEM -> renderHeroGem(canvas, ctx, r, hT, pT, radius);
            case FROSTED_GLASS -> renderFrostedGlass(canvas, ctx, r, hT, pT, radius);
            case CYBER_BLADE -> renderCyberBlade(canvas, ctx, r, hT, pT);
            case RELIC_CARD -> renderRelicCard(canvas, ctx, r, hT, pT, radius);
            case ICON_ORB -> renderIconOrb(canvas, ctx, r, hT, pT, radius);
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(r, accentColor, 2f, 3f);
        }

        boolean showTip = isHovered() || (isFocused() && ctx.focusVisible());
        if (showTip && buttonStyle == Style.ICON_ORB && tooltip != null && !tooltip.isBlank()) {
            ctx.requestTooltip(new TooltipRequest(tooltip, r));
        }
    }

    private void renderHeroGem(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, float radius) {
        // Soft vibrant emerald/gold ambient outer aura + crisp drop shadow!
        int glowCol = ColorUtil.setAlpha(accentColor, Math.round(78 + hT * 75));
        canvas.shadow(r, Math.max(0f, -radius * 0.5f), 14f + hT * 6f, 1.5f, 0f, 3f, glowCol, false, false);
        canvas.shadow(r, Math.max(0f, -radius * 0.5f), 8f, 0f, 0f, 5f, 0x9902080A, false, true);

        int baseTop = ColorUtil.lerp(accentColor, 0xFFFFFFFF, 0.16f + hT * 0.14f);
        int baseBot = ColorUtil.lerp(accentColor, 0xFF0A2414, 0.34f - hT * 0.08f);
        if (pT > 0.05f) {
            baseTop = ColorUtil.lerp(baseTop, 0xFF0A1F12, pT * 0.45f);
            baseBot = ColorUtil.lerp(baseBot, 0xFF08170E, pT * 0.35f);
        }
        int rimBorder = ColorUtil.lerp(borderColor, 0xFFFFFFFF, 0.35f + hT * 0.45f);
        canvas.surface(
            r, radius, baseTop, baseBot, 1.8f, rimBorder,
            pT > 0.3f ? BevelStyle.ACCENT_INSET : BevelStyle.ACCENT_RAISED,
            0xDDF4FFE8, 0xAA082010, 0xE6FFFFFF // high glint activates luxury inset hairline frame!
        );

        int ink = 0xFF07170D;
        float textW = ctx.textMeasurer().measureWidth(label, FontRole.UI_BOLD, fontSize);
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, fontSize);
        float iconReserve = icon != null ? iconSize + 10f : 0f;
        float startX = r.x() + (r.width() - (iconReserve + textW)) * 0.5f;
        float cy = r.y() + r.height() * 0.5f;
        if (icon != null) {
            canvas.icon(icon, startX, cy - iconSize * 0.5f, iconSize, ink);
            startX += iconReserve;
        }
        canvas.text(label, startX, cy - lineH * 0.5f, r.width() - 24f, FontRole.UI_BOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
    }

    private void renderFrostedGlass(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, float radius) {
        canvas.shadow(r, Math.max(0f, -radius * 0.4f), 8f + hT * 4f, 0f, 0f, 4f, 0x7802070B, false, true);
        int tint = ColorUtil.lerp(glassTint, ColorUtil.setAlpha(accentColor, 0x62), hT * 0.38f);
        if (pT > 0.05f) {
            tint = ColorUtil.lerp(tint, 0xD8081217, pT * 0.5f);
        }
        canvas.acrylic(r, radius, tint, 20f);
        int edge = ColorUtil.lerp(borderColor, accentColor, hT * 0.85f);
        canvas.surface(
            r, radius,
            ColorUtil.withAlpha(0xFFFFFFFF, 0.06f + hT * 0.08f),
            ColorUtil.withAlpha(0xFF000000, 0.08f),
            1.25f, edge, BevelStyle.FLAT,
            0x88FFFFFF, 0x44000000, hT > 0.25f ? 0xBBFFFFFF : 0
        );

        int ink = ColorUtil.lerp(0xFFEAF0F2, 0xFFFFFFFF, hT);
        int iconCol = ColorUtil.lerp(ColorUtil.lerp(0xFFD8E4E8, accentColor, 0.45f), accentColor, hT);
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
        float cy = r.y() + r.height() * 0.5f;
        float textW = ctx.textMeasurer().measureWidth(label, FontRole.UI_SEMIBOLD, fontSize);
        float iconReserve = icon != null ? iconSize + 9f : 0f;
        float startX = r.x() + (r.width() - Math.min(r.width() - 24f, iconReserve + textW)) * 0.5f;
        if (icon != null) {
            canvas.icon(icon, startX, cy - iconSize * 0.5f, iconSize, iconCol);
            startX += iconReserve;
        }
        canvas.text(label, startX, cy - lineH * 0.5f, r.right() - 12f - startX, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
    }

    private void renderCyberBlade(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT) {
        boolean isHero = !indexTag.isEmpty() && indexTag.equals("01");
        float active = isHero ? Math.max(0.55f, hT) : hT;

        if (active > 0.03f) {
            int bgTint = isHero
                ? ColorUtil.lerp(ColorUtil.setAlpha(accentColor, 0x2A), ColorUtil.setAlpha(accentColor, 0x4A), hT)
                : ColorUtil.setAlpha(accentColor, Math.round(active * 46));
            canvas.acrylic(r, -8f, ColorUtil.lerp(0xC8050E12, bgTint, 0.35f), 16f);
            canvas.surface(r, -8f, bgTint, ColorUtil.withAlpha(bgTint, 0.35f), 1.2f,
                ColorUtil.withAlpha(accentColor, 0.45f + active * 0.50f), BevelStyle.FLAT, 0, 0, 0);
        }

        // Signature vertical glowing energy blade on the left edge!
        float barH = r.height() * (0.45f + active * 0.40f);
        Rect blade = new Rect(r.x() + 2f, r.y() + (r.height() - barH) * 0.5f, isHero ? 4.5f : 3f, barH);
        int bladeCol = ColorUtil.withAlpha(accentColor, isHero ? 1f : (0.28f + hT * 0.72f));
        if (active > 0.25f) {
            canvas.shadow(blade, 0f, 8f, 1f, 0f, 0f, ColorUtil.withAlpha(accentColor, 0.65f * active), false, false);
        }
        canvas.surface(blade, 0f, bladeCol, bladeCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        float cx = r.x() + 18f;
        float cy = r.y() + r.height() * 0.5f;
        if (!indexTag.isEmpty()) {
            int tagCol = isHero ? accentColor : ColorUtil.lerp(0xFF6B8088, accentColor, hT);
            float th = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, 11.5f);
            canvas.text(indexTag, cx, cy - th * 0.5f, 26f, FontRole.UI_BOLD, 11.5f, tagCol, DrawCommand.TextAlign.LEFT, false);
            cx += 28f;
        }
        if (icon != null) {
            int icCol = isHero ? accentColor : ColorUtil.lerp(0xFFA3B8BE, accentColor, hT);
            canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, icCol);
            cx += iconSize + 12f;
        }

        int titleCol = isHero ? 0xFFFFFFFF : ColorUtil.lerp(0xFFD2DEE0, 0xFFFFFFFF, hT);
        float lh = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, fontSize);
        if (!subtitle.isEmpty()) {
            canvas.text(label, cx, cy - lh * 0.85f, r.right() - 28f - cx, FontRole.UI_BOLD, fontSize, titleCol, DrawCommand.TextAlign.LEFT, true);
            int subCol = isHero ? 0xFFD2FBEA : ColorUtil.lerp(0xFF8AA4AC, accentColor, hT * 0.85f);
            canvas.text(subtitle, cx, cy + 3f, r.right() - 28f - cx, FontRole.UI_SEMIBOLD, 10f, subCol, DrawCommand.TextAlign.LEFT, true);
        } else {
            canvas.text(label, cx, cy - lh * 0.5f, r.right() - 28f - cx, FontRole.UI_BOLD, fontSize, titleCol, DrawCommand.TextAlign.LEFT, true);
        }

        if (trailingIcon != null) {
            float nudge = hT * 5f;
            canvas.icon(trailingIcon, r.right() - 22f + nudge, cy - 7f, 14f, ColorUtil.withAlpha(accentColor, 0.35f + hT * 0.65f));
        }
    }

    private void renderRelicCard(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, float radius) {
        canvas.shadow(r, 0f, 8f, 0f, 0f, 4f, 0x80060402, false, true);
        int bg = ColorUtil.lerp(glassTint, 0xCC2A2016, hT);
        canvas.acrylic(r, radius, bg, 18f);
        int goldBorder = ColorUtil.lerp(borderColor, accentColor, hT);
        canvas.surface(
            r, radius,
            ColorUtil.withAlpha(0xFFFFE7B0, 0.04f + hT * 0.08f),
            ColorUtil.withAlpha(0xFF000000, 0.14f),
            1.25f, goldBorder, BevelStyle.FLAT,
            0xBBFFE6A8, 0x66000000, hT > 0.15f ? 0xCCFFE6A8 : 0
        );

        float cx = r.x() + 16f;
        float cy = r.y() + r.height() * 0.5f;
        if (icon != null) {
            int icCol = ColorUtil.lerp(borderColor, accentColor, 0.35f + hT * 0.65f);
            canvas.icon(icon, cx, cy - iconSize * 0.5f, iconSize, icCol);
            cx += iconSize + 12f;
        }
        int ink = ColorUtil.lerp(0xFFF3E9D2, 0xFFFFFFFF, hT);
        float lh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
        if (!subtitle.isEmpty()) {
            canvas.text(label, cx, cy - lh * 0.85f, r.right() - 16f - cx, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
            canvas.text(subtitle, cx, cy + 2f, r.right() - 16f - cx, FontRole.UI_REGULAR, 10.5f, 0xFFB8A37E, DrawCommand.TextAlign.LEFT, true);
        } else {
            canvas.text(label, cx, cy - lh * 0.5f, r.right() - 16f - cx, FontRole.UI_SEMIBOLD, fontSize, ink, DrawCommand.TextAlign.LEFT, true);
        }
    }

    private void renderIconOrb(SceneCanvas canvas, UiContext ctx, Rect r, float hT, float pT, float radius) {
        canvas.shadow(r, Math.max(0f, radius), 6f, 0f, 0f, 3f, 0x70000000, false, true);
        canvas.acrylic(r, radius, ColorUtil.lerp(glassTint, ColorUtil.setAlpha(accentColor, 0x55), hT * 0.45f), 16f);
        canvas.surface(
            r, radius,
            ColorUtil.withAlpha(0xFFFFFFFF, 0.05f + hT * 0.08f),
            0, 1.15f, ColorUtil.lerp(borderColor, accentColor, hT),
            BevelStyle.FLAT, 0, 0, 0
        );
        if (icon != null) {
            int icCol = ColorUtil.lerp(0xFFE0ECEF, accentColor, hT);
            float s = Math.min(iconSize, r.width() - 16f);
            canvas.icon(icon, r.x() + (r.width() - s) * 0.5f, r.y() + (r.height() - s) * 0.5f, s, icCol);
        }
    }

    private void renderHighContrast(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
        boolean accent = buttonStyle == Style.HERO_GEM;
        int fill = accent ? theme.primary() : (isHovered() ? theme.surfaceHover() : theme.surface());
        int ink = accent ? theme.primaryInk() : theme.ink();
        canvas.surface(r, 0f, fill, fill, 1.5f, isHovered() ? theme.focus() : theme.edge(), BevelStyle.FLAT, 0, 0, 0);
        if (buttonStyle == Style.ICON_ORB && icon != null) {
            float s = Math.min(iconSize, r.width() - 12f);
            canvas.icon(icon, r.x() + (r.width() - s) * 0.5f, r.y() + (r.height() - s) * 0.5f, s, ink);
        } else {
            float lh = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, fontSize);
            canvas.text(label, r.x() + 12f, r.y() + (r.height() - lh) * 0.5f, r.width() - 24f, FontRole.UI_BOLD, fontSize, ink, DrawCommand.TextAlign.CENTER, true);
        }
    }
}
