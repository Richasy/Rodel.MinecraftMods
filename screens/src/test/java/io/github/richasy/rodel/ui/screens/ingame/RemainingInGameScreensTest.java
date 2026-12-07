package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java verification covering all 14 remaining in-game screens (Groups 1–3) across Dark,
 * Light, and High-Contrast themes, asserting strict 0px architectural corners, High-Contrast
 * purity (zero blur, reveal, or GPU ornament payloads), and live MVVM state transitions.
 */
final class RemainingInGameScreensTest {
    private static final float VP_W = 1280f;
    private static final float VP_H = 720f;

    private static void assertAllThemesClean(UiNode<?> root, String label, boolean expectsOrnament) {
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VP_W, VP_H, 0.016f, TextMeasurer.MONOSPACE_TEST);

            assertFalse(canvas.commands().isEmpty(), label + " emitted no commands in " + theme.mode());
            for (DrawCommand cmd : canvas.commands()) {
                if (cmd instanceof DrawCommand.Surface s) {
                    assertEquals(0f, s.cornerRadius(), 1e-4f, label + " rounded Surface in " + theme.mode());
                } else if (cmd instanceof DrawCommand.Shadow s) {
                    assertEquals(0f, s.cornerRadius(), 1e-4f, label + " rounded Shadow in " + theme.mode());
                } else if (cmd instanceof DrawCommand.Acrylic a) {
                    assertEquals(0f, a.cornerRadius(), 1e-4f, label + " rounded Acrylic in " + theme.mode());
                } else if (cmd instanceof DrawCommand.Reveal r) {
                    assertEquals(0f, r.cornerRadius(), 1e-4f, label + " rounded Reveal in " + theme.mode());
                }
            }

            long localBlurs = canvas.commands().stream().filter(DrawCommand.LocalBlur.class::isInstance).count();
            long reveals = canvas.commands().stream().filter(DrawCommand.Reveal.class::isInstance).count();
            long ornaments = canvas.commands().stream()
                .filter(cmd -> cmd instanceof DrawCommand.Custom c
                    && ContainerOrnamentPayload.EFFECT_ID.equals(c.effectId()))
                .count();

