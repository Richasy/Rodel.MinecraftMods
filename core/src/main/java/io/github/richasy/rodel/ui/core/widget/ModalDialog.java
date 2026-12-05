package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Composable architectural desktop modal dialog hosting a header (optional icon, title, subtitle),
 * arbitrary body content, and equal-width primary/secondary/critical footer actions.
 *
 * <p>Per design policy, dialogs omit any top-right close ({@code x}) button by default and rely on
 * explicit footer Cancel/Close actions instead.
 */
public final class ModalDialog extends UiNode<ModalDialog> {
    private String title;
    private @Nullable String subtitle;
    private @Nullable IconId icon;
    private boolean showCloseButton = false;
    private @Nullable UiNode<?> bodyNode;

    private final List<ActionSpec> footerActions = new ArrayList<>();
    private @Nullable UiRoot mountedRoot;
    private @Nullable String mountedId;

    private record ActionSpec(String label, BevelButton.Role role, @Nullable Runnable onClick, boolean dismissOnClick) {}

    public ModalDialog(String title) {
        this.title = title != null ? title : "";
        column();
        minWidth(380f);
        maxWidth(560f);
        rebuild();
    }

    public ModalDialog title(@Nullable String title) {
        this.title = title != null ? title : "";
        rebuild();
        return this;
    }

    public ModalDialog subtitle(@Nullable String subtitle) {
        this.subtitle = subtitle;
        rebuild();
        return this;
    }

    public ModalDialog icon(@Nullable IconId icon) {
        this.icon = icon;
        rebuild();
        return this;
    }

    public ModalDialog closeButton(boolean showCloseButton) {
        this.showCloseButton = showCloseButton;
        rebuild();
        return this;
    }

    public ModalDialog body(@Nullable UiNode<?> bodyNode) {
        this.bodyNode = bodyNode;
        rebuild();
        return this;
    }

    public ModalDialog primaryAction(String label, @Nullable Runnable onClick) {
        return primaryAction(label, onClick, true);
    }

    public ModalDialog primaryAction(String label, @Nullable Runnable onClick, boolean dismissOnClick) {
        footerActions.add(new ActionSpec(label, BevelButton.Role.ACCENT, onClick, dismissOnClick));
        rebuild();
        return this;
    }

    public ModalDialog criticalAction(String label, @Nullable Runnable onClick) {
        return criticalAction(label, onClick, true);
    }

    public ModalDialog criticalAction(String label, @Nullable Runnable onClick, boolean dismissOnClick) {
        footerActions.add(new ActionSpec(label, BevelButton.Role.CRITICAL, onClick, dismissOnClick));
        rebuild();
        return this;
    }

    public ModalDialog secondaryAction(String label, @Nullable Runnable onClick) {
        return secondaryAction(label, onClick, true);
    }

    public ModalDialog secondaryAction(String label, @Nullable Runnable onClick, boolean dismissOnClick) {
        footerActions.add(new ActionSpec(label, BevelButton.Role.STANDARD, onClick, dismissOnClick));
        rebuild();
        return this;
    }

    public void dismiss() {
        if (mountedRoot != null && mountedId != null) {
            mountedRoot.overlays().dismiss(mountedId);
        }
    }

    public OverlayEntry openOn(UiRoot root, String id, boolean lightDismiss, @Nullable Runnable onDismiss) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(id, "id");
        this.mountedRoot = root;
        this.mountedId = id;
        return root.overlays().showModal(id, this, lightDismiss, () -> {
            this.mountedRoot = null;
            this.mountedId = null;
            if (onDismiss != null) {
                onDismiss.run();
            }
        });
    }

    private void rebuild() {
        clearChildren();

        Box header = new Box()
            .row()
            .widthPercent(1f)
            .padding(18f, 14f, 14f, 14f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN);

        Box headerLeft = new Box().row().grow(1f).alignItems(FlexAlign.CENTER).gap(10f);
        if (icon != null) {
            headerLeft.add(new IconView(icon).iconSize(20f).shrink(0f).color(UiTheme::primary));
        }
        Box headerText = new Box().column().grow(1f).gap(2f);
        headerText.add(new Label(title).fontRole(FontRole.UI_BOLD).fontSize(16f));
        if (subtitle != null && !subtitle.isBlank()) {
            headerText.add(new Label(subtitle).fontRole(FontRole.UI_REGULAR).fontSize(12.5f).muted());
        }
        headerLeft.add(headerText);
        header.add(headerLeft);

        if (showCloseButton) {
            header.add(
                new BevelButton("Close")
                    .id("modal-close")
                    .subtle()
                    .leadingIcon(IconId.CLOSE)
                    .iconOnly(true)
                    .iconSize(15f)
                    .tooltip("Close")
                    .size(30f, 30f)
                    .shrink(0f)
                    .onClick(this::dismiss)
            );
        }
        add(header);
        add(new ModalDivider());

        if (bodyNode != null) {
            Box bodyWrapper = new Box()
                .column()
                .widthPercent(1f)
                .padding(18f, 16f, 18f, 16f)
                .children(bodyNode);
            add(bodyWrapper);
        }

        if (!footerActions.isEmpty()) {
            add(new ModalDivider());
            // Enforce uniform desktop dialog convention: primary/critical actions always lead on
            // the left while secondary/cancel actions always anchor on the right.
            List<ActionSpec> orderedActions = new ArrayList<>(footerActions.size());
            for (ActionSpec spec : footerActions) {
                if (spec.role() == BevelButton.Role.ACCENT || spec.role() == BevelButton.Role.CRITICAL) {
                    orderedActions.add(spec);
                }
            }
            for (ActionSpec spec : footerActions) {
                if (spec.role() != BevelButton.Role.ACCENT && spec.role() != BevelButton.Role.CRITICAL) {
                    orderedActions.add(spec);
                }
            }

            Box footer = new Box()
                .row()
                .widthPercent(1f)
                .padding(18f, 14f, 18f, 14f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER);
            if (orderedActions.size() == 1) {
                // WinUI ContentDialog convention: a lone footer button occupies the right half column.
                footer.add(new Box().grow(1f).minWidth(0f));
            }
            for (ActionSpec spec : orderedActions) {
                BevelButton btn = new BevelButton(spec.label())
                    .role(spec.role())
                    .grow(1f)
                    .minWidth(0f)
                    .height(36f)
                    .fontSize(13.5f)
                    .horizontalPadding(14f)
                    .onClick(() -> {
                        if (spec.onClick() != null) {
                            spec.onClick().run();
                        }
                        if (spec.dismissOnClick()) {
                            dismiss();
                        }
                    });
                footer.add(btn);
            }
            add(footer);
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
        canvas.shadow(r, radius, 18f, 0f, 0f, 8f, theme.shadow(), false, false);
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

    private static final class ModalDivider extends UiNode<ModalDivider> {
        private ModalDivider() {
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
