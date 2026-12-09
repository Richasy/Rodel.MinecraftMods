package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.screens.common.BiomeIconCatalog;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.pause.AdvancementGraphNode;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsState;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsView;
import io.github.richasy.rodel.ui.screens.pause.StatsState;
import io.github.richasy.rodel.ui.screens.pause.StatsView;
import io.github.richasy.rodel.ui.screens.settings.CreditsAndAttributionState;
import io.github.richasy.rodel.ui.screens.settings.CreditsAndAttributionView;
import io.github.richasy.rodel.ui.screens.settings.OnlineOptionsState;
import io.github.richasy.rodel.ui.screens.settings.OnlineOptionsView;
import io.github.richasy.rodel.ui.screens.settings.TelemetryInfoState;
import io.github.richasy.rodel.ui.screens.settings.TelemetryInfoView;
import io.github.richasy.rodel.ui.screens.worlds.CreateBuffetWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateBuffetWorldView;
import io.github.richasy.rodel.ui.screens.worlds.CreateFlatWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateFlatWorldView;
import io.github.richasy.rodel.ui.screens.worlds.PresetFlatWorldState;
import io.github.richasy.rodel.ui.screens.worlds.PresetFlatWorldView;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-Java behavioral and layout verification for all 8 Batch 2 Living Game UI screens.
 */
class Batch2ScreensTest {

    private static void clickCenter(UiRoot ui, UiNode<?> node) {
        assertNotNull(node, "Target node must not be null");
        Rect b = node.transformedBounds();
        float cx = b.x() + b.width() * 0.5f;
        float cy = b.y() + b.height() * 0.5f;
        ui.pointerMoved(cx, cy);
        ui.pointerDown(cx, cy, 0);
        ui.pointerUp(cx, cy, 0);
    }

    @Test
    void creditsAndAttributionFiresAllActionsAcrossThemes() {
        AtomicInteger credits = new AtomicInteger();
        AtomicInteger attribution = new AtomicInteger();
        AtomicInteger licenses = new AtomicInteger();
        AtomicInteger closes = new AtomicInteger();

        CreditsAndAttributionState state = new CreditsAndAttributionState(
            CreditsAndAttributionState.Strings.englishDefaults(),
            credits::incrementAndGet,
            attribution::incrementAndGet,
            licenses::incrementAndGet,
            closes::incrementAndGet
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = CreditsAndAttributionView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            CreditsAndAttributionView.playEntrance(root, ui.motion(), true, true);
            ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertNotNull(ui.findById("credits-group"));
        }

        Box root = CreditsAndAttributionView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        clickCenter(ui, ui.findById("credits-btn-credits"));
        clickCenter(ui, ui.findById("credits-btn-attribution"));
        clickCenter(ui, ui.findById("credits-btn-licenses"));
        assertNull(ui.findById("credits-action-bar"), "Credits info screen must not render a redundant bottom action bar");
        assertNull(ui.findById("credits-done"), "Credits info screen must rely on top-left Back instead of redundant Done");
        clickCenter(ui, ui.findById("credits-back"));
        assertEquals(1, credits.get());
        assertEquals(1, attribution.get());
        assertEquals(1, licenses.get());
        assertEquals(1, closes.get());
    }

    @Test
    void telemetryInfoTogglesOptionalBadgesAndHonorsOfflineLock() {
        AtomicBoolean optIn = new AtomicBoolean(false);
        AtomicInteger dataFolder = new AtomicInteger();
        AtomicInteger privacy = new AtomicInteger();
        AtomicInteger feedback = new AtomicInteger();

        List<TelemetryInfoState.EventEntry> events = List.of(
            new TelemetryInfoState.EventEntry("world_loaded", "World Loaded", "Sent when entering a world", false, List.of("Game Mode", "Version")),
            new TelemetryInfoState.EventEntry("performance_metrics", "Performance Metrics", "Frame rate samples", true, List.of("Frame Rate", "Render Time"))
        );
        TelemetryInfoState state = new TelemetryInfoState(
            true,
            false,
            events,
            TelemetryInfoState.Strings.englishDefaults(),
            optIn::set,
            dataFolder::incrementAndGet,
            privacy::incrementAndGet,
            feedback::incrementAndGet,
            () -> {}
        );

        Box root = TelemetryInfoView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.LIGHT);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Badge optBadge = assertInstanceOf(Badge.class, ui.findById("telemetry-event-badge-performance-metrics"));
        assertEquals("Optional · Off", optBadge.text());