            if (theme.isHighContrast()) {
                assertEquals(0L, localBlurs, label + " must not emit LocalBlur in High-Contrast");
                assertEquals(0L, reveals, label + " must not emit Reveal in High-Contrast");
                assertEquals(0L, ornaments, label + " must not emit ornament shader in High-Contrast");
            } else {
                assertTrue(localBlurs >= 1L, label + " must emit LocalBlur in " + theme.mode());
                if (expectsOrnament) {
                    assertTrue(ornaments >= 1L, label + " must emit ornament motif in " + theme.mode());
                }
            }
        }
    }

    @Test
    void gameModeSwitcherRendersAllThemesAndTracksSelection() {
        AtomicReference<GameModeSwitcherState.ModeId> committed = new AtomicReference<>();
        GameModeSwitcherState state = new GameModeSwitcherState(
            List.of(
                new GameModeSwitcherState.ModeOption(GameModeSwitcherState.ModeId.CREATIVE, "Creative", "1", true),
                new GameModeSwitcherState.ModeOption(GameModeSwitcherState.ModeId.SURVIVAL, "Survival", "2", false),
                new GameModeSwitcherState.ModeOption(GameModeSwitcherState.ModeId.ADVENTURE, "Adventure", "3", false),
                new GameModeSwitcherState.ModeOption(GameModeSwitcherState.ModeId.SPECTATOR, "Spectator", "4", false)
            ),
            GameModeSwitcherState.ModeId.SURVIVAL,
            new GameModeSwitcherState.Strings("F3 + F4", "Current", "F4", "Cycle mode", "Release F3 to switch"),
            m -> {},
            committed::set
        );
        GameModeSwitcherView view = new GameModeSwitcherView(state);
        assertAllThemesClean(view.root(), "GameModeSwitcher", true);

        state.notifyCommit(GameModeSwitcherState.ModeId.SPECTATOR);
        assertEquals(GameModeSwitcherState.ModeId.SPECTATOR, committed.get());
        assertEquals(GameModeSwitcherState.ModeId.SPECTATOR, state.selectedMode());
    }

    @Test
    void debugOptionsRendersAllThemesAndFiltersEntries() {
        AtomicReference<String> lastProfile = new AtomicReference<>();
        AtomicReference<DebugOptionsState.EntryStatus> lastStatus = new AtomicReference<>();
        DebugOptionsState state = new DebugOptionsState(
            new DebugOptionsState.Strings(
                "F3 + F6",
                "Debug Options",
                "Configure F3 overlay entries",
                "Search debug entries…",
                "All",
                "Always On",
                "In Overlay",
                "Never",
                "Disabled by server",
                "Done",
                "%d / %d active",
                "No Matching Debug Entries",
                "Try another filter."
            ),
            List.of(
                new DebugOptionsState.ProfileOption("default", "Default", true),
                new DebugOptionsState.ProfileOption("performance", "Performance", false)
            ),
            List.of(
                new DebugOptionsState.DebugEntryItem("fps", "FPS", "minecraft", "screen", "Screen", DebugOptionsState.EntryStatus.ALWAYS_ON, true),
                new DebugOptionsState.DebugEntryItem("coords", "Coordinates", "minecraft", "world", "World", DebugOptionsState.EntryStatus.IN_OVERLAY, true),
                new DebugOptionsState.DebugEntryItem("biome", "Biome", "minecraft", "world", "World", DebugOptionsState.EntryStatus.NEVER, false)
            ),
            lastProfile::set,
            (id, st) -> lastStatus.set(st),
            () -> {}
        );
        DebugOptionsView view = new DebugOptionsView(state);
        assertAllThemesClean(view.root(), "DebugOptions", true);

        assertEquals(2, state.countEnabled());
        state.setSearchQuery("fps");
        state.setStatusFilter(DebugOptionsState.StatusFilter.ALWAYS_ON);
        view.refreshFromState();
        assertAllThemesClean(view.root(), "DebugOptionsFiltered", true);

        state.selectProfile("performance");
        state.setEntryStatus("coords", DebugOptionsState.EntryStatus.ALWAYS_ON);
        assertEquals("performance", lastProfile.get());
        assertEquals(DebugOptionsState.EntryStatus.ALWAYS_ON, lastStatus.get());
    }

    @Test
    void bookViewAndLecternRenderAllThemesAndHandlePageTurnsAndLinks() {
        AtomicInteger clickedSpan = new AtomicInteger(-1);
        AtomicBoolean tookBook = new AtomicBoolean(false);
        BookViewState.Strings strings = new BookViewState.Strings(
            "Lectern",
            "Chronicle of Redstone",
            "Previous",
            "Next",
            "Done",
            "Take Book",
            "This page is blank.",
            "Page %d of %d"
        );
        List<BookViewState.TextLine> lines = List.of(
            new BookViewState.TextLine(List.of(
                new BookViewState.TextSpan("Chapter I: ", null, true, false, false, false, -1),
                new BookViewState.TextSpan("Click to jump", 0x1D6FA5, false, false, true, false, 0)
            ))
        );
        BookViewState state = new BookViewState(
            strings,
            true,
            true,
            0,
            3,
            lines,
            () -> {},
            () -> {},
            clickedSpan::set,
            () -> tookBook.set(true),
            () -> {}
        );
        BookViewView view = new BookViewView(state);
        assertAllThemesClean(view.root(), "LecternBookView", true);

        state.updatePage(1, 3, lines);
        view.syncFromState();
        assertEquals(1, state.currentPage());
        assertEquals("Page 2 of 3", state.pageIndicatorText());
        assertEquals(1, state.lastTurnDirection());

        state.clickSpan(0);
        state.takeBook();
        assertEquals(0, clickedSpan.get());
        assertTrue(tookBook.get());
    }

    @Test
    void bookEditAndBookSignRenderAllThemesAndValidateState() {
        AtomicReference<String> edited = new AtomicReference<>("");
        BookEditState editState = new BookEditState(
            new BookEditState.Strings(
                "Book and Quill",
                "Edit Book",
                "Write on this page…",
                "Previous",
                "Next",
                "New Page",
                "Sign",
                "Done",
                "Page %d of %d",
                "%d / %d"
            ),
            0,
            1,
            "Hello Rodel UI",
            edited::set,
            () -> {},
            () -> {},
            () -> {},
            () -> {}
        );
        BookEditView editView = new BookEditView(editState);
        assertAllThemesClean(editView.root(), "BookEdit", true);
        assertTrue(editState.willAppendNewPage());
        editState.updateText("Updated folio text");
        assertEquals("Updated folio text", edited.get());

        AtomicReference<String> signedTitle = new AtomicReference<>();
        BookSignState signState = new BookSignState(
            new BookSignState.Strings(
                "Finalize Book",
                "Sign Book",
                "Enter Book Title",
                "Title…",
                "by Steve",
                "3 pages",
                "Permanent Action",
                "Once signed, the book can no longer be edited.",
                "Sign and Close",
                "Cancel"
            ),
            "",
            signedTitle::set,
            () -> {}
        );
        BookSignView signView = new BookSignView(signState);
        assertAllThemesClean(signView.root(), "BookSign", true);
        assertFalse(signState.canFinalize());
        signState.setBookTitle("Architect Log");
        assertTrue(signState.canFinalize());
        signState.signAndClose();
        assertEquals("Architect Log", signedTitle.get());
    }

    @Test
    void signAndHangingSignRenderAllThirteenWoodTypesAcrossThemes() {
        String[] woodTypes = {
            "oak", "spruce", "birch", "acacia", "cherry", "jungle", "dark_oak",
            "pale_oak", "poplar", "crimson", "warped", "mangrove", "bamboo"
        };
        SignEditState.Strings strings = new SignEditState.Strings(
            "Hanging Sign",
            "Edit Sign Message",
            "Cherry",
            "Front",
            "Glowing",
            "Line %d",
            "Empty line…",
            "Done"
        );
        for (int i = 0; i < woodTypes.length; i++) {
            String wood = woodTypes[i];
            boolean hanging = (i % 2) == 1;
            SignEditState state = new SignEditState(
                strings,
                wood,
                hanging,
                i % 3 == 0,
                0xFF222222,
                new String[] {"Rodel Station", "Platform " + (i + 1), wood, ""},
                (idx, text) -> {},
                idx -> 0.45,
                () -> {}
            );
            SignEditView view = new SignEditView(state);
            assertAllThemesClean(view.root(), "Sign_" + wood + (hanging ? "_Hanging" : ""), true);
        }
    }

    @Test
    void commandBlockAndMinecartRenderAllThemesWithSuggestions() {
        AtomicInteger clickedSuggestion = new AtomicInteger(-1);
        CommandBlockState.Strings strings = new CommandBlockState.Strings(
            "Command Block",
            "Set Console Command",
            "Console Command",
            "Enter a command…",
            "Previous Output",
            "No previous output",
            "Track Output",
            "Mode",
            "Impulse",
            "Chain",
            "Repeat",
            "Condition",
            "Unconditional",
            "Conditional",
            "Redstone",
            "Needs Redstone",
            "Always Active",
            "Done",
            "Cancel"
        );
        CommandBlockState blockState = new CommandBlockState(
            strings,
            false,
            "/gamemode creative @p",
            "[12:00:00] Set own game mode to Creative Mode",
            true,
            CommandBlockState.BlockMode.REPEAT,
            true,
            true,
            cmd -> {},
            track -> {},
            mode -> {},
            cond -> {},
            auto -> {},
            clickedSuggestion::set,
            () -> {},
            () -> {}
        );
        blockState.updateAutocomplete(
            List.of(
                new CommandBlockState.SuggestionItem("creative", "Creative Mode", true),
                new CommandBlockState.SuggestionItem("survival", "Survival Mode", false)
            ),
            List.of()
        );
        CommandBlockView blockView = new CommandBlockView(blockState);
        blockView.syncFromState();
        assertAllThemesClean(blockView.root(), "CommandBlock", true);

        blockState.clickSuggestion(0);
        assertEquals(0, clickedSuggestion.get());

        CommandBlockState minecartState = new CommandBlockState(
            strings,
            true,
            "/say All aboard!",
            "",
            false,
            CommandBlockState.BlockMode.IMPULSE,
            false,
            false,
            cmd -> {},
            track -> {},
            mode -> {},
            cond -> {},
            auto -> {},
            idx -> {},
            () -> {},
            () -> {}
        );
        CommandBlockView minecartView = new CommandBlockView(minecartState);
        assertAllThemesClean(minecartView.root(), "MinecartCommandBlock", true);
    }

    @Test
    void structureJigsawTestAndTestInstanceBlocksRenderAllThemes() {
        // Structure Block across all 4 modes.
        StructureBlockState structState = new StructureBlockState(
            new StructureBlockState.Strings(
                "Structure Block", "Structure Block",
                "Save", "Load", "Corner", "Data",
                "Structure Name", "Custom Data Tag",
                "Relative Position", "Structure Size", "Detect",
                "Rotation", "Mirror", "Integrity", "Seed",
                "Include Entities", "Strict", "Show Invisible Blocks", "Show Bounding Box",
                "Save", "Load", "Done", "Cancel"
            ),
            StructureBlockState.Mode.SAVE,
            "rodel:bridge_arch",
            "chest_loot",
            "0", "1", "0",
            "16", "12", "16",
            StructureBlockState.RotationMode.DEG_90,
            StructureBlockState.MirrorMode.LEFT_RIGHT,
            "1.0",
            "42",
            true,
            false,
            true,
            true,
            m -> {},
            () -> {},
            () -> {},
            () -> {},
            () -> {},
            () -> {}
        );
        StructureBlockView structView = new StructureBlockView(structState);
        for (StructureBlockState.Mode mode : StructureBlockState.Mode.values()) {
            structState.setMode(mode);
            structView.rebuildModeBody();
            assertAllThemesClean(structView.root(), "StructureBlock_" + mode, true);
        }

        // Jigsaw Block with identifier validation.
        JigsawBlockState jigsawState = new JigsawBlockState(
            new JigsawBlockState.Strings(
                "Jigsaw Block", "Jigsaw Block",
                "Target Pool", "Name", "Target Name", "Turns Into",
                "Selection Priority", "Selection priority tooltip",
                "Placement Priority", "Placement priority tooltip",
                "Joint Type", "Rollable", "Aligned",
                "Levels", "Keep Jigsaws", "Generate",
                "Invalid identifier", "Done", "Cancel"
            ),
            true,
            "minecraft:village/plains/houses",
            "minecraft:building_entrance",
            "minecraft:street_connector",
            "minecraft:oak_planks",
            "1",
            "2",
            JigsawBlockState.JointMode.ROLLABLE,
            4,
            true,
            s -> s != null && !s.isBlank() && !s.contains(" "),
            () -> {},
            () -> {},
            () -> {}
        );
        JigsawBlockView jigsawView = new JigsawBlockView(jigsawState);
        assertAllThemesClean(jigsawView.root(), "JigsawBlock", true);
        assertTrue(jigsawState.allIdentifiersValid());
        jigsawState.setPool("bad pool id");
        assertFalse(jigsawState.allIdentifiersValid());

        // Test Block across START (no message) and FAIL (shows message).
        TestBlockState testState = new TestBlockState(
            new TestBlockState.Strings(
                "GameTest Trigger", "Test Block", "Mode", "Message", "Message…", "Done", "Cancel"
            ),
            List.of(
                new TestBlockState.ModeOption(TestBlockState.Mode.START, "Start", "Triggers a redstone pulse when test begins."),
                new TestBlockState.ModeOption(TestBlockState.Mode.LOG, "Log", "Logs a message when powered."),
                new TestBlockState.ModeOption(TestBlockState.Mode.FAIL, "Fail", "Fails the running test with a message."),
                new TestBlockState.ModeOption(TestBlockState.Mode.ACCEPT, "Accept", "Completes the running test.")
            ),
            TestBlockState.Mode.START,
            "Redstone gate opened",
            m -> {},
            () -> {},
            () -> {}
        );
        TestBlockView testView = new TestBlockView(testState);
        assertFalse(testState.showsMessageField());
        assertAllThemesClean(testView.root(), "TestBlock_START", true);
        testState.setMode(TestBlockState.Mode.FAIL);
        assertTrue(testState.showsMessageField());
        assertAllThemesClean(testView.root(), "TestBlock_FAIL", true);

        // Test Instance Block with status/size sync and rotation gating.
        TestInstanceBlockState instState = new TestInstanceBlockState(
            new TestInstanceBlockState.Strings(
                "GameTest Instance", "Test Instance Block",
                "Test ID", "minecraft:always_pass",
                "Instance Status", "Waiting…",
                "Size", "Rotation", "Include Entities",
                "Reset", "Save", "Export", "Run",
                "Done", "Cancel"
            ),
            true,
            "minecraft:always_pass",
            true,
            "Test ready (5×5×5)",
            "5", "5", "5",
            TestInstanceBlockState.RotationMode.DEG_0,
            true,
            id -> {},
            () -> {},
            () -> {},
            () -> {},
            () -> {},
            () -> {},
            () -> {}
        );
        TestInstanceBlockView instView = new TestInstanceBlockView(instState, s -> s != null && s.contains(":"));
        assertTrue(instState.canSaveOrExport());
        assertAllThemesClean(instView.root(), "TestInstanceBlock", true);
        instState.setRotation(TestInstanceBlockState.RotationMode.DEG_90);
        assertFalse(instState.canSaveOrExport());
        instState.updateStatus("Failed: expected redstone lamp lit", true);
        instView.syncStatusAndSize();
        assertAllThemesClean(instView.root(), "TestInstanceBlock_Error", true);
    }
}
