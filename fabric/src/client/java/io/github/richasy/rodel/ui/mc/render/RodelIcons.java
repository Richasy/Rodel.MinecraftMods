package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.mc.render.IconSdfRenderState.Stroke;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Analytic SDF continuous-line vector icon renderer (24x24 design grid) with smooth
 * device-pixel antialiasing and rounded stroke caps on Vulkan.
 */
public final class RodelIcons {
    private static final float STROKE_HALF = 0.85f;
    private static final Map<IconId, List<Stroke>> GEOMETRY = new EnumMap<>(IconId.class);

    static {
        for (IconId id : IconId.values()) {
            GEOMETRY.put(id, buildGeometry(id));
        }
    }

    private RodelIcons() {}

    public static void draw(GuiGraphicsExtractor graphics, IconId icon, float x, float y, float size, int color) {
        if (icon == null || size <= 0f || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        if (RodelPipelines.iconAvailable()) {
            List<Stroke> strokes = GEOMETRY.get(icon);
            if (strokes != null && !strokes.isEmpty()) {
                IconSdfRenderState state = IconSdfRenderState.create(
                    graphics.pose(),
                    x,
                    y,
                    size,
                    color,
                    strokes,
                    graphics.scissorStack.peek()
                );
                if (state != null) {
                    graphics.guiRenderState.addGuiElement(state);
                    return;
                }
            }
        }
        drawFallback(graphics, icon, x, y, size, color);
    }

    private static List<Stroke> buildGeometry(IconId icon) {
        List<Stroke> out = new ArrayList<>();
        switch (icon) {
            case PLAY -> {
                // Crisp solid-looking play chevron triangle built from nested SDF capsules.
                path(out, 7.5f, 5f, 18.5f, 12f, 7.5f, 19f, 7.5f, 5f);
                seg(out, 9.5f, 8.2f, 14.5f, 12f, 1.35f);
                seg(out, 9.5f, 15.8f, 14.5f, 12f, 1.35f);
                seg(out, 9.5f, 8.2f, 9.5f, 15.8f, 1.35f);
            }
            case SERVER -> {
                box(out, 4, 4, 16, 6);
                box(out, 4, 14, 16, 6);
                disc(out, 7.5f, 7f, 1.1f);
                disc(out, 7.5f, 17f, 1.1f);
                seg(out, 14.5f, 7f, 17.5f, 7f, STROKE_HALF);
                seg(out, 14.5f, 17f, 17.5f, 17f, STROKE_HALF);
            }
            case WORLD, LANGUAGE -> {
                ring(out, 12, 12, 8.2f, 8.2f, STROKE_HALF);
                ring(out, 12, 12, 3.8f, 8.2f, STROKE_HALF * 0.9f);
                seg(out, 4f, 12f, 20f, 12f, STROKE_HALF * 0.9f);
            }
            case PEOPLE -> {
                ring(out, 9.2f, 7.8f, 3.1f, 3.1f, STROKE_HALF);
                path(out, 3.2f, 20f, 3.5f, 16.8f, 5.8f, 14.4f, 9.2f, 13.6f, 12.6f, 14.4f, 14.8f, 16.8f, 15.2f, 20f);
                path(out, 15.6f, 5.4f, 17.8f, 6.2f, 18.6f, 8.2f, 17.6f, 10.2f, 15.6f, 10.8f);
                path(out, 17.4f, 14.4f, 19.6f, 15.8f, 20.8f, 18.0f, 20.8f, 20f);
            }
            case SETTINGS -> {
                for (float row : new float[] {6f, 12f, 18f}) {
                    seg(out, 3.8f, row, 20.2f, row, STROKE_HALF);
                }
                disc(out, 8.5f, 6f, 2.2f);
                disc(out, 15.8f, 12f, 2.2f);
                disc(out, 10.2f, 18f, 2.2f);
            }
            case EXIT -> {
                path(out, 10.5f, 4.2f, 4.5f, 4.2f, 4.5f, 19.8f, 10.5f, 19.8f);
                seg(out, 9.5f, 12f, 20.2f, 12f, STROKE_HALF);
                path(out, 16.2f, 8f, 20.2f, 12f, 16.2f, 16f);
            }
            case ARROW_RIGHT -> path(out, 9.2f, 5.5f, 15.8f, 12f, 9.2f, 18.5f);
            case ARROW_LEFT -> path(out, 15.8f, 5.5f, 9.2f, 12f, 15.8f, 18.5f);
            case PACK -> {
                path(out, 12f, 3.2f, 20.5f, 7.8f, 20.5f, 16.4f, 12f, 21f, 3.5f, 16.4f, 3.5f, 7.8f, 12f, 3.2f);
                path(out, 3.5f, 7.8f, 12f, 12.4f, 20.5f, 7.8f);
                seg(out, 12f, 12.4f, 12f, 21f, STROKE_HALF);
            }
            case THEME_LIGHT -> {
                ring(out, 12f, 12f, 4.2f, 4.2f, STROKE_HALF);
                seg(out, 12f, 2.6f, 12f, 5.0f, STROKE_HALF);
                seg(out, 12f, 19.0f, 12f, 21.4f, STROKE_HALF);
                seg(out, 2.6f, 12f, 5.0f, 12f, STROKE_HALF);
                seg(out, 19.0f, 12f, 21.4f, 12f, STROKE_HALF);
                seg(out, 5.3f, 5.3f, 7.1f, 7.1f, STROKE_HALF);
                seg(out, 16.9f, 16.9f, 18.7f, 18.7f, STROKE_HALF);
                seg(out, 18.7f, 5.3f, 16.9f, 7.1f, STROKE_HALF);
                seg(out, 7.1f, 16.9f, 5.3f, 18.7f, STROKE_HALF);
            }
            case THEME_DARK -> {
                // Crisp crescent moon silhouette.
                path(out, 15.5f, 4.2f, 11.2f, 5.2f, 7.8f, 8.2f, 6.8f, 12.2f, 7.8f, 16.2f, 11.2f, 19.2f, 15.5f, 19.8f, 19.2f, 17.5f);
                path(out, 15.5f, 4.2f, 13.6f, 7.5f, 13.2f, 11.5f, 14.4f, 15.0f, 17.2f, 17.0f, 19.2f, 17.5f);
            }
            case ACCESSIBILITY -> {
                disc(out, 12f, 4.8f, 1.8f);
                seg(out, 4.5f, 9.5f, 19.5f, 9.5f, STROKE_HALF);
                seg(out, 12f, 9.5f, 12f, 14.5f, STROKE_HALF);
                seg(out, 12f, 14.5f, 8.0f, 20.5f, STROKE_HALF);
                seg(out, 12f, 14.5f, 16.0f, 20.5f, STROKE_HALF);
            }
            case CHECK -> path(out, 4.5f, 12.2f, 9.8f, 17.6f, 19.8f, 6.4f);
            case CLOSE -> {
                seg(out, 5.5f, 5.5f, 18.5f, 18.5f, STROKE_HALF);
                seg(out, 18.5f, 5.5f, 5.5f, 18.5f, STROKE_HALF);
            }
            case INFO -> {
                ring(out, 12f, 12f, 8.5f, 8.5f, STROKE_HALF);
                disc(out, 12f, 7.8f, 1.1f);
                seg(out, 12f, 11.2f, 12f, 16.8f, STROKE_HALF);
            }
        }
        return List.copyOf(out);
    }

    private static void seg(List<Stroke> out, float x0, float y0, float x1, float y1, float halfW) {
        out.add(new Stroke(0f, x0, y0, x1, y1, halfW));
    }

    private static void path(List<Stroke> out, float... pts) {
        for (int i = 2; i < pts.length; i += 2) {
            seg(out, pts[i - 2], pts[i - 1], pts[i], pts[i + 1], STROKE_HALF);
        }
    }

    private static void box(List<Stroke> out, float x, float y, float w, float h) {
        path(out, x, y, x + w, y, x + w, y + h, x, y + h, x, y);
    }

    private static void ring(List<Stroke> out, float cx, float cy, float rx, float ry, float halfW) {
        out.add(new Stroke(1f, cx, cy, rx, ry, halfW));
    }

    private static void disc(List<Stroke> out, float cx, float cy, float r) {
        out.add(new Stroke(2f, cx, cy, r, r, 0f));
    }

    private static void drawFallback(GuiGraphicsExtractor g, IconId icon, float x, float y, float size, int color) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        int is = Math.max(4, Math.round(size));
        g.outline(ix + 2, iy + 2, is - 4, is - 4, color);
    }
}
