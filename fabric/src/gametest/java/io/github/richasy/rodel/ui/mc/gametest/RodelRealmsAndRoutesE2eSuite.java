package io.github.richasy.rodel.ui.mc.gametest;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.dto.Backup;
import com.mojang.realmsclient.dto.InviteCode;
import com.mojang.realmsclient.dto.PendingInvite;
import com.mojang.realmsclient.dto.PlayerInfo;
import com.mojang.realmsclient.dto.PreferredRegionsDto;
import com.mojang.realmsclient.dto.RealmTierConfigurationDto;
import com.mojang.realmsclient.dto.RealmsJoinInformation;
import com.mojang.realmsclient.dto.RealmsRegion;
import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.dto.RealmsServerPlayerLists;
import com.mojang.realmsclient.dto.RealmsSlot;
import com.mojang.realmsclient.dto.RealmsWorldOptions;
import com.mojang.realmsclient.dto.RegionDataDto;
import com.mojang.realmsclient.dto.RegionSelectionPreference;
import com.mojang.realmsclient.dto.RegionSelectionPreferenceDto;
import com.mojang.realmsclient.dto.ServiceQuality;
import com.mojang.realmsclient.dto.Subscription;
import com.mojang.realmsclient.dto.WorldDownload;
import com.mojang.realmsclient.dto.WorldTemplate;
import com.mojang.realmsclient.dto.WorldTemplatePaginatedList;
import com.mojang.realmsclient.gui.screens.RealmsBrokenWorldScreen;
import com.mojang.realmsclient.gui.screens.RealmsClientOutdatedScreen;
import com.mojang.realmsclient.gui.screens.RealmsConfirmScreen;
import com.mojang.realmsclient.gui.screens.RealmsCreateRealmScreen;
import com.mojang.realmsclient.gui.screens.RealmsDownloadLatestWorldScreen;
import com.mojang.realmsclient.gui.screens.RealmsGenericErrorScreen;
import com.mojang.realmsclient.gui.screens.RealmsJoinRealmWithCodeScreen;
import com.mojang.realmsclient.gui.screens.RealmsLongRunningMcoConnectTaskScreen;
import com.mojang.realmsclient.gui.screens.RealmsLongRunningMcoTaskScreen;
import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;
import com.mojang.realmsclient.gui.screens.RealmsParentalConsentScreen;
import com.mojang.realmsclient.gui.screens.RealmsPdpScreen;
import com.mojang.realmsclient.gui.screens.RealmsPendingInvitesScreen;
import com.mojang.realmsclient.gui.screens.RealmsResetWorldScreen;
import com.mojang.realmsclient.gui.screens.RealmsSelectFileToUploadScreen;
import com.mojang.realmsclient.gui.screens.RealmsSelectWorldTemplateScreen;
import com.mojang.realmsclient.gui.screens.RealmsTermsScreen;
import com.mojang.realmsclient.gui.screens.RealmsUploadScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsBackupInfoScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsBackupScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsConfigureWorldScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsEditInviteCodeScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsInviteCodesScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsInviteScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsPreferredRegionSelectionScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsSettingsTab;
import com.mojang.realmsclient.gui.screens.configuration.RealmsSlotOptionsScreen;
import com.mojang.realmsclient.util.task.LongRunningTask;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.adapter.RodelConfirmScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDirectJoinServerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelExperimentalDetailsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelManageServerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWorldCreationGameRulesScreen;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsBackupInfoScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsBackupScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsBrokenWorldScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsConfigureWorldScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsConnectTaskScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsCreateRealmScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsDownloadWorldScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsEditInviteCodeScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsInviteCodesScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsInviteScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsJoinCodeScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsLongRunningTaskScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsMainScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsNotificationsScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsPdpScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsPendingInvitesScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsPreferredRegionScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsResetWorldScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsScreenMarker;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsSelectFileToUploadScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsSelectTemplateScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsSlotOptionsScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsUploadScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchState;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.IMEPreeditOverlay;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientActivePlayersTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.options.FontOptionsScreen;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.worldselection.ConfirmExperimentalFeaturesScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.network.chat.Component;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Focused dual-backend E2E ClientGameTest verifying Module A (11 direct third-party mod routes +
 * {@code IMEPreeditOverlay}) and Module B (all 27 concrete MC 26.3 Realms screens +
 * {@code ClientActivePlayersTooltip}) across Dark, Light, and High-Contrast themes on Vulkan 1.4
 * and OpenGL 3.3.
 */
