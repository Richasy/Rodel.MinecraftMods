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
 * <p>Acts as the single source of truth for full-page shell margins and top-left navigation
 * header geometry across every screen (both full-width editorial headers and left-rail workbenches).
 * At any viewport size, every page anchors its {@code 38x38} back button at the exact same
 * {@code (sideInset, backButtonTop)} coordinate and begins its bold page title at the exact same
 * horizontal rail ({@code sideInset + BACK_BUTTON_SIZE + titleGap}), preventing visual jumps when
 * navigating between sibling screens.
 */
public final class EditorialHeader {
    public static final float PAGE_SIDE_INSET_WIDE = 44f;
    public static final float PAGE_SIDE_INSET_COMPACT = 24f;
    public static final float PAGE_SIDE_INSET_NARROW = 14f;

    public static final float PAGE_TOP_INSET_WIDE = 28f;
    public static final float PAGE_TOP_INSET_COMPACT = 18f;
    public static final float PAGE_TOP_INSET_NARROW = 12f;

    public static final float PAGE_BOTTOM_INSET_WIDE = 28f;
    public static final float PAGE_BOTTOM_INSET_COMPACT = 18f;
    public static final float PAGE_BOTTOM_INSET_NARROW = 14f;

    public static final float BACK_BUTTON_SIZE = 38f;
    public static final float TITLE_GAP_WIDE = 12f;
    public static final float TITLE_GAP_COMPACT = 10f;
    public static final float TITLE_FONT_SIZE_WIDE = 24f;
    public static final float TITLE_FONT_SIZE_COMPACT = 22f;
    public static final float SPLIT_TITLE_FONT_SIZE_WIDE = 26f;
    public static final float SPLIT_BACK_MIN_GUTTER = 128f;

    public static final float WIDE_ROW_HEIGHT = 44f;
    public static final float COMPACT_ROW_HEIGHT = 40f;
    public static final float NARROW_ROW_HEIGHT = 38f;

    public static final float WIDE_BOTTOM_INSET = 12f;
    public static final float COMPACT_BOTTOM_INSET = 10f;
    public static final float NARROW_BOTTOM_INSET = 8f;

    public static final float WIDE_HEIGHT = PAGE_TOP_INSET_WIDE + WIDE_ROW_HEIGHT + WIDE_BOTTOM_INSET;
    public static final float COMPACT_HEIGHT = PAGE_TOP_INSET_COMPACT + COMPACT_ROW_HEIGHT + COMPACT_BOTTOM_INSET;
    public static final float NARROW_HEIGHT = PAGE_TOP_INSET_NARROW + NARROW_ROW_HEIGHT + NARROW_BOTTOM_INSET;

    private EditorialHeader() {}

    /** Returns {@code true} on ultra-narrow viewports ({@code width < 680px}). */
    public static boolean isUltraNarrow(float logicalWidth) {
        return logicalWidth < 680f;
    }

    /**
     * Returns {@code true} on compact viewports ({@code width < 960px} or narrow aspect ratios
     * below {@code 1.5}), matching the canonical workbench density threshold.
     */
    public static boolean isCompact(float logicalWidth, float logicalHeight) {
        return logicalWidth < 960f || (logicalHeight > 0f && (logicalWidth / logicalHeight) < 1.5f);
    }

    /** Canonical outer left/right margin from viewport edges shared by every full-page screen. */
    public static float pageSideInset(float logicalWidth, float logicalHeight) {
        return pageSideInset(isCompact(logicalWidth, logicalHeight), isUltraNarrow(logicalWidth));
    }

    /** Canonical outer left/right margin for explicit density flags. */
    public static float pageSideInset(boolean compact, boolean ultraNarrow) {
        if (ultraNarrow) {
            return PAGE_SIDE_INSET_NARROW;
        }
        return compact ? PAGE_SIDE_INSET_COMPACT : PAGE_SIDE_INSET_WIDE;
    }

    /** Canonical top breathing margin above header eyebrow / right-stage header. */
    public static float pageTopInset(float logicalWidth, float logicalHeight) {
        return pageTopInset(isCompact(logicalWidth, logicalHeight), isUltraNarrow(logicalWidth));
    }

    /** Canonical top breathing margin for explicit density flags. */
    public static float pageTopInset(boolean compact, boolean ultraNarrow) {
        if (ultraNarrow) {
            return PAGE_TOP_INSET_NARROW;
        }
        return compact ? PAGE_TOP_INSET_COMPACT : PAGE_TOP_INSET_WIDE;
    }

