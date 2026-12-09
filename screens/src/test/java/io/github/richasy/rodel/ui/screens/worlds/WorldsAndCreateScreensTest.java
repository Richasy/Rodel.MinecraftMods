package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

final class WorldsAndCreateScreensTest {

    private static List<WorldEntryModel> sampleWorlds() {
        return List.of(
            new WorldEntryModel(
                "alpha_survival",
                "Alpine Base",
                3_000L,
                "2026/12/03 20:00",
                "26.3",
                "survival",
                "Survival",
                false,
                false,
                false,
                false,
                false,
                true,
                false,
                false,
                "Play Selected World",
                true,
                true,
                true,
                true,
                new TextureHandle("test:world/alpha", 64, 64),
                "alpine base survival 26.3"
            ),
            new WorldEntryModel(
                "creative_lab",
                "Redstone Lab",
                5_000L,
                "2026/12/03 21:30",
                "26.3",
                "creative",
                "Creative",
                false,
                true,
                true,
                false,
                false,
                true,
                false,
                false,
                "Play Selected World",
                true,
                true,
                true,
                true,
                null,
                "redstone lab creative commands"
            ),
            new WorldEntryModel(
                "hardcore_citadel",
                "Obsidian Citadel",
                2_000L,
                "2026/12/01 18:10",
                "26.2",
                "hardcore",
                "Hardcore",
                true,
                false,
                false,
                false,
                false,
                true,
                true,
                false,
                "Upgrade and Play",
                true,
                true,
                true,
                true,
                null,
                "obsidian citadel hardcore upgrade"
            ),
            new WorldEntryModel(
                "locked_archive",
                "Vault Archive",
                1_000L,
                "2026/11/28 09:00",
                "26.4",
                "survival",
                "Survival",
                false,
                false,
                false,
                true,
                true,
                true,
                false,
                true,
                "Play Selected World",
                false,
                false,
                false,
                true,
                null,
                "vault archive locked downgrade"
            )
        );
    }

    private static WorldHubState buildWorldHubState(
        List<WorldEntryModel> worlds,
        ThemeMode themeMode,
        AtomicReference<String> playedId,
        AtomicReference<String> renamedPair,
        AtomicReference<String> deletedId,
        AtomicInteger createClicks
    ) {
        return new WorldHubState(
            worlds,
            null,
            false,
            themeMode,
            "26.3 · Vulkan",
            null,
            null,
            createClicks != null ? createClicks::incrementAndGet : null,
            playedId != null ? playedId::set : null,
            renamedPair != null ? (id, name) -> renamedPair.set(id + "->" + name) : null,
            null,
            null,
            null,
            null,
            deletedId != null ? deletedId::set : null,
            WorldHubStrings.englishDefaults()
        );
    }

    private static CreateWorldState buildCreateWorldState(
        ThemeMode themeMode,
        AtomicInteger createdCount,
        AtomicInteger customizeCount,
        AtomicInteger gameRulesCount,
        AtomicInteger dataPacksCount,
        AtomicInteger experimentsCount
    ) {
        List<CreateWorldState.WorldTypeOption> types = List.of(
            new CreateWorldState.WorldTypeOption("minecraft:normal", "Default", false, false),
            new CreateWorldState.WorldTypeOption("minecraft:flat", "Superflat", true, false),
            new CreateWorldState.WorldTypeOption("minecraft:large_biomes", "Large Biomes", false, false),
            new CreateWorldState.WorldTypeOption("minecraft:amplified", "Amplified", false, true),
            new CreateWorldState.WorldTypeOption("minecraft:single_biome_surface", "Single Biome", true, false)
        );
        AtomicBoolean keepInv = new AtomicBoolean(false);
        AtomicBoolean mobGrief = new AtomicBoolean(true);
        AtomicBoolean advanceTime = new AtomicBoolean(true);
        AtomicReference<String> tickSpeed = new AtomicReference<>("3");
        AtomicBoolean structuresRef = new AtomicBoolean(true);
        AtomicBoolean villageSpawn = new AtomicBoolean(false);
        AtomicInteger modClimateIdx = new AtomicInteger(0);
        AtomicInteger modActionClicks = new AtomicInteger(0);

        List<GameRuleEntryModel> rules = List.of(
            GameRuleEntryModel.boolRule(
                "keep_inventory", "player", "Player", "Keep inventory after death",
                "Retain items and experience after death", true, false,
                keepInv::get, keepInv::set, () -> !keepInv.get(), () -> keepInv.set(false),
                "keep_inventory keepInventory player"
            ),
            GameRuleEntryModel.boolRule(
                "mob_griefing", "mobs", "Mobs", "Allow destructive mob actions",
                "Allow creepers, endermen, and villagers to modify blocks", true, true,
                mobGrief::get, mobGrief::set, mobGrief::get, () -> mobGrief.set(true),
                "mob_griefing mobGriefing mobs"
            ),
            GameRuleEntryModel.boolRule(
                "advance_time", "updates", "World Updates", "Advance in-game time",
                "Enable daylight cycle progression", true, true,
                advanceTime::get, advanceTime::set, advanceTime::get, () -> advanceTime.set(true),
                "advance_time doDaylightCycle updates"
            ),
            GameRuleEntryModel.intRule(
                "random_tick_speed", "updates", "World Updates", "Random tick speed",
                "Rate of plant growth and leaf decay", false, 3,
                tickSpeed::get,
                txt -> {
                    try {
                        return Integer.parseInt(txt.trim()) >= 0 ? null : "Must be >= 0";
                    } catch (NumberFormatException e) {
                        return "Enter a valid integer.";
                    }
                },
                txt -> tickSpeed.set(txt.trim()),
                () -> "3".equals(tickSpeed.get()),
                () -> tickSpeed.set("3"),
                "random_tick_speed randomTickSpeed updates"
            )
        );

        List<ModOptionEntryModel> modOptions = List.of(
            ModOptionEntryModel.toggle(
                "worldreroll_village",
                CreateWorldSection.WORLD,
                "Spawn near a village",
                "Move player spawn near a village. Requires structures.",
                structuresRef::get,
                () -> structuresRef.get() && villageSpawn.get(),
                val -> villageSpawn.set(structuresRef.get() && val)
            ),
            ModOptionEntryModel.cycle(
                "mod_climate",
                CreateWorldSection.WORLD,
                "Climate Bias",
                "Mod-injected climate option",
                () -> true,
                List.of("Balanced", "Cold", "Warm"),
                modClimateIdx::get,
                modClimateIdx::set
            ),
            ModOptionEntryModel.action(
                "mod_extra_more",
                CreateWorldSection.MORE,
                "Mod World Presets",
                "Third-party mod action in More tab",
                () -> true,
                () -> "Open",
                modActionClicks::incrementAndGet
            )
        );

        return new CreateWorldState(
            "New World",
            "New World",
            CreateWorldState.MODE_SURVIVAL,
            CreateWorldState.DIFFICULTY_NORMAL,
            false,
            "",
            "minecraft:normal",
            types,
            false,
            true,
            false,
            false,
            false,
            1,
            true,
            rules,
            modOptions,
            themeMode,
            null,
            null,
            null,
            null,
            null,
            null,
            structuresRef::set,
            null,
            null,
            null,
            customizeCount != null ? customizeCount::incrementAndGet : null,
            gameRulesCount != null ? gameRulesCount::incrementAndGet : null,
            () -> {
                keepInv.set(false);
                mobGrief.set(true);
                advanceTime.set(true);
                tickSpeed.set("3");
            },
            dataPacksCount != null ? dataPacksCount::incrementAndGet : null,
            experimentsCount != null ? experimentsCount::incrementAndGet : null,
            createdCount != null ? createdCount::incrementAndGet : null,
            CreateWorldStrings.englishDefaults()
        );
    }

