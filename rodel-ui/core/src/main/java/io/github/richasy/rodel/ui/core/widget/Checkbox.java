package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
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
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Architectural 18x18 square checkbox supporting checked, unchecked, and indeterminate states
 * with optional right-aligned label and subtitle.
 */
public final class Checkbox extends UiNode<Checkbox> {
    private static final float BOX_SIZE = 18f;
    private static final float LABEL_GAP = 10f;

    private boolean checked;
    private boolean indeterminate;
    private boolean enabled = true;
    private String label = "";
    private @Nullable String subtitle;
    private @Nullable String tooltip;
    private float fontSize = 13.5f;
    private @Nullable Consumer<Boolean> onChange;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private final SpringMotion fillAnim;

    public Checkbox(boolean initial) {
        this.checked = initial;
        this.fillAnim = new SpringMotion(initial ? 1f : 0f, SpringSpec.SNAPPY);
    }

    public Checkbox(String label, boolean initial) {
        this(initial);
        this.label = label != null ? label : "";
    }

    public boolean isChecked() {
        return checked;
    }

    public Checkbox checked(boolean checked) {
        this.checked = checked;
        if (checked) {
            this.indeterminate = false;
        }
        float target = (this.checked || this.indeterminate) ? 1f : 0f;
        if (!isAttached()) {
            fillAnim.snap(target);
        } else {
            fillAnim.setTarget(target);
        }
        return this;
    }

    public boolean isIndeterminate() {
        return indeterminate;
    }

