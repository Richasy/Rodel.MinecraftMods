package io.github.richasy.rodel.buildsim.core.ui;

import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridGenerator;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.grammar.GrammarPreview;
import io.github.richasy.rodel.buildsim.core.grammar.RoofGenerator;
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
import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Pure-Java reactive presentation model for the full Rodel BuildSim architectural building studio.
 *
 * <p>Holds zero widget, layout, or Minecraft imports (enforced by ArchUnit).
 */
public final class BuildSimState {
    public static final int HOTBAR_SLOT_COUNT = 9;
    private static final int MAX_RECENT_BLOCKS = 24;

    public enum ProjectionMode {
        PERSPECTIVE,
        ORTHOGRAPHIC
    }

    public enum CameraMode {
        FREE,
        ORBIT
    }

    public enum AimMode {
        /** Free mouse cursor aiming with RMB-drag camera rotation. */
        CURSOR,
        /** Locked center crosshair aiming with direct mouse camera look. */
        CROSSHAIR
    }

    public enum CameraPreset {
        ISO_THREE_QUARTER,
        TOP_PLAN,
        FRONT_ELEVATION
    }

    public enum InspectorTab {
        TOOL_PARAMS,
        SCENE_LAYERS
    }

    public enum LineWallMode {
        WALL,
        LINE
    }

    public enum PickerTarget {
        ACTIVE_SLOT,
        REPLACE_FILTER,
        BRUSH_TARGET,
        GRID_PILLAR,
        GRID_BEAM,
        GRID_PLINTH,
        ROOF_STAIR,
        ROOF_RIDGE,
        ROOF_GABLE
    }

    /**
     * Key-based localized string resolver keeping pure-Java core decoupled from Minecraft i18n.
     */
    public static final class Strings {
        private final Map<String, String> fallbacks;
        private final @Nullable Function<String, @Nullable String> resolver;

        private Strings(Map<String, String> fallbacks, @Nullable Function<String, @Nullable String> resolver) {
            this.fallbacks = Map.copyOf(fallbacks);
            this.resolver = resolver;
        }

        public static Strings englishDefaults() {
            return new Strings(defaultEnglishMap(), null);
        }

        public static Strings withResolver(Function<String, @Nullable String> resolver) {
            Objects.requireNonNull(resolver, "resolver");
            return new Strings(defaultEnglishMap(), resolver);
        }

        public String get(String key) {
            if (resolver != null) {
                String localized = resolver.apply(key);
                if (localized != null && !localized.isBlank() && !localized.equals(key)) {
                    return localized;
                }
            }
            return fallbacks.getOrDefault(key, key);
        }

        public String format(String key, Object... args) {
            String pattern = get(key);
            try {
                return String.format(Locale.ROOT, pattern, args);
            } catch (Exception ex) {
                return pattern;
            }
        }

        public String domainLabel(SceneDomain domain) {
            return get("rodel_buildsim.domain." + domain.id());
        }

        public String toolLabel(BuildTool tool) {
            return get("rodel_buildsim.tool." + tool.id());
        }

        public String categoryLabel(BlockCategory category) {
            return get("rodel_buildsim.category." + category.id());
        }

