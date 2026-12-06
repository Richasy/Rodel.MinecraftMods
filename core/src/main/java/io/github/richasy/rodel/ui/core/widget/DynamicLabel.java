package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * High-frequency HUD text node whose content updates mark only visual dirty state without
 * invalidating Taffy layout, keeping per-tick coordinate, FPS, and timer updates zero-layout.
 */
public final class DynamicLabel extends UiNode<DynamicLabel> {
    private @Nullable Supplier<String> textSupplier;
    private String dynamicText = "";
    private @Nullable String sampleText;
    private FontRole fontRole = FontRole.UI_REGULAR;
    private float fontSize = 14f;
    private Function<UiTheme, Integer> colorResolver = UiTheme::ink;
    private @Nullable Supplier<Integer> dynamicColorSupplier;
    private DrawCommand.TextAlign align = DrawCommand.TextAlign.LEFT;
    private boolean ellipsis = true;
    private boolean textShadow;

    public DynamicLabel(Supplier<String> textSupplier) {
        this.textSupplier = Objects.requireNonNull(textSupplier, "textSupplier");
    }

    public DynamicLabel(String initialText) {
        this.dynamicText = initialText != null ? initialText : "";
        this.sampleText = this.dynamicText;
    }

    /**
     * Returns the text that will be rendered on the next paint pass.
     */
    public String currentText() {
        if (textSupplier != null) {
            String supplied = textSupplier.get();
            return supplied != null ? supplied : "";
        }
        return dynamicText;
    }

    /**
     * Updates the displayed string while marking only visual dirty state (never layout dirty).
     */
    public DynamicLabel setDynamicText(@Nullable String text) {
        String next = text != null ? text : "";
        boolean changed = this.textSupplier != null || !next.equals(this.dynamicText);
        this.textSupplier = null;
        this.dynamicText = next;
        if (changed) {
            markVisualDirty();
        }
        return this;
    }

    /**
     * Replaces the pull-based text supplier and marks only visual dirty state.
     */
    public DynamicLabel textSupplier(Supplier<String> supplier) {
        this.textSupplier = Objects.requireNonNull(supplier, "supplier");
        markVisualDirty();
        return this;
    }

    /**
     * Marks this label's owning root visually dirty after an external supplier's value changes.
     */
    public void invalidateVisual() {
        markVisualDirty();
    }

    /**
     * Configures a representative sample string used exclusively during initial Taffy intrinsic measurement.
     */
    public DynamicLabel sampleText(@Nullable String sampleText) {
        if (!Objects.equals(this.sampleText, sampleText)) {
            this.sampleText = sampleText;
            markLayoutDirty();
        }
        return this;
    }

    public @Nullable String sampleText() {
        return sampleText;
    }

    public FontRole fontRole() {
        return fontRole;
    }

    public DynamicLabel fontRole(FontRole role) {
        if (role != null && role != this.fontRole) {
            this.fontRole = role;
            markLayoutDirty();
        }
        return this;
    }

    public float fontSize() {
        return fontSize;
    }

    public DynamicLabel fontSize(float size) {
        if (Math.abs(size - this.fontSize) > 0.01f) {
            this.fontSize = size;
            markLayoutDirty();
        }
        return this;
    }

    public DynamicLabel color(Function<UiTheme, Integer> resolver) {
        this.colorResolver = resolver != null ? resolver : UiTheme::ink;
        this.dynamicColorSupplier = null;
        markVisualDirty();
        return this;
    }

    public DynamicLabel color(Supplier<Integer> supplier) {
        this.dynamicColorSupplier = Objects.requireNonNull(supplier, "supplier");
        markVisualDirty();
        return this;
    }

    public DynamicLabel muted() {
        return color(UiTheme::muted);
    }

    public DynamicLabel quiet() {
        return color(UiTheme::quiet);
    }

    public DrawCommand.TextAlign align() {
        return align;
    }

    public DynamicLabel align(DrawCommand.TextAlign align) {
        DrawCommand.TextAlign next = align != null ? align : DrawCommand.TextAlign.LEFT;
        if (this.align != next) {
            this.align = next;
            markVisualDirty();
        }
        return this;
    }

    public boolean isEllipsis() {
        return ellipsis;
    }

    public DynamicLabel ellipsis(boolean ellipsis) {
        if (this.ellipsis != ellipsis) {
            this.ellipsis = ellipsis;
            markVisualDirty();
        }
        return this;
    }

    public boolean hasTextShadow() {
        return textShadow;
    }

    public DynamicLabel textShadow(boolean enabled) {
        if (this.textShadow != enabled) {
            this.textShadow = enabled;
            markVisualDirty();
        }
        return this;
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
        String ref = sampleText != null ? sampleText : currentText();
        float measuredW = ref.isEmpty() ? 0f : (float) Math.ceil(measurer.measureWidth(ref, fontRole, fontSize)) + 2f;
        float measuredH = measurer.lineHeight(fontRole, fontSize);
        float w = knownDimensions.hasWidth() ? knownDimensions.width() : measuredW;
        if (constraint.definiteWidth() && !knownDimensions.hasWidth()) {
            w = Math.min(measuredW, constraint.availableWidth());
        }
        float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
        return new Size2f(Math.max(0f, w), Math.max(0f, h));
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        String text = currentText();
        if (text.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float lineH = ctx.textMeasurer().lineHeight(fontRole, fontSize);
        float y = bounds().y() + (bounds().height() - lineH) * 0.5f;
        if (textShadow) {
            int shadowColor = theme.hud().textShadow();
            if ((shadowColor >>> 24) > 0) {
                canvas.text(
                    text,
                    bounds().x() + 1f,
                    y + 1f,
                    bounds().width(),
                    fontRole,
                    fontSize,
                    shadowColor,
                    align,
                    ellipsis
                );
            }
        }
        int resolvedColor;
        if (dynamicColorSupplier != null) {
            Integer supplied = dynamicColorSupplier.get();
            resolvedColor = supplied != null ? supplied : colorResolver.apply(theme);
        } else {
            resolvedColor = colorResolver.apply(theme);
        }
        canvas.text(
            text,
            bounds().x(),
            y,
            bounds().width(),
            fontRole,
            fontSize,
            resolvedColor,
            align,
            ellipsis
        );
    }
}
