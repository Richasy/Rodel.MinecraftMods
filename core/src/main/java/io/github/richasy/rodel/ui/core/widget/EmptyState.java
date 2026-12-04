package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Centered clean empty-state placeholder displaying a framed icon, bold title,
 * muted description, and optional primary action button.
 */
public final class EmptyState extends UiNode<EmptyState> {
    private final IconFrame iconFrame;
    private final Label titleLabel;
    private final Label descriptionLabel;
    private @Nullable BevelButton actionButton;

    public EmptyState(IconId icon, String title, @Nullable String description) {
        column();
        alignItems(FlexAlign.CENTER);
        justifyContent(Justify.CENTER);
        padding(24f, 28f);
        gap(10f);
        widthPercent(1f);

        this.iconFrame = new IconFrame(icon);
        this.titleLabel = new Label(title != null ? title : "")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(16f)
            .align(DrawCommand.TextAlign.CENTER);
        this.descriptionLabel = new Label(description != null ? description : "")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(13f)
            .muted()
            .align(DrawCommand.TextAlign.CENTER);
        this.descriptionLabel.visible(description != null && !description.isBlank());

        add(iconFrame);
        add(titleLabel);
        add(descriptionLabel);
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
        descriptionLabel.text(text);
        descriptionLabel.visible(!text.isBlank());
        return this;
    }

    public EmptyState action(@Nullable String label, @Nullable Runnable onClick) {
        if (actionButton != null) {
            remove(actionButton);
            actionButton = null;
        }
        if (label != null && !label.isBlank()) {
            actionButton = new BevelButton(label)
                .accent()
                .height(36f)
                .horizontalPadding(18f)
                .margin(0f, 6f, 0f, 0f)
                .onClick(onClick);
            add(actionButton);
        }
        return this;
    }

    private static final class IconFrame extends UiNode<IconFrame> {
        private IconId icon;

        private IconFrame(IconId icon) {
            this.icon = icon;
            size(52f, 52f);
            shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            canvas.surface(
                bounds(),
                radius,
                theme.semantics().inputSurface(),
                theme.semantics().inputSurface(),
                1f,
                theme.isHighContrast() ? theme.edge() : theme.semantics().divider(),
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            if (icon != null) {
                float size = 26f;
                canvas.icon(
                    icon,
                    bounds().x() + (bounds().width() - size) * 0.5f,
                    bounds().y() + (bounds().height() - size) * 0.5f,
                    size,
                    theme.muted(),
                    false
                );
            }
        }
    }
}
