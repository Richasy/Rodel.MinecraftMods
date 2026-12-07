package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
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
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Function;

/**
 * Reusable Rodel architectural container slot well rendering deeply carved recessed sockets,
 * heroic output pedestals, hover frames, quick-craft drag-split highlights, active hotbar crown
 * accents, lock state overlays, optional empty placeholder icons, and micro corner badges.
 *
 * <p>Resolves 100% of colors from {@link UiTheme} tokens across Dark, Light, and High-Contrast
 * modes with zero hardcoded literal hex colors.
 */
public final class SlotWellNode extends UiNode<SlotWellNode> {
    public enum Variant {
        STANDARD,
        OUTPUT_STANDARD,
        OUTPUT_LARGE,
        HOTBAR,
        ARMOR,
        AUXILIARY
    }

    private int slotIndex;
    private Variant variant = Variant.STANDARD;
    private boolean slotActive = true;
    private boolean highlightable = true;
    private boolean hasItem;
    private boolean slotHovered;
    private boolean quickCraftTarget;
    private boolean locked;
    private boolean selectedHotbar;
    private boolean calloutTickRight;
    private String microBadge = "";
    private @Nullable IconId emptyPlaceholderIcon;
    private @Nullable Function<UiTheme, Integer> accentResolver;

    public SlotWellNode(int slotIndex) {
        this.slotIndex = slotIndex;
    }

    public int slotIndex() {
        return slotIndex;
    }

    public SlotWellNode slotIndex(int slotIndex) {
        if (this.slotIndex != slotIndex) {
            this.slotIndex = slotIndex;
            markVisualDirty();
        }
        return this;
    }

    public Variant variant() {
        return variant;
    }

    public SlotWellNode variant(Variant variant) {
        Variant resolved = variant != null ? variant : Variant.STANDARD;
        if (this.variant != resolved) {
            this.variant = resolved;
            markLayoutDirty();
        }
        return this;
    }

    public boolean isSlotActive() {
        return slotActive;
    }

    public SlotWellNode slotActive(boolean active) {
        if (this.slotActive != active) {
            this.slotActive = active;
            markVisualDirty();
        }
        return this;
    }

    public boolean isHighlightable() {
        return highlightable;
    }

    public SlotWellNode highlightable(boolean highlightable) {
        if (this.highlightable != highlightable) {
            this.highlightable = highlightable;
            markVisualDirty();
        }
        return this;
    }

    public boolean hasItem() {
        return hasItem;
    }

    public SlotWellNode hasItem(boolean hasItem) {
        if (this.hasItem != hasItem) {
            this.hasItem = hasItem;
            markVisualDirty();
        }
        return this;
    }

    public boolean isSlotHovered() {
        return slotHovered;
    }

    public SlotWellNode slotHovered(boolean hovered) {
        if (this.slotHovered != hovered) {
            this.slotHovered = hovered;
            markVisualDirty();
        }
        return this;
    }

    public boolean isQuickCraftTarget() {
        return quickCraftTarget;
    }

    public SlotWellNode quickCraftTarget(boolean quickCraftTarget) {
        if (this.quickCraftTarget != quickCraftTarget) {
            this.quickCraftTarget = quickCraftTarget;
            markVisualDirty();
        }
        return this;
    }

    public boolean isLocked() {
        return locked;
    }

    public SlotWellNode locked(boolean locked) {
        if (this.locked != locked) {
            this.locked = locked;
            markVisualDirty();
        }
        return this;
    }

    public boolean isSelectedHotbar() {
        return selectedHotbar;
    }

    public SlotWellNode selectedHotbar(boolean selectedHotbar) {
        if (this.selectedHotbar != selectedHotbar) {
            this.selectedHotbar = selectedHotbar;
            markVisualDirty();
        }
        return this;
    }

    public boolean calloutTickRight() {
        return calloutTickRight;
    }

    public SlotWellNode calloutTickRight(boolean calloutTickRight) {
        if (this.calloutTickRight != calloutTickRight) {
            this.calloutTickRight = calloutTickRight;
            markVisualDirty();
        }
        return this;
    }

    public String microBadge() {
        return microBadge;
    }

    public SlotWellNode microBadge(@Nullable String microBadge) {
        String safe = microBadge != null ? microBadge : "";
        if (!Objects.equals(this.microBadge, safe)) {
            this.microBadge = safe;
            markVisualDirty();
        }
        return this;
    }

    public @Nullable IconId emptyPlaceholderIcon() {
        return emptyPlaceholderIcon;
    }

