package io.github.richasy.rodel.worldmap.ui;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Full-bleed interactive 3D miniature world-map stage handling smooth camera pan (left drag),
 * 360-degree yaw orbit &amp; pitch tilt (right/middle drag), exponential zoom (scroll wheel),
 * keyboard navigation, 3D-projected FreeType waypoint labels, and a minimal compass rose.
 */
public final class WorldMapViewportNode extends UiNode<WorldMapViewportNode> {
    public static final String EFFECT_ID = "rodel_worldmap:world_map_3d";

    public record Payload(
        double focusX,
        double focusY,
        double focusZ,
        float yawDeg,
        float pitchDeg,
        float zoomBlocks,
        boolean cutaway,
        int sliceY,
        boolean drainWater,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast
    ) {}

    private final WorldMapState state;

    private double targetX;
    private double targetY;
    private double targetZ;
    private double displayX;
    private double displayY;
    private double displayZ;

    private float targetYawDeg;
    private float targetPitchDeg;
    private float targetZoomBlocks;
    private float displayYawDeg;
    private float displayPitchDeg;
    private float displayZoomBlocks;

    private boolean cameraInitialized;
    private boolean updatingStateFromNode;
    private float elapsedSeconds;

    private int dragMode;
    private boolean movedDuringDrag;
    private float lastPointerX;
    private float lastPointerY;

    public WorldMapViewportNode(WorldMapState state) {
        this.state = Objects.requireNonNull(state, "state");
        syncFromStateImmediate();
        state.setCameraPresetHook(this::applyPresetSmooth);
        state.setRecenterHook(this::syncFocusTargetFromState);
        state.setCameraSyncHook(this::syncAllTargetsFromState);
    }

    public void syncFromStateImmediate() {
        targetX = displayX = state.focusX().get();
        targetY = displayY = state.focusY().get();
        targetZ = displayZ = state.focusZ().get();
        targetYawDeg = displayYawDeg = state.yawDeg().get();
        targetPitchDeg = displayPitchDeg = state.pitchDeg().get();
        targetZoomBlocks = displayZoomBlocks = state.zoomBlocks().get();
        cameraInitialized = true;
    }

    private void syncFocusTargetFromState() {
        targetX = state.focusX().get();
        targetY = state.focusY().get();
        targetZ = state.focusZ().get();
    }

    private void syncAllTargetsFromState() {
        if (updatingStateFromNode) {
            return;
        }
        targetX = state.focusX().get();
        targetY = state.focusY().get();
        targetZ = state.focusZ().get();
        targetYawDeg = state.yawDeg().get();
        targetPitchDeg = state.pitchDeg().get();
        targetZoomBlocks = state.zoomBlocks().get();
    }

    private void applyPresetSmooth(WorldMapState.ViewMode mode) {
        targetYawDeg = mode.defaultYawDeg();
        targetPitchDeg = mode.defaultPitchDeg();
        targetZoomBlocks = mode.defaultZoomBlocks();
    }

