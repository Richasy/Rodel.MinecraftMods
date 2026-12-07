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
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Pure-Java frosted GameTest console for MC 26.3's {@code TestInstanceBlockEditScreen}.
 */
public final class TestInstanceBlockView {
    private final TestInstanceBlockState state;
    private final Box root;
    private final TextInput idInput;
    private final TextInput sizeXInput;
    private final TextInput sizeYInput;
    private final TextInput sizeZInput;
    private final StatusWellNode statusWell;
    private final BevelButton saveBtn;
    private final @Nullable BevelButton exportBtn;
    private boolean syncingSize;

    public TestInstanceBlockView(TestInstanceBlockState state, Predicate<String> idValidator) {
        this.state = state;
        this.root = Ui.box()
            .id("test-instance-root")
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
            .id("test-instance-card")
            .widthPercent(1f)
            .maxWidth(720f)
            .column()
            .padding(24f, 20f, 24f, 20f)
            .gap(14f);

        FrostedOrnamentSlab slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_STRUCTURAL_WIREFRAME, ContainerOrnamentPayload.ROLE_HERO)
            .accent(theme -> theme.inGame().testAccept(), theme -> theme.inGame().structureAccent())
            .intensities(0.62f, 0.64f)
            .topCrownBar(true);

        TestInstanceBlockState.Strings s = state.strings();

