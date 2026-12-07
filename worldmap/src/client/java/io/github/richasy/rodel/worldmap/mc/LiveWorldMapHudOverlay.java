package io.github.richasy.rodel.worldmap.mc;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RenderPearlCanvas;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

import java.util.Locale;

/**
 * Self-contained POC in-game HUD adapter rendering the live 3D miniature world medallion in the
 * top-right corner of the viewport.
 *
 * <p>Intentionally isolated behind a single {@link #extract(GuiGraphicsExtractor, DeltaTracker)}
 * entrypoint so it migrates cleanly into the shared {@code OffscreenUiLayer} / {@code AnchorSlot}
 * HUD foundation once that branch merges into {@code main}.
 */
public final class LiveWorldMapHudOverlay {
    private static final float MEDALLION_LOGICAL_SIZE = 152f;
    private static final float CAPTION_LOGICAL_HEIGHT = 28f;
    private static final float MARGIN_LOGICAL = 14f;

    private static long startNanos = System.nanoTime();

    private LiveWorldMapHudOverlay() {}

    public static boolean isVisibleNow(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            return false;
        }
        if (mc.gui.hud.isHidden() || mc.gui.screen() != null) {
            return false;
        }
        return WorldMapService.get().isMinimapHudEnabled();
    }

    /**
     * Vertical pixel offset reserved for top-right vanilla status effect icons so they stack below
     * the live 3D miniature medallion without overlapping.
     */
    public static int reservedTopRightGuiHeight(Minecraft mc) {
        if (!isVisibleNow(mc)) {
            return 0;
        }
        float totalLogical = MARGIN_LOGICAL + MEDALLION_LOGICAL_SIZE + CAPTION_LOGICAL_HEIGHT + 12f;
        return Math.round(totalLogical * RodelScreenHost.DESIGN_SCALE);
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!isVisibleNow(mc)) {
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }

        WorldMapService service = WorldMapService.get();
        boolean highContrast = RodelScreenHost.isHighContrast(mc);
        boolean lightTheme = !highContrast && RodelUiConfig.get().preferredThemeMode() == ThemeMode.LIGHT;
        UiTheme theme = highContrast
            ? RodelThemes.HIGH_CONTRAST
            : (lightTheme ? RodelThemes.LIGHT : RodelThemes.DARK);

        float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
        double px = player.getPosition(partial).x;
        double py = player.getPosition(partial).y;
        double pz = player.getPosition(partial).z;
        float yaw = player.getViewYRot(partial);
        float timeSec = (System.nanoTime() - startNanos) * 1e-9f;

        boolean autoCutaway = service.isUndergroundDetected();
        int sliceY = (int) Math.floor(py) + 5;
        if (autoCutaway) {
            service.updateCutawayWindow(mc, ((int) Math.floor(px)) >> 4, ((int) Math.floor(pz)) >> 4, sliceY, 2, 4);
        }

        GpuTextureView view = WorldMapRenderer.get().requestMinimapFrame(
            px, py, pz, yaw,
            timeSec, lightTheme, highContrast,
            service.dimensionKind(),
            autoCutaway,
            sliceY
        );

        float scale = RodelScreenHost.DESIGN_SCALE;
        float logicalW = mc.getWindow().getGuiScaledWidth() / scale;
        float x = logicalW - MEDALLION_LOGICAL_SIZE - MARGIN_LOGICAL;
        float y = MARGIN_LOGICAL;

        RenderPearlCanvas canvas = new RenderPearlCanvas(graphics, mc.font, scale);
        canvas.begin();
        try {
            // 1. Live 16-tap RGSS sculpted 3D miniature figurine medallion
            Rect dioramaRect = new Rect(x, y, MEDALLION_LOGICAL_SIZE, MEDALLION_LOGICAL_SIZE);
            if (view != null && !view.isClosed()) {
                WorldMapMedallionBlitState blit = WorldMapMedallionBlitState.create(
                    graphics.pose(),
                    dioramaRect,
                    0xFFFFFFFF,
                    view,
                    graphics.scissorStack.peek()
                );
                if (blit != null) {
                    graphics.guiRenderState.addGuiElement(blit);
                }
            }

            // 2. Sharp-90-degree translucent coordinate & biome micro-plate anchored beneath medallion
            Rect plate = new Rect(x + 4f, y + MEDALLION_LOGICAL_SIZE - 4f, MEDALLION_LOGICAL_SIZE - 8f, CAPTION_LOGICAL_HEIGHT);
            int bg = highContrast
                ? theme.surface()
                : ColorUtil.withAlpha(theme.surface(), lightTheme ? 0.84f : 0.72f);
            int border = highContrast
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), lightTheme ? 0.65f : 0.52f);
            canvas.surface(plate, 0f, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            String coordLine = String.format(Locale.ROOT, "%d, %d, %d", player.getBlockX(), player.getBlockY(), player.getBlockZ());
            String subLine = service.biomeName().isBlank() ? service.dimensionName() : service.biomeName();
            canvas.text(
                coordLine,
                plate.x() + 6f,
                plate.y() + 3f,
                plate.width() - 12f,
                FontRole.UI_SEMIBOLD,
                10.5f,
                theme.ink(),
                DrawCommand.TextAlign.CENTER,
                true
            );
            canvas.text(
                subLine,
                plate.x() + 6f,
                plate.y() + 15f,
                plate.width() - 12f,
                FontRole.UI_REGULAR,
                9.5f,
                theme.muted(),
                DrawCommand.TextAlign.CENTER,
                true
            );
        } finally {
            canvas.end();
        }
    }
}
