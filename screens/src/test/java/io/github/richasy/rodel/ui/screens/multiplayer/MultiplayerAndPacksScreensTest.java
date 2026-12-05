package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.packs.PackEntryModel;
import io.github.richasy.rodel.ui.screens.packs.PackManagerState;
import io.github.richasy.rodel.ui.screens.packs.PackManagerStrings;
import io.github.richasy.rodel.ui.screens.packs.PackManagerView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MultiplayerAndPacksScreensTest {

    private static List<ServerEntryModel> sampleServers() {
        return List.of(
            new ServerEntryModel(
                "srv_low",
                "Rodel Survival",
                "play.rodel.example:25565",
                "Welcome to Rodel SMP\nSeason 4 — RenderPearl Ready!",
                "12 / 50",
                "26.3",
                false,
                ServerEntryModel.PingState.SUCCESSFUL,
                28L,
                12,
                50,
                List.of("Alex", "Steve", "Richasy"),
                ServerEntryModel.PACK_POLICY_PROMPT,
                0,
                new TextureHandle("srv_low_icon", 64, 64),
                "survival smp rodel"
            ),
            new ServerEntryModel(
                "srv_med",
                "Creative Builders",
                "build.example.net",
                "Plot world with WorldEdit",
                "4 / 20",
                "26.3",
                false,
                ServerEntryModel.PingState.SUCCESSFUL,
                110L,
                4,
                20,
                List.of(),
                ServerEntryModel.PACK_POLICY_ENABLED,
                1,
                null,
                "creative builders"
            ),
            new ServerEntryModel(
                "srv_high",
                "Far Realm",
                "far.example.org",
                "High latency test realm",
                "2 / 100",
                "26.3",
                false,
                ServerEntryModel.PingState.SUCCESSFUL,
                240L,
                2,
                100,
                List.of(),
                ServerEntryModel.PACK_POLICY_DISABLED,
                2,
                null,
                "far high ping"
            ),
            new ServerEntryModel(
                "srv_pinging",
                "Booting Node",
                "boot.example.org",
                "",
                "",
                "",
                false,
                ServerEntryModel.PingState.PINGING,
                -1L,
                -1,
                -1,
                List.of(),
                ServerEntryModel.PACK_POLICY_PROMPT,
                3,
                null,
                "booting pinging"
            ),
            new ServerEntryModel(
                "srv_offline",
                "Offline Lab",
                "down.example.org",
                "Can't connect to server.",
                "",
                "",
                false,
                ServerEntryModel.PingState.UNREACHABLE,
                -1L,
                -1,
                -1,
                List.of(),
                ServerEntryModel.PACK_POLICY_PROMPT,
                4,
                null,
                "offline lab"
            ),
            new ServerEntryModel(
                "lan_home",
                "Living Room World",
                "192.168.1.42:54321",
                "LAN World",
                "",
                "26.3",
                true,
                ServerEntryModel.PingState.SUCCESSFUL,
                0L,
                -1,
                -1,
                List.of(),
                ServerEntryModel.PACK_POLICY_PROMPT,
                -1,
                null,
                "lan local living room"
            )
        );
    }

    private static boolean hasLeftSelectionPillInRect(RecordingCanvas canvas, Rect rowBounds) {
        return canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .map(DrawCommand.Surface::bounds)
            .anyMatch(r -> r.width() <= 4f
                && r.height() >= 14f
                && r.x() >= rowBounds.x() - 1f
                && r.x() <= rowBounds.x() + 5f
                && r.y() >= rowBounds.y()
                && r.bottom() <= rowBounds.bottom());
    }

    @Test
    void multiplayerHubRendersCleanlyAcrossThemesAndViewports() {
        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            for (float[] vp : new float[][] {{1280f, 720f}, {860f, 600f}}) {
                MultiplayerHubState state = new MultiplayerHubState(
                    sampleServers(),
                    "srv_low",
                    "play.example.com",
                    true,
                    theme.mode(),
                    null, null, null, null, null, null, null, null, null, null,
                    MultiplayerStrings.englishDefaults()
                );
                Box root = MultiplayerHubView.compose(state, vp[0], vp[1]);
                UiRoot ui = new UiRoot(root);
                ui.setTheme(theme);
                MultiplayerHubView.playEntrance(root, ui.motion(), theme.isHighContrast());

                RecordingCanvas canvas = new RecordingCanvas();
                for (int frame = 0; frame < 30; frame++) {
                    canvas.clear();
                    ui.render(canvas, vp[0], vp[1], 0.016f, TextMeasurer.MONOSPACE_TEST);
                }
                assertFalse(ui.motion().isAnimating());

                assertFalse(canvas.commands().isEmpty());
                LivingBackdropNode mpBackdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("mp-backdrop"));
                assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, mpBackdrop.style());
                assertNotNull(ui.findById("mp-header"));
                assertNotNull(ui.findById("mp-search"));
                assertNotNull(ui.findById("mp-filter-control"));
                assertInstanceOf(EditorialButton.class, ui.findById("mp-inspector-join"));
                assertTrue(ui.findById("mp-lan-scanning").isVisible());

                if (theme.isHighContrast()) {
                    assertTrue(
                        canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance),
                        "High Contrast must emit zero shadows"
                    );
                    assertTrue(
                        canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance),
                        "High Contrast must emit zero acrylic blur"
                    );
                }
            }
        }
    }

    @Test
    void multiplayerFilteringSearchAndPingBadgeTonesWorkCorrectly() {
        MultiplayerHubState state = new MultiplayerHubState(
            sampleServers(),
            "srv_low",
            "",
            true,
            ThemeMode.DARK,
            null, null, null, null, null, null, null, null, null, null,
            MultiplayerStrings.englishDefaults()
        );
        Box root = MultiplayerHubView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Verify semantic latency badge tone mapping across every state threshold.
        Badge lowBadge = assertInstanceOf(Badge.class, ui.findById("mp-server-badge-srv_low"));
        Badge medBadge = assertInstanceOf(Badge.class, ui.findById("mp-server-badge-srv_med"));
        Badge highBadge = assertInstanceOf(Badge.class, ui.findById("mp-server-badge-srv_high"));
        Badge pingingBadge = assertInstanceOf(Badge.class, ui.findById("mp-server-badge-srv_pinging"));
        Badge offlineBadge = assertInstanceOf(Badge.class, ui.findById("mp-server-badge-srv_offline"));
        Badge lanBadge = assertInstanceOf(Badge.class, ui.findById("mp-server-badge-lan_home"));

        assertEquals(Badge.Tone.SUCCESS, lowBadge.tone());
        assertEquals("28 ms", lowBadge.text());
        assertEquals(Badge.Tone.WARNING, medBadge.tone());
        assertEquals("110 ms", medBadge.text());
        assertEquals(Badge.Tone.CRITICAL, highBadge.tone());
        assertEquals("240 ms", highBadge.text());
        assertEquals(Badge.Tone.NEUTRAL, pingingBadge.tone());
        assertEquals(Badge.Tone.CRITICAL, offlineBadge.tone());
        assertEquals(Badge.Tone.INFO, lanBadge.tone());

        // Filter to LAN via SegmentedControl keyboard stepping (ALL -> SAVED -> LAN).
        @SuppressWarnings("unchecked")
        SegmentedControl<ServerFilterMode> filter = assertInstanceOf(
            SegmentedControl.class,
            ui.findById("mp-filter-control")
        );
        ui.focus(filter);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(ServerFilterMode.SAVED, state.filterMode().get());
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("mp-server-row-srv_low"));
        assertNull(ui.findById("mp-server-row-lan_home"));

        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(ServerFilterMode.LAN, state.filterMode().get());
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNull(ui.findById("mp-server-row-srv_low"));
        assertNotNull(ui.findById("mp-server-row-lan_home"));

        // Switch back to ALL and search via SearchBox.
        assertTrue(ui.keyDown(KeyCode.HOME, 0));
        assertEquals(ServerFilterMode.ALL, state.filterMode().get());

        TextInput search = assertInstanceOf(TextInput.class, ui.findById("mp-search"));
        ui.focus(search);
        for (char c : "creative".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.findById("mp-server-row-srv_med"));
        assertNull(ui.findById("mp-server-row-srv_low"));
        assertFalse(ui.findById("mp-empty-state").isVisible());

        // Unmatched query displays EmptyState.
        search.clear();
        for (char c : "zzz_unknown_server".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("mp-empty-state").isVisible());
    }

    @Test
    void multiplayerDoubleClickJoinsAndSelectionIndicatorAppearsOnlyOnSelectedRow() {
        AtomicReference<String> joinedServer = new AtomicReference<>();
        AtomicReference<String> changedPolicy = new AtomicReference<>();
        AtomicReference<Integer> reorderedDelta = new AtomicReference<>();

        MultiplayerHubState state = new MultiplayerHubState(
            sampleServers(),
            "srv_low",
            "",
            false,
            ThemeMode.DARK,
            null,
            null,
            null,
            joinedServer::set,
            null,
            null,
            null,
            null,
            (id, policy) -> changedPolicy.set(id + ":" + policy),
            (id, delta) -> reorderedDelta.set(delta),
            MultiplayerStrings.englishDefaults()
        );
        Box root = MultiplayerHubView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);

        RecordingCanvas initialCanvas = new RecordingCanvas();
        ui.render(initialCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        UiNode<?> selectedRow = ui.findById("mp-server-row-srv_low");
        UiNode<?> unselectedRow = ui.findById("mp-server-row-srv_med");
        assertNotNull(selectedRow);
        assertNotNull(unselectedRow);

        // Hover over unselected row — strict Fluent discipline: pill MUST remain strictly on selectedRow!
        Rect unselBounds = unselectedRow.bounds();
        ui.pointerMoved(unselBounds.x() + 30f, unselBounds.y() + 20f);
        RecordingCanvas hoverCanvas = new RecordingCanvas();
        ui.render(hoverCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertTrue(
            hasLeftSelectionPillInRect(hoverCanvas, selectedRow.bounds()),
            "Selected server row must render 3px left selection pill"
        );
        assertFalse(
            hasLeftSelectionPillInRect(hoverCanvas, unselBounds),
            "Hovered unselected server row must NEVER render a 3px left selection pill"
        );

        // Double-click unselected row: selects AND immediately invokes onJoinServer.
        float clickX = unselBounds.x() + 30f;
        float clickY = unselBounds.y() + 20f;
        ui.pointerDown(clickX, clickY, 0);
        ui.pointerUp(clickX, clickY, 0);
        assertEquals("srv_med", state.selectedServerId().get());
        assertNull(joinedServer.get(), "Single click must select without immediately joining");

        ui.pointerDown(clickX, clickY, 0);
        ui.pointerUp(clickX, clickY, 0);
        assertEquals("srv_med", joinedServer.get(), "Double-click must immediately invoke onJoinServer");

        // Inline pack policy segmented control and move-up action work on selected saved server.
        ui.render(hoverCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        @SuppressWarnings("unchecked")
        SegmentedControl<String> policyCtrl = assertInstanceOf(
            SegmentedControl.class,
            ui.findById("mp-inspector-pack-policy")
        );
        ui.focus(policyCtrl);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals("srv_med:disabled", changedPolicy.get());

        BevelButton moveUp = assertInstanceOf(BevelButton.class, ui.findById("mp-inspector-move-up"));
        assertTrue(moveUp.isEnabled());
        moveUp.triggerClick();
        assertEquals(-1, reorderedDelta.get());
    }

    @Test
    void multiplayerInlineModalDialogsHandleDirectConnectAddEditAndDelete() {
        AtomicReference<String> directConnectedIp = new AtomicReference<>();
        AtomicReference<MultiplayerHubState.ServerFormInput> addedServer = new AtomicReference<>();
        AtomicReference<MultiplayerHubState.EditServerInput> editedServer = new AtomicReference<>();
        AtomicReference<String> deletedServerId = new AtomicReference<>();

        MultiplayerHubState state = new MultiplayerHubState(
            sampleServers(),
            "srv_low",
            "old.example.com",
            false,
            ThemeMode.DARK,
            null,
            null,
            null,
            null,
            directConnectedIp::set,
            addedServer::set,
            editedServer::set,
            deletedServerId::set,
            null,
            null,
            MultiplayerStrings.englishDefaults()
        );
        Box root = MultiplayerHubView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // 1. Direct Connect modal with Enter-to-connect
        EditorialButton directBtn = assertInstanceOf(EditorialButton.class, ui.findById("mp-direct-connect"));
        directBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("mp-modal-direct-connect"));

        TextInput directInput = assertInstanceOf(TextInput.class, ui.findById("mp-direct-ip-input"));
        assertEquals("old.example.com", directInput.text());
        directInput.clear();
        ui.focus(directInput);
        // Blank submit keeps modal open with validation error.
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertTrue(ui.overlays().isOpen("mp-modal-direct-connect"));
        assertNotNull(directInput.effectiveError());
        assertNull(directConnectedIp.get());

        for (char c : "play.new.net:25565".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertFalse(ui.overlays().isOpen("mp-modal-direct-connect"));
        assertEquals("play.new.net:25565", directConnectedIp.get());
        assertEquals("play.new.net:25565", state.lastDirectIp().get());

        // 2. Add Server modal with Name + IP + Resource Pack Policy
        EditorialButton addBtn = assertInstanceOf(EditorialButton.class, ui.findById("mp-add-server"));
        addBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("mp-modal-add-server"));

        TextInput addName = assertInstanceOf(TextInput.class, ui.findById("mp-add-name-input"));
        TextInput addIp = assertInstanceOf(TextInput.class, ui.findById("mp-add-ip-input"));
        @SuppressWarnings("unchecked")
        SegmentedControl<String> addPolicy = assertInstanceOf(
            SegmentedControl.class,
            ui.findById("mp-add-pack-policy")
        );
        addName.text("Skyblock Hub");
        addIp.text("sky.example.com");
        addPolicy.select(ServerEntryModel.PACK_POLICY_ENABLED);
        ui.focus(addIp);
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertFalse(ui.overlays().isOpen("mp-modal-add-server"));
        assertNotNull(addedServer.get());
        assertEquals("Skyblock Hub", addedServer.get().name());
        assertEquals("sky.example.com", addedServer.get().ip());
        assertEquals(ServerEntryModel.PACK_POLICY_ENABLED, addedServer.get().resourcePackPolicy());

        // 3. Edit Server modal prefilled with selected server's fields
        BevelButton editBtn = assertInstanceOf(BevelButton.class, ui.findById("mp-inspector-edit"));
        editBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("mp-modal-edit-server"));

        TextInput editName = assertInstanceOf(TextInput.class, ui.findById("mp-edit-name-input"));
        TextInput editIp = assertInstanceOf(TextInput.class, ui.findById("mp-edit-ip-input"));
        assertEquals("Rodel Survival", editName.text());
        assertEquals("play.rodel.example:25565", editIp.text());
        editName.text("Rodel SMP S5");
        ui.focus(editIp);
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertFalse(ui.overlays().isOpen("mp-modal-edit-server"));
        assertNotNull(editedServer.get());
        assertEquals("srv_low", editedServer.get().id());
        assertEquals("Rodel SMP S5", editedServer.get().name());

        // 4. Delete confirmation modal triggers onDeleteServer when confirmed
        BevelButton deleteBtn = assertInstanceOf(BevelButton.class, ui.findById("mp-inspector-delete"));
        deleteBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("mp-modal-delete-server"));

        UiNode<?> modalNode = ui.findById("mp-modal-delete-server");
        assertNotNull(modalNode);
        BevelButton confirmDeleteBtn = findButtonByLabel(modalNode, MultiplayerStrings.englishDefaults().removeLabel());
        assertNotNull(confirmDeleteBtn);
        confirmDeleteBtn.triggerClick();
        assertFalse(ui.overlays().isOpen("mp-modal-delete-server"));
        assertEquals("srv_low", deletedServerId.get());
    }

    @Test
    void packManagerSupportsDualPaneSearchTransferReorderRequiredLocksAndApply() {
        List<PackEntryModel> available = new ArrayList<>(List.of(
            new PackEntryModel(
                "file/faith_32.zip",
                "Faithful 32x",
                "Crisp high-resolution vanilla textures",
                "",
                false,
                false,
                false,
                true,
                false,
                false,
                false,
                true,
                "",
                new TextureHandle("faith_icon", 64, 64),
                "faithful 32x textures"
            ),
            new PackEntryModel(
                "file/legacy_old.zip",
                "Classic Sounds",
                "Old format nostalgic sound pack",
                "",
                false,
                false,
                false,
                true,
                false,
                false,
                false,
                false,
                "Incompatible (Made for an older version)",
                null,
                "classic old sound"
            )
        ));

        List<PackEntryModel> selected = new ArrayList<>(List.of(
            new PackEntryModel(
                "file/rodel_hd.zip",
                "Rodel HD UI",
                "Modern crisp interface icons",
                "",
                true,
                false,
                false,
                false,
                true,
                false,
                true,
                true,
                "",
                null,
                "rodel hd ui"
            ),
            new PackEntryModel(
                "file/shaders_font.zip",
                "Custom Typography",
                "Enhanced font metrics pack",
                "",
                true,
                false,
                false,
                false,
                true,
                true,
                false,
                true,
                "",
                null,
                "custom typography font"
            ),
            new PackEntryModel(
                "vanilla",
                "Default",
                "The default look and feel of Minecraft",
                "Built-in",
                true,
                true,
                true,
                false,
                false,
                false,
                false,
                true,
                "",
                null,
                "vanilla default builtin"
            )
        ));

        AtomicInteger applyClicks = new AtomicInteger();
        AtomicInteger backClicks = new AtomicInteger();
        AtomicInteger folderClicks = new AtomicInteger();
        AtomicReference<String> selectedId = new AtomicReference<>();
        AtomicReference<String> unselectedId = new AtomicReference<>();
        AtomicReference<String> movedUpId = new AtomicReference<>();
        AtomicReference<String> movedDownId = new AtomicReference<>();

        PackManagerState state = new PackManagerState(
            "Select Resource Packs",
            "resourcepacks",
            available,
            selected,
            ThemeMode.DARK,
            backClicks::incrementAndGet,
            applyClicks::incrementAndGet,
            folderClicks::incrementAndGet,
            null,
            null,
            selectedId::set,
            unselectedId::set,
            movedUpId::set,
            movedDownId::set,
            PackManagerStrings.englishDefaults()
        );

        // Verify rendering across all 3 themes & both desktop viewports.
        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            Box root = PackManagerView.compose(state, 1280f, 720f);
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            PackManagerView.playEntrance(root, ui.motion(), theme.isHighContrast());
            RecordingCanvas canvas = new RecordingCanvas();
            for (int frame = 0; frame < 30; frame++) {
                canvas.clear();
                ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            }
            assertFalse(ui.motion().isAnimating());
            assertFalse(canvas.commands().isEmpty());
            LivingBackdropNode packsBackdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("packs-backdrop"));
            assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, packsBackdrop.style());
            assertNotNull(ui.findById("packs-drop-hint"));
            if (theme.isHighContrast()) {
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));
            }
        }

        Box root = PackManagerView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Verify compatibility warning badge and required lock badge.
        UiNode<?> compatBadge = ui.findById("pack-compat-badge-file-legacy_old-zip");
        UiNode<?> legacyAddBtn = ui.findById("pack-add-file-legacy_old-zip");
        UiNode<?> requiredBadge = ui.findById("pack-required-badge-vanilla");
        UiNode<?> sourceBadge = ui.findById("pack-source-badge-vanilla");
        UiNode<?> vanillaUpBtn = ui.findById("pack-up-vanilla");
        UiNode<?> vanillaRemoveBtn = ui.findById("pack-remove-vanilla");
        assertNotNull(compatBadge);
        assertNotNull(legacyAddBtn);
        assertNotNull(requiredBadge);
        assertNotNull(sourceBadge);
        assertNotNull(vanillaUpBtn);
        assertNotNull(vanillaRemoveBtn);

        // Status badges must share the exact vertical centerline with adjacent action buttons.
        assertEquals(
            legacyAddBtn.bounds().y() + legacyAddBtn.bounds().height() * 0.5f,
            compatBadge.bounds().y() + compatBadge.bounds().height() * 0.5f,
            0.5f,
            "Available pack badge must vertically align with the add action button"
        );
        float selectedActionCenterY = vanillaUpBtn.bounds().y() + vanillaUpBtn.bounds().height() * 0.5f;
        assertEquals(
            selectedActionCenterY,
            requiredBadge.bounds().y() + requiredBadge.bounds().height() * 0.5f,
            0.5f,
            "Selected pack required badge must vertically align with reorder/remove buttons"
        );
        assertEquals(
            selectedActionCenterY,
            sourceBadge.bounds().y() + sourceBadge.bounds().height() * 0.5f,
            0.5f,
            "Selected pack source badge must vertically align with reorder/remove buttons"
        );
        assertEquals(
            selectedActionCenterY,
            vanillaRemoveBtn.bounds().y() + vanillaRemoveBtn.bounds().height() * 0.5f,
            0.5f
        );

        // One-click Add button on available pack.
        BevelButton addFaithBtn = assertInstanceOf(BevelButton.class, ui.findById("pack-add-file-faith_32-zip"));
        assertTrue(addFaithBtn.isEnabled());
        addFaithBtn.triggerClick();
        assertEquals("file/faith_32.zip", selectedId.get());

        // Double-click on available pack card enables it too!
        selectedId.set(null);
        UiNode<?> legacyRow = ui.findById("pack-row-available-file-legacy_old-zip");
        assertNotNull(legacyRow);
        Rect legacyBounds = legacyRow.bounds();
        float lx = legacyBounds.x() + 24f;
        float ly = legacyBounds.y() + 24f;
        ui.pointerDown(lx, ly, 0);
        ui.pointerUp(lx, ly, 0);
        ui.pointerDown(lx, ly, 0);
        ui.pointerUp(lx, ly, 0);
        assertEquals("file/legacy_old.zip", selectedId.get(), "Double-click on available pack must enable it");

        // Reorder and disable on selected packs.
        BevelButton moveUpBtn = assertInstanceOf(BevelButton.class, ui.findById("pack-up-file-shaders_font-zip"));
        BevelButton moveDownBtn = assertInstanceOf(BevelButton.class, ui.findById("pack-down-file-rodel_hd-zip"));
        BevelButton removeBtn = assertInstanceOf(BevelButton.class, ui.findById("pack-remove-file-rodel_hd-zip"));
        assertTrue(moveUpBtn.isEnabled());
        assertTrue(moveDownBtn.isEnabled());
        assertTrue(removeBtn.isEnabled());

        moveUpBtn.triggerClick();
        assertEquals("file/shaders_font.zip", movedUpId.get());
        moveDownBtn.triggerClick();
        assertEquals("file/rodel_hd.zip", movedDownId.get());
        removeBtn.triggerClick();
        assertEquals("file/rodel_hd.zip", unselectedId.get());

        // Required pack ("vanilla") strictly respects canUnselect=false, canMoveUp=false, canMoveDown=false!
        unselectedId.set(null);
        BevelButton vanillaRemove = assertInstanceOf(BevelButton.class, ui.findById("pack-remove-vanilla"));
        BevelButton vanillaUp = assertInstanceOf(BevelButton.class, ui.findById("pack-up-vanilla"));
        BevelButton vanillaDown = assertInstanceOf(BevelButton.class, ui.findById("pack-down-vanilla"));
        assertFalse(vanillaRemove.isEnabled(), "Required pack must disable remove button");
        assertFalse(vanillaUp.isEnabled(), "Fixed-position required pack must disable move-up button");
        assertFalse(vanillaDown.isEnabled(), "Fixed-position required pack must disable move-down button");
        vanillaRemove.triggerClick();
        assertNull(unselectedId.get(), "Clicking disabled required pack remove button must never invoke callback");

        // Dual-pane live SearchBox filters BOTH available and selected panes simultaneously!
        TextInput search = assertInstanceOf(TextInput.class, ui.findById("packs-search"));
        ui.focus(search);
        for (char c : "rodel".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNull(ui.findById("pack-row-available-file-faith_32-zip"));
        assertTrue(ui.findById("packs-available-empty").isVisible());
        assertNotNull(ui.findById("pack-row-selected-file-rodel_hd-zip"));
        assertNull(ui.findById("pack-row-selected-vanilla"));

        // Apply, Open Folder, and Back buttons fire cleanly.
        assertInstanceOf(EditorialButton.class, ui.findById("packs-open-folder")).triggerClick();
        assertEquals(1, folderClicks.get());
        assertInstanceOf(EditorialButton.class, ui.findById("packs-apply")).triggerClick();
        assertEquals(1, applyClicks.get());
        assertInstanceOf(EditorialButton.class, ui.findById("packs-back")).triggerClick();
        assertEquals(1, backClicks.get());
    }

    private static BevelButton findButtonByLabel(UiNode<?> node, String label) {
        if (node instanceof BevelButton btn && label.equals(btn.label())) {
            return btn;
        }
        for (UiNode<?> child : node.children()) {
            BevelButton found = findButtonByLabel(child, label);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
