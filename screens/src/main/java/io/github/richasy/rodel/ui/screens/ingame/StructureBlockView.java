package io.github.richasy.rodel.ui.screens.ingame;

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
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Pure-Java architectural engineering workbench for {@code StructureBlockEditScreen}, clearly
 * grouping identity, XYZ spatial offsets/dimensions, rotation/mirror transforms, and integrity/flags.
 */
public final class StructureBlockView {
    private final StructureBlockState state;
    private final Box root;
    private final Box bodyContent;
    private final Box actionFooter;
    private final TextInput nameInput;

    public StructureBlockView(StructureBlockState state) {
        this.state = state;
        this.root = Ui.box()
            .id("structure-block-root")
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
            .id("structure-block-card")
            .widthPercent(1f)
            .maxWidth(780f)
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
            .accent(theme -> theme.inGame().structureAccent(), theme -> theme.containers().beaconCyan())
            .intensities(0.62f, 0.64f)
            .topCrownBar(true);

        StructureBlockState.Strings s = state.strings();

        // Header with Mode segmented selector.
        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(12f);

        Box titleCluster = Ui.row().alignItems(FlexAlign.CENTER).gap(10f).grow(1f).minWidth(0f).children(
            Ui.icon(IconId.BOX).iconSize(19f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(s.eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(s.title()).fontRole(FontRole.UI_BOLD).fontSize(20f)
            )
        );

        SegmentedControl<StructureBlockState.Mode> modeSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(StructureBlockState.Mode.SAVE, s.modeSave()),
                SegmentedControl.Item.of(StructureBlockState.Mode.LOAD, s.modeLoad()),
                SegmentedControl.Item.of(StructureBlockState.Mode.CORNER, s.modeCorner()),
                SegmentedControl.Item.of(StructureBlockState.Mode.DATA, s.modeData())
            ),
            state.mode()
        )
            .id("structure-block-mode")
            .height(34f)
            .shrink(0f)
            .onChange(next -> {
                state.setMode(next);
                rebuildModeBody();
            });

        headerRow.children(titleCluster, modeSeg);

        this.nameInput = Ui.textInput(state.name())
            .id("structure-name-input")
            .maxLength(128)
            .widthPercent(1f)
            .height(36f)
            .onChange(state::setName);

        this.bodyContent = Ui.column()
            .id("structure-body-content")
            .widthPercent(1f)
            .gap(12f)
            .padding(0f, 2f, 10f, 4f);

