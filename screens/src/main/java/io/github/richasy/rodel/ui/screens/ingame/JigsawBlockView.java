package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

import java.util.List;

/**
 * Pure-Java architectural workbench for {@code JigsawBlockEditScreen}.
 */
public final class JigsawBlockView {
    private final JigsawBlockState state;
    private final Box root;
    private final TextInput poolInput;
    private final BevelButton generateBtn;
    private final BevelButton doneBtn;

    public JigsawBlockView(JigsawBlockState state) {
        this.state = state;
        this.root = Ui.box()
            .id("jigsaw-block-root")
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
            .id("jigsaw-block-card")
            .widthPercent(1f)
            .maxWidth(760f)
            .heightPercent(0.88f)
            .maxHeight(740f)
            .column()
            .padding(24f, 20f, 24f, 20f)
            .gap(14f);

        FrostedOrnamentSlab slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_STRUCTURAL_WIREFRAME, ContainerOrnamentPayload.ROLE_HERO)
            .accent(theme -> theme.inGame().jigsawAccent(), theme -> theme.containers().purpurViolet())
            .intensities(0.62f, 0.65f)
            .topCrownBar(true);

        JigsawBlockState.Strings s = state.strings();

        Box headerRow = Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(10f).children(
            Ui.icon(IconId.GRID).iconSize(19f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(s.eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(s.title()).fontRole(FontRole.UI_BOLD).fontSize(20f)
            )
        );

        this.generateBtn = Ui.button(s.generateLabel())
            .id("jigsaw-generate")
            .leadingIcon(IconId.SPARKLE)
            .height(34f)
            .minWidth(116f)
            .enabled(state.allIdentifiersValid())
            .onClick(state::generate);

        this.doneBtn = Ui.accentButton(s.doneLabel())
            .id("jigsaw-done")
            .height(36f)
            .grow(1f)
            .minWidth(0f)
            .enabled(state.allIdentifiersValid())
            .onClick(state::done);

        this.poolInput = Ui.textInput(state.pool())
            .id("jigsaw-pool")
            .maxLength(128)
            .widthPercent(1f)
            .height(34f)
            .validator(v -> state.isIdentifierValid(v) ? null : s.invalidIdHint())
            .onChange(v -> {
                state.setPool(v);
                updateActionStates();
            });

        TextInput nameInput = Ui.textInput(state.name())
            .id("jigsaw-name")
            .maxLength(128)
            .widthPercent(1f)
            .height(34f)
            .validator(v -> state.isIdentifierValid(v) ? null : s.invalidIdHint())
            .onChange(v -> {
                state.setName(v);
                updateActionStates();
            });

        TextInput targetInput = Ui.textInput(state.target())
            .id("jigsaw-target")
            .maxLength(128)
            .widthPercent(1f)
            .height(34f)
            .validator(v -> state.isIdentifierValid(v) ? null : s.invalidIdHint())
            .onChange(v -> {
                state.setTarget(v);
                updateActionStates();
            });

        TextInput finalStateInput = Ui.textInput(state.finalState())
            .id("jigsaw-final-state")
            .maxLength(256)
            .widthPercent(1f)
            .height(34f)
            .onChange(state::setFinalState);

        Box connectorsCard = groupBox(Ui.column().widthPercent(1f).gap(10f).children(
            labeledField(s.poolLabel(), poolInput),
            Ui.row().widthPercent(1f).gap(12f).children(
                labeledField(s.nameLabel(), nameInput).grow(1f).minWidth(0f),
                labeledField(s.targetLabel(), targetInput).grow(1f).minWidth(0f)
            ),
            labeledField(s.finalStateLabel(), finalStateInput)
        ));

        Box priorityCol = Ui.column().widthPercent(1f).gap(10f);
        priorityCol.add(Ui.row().widthPercent(1f).gap(12f).children(
            labeledField(
                s.selectionPriorityLabel(),
                Ui.textInput(state.selectionPriority())
                    .id("jigsaw-sel-priority")
                    .maxLength(12)
                    .tooltip(s.selectionPriorityTooltip())
                    .widthPercent(1f)
                    .height(34f)
                    .onChange(state::setSelectionPriority)
            ).grow(1f).minWidth(0f),
            labeledField(
                s.placementPriorityLabel(),
                Ui.textInput(state.placementPriority())
                    .id("jigsaw-place-priority")
                    .maxLength(12)
                    .tooltip(s.placementPriorityTooltip())
                    .widthPercent(1f)
                    .height(34f)
                    .onChange(state::setPlacementPriority)
            ).grow(1f).minWidth(0f)
        ));

        if (state.isVerticalOrientation()) {
            SegmentedControl<JigsawBlockState.JointMode> jointSeg = Ui.segmented(
                List.of(
                    SegmentedControl.Item.of(JigsawBlockState.JointMode.ROLLABLE, s.jointRollable()),
                    SegmentedControl.Item.of(JigsawBlockState.JointMode.ALIGNED, s.jointAligned())
                ),
                state.joint()
            )
                .id("jigsaw-joint")
                .height(32f)
                .onChange(state::setJoint);

            priorityCol.add(Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).justifyContent(Justify.SPACE_BETWEEN).gap(12f).children(
                Ui.label(s.jointLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f).muted(),
                jointSeg
            ));
        }
        Box priorityCard = groupBox(priorityCol);

