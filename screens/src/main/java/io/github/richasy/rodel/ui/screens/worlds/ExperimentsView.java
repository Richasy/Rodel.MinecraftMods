package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Living Game UI Experiments workbench replacing vanilla {@code ExperimentsScreen}.
 */
public final class ExperimentsView {
    private static final float CONTENT_MAX_WIDTH = 840f;

    private ExperimentsView() {}

    public static Box compose(ExperimentsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        ExperimentsStrings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("experiments-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("experiments-backdrop");

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "experiments-header",
                strings.eyebrow(),
                "experiments-eyebrow",
                strings.title(),
                "experiments-title",
                null,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "experiments-back-anchor",
                "experiments-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeCancel
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("experiments-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("experiments-eyebrow")
                .titleId("experiments-title")
                .viewport(logicalWidth, logicalHeight)
                .backButton("experiments-back", strings.backLabel(), state::invokeCancel)
                .build();
            floatingBackAnchor = null;
        }

        InfoBar warningBar = Ui.infoBar(InfoBar.Tone.WARNING, strings.warningTitle(), strings.warningMessage())
            .id("experiments-warning")
            .closable(false);

        Box contentColumn = Ui.column()
            .id("experiments-content")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(16f)
            .children(warningBar);

        Map<String, ToggleSwitch> togglesById = new LinkedHashMap<>();
        if (state.options().isEmpty()) {
            EmptyState empty = Ui.emptyState(IconId.SPARKLE, strings.emptyTitle(), strings.emptyDescription())
                .id("experiments-empty");
            empty.widthPercent(1f);
            contentColumn.add(empty);
        } else {
            SettingGroupCard group = Ui.settingGroup(strings.groupTitle())
                .id("experiments-group")
                .subtitle(strings.groupSubtitle());
            for (ExperimentsState.ExperimentOption opt : state.options()) {
                ToggleSwitch toggle = Ui.toggle(state.isEnabled(opt.id()))
                    .id("experiment-toggle-" + sanitizeId(opt.id()))
                    .stateLabels(strings.toggleOn(), strings.toggleOff())
                    .onChange(val -> {
                        if (!syncing[0]) {
                            state.setEnabled(opt.id(), val);
                        }
                    });
                togglesById.put(opt.id(), toggle);
                SettingRow row = Ui.settingRow(opt.title(), opt.description())
                    .id("experiment-row-" + sanitizeId(opt.id()))
                    .icon(IconId.SPARKLE)
                    .control(toggle);
                group.row(row);
            }
            contentColumn.add(group);
        }

        Box scrollWrapper = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 6f, horizPad, 24f)
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("experiments-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(scrollWrapper);

        Label countLabel = Ui.label(strings.formatActiveCount(state.enabledCount()))
            .id("experiments-count")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .muted()
            .shrink(1f)
            .minWidth(0f);

        BevelButton cancelButton = Ui.button(strings.cancelLabel())
            .id("experiments-cancel")
            .height(38f)
            .horizontalPadding(18f)
            .onClick(state::invokeCancel);

        EditorialButton doneButton = Ui.editorialButton(strings.doneLabel())
            .id("experiments-done")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .fontSize(13.5f)
            .iconSize(15.5f)
            .height(38f)
            .minWidth(compact ? 120f : 144f)
            .shrink(0f)
            .onClick(state::invokeDone);

        FrostedActionBar footerBar = new FrostedActionBar()
            .id("experiments-footer")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .padding(20f, 12f, 18f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(countLabel, Ui.spacer(), cancelButton, doneButton);

        Box footerSlot = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 6f, horizPad, compact ? 14f : 20f)
            .children(footerBar);

        Runnable syncAll = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                for (Map.Entry<String, ToggleSwitch> e : togglesById.entrySet()) {
                    e.getValue().checked(state.isEnabled(e.getKey()));
                }
                countLabel.text(strings.formatActiveCount(state.enabledCount()));
            } finally {
                syncing[0] = false;
            }
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        Box layout = Ui.column()
            .id("experiments-layout")
            .fillSize()
            .children(headerBar, scrollArea, footerSlot);

        if (floatingBackAnchor != null) {
            return root.children(backdrop, layout, floatingBackAnchor);
        }
        return root.children(backdrop, layout);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("experiments-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("experiments-header"),
            root.findById("experiments-back-anchor"),
            root.findById("experiments-scroll"),
            snap
        );
        UiNode<?> footer = root.findById("experiments-footer");
        if (footer != null) {
            if (snap) {
                footer.visual().offsetX(0f).offsetY(0f).opacity(1f);
            } else {
                motion.animateEntrance(footer, 0f, 10f, 0.28f, 0.08f);
            }
        }
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else if (c >= 'A' && c <= 'Z') {
                sb.append((char) (c + ('a' - 'A')));
            } else {
                sb.append('-');
            }
        }
        return sb.toString();
    }

    private static final class FrostedActionBar extends UiNode<FrostedActionBar> {
        private FrostedActionBar() {
            row();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            if (theme.acrylicBlurRadius() > 0f) {
                canvas.shadow(r, radius, 14f, 0f, 0f, 5f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, false);
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.84f : 0.78f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.78f), BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), 0.90f);
                canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.78f), BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.34f);
                canvas.surface(new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f), 0f, topSpecular, topSpecular, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
