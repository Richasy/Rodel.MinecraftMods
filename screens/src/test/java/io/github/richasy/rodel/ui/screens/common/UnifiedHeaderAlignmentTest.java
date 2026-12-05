package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.gallery.WidgetGalleryState;
import io.github.richasy.rodel.ui.screens.gallery.WidgetGalleryView;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerHubState;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerHubView;
import io.github.richasy.rodel.ui.screens.multiplayer.MultiplayerStrings;
import io.github.richasy.rodel.ui.screens.packs.PackManagerState;
import io.github.richasy.rodel.ui.screens.packs.PackManagerStrings;
import io.github.richasy.rodel.ui.screens.packs.PackManagerView;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsState;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsView;
import io.github.richasy.rodel.ui.screens.pause.InWorldGameRulesState;
import io.github.richasy.rodel.ui.screens.pause.InWorldGameRulesStrings;
import io.github.richasy.rodel.ui.screens.pause.InWorldGameRulesView;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsState;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsStrings;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsView;
import io.github.richasy.rodel.ui.screens.pause.StatsState;
import io.github.richasy.rodel.ui.screens.pause.StatsView;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.DifficultyOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.GameModeOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.MultiplayerScopeOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsStrings;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsView;
import io.github.richasy.rodel.ui.screens.settings.CreditsAndAttributionState;
import io.github.richasy.rodel.ui.screens.settings.CreditsAndAttributionView;
import io.github.richasy.rodel.ui.screens.settings.OnlineOptionsState;
import io.github.richasy.rodel.ui.screens.settings.OnlineOptionsView;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.settings.SettingsStrings;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchState;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchView;
import io.github.richasy.rodel.ui.screens.settings.TelemetryInfoState;
import io.github.richasy.rodel.ui.screens.settings.TelemetryInfoView;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayView;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsView;
import io.github.richasy.rodel.ui.screens.worlds.CreateBuffetWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateBuffetWorldView;
import io.github.richasy.rodel.ui.screens.worlds.CreateFlatWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateFlatWorldView;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldStrings;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldView;
import io.github.richasy.rodel.ui.screens.worlds.EditWorldState;
import io.github.richasy.rodel.ui.screens.worlds.EditWorldStrings;
import io.github.richasy.rodel.ui.screens.worlds.EditWorldView;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentsState;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentsStrings;
import io.github.richasy.rodel.ui.screens.worlds.ExperimentsView;
import io.github.richasy.rodel.ui.screens.worlds.PresetFlatWorldState;
import io.github.richasy.rodel.ui.screens.worlds.PresetFlatWorldView;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubState;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubStrings;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cross-screen layout contract ensuring every full-page screen in {@code Rodel.MinecraftUI}
 * locks its top-left back button to the exact same canonical coordinates across wide, compact,
 * and ultra-narrow viewports, while split-centered narrow-form screens align their bold page
 * headline pixel-flush with the centered content column when sufficient gutter exists and fall
 * back cleanly to the inline editorial header on narrower viewports.
 */
class UnifiedHeaderAlignmentTest {

    private record ScreenProbe(
        String name,
        Box root,
        String backId,
        String titleId,
        float splitContentMaxWidth,
        String contentId
    ) {}

    @Test
    void allFullPageScreensShareIdenticalHeaderBackButtonAndTitleOriginAcrossViewports() {
        float[][] viewports = {
            {1280f, 720f},
            {1920f, 1080f},
            {1024f, 600f},
            {854f, 480f},
            {560f, 420f}
        };

        for (float[] vp : viewports) {
            float w = vp[0];
            float h = vp[1];
            boolean compact = EditorialHeader.isCompact(w, h);
            float expectedX = EditorialHeader.pageSideInset(w, h);
            float expectedY = EditorialHeader.backButtonTop(w, h);
            float expectedTitleX = expectedX + EditorialHeader.BACK_BUTTON_SIZE + EditorialHeader.titleGap(compact);

            for (ScreenProbe probe : composeAllScreens(w, h)) {
                UiRoot ui = new UiRoot(probe.root());
                ui.setTheme(RodelThemes.DARK);
                ui.render(new RecordingCanvas(), w, h, 0.016f, TextMeasurer.MONOSPACE_TEST);

                UiNode<?> backBtn = ui.findById(probe.backId());
                UiNode<?> titleLbl = ui.findById(probe.titleId());
                assertNotNull(backBtn, probe.name() + " missing back button " + probe.backId());
                assertNotNull(titleLbl, probe.name() + " missing title label " + probe.titleId());

                String ctx = probe.name() + " @ " + (int) w + "x" + (int) h;
                assertEquals(expectedX, backBtn.bounds().x(), 0.5f, ctx + " back button X");
                assertEquals(expectedY, backBtn.bounds().y(), 0.5f, ctx + " back button Y");
                assertEquals(EditorialHeader.BACK_BUTTON_SIZE, backBtn.bounds().height(), 0.5f, ctx + " back height");

                boolean split = probe.splitContentMaxWidth() > 0f
                    && EditorialHeader.supportsSplitCenteredHeader(w, h, probe.splitContentMaxWidth());
                if (split) {
                    UiNode<?> contentCol = ui.findById(probe.contentId());
                    assertNotNull(contentCol, ctx + " missing content column " + probe.contentId());
                    assertEquals(contentCol.bounds().x(), titleLbl.bounds().x(), 0.5f, ctx + " split title must align flush with content column");
                    assertTrue(
                        backBtn.bounds().right() + 16f <= titleLbl.bounds().x(),
                        ctx + " floating back button must not crowd or overlap split centered title"
                    );
                } else {
                    assertEquals(EditorialHeader.BACK_BUTTON_SIZE, backBtn.bounds().width(), 0.5f, ctx + " inline back width");
                    assertEquals(expectedTitleX, titleLbl.bounds().x(), 0.5f, ctx + " inline title X");
                }
            }
        }
    }