        ScrollArea scroll = Ui.scrollArea()
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f);
        scroll.add(bodyContent);

        this.actionFooter = Ui.row()
            .id("structure-footer")
            .widthPercent(1f)
            .gap(10f);

        card.children(slab, headerRow, scroll, actionFooter);
        root.children(veil, card);
        rebuildModeBody();
    }

    public Box root() {
        return root;
    }

    public TextInput nameInput() {
        return nameInput;
    }

    public void rebuildModeBody() {
        bodyContent.clearChildren();
        actionFooter.clearChildren();

        StructureBlockState.Strings s = state.strings();
        StructureBlockState.Mode mode = state.mode();

        // Group 1: Identity / Custom Data.
        if (mode == StructureBlockState.Mode.DATA) {
            bodyContent.add(sectionCard(
                s.customDataLabel(),
                Ui.textInput(state.customData())
                    .id("structure-data-input")
                    .maxLength(128)
                    .widthPercent(1f)
                    .height(36f)
                    .onChange(state::setCustomData)
            ));
        } else {
            bodyContent.add(sectionCard(s.nameLabel(), nameInput));
        }

        // Group 2: Spatial Coordinates (SAVE & LOAD).
        if (mode == StructureBlockState.Mode.SAVE || mode == StructureBlockState.Mode.LOAD) {
            Box spatialRows = Ui.column().widthPercent(1f).gap(10f);
            spatialRows.add(xyzRow(
                s.positionLabel(),
                "pos",
                state.posX(), state::setPosX,
                state.posY(), state::setPosY,
                state.posZ(), state::setPosZ
            ));
            if (mode == StructureBlockState.Mode.SAVE) {
                Box sizeGroup = Ui.column().widthPercent(1f).gap(8f).children(
                    xyzRow(
                        s.sizeLabel(),
                        "size",
                        state.sizeX(), state::setSizeX,
                        state.sizeY(), state::setSizeY,
                        state.sizeZ(), state::setSizeZ
                    ),
                    Ui.row().widthPercent(1f).justifyContent(Justify.END).children(
                        Ui.button(s.detectSizeLabel())
                            .id("structure-detect-size")
                            .leadingIcon(IconId.SEARCH)
                            .height(32f)
                            .onClick(state::detectSize)
                    )
                );
                spatialRows.add(sizeGroup);
            }
            if (mode == StructureBlockState.Mode.LOAD) {
                SegmentedControl<StructureBlockState.RotationMode> rotSeg = Ui.segmented(
                    List.of(
                        SegmentedControl.Item.of(StructureBlockState.RotationMode.DEG_0, "0°"),
                        SegmentedControl.Item.of(StructureBlockState.RotationMode.DEG_90, "90°"),
                        SegmentedControl.Item.of(StructureBlockState.RotationMode.DEG_180, "180°"),
                        SegmentedControl.Item.of(StructureBlockState.RotationMode.DEG_270, "270°")
                    ),
                    state.rotation()
                )
                    .id("structure-rotation")
                    .height(32f)
                    .onChange(state::setRotation);

                SegmentedControl<StructureBlockState.MirrorMode> mirSeg = Ui.segmented(
                    List.of(
                        SegmentedControl.Item.of(StructureBlockState.MirrorMode.NONE, "—"),
                        SegmentedControl.Item.of(StructureBlockState.MirrorMode.LEFT_RIGHT, "|"),
                        SegmentedControl.Item.of(StructureBlockState.MirrorMode.FRONT_BACK, "^")
                    ),
                    state.mirror()
                )
                    .id("structure-mirror")
                    .height(32f)
                    .onChange(state::setMirror);

                spatialRows.add(Ui.row().widthPercent(1f).gap(14f).children(
                    Ui.column().grow(1f).minWidth(0f).gap(5f).children(
                        Ui.label(s.rotationLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                        rotSeg
                    ),
                    Ui.column().grow(1f).minWidth(0f).gap(5f).children(
                        Ui.label(s.mirrorLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                        mirSeg
                    )
                ));
            }
            bodyContent.add(sectionCard(s.positionLabel() + " · " + s.sizeLabel(), spatialRows));
        }

        // Group 3: Options & Integrity.
        if (mode == StructureBlockState.Mode.SAVE || mode == StructureBlockState.Mode.LOAD) {
            Box optsCol = Ui.column().widthPercent(1f).gap(10f);
            optsCol.add(toggleRow(s.includeEntitiesLabel(), "structure-entities", state.includeEntities(), state::setIncludeEntities));
            if (mode == StructureBlockState.Mode.SAVE) {
                optsCol.add(toggleRow(s.showAirLabel(), "structure-show-air", state.showAir(), state::setShowAir));
            } else {
                optsCol.add(toggleRow(s.strictLabel(), "structure-strict", state.strict(), state::setStrict));
                optsCol.add(toggleRow(s.showBoundingBoxLabel(), "structure-show-bbox", state.showBoundingBox(), state::setShowBoundingBox));
                optsCol.add(Ui.row().widthPercent(1f).gap(12f).children(
                    Ui.column().grow(1f).minWidth(0f).gap(5f).children(
                        Ui.label(s.integrityLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                        Ui.textInput(state.integrity()).id("structure-integrity").maxLength(15).widthPercent(1f).height(34f).onChange(state::setIntegrity)
                    ),
                    Ui.column().grow(1f).minWidth(0f).gap(5f).children(
                        Ui.label(s.seedLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                        Ui.textInput(state.seed()).id("structure-seed").maxLength(24).widthPercent(1f).height(34f).onChange(state::setSeed)
                    )
                ));
            }
            bodyContent.add(sectionCard(s.integrityLabel(), optsCol));
        }

        // Footer buttons.
        if (mode == StructureBlockState.Mode.SAVE) {
            actionFooter.add(
                Ui.accentButton(s.saveActionLabel())
                    .id("structure-action-save")
                    .leadingIcon(IconId.SAVE)
                    .height(36f)
                    .grow(1f)
                    .minWidth(0f)
                    .onClick(state::saveStructure)
            );
        } else if (mode == StructureBlockState.Mode.LOAD) {
            actionFooter.add(
                Ui.accentButton(s.loadActionLabel())
                    .id("structure-action-load")
                    .leadingIcon(IconId.FOLDER_OPEN)
                    .height(36f)
                    .grow(1f)
                    .minWidth(0f)
                    .onClick(state::loadStructure)
            );
        }

        BevelButton doneBtn = (mode == StructureBlockState.Mode.SAVE || mode == StructureBlockState.Mode.LOAD)
            ? Ui.button(s.doneLabel())
            : Ui.accentButton(s.doneLabel());
        actionFooter.add(
            doneBtn
                .id("structure-done")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::done)
        );
        actionFooter.add(
            Ui.button(s.cancelLabel())
                .id("structure-cancel")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::cancel)
        );
    }

    private static Box sectionCard(String heading, UiNode<?> content) {
        SectionFrameCard card = new SectionFrameCard();
        card.widthPercent(1f).column().padding(14f, 12f, 14f, 14f).gap(8f).children(
            Ui.label(heading).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
            content
        );
        return card;
    }

    private static Box toggleRow(String label, String id, boolean initial, Consumer<Boolean> onChange) {
        return Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(12f)
            .children(
                Ui.label(label).fontRole(FontRole.UI_REGULAR).fontSize(13.5f),
                Ui.toggle(initial).id(id).onChange(onChange)
            );
    }

    private static Box xyzRow(
        String label,
        String idPrefix,
        String xVal, Consumer<String> onX,
        String yVal, Consumer<String> onY,
        String zVal, Consumer<String> onZ
    ) {
        return Ui.column().widthPercent(1f).gap(6f).children(
            Ui.label(label).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
            Ui.row().widthPercent(1f).gap(10f).children(
                axisField("X", theme -> theme.debug().axisX(), idPrefix + "-x", xVal, onX),
                axisField("Y", theme -> theme.debug().axisY(), idPrefix + "-y", yVal, onY),
                axisField("Z", theme -> theme.debug().axisZ(), idPrefix + "-z", zVal, onZ)
            )
        );
    }

    static Box axisField(
        String axis,
        Function<UiTheme, Integer> colorFn,
        String id,
        String value,
        Consumer<String> onChange
    ) {
        return Ui.row().grow(1f).minWidth(0f).alignItems(FlexAlign.CENTER).gap(6f).children(
            new AxisTagNode(axis, colorFn).width(24f).height(34f).shrink(0f),
            Ui.textInput(value).id(id).maxLength(15).grow(1f).minWidth(0f).height(34f).onChange(onChange)
        );
    }

    private static final class AxisTagNode extends UiNode<AxisTagNode> {
        private final String axis;
        private final Function<UiTheme, Integer> colorFn;

        AxisTagNode(String axis, Function<UiTheme, Integer> colorFn) {
            this.axis = axis;
            this.colorFn = colorFn;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int c = colorFn.apply(theme);
            int fill = theme.isHighContrast() ? theme.surface() : ColorUtil.withAlpha(c, 0.16f);
            int border = theme.isHighContrast() ? c : ColorUtil.withAlpha(c, 0.58f);
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            float lh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 12.5f);
            canvas.text(axis, b.x(), b.y() + (b.height() - lh) * 0.5f, b.width(), FontRole.UI_SEMIBOLD, 12.5f, c, DrawCommand.TextAlign.CENTER, false);
        }
    }

    private static final class SectionFrameCard extends Box {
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
