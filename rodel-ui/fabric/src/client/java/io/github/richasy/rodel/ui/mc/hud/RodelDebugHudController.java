package io.github.richasy.rodel.ui.mc.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.DebugPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.screens.hud.DebugHudState;
import io.github.richasy.rodel.ui.screens.hud.DebugHudView;
import io.github.richasy.rodel.ui.screens.hud.HudView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugCustomRenderer;
import net.minecraft.client.gui.components.debug.DebugFact;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.util.debugchart.LocalSampleLogger;
import net.minecraft.util.debugchart.TpsDebugDimensions;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.util.profiling.ResultField;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Live Minecraft 26.3 gameplay controller for the redesigned F3 Debug Screen Overlay, supporting
 * 100% of MC 26.3's modular {@link DebugScreenEntries} (plus third-party modded entries), dual
 * Full F3 / MiniHUD {@code ALWAYS_ON} modes, all 5 bottom performance charts, the {@code F3+4}
 * live Lightmap viewer, and dynamic collision avoidance with Chat, Subtitles, and Hotbar.
 */
public final class RodelDebugHudController {
    private static final int MAX_TARGET_TAGS = 6;
    private static final int MAX_HISTOGRAM_BARS = 120;
    private static final Pattern NUMBER_PATTERN = Pattern.compile("-?\\d+(?:\\.\\d+)?");
    private static final Pattern PERCENT_PATTERN = Pattern.compile("(\\d{1,3})%");
    private static final Pattern XYZ_PATTERN = Pattern.compile(
        "XYZ:\\s*(-?\\d+(?:\\.\\d+)?)\\s*/\\s*(-?\\d+(?:\\.\\d+)?)\\s*/\\s*(-?\\d+(?:\\.\\d+)?)"
    );
    private static final Pattern LIGHT_BLOCK_PATTERN = Pattern.compile("(\\d+)\\s*block", Pattern.CASE_INSENSITIVE);

    private static final RodelDebugHudController INSTANCE = new RodelDebugHudController();

    private final RodelHudHost debugHost = new RodelHudHost("hud_debug_f3");
    private final DebugHudView debugView = new DebugHudView();
    private boolean mounted;
    private DebugHudState lastState = DebugHudState.EMPTY;

    // Optional deterministic E2E test state override (always null in normal gameplay).
    private @Nullable DebugHudState testStateOverride;

    private RodelDebugHudController() {}

    public static RodelDebugHudController get() {
        return INSTANCE;
    }

    public boolean isEnabled() {
        return RodelUiConfig.get().ingameHudEnabled();
    }

    public void setTestStateOverride(@Nullable DebugHudState override) {
        this.testStateOverride = override;
    }

    public void clearTestOverrides() {
        this.testStateOverride = null;
    }

    public DebugHudView view() {
        return debugView;
    }

    /**
     * Intercepts {@link DebugScreenOverlay#extractRenderState}.
     */
    public boolean renderDebugOverlay(DebugScreenOverlay overlay, GuiGraphicsExtractor graphics) {
        if (!isEnabled()) {
            clearDynamicClearances();
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !mc.isGameLoadFinished() || mc.gui == null || mc.gui.hud == null) {
            clearDynamicClearances();
            return true;
        }
        BetterF3Compat.flushPendingClose(mc);
        Screen activeScreen = mc.gui.screen();
        if (activeScreen instanceof DebugOptionsScreen
            || (activeScreen != null && !(activeScreen instanceof ChatScreen))
        ) {
            clearDynamicClearances();
            return true;
        }
        if (mc.gui.hud.isHidden() && mc.gui.screen() == null) {
            clearDynamicClearances();
            return true;
        }

        DebugHudState nextState;
        DebugHudState override = this.testStateOverride;
        if (override != null) {
            nextState = override;
        } else {
            Collection<ResourceKey<DebugScreenEntry>> enabled = mc.debugEntries.getCurrentlyEnabled();
            if (enabled.isEmpty()
                && !overlay.showFpsCharts()
                && !overlay.showNetworkCharts()
                && !overlay.showProfilerChart()
                && !overlay.showLightmapTexture()
            ) {
                lastState = DebugHudState.EMPTY;
                clearDynamicClearances();
                return true;
            }
            nextState = captureLiveState(mc, overlay, enabled);
        }

        if (!nextState.hasVisibleContent()) {
            lastState = DebugHudState.EMPTY;
            clearDynamicClearances();
            return true;
        }

        if (!mounted) {
            debugHost.setRoot(debugView.root());
            mounted = true;
        }
        boolean structural = debugView.update(nextState);
        if (structural) {
            debugHost.markStructuralDirty();
        } else if (!nextState.equals(lastState)) {
            debugHost.markVisualDirty();
        }
        lastState = nextState;

        // Keep unfocused Chat and bottom-right Subtitles clear of active F3 bottom charts.
        RodelChatHudController.get().setExtraBottomLeftClearanceLogical(
            debugView.estimatedBottomLeftChartHeightLogical()
        );
        RodelHudBatch1Controller.get().setExtraBottomRightClearanceLogical(
            debugView.estimatedBottomRightChartHeightLogical()
        );
        if (nextState.fullOverlay() && activeScreen == null) {
            JadeHudCompat.reportTopCenterReservation(Math.round(44f * RodelHudHost.DESIGN_SCALE));
        }

        graphics.nextStratum();
        PublishedHudFrame frame = debugHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            debugHost.emitForeground(graphics, frame, 1.0f);
            renderAnchoredDebugVisuals(mc, graphics, frame, nextState);
        }

