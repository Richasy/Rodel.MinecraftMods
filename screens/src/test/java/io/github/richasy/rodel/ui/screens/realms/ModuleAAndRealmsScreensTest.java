package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import io.github.richasy.rodel.ui.screens.multiplayer.DirectJoinServerState;
import io.github.richasy.rodel.ui.screens.multiplayer.DirectJoinServerView;
import io.github.richasy.rodel.ui.screens.multiplayer.ManageServerState;
import io.github.richasy.rodel.ui.screens.multiplayer.ManageServerView;
import io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentalDetailsState;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentalDetailsView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java verification covering Module A standalone routes and the full Module B Minecraft Realms
 * UI suite across Dark, Light, and High-Contrast themes on both wide and compact viewports.
 */
final class ModuleAAndRealmsScreensTest {
    private static void assertAllThemesAndViewports(
        BiFunction<Float, Float, UiNode<?>> composer,
        String label,
        boolean expectsCrownMotif
    ) {
        float[][] viewports = { { 1280f, 720f }, { 640f, 480f } };
        for (float[] vp : viewports) {
            for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
                UiNode<?> root = composer.apply(vp[0], vp[1]);
                UiRoot ui = new UiRoot(root);
                ui.setTheme(theme);
                RecordingCanvas canvas = new RecordingCanvas();
                ui.render(canvas, vp[0], vp[1], 0.016f, TextMeasurer.MONOSPACE_TEST);

                String ctx = label + " [" + (int) vp[0] + "x" + (int) vp[1] + " " + theme.mode() + "]";
                assertFalse(canvas.commands().isEmpty(), ctx + " emitted no commands");
                for (DrawCommand cmd : canvas.commands()) {
                    if (cmd instanceof DrawCommand.Surface s) {
                        assertEquals(0f, s.cornerRadius(), 1e-4f, ctx + " rounded Surface");
                    } else if (cmd instanceof DrawCommand.Shadow s) {
                        assertEquals(0f, s.cornerRadius(), 1e-4f, ctx + " rounded Shadow");
                    } else if (cmd instanceof DrawCommand.Acrylic a) {
                        assertEquals(0f, a.cornerRadius(), 1e-4f, ctx + " rounded Acrylic");
                    } else if (cmd instanceof DrawCommand.Reveal r) {
                        assertEquals(0f, r.cornerRadius(), 1e-4f, ctx + " rounded Reveal");
                    }
                }

                long localBlurs = canvas.commands().stream().filter(DrawCommand.LocalBlur.class::isInstance).count();
                long reveals = canvas.commands().stream().filter(DrawCommand.Reveal.class::isInstance).count();
                long shadows = canvas.commands().stream().filter(DrawCommand.Shadow.class::isInstance).count();
                long crownOrnaments = canvas.commands().stream()
                    .filter(cmd -> cmd instanceof DrawCommand.Custom c
                        && ContainerOrnamentPayload.EFFECT_ID.equals(c.effectId())
                        && c.payload() instanceof ContainerOrnamentPayload p
                        && p.motifId() == ContainerOrnamentPayload.MOTIF_REALMS_CROWN)
                    .count();

                if (theme.isHighContrast()) {
                    assertEquals(0L, localBlurs, ctx + " must not emit LocalBlur in High-Contrast");
                    assertEquals(0L, reveals, ctx + " must not emit Reveal in High-Contrast");
                    assertEquals(0L, shadows, ctx + " must not emit Shadow in High-Contrast");
                    assertEquals(0L, crownOrnaments, ctx + " must not emit ornament shader in High-Contrast");
                } else if (expectsCrownMotif) {
                    assertTrue(crownOrnaments >= 1L, ctx + " must emit MOTIF_REALMS_CROWN ornament");
                }
            }
        }
    }

    @Test
    void moduleAStandaloneRoutesRenderCleanlyAndValidateInput() {
        AtomicReference<String> joined = new AtomicReference<>();
        DirectJoinServerState directState = new DirectJoinServerState(
            "Multiplayer",
            "Direct Connection",
            "Connect directly to a server address.",
            "Server Address",
            "play.example.net",
            "Invalid address",
            "Join Server",
            "Cancel",
            "mc.hypixel.net",
            addr -> addr != null && addr.contains("."),
            joined::set,
            () -> {},
            () -> {}
        );
        assertAllThemesAndViewports((w, h) -> DirectJoinServerView.compose(directState, w, h), "DirectJoinServer", false);
        directState.updateAddress("invalid");
        assertFalse(directState.validAddress().get());
        directState.updateAddress("play.rodel.gg");
        assertTrue(directState.validAddress().get());
        directState.submit();
        assertEquals("play.rodel.gg", joined.get());

        AtomicBoolean saved = new AtomicBoolean();
        ManageServerState manageState = new ManageServerState(
            "Multiplayer",
            "Edit Server Info",
            "Configure server name, address, and pack policy.",
            "Server Name",
            "Rodel SMP",
            "Server Address",
            "play.rodel.gg",
            "Invalid address",
            "Server Resource Packs",
            "Prompt",
            "Enabled",
            "Disabled",
            "Done",
            "Cancel",
            "Rodel SMP",
            "play.rodel.gg",
            ServerEntryModel.PACK_POLICY_PROMPT,
            addr -> addr != null && !addr.isBlank(),
            (n, ip, p) -> saved.set(true),
            () -> {},
            () -> {}
        );
        assertAllThemesAndViewports((w, h) -> ManageServerView.compose(manageState, w, h), "ManageServer", false);
        manageState.updatePackPolicy(ServerEntryModel.PACK_POLICY_ENABLED);
        manageState.submit();
        assertTrue(saved.get());

        ExperimentalDetailsState detailsState = new ExperimentalDetailsState(
            "Create World · Experimental Packs",
            "Experimental Features Details",
            "Back",
            "2 experimental packs enabled",
            "No packs enabled",
            List.of(
                new ExperimentalDetailsState.PackDetail("trade_rebalance", "Villager Trade Rebalance", "Rebalanced villager trading tables", "minecraft:trade_rebalance"),
                new ExperimentalDetailsState.PackDetail("minecart_improvements", "Minecart Improvements", "Higher speed minecart physics", "minecraft:minecart_improvements")
            ),
            () -> {}
        );
        assertAllThemesAndViewports((w, h) -> ExperimentalDetailsView.compose(detailsState, w, h), "ExperimentalDetails", false);
    }

    @Test
    void realmsHubRendersAllThemesAndFiltersRealms() {
        RealmsHubState state = new RealmsHubState(new RealmsHubState.Strings(
            "Minecraft Realms", "Minecraft Realms", "Back", "Search Realms…",
            "All", "Owned", "Invited", "Snapshot",
            "Join with Code", "Pending Invites", "News", "Add Realm", "Refresh",
            "Play", "Configure", "Renew", "Leave", "About Realms",
            "Owner", "Open", "Closed", "Expired", "New Realm",
            "Hardcore", "Minigame", "Snapshot", "%d online",
            "Loading…", "No Realms", "Create a Realm", "No Matches", "Try again",
            "Select a Realm", "Pick a Realm", "Incompatible", "Update required", "Active Players"
        ));
        state.updateIndicators(2, true, true, false);
        state.updateNotifications(List.of(new RealmsModels.NotificationItem(
            "n1", "Realms Update", "Spring seasonal templates are available now.", "Explore", true
        )));
        state.updateRealms(List.of(
            new RealmsModels.RealmSummary(
                1L, "Nordic Fjord SMP", "Architectural survival realm with custom builds", "Richasy",
                true, RealmsModels.RealmStatus.OPEN, false, 24, false, false, "", false,
                "26.3", true, false, false, 3, List.of("Richasy", "Alex", "Steve"),
                true, true, false, false
            ),
            new RealmsModels.RealmSummary(
                2L, "Snapshot Lab", "Experimental testing world", "Mina",
                false, RealmsModels.RealmStatus.CLOSED, false, 0, true, false, "", true,
                "26.3-pre1", false, true, false, 0, List.of(),
                false, false, false, true
            )
        ), false);

        assertAllThemesAndViewports((w, h) -> RealmsHubView.compose(state, w, h), "RealmsHub", true);

        state.updateFilter(RealmsModels.RealmFilter.OWNED);
        assertEquals(1, state.filteredRealms().size());
        state.updateFilter(RealmsModels.RealmFilter.SNAPSHOT);
        assertEquals(1, state.filteredRealms().size());
        assertEquals(2L, state.filteredRealms().get(0).id());
        state.updateFilter(RealmsModels.RealmFilter.ALL);
        state.updateSearchQuery("fjord");
        assertEquals(1, state.filteredRealms().size());
    }

    @Test
    void realmsConfigureWorkbenchRendersAllFourTabsCleanly() {
        RealmsConfigureState state = new RealmsConfigureState(new RealmsConfigureState.Strings(
            "Configure Realm", "Configure Realm", "Back",
            "Worlds", "Players", "Settings", "Subscription",
            "Active", "Empty", "Switch", "Options", "Reset", "Backups", "Switch Minigame",
            "Filter players…", "Invite Player", "Invite Codes", "No players",
            "Operator", "Online", "Offline", "Op", "Remove",
            "Realm Name", "Description", "Status", "Open Realm", "Close Realm",
            "Preferred Region", "Change Region", "Render Distance", "Simulation Distance",
            "Save", "Saved", "Unsaved changes",
            "Start Date", "Days Remaining", "Plan Type", "Extend Subscription",
            "Danger Zone", "Delete Realm"
        ));
        state.updateOverview("Nordic Fjord SMP", "Architectural survival realm", true, false, "Automatic (Player)", 16, 12, true, true);
        state.updateSlots(List.of(
            new RealmsModels.SlotSummary(1, "Overworld Hub", "Survival", "Hard", true, false, false, false, "26.3"),
            new RealmsModels.SlotSummary(2, "Creative Sandbox", "Creative", "Peaceful", false, false, false, false, "26.3"),
            new RealmsModels.SlotSummary(3, "World 3", "Survival", "Normal", false, true, false, false, ""),
            new RealmsModels.SlotSummary(4, "Minigames", "", "", false, false, false, true, "26.3")
        ));
        state.updatePlayers(List.of(
            new RealmsModels.PlayerSummary("u1", "Alex", true, true, true),
            new RealmsModels.PlayerSummary("u2", "Steve", false, true, false)
        ));
        state.updateSubscription("Mar 1, 2026", "28 d", "Recurring");

        for (RealmsModels.ConfigureTab tab : RealmsModels.ConfigureTab.values()) {
            state.selectTab(tab);
            assertAllThemesAndViewports((w, h) -> RealmsConfigureView.compose(state, w, h), "RealmsConfigure-" + tab, true);
        }
        state.editRealmName("Updated Fjord");
        assertTrue(state.settingsDirty().get());
    }

    @Test
    void realmsAuxiliaryAndFlowViewsRenderCleanlyAcrossThemes() {
        RealmsNotificationsState notifState = new RealmsNotificationsState(
            "Minecraft Realms", "Realms Activity", "Unseen", "News", "Invites", "Free Trial", "All caught up", "Open Realms", "Back"
        );
        notifState.update(3, true, true, true);
        assertAllThemesAndViewports((w, h) -> RealmsNotificationsView.compose(notifState, w, h), "RealmsNotifications", false);

        RealmsPendingInvitesState invState = new RealmsPendingInvitesState(
            "Minecraft Realms", "Pending Invites", "Back", "Accept", "Decline", "No Invites", "All clear", "Loading…", "Owner"
        );
        invState.updateInvites(List.of(new RealmsModels.PendingInviteItem("inv1", "Sky Citadel", "Alex", "2 hours ago")), false);
        assertAllThemesAndViewports((w, h) -> RealmsPendingInvitesView.compose(invState, w, h), "RealmsPendingInvites", false);

        RealmsSlotOptionsState slotState = new RealmsSlotOptionsState(
            "Slot Options", "World Options", "Back", "World Name", "World 1", "Game Mode", "Difficulty",
            "Force Game Mode", "Spawn Protection", "Off", "%d blocks", "Done", "Cancel",
            List.of("Survival", "Creative", "Adventure"), List.of("Peaceful", "Easy", "Normal", "Hard"),
            false, "Overworld Hub", 0, 2, false, 8
        );
        assertAllThemesAndViewports((w, h) -> RealmsSlotOptionsView.compose(slotState, w, h), "RealmsSlotOptions", false);

        RealmsBackupsState backupsState = new RealmsBackupsState(
            "Realm Snapshots", "Backups", "Back", "Download Latest", "Restore", "Changes", "Uploaded", "%d changes", "No Backups", "None", "Loading…"
        );
        backupsState.updateBackups(List.of(new RealmsModels.BackupItem(
            "b1", "2026-04-16 14:30", "48.2 MB", true, 3,
            Map.of("game_server_version", "26.3"), Map.of("name", "Overworld Hub")
        )), false);
        assertAllThemesAndViewports((w, h) -> RealmsBackupsView.compose(backupsState, w, h), "RealmsBackups", false);

        RealmsBackupInfoState infoState = new RealmsBackupInfoState(
            "Realm Snapshots", "Backup Info", "Back", "Backup Details", "Changes", "No changes",
            List.of(new RealmsModels.KeyValueRow("Version", "26.3"), new RealmsModels.KeyValueRow("Size", "48.2 MB")),
            List.of(new RealmsModels.KeyValueRow("Difficulty", "Hard"))
        );
        assertAllThemesAndViewports((w, h) -> RealmsBackupInfoView.compose(infoState, w, h), "RealmsBackupInfo", false);

        RealmsFormDialogState formState = new RealmsFormDialogState(
            IconId.LINK, "Realm Access", "Join Realm with Code", "Enter a 12-character invite code.",
            List.of(new RealmsModels.FormField("code", "Invite Code", "ABCD-EFGH-IJKL", "RODEL-2026", true, 32)),
            "Join Realm", "Cancel"
        );
        assertAllThemesAndViewports((w, h) -> RealmsFormDialogView.compose(formState, w, h), "RealmsFormDialog", false);

        RealmsInviteCodesState codesState = new RealmsInviteCodesState(
            "Realm Access", "Invite Codes", "Back", "Create Code", "Copy", "Copied", "Edit", "Delete", "Active", "Disabled", "No codes", "Loading…"
        );
        codesState.updateCodes(List.of(new RealmsModels.InviteCodeItem("RODEL-ABCD-1234", true, "Never expires")), false);
        assertAllThemesAndViewports((w, h) -> RealmsInviteCodesView.compose(codesState, w, h), "RealmsInviteCodes", false);

        RealmsEditInviteCodeState editCodeState = new RealmsEditInviteCodeState(
            "Realm Access", "Edit Invite Code", "RODEL-ABCD-1234", "Active", "Expiration",
            List.of("30 Minutes", "1 Day", "7 Days", "Never"), "Done", "Cancel", true, 3
        );
        assertAllThemesAndViewports((w, h) -> RealmsEditInviteCodeView.compose(editCodeState, w, h), "RealmsEditInviteCode", false);

        RealmsPreferredRegionState regionState = new RealmsPreferredRegionState(
            "Realm Routing", "Preferred Region", "Back", "Automatic Routing", "Preferred Region",
            "Great", "Good", "Okay", "Poor", "Unknown", "Done", "Cancel",
            List.of(
                new RealmsModels.RegionOption("AUTO_PLAYER", "Automatic (Player)", RealmsModels.RegionQuality.UNKNOWN, true),
                new RealmsModels.RegionOption("eastus", "US East", RealmsModels.RegionQuality.GREAT, false),
                new RealmsModels.RegionOption("japaneast", "Japan East", RealmsModels.RegionQuality.GOOD, false)
            ),
            "eastus"
        );
        assertAllThemesAndViewports((w, h) -> RealmsPreferredRegionView.compose(regionState, w, h), "RealmsPreferredRegion", false);

        RealmsResetWorldState resetState = new RealmsResetWorldState(
            "World Setup", "Reset World", "Choose how to initialize this Realm slot.", "Back",
            List.of(
                new RealmsModels.ActionTile("new_world", IconId.WORLD, "New World", "Generate a fresh world", true, true),
                new RealmsModels.ActionTile("upload", IconId.CLOUD, "Upload World", "Upload a local save", true, false),
                new RealmsModels.ActionTile("templates", IconId.LAYOUT, "Templates", "Curated spawns", true, false),
                new RealmsModels.ActionTile("adventures", IconId.COMPASS, "Adventures", "Story maps", true, false)
            )
        );
        assertAllThemesAndViewports((w, h) -> RealmsResetWorldView.compose(resetState, w, h), "RealmsResetWorld", false);

        RealmsTemplatesState tmplState = new RealmsTemplatesState(
            "Realms Catalog", "World Templates", "Select a curated template", "Back", "Search…", "Select", "Cancel", "Load More", "Website", "Trailer", "None"
        );
        tmplState.updateTemplates(List.of(
            new RealmsModels.TemplateItem("t1", "Alpine Observatory", "Mojang", "26.3", "1-10 players", "https://minecraft.net", null)
        ), true);
        assertAllThemesAndViewports((w, h) -> RealmsTemplatesView.compose(tmplState, w, h), "RealmsTemplates", false);

        RealmsUploadSelectState uploadState = new RealmsUploadSelectState(
            "Upload to Realms", "Select a World", "Back", "Search worlds…", "Upload", "Cancel", "Hardcore", "Incompatible", "No worlds"
        );
        uploadState.updateWorlds(List.of(
            new RealmsModels.UploadWorldItem("fjord_save", "Fjord Valley", "Survival · 26.3", false, false)
        ));
        assertAllThemesAndViewports((w, h) -> RealmsUploadSelectView.compose(uploadState, w, h), "RealmsUploadSelect", false);

        RealmsBrokenWorldState brokenState = new RealmsBrokenWorldState(
            "World Recovery", "Broken World", "Download your world slots to recover local backups.", "Back", "Download", "Play", "Downloaded", "Empty"
        );
        brokenState.updateSlots(List.of(
            new RealmsModels.BrokenSlotItem(1, "Overworld Hub", false, true, true),
            new RealmsModels.BrokenSlotItem(2, "Creative", false, false, false),
            new RealmsModels.BrokenSlotItem(3, "Empty", true, false, false)
        ));
        assertAllThemesAndViewports((w, h) -> RealmsBrokenWorldView.compose(brokenState, w, h), "RealmsBrokenWorld", false);

        RealmsPdpState pdpState = new RealmsPdpState(
            "Minecraft Realms", "Minecraft Realms", "Always-online personal server hosted by Mojang.", "Back",
            "Included with Every Realm", "Start Free Trial", "About Realms", "Join with Code", true,
            List.of(
                new RealmsModels.FeatureItem(IconId.PEOPLE, "Play with Friends", "Up to 10 simultaneous players"),
                new RealmsModels.FeatureItem(IconId.BACKUP, "Automatic Backups", "Continuous cloud snapshots")
            )
        );
        assertAllThemesAndViewports((w, h) -> RealmsPdpView.compose(pdpState, w, h), "RealmsPdp", true);
    }
}