    /** Canonical bottom outer margin for full-page stages and rails. */
    public static float pageBottomInset(float logicalWidth, float logicalHeight) {
        return pageBottomInset(isCompact(logicalWidth, logicalHeight), isUltraNarrow(logicalWidth));
    }

    /** Canonical bottom outer margin for explicit density flags. */
    public static float pageBottomInset(boolean compact, boolean ultraNarrow) {
        if (ultraNarrow) {
            return PAGE_BOTTOM_INSET_NARROW;
        }
        return compact ? PAGE_BOTTOM_INSET_COMPACT : PAGE_BOTTOM_INSET_WIDE;
    }

    /**
     * Exact top Y coordinate of the {@code 38x38} back button inside {@link EditorialHeader},
     * so left-rail workbenches ({@code SettingsWorkbenchView}, {@code CreateWorldView}) anchor
     * their top-left navigation row at the identical pixel coordinate.
     */
    public static float backButtonTop(float logicalWidth, float logicalHeight) {
        return backButtonTop(isCompact(logicalWidth, logicalHeight), isUltraNarrow(logicalWidth));
    }

    /** Exact top Y coordinate of the {@code 38x38} back button for explicit density flags. */
    public static float backButtonTop(boolean compact, boolean ultraNarrow) {
        float top = pageTopInset(compact, ultraNarrow);
        float rowH = ultraNarrow ? NARROW_ROW_HEIGHT : (compact ? COMPACT_ROW_HEIGHT : WIDE_ROW_HEIGHT);
        return top + (rowH - BACK_BUTTON_SIZE) * 0.5f;
    }

    /** Canonical gap between the back button and page headline. */
    public static float titleGap(boolean compact) {
        return compact ? TITLE_GAP_COMPACT : TITLE_GAP_WIDE;
    }

    /** Canonical bold headline font size for top-level page headers. */
    public static float titleFontSize(boolean compact) {
        return compact ? TITLE_FONT_SIZE_COMPACT : TITLE_FONT_SIZE_WIDE;
    }

    /**
     * Returns {@code true} when a centered narrow-form column of {@code contentMaxWidth} leaves
     * sufficient left gutter to float a lightweight {@code ← Back} button at the canonical
     * {@code (sideInset, backButtonTop)} anchor while aligning the bold page title flush with the
     * centered content column. On tighter viewports callers seamlessly fall back to an inline
     * {@link EditorialHeader}.
     */
    public static boolean supportsSplitCenteredHeader(
        float logicalWidth,
        float logicalHeight,
        float contentMaxWidth
    ) {
        boolean ultraNarrow = isUltraNarrow(logicalWidth);
        boolean compact = isCompact(logicalWidth, logicalHeight);
        if (compact || ultraNarrow) {
            return false;
        }
        float sideInset = pageSideInset(compact, ultraNarrow);
        float colWidth = Math.min(contentMaxWidth, Math.max(0f, logicalWidth - sideInset * 2f));
        float centeredLeft = (logicalWidth - colWidth) * 0.5f;
        return centeredLeft >= sideInset + SPLIT_BACK_MIN_GUTTER;
    }

    /**
     * Builds the top-left floating {@code ← Back} anchor locked to the canonical
     * {@code (pageSideInset, backButtonTop)} coordinate for split-centered narrow-form screens.
     */
    public static Box createFloatingBackAnchor(
        @Nullable String anchorId,
        @Nullable String backId,
        String backLabel,
        float logicalWidth,
        float logicalHeight,
        @Nullable Runnable onBack
    ) {
        EditorialButton backBtn = Ui.editorialButton(backLabel)
            .variant(Variant.TYPO_HORIZONTAL)
            .icon(IconId.ARROW_LEFT)
            .tooltip(backLabel)
            .iconSize(17f)
            .fontSize(13.5f)
            .height(BACK_BUTTON_SIZE)
            .shrink(0f)
            .onClick(onBack);
        if (backId != null && !backId.isBlank()) {
            backBtn.id(backId);
        }
        Box anchor = Ui.row()
            .absolute()
            .left(pageSideInset(logicalWidth, logicalHeight))
            .top(backButtonTop(logicalWidth, logicalHeight))
            .alignItems(FlexAlign.CENTER)
            .children(backBtn);
        if (anchorId != null && !anchorId.isBlank()) {
            anchor.id(anchorId);
        }
        return anchor;
    }

