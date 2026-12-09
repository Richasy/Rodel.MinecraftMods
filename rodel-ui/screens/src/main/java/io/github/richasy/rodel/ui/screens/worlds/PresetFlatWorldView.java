package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Pure-Java declarative Superflat Presets browser replacing vanilla {@code PresetFlatWorldScreen}.
 */
public final class PresetFlatWorldView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private PresetFlatWorldView() {}

    public static Box compose(PresetFlatWorldState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        PresetFlatWorldState.Strings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("flat-presets-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("flat-presets-backdrop");

        Badge statusBadge = Ui.badge(strings.formatStatus(state.presets().size()), Badge.Tone.NEUTRAL)
            .id("flat-presets-status")
            .shrink(0f);

        EditorialButton applyBtn = Ui.editorialButton(strings.applyLabel())
            .id("flat-presets-apply")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .height(36f)
            .fontSize(13f)
            .iconSize(15f)
            .enabled(state.canApply())
            .shrink(0f)
            .onClick(state::invokeApply);

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "flat-presets-header",
                strings.eyebrow(),
                "flat-presets-eyebrow",
                strings.title(),
                "flat-presets-title",
                statusBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f,
                applyBtn
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "flat-presets-back-anchor",
                "flat-presets-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeCancel
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("flat-presets-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("flat-presets-eyebrow")
                .titleId("flat-presets-title")
                .badge(statusBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("flat-presets-back", strings.backLabel(), state::invokeCancel)
                .rightAction(applyBtn)
                .build();
            floatingBackAnchor = null;
        }

        // --- 1. Shareable Preset Code Card ---
        TextInput codeInput = Ui.textInput(state.presetCode().get())
            .id("flat-presets-code-input")
            .frosted(true)
            .height(34f)
            .grow(1f)
            .minWidth(0f)
            .maxLength(1230);

        BevelButton[] copyBtnRef = new BevelButton[1];
        BevelButton copyBtn = Ui.button(strings.copyLabel())
            .id("flat-presets-copy-btn")
            .leadingIcon(IconId.COPY)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(14f)
            .shrink(0f)
            .onClick(() -> {
                UiRoot uiRoot = copyBtnRef[0].root();
                String value = state.presetCode().get();
                if (uiRoot != null && value != null && !value.isBlank()) {
                    uiRoot.platform().setClipboard(value);
                    copyBtnRef[0].label(strings.copiedLabel()).leadingIcon(IconId.CHECK);
                }
            });
        copyBtnRef[0] = copyBtn;

        codeInput.onChange(text -> {
            if (!syncing[0]) {
                copyBtn.label(strings.copyLabel()).leadingIcon(IconId.COPY);
                state.updatePresetCode(text);
            }
        });

        Box codeRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .padding(18f, 12f, 18f, 12f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(codeInput, copyBtn);

        SettingGroupCard codeCard = Ui.settingGroup(strings.codeTitle())
            .id("flat-presets-code-group")
            .subtitle(strings.codeSubtitle())
            .row(codeRow);

        // --- 2. Frosted 34px Search Toolbar ---
        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("flat-presets-search")
            .frosted(true)
            .height(34f)
            .widthPercent(1f)
            .onChange(q -> {
                if (!syncing[0]) {
                    state.updateSearchQuery(q);
                }
            });

        // --- 3. Selectable Presets List ---
        Box listContainer = Ui.column()
            .id("flat-presets-list")
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f);

        Box contentColumn = Ui.column()
            .id("flat-presets-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(14f)
            .children(codeCard, searchBox, listContainer);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("flat-presets-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Runnable populateList = () -> {
            listContainer.clearChildren();
            List<PresetFlatWorldState.PresetEntry> filtered = state.filteredPresets();
            statusBadge.text(strings.formatStatus(filtered.size()));
            if (filtered.isEmpty()) {
                listContainer.add(
                    Ui.emptyState(IconId.SEARCH, strings.emptyTitle(), strings.emptyDesc())
                        .id("flat-presets-empty")
                );
            } else {
                for (PresetFlatWorldState.PresetEntry entry : filtered) {
                    listContainer.add(
                        new PresetRowNode(
                            entry,
                            () -> state.selectedPresetId().get(),
                            selected -> {
                                copyBtn.label(strings.copyLabel()).leadingIcon(IconId.COPY);
                                state.selectPreset(selected);
                            }
                        ).id("flat-preset-row-" + sanitizeId(entry.id()))
                    );
                }
            }
        };
        populateList.run();

        state.setViewSyncHook(() -> {
            syncing[0] = true;
            try {
                String currentCode = state.presetCode().get();
                if (!Objects.equals(codeInput.text(), currentCode)) {
                    codeInput.text(currentCode);
                }
                applyBtn.enabled(state.canApply());
                populateList.run();
            } finally {
                syncing[0] = false;
            }
        });

        Box mainStage = Ui.column()
            .id("flat-presets-stage")
            .fillSize()
            .children(headerBar, scrollArea);

        if (floatingBackAnchor != null) {
            return root.children(backdrop, mainStage, floatingBackAnchor);
        }
        return root.children(backdrop, mainStage);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("flat-presets-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("flat-presets-header"),
            root.findById("flat-presets-content-column"),
            null,
            snap
        );
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            sb.append(Character.isLetterOrDigit(c) ? Character.toLowerCase(c) : '-');
        }
        return sb.toString();
    }

    private static final class PresetRowNode extends UiNode<PresetRowNode> {
        private final PresetFlatWorldState.PresetEntry entry;
        private final Supplier<String> selectedIdSupplier;
        private final Consumer<PresetFlatWorldState.PresetEntry> onSelect;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private PresetRowNode(
            PresetFlatWorldState.PresetEntry entry,
            Supplier<String> selectedIdSupplier,
            Consumer<PresetFlatWorldState.PresetEntry> onSelect
        ) {
            this.entry = entry;
            this.selectedIdSupplier = selectedIdSupplier;
            this.onSelect = onSelect;
            widthPercent(1f);
            height(58f);
            shrink(0f);
        }

        private boolean isSelected() {
            return Objects.equals(selectedIdSupplier.get(), entry.id());
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isHovered() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button == 0 && inside) {
                onSelect.accept(entry);
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
                onSelect.accept(entry);
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            boolean selected = isSelected();
            float hT = hoverAnim.value();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }

            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            int fill;
            int border;
            if (theme.isHighContrast()) {
                fill = selected ? theme.selectionSurface() : (isHovered() ? theme.surfaceHover() : theme.surface());
                border = selected ? theme.focus() : theme.edge();
            } else if (selected) {
                fill = ColorUtil.lerp(
                    ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.62f : 0.56f),
                    ColorUtil.withAlpha(theme.surfaceHover(), 0.72f),
                    hT
                );
                border = ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.50f : 0.52f);
            } else {
                int restFill = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.78f : 0.44f);
                int hoverFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.92f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), 0.60f);
                fill = ColorUtil.lerp(restFill, hoverFill, hT);
                int restBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.28f : 0.24f);
                int hoverBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.50f : 0.48f);
                border = ColorUtil.lerp(restBorder, hoverBorder, hT);
            }
            canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if (isWithinRevealRange(ctx, 74f)) {
                int revealBorder = theme.isLight()
                    ? ColorUtil.withAlpha(theme.primary(), 0.58f)
                    : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), 0.76f);
                int revealFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.primary(), hT * 0.075f)
                    : ColorUtil.withAlpha(theme.semantics().editorialWash(), hT * 0.13f);
                canvas.reveal(r, radius, toLocalPointerX(ctx), toLocalPointerY(ctx), 74f, 125f, 1.15f, revealBorder, revealFill, 0f);
            }

            // Strict 3px left Fluent Selection Indicator ONLY when selected == true.
            if (selected) {
                float barH = Math.max(18f, r.height() * 0.54f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillCol = theme.isHighContrast() ? theme.focus() : theme.semantics().selectionIndicator();
                canvas.surface(indicator, 0f, pillCol, pillCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float cy = r.y() + r.height() * 0.5f;
            float leftX = r.x() + 14f;
            float rightLimit = r.right() - 14f;

            // Architectural item icon tile
            float tile = 34f;
            Rect tileRect = new Rect(Math.round(leftX), Math.round(cy - tile * 0.5f), tile, tile);
            int tileBg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.62f : 0.50f);
            int tileBorder = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.42f : 0.34f);
            canvas.surface(tileRect, 0f, tileBg, tileBg, 1f, tileBorder, BevelStyle.FLAT, 0, 0, 0);
            if (!entry.iconItemId().isBlank()) {
                Rect iconRect = new Rect(tileRect.x() + 5f, tileRect.y() + 5f, 24f, 24f);
                canvas.customEffect(iconRect, ItemIconNode.EFFECT_ID, new ItemIconNode.Payload(entry.iconItemId(), 24f));
            }
            leftX = tileRect.right() + 12f;

            // Right cluster: biome badge (selection is indicated solely by the 3px left bar)
            if (!entry.biomeName().isBlank()) {
                float bFont = 11f;
                float bw = ctx.textMeasurer().measureWidth(entry.biomeName(), FontRole.UI_SEMIBOLD, bFont) + 14f;
                float bh = 22f;
                if (rightLimit - leftX > bw + 110f) {
                    Rect badgeRect = new Rect(rightLimit - bw, cy - bh * 0.5f, bw, bh);
                    int bBg = theme.isHighContrast()
                        ? theme.surface()
                        : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.72f : 0.60f);
                    int bBorder = theme.isHighContrast()
                        ? theme.edge()
                        : ColorUtil.withAlpha(theme.edge(), 0.45f);
                    canvas.surface(badgeRect, 0f, bBg, bBg, 1f, bBorder, BevelStyle.FLAT, 0, 0, 0);
                    float blh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, bFont);
                    canvas.text(
                        entry.biomeName(),
                        badgeRect.x(),
                        badgeRect.y() + (bh - blh) * 0.5f,
                        bw,
                        FontRole.UI_SEMIBOLD,
                        bFont,
                        selected && theme.isHighContrast() ? theme.selectionInk() : theme.muted(),
                        DrawCommand.TextAlign.CENTER,
                        false
                    );
                    rightLimit = badgeRect.x() - 12f;
                }
            }

            float textW = Math.max(0f, rightLimit - leftX);
            float nameFont = 13.5f;
            float subFont = 11.5f;
            float nameH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, nameFont);
            float subH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, subFont);
            float totalH = entry.layerSummary().isBlank() ? nameH : (nameH + 2f + subH);
            float topY = cy - totalH * 0.5f;
            int nameInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.ink();
            int subInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.muted();

            canvas.text(entry.name(), leftX, topY, textW, FontRole.UI_SEMIBOLD, nameFont, nameInk, DrawCommand.TextAlign.LEFT, true);
            if (!entry.layerSummary().isBlank()) {
                canvas.text(
                    entry.layerSummary(),
                    leftX,
                    topY + nameH + 2f,
                    textW,
                    FontRole.UI_REGULAR,
                    subFont,
                    subInk,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 2f, 2f);
            }
            if (isHovered() && ctx.textMeasurer().measureWidth(entry.layerSummary(), FontRole.UI_REGULAR, subFont) > textW + 0.5f) {
                ctx.requestTooltip(new TooltipRequest(entry.name() + " · " + entry.layerSummary(), transformedBounds()));
            }
        }
    }
}
