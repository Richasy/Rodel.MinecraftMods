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
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitle3DRenderer;
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitleBlitState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2f;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Translates backend-agnostic {@link DrawCommand}s into batched RenderPearl Vulkan GUI elements:
 * SDF surfaces &amp; shadows, Dual-Kawase frosted Acrylic, device-pixel FreeType text,
 * SDF vector icons, and real-time 2x SSAA 3D sculpted stone promotional title.
 */
public final class RenderPearlCanvas implements SceneCanvas {
    private final GuiGraphicsExtractor graphics;
    private final Font font;
    private final MinecraftTextMeasurer measurer;
    private final float designScale;
    private final boolean useSdfShaders;
    private final Deque<Float> opacityStack = new ArrayDeque<>();
    private float currentOpacity = 1f;
    private int openClips;
    private int openTransforms;

    public RenderPearlCanvas(GuiGraphicsExtractor graphics, Font font, float designScale) {
        this.graphics = graphics;
        this.font = font;
        this.measurer = new MinecraftTextMeasurer(font, designScale);
        this.designScale = designScale;
        this.useSdfShaders = RodelPipelines.available();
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
            case DrawCommand.Shadow sh -> emitShadow(modulateShadow(sh));
            case DrawCommand.Acrylic ac -> emitAcrylic(ac);
            case DrawCommand.ShadeGradient g -> emitShadeGradient(g);
            case DrawCommand.Text t -> emitText(t);
            case DrawCommand.Icon ic -> RodelIcons.draw(graphics, ic.icon(), ic.x(), ic.y(), ic.size(), applyOpacity(ic.color()), designScale);
            case DrawCommand.FocusRing fr -> emitFocusRing(fr);
            case DrawCommand.PosterTitle3D pt -> emitPosterTitle3D(pt);
            case DrawCommand.Atmosphere at -> emitAtmosphere(at);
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
        int tint = applyOpacity(ac.tintColor());
        if (ac.bounds().isEmpty() || ((tint >>> 24) & 0xFF) == 0) {
            return;
        }
        DrawCommand.Acrylic modulated = new DrawCommand.Acrylic(ac.bounds(), ac.cornerRadius(), tint, ac.blurRadius());
        AcrylicRenderState frosted = AcrylicRenderState.create(graphics.pose(), modulated, graphics.scissorStack.peek());
        if (frosted != null) {
            graphics.guiRenderState.addGuiElement(frosted);
            return;
        }
        // Fallback for the first warmup frame before the Kawase blur target is populated.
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

    private void emitPosterTitle3D(DrawCommand.PosterTitle3D pt) {
        if (pt.bounds().isEmpty()) {
            return;
        }
        PosterTitle3DRenderer renderer = PosterTitle3DRenderer.get();
        renderer.requestFrame(pt.parallaxX(), pt.parallaxY(), pt.timeSeconds(), pt.entranceProgress(), pt.lightTheme(), pt.highContrast());
        var view = renderer.renderedView();
        if (view == null) {
            return;
        }
        // 16-tap RGSS supersampling resolve + soft atmospheric drop shadow in POSTER_RESOLVE!
        Rect r = pt.bounds();
        ScreenRectangle scissor = graphics.scissorStack.peek();
        int mainTint = applyOpacity(0xFFFFFFFF);
        PosterTitleBlitState mainState = PosterTitleBlitState.create(graphics.pose(), r, mainTint, view, scissor);
        if (mainState != null) {
            graphics.guiRenderState.addGuiElement(mainState);
        }
    }

    private void emitAtmosphere(DrawCommand.Atmosphere at) {
        if (RodelPipelines.progressiveBlurAvailable()) {
            AcrylicBlurEngine.requestProgressiveVeil(
                at.styleMode(),
                at.curtainProgress(),
                at.lightTheme(),
                at.timeSeconds(),
                at.baseTintArgb()
            );
            var veilView = AcrylicBlurEngine.progressiveVeilView();
            if (veilView != null) {
                ProgressiveVeilRenderState veil = ProgressiveVeilRenderState.create(
                    graphics.pose(),
                    at.bounds(),
                    veilView,
                    graphics.scissorStack.peek()
                );
                if (veil != null) {
                    graphics.guiRenderState.addGuiElement(veil);
                    return;
                }
            }
        }
        AtmosphereRenderState state = AtmosphereRenderState.create(graphics.pose(), at, graphics.scissorStack.peek());
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        }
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
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle rect = SurfaceSdfRenderState.computeScreenBounds(pose, r.x(), r.y(), r.right(), r.bottom());
        graphics.enableScissor(rect.left(), rect.top(), rect.right(), rect.bottom());
        openClips++;
    }

    private void emitPopClip() {
        if (openClips > 0) {
            graphics.disableScissor();
            openClips--;
        }
    }
}