        Box header = Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(10f).children(
            Ui.icon(IconId.PLAY).iconSize(19f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(s.eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(s.title()).fontRole(FontRole.UI_BOLD).fontSize(20f)
            )
        );

        this.saveBtn = Ui.button(s.saveLabel())
            .id("test-instance-save")
            .leadingIcon(IconId.SAVE)
            .height(34f)
            .grow(1f)
            .minWidth(0f)
            .enabled(state.canSaveOrExport())
            .onClick(state::save);

        this.exportBtn = state.showExportAction()
            ? Ui.button(s.exportLabel())
                .id("test-instance-export")
                .leadingIcon(IconId.OPEN_EXTERNAL)
                .height(34f)
                .grow(1f)
                .minWidth(0f)
                .enabled(state.canSaveOrExport())
                .onClick(state::exportStructure)
            : null;

        this.idInput = Ui.textInput(state.testId())
            .id("test-instance-id")
            .placeholder(s.testIdPlaceholder())
            .maxLength(128)
            .widthPercent(1f)
            .height(36f)
            .onChange(val -> {
                boolean ok = idValidator.test(val);
                state.setTestId(val, ok);
                updateSaveButtons();
            });

        this.statusWell = new StatusWellNode(state);
        statusWell.id("test-instance-status").widthPercent(1f).height(94f);

        this.sizeXInput = Ui.textInput(state.sizeX()).id("test-instance-sx").maxLength(4).grow(1f).minWidth(0f).height(34f).onChange(v -> {
            if (!syncingSize) state.setSizeX(v);
        });
        this.sizeYInput = Ui.textInput(state.sizeY()).id("test-instance-sy").maxLength(4).grow(1f).minWidth(0f).height(34f).onChange(v -> {
            if (!syncingSize) state.setSizeY(v);
        });
        this.sizeZInput = Ui.textInput(state.sizeZ()).id("test-instance-sz").maxLength(4).grow(1f).minWidth(0f).height(34f).onChange(v -> {
            if (!syncingSize) state.setSizeZ(v);
        });

        Box sizeRow = Ui.row().widthPercent(1f).gap(10f).children(
            Ui.row().grow(1f).minWidth(0f).alignItems(FlexAlign.CENTER).gap(6f).children(
                Ui.label("X").fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                sizeXInput
            ),
            Ui.row().grow(1f).minWidth(0f).alignItems(FlexAlign.CENTER).gap(6f).children(
                Ui.label("Y").fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                sizeYInput
            ),
            Ui.row().grow(1f).minWidth(0f).alignItems(FlexAlign.CENTER).gap(6f).children(
                Ui.label("Z").fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                sizeZInput
            )
        );

        SegmentedControl<TestInstanceBlockState.RotationMode> rotSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(TestInstanceBlockState.RotationMode.DEG_0, "0°"),
                SegmentedControl.Item.of(TestInstanceBlockState.RotationMode.DEG_90, "90°"),
                SegmentedControl.Item.of(TestInstanceBlockState.RotationMode.DEG_180, "180°"),
                SegmentedControl.Item.of(TestInstanceBlockState.RotationMode.DEG_270, "270°")
            ),
            state.rotation()
        )
            .id("test-instance-rotation")
            .height(32f)
            .onChange(next -> {
                state.setRotation(next);
                updateSaveButtons();
            });

        Box optionsRow = Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).justifyContent(Justify.SPACE_BETWEEN).gap(12f).children(
            Ui.row().alignItems(FlexAlign.CENTER).gap(10f).children(
                Ui.label(s.rotationLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                rotSeg
            ),
            Ui.row().alignItems(FlexAlign.CENTER).gap(8f).children(
                Ui.label(s.includeEntitiesLabel()).fontRole(FontRole.UI_REGULAR).fontSize(13f),
                Ui.toggle(state.includeEntities()).id("test-instance-entities").onChange(state::setIncludeEntities)
            )
        );

        Box execRow = Ui.row().widthPercent(1f).gap(10f);
        execRow.add(
            Ui.button(s.resetLabel())
                .id("test-instance-reset")
                .leadingIcon(IconId.RESET)
                .height(34f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::reset)
        );
        execRow.add(saveBtn);
        if (exportBtn != null) {
            execRow.add(exportBtn);
        }
        execRow.add(
            Ui.accentButton(s.runLabel())
                .id("test-instance-run")
                .leadingIcon(IconId.PLAY)
                .height(34f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::run)
        );

        Box footer = Ui.row().widthPercent(1f).gap(10f).children(
            Ui.accentButton(s.doneLabel())
                .id("test-instance-done")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::done),
            Ui.button(s.cancelLabel())
                .id("test-instance-cancel")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::cancel)
        );

        card.children(
            slab,
            header,
            Ui.column().widthPercent(1f).gap(5f).children(
                Ui.label(s.testIdLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                idInput
            ),
            Ui.column().widthPercent(1f).gap(5f).children(
                Ui.label(s.statusLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                statusWell
            ),
            Ui.column().widthPercent(1f).gap(5f).children(
                Ui.label(s.sizeLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
                sizeRow
            ),
            optionsRow,
            execRow,
            footer
        );
        root.children(veil, card);
    }

    public Box root() {
        return root;
    }

    public TextInput idInput() {
        return idInput;
    }

    public void syncStatusAndSize() {
        syncingSize = true;
        try {
            if (!sizeXInput.text().equals(state.sizeX())) sizeXInput.text(state.sizeX());
            if (!sizeYInput.text().equals(state.sizeY())) sizeYInput.text(state.sizeY());
            if (!sizeZInput.text().equals(state.sizeZ())) sizeZInput.text(state.sizeZ());
        } finally {
            syncingSize = false;
        }
        FrostedOrnamentSlab.requestRepaint(statusWell);
        updateSaveButtons();
    }

    private void updateSaveButtons() {
        boolean ok = state.canSaveOrExport();
        saveBtn.enabled(ok);
        if (exportBtn != null) {
            exportBtn.enabled(ok);
        }
    }

    private static final class StatusWellNode extends UiNode<StatusWellNode> {
        private final TestInstanceBlockState state;

        StatusWellNode(TestInstanceBlockState state) {
            this.state = state;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            boolean err = state.statusIsError();
            int fill = theme.isHighContrast()
                ? theme.surface()
                : (err
                    ? ColorUtil.withAlpha(theme.semantics().critical(), 0.10f)
                    : ColorUtil.withAlpha(theme.semantics().inputSurface(), 0.72f));
            int border = theme.isHighContrast()
                ? (err ? theme.semantics().critical() : theme.edge())
                : (err ? ColorUtil.withAlpha(theme.semantics().critical(), 0.65f) : ColorUtil.withAlpha(theme.edge(), 0.50f));
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            String raw = state.statusText().isBlank() ? state.strings().waitingStatus() : state.statusText();
            int textCol = err
                ? theme.semantics().critical()
                : (state.statusText().isBlank() ? theme.muted() : theme.ink());

            List<String> lines = raw.lines().toList();
            float y = b.y() + 10f;
            float lh = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, 13f) + 4f;
            for (String line : lines) {
                if (y > b.bottom() - 12f) {
                    break;
                }
                if (!line.isEmpty()) {
                    canvas.text(line, b.x() + 12f, y, Math.max(20f, b.width() - 24f), FontRole.UI_REGULAR, 13f, textCol, DrawCommand.TextAlign.LEFT, true);
                }
                y += lh;
            }
        }
    }
}