        // Preserve MC 26.3 server chunk status map when enabled in singleplayer.
        if (mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.VISUALIZE_CHUNKS_ON_SERVER)) {
            IntegratedServer server = mc.getSingleplayerServer();
            if (server != null && mc.player != null) {
                var statusView = server.createChunkLoadStatusView(
                    16 + ChunkLevel.RADIUS_AROUND_FULL_CHUNK
                );
                statusView.moveTo(mc.player.level().dimension(), mc.player.chunkPosition());
                graphics.nextStratum();
                LevelLoadingScreen.extractChunksForRendering(
                    graphics,
                    graphics.guiWidth() / 2,
                    graphics.guiHeight() / 2,
                    4,
                    1,
                    statusView,
                    true
                );
            }
        }
        return true;
    }

    public void onDisconnect() {
        clearTestOverrides();
        clearDynamicClearances();
        lastState = DebugHudState.EMPTY;
        debugView.update(DebugHudState.EMPTY);
    }

    private static void clearDynamicClearances() {
        RodelChatHudController.get().setExtraBottomLeftClearanceLogical(0f);
        RodelHudBatch1Controller.get().setExtraBottomRightClearanceLogical(0f);
    }

    private void renderAnchoredDebugVisuals(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        PublishedHudFrame frame,
        DebugHudState state
    ) {
        UiTheme theme = debugHost.uiRoot().theme();
        DebugPalette palette = theme != null ? theme.debug() : null;

        // 1. Live F3+4 Lightmap GpuTextureView blit with NEAREST sampling + V-flipped UVs.
        if (state.lightmapCard() != null && mc.gameRenderer != null) {
            Rect lmAnchor = frame.anchor(DebugHudView.ANCHOR_LIGHTMAP);
            GpuTextureView lmView = mc.gameRenderer.levelLightmap();
            if (lmAnchor != null && !lmAnchor.isEmpty() && lmView != null) {
                graphics.nextStratum();
                int x0 = Math.round(lmAnchor.x());
                int y0 = Math.round(lmAnchor.y());
                int x1 = Math.round(lmAnchor.right());
                int y1 = Math.round(lmAnchor.bottom());
                graphics.blit(
                    lmView,
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST),
                    x0,
                    y0,
                    x1,
                    y1,
                    0f,
                    1f,
                    1f,
                    0f
                );
                // Draw crisp 1px live (blockLight, skyLight) texel reticle directly over the lightmap.
                int reticleColor = palette != null ? palette.lightmapReticle() : 0xFFF4DE9B;
                int bl = Math.clamp(state.lightmapCard().blockLight(), 0, 15);
                int sl = Math.clamp(state.lightmapCard().skyLight(), 0, 15);
                float cellW = Math.max(1f, (x1 - x0) / 16f);
                float cellH = Math.max(1f, (y1 - y0) / 16f);
                int rx0 = Math.round(x0 + bl * cellW);
                int ry0 = Math.round(y1 - (sl + 1) * cellH);
                int rx1 = Math.max(rx0 + 2, Math.round(rx0 + cellW));
                int ry1 = Math.max(ry0 + 2, Math.round(ry0 + cellH));
                graphics.nextStratum();
                graphics.fill(rx0, ry0, rx1, ry0 + 1, reticleColor);
                graphics.fill(rx0, ry1 - 1, rx1, ry1, reticleColor);
                graphics.fill(rx0, ry0, rx0 + 1, ry1, reticleColor);
                graphics.fill(rx1 - 1, ry0, rx1, ry1, reticleColor);
            }
        }

        // 2. Modern 2D flat architectural Donut Ring for F3+1 ProfilerPieChart.
        DebugHudState.ProfilerPieData pie = state.profilerPie();
        if (pie != null && palette != null) {
            Rect donutAnchor = frame.anchor(DebugHudView.ANCHOR_PROFILER_DONUT);
            if (donutAnchor != null && !donutAnchor.isEmpty()) {
                List<DebugDonutRenderState.SliceArc> arcs = new ArrayList<>(pie.slices().size());
                for (int i = 0; i < pie.slices().size(); i++) {
                    DebugHudState.PieSlice s = pie.slices().get(i);
                    arcs.add(new DebugDonutRenderState.SliceArc(
                        Math.max(0f, s.percent() / 100f),
                        palette.pieColor(i)
                    ));
                }
                int trackColor = theme != null ? theme.hud().barTrack() : 0x800B131A;
                DebugDonutRenderState donutState = DebugDonutRenderState.create(
                    graphics.pose(),
                    donutAnchor,
                    arcs,
                    trackColor,
                    graphics.scissorStack.peek()
                );
                if (donutState != null) {
                    graphics.nextStratum();
                    graphics.guiRenderState.addGuiElement(donutState);
                }
            }
        }
    }

    private DebugHudState captureLiveState(
        Minecraft mc,
        DebugScreenOverlay overlay,
        Collection<ResourceKey<DebugScreenEntry>> enabledIds
    ) {
        // Refresh cached chunk references exactly like vanilla DebugScreenOverlay.
        Entity camera = mc.getCameraEntity();
        if (camera != null) {
            ChunkPos chunkPos = camera.chunkPosition();
            if (!chunkPos.equals(overlay.lastPos)) {
                overlay.lastPos = chunkPos;
                overlay.clearChunkCache();
            }
        }
        Level level = overlay.getLevel();
        LevelChunk clientChunk = overlay.getClientChunk();
        LevelChunk serverChunk = overlay.getServerChunk();
        boolean reducedInfo = mc.showOnlyReducedInfo();
        boolean fullOverlay = mc.debugEntries.isOverlayVisible();

        Map<ResourceKey<DebugScreenEntry>, List<String>> capturedByEntry = new LinkedHashMap<>();
        List<String> compactLines = new ArrayList<>();

        for (ResourceKey<DebugScreenEntry> id : enabledIds) {
            DebugScreenEntry entry = BuiltInClientRegistries.DEBUG_SCREEN_ENTRY.getValue(id);
            if (entry == null || !entry.isAllowed(reducedInfo)) {
                continue;
            }
            List<String> bucket = new ArrayList<>();
            DebugScreenDisplayer taggingDisplayer = new DebugScreenDisplayer() {
                @Override
                public void addPriorityLine(String line) {
                    if (line != null && !line.isBlank()) {
                        bucket.add(line);
                    }
                }

                @Override
                public void addToGroup(DebugGroup group, Collection<String> lines) {
                    if (lines != null) {
                        for (String l : lines) {
                            if (l != null && !l.isBlank()) {
                                bucket.add(l);
                            }
                        }
                    }
                }

                @Override
                public void addToGroup(DebugGroup group, String line) {
                    if (line != null && !line.isBlank()) {
                        bucket.add(line);
                    }
                }

                @Override
                public void addFactToGroup(DebugGroup group, String label, Consumer<DebugFact> factBuilder) {
                    if (factBuilder == null) {
                        return;
                    }
                    DebugFact fact = new DebugFact();
                    factBuilder.accept(fact);
                    String value = fact.result().getString();
                    if (value != null && !value.isBlank()) {
                        bucket.add(label != null && !label.isBlank() ? (label + ": " + value) : value);
                    }
                }

                @Override
                public void addToGroup(DebugGroup group, DebugCustomRenderer renderer) {
                    // Custom canvas debug renderers are rendered by vanilla overlay when applicable.
                }
            };
            entry.display(taggingDisplayer, level, clientChunk, serverChunk);
            if (!bucket.isEmpty()) {
                capturedByEntry.put(id, bucket);
                if (!fullOverlay) {
                    for (String line : bucket) {
                        if (compactLines.size() < 10) {
                            compactLines.add(line);
                        }
                    }
                }
            }
        }

        List<DebugHudState.DebugCard> leftCards = new ArrayList<>();
        List<DebugHudState.DebugCard> rightCards = new ArrayList<>();
        List<DebugHudState.HotkeyChip> hotkeys = List.of();
        if (fullOverlay) {
            buildGroupedCards(capturedByEntry, leftCards, rightCards);
            hotkeys = buildHotkeyChips(mc, overlay);
        }

        DebugHudState.HistogramChartData bottomLeftChart = null;
        DebugHudState.HistogramChartData bottomRightChart = null;
        DebugHudState.LightmapCardData lightmapCard = null;
        DebugHudState.ProfilerPieData profilerPie = null;

        if (overlay.showFpsCharts()) {
            bottomLeftChart = buildFpsChart(overlay.frameTimeLogger);
            float targetMspt = overlay.tpsChart != null && overlay.tpsChart.msptSupplier != null
                ? overlay.tpsChart.msptSupplier.get()
                : 50f;
            bottomRightChart = buildTpsChart(overlay.tickTimeLogger, targetMspt);
        } else if (overlay.showNetworkCharts()) {
            bottomLeftChart = buildBandwidthChart(overlay.bandwidthLogger);
            bottomRightChart = buildPingChart(overlay.pingLogger);
        }
        if (overlay.showLightmapTexture()) {
            int blockLight = 0;
            int skyLight = 15;
            if (mc.level != null && camera != null) {
                BlockPos pos = camera.blockPosition();
                blockLight = mc.level.getBrightness(LightLayer.BLOCK, pos);
                skyLight = mc.level.getBrightness(LightLayer.SKY, pos);
            }
            lightmapCard = new DebugHudState.LightmapCardData(blockLight, skyLight);
        }

        if (overlay.showProfilerChart()) {
            profilerPie = buildProfilerPie(overlay);
        }

        boolean telemetryVisible = RodelUiConfig.get().hudTelemetryEnabled() && !fullOverlay;
        float compactTop = telemetryVisible ? 78f : 18f;
        float hotbarReserved = HudView.CORE_WIDTH + 144f;

        return new DebugHudState(
            true,
            fullOverlay,
            compactTop,
            leftCards,
            rightCards,
            compactLines,
            hotkeys,
            bottomLeftChart,
            bottomRightChart,
            lightmapCard,
            profilerPie,
            hotbarReserved
        );
    }

    private static void buildGroupedCards(
        Map<ResourceKey<DebugScreenEntry>, List<String>> captured,
        List<DebugHudState.DebugCard> leftOut,
        List<DebugHudState.DebugCard> rightOut
    ) {
        Map<DebugHudState.GroupId, List<DebugHudState.MetricRow>> rowsByGroup =
            new EnumMap<>(DebugHudState.GroupId.class);
        for (DebugHudState.GroupId g : DebugHudState.GroupId.values()) {
            rowsByGroup.put(g, new ArrayList<>());
        }
        List<DebugHudState.AxisCoord> axisStrip = new ArrayList<>(3);
        int targetTagCount = 0;
        int targetOverflowTags = 0;

        for (Map.Entry<ResourceKey<DebugScreenEntry>, List<String>> entry : captured.entrySet()) {
            ResourceKey<DebugScreenEntry> id = entry.getKey();
            DebugHudState.GroupId group = classifyEntry(id);
            List<DebugHudState.MetricRow> targetRows = rowsByGroup.get(group);
            boolean isTagEntry = DebugScreenEntries.LOOKING_AT_BLOCK_TAGS.equals(id)
                || DebugScreenEntries.LOOKING_AT_FLUID_TAGS.equals(id)
                || DebugScreenEntries.LOOKING_AT_ENTITY_TAGS.equals(id);

            for (String raw : entry.getValue()) {
                if (DebugScreenEntries.PLAYER_POSITION.equals(id) && axisStrip.isEmpty()) {
                    Matcher m = XYZ_PATTERN.matcher(raw);
                    if (m.find()) {
                        axisStrip.add(new DebugHudState.AxisCoord(DebugHudState.AxisTag.X, "X", trimDecimal(m.group(1))));
                        axisStrip.add(new DebugHudState.AxisCoord(DebugHudState.AxisTag.Y, "Y", trimDecimal(m.group(2))));
                        axisStrip.add(new DebugHudState.AxisCoord(DebugHudState.AxisTag.Z, "Z", trimDecimal(m.group(3))));
                        continue;
                    }
                }
                if (isTagEntry) {
                    if (targetTagCount >= MAX_TARGET_TAGS) {
                        targetOverflowTags++;
                        continue;
                    }
                    targetTagCount++;
                }
                targetRows.add(parseMetricRow(id, raw));
            }
        }

        addCardIfNonEmpty(leftOut, DebugHudState.GroupId.RUNTIME, "RUNTIME", IconId.FLASH, List.of(), rowsByGroup.get(DebugHudState.GroupId.RUNTIME), 0);
        addCardIfNonEmpty(leftOut, DebugHudState.GroupId.SPATIAL, "SPATIAL", IconId.COMPASS, axisStrip, rowsByGroup.get(DebugHudState.GroupId.SPATIAL), 0);
        addCardIfNonEmpty(leftOut, DebugHudState.GroupId.WORLD, "WORLD", IconId.THEME_LIGHT, List.of(), rowsByGroup.get(DebugHudState.GroupId.WORLD), 0);
        addCardIfNonEmpty(leftOut, DebugHudState.GroupId.WORLD_ENGINE, "WORLD ENGINE", IconId.GRID, List.of(), rowsByGroup.get(DebugHudState.GroupId.WORLD_ENGINE), 0);

        // Append active RenderPearl backend identity into SYSTEM card when SYSTEM is active.
        List<DebugHudState.MetricRow> sysRows = rowsByGroup.get(DebugHudState.GroupId.SYSTEM);
        if (!sysRows.isEmpty()) {
            sysRows.add(new DebugHudState.MetricRow(
                "RenderPearl",
                RodelPipelines.backendName(),
                DebugHudState.ValueTone.PRIMARY,
                null,
                false,
                -1f
            ));
        }
        addCardIfNonEmpty(rightOut, DebugHudState.GroupId.SYSTEM, "SYSTEM", IconId.DISPLAY, List.of(), sysRows, 0);
        addCardIfNonEmpty(rightOut, DebugHudState.GroupId.TARGET, "TARGET", IconId.TARGET, List.of(), rowsByGroup.get(DebugHudState.GroupId.TARGET), targetOverflowTags);
        addCardIfNonEmpty(rightOut, DebugHudState.GroupId.EXTENSIONS, "EXTENSIONS", IconId.PLUG, List.of(), rowsByGroup.get(DebugHudState.GroupId.EXTENSIONS), 0);
    }

    private static void addCardIfNonEmpty(
        List<DebugHudState.DebugCard> out,
        DebugHudState.GroupId group,
        String title,
        IconId icon,
        List<DebugHudState.AxisCoord> axisStrip,
        List<DebugHudState.MetricRow> rows,
        int overflowTags
    ) {
        if (axisStrip.isEmpty() && rows.isEmpty()) {
            return;
        }
        out.add(new DebugHudState.DebugCard(group, title, icon, axisStrip, rows, overflowTags));
    }

    private static DebugHudState.GroupId classifyEntry(ResourceKey<DebugScreenEntry> id) {
        if (!"minecraft".equals(id.identifier().getNamespace())) {
            return DebugHudState.GroupId.EXTENSIONS;
        }
        if (DebugScreenEntries.GAME_VERSION.equals(id)
            || DebugScreenEntries.FPS.equals(id)
            || DebugScreenEntries.TPS.equals(id)
            || DebugScreenEntries.SIMPLE_PERFORMANCE_IMPACTORS.equals(id)
        ) {
            return DebugHudState.GroupId.RUNTIME;
        }
        if (DebugScreenEntries.PLAYER_POSITION.equals(id)
            || DebugScreenEntries.PLAYER_SECTION_POSITION.equals(id)
            || DebugScreenEntries.PLAYER_SPEED.equals(id)
            || DebugScreenEntries.BIOME.equals(id)
        ) {
            return DebugHudState.GroupId.SPATIAL;
        }
        if (DebugScreenEntries.LIGHT_LEVELS.equals(id)
            || DebugScreenEntries.LOCAL_DIFFICULTY.equals(id)
            || DebugScreenEntries.DAY_COUNT.equals(id)
            || DebugScreenEntries.HEIGHTMAP.equals(id)
        ) {
            return DebugHudState.GroupId.WORLD;
        }
        if (DebugScreenEntries.MEMORY.equals(id)
            || DebugScreenEntries.DETAILED_MEMORY.equals(id)
            || DebugScreenEntries.GPU_UTILIZATION.equals(id)
            || DebugScreenEntries.SYSTEM_SPECS.equals(id)
        ) {
            return DebugHudState.GroupId.SYSTEM;
        }
        if (DebugScreenEntries.LOOKING_AT_BLOCK_STATE.equals(id)
            || DebugScreenEntries.LOOKING_AT_BLOCK_TAGS.equals(id)
            || DebugScreenEntries.LOOKING_AT_FLUID_STATE.equals(id)
            || DebugScreenEntries.LOOKING_AT_FLUID_TAGS.equals(id)
            || DebugScreenEntries.LOOKING_AT_ENTITY.equals(id)
            || DebugScreenEntries.LOOKING_AT_ENTITY_TAGS.equals(id)
        ) {
            return DebugHudState.GroupId.TARGET;
        }
        return DebugHudState.GroupId.WORLD_ENGINE;
    }

    private static DebugHudState.MetricRow parseMetricRow(ResourceKey<DebugScreenEntry> id, String raw) {
        String cleaned = stripFormattingCodes(raw).trim();
        String label = "";
        String value = cleaned;
        int colon = cleaned.indexOf(':');
        if (DebugScreenEntries.GAME_VERSION.equals(id)) {
            label = "Version";
        } else if (DebugScreenEntries.FPS.equals(id)) {
            label = "FPS";
        } else if (DebugScreenEntries.TPS.equals(id)) {
            label = "Server";
        } else if (DebugScreenEntries.LOOKING_AT_BLOCK_TAGS.equals(id)
            || DebugScreenEntries.LOOKING_AT_FLUID_TAGS.equals(id)
            || DebugScreenEntries.LOOKING_AT_ENTITY_TAGS.equals(id)
        ) {
            label = "Tag";
        } else if (colon > 0 && colon < cleaned.length() - 1 && !cleaned.startsWith("#minecraft:") && !cleaned.startsWith("minecraft:")) {
            label = cleaned.substring(0, colon).trim();
            value = cleaned.substring(colon + 1).trim();
        } else if (!"minecraft".equals(id.identifier().getNamespace())) {
            label = id.identifier().getNamespace().toUpperCase(Locale.ROOT);
        }

        DebugHudState.ValueTone tone = DebugHudState.ValueTone.NORMAL;
        float progress = -1f;
        boolean lightWarnDot = false;
        String nsPrefix = null;

        // Option A restrained semantic thresholds: healthy stays architectural monochrome (NORMAL),
        // degraded lights WARNING, severe lights CRITICAL.
        if (DebugScreenEntries.FPS.equals(id)) {
            double fps = extractFirstNumber(cleaned, 60.0);
            if (fps < 30.0) {
                tone = DebugHudState.ValueTone.CRITICAL;
            } else if (fps < 60.0) {
                tone = DebugHudState.ValueTone.WARNING;
            }
        } else if (DebugScreenEntries.MEMORY.equals(id) && cleaned.startsWith("Mem")) {
            Matcher pm = PERCENT_PATTERN.matcher(cleaned);
            if (pm.find()) {
                int pct = Integer.parseInt(pm.group(1));
                progress = Math.clamp(pct / 100f, 0f, 1f);
                if (pct >= 85) {
                    tone = DebugHudState.ValueTone.CRITICAL;
                } else if (pct >= 70) {
                    tone = DebugHudState.ValueTone.WARNING;
                }
            }
        } else if (DebugScreenEntries.LIGHT_LEVELS.equals(id)) {
            Matcher lm = LIGHT_BLOCK_PATTERN.matcher(cleaned);
            if (lm.find() && Integer.parseInt(lm.group(1)) == 0) {
                lightWarnDot = true;
            }
        } else if (value.equalsIgnoreCase("true")) {
            tone = DebugHudState.ValueTone.SUCCESS;
        } else if (value.equalsIgnoreCase("false")) {
            tone = DebugHudState.ValueTone.MUTED;
        }

        if (value.startsWith("minecraft:")) {
            nsPrefix = "minecraft:";
            value = value.substring("minecraft:".length());
        } else if (value.startsWith("#minecraft:")) {
            nsPrefix = "#minecraft:";
            value = value.substring("#minecraft:".length());
        }

        return new DebugHudState.MetricRow(label, value, tone, nsPrefix, lightWarnDot, progress);
    }

    private static List<DebugHudState.HotkeyChip> buildHotkeyChips(Minecraft mc, DebugScreenOverlay overlay) {
        return List.of(
            new DebugHudState.HotkeyChip("F3+1", "Profiler", IconId.STATS, overlay.showProfilerChart()),
            new DebugHudState.HotkeyChip("F3+2", "FPS/TPS", IconId.FLASH, overlay.showFpsCharts()),
            new DebugHudState.HotkeyChip("F3+3", "Net", IconId.WIFI, overlay.showNetworkCharts()),
            new DebugHudState.HotkeyChip("F3+4", "Lightmap", IconId.THEME_LIGHT, overlay.showLightmapTexture()),
            new DebugHudState.HotkeyChip("F3+F6", "Options", IconId.SLIDERS, false)
        );
    }

    private static DebugHudState.HistogramChartData buildFpsChart(LocalSampleLogger logger) {
        int count = Math.min(MAX_HISTOGRAM_BARS, logger.size());
        List<DebugHudState.ChartSample> samples = new ArrayList<>(count);
        double minMs = Double.MAX_VALUE;
        double maxMs = 0.0;
        double sumMs = 0.0;
        double topMs = 33.33; // 30 FPS ceiling
        int startIdx = Math.max(0, logger.size() - count);
        for (int i = startIdx; i < logger.size(); i++) {
            double ms = logger.get(i) / 1_000_000.0;
            minMs = Math.min(minMs, ms);
            maxMs = Math.max(maxMs, ms);
            sumMs += ms;
            float ratio = (float) Math.clamp(ms / topMs, 0.03, 1.0);
            DebugHudState.ValueTone tone = ms > 33.3
                ? DebugHudState.ValueTone.CRITICAL
                : (ms > 16.7 ? DebugHudState.ValueTone.WARNING : DebugHudState.ValueTone.NORMAL);
            samples.add(new DebugHudState.ChartSample(ratio, tone, 0f, 0f, 0f, 0f));
        }
        double avgMs = count > 0 ? sumMs / count : 0.0;
        if (count == 0) {
            minMs = 0.0;
        }
        return new DebugHudState.HistogramChartData(
            "FPS · Frame",
            IconId.FLASH,
            String.format(Locale.ROOT, "%.1fms", minMs),
            String.format(Locale.ROOT, "%.1fms", avgMs),
            String.format(Locale.ROOT, "%.1fms", maxMs),
            samples,
            List.of(
                new DebugHudState.ReferenceLine(0.25f, "120 FPS"),
                new DebugHudState.ReferenceLine(0.50f, "60 FPS"),
                new DebugHudState.ReferenceLine(1.00f, "30 FPS")
            ),
            List.of(),
            false
        );
    }

    private static DebugHudState.HistogramChartData buildTpsChart(LocalSampleLogger logger, float targetMspt) {
        double ceilingMs = Math.max(50.0, targetMspt * 1.25);
        int count = Math.min(MAX_HISTOGRAM_BARS, logger.size());
        List<DebugHudState.ChartSample> samples = new ArrayList<>(count);
        double minMs = Double.MAX_VALUE;
        double maxMs = 0.0;
        double sumMs = 0.0;
        int startIdx = Math.max(0, logger.size() - count);
        int dimFull = tpsDimensionIndex(TpsDebugDimensions.FULL_TICK);
        int dimTick = tpsDimensionIndex(TpsDebugDimensions.TICK_SERVER_METHOD);
        int dimTasks = tpsDimensionIndex(TpsDebugDimensions.SCHEDULED_TASKS);
        int dimIdle = tpsDimensionIndex(TpsDebugDimensions.IDLE);
        for (int i = startIdx; i < logger.size(); i++) {
            double fullMs = logger.get(i, dimFull) / 1_000_000.0;
            double tickMs = logger.get(i, dimTick) / 1_000_000.0;
            double tasksMs = logger.get(i, dimTasks) / 1_000_000.0;
            double idleMs = logger.get(i, dimIdle) / 1_000_000.0;
            double otherMs = Math.max(0.0, fullMs - tickMs - tasksMs - idleMs);
            double activeMs = Math.max(0.0, fullMs - idleMs);
            minMs = Math.min(minMs, activeMs);
            maxMs = Math.max(maxMs, activeMs);
            sumMs += activeMs;
            float rTick = (float) Math.clamp(tickMs / ceilingMs, 0.0, 1.0);
            float rTasks = (float) Math.clamp(tasksMs / ceilingMs, 0.0, 1.0);
            float rOther = (float) Math.clamp(otherMs / ceilingMs, 0.0, 1.0);
            float rIdle = (float) Math.clamp(idleMs / ceilingMs, 0.0, 1.0);
            DebugHudState.ValueTone tone = activeMs > targetMspt
                ? DebugHudState.ValueTone.CRITICAL
                : (activeMs > targetMspt * 0.8 ? DebugHudState.ValueTone.WARNING : DebugHudState.ValueTone.NORMAL);
            samples.add(new DebugHudState.ChartSample(
                (float) Math.clamp(activeMs / ceilingMs, 0.02, 1.0),
                tone,
                rTick,
                rTasks,
                rOther,
                rIdle
            ));
        }
        double avgMs = count > 0 ? sumMs / count : 0.0;
        if (count == 0) {
            minMs = 0.0;
        }
        return new DebugHudState.HistogramChartData(
            "TPS · Tick",
            IconId.STATS,
            String.format(Locale.ROOT, "%.1fms", minMs),
            String.format(Locale.ROOT, "%.1fms", avgMs),
            String.format(Locale.ROOT, "%.1fms", maxMs),
            samples,
            List.of(
                new DebugHudState.ReferenceLine((float) (targetMspt / ceilingMs), String.format(Locale.ROOT, "%.0fms", targetMspt)),
                new DebugHudState.ReferenceLine((float) ((targetMspt * 0.5) / ceilingMs), String.format(Locale.ROOT, "%.0fms", targetMspt * 0.5))
            ),
            List.of(
                new DebugHudState.LegendItem("TICK", 0),
                new DebugHudState.LegendItem("TASKS", 1),
                new DebugHudState.LegendItem("OTHER", 2),
                new DebugHudState.LegendItem("IDLE", 3)
            ),
            true
        );
    }

    private static DebugHudState.HistogramChartData buildBandwidthChart(LocalSampleLogger logger) {
        int count = Math.min(MAX_HISTOGRAM_BARS, logger.size());
        List<DebugHudState.ChartSample> samples = new ArrayList<>(count);
        double minB = Double.MAX_VALUE;
        double maxB = 0.0;
        double sumB = 0.0;
        int startIdx = Math.max(0, logger.size() - count);
        for (int i = startIdx; i < logger.size(); i++) {
            double bytesPerSec = Math.max(0.0, logger.get(i) * 20.0);
            minB = Math.min(minB, bytesPerSec);
            maxB = Math.max(maxB, bytesPerSec);
            sumB += bytesPerSec;
            // Log10 scale from 1 KiB/s (10^3) to 1 MiB/s (10^6)
            double logVal = bytesPerSec <= 1024.0 ? 0.0 : (Math.log10(bytesPerSec / 1024.0) / 3.0);
            float ratio = (float) Math.clamp(logVal, 0.04, 1.0);
            DebugHudState.ValueTone tone = bytesPerSec > 512_000.0
                ? DebugHudState.ValueTone.WARNING
                : DebugHudState.ValueTone.PRIMARY;
            samples.add(new DebugHudState.ChartSample(ratio, tone, 0f, 0f, 0f, 0f));
        }
        double avgB = count > 0 ? sumB / count : 0.0;
        if (count == 0) {
            minB = 0.0;
        }
        return new DebugHudState.HistogramChartData(
            "Bandwidth",
            IconId.WIFI,
            formatBandwidth(minB),
            formatBandwidth(avgB),
            formatBandwidth(maxB),
            samples,
            List.of(
                new DebugHudState.ReferenceLine(0.33f, "10 KiB/s"),
                new DebugHudState.ReferenceLine(0.67f, "100 KiB/s"),
                new DebugHudState.ReferenceLine(1.00f, "1 MiB/s")
            ),
            List.of(),
            false
        );
    }

    private static DebugHudState.HistogramChartData buildPingChart(LocalSampleLogger logger) {
        int count = Math.min(MAX_HISTOGRAM_BARS, logger.size());
        List<DebugHudState.ChartSample> samples = new ArrayList<>(count);
        long minP = Long.MAX_VALUE;
        long maxP = 0L;
        long sumP = 0L;
        int startIdx = Math.max(0, logger.size() - count);
        for (int i = startIdx; i < logger.size(); i++) {
            long ping = Math.max(0L, logger.get(i));
            minP = Math.min(minP, ping);
            maxP = Math.max(maxP, ping);
            sumP += ping;
            float ratio = Math.clamp(ping / 500f, 0.03f, 1.0f);
            DebugHudState.ValueTone tone = ping > 180L
                ? DebugHudState.ValueTone.CRITICAL
                : (ping > 80L ? DebugHudState.ValueTone.WARNING : DebugHudState.ValueTone.NORMAL);
            samples.add(new DebugHudState.ChartSample(ratio, tone, 0f, 0f, 0f, 0f));
        }
        double avgP = count > 0 ? (double) sumP / count : 0.0;
        if (count == 0) {
            minP = 0L;
        }
        return new DebugHudState.HistogramChartData(
            "Ping",
            IconId.GLOBE,
            minP + "ms",
            String.format(Locale.ROOT, "%.0fms", avgP),
            maxP + "ms",
            samples,
            List.of(
                new DebugHudState.ReferenceLine(0.10f, "50ms"),
                new DebugHudState.ReferenceLine(0.30f, "150ms"),
                new DebugHudState.ReferenceLine(0.60f, "300ms")
            ),
            List.of(),
            false
        );
    }

    private static DebugHudState.@Nullable ProfilerPieData buildProfilerPie(DebugScreenOverlay overlay) {
        if (overlay.profilerPieChart == null) {
            return null;
        }
        ProfileResults results = overlay.profilerPieChart.profilerPieChartResults;
        if (results == null) {
            return null;
        }
        String path = overlay.profilerPieChart.profilerTreePath;
        if (path == null || path.isEmpty()) {
            path = "root";
        }
        List<ResultField> rawTimes = results.getTimes(path);
        if (rawTimes == null || rawTimes.isEmpty()) {
            return null;
        }
        List<DebugHudState.PieSlice> slices = new ArrayList<>();
        int start = rawTimes.size() > 1 ? 1 : 0;
        int idx = 1;
        for (int i = start; i < rawTimes.size() && slices.size() < 8; i++) {
            ResultField f = rawTimes.get(i);
            slices.add(new DebugHudState.PieSlice(
                idx++,
                f.name,
                (float) f.percentage,
                (float) f.globalPercentage
            ));
        }
        String demangled = ProfileResults.demanglePath(path);
        int lastDot = demangled.lastIndexOf('.');
        String shortPath = lastDot >= 0 ? demangled.substring(lastDot + 1) : demangled;
        String topPct = slices.isEmpty()
            ? "0%"
            : String.format(Locale.ROOT, "%.0f%%", slices.getFirst().percent());
        return new DebugHudState.ProfilerPieData(shortPath, topPct, slices);
    }

    private static int tpsDimensionIndex(TpsDebugDimensions dim) {
        return switch (dim) {
            case FULL_TICK -> 0;
            case TICK_SERVER_METHOD -> 1;
            case SCHEDULED_TASKS -> 2;
            case IDLE -> 3;
        };
    }

    private static String formatBandwidth(double bytesPerSec) {
        if (bytesPerSec >= 1_048_576.0) {
            return String.format(Locale.ROOT, "%.1f MiB/s", bytesPerSec / 1_048_576.0);
        }
        if (bytesPerSec >= 1024.0) {
            return String.format(Locale.ROOT, "%.0f KiB/s", bytesPerSec / 1024.0);
        }
        return String.format(Locale.ROOT, "%.0f B/s", bytesPerSec);
    }

    private static double extractFirstNumber(String text, double fallback) {
        Matcher m = NUMBER_PATTERN.matcher(text);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static String trimDecimal(String raw) {
        try {
            return String.format(Locale.ROOT, "%.1f", Double.parseDouble(raw));
        } catch (NumberFormatException ignored) {
            return raw;
        }
    }

    private static String stripFormattingCodes(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u00a7' && i + 1 < raw.length()) {
                i++;
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