        private static Map<String, String> defaultEnglishMap() {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("rodel_buildsim.eyebrow", "RODEL BUILDSIM · ARCHITECTURAL STUDIO");
            m.put("rodel_buildsim.title", "Build Simulator");
            m.put("rodel_buildsim.back_to_walk", "Return to First-Person Walk");
            m.put("rodel_buildsim.proj.perspective", "Perspective");
            m.put("rodel_buildsim.proj.ortho", "Ortho");
            m.put("rodel_buildsim.cam.free", "Free");
            m.put("rodel_buildsim.cam.orbit", "Orbit");
            m.put("rodel_buildsim.aim.cursor", "Cursor [Tab]");
            m.put("rodel_buildsim.aim.crosshair", "Crosshair [Tab]");
            m.put("rodel_buildsim.tooltip.aim_mode", "Toggle Crosshair Precision Aim [Tab]");
            m.put("rodel_buildsim.crosshair.hint", "Crosshair Precision · LMB Break · RMB Place · R/Q/E/X State · Tab/Esc Unlock");
            m.put("rodel_buildsim.preset.iso", "Iso");
            m.put("rodel_buildsim.preset.top", "Top");
            m.put("rodel_buildsim.preset.front", "Front");
            m.put("rodel_buildsim.tooltip.focus", "Focus Site Box");
            m.put("rodel_buildsim.tooltip.toolbox", "Toggle Tool Rail");
            m.put("rodel_buildsim.tooltip.inspector", "Toggle Inspector Panel");
            m.put("rodel_buildsim.tooltip.sync_hotbar", "Sync Blocks from Player Hotbar");
            m.put("rodel_buildsim.toolbox.title", "Tools");
            m.put("rodel_buildsim.tab.params", "Tool Params");
            m.put("rodel_buildsim.tab.scene", "Scene Layers");
            m.put("rodel_buildsim.outliner.title", "7-Domain Scene Tree");
            m.put("rodel_buildsim.floors.title", "Floors");
            m.put("rodel_buildsim.site.prefix", "Site");
            m.put("rodel_buildsim.site.bounds_title", "Site Workspace");
            m.put("rodel_buildsim.site.readout", "%d×%d×%d · Y %d..%d");
            m.put("rodel_buildsim.site.size_x", "Width X");
            m.put("rodel_buildsim.site.size_y", "Height Y");
            m.put("rodel_buildsim.site.size_z", "Depth Z");
            m.put("rodel_buildsim.selection.prefix", "Sel");
            m.put("rodel_buildsim.selection.none", "No Selection (LMB Pos1 · Shift+LMB Pos2)");
            m.put("rodel_buildsim.selection.clear_sel", "Clear Sel");
            m.put("rodel_buildsim.badge.cross_chunk", "Cross-Chunk");
            m.put("rodel_buildsim.action.commit", "Commit");
            m.put("rodel_buildsim.action.undo", "Undo");
            m.put("rodel_buildsim.action.redo", "Redo");
            m.put("rodel_buildsim.action.save_abp", "Save ABP");
            m.put("rodel_buildsim.action.restore", "Restore");
            m.put("rodel_buildsim.action.walk", "Walk");
            m.put("rodel_buildsim.action.pick_block", "Blocks [G]");
            m.put("rodel_buildsim.action.fill", "Fill [F]");
            m.put("rodel_buildsim.action.replace", "Replace [H]");
            m.put("rodel_buildsim.action.clear", "Clear [Del]");
            m.put("rodel_buildsim.action.flatten", "Flatten [K]");
            m.put("rodel_buildsim.action.copy", "Copy [Ctrl+C]");
            m.put("rodel_buildsim.action.paste", "Paste [Ctrl+V]");
            m.put("rodel_buildsim.action.stack", "Stack");
            m.put("rodel_buildsim.action.rotate", "Rotate 90° [R]");
            m.put("rodel_buildsim.action.flip_x", "Flip X [X]");
            m.put("rodel_buildsim.action.flip_z", "Flip Z [Z]");
            m.put("rodel_buildsim.action.align_roof", "Snap Roof Over Grid");
            m.put("rodel_buildsim.action.center_symmetry", "Center Axis on Site");
            m.put("rodel_buildsim.action.any_non_air", "Any Non-Air");
            m.put("rodel_buildsim.action.clear_filter", "Any");
            m.put("rodel_buildsim.action.site_expand_up", "Up +16");
            m.put("rodel_buildsim.action.site_expand_down", "Down +8");
            m.put("rodel_buildsim.action.site_expand_out", "Wide +16");
            m.put("rodel_buildsim.action.site_relocate", "Move Here");
            m.put("rodel_buildsim.action.site_snap_ground", "Snap Ground");
            m.put("rodel_buildsim.action.site_flatten", "Flatten Site");
            m.put("rodel_buildsim.metrics.preview", "Preview %d");
            m.put("rodel_buildsim.metrics.conflicts", "Conflicts %d");
            m.put("rodel_buildsim.metrics.committed", "Committed %d");
            m.put("rodel_buildsim.status.hint", "WASD Move · Space/Shift Up/Down · LMB Break · RMB Place/Look · Tab Crosshair · R/Q/E/X State · F7 Walk");
            m.put("rodel_buildsim.status.slot_assigned", "Assigned %s to Slot #%d");
            m.put("rodel_buildsim.status.already_flat", "Target ground area is already flat");
            m.put("rodel_buildsim.status.no_ground_below", "No solid ground found below site");
            m.put("rodel_buildsim.status.already_grounded", "Site Box is already aligned to ground");
            m.put("rodel_buildsim.status.site_limit_reached", "Site Box reached max span or volume limit");
            m.put("rodel_buildsim.symmetry.off", "Sym: Off [M]");
            m.put("rodel_buildsim.symmetry.x", "Sym: X [M]");
            m.put("rodel_buildsim.symmetry.z", "Sym: Z [M]");
            m.put("rodel_buildsim.symmetry.xz", "Sym: XZ [M]");
            m.put("rodel_buildsim.symmetry.short.off", "Off");
            m.put("rodel_buildsim.symmetry.short.x", "X");
            m.put("rodel_buildsim.symmetry.short.z", "Z");
            m.put("rodel_buildsim.symmetry.short.xz", "XZ");
            m.put("rodel_buildsim.symmetry.odd_x", "Odd X (%d)");
            m.put("rodel_buildsim.symmetry.even_x", "Even X (%d)");
            m.put("rodel_buildsim.symmetry.odd_z", "Odd Z (%d)");
            m.put("rodel_buildsim.symmetry.even_z", "Even Z (%d)");

            m.put("rodel_buildsim.tool.select", "Select");
            m.put("rodel_buildsim.tool.place", "Place");
            m.put("rodel_buildsim.tool.line_wall", "Line/Wall");
            m.put("rodel_buildsim.tool.box", "Box");
            m.put("rodel_buildsim.tool.brush", "Brush");
            m.put("rodel_buildsim.tool.eyedropper", "Eyedrop");
            m.put("rodel_buildsim.tool.column_grid", "Col Grid");
            m.put("rodel_buildsim.tool.roof", "Roof");
            m.put("rodel_buildsim.tool.paste", "Paste");

            m.put("rodel_buildsim.hint.select", "LMB sets Pos1 · Short RMB or Shift+LMB sets Pos2 · Use ops below");
            m.put("rodel_buildsim.hint.place", "LMB break · RMB place · R/Q/E/X · Tab aim");
            m.put("rodel_buildsim.param.place_mode", "Mouse Mapping");
            m.put("rodel_buildsim.place.mc", "LMB Break");
            m.put("rodel_buildsim.place.cad", "LMB Place");
            m.put("rodel_buildsim.param.place_facing", "Block Direction [R/E]");
            m.put("rodel_buildsim.param.place_half", "Top / Bottom Half [Q]");
            m.put("rodel_buildsim.param.place_open", "Open State [X]");
            m.put("rodel_buildsim.open.closed", "Closed");
            m.put("rodel_buildsim.open.open", "Open");
            m.put("rodel_buildsim.facing.auto", "Auto");
            m.put("rodel_buildsim.facing.north", "N");
            m.put("rodel_buildsim.facing.east", "E");
            m.put("rodel_buildsim.facing.south", "S");
            m.put("rodel_buildsim.facing.west", "W");
            m.put("rodel_buildsim.facing.up", "Up");
            m.put("rodel_buildsim.facing.down", "Down");
            m.put("rodel_buildsim.half.auto", "Auto");
            m.put("rodel_buildsim.half.bottom", "Bottom");
            m.put("rodel_buildsim.half.top", "Top");
            m.put("rodel_buildsim.hint.line_wall", "Click start point, then click end point to commit");
            m.put("rodel_buildsim.hint.box", "Click corner A, then click corner B to build volume");
            m.put("rodel_buildsim.hint.brush", "LMB applies brush · Short RMB carves/adds · Alt+Wheel changes radius");
            m.put("rodel_buildsim.hint.eyedropper", "Click any block in world to sample into active slot");
            m.put("rodel_buildsim.hint.paste", "Move cursor to anchor · R Rotate · X/Z Flip · LMB/Enter Paste");
            m.put("rodel_buildsim.hint.column_grid", "Shift+LMB sets anchor · Commit to build");
            m.put("rodel_buildsim.hint.roof", "Shift+LMB sets anchor · R rotates · Commit to build");
            m.put("rodel_buildsim.anchor.set", "Anchor [%d, %d, %d] (Click target to finish)");
            m.put("rodel_buildsim.anchor.none", "Click first block to set start anchor");

            m.put("rodel_buildsim.param.fill_style", "Fill Style");
            m.put("rodel_buildsim.style.solid", "Solid");
            m.put("rodel_buildsim.style.walls", "Walls");
            m.put("rodel_buildsim.style.hollow", "Hollow");
            m.put("rodel_buildsim.param.replace_filter", "Filter Block");
            m.put("rodel_buildsim.param.keep_props", "Keep Orientation");
            m.put("rodel_buildsim.param.stack_dir", "Stack Direction");
            m.put("rodel_buildsim.param.stack_count", "Stack Repeat");
            m.put("rodel_buildsim.param.skip_air", "Skip Air");
            m.put("rodel_buildsim.param.line_mode", "Geometry");
            m.put("rodel_buildsim.mode.wall", "Wall");
            m.put("rodel_buildsim.mode.line", "3D Line");
            m.put("rodel_buildsim.param.wall_height_tool", "Wall Height");
            m.put("rodel_buildsim.param.brush_shape", "Brush Shape");
            m.put("rodel_buildsim.brush.sphere", "Sphere");
            m.put("rodel_buildsim.brush.cylinder", "Cylinder");
            m.put("rodel_buildsim.brush.cube", "Cube");
            m.put("rodel_buildsim.param.brush_action", "Action");
            m.put("rodel_buildsim.brush.add", "Add");
            m.put("rodel_buildsim.brush.carve", "Carve");
            m.put("rodel_buildsim.brush.paint", "Paint");
            m.put("rodel_buildsim.brush.flatten", "Flatten");
            m.put("rodel_buildsim.param.brush_radius", "Radius");
            m.put("rodel_buildsim.param.brush_mask", "Mask");
            m.put("rodel_buildsim.mask.all", "All");
            m.put("rodel_buildsim.mask.air", "Air");
            m.put("rodel_buildsim.mask.solid", "Solid");
            m.put("rodel_buildsim.mask.target", "Target");
            m.put("rodel_buildsim.param.brush_target", "Mask Target");
            m.put("rodel_buildsim.param.symmetry", "Mirror Symmetry");
            m.put("rodel_buildsim.param.active_block", "Active Block");

            m.put("rodel_buildsim.param.bays_x", "Bays X");
            m.put("rodel_buildsim.param.bays_z", "Bays Z");
            m.put("rodel_buildsim.param.span_x", "Span X");
            m.put("rodel_buildsim.param.span_z", "Span Z");
            m.put("rodel_buildsim.param.wall_height", "Column Height");
            m.put("rodel_buildsim.param.foundation_depth", "Foundation Depth");
            m.put("rodel_buildsim.param.plinth", "Ground Plinth");
            m.put("rodel_buildsim.param.perimeter_beams", "Perimeter Beams");
            m.put("rodel_buildsim.param.cross_beams", "Cross-Beams");
            m.put("rodel_buildsim.mat.pillar", "Pillar");
            m.put("rodel_buildsim.mat.beam", "Beam");
            m.put("rodel_buildsim.mat.plinth", "Plinth");

            m.put("rodel_buildsim.param.roof_style", "Roof Style");
            m.put("rodel_buildsim.roof.gable", "Gable");
            m.put("rodel_buildsim.roof.hip", "Hip");
            m.put("rodel_buildsim.roof.shed", "Shed");
            m.put("rodel_buildsim.roof.pyramid", "Pyramid");
            m.put("rodel_buildsim.param.roof_width", "Width X");
            m.put("rodel_buildsim.param.roof_depth", "Depth Z");
            m.put("rodel_buildsim.param.roof_overhang", "Overhang");
            m.put("rodel_buildsim.param.roof_gable_fill", "Gable Wall Fill");
            m.put("rodel_buildsim.param.roof_ridge_cap", "Ridge Cap");
            m.put("rodel_buildsim.mat.roof_stair", "Cladding");
            m.put("rodel_buildsim.mat.roof_ridge", "Ridge");
            m.put("rodel_buildsim.mat.roof_gable", "Gable");

            m.put("rodel_buildsim.clipboard.empty", "Clipboard empty · Select region and press Ctrl+C");
            m.put("rodel_buildsim.clipboard.info", "Clipboard %d×%d×%d (%d blocks · %d°)");

            m.put("rodel_buildsim.picker.title", "Block Palette Picker");
            m.put("rodel_buildsim.picker.target_slot", "Slot #%d");
            m.put("rodel_buildsim.picker.hint", "LMB assigns slot (stays open) · RMB fills & advances slot · Drag to 1-9 · Esc closes");
            m.put("rodel_buildsim.picker.search", "Search blocks by name or ID...");
            m.put("rodel_buildsim.picker.close", "Close");
            m.put("rodel_buildsim.picker.count", "%d matches");
            m.put("rodel_buildsim.category.all", "All");
            m.put("rodel_buildsim.category.wood", "Wood");
            m.put("rodel_buildsim.category.stone", "Stone");
            m.put("rodel_buildsim.category.roof", "Roof");
            m.put("rodel_buildsim.category.glass_door", "Glass");
            m.put("rodel_buildsim.category.lighting", "Light");
            m.put("rodel_buildsim.category.nature", "Nature");
            m.put("rodel_buildsim.category.modded", "Modded");
            m.put("rodel_buildsim.category.recent", "Recent");

            m.put("rodel_buildsim.domain.terrain", "Terrain");
            m.put("rodel_buildsim.domain.structures", "Structures");
            m.put("rodel_buildsim.domain.interiors", "Interiors");
            m.put("rodel_buildsim.domain.landscape", "Landscape");
            m.put("rodel_buildsim.domain.circulation", "Circulation");
            m.put("rodel_buildsim.domain.husbandry", "Husbandry");
            m.put("rodel_buildsim.domain.details", "Details");
            return m;
        }
    }

