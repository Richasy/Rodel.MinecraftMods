package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.BiomeIconCatalog;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Pure-Java declarative Single Biome customizer replacing vanilla {@code CreateBuffetWorldScreen}.
 */
public final class CreateBuffetWorldView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private CreateBuffetWorldView() {}

    public static Box compose(CreateBuffetWorldState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        CreateBuffetWorldState.Strings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("buffet-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("buffet-backdrop");

        Badge selectedBadge = Ui.badge(formatSelectedText(state, strings), Badge.Tone.INFO)
            .id("buffet-selected-badge")
            .shrink(0f);

        EditorialButton doneBtn = Ui.editorialButton(strings.doneLabel())
            .id("buffet-done")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .height(36f)
            .fontSize(13f)
            .iconSize(15f)
            .enabled(state.selectedBiome() != null)
            .shrink(0f)
            .onClick(state::invokeDone);

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "buffet-header",
                strings.eyebrow(),
                "buffet-eyebrow",
                strings.title(),
                "buffet-title",
                selectedBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f,
                doneBtn
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "buffet-back-anchor",
                "buffet-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeCancel
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("buffet-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("buffet-eyebrow")
                .titleId("buffet-title")
                .badge(selectedBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("buffet-back", strings.backLabel(), state::invokeCancel)
                .rightAction(doneBtn)
                .build();
            floatingBackAnchor = null;
        }

        // --- 1. Uniform 34px Frosted Filter Toolbar ---
        List<ComboBox.Item<String>> nsItems = new ArrayList<>();
        nsItems.add(ComboBox.Item.of(CreateBuffetWorldState.ALL_NAMESPACES, strings.allNamespacesLabel()));
        for (String ns : state.namespaces()) {
            nsItems.add(ComboBox.Item.of(ns, ns));
        }
        ComboBox<String> namespaceCombo = Ui.comboBox(nsItems, state.selectedNamespace().get())
            .id("buffet-namespace-combo")
            .frosted(true)
            .height(34f)
            .width(ultraNarrow ? 150f : 196f)
            .shrink(0f)
            .onChange(ns -> {
                if (!syncing[0] && ns != null) {
                    state.updateNamespace(ns);
                }
            });

        TextInput searchBox = Ui.searchBox(strings.searchPlaceholder())
            .id("buffet-search")
            .frosted(true)
            .height(34f)
            .grow(1f)
            .minWidth(0f)
            .onChange(q -> {
                if (!syncing[0]) {
                    state.updateSearchQuery(q);
                }
            });

        Box toolbar = Ui.row()
            .id("buffet-toolbar")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .children(namespaceCombo, searchBox);

        Box toolbarSlot = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 0f, horizPad, 10f)
            .children(toolbar);

        Box listContainer = Ui.column()
            .id("buffet-list")
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f);

        Box contentColumn = Ui.column()
            .id("buffet-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(12f)
            .children(listContainer);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("buffet-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Runnable populateList = () -> {
            listContainer.clearChildren();
            List<CreateBuffetWorldState.BiomeEntry> filtered = state.filteredBiomes();
            if (filtered.isEmpty()) {
                listContainer.add(
                    Ui.emptyState(IconId.SEARCH, strings.emptyTitle(), strings.emptyDesc())
                        .id("buffet-empty")
                );
            } else {
                for (CreateBuffetWorldState.BiomeEntry entry : filtered) {
                    listContainer.add(
                        new BiomeRowNode(
                            entry,
                            () -> state.selectedBiomeId().get(),
                            state::selectBiome
                        ).id("buffet-row-" + sanitizeId(entry.id()))
                    );
                }
            }
        };
        populateList.run();

        state.setViewSyncHook(() -> {
            syncing[0] = true;
            try {
                selectedBadge.text(formatSelectedText(state, strings));
                doneBtn.enabled(state.selectedBiome() != null);
                populateList.run();
            } finally {
                syncing[0] = false;
            }
        });

        Box mainStage = Ui.column()
            .id("buffet-stage")
            .fillSize()
            .children(headerBar, toolbarSlot, scrollArea);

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
        ScreenMotion.playBackdropCurtain(root.findById("buffet-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("buffet-header"),
            root.findById("buffet-content-column"),
            null,
            snap
        );
    }

    private static String formatSelectedText(CreateBuffetWorldState state, CreateBuffetWorldState.Strings strings) {
        CreateBuffetWorldState.BiomeEntry sel = state.selectedBiome();
        return sel != null ? (strings.selectedPrefix() + sel.name()) : "";
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            sb.append(Character.isLetterOrDigit(c) ? Character.toLowerCase(c) : '-');
        }
        return sb.toString();
    }

    private static final class BiomeRowNode extends UiNode<BiomeRowNode> {
        private final CreateBuffetWorldState.BiomeEntry entry;
        private final BiomeIconCatalog.@Nullable BiomeTile iconTile;
        private final Supplier<String> selectedIdSupplier;
        private final Consumer<String> onSelect;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        private BiomeRowNode(
            CreateBuffetWorldState.BiomeEntry entry,
            Supplier<String> selectedIdSupplier,
            Consumer<String> onSelect
        ) {
            this.entry = entry;
            this.iconTile = BiomeIconCatalog.resolve(entry.id());
            this.selectedIdSupplier = selectedIdSupplier;
            this.onSelect = onSelect;
            widthPercent(1f);
            height(54f);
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
                onSelect.accept(entry.id());
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
                onSelect.accept(entry.id());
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
                int restFill = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.76f : 0.42f);
                int hoverFill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.90f)
                    : ColorUtil.withAlpha(theme.surfaceHover(), 0.58f);
                fill = ColorUtil.lerp(restFill, hoverFill, hT);
                int restBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.26f : 0.22f);
                int hoverBorder = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.48f : 0.46f);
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

            // Strict 3px left Selection Indicator ONLY when selected == true.
            if (selected) {
                float barH = Math.max(16f, r.height() * 0.54f);
                Rect indicator = new Rect(r.x() + 1f, r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int pillCol = theme.isHighContrast() ? theme.focus() : theme.semantics().selectionIndicator();
                canvas.surface(indicator, 0f, pillCol, pillCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float cy = r.y() + r.height() * 0.5f;
            float leftX = r.x() + 14f;
            float rightLimit = r.right() - 14f;

            // Architectural icon tile featuring curated 3D voxel RMCL biome art (fallback globe for modded biomes)
            float tile = 34f;
            Rect tileRect = new Rect(Math.round(leftX), Math.round(cy - tile * 0.5f), tile, tile);
            int tileBg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.62f : 0.50f);
            int tileBorder = theme.isHighContrast()
                ? (selected ? theme.focus() : theme.edge())
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.42f : 0.34f);
            canvas.surface(tileRect, 0f, tileBg, tileBg, 1f, tileBorder, BevelStyle.FLAT, 0, 0, 0);
            if (iconTile != null) {
                float artSize = 26f;
                Rect artRect = new Rect(
                    tileRect.x() + (tile - artSize) * 0.5f,
                    tileRect.y() + (tile - artSize) * 0.5f,
                    artSize,
                    artSize
                );
                canvas.texture(
                    artRect,
                    BiomeIconCatalog.ATLAS_HANDLE,
                    iconTile.u0(),
                    iconTile.v0(),
                    iconTile.u1(),
                    iconTile.v1(),
                    0xFFFFFFFF
                );
            } else {
                float iconSize = 17f;
                int iconInk = selected
                    ? (theme.isHighContrast() ? theme.selectionInk() : theme.primary())
                    : theme.muted();
                canvas.icon(
                    IconId.GLOBE,
                    tileRect.x() + (tile - iconSize) * 0.5f,
                    tileRect.y() + (tile - iconSize) * 0.5f,
                    iconSize,
                    iconInk,
                    selected
                );
            }
            leftX = tileRect.right() + 12f;

            float nsFont = 10.5f;
            float nsW = ctx.textMeasurer().measureWidth(entry.namespace(), FontRole.UI_SEMIBOLD, nsFont) + 12f;
            float nsH = 20f;
            if (rightLimit - leftX > nsW + 100f) {
                Rect nsRect = new Rect(rightLimit - nsW, cy - nsH * 0.5f, nsW, nsH);
                int nsBg = theme.isHighContrast()
                    ? theme.surface()
                    : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.72f : 0.56f);
                int nsBorder = theme.isHighContrast()
                    ? theme.edge()
                    : ColorUtil.withAlpha(theme.edge(), 0.42f);
                canvas.surface(nsRect, 0f, nsBg, nsBg, 1f, nsBorder, BevelStyle.FLAT, 0, 0, 0);
                float nlh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, nsFont);
                canvas.text(
                    entry.namespace(),
                    nsRect.x(),
                    nsRect.y() + (nsH - nlh) * 0.5f,
                    nsW,
                    FontRole.UI_SEMIBOLD,
                    nsFont,
                    selected && theme.isHighContrast() ? theme.selectionInk() : theme.muted(),
                    DrawCommand.TextAlign.CENTER,
                    false
                );
                rightLimit = nsRect.x() - 12f;
            }

            float textW = Math.max(0f, rightLimit - leftX);
            float nameFont = 13.5f;
            float idFont = 11f;
            float nameH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, nameFont);
            float idH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, idFont);
            float topY = cy - (nameH + 1.5f + idH) * 0.5f;
            int nameInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.ink();
            int idInk = selected && theme.isHighContrast() ? theme.selectionInk() : theme.quiet();

            canvas.text(entry.name(), leftX, topY, textW, FontRole.UI_SEMIBOLD, nameFont, nameInk, DrawCommand.TextAlign.LEFT, true);
            canvas.text(entry.id(), leftX, topY + nameH + 1.5f, textW, FontRole.UI_REGULAR, idFont, idInk, DrawCommand.TextAlign.LEFT, true);

            if (isFocused() && ctx.focusVisible()) {
                canvas.focusRing(r, theme.focus(), 2f, 2f);
            }
        }
    }
}
