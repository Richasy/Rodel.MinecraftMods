package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Full-width architectural status banner with a 3px left semantic accent bar, leading icon,
 * title and body copy, optional action button, and optional dismiss control.
 */
public final class InfoBar extends UiNode<InfoBar> {
    public enum Tone {
        INFO,
        SUCCESS,
        WARNING,
        CRITICAL
    }

    private Tone tone;
    private String title;
    private String message;
    private boolean closable = true;
    private @Nullable Runnable onClose;
    private @Nullable String actionLabel;
    private @Nullable Runnable onAction;

    private final IconView leadingIcon;
    private final Label titleLabel;
    private final Label messageLabel;
    private final Box textColumn;
    private @Nullable BevelButton actionButton;
    private @Nullable BevelButton closeButton;

    public InfoBar(Tone tone, String title, @Nullable String message) {
        this.tone = tone != null ? tone : Tone.INFO;
        this.title = title != null ? title : "";
        this.message = message != null ? message : "";

        row();
        widthPercent(1f);
        shrink(0f);
        alignItems(FlexAlign.CENTER);
        padding(15f, 10f, 12f, 10f);
        gap(12f);

        this.leadingIcon = new IconView(iconForTone(this.tone))
            .iconSize(18f)
            .shrink(0f)
            .color(this::resolveAccent);
        this.titleLabel = new Label(this.title)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .widthPercent(1f);
        this.messageLabel = new Label(this.message)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .widthPercent(1f)
            .muted();
        this.messageLabel.visible(!this.message.isEmpty());
        this.textColumn = new Box().column().grow(1f).minWidth(0f).gap(2f).children(titleLabel, messageLabel);

        rebuildStructure();
    }

    public Tone tone() {
        return tone;
    }

    public InfoBar tone(@Nullable Tone tone) {
        this.tone = tone != null ? tone : Tone.INFO;
        leadingIcon.icon(iconForTone(this.tone));
        return this;
    }

    public InfoBar title(@Nullable String title) {
        this.title = title != null ? title : "";
        titleLabel.text(this.title);
        return this;
    }

    public InfoBar message(@Nullable String message) {
        this.message = message != null ? message : "";
        messageLabel.text(this.message);
        messageLabel.visible(!this.message.isEmpty());
        return this;
    }

    public InfoBar action(@Nullable String label, @Nullable Runnable onClick) {
        this.actionLabel = label;
        this.onAction = onClick;
        rebuildStructure();
        return this;
    }

    public InfoBar closable(boolean closable) {
        if (this.closable != closable) {
            this.closable = closable;
            rebuildStructure();
        }
        return this;
    }

    public InfoBar onClose(@Nullable Runnable onClose) {
        this.onClose = onClose;
        return this;
    }

    private void rebuildStructure() {
        clearChildren();
        add(leadingIcon);
        add(textColumn);
        if (actionLabel != null && !actionLabel.isBlank()) {
            actionButton = new BevelButton(actionLabel)
                .fontSize(12.5f)
                .horizontalPadding(12f)
                .height(30f)
                .shrink(0f)
                .onClick(() -> {
                    if (onAction != null) {
                        onAction.run();
                    }
                });
            add(actionButton);
        } else {
            actionButton = null;
        }
        if (closable) {
            closeButton = new BevelButton("Dismiss")
                .subtle()
                .leadingIcon(IconId.CLOSE)
                .iconOnly(true)
                .iconSize(14f)
                .tooltip("Dismiss")
                .size(28f, 28f)
                .shrink(0f)
                .onClick(() -> {
                    visible(false);
                    if (onClose != null) {
                        onClose.run();
                    }
                });
            add(closeButton);
        } else {
            closeButton = null;
        }
    }

    private static IconId iconForTone(Tone tone) {
        return switch (tone) {
            case INFO -> IconId.INFO;
            case SUCCESS -> IconId.SUCCESS;
            case WARNING -> IconId.WARNING;
            case CRITICAL -> IconId.ERROR;
        };
    }

    private int resolveAccent(UiTheme theme) {
        SemanticPalette sem = theme.semantics();
        return switch (tone) {
            case INFO -> sem.info();
            case SUCCESS -> sem.success();
            case WARNING -> sem.warning();
            case CRITICAL -> sem.critical();
        };
    }

    private int resolveSurfaceTint(UiTheme theme) {
        SemanticPalette sem = theme.semantics();
        return switch (tone) {
            case INFO -> sem.infoSurface();
            case SUCCESS -> sem.successSurface();
            case WARNING -> sem.warningSurface();
            case CRITICAL -> ColorUtil.withAlpha(sem.critical(), 0.16f);
        };
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        int accent = resolveAccent(theme);
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

        if (theme.isHighContrast()) {
            canvas.surface(bounds(), 0f, theme.surface(), theme.surface(), 1.5f, accent, BevelStyle.FLAT, 0, 0, 0);
        } else {
            int base = ColorUtil.withAlpha(theme.surface(), 0.86f);
            canvas.surface(bounds(), radius, base, base, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            int tint = resolveSurfaceTint(theme);
            int border = ColorUtil.withAlpha(accent, 0.45f);
            canvas.surface(bounds(), radius, tint, tint, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }

        // Crisp 3px left semantic accent rail.
        Rect rail = new Rect(bounds().x(), bounds().y(), 3f, bounds().height());
        canvas.surface(rail, 0f, accent, accent, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }
}