    public Checkbox indeterminate(boolean indeterminate) {
        this.indeterminate = indeterminate;
        float target = (this.checked || this.indeterminate) ? 1f : 0f;
        if (!isAttached()) {
            fillAnim.snap(target);
        } else {
            fillAnim.setTarget(target);
        }
        return this;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Checkbox enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public Checkbox label(@Nullable String label) {
        String next = label != null ? label : "";
        if (!next.equals(this.label)) {
            this.label = next;
            markLayoutDirty();
        }
        return this;
    }

    public Checkbox subtitle(@Nullable String subtitle) {
        this.subtitle = subtitle;
        markLayoutDirty();
        return this;
    }

    public Checkbox tooltip(@Nullable String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public Checkbox fontSize(float fontSize) {
        this.fontSize = Math.max(10f, fontSize);
        markLayoutDirty();
        return this;
    }

    public Checkbox onChange(@Nullable Consumer<Boolean> onChange) {
        this.onChange = onChange;
        return this;
    }

    public void toggle() {
        if (!enabled) {
            return;
        }
        if (indeterminate) {
            indeterminate = false;
            checked = true;
        } else {
            checked = !checked;
        }
        fillAnim.setTarget(checked ? 1f : 0f);
        if (onChange != null) {
            onChange.accept(checked);
        }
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
    public CursorShape preferredCursor() {
        return enabled ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        boolean hasLabel = !label.isEmpty();
        @Nullable String sub = this.subtitle;
        boolean hasSub = sub != null && !sub.isBlank();
        float labelW = hasLabel ? measurer.measureWidth(label, FontRole.UI_SEMIBOLD, fontSize) : 0f;
        float subW = (sub != null && !sub.isBlank()) ? measurer.measureWidth(sub, FontRole.UI_REGULAR, 11.5f) : 0f;
        float textW = Math.max(labelW, subW);
        float naturalW = BOX_SIZE + (textW > 0f ? LABEL_GAP + textW : 0f);
        float lineH = hasLabel ? measurer.lineHeight(FontRole.UI_SEMIBOLD, fontSize) : BOX_SIZE;
        float subH = hasSub ? measurer.lineHeight(FontRole.UI_REGULAR, 11.5f) + 2f : 0f;
        float naturalH = Math.max(24f, Math.max(BOX_SIZE, lineH + subH));

        float w = known.hasWidth() ? known.width() : naturalW;
        if (constraint.definiteWidth() && !known.hasWidth()) {
            w = Math.min(w, constraint.availableWidth());
        }
        float h = known.hasHeight() ? known.height() : naturalH;
        return new Size2f(Math.max(BOX_SIZE, w), Math.max(BOX_SIZE, h));
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        fillAnim.setTarget(checked || indeterminate ? 1f : 0f);
        boolean changed = hoverAnim.advance(deltaSeconds, instant);
        changed |= fillAnim.advance(deltaSeconds, instant);
        if (changed) {
            markVisualDirty();
        }
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        return enabled && button == 0;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (enabled && button == 0 && inside) {
            toggle();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (enabled && (keyCode == KeyCode.SPACE || keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER)) {
            toggle();
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        float hT = hoverAnim.value();
        float fT = fillAnim.value();
        boolean active = checked || indeterminate;
        @Nullable String sub = this.subtitle;
        boolean hasSub = sub != null && !sub.isBlank();

        float boxY = hasSub
            ? bounds().y() + 2f
            : bounds().y() + (bounds().height() - BOX_SIZE) * 0.5f;
        Rect boxRect = new Rect(bounds().x(), boxY, BOX_SIZE, BOX_SIZE);

        int fill;
        int border;
        int markColor;
        if (theme.isHighContrast()) {
            fill = active ? theme.selectionSurface() : (isHovered() ? theme.surfaceHover() : theme.surface());
            border = (isHovered() || isFocused()) ? theme.focus() : theme.edge();
            markColor = theme.selectionInk();
        } else if (!enabled) {
            fill = theme.surfaceDisabled();
            border = sem.inputBorder();
            markColor = theme.muted();
        } else {
            int offFill = ColorUtil.lerp(sem.inputSurface(), sem.inputSurfaceHover(), hT);
            int onFill = isPressed()
                ? theme.primaryPressed()
                : ColorUtil.lerp(theme.primary(), theme.primaryHover(), hT);
            fill = ColorUtil.lerp(offFill, onFill, fT);
            int offBorder = ColorUtil.lerp(sem.inputBorder(), theme.edge(), hT);
            border = ColorUtil.lerp(offBorder, theme.primaryBorder(), fT);
            markColor = ColorUtil.withAlpha(theme.primaryInk(), fT);
        }

        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        canvas.surface(boxRect, radius, fill, fill, active ? 1f : 1.5f, border, BevelStyle.FLAT, 0, 0, 0);

        if (active) {
            IconId mark = indeterminate ? IconId.SUBTRACT : IconId.CHECK;
            float iconSize = indeterminate ? 12f : 13f;
            canvas.icon(
                mark,
                boxRect.x() + (BOX_SIZE - iconSize) * 0.5f,
                boxRect.y() + (BOX_SIZE - iconSize) * 0.5f,
                iconSize,
                theme.isHighContrast() ? markColor : ColorUtil.withAlpha(theme.primaryInk(), Math.max(0.35f, fT)),
                true
            );
        }

        float textX = bounds().x() + BOX_SIZE + LABEL_GAP;
        float availW = Math.max(0f, bounds().right() - textX);
        if (!label.isEmpty() && availW > 4f) {
            int labelColor = !enabled ? theme.quiet() : theme.ink();
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            if (sub != null && !sub.isBlank()) {
                canvas.text(label, textX, bounds().y(), availW, FontRole.UI_SEMIBOLD, fontSize, labelColor, DrawCommand.TextAlign.LEFT, true);
                canvas.text(
                    sub,
                    textX,
                    bounds().y() + lineH + 2f,
                    availW,
                    FontRole.UI_REGULAR,
                    11.5f,
                    enabled ? theme.muted() : theme.quiet(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            } else {
                canvas.text(
                    label,
                    textX,
                    bounds().y() + (bounds().height() - lineH) * 0.5f,
                    availW,
                    FontRole.UI_SEMIBOLD,
                    fontSize,
                    labelColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 3f);
        }

        if ((isHovered() || (isFocused() && ctx.focusVisible())) && tooltip != null && !tooltip.isBlank()) {
            ctx.requestTooltip(new TooltipRequest(tooltip, bounds()));
        }
    }
}
