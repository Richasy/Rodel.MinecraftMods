package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java helper factory building the unified Frameless Floating Editorial Header
 * shared across Living Game UI screens.
 *
 * <p>Floats transparently on top of {@link LivingBackdropNode} with generous breathing height
 * ({@code 68px} wide / {@code 58px} compact), lifting {@link EditorialButton.Variant#MINIMAL_ICON}
 * navigation and theme buttons, crisp uppercase eyebrow in {@link UiTheme#muted()}, bold page
 * headline, optional semantic {@link Badge}, and caller-supplied frosted right-side controls.
 */
public final class EditorialHeader {
    public static final float WIDE_HEIGHT = 68f;
    public static final float COMPACT_HEIGHT = 58f;

    private EditorialHeader() {}

    public static Builder builder(String title) {
        return new Builder(title);
    }

    /**
     * Creates a lifting {@link Variant#MINIMAL_ICON} back button sized at {@code 38x38}.
     */
    public static EditorialButton createBackButton(
        @Nullable String id,
        String tooltip,
        @Nullable Runnable onBack
    ) {
        EditorialButton btn = Ui.editorialButton(tooltip)
            .variant(Variant.MINIMAL_ICON)
            .icon(IconId.ARROW_LEFT)
            .tooltip(tooltip)
            .size(38f, 38f)
            .iconSize(18f)
            .shrink(0f)
            .onClick(onBack);
        if (id != null && !id.isBlank()) {
            btn.id(id);
        }
        return btn;
    }

    /**
     * Creates a lifting {@link Variant#MINIMAL_ICON} theme toggle button sized at {@code 38x38}.
     */
    public static EditorialButton createThemeToggle(
        @Nullable String id,
        boolean isDark,
        String tooltip,
        @Nullable Runnable onToggle
    ) {
        EditorialButton btn = Ui.editorialButton(tooltip)
            .variant(Variant.MINIMAL_ICON)
            .icon(isDark ? IconId.THEME_LIGHT : IconId.THEME_DARK)
            .tooltip(tooltip)
            .size(38f, 38f)
            .iconSize(17.5f)
            .shrink(0f)
            .onClick(onToggle);
        if (id != null && !id.isBlank()) {
            btn.id(id);
        }
        return btn;
    }

    /**
     * Updates an existing theme toggle {@link EditorialButton} in-place when Light/Dark mode changes.
     */
    public static void syncThemeToggle(EditorialButton button, boolean isDark, String tooltip) {
        button
            .icon(isDark ? IconId.THEME_LIGHT : IconId.THEME_DARK)
            .label(tooltip)
            .tooltip(tooltip);
    }

    public static final class Builder {
        private String headerId = "editorial-header";
        private @Nullable String eyebrow;
        private @Nullable String eyebrowId;
        private String title;
        private @Nullable String titleId;
        private @Nullable Badge badge;
        private boolean compact;
        private boolean bottomHairline;
        private @Nullable Float horizontalPaddingOverride;

        private boolean includeBack;
        private @Nullable String backId;
        private String backTooltip = "Back";
        private @Nullable Runnable onBack;

        private final List<UiNode<?>> rightActions = new ArrayList<>();

        private boolean includeThemeToggle;
        private @Nullable String themeToggleId;
        private boolean themeIsDark = true;
        private String themeTooltip = "";
        private @Nullable Runnable onToggleTheme;

        private Builder(String title) {
            this.title = title != null ? title : "";
        }

        public Builder id(String headerId) {
            this.headerId = headerId != null ? headerId : "";
            return this;
        }

        public Builder eyebrow(@Nullable String eyebrow) {
            this.eyebrow = eyebrow;
            return this;
        }

        public Builder eyebrowId(@Nullable String eyebrowId) {
            this.eyebrowId = eyebrowId;
            return this;
        }

        public Builder title(String title) {
            this.title = title != null ? title : "";
            return this;
        }

        public Builder titleId(@Nullable String titleId) {
            this.titleId = titleId;
            return this;
        }

        public Builder badge(@Nullable Badge badge) {
            this.badge = badge;
            return this;
        }

        public Builder compact(boolean compact) {
            this.compact = compact;
            return this;
        }

        public Builder bottomHairline(boolean bottomHairline) {
            this.bottomHairline = bottomHairline;
            return this;
        }

        public Builder horizontalPadding(float padding) {
            this.horizontalPaddingOverride = Math.max(0f, padding);
            return this;
        }

        public Builder backButton(@Nullable String id, String tooltip, @Nullable Runnable onBack) {
            this.includeBack = true;
            this.backId = id;
            this.backTooltip = tooltip != null ? tooltip : "";
            this.onBack = onBack;
            return this;
        }

        public Builder onBack(String tooltip, @Nullable Runnable onBack) {
            return backButton(null, tooltip, onBack);
        }

        public Builder rightAction(@Nullable UiNode<?> node) {
            if (node != null) {
                this.rightActions.add(node);
            }
            return this;
        }

        public Builder rightContent(UiNode<?>... nodes) {
            if (nodes != null) {
                for (UiNode<?> node : nodes) {
                    if (node != null) {
                        this.rightActions.add(node);
                    }
                }
            }
            return this;
        }

        public Builder themeToggle(
            @Nullable String id,
            boolean isDark,
            String tooltip,
            @Nullable Runnable onToggle
        ) {
            this.includeThemeToggle = true;
            this.themeToggleId = id;
            this.themeIsDark = isDark;
            this.themeTooltip = tooltip != null ? tooltip : "";
            this.onToggleTheme = onToggle;
            return this;
        }

        public Box build() {
            float barHeight = compact ? COMPACT_HEIGHT : WIDE_HEIGHT;
            float horizPad = horizontalPaddingOverride != null
                ? horizontalPaddingOverride
                : (compact ? 18f : 28f);

            Box wrapper = Ui.column()
                .id(headerId)
                .widthPercent(1f)
                .shrink(0f);

            Box leftCluster = Ui.row()
                .grow(1f)
                .minWidth(0f)
                .alignItems(FlexAlign.CENTER)
                .gap(compact ? 10f : 14f);

            if (includeBack) {
                leftCluster.add(createBackButton(backId, backTooltip, onBack));
            }

            Box titleStack = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(2f);

            if (eyebrow != null && !eyebrow.isBlank()) {
                Label eyebrowLabel = Ui.label(eyebrow.trim().toUpperCase(Locale.ROOT))
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(UiTheme::muted)
                    .widthPercent(1f);
                if (eyebrowId != null && !eyebrowId.isBlank()) {
                    eyebrowLabel.id(eyebrowId);
                }
                titleStack.add(eyebrowLabel);
            }

            Label headline = Ui.label(title)
                .fontRole(FontRole.UI_BOLD)
                .fontSize(compact ? 22f : 24f)
                .color(UiTheme::ink)
                .shrink(1f)
                .minWidth(0f);
            if (titleId != null && !titleId.isBlank()) {
                headline.id(titleId);
            }

            Box headlineRow = Ui.row()
                .widthPercent(1f)
                .minWidth(0f)
                .alignItems(FlexAlign.CENTER)
                .gap(10f)
                .children(headline);
            if (badge != null) {
                headlineRow.add(badge.shrink(0f));
            }
            titleStack.add(headlineRow);
            leftCluster.add(titleStack);

            Box headerRow = Ui.row()
                .widthPercent(1f)
                .height(barHeight)
                .padding(0f, horizPad)
                .gap(16f)
                .alignItems(FlexAlign.CENTER)
                .justifyContent(Justify.SPACE_BETWEEN)
                .children(leftCluster);

            if (!rightActions.isEmpty() || includeThemeToggle) {
                Box rightCluster = Ui.row()
                    .shrink(0f)
                    .alignItems(FlexAlign.CENTER)
                    .gap(10f);
                for (UiNode<?> node : rightActions) {
                    rightCluster.add(node);
                }
                if (includeThemeToggle) {
                    rightCluster.add(createThemeToggle(themeToggleId, themeIsDark, themeTooltip, onToggleTheme));
                }
                headerRow.add(rightCluster);
            }

            wrapper.add(headerRow);

            if (bottomHairline) {
                Box hairlineSlot = Ui.box()
                    .widthPercent(1f)
                    .height(1f)
                    .shrink(0f)
                    .padding(0f, horizPad)
                    .children(
                        Ui.box()
                            .widthPercent(1f)
                            .height(1f)
                            .background(t -> t.isHighContrast()
                                ? t.edge()
                                : ColorUtil.withAlpha(t.semantics().divider(), 0.55f))
                    );
                wrapper.add(hairlineSlot);
            }

            return wrapper;
        }
    }
}
