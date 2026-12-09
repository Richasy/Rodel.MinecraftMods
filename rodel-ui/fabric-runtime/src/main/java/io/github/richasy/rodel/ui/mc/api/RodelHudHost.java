package io.github.richasy.rodel.ui.mc.api;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.TokenOverrides;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import io.github.richasy.rodel.ui.mc.font.MinecraftTextMeasurer;
import io.github.richasy.rodel.ui.mc.render.HudLocalBlurRenderState;
import io.github.richasy.rodel.ui.mc.render.OffscreenLayerBlitState;
import io.github.richasy.rodel.ui.mc.render.OffscreenUiLayer;
import io.github.richasy.rodel.ui.mc.render.RenderPearlCanvas;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reusable HUD host — the In-Game HUD sibling of {@link RodelScreenHost}.
 *
 * <p>Allows authoring declarative HUD trees identically to Rodel GUI screens using {@link UiRoot},
 * Taffy layout, {@code core.motion}, and full {@link RenderPearlCanvas} shaders, while executing
 * a decoupled two-layer pipeline:
 * <ol>
 *   <li><strong>Real-Time Localized Progressive Blur (Layer 1)</strong>: every frame, emits
 *       {@link HudLocalBlurRenderState} pads from the latest atomic {@link PublishedHudFrame} so
 *       camera motion never lags at 60–240+ FPS.</li>
 *   <li><strong>Dirty-Driven 60Hz Cached Foreground (Layer 2A)</strong>: rasterizes the retained
 *       {@link UiRoot} into an {@link OffscreenUiLayer} only on structural/interactive immediate
 *       invalidation or at up to 60Hz during visual animations, compositing static frames in one
 *       premultiplied nearest-neighbor quad with zero CPU layout or offscreen GPU work.</li>
 * </ol>
 */
public final class RodelHudHost implements AutoCloseable {
    public static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final long DEFAULT_VISUAL_CADENCE_NANOS = 16_666_667L; // 60 Hz

    private final UiRoot uiRoot = new UiRoot(null);
    private final OffscreenUiLayer offscreenLayer;
    private final long visualCadenceNanos;

    private PublishedHudFrame publishedFrame = PublishedHudFrame.EMPTY;
    private long lastFrameNanos = System.nanoTime();
    private long lastRebuildNanos;
    private boolean resetFrameClock = true;
    private boolean immediateDirty = true;
    private boolean hasPublishedOnce;

    private int lastGuiWidth;
    private int lastGuiHeight;
    private int lastPhysWidth;
    private int lastPhysHeight;
    private int lastGuiScale;
    private @Nullable ThemeMode lastThemeMode;
    private @Nullable TokenOverrides lastOverrides;
    private boolean lastReducedMotion;
    private @Nullable MinecraftTextMeasurer cachedMeasurer;

    private long rebuildCount;
    private long cacheHitCount;

    public RodelHudHost(String label) {
        this(label, DEFAULT_VISUAL_CADENCE_NANOS);
    }

    public RodelHudHost(String label, long visualCadenceNanos) {
        this.offscreenLayer = new OffscreenUiLayer(label);
        this.visualCadenceNanos = Math.max(1_000_000L, visualCadenceNanos);
    }

    public UiRoot uiRoot() {
        return uiRoot;
    }

    public PublishedHudFrame publishedFrame() {
        return publishedFrame;
    }

    public long rebuildCount() {
        return rebuildCount;
    }

    public long cacheHitCount() {
        return cacheHitCount;
    }

    public long layoutCount() {
        return uiRoot.layoutCount();
    }

    public void setRoot(@Nullable UiNode<?> root) {
        uiRoot.setRoot(root);
        publishedFrame = PublishedHudFrame.EMPTY;
        resetFrameClock = true;
        immediateDirty = true;
        hasPublishedOnce = false;
    }

    /**
     * Requests a zero-latency same-frame foreground rebuild (bypassing the 60Hz visual throttle),
     * e.g., for hotbar selection changes, attack cooldown activation, damage flashes, or toggles.
     */
    public void markImmediateDirty() {
        this.immediateDirty = true;
        uiRoot.markVisualDirty();
    }