final class RodelRealmsAndRoutesE2eSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelRealmsAndRoutesE2eSuite");

    private RodelRealmsAndRoutesE2eSuite() {}

    static void runRealmsAndRoutesE2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        String tag = backendTag.toLowerCase(Locale.ROOT);
        context.runOnClient(mc -> {
            RodelUiConfig.get().setStylizedBackdrop(true);
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            RodelOverhaulConfig.get().setRealmsScreensEnabled(true);
            RodelOverhaulConfig.get().setEdgePolishEnabled(true);
        });
        parkMouse(context, scaleX, scaleY);
        context.waitTicks(8);

        Screen titleAnchor = context.computeOnClient(mc -> mc.gui.screen());
        if (!(titleAnchor instanceof RodelTitleScreen)) {
            throw new AssertionError("Expected RodelTitleScreen as entry anchor, got: " + titleAnchor);
        }

        // =========================================================================
        // MODULE A: 7 Settings Direct Routes + 4 Standalone Routes + IMEPreeditOverlay
        // =========================================================================
        verifySettingsDirectRoute(context, () -> new VideoSettingsScreen(titleAnchor, net.minecraft.client.Minecraft.getInstance(), net.minecraft.client.Minecraft.getInstance().options), SettingsCategory.VIDEO, null, null);
        verifySettingsDirectRoute(context, () -> new SoundOptionsScreen(titleAnchor, net.minecraft.client.Minecraft.getInstance().options), SettingsCategory.AUDIO, null, null);
        verifySettingsDirectRoute(context, () -> new ControlsScreen(titleAnchor, net.minecraft.client.Minecraft.getInstance().options), SettingsCategory.CONTROLS, null, null);
        verifySettingsDirectRoute(context, () -> new KeyBindsScreen(titleAnchor, net.minecraft.client.Minecraft.getInstance().options), SettingsCategory.CONTROLS, SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS, "routes_" + tag + "_01_keybinds_dark");
        verifySettingsDirectRoute(context, () -> new MouseSettingsScreen(titleAnchor, net.minecraft.client.Minecraft.getInstance().options), SettingsCategory.CONTROLS, null, null);
        verifySettingsDirectRoute(context, () -> new FontOptionsScreen(titleAnchor, net.minecraft.client.Minecraft.getInstance().options), SettingsCategory.LANGUAGE, null, null);
        verifySettingsDirectRoute(context, () -> new SkinCustomizationScreen(titleAnchor, net.minecraft.client.Minecraft.getInstance().options), SettingsCategory.ONLINE_SKIN, null, "routes_" + tag + "_02_skin_customization_dark");

        // DirectJoinServerScreen
        context.runOnClient(mc -> {
            ServerData data = new ServerData("Direct", "play.rodel.gg", ServerData.Type.OTHER);
            mc.gui.setScreen(new DirectJoinServerScreen(titleAnchor, ok -> {}, data));
        });
        context.waitTicks(12);
        requireScreenType(context, RodelDirectJoinServerScreen.class);
        capture(context, "routes_" + tag + "_03_direct_join_dark");

        // ManageServerScreen
        context.runOnClient(mc -> {
            ServerData data = new ServerData("Nordic SMP", "mc.rodel.gg:25565", ServerData.Type.OTHER);
            data.setResourcePackStatus(ServerData.ServerPackStatus.ENABLED);
            mc.gui.setScreen(new ManageServerScreen(titleAnchor, Component.translatable("manageServer.edit.title"), ok -> {}, data));
        });
        context.waitTicks(12);
        requireScreenType(context, RodelManageServerScreen.class);
        capture(context, "routes_" + tag + "_04_manage_server_dark");

        // WorldCreationGameRulesScreen
        context.runOnClient(mc -> {
            GameRules rules = new GameRules(FeatureFlags.DEFAULT_FLAGS);
            mc.gui.setScreen(new WorldCreationGameRulesScreen(rules, opt -> {}));
        });
        context.waitTicks(12);
        requireScreenType(context, RodelWorldCreationGameRulesScreen.class);
        capture(context, "routes_" + tag + "_05_create_gamerules_dark");

        // ConfirmExperimentalFeaturesScreen$DetailsScreen
        context.runOnClient(mc -> {
            ConfirmExperimentalFeaturesScreen parent = new ConfirmExperimentalFeaturesScreen(List.of(), ok -> {});
            mc.gui.setScreen(new RodelExperimentalDetailsScreen(parent, List.of()));
        });
        context.waitTicks(12);
        requireScreenType(context, RodelExperimentalDetailsScreen.class);
        capture(context, "routes_" + tag + "_06_experimental_details_dark");

        // IMEPreeditOverlay (Dark & Light)
        context.runOnClient(mc -> mc.gui.setScreen(new ImeOverlayHarnessScreen()));
        context.waitTicks(10);
        capture(context, "routes_" + tag + "_07_ime_preedit_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "routes_" + tag + "_08_ime_preedit_light");
        setTheme(context, ThemeMode.DARK, false);

        // =========================================================================
        // MODULE B: Full MC 26.3 Realms UI Suite (27 Concrete Screens + Tooltip)
        // =========================================================================
        RealmsServer fixtureRealm = buildFixtureServer();
        RealmsServer snapshotRealm = buildSnapshotFixtureServer();
        RealmsServerPlayerLists onlinePlayers = buildFixtureOnlinePlayers(fixtureRealm.id);
        PreferredRegionsDto regionsDto = buildFixtureRegions();
        Subscription subscription = new Subscription(Instant.now().minus(12, ChronoUnit.DAYS), 18, Subscription.SubscriptionType.RECURRING);
        RealmTierConfigurationDto tierDto = new RealmTierConfigurationDto(
            new RealmTierConfigurationDto.RealmTierRangeDto(4, 32, 12, 16),
            new RealmTierConfigurationDto.RealmTierRangeDto(4, 32, 10, 12)
        );

        // 1. RealmsMainScreen (Dark, Light, High-Contrast)
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsMainScreen(titleAnchor)));
        context.waitTicks(10);
        RodelRealmsMainScreen realmsHub = requireScreenType(context, RodelRealmsMainScreen.class);
        context.runOnClient(mc -> realmsHub.injectFixtureData(
            List.of(fixtureRealm, snapshotRealm),
            onlinePlayers,
            List.of(),
            3,
            true,
            true
        ));
        context.waitTicks(12);
        capture(context, "realms_" + tag + "_01_hub_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "realms_" + tag + "_02_hub_light");
        setTheme(context, ThemeMode.DARK, true);
        capture(context, "realms_" + tag + "_03_hub_hc");
        setTheme(context, ThemeMode.DARK, false);

        // 2. RealmsNotificationsScreen
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsNotificationsScreen()));
        context.waitTicks(10);
        RodelRealmsNotificationsScreen notifScreen = requireScreenType(context, RodelRealmsNotificationsScreen.class);
        context.runOnClient(mc -> notifScreen.injectFixtureData(3, true, true, true));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_04_notifications_dark");

        // 3. RealmsPendingInvitesScreen
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsPendingInvitesScreen(realmsHub, Component.translatable("mco.invites.title"))));
        context.waitTicks(10);
        RodelRealmsPendingInvitesScreen pendingScreen = requireScreenType(context, RodelRealmsPendingInvitesScreen.class);
        context.runOnClient(mc -> pendingScreen.injectFixtureInvites(List.of(
            new PendingInvite("inv-101", "Fjord Citadel", "Alex", UUID.nameUUIDFromBytes("Alex".getBytes()), Instant.now().minus(2, ChronoUnit.HOURS)),
            new PendingInvite("inv-102", "Emerald Peaks", "Mina", UUID.nameUUIDFromBytes("Mina".getBytes()), Instant.now().minus(1, ChronoUnit.DAYS))
        )));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_05_pending_invites_dark");

        // 4. RealmsConfigureWorldScreen (4 Tabs: Worlds, Players, Settings, Subscription)
        context.runOnClient(mc -> {
            RealmsConfigureWorldScreen vanilla = new RealmsConfigureWorldScreen(realmsHub, fixtureRealm.id, fixtureRealm, regionsDto);
            vanilla.subscription = subscription;
            vanilla.tierConfiguration = tierDto;
            vanilla.tierConfigurationFetched = true;
            mc.gui.setScreen(vanilla);
        });
        context.waitTicks(10);
        RodelRealmsConfigureWorldScreen cfgScreen = requireScreenType(context, RodelRealmsConfigureWorldScreen.class);
        context.runOnClient(mc -> cfgScreen.injectFixtureData(fixtureRealm, regionsDto, subscription, tierDto));
        context.waitTicks(10);
        capture(context, "realms_" + tag + "_06_configure_worlds_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "realms_" + tag + "_07_configure_worlds_light");
        setTheme(context, ThemeMode.DARK, false);
        context.runOnClient(mc -> {
            if (cfgScreen.state() != null) cfgScreen.state().selectTab(RealmsModels.ConfigureTab.PLAYERS);
        });
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_08_configure_players_dark");
        context.runOnClient(mc -> {
            if (cfgScreen.state() != null) cfgScreen.state().selectTab(RealmsModels.ConfigureTab.SETTINGS);
        });
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_09_configure_settings_dark");
        context.runOnClient(mc -> {
            if (cfgScreen.state() != null) cfgScreen.state().selectTab(RealmsModels.ConfigureTab.SUBSCRIPTION);
        });
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_10_configure_subscription_dark");

        // 5. RealmsSlotOptionsScreen
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsSlotOptionsScreen(cfgScreen, fixtureRealm.slots.get(1).copy(), fixtureRealm.worldType, 1)));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsSlotOptionsScreen.class);
        capture(context, "realms_" + tag + "_11_slot_options_dark");

        // 6 & 7. RealmsBackupScreen + RealmsBackupInfoScreen
        Backup fixtureBackup = new Backup(
            "bkp-20260416",
            Instant.now().minus(3, ChronoUnit.HOURS),
            52_428_800L,
            Map.of("game_server_version", "26.3", "game_mode", "0", "game_difficulty", "3", "name", "Alpine Citadel")
        );
        fixtureBackup.uploadedVersion = true;
        fixtureBackup.changeList.put("world_type", "NORMAL");
        fixtureBackup.changeList.put("name", "Alpine Citadel");
        context.runOnClient(mc -> {
            RealmsBackupScreen vanilla = new RealmsBackupScreen(cfgScreen, fixtureRealm, 1);
            vanilla.backups = new ArrayList<>(List.of(fixtureBackup));
            mc.gui.setScreen(vanilla);
        });
        context.waitTicks(10);
        RodelRealmsBackupScreen backupScreen = requireScreenType(context, RodelRealmsBackupScreen.class);
        context.runOnClient(mc -> backupScreen.injectFixtureBackups(List.of(fixtureBackup)));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_12_backups_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsBackupInfoScreen(backupScreen, fixtureBackup)));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsBackupInfoScreen.class);
        capture(context, "realms_" + tag + "_13_backup_info_dark");

        // 8, 9, 10. RealmsInviteScreen, RealmsInviteCodesScreen, RealmsEditInviteCodeScreen
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsInviteScreen(cfgScreen, fixtureRealm)));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsInviteScreen.class);
        capture(context, "realms_" + tag + "_14_invite_player_dark");

        InviteCode sampleCode = new InviteCode("RODEL-FJORD-2026", Instant.now().plus(7, ChronoUnit.DAYS), true);
        context.runOnClient(mc -> {
            RealmsInviteCodesScreen vanilla = new RealmsInviteCodesScreen(cfgScreen, fixtureRealm);
            vanilla.inviteCodes = new ArrayList<>(List.of(sampleCode));
            vanilla.fetchedInviteCodes = true;
            mc.gui.setScreen(vanilla);
        });
        context.waitTicks(10);
        RodelRealmsInviteCodesScreen codesScreen = requireScreenType(context, RodelRealmsInviteCodesScreen.class);
        context.runOnClient(mc -> codesScreen.injectFixtureCodes(List.of(sampleCode)));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_15_invite_codes_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsEditInviteCodeScreen(codesScreen, fixtureRealm.id, sampleCode)));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsEditInviteCodeScreen.class);
        capture(context, "realms_" + tag + "_16_edit_invite_code_dark");

        // 11. RealmsPreferredRegionSelectionScreen
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsPreferredRegionSelectionScreen(
            cfgScreen,
            (pref, reg) -> {},
            Map.of(
                RealmsRegion.EAST_US, ServiceQuality.GREAT,
                RealmsRegion.WEST_EUROPE, ServiceQuality.GOOD,
                RealmsRegion.JAPAN_EAST, ServiceQuality.OKAY,
                RealmsRegion.AUSTRALIA_EAST, ServiceQuality.POOR
            ),
            new RealmsSettingsTab.RegionSelection(RegionSelectionPreference.MANUAL, RealmsRegion.EAST_US)
        )));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsPreferredRegionScreen.class);
        capture(context, "realms_" + tag + "_17_preferred_region_dark");

        // 12 & 13. RealmsJoinRealmWithCodeScreen + RealmsCreateRealmScreen
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsJoinRealmWithCodeScreen(realmsHub, () -> {})));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsJoinCodeScreen.class);
        capture(context, "realms_" + tag + "_18_join_code_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsCreateRealmScreen(realmsHub, fixtureRealm, false)));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsCreateRealmScreen.class);
        capture(context, "realms_" + tag + "_19_create_realm_dark");

        // 14, 15, 16, 17, 18, 19. Reset, Templates, SelectUpload, Upload, Download, BrokenWorld
        context.runOnClient(mc -> mc.gui.setScreen(RealmsResetWorldScreen.forEmptySlot(cfgScreen, 2, fixtureRealm, () -> {})));
        context.waitTicks(10);
        RodelRealmsResetWorldScreen resetScreen = requireScreenType(context, RodelRealmsResetWorldScreen.class);
        capture(context, "realms_" + tag + "_20_reset_world_dark");

        WorldTemplate t1 = new WorldTemplate("tpl-1", "Nordic Observatory", "26.3", "Rodel Studios", URI.create("https://minecraft.net"), "", null, "1-10 players", WorldTemplate.WorldTemplateType.WORLD_TEMPLATE);
        WorldTemplate t2 = new WorldTemplate("tpl-2", "Skyline Citadel", "26.3", "Mojang", URI.create("https://minecraft.net"), "", URI.create("https://minecraft.net"), "2-8 players", WorldTemplate.WorldTemplateType.ADVENTUREMAP);
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsSelectWorldTemplateScreen(
            Component.translatable("mco.reset.world.template"),
            chosen -> {},
            RealmsServer.WorldType.NORMAL,
            new WorldTemplatePaginatedList(List.of(t1, t2), 1, 10, 2)
        )));
        context.waitTicks(10);
        RodelRealmsSelectTemplateScreen tmplScreen = requireScreenType(context, RodelRealmsSelectTemplateScreen.class);
        context.runOnClient(mc -> tmplScreen.injectFixtureTemplates(List.of(t1, t2)));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_21_templates_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsSelectFileToUploadScreen(null, fixtureRealm.id, 2, resetScreen)));
        context.waitTicks(10);
        RodelRealmsSelectFileToUploadScreen selectUpload = requireScreenType(context, RodelRealmsSelectFileToUploadScreen.class);
        context.runOnClient(mc -> selectUpload.injectFixtureWorlds(List.of(
            new RealmsModels.UploadWorldItem("fjord_valley", "Fjord Valley", "Survival · 26.3", false, false),
            new RealmsModels.UploadWorldItem("hardcore_peaks", "Hardcore Peaks", "Hardcore · 26.3", true, false)
        )));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_22_upload_select_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsUploadScreen(null, fixtureRealm.id, 2, resetScreen, null)));
        context.waitTicks(10);
        RodelRealmsUploadScreen uploadScreen = requireScreenType(context, RodelRealmsUploadScreen.class);
        context.runOnClient(mc -> uploadScreen.injectFixtureProgress("Uploading Alpine Citadel… (32.4 MB / 50.0 MB)", 0.64f, false));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_23_upload_progress_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsDownloadLatestWorldScreen(backupScreen, new WorldDownload("", "", ""), "Alpine Citadel", ok -> {})));
        context.waitTicks(10);
        RodelRealmsDownloadWorldScreen downloadScreen = requireScreenType(context, RodelRealmsDownloadWorldScreen.class);
        context.runOnClient(mc -> downloadScreen.injectFixtureProgress("Downloading Alpine Citadel… (39.1 MB / 50.0 MB)", 0.78f, false));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_24_download_progress_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsBrokenWorldScreen(realmsHub, fixtureRealm.id, false)));
        context.waitTicks(10);
        RodelRealmsBrokenWorldScreen brokenScreen = requireScreenType(context, RodelRealmsBrokenWorldScreen.class);
        context.runOnClient(mc -> brokenScreen.injectFixtureServer(fixtureRealm, List.of(1)));
        context.waitTicks(8);
        capture(context, "realms_" + tag + "_25_broken_world_dark");

        // 20 & 21. LongRunningTask & ConnectTask
        NoOpTask longTask = new NoOpTask("Preparing Realm instance…");
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsLongRunningMcoTaskScreen(realmsHub, longTask)));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsLongRunningTaskScreen.class);
        capture(context, "realms_" + tag + "_26_long_task_dark");
        longTask.abortTask();

        NoOpTask connectTask = new NoOpTask("Connecting to Nordic Fjord SMP…");
        RealmsJoinInformation joinInfo = new RealmsJoinInformation(
            "realms.example.net:25565",
            "",
            "",
            new RealmsJoinInformation.RegionData(RealmsRegion.EAST_US, ServiceQuality.GREAT)
        );
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsLongRunningMcoConnectTaskScreen(realmsHub, joinInfo, connectTask)));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsConnectTaskScreen.class);
        capture(context, "realms_" + tag + "_27_connect_task_dark");
        connectTask.abortTask();

        // 22. RealmsPdpScreen (Dark & High-Contrast)
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsPdpScreen(realmsHub, true, () -> {})));
        context.waitTicks(10);
        requireScreenType(context, RodelRealmsPdpScreen.class);
        capture(context, "realms_" + tag + "_28_pdp_dark");
        setTheme(context, ThemeMode.DARK, true);
        capture(context, "realms_" + tag + "_29_pdp_hc");
        setTheme(context, ThemeMode.DARK, false);

        // 23. All 5 Realms Confirm/Error/Legal Screens via RodelConfirmScreen
        context.runOnClient(mc -> mc.gui.setScreen(new RealmsConfirmScreen(ok -> {}, Component.literal("Reset Realm Slot?"), Component.literal("This replaces the selected world."))));
        context.waitTicks(8);
        requireScreenType(context, RodelConfirmScreen.class);

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsGenericErrorScreen(Component.literal("Realms Service Unavailable"), Component.literal("Error 503: Please retry shortly."), realmsHub)));
        context.waitTicks(8);
        requireScreenType(context, RodelConfirmScreen.class);
        capture(context, "realms_" + tag + "_30_generic_error_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsClientOutdatedScreen(realmsHub)));
        context.waitTicks(8);
        requireScreenType(context, RodelConfirmScreen.class);

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsTermsScreen(realmsHub, fixtureRealm)));
        context.waitTicks(8);
        requireScreenType(context, RodelConfirmScreen.class);
        capture(context, "realms_" + tag + "_31_terms_dark");

        context.runOnClient(mc -> mc.gui.setScreen(new RealmsParentalConsentScreen(realmsHub)));
        context.waitTicks(8);
        requireScreenType(context, RodelConfirmScreen.class);

        // 24. ClientActivePlayersTooltip (Dark & Light)
        context.runOnClient(mc -> mc.gui.setScreen(new ActivePlayersTooltipHarnessScreen()));
        context.waitTicks(10);
        capture(context, "realms_" + tag + "_32_active_players_tooltip_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "realms_" + tag + "_33_active_players_tooltip_light");
        setTheme(context, ThemeMode.DARK, false);

        // Return cleanly to TitleScreen before shutdown
        context.runOnClient(mc -> mc.gui.setScreen(titleAnchor));
        context.waitTicks(8);
        LOGGER.info("Realms & Direct Routes E2E passed cleanly on {}!", backendTag);
    }

    private static void verifySettingsDirectRoute(
        ClientGameTestContext context,
        java.util.function.Supplier<Screen> factory,
        SettingsCategory expectedCategory,
        String expectedSubTab,
        String screenshotName
    ) {
        context.runOnClient(mc -> mc.gui.setScreen(factory.get()));
        context.waitTicks(10);
        RodelSettingsScreen settings = requireScreenType(context, RodelSettingsScreen.class);
        SettingsCategory actual = context.computeOnClient(mc -> settings.state().activeCategory().get());
        if (actual != expectedCategory) {
            throw new AssertionError("Expected settings category " + expectedCategory + " but got " + actual);
        }
        if (expectedSubTab != null) {
            String actualTab = context.computeOnClient(mc -> settings.state().controlsSubTab().get());
            if (!expectedSubTab.equals(actualTab)) {
                throw new AssertionError("Expected controls sub-tab " + expectedSubTab + " but got " + actualTab);
            }
        }
        if (screenshotName != null) {
            capture(context, screenshotName);
        }
    }

    private static <T> T requireScreenType(ClientGameTestContext context, Class<T> type) {
        Screen s = context.computeOnClient(mc -> mc.gui.screen());
        if (!type.isInstance(s)) {
            throw new AssertionError("Expected screen " + type.getSimpleName() + " but got " + (s != null ? s.getClass().getName() : "null"));
        }
        return type.cast(s);
    }

    private static RealmsServer buildFixtureServer() {
        RealmsServer server = new RealmsServer();
        server.id = 4001L;
        server.remoteSubscriptionId = "sub-4001";
        server.name = "Nordic Fjord SMP";
        server.motd = "Architectural survival world with custom copper & deepslate builds";
        server.state = RealmsServer.State.OPEN;
        server.owner = "Richasy";
        server.ownerUUID = UUID.nameUUIDFromBytes("Richasy".getBytes());
        server.expired = false;
        server.daysLeft = 18;
        server.worldType = RealmsServer.WorldType.NORMAL;
        server.isHardcore = false;
        server.activeSlot = 1;
        server.activeVersion = "26.3";
        server.compatibility = RealmsServer.Compatibility.COMPATIBLE;
        server.regionSelectionPreference = new RegionSelectionPreferenceDto(RegionSelectionPreference.MANUAL, RealmsRegion.EAST_US);
        server.players = new ArrayList<>(List.of(
            new PlayerInfo("Alex", UUID.nameUUIDFromBytes("Alex".getBytes()), true, true, true),
            new PlayerInfo("Steve", UUID.nameUUIDFromBytes("Steve".getBytes()), false, true, true),
            new PlayerInfo("Mina", UUID.nameUUIDFromBytes("Mina".getBytes()), false, true, false)
        ));
        Map<Integer, RealmsSlot> slots = new LinkedHashMap<>();
        slots.put(1, new RealmsSlot(1, new RealmsWorldOptions(8, 3, 0, false, "Alpine Citadel", "26.3", RealmsServer.Compatibility.COMPATIBLE), List.of()));
        slots.put(2, new RealmsSlot(2, new RealmsWorldOptions(0, 0, 1, false, "Redstone Sandbox", "26.3", RealmsServer.Compatibility.COMPATIBLE), List.of()));
        RealmsWorldOptions emptyOpt = RealmsWorldOptions.createEmptyDefaults();
        slots.put(3, new RealmsSlot(3, emptyOpt, List.of()));
        slots.put(4, new RealmsSlot(4, new RealmsWorldOptions(0, 2, 2, false, "Minigames", "26.3", RealmsServer.Compatibility.COMPATIBLE), List.of()));
        server.slots = slots;
        return server;
    }

    private static RealmsServer buildSnapshotFixtureServer() {
        RealmsServer server = new RealmsServer();
        server.id = 4002L;
        server.name = "Snapshot Lab 26.3";
        server.motd = "Testing upcoming gameplay mechanics and custom packs";
        server.state = RealmsServer.State.CLOSED;
        server.owner = "Mina";
        server.ownerUUID = UUID.nameUUIDFromBytes("Mina".getBytes());
        server.parentRealmId = 4001L;
        server.parentWorldName = "Nordic Fjord SMP";
        server.worldType = RealmsServer.WorldType.NORMAL;
        server.isHardcore = true;
        server.activeVersion = "26.3-pre1";
        server.compatibility = RealmsServer.Compatibility.COMPATIBLE;
        server.players = new ArrayList<>();
        server.slots = new LinkedHashMap<>();
        return server;
    }

    private static RealmsServerPlayerLists buildFixtureOnlinePlayers(long realmId) {
        List<ResolvableProfile> profiles = List.of(
            ResolvableProfile.createUnresolved("Richasy"),
            ResolvableProfile.createUnresolved("Alex"),
            ResolvableProfile.createUnresolved("Steve")
        );
        return new RealmsServerPlayerLists(Map.of(realmId, profiles));
    }

    private static PreferredRegionsDto buildFixtureRegions() {
        return new PreferredRegionsDto(List.of(
            new RegionDataDto(RealmsRegion.EAST_US, ServiceQuality.GREAT),
            new RegionDataDto(RealmsRegion.WEST_EUROPE, ServiceQuality.GOOD),
            new RegionDataDto(RealmsRegion.JAPAN_EAST, ServiceQuality.OKAY)
        ));
    }

    private static void setTheme(ClientGameTestContext context, ThemeMode mode, boolean highContrast) {
        boolean currentlyHc = context.computeOnClient(mc -> mc.options.highContrast().get());
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(mode);
            if (currentlyHc != highContrast) {
                mc.options.highContrast().set(highContrast);
            }
        });
        if (currentlyHc != highContrast) {
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
        }
        context.waitTicks(8);
    }

    private static void parkMouse(ClientGameTestContext context, double sx, double sy) {
        context.getInput().setCursorPos(14.0 * sx, 14.0 * sy);
        context.waitTicks(4);
    }

    private static void capture(ClientGameTestContext context, String name) {
        LOGGER.info("Captured: {}", context.takeScreenshot(name));
    }

    private static final class NoOpTask extends LongRunningTask {
        private final Component title;

        NoOpTask(String title) {
            this.title = Component.literal(title);
        }

        @Override
        public void run() {
            while (!aborted()) {
                pause(1L);
            }
        }

        @Override
        public Component getTitle() {
            return title;
        }
    }

    /**
     * Lightweight harness screen rendering a real vanilla {@link IMEPreeditOverlay} with CJK
     * multi-clause composition to visually verify {@code IMEPreeditOverlayMixin}.
     */
    private static final class ImeOverlayHarnessScreen extends Screen {
        private IMEPreeditOverlay overlay;

        ImeOverlayHarnessScreen() {
            super(Component.literal("IME Preedit Verification"));
        }

        @Override
        protected void init() {
            PreeditEvent event = new PreeditEvent("欢迎使用方块界面", 4, List.of("欢迎使用", "方块界面"), 1);
            overlay = new IMEPreeditOverlay(event, font, 20);
            overlay.updateInputPosition(width / 2 - 70, height / 2 - 10);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean light = RodelUiConfig.get().preferredThemeMode() == ThemeMode.LIGHT;
            graphics.fill(0, 0, width, height, light ? 0xFFE6EDF5 : 0xFF14181F);
            int ix = width / 2 - 70;
            int iy = height / 2 - 10;
            graphics.fill(ix, iy, ix + 140, iy + 20, light ? 0xFFFFFFFF : 0xFF222833);
            if (overlay != null) {
                overlay.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    /**
     * Lightweight harness screen implementing {@link RodelRealmsScreenMarker} and rendering a real
     * {@link ClientActivePlayersTooltip} through vanilla's tooltip pipeline so both the 0px
     * smoked-glass tooltip frame and framed avatar rows are captured in-engine.
     */
    private static final class ActivePlayersTooltipHarnessScreen extends Screen implements RodelRealmsScreenMarker {
        private List<ClientTooltipComponent> components = List.of();

        ActivePlayersTooltipHarnessScreen() {
            super(Component.literal("Active Players Tooltip Verification"));
        }

        @Override
        protected void init() {
            if (minecraft == null) return;
            PlayerSkinRenderCache cache = minecraft.playerSkinRenderCache();
            List<PlayerSkinRenderCache.RenderInfo> infos = List.of(
                cache.getOrDefault(ResolvableProfile.createUnresolved("Richasy")),
                cache.getOrDefault(ResolvableProfile.createUnresolved("Alex")),
                cache.getOrDefault(ResolvableProfile.createUnresolved("Steve"))
            );
            ClientActivePlayersTooltip activeTooltip = new ClientActivePlayersTooltip(
                new ClientActivePlayersTooltip.ActivePlayersTooltip(infos)
            );
            components = List.of(
                ClientTooltipComponent.create(Component.literal("Nordic Fjord SMP · Online").getVisualOrderText()),
                activeTooltip
            );
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean light = RodelUiConfig.get().preferredThemeMode() == ThemeMode.LIGHT;
            graphics.fill(0, 0, width, height, light ? 0xFFE6EDF5 : 0xFF14181F);
            if (!components.isEmpty()) {
                graphics.tooltip(font, components, width / 2 - 60, height / 2 - 20, DefaultTooltipPositioner.INSTANCE, null, false);
            }
        }
    }
}
