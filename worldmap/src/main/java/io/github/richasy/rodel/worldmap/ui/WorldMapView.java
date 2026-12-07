package io.github.richasy.rodel.worldmap.ui;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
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
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java Living Game UI composition for the real-time 3D miniature World Map POC.
 *
 * <p>Uses a full-bleed 3D miniature stage with sharp-90-degree translucent floating perimeter chrome,
 * monochrome ivory/obsidian highlights, vertical Y-slice rail in cutaway mode, and a collapsible
 * waypoints panel.
 */
public final class WorldMapView {
    private WorldMapView() {}

    public static Box compose(WorldMapState state, float logicalWidth, float logicalHeight) {
        WorldMapState.Strings s = state.strings();
        boolean compact = logicalWidth < 920f;
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("worldmap-root")
            .fillSize();

        // Layer 0: Full-bleed interactive 3D miniature stage.
        WorldMapViewportNode viewport = new WorldMapViewportNode(state)
            .id("worldmap-viewport")
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize();

        // Layer 1A: Top-left architectural header & live coordinate readout.
        BevelButton backBtn = Ui.iconButton(IconId.ARROW_LEFT, s.backLabel())
            .id("worldmap-back")
            .flat(true)
            .size(30f, 30f)
            .shrink(0f)
            .onClick(state::invokeClose);

        Label eyebrowLabel = Ui.label(s.eyebrow() + " · " + state.dimensionName())
            .id("worldmap-eyebrow")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(10.5f)
            .color(UiTheme::muted);

        Label titleLabel = Ui.label(s.title())
            .id("worldmap-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(19f);

        Label coordsLabel = Ui.label(formatCoords(state))
            .id("worldmap-coords")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12f)
            .color(UiTheme::muted);

        Badge undergroundBadge = Ui.badge(s.undergroundHint(), Badge.Tone.WARNING)
            .id("worldmap-underground-badge")
            .shrink(0f)
            .visible(state.undergroundDetected());

        Box titleRow = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(backBtn, titleLabel, undergroundBadge);

        FloatingPlate topLeftCard = new FloatingPlate()
            .id("worldmap-header-card")
            .absolute()
            .left(18f)
            .top(18f)
            .padding(14f, 10f, 16f, 10f)
            .gap(4f)
            .children(eyebrowLabel, titleRow, coordsLabel);

        // Layer 1B: Top-right single-row floating control bar.
        SegmentedControl<WorldMapState.ViewMode> viewModeControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(WorldMapState.ViewMode.DIORAMA, s.modeDiorama()),
                SegmentedControl.Item.of(WorldMapState.ViewMode.ISOMETRIC, s.modeIsometric()),
                SegmentedControl.Item.of(WorldMapState.ViewMode.TOP_DOWN, s.modeTopDown())
            ),
            state.viewMode().get()
        )
            .id("worldmap-view-mode")
            .height(32f)
            .shrink(0f)
            .onChange(mode -> {
                if (!syncing[0] && mode != null) {
                    state.applyViewMode(mode);
                }
            });

        SegmentedControl<WorldMapState.LayerMode> layerControl = Ui.segmented(
            List.of(
                SegmentedControl.Item.of(WorldMapState.LayerMode.SURFACE, s.layerSurface()),
                SegmentedControl.Item.of(WorldMapState.LayerMode.CUTAWAY, s.layerCutaway())
            ),
            state.layerMode().get()
        )
            .id("worldmap-layer-mode")
            .height(32f)
            .shrink(0f)
            .onChange(mode -> {
                if (!syncing[0] && mode != null) {
                    state.setLayerMode(mode);
                }
            });

        boolean initialDrained = state.drainWater().get();
        BevelButton drainWaterBtn = Ui.button(s.drainWaterLabel())
            .id("worldmap-drain-water")
            .leadingIcon(IconId.GLOBE)
            .tooltip(s.drainWaterTooltip())
            .role(initialDrained ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
            .flat(!initialDrained)
            .height(32f)
            .fontSize(12f)
            .horizontalPadding(10f)
            .shrink(0f)
            .onClick(state::toggleDrainWater);

        BevelButton recenterBtn = Ui.iconButton(IconId.LOCATE, s.recenterTooltip())
            .id("worldmap-recenter")
            .flat(true)
            .size(32f, 32f)
            .shrink(0f)
            .onClick(state::recenterOnPlayer);

        BevelButton hudBtn = Ui.iconButton(state.minimapHudEnabled().get() ? IconId.EYE : IconId.EYE_OFF, s.hudToggleTooltip())
            .id("worldmap-hud-toggle")
            .flat(true)
            .size(32f, 32f)
            .shrink(0f)
            .onClick(state::invokeToggleMinimapHud);

        BevelButton waypointsBtn = Ui.button(s.waypointsLabel())
            .id("worldmap-waypoints-toggle")
            .leadingIcon(IconId.STAR)
            .flat(true)
            .height(32f)
            .fontSize(12f)
            .horizontalPadding(10f)
            .shrink(0f)
            .onClick(state::toggleWaypointsDrawer);

        FloatingPlate topRightBar = new FloatingPlate()
            .id("worldmap-toolbar")
            .row()
            .absolute()
            .right(18f)
            .top(18f)
            .padding(6f, 6f, 6f, 6f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(
                viewModeControl,
                layerControl,
                drainWaterBtn,
                recenterBtn,
                hudBtn,
                waypointsBtn
            );

        // Layer 1C: Right-edge vertical Y-Slice Rail (visible in CUTAWAY mode).
        HeightSliceRail sliceRail = new HeightSliceRail(state)
            .id("worldmap-slice-rail")
            .absolute()
            .right(20f)
            .top(compact ? 116f : 84f)
            .width(52f)
            .height(Math.max(180f, Math.min(310f, logicalHeight - 200f)))
            .visible(state.layerMode().get() == WorldMapState.LayerMode.CUTAWAY);

        // Layer 1D: Collapsible Waypoints floating drawer (anchored left below header).
        float drawerW = compact ? 256f : 292f;
        float drawerMaxH = Math.max(200f, logicalHeight - 196f);

        Label wpHeaderTitle = Ui.label(s.waypointsLabel())
            .id("worldmap-wp-title")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13.5f);

        TextInput wpNameInput = Ui.textInput(state.draftWaypointName().get())
            .id("worldmap-wp-input")
            .placeholder(s.waypointPlaceholder())
            .frosted(false)
            .height(30f)
            .widthPercent(1f)
            .onChange(txt -> {
                if (!syncing[0]) {
                    state.setDraftWaypointName(txt);
                }
            });

        BevelButton addFocusBtn = Ui.button(s.addAtFocusLabel())
            .id("worldmap-wp-add-focus")
            .leadingIcon(IconId.ADD)
            .frosted(false)
            .height(28f)
            .fontSize(11.5f)
            .grow(1f)
            .minWidth(0f)
            .onClick(state::invokeAddWaypointAtFocus);

        BevelButton addPlayerBtn = Ui.button(s.addAtPlayerLabel())
            .id("worldmap-wp-add-player")
            .leadingIcon(IconId.LOCATE)
            .frosted(false)
            .height(28f)
            .fontSize(11.5f)
            .grow(1f)
            .minWidth(0f)
            .onClick(state::invokeAddWaypointAtPlayer);

        Box wpAddRow = Ui.row()
            .widthPercent(1f)
            .gap(6f)
            .children(addFocusBtn, addPlayerBtn);

        Box wpListContainer = Ui.column()
            .id("worldmap-wp-list")
            .widthPercent(1f)
            .gap(4f);

        ScrollArea wpScroll = Ui.scrollArea()
            .id("worldmap-wp-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(80f)
            .children(wpListContainer);

        FloatingPlate waypointsDrawer = new FloatingPlate()
            .id("worldmap-waypoints-drawer")
            .absolute()
            .left(18f)
            .top(108f)
            .width(drawerW)
            .maxHeight(drawerMaxH)
            .padding(12f, 12f, 12f, 12f)
            .gap(8f)
            .visible(state.waypointsDrawerOpen().get())
            .children(wpHeaderTitle, wpNameInput, wpAddRow, Ui.divider().widthPercent(1f), wpScroll);

        Runnable rebuildWaypointsList = () -> {
            wpListContainer.clearChildren();
            List<WorldMapState.WaypointEntry> list = state.waypoints();
            if (list.isEmpty()) {
                wpListContainer.children(
                    Ui.emptyState(IconId.STAR, s.waypointsEmptyTitle(), s.waypointsEmptyDesc())
                        .id("worldmap-wp-empty")
                );
                return;
            }
            List<UiNode<?>> rows = new ArrayList<>(list.size());
            for (WorldMapState.WaypointEntry wp : list) {
                rows.add(buildWaypointRow(state, wp));
            }
            wpListContainer.children(rows);
        };
        rebuildWaypointsList.run();

        // Layer 1E: Bottom-left quiet status telemetry & controls legend.
        Label statsLabel = Ui.label(formatStats(state))
            .id("worldmap-stats")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11f)
            .color(UiTheme::ink);

        Label hintLabel = Ui.label(s.controlHint())
            .id("worldmap-hint")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(10.5f)
            .color(UiTheme::muted)
            .visible(!compact);

        FloatingPlate bottomLeftBar = new FloatingPlate()
            .id("worldmap-footer")
            .absolute()
            .left(18f)
            .bottom(18f)
            .padding(12f, 8f, 14f, 8f)
            .gap(3f)
            .children(statsLabel, hintLabel);

        Runnable syncUi = () -> {
            syncing[0] = true;
            try {
                eyebrowLabel.text(s.eyebrow() + " · " + state.dimensionName());
                coordsLabel.text(formatCoords(state));
                undergroundBadge.visible(state.undergroundDetected());
                statsLabel.text(formatStats(state));
                viewModeControl.select(state.viewMode().get());
                layerControl.select(state.layerMode().get());
                boolean drained = state.drainWater().get();
                drainWaterBtn.role(drained ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD);
                drainWaterBtn.flat(!drained);
                sliceRail.visible(state.layerMode().get() == WorldMapState.LayerMode.CUTAWAY);
                waypointsDrawer.visible(state.waypointsDrawerOpen().get());
                hudBtn.leadingIcon(state.minimapHudEnabled().get() ? IconId.EYE : IconId.EYE_OFF);
                if (!wpNameInput.isFocused() && !wpNameInput.text().equals(state.draftWaypointName().get())) {
                    wpNameInput.text(state.draftWaypointName().get());
                }
            } finally {
                syncing[0] = false;
            }
        };

        state.setUiSyncHook(syncUi);
        state.setDrawerRebuildHook(rebuildWaypointsList);

        return root.children(
            viewport,
            topLeftCard,
            topRightBar,
            sliceRail,
            waypointsDrawer,
            bottomLeftBar
        );
    }

    private static UiNode<?> buildWaypointRow(WorldMapState state, WorldMapState.WaypointEntry wp) {
        WorldMapState.Strings s = state.strings();
        double dist = Math.hypot(wp.x() - state.playerX(), wp.z() - state.playerZ());
        String sub = String.format(Locale.ROOT, "%d, %d, %d · %dm", wp.x(), wp.y(), wp.z(), Math.round(dist));

        Label nameLbl = Ui.label(wp.name())
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(12f)
            .shrink(1f)
            .minWidth(0f);
        Label subLbl = Ui.label(sub)
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(10.5f)
            .color(UiTheme::muted)
            .shrink(1f)
            .minWidth(0f);

        Box textCol = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(1f)
            .children(nameLbl, subLbl);

        BevelButton visBtn = Ui.iconButton(wp.visible() ? IconId.EYE : IconId.EYE_OFF, s.toggleVisibilityTooltip())
            .flat(true)
            .frosted(false)
            .size(24f, 24f)
            .shrink(0f)
            .onClick(() -> state.invokeToggleWaypointVisibility(wp.id()));

        BevelButton delBtn = Ui.iconButton(IconId.DELETE, s.deleteTooltip())
            .flat(true)
            .frosted(false)
            .subtleCritical()
            .size(24f, 24f)
            .shrink(0f)
            .onClick(() -> state.invokeDeleteWaypoint(wp.id()));

        List<UiNode<?>> rowChildren = new ArrayList<>(5);
        rowChildren.add(new ColorSwatchStrip(wp.colorRgb()).width(3f).height(26f).shrink(0f));
        rowChildren.add(textCol);
        if (state.canTeleport()) {
            rowChildren.add(
                Ui.iconButton(IconId.PLAY, s.teleportTooltip())
                    .flat(true)
                    .frosted(false)
                    .size(24f, 24f)
                    .shrink(0f)
                    .onClick(() -> state.invokeTeleportTo(wp.x(), wp.y(), wp.z()))
            );
        }
        rowChildren.add(visBtn);
        rowChildren.add(delBtn);

        return new WaypointRowNode(state, wp)
            .widthPercent(1f)
            .padding(6f, 5f, 6f, 5f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(rowChildren);
    }

    private static String formatCoords(WorldMapState state) {
        int fx = (int) Math.floor(state.focusX().get());
        int fy = (int) Math.floor(state.focusY().get());
        int fz = (int) Math.floor(state.focusZ().get());
        String biome = state.biomeName();
        if (biome.isBlank()) {
            return String.format(Locale.ROOT, "X %d · Y %d · Z %d", fx, fy, fz);
        }
        return String.format(Locale.ROOT, "X %d · Y %d · Z %d · %s", fx, fy, fz, biome);
    }

    private static String formatStats(WorldMapState state) {
        return String.format(
            Locale.ROOT,
            state.strings().statsChunksFormat(),
            state.exploredChunks(),
            state.activeLodLabel(),
            state.backendLabel()
        );
    }

    private static final class FloatingPlate extends UiNode<FloatingPlate> {
        private FloatingPlate() {
            column();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            if (theme.acrylicBlurRadius() > 0f) {
                int tint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.86f : 0.74f);
                canvas.acrylic(r, 0f, tint, theme.acrylicBlurRadius());
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.92f : 0.86f);
                canvas.surface(r, 0f, bg, bg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            int border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.68f : 0.56f);
            canvas.surface(r, 0f, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    private static final class ColorSwatchStrip extends UiNode<ColorSwatchStrip> {
        private final int rgb;

        private ColorSwatchStrip(int rgb) {
            this.rgb = rgb & 0xFFFFFF;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (!r.isEmpty()) {
                int col = 0xFF000000 | rgb;
                canvas.surface(r, 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private static final class WaypointRowNode extends UiNode<WaypointRowNode> {
        private final WorldMapState state;
        private final WorldMapState.WaypointEntry waypoint;

        private WaypointRowNode(WorldMapState state, WorldMapState.WaypointEntry waypoint) {
            row();
            this.state = state;
            this.waypoint = waypoint;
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
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 0) {
                state.focusOnWaypoint(waypoint);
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
            boolean selected = waypoint.id().equals(state.selectedWaypointId().get());
            int bg = selected
                ? ColorUtil.withAlpha(theme.selectionSurface(), theme.isLight() ? 0.82f : 0.72f)
                : (isHovered()
                    ? ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.75f : 0.64f)
                    : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.45f : 0.36f));
            int border = selected
                ? theme.primary()
                : ColorUtil.withAlpha(theme.edge(), 0.36f);
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Vertical architectural height scrubber inspired by Memory Atlas's height rail, letting the
     * player scrub the 3D cutaway Y-plane smoothly across caves, builds, and the Nether.
     */
    private static final class HeightSliceRail extends UiNode<HeightSliceRail> {
        private final WorldMapState state;
        private boolean scrubbing;

        private HeightSliceRail(WorldMapState state) {
            this.state = state;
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
            if (button != 0) {
                return false;
            }
            Rect r = bounds();
            if (y >= r.bottom() - 26f) {
                state.snapSliceToPlayer();
                return true;
            }
            scrubbing = true;
            updateSliceFromPointer(y);
            return true;
        }

        @Override
        public boolean onPointerDrag(float x, float y, int button) {
            if (!scrubbing || button != 0) {
                return false;
            }
            updateSliceFromPointer(y);
            return true;
        }

        @Override
        public boolean onPointerUp(float x, float y, int button, boolean inside) {
            if (button == 0 && scrubbing) {
                scrubbing = false;
                return true;
            }
            return false;
        }

        @Override
        public boolean onScroll(float x, float y, double deltaX, double deltaY) {
            if (Math.abs(deltaY) < 0.0001) {
                return false;
            }
            int step = deltaY > 0 ? 4 : -4;
            state.setSliceY(state.sliceY().get() + step);
            return true;
        }

        private void updateSliceFromPointer(float py) {
            Rect r = bounds();
            float trackTop = r.y() + 26f;
            float trackBot = r.bottom() - 32f;
            float frac = 1f - Math.max(0f, Math.min(1f, (py - trackTop) / Math.max(1f, trackBot - trackTop)));
            int yVal = Math.round(WorldMapState.MIN_SLICE_Y + frac * (WorldMapState.MAX_SLICE_Y - WorldMapState.MIN_SLICE_Y));
            state.setSliceY(yVal);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int bg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.86f : 0.76f);
            int border = ColorUtil.withAlpha(theme.edge(), 0.58f);
            canvas.surface(r, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            int curY = state.sliceY().get();
            String yStr = "Y " + curY;
            canvas.text(yStr, r.x() + 2f, r.y() + 6f, r.width() - 4f, FontRole.UI_SEMIBOLD, 10.5f, theme.ink(), DrawCommand.TextAlign.CENTER, false);

            float trackX = r.x() + r.width() * 0.5f - 2f;
            float trackTop = r.y() + 26f;
            float trackBot = r.bottom() - 32f;
            float trackH = Math.max(20f, trackBot - trackTop);
            int trackBg = ColorUtil.withAlpha(theme.edge(), 0.42f);
            canvas.surface(new Rect(trackX, trackTop, 4f, trackH), 0f, trackBg, trackBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            float playerFrac = (float) (state.playerY() - WorldMapState.MIN_SLICE_Y)
                / (float) (WorldMapState.MAX_SLICE_Y - WorldMapState.MIN_SLICE_Y);
            playerFrac = Math.max(0f, Math.min(1f, playerFrac));
            float playerTickY = trackBot - playerFrac * trackH;
            int playerTickCol = theme.semantics().info();
            canvas.surface(new Rect(r.x() + 8f, playerTickY - 1f, r.width() - 16f, 2f), 0f, playerTickCol, playerTickCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            float frac = (float) (curY - WorldMapState.MIN_SLICE_Y)
                / (float) (WorldMapState.MAX_SLICE_Y - WorldMapState.MIN_SLICE_Y);
            float thumbY = trackBot - Math.max(0f, Math.min(1f, frac)) * trackH;
            int fillCol = theme.primary();
            canvas.surface(new Rect(trackX, thumbY, 4f, Math.max(0f, trackBot - thumbY)), 0f, fillCol, fillCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(r.x() + 10f, thumbY - 4f, r.width() - 20f, 8f), 0f, fillCol, fillCol, 1f, theme.surface(), BevelStyle.FLAT, 0, 0, 0);

            Rect snapRect = new Rect(r.x() + 4f, r.bottom() - 24f, r.width() - 8f, 20f);
            int snapBg = ColorUtil.withAlpha(theme.surfaceHover(), 0.72f);
            canvas.surface(snapRect, 0f, snapBg, snapBg, 1f, ColorUtil.withAlpha(theme.edge(), 0.48f), BevelStyle.FLAT, 0, 0, 0);
            canvas.icon(IconId.LOCATE, snapRect.x() + (snapRect.width() - 12f) * 0.5f, snapRect.y() + 4f, 12f, theme.ink(), false);
        }
    }
}