    public SlotWellNode emptyPlaceholderIcon(@Nullable IconId emptyPlaceholderIcon) {
        if (this.emptyPlaceholderIcon != emptyPlaceholderIcon) {
            this.emptyPlaceholderIcon = emptyPlaceholderIcon;
            markVisualDirty();
        }
        return this;
    }

    public SlotWellNode accentColor(@Nullable Function<UiTheme, Integer> accentResolver) {
        this.accentResolver = accentResolver;
        markVisualDirty();
        return this;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float fallback = switch (variant) {
            case OUTPUT_LARGE -> 58f;
            case OUTPUT_STANDARD -> 48f;
            case STANDARD, HOTBAR, ARMOR, AUXILIARY -> 44f;
        };
        float w = known.hasWidth() ? known.width() : fallback;
        float h = known.hasHeight() ? known.height() : fallback;
        return new Size2f(w, h);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (!slotActive || r.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        UiRoot root = root();
        boolean reducedMotion = theme.isHighContrast() || (root != null && root.motion().isReducedMotion());
        boolean hovered = slotHovered || isHovered();
        int accent = accentResolver != null
            ? accentResolver.apply(theme)
            : (theme.isLight() ? theme.primary() : theme.editorialCta().fillTop());

        if (variant == Variant.OUTPUT_LARGE || variant == Variant.OUTPUT_STANDARD) {
            paintOutputPedestal(canvas, ctx, theme, r, accent, hovered, reducedMotion);
            return;
        }

        if (calloutTickRight) {
            float tickW = Math.max(4f, r.width() * 0.18f);
            float midY = Math.round(r.y() + r.height() * 0.5f);
            int tickColor = hasItem
                ? ColorUtil.withAlpha(accent, 0.55f)
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.58f : 0.44f);
            emitFlat(canvas, new Rect(r.right() + 2f, midY, tickW, 1f), theme.cornerRadius(), tickColor);
        }

        paintCarvedSlotCavity(canvas, theme, r, locked);

        if (locked) {
            int lockWash = theme.isHighContrast()
                ? ColorUtil.withAlpha(theme.edge(), 0.22f)
                : ColorUtil.withAlpha(theme.semantics().warning(), theme.isLight() ? 0.11f : 0.14f);
            emitFlat(canvas, insetRect(r, 1.5f), theme.cornerRadius(), lockWash);
            int lockColor = theme.isHighContrast()
                ? theme.focus()
                : ColorUtil.withAlpha(theme.semantics().warning(), theme.isLight() ? 0.88f : 0.90f);
            if (!hasItem) {
                float lockSz = Math.min(r.width(), r.height()) * 0.36f;
                canvas.icon(
                    IconId.LOCK,
                    r.x() + (r.width() - lockSz) * 0.5f,
                    r.y() + (r.height() - lockSz) * 0.5f,
                    lockSz,
                    lockColor,
                    false
                );
            } else {
                float pipSz = Math.max(9f, Math.min(12f, r.width() * 0.25f));
                canvas.icon(IconId.LOCK, r.right() - pipSz - 2.5f, r.y() + 2.5f, pipSz, lockColor, false);
            }
        } else if (!hasItem && emptyPlaceholderIcon != null) {
            float iconSz = Math.min(r.width(), r.height()) * 0.42f;
            int iconColor = theme.isHighContrast()
                ? theme.ink()
                : ColorUtil.withAlpha(theme.muted(), theme.isLight() ? 0.50f : 0.46f);
            canvas.icon(
                emptyPlaceholderIcon,
                r.x() + (r.width() - iconSz) * 0.5f,
                r.y() + (r.height() - iconSz) * 0.5f,
                iconSz,
                iconColor,
                false
            );
        }

        if (selectedHotbar) {
            int activeAccent = theme.isHighContrast() ? theme.focus() : accent;
            int wash = ColorUtil.withAlpha(activeAccent, theme.isLight() ? 0.08f : 0.10f);
            emitFlat(canvas, insetRect(r, 1f), theme.cornerRadius(), wash);
            // Top accent crown bar keeps the bottom well clear for durability bars.
            emitFlat(
                canvas,
                new Rect(r.x() + 1f, r.y() + 1f, Math.max(4f, r.width() - 2f), 2.5f),
                theme.cornerRadius(),
                activeAccent
            );
        }

        if (!microBadge.isEmpty()) {
            int badgeColor = theme.isHighContrast()
                ? theme.ink()
                : ColorUtil.withAlpha(theme.muted(), selectedHotbar ? 0.92f : 0.62f);
            float topOffset = selectedHotbar ? 4.0f : 2.0f;
            canvas.text(
                microBadge,
                r.x() + 3.0f,
                r.y() + topOffset,
                Math.max(12f, r.width() - 6f),
                FontRole.UI_SEMIBOLD,
                8.5f,
                badgeColor,
                DrawCommand.TextAlign.LEFT,
                false
            );
        }

        if (highlightable && !theme.isHighContrast() && !reducedMotion && isWithinRevealRange(ctx, 68f)) {
            emitSlotReveal(canvas, ctx, theme, r, accent, hovered);
        }

        if (quickCraftTarget) {
            paintQuickCraftHighlight(canvas, theme, r);
        }

        if (hovered && highlightable) {
            paintSlotHoverFrame(canvas, theme, r, accent);
        }
    }