    /**
     * Requests a 60Hz-throttled visual foreground rebuild without forcing Taffy layout recomputation.
     */
    public void markVisualDirty() {
        uiRoot.markVisualDirty();
    }

    /**
     * Requests an immediate structural layout recomputation and same-frame foreground rebuild.
     */
    public void markStructuralDirty() {
        uiRoot.markLayoutDirty();
        this.immediateDirty = true;
    }

    public void resetClock() {
        this.resetFrameClock = true;
    }

    /**
     * Synchronizes theme/tokens/viewport, advances animations, conditionally rebuilds the cached
     * foreground {@link OffscreenUiLayer} according to the 4-class dirty contract, and emits all
     * real-time localized blur pads into {@code mainGraphics} for the current frame.
     */
    public PublishedHudFrame prepareAndEmitBackdropBlur(Minecraft mc, GuiGraphicsExtractor mainGraphics) {
        if (mc == null || mainGraphics == null || uiRoot.rootNode() == null) {
            publishedFrame = PublishedHudFrame.EMPTY;
            hasPublishedOnce = false;
            return PublishedHudFrame.EMPTY;
        }
        var window = mc.getWindow();
        if (window == null || mc.gameRenderer == null) {
            publishedFrame = PublishedHudFrame.EMPTY;
            hasPublishedOnce = false;
            return PublishedHudFrame.EMPTY;
        }
        // Read authoritative current-frame physical dimensions and GUI scale from WindowRenderState
        // because GameRenderer.render() resizes mainRenderTarget AFTER HUD extraction runs.
        var ws = mc.gameRenderer.gameRenderState().windowRenderState;
        int physW = (ws != null && ws.width > 0) ? ws.width : window.getWidth();
        int physH = (ws != null && ws.height > 0) ? ws.height : window.getHeight();
        int guiScale = Math.max(1, (ws != null && ws.guiScale > 0) ? ws.guiScale : window.getGuiScale());
        int guiW = mainGraphics.guiWidth();
        int guiH = mainGraphics.guiHeight();
        if (guiW < 1 || guiH < 1 || physW < 1 || physH < 1) {
            publishedFrame = PublishedHudFrame.EMPTY;
            hasPublishedOnce = false;
            return PublishedHudFrame.EMPTY;
        }
        float exactGuiW = (float) physW / (float) guiScale;
        float exactGuiH = (float) physH / (float) guiScale;

        long now = System.nanoTime();
        float dt;
        if (resetFrameClock) {
            dt = 0.001f;
            resetFrameClock = false;
        } else {
            dt = Math.min(0.05f, Math.max(0.0005f, (now - lastFrameNanos) / 1_000_000_000f));
        }
        lastFrameNanos = now;

        boolean envChanged = syncThemeAndAccessibility(mc);
        boolean sizeChanged = guiW != lastGuiWidth || guiH != lastGuiHeight
            || physW != lastPhysWidth || physH != lastPhysHeight || guiScale != lastGuiScale;
        if (sizeChanged) {
            lastGuiWidth = guiW;
            lastGuiHeight = guiH;
            lastPhysWidth = physW;
            lastPhysHeight = physH;
            lastGuiScale = guiScale;
            uiRoot.markLayoutDirty();
        }

        // Two-phase resource reservation: guarantee a valid physical-resolution offscreen target
        // BEFORE any blit state binds it on Frame 0 or resize frames.
        GpuTextureView reservedView = offscreenLayer.prepareTarget(physW, physH);
        if (reservedView == null) {
            publishedFrame = PublishedHudFrame.EMPTY;
            hasPublishedOnce = false;
            return PublishedHudFrame.EMPTY;
        }

        float logicalW = exactGuiW / DESIGN_SCALE;
        float logicalH = exactGuiH / DESIGN_SCALE;
        if (cachedMeasurer == null) {
            cachedMeasurer = new MinecraftTextMeasurer(mc.font, DESIGN_SCALE);
        }

        boolean structuralDirty = uiRoot.isLayoutDirty() || sizeChanged || envChanged || !hasPublishedOnce
            || publishedFrame.foregroundView() != reservedView;
        if (structuralDirty) {
            uiRoot.layoutIfNeeded(logicalW, logicalH, cachedMeasurer);
        }
        uiRoot.advance(dt);

        boolean mustImmediate = structuralDirty || immediateDirty;
        boolean visualDue = uiRoot.needsRedraw() && (now - lastRebuildNanos >= visualCadenceNanos);

        if (mustImmediate || visualDue) {
            rebuildForeground(mc, guiW, guiH, exactGuiW, exactGuiH, guiScale, physW, physH, reservedView, now);
        } else {
            cacheHitCount++;
        }

        // Always emit Layer 1 real-time localized progressive blur pads every single frame
        // (even on clean foreground cache hits) so 3D camera motion has zero lag.
        emitPublishedBlurPads(mainGraphics, publishedFrame);
        return publishedFrame;
    }

