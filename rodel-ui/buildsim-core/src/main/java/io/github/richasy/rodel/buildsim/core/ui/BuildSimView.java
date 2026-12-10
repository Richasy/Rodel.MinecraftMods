package io.github.richasy.rodel.buildsim.core.ui;

import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.grammar.RoofParams;
import io.github.richasy.rodel.buildsim.core.model.BlockCatalogEntry;
import io.github.richasy.rodel.buildsim.core.model.BlockCategory;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BuildClipboard;
import io.github.richasy.rodel.buildsim.core.model.FloorSpec;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.SymmetryMode;
import io.github.richasy.rodel.buildsim.core.tools.BuildTool;
import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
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
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Pure-Java Living Game UI perimeter studio composition for Rodel BuildSim.
 *
 * <p>Combines a sleek left 9-tool hotkey rail, a dual-tab right inspector (contextual tool
 * parameters and 7-domain scene layers), a bottom 9-slot hotbar block palette + action dock, and a
 * searchable modal Block Picker. Enforces strict 90-degree sharp corners, zero hardcoded hex
 * colors, zero nested acrylic blur, and Dark/Light/High-Contrast compliance.
 */
public final class BuildSimView {
    private BuildSimView() {}

    public static Box compose(BuildSimState state, float logicalWidth, float logicalHeight) {
        BuildSimState.Strings s = state.strings();
        boolean compact = logicalWidth < 1040f;
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("buildsim-root")
            .fillSize();

        // 1. Top-left compact architectural header card (site + live selection summary).
        BevelButton backBtn = Ui.iconButton(IconId.ARROW_LEFT, s.get("rodel_buildsim.back_to_walk"))
            .id("buildsim-back")
            .flat(true)
            .frosted(false)
            .size(28f, 28f)
            .shrink(0f)
            .onClick(state::invokeReturnToFirstPerson);

        Label eyebrow = Ui.label(s.get("rodel_buildsim.eyebrow") + " · " + state.backendLabel().get())
            .id("buildsim-eyebrow")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(9.5f)
            .color(UiTheme::muted);

        Label title = Ui.label(s.get("rodel_buildsim.title"))
            .id("buildsim-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(16.5f);

        SiteBox initialBox = state.siteBox().get();
        Badge siteBadge = Ui.badge(formatSiteBadge(initialBox, s), Badge.Tone.NEUTRAL)
            .id("buildsim-site-badge")
            .shrink(0f);

        Label coordsMeta = Ui.label(formatHeaderMeta(state, s))
            .id("buildsim-coords")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::muted);

        Box titleRow = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(backBtn, title, siteBadge);

        SurfacePanel topLeftCard = Ui.panel()
            .id("buildsim-header-card")
            .localBlur(true)
            .topCrownBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_BLUEPRINT_RULER, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(t -> t.containers().cartographyTeal(), t -> t.containers().brassGold())
            .column()
            .absolute()
            .left(14f)
            .top(14f)
            .padding(12f, 8f, 14f, 8f)
            .gap(3f)
            .children(eyebrow, titleRow, coordsMeta);

        // 2. Top-right single-row floating camera, projection, and symmetry toolbar.
        SegmentedControl<BuildSimState.ProjectionMode> projControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildSimState.ProjectionMode.PERSPECTIVE, s.get("rodel_buildsim.proj.perspective")),
                SegmentedControl.Item.of(BuildSimState.ProjectionMode.ORTHOGRAPHIC, s.get("rodel_buildsim.proj.ortho"))
            ),
            state.projectionMode().get()
        )
            .id("buildsim-projection-mode")
            .height(28f)
            .shrink(0f)
            .onChange(mode -> {
                if (!syncing[0] && mode != null) {
                    state.setProjectionMode(mode);
                }
            });

        SegmentedControl<BuildSimState.CameraMode> cameraModeControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildSimState.CameraMode.FREE, s.get("rodel_buildsim.cam.free")),
                SegmentedControl.Item.of(BuildSimState.CameraMode.ORBIT, s.get("rodel_buildsim.cam.orbit"))
            ),
            state.cameraMode().get()
        )
            .id("buildsim-camera-mode")
            .height(28f)
            .shrink(0f)
            .onChange(mode -> {
                if (!syncing[0] && mode != null) {
                    state.setCameraMode(mode);
                }
            });

        SegmentedControl<BuildSimState.CameraPreset> presetControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildSimState.CameraPreset.ISO_THREE_QUARTER, s.get("rodel_buildsim.preset.iso")),
                SegmentedControl.Item.of(BuildSimState.CameraPreset.TOP_PLAN, s.get("rodel_buildsim.preset.top")),
                SegmentedControl.Item.of(BuildSimState.CameraPreset.FRONT_ELEVATION, s.get("rodel_buildsim.preset.front"))
            ),
            state.cameraPreset().get()
        )
            .id("buildsim-camera-preset")
            .height(28f)
            .shrink(0f)
            .onChange(preset -> {
                if (!syncing[0] && preset != null) {
                    state.applyCameraPreset(preset);
                }
            });

        BevelButton symmetryBtn = Ui.button(symmetryButtonLabel(state.symmetryMode().get(), s))
            .id("buildsim-symmetry-cycle")
            .flat(true)
            .frosted(false)
            .height(28f)
            .fontSize(11.5f)
            .horizontalPadding(8f)
            .shrink(0f)
            .onClick(state::cycleSymmetryMode);

        BevelButton aimModeBtn = Ui.button(aimModeButtonLabel(state.aimMode().get(), s))
            .id("buildsim-aim-mode")
            .leadingIcon(IconId.TARGET)
            .tooltip(s.get("rodel_buildsim.tooltip.aim_mode"))
            .flat(state.aimMode().get() != BuildSimState.AimMode.CROSSHAIR)
            .frosted(false)
            .height(28f)
            .fontSize(11.5f)
            .horizontalPadding(8f)
            .shrink(0f)
            .onClick(state::toggleAimMode);

        BevelButton focusBtn = Ui.iconButton(IconId.LOCATE, s.get("rodel_buildsim.tooltip.focus"))
            .id("buildsim-focus-site")
            .flat(true)
            .frosted(false)
            .size(28f, 28f)
            .shrink(0f)
            .onClick(state::invokeFocusSite);

        BevelButton toolboxToggleBtn = Ui.iconButton(IconId.TOOLBOX, s.get("rodel_buildsim.tooltip.toolbox"))
            .id("buildsim-toggle-toolbox")
            .flat(true)
            .frosted(false)
            .size(28f, 28f)
            .shrink(0f)
            .onClick(state::toggleToolbox);

        BevelButton inspectorToggleBtn = Ui.iconButton(IconId.SLIDERS, s.get("rodel_buildsim.tooltip.inspector"))
            .id("buildsim-toggle-inspector")
            .flat(true)
            .frosted(false)
            .size(28f, 28f)
            .shrink(0f)
            .onClick(state::toggleInspector);

        BevelButton walkBtn = Ui.button(s.get("rodel_buildsim.action.walk"))
            .id("buildsim-walk-mode")
            .leadingIcon(IconId.PLAY)
            .flat(true)
            .frosted(false)
            .height(28f)
            .fontSize(11.5f)
            .horizontalPadding(9f)
            .shrink(0f)
            .onClick(state::invokeReturnToFirstPerson);

        SurfacePanel topRightBar = Ui.panel()
            .id("buildsim-toolbar")
            .localBlur(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_STUDIO_DRAFTING, SurfaceOrnamentPayload.ROLE_HEADER)
            .ornamentColors(t -> t.containers().cartographyTeal(), t -> t.containers().brassGold())
            .row()
            .absolute()
            .right(14f)
            .top(14f)
            .padding(5f, 5f, 5f, 5f)
            .alignItems(FlexAlign.CENTER)
            .gap(5f)
            .children(projControl, cameraModeControl, presetControl, aimModeBtn, symmetryBtn, focusBtn, toolboxToggleBtn, inspectorToggleBtn, walkBtn);

        // 3. Sleek Left 9-Tool Hotkey Rail (1..9).
        float sideTop = 92f;
        float sideMaxH = Math.max(240f, logicalHeight - 196f);
        float railW = compact ? 116f : 130f;

        Label toolboxTitle = Ui.label(s.get("rodel_buildsim.toolbox.title"))
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(UiTheme::muted);

        Box toolRailList = Ui.column()
            .id("buildsim-tool-list")
            .widthPercent(1f)
            .gap(3f);

        SurfacePanel leftToolbox = Ui.panel()
            .id("buildsim-toolbox")
            .localBlur(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_STRUCTURAL_WIREFRAME, SurfaceOrnamentPayload.ROLE_SUPPORT)
            .ornamentColors(t -> t.containers().cartographyTeal(), t -> t.containers().brassGold())
            .column()
            .absolute()
            .left(14f)
            .top(sideTop)
            .width(railW)
            .maxHeight(sideMaxH)
            .padding(8f, 8f, 8f, 8f)
            .gap(5f)
            .visible(state.toolboxOpen().get())
            .children(toolboxTitle, toolRailList);

        // 4. Right Dual-Tab Contextual Inspector (Tool Params | Scene Layers).
        float inspectorW = compact ? 266f : 294f;
        SegmentedControl<BuildSimState.InspectorTab> inspectorTabControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildSimState.InspectorTab.TOOL_PARAMS, s.get("rodel_buildsim.tab.params")),
                SegmentedControl.Item.of(BuildSimState.InspectorTab.SCENE_LAYERS, s.get("rodel_buildsim.tab.scene"))
            ),
            state.inspectorTab().get()
        )
            .id("buildsim-inspector-tabs")
            .widthPercent(1f)
            .height(26f)
            .onChange(tab -> {
                if (!syncing[0] && tab != null) {
                    state.setInspectorTab(tab);
                }
            });

        Box inspectorBody = Ui.column()
            .id("buildsim-inspector-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(0f, 0f, 10f, 0f)
            .gap(6f);

        ScrollArea inspectorScroll = Ui.scrollArea()
            .id("buildsim-inspector-scroll")
            .widthPercent(1f)
            .maxHeight(Math.max(160f, sideMaxH - 96f))
            .children(inspectorBody);

        Label previewMetric = Ui.label(formatPreviewMetrics(state, s))
            .id("buildsim-preview-metrics")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f);

        SurfacePanel rightInspector = Ui.panel()
            .id("buildsim-inspector")
            .localBlur(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_ISOMETRIC_CUBE, SurfaceOrnamentPayload.ROLE_SUPPORT)
            .ornamentColors(t -> t.containers().brassGold(), t -> t.containers().cartographyTeal())
            .column()
            .absolute()
            .right(14f)
            .top(sideTop)
            .width(inspectorW)
            .maxHeight(sideMaxH)
            .padding(10f, 9f, 10f, 9f)
            .gap(7f)
            .visible(state.inspectorOpen().get())
            .children(
                inspectorTabControl,
                Ui.divider().widthPercent(1f),
                inspectorScroll,
                Ui.divider().widthPercent(1f),
                previewMetric
            );

        // 5. Bottom 9-Slot Hotbar Block Palette + Studio Action Dock + Hover Telemetry.
        Box hotbarRow = Ui.row()
            .id("buildsim-hotbar-row")
            .alignItems(FlexAlign.CENTER)
            .gap(3f);

        BevelButton openPickerBtn = Ui.button(s.get("rodel_buildsim.action.pick_block"))
            .id("buildsim-open-picker")
            .leadingIcon(IconId.SEARCH)
            .flat(true)
            .frosted(false)
            .height(30f)
            .fontSize(11.5f)
            .horizontalPadding(9f)
            .shrink(0f)
            .onClick(() -> state.openBlockPicker(BuildSimState.PickerTarget.ACTIVE_SLOT));

        BevelButton syncHotbarBtn = Ui.iconButton(IconId.SYNC, s.get("rodel_buildsim.tooltip.sync_hotbar"))
            .id("buildsim-sync-hotbar")
            .flat(true)
            .frosted(false)
            .size(30f, 30f)
            .shrink(0f)
            .onClick(state::invokeSyncHotbarFromPlayer);

        BevelButton commitBtn = Ui.accentButton(s.get("rodel_buildsim.action.commit"))
            .id("buildsim-commit")
            .leadingIcon(IconId.CHECK)
            .frosted(false)
            .height(30f)
            .fontSize(12f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::invokeCommitPreview);

        BevelButton undoBtn = Ui.button(s.get("rodel_buildsim.action.undo"))
            .id("buildsim-undo")
            .leadingIcon(IconId.UNDO)
            .flat(true)
            .frosted(false)
            .height(30f)
            .fontSize(11.5f)
            .horizontalPadding(8f)
            .shrink(0f)
            .onClick(state::invokeUndo);

        BevelButton redoBtn = Ui.button(s.get("rodel_buildsim.action.redo"))
            .id("buildsim-redo")
            .leadingIcon(IconId.REFRESH)
            .flat(true)
            .frosted(false)
            .height(30f)
            .fontSize(11.5f)
            .horizontalPadding(8f)
            .shrink(0f)
            .onClick(state::invokeRedo);

        BevelButton saveBtn = Ui.button(s.get("rodel_buildsim.action.save_abp"))
            .id("buildsim-save-abp")
            .leadingIcon(IconId.SAVE)
            .flat(true)
            .frosted(false)
            .height(30f)
            .fontSize(11.5f)
            .horizontalPadding(8f)
            .shrink(0f)
            .onClick(state::invokeSaveAbp);

        BevelButton restoreBtn = Ui.button(s.get("rodel_buildsim.action.restore"))
            .id("buildsim-restore-site")
            .leadingIcon(IconId.RESET)
            .flat(true)
            .frosted(false)
            .subtleCritical()
            .height(30f)
            .fontSize(11.5f)
            .horizontalPadding(8f)
            .shrink(0f)
            .onClick(state::invokeRestoreSite);

        Box dockMainRow = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(5f)
            .children(hotbarRow, openPickerBtn, syncHotbarBtn, commitBtn, undoBtn, redoBtn, saveBtn, restoreBtn);

        Label statusLabel = Ui.label(formatBottomStatus(state))
            .id("buildsim-status")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(10.5f)
            .color(UiTheme::muted);

        SurfacePanel bottomDock = Ui.panel()
            .id("buildsim-bottom-dock")
            .localBlur(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_BLUEPRINT_RULER, SurfaceOrnamentPayload.ROLE_HEADER)
            .ornamentColors(t -> t.containers().cartographyTeal(), t -> t.containers().brassGold())
            .column()
            .alignItems(FlexAlign.CENTER)
            .padding(9f, 7f, 9f, 7f)
            .gap(4f)
            .children(dockMainRow, statusLabel);

        Box bottomWrap = Ui.row()
            .id("buildsim-bottom-wrap")
            .absolute()
            .left(14f)
            .right(14f)
            .bottom(12f)
            .justifyContent(Justify.CENTER)
            .children(bottomDock);

        // 6. Searchable Block Picker Modal (mounted once so search TextInput preserves focus).
        Label pickerTitle = Ui.label(s.get("rodel_buildsim.picker.title"))
            .fontRole(FontRole.UI_BOLD)
            .fontSize(14f)
            .grow(1f)
            .minWidth(0f);

        Label pickerCountLabel = Ui.label("")
            .id("buildsim-picker-count")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::muted)
            .shrink(0f);

        BevelButton pickerCloseBtn = Ui.iconButton(IconId.CLOSE, s.get("rodel_buildsim.picker.close"))
            .id("buildsim-picker-close")
            .flat(true)
            .frosted(false)
            .size(26f, 26f)
            .shrink(0f)
            .onClick(state::closeBlockPicker);

        Box pickerHeader = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(pickerTitle, pickerCountLabel, pickerCloseBtn);

        TextInput pickerSearch = Ui.searchBox(s.get("rodel_buildsim.picker.search"))
            .id("buildsim-picker-search")
            .widthPercent(1f)
            .height(30f)
            .shrink(0f)
            .text(state.pickerSearchQuery().get())
            .onChange(query -> {
                if (!syncing[0]) {
                    state.setPickerSearchQuery(query);
                }
            });

        Box pickerCategoryRow = Ui.row()
            .id("buildsim-picker-categories")
            .widthPercent(1f)
            .shrink(0f)
            .gap(3f);

        Label pickerHint = Ui.label(s.get("rodel_buildsim.picker.hint"))
            .id("buildsim-picker-hint")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(10f)
            .shrink(0f)
            .color(UiTheme::muted);

        float pickerModalW = Math.min(580f, Math.max(380f, logicalWidth - 64f));
        float pickerModalH = Math.min(436f, Math.max(236f, logicalHeight - 102f));

        ScrollArea pickerScroll = Ui.scrollArea()
            .id("buildsim-picker-scroll")
            .widthPercent(1f)
            .height(Math.max(120f, pickerModalH - 158f))
            .minHeight(100f);

        CatalogGridNode pickerGrid = new CatalogGridNode(pickerScroll, state);
        pickerScroll.children(pickerGrid);

        SurfacePanel blockPickerModal = Ui.panel()
            .id("buildsim-block-picker")
            .localBlur(true)
            .topCrownBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_STUDIO_DRAFTING, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(t -> t.containers().brassGold(), t -> t.containers().cartographyTeal())
            .column()
            .width(pickerModalW)
            .maxHeight(pickerModalH)
            .padding(12f, 10f, 12f, 10f)
            .gap(6f)
            .children(pickerHeader, pickerHint, pickerSearch, pickerCategoryRow, Ui.divider().widthPercent(1f), pickerScroll);

        StratumBreakNode pickerStratumBreak = new StratumBreakNode();

        Box pickerOverlayWrap = Ui.row()
            .id("buildsim-picker-wrap")
            .absolute()
            .left(0f)
            .right(0f)
            .top(12f)
            .bottom(74f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .visible(state.blockPickerOpen().get())
            .children(pickerStratumBreak, blockPickerModal);

        DragGhostNode dragGhostNode = new DragGhostNode(state);
        CrosshairOverlayNode crosshairOverlayNode = new CrosshairOverlayNode(state, logicalWidth, logicalHeight);

        // ---- Reactive sync callbacks ----
        Runnable syncHover = () -> {
            statusLabel.text(formatBottomStatus(state));
            previewMetric.text(formatPreviewMetrics(state, s));
        };

        Runnable syncPicker = () -> {
            boolean open = state.blockPickerOpen().get();
            pickerOverlayWrap.visible(open);
            if (!open) {
                var uiRoot = pickerSearch.root();
                if (uiRoot != null && pickerSearch.isFocused()) {
                    uiRoot.focus(null);
                }
                return;
            }
            pickerTitle.text(formatPickerTitle(state, s));
            if (!pickerSearch.text().equals(state.pickerSearchQuery().get())) {
                syncing[0] = true;
                try {
                    pickerSearch.text(state.pickerSearchQuery().get());
                } finally {
                    syncing[0] = false;
                }
            }
            rebuildPickerCategories(pickerCategoryRow, state, s);
            List<BlockCatalogEntry> filtered = state.filteredCatalog();
            pickerCountLabel.text(s.format("rodel_buildsim.picker.count", filtered.size()));
            if (pickerGrid.setEntries(filtered)) {
                pickerScroll.setScrollY(0f);
            }
        };

        Runnable syncUi = () -> {
            syncing[0] = true;
            try {
                SiteBox box = state.siteBox().get();
                eyebrow.text(s.get("rodel_buildsim.eyebrow") + " · " + state.backendLabel().get());
                siteBadge.text(formatSiteBadge(box, s));
                coordsMeta.text(formatHeaderMeta(state, s));
                projControl.select(state.projectionMode().get());
                cameraModeControl.select(state.cameraMode().get());
                presetControl.select(state.cameraPreset().get());
                inspectorTabControl.select(state.inspectorTab().get());
                symmetryBtn.label(symmetryButtonLabel(state.symmetryMode().get(), s));
                symmetryBtn.role(state.symmetryMode().get() == SymmetryMode.OFF
                    ? BevelButton.Role.STANDARD
                    : BevelButton.Role.ACCENT);
                symmetryBtn.flat(state.symmetryMode().get() == SymmetryMode.OFF);

                boolean crosshairActive = state.aimMode().get() == BuildSimState.AimMode.CROSSHAIR;
                aimModeBtn.label(aimModeButtonLabel(state.aimMode().get(), s));
                aimModeBtn.role(crosshairActive ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD);
                aimModeBtn.flat(!crosshairActive);

                leftToolbox.visible(state.toolboxOpen().get());
                rightInspector.visible(state.inspectorOpen().get());

                int undos = state.undoCount().get();
                int redos = state.redoCount().get();
                undoBtn.label(undos > 0 ? s.get("rodel_buildsim.action.undo") + " (" + undos + ")" : s.get("rodel_buildsim.action.undo"));
                undoBtn.enabled(undos > 0);
                redoBtn.label(redos > 0 ? s.get("rodel_buildsim.action.redo") + " (" + redos + ")" : s.get("rodel_buildsim.action.redo"));
                redoBtn.enabled(redos > 0);

                rebuildToolRail(toolRailList, state, s);
                rebuildHotbar(hotbarRow, state);
                rebuildInspectorBody(inspectorBody, state, s);
                syncHover.run();
                syncPicker.run();
            } finally {
                syncing[0] = false;
            }
        };

        syncUi.run();
        state.bindView(syncUi, syncPicker, syncHover);

        return root.children(topLeftCard, topRightBar, leftToolbox, rightInspector, bottomWrap, pickerOverlayWrap, dragGhostNode, crosshairOverlayNode);
    }

    private static void rebuildToolRail(Box container, BuildSimState state, BuildSimState.Strings s) {
        container.clearChildren();
        BuildTool active = state.activeTool().get();
        List<UiNode<?>> nodes = new ArrayList<>(BuildTool.values().length);
        for (BuildTool tool : BuildTool.values()) {
            nodes.add(new ToolRailItemNode(
                tool,
                iconForTool(tool),
                s.toolLabel(tool),
                tool.shortcut(),
                tool == active,
                () -> state.selectTool(tool)
            ));
        }
        container.children(nodes);
    }

    private static void rebuildHotbar(Box container, BuildSimState state) {
        container.clearChildren();
        List<BlockStateSpec> slots = state.hotbarSlots().get();
        int active = state.activeHotbarSlot().get();
        List<UiNode<?>> nodes = new ArrayList<>(BuildSimState.HOTBAR_SLOT_COUNT);
        for (int i = 0; i < BuildSimState.HOTBAR_SLOT_COUNT; i++) {
            BlockStateSpec spec = i < slots.size() ? slots.get(i) : BlockStateSpec.of("minecraft:stone_bricks");
            int idx = i;
            String name = state.displayNameForBlock(spec.blockId());
            BlockCatalogEntry entry = state.lookupCatalogEntry(spec.blockId());
            Integer swatch = entry != null ? entry.swatchArgb() : null;
            nodes.add(new HotbarSlotNode(
                idx,
                name,
                spec.blockId(),
                swatch,
                idx == active,
                state,
                () -> state.selectHotbarSlot(idx),
                () -> {
                    state.selectHotbarSlot(idx);
                    state.openBlockPicker(BuildSimState.PickerTarget.ACTIVE_SLOT);
                }
            ));
        }
        container.children(nodes);
    }

    private static void rebuildInspectorBody(Box body, BuildSimState state, BuildSimState.Strings s) {
        body.clearChildren();
        if (state.inspectorTab().get() == BuildSimState.InspectorTab.SCENE_LAYERS) {
            buildSceneLayersTab(body, state, s);
            return;
        }
        switch (state.activeTool().get()) {
            case SELECT -> buildSelectInspector(body, state, s);
            case PLACE -> buildPlaceInspector(body, state, s);
            case LINE_WALL -> buildLineWallInspector(body, state, s);
            case BOX -> buildBoxInspector(body, state, s);
            case BRUSH -> buildBrushInspector(body, state, s);
            case EYEDROPPER -> buildEyedropperInspector(body, state, s);
            case COLUMN_GRID -> buildColumnGridInspector(body, state, s);
            case ROOF -> buildRoofInspector(body, state, s);
            case PASTE -> buildPasteInspector(body, state, s);
        }
    }

    private static void buildSceneLayersTab(Box body, BuildSimState state, BuildSimState.Strings s) {
        SiteBox box = state.siteBox().get();
        Label siteTitle = Ui.label(s.get("rodel_buildsim.site.bounds_title"))
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12f);

        Label siteReadout = Ui.label(s.format(
            "rodel_buildsim.site.readout",
            box.sizeX(), box.sizeY(), box.sizeZ(), box.min().y(), box.max().y()
        ))
            .id("buildsim-site-bounds-readout")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::muted);

        int maxX = maxAllowedSpan(box.sizeY(), box.sizeZ());
        int maxY = maxAllowedSpan(box.sizeX(), box.sizeZ());
        int maxZ = maxAllowedSpan(box.sizeX(), box.sizeY());

        Box siteExpandRow1 = Ui.row().widthPercent(1f).gap(4f).children(
            actionChip("buildsim-site-expand-up", s.get("rodel_buildsim.action.site_expand_up"), box.sizeY() < maxY, false, state::invokeExpandSiteUp),
            actionChip("buildsim-site-expand-down", s.get("rodel_buildsim.action.site_expand_down"), box.sizeY() < maxY, false, state::invokeExpandSiteDown),
            actionChip("buildsim-site-expand-out", s.get("rodel_buildsim.action.site_expand_out"), box.sizeX() < maxX || box.sizeZ() < maxZ, false, state::invokeExpandSiteOutward)
        );

        Box siteExpandRow2 = Ui.row().widthPercent(1f).gap(4f).children(
            actionChip("buildsim-site-relocate", s.get("rodel_buildsim.action.site_relocate"), true, true, state::invokeRelocateSiteToPlayer),
            actionChip("buildsim-site-snap-ground", s.get("rodel_buildsim.action.site_snap_ground"), true, false, state::invokeSnapSiteToGround),
            actionChip("buildsim-site-flatten", s.get("rodel_buildsim.action.site_flatten"), true, false, state::invokeFlattenSite)
        );

        Label outlinerTitle = Ui.label(s.get("rodel_buildsim.outliner.title"))
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12f);

        SceneDomain activeDomain = state.selectedDomain().get();
        Map<SceneDomain, Integer> counts = state.domainCounts().get();
        List<UiNode<?>> rows = new ArrayList<>(SceneDomain.values().length);
        for (SceneDomain domain : SceneDomain.values()) {
            rows.add(new DomainRowNode(
                domain,
                s.domainLabel(domain),
                counts.getOrDefault(domain, 0),
                domain == activeDomain,
                () -> state.selectDomain(domain)
            ));
        }

        Label floorsTitle = Ui.label(s.get("rodel_buildsim.floors.title"))
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(UiTheme::muted);

        String activeFloorId = state.selectedFloorId().get();
        List<UiNode<?>> floorButtons = new ArrayList<>();
        for (FloorSpec floor : state.floors().get()) {
            boolean selected = floor.id().equals(activeFloorId);
            floorButtons.add(Ui.button(floor.label())
                .id("buildsim-floor-" + floor.id())
                .role(selected ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .flat(!selected)
                .frosted(false)
                .height(24f)
                .fontSize(11f)
                .horizontalPadding(5f)
                .grow(1f)
                .minWidth(0f)
                .onClick(() -> state.selectFloor(floor.id())));
        }

        body.children(
            siteTitle,
            siteReadout,
            stepperRow("site-x", s.get("rodel_buildsim.site.size_x"), box.sizeX(), SiteBox.MIN_WORKSPACE_SPAN, maxX, 8, v -> state.invokeSetSiteDimensions(v, box.sizeY(), box.sizeZ())),
            stepperRow("site-y", s.get("rodel_buildsim.site.size_y"), box.sizeY(), SiteBox.MIN_WORKSPACE_SPAN, maxY, 8, v -> state.invokeSetSiteDimensions(box.sizeX(), v, box.sizeZ())),
            stepperRow("site-z", s.get("rodel_buildsim.site.size_z"), box.sizeZ(), SiteBox.MIN_WORKSPACE_SPAN, maxZ, 8, v -> state.invokeSetSiteDimensions(box.sizeX(), box.sizeY(), v)),
            siteExpandRow1,
            siteExpandRow2,
            Ui.divider().widthPercent(1f),
            outlinerTitle,
            Ui.column().widthPercent(1f).gap(3f).children(rows),
            Ui.divider().widthPercent(1f),
            floorsTitle,
            Ui.row().widthPercent(1f).gap(4f).children(floorButtons)
        );
    }

    private static int maxAllowedSpan(int otherAxisA, int otherAxisB) {
        long area = Math.max(1L, (long) otherAxisA * (long) otherAxisB);
        int byVolume = (int) Math.min(SiteBox.MAX_WORKSPACE_SPAN, SiteBox.MAX_WORKSPACE_VOLUME / area);
        return Math.max(SiteBox.MIN_WORKSPACE_SPAN, byVolume);
    }

    private static void buildSelectInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        SiteBox sel = state.selectionBox();
        String selText = sel == null
            ? s.get("rodel_buildsim.selection.none")
            : String.format(Locale.ROOT, "%s %d×%d×%d (%d)",
                s.get("rodel_buildsim.selection.prefix"),
                sel.sizeX(), sel.sizeY(), sel.sizeZ(), sel.volume());
        boolean hasSel = sel != null;

        Label selReadout = Ui.label(selText)
            .id("buildsim-selection-readout")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f);

        SegmentedControl<BuildTool.FillStyle> styleSeg = fillStyleControl(
            "buildsim-sel-style", state.selectionFillStyle().get(), s, state::setSelectionFillStyle
        );

        Box opsRow1 = Ui.row().widthPercent(1f).gap(4f).children(
            actionChip("buildsim-sel-fill", s.get("rodel_buildsim.action.fill"), hasSel, true, state::invokeSelectionFill),
            actionChip("buildsim-sel-replace", s.get("rodel_buildsim.action.replace"), hasSel, false, state::invokeSelectionReplace),
            actionChip("buildsim-sel-clear", s.get("rodel_buildsim.action.clear"), hasSel, false, state::invokeSelectionClear)
        );

        Box opsRow2 = Ui.row().widthPercent(1f).gap(4f).children(
            actionChip("buildsim-sel-flatten", s.get("rodel_buildsim.action.flatten"), hasSel, false, state::invokeSelectionFlatten),
            actionChip("buildsim-sel-copy", s.get("rodel_buildsim.action.copy"), hasSel, false, state::invokeSelectionCopy),
            actionChip("buildsim-sel-paste", s.get("rodel_buildsim.action.paste"), state.clipboard().get().isPresent(), false, () -> state.selectTool(BuildTool.PASTE))
        );

        BevelButton clearSelBtn = actionChip("buildsim-sel-reset", s.get("rodel_buildsim.selection.clear_sel"), hasSel, false, state::clearSelection);

        String filterId = state.replaceFilterBlockId().get();
        Box filterRow = Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(4f).children(
            materialPickerRow("replace-filter", s.get("rodel_buildsim.param.replace_filter"), filterId, state, BuildSimState.PickerTarget.REPLACE_FILTER)
                .grow(1f).minWidth(0f),
            Ui.button(s.get("rodel_buildsim.action.clear_filter"))
                .id("buildsim-replace-filter-any")
                .flat(true)
                .frosted(false)
                .height(24f)
                .fontSize(10.5f)
                .horizontalPadding(6f)
                .shrink(0f)
                .onClick(() -> state.setReplaceFilterBlockId(null))
        );

        Box stackDirRow = Ui.row().widthPercent(1f).gap(3f);
        BuildTool.StackDirection curDir = state.stackDirection().get();
        List<UiNode<?>> dirBtns = new ArrayList<>();
        for (BuildTool.StackDirection dir : BuildTool.StackDirection.values()) {
            boolean active = dir == curDir;
            dirBtns.add(Ui.button(dir.label())
                .id("buildsim-stack-dir-" + dir.name().toLowerCase(Locale.ROOT))
                .role(active ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .flat(!active)
                .frosted(false)
                .height(22f)
                .fontSize(10.5f)
                .horizontalPadding(3f)
                .grow(1f)
                .minWidth(0f)
                .onClick(() -> state.setStackDirection(dir)));
        }
        stackDirRow.children(dirBtns);

        body.children(
            selReadout,
            sectionLabel(s.get("rodel_buildsim.param.fill_style")),
            styleSeg,
            opsRow1,
            opsRow2,
            clearSelBtn,
            Ui.divider().widthPercent(1f),
            filterRow,
            toggleRow("keep-props", s.get("rodel_buildsim.param.keep_props"), state.replacePreserveProperties().get(), state::setReplacePreserveProperties),
            Ui.divider().widthPercent(1f),
            sectionLabel(s.get("rodel_buildsim.param.stack_dir")),
            stackDirRow,
            stepperRow("stack-count", s.get("rodel_buildsim.param.stack_count"), state.stackRepeatCount().get(), 1, 16, state::setStackRepeatCount),
            toggleRow("stack-skip-air", s.get("rodel_buildsim.param.skip_air"), state.stackSkipAir().get(), state::setStackSkipAir),
            actionChip("buildsim-sel-stack", s.get("rodel_buildsim.action.stack"), hasSel, false, state::invokeSelectionStack)
        );
    }

    private static void buildPlaceInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        SegmentedControl<BuildTool.PlaceMode> modeSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildTool.PlaceMode.MC_STANDARD, s.get("rodel_buildsim.place.mc")),
                SegmentedControl.Item.of(BuildTool.PlaceMode.CAD_SWAP, s.get("rodel_buildsim.place.cad"))
            ),
            state.placeMode().get()
        )
            .id("buildsim-place-mode")
            .widthPercent(1f)
            .height(26f)
            .onChange(m -> {
                if (m != null) {
                    state.setPlaceMode(m);
                }
            });

        BuildTool.PlaceFacing curFacing = state.placeFacing().get();
        Box facingControl = Ui.column()
            .id("buildsim-place-facing")
            .widthPercent(1f)
            .gap(3f)
            .children(
                Ui.row().widthPercent(1f).gap(3f).children(
                    placeFacingButton(BuildTool.PlaceFacing.AUTO, s.get("rodel_buildsim.facing.auto"), curFacing, state),
                    placeFacingButton(BuildTool.PlaceFacing.UP, s.get("rodel_buildsim.facing.up"), curFacing, state),
                    placeFacingButton(BuildTool.PlaceFacing.DOWN, s.get("rodel_buildsim.facing.down"), curFacing, state)
                ),
                Ui.row().widthPercent(1f).gap(3f).children(
                    placeFacingButton(BuildTool.PlaceFacing.NORTH, s.get("rodel_buildsim.facing.north"), curFacing, state),
                    placeFacingButton(BuildTool.PlaceFacing.EAST, s.get("rodel_buildsim.facing.east"), curFacing, state),
                    placeFacingButton(BuildTool.PlaceFacing.SOUTH, s.get("rodel_buildsim.facing.south"), curFacing, state),
                    placeFacingButton(BuildTool.PlaceFacing.WEST, s.get("rodel_buildsim.facing.west"), curFacing, state)
                )
            );

        SegmentedControl<BuildTool.PlaceHalf> halfSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildTool.PlaceHalf.AUTO, s.get("rodel_buildsim.half.auto")),
                SegmentedControl.Item.of(BuildTool.PlaceHalf.BOTTOM, s.get("rodel_buildsim.half.bottom")),
                SegmentedControl.Item.of(BuildTool.PlaceHalf.TOP, s.get("rodel_buildsim.half.top"))
            ),
            state.placeHalf().get()
        )
            .id("buildsim-place-half")
            .widthPercent(1f)
            .height(26f)
            .onChange(h -> {
                if (h != null) {
                    state.setPlaceHalf(h);
                }
            });

        SegmentedControl<BuildTool.PlaceOpen> openSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildTool.PlaceOpen.CLOSED, s.get("rodel_buildsim.open.closed")),
                SegmentedControl.Item.of(BuildTool.PlaceOpen.OPEN, s.get("rodel_buildsim.open.open"))
            ),
            state.placeOpen().get()
        )
            .id("buildsim-place-open")
            .widthPercent(1f)
            .height(26f)
            .onChange(o -> {
                if (o != null) {
                    state.setPlaceOpen(o);
                }
            });

        body.children(
            hintLabel(s.get("rodel_buildsim.hint.place")).id("buildsim-place-hint"),
            sectionLabel(s.get("rodel_buildsim.param.place_mode")),
            modeSeg,
            sectionLabel(s.get("rodel_buildsim.param.place_facing")),
            facingControl,
            sectionLabel(s.get("rodel_buildsim.param.place_half")),
            halfSeg,
            sectionLabel(s.get("rodel_buildsim.param.place_open")),
            openSeg,
            materialPickerRow("active-block", s.get("rodel_buildsim.param.active_block"), state.activeBlockState().blockId(), state, BuildSimState.PickerTarget.ACTIVE_SLOT),
            Ui.divider().widthPercent(1f),
            symmetrySection(state, s)
        );
    }

    private static BevelButton placeFacingButton(
        BuildTool.PlaceFacing facing,
        String label,
        BuildTool.PlaceFacing current,
        BuildSimState state
    ) {
        boolean active = facing == current;
        return Ui.button(label)
            .id("buildsim-place-facing-" + facing.name().toLowerCase(Locale.ROOT))
            .role(active ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
            .flat(!active)
            .frosted(false)
            .height(24f)
            .fontSize(11f)
            .horizontalPadding(4f)
            .grow(1f)
            .minWidth(0f)
            .onClick(() -> state.setPlaceFacing(facing));
    }

    private static void buildLineWallInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        SegmentedControl<BuildSimState.LineWallMode> modeSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildSimState.LineWallMode.WALL, s.get("rodel_buildsim.mode.wall")),
                SegmentedControl.Item.of(BuildSimState.LineWallMode.LINE, s.get("rodel_buildsim.mode.line"))
            ),
            state.lineWallMode().get()
        )
            .id("buildsim-line-mode")
            .widthPercent(1f)
            .height(26f)
            .onChange(m -> {
                if (m != null) {
                    state.setLineWallMode(m);
                }
            });

        List<UiNode<?>> items = new ArrayList<>();
        items.add(hintLabel(s.get("rodel_buildsim.hint.line_wall")));
        items.add(anchorStatusLabel(state, s));
        items.add(sectionLabel(s.get("rodel_buildsim.param.line_mode")));
        items.add(modeSeg);
        if (state.lineWallMode().get() == BuildSimState.LineWallMode.WALL) {
            items.add(stepperRow("tool-wall-h", s.get("rodel_buildsim.param.wall_height_tool"), state.wallHeight().get(), 1, 24, state::setWallHeight));
        }
        items.add(Ui.divider().widthPercent(1f));
        items.add(symmetrySection(state, s));
        body.children(items);
    }

    private static void buildBoxInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        body.children(
            hintLabel(s.get("rodel_buildsim.hint.box")),
            anchorStatusLabel(state, s),
            sectionLabel(s.get("rodel_buildsim.param.fill_style")),
            fillStyleControl("buildsim-box-style", state.boxFillStyle().get(), s, state::setBoxFillStyle),
            Ui.divider().widthPercent(1f),
            symmetrySection(state, s)
        );
    }

    private static void buildBrushInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        SegmentedControl<BuildTool.BrushShape> shapeSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildTool.BrushShape.SPHERE, s.get("rodel_buildsim.brush.sphere")),
                SegmentedControl.Item.of(BuildTool.BrushShape.CYLINDER, s.get("rodel_buildsim.brush.cylinder")),
                SegmentedControl.Item.of(BuildTool.BrushShape.CUBE, s.get("rodel_buildsim.brush.cube"))
            ),
            state.brushShape().get()
        )
            .id("buildsim-brush-shape")
            .widthPercent(1f)
            .height(26f)
            .onChange(v -> {
                if (v != null) {
                    state.setBrushShape(v);
                }
            });

        SegmentedControl<BuildTool.BrushAction> actionSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildTool.BrushAction.ADD, s.get("rodel_buildsim.brush.add")),
                SegmentedControl.Item.of(BuildTool.BrushAction.CARVE, s.get("rodel_buildsim.brush.carve")),
                SegmentedControl.Item.of(BuildTool.BrushAction.PAINT, s.get("rodel_buildsim.brush.paint")),
                SegmentedControl.Item.of(BuildTool.BrushAction.FLATTEN, s.get("rodel_buildsim.brush.flatten"))
            ),
            state.brushAction().get()
        )
            .id("buildsim-brush-action")
            .widthPercent(1f)
            .height(26f)
            .onChange(v -> {
                if (v != null) {
                    state.setBrushAction(v);
                }
            });

        SegmentedControl<BuildTool.BrushMask> maskSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildTool.BrushMask.ALL, s.get("rodel_buildsim.mask.all")),
                SegmentedControl.Item.of(BuildTool.BrushMask.AIR_ONLY, s.get("rodel_buildsim.mask.air")),
                SegmentedControl.Item.of(BuildTool.BrushMask.SOLID_ONLY, s.get("rodel_buildsim.mask.solid")),
                SegmentedControl.Item.of(BuildTool.BrushMask.TARGET_BLOCK, s.get("rodel_buildsim.mask.target"))
            ),
            state.brushMask().get()
        )
            .id("buildsim-brush-mask")
            .widthPercent(1f)
            .height(26f)
            .onChange(v -> {
                if (v != null) {
                    state.setBrushMask(v);
                }
            });

        List<UiNode<?>> items = new ArrayList<>();
        items.add(hintLabel(s.get("rodel_buildsim.hint.brush")));
        items.add(sectionLabel(s.get("rodel_buildsim.param.brush_shape")));
        items.add(shapeSeg);
        items.add(sectionLabel(s.get("rodel_buildsim.param.brush_action")));
        items.add(actionSeg);
        items.add(stepperRow("brush-radius", s.get("rodel_buildsim.param.brush_radius"), state.brushRadius().get(), 1, 8, state::setBrushRadius));
        items.add(sectionLabel(s.get("rodel_buildsim.param.brush_mask")));
        items.add(maskSeg);
        if (state.brushMask().get() == BuildTool.BrushMask.TARGET_BLOCK) {
            items.add(materialPickerRow(
                "brush-target",
                s.get("rodel_buildsim.param.brush_target"),
                state.brushTargetBlockId().get(),
                state,
                BuildSimState.PickerTarget.BRUSH_TARGET
            ));
        }
        items.add(Ui.divider().widthPercent(1f));
        items.add(symmetrySection(state, s));
        body.children(items);
    }

    private static void buildEyedropperInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        body.children(
            hintLabel(s.get("rodel_buildsim.hint.eyedropper")),
            materialPickerRow("eyedrop-slot", s.get("rodel_buildsim.param.active_block"), state.activeBlockState().blockId(), state, BuildSimState.PickerTarget.ACTIVE_SLOT)
        );
    }

    private static void buildColumnGridInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        ColumnGridParams p = state.columnGridParams().get();
        Label symmetryReadout = Ui.label(formatGridSymmetry(p, s))
            .id("buildsim-symmetry-label")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::muted);

        List<UiNode<?>> items = new ArrayList<>();
        items.add(hintLabel(s.get("rodel_buildsim.hint.column_grid")));
        items.add(symmetryReadout);
        items.add(stepperRow("bays-x", s.get("rodel_buildsim.param.bays_x"), p.baysX(), 1, 8, v -> state.updateColumnGridParams(p.withBaysX(v))));
        items.add(stepperRow("bays-z", s.get("rodel_buildsim.param.bays_z"), p.baysZ(), 1, 8, v -> state.updateColumnGridParams(p.withBaysZ(v))));
        items.add(stepperRow("span-x", s.get("rodel_buildsim.param.span_x"), p.baySpanX(), 2, 10, v -> state.updateColumnGridParams(p.withBaySpanX(v))));
        items.add(stepperRow("span-z", s.get("rodel_buildsim.param.span_z"), p.baySpanZ(), 2, 10, v -> state.updateColumnGridParams(p.withBaySpanZ(v))));
        items.add(stepperRow("wall-h", s.get("rodel_buildsim.param.wall_height"), p.wallHeight(), 2, 16, v -> state.updateColumnGridParams(p.withWallHeight(v))));
        items.add(stepperRow("found-d", s.get("rodel_buildsim.param.foundation_depth"), p.foundationDepth(), 0, 6, v -> state.updateColumnGridParams(p.withFoundationDepth(v))));
        items.add(Ui.divider().widthPercent(1f));
        items.add(toggleRow("plinth", s.get("rodel_buildsim.param.plinth"), p.includePlinth(), v -> state.updateColumnGridParams(p.withIncludePlinth(v))));
        items.add(toggleRow("pbeams", s.get("rodel_buildsim.param.perimeter_beams"), p.includePerimeterBeams(), v -> state.updateColumnGridParams(p.withIncludePerimeterBeams(v))));
        items.add(toggleRow("cbeams", s.get("rodel_buildsim.param.cross_beams"), p.includeCrossBeams(), v -> state.updateColumnGridParams(p.withIncludeCrossBeams(v))));
        items.add(Ui.divider().widthPercent(1f));
        items.add(materialPickerRow("grid-pillar", s.get("rodel_buildsim.mat.pillar"), p.pillarBlockId(), state, BuildSimState.PickerTarget.GRID_PILLAR));
        if (p.includePerimeterBeams() || p.includeCrossBeams()) {
            items.add(materialPickerRow("grid-beam", s.get("rodel_buildsim.mat.beam"), p.beamBlockId(), state, BuildSimState.PickerTarget.GRID_BEAM));
        }
        if (p.includePlinth() || p.foundationDepth() > 0) {
            items.add(materialPickerRow("grid-plinth", s.get("rodel_buildsim.mat.plinth"), p.plinthBlockId(), state, BuildSimState.PickerTarget.GRID_PLINTH));
        }
        body.children(items);
    }

    private static void buildRoofInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        RoofParams r = state.roofParams().get();
        SegmentedControl<RoofParams.RoofStyle> styleSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(RoofParams.RoofStyle.GABLE, s.get("rodel_buildsim.roof.gable")),
                SegmentedControl.Item.of(RoofParams.RoofStyle.HIP, s.get("rodel_buildsim.roof.hip")),
                SegmentedControl.Item.of(RoofParams.RoofStyle.SHED, s.get("rodel_buildsim.roof.shed")),
                SegmentedControl.Item.of(RoofParams.RoofStyle.PYRAMID, s.get("rodel_buildsim.roof.pyramid"))
            ),
            r.style()
        )
            .id("buildsim-roof-style")
            .widthPercent(1f)
            .height(26f)
            .onChange(v -> {
                if (v != null) {
                    state.updateRoofParams(r.withStyle(v));
                }
            });

        Box quickRow = Ui.row().widthPercent(1f).gap(4f).children(
            actionChip("buildsim-roof-align", s.get("rodel_buildsim.action.align_roof"), true, false, state::alignRoofToColumnGrid),
            actionChip("buildsim-roof-rotate", s.get("rodel_buildsim.action.rotate"), true, false, () -> state.updateRoofParams(r.withQuarterTurns(r.quarterTurns() + 1)))
        );

        List<UiNode<?>> items = new ArrayList<>();
        items.add(hintLabel(s.get("rodel_buildsim.hint.roof")));
        items.add(sectionLabel(s.get("rodel_buildsim.param.roof_style")));
        items.add(styleSeg);
        items.add(quickRow);
        items.add(stepperRow("roof-w", s.get("rodel_buildsim.param.roof_width"), r.widthX(), 3, 33, v -> state.updateRoofParams(r.withWidthX(v))));
        items.add(stepperRow("roof-d", s.get("rodel_buildsim.param.roof_depth"), r.depthZ(), 3, 33, v -> state.updateRoofParams(r.withDepthZ(v))));
        items.add(stepperRow("roof-overhang", s.get("rodel_buildsim.param.roof_overhang"), r.overhang(), 0, 2, v -> state.updateRoofParams(r.withOverhang(v))));
        items.add(toggleRow("roof-gable", s.get("rodel_buildsim.param.roof_gable_fill"), r.includeGableFill(), v -> state.updateRoofParams(r.withIncludeGableFill(v))));
        items.add(toggleRow("roof-ridge", s.get("rodel_buildsim.param.roof_ridge_cap"), r.includeRidgeCap(), v -> state.updateRoofParams(r.withIncludeRidgeCap(v))));
        items.add(Ui.divider().widthPercent(1f));
        items.add(materialPickerRow("roof-stair", s.get("rodel_buildsim.mat.roof_stair"), r.roofStairBlockId(), state, BuildSimState.PickerTarget.ROOF_STAIR));
        if (r.includeRidgeCap()) {
            items.add(materialPickerRow("roof-ridge-mat", s.get("rodel_buildsim.mat.roof_ridge"), r.ridgeSlabBlockId(), state, BuildSimState.PickerTarget.ROOF_RIDGE));
        }
        if (r.includeGableFill()) {
            items.add(materialPickerRow("roof-gable-mat", s.get("rodel_buildsim.mat.roof_gable"), r.gableBlockId(), state, BuildSimState.PickerTarget.ROOF_GABLE));
        }
        body.children(items);
    }

    private static void buildPasteInspector(Box body, BuildSimState state, BuildSimState.Strings s) {
        BuildClipboard clip = state.clipboard().get().orElse(null);
        boolean hasClip = clip != null && !clip.isEmpty();
        String clipText = (clip == null || clip.isEmpty())
            ? s.get("rodel_buildsim.clipboard.empty")
            : s.format("rodel_buildsim.clipboard.info",
                clip.sizeX(), clip.sizeY(), clip.sizeZ(), clip.localCells().size(),
                state.pasteQuarterTurns().get() * 90);

        Box transformRow = Ui.row().widthPercent(1f).gap(4f).children(
            actionChip("buildsim-paste-rotate", s.get("rodel_buildsim.action.rotate"), hasClip, false, state::rotatePasteClockwise),
            actionChip("buildsim-paste-flip-x", s.get("rodel_buildsim.action.flip_x"), hasClip, state.pasteFlipX().get(), state::togglePasteFlipX),
            actionChip("buildsim-paste-flip-z", s.get("rodel_buildsim.action.flip_z"), hasClip, state.pasteFlipZ().get(), state::togglePasteFlipZ)
        );

        body.children(
            hintLabel(s.get("rodel_buildsim.hint.paste")),
            Ui.label(clipText).id("buildsim-clipboard-info").fontRole(FontRole.UI_SEMIBOLD).fontSize(11.5f),
            transformRow,
            toggleRow("paste-skip-air", s.get("rodel_buildsim.param.skip_air"), state.pasteSkipAir().get(), state::setPasteSkipAir),
            Ui.divider().widthPercent(1f),
            symmetrySection(state, s)
        );
    }

    private static Box symmetrySection(BuildSimState state, BuildSimState.Strings s) {
        SegmentedControl<SymmetryMode> symSeg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(SymmetryMode.OFF, s.get("rodel_buildsim.symmetry.short.off")),
                SegmentedControl.Item.of(SymmetryMode.MIRROR_X, s.get("rodel_buildsim.symmetry.short.x")),
                SegmentedControl.Item.of(SymmetryMode.MIRROR_Z, s.get("rodel_buildsim.symmetry.short.z")),
                SegmentedControl.Item.of(SymmetryMode.MIRROR_XZ, s.get("rodel_buildsim.symmetry.short.xz"))
            ),
            state.symmetryMode().get()
        )
            .id("buildsim-symmetry-seg")
            .widthPercent(1f)
            .height(26f)
            .onChange(v -> {
                if (v != null) {
                    state.setSymmetryMode(v);
                }
            });

        BevelButton centerBtn = Ui.button(s.get("rodel_buildsim.action.center_symmetry"))
            .id("buildsim-symmetry-center")
            .flat(true)
            .frosted(false)
            .widthPercent(1f)
            .height(24f)
            .fontSize(11f)
            .onClick(state::centerSymmetryOnSite);

        return Ui.column()
            .widthPercent(1f)
            .gap(5f)
            .children(sectionLabel(s.get("rodel_buildsim.param.symmetry")), symSeg, centerBtn);
    }

    private static void rebuildPickerCategories(Box row, BuildSimState state, BuildSimState.Strings s) {
        row.clearChildren();
        BlockCategory active = state.pickerCategory().get();
        List<UiNode<?>> btns = new ArrayList<>(BlockCategory.values().length);
        for (BlockCategory cat : BlockCategory.values()) {
            boolean selected = cat == active;
            btns.add(Ui.button(s.categoryLabel(cat))
                .id("buildsim-cat-" + cat.id())
                .role(selected ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .flat(!selected)
                .frosted(false)
                .height(24f)
                .fontSize(10.5f)
                .horizontalPadding(4f)
                .grow(1f)
                .minWidth(0f)
                .onClick(() -> state.setPickerCategory(cat)));
        }
        row.children(btns);
    }

    private static SegmentedControl<BuildTool.FillStyle> fillStyleControl(
        String id,
        BuildTool.FillStyle current,
        BuildSimState.Strings s,
        Consumer<BuildTool.FillStyle> onChange
    ) {
        return Ui.segmented(
            List.of(
                SegmentedControl.Item.of(BuildTool.FillStyle.SOLID, s.get("rodel_buildsim.style.solid")),
                SegmentedControl.Item.of(BuildTool.FillStyle.WALLS, s.get("rodel_buildsim.style.walls")),
                SegmentedControl.Item.of(BuildTool.FillStyle.HOLLOW, s.get("rodel_buildsim.style.hollow"))
            ),
            current
        )
            .id(id)
            .widthPercent(1f)
            .height(26f)
            .onChange(v -> {
                if (v != null) {
                    onChange.accept(v);
                }
            });
    }

    private static BevelButton actionChip(
        String id,
        String label,
        boolean enabled,
        boolean accent,
        Runnable onClick
    ) {
        return Ui.button(label)
            .id(id)
            .role(accent ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
            .flat(!accent)
            .frosted(false)
            .height(26f)
            .fontSize(11f)
            .horizontalPadding(6f)
            .grow(1f)
            .minWidth(0f)
            .enabled(enabled)
            .onClick(onClick);
    }

    private static Label sectionLabel(String text) {
        return Ui.label(text)
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::muted);
    }

    private static Label hintLabel(String text) {
        return Ui.label(text)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11f)
            .color(UiTheme::muted);
    }

    private static Label anchorStatusLabel(BuildSimState state, BuildSimState.Strings s) {
        BlockPos3i anchor = state.shapeAnchor().get().orElse(null);
        String txt = anchor != null
            ? s.format("rodel_buildsim.anchor.set", anchor.x(), anchor.y(), anchor.z())
            : s.get("rodel_buildsim.anchor.none");
        return Ui.label(txt)
            .id("buildsim-anchor-status")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f);
    }

    private static MaterialPickerRowNode materialPickerRow(
        String key,
        String roleLabel,
        @Nullable String blockId,
        BuildSimState state,
        BuildSimState.PickerTarget target
    ) {
        BlockCatalogEntry entry = state.lookupCatalogEntry(blockId);
        Integer swatch = entry != null ? entry.swatchArgb() : null;
        return new MaterialPickerRowNode(
            "buildsim-mat-" + key,
            roleLabel,
            blockId != null ? blockId : "",
            state.displayNameForBlock(blockId),
            swatch,
            () -> state.openBlockPicker(target)
        );
    }

    private static Box stepperRow(String key, String label, int value, int min, int max, IntConsumer onChange) {
        return stepperRow(key, label, value, min, max, 1, onChange);
    }

    private static Box stepperRow(String key, String label, int value, int min, int max, int step, IntConsumer onChange) {
        int safeStep = Math.max(1, step);
        Label title = Ui.label(label)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .grow(1f)
            .minWidth(0f);

        BevelButton minus = Ui.iconButton(IconId.SUBTRACT, label + " -")
            .id("buildsim-param-" + key + "-dec")
            .flat(true)
            .frosted(false)
            .size(22f, 22f)
            .shrink(0f)
            .enabled(value > min)
            .onClick(() -> onChange.accept(Math.max(min, value - safeStep)));

        Label readout = Ui.label(Integer.toString(value))
            .id("buildsim-param-" + key + "-val")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .width(safeStep > 1 ? 34f : 26f)
            .align(DrawCommand.TextAlign.CENTER)
            .shrink(0f);

        BevelButton plus = Ui.iconButton(IconId.ADD, label + " +")
            .id("buildsim-param-" + key + "-inc")
            .flat(true)
            .frosted(false)
            .size(22f, 22f)
            .shrink(0f)
            .enabled(value < max)
            .onClick(() -> onChange.accept(Math.min(max, value + safeStep)));

        return Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(4f)
            .children(title, minus, readout, plus);
    }

    private static Box toggleRow(String key, String label, boolean checked, Consumer<Boolean> onToggle) {
        Label title = Ui.label(label)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .grow(1f)
            .minWidth(0f);

        ToggleSwitch toggle = Ui.toggle(checked)
            .id("buildsim-toggle-" + key)
            .onChange(onToggle);

        return Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(title, toggle);
    }

    private static IconId iconForTool(BuildTool tool) {
        return switch (tool) {
            case SELECT -> IconId.TARGET;
            case PLACE -> IconId.BOX;
            case LINE_WALL -> IconId.EDIT;
            case BOX -> IconId.GRID;
            case BRUSH -> IconId.SPARKLE;
            case EYEDROPPER -> IconId.LOCATE;
            case COLUMN_GRID -> IconId.LAYOUT;
            case ROOF -> IconId.HOME;
            case PASTE -> IconId.COPY;
        };
    }

    private static String symmetryButtonLabel(SymmetryMode mode, BuildSimState.Strings s) {
        return switch (mode) {
            case OFF -> s.get("rodel_buildsim.symmetry.off");
            case MIRROR_X -> s.get("rodel_buildsim.symmetry.x");
            case MIRROR_Z -> s.get("rodel_buildsim.symmetry.z");
            case MIRROR_XZ -> s.get("rodel_buildsim.symmetry.xz");
        };
    }

    private static String aimModeButtonLabel(BuildSimState.AimMode mode, BuildSimState.Strings s) {
        return mode == BuildSimState.AimMode.CROSSHAIR
            ? s.get("rodel_buildsim.aim.crosshair")
            : s.get("rodel_buildsim.aim.cursor");
    }

    private static String formatPickerTitle(BuildSimState state, BuildSimState.Strings s) {
        String base = s.get("rodel_buildsim.picker.title");
        String target = switch (state.pickerTarget().get()) {
            case ACTIVE_SLOT -> s.format("rodel_buildsim.picker.target_slot", state.activeHotbarSlot().get() + 1);
            case REPLACE_FILTER -> s.get("rodel_buildsim.param.replace_filter");
            case BRUSH_TARGET -> s.get("rodel_buildsim.param.brush_target");
            case GRID_PILLAR -> s.get("rodel_buildsim.mat.pillar");
            case GRID_BEAM -> s.get("rodel_buildsim.mat.beam");
            case GRID_PLINTH -> s.get("rodel_buildsim.mat.plinth");
            case ROOF_STAIR -> s.get("rodel_buildsim.mat.roof_stair");
            case ROOF_RIDGE -> s.get("rodel_buildsim.mat.roof_ridge");
            case ROOF_GABLE -> s.get("rodel_buildsim.mat.roof_gable");
        };
        return base + " · " + target;
    }

    private static String formatSiteBadge(SiteBox box, BuildSimState.Strings s) {
        String base = String.format(Locale.ROOT, "%d×%d×%d", box.sizeX(), box.sizeY(), box.sizeZ());
        return box.isCrossChunk() ? (base + " · " + s.get("rodel_buildsim.badge.cross_chunk")) : base;
    }

    private static String formatGridSymmetry(ColumnGridParams params, BuildSimState.Strings s) {
        String xPart = s.format(params.isOddWidthX() ? "rodel_buildsim.symmetry.odd_x" : "rodel_buildsim.symmetry.even_x", params.totalWidthX());
        String zPart = s.format(params.isOddDepthZ() ? "rodel_buildsim.symmetry.odd_z" : "rodel_buildsim.symmetry.even_z", params.totalDepthZ());
        return xPart + " · " + zPart;
    }

    private static String formatHeaderMeta(BuildSimState state, BuildSimState.Strings s) {
        SiteBox box = state.siteBox().get();
        SiteBox sel = state.selectionBox();
        String base = String.format(
            Locale.ROOT,
            "%s [%d,%d,%d]..[%d,%d,%d]",
            s.get("rodel_buildsim.site.prefix"),
            box.min().x(), box.min().y(), box.min().z(),
            box.max().x(), box.max().y(), box.max().z()
        );
        if (sel != null) {
            return base + String.format(Locale.ROOT, " · %s %d×%d×%d",
                s.get("rodel_buildsim.selection.prefix"), sel.sizeX(), sel.sizeY(), sel.sizeZ());
        }
        return base + " · " + s.toolLabel(state.activeTool().get());
    }

    private static String formatPreviewMetrics(BuildSimState state, BuildSimState.Strings s) {
        int previewCount = state.activePreview().get().proposals().size();
        int conflicts = state.conflictCount().get();
        int committed = state.committedCellCount().get();
        return s.format("rodel_buildsim.metrics.preview", previewCount)
            + " · "
            + s.format("rodel_buildsim.metrics.conflicts", conflicts)
            + " · "
            + s.format("rodel_buildsim.metrics.committed", committed);
    }

    private static String formatBottomStatus(BuildSimState state) {
        String activeName = state.displayNameForBlock(state.activeBlockState().blockId());
        String orient = formatOrientationTag(state, state.strings());
        if (!orient.isEmpty()) {
            activeName = activeName + " [" + orient + "]";
        }
        BlockPos3i hover = state.hoveredBlockPos().get().orElse(null);
        String hoverPart = "";
        if (hover != null) {
            String hLabel = state.hoveredBlockLabel().get();
            hoverPart = hLabel.isBlank()
                ? String.format(Locale.ROOT, " · [%d, %d, %d]", hover.x(), hover.y(), hover.z())
                : String.format(Locale.ROOT, " · [%d, %d, %d] %s", hover.x(), hover.y(), hover.z(), hLabel);
        }
        if (state.aimMode().get() == BuildSimState.AimMode.CROSSHAIR) {
            return activeName + hoverPart + " · " + state.strings().get("rodel_buildsim.crosshair.hint");
        }
        return activeName + hoverPart + " · " + state.statusMessage().get();
    }

    private static String formatOrientationTag(BuildSimState state, BuildSimState.Strings s) {
        BuildTool.PlaceFacing facing = state.placeFacing().get();
        BuildTool.PlaceHalf half = state.placeHalf().get();
        BuildTool.PlaceOpen open = state.placeOpen().get();
        if (facing == BuildTool.PlaceFacing.AUTO
            && half == BuildTool.PlaceHalf.AUTO
            && open == BuildTool.PlaceOpen.CLOSED) {
            return "";
        }
        String fPart = switch (facing) {
            case AUTO -> "";
            case NORTH -> s.get("rodel_buildsim.facing.north");
            case EAST -> s.get("rodel_buildsim.facing.east");
            case SOUTH -> s.get("rodel_buildsim.facing.south");
            case WEST -> s.get("rodel_buildsim.facing.west");
            case UP -> s.get("rodel_buildsim.facing.up");
            case DOWN -> s.get("rodel_buildsim.facing.down");
        };
        String hPart = switch (half) {
            case AUTO -> "";
            case BOTTOM -> s.get("rodel_buildsim.half.bottom");
            case TOP -> s.get("rodel_buildsim.half.top");
        };
        String oPart = open == BuildTool.PlaceOpen.OPEN ? s.get("rodel_buildsim.open.open") : "";
        List<String> parts = new ArrayList<>(3);
        if (!fPart.isEmpty()) {
            parts.add(fPart);
        }
        if (!hPart.isEmpty()) {
            parts.add(hPart);
        }
        if (!oPart.isEmpty()) {
            parts.add(oPart);
        }
        return String.join(" · ", parts);
    }

    // ---- Custom sharp 90-degree interactive studio nodes ----

    private static final class ToolRailItemNode extends UiNode<ToolRailItemNode> {
        private final IconId icon;
        private final String label;
        private final String shortcut;
        private final boolean selected;
        private final Runnable onSelect;

        private ToolRailItemNode(
            BuildTool tool,
            IconId icon,
            String label,
            String shortcut,
            boolean selected,
            Runnable onSelect
        ) {
            this.icon = icon;
            this.label = label;
            this.shortcut = shortcut;
            this.selected = selected;
            this.onSelect = onSelect;
            id("buildsim-tool-" + tool.id());
            widthPercent(1f);
            height(28f);
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 0) {
                onSelect.run();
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
            boolean hc = theme.isHighContrast();
            int bg = selected
                ? (hc ? theme.selectionSurface() : ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.88f : 0.78f))
                : (isHovered()
                    ? (hc ? theme.surfaceHover() : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.76f : 0.62f))
                    : (hc ? theme.surface() : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.28f : 0.22f)));
            int border = selected
                ? (hc ? theme.primary() : ColorUtil.withAlpha(theme.primary(), 0.80f))
                : (hc ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.28f));
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if (selected) {
                Rect bar = new Rect(r.x(), r.y() + 3f, 3f, Math.max(4f, r.height() - 6f));
                int barColor = hc ? theme.selectionInk() : theme.primary();
                canvas.surface(bar, 0f, barColor, barColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            int fg = selected ? theme.selectionInk() : theme.ink();
            int keyFg = selected
                ? (hc ? theme.selectionInk() : ColorUtil.withAlpha(theme.selectionInk(), 0.82f))
                : theme.muted();

            float iconSize = 13f;
            canvas.icon(icon, r.x() + 9f, r.y() + (r.height() - iconSize) * 0.5f, iconSize, fg, selected);

            float textY = r.y() + (r.height() - 12f) * 0.5f;
            canvas.text(
                label,
                r.x() + 26f,
                textY,
                Math.max(16f, r.width() - 48f),
                selected ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR,
                11.5f,
                fg,
                DrawCommand.TextAlign.LEFT,
                false
            );
            canvas.text(
                shortcut,
                r.right() - 20f,
                textY,
                14f,
                FontRole.UI_SEMIBOLD,
                10.5f,
                keyFg,
                DrawCommand.TextAlign.RIGHT,
                false
            );
        }
    }

    private static final class HotbarSlotNode extends UiNode<HotbarSlotNode> {
        private final int slotIndex;
        private final String displayName;
        private final String blockId;
        private final @Nullable Integer swatchArgb;
        private final boolean selected;
        private final BuildSimState state;
        private final Runnable onSelect;
        private final Runnable onOpenPicker;

        private HotbarSlotNode(
            int slotIndex,
            String displayName,
            String blockId,
            @Nullable Integer swatchArgb,
            boolean selected,
            BuildSimState state,
            Runnable onSelect,
            Runnable onOpenPicker
        ) {
            this.slotIndex = slotIndex;
            this.displayName = displayName;
            this.blockId = blockId;
            this.swatchArgb = swatchArgb;
            this.selected = selected;
            this.state = state;
            this.onSelect = onSelect;
            this.onOpenPicker = onOpenPicker;
            id("buildsim-hotbar-slot-" + (slotIndex + 1));
            size(34f, 34f);
            shrink(0f);
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0 || button == 1;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 1 || (button == 0 && clickCount >= 2)) {
                onOpenPicker.run();
                return true;
            }
            if (button == 0) {
                onSelect.run();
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
            boolean hc = theme.isHighContrast();
            boolean dropTarget = state.draggingBlock() != null && state.dragHoverSlot() == slotIndex;
            int bg = (selected || dropTarget)
                ? theme.selectionSurface()
                : (isHovered() ? theme.surfaceHover() : ColorUtil.withAlpha(theme.surface(), hc ? 1f : 0.70f));
            int border = (selected || dropTarget) ? theme.primary() : (hc ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.55f));
            canvas.surface(r, 0f, bg, bg, (selected || dropTarget) ? 2f : 1f, border, BevelStyle.FLAT, 0, 0, 0);

            int swatch = swatchArgb != null ? ColorUtil.setAlpha(swatchArgb, 255) : theme.primary();
            Rect thumbRect = new Rect(r.x() + 8f, r.y() + 7f, 20f, 20f);
            canvas.emit(new DrawCommand.Custom(thumbRect, BlockThumbPayload.EFFECT_ID, new BlockThumbPayload(blockId, swatch)));

            Rect numBg = new Rect(r.x() + 1f, r.y() + 1f, 10f, 10f);
            int badgeBg = selected ? theme.primary() : ColorUtil.withAlpha(theme.surface(), hc ? 1f : 0.88f);
            int badgeFg = selected ? theme.primaryInk() : theme.ink();
            canvas.surface(numBg, 0f, badgeBg, badgeBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.text(
                Integer.toString(slotIndex + 1),
                numBg.x(),
                numBg.y(),
                numBg.width(),
                FontRole.UI_BOLD,
                8.5f,
                badgeFg,
                DrawCommand.TextAlign.CENTER,
                false
            );

            if (isHovered() && state.draggingBlock() == null) {
                ctx.requestTooltip(new TooltipRequest((slotIndex + 1) + ". " + displayName + " (" + blockId + ")", r));
            }
        }
    }

    private static final class MaterialPickerRowNode extends UiNode<MaterialPickerRowNode> {
        private final String roleLabel;
        private final String blockId;
        private final String blockName;
        private final @Nullable Integer swatchArgb;
        private final Runnable onPick;

        private MaterialPickerRowNode(
            String nodeId,
            String roleLabel,
            String blockId,
            String blockName,
            @Nullable Integer swatchArgb,
            Runnable onPick
        ) {
            this.roleLabel = roleLabel;
            this.blockId = blockId;
            this.blockName = blockName;
            this.swatchArgb = swatchArgb;
            this.onPick = onPick;
            id(nodeId);
            widthPercent(1f);
            height(28f);
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 0) {
                onPick.run();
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
            boolean hc = theme.isHighContrast();
            int bg = isHovered()
                ? theme.surfaceHover()
                : (hc ? theme.surface() : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.45f : 0.36f));
            int border = isHovered() ? theme.primary() : (hc ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.40f));
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            int swatch = swatchArgb != null ? ColorUtil.setAlpha(swatchArgb, 255) : theme.muted();
            Rect well = new Rect(r.x() + 5f, r.y() + 4f, 20f, 20f);
            int wellBg = hc ? theme.surface() : ColorUtil.withAlpha(theme.surface(), 0.72f);
            canvas.surface(well, 0f, wellBg, wellBg, 1f, ColorUtil.withAlpha(theme.edge(), 0.50f), BevelStyle.FLAT, 0, 0, 0);
            if (!blockId.isBlank()) {
                Rect thumb = new Rect(well.x() + 2f, well.y() + 2f, 16f, 16f);
                canvas.emit(new DrawCommand.Custom(thumb, BlockThumbPayload.EFFECT_ID, new BlockThumbPayload(blockId, swatch)));
            } else {
                Rect sq = new Rect(well.x() + 4f, well.y() + 4f, 12f, 12f);
                canvas.surface(sq, 0f, swatch, swatch, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            float textY = r.y() + (r.height() - 11.5f) * 0.5f;
            float roleW = Math.min(72f, r.width() * 0.34f);
            canvas.text(roleLabel, r.x() + 30f, textY, roleW, FontRole.UI_SEMIBOLD, 11f, theme.muted(), DrawCommand.TextAlign.LEFT, false);
            canvas.text(
                blockName,
                r.x() + 32f + roleW,
                textY,
                Math.max(20f, r.width() - 52f - roleW),
                FontRole.UI_REGULAR,
                11f,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                false
            );
            canvas.icon(IconId.CHEVRON_RIGHT, r.right() - 16f, r.y() + (r.height() - 11f) * 0.5f, 11f, theme.muted(), false);
        }
    }

    /**
     * Emits a stratum boundary before floating modals so modal chrome always renders above any
     * earlier 3D Minecraft block thumbnails regardless of window size.
     */
    private static final class StratumBreakNode extends UiNode<StratumBreakNode> {
        private StratumBreakNode() {
            id("buildsim-picker-stratum");
            absolute();
            left(0f);
            top(0f);
            size(1f, 1f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            canvas.emit(new DrawCommand.Custom(bounds(), BlockThumbPayload.NEXT_STRATUM_EFFECT_ID, true));
        }
    }

    /**
     * Virtualized 2-column block catalog grid rendering only the visible rows inside
     * {@link ScrollArea}, enabling instant 240 FPS browsing across all 1,100+ vanilla blocks and
     * arbitrarily large modded registries with real 3D Minecraft block thumbnails.
     */
    private static final class CatalogGridNode extends UiNode<CatalogGridNode> {
        private static final int COLS = 2;
        private static final float CARD_H = 38f;
        private static final float GAP_X = 6f;
        private static final float GAP_Y = 5f;
        private static final float ROW_STRIDE = CARD_H + GAP_Y;
        private static final float RIGHT_PAD = 14f;

        private final ScrollArea scrollParent;
        private final BuildSimState state;
        private List<BlockCatalogEntry> entries = List.of();
        private @Nullable BlockCatalogEntry pressedEntry;
        private float downX;
        private float downY;
        private boolean dragging;

        private CatalogGridNode(ScrollArea scrollParent, BuildSimState state) {
            this.scrollParent = scrollParent;
            this.state = state;
            id("buildsim-picker-results");
            widthPercent(1f);
            shrink(0f);
            height(CARD_H);
            minHeight(CARD_H);
        }

        private boolean setEntries(List<BlockCatalogEntry> next) {
            List<BlockCatalogEntry> safe = next != null ? List.copyOf(next) : List.of();
            if (safe.equals(this.entries)) {
                return false;
            }
            this.entries = safe;
            int rows = Math.max(1, (safe.size() + COLS - 1) / COLS);
            float totalH = rows * ROW_STRIDE - GAP_Y;
            float contentH = Math.max(CARD_H, totalH);
            height(contentH);
            minHeight(contentH);
            markLayoutDirty();
            return true;
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        private int hitIndex(float pointerX, float pointerY) {
            Rect r = bounds();
            if (entries.isEmpty() || r.isEmpty() || !r.contains(pointerX, pointerY)) {
                return -1;
            }
            float availW = Math.max(60f, r.width() - RIGHT_PAD);
            float colW = (availW - GAP_X) / COLS;
            float localX = pointerX - r.x();
            float localY = pointerY - r.y();
            if (localX < 0f || localX >= availW || localY < 0f) {
                return -1;
            }
            int row = (int) (localY / ROW_STRIDE);
            float inRowY = localY - row * ROW_STRIDE;
            if (inRowY > CARD_H) {
                return -1;
            }
            int col;
            if (localX <= colW) {
                col = 0;
            } else if (localX >= colW + GAP_X && localX <= colW * 2f + GAP_X) {
                col = 1;
            } else {
                return -1;
            }
            int idx = row * COLS + col;
            return idx >= 0 && idx < entries.size() ? idx : -1;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            if (button != 0 && button != 1) {
                return false;
            }
            int idx = hitIndex(x, y);
            if (idx < 0) {
                return false;
            }
            pressedEntry = entries.get(idx);
            downX = x;
            downY = y;
            dragging = false;
            return true;
        }

        @Override
        public boolean onPointerDrag(float x, float y, int button) {
            if (button != 0 || pressedEntry == null) {
                return false;
            }
            if (!dragging) {
                float dx = x - downX;
                float dy = y - downY;
                if (dx * dx + dy * dy >= 36f) {
                    dragging = true;
                }
            }
            if (dragging) {
                state.updateCatalogDrag(pressedEntry, x, y, hitHotbarSlot(x, y));
                return true;
            }
            return false;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            BlockCatalogEntry entry = pressedEntry;
            boolean wasDragging = dragging;
            pressedEntry = null;
            dragging = false;
            state.clearCatalogDrag();
            if (entry == null) {
                return false;
            }
            if (wasDragging && button == 0) {
                int slot = hitHotbarSlot(x, y);
                if (slot >= 0) {
                    state.assignDraggedBlockToSlot(slot, entry);
                }
                return true;
            }
            if (inside) {
                int idx = hitIndex(x, y);
                BlockCatalogEntry picked = idx >= 0 ? entries.get(idx) : entry;
                if (button == 1) {
                    state.applyPickedBlockAndAdvanceSlot(picked);
                } else {
                    state.applyPickedBlock(picked);
                }
                return true;
            }
            return false;
        }

        private int hitHotbarSlot(float x, float y) {
            var uiRoot = root();
            if (uiRoot == null) {
                return -1;
            }
            for (int i = 0; i < BuildSimState.HOTBAR_SLOT_COUNT; i++) {
                UiNode<?> slotNode = uiRoot.findById("buildsim-hotbar-slot-" + (i + 1));
                if (slotNode != null && slotNode.isVisible() && slotNode.bounds().contains(x, y)) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty() || entries.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            boolean hc = theme.isHighContrast();
            float availW = Math.max(60f, r.width() - RIGHT_PAD);
            float colW = (availW - GAP_X) / COLS;
            int totalRows = (entries.size() + COLS - 1) / COLS;

            Rect clipRect = scrollParent.bounds().isEmpty() ? r : scrollParent.bounds();
            float visTop = Math.max(0f, clipRect.y() - r.y());
            float visBot = Math.min(r.height(), clipRect.bottom() - r.y());
            int firstRow = Math.max(0, (int) Math.floor(visTop / ROW_STRIDE) - 1);
            int lastRow = Math.min(totalRows - 1, (int) Math.ceil(visBot / ROW_STRIDE) + 1);
            int hoveredIdx = (isHovered() && ctx.hasPointer() && clipRect.contains(ctx.pointerX(), ctx.pointerY()))
                ? hitIndex(ctx.pointerX(), ctx.pointerY())
                : -1;
            String activeSlotBlockId = state.pickerTarget().get() == BuildSimState.PickerTarget.ACTIVE_SLOT
                ? state.activeBlockState().blockId()
                : "";

            for (int row = firstRow; row <= lastRow; row++) {
                float cy = r.y() + row * ROW_STRIDE;
                for (int col = 0; col < COLS; col++) {
                    int idx = row * COLS + col;
                    if (idx >= entries.size()) {
                        break;
                    }
                    BlockCatalogEntry entry = entries.get(idx);
                    float cx = r.x() + col * (colW + GAP_X);
                    Rect card = new Rect(cx, cy, colW, CARD_H);
                    boolean hovered = idx == hoveredIdx;
                    boolean equipped = !activeSlotBlockId.isEmpty() && activeSlotBlockId.equals(entry.blockId());

                    int bg = hovered
                        ? (hc ? theme.selectionSurface() : theme.surfaceHover())
                        : (equipped
                            ? (hc ? theme.selectionSurface() : ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.72f : 0.58f))
                            : (hc ? theme.surface() : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.50f : 0.38f)));
                    int border = (hovered || equipped) ? theme.primary() : (hc ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.36f));
                    canvas.surface(card, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
                    if (equipped) {
                        Rect accentBar = new Rect(cx, cy, 3f, CARD_H);
                        canvas.surface(accentBar, 0f, theme.primary(), theme.primary(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    }

                    Rect well = new Rect(cx + 5f, cy + 5f, 28f, 28f);
                    int wellBg = hc ? theme.surface() : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.72f : 0.60f);
                    canvas.surface(well, 0f, wellBg, wellBg, 1f, ColorUtil.withAlpha(theme.edge(), 0.48f), BevelStyle.FLAT, 0, 0, 0);

                    int swatch = ColorUtil.setAlpha(entry.swatchArgb(), 255);
                    Rect thumb = new Rect(well.x() + 2f, well.y() + 2f, 24f, 24f);
                    canvas.emit(new DrawCommand.Custom(thumb, BlockThumbPayload.EFFECT_ID, new BlockThumbPayload(entry.blockId(), swatch)));

                    int fg = ((hovered || equipped) && hc) ? theme.selectionInk() : theme.ink();
                    int subFg = ((hovered || equipped) && hc) ? theme.selectionInk() : theme.muted();
                    float tx = cx + 39f;
                    float tw = Math.max(20f, colW - 46f);
                    canvas.text(entry.displayName(), tx, cy + 6f, tw, FontRole.UI_SEMIBOLD, 11.5f, fg, DrawCommand.TextAlign.LEFT, false);
                    canvas.text(entry.blockId(), tx, cy + 21f, tw, FontRole.UI_REGULAR, 9.5f, subFg, DrawCommand.TextAlign.LEFT, false);
                }
            }
        }
    }

    private static final class DragGhostNode extends UiNode<DragGhostNode> {
        private final BuildSimState state;

        private DragGhostNode(BuildSimState state) {
            this.state = state;
            id("buildsim-drag-ghost");
            absolute();
            left(0f);
            top(0f);
            size(1f, 1f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            BlockCatalogEntry dragged = state.draggingBlock();
            if (dragged == null) {
                return;
            }
            canvas.emit(new DrawCommand.Custom(bounds(), BlockThumbPayload.NEXT_STRATUM_EFFECT_ID, true));
            UiTheme theme = ctx.theme();
            float x = state.dragPointerX() + 10f;
            float y = state.dragPointerY() - 16f;
            Rect card = new Rect(x, y, 138f, 32f);
            int bg = theme.isHighContrast()
                ? theme.selectionSurface()
                : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.94f : 0.92f);
            canvas.surface(card, 0f, bg, bg, 1.5f, theme.primary(), BevelStyle.FLAT, 0, 0, 0);
            int swatch = ColorUtil.setAlpha(dragged.swatchArgb(), 255);
            Rect thumb = new Rect(x + 5f, y + 5f, 22f, 22f);
            canvas.emit(new DrawCommand.Custom(thumb, BlockThumbPayload.EFFECT_ID, new BlockThumbPayload(dragged.blockId(), swatch)));
            int fg = theme.isHighContrast() ? theme.selectionInk() : theme.ink();
            canvas.text(dragged.displayName(), x + 31f, y + 9f, 102f, FontRole.UI_SEMIBOLD, 11f, fg, DrawCommand.TextAlign.LEFT, false);
        }
    }

    private static final class CrosshairOverlayNode extends UiNode<CrosshairOverlayNode> {
        private final BuildSimState state;
        private final float viewportWidth;
        private final float viewportHeight;

        private CrosshairOverlayNode(BuildSimState state, float viewportWidth, float viewportHeight) {
            this.state = state;
            this.viewportWidth = viewportWidth;
            this.viewportHeight = viewportHeight;
            id("buildsim-crosshair");
            absolute();
            left(0f);
            top(0f);
            size(1f, 1f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (state.aimMode().get() != BuildSimState.AimMode.CROSSHAIR
                || state.blockPickerOpen().get()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float cx = Math.round(viewportWidth * 0.5f);
            float cy = Math.round(viewportHeight * 0.5f);
            float gap = 3f;
            float arm = 7f;
            float thick = 2f;
            int outline = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surface(), 0.78f);
            int fill = theme.isHighContrast()
                ? theme.primary()
                : theme.ink();
            int dot = theme.primary();

            // Subtle 1px contrast backing behind each arm for legibility on bright sky and dark stone.
            drawArm(canvas, cx - gap - arm - 1f, cy - thick * 0.5f - 1f, arm + 2f, thick + 2f, outline);
            drawArm(canvas, cx + gap - 1f, cy - thick * 0.5f - 1f, arm + 2f, thick + 2f, outline);
            drawArm(canvas, cx - thick * 0.5f - 1f, cy - gap - arm - 1f, thick + 2f, arm + 2f, outline);
            drawArm(canvas, cx - thick * 0.5f - 1f, cy + gap - 1f, thick + 2f, arm + 2f, outline);

            // Crisp sharp 90-degree crosshair arms with open center gap for sub-voxel slab aiming.
            drawArm(canvas, cx - gap - arm, cy - thick * 0.5f, arm, thick, fill);
            drawArm(canvas, cx + gap, cy - thick * 0.5f, arm, thick, fill);
            drawArm(canvas, cx - thick * 0.5f, cy - gap - arm, thick, arm, fill);
            drawArm(canvas, cx - thick * 0.5f, cy + gap, thick, arm, fill);
            drawArm(canvas, cx - 1f, cy - 1f, 2f, 2f, ColorUtil.withAlpha(dot, 0.90f));
        }

        private static void drawArm(SceneCanvas canvas, float x, float y, float w, float h, int color) {
            canvas.surface(new Rect(x, y, w, h), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    private static final class DomainRowNode extends UiNode<DomainRowNode> {
        private final String label;
        private final int count;
        private final boolean selected;
        private final Runnable onSelect;

        private DomainRowNode(SceneDomain domain, String label, int count, boolean selected, Runnable onSelect) {
            this.label = label;
            this.count = count;
            this.selected = selected;
            this.onSelect = onSelect;
            id("buildsim-domain-" + domain.id());
            widthPercent(1f);
            height(25f);
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return button == 0;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 0) {
                onSelect.run();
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
            boolean hc = theme.isHighContrast();
            int bg = selected
                ? (hc ? theme.selectionSurface() : ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.85f : 0.72f))
                : (isHovered()
                    ? (hc ? theme.surfaceHover() : ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.76f : 0.62f))
                    : (hc ? theme.surface() : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.30f : 0.24f)));
            int border = selected
                ? (hc ? theme.primary() : ColorUtil.withAlpha(theme.primary(), 0.75f))
                : (hc ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.28f));
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if (selected) {
                Rect indicator = new Rect(r.x(), r.y() + 3f, 3f, Math.max(4f, r.height() - 6f));
                int indColor = hc ? theme.selectionInk() : theme.primary();
                canvas.surface(indicator, 0f, indColor, indColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            int labelColor = selected ? theme.selectionInk() : theme.ink();
            int countColor = selected
                ? (hc ? theme.selectionInk() : ColorUtil.withAlpha(theme.selectionInk(), 0.78f))
                : theme.muted();

            float textY = r.y() + (r.height() - 12f) * 0.5f;
            canvas.text(label, r.x() + 10f, textY, Math.max(20f, r.width() - 56f), selected ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR, 11.5f, labelColor, DrawCommand.TextAlign.LEFT, false);
            canvas.text(Integer.toString(count), r.right() - 44f, textY, 34f, FontRole.UI_SEMIBOLD, 11f, countColor, DrawCommand.TextAlign.RIGHT, false);
        }
    }
}