    /**
     * Builds a centered-column page heading block (eyebrow + bold headline + optional semantic
     * badge) aligned flush left with {@code contentMaxWidth} cards directly beneath it.
     */
    public static Box createSplitCenteredHeaderSlot(
        @Nullable String headerId,
        @Nullable String eyebrow,
        @Nullable String eyebrowId,
        String title,
        @Nullable String titleId,
        @Nullable Badge badge,
        float contentMaxWidth,
        float logicalWidth,
        float logicalHeight,
        float bottomPad
    ) {
        return createSplitCenteredHeaderSlot(
            headerId,
            eyebrow,
            eyebrowId,
            title,
            titleId,
            badge,
            contentMaxWidth,
            logicalWidth,
            logicalHeight,
            bottomPad,
            new UiNode<?>[0]
        );
    }

    /**
     * Builds a centered-column page heading block (eyebrow + bold headline + optional semantic
     * badge) aligned flush left with {@code contentMaxWidth} cards directly beneath it, with
     * optional right-aligned page action controls flush to the right edge of the centered column.
     */
    public static Box createSplitCenteredHeaderSlot(
        @Nullable String headerId,
        @Nullable String eyebrow,
        @Nullable String eyebrowId,
        String title,
        @Nullable String titleId,
        @Nullable Badge badge,
        float contentMaxWidth,
        float logicalWidth,
        float logicalHeight,
        float bottomPad,
        UiNode<?>... rightActions
    ) {
        boolean ultraNarrow = isUltraNarrow(logicalWidth);
        boolean compact = isCompact(logicalWidth, logicalHeight);
        float sideInset = pageSideInset(compact, ultraNarrow);
        float topInset = pageTopInset(compact, ultraNarrow);

        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(3f);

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
            .fontSize(compact ? TITLE_FONT_SIZE_COMPACT : SPLIT_TITLE_FONT_SIZE_WIDE)
            .color(t -> t.isHighContrast() ? t.ink() : t.semantics().editorialInkActive())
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

        Box centeredRow = Ui.row()
            .widthPercent(1f)
            .maxWidth(contentMaxWidth)
            .shrink(0f)
            .padding(0f, topInset, 0f, Math.max(0f, bottomPad))
            .alignItems(FlexAlign.END)
            .gap(12f)
            .children(titleStack);

        if (rightActions != null && rightActions.length > 0) {
            Box actionsCluster = Ui.row()
                .shrink(0f)
                .alignItems(FlexAlign.CENTER)
                .gap(8f);
            for (UiNode<?> action : rightActions) {
                if (action != null) {
                    actionsCluster.add(action);
                }
            }
            centeredRow.add(actionsCluster);
        }

        Box slot = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(sideInset, 0f, sideInset, 0f)
            .children(centeredRow);
        if (headerId != null && !headerId.isBlank()) {
            slot.id(headerId);
        }
        return slot;
    }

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
            .size(BACK_BUTTON_SIZE, BACK_BUTTON_SIZE)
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
            .size(BACK_BUTTON_SIZE, BACK_BUTTON_SIZE)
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
        private boolean ultraNarrow;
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

        /** Configures responsive density and canonical screen-edge margins from viewport dimensions. */
        public Builder viewport(float logicalWidth, float logicalHeight) {
            this.ultraNarrow = isUltraNarrow(logicalWidth);
            this.compact = isCompact(logicalWidth, logicalHeight);
            return this;
        }

        public Builder compact(boolean compact) {
            this.compact = compact;
            return this;
        }

        public Builder ultraNarrow(boolean ultraNarrow) {
            this.ultraNarrow = ultraNarrow;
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
            boolean effNarrow = ultraNarrow;
            boolean effCompact = compact || effNarrow;
            float topInset = pageTopInset(effCompact, effNarrow);
            float rowHeight = effNarrow
                ? NARROW_ROW_HEIGHT
                : (effCompact ? COMPACT_ROW_HEIGHT : WIDE_ROW_HEIGHT);
            float bottomInset = effNarrow
                ? NARROW_BOTTOM_INSET
                : (effCompact ? COMPACT_BOTTOM_INSET : WIDE_BOTTOM_INSET);
            float barHeight = topInset + rowHeight + bottomInset;
            float horizPad = horizontalPaddingOverride != null
                ? horizontalPaddingOverride
                : pageSideInset(effCompact, effNarrow);

            Box wrapper = Ui.column()
                .id(headerId)
                .widthPercent(1f)
                .shrink(0f);

            Box leftCluster = Ui.row()
                .grow(1f)
                .minWidth(0f)
                .alignItems(FlexAlign.CENTER)
                .gap(titleGap(effCompact));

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
                .fontSize(titleFontSize(effCompact))
                .color(t -> t.isHighContrast() ? t.ink() : t.semantics().editorialInkActive())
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
                .padding(horizPad, topInset, horizPad, bottomInset)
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
