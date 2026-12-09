package io.github.richasy.rodel.ui.mc.mixin;

import com.mojang.realmsclient.RealmsMainScreen;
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
import com.mojang.realmsclient.gui.screens.configuration.RealmsSlotOptionsScreen;
import io.github.richasy.rodel.ui.mc.RodelUiClient;
import io.github.richasy.rodel.ui.mc.adapter.RodelAbuseReportScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelAccessibilityOnboardingScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelAdvancementsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackupConfirmScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelChatSelectionScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCodeOfConductScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelConfirmScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelConnectScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateBuffetWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateFlatWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreditsAndAttributionScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDeathScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDeathTitleConfirmScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDialogWarningScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDirectJoinServerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDiscardReportScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDisconnectedScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelEditWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelExperimentalDetailsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelExperimentsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelExternalLinkScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelFileFixerProgressScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelFriendsOverlayScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelGenericMessageScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelGenericWaitingScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelInWorldGameRulesScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelLevelLoadingScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelManageServerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelMultiplayerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelOnlineOptionsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelOptimizeWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPackSelectionScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPauseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPopupScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPresetFlatWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelProgressScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelRecoverWorldDataScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelReportPlayerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelReportReasonScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelRestrictionsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSelectWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelServerDialogScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelServerReconfigScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSocialInteractionsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelStatsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTelemetryInfoScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelUnsupportedGraphicsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWaitingForResponseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWinScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWorldCreationGameRulesScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWorldOptionsScreen;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.RodelAnvilScreen;
import io.github.richasy.rodel.ui.mc.container.RodelBeaconScreen;
import io.github.richasy.rodel.ui.mc.container.RodelBlastFurnaceScreen;
import io.github.richasy.rodel.ui.mc.container.RodelBrewingStandScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCartographyTableScreen;
import io.github.richasy.rodel.ui.mc.container.RodelChestScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCrafterScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCraftingScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCreativeModeInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelDispenserScreen;
import io.github.richasy.rodel.ui.mc.container.RodelEnchantmentScreen;
import io.github.richasy.rodel.ui.mc.container.RodelFurnaceScreen;
import io.github.richasy.rodel.ui.mc.container.RodelGrindstoneScreen;
import io.github.richasy.rodel.ui.mc.container.RodelHopperScreen;
import io.github.richasy.rodel.ui.mc.container.RodelHorseInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelLoomScreen;
import io.github.richasy.rodel.ui.mc.container.RodelMerchantScreen;
import io.github.richasy.rodel.ui.mc.container.RodelNautilusInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelShulkerBoxScreen;
import io.github.richasy.rodel.ui.mc.container.RodelSmithingScreen;
import io.github.richasy.rodel.ui.mc.container.RodelSmokerScreen;
import io.github.richasy.rodel.ui.mc.container.RodelStonecutterScreen;
import io.github.richasy.rodel.ui.mc.hud.RodelChatScreen;
import io.github.richasy.rodel.ui.mc.hud.RodelInBedChatScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelBookEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelBookSignScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelBookViewScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelCommandBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelDebugOptionsScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelGameModeSwitcherScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelHangingSignEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelJigsawBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelLecternScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelMinecartCommandBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelSignEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelStructureBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelTestBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelTestInstanceBlockEditScreen;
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
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsSelectFileToUploadScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsSelectTemplateScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsSlotOptionsScreen;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsUploadScreen;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.CreateBuffetWorldScreen;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.FileFixerAbortedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.GenericWaitingScreen;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.PresetFlatWorldScreen;
import net.minecraft.client.gui.screens.PrivacyConfirmLinkScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.RecoverWorldDataScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.client.gui.screens.dialog.DialogListDialogScreen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.gui.screens.dialog.MultiButtonDialogScreen;
import net.minecraft.client.gui.screens.dialog.ServerLinksDialogScreen;
import net.minecraft.client.gui.screens.dialog.SimpleDialogScreen;
import net.minecraft.client.gui.screens.dialog.WaitingForResponseScreen;
import net.minecraft.client.gui.screens.friends.FriendsListConfirmScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.JigsawBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.MinecartCommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.NautilusInventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.TestBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.TestInstanceBlockEditScreen;
import net.minecraft.client.gui.screens.multiplayer.CodeOfConductScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.RestrictionsScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.FontOptionsScreen;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.reporting.AbstractReportScreen;
import net.minecraft.client.gui.screens.reporting.ChatReportScreen;
import net.minecraft.client.gui.screens.reporting.ChatSelectionScreen;
import net.minecraft.client.gui.screens.reporting.DiscardReportWarningScreen;
import net.minecraft.client.gui.screens.reporting.NameReportScreen;
import net.minecraft.client.gui.screens.reporting.ReportPlayerScreen;
import net.minecraft.client.gui.screens.reporting.ReportReasonSelectionScreen;
import net.minecraft.client.gui.screens.reporting.SkinReportScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.gui.screens.worldselection.ConfirmExperimentalFeaturesScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.ExperimentsScreen;
import net.minecraft.client.gui.screens.worldselection.FileFixerProgressScreen;
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Cleanly replaces vanilla Minecraft built-in screens with their Rodel UI desktop workbenches
 * at the entry of {@link Gui#setScreen(Screen)}, gated individually by {@link RodelUiConfig}
 * and {@link RodelOverhaulConfig} so every screen can be toggled independently.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean clientLevelTeardownInProgress;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen rodelUi$replaceManagedScreens(Screen screen) {
        if (RodelUiConfig.get().titleScreenEnabled()) {
            if (screen != null && screen.getClass() == TitleScreen.class) {
                return new RodelTitleScreen();
            }
            if (screen == null && !clientLevelTeardownInProgress && minecraft != null && minecraft.level == null) {
                return new RodelTitleScreen();
            }
        }

        if (screen == null) {
            return null;
        }

        Class<?> cls = screen.getClass();
        RodelOverhaulConfig overhaul = RodelOverhaulConfig.get();
        Screen currentScreen = minecraft != null ? minecraft.gui.screen() : null;

        if (overhaul.settingsWorkbenchEnabled()) {
            if (cls == OptionsScreen.class) {
                if (RodelSettingsScreen.isAllowedVanillaOptions(screen)) {
                    return screen;
                }
                return new RodelSettingsScreen(((OptionsScreen) screen).getLastScreen(), SettingsCategory.VIDEO);
            }
            if (cls == LanguageSelectScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.LANGUAGE);
            }
            if (cls == AccessibilityOptionsScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.ACCESSIBILITY);
            }
            if (cls == ChatOptionsScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.CHAT);
            }
            if (cls == VideoSettingsScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.VIDEO);
            }
            if (cls == SoundOptionsScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.AUDIO);
            }
            if (cls == ControlsScreen.class || cls == MouseSettingsScreen.class) {
                return new RodelSettingsScreen(
                    ((OptionsSubScreen) screen).lastScreen,
                    SettingsCategory.CONTROLS,
                    SettingsWorkbenchState.CONTROLS_TAB_GENERAL
                );
            }
            if (cls == KeyBindsScreen.class) {
                return new RodelSettingsScreen(
                    ((OptionsSubScreen) screen).lastScreen,
                    SettingsCategory.CONTROLS,
                    SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS
                );
            }
            if (cls == FontOptionsScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.LANGUAGE);
            }
            if (cls == SkinCustomizationScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.ONLINE_SKIN);
            }
        }

        if (overhaul.infoScreensEnabled()) {
            if (cls == CreditsAndAttributionScreen.class) {
                return RodelCreditsAndAttributionScreen.fromVanilla((CreditsAndAttributionScreen) screen);
            }
            if (cls == TelemetryInfoScreen.class) {
                return RodelTelemetryInfoScreen.fromVanilla((TelemetryInfoScreen) screen);
            }
            if (cls == OnlineOptionsScreen.class && minecraft != null) {
                return RodelOnlineOptionsScreen.fromVanilla((OnlineOptionsScreen) screen, minecraft.options);
            }
        }

        if (cls == PauseScreen.class && overhaul.pauseMenuEnabled()) {
            PauseScreen pause = (PauseScreen) screen;
            if (pause.showsPauseMenu()) {
                return new RodelPauseScreen(true);
            }
        }

        if (overhaul.worldOptionsEnabled()) {
            if (cls == WorldOptionsScreen.class) {
                WorldOptionsScreen wo = (WorldOptionsScreen) screen;
                return new RodelWorldOptionsScreen(wo.lastScreen, wo.level);
            }
            if (cls == InWorldGameRulesScreen.class) {
                return RodelInWorldGameRulesScreen.fromVanilla((InWorldGameRulesScreen) screen);
            }
            if (cls == RestrictionsScreen.class) {
                return RodelRestrictionsScreen.fromVanilla((RestrictionsScreen) screen);
            }
        }

        if (overhaul.progressionScreensEnabled()) {
            if (cls == StatsScreen.class) {
                return RodelStatsScreen.fromVanilla((StatsScreen) screen);
            }
            if (cls == AdvancementsScreen.class) {
                return RodelAdvancementsScreen.fromVanilla((AdvancementsScreen) screen);
            }
        }

        if (overhaul.deathScreenEnabled()) {
            if (cls == DeathScreen.class) {
                return RodelDeathScreen.fromVanilla((DeathScreen) screen);
            }
            if (cls == DeathScreen.TitleConfirmScreen.class) {
                return RodelDeathTitleConfirmScreen.fromVanilla((DeathScreen.TitleConfirmScreen) screen);
            }
        }

        if (overhaul.socialScreensEnabled()) {
            if (cls == CodeOfConductScreen.class) {
                return RodelCodeOfConductScreen.fromVanilla((CodeOfConductScreen) screen);
            }
            if (cls == FriendsListConfirmScreen.class) {
                return RodelConfirmScreen.fromFriendsListConfirm((FriendsListConfirmScreen) screen, currentScreen);
            }
            if (cls == FriendsOverlayScreen.class) {
                return RodelFriendsOverlayScreen.fromVanilla((FriendsOverlayScreen) screen);
            }
            if (cls == SocialInteractionsScreen.class) {
                return RodelSocialInteractionsScreen.fromVanilla((SocialInteractionsScreen) screen);
            }
        }

        if (overhaul.serverDialogsEnabled()) {
            if (cls == SimpleDialogScreen.class
                || cls == MultiButtonDialogScreen.class
                || cls == DialogListDialogScreen.class
                || cls == ServerLinksDialogScreen.class) {
                return RodelServerDialogScreen.fromVanilla((DialogScreen<?>) screen);
            }
            if (cls == WaitingForResponseScreen.class) {
                return RodelWaitingForResponseScreen.fromVanilla((WaitingForResponseScreen) screen);
            }
            if (cls == DialogScreen.WarningScreen.class && minecraft != null) {
                return RodelDialogWarningScreen.fromVanilla((DialogScreen.WarningScreen) screen, minecraft);
            }
        }

        if (overhaul.reportingScreensEnabled()) {
            if (cls == ReportPlayerScreen.class) {
                return RodelReportPlayerScreen.fromVanilla((ReportPlayerScreen) screen);
            }
            if (cls == ChatReportScreen.class
                || cls == SkinReportScreen.class
                || cls == NameReportScreen.class) {
                return RodelAbuseReportScreen.fromVanilla((AbstractReportScreen<?>) screen);
            }
            if (cls == ChatSelectionScreen.class) {
                return RodelChatSelectionScreen.fromVanilla((ChatSelectionScreen) screen);
            }
            if (cls == ReportReasonSelectionScreen.class) {
                return RodelReportReasonScreen.fromVanilla((ReportReasonSelectionScreen) screen);
            }
            if (cls == DiscardReportWarningScreen.class) {
                return RodelDiscardReportScreen.fromVanilla((DiscardReportWarningScreen) screen);
            }
        }

        if (overhaul.recoveryScreensEnabled()) {
            if (cls == DatapackLoadFailureScreen.class) {
                return RodelConfirmScreen.fromDatapackLoadFailure((DatapackLoadFailureScreen) screen, currentScreen);
            }
            if (cls == RecoverWorldDataScreen.class) {
                return RodelRecoverWorldDataScreen.fromVanilla((RecoverWorldDataScreen) screen, currentScreen);
            }
            if (cls == FileFixerProgressScreen.class) {
                return RodelFileFixerProgressScreen.fromVanilla((FileFixerProgressScreen) screen, currentScreen);
            }
            if (cls == FileFixerAbortedScreen.class) {
                return RodelConfirmScreen.fromFileFixerAborted((FileFixerAbortedScreen) screen, currentScreen);
            }
            if (cls == ErrorScreen.class) {
                return RodelConfirmScreen.fromError((ErrorScreen) screen, minecraft, currentScreen);
            }
            if (cls == OutOfMemoryScreen.class) {
                return RodelConfirmScreen.fromOutOfMemory((OutOfMemoryScreen) screen, minecraft);
            }
            if (cls == UnsupportedGraphicsWarningScreen.class) {
                return RodelUnsupportedGraphicsScreen.fromVanilla((UnsupportedGraphicsWarningScreen) screen, currentScreen);
            }
        }

        if (overhaul.onboardingAndCreditsEnabled() && RodelUiClient.isInitialized()) {
            if (cls == AccessibilityOnboardingScreen.class) {
                return RodelAccessibilityOnboardingScreen.fromVanilla((AccessibilityOnboardingScreen) screen);
            }
            if (cls == WinScreen.class) {
                return RodelWinScreen.fromVanilla((WinScreen) screen, currentScreen);
            }
        }

        if (overhaul.systemDialogsEnabled()) {
            if (cls == DisconnectedScreen.class) {
                DisconnectedScreen ds = (DisconnectedScreen) screen;
                return new RodelDisconnectedScreen(ds.parent, ds.getTitle(), ds.details, ds.buttonText);
            }
            if (cls == SafetyScreen.class) {
                return RodelConfirmScreen.fromSafety((SafetyScreen) screen, minecraft);
            }
            if (cls == PrivacyConfirmLinkScreen.class) {
                return RodelExternalLinkScreen.fromPrivacyConfirmLink((PrivacyConfirmLinkScreen) screen, currentScreen);
            }
            if (cls == ConfirmLinkScreen.class) {
                return RodelExternalLinkScreen.fromConfirmLink((ConfirmLinkScreen) screen, currentScreen);
            }
            if (cls == NoticeWithLinkScreen.class) {
                return RodelExternalLinkScreen.fromNoticeWithLink((NoticeWithLinkScreen) screen, currentScreen);
            }
            if (cls == ConfirmExperimentalFeaturesScreen.class) {
                return RodelConfirmScreen.fromExperimentalFeatures((ConfirmExperimentalFeaturesScreen) screen);
            }
            if (cls == ConfirmExperimentalFeaturesScreen.DetailsScreen.class) {
                return RodelExperimentalDetailsScreen.fromVanilla(
                    (ConfirmExperimentalFeaturesScreen.DetailsScreen) screen,
                    currentScreen
                );
            }
            if (cls == ConfirmScreen.class) {
                return RodelConfirmScreen.fromVanilla((ConfirmScreen) screen);
            }
            if (cls == AlertScreen.class) {
                return RodelConfirmScreen.fromAlert((AlertScreen) screen);
            }
            if (cls == PopupScreen.class) {
                return RodelPopupScreen.fromVanilla((PopupScreen) screen, currentScreen);
            }
        }

        if (overhaul.loadingScreensEnabled() && RodelUiClient.isInitialized()) {
            if (cls == LevelLoadingScreen.class) {
                return RodelLevelLoadingScreen.fromVanilla((LevelLoadingScreen) screen);
            }
            if (cls == ConnectScreen.class) {
                return RodelConnectScreen.fromVanilla((ConnectScreen) screen);
            }
            if (cls == ServerReconfigScreen.class) {
                return RodelServerReconfigScreen.fromVanilla((ServerReconfigScreen) screen);
            }
            if (cls == ProgressScreen.class) {
                return RodelProgressScreen.fromVanilla((ProgressScreen) screen);
            }
            if (cls == GenericWaitingScreen.class) {
                return RodelGenericWaitingScreen.fromVanilla((GenericWaitingScreen) screen, currentScreen);
            }
            if (cls == GenericMessageScreen.class && (minecraft == null || minecraft.gui.overlay() == null)) {
                return RodelGenericMessageScreen.fromVanilla((GenericMessageScreen) screen);
            }
        }

        if (overhaul.worldHubEnabled()) {
            if (cls == SelectWorldScreen.class) {
                return new RodelSelectWorldScreen(((SelectWorldScreen) screen).lastScreen);
            }
            if (cls == CreateWorldScreen.class && minecraft != null) {
                return RodelCreateWorldScreen.fromVanilla(minecraft, (CreateWorldScreen) screen);
            }
            if (cls == EditWorldScreen.class && minecraft != null) {
                return RodelEditWorldScreen.fromVanilla(minecraft, (EditWorldScreen) screen);
            }
            if (cls == OptimizeWorldScreen.class) {
                return RodelOptimizeWorldScreen.fromVanilla((OptimizeWorldScreen) screen);
            }
            if (cls == BackupConfirmScreen.class) {
                return RodelBackupConfirmScreen.fromVanilla((BackupConfirmScreen) screen);
            }
            if (cls == ExperimentsScreen.class) {
                return RodelExperimentsScreen.fromVanilla((ExperimentsScreen) screen);
            }
            if (cls == WorldCreationGameRulesScreen.class) {
                return RodelWorldCreationGameRulesScreen.fromVanilla(
                    (WorldCreationGameRulesScreen) screen,
                    currentScreen
                );
            }
        }

        if (overhaul.worldCustomizersEnabled()) {
            if (cls == CreateFlatWorldScreen.class) {
                return RodelCreateFlatWorldScreen.fromVanilla((CreateFlatWorldScreen) screen);
            }
            if (cls == PresetFlatWorldScreen.class) {
                return RodelPresetFlatWorldScreen.fromVanilla((PresetFlatWorldScreen) screen);
            }
            if (cls == CreateBuffetWorldScreen.class) {
                return RodelCreateBuffetWorldScreen.fromVanilla((CreateBuffetWorldScreen) screen);
            }
        }

        if (overhaul.multiplayerHubEnabled()) {
            if (cls == JoinMultiplayerScreen.class) {
                return new RodelMultiplayerScreen(((JoinMultiplayerScreen) screen).lastScreen);
            }
            if (cls == DirectJoinServerScreen.class) {
                return RodelDirectJoinServerScreen.fromVanilla((DirectJoinServerScreen) screen);
            }
            if (cls == ManageServerScreen.class) {
                return RodelManageServerScreen.fromVanilla((ManageServerScreen) screen);
            }
        }

        if (cls == PackSelectionScreen.class && overhaul.packManagerEnabled()) {
            PackSelectionScreen vanilla = (PackSelectionScreen) screen;
            vanilla.closeWatcher();
            PackSelectionModel model = vanilla.model;
            return new RodelPackSelectionScreen(
                model.repository,
                model.output,
                vanilla.packDir,
                vanilla.getTitle(),
                currentScreen
            );
        }

        if (overhaul.containerScreensEnabled() && minecraft != null && minecraft.player != null) {
            if (cls == InventoryScreen.class) {
                if (minecraft.player.hasInfiniteMaterials() && minecraft.player.connection != null) {
                    return new RodelCreativeModeInventoryScreen(
                        minecraft.player,
                        minecraft.player.connection.enabledFeatures(),
                        minecraft.options.operatorItemsTab().get()
                    );
                }
                return RodelInventoryScreen.fromVanilla((InventoryScreen) screen, minecraft.player);
            }
            if (cls == CraftingScreen.class) {
                return RodelCraftingScreen.fromVanilla((CraftingScreen) screen, minecraft.player.getInventory());
            }
            if (cls == ContainerScreen.class) {
                return RodelChestScreen.fromVanilla((ContainerScreen) screen, minecraft.player.getInventory());
            }
            if (cls == ShulkerBoxScreen.class) {
                return RodelShulkerBoxScreen.fromVanilla((ShulkerBoxScreen) screen, minecraft.player.getInventory());
            }
            if (cls == DispenserScreen.class) {
                return RodelDispenserScreen.fromVanilla((DispenserScreen) screen, minecraft.player.getInventory());
            }
            if (cls == HopperScreen.class) {
                return RodelHopperScreen.fromVanilla((HopperScreen) screen, minecraft.player.getInventory());
            }
            if (cls == CrafterScreen.class) {
                return RodelCrafterScreen.fromVanilla((CrafterScreen) screen, minecraft.player.getInventory());
            }
            if (cls == FurnaceScreen.class) {
                return RodelFurnaceScreen.fromVanilla((FurnaceScreen) screen, minecraft.player.getInventory());
            }
            if (cls == BlastFurnaceScreen.class) {
                return RodelBlastFurnaceScreen.fromVanilla((BlastFurnaceScreen) screen, minecraft.player.getInventory());
            }
            if (cls == SmokerScreen.class) {
                return RodelSmokerScreen.fromVanilla((SmokerScreen) screen, minecraft.player.getInventory());
            }
            if (cls == BrewingStandScreen.class) {
                return RodelBrewingStandScreen.fromVanilla((BrewingStandScreen) screen, minecraft.player.getInventory());
            }
            if (cls == AnvilScreen.class) {
                return RodelAnvilScreen.fromVanilla((AnvilScreen) screen, minecraft.player.getInventory());
            }
            if (cls == SmithingScreen.class) {
                return RodelSmithingScreen.fromVanilla((SmithingScreen) screen, minecraft.player.getInventory());
            }
            if (cls == EnchantmentScreen.class) {
                return RodelEnchantmentScreen.fromVanilla((EnchantmentScreen) screen, minecraft.player.getInventory());
            }
            if (cls == GrindstoneScreen.class) {
                return RodelGrindstoneScreen.fromVanilla((GrindstoneScreen) screen, minecraft.player.getInventory());
            }
            if (cls == StonecutterScreen.class) {
                return RodelStonecutterScreen.fromVanilla((StonecutterScreen) screen, minecraft.player.getInventory());
            }
            if (cls == LoomScreen.class) {
                return RodelLoomScreen.fromVanilla((LoomScreen) screen, minecraft.player.getInventory());
            }
            if (cls == CartographyTableScreen.class) {
                return RodelCartographyTableScreen.fromVanilla((CartographyTableScreen) screen, minecraft.player.getInventory());
            }
            if (cls == BeaconScreen.class) {
                return RodelBeaconScreen.fromVanilla((BeaconScreen) screen, minecraft.player.getInventory());
            }
            if (cls == MerchantScreen.class) {
                return RodelMerchantScreen.fromVanilla((MerchantScreen) screen, minecraft.player.getInventory());
            }
            if (cls == HorseInventoryScreen.class) {
                return RodelHorseInventoryScreen.fromVanilla((HorseInventoryScreen) screen, minecraft.player.getInventory());
            }
            if (cls == NautilusInventoryScreen.class) {
                return RodelNautilusInventoryScreen.fromVanilla((NautilusInventoryScreen) screen, minecraft.player.getInventory());
            }
            if (cls == CreativeModeInventoryScreen.class) {
                return RodelCreativeModeInventoryScreen.fromVanilla((CreativeModeInventoryScreen) screen, minecraft.player);
            }
        }

        if (RodelUiConfig.get().ingameHudEnabled()) {
            if (cls == ChatScreen.class) {
                ChatScreen vanilla = (ChatScreen) screen;
                return new RodelChatScreen(vanilla.initial, vanilla.isDraft);
            }
            if (cls == InBedChatScreen.class) {
                InBedChatScreen vanilla = (InBedChatScreen) screen;
                return new RodelInBedChatScreen(vanilla.initial, vanilla.isDraft);
            }
        }

        if (overhaul.debugOverlaysEnabled()) {
            if (cls == GameModeSwitcherScreen.class) {
                return new RodelGameModeSwitcherScreen();
            }
            if (cls == DebugOptionsScreen.class) {
                return new RodelDebugOptionsScreen();
            }
        }

        if (overhaul.booksAndSignsEnabled()) {
            if (cls == BookViewScreen.class) {
                return RodelBookViewScreen.fromVanilla((BookViewScreen) screen);
            }
            if (cls == LecternScreen.class && minecraft != null && minecraft.player != null) {
                return RodelLecternScreen.fromVanilla((LecternScreen) screen, minecraft.player.getInventory());
            }
            if (cls == BookEditScreen.class) {
                return RodelBookEditScreen.fromVanilla((BookEditScreen) screen);
            }
            if (cls == BookSignScreen.class) {
                return RodelBookSignScreen.fromVanilla((BookSignScreen) screen);
            }
            if (cls == SignEditScreen.class) {
                boolean filtered = minecraft != null && minecraft.isTextFilteringEnabled();
                return RodelSignEditScreen.fromVanilla((SignEditScreen) screen, filtered);
            }
            if (cls == HangingSignEditScreen.class) {
                boolean filtered = minecraft != null && minecraft.isTextFilteringEnabled();
                return RodelHangingSignEditScreen.fromVanilla((HangingSignEditScreen) screen, filtered);
            }
        }

        if (overhaul.technicalBlocksEnabled()) {
            if (cls == CommandBlockEditScreen.class) {
                return RodelCommandBlockEditScreen.fromVanilla((CommandBlockEditScreen) screen);
            }
            if (cls == MinecartCommandBlockEditScreen.class) {
                return RodelMinecartCommandBlockEditScreen.fromVanilla((MinecartCommandBlockEditScreen) screen);
            }
            if (cls == StructureBlockEditScreen.class) {
                return RodelStructureBlockEditScreen.fromVanilla((StructureBlockEditScreen) screen);
            }
            if (cls == JigsawBlockEditScreen.class) {
                return RodelJigsawBlockEditScreen.fromVanilla((JigsawBlockEditScreen) screen);
            }
            if (cls == TestBlockEditScreen.class) {
                return RodelTestBlockEditScreen.fromVanilla((TestBlockEditScreen) screen, minecraft);
            }
            if (cls == TestInstanceBlockEditScreen.class) {
                return RodelTestInstanceBlockEditScreen.fromVanilla((TestInstanceBlockEditScreen) screen);
            }
        }

        if (overhaul.realmsScreensEnabled()) {
            if (cls == RealmsMainScreen.class) {
                return RodelRealmsMainScreen.fromVanilla((RealmsMainScreen) screen);
            }
            if (cls == RealmsNotificationsScreen.class) {
                return RodelRealmsNotificationsScreen.fromVanilla((RealmsNotificationsScreen) screen, currentScreen);
            }
            if (cls == RealmsPendingInvitesScreen.class) {
                return RodelRealmsPendingInvitesScreen.fromVanilla((RealmsPendingInvitesScreen) screen);
            }
            if (cls == RealmsConfigureWorldScreen.class) {
                return RodelRealmsConfigureWorldScreen.fromVanilla((RealmsConfigureWorldScreen) screen);
            }
            if (cls == RealmsSlotOptionsScreen.class) {
                return RodelRealmsSlotOptionsScreen.fromVanilla((RealmsSlotOptionsScreen) screen);
            }
            if (cls == RealmsBackupScreen.class) {
                return RodelRealmsBackupScreen.fromVanilla((RealmsBackupScreen) screen);
            }
            if (cls == RealmsBackupInfoScreen.class) {
                return RodelRealmsBackupInfoScreen.fromVanilla((RealmsBackupInfoScreen) screen);
            }
            if (cls == RealmsInviteScreen.class) {
                return RodelRealmsInviteScreen.fromVanilla((RealmsInviteScreen) screen);
            }
            if (cls == RealmsInviteCodesScreen.class) {
                return RodelRealmsInviteCodesScreen.fromVanilla((RealmsInviteCodesScreen) screen);
            }
            if (cls == RealmsEditInviteCodeScreen.class) {
                return RodelRealmsEditInviteCodeScreen.fromVanilla((RealmsEditInviteCodeScreen) screen);
            }
            if (cls == RealmsPreferredRegionSelectionScreen.class) {
                return RodelRealmsPreferredRegionScreen.fromVanilla((RealmsPreferredRegionSelectionScreen) screen);
            }
            if (cls == RealmsJoinRealmWithCodeScreen.class) {
                return RodelRealmsJoinCodeScreen.fromVanilla((RealmsJoinRealmWithCodeScreen) screen);
            }
            if (cls == RealmsCreateRealmScreen.class) {
                return RodelRealmsCreateRealmScreen.fromVanilla((RealmsCreateRealmScreen) screen);
            }
            if (cls == RealmsResetWorldScreen.class) {
                return RodelRealmsResetWorldScreen.fromVanilla((RealmsResetWorldScreen) screen);
            }
            if (cls == RealmsSelectWorldTemplateScreen.class) {
                return RodelRealmsSelectTemplateScreen.fromVanilla((RealmsSelectWorldTemplateScreen) screen, currentScreen);
            }
            if (cls == RealmsSelectFileToUploadScreen.class) {
                return RodelRealmsSelectFileToUploadScreen.fromVanilla((RealmsSelectFileToUploadScreen) screen);
            }
            if (cls == RealmsUploadScreen.class) {
                return RodelRealmsUploadScreen.fromVanilla((RealmsUploadScreen) screen);
            }
            if (cls == RealmsDownloadLatestWorldScreen.class) {
                return RodelRealmsDownloadWorldScreen.fromVanilla((RealmsDownloadLatestWorldScreen) screen);
            }
            if (cls == RealmsBrokenWorldScreen.class) {
                return RodelRealmsBrokenWorldScreen.fromVanilla((RealmsBrokenWorldScreen) screen);
            }
            if (cls == RealmsLongRunningMcoTaskScreen.class) {
                return RodelRealmsLongRunningTaskScreen.fromVanilla((RealmsLongRunningMcoTaskScreen) screen);
            }
            if (cls == RealmsLongRunningMcoConnectTaskScreen.class) {
                return RodelRealmsConnectTaskScreen.fromVanilla((RealmsLongRunningMcoConnectTaskScreen) screen);
            }
            if (cls == RealmsPdpScreen.class) {
                return RodelRealmsPdpScreen.fromVanilla((RealmsPdpScreen) screen);
            }
            if (cls == RealmsConfirmScreen.class) {
                return RodelConfirmScreen.fromRealmsConfirm((RealmsConfirmScreen) screen, currentScreen);
            }
            if (cls == RealmsGenericErrorScreen.class) {
                return RodelConfirmScreen.fromRealmsError((RealmsGenericErrorScreen) screen, currentScreen);
            }
            if (cls == RealmsClientOutdatedScreen.class) {
                return RodelConfirmScreen.fromRealmsOutdated((RealmsClientOutdatedScreen) screen, currentScreen);
            }
            if (cls == RealmsTermsScreen.class) {
                return RodelConfirmScreen.fromRealmsTerms((RealmsTermsScreen) screen, currentScreen);
            }
            if (cls == RealmsParentalConsentScreen.class) {
                return RodelConfirmScreen.fromRealmsParentalConsent((RealmsParentalConsentScreen) screen, currentScreen);
            }
        }

        return screen;
    }
}
