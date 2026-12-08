package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.mc.font.MinecraftTextMeasurer;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.font.RodelFonts;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Translates backend-agnostic {@link DrawCommand}s into batched RenderPearl Vulkan GUI elements:
 * SDF surfaces &amp; shadows, Dual-Kawase frosted Acrylic, device-pixel FreeType text,
 * SDF vector icons, and real-time 2x SSAA 3D sculpted stone promotional title.
 */
public final class RenderPearlCanvas implements SceneCanvas {
    static {
        RodelOrnamentRenderer.ensureRegistered();
    }

    /**
     * Optional sink used by offscreen cached hosts (such as {@code RodelHudHost}) to capture
     * real-time localized blur pads and 3D-item/overlay anchors with their exact transformed pose,
     * cumulative opacity, and scissor state instead of baking live backdrop blur into the cache.
     */
    public interface CaptureSink {
        void onLocalBlur(
            Matrix3x2fc pose,
            DrawCommand.LocalBlur blur,
            float layerOpacity,
            @Nullable ScreenRectangle scissorArea
        );

        void onAnchorMarker(
            Matrix3x2fc pose,
            DrawCommand.AnchorMarker anchor,
            float layerOpacity,
            @Nullable ScreenRectangle scissorArea
        );
    }

    private final GuiGraphicsExtractor graphics;
    private final Font font;
    private final MinecraftTextMeasurer measurer;
    private final float designScale;
    private final boolean useSdfShaders;
    private final boolean useRevealShader;
    private final @Nullable CaptureSink captureSink;
    private final Deque<Float> opacityStack = new ArrayDeque<>();
    private float currentOpacity = 1f;
    private int openClips;
    private int openTransforms;

    public RenderPearlCanvas(GuiGraphicsExtractor graphics, Font font, float designScale) {
        this(graphics, font, designScale, null);
    }

    public RenderPearlCanvas(
        GuiGraphicsExtractor graphics,
        Font font,
        float designScale,
        @Nullable CaptureSink captureSink
    ) {
        this.graphics = graphics;
        this.font = font;
        this.measurer = new MinecraftTextMeasurer(font, designScale);
        this.designScale = designScale;
        this.useSdfShaders = RodelPipelines.available();
        this.useRevealShader = RodelPipelines.revealAvailable();
        this.captureSink = captureSink;
    }

    public MinecraftTextMeasurer measurer() {
        return measurer;
    }

    public void begin() {
        graphics.pose().pushMatrix();
        graphics.pose().scale(designScale);
    }

    public void end() {
        while (openClips > 0) {
            graphics.disableScissor();
            openClips--;
        }
        while (openTransforms > 0) {
            graphics.pose().popMatrix();
            openTransforms--;
        }
        opacityStack.clear();
        currentOpacity = 1f;
        graphics.pose().popMatrix();
    }

    private int applyOpacity(int argb) {
        return currentOpacity >= 0.999f ? argb : ColorUtil.withAlpha(argb, currentOpacity);
    }

    @Override
    public void emit(DrawCommand command) {
        switch (command) {
            case DrawCommand.Surface s -> emitSurface(modulateSurface(s));
            case DrawCommand.Reveal rev -> emitReveal(modulateReveal(rev));
            case DrawCommand.Shadow sh -> emitShadow(modulateShadow(sh));
            case DrawCommand.Acrylic ac -> emitAcrylic(ac);
            case DrawCommand.LocalBlur lb -> emitLocalBlur(lb);
            case DrawCommand.AnchorMarker am -> emitAnchorMarker(am);
            case DrawCommand.ShadeGradient g -> emitShadeGradient(g);
            case DrawCommand.Text t -> emitText(t);
            case DrawCommand.Icon ic -> RodelIcons.draw(graphics, ic.icon(), ic.x(), ic.y(), ic.size(), applyOpacity(ic.color()), ic.filled(), designScale);
            case DrawCommand.Texture tex -> emitTexture(tex);
            case DrawCommand.FocusRing fr -> emitFocusRing(fr);
            case DrawCommand.Custom custom -> CustomEffectRegistry.dispatch(custom.effectId(), graphics, custom.bounds(), currentOpacity, custom.payload());
            case DrawCommand.PushClip clip -> emitPushClip(clip.bounds());
            case DrawCommand.PopClip ignored -> emitPopClip();
            case DrawCommand.PushTransform tr -> emitPushTransform(tr);
            case DrawCommand.PopTransform ignored -> emitPopTransform();
            case DrawCommand.NextStratum ignored -> graphics.nextStratum();
        }
    }