    /**
     * Emits the cached premultiplied-alpha foreground texture onto {@code mainGraphics} in a single
     * 1:1 physical-pixel nearest-neighbor quad.
     */
    public void emitForeground(GuiGraphicsExtractor mainGraphics, float opacity) {
        emitForeground(mainGraphics, publishedFrame, opacity);
    }

    /**
     * Emits the specified {@link PublishedHudFrame} cached premultiplied-alpha foreground texture
     * onto {@code mainGraphics} in a single 1:1 physical-pixel nearest-neighbor quad.
     */
    public void emitForeground(GuiGraphicsExtractor mainGraphics, PublishedHudFrame frame, float opacity) {
        if (mainGraphics == null || frame == null || !frame.hasForeground() || opacity <= 0.002f) {
            return;
        }
        OffscreenLayerBlitState blit = OffscreenLayerBlitState.createFullscreen(
            mainGraphics.pose(),
            frame.exactGuiWidth(),
            frame.exactGuiHeight(),
            frame.foregroundView(),
            opacity,
            mainGraphics.scissorStack.peek()
        );
        if (blit != null) {
            mainGraphics.guiRenderState.addGuiElement(blit);
        }
    }

    private void rebuildForeground(
        Minecraft mc,
        int guiW,
        int guiH,
        float exactGuiW,
        float exactGuiH,
        int guiScale,
        int physW,
        int physH,
        GpuTextureView reservedView,
        long nowNanos
    ) {
        List<PublishedHudFrame.CapturedBlurPad> capturedBlurs = new ArrayList<>();
        Map<String, Rect> capturedAnchors = new LinkedHashMap<>();

        RenderPearlCanvas.CaptureSink sink = new RenderPearlCanvas.CaptureSink() {
            @Override
            public void onLocalBlur(
                Matrix3x2fc pose,
                DrawCommand.LocalBlur blur,
                float layerOpacity,
                @Nullable ScreenRectangle scissorArea
            ) {
                capturedBlurs.add(PublishedHudFrame.CapturedBlurPad.from(pose, blur, layerOpacity, scissorArea));
            }

            @Override
            public void onAnchorMarker(
                Matrix3x2fc pose,
                DrawCommand.AnchorMarker anchor,
                float layerOpacity,
                @Nullable ScreenRectangle scissorArea
            ) {
                Rect r = anchor.bounds();
                float ax = pose.m00() * r.x() + pose.m10() * r.y() + pose.m20();
                float ay = pose.m01() * r.x() + pose.m11() * r.y() + pose.m21();
                float bx = pose.m00() * r.right() + pose.m10() * r.bottom() + pose.m20();
                float by = pose.m01() * r.right() + pose.m11() * r.bottom() + pose.m21();
                float left = Math.min(ax, bx);
                float top = Math.min(ay, by);
                capturedAnchors.put(
                    anchor.anchorId(),
                    new Rect(left, top, Math.max(0f, Math.max(ax, bx) - left), Math.max(0f, Math.max(ay, by) - top))
                );
            }
        };

        GuiGraphicsExtractor offscreenGraphics = offscreenLayer.beginCapture(mc, exactGuiW, exactGuiH, guiScale);
        RenderPearlCanvas canvas = new RenderPearlCanvas(offscreenGraphics, mc.font, DESIGN_SCALE, sink);
        canvas.begin();
        try {
            uiRoot.paint(canvas);
        } finally {
            canvas.end();
        }

        long nextGen = publishedFrame.generation() + 1L;
        publishedFrame = new PublishedHudFrame(
            nextGen,
            reservedView,
            guiW,
            guiH,
            exactGuiW,
            exactGuiH,
            guiScale,
            physW,
            physH,
            List.copyOf(capturedBlurs),
            Collections.unmodifiableMap(capturedAnchors)
        );
        immediateDirty = false;
        hasPublishedOnce = true;
        lastRebuildNanos = nowNanos;
        rebuildCount++;
    }