    public interface Actions {
        void onProjectionChanged(ProjectionMode mode);

        default void onCameraModeChanged(CameraMode mode) {}

        default void onAimModeChanged(AimMode mode) {}

        void onCameraPreset(CameraPreset preset);

        void onFocusSite();

        void onCommitActiveTool();

        void onUndo();

        void onRedo();

        void onSaveAbp();

        void onRestoreSite();

        void onReturnToFirstPerson();

        default void onSelectionFill() {}

        default void onSelectionReplace() {}

        default void onSelectionClear() {}

        default void onSelectionFlatten() {}

        default void onSelectionCopy() {}

        default void onSelectionStack() {}

        default void onSyncHotbarFromPlayer() {}

        default void onRequestResizeSite(SiteBox requestedBox, boolean refocusCamera) {}

        default void onRelocateSiteToPlayer() {}

        default void onSnapSiteToGround() {}

        default void onFlattenSite() {}
    }

    private final Strings strings;
    private final Actions actions;

    private final Signal<ProjectionMode> projectionMode = new Signal<>(ProjectionMode.PERSPECTIVE);
    private final Signal<CameraMode> cameraMode = new Signal<>(CameraMode.FREE);
    private final Signal<AimMode> aimMode = new Signal<>(AimMode.CURSOR);
    private final Signal<CameraPreset> cameraPreset = new Signal<>(CameraPreset.ISO_THREE_QUARTER);
    private final Signal<BuildTool> activeTool = new Signal<>(BuildTool.PLACE);
    private final Signal<InspectorTab> inspectorTab = new Signal<>(InspectorTab.TOOL_PARAMS);
    private final Signal<Boolean> toolboxOpen = new Signal<>(true);
    private final Signal<Boolean> inspectorOpen = new Signal<>(true);

    private final Signal<SceneDomain> selectedDomain = new Signal<>(SceneDomain.STRUCTURES);
    private final Signal<String> selectedFloorId = new Signal<>("1F");
    private final Signal<SiteBox> siteBox;
    private final Signal<List<FloorSpec>> floors;

    private final Signal<List<BlockStateSpec>> hotbarSlots;
    private final Signal<Integer> activeHotbarSlot = new Signal<>(0);
    private final Signal<List<BlockCatalogEntry>> blockCatalog = new Signal<>(BlockCatalogEntry.curatedDefaults());
    private final Signal<List<String>> recentBlockIds = new Signal<>(List.of(
        "minecraft:stone_bricks",
        "minecraft:stripped_spruce_log",
        "minecraft:oak_planks",
        "minecraft:deepslate_tile_stairs",
        "minecraft:white_concrete"
    ));
    private final Signal<Boolean> blockPickerOpen = new Signal<>(false);
    private final Signal<PickerTarget> pickerTarget = new Signal<>(PickerTarget.ACTIVE_SLOT);
    private final Signal<BlockCategory> pickerCategory = new Signal<>(BlockCategory.ALL);
    private final Signal<String> pickerSearchQuery = new Signal<>("");

    private final Signal<Optional<BlockPos3i>> selectionPos1 = new Signal<>(Optional.empty());
    private final Signal<Optional<BlockPos3i>> selectionPos2 = new Signal<>(Optional.empty());
    private final Signal<BuildTool.FillStyle> selectionFillStyle = new Signal<>(BuildTool.FillStyle.SOLID);
    private final Signal<String> replaceFilterBlockId = new Signal<>("");
    private final Signal<Boolean> replacePreserveProperties = new Signal<>(true);
    private final Signal<BuildTool.StackDirection> stackDirection = new Signal<>(BuildTool.StackDirection.POS_X);
    private final Signal<Integer> stackRepeatCount = new Signal<>(1);
    private final Signal<Boolean> stackSkipAir = new Signal<>(true);

    private final Signal<Optional<BuildClipboard>> clipboard = new Signal<>(Optional.empty());
    private final Signal<Integer> pasteQuarterTurns = new Signal<>(0);
    private final Signal<Boolean> pasteFlipX = new Signal<>(false);
    private final Signal<Boolean> pasteFlipZ = new Signal<>(false);
    private final Signal<Boolean> pasteSkipAir = new Signal<>(true);

    private final Signal<LineWallMode> lineWallMode = new Signal<>(LineWallMode.WALL);
    private final Signal<BuildTool.PlaceMode> placeMode = new Signal<>(BuildTool.PlaceMode.MC_STANDARD);
    private final Signal<BuildTool.PlaceFacing> placeFacing = new Signal<>(BuildTool.PlaceFacing.AUTO);
    private final Signal<BuildTool.PlaceHalf> placeHalf = new Signal<>(BuildTool.PlaceHalf.AUTO);
    private final Signal<BuildTool.PlaceOpen> placeOpen = new Signal<>(BuildTool.PlaceOpen.CLOSED);
    private final Signal<Integer> wallHeight = new Signal<>(4);
    private final Signal<Optional<BlockPos3i>> shapeAnchor = new Signal<>(Optional.empty());
    private final Signal<BuildTool.FillStyle> boxFillStyle = new Signal<>(BuildTool.FillStyle.HOLLOW);
    private final Signal<BuildTool.BrushShape> brushShape = new Signal<>(BuildTool.BrushShape.SPHERE);
    private final Signal<BuildTool.BrushAction> brushAction = new Signal<>(BuildTool.BrushAction.ADD);
    private final Signal<Integer> brushRadius = new Signal<>(3);
    private final Signal<BuildTool.BrushMask> brushMask = new Signal<>(BuildTool.BrushMask.ALL);
    private final Signal<String> brushTargetBlockId = new Signal<>("");

    private final Signal<SymmetryMode> symmetryMode = new Signal<>(SymmetryMode.OFF);
    private final Signal<Integer> symmetryAxisDoubledX;
    private final Signal<Integer> symmetryAxisDoubledZ;

    private final Signal<ColumnGridParams> columnGridParams;
    private final Signal<RoofParams> roofParams;
    private final Signal<GrammarPreview> activePreview;