    private void pushCameraToState(boolean following) {
        updatingStateFromNode = true;
        try {
            state.updateCamera(targetX, targetY, targetZ, targetYawDeg, targetPitchDeg, targetZoomBlocks, following);
        } finally {
            updatingStateFromNode = false;
        }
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
    public boolean onPointerDown(float x, float y, int button) {
        if (button != 0 && button != 1 && button != 2) {
            return false;
        }
        dragMode = button == 0 ? 1 : 2;
        movedDuringDrag = false;
        lastPointerX = x;
        lastPointerY = y;
        return true;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (dragMode == 0) {
            return false;
        }
        float dx = x - lastPointerX;
        float dy = y - lastPointerY;
        lastPointerX = x;
        lastPointerY = y;
        if (Math.hypot(dx, dy) > 2.0f) {
            movedDuringDrag = true;
        }

        Rect r = bounds();
        float viewportMin = Math.max(240f, Math.min(r.width(), r.height()));

        if (dragMode == 1) {
            float blocksPerPx = (displayZoomBlocks * 2.0f) / viewportMin;
            double yawRad = Math.toRadians(displayYawDeg);
            double cosY = Math.cos(yawRad);
            double sinY = Math.sin(yawRad);
            float pitchSin = Math.max(0.38f, (float) Math.sin(Math.toRadians(displayPitchDeg)));
            double screenRight = -dx * blocksPerPx;
            double screenDown = (-dy * blocksPerPx) / pitchSin;
            targetX += screenRight * cosY + screenDown * sinY;
            targetZ += -screenRight * sinY + screenDown * cosY;
            pushCameraToState(false);
            return true;
        }

        targetYawDeg = normalizeAngle(targetYawDeg + dx * 0.42f);
        targetPitchDeg = clamp(targetPitchDeg + dy * 0.34f, WorldMapState.MIN_PITCH_DEG, WorldMapState.MAX_PITCH_DEG);
        pushCameraToState(state.followPlayer().get());
        return true;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        int prevMode = dragMode;
        dragMode = 0;
        if (prevMode == 1 && !movedDuringDrag && inside) {
            WorldMapState.ProjectedPin hit = hitTestPin(x, y);
            if (hit != null && !hit.isPlayer()) {
                for (WorldMapState.WaypointEntry wp : state.waypoints()) {
                    if (wp.id().equals(hit.id())) {
                        state.focusOnWaypoint(wp);
                        return true;
                    }
                }
            }
        }
        return prevMode != 0;
    }

    @Override
    public boolean onScroll(float x, float y, double deltaX, double deltaY) {
        if (Math.abs(deltaY) < 0.0001) {
            return false;
        }
        float factor = deltaY > 0 ? 0.86f : (1f / 0.86f);
        targetZoomBlocks = clamp(targetZoomBlocks * factor, WorldMapState.MIN_ZOOM_BLOCKS, WorldMapState.MAX_ZOOM_BLOCKS);
        pushCameraToState(state.followPlayer().get());
        return true;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        float panStep = Math.max(4f, displayZoomBlocks * 0.22f);
        double yawRad = Math.toRadians(displayYawDeg);
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);
        return switch (keyCode) {
            case KeyCode.W, KeyCode.UP -> {
                targetX -= sinY * panStep;
                targetZ -= cosY * panStep;
                pushCameraToState(false);
                yield true;
            }
            case KeyCode.S, KeyCode.DOWN -> {
                targetX += sinY * panStep;
                targetZ += cosY * panStep;
                pushCameraToState(false);
                yield true;
            }
            case KeyCode.A, KeyCode.LEFT -> {
                targetX -= cosY * panStep;
                targetZ += sinY * panStep;
                pushCameraToState(false);
                yield true;
            }
            case KeyCode.D, KeyCode.RIGHT -> {
                targetX += cosY * panStep;
                targetZ -= sinY * panStep;
                pushCameraToState(false);
                yield true;
            }
            case KeyCode.Q -> {
                targetYawDeg = normalizeAngle(targetYawDeg - 18f);
                pushCameraToState(state.followPlayer().get());
                yield true;
            }
            case KeyCode.E -> {
                targetYawDeg = normalizeAngle(targetYawDeg + 18f);
                pushCameraToState(state.followPlayer().get());
                yield true;
            }
            case KeyCode.EQUAL -> {
                targetZoomBlocks = clamp(targetZoomBlocks * 0.84f, WorldMapState.MIN_ZOOM_BLOCKS, WorldMapState.MAX_ZOOM_BLOCKS);
                pushCameraToState(state.followPlayer().get());
                yield true;
            }
            case KeyCode.MINUS -> {
                targetZoomBlocks = clamp(targetZoomBlocks / 0.84f, WorldMapState.MIN_ZOOM_BLOCKS, WorldMapState.MAX_ZOOM_BLOCKS);
                pushCameraToState(state.followPlayer().get());
                yield true;
            }
            case KeyCode.SPACE, KeyCode.HOME -> {
                state.recenterOnPlayer();
                yield true;
            }
            case KeyCode.C -> {
                state.toggleLayerMode();
                yield true;
            }
            case KeyCode.V -> {
                state.toggleDrainWater();
                yield true;
            }
            case KeyCode.DIGIT_1 -> {
                state.applyViewMode(WorldMapState.ViewMode.DIORAMA);
                yield true;
            }
            case KeyCode.DIGIT_2 -> {
                state.applyViewMode(WorldMapState.ViewMode.ISOMETRIC);
                yield true;
            }
            case KeyCode.DIGIT_3 -> {
                state.applyViewMode(WorldMapState.ViewMode.TOP_DOWN);
                yield true;
            }
            default -> false;
        };
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        if (!cameraInitialized) {
            syncFromStateImmediate();
        }
        float dt = Math.max(0f, Math.min(deltaSeconds, 0.1f));
        if (!instant) {
            elapsedSeconds += dt;
        }
        if (state.followPlayer().get()) {
            targetX = state.playerX();
            targetY = state.playerY();
            targetZ = state.playerZ();
        }
        if (instant) {
            displayX = targetX;
            displayY = targetY;
            displayZ = targetZ;
            displayYawDeg = targetYawDeg;
            displayPitchDeg = targetPitchDeg;
            displayZoomBlocks = targetZoomBlocks;
            return;
        }
        float smooth = 1f - (float) Math.exp(-14.0 * dt);
        displayX += (targetX - displayX) * smooth;
        displayY += (targetY - displayY) * smooth;
        displayZ += (targetZ - displayZ) * smooth;
        float yawDelta = normalizeAngle(targetYawDeg - displayYawDeg);
        displayYawDeg = normalizeAngle(displayYawDeg + yawDelta * smooth);
        displayPitchDeg += (targetPitchDeg - displayPitchDeg) * smooth;
        displayZoomBlocks += (targetZoomBlocks - displayZoomBlocks) * smooth;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        boolean hc = theme.isHighContrast();

        if (hc) {
            canvas.surface(r, 0f, theme.surface(), theme.surface(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        } else if (theme.acrylicBlurRadius() > 0f) {
            // High-translucency Dual-Kawase frosted glass lets the live blurred 3D game world show through.
            int frostedTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.34f : 0.36f);
            canvas.acrylic(r, 0f, frostedTint, theme.acrylicBlurRadius());
        } else {
            int bgTop = ColorUtil.withAlpha(theme.semantics().popoverSurface(), theme.isLight() ? 0.72f : 0.74f);
            int bgBot = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.68f : 0.78f);
            canvas.surface(r, 0f, bgTop, bgBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        boolean cutaway = state.layerMode().get() == WorldMapState.LayerMode.CUTAWAY;
        canvas.customEffect(r, EFFECT_ID, new Payload(
            displayX,
            displayY,
            displayZ,
            displayYawDeg,
            displayPitchDeg,
            displayZoomBlocks,
            cutaway,
            state.sliceY().get(),
            state.drainWater().get(),
            hc ? 0f : elapsedSeconds,
            theme.isLight(),
            hc
        ));

        if (!state.followPlayer().get()) {
            renderFocusReticle(canvas, r, theme);
        }

        renderProjectedPins(canvas, ctx, r, theme);
        renderCompassRose(canvas, ctx, r, theme);
    }

    private void renderFocusReticle(SceneCanvas canvas, Rect r, UiTheme theme) {
        float cx = r.x() + r.width() * 0.5f;
        float cy = r.y() + r.height() * 0.5f;
        int col = ColorUtil.withAlpha(theme.primary(), 0.72f);
        canvas.surface(new Rect(cx - 7f, cy - 0.75f, 4.5f, 1.5f), 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(cx + 2.5f, cy - 0.75f, 4.5f, 1.5f), 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(cx - 0.75f, cy - 7f, 1.5f, 4.5f), 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(cx - 0.75f, cy + 2.5f, 1.5f, 4.5f), 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    private void renderProjectedPins(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
        List<WorldMapState.ProjectedPin> pins = state.projectedPins();
        if (pins.isEmpty()) {
            return;
        }
        String selectedId = state.selectedWaypointId().get();
        int tagBg = theme.isHighContrast()
            ? theme.surface()
            : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.90f : 0.82f);
        int tagBorder = theme.isHighContrast() ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.65f);

        for (WorldMapState.ProjectedPin pin : pins) {
            if (!pin.inFront() || pin.isPlayer()) {
                continue;
            }
            float sx = r.x() + pin.normX() * r.width();
            float sy = r.y() + pin.normY() * r.height();
            if (sx < r.x() + 18f || sx > r.right() - 18f || sy < r.y() + 64f || sy > r.bottom() - 48f) {
                continue;
            }
            double dist = Math.hypot(pin.x() - state.playerX(), pin.z() - state.playerZ());
            String label = pin.name() + " · " + Math.round(dist) + "m";
            float fontSize = 11f;
            float textW = Math.min(180f, ctx.textMeasurer().measureWidth(label, FontRole.UI_SEMIBOLD, fontSize));
            float textH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
            float padX = 8f;
            float tagW = textW + padX * 2f + 5f;
            float tagH = Math.max(20f, textH + 6f);
            Rect tag = new Rect(sx - tagW * 0.5f, sy - tagH - 12f, tagW, tagH);

            boolean selected = pin.id().equals(selectedId);
            int border = selected ? theme.primary() : tagBorder;
            canvas.surface(tag, 0f, tagBg, tagBg, selected ? 1.5f : 1f, border, BevelStyle.FLAT, 0, 0, 0);

            int accentBar = 0xFF000000 | (pin.colorRgb() & 0xFFFFFF);
            canvas.surface(new Rect(tag.x(), tag.y(), 3f, tag.height()), 0f, accentBar, accentBar, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(sx - 0.75f, tag.bottom(), 1.5f, 10f), 0f, accentBar, accentBar, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            canvas.text(
                label,
                tag.x() + 3f + padX,
                tag.y() + (tagH - textH) * 0.5f,
                textW + 2f,
                FontRole.UI_SEMIBOLD,
                fontSize,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        }
    }

    private void renderCompassRose(SceneCanvas canvas, UiContext ctx, Rect r, UiTheme theme) {
        float boxSize = 54f;
        float margin = 20f;
        Rect box = new Rect(r.right() - boxSize - margin, r.bottom() - boxSize - margin, boxSize, boxSize);
        int bg = theme.isHighContrast()
            ? theme.surface()
            : ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.86f : 0.74f);
        int border = theme.isHighContrast() ? theme.edge() : ColorUtil.withAlpha(theme.edge(), 0.54f);
        canvas.surface(box, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        float cx = box.x() + boxSize * 0.5f;
        float cy = box.y() + boxSize * 0.5f;
        double yawRad = Math.toRadians(displayYawDeg);
        float radius = 17f;

        float nx = (float) Math.sin(yawRad);
        float ny = (float) -Math.cos(yawRad);

        WorldMapState.Strings s = state.strings();
        drawCardinal(canvas, ctx, cx + nx * radius, cy + ny * radius, s.northLabel(), theme.semantics().critical(), true);
        drawCardinal(canvas, ctx, cx - nx * radius, cy - ny * radius, s.southLabel(), theme.muted(), false);
        drawCardinal(canvas, ctx, cx - ny * radius, cy + nx * radius, s.eastLabel(), theme.muted(), false);
        drawCardinal(canvas, ctx, cx + ny * radius, cy - nx * radius, s.westLabel(), theme.muted(), false);

        canvas.surface(new Rect(cx - 1.5f, cy - 1.5f, 3f, 3f), 0f, theme.primary(), theme.primary(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    private static void drawCardinal(
        SceneCanvas canvas,
        UiContext ctx,
        float x,
        float y,
        String label,
        int color,
        boolean north
    ) {
        float fontSize = north ? 11f : 9.5f;
        float w = 16f;
        float h = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
        canvas.text(
            label,
            x - w * 0.5f,
            y - h * 0.5f,
            w,
            FontRole.UI_SEMIBOLD,
            fontSize,
            color,
            DrawCommand.TextAlign.CENTER,
            false
        );
    }

    private WorldMapState.@Nullable ProjectedPin hitTestPin(float px, float py) {
        Rect r = bounds();
        for (WorldMapState.ProjectedPin pin : state.projectedPins()) {
            if (!pin.inFront() || pin.isPlayer()) {
                continue;
            }
            float sx = r.x() + pin.normX() * r.width();
            float sy = r.y() + pin.normY() * r.height();
            if (Math.abs(px - sx) <= 64f && py >= sy - 38f && py <= sy + 8f) {
                return pin;
            }
        }
        return null;
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float normalizeAngle(float deg) {
        float n = deg % 360f;
        if (n > 180f) {
            n -= 360f;
        } else if (n < -180f) {
            n += 360f;
        }
        return n;
    }
}