    private void paintOutputPedestal(
        SceneCanvas canvas,
        UiContext ctx,
        UiTheme theme,
        Rect pedestalRect,
        int accent,
        boolean hovered,
        boolean reducedMotion
    ) {
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            int border = (hasItem || hovered) ? theme.focus() : theme.edge();
            canvas.surface(pedestalRect, radius, theme.hud().slotFill(), theme.hud().slotFill(), 2.0f, border, BevelStyle.FLAT, 0, 0, 0);
            return;
        }

        paintCarvedSlotCavity(canvas, theme, pedestalRect, false);
        float inset = variant == Variant.OUTPUT_LARGE ? 6f : 4f;
        Rect innerSocket = insetRect(pedestalRect, inset);
        paintCarvedSlotCavity(canvas, theme, innerSocket, false);

        if (hasItem) {
            EditorialCtaPalette cta = theme.editorialCta();
            int rimTop = ColorUtil.lerp(accent, theme.bevelHighlight(), theme.isLight() ? 0.14f : 0.24f);
            int rimBot = ColorUtil.lerp(accent, theme.ink(), theme.isLight() ? 0.28f : 0.16f);
            canvas.shadow(
                pedestalRect.outset(1.0f),
                radius,
                8f,
                0f,
                0f,
                2f,
                ColorUtil.withAlpha(accent, theme.isLight() ? 0.22f : 0.28f),
                false,
                true
            );
            canvas.surface(pedestalRect, radius, 0, 0, 2.0f, rimTop, BevelStyle.FLAT, 0, 0, 0);
            emitFlat(
                canvas,
                new Rect(pedestalRect.x() + 2f, pedestalRect.bottom() - 2f, Math.max(0f, pedestalRect.width() - 4f), 2f),
                radius,
                rimBot
            );
            if (hovered && highlightable) {
                // Illuminate innerSocket cleanly instead of stacking a second opaque hover wall.
                int innerWash = ColorUtil.withAlpha(accent, theme.isLight() ? 0.14f : 0.18f);
                int innerRim = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.72f : 0.88f);
                canvas.surface(innerSocket, radius, innerWash, innerWash, 1.0f, innerRim, BevelStyle.FLAT, 0, 0, 0);
            }
        } else {
            if (emptyPlaceholderIcon != null) {
                float iconSz = Math.min(innerSocket.width(), innerSocket.height()) * 0.44f;
                int iconColor = ColorUtil.withAlpha(theme.muted(), theme.isLight() ? 0.48f : 0.44f);
                canvas.icon(
                    emptyPlaceholderIcon,
                    innerSocket.x() + (innerSocket.width() - iconSz) * 0.5f,
                    innerSocket.y() + (innerSocket.height() - iconSz) * 0.5f,
                    iconSz,
                    iconColor,
                    false
                );
            }
            if (hovered && highlightable) {
                paintSlotHoverFrame(canvas, theme, pedestalRect, accent);
            }
        }

        if (!microBadge.isEmpty()) {
            canvas.text(
                microBadge,
                pedestalRect.x() + 4.0f,
                pedestalRect.y() + 2.5f,
                Math.max(12f, pedestalRect.width() - 8f),
                FontRole.UI_SEMIBOLD,
                8.5f,
                ColorUtil.withAlpha(theme.muted(), 0.72f),
                DrawCommand.TextAlign.LEFT,
                false
            );
        }

        if (highlightable && !reducedMotion && isWithinRevealRange(ctx, 72f)) {
            emitSlotReveal(canvas, ctx, theme, pedestalRect, accent, hovered);
        }

        if (quickCraftTarget) {
            paintQuickCraftHighlight(canvas, theme, pedestalRect);
        }
    }

    private static void paintCarvedSlotCavity(SceneCanvas canvas, UiTheme theme, Rect wellRect, boolean muted) {
        if (wellRect.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        HudPalette hud = theme.hud();

        if (theme.isHighContrast()) {
            canvas.surface(wellRect, radius, hud.slotFill(), hud.slotFill(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }

        int inkContour = theme.isLight()
            ? ColorUtil.withAlpha(theme.ink(), 0.20f)
            : ColorUtil.withAlpha(theme.shadow(), 0.72f);

        int fillTop;
        int fillBot;
        if (theme.isLight()) {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), muted ? 0.05f : 0.11f), 0.84f);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), muted ? 0.02f : 0.06f), 0.76f);
        } else {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), inkContour, muted ? 0.16f : 0.34f), 0.82f);
            fillBot = ColorUtil.withAlpha(hud.slotFill(), 0.72f);
        }
        canvas.surface(wellRect, radius, fillTop, fillBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        int insetShadow = theme.isLight()
            ? ColorUtil.withAlpha(theme.ink(), 0.25f)
            : ColorUtil.withAlpha(theme.shadow(), 0.76f);
        int insetRim = theme.isLight()
            ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.92f)
            : ColorUtil.withAlpha(theme.bevelHighlight(), 0.14f);

        // Top and left carved inset shadow walls.
        emitFlat(canvas, new Rect(wellRect.x(), wellRect.y(), wellRect.width(), 1.5f), radius, insetShadow);
        emitFlat(canvas, new Rect(wellRect.x(), wellRect.y(), 1.5f, wellRect.height()), radius, insetShadow);
        // Bottom and right subtle catchlight ledge.
        emitFlat(canvas, new Rect(wellRect.x() + 1f, wellRect.bottom() - 1f, Math.max(0f, wellRect.width() - 1f), 1f), radius, insetRim);
        emitFlat(canvas, new Rect(wellRect.right() - 1f, wellRect.y() + 1f, 1f, Math.max(0f, wellRect.height() - 1f)), radius, insetRim);
        // Crisp 1px architectural perimeter hairline.
        int outerBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.56f : 0.44f);
        canvas.surface(wellRect, radius, 0, 0, 1.0f, outerBorder, BevelStyle.FLAT, 0, 0, 0);
    }

    private void emitSlotReveal(
        SceneCanvas canvas,
        UiContext ctx,
        UiTheme theme,
        Rect rect,
        int accent,
        boolean hovered
    ) {
        int borderColor = ColorUtil.withAlpha(accent, theme.isLight() ? 0.56f : 0.74f);
        int fillColor = ColorUtil.withAlpha(accent, hovered ? (theme.isLight() ? 0.08f : 0.12f) : 0f);
        canvas.reveal(
            rect,
            theme.cornerRadius(),
            toLocalPointerX(ctx),
            toLocalPointerY(ctx),
            68f,
            56f,
            1.25f,
            borderColor,
            fillColor,
            0f
        );
    }

    private static void paintSlotHoverFrame(SceneCanvas canvas, UiTheme theme, Rect rect, int accent) {
        float radius = theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(
                rect,
                radius,
                ColorUtil.withAlpha(theme.focus(), 0.18f),
                ColorUtil.withAlpha(theme.focus(), 0.18f),
                2.0f,
                theme.focus(),
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            return;
        }
        EditorialCtaPalette cta = theme.editorialCta();
        int wash = ColorUtil.withAlpha(accent, theme.isLight() ? 0.13f : 0.15f);
        canvas.surface(rect, radius, wash, wash, 1.5f, accent, BevelStyle.FLAT, 0, 0, 0);
        int glint = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.72f : 0.92f);
        emitFlat(canvas, new Rect(rect.x() + 1.5f, rect.y() + 1.5f, 7f, 1.25f), radius, glint);
        emitFlat(canvas, new Rect(rect.x() + 1.5f, rect.y() + 1.5f, 1.25f, 7f), radius, glint);
    }

    private static void paintQuickCraftHighlight(SceneCanvas canvas, UiTheme theme, Rect rect) {
        float radius = theme.cornerRadius();
        int wash = ColorUtil.withAlpha(theme.primary(), theme.isHighContrast() ? 0.34f : 0.24f);
        int border = theme.isHighContrast() ? theme.focus() : theme.primary();
        canvas.surface(rect, radius, wash, wash, 1.5f, border, BevelStyle.FLAT, 0, 0, 0);
    }

    private static Rect insetRect(Rect r, float inset) {
        return new Rect(
            r.x() + inset,
            r.y() + inset,
            Math.max(0f, r.width() - inset * 2f),
            Math.max(0f, r.height() - inset * 2f)
        );
    }

    private static void emitFlat(SceneCanvas canvas, Rect rect, float radius, int color) {
        if (!rect.isEmpty() && ((color >>> 24) & 0xFF) > 0) {
            canvas.surface(rect, radius, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
