package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Desktop-standard horizontal setting row pairing a title, optional description, optional
 * leading icon, optional semantic {@link Badge}, and a right-aligned control slot.
 * Supports subtle row hover wash and search-highlight visual emphasis.
 */
public final class SettingRow extends UiNode<SettingRow> {
    private String title;
    private @Nullable String description;
    private @Nullable IconId leadingIcon;
    private @Nullable Badge badge;
    private @Nullable UiNode<?> control;
    private boolean highlighted;
    private boolean cardStyle;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private boolean pointerInside;

    private @Nullable IconView iconNode;
    private final Label titleLabel;
    private final Label descriptionLabel;
    private final Box titleLine;
    private final Box textColumn;
    private final Box leftCluster;
    private final Box controlSlot;

    public SettingRow(String title) {
        this(title, null);
    }

    public SettingRow(String title, @Nullable String description) {
        this.title = title != null ? title : "";
        this.description = description;

        row();
        widthPercent(1f);
        minHeight(52f);
        shrink(0f);
        padding(12f, 10f, 12f, 10f);
        gap(16f);
        alignItems(FlexAlign.CENTER);
        justifyContent(Justify.SPACE_BETWEEN);

        this.titleLabel = new Label(this.title)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f)
            .shrink(1f)
            .minWidth(0f);
        this.descriptionLabel = new Label(description != null ? description : "")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .widthPercent(1f)
            .muted();
        this.descriptionLabel.visible(description != null && !description.isBlank());

        this.titleLine = new Box().row().widthPercent(1f).minWidth(0f).alignItems(FlexAlign.CENTER).gap(8f).children(titleLabel);
        this.textColumn = new Box().column().grow(1f).minWidth(0f).gap(2f).children(titleLine, descriptionLabel);
        this.leftCluster = new Box().row().grow(1f).minWidth(0f).alignItems(FlexAlign.CENTER).gap(12f).children(textColumn);
        this.controlSlot = new Box().row().alignItems(FlexAlign.CENTER).shrink(0f);

        add(leftCluster);
        add(controlSlot);
    }

    public String title() {
        return title;
    }

    public SettingRow title(@Nullable String title) {
        this.title = title != null ? title : "";
        titleLabel.text(this.title);
        return this;
    }

    public @Nullable String description() {
        return description;
    }

    public SettingRow description(@Nullable String description) {
        this.description = description;
        String text = description != null ? description : "";
        descriptionLabel.text(text);
        descriptionLabel.visible(!text.isBlank());
        return this;
    }

    public SettingRow icon(@Nullable IconId icon) {
        this.leadingIcon = icon;
        rebuildLeftCluster();
        return this;
    }

    public SettingRow badge(@Nullable Badge badge) {
        this.badge = badge;
        rebuildTitleLine();
        return this;
    }

    public SettingRow badge(@Nullable String text, Badge.Tone tone) {
        if (text == null || text.isBlank()) {
            return badge((Badge) null);
        }
        return badge(new Badge(text).tone(tone));
    }

    public SettingRow control(@Nullable UiNode<?> control) {
        this.control = control;
        controlSlot.clearChildren();
        if (control != null) {
            controlSlot.add(control);
        }
        controlSlot.visible(control != null);
        return this;
    }

    public @Nullable UiNode<?> control() {
        return control;
    }

    public Label titleLabel() {
        return titleLabel;
    }

    public Label descriptionLabel() {
        return descriptionLabel;
    }

    public boolean isHighlighted() {
        return highlighted;
    }

    public SettingRow highlighted(boolean highlighted) {
        this.highlighted = highlighted;
        return this;
    }

    public boolean isCardStyle() {
        return cardStyle;
    }

    public SettingRow cardStyle(boolean cardStyle) {
        if (this.cardStyle != cardStyle) {
            this.cardStyle = cardStyle;
            if (cardStyle) {
                padding(16f, 11f, 16f, 11f);
                minHeight(54f);
            } else {
                padding(12f, 10f, 12f, 10f);
                minHeight(52f);
            }
        }
        return this;
    }

    private void rebuildTitleLine() {
        titleLine.clearChildren();
        titleLine.add(titleLabel);
        if (badge != null) {
            titleLine.add(badge);
        }
    }

    private void rebuildLeftCluster() {
        leftCluster.clearChildren();
        if (leadingIcon != null) {
            iconNode = new IconView(leadingIcon)
                .iconSize(17f)
                .shrink(0f)
                .color(UiTheme::muted);
            leftCluster.add(iconNode);
        } else {
            iconNode = null;
        }
        leftCluster.add(textColumn);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(pointerInside ? 1f : 0f);
        if (hoverAnim.advance(deltaSeconds, instant)) {
            markVisualDirty();
        }
        super.tick(deltaSeconds, instant);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        pointerInside = ctx.hasPointer()
            && !isBlockedByOverlay(ctx)
            && containsTransformedPoint(ctx.pointerX(), ctx.pointerY());

        UiTheme theme = ctx.theme();
        float hT = hoverAnim.value();
        Rect r = bounds();

        if (cardStyle) {
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            int fill;
            int border;
            if (theme.isHighContrast()) {
                fill = (highlighted || pointerInside) ? theme.surfaceHover() : theme.surface();
                border = highlighted ? theme.focus() : theme.edge();
            } else if (highlighted) {
                int baseFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.selectionSurface(), 0.50f)
                    : ColorUtil.withAlpha(theme.selectionSurface(), 0.56f);
                int hoverFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.82f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), 0.64f);
                fill = ColorUtil.lerp(baseFill, hoverFill, hT);
                border = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.45f : 0.48f);
            } else {
                int restFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surface(), 0.74f)
                    : ColorUtil.withAlpha(theme.surface(), 0.38f);
                int hoverFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.90f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), 0.54f);
                fill = ColorUtil.lerp(restFill, hoverFill, hT);
                int restBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.22f : 0.20f);
                int hoverBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.46f : 0.44f);
                border = ColorUtil.lerp(restBorder, hoverBorder, hT);
            }
            canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if (isWithinRevealRange(ctx, 76f)) {
                int revealBorder = theme.isLight()
                    ? ColorUtil.withAlpha(theme.primary(), 0.58f)
                    : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), 0.76f);
                int revealFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.primary(), hT * 0.075f)
                    : ColorUtil.withAlpha(theme.semantics().editorialWash(), hT * 0.13f);
                canvas.reveal(
                    r,
                    radius,
                    toLocalPointerX(ctx),
                    toLocalPointerY(ctx),
                    76f,
                    125f,
                    1.15f,
                    revealBorder,
                    revealFill,
                    0f
                );
            }
            return;
        }

        if (highlighted) {
            int hlFill = theme.isHighContrast()
                ? theme.surfaceHover()
                : ColorUtil.withAlpha(theme.selectionSurface(), 0.30f);
            canvas.surface(r, 0f, hlFill, hlFill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        } else if (hT > 0.01f) {
            int wash = theme.isHighContrast()
                ? theme.surfaceHover()
                : (theme.isLight()
                    ? ColorUtil.withAlpha(theme.semantics().editorialWash(), hT * 0.065f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), hT * 0.34f));
            canvas.surface(r, 0f, wash, wash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
