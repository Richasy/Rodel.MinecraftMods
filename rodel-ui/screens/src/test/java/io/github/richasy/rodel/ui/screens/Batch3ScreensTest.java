package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.FriendEntryModel;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.LoadState;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.RequestEntryModel;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayView;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState.PlayerModel;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsView;
import io.github.richasy.rodel.ui.screens.system.CodeOfConductState;
import io.github.richasy.rodel.ui.screens.system.CodeOfConductView;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogState;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.ActionItem;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.BooleanField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.DialogKind;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.InlineLink;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.ItemBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.NumberRangeField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.OptionChoice;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.PlainMessageBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.SingleOptionField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.TextField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogView;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java behavioral, theme, and zero-hex verification for all Batch 3 Social &amp; Server Dialog screens.
 */
final class Batch3ScreensTest {
    private static final Pattern HEX_COLOR_LITERAL = Pattern.compile("0[xX][0-9a-fA-F]{6,8}");
    private static final Pattern NON_ZERO_CORNER_RADIUS = Pattern.compile("\\.cornerRadius\\(\\s*[1-9]");

    private static void assertAllDrawCommandsSharpCorners(RecordingCanvas canvas, String context) {
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, context + " emitted rounded Surface: " + s);
            } else if (cmd instanceof DrawCommand.Shadow s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, context + " emitted rounded Shadow: " + s);
            } else if (cmd instanceof DrawCommand.Acrylic a) {
                assertEquals(0f, a.cornerRadius(), 1e-4f, context + " emitted rounded Acrylic: " + a);
            } else if (cmd instanceof DrawCommand.Reveal r) {
                assertEquals(0f, r.cornerRadius(), 1e-4f, context + " emitted rounded Reveal: " + r);
            }
        }
    }

    private static String themeLabel(UiTheme theme) {
        if (theme.isHighContrast()) {
            return "HC";
        }
        return theme.isLight() ? "LIGHT" : "DARK";
    }

    private static void clickCenter(UiRoot ui, UiNode<?> node) {
        assertNotNull(node, "Target node must not be null");
        Rect b = node.transformedBounds();
        assertFalse(b.isEmpty(), "Expected non-empty bounds for node " + node.id());
        float cx = b.x() + b.width() * 0.5f;
        float cy = b.y() + b.height() * 0.5f;
        ui.pointerMoved(cx, cy);
        ui.pointerDown(cx, cy, 0);
        ui.pointerUp(cx, cy, 0);
    }

    @Test
    void codeOfConductViewScrollsDocumentTogglesCheckboxAndFiresActions() {
        AtomicInteger ack = new AtomicInteger();
        AtomicInteger disc = new AtomicInteger();

        CodeOfConductState state = new CodeOfConductState(
            "Server Guidelines",
            "Server Code of Conduct",
            "Alpine SMP",
            "1. Be respectful to all players.\n2. No griefing or unauthorized modifications.\n3. Keep chat welcoming for everyone.",
            "Don't show this again for this server",
            false,
            "Acknowledge",
            "Disconnect",
            ack::incrementAndGet,
            disc::incrementAndGet
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = CodeOfConductView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            CodeOfConductView.playEntrance(root, ui.motion(), true, true);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertAllDrawCommandsSharpCorners(canvas, "CodeOfConductView(" + themeLabel(theme) + ")");
            assertNotNull(ui.findById("coc-document-well"));
            assertNotNull(ui.findById("coc-server-badge"));
        }

        Box root = CodeOfConductView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        CodeOfConductView.playEntrance(root, ui.motion(), true, true);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertFalse(state.isStopShowing());
        clickCenter(ui, ui.findById("coc-checkbox"));
        assertTrue(state.isStopShowing());

        clickCenter(ui, ui.findById("coc-acknowledge"));
        clickCenter(ui, ui.findById("coc-disconnect"));
        assertEquals(1, ack.get());
        assertEquals(1, disc.get());
    }

    @Test
    void confirmDialogSupportsInlinePrivacyLinksForFriendsListConfirm() {
        AtomicInteger linkClicks = new AtomicInteger();
        AtomicInteger confirms = new AtomicInteger();

        ConfirmDialogState state = new ConfirmDialogState(
            IconId.PEOPLE,
            "Friends Privacy",
            "Turn on Friends List?",
            "When enabled, your Minecraft friends can see when you are online. Review your account privacy settings at any time.",
            List.of(new ConfirmDialogState.LinkAction("xbox", "Account Privacy Settings", linkClicks::incrementAndGet)),
            ConfirmDialogState.NoticeTone.INFO,
            null,
            null,
            null,
            false,
            "Turn On",
            "Cancel",
            false,
            true,
            0,
            confirms::incrementAndGet,
            () -> {}
        );

        Box root = ConfirmDialogView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        ConfirmDialogView.playEntrance(root, ui.motion(), true, true);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        clickCenter(ui, ui.findById("confirm-link-xbox"));
        clickCenter(ui, ui.findById("confirm-accept"));
        assertEquals(1, linkClicks.get());
        assertEquals(1, confirms.get());
    }

    @Test
    void friendsOverlaySwitchesTabsFiresFriendAndPendingActionsAcrossThemes() {
        AtomicReference<String> sentName = new AtomicReference<>("");
        AtomicReference<String> removedId = new AtomicReference<>("");
        AtomicReference<String> acceptedId = new AtomicReference<>("");
        AtomicReference<String> declinedId = new AtomicReference<>("");
        AtomicReference<String> revokedId = new AtomicReference<>("");
        AtomicInteger copied = new AtomicInteger();
        AtomicInteger managed = new AtomicInteger();

        FriendsOverlayState state = new FriendsOverlayState(
            FriendsOverlayState.Strings.englishDefaults(),
            "BuilderAlex",
            LoadState.READY,
            null,
            List.of(
                new FriendEntryModel("f1", "NordicSteve", true, "Playing on Server", 1, false),
                new FriendEntryModel("f2", "CraftyKai", false, "Offline", 5, false)
            ),
            List.of(new RequestEntryModel("in1", "EmeraldAri", false)),
            List.of(new RequestEntryModel("out1", "RedstoneNoor", false)),
            sentName::set,
            copied::incrementAndGet,
            removedId::set,
            acceptedId::set,
            declinedId::set,
            revokedId::set,
            managed::incrementAndGet,
            () -> {}
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = FriendsOverlayView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            FriendsOverlayView.playEntrance(root, ui.motion(), true, true);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertAllDrawCommandsSharpCorners(canvas, "FriendsOverlayView(" + themeLabel(theme) + ")");
            assertNotNull(ui.findById("friends-online-group"));
            assertNotNull(ui.findById("friends-offline-group"));
        }

        Box root = FriendsOverlayView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        FriendsOverlayView.playEntrance(root, ui.motion(), true, true);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        TextInput addInput = assertInstanceOf(TextInput.class, ui.findById("friends-add-input"));
        addInput.text("DiamondZuri");
        state.setAddFriendInput("DiamondZuri");
        clickCenter(ui, ui.findById("friends-add-btn"));
        assertEquals("DiamondZuri", sentName.get());

        clickCenter(ui, ui.findById("friends-copy-self-btn"));
        clickCenter(ui, ui.findById("friends-account-btn"));
        clickCenter(ui, ui.findById("friends-remove-f1"));
        assertEquals(1, copied.get());
        assertEquals(1, managed.get());
        assertEquals("f1", removedId.get());

        // Switch to Pending tab and test Accept, Decline, and Revoke
        state.setTab(FriendsOverlayState.Tab.PENDING);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("friends-incoming-group"));
        assertNotNull(ui.findById("friends-outgoing-group"));
        clickCenter(ui, ui.findById("friends-accept-in1"));
        clickCenter(ui, ui.findById("friends-decline-in1"));
        clickCenter(ui, ui.findById("friends-revoke-out1"));
        assertEquals("in1", acceptedId.get());
        assertEquals("in1", declinedId.get());
        assertEquals("out1", revokedId.get());
    }

    @Test
    void socialInteractionsFiltersTabsSearchAndTriggersHideAndReport() {
        AtomicReference<String> toggledHide = new AtomicReference<>("");
        AtomicReference<String> reported = new AtomicReference<>("");
        AtomicInteger manageBlocked = new AtomicInteger();

        SocialInteractionsState state = new SocialInteractionsState(
            SocialInteractionsState.Strings.englishDefaults(),
            "Alpine SMP | 3 players",
            List.of(
                new PlayerModel("p1", "BuilderAlex", true, false, false, true, false, false, "Disabled", "Online"),
                new PlayerModel("p2", "NordicSteve", true, false, false, false, true, true, null, "Online"),
                new PlayerModel("p3", "HiddenKai", true, true, false, false, false, true, null, "Hidden"),
                new PlayerModel("p4", "BlockedNoor", false, false, true, false, false, true, null, "Blocked (Offline)")
            ),
            toggledHide::set,
            reported::set,
            manageBlocked::incrementAndGet,
            () -> {}
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = SocialInteractionsView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            SocialInteractionsView.playEntrance(root, ui.motion(), true, true);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertAllDrawCommandsSharpCorners(canvas, "SocialInteractionsView(" + themeLabel(theme) + ")");
            assertNotNull(ui.findById("social-players-card"));
        }

        Box root = SocialInteractionsView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        SocialInteractionsView.playEntrance(root, ui.motion(), true, true);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertNull(ui.findById("social-toggle-hide-p1"), "Self row must omit mute/report actions");
        clickCenter(ui, ui.findById("social-toggle-hide-p2"));
        clickCenter(ui, ui.findById("social-report-p2"));
        clickCenter(ui, ui.findById("social-manage-blocked-btn"));
        assertEquals("p2", toggledHide.get());
        assertEquals("p2", reported.get());
        assertEquals(1, manageBlocked.get());

        // Tab filtering & live search
        state.setTab(SocialInteractionsState.Tab.HIDDEN);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("social-row-p3"));
        assertNull(ui.findById("social-row-p2"));

        state.setTab(SocialInteractionsState.Tab.ALL);
        state.setSearchQuery("nordic");
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("social-row-p2"));
        assertNull(ui.findById("social-row-p3"));
    }

    @Test
    void serverDialogRendersAllBodiesInputsMultiColumnActionsAndWarningButton() {
        AtomicInteger warningClicks = new AtomicInteger();
        AtomicInteger actionClicks = new AtomicInteger();
        AtomicInteger footerClicks = new AtomicInteger();
        AtomicInteger linkClicks = new AtomicInteger();
        AtomicInteger escClicks = new AtomicInteger();

        ServerDialogState state = new ServerDialogState(
            DialogKind.MULTI_ACTION,
            IconId.SERVER,
            "Server Menu",
            "Configure Skyblock Island",
            "About server custom screens",
            true,
            List.of(
                new PlainMessageBlock(
                    "intro",
                    "Adjust your island preferences and starter kit before teleporting.",
                    List.of(new InlineLink("rules", "Island Rules", linkClicks::incrementAndGet))
                ),
                new ItemBlock(
                    "kit",
                    "minecraft:diamond_pickaxe",
                    "Starter Pickaxe",
                    3,
                    true,
                    "Starter Pickaxe",
                    "Includes Efficiency II for your first cobblestone generator.",
                    List.of()
                )
            ),
            List.of(
                new BooleanField("pvp", "Allow Visitors PvP", false),
                new NumberRangeField("radius", "Border Radius", 0.5, 0.1, v -> "Radius: " + Math.round(v * 100) + "m"),
                new SingleOptionField(
                    "biome",
                    "Starting Biome",
                    true,
                    List.of(
                        new OptionChoice("plains", "Plains"),
                        new OptionChoice("taiga", "Taiga"),
                        new OptionChoice("cherry", "Cherry")
                    ),
                    "taiga"
                ),
                new TextField("motd", "Island Welcome Message", true, "Welcome home!", 64, false)
            ),
            List.of(
                new ActionItem("spawn", "Teleport Spawn", "Return to island hub", false, actionClicks::incrementAndGet),
                new ActionItem("shop", "Open Market", "Browse player shops", false, actionClicks::incrementAndGet),
                new ActionItem("quests", "Daily Quests", null, false, actionClicks::incrementAndGet)
            ),
            2,
            List.of(new ActionItem("close", "Save & Close", null, true, footerClicks::incrementAndGet)),
            warningClicks::incrementAndGet,
            escClicks::incrementAndGet
        );

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            Box root = ServerDialogView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            ServerDialogView.playEntrance(root, ui.motion(), true, true);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertAllDrawCommandsSharpCorners(canvas, "ServerDialogView(" + themeLabel(theme) + ")");
            assertNotNull(ui.findById("server-dialog-panel"));
            assertNotNull(ui.findById("server-dialog-warning"));
            assertTrue(
                canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Custom c && ItemIconNode.EFFECT_ID.equals(c.effectId())
                ),
                "Expected ItemBody to render real 3D ItemIconNode effect"
            );
        }

        Box root = ServerDialogView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        ServerDialogView.registerShortcuts(ui, state);
        ServerDialogView.playEntrance(root, ui.motion(), true, true);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Interact with Boolean toggle, TextInput, inline link, body action, footer action, warning button, and Esc
        ToggleSwitch pvpToggle = assertInstanceOf(ToggleSwitch.class, ui.findById("dialog-input-pvp"));
        assertFalse(state.booleanValue("pvp"));
        clickCenter(ui, pvpToggle);
        assertTrue(state.booleanValue("pvp"));

        Slider radiusSlider = assertInstanceOf(Slider.class, ui.findById("dialog-input-radius"));
        assertEquals(0.5, radiusSlider.value(), 0.01);

        assertInstanceOf(TextInput.class, ui.findById("dialog-input-motd"));
        assertEquals("Welcome home!", state.textValue("motd"));

        clickCenter(ui, ui.findById("dialog-link-rules"));
        clickCenter(ui, ui.findById("dialog-action-spawn"));
        // WinUI ContentDialog rule: single footer button occupies the exact right half column.
        Rect footerRect = ui.findById("server-dialog-footer").bounds();
        Rect closeBtnRect = ui.findById("dialog-footer-close").bounds();
        float expectedHalfW = (footerRect.width() - 40f - 10f) * 0.5f;
        assertEquals(expectedHalfW, closeBtnRect.width(), 1.5f, "Single dialog footer button must take exact half width");
        assertEquals(footerRect.right() - 20f, closeBtnRect.right(), 1.5f, "Single dialog footer button must align to right half");
        clickCenter(ui, ui.findById("dialog-footer-close"));
        clickCenter(ui, ui.findById("server-dialog-warning"));
        ui.keyDown(KeyCode.ESCAPE, 0);

        assertEquals(1, linkClicks.get());
        assertEquals(1, actionClicks.get());
        assertEquals(1, footerClicks.get());
        assertEquals(1, warningClicks.get());
        assertEquals(1, escClicks.get());
    }

    @Test
    void waitingForResponseStatusProgressCountdownSyncsVisibilityAndLabel() {
        AtomicInteger backs = new AtomicInteger();
        StatusProgressState state = new StatusProgressState(
            IconId.SYNC,
            "Server Response",
            "Waiting for server",
            null,
            "Waiting for the server to finish processing your request",
            StatusProgressState.Mode.INDETERMINATE,
            0f,
            false,
            "Back",
            false,
            null,
            true,
            backs::incrementAndGet
        );

        Box root = StatusProgressView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        StatusProgressView.registerShortcuts(ui, state);
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.findById("status-progress-footer").isVisible());

        // 1s reveal (disabled countdown)
        state.updateAction(true, false, "Back (4)", "");
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("status-progress-footer").isVisible());
        ui.keyDown(KeyCode.ESCAPE, 0);
        assertEquals(0, backs.get(), "Escape must stay blocked while countdown is active");

        // 5s unlock
        state.updateAction(true, true, "Back", "");
        ui.render(new RecordingCanvas(), 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect spFooterRect = ui.findById("status-progress-footer").bounds();
        Rect spActionRect = ui.findById("status-progress-action").bounds();
        float spExpectedHalfW = (spFooterRect.width() - 40f - 10f) * 0.5f;
        assertEquals(spExpectedHalfW, spActionRect.width(), 1.5f, "StatusProgress single footer button must take exact half width");
        assertEquals(spFooterRect.right() - 20f, spActionRect.right(), 1.5f, "StatusProgress single footer button must align to right half");
        clickCenter(ui, ui.findById("status-progress-action"));
        assertEquals(1, backs.get());
    }

    @Test
    void socialAndSystemBatch3SourcesContainZeroHardcodedHexColors() throws Exception {
        Path socialDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens", "social");
        Path systemDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens", "system");
        for (Path dir : List.of(socialDir, systemDir)) {
            assertTrue(Files.isDirectory(dir), "Expected directory " + dir);
            try (Stream<Path> paths = Files.walk(dir)) {
                List<Path> javaFiles = paths.filter(p -> p.toString().endsWith(".java")).toList();
                assertFalse(javaFiles.isEmpty());
                for (Path file : javaFiles) {
                    String content = Files.readString(file);
                    assertFalse(
                        HEX_COLOR_LITERAL.matcher(content).find(),
                        "Found forbidden hardcoded hex color literal in " + file
                    );
                }
            }
        }
    }

    @Test
    void allScreensSourcesEnforceZeroHardcodedNonZeroCornerRadius() throws Exception {
        Path screensDir = Path.of("src", "main", "java", "io", "github", "richasy", "rodel", "ui", "screens");
        assertTrue(Files.isDirectory(screensDir), "Expected directory " + screensDir);
        try (Stream<Path> paths = Files.walk(screensDir)) {
            List<Path> javaFiles = paths.filter(p -> p.toString().endsWith(".java")).toList();
            assertFalse(javaFiles.isEmpty());
            for (Path file : javaFiles) {
                String content = Files.readString(file);
                assertFalse(
                    NON_ZERO_CORNER_RADIUS.matcher(content).find(),
                    "Found forbidden hardcoded non-zero .cornerRadius(...) in " + file
                );
            }
        }
    }
}