    private static BevelButton findButtonByLabel(UiNode<?> root, String label) {
        if (root instanceof BevelButton btn && label.equals(btn.label())) {
            return btn;
        }
        for (UiNode<?> child : root.children()) {
            BevelButton found = findButtonByLabel(child, label);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static boolean hasLeftSelectionPill(RecordingCanvas canvas, Rect rowBounds) {
        return canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .map(DrawCommand.Surface::bounds)
            .anyMatch(r -> r.width() >= 2.5f
                && r.width() <= 3.5f
                && r.height() >= 18f
                && r.x() >= rowBounds.x() - 1f
                && r.x() <= rowBounds.x() + 5f
                && r.y() >= rowBounds.y()
                && r.bottom() <= rowBounds.bottom());
    }

    @Test
    void worldHubRendersAcrossDarkLightHighContrastAndEnforcesStrictLeftSelectionPill() {
        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            for (float[] viewport : new float[][] {{1280f, 720f}, {820f, 640f}}) {
                WorldHubState state = buildWorldHubState(sampleWorlds(), theme.mode(), null, null, null, null);
                Box root = WorldHubView.compose(state, viewport[0], viewport[1]);
                UiRoot ui = new UiRoot(root);
                ui.setTheme(theme);
                WorldHubView.playEntrance(root, ui.motion(), theme.isHighContrast(), false);

                RecordingCanvas canvas = new RecordingCanvas();
                for (int frame = 0; frame < 30; frame++) {
                    canvas.clear();
                    ui.render(canvas, viewport[0], viewport[1], 0.016f, TextMeasurer.MONOSPACE_TEST);
                }
                assertFalse(ui.motion().isAnimating());

                assertFalse(canvas.commands().isEmpty());
                LivingBackdropNode backdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("world-hub-backdrop"));
                assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, backdrop.style());
                assertNotNull(ui.findById("world-hub-header-band"));
                assertNotNull(ui.findById("world-hub-filter"));
                assertNotNull(ui.findById("world-hero-diorama"));
                assertInstanceOf(EditorialButton.class, ui.findById("world-hero-play"));
                assertNull(ui.findById("world-hub-theme-toggle"), "Corner theme toggle must appear only on Title Screen");
                assertTrue(
                    canvas.commands().stream().anyMatch(cmd -> cmd instanceof DrawCommand.Custom c
                        && WorldDioramaNode.EFFECT_ID.equals(c.effectId())
                        && c.payload() instanceof WorldDioramaNode.Payload p
                        && p.interactive()),
                    "Hero world card must emit interactive 3D diorama effect"
                );
                assertTrue(
                    canvas.commands().stream().anyMatch(cmd -> cmd instanceof DrawCommand.Custom c
                        && WorldDioramaNode.EFFECT_ID.equals(c.effectId())
                        && c.payload() instanceof WorldDioramaNode.Payload p
                        && !p.interactive()),
                    "Grid world cards must emit pre-baked 3D diorama effect"
                );

                if (viewport[0] >= 1200f) {
                    ScrollArea listScroll = assertInstanceOf(ScrollArea.class, ui.findById("world-hub-list-scroll"));
                    assertEquals(viewport[0], listScroll.bounds().right(), 0.5f, "World list ScrollArea must sit flush right");
                }

                for (DrawCommand cmd : canvas.commands()) {
                    if (cmd instanceof DrawCommand.Surface s) {
                        assertEquals(0f, s.cornerRadius(), 1e-4f, "World Hub must strictly use 90-degree corners");
                    } else if (cmd instanceof DrawCommand.Reveal rev) {
                        assertEquals(0f, rev.cornerRadius(), 1e-4f, "World Hub Reveal must strictly use 90-degree corners");
                    } else if (cmd instanceof DrawCommand.Acrylic ac) {
                        assertEquals(0f, ac.cornerRadius(), 1e-4f, "World Hub Acrylic must strictly use 90-degree corners");
                    }
                }

                // Default sort is RECENT, so creative_lab (5000ms) is the featured Hero card (no 3px bar!).
                UiNode<?> heroCard = ui.findById("world-row-creative_lab");
                UiNode<?> gridCardA = ui.findById("world-row-alpha_survival");
                UiNode<?> gridCardB = ui.findById("world-row-hardcore_citadel");
                assertNotNull(heroCard);
                assertNotNull(gridCardA);
                assertNotNull(gridCardB);
                assertFalse(
                    hasLeftSelectionPill(canvas, heroCard.bounds()),
                    "Featured Hero spotlight card must NOT render a 3px left selection indicator"
                );

                // Direct-launch world cards must never render meaningless 3px left selection indicators,
                // while hovering still emits localized Win10 Fluent Reveal in non-High-Contrast themes.
                state.selectWorld("alpha_survival");
                ui.pointerMoved(gridCardB.bounds().x() + 120f, gridCardB.bounds().y() + 24f);
                RecordingCanvas hoverCanvas = new RecordingCanvas();
                for (int frame = 0; frame < 15; frame++) {
                    hoverCanvas.clear();
                    ui.render(hoverCanvas, viewport[0], viewport[1], 0.016f, TextMeasurer.MONOSPACE_TEST);
                }

                assertFalse(
                    hasLeftSelectionPill(hoverCanvas, gridCardA.bounds()),
                    "Direct-launch grid world card must NOT render a 3px left selection pill"
                );
                assertFalse(
                    hasLeftSelectionPill(hoverCanvas, gridCardB.bounds()),
                    "Non-selected hovered grid world card MUST NEVER render a 3px left selection pill"
                );
                if (!theme.isHighContrast()) {
                    assertTrue(
                        hoverCanvas.commands().stream().anyMatch(DrawCommand.Reveal.class::isInstance),
                        "Hovered world card must emit tightly localized Win10 Fluent Reveal"
                    );
                } else {
                    assertTrue(
                        hoverCanvas.commands().stream().noneMatch(DrawCommand.Reveal.class::isInstance),
                        "High Contrast mode must suppress Fluent Reveal"
                    );
                }

                if (theme.isHighContrast()) {
                    assertTrue(
                        hoverCanvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance),
                        "High Contrast mode must emit zero drop shadows"
                    );
                    assertTrue(
                        hoverCanvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance),
                        "High Contrast mode must emit zero acrylic blur"
                    );
                }
            }
        }
    }

    @Test
    void worldHubFiltersSortsSearchesAndHandlesEmptyStates() {
        AtomicInteger createClicks = new AtomicInteger();
        WorldHubState state = buildWorldHubState(sampleWorlds(), ThemeMode.DARK, null, null, null, createClicks);
        Box root = WorldHubView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        // Toolbar omits redundant Refresh button and aligns Sort ComboBox flush with toolbar right edge.
        assertNull(ui.findById("world-hub-refresh"), "Redundant Refresh icon must not be present in toolbar");
        UiNode<?> toolbar = ui.findById("world-hub-toolbar");
        UiNode<?> sortCombo = ui.findById("world-hub-sort");
        assertNotNull(toolbar);
        assertNotNull(sortCombo);
        assertEquals(toolbar.bounds().right(), sortCombo.bounds().right(), 1.5f);

        // Verify RECENT sort order: creative_lab (5000), alpha_survival (3000), hardcore_citadel (2000), locked_archive (1000)
        List<WorldEntryModel> recent = state.filteredAndSortedWorlds();
        assertEquals(List.of("creative_lab", "alpha_survival", "hardcore_citadel", "locked_archive"),
            recent.stream().map(WorldEntryModel::levelId).toList());

        // NAME sort order: Alpine Base, Obsidian Citadel, Redstone Lab, Vault Archive
        state.sortMode().set(WorldSortMode.NAME);
        state.syncView();
        assertEquals(List.of("alpha_survival", "hardcore_citadel", "creative_lab", "locked_archive"),
            state.filteredAndSortedWorlds().stream().map(WorldEntryModel::levelId).toList());

        // VERSION sort order: 26.4, 26.3 (creative_lab), 26.3 (alpha_survival), 26.2
        state.sortMode().set(WorldSortMode.VERSION);
        state.syncView();
        assertEquals(List.of("locked_archive", "creative_lab", "alpha_survival", "hardcore_citadel"),
            state.filteredAndSortedWorlds().stream().map(WorldEntryModel::levelId).toList());

        // GAMEMODE sort order: Creative, Hardcore, Survival (alpha_survival), Survival (locked_archive)
        state.sortMode().set(WorldSortMode.GAMEMODE);
        state.syncView();
        assertEquals(List.of("creative_lab", "hardcore_citadel", "alpha_survival", "locked_archive"),
            state.filteredAndSortedWorlds().stream().map(WorldEntryModel::levelId).toList());

        // Filter modes: SURVIVAL / CREATIVE / HARDCORE / ALL
        @SuppressWarnings("unchecked")
        TabStrip<WorldFilterMode> filter = assertInstanceOf(TabStrip.class, ui.findById("world-hub-filter"));
        ui.focus(filter);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(WorldFilterMode.SURVIVAL, state.filterMode().get());
        assertEquals(2, state.filteredAndSortedWorlds().size());

        // Selected = Filled icon discipline on active mode filter tab
        canvas.clear();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Icon ic
                && ic.icon() == io.github.richasy.rodel.ui.core.scene.IconId.GAMEPAD
                && ic.filled()
        ), "Active Survival filter tab must render filled GAMEPAD icon");

        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(WorldFilterMode.CREATIVE, state.filterMode().get());
        assertEquals(List.of("creative_lab"), state.filteredAndSortedWorlds().stream().map(WorldEntryModel::levelId).toList());

        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(WorldFilterMode.HARDCORE, state.filterMode().get());
        assertEquals(List.of("hardcore_citadel"), state.filteredAndSortedWorlds().stream().map(WorldEntryModel::levelId).toList());

        state.filterMode().set(WorldFilterMode.ALL);
        state.syncView();

        // Relative keyboard selection navigation moves cleanly through the visible list.
        state.sortMode().set(WorldSortMode.RECENT);
        state.selectWorld("creative_lab");
        WorldEntryModel nextWorld = state.selectRelative(1);
        assertNotNull(nextWorld);
        assertEquals("alpha_survival", nextWorld.levelId());
        WorldEntryModel prevWorld = state.selectRelative(-1);
        assertNotNull(prevWorld);
        assertEquals("creative_lab", prevWorld.levelId());

        // Live search narrows list and shows EmptyState on zero matches.
        TextInput search = assertInstanceOf(TextInput.class, ui.findById("world-hub-search"));
        ui.focus(search);
        for (char c : "obsidian".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1, state.filteredAndSortedWorlds().size());
        assertEquals("hardcore_citadel", state.selectedLevelId().get());
        assertFalse(ui.findById("world-hub-empty-search").isVisible());

        search.clear();
        for (char c : "nonexistent_world_xyz".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> emptySearchCard = ui.findById("world-hub-empty-search");
        UiNode<?> ribbon = ui.findById("world-hub-ribbon");
        assertNotNull(emptySearchCard);
        assertNotNull(ribbon);
        assertTrue(emptySearchCard.isVisible());
        // Unified empty stage card sits horizontally centered inside the open gallery stage.
        float ribbonCenterX = ribbon.bounds().x() + ribbon.bounds().width() * 0.5f;
        float emptyCenterX = emptySearchCard.bounds().x() + emptySearchCard.bounds().width() * 0.5f;
        assertEquals(ribbonCenterX, emptyCenterX, 1.5f);

        // Zero worlds state hides filter ribbon & shows centered EmptyState with Create New World CTA.
        WorldHubState emptyState = buildWorldHubState(List.of(), ThemeMode.DARK, null, null, null, createClicks);
        Box emptyRoot = WorldHubView.compose(emptyState, 1280f, 720f);
        UiRoot emptyUi = new UiRoot(emptyRoot);
        emptyUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> zeroEmpty = emptyUi.findById("world-hub-empty-worlds");
        assertNotNull(zeroEmpty);
        assertTrue(zeroEmpty.isVisible());
        assertFalse(emptyUi.findById("world-hub-ribbon").isVisible(), "Zero-worlds view should hide empty filter ribbon");
        BevelButton createCta = findButtonByLabel(zeroEmpty, WorldHubStrings.englishDefaults().createNewWorldLabel());
        assertNotNull(createCta);
        createCta.triggerClick();
        assertEquals(1, createClicks.get());
    }

    @Test
    void worldHubDoubleClickPlayAndInlineRenameAndDeleteModalsWorkEndToEnd() {
        AtomicReference<String> playedId = new AtomicReference<>();
        AtomicReference<String> renamedPair = new AtomicReference<>();
        AtomicReference<String> deletedId = new AtomicReference<>();

        WorldHubState state = buildWorldHubState(
            sampleWorlds(), ThemeMode.DARK, playedId, renamedPair, deletedId, null
        );
        Box root = WorldHubView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Overflow [...] buttons must not exist on Hero or Grid cards.
        assertNull(ui.findById("world-hero-more"), "Hero card must not render an overflow [...] button");
        assertNull(ui.findById("world-card-more-alpha_survival"), "Grid cards must not render overflow [...] buttons");

        // Single left-click anywhere on a Grid card launches immediately.
        UiNode<?> alphaRow = ui.findById("world-row-alpha_survival");
        assertNotNull(alphaRow);
        float clickX = alphaRow.bounds().x() + 140f;
        float clickY = alphaRow.bounds().y() + 30f;
        ui.pointerDown(clickX, clickY, 0);
        ui.pointerUp(clickX, clickY, 0);
        assertEquals("alpha_survival", playedId.get(), "Single left-click anywhere on a Grid card must launch world immediately");

        // Single left-click anywhere on the Hero card (including its 3D diorama) launches immediately.
        playedId.set(null);
        UiNode<?> creativeRow = ui.findById("world-row-creative_lab");
        assertNotNull(creativeRow);
        float thumbX = creativeRow.bounds().x() + 50f;
        float thumbY = creativeRow.bounds().y() + 50f;
        ui.pointerDown(thumbX, thumbY, 0);
        ui.pointerUp(thumbX, thumbY, 0);
        assertEquals("creative_lab", playedId.get(), "Single left-click on Hero card must launch world immediately");

        // Keyboard Enter on a focused Grid card launches immediately in 1 press (no prior selection step).
        playedId.set(null);
        ui.focus(alphaRow);
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertEquals("alpha_survival", playedId.get(), "Pressing Enter on a focused card must launch immediately");

        // Open frosted Acrylic management Flyout for alpha_survival via right-click on the card.
        assertTrue(ui.pointerDown(clickX, clickY, 1));
        ui.pointerUp(clickX, clickY, 1);
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("world-manage-flyout"), "Right-clicking a world card must open world management flyout");
        assertNull(ui.overlays().top().content().findById("modal-close"), "Light-dismiss flyout must not render a close button");

        // Inline Rename ModalDialog with prefilled TextInput & live blank validation.
        AbstractButtonNode<?> renameBtn = assertInstanceOf(AbstractButtonNode.class, ui.overlays().top().content().findById("world-menu-rename"));
        renameBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.overlays().isOpen("world-manage-flyout"));
        assertTrue(ui.overlays().hasModal());

        ModalDialog renameModal = assertInstanceOf(ModalDialog.class, ui.overlays().topModal().content());
        assertNull(renameModal.findById("modal-close"), "Rename ModalDialog must not render a top-right close button");
        TextInput renameInput = assertInstanceOf(TextInput.class, renameModal.findById("world-rename-input"));
        assertEquals("Alpine Base", renameInput.text());
        BevelButton renameCancelBtn = findButtonByLabel(renameModal, WorldHubStrings.englishDefaults().cancelLabel());
        BevelButton saveNameBtnCheck = findButtonByLabel(renameModal, WorldHubStrings.englishDefaults().renameConfirm());
        assertNotNull(renameCancelBtn);
        assertNotNull(saveNameBtnCheck);
        assertEquals(saveNameBtnCheck.bounds().width(), renameCancelBtn.bounds().width(), 1.5f);
        assertTrue(saveNameBtnCheck.bounds().right() < renameCancelBtn.bounds().x());

        // Blank input blocks commit and displays validation error.
        ui.focus(renameInput);
        renameInput.selectAll();
        assertTrue(ui.keyDown(KeyCode.BACKSPACE, 0));
        BevelButton saveNameBtn = findButtonByLabel(renameModal, WorldHubStrings.englishDefaults().renameConfirm());
        assertNotNull(saveNameBtn);
        saveNameBtn.triggerClick();
        assertNull(renamedPair.get(), "Blank rename must be rejected");
        assertTrue(renameModal.findById("world-rename-error").isVisible());
        assertTrue(ui.overlays().hasModal());

        // Valid name commits rename and dismisses modal.
        ui.focus(renameInput);
        for (char c : "Nordic Fjord".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        assertFalse(renameModal.findById("world-rename-error").isVisible());
        saveNameBtn.triggerClick();
        assertEquals("alpha_survival->Nordic Fjord", renamedPair.get());
        assertFalse(ui.overlays().hasModal());

        // Destructive Delete confirmation ModalDialog displays world name and fires callback on confirm.
        ui.focus(alphaRow);
        assertTrue(ui.keyDown(KeyCode.F10, KeyCode.MOD_SHIFT), "Shift+F10 on a focused card must open management flyout");
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("world-manage-flyout"));
        AbstractButtonNode<?> deleteBtn = assertInstanceOf(AbstractButtonNode.class, ui.overlays().top().content().findById("world-menu-delete"));
        deleteBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().hasModal());

        ModalDialog deleteModal = assertInstanceOf(ModalDialog.class, ui.overlays().topModal().content());
        assertNull(deleteModal.findById("modal-close"), "Delete ModalDialog must not render a top-right close button");
        assertNotNull(deleteModal.findById("world-delete-warning-bar"));
        BevelButton confirmDeleteBtn = findButtonByLabel(deleteModal, WorldHubStrings.englishDefaults().deleteConfirm());
        BevelButton deleteCancelBtn = findButtonByLabel(deleteModal, WorldHubStrings.englishDefaults().cancelLabel());
        assertNotNull(confirmDeleteBtn);
        assertNotNull(deleteCancelBtn);
        assertEquals(confirmDeleteBtn.bounds().width(), deleteCancelBtn.bounds().width(), 1.5f);
        assertTrue(confirmDeleteBtn.bounds().right() < deleteCancelBtn.bounds().x());
        confirmDeleteBtn.triggerClick();
        assertEquals("alpha_survival", deletedId.get());
        assertFalse(ui.overlays().hasModal());
    }

    @Test
    void createWorldHardcoreLockingWorldTypeCustomizerAndSubmitFlowWorkCleanly() {
        AtomicInteger createdCount = new AtomicInteger();
        AtomicInteger customizeCount = new AtomicInteger();
        AtomicInteger gameRulesCount = new AtomicInteger();
        AtomicInteger dataPacksCount = new AtomicInteger();
        AtomicInteger experimentsCount = new AtomicInteger();

        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            CreateWorldState themeState = buildCreateWorldState(theme.mode(), null, null, null, null, null);
            Box root = CreateWorldView.compose(themeState, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            CreateWorldView.playEntrance(root, ui.motion(), theme.isHighContrast(), false);
            RecordingCanvas canvas = new RecordingCanvas();
            for (int frame = 0; frame < 30; frame++) {
                canvas.clear();
                ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            }
            assertFalse(ui.motion().isAnimating());
            assertFalse(canvas.commands().isEmpty());
            LivingBackdropNode backdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("create-world-backdrop"));
            assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, backdrop.style());
            assertNotNull(ui.findById("create-world-mode-survival"));
            assertNotNull(ui.findById("create-world-mode-hardcore"));
            assertNotNull(ui.findById("create-world-mode-creative"));
            assertNull(ui.findById("create-world-theme-toggle"), "Corner theme toggle must appear only on the main Title Screen");

            // Selected = Filled icon discipline & theme-derived Survival (Blue/info) accent on initial selected mode card.
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Icon ic
                    && ic.icon() == io.github.richasy.rodel.ui.core.scene.IconId.GAMEPAD
                    && ic.filled()
                    && (theme.isHighContrast() || ic.color() == theme.semantics().info())
            ), "Selected Survival mode card must render filled GAMEPAD icon in theme info blue");
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Icon ic
                    && ic.icon() == io.github.richasy.rodel.ui.core.scene.IconId.SHIELD
                    && !ic.filled()
            ), "Unselected Hardcore mode card must render regular SHIELD icon");
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Icon ic
                    && ic.icon() == io.github.richasy.rodel.ui.core.scene.IconId.SPARKLE
                    && !ic.filled()
            ), "Unselected Creative mode card must render regular SPARKLE icon");

            // Title-Screen-aligned left rail + edge-flush right ScrollArea + strict 90-degree corners.
            UiNode<?> leftRail = ui.findById("create-world-left-rail");
            ScrollArea stageScroll = assertInstanceOf(ScrollArea.class, ui.findById("create-world-scroll"));
            assertEquals(44f, leftRail.bounds().x(), 0.5f);
            assertEquals(304f, leftRail.bounds().width(), 0.5f);
            assertEquals(1280f, stageScroll.bounds().right(), 0.5f);
            for (DrawCommand cmd : canvas.commands()) {
                if (cmd instanceof DrawCommand.Surface s) {
                    assertEquals(0f, s.cornerRadius(), 1e-4f, "Create World must strictly use 90-degree corners");
                } else if (cmd instanceof DrawCommand.Reveal rev) {
                    assertEquals(0f, rev.cornerRadius(), 1e-4f, "Create World Reveal must strictly use 90-degree corners");
                } else if (cmd instanceof DrawCommand.Acrylic ac) {
                    assertEquals(0f, ac.cornerRadius(), 1e-4f, "Create World Acrylic must strictly use 90-degree corners");
                }
            }
            if (theme.isHighContrast()) {
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));
            }
        }

        CreateWorldState state = buildCreateWorldState(
            ThemeMode.DARK, createdCount, customizeCount, gameRulesCount, dataPacksCount, experimentsCount
        );
        Box root = CreateWorldView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        CreateWorldView.playEntrance(root, ui.motion(), true, false);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        CreateWorldView.GameModeSelector modeControl = assertInstanceOf(
            CreateWorldView.GameModeSelector.class, ui.findById("create-world-gamemode-control")
        );
        @SuppressWarnings("unchecked")
        SegmentedControl<String> difficultyControl = assertInstanceOf(
            SegmentedControl.class, ui.findById("create-world-difficulty-control")
        );
        ToggleSwitch commandsToggle = assertInstanceOf(ToggleSwitch.class, ui.findById("create-world-commands-toggle"));
        ToggleSwitch bonusChestToggle = assertInstanceOf(
            ToggleSwitch.class, ui.findById("create-world-bonus-chest-toggle")
        );

        // Quick Common Game Rule on Basics & Mode section stays bidirectionally synced with full Game Rules section.
        ToggleSwitch quickKeepInv = assertInstanceOf(ToggleSwitch.class, ui.findById("quick-rule-ctrl-keep_inventory"));
        ToggleSwitch fullKeepInv = assertInstanceOf(ToggleSwitch.class, ui.findById("rule-ctrl-keep_inventory"));
        assertFalse(quickKeepInv.isChecked());
        assertFalse(fullKeepInv.isChecked());
        quickKeepInv.toggle();
        assertTrue(fullKeepInv.isChecked(), "Toggling quick keep_inventory must sync full Game Rules toggle immediately");
        assertEquals(1, state.modifiedGameRuleCount());

        // Initially Survival + Normal + Commands Off; switching to Hardcore locks Difficulty to Hard & Commands Off.
        assertEquals(CreateWorldState.MODE_SURVIVAL, modeControl.value());
        assertEquals(CreateWorldState.DIFFICULTY_NORMAL, difficultyControl.value());
        assertFalse(commandsToggle.isChecked());

        ui.focus(modeControl);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(CreateWorldState.MODE_HARDCORE, state.gameMode().get());
        assertTrue(state.hardcoreLocked().get());
        assertEquals(CreateWorldState.DIFFICULTY_HARD, difficultyControl.value());
        assertFalse(commandsToggle.isChecked());
        assertFalse(bonusChestToggle.isChecked());

        // Trying to toggle commands or change difficulty while Hardcore is active must be ignored.
        commandsToggle.toggle();
        assertFalse(state.effectiveAllowCommands());
        assertFalse(difficultyControl.isFocusable(), "Difficulty control must be non-focusable when locked by Hardcore");
        assertFalse(difficultyControl.onKeyDown(KeyCode.LEFT, 0));
        assertEquals(CreateWorldState.DIFFICULTY_HARD, state.effectiveDifficulty());

        // Switching to Creative unlocks difficulty/commands and defaults commands to On.
        ui.focus(modeControl);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(CreateWorldState.MODE_CREATIVE, state.gameMode().get());
        assertFalse(state.hardcoreLocked().get());
        assertTrue(commandsToggle.isChecked());

        // Switch to World Generation section via NavRail -> verify Seed randomizer & Superflat Customize!
        @SuppressWarnings("unchecked")
        NavRail<CreateWorldSection> nav = assertInstanceOf(NavRail.class, ui.findById("create-world-nav"));
        ui.focus(nav);
        assertTrue(ui.keyDown(KeyCode.DOWN, 0));
        assertEquals(CreateWorldSection.WORLD, state.activeSection().get());
        for (int i = 0; i < 20; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertTrue(ui.findById("create-world-section-world").isVisible());
        assertFalse(ui.findById("create-world-section-general").isVisible());

        // Randomize Seed button populates a non-empty numeric seed and enables Copy Seed button.
        EditorialButton randomSeedBtn = assertInstanceOf(EditorialButton.class, ui.findById("create-world-seed-random"));
        EditorialButton copySeedBtn = assertInstanceOf(EditorialButton.class, ui.findById("create-world-seed-copy"));
        assertFalse(copySeedBtn.isEnabled());
        randomSeedBtn.triggerClick();
        assertFalse(state.seed().get().isEmpty());
        assertTrue(copySeedBtn.isEnabled());

        // Mod-injected WorldTab option ("Spawn near a village") renders natively and reacts live to Generate Structures!
        ToggleSwitch villageToggle = assertInstanceOf(ToggleSwitch.class, ui.findById("create-world-mod-ctrl-worldreroll_village"));
        ToggleSwitch structuresToggle = assertInstanceOf(ToggleSwitch.class, ui.findById("create-world-structures-toggle"));
        assertTrue(villageToggle.isFocusable());
        assertFalse(villageToggle.isChecked());
        villageToggle.toggle();
        assertTrue(villageToggle.isChecked());

        structuresToggle.toggle(); // turn off Generate Structures -> village spawn auto-disables & unchecks
        assertFalse(state.effectiveGenerateStructures());
        assertFalse(villageToggle.isFocusable());
        assertFalse(villageToggle.isChecked());
        villageToggle.toggle(); // ignored while disabled
        assertFalse(villageToggle.isChecked());
        structuresToggle.toggle(); // restore structures
        assertTrue(villageToggle.isFocusable());

        // No confusing bare "ESC · ENTER" footer text anywhere on Create World.
        canvas.clear();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "ESC · ENTER".equals(t.text())
        ), "Create World footer must not display unexplained bare 'ESC · ENTER' hint");

        // Selecting Superflat reveals the conditional Customize button and invokes callback.
        BevelButton customizeBtn = assertInstanceOf(BevelButton.class, ui.findById("create-world-customize-btn"));
        assertFalse(customizeBtn.isVisible(), "Default preset must hide Customize button");

        @SuppressWarnings("unchecked")
        ComboBox<String> worldTypeCombo = assertInstanceOf(ComboBox.class, ui.findById("create-world-type-combo"));
        worldTypeCombo.openPopup();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> superflatOption = ui.findById("combobox-popup-create-world-type-combo-item-1");
        assertNotNull(superflatOption);
        ui.pointerDown(superflatOption.bounds().x() + 10f, superflatOption.bounds().y() + 10f, 0);
        ui.pointerUp(superflatOption.bounds().x() + 10f, superflatOption.bounds().y() + 10f, 0);

        assertEquals("minecraft:flat", state.worldTypeId().get());
        assertTrue(customizeBtn.isVisible(), "Superflat preset must reveal Customize button");
        customizeBtn.triggerClick();
        assertEquals(1, customizeCount.get());

        // Live compact dossier in left rail reflects Superflat terrain & seed.
        Label dossierMeta = assertInstanceOf(Label.class, ui.findById("create-world-summary-meta"));
        assertTrue(dossierMeta.text().contains("Superflat"), "Live dossier must reflect selected terrain: " + dossierMeta.text());

        // Switch to Game Rules section -> verify search, integer rule validation, and Reset All!
        state.activeSection().set(CreateWorldSection.RULES);
        state.syncView();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("create-world-section-rules").isVisible());
        TextInput ruleSearch = assertInstanceOf(TextInput.class, ui.findById("create-world-rules-filter"));
        ui.focus(ruleSearch);
        for (char c : "tick".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("rule-row-random_tick_speed").isVisible());
        assertFalse(ui.findById("rule-row-keep_inventory").isVisible());

        TextInput tickInput = assertInstanceOf(TextInput.class, ui.findById("rule-ctrl-random_tick_speed"));
        ui.focus(tickInput);
        tickInput.selectAll();
        assertTrue(ui.keyDown(KeyCode.BACKSPACE, 0));
        for (char c : "12".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        assertEquals(2, state.modifiedGameRuleCount());

        BevelButton resetAllBtn = assertInstanceOf(BevelButton.class, ui.findById("create-world-rules-reset-all"));
        assertTrue(resetAllBtn.isEnabled());
        resetAllBtn.triggerClick();
        assertEquals(0, state.modifiedGameRuleCount());
        assertFalse(quickKeepInv.isChecked());

        // Switch to Data Packs & Experiments section -> callbacks fire cleanly.
        state.activeSection().set(CreateWorldSection.MORE);
        state.syncView();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertInstanceOf(BevelButton.class, ui.findById("create-world-datapacks-btn")).triggerClick();
        assertInstanceOf(BevelButton.class, ui.findById("create-world-experiments-btn")).triggerClick();
        assertEquals(1, dataPacksCount.get());
        assertEquals(1, experimentsCount.get());

        // Blank world name disables Create CTA; non-blank enables and fires onCreateWorld.
        state.activeSection().set(CreateWorldSection.GENERAL);
        state.syncView();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        TextInput nameInput = assertInstanceOf(TextInput.class, ui.findById("create-world-name-input"));
        EditorialButton submitBtn = assertInstanceOf(EditorialButton.class, ui.findById("create-world-submit"));
        ui.focus(nameInput);
        nameInput.selectAll();
        assertTrue(ui.keyDown(KeyCode.BACKSPACE, 0));
        assertFalse(state.canCreateWorld());
        submitBtn.triggerClick();
        assertEquals(0, createdCount.get());

        for (char c : "Sky Isles".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        assertTrue(state.canCreateWorld());
        submitBtn.triggerClick();
        assertEquals(1, createdCount.get());
    }

    @Test
    void worldGridCardGroupsSubtitleAndTimestampTightlyWithDistinctTypography() {
        WorldHubState state = new WorldHubState(
            sampleWorlds(),
            "alpha_survival",
            false,
            ThemeMode.DARK,
            "26.3 · Vulkan",
            null, null, null, null, null, null, null, null, null, null,
            WorldHubStrings.englishDefaults()
        );
        Box root = WorldHubView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        WorldHubView.playEntrance(root, ui.motion(), true, false);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        DrawCommand.Text subCmd = canvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .filter(t -> t.text().contains("saves/alpha_survival"))
            .findFirst()
            .orElse(null);
        DrawCommand.Text timeCmd = canvas.commands().stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .filter(t -> "2026/12/03 20:00".equals(t.text()))
            .findFirst()
            .orElse(null);

        assertNotNull(subCmd, "Grid card subtitle text must be rendered");
        assertNotNull(timeCmd, "Grid card timestamp text must be rendered");
        assertNotEquals(subCmd.fontRole(), timeCmd.fontRole(), "Subtitle and timestamp must use distinct font roles");
        assertTrue(subCmd.size() > timeCmd.size(), "Subtitle must be larger than micro-caption timestamp");
        assertNotEquals(subCmd.color(), timeCmd.color(), "Subtitle and timestamp must use distinct text contrast");
        float subBottom = subCmd.y() + TextMeasurer.MONOSPACE_TEST.lineHeight(FontRole.UI_REGULAR, subCmd.size());
        float verticalGap = timeCmd.y() - subBottom;
        assertTrue(verticalGap >= 3f && verticalGap <= 10f, "Subtitle-to-timestamp gap must be tight and balanced, got " + verticalGap);
        assertTrue(
            canvas.commands().stream().anyMatch(c -> c instanceof DrawCommand.Icon ic && ic.icon() == IconId.CLOCK),
            "World cards must render a clock icon alongside last-played timestamps"
        );
    }

    @Test
    void editOptimizeBackupConfirmAndExperimentsViewsWorkEndToEndWithoutCloseButtons() {
        AtomicReference<String> savedName = new AtomicReference<>();
        AtomicInteger resetIcons = new AtomicInteger();
        AtomicInteger backups = new AtomicInteger();
        AtomicReference<String> optimizeArgs = new AtomicReference<>();

        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            EditWorldState editState = new EditWorldState(
                "alpha_survival",
                "Alpine Base",
                "26.3 · Survival",
                true,
                theme.mode(),
                null,
                savedName::set,
                resetIcons::incrementAndGet,
                backups::incrementAndGet,
                null,
                null,
                (backup, erase) -> optimizeArgs.set(backup + ":" + erase),
                EditWorldStrings.englishDefaults()
            );
            Box root = EditWorldView.compose(editState, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            EditWorldView.playEntrance(root, ui.motion(), true, true);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertFalse(canvas.commands().isEmpty());
        }

        EditWorldState editState = new EditWorldState(
            "alpha_survival",
            "Alpine Base",
            "26.3 · Survival",
            true,
            ThemeMode.DARK,
            null,
            name -> {
                savedName.set(name);
            },
            resetIcons::incrementAndGet,
            backups::incrementAndGet,
            null,
            null,
            (backup, erase) -> optimizeArgs.set(backup + ":" + erase),
            EditWorldStrings.englishDefaults()
        );
        Box editRoot = EditWorldView.compose(editState, 1280f, 720f);
        UiRoot editUi = new UiRoot(editRoot);
        editUi.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        editUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertInstanceOf(BevelButton.class, editUi.findById("edit-world-backup")).triggerClick();
        assertEquals(1, backups.get());
        assertInstanceOf(BevelButton.class, editUi.findById("edit-world-reset-icon")).triggerClick();
        assertEquals(1, resetIcons.get());
        editState.markIconReset();
        assertFalse(editState.hasIcon().get());

        assertInstanceOf(BevelButton.class, editUi.findById("edit-world-optimize")).triggerClick();
        editUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(editUi.overlays().hasModal());
        ModalDialog optModal = assertInstanceOf(ModalDialog.class, editUi.overlays().topModal().content());
        assertNull(optModal.findById("modal-close"), "Optimize modal must not render a top-right close button");
        Checkbox eraseCb = assertInstanceOf(Checkbox.class, optModal.findById("edit-world-erase-cache"));
        eraseCb.toggle();
        BevelButton backupAndOptBtn = findButtonByLabel(optModal, EditWorldStrings.englishDefaults().optimizeBackupAndProceedLabel());
        assertNotNull(backupAndOptBtn);
        backupAndOptBtn.triggerClick();
        assertEquals("true:true", optimizeArgs.get());

        // OptimizeWorldView
        AtomicInteger optCancelled = new AtomicInteger();
        OptimizeWorldState optState = new OptimizeWorldState("Converting chunks…", optCancelled::incrementAndGet, OptimizeWorldStrings.englishDefaults("Alpine Base"));
        Box optRoot = OptimizeWorldView.compose(optState, 1280f, 720f);
        UiRoot optUi = new UiRoot(optRoot);
        optUi.setTheme(RodelThemes.DARK);
        optState.updateProgress("Upgrading…", 0.5f, 40, 10, 100, false);
        optUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect optPanelRect = optUi.findById("optimize-world-panel").bounds();
        Rect optFooterRect = optUi.findById("optimize-world-footer").bounds();
        assertTrue(
            optFooterRect.bottom() <= optPanelRect.bottom() + 0.5f,
            "OptimizeWorldView footer must stay strictly inside panel bounds"
        );
        assertInstanceOf(BevelButton.class, optUi.findById("optimize-world-cancel")).triggerClick();
        assertEquals(1, optCancelled.get());

        // BackupConfirmView
        AtomicReference<String> backupDecision = new AtomicReference<>();
        BackupConfirmState bcState = new BackupConfirmState(
            "Backup?", "Backup recommended.", "Backup & Join", "Skip", "Cancel",
            true, "Erase cache", (b, e) -> backupDecision.set(b + ":" + e), null
        );
        Box bcRoot = BackupConfirmView.compose(bcState, 1280f, 720f);
        UiRoot bcUi = new UiRoot(bcRoot);
        bcUi.setTheme(RodelThemes.DARK);
        bcUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect bcPanelRect = bcUi.findById("backup-confirm-panel").bounds();
        Rect bcFooterRect = bcUi.findById("backup-confirm-footer").bounds();
        Rect backupBtnRect = bcUi.findById("backup-confirm-backup").bounds();
        Rect skipBtnRect = bcUi.findById("backup-confirm-skip").bounds();
        Rect cancelBtnRect = bcUi.findById("backup-confirm-cancel").bounds();
        assertEquals(backupBtnRect.y(), skipBtnRect.y(), 0.5f, "BackupConfirm 3 buttons must share one row on desktop");
        assertEquals(backupBtnRect.y(), cancelBtnRect.y(), 0.5f, "BackupConfirm cancel button must sit on the same row on desktop");
        assertEquals(backupBtnRect.height(), skipBtnRect.height(), 0.5f, "BackupConfirm buttons must share equal height");
        assertEquals(backupBtnRect.height(), cancelBtnRect.height(), 0.5f, "BackupConfirm cancel button must share equal height");
        assertEquals(backupBtnRect.width(), skipBtnRect.width(), 0.5f, "BackupConfirm 3 buttons must split footer equally in thirds");
        assertEquals(backupBtnRect.width(), cancelBtnRect.width(), 0.5f, "BackupConfirm cancel button must match equal one-third width");
        assertTrue(backupBtnRect.right() < skipBtnRect.x(), "Backup button must precede skip button left-to-right");
        assertTrue(skipBtnRect.right() < cancelBtnRect.x(), "Skip button must precede cancel button left-to-right");
        assertTrue(bcFooterRect.bottom() <= bcPanelRect.bottom() + 0.5f, "BackupConfirm footer must not overflow panel bottom");
        assertTrue(bcPanelRect.bottom() - backupBtnRect.bottom() >= 13.5f, "BackupConfirm buttons must retain bottom padding inside panel");
        assertInstanceOf(Checkbox.class, bcUi.findById("backup-confirm-erase-cache")).toggle();
        assertInstanceOf(EditorialButton.class, bcUi.findById("backup-confirm-backup")).triggerClick();
        assertEquals("true:true", backupDecision.get());

        // ExperimentsView
        AtomicReference<Map<String, Boolean>> expResult = new AtomicReference<>();
        ExperimentsState expState = new ExperimentsState(
            List.of(new ExperimentsState.ExperimentOption("trade_rebalance", "Villager Trade Rebalance", "Preview villager trades", false)),
            null,
            expResult::set,
            ExperimentsStrings.englishDefaults()
        );
        Box expRoot = ExperimentsView.compose(expState, 1280f, 720f);
        UiRoot expUi = new UiRoot(expRoot);
        expUi.setTheme(RodelThemes.DARK);
        expUi.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertInstanceOf(ToggleSwitch.class, expUi.findById("experiment-toggle-trade_rebalance")).toggle();
        assertInstanceOf(EditorialButton.class, expUi.findById("experiments-done")).triggerClick();
        assertEquals(true, expResult.get().get("trade_rebalance"));
    }

    @Test
    void backupConfirmViewNeverOverflowsBottomBorderWithMultiLineCjkDescriptionsAcrossViewports() {
        TextMeasurer cjkMeasurer = new TextMeasurer() {
            @Override
            public float measureWidth(String text, FontRole role, float size) {
                float width = 0f;
                for (int i = 0; i < text.length(); i++) {
                    width += text.charAt(i) > 0x7F ? size : size * 0.55f;
                }
                return width;
            }

            @Override
            public float lineHeight(FontRole role, float size) {
                return size * 1.25f;
            }
        };

        String experimentalWarning = "此世界使用了实验性设置，这些设置可能会在未来停止运作。我们无法保证此世界能正常加载或运作。务必谨慎！";
        String[] descriptions = {
            experimentalWarning,
            experimentalWarning + "\n" + experimentalWarning + experimentalWarning
        };
        float[][] viewports = {{1280f, 720f}, {960f, 540f}, {480f, 640f}};

        for (String description : descriptions) {
            for (boolean promptErase : new boolean[] {false, true}) {
                for (float[] viewport : viewports) {
                    BackupConfirmState state = new BackupConfirmState(
                        "你确定要加载此世界吗？",
                        description,
                        "创建备份并加载",
                        "我知道我在做什么！",
                        "取消",
                        promptErase,
                        "清除缓存数据",
                        null,
                        null
                    );
                    Box root = BackupConfirmView.compose(state, viewport[0], viewport[1]);
                    UiRoot ui = new UiRoot(root);
                    ui.setTheme(RodelThemes.DARK);
                    RecordingCanvas canvas = new RecordingCanvas();
                    ui.render(canvas, viewport[0], viewport[1], 0.016f, cjkMeasurer);

                    Rect panel = ui.findById("backup-confirm-panel").bounds();
                    Rect body = ui.findById("backup-confirm-body").bounds();
                    Rect footer = ui.findById("backup-confirm-footer").bounds();
                    Rect backupBtn = ui.findById("backup-confirm-backup").bounds();
                    Rect skipBtn = ui.findById("backup-confirm-skip").bounds();
                    Rect cancelBtn = ui.findById("backup-confirm-cancel").bounds();

                    assertEquals(panel.bottom(), footer.bottom(), 0.5f, "Footer bottom must flush-align with panel bottom");
                    assertTrue(body.bottom() <= footer.y() + 1.5f, "Body must never overlap footer");
                    assertTrue(panel.bottom() - backupBtn.bottom() >= 13.5f, "Backup button must sit inside panel with 14px bottom padding");
                    assertTrue(panel.bottom() - skipBtn.bottom() >= 13.5f, "Skip button must sit inside panel with 14px bottom padding");
                    assertTrue(panel.bottom() - cancelBtn.bottom() >= 13.5f, "Cancel button must sit inside panel with 14px bottom padding");
                    if (viewport[0] >= 640f) {
                        assertEquals(backupBtn.y(), cancelBtn.y(), 0.5f, "Desktop viewport keeps all 3 buttons on one row");
                    } else {
                        assertTrue(cancelBtn.y() > backupBtn.bottom(), "Compact viewport stacks cancel button cleanly below primary row");
                    }
                }
            }
        }
    }
}
