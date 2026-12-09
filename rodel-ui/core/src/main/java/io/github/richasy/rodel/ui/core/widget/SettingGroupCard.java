package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Frosted architectural section card displaying an airy editorial header (title, optional subtitle,
 * optional trailing action) and a vertical stack of rows separated by delicate 1px hairlines.
 */
public final class SettingGroupCard extends UiNode<SettingGroupCard> {
    private final Label titleLabel;
    private final Label subtitleLabel;
    private final Box headerActionSlot;
    private final Box headerRow;
    private final Box rowsContainer;
    private final List<UiNode<?>> items = new ArrayList<>();
    private boolean acrylic = true;

    public SettingGroupCard(String title) {
        column();
        widthPercent(1f);
        shrink(0f);

        this.titleLabel = new Label(title != null ? title : "")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(15.5f);
        this.subtitleLabel = new Label("")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .muted();
        this.subtitleLabel.visible(false);

        Box headerText = new Box().column().grow(1f).minWidth(0f).gap(3f).children(titleLabel, subtitleLabel);
        this.headerActionSlot = new Box().row().alignItems(FlexAlign.CENTER).shrink(0f);
        this.headerActionSlot.visible(false);

        this.headerRow = new Box()
            .row()
            .widthPercent(1f)
            .padding(18f, 15f, 18f, 13f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(headerText, headerActionSlot);

        this.rowsContainer = new Box()
            .column()
            .widthPercent(1f);

        add(headerRow);
        add(new CardDivider());
        add(rowsContainer);
    }

    public boolean isAcrylic() {
        return acrylic;
    }

    public SettingGroupCard acrylic(boolean acrylic) {
        this.acrylic = acrylic;
        return this;
    }

    public SettingGroupCard title(@Nullable String title) {
        titleLabel.text(title != null ? title : "");
        return this;
    }

    public SettingGroupCard subtitle(@Nullable String subtitle) {
        String text = subtitle != null ? subtitle : "";
        subtitleLabel.text(text);
        subtitleLabel.visible(!text.isBlank());
        return this;
    }

    public SettingGroupCard headerAction(@Nullable UiNode<?> action) {
        headerActionSlot.clearChildren();
        if (action != null) {
            headerActionSlot.add(action);
        }
        headerActionSlot.visible(action != null);
        return this;
    }

    public SettingGroupCard row(UiNode<?>... rows) {
        if (rows != null) {
            for (UiNode<?> row : rows) {
                if (row != null) {
                    items.add(row);
                }
            }
            rebuildRows();
        }
        return this;
    }

    public SettingGroupCard rows(List<? extends UiNode<?>> rows) {
        items.clear();
        if (rows != null) {
            for (UiNode<?> row : rows) {
                if (row != null) {
                    items.add(row);
                }
            }
        }
        rebuildRows();
        return this;
    }

    public List<UiNode<?>> itemRows() {
        return List.copyOf(items);
    }

    private void rebuildRows() {
        rowsContainer.clearChildren();
        for (UiNode<?> row : items) {
            if (row instanceof SettingRow settingRow && !settingRow.isCardStyle()) {
                settingRow.padding(18f, 10f, 18f, 10f);
            }
            rowsContainer.add(row);
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        Rect r = bounds();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        if (acrylic && theme.acrylicBlurRadius() > 0f) {
            canvas.shadow(r, radius, 12f, 0f, 0f, 4f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, false);
            int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.86f : 0.72f);
            canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
            int border = ColorUtil.withAlpha(theme.edge(), 0.75f);
            canvas.surface(r, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        } else {
            int bg = ColorUtil.withAlpha(theme.surface(), 0.88f);
            int border = ColorUtil.withAlpha(theme.edge(), 0.72f);
            canvas.surface(r, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
        if (r.width() > 2f && r.height() > 2f) {
            int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.7f : 0.32f);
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

    @Override
    protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        int divCol = theme.isHighContrast() ? theme.edge() : theme.semantics().divider();
        float borderInset = theme.isHighContrast() ? 0f : 1f;
        boolean seenVisible = false;
        for (UiNode<?> row : items) {
            if (!row.isVisible() || row.bounds().isEmpty()) {
                continue;
            }
            if (seenVisible) {
                Rect b = row.bounds();
                float lineW = Math.max(0f, b.width() - borderInset * 2f);
                if (lineW > 0f) {
                    canvas.surface(
                        new Rect(b.x() + borderInset, b.y(), lineW, 1f),
                        0f,
                        divCol,
                        divCol,
                        0f,
                        0,
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    );
                }
            }
            seenVisible = true;
        }
    }

    private static final class CardDivider extends UiNode<CardDivider> {
        private CardDivider() {
            widthPercent(1f);
            height(1f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            int color = theme.isHighContrast() ? theme.edge() : theme.semantics().divider();
            float borderInset = theme.isHighContrast() ? 0f : 1f;
            float lineW = Math.max(0f, r.width() - borderInset * 2f);
            if (lineW > 0f) {
                canvas.surface(new Rect(r.x() + borderInset, r.y(), lineW, r.height()), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
