package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.OverlayEntry;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Composable anchored popover card rendered with crisp 1px {@code popoverBorder},
 * {@code popoverSurface} fill, grounded drop shadow, optional header, and body content.
 */
public final class Flyout extends UiNode<Flyout> {
    private @Nullable String title;
    private @Nullable String subtitle;
    private @Nullable IconId icon;
    private @Nullable UiNode<?> bodyNode;

    public Flyout() {
        column();
        minWidth(220f);
        padding(12f);
        gap(10f);
    }

    public Flyout title(@Nullable String title) {
        this.title = title;
        rebuild();
        return this;
    }

    public Flyout subtitle(@Nullable String subtitle) {
        this.subtitle = subtitle;
        rebuild();
        return this;
    }

    public Flyout icon(@Nullable IconId icon) {
        this.icon = icon;
        rebuild();
        return this;
    }

    public Flyout body(@Nullable UiNode<?> bodyNode) {
        this.bodyNode = bodyNode;
        rebuild();
        return this;
    }

    public OverlayEntry showAnchored(
        UiRoot root,
        String id,
        Rect anchor,
        boolean matchAnchorWidth,
        @Nullable Runnable onDismiss
    ) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(anchor, "anchor");
        return root.overlays().showPopup(id, this, anchor, matchAnchorWidth, true, onDismiss);
    }

    private void rebuild() {
        clearChildren();
        boolean hasHeader = (title != null && !title.isBlank()) || (subtitle != null && !subtitle.isBlank());
        if (hasHeader) {
            Box header = new Box().row().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(8f);
            if (icon != null) {
                header.add(new IconView(icon).iconSize(16f).shrink(0f).color(UiTheme::primary));
            }
            Box textCol = new Box().column().grow(1f).gap(2f);
            if (title != null && !title.isBlank()) {
                textCol.add(new Label(title).fontRole(FontRole.UI_SEMIBOLD).fontSize(13.5f));
            }
            if (subtitle != null && !subtitle.isBlank()) {
                textCol.add(new Label(subtitle).fontRole(FontRole.UI_REGULAR).fontSize(11.5f).muted());
            }
            header.add(textCol);
            add(header);
            if (bodyNode != null) {
                add(new FlyoutDivider());
            }
        }
        if (bodyNode != null) {
            add(bodyNode);
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        Rect r = bounds();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(r, 0f, sem.popoverSurface(), sem.popoverSurface(), 1.5f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        canvas.shadow(r, radius, 12f, 0f, 0f, 4f, theme.shadow(), false, false);
        if (theme.acrylicBlurRadius() > 0f) {
            int glassTint = ColorUtil.withAlpha(sem.popoverSurface(), theme.isLight() ? 0.88f : 0.82f);
            canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
            canvas.surface(r, radius, 0, 0, 1f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
        } else {
            canvas.surface(r, radius, sem.popoverSurface(), sem.popoverSurface(), 1f, sem.popoverBorder(), BevelStyle.FLAT, 0, 0, 0);
        }
        if (r.width() > 2f && r.height() > 2f) {
            int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.34f);
            canvas.surface(
                new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f),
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

    private static final class FlyoutDivider extends UiNode<FlyoutDivider> {
        private FlyoutDivider() {
            widthPercent(1f);
            height(1f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            int col = theme.isHighContrast() ? theme.edge() : theme.semantics().divider();
            canvas.surface(bounds(), 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