    private DrawCommand.Surface modulateSurface(DrawCommand.Surface s) {
        if (currentOpacity >= 0.999f) {
            return s;
        }
        return new DrawCommand.Surface(
            s.bounds(),
            s.cornerRadius(),
            applyOpacity(s.fillTop()),
            applyOpacity(s.fillBottom()),
            s.borderWidth(),
            applyOpacity(s.borderColor()),
            s.bevelStyle(),
            applyOpacity(s.bevelHighlight()),
            applyOpacity(s.bevelShadow()),
            applyOpacity(s.glintColor())
        );
    }

    private DrawCommand.Reveal modulateReveal(DrawCommand.Reveal rev) {
        if (currentOpacity >= 0.999f) {
            return rev;
        }
        return new DrawCommand.Reveal(
            rev.bounds(),
            rev.cornerRadius(),
            rev.pointerX(),
            rev.pointerY(),
            rev.borderRadiusPx(),
            rev.fillRadiusPx(),
            rev.borderWidth(),
            applyOpacity(rev.borderColor()),
            applyOpacity(rev.fillColor()),
            rev.pressBloom()
        );
    }

    private void emitReveal(DrawCommand.Reveal rev) {
        if (!useRevealShader || rev.bounds().isEmpty() || currentOpacity <= 0.005f) {
            return;
        }
        RevealRenderState state = RevealRenderState.create(
            graphics.pose(),
            rev,
            graphics.scissorStack.peek()
        );
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        }
    }

    private DrawCommand.Shadow modulateShadow(DrawCommand.Shadow sh) {
        if (currentOpacity >= 0.999f) {
            return sh;
        }
        return new DrawCommand.Shadow(
            sh.bounds(),
            sh.cornerRadius(),
            sh.blurSigma(),
            sh.spread(),
            sh.offsetX(),
            sh.offsetY(),
            applyOpacity(sh.color()),
            sh.inset(),
            sh.cutout()
        );
    }

    private void emitPushTransform(DrawCommand.PushTransform tr) {
        opacityStack.push(currentOpacity);
        currentOpacity = Math.max(0f, Math.min(1f, currentOpacity * tr.opacity()));
        graphics.pose().pushMatrix();
        graphics.pose().translate(tr.offsetX(), tr.offsetY());
        if (Math.abs(tr.scale() - 1f) >= 0.0005f) {
            graphics.pose().translate(tr.pivotX(), tr.pivotY());
            graphics.pose().scale(tr.scale(), tr.scale());
            graphics.pose().translate(-tr.pivotX(), -tr.pivotY());
        }
        openTransforms++;
    }

    private void emitPopTransform() {
        if (openTransforms > 0) {
            graphics.pose().popMatrix();
            openTransforms--;
        }
        if (!opacityStack.isEmpty()) {
            currentOpacity = opacityStack.pop();
        }
    }

    private void emitSurface(DrawCommand.Surface s) {
        if (s.bounds().isEmpty()) {
            return;
        }
        if (useSdfShaders) {
            SurfaceSdfRenderState state = SurfaceSdfRenderState.create(
                graphics.pose(),
                s,
                graphics.scissorStack.peek()
            );
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
                return;
            }
        }
        emitSurfaceFallback(s);
    }

    private void emitSurfaceFallback(DrawCommand.Surface s) {
        Rect r = s.bounds();
        int x0 = Math.round(r.x());
        int y0 = Math.round(r.y());
        int x1 = Math.round(r.right());
        int y1 = Math.round(r.bottom());
        int w = x1 - x0;
        int h = y1 - y0;
        if (w <= 0 || h <= 0) {
            return;
        }
        if (s.fillTop() == s.fillBottom()) {
            graphics.fill(x0, y0, x1, y1, s.fillTop());
        } else {
            graphics.fillGradient(x0, y0, x1, y1, s.fillTop(), s.fillBottom());
        }
        if (s.borderWidth() > 0f && ((s.borderColor() >>> 24) & 0xFF) > 0) {
            graphics.outline(x0, y0, w, h, s.borderColor());
        }
        if (s.bevelStyle() != BevelStyle.FLAT && w > 4 && h > 4) {
            boolean raised = s.bevelStyle() == BevelStyle.RAISED || s.bevelStyle() == BevelStyle.ACCENT_RAISED;
            int topCol = raised ? s.bevelHighlight() : s.bevelShadow();
            int botCol = raised ? s.bevelShadow() : s.bevelHighlight();
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 3, topCol);
            graphics.fill(x0 + 1, y1 - 3, x1 - 1, y1 - 1, botCol);
        }
    }

    private void emitShadow(DrawCommand.Shadow sh) {
        if (sh.bounds().isEmpty()) {
            return;
        }
        if (useSdfShaders) {
            ShadowSdfRenderState state = ShadowSdfRenderState.create(
                graphics.pose(),
                sh,
                graphics.scissorStack.peek()
            );
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
                return;
            }
        }
        if (!sh.inset()) {
            Rect r = sh.bounds();
            int x0 = Math.round(r.x() + sh.offsetX());
            int y0 = Math.round(r.y() + sh.offsetY());
            int x1 = Math.round(r.right() + sh.offsetX());
            int y1 = Math.round(r.bottom() + sh.offsetY());
            graphics.fill(x0, y0, x1, y1, sh.color());
        }
    }

    private void emitAcrylic(DrawCommand.Acrylic ac) {
        if (ac.bounds().isEmpty() || currentOpacity <= 0.005f || ((ac.tintColor() >>> 24) & 0xFF) == 0) {
            return;
        }
        AcrylicRenderState frosted = AcrylicRenderState.create(
            graphics.pose(),
            ac,
            currentOpacity,
            graphics.scissorStack.peek()
        );
        if (frosted != null) {
            graphics.guiRenderState.addGuiElement(frosted);
            return;
        }
        int tint = applyOpacity(ac.tintColor());
        DrawCommand.Surface backing = new DrawCommand.Surface(
            ac.bounds(),
            ac.cornerRadius(),
            tint,
            tint,
            0f,
            0,
            BevelStyle.FLAT,
            0,
            0,
            0
        );
        emitSurface(backing);
    }

    private void emitLocalBlur(DrawCommand.LocalBlur lb) {
        if (lb.bounds().isEmpty() || currentOpacity <= 0.005f) {
            return;
        }
        if (captureSink != null) {
            captureSink.onLocalBlur(
                new Matrix3x2f(graphics.pose()),
                lb,
                currentOpacity,
                graphics.scissorStack.peek()
            );
            return;
        }
        HudLocalBlurRenderState state = HudLocalBlurRenderState.create(
            graphics.pose(),
            lb.bounds(),
            lb.featherPx(),
            lb.blurStrength(),
            lb.tintColor(),
            lb.maxTintOpacity(),
            lb.lightTheme(),
            currentOpacity,
            graphics.scissorStack.peek()
        );
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
            return;
        }
        int tint = applyOpacity(ColorUtil.withAlpha(lb.tintColor(), Math.max(0f, Math.min(1f, lb.maxTintOpacity()))));
        emitSurface(new DrawCommand.Surface(
            lb.bounds(),
            0f,
            tint,
            tint,
            0f,
            0,
            BevelStyle.FLAT,
            0,
            0,
            0
        ));
    }

    private void emitAnchorMarker(DrawCommand.AnchorMarker am) {
        if (captureSink == null || am.bounds().isEmpty()) {
            return;
        }
        captureSink.onAnchorMarker(
            new Matrix3x2f(graphics.pose()),
            am,
            currentOpacity,
            graphics.scissorStack.peek()
        );
    }

    private void emitShadeGradient(DrawCommand.ShadeGradient g) {
        GradientRenderState state = GradientRenderState.create(
            graphics.pose(),
            g.bounds(),
            applyOpacity(g.startColor()),
            applyOpacity(g.endColor()),
            g.horizontal(),
            graphics.scissorStack.peek()
        );
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        }
    }

    private void emitText(DrawCommand.Text t) {
        int color = applyOpacity(t.color());
        if (t.text() == null || t.text().isEmpty() || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        String rendered = t.ellipsis() && t.maxWidth() > 0f
            ? measurer.ellipsize(t.text(), t.fontRole(), t.size(), t.maxWidth())
            : t.text();
        if (rendered.isEmpty()) {
            return;
        }
        float textW = measurer.measureWidth(rendered, t.fontRole(), t.size());
        float drawX = switch (t.align()) {
            case LEFT -> t.x();
            case CENTER -> t.x() + Math.max(0f, t.maxWidth() - textW) * 0.5f;
            case RIGHT -> t.x() + Math.max(0f, t.maxWidth() - textW);
        };

        // Prefer our device-pixel FreeType 2 Vulkan font engine for crisp UI typography!
        RodelFontEngine ft = RodelFontEngine.get();
        if (t.fontRole() != FontRole.PIXEL && ft.isAvailable()) {
            ft.emitText(graphics, rendered, drawX, t.y(), t.size(), t.fontRole(), color, ft.currentDeviceScale(designScale));
            return;
        }

        Component component = RodelFonts.styled(rendered, t.fontRole());
        float textScale = t.size() / Math.max(1f, font.lineHeight);
        graphics.pose().pushMatrix();
        graphics.pose().translate(drawX, t.y());
        graphics.pose().scale(textScale);
        graphics.text(font, component, 0, 0, color, false);
        graphics.pose().popMatrix();
    }

    private void emitTexture(DrawCommand.Texture tex) {
        if (tex.bounds().isEmpty()) {
            return;
        }
        int color = applyOpacity(tex.tintColor());
        if (((color >>> 24) & 0xFF) == 0) {
            return;
        }
        Identifier location = TextureRegistry.resolve(tex.handle().id());
        if (location == null) {
            return;
        }
        Rect r = tex.bounds();
        int x = Math.round(r.x());
        int y = Math.round(r.y());
        int w = Math.max(1, Math.round(r.width()));
        int h = Math.max(1, Math.round(r.height()));
        int uvScale = 16384;
        float u = tex.u0() * uvScale;
        float v = tex.v0() * uvScale;
        int regionW = Math.round((tex.u1() - tex.u0()) * uvScale);
        int regionH = Math.round((tex.v1() - tex.v0()) * uvScale);
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            location,
            x,
            y,
            u,
            v,
            w,
            h,
            regionW,
            regionH,
            uvScale,
            uvScale,
            color
        );
    }

    private void emitFocusRing(DrawCommand.FocusRing fr) {
        Rect r = fr.bounds().outset(fr.offset());
        DrawCommand.Surface ring = new DrawCommand.Surface(
            r,
            0f,
            0,
            0,
            fr.thickness(),
            applyOpacity(fr.color()),
            BevelStyle.FLAT,
            0,
            0,
            0
        );
        emitSurface(ring);
    }

    private void emitPushClip(Rect r) {
        // GuiGraphicsExtractor.enableScissor already transforms coordinates by graphics.pose() (DESIGN_SCALE + translations).
        graphics.enableScissor(
            Math.round(r.x()),
            Math.round(r.y()),
            Math.round(r.right()),
            Math.round(r.bottom())
        );
        openClips++;
    }

    private void emitPopClip() {
        if (openClips > 0) {
            graphics.disableScissor();
            openClips--;
        }
    }
}