        // Generation card: Levels slider + Keep Jigsaws toggle + Generate button.
        Slider levelsSlider = Ui.slider(state.levels(), 0.0, 20.0)
            .id("jigsaw-levels")
            .step(1.0)
            .valueFormatter(v -> Integer.toString((int) Math.round(v)))
            .width(210f)
            .onChange(v -> state.setLevels((int) Math.round(v)));

        Box genCard = groupBox(Ui.column().widthPercent(1f).gap(10f).children(
            Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).justifyContent(Justify.SPACE_BETWEEN).gap(12f).children(
                Ui.label(s.levelsLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f).muted(),
                levelsSlider
            ),
            Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).justifyContent(Justify.SPACE_BETWEEN).gap(12f).children(
                Ui.row().alignItems(FlexAlign.CENTER).gap(10f).children(
                    Ui.label(s.keepJigsawsLabel()).fontRole(FontRole.UI_REGULAR).fontSize(13.5f),
                    Ui.toggle(state.keepJigsaws()).id("jigsaw-keep").onChange(state::setKeepJigsaws)
                ),
                generateBtn
            )
        ));

        Box bodyCol = Ui.column().widthPercent(1f).gap(12f).padding(0f, 2f, 10f, 4f).children(
            connectorsCard,
            priorityCard,
            genCard
        );

        ScrollArea scroll = Ui.scrollArea().widthPercent(1f).grow(1f).minHeight(0f);
        scroll.add(bodyCol);

        Box footer = Ui.row().widthPercent(1f).gap(10f).children(
            doneBtn,
            Ui.button(s.cancelLabel())
                .id("jigsaw-cancel")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::cancel)
        );

        card.children(slab, headerRow, scroll, footer);
        root.children(veil, card);
    }

    public Box root() {
        return root;
    }

    public TextInput poolInput() {
        return poolInput;
    }

    private void updateActionStates() {
        boolean valid = state.allIdentifiersValid();
        doneBtn.enabled(valid);
        generateBtn.enabled(valid);
    }

    private static Box labeledField(String label, UiNode<?> field) {
        return Ui.column().widthPercent(1f).gap(5f).children(
            Ui.label(label).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
            field
        );
    }

    private static Box groupBox(UiNode<?> inner) {
        GroupCard c = new GroupCard();
        c.widthPercent(1f).column().padding(14f, 12f, 14f, 14f).children(inner);
        return c;
    }

    private static final class GroupCard extends Box {
        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int fill = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.64f : 0.44f);
            int border = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), 0.42f);
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