    private final Signal<Integer> conflictCount = new Signal<>(0);
    private final Signal<Integer> committedCellCount = new Signal<>(0);
    private final Signal<Integer> undoCount = new Signal<>(0);
    private final Signal<Integer> redoCount = new Signal<>(0);
    private final Signal<String> statusMessage;
    private final Signal<String> backendLabel = new Signal<>("RENDERPEARL");
    private final Signal<Map<SceneDomain, Integer>> domainCounts;
    private final Signal<Optional<BlockPos3i>> hoveredBlockPos = new Signal<>(Optional.empty());
    private final Signal<Optional<BlockPos3i>> hoveredAdjacentPos = new Signal<>(Optional.empty());
    private final Signal<String> hoveredBlockLabel = new Signal<>("");

    private final Signal<Integer> uiVersion = new Signal<>(0);
    private final Signal<Integer> pickerVersion = new Signal<>(0);
    private final Signal<Integer> hoverVersion = new Signal<>(0);
    private final List<AutoCloseable> activeViewBindings = new ArrayList<>(3);

    private Map<String, BlockCatalogEntry> catalogIndex = buildCatalogIndex(BlockCatalogEntry.curatedDefaults());
    private @Nullable BlockCatalogEntry draggingBlock;
    private float dragPointerX;
    private float dragPointerY;
    private int dragHoverSlot = -1;
    private boolean customGridPillar;
    private boolean customGridBeam;
    private boolean customGridPlinth;
    private boolean customRoofStair;
    private boolean customRoofRidge;
    private boolean customRoofGable;

    public BuildSimState(Strings strings, Actions actions, SiteBox initialSiteBox, BlockPos3i initialOrigin) {
        this.strings = Objects.requireNonNull(strings, "strings");
        this.actions = Objects.requireNonNull(actions, "actions");
        this.siteBox = new Signal<>(Objects.requireNonNull(initialSiteBox, "initialSiteBox"));
        this.floors = new Signal<>(FloorSpec.defaultFloors(initialOrigin.y(), initialSiteBox.min().y(), initialSiteBox.max().y()));
        this.hotbarSlots = new Signal<>(defaultHotbarSlots());

        String initialBlockId = activeBlockState().blockId();
        ColumnGridParams gridDefaults = ColumnGridParams.neutralAt(Objects.requireNonNull(initialOrigin, "initialOrigin"), initialBlockId);
        this.columnGridParams = new Signal<>(gridDefaults);
        RoofParams roofDefaults = RoofParams.neutralAt(initialOrigin.offset(0, gridDefaults.wallHeight(), 0), initialBlockId)
            .withWidthX(gridDefaults.totalWidthX())
            .withDepthZ(gridDefaults.totalDepthZ());
        this.roofParams = new Signal<>(roofDefaults);
        this.activePreview = new Signal<>(GrammarPreview.empty(BuildTool.PLACE.id(), initialSiteBox));

        this.symmetryAxisDoubledX = new Signal<>(initialSiteBox.min().x() + initialSiteBox.max().x());
        this.symmetryAxisDoubledZ = new Signal<>(initialSiteBox.min().z() + initialSiteBox.max().z());
        this.statusMessage = new Signal<>(strings.get("rodel_buildsim.status.hint"));

        Map<SceneDomain, Integer> initialCounts = new EnumMap<>(SceneDomain.class);
        for (SceneDomain d : SceneDomain.values()) {
            initialCounts.put(d, 0);
        }
        this.domainCounts = new Signal<>(Map.copyOf(initialCounts));
    }

    private static List<BlockStateSpec> defaultHotbarSlots() {
        return List.of(
            BlockStateSpec.of("minecraft:stone_bricks"),
            BlockStateSpec.of("minecraft:stripped_spruce_log"),
            BlockStateSpec.of("minecraft:spruce_log"),
            BlockStateSpec.of("minecraft:oak_planks"),
            BlockStateSpec.of("minecraft:spruce_planks"),
            BlockStateSpec.of("minecraft:deepslate_tile_stairs"),
            BlockStateSpec.of("minecraft:deepslate_tile_slab"),
            BlockStateSpec.of("minecraft:white_concrete"),
            BlockStateSpec.of("minecraft:glass_pane")
        );
    }

    private static Map<String, BlockCatalogEntry> buildCatalogIndex(List<BlockCatalogEntry> entries) {
        Map<String, BlockCatalogEntry> idx = new HashMap<>(entries.size() * 2);
        for (BlockCatalogEntry e : entries) {
            idx.putIfAbsent(e.blockId(), e);
        }
        return idx;
    }

    public Strings strings() { return strings; }
    public Signal<ProjectionMode> projectionMode() { return projectionMode; }
    public Signal<CameraMode> cameraMode() { return cameraMode; }
    public Signal<AimMode> aimMode() { return aimMode; }
    public Signal<CameraPreset> cameraPreset() { return cameraPreset; }
    public Signal<BuildTool> activeTool() { return activeTool; }
    public Signal<InspectorTab> inspectorTab() { return inspectorTab; }
    public Signal<Boolean> toolboxOpen() { return toolboxOpen; }
    public Signal<Boolean> inspectorOpen() { return inspectorOpen; }
    public Signal<SceneDomain> selectedDomain() { return selectedDomain; }
    public Signal<String> selectedFloorId() { return selectedFloorId; }
    public Signal<SiteBox> siteBox() { return siteBox; }
    public Signal<List<FloorSpec>> floors() { return floors; }
    public Signal<List<BlockStateSpec>> hotbarSlots() { return hotbarSlots; }
    public Signal<Integer> activeHotbarSlot() { return activeHotbarSlot; }
    public Signal<List<BlockCatalogEntry>> blockCatalog() { return blockCatalog; }
    public Signal<List<String>> recentBlockIds() { return recentBlockIds; }
    public Signal<Boolean> blockPickerOpen() { return blockPickerOpen; }
    public Signal<PickerTarget> pickerTarget() { return pickerTarget; }
    public Signal<BlockCategory> pickerCategory() { return pickerCategory; }
    public Signal<String> pickerSearchQuery() { return pickerSearchQuery; }
    public Signal<Optional<BlockPos3i>> selectionPos1() { return selectionPos1; }
    public Signal<Optional<BlockPos3i>> selectionPos2() { return selectionPos2; }
    public Signal<BuildTool.FillStyle> selectionFillStyle() { return selectionFillStyle; }
    public Signal<String> replaceFilterBlockId() { return replaceFilterBlockId; }
    public Signal<Boolean> replacePreserveProperties() { return replacePreserveProperties; }
    public Signal<BuildTool.StackDirection> stackDirection() { return stackDirection; }
    public Signal<Integer> stackRepeatCount() { return stackRepeatCount; }
    public Signal<Boolean> stackSkipAir() { return stackSkipAir; }
    public Signal<Optional<BuildClipboard>> clipboard() { return clipboard; }
    public Signal<Integer> pasteQuarterTurns() { return pasteQuarterTurns; }
    public Signal<Boolean> pasteFlipX() { return pasteFlipX; }
    public Signal<Boolean> pasteFlipZ() { return pasteFlipZ; }
    public Signal<Boolean> pasteSkipAir() { return pasteSkipAir; }
    public Signal<LineWallMode> lineWallMode() { return lineWallMode; }
    public Signal<BuildTool.PlaceMode> placeMode() { return placeMode; }
    public Signal<BuildTool.PlaceFacing> placeFacing() { return placeFacing; }
    public Signal<BuildTool.PlaceHalf> placeHalf() { return placeHalf; }
    public Signal<BuildTool.PlaceOpen> placeOpen() { return placeOpen; }
    public Signal<Integer> wallHeight() { return wallHeight; }
    public Signal<Optional<BlockPos3i>> shapeAnchor() { return shapeAnchor; }
    public Signal<BuildTool.FillStyle> boxFillStyle() { return boxFillStyle; }
    public Signal<BuildTool.BrushShape> brushShape() { return brushShape; }
    public Signal<BuildTool.BrushAction> brushAction() { return brushAction; }
    public Signal<Integer> brushRadius() { return brushRadius; }
    public Signal<BuildTool.BrushMask> brushMask() { return brushMask; }
    public Signal<String> brushTargetBlockId() { return brushTargetBlockId; }
    public Signal<SymmetryMode> symmetryMode() { return symmetryMode; }
    public Signal<Integer> symmetryAxisDoubledX() { return symmetryAxisDoubledX; }
    public Signal<Integer> symmetryAxisDoubledZ() { return symmetryAxisDoubledZ; }
    public Signal<ColumnGridParams> columnGridParams() { return columnGridParams; }
    public Signal<RoofParams> roofParams() { return roofParams; }
    public Signal<GrammarPreview> activePreview() { return activePreview; }
    public Signal<Integer> conflictCount() { return conflictCount; }
    public Signal<Integer> committedCellCount() { return committedCellCount; }
    public Signal<Integer> undoCount() { return undoCount; }
    public Signal<Integer> redoCount() { return redoCount; }
    public Signal<String> statusMessage() { return statusMessage; }
    public Signal<String> backendLabel() { return backendLabel; }
    public Signal<Map<SceneDomain, Integer>> domainCounts() { return domainCounts; }
    public Signal<Optional<BlockPos3i>> hoveredBlockPos() { return hoveredBlockPos; }
    public Signal<Optional<BlockPos3i>> hoveredAdjacentPos() { return hoveredAdjacentPos; }
    public Signal<String> hoveredBlockLabel() { return hoveredBlockLabel; }
    public Signal<Integer> uiVersion() { return uiVersion; }
    public Signal<Integer> pickerVersion() { return pickerVersion; }
    public Signal<Integer> hoverVersion() { return hoverVersion; }

