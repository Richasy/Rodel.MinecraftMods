package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.scene.IconId;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Crisp 24x24 continuous-line geometric icon renderer aligned with Rodel Minecraft Launcher.
 */
public final class RodelIcons {
    private RodelIcons() {}

    public static void draw(GuiGraphicsExtractor graphics, IconId icon, float x, float y, float size, int color) {
        if (icon == null || size <= 0f || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 24f);
        switch (icon) {
            case PLAY -> {
                for (int row = 4; row < 20; row++) {
                    float len = 13f * (1f - Math.abs(row + 0.5f - 12f) / 8f);
                    rect(graphics, 7f, row, len, 1.1f, color);
                }
            }
            case SERVER -> {
                box(graphics, 4, 4, 16, 6, color);
                box(graphics, 4, 14, 16, 6, color);
                rect(graphics, 6.5f, 6.3f, 1.5f, 1.5f, color);
                rect(graphics, 6.5f, 16.3f, 1.5f, 1.5f, color);
                line(graphics, 15, 7, 18, 7, color);
                line(graphics, 15, 17, 18, 17, color);
            }
            case WORLD, LANGUAGE -> {
                ellipse(graphics, 12, 12, 8, 8, color);
                ellipse(graphics, 12, 12, 4, 8, color);
                line(graphics, 4, 12, 20, 12, color);
            }
            case PEOPLE -> {
                ellipse(graphics, 9, 8, 3, 3, color);
                path(graphics, color, 3, 20, 3, 17, 5, 14, 9, 12, 13, 14, 15, 17, 15, 20);
                path(graphics, color, 16, 5, 18, 6, 19, 8, 18, 10, 16, 11);
                path(graphics, color, 18, 14, 20, 16, 21, 18, 21, 20);
            }
            case SETTINGS -> {
                for (int row : new int[] {6, 12, 18}) {
                    line(graphics, 4, row, 20, row, color);
                }
                line(graphics, 8, 3, 8, 9, color);
                line(graphics, 16, 9, 16, 15, color);
                line(graphics, 10, 15, 10, 21, color);
            }
            case EXIT -> {
                path(graphics, color, 10, 4, 4, 4, 4, 20, 10, 20);
                line(graphics, 9, 12, 21, 12, color);
                path(graphics, color, 17, 8, 21, 12, 17, 16);
            }
            case ARROW_RIGHT -> path(graphics, color, 9, 5, 16, 12, 9, 19);
            case ARROW_LEFT -> path(graphics, color, 16, 5, 9, 12, 16, 19);
            case PACK -> {
                path(graphics, color, 12, 3, 21, 8, 21, 17, 12, 22, 3, 17, 3, 8, 12, 3);
                path(graphics, color, 3, 8, 12, 13, 21, 8);
                line(graphics, 12, 13, 12, 22, color);
            }
            case THEME_LIGHT -> {
                ellipse(graphics, 12, 12, 4.5f, 4.5f, color);
                line(graphics, 12, 2.5f, 12, 5f, color);
                line(graphics, 12, 19f, 12, 21.5f, color);
                line(graphics, 2.5f, 12, 5f, 12, color);
                line(graphics, 19f, 12, 21.5f, 12, color);
                line(graphics, 5.2f, 5.2f, 7.0f, 7.0f, color);
                line(graphics, 17.0f, 17.0f, 18.8f, 18.8f, color);
                line(graphics, 18.8f, 5.2f, 17.0f, 7.0f, color);
                line(graphics, 7.0f, 17.0f, 5.2f, 18.8f, color);
            }
            case THEME_DARK -> {
                ellipse(graphics, 12, 12, 8, 8, color);
                for (int row = 4; row < 20; row++) {
                    float r = (float) Math.sqrt(Math.max(0.0, 64.0 - Math.pow(row + 0.5 - 12.0, 2.0)));
                    rect(graphics, 12f - r, row, r, 1.1f, color);
                }
            }
            case ACCESSIBILITY -> {
                ellipse(graphics, 12, 4.5f, 2, 2, color);
                line(graphics, 4, 9.5f, 20, 9.5f, color);
                path(graphics, color, 12, 7.5f, 12, 14, 7.5f, 21);
                path(graphics, color, 12, 14, 16.5f, 21);
            }
            case CHECK -> path(graphics, color, 4, 12, 10, 18, 20, 5);
            case CLOSE -> {
                line(graphics, 5, 5, 19, 19, color);
                line(graphics, 19, 5, 5, 19, color);
            }
            case INFO -> {
                ellipse(graphics, 12, 12, 8.5f, 8.5f, color);
                rect(graphics, 11.2f, 7.2f, 1.6f, 1.6f, color);
                line(graphics, 12, 11, 12, 16.5f, color);
            }
        }
        graphics.pose().popMatrix();
    }

    private static void path(GuiGraphicsExtractor g, int color, float... pts) {
        for (int i = 2; i < pts.length; i += 2) {
            line(g, pts[i - 2], pts[i - 1], pts[i], pts[i + 1], color);
        }
    }

    private static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        path(g, color, x, y, x + w, y, x + w, y + h, x, y + h, x, y);
    }

    private static void ellipse(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int color) {
        int segs = 28;
        for (int i = 0; i < segs; i++) {
            double a0 = i * (Math.PI * 2.0) / segs;
            double a1 = (i + 1) * (Math.PI * 2.0) / segs;
            line(g, cx + rx * (float) Math.cos(a0), cy + ry * (float) Math.sin(a0),
                cx + rx * (float) Math.cos(a1), cy + ry * (float) Math.sin(a1), color);
        }
    }

    private static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.01f) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x0, y0);
        g.pose().rotate((float) Math.atan2(dy, dx));
        rect(g, -0.55f, -0.75f, len + 1.1f, 1.5f, color);
        g.pose().popMatrix();
    }

    private static void rect(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w, h);
        g.fill(0, 0, 1, 1, color);
        g.pose().popMatrix();
    }
}
