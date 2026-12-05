package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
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
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Architectural empty-state surface displaying an optically centered framed icon emblem,
 * crisp bold headline, multi-line wrapped muted description, and an optional action button.
 * Renders as a calm translucent 90-degree architectural card by default ({@link #framed(boolean)})
 * so empty views maintain clean figure-ground layering and edge alignment over blurred backdrops.
 */
public final class EmptyState extends UiNode<EmptyState> {
    private final IconFrame iconFrame;
    private final Label titleLabel;
    private final WrappedDescription descriptionNode;
    private @Nullable BevelButton actionButton;
    private @Nullable IconId actionIcon;
    private BevelButton.Role actionRole = BevelButton.Role.ACCENT;
    private boolean framed = true;

    public EmptyState(IconId icon, String title, @Nullable String description) {
        column();
        alignItems(FlexAlign.CENTER);
        justifyContent(Justify.CENTER);
        padding(28f, 36f, 28f, 40f);
        gap(14f);
        widthPercent(1f);

        this.iconFrame = new IconFrame(icon);
        this.titleLabel = new Label(title != null ? title : "")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(16.5f)
            .color(t -> t.isHighContrast() ? t.ink() : t.semantics().editorialInkActive())
            .align(DrawCommand.TextAlign.CENTER);
        this.descriptionNode = new WrappedDescription(description != null ? description : "", 13f);
        this.descriptionNode.widthPercent(1f).maxWidth(380f);
        this.descriptionNode.visible(description != null && !description.isBlank());

        Box textGroup = new Box()
            .column()
            .alignItems(FlexAlign.CENTER)
            .widthPercent(1f)
            .gap(6f)
            .children(titleLabel, descriptionNode);

        add(iconFrame);
        add(textGroup);
    }

    /**
     * Controls whether this empty state paints a calm translucent architectural card frame.
     * Disable when nested inside an already-bordered container such as a flyout or acrylic pane.
     */
    public EmptyState framed(boolean framed) {
        this.framed = framed;
        return this;
    }

    public EmptyState icon(IconId icon) {
        iconFrame.icon = icon;
        return this;
    }

    public EmptyState title(@Nullable String title) {
        titleLabel.text(title != null ? title : "");
        return this;
    }

    public EmptyState description(@Nullable String description) {
        String text = description != null ? description : "";
        descriptionNode.text(text);
        descriptionNode.visible(!text.isBlank());
        return this;
    }

    public EmptyState action(@Nullable String label, @Nullable Runnable onClick) {
        if (actionButton != null) {
            remove(actionButton);
            actionButton = null;
        }
        if (label != null && !label.isBlank()) {
            actionButton = new BevelButton(label)
                .role(actionRole)
                .leadingIcon(actionIcon)
                .iconSize(15f)
                .fontSize(13f)
                .height(36f)
                .minWidth(136f)
                .horizontalPadding(20f)
                .margin(0f, 4f, 0f, 0f)
                .onClick(onClick);
            add(actionButton);
        }
        return this;
    }

    public EmptyState actionIcon(@Nullable IconId icon) {
        this.actionIcon = icon;
        if (actionButton != null) {
            actionButton.leadingIcon(icon);
        }
        return this;
    }

    public EmptyState actionRole(BevelButton.Role role) {
        this.actionRole = role != null ? role : BevelButton.Role.ACCENT;
        if (actionButton != null) {
            actionButton.role(this.actionRole);
        }
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (!framed || bounds().isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        Rect r = bounds();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        canvas.shadow(
            r,
            radius,
            18f,
            0f,
            0f,
            5f,
            ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.16f : 0.34f),
            false,
            false
        );
        int fill = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.74f : 0.46f);
        canvas.surface(r, radius, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        if (r.width() > 2f && r.height() > 2f) {
            int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.64f : 0.16f);
            canvas.surface(
                new Rect(r.x(), r.y(), r.width(), 1f),
                0f,
                topSpecular,
                topSpecular,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
    }

    private static final class IconFrame extends UiNode<IconFrame> {
        private IconId icon;

        private IconFrame(IconId icon) {
            this.icon = icon;
            size(48f, 48f);
            shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            } else {
                int fill = ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.06f : 0.075f);
                canvas.surface(r, radius, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            if (icon != null) {
                float size = 22f;
                int iconColor = theme.isHighContrast()
                    ? theme.ink()
                    : ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.72f : 0.78f);
                canvas.icon(
                    icon,
                    r.x() + (r.width() - size) * 0.5f,
                    r.y() + (r.height() - size) * 0.5f,
                    size,
                    iconColor,
                    false
                );
            }
        }
    }

    private static final class WrappedDescription extends UiNode<WrappedDescription> {
        private String text;
        private final float fontSize;

        private WrappedDescription(String text, float fontSize) {
            this.text = text;
            this.fontSize = fontSize;
        }

        private void text(String text) {
            this.text = text;
            markLayoutDirty();
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
            float maxW = known.hasWidth()
                ? known.width()
                : (constraint.definiteWidth() ? Math.min(380f, Math.max(80f, constraint.availableWidth())) : 380f);
            List<String> lines = wrapLines(text, maxW, measurer, FontRole.UI_REGULAR, fontSize);
            float lineH = measurer.lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float naturalW = 0f;
            for (String line : lines) {
                naturalW = Math.max(naturalW, measurer.measureWidth(line, FontRole.UI_REGULAR, fontSize));
            }
            float w = known.hasWidth() ? known.width() : Math.min(maxW, Math.max(1f, (float) Math.ceil(naturalW)));
            float h = known.hasHeight() ? known.height() : Math.max(lineH, lines.size() * lineH);
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (text.isEmpty() || bounds().isEmpty()) {
                return;
            }
            List<String> lines = wrapLines(
                text,
                Math.max(40f, bounds().width()),
                ctx.textMeasurer(),
                FontRole.UI_REGULAR,
                fontSize
            );
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float y = bounds().y();
            int color = ctx.theme().muted();
            for (String line : lines) {
                canvas.text(
                    line,
                    bounds().x(),
                    y,
                    bounds().width(),
                    FontRole.UI_REGULAR,
                    fontSize,
                    color,
                    DrawCommand.TextAlign.CENTER,
                    false
                );
                y += lineH;
            }
        }

        private static List<String> wrapLines(
            String raw,
            float maxWidth,
            TextMeasurer measurer,
            FontRole role,
            float size
        ) {
            List<String> out = new ArrayList<>();
            if (raw.isEmpty()) {
                return out;
            }
            int len = raw.length();
            int start = 0;
            while (start <= len) {
                int nl = raw.indexOf('\n', start);
                String paragraph = nl < 0 ? raw.substring(start) : raw.substring(start, nl);
                wrapParagraph(paragraph.replace("\r", ""), maxWidth, measurer, role, size, out);
                if (nl < 0) {
                    break;
                }
                start = nl + 1;
            }
            return out;
        }

        private static void wrapParagraph(
            String paragraph,
            float maxWidth,
            TextMeasurer measurer,
            FontRole role,
            float size,
            List<String> out
        ) {
            if (paragraph.isEmpty()) {
                out.add("");
                return;
            }
            if (measurer.measureWidth(paragraph, role, size) <= maxWidth) {
                out.add(paragraph);
                return;
            }
            StringBuilder line = new StringBuilder();
            int i = 0;
            int n = paragraph.length();
            while (i < n) {
                int nextSpace = paragraph.indexOf(' ', i);
                String token = nextSpace < 0 ? paragraph.substring(i) : paragraph.substring(i, nextSpace + 1);
                String candidate = line + token;
                if (line.length() > 0 && measurer.measureWidth(candidate.stripTrailing(), role, size) > maxWidth) {
                    out.add(line.toString().stripTrailing());
                    line.setLength(0);
                    token = token.stripLeading();
                }
                if (measurer.measureWidth(token.stripTrailing(), role, size) > maxWidth) {
                    for (int c = 0; c < token.length(); c++) {
                        char ch = token.charAt(c);
                        if (line.length() > 0 && measurer.measureWidth(line.toString() + ch, role, size) > maxWidth) {
                            out.add(line.toString().stripTrailing());
                            line.setLength(0);
                        }
                        line.append(ch);
                    }
                } else {
                    line.append(token);
                }
                if (nextSpace < 0) {
                    break;
                }
                i = nextSpace + 1;
            }
            if (line.length() > 0) {
                out.add(line.toString().stripTrailing());
            }
        }
    }
}