    public @Nullable BlockCatalogEntry draggingBlock() { return draggingBlock; }
    public float dragPointerX() { return dragPointerX; }
    public float dragPointerY() { return dragPointerY; }
    public int dragHoverSlot() { return dragHoverSlot; }

    public void updateCatalogDrag(BlockCatalogEntry entry, float x, float y, int hoverSlot) {
        this.draggingBlock = entry;
        this.dragPointerX = x;
        this.dragPointerY = y;
        this.dragHoverSlot = hoverSlot;
    }

    public void clearCatalogDrag() {
        this.draggingBlock = null;
        this.dragHoverSlot = -1;
    }

    public BlockStateSpec activeBlockState() {
        List<BlockStateSpec> slots = hotbarSlots.get();
        int idx = Math.max(0, Math.min(slots.size() - 1, activeHotbarSlot.get()));
        return slots.get(idx);
    }

    public @Nullable SiteBox selectionBox() {
        BlockPos3i p1 = selectionPos1.get().orElse(null);
        BlockPos3i p2 = selectionPos2.get().orElse(null);
        if (p1 == null || p2 == null) {
            return null;
        }
        return new SiteBox(p1, p2);
    }

    public @Nullable BlockCatalogEntry lookupCatalogEntry(@Nullable String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return null;
        }
        return catalogIndex.get(blockId);
    }

    public String displayNameForBlock(@Nullable String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return strings.get("rodel_buildsim.action.any_non_air");
        }
        BlockCatalogEntry entry = catalogIndex.get(blockId);
        if (entry != null) {
            return entry.displayName();
        }
        int colon = blockId.indexOf(':');
        return colon >= 0 ? blockId.substring(colon + 1) : blockId;
    }

    public int swatchForBlock(@Nullable String blockId, int fallbackArgb) {
        if (blockId == null || blockId.isBlank()) {
            return fallbackArgb;
        }
        BlockCatalogEntry entry = catalogIndex.get(blockId);
        return entry != null ? entry.swatchArgb() : fallbackArgb;
    }

    public List<BlockCatalogEntry> filteredCatalog() {
        BlockCategory category = pickerCategory.get();
        String query = pickerSearchQuery.get();
        List<BlockCatalogEntry> all = blockCatalog.get();
        List<BlockCatalogEntry> out = new ArrayList<>();
        if (category == BlockCategory.RECENT) {
            for (String recentId : recentBlockIds.get()) {
                BlockCatalogEntry e = catalogIndex.get(recentId);
                if (e != null && e.matchesQuery(query)) {
                    out.add(e);
                }
            }
            return out;
        }
        for (BlockCatalogEntry entry : all) {
            if (category == BlockCategory.MODDED) {
                if (entry.blockId().startsWith("minecraft:")) {
                    continue;
                }
            } else if (category != BlockCategory.ALL && entry.category() != category) {
                continue;
            }
            if (entry.matchesQuery(query)) {
                out.add(entry);
            }
        }
        return out;
    }

    public void setProjectionMode(ProjectionMode mode) {
        if (mode != null && mode != projectionMode.get()) {
            projectionMode.set(mode);
            actions.onProjectionChanged(mode);
            bumpUi();
        }
    }

    public void setProjectionModeSilent(ProjectionMode mode) {
        if (mode != null && mode != projectionMode.get()) {
            projectionMode.set(mode);
            bumpUi();
        }
    }

    public void setCameraMode(CameraMode mode) {
        if (mode != null && mode != cameraMode.get()) {
            cameraMode.set(mode);
            actions.onCameraModeChanged(mode);
            bumpUi();
        }
    }

    public void setCameraModeSilent(CameraMode mode) {
        if (mode != null && mode != cameraMode.get()) {
            cameraMode.set(mode);
            bumpUi();
        }
    }

    public void applyCameraPreset(CameraPreset preset) {
        if (preset != null) {
            cameraPreset.set(preset);
            actions.onCameraPreset(preset);
            bumpUi();
        }
    }

    public void selectTool(BuildTool tool) {
        if (tool != null && tool != activeTool.get()) {
            activeTool.set(tool);
            shapeAnchor.set(Optional.empty());
            if (inspectorTab.get() != InspectorTab.TOOL_PARAMS) {
                inspectorTab.set(InspectorTab.TOOL_PARAMS);
            }
            recomputeGeneratorPreview();
            bumpUi();
        }
    }

    public void setInspectorTab(InspectorTab tab) {
        if (tab != null && tab != inspectorTab.get()) {
            inspectorTab.set(tab);
            bumpUi();
        }
    }

    public void toggleToolbox() {
        toolboxOpen.set(!toolboxOpen.get());
        bumpUi();
    }

    public void toggleInspector() {
        inspectorOpen.set(!inspectorOpen.get());
        bumpUi();
    }

    public void selectDomain(SceneDomain domain) {
        if (domain != null && domain != selectedDomain.get()) {
            selectedDomain.set(domain);
            bumpUi();
        }
    }

    public void selectFloor(String floorId) {
        if (floorId != null && !floorId.isBlank() && !floorId.equals(selectedFloorId.get())) {
            selectedFloorId.set(floorId);
            bumpUi();
        }
    }

    public void setBlockCatalog(List<BlockCatalogEntry> entries) {
        if (entries != null && !entries.isEmpty()) {
            List<BlockCatalogEntry> copy = List.copyOf(entries);
            catalogIndex = buildCatalogIndex(copy);
            blockCatalog.set(copy);
            bumpPicker();
            bumpUi();
        }
    }

    public void selectHotbarSlot(int slotIndex) {
        int clamped = Math.max(0, Math.min(HOTBAR_SLOT_COUNT - 1, slotIndex));
        if (clamped != activeHotbarSlot.get()) {
            activeHotbarSlot.set(clamped);
            syncUnboundGeneratorMaterials();
            bumpUi();
        }
    }

    public void setHotbarSlot(int slotIndex, BlockStateSpec spec) {
        if (spec == null || spec.isAir()) {
            return;
        }
        int clamped = Math.max(0, Math.min(HOTBAR_SLOT_COUNT - 1, slotIndex));
        List<BlockStateSpec> next = new ArrayList<>(hotbarSlots.get());
        while (next.size() < HOTBAR_SLOT_COUNT) {
            next.add(BlockStateSpec.of("minecraft:stone_bricks"));
        }
        next.set(clamped, spec);
        hotbarSlots.set(List.copyOf(next));
        recordRecentBlock(spec.blockId());
        if (clamped == activeHotbarSlot.get()) {
            syncUnboundGeneratorMaterials();
        }
        bumpUi();
    }

    public void setAllHotbarSlots(List<BlockStateSpec> slots) {
        if (slots == null || slots.isEmpty()) {
            return;
        }
        List<BlockStateSpec> next = new ArrayList<>(HOTBAR_SLOT_COUNT);
        List<BlockStateSpec> cur = hotbarSlots.get();
        for (int i = 0; i < HOTBAR_SLOT_COUNT; i++) {
            BlockStateSpec candidate = i < slots.size() ? slots.get(i) : null;
            if (candidate != null && !candidate.isAir()) {
                next.add(candidate);
            } else {
                next.add(i < cur.size() ? cur.get(i) : BlockStateSpec.of("minecraft:stone_bricks"));
            }
        }
        hotbarSlots.set(List.copyOf(next));
        syncUnboundGeneratorMaterials();
        bumpUi();
    }

    public void recordRecentBlock(String blockId) {
        if (blockId == null || blockId.isBlank() || BlockStateSpec.AIR.blockId().equals(blockId)) {
            return;
        }
        List<String> next = new ArrayList<>(MAX_RECENT_BLOCKS);
        next.add(blockId);
        for (String existing : recentBlockIds.get()) {
            if (!existing.equals(blockId) && next.size() < MAX_RECENT_BLOCKS) {
                next.add(existing);
            }
        }
        recentBlockIds.set(List.copyOf(next));
    }

    public void openBlockPicker(PickerTarget target) {
        pickerTarget.set(target != null ? target : PickerTarget.ACTIVE_SLOT);
        blockPickerOpen.set(true);
        bumpPicker();
        bumpUi();
    }

    public void closeBlockPicker() {
        clearCatalogDrag();
        if (blockPickerOpen.get()) {
            blockPickerOpen.set(false);
            bumpPicker();
            bumpUi();
        }
    }

    public void setPickerCategory(BlockCategory category) {
        if (category != null && category != pickerCategory.get()) {
            pickerCategory.set(category);
            bumpPicker();
        }
    }

    public void setPickerSearchQuery(String query) {
        String safe = query != null ? query : "";
        if (!safe.equals(pickerSearchQuery.get())) {
            pickerSearchQuery.set(safe);
            bumpPicker();
        }
    }

    public void applyPickedBlock(BlockCatalogEntry entry) {
        boolean closeAfter = pickerTarget.get() != PickerTarget.ACTIVE_SLOT;
        applyPickedBlockInternal(entry, closeAfter, false);
    }

    public void applyPickedBlockKeepOpen(BlockCatalogEntry entry) {
        applyPickedBlockInternal(entry, false, false);
    }

    public void applyPickedBlockAndAdvanceSlot(BlockCatalogEntry entry) {
        applyPickedBlockInternal(entry, false, true);
    }

    public void assignDraggedBlockToSlot(int slotIndex, BlockCatalogEntry entry) {
        if (entry == null) {
            return;
        }
        int clamped = Math.max(0, Math.min(HOTBAR_SLOT_COUNT - 1, slotIndex));
        setHotbarSlot(clamped, entry.defaultState());
        activeHotbarSlot.set(clamped);
        setStatusMessage(strings.format("rodel_buildsim.status.slot_assigned", entry.displayName(), clamped + 1));
        bumpPicker();
        bumpUi();
    }

    private void applyPickedBlockInternal(BlockCatalogEntry entry, boolean closeAfter, boolean advanceSlot) {
        if (entry == null) {
            return;
        }
        recordRecentBlock(entry.blockId());
        switch (pickerTarget.get()) {
            case ACTIVE_SLOT -> {
                int slot = activeHotbarSlot.get();
                setHotbarSlot(slot, entry.defaultState());
                setStatusMessage(strings.format("rodel_buildsim.status.slot_assigned", entry.displayName(), slot + 1));
                if (advanceSlot) {
                    activeHotbarSlot.set((slot + 1) % HOTBAR_SLOT_COUNT);
                    syncUnboundGeneratorMaterials();
                }
            }
            case REPLACE_FILTER -> replaceFilterBlockId.set(entry.blockId());
            case BRUSH_TARGET -> {
                brushTargetBlockId.set(entry.blockId());
                brushMask.set(BuildTool.BrushMask.TARGET_BLOCK);
            }
            case GRID_PILLAR -> {
                customGridPillar = true;
                updateColumnGridParams(columnGridParams.get().withPillarBlockId(entry.blockId()));
            }
            case GRID_BEAM -> {
                customGridBeam = true;
                updateColumnGridParams(columnGridParams.get().withBeamBlockId(entry.blockId()));
            }
            case GRID_PLINTH -> {
                customGridPlinth = true;
                updateColumnGridParams(columnGridParams.get().withPlinthBlockId(entry.blockId()));
            }
            case ROOF_STAIR -> {
                customRoofStair = true;
                updateRoofParams(roofParams.get().withRoofStairBlockId(entry.blockId()));
            }
            case ROOF_RIDGE -> {
                customRoofRidge = true;
                updateRoofParams(roofParams.get().withRidgeSlabBlockId(entry.blockId()));
            }
            case ROOF_GABLE -> {
                customRoofGable = true;
                updateRoofParams(roofParams.get().withGableBlockId(entry.blockId()));
            }
        }
        if (closeAfter) {
            clearCatalogDrag();
            blockPickerOpen.set(false);
        }
        bumpPicker();
        bumpUi();
    }

    public void setSelectionPos1(@Nullable BlockPos3i pos) {
        selectionPos1.set(Optional.ofNullable(pos));
        if (pos != null && selectionPos2.get().isEmpty()) {
            selectionPos2.set(Optional.of(pos));
        }
        bumpUi();
    }

    public void setSelectionPos2(@Nullable BlockPos3i pos) {
        selectionPos2.set(Optional.ofNullable(pos));
        if (pos != null && selectionPos1.get().isEmpty()) {
            selectionPos1.set(Optional.of(pos));
        }
        bumpUi();
    }

    public void clearSelection() {
        selectionPos1.set(Optional.empty());
        selectionPos2.set(Optional.empty());
        bumpUi();
    }

    public void setSelectionFillStyle(BuildTool.FillStyle style) {
        if (style != null && style != selectionFillStyle.get()) {
            selectionFillStyle.set(style);
            bumpUi();
        }
    }

    public void setReplaceFilterBlockId(@Nullable String blockId) {
        replaceFilterBlockId.set(blockId != null && !blockId.isBlank() ? blockId : "");
        bumpUi();
    }

    public void setReplacePreserveProperties(boolean preserve) {
        if (preserve != replacePreserveProperties.get()) {
            replacePreserveProperties.set(preserve);
            bumpUi();
        }
    }

    public void setStackDirection(BuildTool.StackDirection dir) {
        if (dir != null && dir != stackDirection.get()) {
            stackDirection.set(dir);
            bumpUi();
        }
    }

    public void setStackRepeatCount(int count) {
        int clamped = Math.max(1, Math.min(16, count));
        if (clamped != stackRepeatCount.get()) {
            stackRepeatCount.set(clamped);
            bumpUi();
        }
    }

    public void setStackSkipAir(boolean skipAir) {
        if (skipAir != stackSkipAir.get()) {
            stackSkipAir.set(skipAir);
            bumpUi();
        }
    }

    public void setClipboard(@Nullable BuildClipboard next) {
        clipboard.set(Optional.ofNullable(next));
        pasteQuarterTurns.set(0);
        pasteFlipX.set(false);
        pasteFlipZ.set(false);
        bumpUi();
    }

    public void rotatePasteClockwise() {
        pasteQuarterTurns.set(Math.floorMod(pasteQuarterTurns.get() + 1, 4));
        bumpUi();
    }

    public void togglePasteFlipX() {
        pasteFlipX.set(!pasteFlipX.get());
        bumpUi();
    }

    public void togglePasteFlipZ() {
        pasteFlipZ.set(!pasteFlipZ.get());
        bumpUi();
    }

    public void setPasteSkipAir(boolean skipAir) {
        if (skipAir != pasteSkipAir.get()) {
            pasteSkipAir.set(skipAir);
            bumpUi();
        }
    }

    public void setLineWallMode(LineWallMode mode) {
        if (mode != null && mode != lineWallMode.get()) {
            lineWallMode.set(mode);
            bumpUi();
        }
    }

    public void setPlaceMode(BuildTool.PlaceMode mode) {
        if (mode != null && mode != placeMode.get()) {
            placeMode.set(mode);
            bumpUi();
        }
    }

    public void setPlaceFacing(BuildTool.PlaceFacing facing) {
        if (facing != null && facing != placeFacing.get()) {
            placeFacing.set(facing);
            bumpUi();
        }
    }

    public void setPlaceHalf(BuildTool.PlaceHalf half) {
        if (half != null && half != placeHalf.get()) {
            placeHalf.set(half);
            bumpUi();
        }
    }

    public void setPlaceOpen(BuildTool.PlaceOpen open) {
        if (open != null && open != placeOpen.get()) {
            placeOpen.set(open);
            bumpUi();
        }
    }

    public void togglePlaceOpen() {
        BuildTool.PlaceOpen next = placeOpen.get() == BuildTool.PlaceOpen.OPEN
            ? BuildTool.PlaceOpen.CLOSED
            : BuildTool.PlaceOpen.OPEN;
        placeOpen.set(next);
        bumpUi();
    }

    public void setAimMode(AimMode mode) {
        if (mode != null && mode != aimMode.get()) {
            aimMode.set(mode);
            actions.onAimModeChanged(mode);
            bumpUi();
        }
    }

    public void setAimModeSilent(AimMode mode) {
        if (mode != null && mode != aimMode.get()) {
            aimMode.set(mode);
            bumpUi();
        }
    }

    public void toggleAimMode() {
        AimMode next = aimMode.get() == AimMode.CROSSHAIR ? AimMode.CURSOR : AimMode.CROSSHAIR;
        setAimMode(next);
    }

    public void rotatePlaceFacingClockwise(BuildTool.PlaceFacing fallbackHorizontal) {
        BuildTool.PlaceFacing cur = placeFacing.get();
        BuildTool.PlaceFacing base = switch (cur) {
            case NORTH, EAST, SOUTH, WEST -> cur;
            default -> (fallbackHorizontal == BuildTool.PlaceFacing.NORTH
                || fallbackHorizontal == BuildTool.PlaceFacing.EAST
                || fallbackHorizontal == BuildTool.PlaceFacing.SOUTH
                || fallbackHorizontal == BuildTool.PlaceFacing.WEST)
                ? fallbackHorizontal
                : BuildTool.PlaceFacing.NORTH;
        };
        BuildTool.PlaceFacing next = switch (base) {
            case NORTH -> BuildTool.PlaceFacing.EAST;
            case EAST -> BuildTool.PlaceFacing.SOUTH;
            case SOUTH -> BuildTool.PlaceFacing.WEST;
            default -> BuildTool.PlaceFacing.NORTH;
        };
        placeFacing.set(next);
        bumpUi();
    }

    public void cyclePlaceHalf() {
        BuildTool.PlaceHalf next = switch (placeHalf.get()) {
            case AUTO -> BuildTool.PlaceHalf.BOTTOM;
            case BOTTOM -> BuildTool.PlaceHalf.TOP;
            case TOP -> BuildTool.PlaceHalf.AUTO;
        };
        placeHalf.set(next);
        bumpUi();
    }

    public void cyclePlaceVerticalAxis() {
        BuildTool.PlaceFacing next = switch (placeFacing.get()) {
            case AUTO -> BuildTool.PlaceFacing.UP;
            case UP -> BuildTool.PlaceFacing.DOWN;
            case DOWN -> BuildTool.PlaceFacing.AUTO;
            default -> BuildTool.PlaceFacing.AUTO;
        };
        placeFacing.set(next);
        bumpUi();
    }

    public void setWallHeight(int height) {
        int clamped = Math.max(1, Math.min(24, height));
        if (clamped != wallHeight.get()) {
            wallHeight.set(clamped);
            bumpUi();
        }
    }

    public void setShapeAnchor(@Nullable BlockPos3i anchor) {
        shapeAnchor.set(Optional.ofNullable(anchor));
        bumpUi();
    }

    public void setBoxFillStyle(BuildTool.FillStyle style) {
        if (style != null && style != boxFillStyle.get()) {
            boxFillStyle.set(style);
            bumpUi();
        }
    }

    public void setBrushShape(BuildTool.BrushShape shape) {
        if (shape != null && shape != brushShape.get()) {
            brushShape.set(shape);
            bumpUi();
        }
    }

    public void setBrushAction(BuildTool.BrushAction action) {
        if (action != null && action != brushAction.get()) {
            brushAction.set(action);
            bumpUi();
        }
    }

    public void setBrushRadius(int radius) {
        int clamped = Math.max(1, Math.min(8, radius));
        if (clamped != brushRadius.get()) {
            brushRadius.set(clamped);
            bumpUi();
        }
    }

    public void setBrushMask(BuildTool.BrushMask mask) {
        if (mask != null && mask != brushMask.get()) {
            brushMask.set(mask);
            bumpUi();
        }
    }

    public void setBrushTargetBlockId(@Nullable String blockId) {
        brushTargetBlockId.set(blockId != null && !blockId.isBlank() ? blockId : "");
        bumpUi();
    }

    public void cycleSymmetryMode() {
        symmetryMode.set(symmetryMode.get().next());
        bumpUi();
    }

    public void setSymmetryMode(SymmetryMode mode) {
        if (mode != null && mode != symmetryMode.get()) {
            symmetryMode.set(mode);
            bumpUi();
        }
    }

    public void centerSymmetryOnSite() {
        SiteBox sb = siteBox.get();
        symmetryAxisDoubledX.set(sb.min().x() + sb.max().x());
        symmetryAxisDoubledZ.set(sb.min().z() + sb.max().z());
        bumpUi();
    }

    public void setSymmetryAxes(int doubledX, int doubledZ) {
        symmetryAxisDoubledX.set(doubledX);
        symmetryAxisDoubledZ.set(doubledZ);
        bumpUi();
    }

    public void updateColumnGridParams(ColumnGridParams next) {
        if (next != null && !next.equals(columnGridParams.get())) {
            ColumnGridParams prev = columnGridParams.get();
            if (!next.pillarBlockId().equals(prev.pillarBlockId())) {
                customGridPillar = true;
            }
            if (!next.beamBlockId().equals(prev.beamBlockId())) {
                customGridBeam = true;
            }
            if (!next.plinthBlockId().equals(prev.plinthBlockId())) {
                customGridPlinth = true;
            }
            columnGridParams.set(next);
            if (activeTool.get() == BuildTool.COLUMN_GRID) {
                activePreview.set(ColumnGridGenerator.generate(next));
            }
            bumpUi();
        }
    }

    public void updateRoofParams(RoofParams next) {
        if (next != null && !next.equals(roofParams.get())) {
            RoofParams prev = roofParams.get();
            if (!next.roofStairBlockId().equals(prev.roofStairBlockId())) {
                customRoofStair = true;
            }
            if (!next.ridgeSlabBlockId().equals(prev.ridgeSlabBlockId())) {
                customRoofRidge = true;
            }
            if (!next.gableBlockId().equals(prev.gableBlockId())) {
                customRoofGable = true;
            }
            roofParams.set(next);
            if (activeTool.get() == BuildTool.ROOF) {
                activePreview.set(RoofGenerator.generate(next));
            }
            bumpUi();
        }
    }

    private void syncUnboundGeneratorMaterials() {
        String activeId = activeBlockState().blockId();
        ColumnGridParams grid = columnGridParams.get();
        ColumnGridParams nextGrid = grid;
        if (!customGridPillar) {
            nextGrid = nextGrid.withPillarBlockId(activeId);
        }
        if (!customGridBeam) {
            nextGrid = nextGrid.withBeamBlockId(activeId);
        }
        if (!customGridPlinth) {
            nextGrid = nextGrid.withPlinthBlockId(activeId);
        }
        if (!nextGrid.equals(grid)) {
            columnGridParams.set(nextGrid);
            if (activeTool.get() == BuildTool.COLUMN_GRID) {
                activePreview.set(ColumnGridGenerator.generate(nextGrid));
            }
        }
        RoofParams roof = roofParams.get();
        RoofParams nextRoof = roof;
        if (!customRoofStair) {
            nextRoof = nextRoof.withRoofStairBlockId(activeId);
        }
        if (!customRoofRidge) {
            nextRoof = nextRoof.withRidgeSlabBlockId(activeId);
        }
        if (!customRoofGable) {
            nextRoof = nextRoof.withGableBlockId(activeId);
        }
        if (!nextRoof.equals(roof)) {
            roofParams.set(nextRoof);
            if (activeTool.get() == BuildTool.ROOF) {
                activePreview.set(RoofGenerator.generate(nextRoof));
            }
        }
    }

    public void alignRoofToColumnGrid() {
        ColumnGridParams grid = columnGridParams.get();
        RoofParams current = roofParams.get();
        RoofParams aligned = current
            .withOrigin(grid.origin().offset(0, grid.wallHeight(), 0))
            .withWidthX(grid.totalWidthX())
            .withDepthZ(grid.totalDepthZ());
        roofParams.set(aligned);
        if (activeTool.get() == BuildTool.ROOF) {
            activePreview.set(RoofGenerator.generate(aligned));
        }
        bumpUi();
    }

    public void setInteractivePreview(GrammarPreview preview) {
        if (preview != null) {
            activePreview.set(preview);
            hoverVersion.set(hoverVersion.get() + 1);
        }
    }

    public void recomputeGeneratorPreview() {
        BuildTool tool = activeTool.get();
        if (tool == BuildTool.COLUMN_GRID) {
            activePreview.set(ColumnGridGenerator.generate(columnGridParams.get()));
        } else if (tool == BuildTool.ROOF) {
            activePreview.set(RoofGenerator.generate(roofParams.get()));
        } else {
            activePreview.set(GrammarPreview.empty(tool.id(), siteBox.get()));
        }
    }

    public void updateSiteBox(SiteBox nextBox, int groundY) {
        if (nextBox != null) {
            siteBox.set(nextBox);
            floors.set(FloorSpec.defaultFloors(groundY, nextBox.min().y(), nextBox.max().y()));
            bumpUi();
        }
    }

    /**
     * Recenters symmetry axes and parametric generator origins onto the given Site Box.
     */
    public void recenterToolsOnSite(SiteBox box) {
        if (box == null) {
            return;
        }
        symmetryAxisDoubledX.set(box.min().x() + box.max().x());
        symmetryAxisDoubledZ.set(box.min().z() + box.max().z());
        BlockPos3i origin = new BlockPos3i(
            (int) Math.floor(box.centerX()) - 4,
            box.min().y() + 1,
            (int) Math.floor(box.centerZ()) - 4
        );
        ColumnGridParams nextGrid = columnGridParams.get().withOrigin(origin);
        columnGridParams.set(nextGrid);
        RoofParams nextRoof = roofParams.get().withOrigin(origin.offset(0, nextGrid.wallHeight(), 0));
        roofParams.set(nextRoof);
        recomputeGeneratorPreview();
        bumpUi();
    }

    /**
     * Recenters parametric generator origins only when they have drifted outside the active Site Box
     * (for example after reopening from another location or snapping a floating box down to terrain).
     */
    public void recenterToolsIfOutside(SiteBox box) {
        if (box == null) {
            return;
        }
        if (!box.contains(columnGridParams.get().origin()) || !box.contains(roofParams.get().origin())) {
            recenterToolsOnSite(box);
        }
    }

    public void updateHoverTarget(
        @Nullable BlockPos3i hitPos,
        @Nullable BlockPos3i adjacentPos,
        String label
    ) {
        String safeLabel = label != null ? label : "";
        Optional<BlockPos3i> hitOpt = Optional.ofNullable(hitPos);
        Optional<BlockPos3i> adjOpt = Optional.ofNullable(adjacentPos);
        if (!hitOpt.equals(hoveredBlockPos.get())
            || !adjOpt.equals(hoveredAdjacentPos.get())
            || !safeLabel.equals(hoveredBlockLabel.get())) {
            hoveredBlockPos.set(hitOpt);
            hoveredAdjacentPos.set(adjOpt);
            hoveredBlockLabel.set(safeLabel);
            hoverVersion.set(hoverVersion.get() + 1);
        }
    }

    public void updateRuntimeMetrics(
        int conflicts,
        int committed,
        int undos,
        int redos,
        String backend,
        Map<SceneDomain, Integer> counts
    ) {
        boolean changed = conflicts != conflictCount.get()
            || committed != committedCellCount.get()
            || undos != undoCount.get()
            || redos != redoCount.get()
            || !Objects.equals(backend, backendLabel.get());
        conflictCount.set(Math.max(0, conflicts));
        committedCellCount.set(Math.max(0, committed));
        undoCount.set(Math.max(0, undos));
        redoCount.set(Math.max(0, redos));
        if (backend != null && !backend.isBlank()) {
            backendLabel.set(backend);
        }
        if (counts != null) {
            Map<SceneDomain, Integer> next = new EnumMap<>(SceneDomain.class);
            for (SceneDomain d : SceneDomain.values()) {
                next.put(d, counts.getOrDefault(d, 0));
            }
            Map<SceneDomain, Integer> immutableNext = Map.copyOf(next);
            if (!immutableNext.equals(domainCounts.get())) {
                domainCounts.set(immutableNext);
                changed = true;
            }
        }
        if (changed) {
            bumpUi();
        }
    }

    public void setStatusMessage(String message) {
        String resolved = message != null && !message.isBlank()
            ? message
            : strings.get("rodel_buildsim.status.hint");
        if (!resolved.equals(statusMessage.get())) {
            statusMessage.set(resolved);
            hoverVersion.set(hoverVersion.get() + 1);
        }
    }

    public void invokeFocusSite() { actions.onFocusSite(); }
    public void invokeCommitPreview() { actions.onCommitActiveTool(); }
    public void invokeUndo() { actions.onUndo(); }
    public void invokeRedo() { actions.onRedo(); }
    public void invokeSaveAbp() { actions.onSaveAbp(); }
    public void invokeRestoreSite() { actions.onRestoreSite(); }
    public void invokeReturnToFirstPerson() { actions.onReturnToFirstPerson(); }
    public void invokeSelectionFill() { actions.onSelectionFill(); }
    public void invokeSelectionReplace() { actions.onSelectionReplace(); }
    public void invokeSelectionClear() { actions.onSelectionClear(); }
    public void invokeSelectionFlatten() { actions.onSelectionFlatten(); }
    public void invokeSelectionCopy() { actions.onSelectionCopy(); }
    public void invokeSelectionStack() { actions.onSelectionStack(); }
    public void invokeSyncHotbarFromPlayer() { actions.onSyncHotbarFromPlayer(); }

    public void invokeResizeSite(SiteBox requestedBox, boolean refocusCamera) {
        if (requestedBox == null) {
            return;
        }
        if (requestedBox.equals(siteBox.get())) {
            setStatusMessage(strings.get("rodel_buildsim.status.site_limit_reached"));
            return;
        }
        actions.onRequestResizeSite(requestedBox, refocusCamera);
    }

    public void invokeSetSiteDimensions(int targetX, int targetY, int targetZ) {
        invokeResizeSite(siteBox.get().resized(targetX, targetY, targetZ), false);
    }

    public void invokeExpandSiteUp() {
        invokeResizeSite(siteBox.get().expanded(0, 0, 0, 16, 0, 0), false);
    }

    public void invokeExpandSiteDown() {
        invokeResizeSite(siteBox.get().expanded(0, 0, 8, 0, 0, 0), false);
    }

    public void invokeExpandSiteOutward() {
        invokeResizeSite(siteBox.get().expanded(8, 8, 0, 0, 8, 8), false);
    }

    public void invokeRelocateSiteToPlayer() {
        actions.onRelocateSiteToPlayer();
    }

    public void invokeSnapSiteToGround() {
        actions.onSnapSiteToGround();
    }

    public void invokeFlattenSite() {
        actions.onFlattenSite();
    }

    private void bumpUi() {
        uiVersion.set(uiVersion.get() + 1);
    }

    private void bumpPicker() {
        pickerVersion.set(pickerVersion.get() + 1);
    }

    /**
     * Replaces any previously attached view signal listeners so resizing or recomposing never leaks
     * stale widget trees or triggers duplicate callbacks.
     */
    public void bindView(Runnable onUi, Runnable onPicker, Runnable onHover) {
        closeViewBindings();
        activeViewBindings.add(uiVersion.subscribe(v -> onUi.run()));
        activeViewBindings.add(pickerVersion.subscribe(v -> onPicker.run()));
        activeViewBindings.add(hoverVersion.subscribe(v -> onHover.run()));
    }

    public void closeViewBindings() {
        for (AutoCloseable sub : activeViewBindings) {
            try {
                sub.close();
            } catch (Exception ignored) {
                // Unsubscribe is infallible in Signal.
            }
        }
        activeViewBindings.clear();
    }
}
