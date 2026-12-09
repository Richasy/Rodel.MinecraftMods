package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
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
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.ActionItem;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.BodyBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.BooleanField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.DialogKind;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.InlineLink;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.InputField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.ItemBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.NumberRangeField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.OptionChoice;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.PlainMessageBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.SingleOptionField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.TextField;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Centered architectural frosted dialog rendering all Minecraft 26.3 server-driven dialog types,
 * rich body blocks (plain messages with links &amp; real 3D {@link ItemIconNode} showcases),
 * typed input controls, unified architectural command/link lists, and the vanilla-contract server
 * warning button.
 */
public final class ServerDialogView {
    private ServerDialogView() {}

    public static Box compose(ServerDialogState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 700f;
        boolean wideLayout = !state.inputs().isEmpty()
            || (state.bodyActionColumns() >= 2 && state.bodyActions().size() > 6);
        float maxPanelW = compact
            ? Math.max(300f, logicalWidth - 32f)
            : (wideLayout ? 620f : 560f);
        boolean hasFooter = !state.footerActions().isEmpty();
        float maxScrollH = Math.max(180f, logicalHeight - (hasFooter ? 210f : 150f));

        Box root = Ui.box()
            .id("server-dialog-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("server-dialog-backdrop");

        Box scrimStage = Ui.column()
            .id("server-dialog-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.55f : 0.65f));

        // --- 1. Header with Server Warning Button ---
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(state.icon(), false);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        if (!state.eyebrow().isBlank()) {
            titleStack.add(
                Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                    .id("server-dialog-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> t.muted())
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("server-dialog-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17.5f)
                .widthPercent(1f)
        );

        BevelButton warningButton = Ui.button("")
            .id("server-dialog-warning")
            .subtle()
            .iconOnly(true)
            .leadingIcon(IconId.WARNING)
            .size(32f, 32f)
            .iconSize(15f)
            .shrink(0f)
            .tooltip(state.warningTooltip())
            .onClick(state::invokeWarning);

        Box header = Ui.row()
            .id("server-dialog-header")
            .widthPercent(1f)
            .minHeight(62f)
            .shrink(0f)
            .padding(20f, 12f, 16f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack, warningButton);

        // --- 2. Scrollable Body Content ---
        Box bodyContent = Ui.column()
            .id("server-dialog-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f);

        for (BodyBlock block : state.bodyBlocks()) {
            if (block instanceof PlainMessageBlock msg) {
                bodyContent.add(buildPlainMessageBlock(msg));
            } else if (block instanceof ItemBlock item) {
                bodyContent.add(buildItemBlock(item));
            }
        }

        if (!state.inputs().isEmpty()) {
            bodyContent.add(buildInputsCard(state, compact));
        }

        if (!state.bodyActions().isEmpty()) {
            bodyContent.add(buildActionList(state, compact));
        }

        ScrollArea bodyScroll = Ui.scrollArea()
            .id("server-dialog-scroll")
            .widthPercent(1f)
            .maxHeight(maxScrollH)
            .shrink(0f)
            .children(bodyContent);

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("server-dialog-panel")
            .width(maxPanelW)
            .children(
                header,
                hairline(),
                bodyScroll
            );

        // --- 3. Optional Footer Actions ---
        if (hasFooter) {
            boolean singleFooter = state.footerActions().size() == 1;
            Box footer = Ui.row()
                .id("server-dialog-footer")
                .widthPercent(1f)
                .shrink(0f)
                .padding(20f, 14f, 20f, 14f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER);
            if (singleFooter) {
                // WinUI ContentDialog convention: a single footer button occupies the right half width.
                footer.add(Ui.box().grow(1f).minWidth(0f));
            }
            for (ActionItem action : state.footerActions()) {
                footer.add(buildFooterButton(action));
            }
            panel.add(hairline());
            panel.add(footer);
        }

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, ServerDialogState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeEscape);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("server-dialog-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("server-dialog-panel"), snap);
    }

    private static Box buildPlainMessageBlock(PlainMessageBlock msg) {
        Box wrapper = Ui.column()
            .id("dialog-body-" + msg.id())
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f);
        if (!msg.text().isBlank()) {
            wrapper.add(
                new ConfirmDialogView.WrappedCopyNode(msg.text(), 13.5f)
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }
        if (!msg.links().isEmpty()) {
            wrapper.add(buildLinkRow(msg.links()));
        }
        return wrapper;
    }

    private static FlatInsetPanel buildItemBlock(ItemBlock item) {
        FlatInsetPanel iconWell = new FlatInsetPanel(true)
            .size(44f, 44f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(new ItemIconNode(item.itemId(), 28f));

        Box infoCol = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(4f);

        Box titleRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.label(item.itemName())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(13.5f)
                    .shrink(1f)
            );
        if (item.showDecorations() && item.count() > 1) {
            titleRow.add(
                Ui.badge("x" + item.count())
                    .tone(Badge.Tone.ACCENT)
                    .shrink(0f)
            );
        }
        infoCol.add(titleRow);

        String desc = item.description();
        if (desc != null && !desc.isBlank()) {
            infoCol.add(
                new ConfirmDialogView.WrappedCopyNode(desc, 12.5f)
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }
        if (!item.descriptionLinks().isEmpty()) {
            infoCol.add(buildLinkRow(item.descriptionLinks()));
        }

        FlatInsetPanel card = new FlatInsetPanel(false)
            .row()
            .id("dialog-item-" + item.id())
            .widthPercent(1f)
            .shrink(0f)
            .padding(12f, 10f, 12f, 10f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconWell, infoCol);
        return card;
    }

    private static Box buildLinkRow(List<InlineLink> links) {
        Box row = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER);
        for (InlineLink link : links) {
            row.add(
                Ui.button(link.label())
                    .id("dialog-link-" + link.id())
                    .subtle()
                    .leadingIcon(IconId.OPEN_EXTERNAL)
                    .height(28f)
                    .fontSize(12f)
                    .horizontalPadding(10f)
                    .shrink(0f)
                    .onClick(link.onClick())
            );
        }
        return row;
    }

    private static FlatInsetPanel buildInputsCard(ServerDialogState state, boolean compact) {
        FlatInsetPanel card = new FlatInsetPanel(false)
            .column()
            .id("server-dialog-inputs")
            .widthPercent(1f)
            .shrink(0f);

        boolean first = true;
        for (InputField field : state.inputs()) {
            if (!first) {
                card.add(hairline());
            }
            first = false;
            if (field instanceof BooleanField bf) {
                ToggleSwitch toggle = Ui.toggle(state.booleanValue(bf.key()))
                    .id("dialog-input-" + bf.key())
                    .onChange(val -> state.setBooleanValue(bf.key(), val));
                card.add(
                    Ui.settingRow(bf.label())
                        .id("dialog-row-" + bf.key())
                        .control(toggle)
                );
            } else if (field instanceof NumberRangeField nf) {
                double initialVal = state.rangeValue(nf.key());
                Label formattedLabel = Ui.label(nf.displayFormatter().apply(initialVal))
                    .id("dialog-range-label-" + nf.key())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(13f)
                    .grow(1f)
                    .minWidth(0f);
                Slider slider = Ui.slider(initialVal, 0.0, 1.0)
                    .id("dialog-input-" + nf.key())
                    .widthPercent(1f)
                    .onChange(val -> {
                        state.setRangeValue(nf.key(), val);
                        formattedLabel.text(nf.displayFormatter().apply(val));
                    });
                if (nf.normalizedStep() > 0.0) {
                    slider.step(nf.normalizedStep()).snapToStep(true);
                }
                Box rangeRow = Ui.column()
                    .id("dialog-row-" + nf.key())
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(16f, 12f, 16f, 12f)
                    .gap(8f)
                    .children(formattedLabel, slider);
                card.add(rangeRow);
            } else if (field instanceof SingleOptionField sf) {
                String selectedId = state.optionValue(sf.key());
                boolean useSegmented = sf.options().size() >= 2
                    && sf.options().size() <= 3
                    && !compact
                    && totalOptionChars(sf.options()) <= 28;
                if (useSegmented) {
                    List<SegmentedControl.Item<String>> segItems = new ArrayList<>(sf.options().size());
                    for (OptionChoice choice : sf.options()) {
                        segItems.add(SegmentedControl.Item.of(choice.id(), choice.label()));
                    }
                    SegmentedControl<String> seg = Ui.segmented(segItems, selectedId)
                        .id("dialog-input-" + sf.key())
                        .onChange(val -> state.setOptionValue(sf.key(), val));
                    if (sf.labelVisible() && !sf.label().isBlank()) {
                        card.add(
                            Ui.settingRow(sf.label())
                                .id("dialog-row-" + sf.key())
                                .control(seg)
                        );
                    } else {
                        card.add(
                            Ui.row()
                                .id("dialog-row-" + sf.key())
                                .widthPercent(1f)
                                .shrink(0f)
                                .padding(16f, 10f, 16f, 10f)
                                .justifyContent(Justify.CENTER)
                                .children(seg)
                        );
                    }
                } else {
                    List<ComboBox.Item<String>> comboItems = new ArrayList<>(sf.options().size());
                    for (OptionChoice choice : sf.options()) {
                        comboItems.add(ComboBox.Item.of(choice.id(), choice.label()));
                    }
                    ComboBox<String> combo = Ui.comboBox(comboItems, selectedId)
                        .id("dialog-input-" + sf.key())
                        .frosted(false)
                        .height(34f)
                        .width(sf.labelVisible() ? (compact ? 160f : 210f) : 260f)
                        .searchable(sf.options().size() > 6)
                        .onChange(val -> {
                            if (val != null) {
                                state.setOptionValue(sf.key(), val);
                            }
                        });
                    if (sf.labelVisible() && !sf.label().isBlank()) {
                        card.add(
                            Ui.settingRow(sf.label())
                                .id("dialog-row-" + sf.key())
                                .control(combo)
                        );
                    } else {
                        card.add(
                            Ui.row()
                                .id("dialog-row-" + sf.key())
                                .widthPercent(1f)
                                .shrink(0f)
                                .padding(16f, 10f, 16f, 10f)
                                .justifyContent(Justify.CENTER)
                                .children(combo)
                        );
                    }
                }
            } else if (field instanceof TextField tf) {
                TextInput input = Ui.textInput()
                    .id("dialog-input-" + tf.key())
                    .text(state.textValue(tf.key()))
                    .maxLength(tf.maxLength())
                    .frosted(false)
                    .widthPercent(1f)
                    .height(34f)
                    .onChange(val -> state.setTextValue(tf.key(), val));
                Box textRow = Ui.column()
                    .id("dialog-row-" + tf.key())
                    .widthPercent(1f)
                    .shrink(0f)
                    .padding(16f, 12f, 16f, 12f)
                    .gap(6f);
                if (tf.labelVisible() && !tf.label().isBlank()) {
                    textRow.add(
                        Ui.label(tf.label())
                            .fontRole(FontRole.UI_SEMIBOLD)
                            .fontSize(12.5f)
                            .widthPercent(1f)
                    );
                }
                textRow.add(input);
                card.add(textRow);
            }
        }
        return card;
    }

    private static FlatInsetPanel buildActionList(ServerDialogState state, boolean compact) {
        List<ActionItem> actions = state.bodyActions();
        DialogKind kind = state.kind();
        boolean twoColumnMatrix = !compact && state.bodyActionColumns() >= 2 && actions.size() > 6;

        FlatInsetPanel container = new FlatInsetPanel(false)
            .column()
            .id("server-dialog-actions")
            .widthPercent(1f)
            .shrink(0f);

        if (!twoColumnMatrix) {
            for (int i = 0; i < actions.size(); i++) {
                if (i > 0) {
                    container.add(hairline());
                }
                container.add(new DialogActionRowNode(actions.get(i), kind, i, false));
            }
            return container;
        }

        // For large multi-column server menus (>6 items), render a hairline-divided 2-column matrix
        // inside the single container, spanning any odd trailing item cleanly across the full width.
        int index = 0;
        while (index < actions.size()) {
            if (index > 0) {
                container.add(hairline());
            }
            int remaining = actions.size() - index;
            if (remaining == 1) {
                container.add(new DialogActionRowNode(actions.get(index), kind, index, false));
                index++;
            } else {
                DialogActionRowNode left = new DialogActionRowNode(actions.get(index), kind, index, true);
                DialogActionRowNode right = new DialogActionRowNode(actions.get(index + 1), kind, index + 1, true);
                Box splitRow = Ui.row()
                    .widthPercent(1f)
                    .shrink(0f)
                    .alignItems(FlexAlign.STRETCH)
                    .children(left, verticalHairline(), right);
                container.add(splitRow);
                index += 2;
            }
        }
        return container;
    }

    private static AbstractButtonNode<?> buildFooterButton(ActionItem action) {
        AbstractButtonNode<?> btn = action.primary()
            ? Ui.editorialButton(action.label())
                .id("dialog-footer-" + action.id())
                .variant(Variant.PRIMARY_SOLID)
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .onClick(action.onClick())
            : Ui.button(action.label())
                .id("dialog-footer-" + action.id())
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .horizontalPadding(14f)
                .onClick(action.onClick());
        if (action.tooltip() != null && !action.tooltip().isBlank()) {
            btn.tooltip(action.tooltip());
        }
        return btn;
    }

    private static int totalOptionChars(List<OptionChoice> options) {
        int total = 0;
        for (OptionChoice choice : options) {
            total += choice.label().length();
        }
        return total;
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    private static Box verticalHairline() {
        return Ui.box()
            .width(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    /**
     * Sharp architectural inset surface matching {@link ConfirmDialogView.FrostedDialogCard}
     * geometry with strict {@code theme.cornerRadius()} (0f) and calm flat borders.
     */
    private static final class FlatInsetPanel extends UiNode<FlatInsetPanel> {
        private final boolean recessedSlot;

        FlatInsetPanel(boolean recessedSlot) {
            this.recessedSlot = recessedSlot;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            int fill;
            int border;
            if (recessedSlot) {
                fill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.72f)
                    : ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.82f);
                border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.56f : 0.48f);
            } else {
                fill = theme.isLight()
                    ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.80f)
                    : ColorUtil.withAlpha(theme.surface(), 0.56f);
                border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.52f : 0.46f);
            }
            canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Interactive architectural command/navigation row inside {@link FlatInsetPanel}, replacing
     * stacked button walls with quiet hairline-separated desktop rows, inline descriptions,
     * hover accent indicators, and trailing chevrons / external-link glyphs.
     */
    private static final class DialogActionRowNode extends UiNode<DialogActionRowNode> {
        private final ActionItem action;
        private final DialogKind kind;
        private final int rowIndex;
        private final @Nullable String subtitle;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
        private final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.SNAPPY);

        DialogActionRowNode(ActionItem action, DialogKind kind, int rowIndex, boolean matrixCell) {
            this.action = action;
            this.kind = kind;
            this.rowIndex = rowIndex;
            String rawTip = action.tooltip();
            String cleanTip = rawTip != null ? rawTip.strip() : "";
            this.subtitle = !cleanTip.isEmpty() && !cleanTip.equals(action.label()) ? cleanTip : null;
            id("dialog-action-" + action.id());
            if (matrixCell) {
                grow(1f);
                minWidth(0f);
            } else {
                widthPercent(1f);
            }
            height(this.subtitle != null ? 54f : 44f);
            shrink(0f);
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
            hoverAnim.setTarget((isHovered() || isFocused()) ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
            pressAnim.setTarget(isPressed() ? 1f : 0f);
            pressAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button == 0 && inside) {
                action.onClick().run();
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
                action.onClick().run();
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float hT = hoverAnim.value();
            float pT = pressAnim.value();
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

            if (theme.isHighContrast()) {
                if (isHovered() || isFocused()) {
                    canvas.surface(r, 0f, theme.surfaceHover(), theme.surfaceHover(), 1.5f, theme.focus(), BevelStyle.FLAT, 0, 0, 0);
                }
            } else {
                if (hT > 0.01f || pT > 0.01f) {
                    int hoverFill = theme.isLight()
                        ? ColorUtil.withAlpha(theme.surfaceHover(), 0.78f * hT)
                        : ColorUtil.withAlpha(theme.surfaceHover(), 0.56f * hT);
                    int activeFill = theme.isLight()
                        ? ColorUtil.withAlpha(theme.surfacePressed(), 0.88f)
                        : ColorUtil.withAlpha(theme.surfacePressed(), 0.72f);
                    int fill = pT > 0.01f ? ColorUtil.lerp(hoverFill, activeFill, pT) : hoverFill;
                    canvas.surface(r, radius, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
                if (isWithinRevealRange(ctx, 74f)) {
                    int revealBorder = theme.isLight()
                        ? ColorUtil.withAlpha(theme.primary(), 0.42f)
                        : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), 0.56f);
                    int revealFill = theme.isLight()
                        ? ColorUtil.withAlpha(theme.primary(), hT * 0.055f)
                        : ColorUtil.withAlpha(theme.semantics().editorialWash(), hT * 0.10f);
                    canvas.reveal(r, radius, toLocalPointerX(ctx), toLocalPointerY(ctx), 74f, 120f, 1.0f, revealBorder, revealFill, 0f);
                }
            }

            // Crisp 3px left accent bar emerging cleanly on hover / keyboard focus
            if (hT > 0.02f) {
                float barH = Math.max(16f, r.height() * 0.52f);
                Rect indicator = new Rect(r.x(), r.y() + (r.height() - barH) * 0.5f, 3f, barH);
                int barCol = theme.isHighContrast()
                    ? theme.focus()
                    : ColorUtil.withAlpha(theme.semantics().selectionIndicator(), hT);
                canvas.surface(indicator, 0f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float cy = r.y() + r.height() * 0.5f + (pT > 0.35f ? 0.5f : 0f);
            float leftX = r.x() + 16f;
            float rightX = r.right() - 16f;
            TextMeasurer measurer = ctx.textMeasurer();

            // Leading cue: semantic icon for Links / Dialog Lists, quiet tabular index for Actions
            float leadSlotW = 24f;
            if (kind == DialogKind.SERVER_LINKS || kind == DialogKind.DIALOG_LIST) {
                IconId leadIcon = kind == DialogKind.SERVER_LINKS ? IconId.GLOBE : IconId.LIST;
                float icoSize = 15f;
                int icoColor = ColorUtil.lerp(theme.muted(), theme.ink(), hT);
                canvas.icon(leadIcon, leftX + (leadSlotW - icoSize) * 0.5f - 2f, cy - icoSize * 0.5f, icoSize, icoColor, false);
            } else {
                String indexText = String.format(Locale.ROOT, "%02d", rowIndex + 1);
                float idxFont = 11f;
                float idxLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, idxFont);
                int idxRest = ColorUtil.withAlpha(theme.muted(), theme.isLight() ? 0.72f : 0.62f);
                int idxCol = ColorUtil.lerp(idxRest, theme.primary(), hT);
                canvas.text(
                    indexText,
                    leftX,
                    cy - idxLineH * 0.5f,
                    leadSlotW,
                    FontRole.UI_SEMIBOLD,
                    idxFont,
                    idxCol,
                    DrawCommand.TextAlign.LEFT,
                    false
                );
            }

            // Trailing chevron or external-link indicator gliding subtly on hover
            IconId trailIcon = kind == DialogKind.SERVER_LINKS ? IconId.OPEN_EXTERNAL : IconId.CHEVRON_RIGHT;
            float trailSize = 13.5f;
            float trailGlide = hT * 2.5f;
            int trailRest = ColorUtil.withAlpha(theme.muted(), theme.isLight() ? 0.72f : 0.68f);
            int trailCol = ColorUtil.lerp(trailRest, theme.ink(), hT);
            canvas.icon(trailIcon, rightX - trailSize + trailGlide, cy - trailSize * 0.5f, trailSize, trailCol, false);

            // Title + optional calm subtitle
            float textLeft = leftX + leadSlotW + 8f;
            float textMaxW = Math.max(40f, (rightX - trailSize - 12f) - textLeft);
            float titleFont = 13.5f;
            float titleLineH = measurer.lineHeight(FontRole.UI_SEMIBOLD, titleFont);
            int titleColor = action.primary()
                ? theme.primary()
                : ColorUtil.lerp(theme.ink(), theme.ink(), hT);

            boolean truncated = measurer.measureWidth(action.label(), FontRole.UI_SEMIBOLD, titleFont) > textMaxW + 0.5f;
            if (subtitle == null) {
                canvas.text(
                    action.label(),
                    textLeft,
                    cy - titleLineH * 0.5f,
                    textMaxW,
                    FontRole.UI_SEMIBOLD,
                    titleFont,
                    titleColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            } else {
                float subFont = 11.5f;
                float subLineH = measurer.lineHeight(FontRole.UI_REGULAR, subFont);
                float stackH = titleLineH + 2f + subLineH;
                float topY = cy - stackH * 0.5f;
                canvas.text(
                    action.label(),
                    textLeft,
                    topY,
                    textMaxW,
                    FontRole.UI_SEMIBOLD,
                    titleFont,
                    titleColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                canvas.text(
                    subtitle,
                    textLeft,
                    topY + titleLineH + 2f,
                    textMaxW,
                    FontRole.UI_REGULAR,
                    subFont,
                    theme.muted(),
                    DrawCommand.TextAlign.LEFT,
                    true
                );
                if (measurer.measureWidth(subtitle, FontRole.UI_REGULAR, subFont) > textMaxW + 0.5f) {
                    truncated = true;
                }
            }

            if (isHovered() && truncated) {
                String fullTip = subtitle != null ? action.label() + " · " + subtitle : action.label();
                ctx.requestTooltip(new TooltipRequest(fullTip, transformedBounds()));
            }
        }
    }
}
