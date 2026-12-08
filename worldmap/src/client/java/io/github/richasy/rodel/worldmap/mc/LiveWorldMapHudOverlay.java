package io.github.richasy.rodel.worldmap.mc;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

import java.util.Locale;

/**
 * In-game HUD adapter rendering the live 3D miniature world medallion in the top-right corner
 * paired with a {@link RodelHudHost}-backed localized-blur coordinate &amp; biome micro-plate.
 */
public final class LiveWorldMapHudOverlay {
    private static final float MEDALLION_LOGICAL_SIZE = 152f;
    // In the 152x152 offscreen target (pitch 35 deg, FOV 26.5 deg), raised forest canopies can reach
    // local Y~28 while the plinth bottom ink outline ends at local Y=139. Placing the quad at -20
    // keeps tall hilltop trees cleanly inside the top margin and leaves a 7 logical px gap above
    // the coordinate plate at Y=126.
    private static final float MEDALLION_TOP_LOGICAL = -20f;
    private static final float CAPTION_TOP_LOGICAL = 126f;
    private static final float CAPTION_LOGICAL_HEIGHT = 30f;
    private static final float MARGIN_LOGICAL = 14f;

    private static final long START_NANOS = System.nanoTime();
    private static final RodelHudHost HUD_HOST = new RodelHudHost("worldmap_minimap_hud");

    private static boolean mounted;
    private static Label coordLabel;
    private static Label subLabel;
    private static String lastCoordLine = "";
    private static String lastSubLine = "";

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
        float totalLogical = CAPTION_TOP_LOGICAL + CAPTION_LOGICAL_HEIGHT + 12f;
        return Math.round(totalLogical * RodelScreenHost.DESIGN_SCALE);
    }

    private static void ensureMounted() {
        if (mounted) {
            return;
        }
        coordLabel = Ui.label("")
            .id("worldmap-hud-coords")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(10.5f)
            .align(DrawCommand.TextAlign.CENTER)
            .color(UiTheme::ink)
            .widthPercent(1f);

        subLabel = Ui.label("")
            .id("worldmap-hud-sub")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(9.5f)
            .align(DrawCommand.TextAlign.CENTER)
            .color(UiTheme::muted)
            .widthPercent(1f);

        SurfacePanel microPlate = Ui.panel()
            .id("worldmap-hud-plate")
            .localBlur(true)
            .elevatedShadow(false)
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTICAL_CHART, SurfaceOrnamentPayload.ROLE_SUPPORT)
            .ornamentColors(t -> t.containers().cartographyTeal(), t -> t.containers().brassGold())
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .absolute()
            .right(MARGIN_LOGICAL + 4f)
            .top(CAPTION_TOP_LOGICAL)
            .width(MEDALLION_LOGICAL_SIZE - 8f)
            .height(CAPTION_LOGICAL_HEIGHT)
            .padding(6f, 2f, 6f, 2f)
            .gap(1f)
            .children(coordLabel, subLabel);

        Box root = Ui.box()
            .id("worldmap-hud-root")
            .fillSize()
            .children(microPlate);

        HUD_HOST.setRoot(root);
        mounted = true;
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

        ensureMounted();
        WorldMapService service = WorldMapService.get();
        UiTheme theme = RodelUiExtensions.resolveActiveTheme(mc);
        boolean highContrast = theme.isHighContrast();
        boolean lightTheme = theme.isLight();

        float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
        double px = player.getPosition(partial).x;
        double py = player.getPosition(partial).y;
        double pz = player.getPosition(partial).z;
        float yaw = player.getViewYRot(partial);
        float timeSec = (System.nanoTime() - START_NANOS) * 1e-9f;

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

        String coordLine = String.format(Locale.ROOT, "%d, %d, %d", player.getBlockX(), player.getBlockY(), player.getBlockZ());
        String subLine = service.biomeName().isBlank() ? service.dimensionName() : service.biomeName();
        if (!coordLine.equals(lastCoordLine) || !subLine.equals(lastSubLine)) {
            lastCoordLine = coordLine;
            lastSubLine = subLine;
            coordLabel.text(coordLine);
            subLabel.text(subLine);
            HUD_HOST.markVisualDirty();
        }

        // Layer 1 + cached Layer 2A micro-plate via RodelHudHost (real-time localized blur + 60Hz cache).
        PublishedHudFrame frame = HUD_HOST.prepareAndEmitBackdropBlur(mc, graphics);

        // Live 16-tap RGSS sculpted 3D miniature figurine medallion.
        float scale = RodelScreenHost.DESIGN_SCALE;
        float logicalW = mc.getWindow().getGuiScaledWidth() / scale;
        float x = logicalW - MEDALLION_LOGICAL_SIZE - MARGIN_LOGICAL;
        float y = MEDALLION_TOP_LOGICAL;
        Rect dioramaRect = new Rect(x, y, MEDALLION_LOGICAL_SIZE, MEDALLION_LOGICAL_SIZE);
        if (view != null && !view.isClosed()) {
            graphics.pose().pushMatrix();
            graphics.pose().scale(scale);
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
            graphics.pose().popMatrix();
        }

        // Composite cached coordinate micro-plate cleanly above the medallion lower lip.
        if (frame != null && frame.hasForeground()) {
            graphics.nextStratum();
            HUD_HOST.emitForeground(graphics, frame, 1.0f);
        }
    }

    public static void onDisconnect() {
        lastCoordLine = "";
        lastSubLine = "";
        HUD_HOST.resetClock();
    }

    public static void close() {
        HUD_HOST.close();
        mounted = false;
        lastCoordLine = "";
        lastSubLine = "";
    }
}