    private static List<ScreenProbe> composeAllScreens(float w, float h) {
        WorldHubState worldHubState = new WorldHubState(
            List.of(), null, false, ThemeMode.DARK, "26.3 · Vulkan",
            null, null, null, null, null, null, null, null, null, null,
            WorldHubStrings.englishDefaults()
        );
        EditWorldState editWorldState = new EditWorldState(
            "test_world", "Test World", "26.3 · Survival", true, ThemeMode.DARK,
            null, null, null, null, null, null, null,
            EditWorldStrings.englishDefaults()
        );
        ExperimentsState experimentsState = new ExperimentsState(
            List.of(new ExperimentsState.ExperimentOption("minecart", "Minecart Improvements", "Faster carts", false)),
            null, null,
            ExperimentsStrings.englishDefaults()
        );
        WorldOptionsState worldOptionsState = new WorldOptionsState(
            "Alpine Valley", true, true, false, false, true, true, true,
            DifficultyOption.NORMAL, false, GameModeOption.SURVIVAL, GameModeOption.SURVIVAL,
            true, MultiplayerScopeOption.OFF, -1, 25565, false, false,
            port -> true, () -> 25565, ThemeMode.DARK,
            null, null, null, null, null,
            WorldOptionsStrings.englishDefaults()
        );
        MultiplayerHubState multiplayerState = new MultiplayerHubState(
            List.of(), null, "", false, ThemeMode.DARK,
            null, null, null, null, null, null, null, null, null, null,
            MultiplayerStrings.englishDefaults()
        );
        PackManagerState packsState = new PackManagerState(
            "Resource Packs", "resourcepacks", List.of(), List.of(), ThemeMode.DARK,
            null, null, null, null, null, null, null, null, null,
            PackManagerStrings.englishDefaults()
        );
        WidgetGalleryState galleryState = new WidgetGalleryState(ThemeMode.DARK, null, null);
        SettingsWorkbenchState settingsState = new SettingsWorkbenchState(
            SettingsCategory.VIDEO, ThemeMode.DARK, "Vulkan", "26.3 · Fabric · Vulkan",
            false, "", "en_us", List.of(), List.of(), List.of(),
            null, null, null, null, null, null,
            SettingsStrings.englishDefaults()
        );
        CreateWorldState createWorldState = new CreateWorldState(
            "New World", "New World", CreateWorldState.MODE_SURVIVAL, CreateWorldState.DIFFICULTY_NORMAL,
            false, "", "default",
            List.of(new CreateWorldState.WorldTypeOption("default", "Default", false, false)),
            false, true, false, false, false, 1, true, List.of(), List.of(),
            ThemeMode.DARK,
            null, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null, null,
            CreateWorldStrings.englishDefaults()
        );
        InWorldGameRulesState gameRulesState = new InWorldGameRulesState(
            false,
            List.of(),
            () -> 0,
            () -> false,
            null,
            null,
            null,
            InWorldGameRulesStrings.englishDefaults()
        );
        RestrictionsState restrictionsState = new RestrictionsState(
            List.of(),
            List.of(new RestrictionsState.PermissionEntry("send_messages", "You can send chat messages", true)),
            null,
            RestrictionsStrings.englishDefaults()
        );
        CreditsAndAttributionState creditsState = new CreditsAndAttributionState(
            CreditsAndAttributionState.Strings.englishDefaults(),
            null, null, null, null
        );
        TelemetryInfoState telemetryState = new TelemetryInfoState(
            true,
            false,
            List.of(),
            TelemetryInfoState.Strings.englishDefaults(),
            null, null, null, null, null
        );
        OnlineOptionsState onlineState = new OnlineOptionsState(
            false,
            true,
            true,
            true,
            "all",
            List.of(new OnlineOptionsState.PresenceOption("all", "All", "Share full status")),
            true,
            true,
            OnlineOptionsState.Strings.englishDefaults(),
            null, null, null, null, null, null, null, null
        );
        CreateFlatWorldState flatState = new CreateFlatWorldState(
            "Plains",
            List.of(new CreateFlatWorldState.LayerEntry(0, "minecraft:bedrock", "Bedrock", "minecraft:bedrock", 1, 0, 0)),
            1,
            CreateFlatWorldState.Strings.englishDefaults(),
            null, null, null, null
        );
        PresetFlatWorldState presetFlatState = new PresetFlatWorldState(
            "minecraft:bedrock,2*minecraft:dirt,minecraft:grass_block;minecraft:plains",
            List.of(),
            PresetFlatWorldState.Strings.englishDefaults(),
            null, null
        );
        CreateBuffetWorldState buffetState = new CreateBuffetWorldState(
            List.of(new CreateBuffetWorldState.BiomeEntry("minecraft:plains", "Plains", "minecraft")),
            "minecraft:plains",
            CreateBuffetWorldState.Strings.englishDefaults(),
            null, null
        );
        StatsState statsState = new StatsState(
            false,
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            StatsState.Strings.englishDefaults(),
            null
        );
        AdvancementsState advancementsState = new AdvancementsState(
            List.of(),
            null,
            AdvancementsState.Strings.englishDefaults(),
            null,
            null
        );
        FriendsOverlayState friendsState = new FriendsOverlayState(
            FriendsOverlayState.Strings.englishDefaults(),
            "Steve",
            FriendsOverlayState.LoadState.READY,
            null,
            List.of(),
            List.of(),
            List.of(),
            null, null, null, null, null, null, null, null
        );
        SocialInteractionsState socialState = new SocialInteractionsState(
            SocialInteractionsState.Strings.englishDefaults(),
            "Local World | 1 player",
            List.of(),
            null, null, null, null
        );

        return List.of(
            new ScreenProbe("WorldHubView", WorldHubView.compose(worldHubState, w, h), "world-hub-back", "world-hub-title", 0f, ""),
            new ScreenProbe("EditWorldView", EditWorldView.compose(editWorldState, w, h), "edit-world-back", "edit-world-title", 840f, "edit-world-content"),
            new ScreenProbe("ExperimentsView", ExperimentsView.compose(experimentsState, w, h), "experiments-back", "experiments-title", 840f, "experiments-content"),
            new ScreenProbe("WorldOptionsView", WorldOptionsView.compose(worldOptionsState, w, h), "world-options-back", "world-options-title", 860f, "world-options-content"),
            new ScreenProbe("InWorldGameRulesView", InWorldGameRulesView.compose(gameRulesState, w, h), "gamerules-back", "gamerules-title", 860f, "gamerules-content-column"),
            new ScreenProbe("RestrictionsView", RestrictionsView.compose(restrictionsState, w, h), "restrictions-back", "restrictions-title", 860f, "restrictions-content-column"),
            new ScreenProbe("CreditsAndAttributionView", CreditsAndAttributionView.compose(creditsState, w, h), "credits-back", "credits-title", 860f, "credits-content-column"),
            new ScreenProbe("TelemetryInfoView", TelemetryInfoView.compose(telemetryState, w, h), "telemetry-back", "telemetry-title", 860f, "telemetry-content-column"),
            new ScreenProbe("OnlineOptionsView", OnlineOptionsView.compose(onlineState, w, h), "online-back", "online-title", 860f, "online-content-column"),
            new ScreenProbe("CreateFlatWorldView", CreateFlatWorldView.compose(flatState, w, h), "flat-back", "flat-title", 860f, "flat-content-column"),
            new ScreenProbe("PresetFlatWorldView", PresetFlatWorldView.compose(presetFlatState, w, h), "flat-presets-back", "flat-presets-title", 860f, "flat-presets-content-column"),
            new ScreenProbe("CreateBuffetWorldView", CreateBuffetWorldView.compose(buffetState, w, h), "buffet-back", "buffet-title", 860f, "buffet-content-column"),
            new ScreenProbe("FriendsOverlayView", FriendsOverlayView.compose(friendsState, w, h), "friends-back", "friends-title", 860f, "friends-content-column"),
            new ScreenProbe("SocialInteractionsView", SocialInteractionsView.compose(socialState, w, h), "social-back", "social-title", 860f, "social-content-column"),
            new ScreenProbe("StatsView", StatsView.compose(statsState, w, h), "stats-back", "stats-title", 0f, ""),
            new ScreenProbe("AdvancementsView", AdvancementsView.compose(advancementsState, w, h), "advancements-back", "advancements-title", 0f, ""),
            new ScreenProbe("MultiplayerHubView", MultiplayerHubView.compose(multiplayerState, w, h), "mp-back", "mp-title", 0f, ""),
            new ScreenProbe("PackManagerView", PackManagerView.compose(packsState, w, h), "packs-back", "packs-title", 0f, ""),
            new ScreenProbe("WidgetGalleryView", WidgetGalleryView.compose(galleryState, w, h), "gallery-back", "gallery-title", 0f, ""),
            new ScreenProbe("SettingsWorkbenchView", SettingsWorkbenchView.compose(settingsState, w, h), "settings-back", "settings-title", 0f, ""),
            new ScreenProbe("CreateWorldView", CreateWorldView.compose(createWorldState, w, h), "create-world-back", "create-world-title", 0f, "")
        );
    }
}
