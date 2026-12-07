package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Pure-Java frosted architectural command console shared by {@code CommandBlockEditScreen} and
 * {@code MinecartCommandBlockEditScreen}. Dynamically shifts its {@code MOTIF_COMMAND_CONSOLE}
 * aura across Impulse, Chain, and Repeat modes and renders live Brigadier command suggestions.
 */
public final class CommandBlockView {
    private final CommandBlockState state;
    private final Box root;
    private final FrostedOrnamentSlab slab;
    private final TextInput commandInput;
    private final ToggleSwitch trackToggle;
    private final @Nullable SegmentedControl<CommandBlockState.BlockMode> modeSeg;
    private final @Nullable SegmentedControl<Boolean> condSeg;
    private final @Nullable SegmentedControl<Boolean> autoSeg;
    private final SuggestionsTrayNode suggestionsTray;
    private final PreviousOutputWellNode outputWell;
    private boolean syncing;

    public CommandBlockView(CommandBlockState state) {
        this.state = state;
        this.root = Ui.box()
            .id("command-block-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f, 20f, 24f, 20f);

        InGameFocusVeil veil = new InGameFocusVeil()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .strength(0.72f);

        Box card = Ui.box()
            .id("command-block-card")
            .widthPercent(1f)
            .maxWidth(760f)
            .column()
            .padding(24f, 20f, 24f, 20f)
            .gap(14f);

        this.slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_COMMAND_CONSOLE, ContainerOrnamentPayload.ROLE_HERO)
            .accent(
                theme -> accentForMode(theme, state.mode(), state.isMinecart()),
                theme -> ColorUtil.lerp(accentForMode(theme, state.mode(), state.isMinecart()), theme.primary(), 0.30f)
            )
            .intensities(0.66f, 0.65f)
            .topCrownBar(true);

        // Header bar.
        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(10f)
            .children(
                Ui.row().alignItems(FlexAlign.CENTER).gap(10f).grow(1f).minWidth(0f).children(
                    Ui.icon(IconId.FLASH).iconSize(19f),
                    Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                        Ui.label(state.strings().eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                        Ui.label(state.strings().title()).fontRole(FontRole.UI_BOLD).fontSize(20f)
                    )
                ),
                Ui.badge(state.strings().eyebrow(), Badge.Tone.NEUTRAL)
            );

        // Command input section + inline Brigadier suggestion tray.
        Box commandSection = Ui.column().widthPercent(1f).gap(6f);
        this.commandInput = Ui.textInput(state.command())
            .id("command-block-input")
            .leadingIcon(IconId.ARROW_RIGHT)
            .placeholder(state.strings().commandPlaceholder())
            .maxLength(32500)
            .widthPercent(1f)
            .height(38f)
            .onChange(val -> {
                if (!syncing) {
                    state.setCommand(val, true);
                }
            });

        this.suggestionsTray = new SuggestionsTrayNode(state);
        suggestionsTray.id("command-block-suggestions").widthPercent(1f);

        commandSection.children(
            Ui.label(state.strings().commandLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f),
            commandInput,
            suggestionsTray
        );

        // Previous Output card + Track Output toggle.
        Box outputSection = Ui.column().widthPercent(1f).gap(6f);
        this.trackToggle = Ui.toggle(state.trackOutput())
            .id("command-block-track-output")
            .onChange(next -> {
                if (!syncing) {
                    state.setTrackOutput(next, true);
                    FrostedOrnamentSlab.requestRepaint(root);
                }
            });

        Box outputHeader = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(10f)
            .children(
                Ui.label(state.strings().previousOutputLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f),
                Ui.row().alignItems(FlexAlign.CENTER).gap(8f).shrink(0f).children(
                    Ui.label(state.strings().trackOutputLabel()).fontRole(FontRole.UI_REGULAR).fontSize(12.5f).muted(),
                    trackToggle
                )
            );

        this.outputWell = new PreviousOutputWellNode(state);
        outputWell.id("command-block-previous-output").widthPercent(1f).height(38f);
        outputSection.children(outputHeader, outputWell);

        card.children(slab, headerRow, commandSection, outputSection);

        // Block-only toggles (Impulse/Chain/Repeat, Conditional, Always Active).
        if (!state.isMinecart()) {
            CommandBlockState.Strings s = state.strings();
            this.modeSeg = Ui.segmented(
                List.of(
                    SegmentedControl.Item.of(CommandBlockState.BlockMode.IMPULSE, s.modeImpulse()),
                    SegmentedControl.Item.of(CommandBlockState.BlockMode.CHAIN, s.modeChain()),
                    SegmentedControl.Item.of(CommandBlockState.BlockMode.REPEAT, s.modeRepeat())
                ),
                state.mode()
            )
                .id("command-block-mode")
                .height(32f)
                .onChange(next -> {
                    if (!syncing) {
                        state.setMode(next, true);
                        FrostedOrnamentSlab.requestRepaint(slab);
                    }
                });

            this.condSeg = Ui.segmented(
                List.of(
                    SegmentedControl.Item.of(Boolean.FALSE, s.unconditionalLabel()),
                    SegmentedControl.Item.of(Boolean.TRUE, s.conditionalLabel())
                ),
                state.conditional()
            )
                .id("command-block-conditional")
                .height(32f)
                .onChange(next -> {
                    if (!syncing) {
                        state.setConditional(next, true);
                    }
                });

            this.autoSeg = Ui.segmented(
                List.of(
                    SegmentedControl.Item.of(Boolean.FALSE, s.needsRedstoneLabel()),
                    SegmentedControl.Item.of(Boolean.TRUE, s.alwaysActiveLabel())
                ),
                state.alwaysActive()
            )
                .id("command-block-auto")
                .height(32f)
                .onChange(next -> {
                    if (!syncing) {
                        state.setAlwaysActive(next, true);
                    }
                });

            Box controlsGrid = Ui.column().widthPercent(1f).gap(8f).children(
                controlRow(s.modeLabel(), modeSeg),
                controlRow(s.conditionLabel(), condSeg),
                controlRow(s.activationLabel(), autoSeg)
            );
            card.add(controlsGrid);
        } else {
            this.modeSeg = null;
            this.condSeg = null;
            this.autoSeg = null;
        }

        // Equal 2-column footer: Done on left, Cancel on right.
        Box footer = Ui.row().widthPercent(1f).gap(10f).children(
            Ui.accentButton(state.strings().doneLabel())
                .id("command-block-done")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::done),
            Ui.button(state.strings().cancelLabel())
                .id("command-block-cancel")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::cancel)
        );
        card.add(footer);
        root.children(veil, card);
    }

    public Box root() {
        return root;
    }

    public TextInput commandInput() {
        return commandInput;
    }

    public Rect suggestionsBounds() {
        return suggestionsTray.transformedBounds();
    }

    public void syncFromState() {
        syncing = true;
        try {
            if (!commandInput.text().equals(state.command())) {
                commandInput.text(state.command());
            }
            trackToggle.checked(state.trackOutput());
            boolean enabled = state.controlsEnabled();
            commandInput.enabled(enabled);
            trackToggle.enabled(enabled);
            if (modeSeg != null) {
                modeSeg.select(state.mode());
                modeSeg.enabled(enabled);
            }
            if (condSeg != null) {
                condSeg.select(state.conditional());
                condSeg.enabled(enabled);
            }
            if (autoSeg != null) {
                autoSeg.select(state.alwaysActive());
                autoSeg.enabled(enabled);
            }
        } finally {
            syncing = false;
        }
        suggestionsTray.refreshLayout();
        FrostedOrnamentSlab.requestRepaint(root);
    }

    private static Box controlRow(String label, UiNode<?> control) {
        return Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(12f)
            .children(
                Ui.label(label).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f).muted(),
                control
            );
    }

    static int accentForMode(UiTheme theme, CommandBlockState.BlockMode mode, boolean minecart) {
        if (theme.isHighContrast()) {
            return theme.focus();
        }
        InGamePalette ig = theme.inGame();
        if (minecart) {
            return ig.commandImpulse();
        }
        return switch (mode) {
            case IMPULSE -> ig.commandImpulse();
            case CHAIN -> ig.commandChain();
            case REPEAT -> ig.commandRepeat();
        };
    }

    private static final class PreviousOutputWellNode extends UiNode<PreviousOutputWellNode> {
        private final CommandBlockState state;

        PreviousOutputWellNode(CommandBlockState state) {
            this.state = state;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int fill = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.semantics().inputSurface(), 0.72f);
            int border = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), 0.50f);
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            String text = state.trackOutput() && !state.previousOutput().isBlank()
                ? state.previousOutput()
                : state.strings().noOutputPlaceholder();
            boolean muted = !state.trackOutput() || state.previousOutput().isBlank();
            float lh = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 13f);
            canvas.text(
                text,
                b.x() + 12f,
                b.y() + (b.height() - lh) * 0.5f,
                Math.max(20f, b.width() - 24f),
                FontRole.UI_REGULAR,
                13f,
                muted ? theme.muted() : theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        }
    }

    private static final class SuggestionsTrayNode extends UiNode<SuggestionsTrayNode> {
        private static final float ROW_H = 26f;
        private static final int MAX_VISIBLE_ROWS = 6;
        private final CommandBlockState state;
        private int lastRowCount;

        SuggestionsTrayNode(CommandBlockState state) {
            this.state = state;
        }

        void refreshLayout() {
            int count = computeRowCount();
            if (count != lastRowCount) {
                lastRowCount = count;
                markLayoutDirty();
            }
            markVisualDirty();
        }

        private int computeRowCount() {
            if (!state.suggestions().isEmpty()) {
                return Math.min(MAX_VISIBLE_ROWS, state.suggestions().size());
            }
            if (!state.usageLines().isEmpty()) {
                return Math.min(3, state.usageLines().size());
            }
            return 0;
        }

        @Override
        public boolean isInteractive() {
            return !state.suggestions().isEmpty();
        }

        @Override
        public CursorShape preferredCursor() {
            return !state.suggestions().isEmpty() ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public io.github.richasy.rodel.ui.core.layout.Size2f measureIntrinsic(
            io.github.richasy.rodel.ui.core.layout.Size2f known,
            io.github.richasy.rodel.ui.core.layout.LayoutConstraint constraint,
            io.github.richasy.rodel.ui.core.scene.TextMeasurer measurer
        ) {
            int rows = computeRowCount();
            float h = rows > 0 ? (rows * ROW_H + 8f) : 0f;
            float w = known.hasWidth() ? known.width() : 400f;
            return new io.github.richasy.rodel.ui.core.layout.Size2f(w, h);
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button != 0 || state.suggestions().isEmpty()) {
                return false;
            }
            int idx = (int) Math.floor((y - (bounds().y() + 4f)) / ROW_H);
            if (idx >= 0 && idx < Math.min(MAX_VISIBLE_ROWS, state.suggestions().size())) {
                state.clickSuggestion(idx);
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            int rows = computeRowCount();
            if (b.isEmpty() || rows <= 0) {
                return;
            }
            UiTheme theme = ctx.theme();
            int fill = theme.isHighContrast()
                ? theme.surface()
                : theme.semantics().popoverSurface();
            int border = theme.isHighContrast()
                ? theme.focus()
                : theme.semantics().popoverBorder();
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            float y = b.y() + 4f;
            List<CommandBlockState.SuggestionItem> items = state.suggestions();
            if (!items.isEmpty()) {
                int show = Math.min(MAX_VISIBLE_ROWS, items.size());
                int accent = accentForMode(theme, state.mode(), state.isMinecart());
                for (int i = 0; i < show; i++) {
                    CommandBlockState.SuggestionItem item = items.get(i);
                    Rect rowRect = new Rect(b.x() + 4f, y, Math.max(0f, b.width() - 8f), ROW_H);
                    if (item.selected()) {
                        int selFill = theme.isHighContrast()
                            ? theme.selectionSurface()
                            : ColorUtil.withAlpha(accent, theme.isLight() ? 0.16f : 0.22f);
                        canvas.surface(rowRect, 0f, selFill, selFill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                        canvas.surface(new Rect(rowRect.x(), rowRect.y(), 3f, rowRect.height()), 0f, accent, accent, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    }
                    int txtCol = item.selected() && theme.isHighContrast() ? theme.selectionInk() : theme.ink();
                    float lh = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 13f);
                    canvas.text(item.text(), rowRect.x() + 10f, rowRect.y() + (ROW_H - lh) * 0.5f, rowRect.width() - 20f, FontRole.UI_REGULAR, 13f, txtCol, DrawCommand.TextAlign.LEFT, true);
                    y += ROW_H;
                }
            } else {
                List<String> usage = state.usageLines();
                int show = Math.min(3, usage.size());
                for (int i = 0; i < show; i++) {
                    float lh = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 12.5f);
                    canvas.text(usage.get(i), b.x() + 10f, y + (ROW_H - lh) * 0.5f, Math.max(20f, b.width() - 20f), FontRole.UI_REGULAR, 12.5f, theme.muted(), DrawCommand.TextAlign.LEFT, true);
                    y += ROW_H;
                }
            }
        }
    }
}