        ToggleSwitch toggle = assertInstanceOf(ToggleSwitch.class, ui.findById("telemetry-opt-in-toggle"));
        assertTrue(toggle.isInteractive());
        clickCenter(ui, toggle);
        assertTrue(optIn.get());
        assertEquals("Optional · Active", optBadge.text());

        clickCenter(ui, ui.findById("telemetry-open-data"));
        clickCenter(ui, ui.findById("telemetry-privacy"));
        clickCenter(ui, ui.findById("telemetry-feedback"));
        assertEquals(1, dataFolder.get());
        assertEquals(1, privacy.get());
        assertEquals(1, feedback.get());
        assertNotNull(ui.findById("telemetry-quick-actions"), "Telemetry quick actions must live inline inside preferences card");
        assertNull(ui.findById("telemetry-action-bar"), "Telemetry screen must not render a redundant bottom bar");
        assertNull(ui.findById("telemetry-done"));

        // Offline mode disables optional telemetry switch
        TelemetryInfoState offline = new TelemetryInfoState(
            false, true, events, TelemetryInfoState.Strings.englishDefaults(),
            null, null, null, null, null
        );
        UiRoot offUi = new UiRoot(TelemetryInfoView.compose(offline, 1280f, 720f));
        offUi.setTheme(RodelThemes.DARK);
        offUi.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        ToggleSwitch offToggle = assertInstanceOf(ToggleSwitch.class, offUi.findById("telemetry-opt-in-toggle"));
        assertFalse(offToggle.isFocusable());
        clickCenter(offUi, offToggle);
        assertFalse(offToggle.isChecked());
    }

    @Test
    void onlineOptionsEnforcesFriendsDependencyAndOfflineBanner() {
        AtomicBoolean friendsOn = new AtomicBoolean(true);
        AtomicBoolean allowReq = new AtomicBoolean(true);
        AtomicInteger xboxClicks = new AtomicInteger();

        OnlineOptionsState state = new OnlineOptionsState(
            false,
            true,
            true,
            true,
            "all",
            List.of(
                new OnlineOptionsState.PresenceOption("none", "None", "Hidden"),
                new OnlineOptionsState.PresenceOption("all", "All", "Visible to all friends")
            ),
            true,
            true,
            OnlineOptionsState.Strings.englishDefaults(),
            friendsOn::set,
            allowReq::set,
            null,
            null,
            xboxClicks::incrementAndGet,
            null,
            null,
            null
        );

        Box root = OnlineOptionsView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        ToggleSwitch reqToggle = assertInstanceOf(ToggleSwitch.class, ui.findById("online-allow-requests-toggle"));
        assertTrue(reqToggle.isFocusable());

        clickCenter(ui, ui.findById("online-friends-list-toggle"));
        assertFalse(friendsOn.get());
        assertFalse(reqToggle.isFocusable(), "Disabling Friends List must disable dependent friend controls");

        clickCenter(ui, ui.findById("online-xbox-btn"));
        assertEquals(1, xboxClicks.get());
        assertNull(ui.findById("online-action-bar"), "Online options screen must not render a redundant bottom bar");

        // Offline mode shows info banner and disables Friends List toggle
        OnlineOptionsState offlineState = new OnlineOptionsState(
            true, false, false, false, "none", List.of(), true, true,
            OnlineOptionsState.Strings.englishDefaults(),
            null, null, null, null, null, null, null, null
        );
        UiRoot offUi = new UiRoot(OnlineOptionsView.compose(offlineState, 1280f, 720f));
        offUi.setTheme(RodelThemes.LIGHT);
        offUi.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(offUi.findById("online-offline-bar"));
        assertFalse(assertInstanceOf(ToggleSwitch.class, offUi.findById("online-friends-list-toggle")).isFocusable());
    }

    @Test
    void createFlatAndPresetFlatWorldViewsEmitItemIconsAndSupportEditing() {
        AtomicInteger removedIdx = new AtomicInteger(-1);
        AtomicInteger openedPresets = new AtomicInteger();
        CreateFlatWorldState flatState = new CreateFlatWorldState(
            "Plains",
            List.of(
                new CreateFlatWorldState.LayerEntry(2, "minecraft:grass_block", "Grass Block", "minecraft:grass_block", 1, 3, 3),
                new CreateFlatWorldState.LayerEntry(1, "minecraft:dirt", "Dirt", "minecraft:dirt", 2, 1, 2),
                new CreateFlatWorldState.LayerEntry(0, "minecraft:bedrock", "Bedrock", "minecraft:bedrock", 1, 0, 0)
            ),
            4,
            CreateFlatWorldState.Strings.englishDefaults(),
            removedIdx::set,
            openedPresets::incrementAndGet,
            null,
            null
        );

        Box flatRoot = CreateFlatWorldView.compose(flatState, 1280f, 720f);
        UiRoot ui = new UiRoot(flatRoot);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas flatCanvas = new RecordingCanvas();
        ui.render(flatCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long iconCmds = flatCanvas.commands().stream()
            .filter(c -> c instanceof DrawCommand.Custom custom && ItemIconNode.EFFECT_ID.equals(custom.effectId()))
            .count();
        assertEquals(3, iconCmds, "All 3 terrain layers must emit real ItemIconNode draw commands");
        long criticalDeleteIcons = flatCanvas.commands().stream()
            .filter(c -> c instanceof DrawCommand.Icon ic
                && ic.icon() == IconId.DELETE
                && ic.color() == RodelThemes.DARK.semantics().critical())
            .count();
        assertEquals(3, criticalDeleteIcons, "All 3 delete icons must use semantic critical red color");
        assertNull(ui.findById("flat-action-bar"), "CreateFlatWorldView actions live in header, not a bottom bar");

        clickCenter(ui, ui.findById("flat-layer-remove-1"));
        assertEquals(1, removedIdx.get());
        clickCenter(ui, ui.findById("flat-presets-btn"));
        assertEquals(1, openedPresets.get());

        // Void world empty state
        CreateFlatWorldState voidState = new CreateFlatWorldState(
            "The Void", List.of(), 0, CreateFlatWorldState.Strings.englishDefaults(), null, null, null, null
        );
        UiRoot voidUi = new UiRoot(CreateFlatWorldView.compose(voidState, 1280f, 720f));
        voidUi.setTheme(RodelThemes.LIGHT);
        voidUi.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(voidUi.findById("flat-empty-state"));

        // Preset Flat World browser
        AtomicReference<String> clipboard = new AtomicReference<>("");
        AtomicReference<String> appliedCode = new AtomicReference<>("");
        PresetFlatWorldState presetState = new PresetFlatWorldState(
            "minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block;minecraft:plains",
            List.of(
                new PresetFlatWorldState.PresetEntry(
                    "minecraft:classic_flat", "Classic Flat", "minecraft:grass_block", "Plains",
                    "1× Grass Block, 2× Dirt, 1× Bedrock",
                    "minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block;minecraft:plains"
                ),
                new PresetFlatWorldState.PresetEntry(
                    "minecraft:desert", "Desert", "minecraft:sand", "Desert",
                    "8× Sand, 52× Sandstone, 3× Stone, 1× Bedrock",
                    "minecraft:bedrock,3*minecraft:stone,52*minecraft:sandstone,8*minecraft:sand;minecraft:desert"
                )
            ),
            PresetFlatWorldState.Strings.englishDefaults(),
            appliedCode::set,
            null
        );
        Box presetRoot = PresetFlatWorldView.compose(presetState, 1280f, 720f);
        UiRoot presetUi = new UiRoot(presetRoot);
        presetUi.setTheme(RodelThemes.DARK);
        presetUi.setPlatformServices(new PlatformServices() {
            @Override
            public String getClipboard() {
                return clipboard.get();
            }

            @Override
            public void setClipboard(String text) {
                clipboard.set(text);
            }

            @Override
            public void setCursor(CursorShape shape) {}

            @Override
            public void updateTextInput(boolean active, @Nullable Rect logicalBounds) {}
        });
        RecordingCanvas presetCanvas = new RecordingCanvas();
        presetUi.render(presetCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> classicRow = presetUi.findById("flat-preset-row-minecraft-classic-flat");
        assertNotNull(classicRow);
        Rect classicBounds = classicRow.bounds();
        boolean trailingCheckInRow = presetCanvas.commands().stream().anyMatch(
            c -> c instanceof DrawCommand.Icon ic
                && ic.icon() == IconId.CHECK
                && ic.x() >= classicBounds.x()
                && ic.x() <= classicBounds.right()
                && ic.y() >= classicBounds.y()
                && ic.y() <= classicBounds.bottom()
        );
        assertFalse(trailingCheckInRow, "Selected preset row must use ONLY the left selection indicator without a trailing checkmark");

        clickCenter(presetUi, presetUi.findById("flat-preset-row-minecraft-desert"));
        TextInput codeInput = assertInstanceOf(TextInput.class, presetUi.findById("flat-presets-code-input"));
        assertTrue(codeInput.text().contains("minecraft:desert"));

        BevelButton copyBtn = assertInstanceOf(BevelButton.class, presetUi.findById("flat-presets-copy-btn"));
        clickCenter(presetUi, copyBtn);
        assertEquals(codeInput.text(), clipboard.get());
        assertEquals("Copied", copyBtn.label());

        clickCenter(presetUi, presetUi.findById("flat-presets-apply"));
        assertEquals(codeInput.text(), appliedCode.get());
    }

    @Test
    void createBuffetWorldFiltersAndAlignsFrostedToolbar() {
        AtomicReference<String> appliedBiome = new AtomicReference<>("");
        CreateBuffetWorldState state = new CreateBuffetWorldState(
            List.of(
                new CreateBuffetWorldState.BiomeEntry("minecraft:cherry_grove", "Cherry Grove", "minecraft"),
                new CreateBuffetWorldState.BiomeEntry("minecraft:plains", "Plains", "minecraft"),
                new CreateBuffetWorldState.BiomeEntry("terralith:alpine_grove", "Alpine Grove", "terralith")
            ),
            "minecraft:plains",
            CreateBuffetWorldState.Strings.englishDefaults(),
            appliedBiome::set,
            null
        );

        Box root = CreateBuffetWorldView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas buffetCanvas = new RecordingCanvas();
        ui.render(buffetCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertEquals(67, BiomeIconCatalog.iconCount(), "All 67 curated RMCL biome icons must be cataloged");
        long biomeAtlasCmds = buffetCanvas.commands().stream()
            .filter(c -> c instanceof DrawCommand.Texture tex
                && BiomeIconCatalog.ATLAS_TEXTURE_ID.equals(tex.handle().id()))
            .count();
        assertEquals(2, biomeAtlasCmds, "Vanilla biomes must emit RMCL biome atlas texture draws while modded biome falls back to globe");

        UiNode<?> combo = ui.findById("buffet-namespace-combo");
        UiNode<?> search = ui.findById("buffet-search");
        assertEquals(combo.bounds().height(), search.bounds().height(), 0.5f, "ComboBox and SearchBox must share 34px height");
        assertEquals(combo.bounds().y(), search.bounds().y(), 0.5f, "Toolbar controls must align on y");

        state.updateNamespace("terralith");
        assertEquals(1, state.filteredBiomes().size());
        state.updateNamespace(CreateBuffetWorldState.ALL_NAMESPACES);
        state.updateSearchQuery("cherry");
        assertEquals(1, state.filteredBiomes().size());
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        clickCenter(ui, ui.findById("buffet-row-minecraft-cherry-grove"));
        Badge selBadge = assertInstanceOf(Badge.class, ui.findById("buffet-selected-badge"));
        assertEquals("Selected: Cherry Grove", selBadge.text());
        assertNull(ui.findById("buffet-action-bar"), "CreateBuffetWorldView Done action lives in header, not a bottom bar");

        clickCenter(ui, ui.findById("buffet-done"));
        assertEquals("minecraft:cherry_grove", appliedBiome.get());
    }

    @Test
    void statsViewRendersLoadingKpisItemsAndMobsTabsCleanly() {
        StatsState state = new StatsState(
            true,
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            StatsState.Strings.englishDefaults(),
            null
        );
        Box loadingRoot = StatsView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(loadingRoot);
        ui.setTheme(RodelThemes.DARK);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("stats-loading-card"));

        state.setStatsLoaded(
            List.of(
                new StatsState.KpiCard("play-time", IconId.CLOCK, "Time Played", "2.4 h"),
                new StatsState.KpiCard("distance", IconId.LOCATE, "Distance", "14.2 km"),
                new StatsState.KpiCard("mob-kills", IconId.FLASH, "Mob Kills", "64"),
                new StatsState.KpiCard("deaths", IconId.WARNING, "Deaths", "2")
            ),
            List.of(new StatsState.GeneralStatEntry("minecraft:jump", "Jumps", "412", 412)),
            List.of(new StatsState.ItemStatEntry("minecraft:diamond_pickaxe", "Diamond Pickaxe", 120, 1, 2, 85, 3, 0)),
            List.of(new StatsState.MobStatEntry("minecraft:zombie", "Zombie", 18, 1))
        );
        ui.setRoot(StatsView.compose(state, 1280f, 720f));
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("stats-kpi-grid"));
        assertNotNull(ui.findById("stats-general-group"));
        UiNode<?> kpi1 = ui.findById("stats-kpi-play-time");
        UiNode<?> kpi2 = ui.findById("stats-kpi-distance");
        UiNode<?> kpi3 = ui.findById("stats-kpi-mob-kills");
        UiNode<?> kpi4 = ui.findById("stats-kpi-deaths");
        assertEquals(kpi1.bounds().width(), kpi2.bounds().width(), 1.5f, "KPI cards must share equal width");
        assertEquals(kpi2.bounds().width(), kpi3.bounds().width(), 1.5f, "KPI cards must share equal width");
        assertEquals(kpi3.bounds().width(), kpi4.bounds().width(), 1.5f, "KPI cards must share equal width");
        assertTrue(kpi4.bounds().right() <= 1280f, "All 4 KPI cards must fit inside viewport without clipping");

        state.selectTab(StatsState.Tab.ITEMS);
        RecordingCanvas itemsCanvas = new RecordingCanvas();
        ui.render(itemsCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("stats-items-group"));
        assertTrue(
            itemsCanvas.commands().stream().anyMatch(
                c -> c instanceof DrawCommand.Custom custom && ItemIconNode.EFFECT_ID.equals(custom.effectId())
            ),
            "Items tab must render real Minecraft ItemIconNode custom commands"
        );

        state.selectTab(StatsState.Tab.MOBS);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("stats-mobs-group"));
    }

    @Test
    void advancementsViewSupportsPanZoomSelectionAndInspectorSync() {
        AdvancementsState state = new AdvancementsState(
            List.of(
                new AdvancementsState.TabEntry(
                    "minecraft:story/root",
                    "Minecraft",
                    "minecraft:grass_block",
                    2,
                    3,
                    List.of(
                        new AdvancementsState.NodeEntry(
                            "minecraft:story/root", null, "Minecraft", "The heart and story of the game",
                            "minecraft:grass_block", AdvancementsState.NodeType.TASK, 0f, 0f, true, true, 1f, null, false
                        ),
                        new AdvancementsState.NodeEntry(
                            "minecraft:story/mine_stone", "minecraft:story/root", "Stone Age", "Mine stone with your new pickaxe",
                            "minecraft:wooden_pickaxe", AdvancementsState.NodeType.GOAL, 1f, 0f, true, true, 1f, null, false
                        ),
                        new AdvancementsState.NodeEntry(
                            "minecraft:story/shiny_gear", "minecraft:story/mine_stone", "Cover Me with Diamonds", "Diamond armor saves lives",
                            "minecraft:diamond_chestplate", AdvancementsState.NodeType.CHALLENGE, 2f, 0.5f, false, true, 0.5f, "2/4", false
                        )
                    )
                )
            ),
            "minecraft:story/root",
            AdvancementsState.Strings.englishDefaults(),
            null,
            null
        );

        Box root = AdvancementsView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Uniform 34px toolbar check
        UiNode<?> search = ui.findById("advancements-search");
        UiNode<?> filter = ui.findById("advancements-filter");
        UiNode<?> centerBtn = ui.findById("advancements-center");
        assertEquals(search.bounds().height(), filter.bounds().height(), 0.5f);
        assertEquals(filter.bounds().height(), centerBtn.bounds().height(), 0.5f);

        // Real Minecraft ItemIconNode draw commands emitted inside graph + inspector
        long iconCount = canvas.commands().stream()
            .filter(c -> c instanceof DrawCommand.Custom custom && ItemIconNode.EFFECT_ID.equals(custom.effectId()))
            .count();
        assertTrue(iconCount >= 4, "Graph nodes + inspector must emit ItemIconNode commands");

        AdvancementGraphNode graph = assertInstanceOf(AdvancementGraphNode.class, ui.findById("advancements-graph"));
        float initialZoom = graph.zoom();
        float initialPanX = graph.panX();
        Rect gb = graph.transformedBounds();
        float gx = gb.x() + gb.width() * 0.5f;
        float gy = gb.y() + gb.height() * 0.5f;

        // Zoom in via scroll wheel
        ui.pointerMoved(gx, gy);
        ui.mouseScrolled(gx, gy, 0.0, 2.0);
        assertTrue(graph.zoom() > initialZoom, "Scroll up must zoom graph in");
        assertTrue(graph.zoom() <= AdvancementGraphNode.MAX_ZOOM);

        // Pan via left drag
        ui.pointerDown(gx, gy, 0);
        ui.pointerMoved(gx + 60f, gy + 30f);
        ui.pointerUp(gx + 60f, gy + 30f, 0);
        assertTrue(Math.abs(graph.panX() - initialPanX) > 10f, "Dragging must pan the graph");

        // Selecting challenge node updates bottom inspector title & badges
        state.selectNode("minecraft:story/shiny_gear");
        Label titleLbl = assertInstanceOf(Label.class, ui.findById("advancements-inspector-title"));
        Badge typeBadge = assertInstanceOf(Badge.class, ui.findById("advancements-inspector-type"));
        Badge statusBadge = assertInstanceOf(Badge.class, ui.findById("advancements-inspector-status"));
        assertEquals("Cover Me with Diamonds", titleLbl.text());
        assertEquals("Challenge", typeBadge.text());
        assertEquals("In Progress", statusBadge.text());

        // Center button resets view
        clickCenter(ui, centerBtn);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1.0f, graph.zoom(), 0.05f);

        // Inspector bar stays pure detail view without a redundant Done button
        assertNotNull(ui.findById("advancements-inspector"));
        assertNull(ui.findById("advancements-done"));
    }
}