    private static void emitPublishedBlurPads(GuiGraphicsExtractor mainGraphics, PublishedHudFrame frame) {
        List<PublishedHudFrame.CapturedBlurPad> pads = frame.blurPads();
        if (pads.isEmpty()) {
            return;
        }
        Matrix3x2fc mainPose = mainGraphics.pose();
        ScreenRectangle mainScissor = mainGraphics.scissorStack.peek();
        for (int i = 0, size = pads.size(); i < size; i++) {
            PublishedHudFrame.CapturedBlurPad pad = pads.get(i);
            Matrix3x2f combinedPose = new Matrix3x2f(mainPose).mul(pad.pose());
            ScreenRectangle padScissor = pad.scissorArea();
            ScreenRectangle transformedPadScissor = null;
            if (padScissor != null) {
                if (padScissor.width() <= 0 || padScissor.height() <= 0) {
                    continue;
                }
                transformedPadScissor = SurfaceSdfRenderState.computeScreenBounds(
                    mainPose,
                    padScissor.left(),
                    padScissor.top(),
                    padScissor.right(),
                    padScissor.bottom()
                );
                if (transformedPadScissor.width() <= 0 || transformedPadScissor.height() <= 0) {
                    continue;
                }
            }
            ScreenRectangle scissor;
            if (mainScissor != null && transformedPadScissor != null) {
                scissor = mainScissor.intersection(transformedPadScissor);
                // Disjoint nested scissors yield null from intersection(); skip the pad completely
                // instead of treating null as unclipped.
                if (scissor == null) {
                    continue;
                }
            } else {
                scissor = mainScissor != null ? mainScissor : transformedPadScissor;
            }
            HudLocalBlurRenderState state = HudLocalBlurRenderState.create(
                combinedPose,
                pad.logicalBounds(),
                pad.featherPx(),
                pad.blurStrength(),
                pad.tintColor(),
                pad.maxTintOpacity(),
                pad.lightTheme(),
                pad.layerOpacity(),
                scissor
            );
            if (state != null) {
                mainGraphics.guiRenderState.addGuiElement(state);
            }
        }
    }

    private boolean syncThemeAndAccessibility(Minecraft mc) {
        boolean highContrast = mc.options != null && Boolean.TRUE.equals(mc.options.highContrast().get());
        ThemeMode mode = highContrast ? ThemeMode.HIGH_CONTRAST : RodelUiConfig.get().preferredThemeMode();
        TokenOverrides overrides = TokenHotReloader.poll();
        boolean reduced = highContrast || Boolean.TRUE.equals(overrides.reducedMotion());

        boolean changed = mode != lastThemeMode
            || !overrides.equals(lastOverrides)
            || reduced != lastReducedMotion;
        if (changed) {
            lastThemeMode = mode;
            lastOverrides = overrides;
            lastReducedMotion = reduced;
            uiRoot.motion().setReducedMotion(reduced);
            UiTheme resolved = overrides.applyTo(RodelThemes.of(mode));
            if (!hasPublishedOnce || reduced) {
                uiRoot.setTheme(resolved);
            } else {
                uiRoot.transitionTheme(resolved, 0.20f);
            }
        }
        return changed;
    }

    @Override
    public void close() {
        offscreenLayer.close();
        publishedFrame = PublishedHudFrame.EMPTY;
        hasPublishedOnce = false;
        immediateDirty = true;
    }
}
