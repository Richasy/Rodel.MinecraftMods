package io.github.richasy.rodel.ui.mc.gametest;

import com.google.common.collect.ImmutableList;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AnchorSlot;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.LocalBlurPanel;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.adapter.RodelAbuseReportScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelAccessibilityOnboardingScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelAdvancementsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackupConfirmScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelChatSelectionScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCodeOfConductScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelConfirmScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateBuffetWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateFlatWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreditsAndAttributionScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDeathScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDeathTitleConfirmScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDialogWarningScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelEditWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelExperimentsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelExternalLinkScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelFileFixerProgressScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelFriendsOverlayScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelGenericMessageScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelGenericWaitingScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelInWorldGameRulesScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelLevelLoadingScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelMultiplayerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelOnlineOptionsScreen;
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
import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSocialInteractionsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelStatsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTelemetryInfoScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelUnsupportedGraphicsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWaitingForResponseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWidgetGalleryScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWinScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWorldOptionsScreen;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.RodelCraftingScreen;
import io.github.richasy.rodel.ui.mc.container.RodelInventoryScreen;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.hud.RodelChatScreen;
import io.github.richasy.rodel.ui.mc.hud.RodelHudBatch1Controller;
import io.github.richasy.rodel.ui.mc.hud.RodelHudBatch2Controller;
import io.github.richasy.rodel.ui.mc.hud.RodelHudController;
import io.github.richasy.rodel.ui.mc.hud.RodelInBedChatScreen;
import io.github.richasy.rodel.ui.mc.hud.vitals.HudVitalsAtlasRenderer;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import io.github.richasy.rodel.ui.mc.render.diorama.DioramaPipelines;
import io.github.richasy.rodel.ui.mc.render.diorama.LoadingDioramaRenderer;
import io.github.richasy.rodel.ui.mc.render.diorama.WorldDioramaRenderer;
import io.github.richasy.rodel.ui.screens.hud.DemoTimerView;
import io.github.richasy.rodel.ui.screens.hud.HudRichText;
import io.github.richasy.rodel.ui.screens.hud.HudView;
import io.github.richasy.rodel.ui.screens.hud.SavingIndicatorView;
import io.github.richasy.rodel.ui.screens.hud.SubtitlesHudState;
import io.github.richasy.rodel.ui.screens.hud.TabListHudState;
import io.github.richasy.rodel.ui.screens.hud.TabListHudView;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState;
import io.github.richasy.rodel.ui.screens.hud.ToastHudView;
import io.github.richasy.rodel.ui.screens.pause.StatsState;
import io.github.richasy.rodel.ui.screens.reporting.AbuseReportComposerState;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchState;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import io.github.richasy.rodel.ui.screens.title.TitleScreenView;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldSection;
import io.github.richasy.rodel.ui.screens.worlds.WorldFilterMode;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.FileFixerAbortedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.GenericWaitingScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.PresetFlatWorldScreen;
import net.minecraft.client.gui.screens.PrivacyConfirmLinkScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.RecoverWorldDataScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.gui.screens.dialog.DialogScreens;
import net.minecraft.client.gui.screens.dialog.WaitingForResponseScreen;
import net.minecraft.client.gui.screens.friends.FriendsListConfirmScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.multiplayer.CodeOfConductScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.RestrictionsScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.reporting.ChatReportScreen;
import net.minecraft.client.gui.screens.reporting.ChatSelectionScreen;
import net.minecraft.client.gui.screens.reporting.NameReportScreen;
import net.minecraft.client.gui.screens.reporting.ReportPlayerScreen;
import net.minecraft.client.gui.screens.reporting.ReportReasonSelectionScreen;
import net.minecraft.client.gui.screens.reporting.SkinReportScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.gui.screens.worldselection.FileFixerProgressScreen;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.chat.ChatAbilities;
import net.minecraft.client.multiplayer.chat.ChatLog;
import net.minecraft.client.multiplayer.chat.ChatRestriction;
import net.minecraft.client.multiplayer.chat.ChatTrustLevel;
import net.minecraft.client.multiplayer.chat.LoggedChatMessage;
import net.minecraft.client.multiplayer.chat.report.AbuseReportSender;
import net.minecraft.client.multiplayer.chat.report.ChatReport;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportReason;
import net.minecraft.client.multiplayer.chat.report.ReportType;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FilterMask;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.SignedMessageBody;
import net.minecraft.network.chat.SignedMessageLink;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerLinks;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.DialogListDialog;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.ServerLinksDialog;
import net.minecraft.server.dialog.body.ItemBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.BooleanInput;
import net.minecraft.server.dialog.input.NumberRangeInput;
import net.minecraft.server.dialog.input.SingleOptionInput;
import net.minecraft.server.level.progress.ChunkLoadStatusView;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.stats.Stats;
import net.minecraft.util.CommonLinks;
import net.minecraft.util.worldupdate.UpgradeProgress;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.lwjgl.sdl.SDLKeyboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Real Minecraft 26.3 Vulkan 1.4 E2E verification exercising:
 * - Genuine standalone {@link RodelTitleScreen} replacement (zero vanilla TitleScreen overlay)
 * - Real MC 26.3 SDL 3.4 mouse clicks ({@code InputConstants.MOUSE_BUTTON_LEFT == 1}) and keyboard shortcuts
 * - All 12 RenderPearl SPIR-V pipelines (including Win10 Fluent Reveal), Microsoft Fluent System Icons TTF, 4K vista, and 0 Vulkan leaks.
 */
public final class RodelUiVulkanGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-VulkanTest");

    @Override
    public void runTest(ClientGameTestContext context) {
        // 1. Verify Minecraft opens our standalone RodelTitleScreen directly (NOT vanilla TitleScreen!).
        context.waitForScreen(RodelTitleScreen.class);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.runOnClient(mc -> {
            mc.options.guiScale().set(2);
            mc.options.highContrast().set(false);
            mc.getLanguageManager().setSelected("zh_cn");
            mc.options.languageCode = "zh_cn";
            mc.reloadResourcePacks();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(12);

        String backend = context.computeOnClient(mc -> RodelPipelines.backendName());
        LOGGER.info("Active RenderPearl backend: {}", backend);
        String expectedBackend = System.getProperty("rodel.gametest.backend", "vulkan").toLowerCase();
        if (backend == null || !backend.toLowerCase().contains(expectedBackend)) {
            throw new AssertionError("Expected " + expectedBackend + " backend, got: " + backend);
        }
        // Verify cleanCaption strips ASCII "...", U+2026 (…), and Classical Chinese lzh U+22EF (⋯).
        if (!"文".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("文\u22EF"))
            || !"置設".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("置設\u22EF"))
            || !"Options".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("Options..."))
            || !"选项".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("选项……"))) {
            throw new AssertionError("RodelBackdropScreen.cleanCaption failed to strip trailing ellipses");
        }
        boolean allOk = context.computeOnClient(mc ->
            RodelPipelines.available()
                && RodelPipelines.revealAvailable()
                && RodelPipelines.textAvailable()
                && RodelPipelines.blurAvailable()
                && RodelPipelines.progressiveBlurAvailable()
                && RodelPipelines.iconAvailable()
                && TitlePipelines.backdropAvailable()
                && TitlePipelines.atmosphereAvailable()
                && TitlePipelines.poster3dAvailable()
                && TitlePipelines.posterResolveAvailable()
                && RodelFontEngine.get().isAvailable()
                && RodelFontEngine.get().fluentIconsAvailable()
        );
        if (!allOk) {
            throw new AssertionError("One or more Rodel UI v0.7 Vulkan SPIR-V pipelines / FreeType / Fluent Icons failed to initialize!");
        }

        RodelTitleScreen screen = requireScreen(context);
        double scaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double scaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        String focus = System.getProperty("rodel.gametest.focus", "").trim().toLowerCase(java.util.Locale.ROOT);
        if ("external_mods_compat".equals(focus)) {
            RodelExternalModsCompatE2eSuite.run(context, scaleX, scaleY);
            return;
        }
        if ("jei_overhaul".equals(focus)) {
            String backendTag = System.getProperty("rodel.gametest.backend", "vulkan");
            RodelJeiOverhaulE2eSuite.run(context, scaleX, scaleY, backendTag);
            return;
        }
        if ("cross_mod_sdk_v04".equals(focus)) {
            RodelCrossModSdkE2eSuite.run(context, scaleX, scaleY);
            return;
        }
        if ("immersive_camera".equals(focus)) {
            String backendTag = System.getProperty("rodel.gametest.backend", "vulkan");
            RodelImmersiveCameraE2eSuite.run(context, scaleX, scaleY, backendTag);
            return;
        }
        if ("immersive_record".equals(focus)) {
            RodelImmersiveCameraE2eSuite.recordVideoClips(context, scaleX, scaleY);
            return;
        }
        if ("worlds".equals(focus)) {
            context.runOnClient(mc -> {
                RodelUiConfig.get().setStylizedBackdrop(true);
                screen.setThemeMode(ThemeMode.DARK, true);
                screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            });
            waitUntilSettled(context);
            verifySingleplayerWorldHub(context, scaleX, scaleY);
            LOGGER.info("Focused Singleplayer World Hub Vulkan 1.4 verification passed!");
            return;
        }
        if ("loading_gif".equals(focus)) {
            context.runOnClient(mc -> {
                RodelUiConfig.get().setStylizedBackdrop(true);
                screen.setThemeMode(ThemeMode.DARK, true);
                screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            });
            waitUntilSettled(context);
            captureLoadingProgressSequence(context, ThemeMode.DARK, "gif_dark");
            captureLoadingProgressSequence(context, ThemeMode.LIGHT, "gif_light");

            // Verify real brand-new world creation triggers RodelLevelLoadingScreen + live 3D LoadingDioramaRenderer frames!
            context.runOnClient(mc -> {
                RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                LoadingDioramaRenderer.get().resetRenderedFrames();
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            });
            context.waitForScreen(RodelTitleScreen.class);
            waitUntilSettled(context);

            Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
            context.getInput().setCursorPos(
                (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelSelectWorldScreen.class);
            context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
            context.waitTicks(6);
            Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelCreateWorldScreen.class);
            context.waitTicks(8);
            Rect submitBtn = context.computeOnClient(mc ->
                ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
            );
            context.getInput().setCursorPos(
                (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null);
            int freshWorldDioramaFrames = context.computeOnClient(mc -> LoadingDioramaRenderer.get().renderedFrames());
            LOGGER.info("Real brand-new world creation rendered {} live 3D LoadingDioramaRenderer frames!", freshWorldDioramaFrames);
            if (freshWorldDioramaFrames <= 0) {
                throw new AssertionError("Expected real brand-new world creation to render live 3D LoadingDioramaRenderer frames!");
            }
            context.runOnClient(mc -> mc.disconnectWithProgressScreen());
            context.waitFor(mc -> mc.level == null);
            context.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(4);
            return;
        }
        if ("batch1".equals(focus)) {
            context.runOnClient(mc -> {
                RodelUiConfig.get().setStylizedBackdrop(true);
                screen.setThemeMode(ThemeMode.DARK, true);
                screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            });
            waitUntilSettled(context);
            verifyBatch1FrontendScreens(context, scaleX, scaleY);

            // Create a live 3D world to verify InWorldGameRulesScreen and DeathScreen on Vulkan 1.4!
            Rect spBoundsFocus = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
            context.getInput().setCursorPos(
                (spBoundsFocus.x() + spBoundsFocus.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (spBoundsFocus.y() + spBoundsFocus.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelSelectWorldScreen.class);
            context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
            context.waitTicks(6);
            Rect createFocus = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
            context.getInput().setCursorPos(
                (createFocus.x() + createFocus.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (createFocus.y() + createFocus.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelCreateWorldScreen.class);
            context.waitTicks(10);
            Rect submitFocus = context.computeOnClient(mc ->
                ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
            );
            context.getInput().setCursorPos(
                (submitFocus.x() + submitFocus.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (submitFocus.y() + submitFocus.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
            context.waitTicks(20);

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(RodelPauseScreen.class);
            context.waitTicks(8);
            verifyBatch1InWorldScreens(context, scaleX, scaleY);

            // Cleanly disconnect back to Title Screen so shutdown has 0 Vulkan leaks.
            Rect discFocus = context.computeOnClient(mc ->
                ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
            );
            context.getInput().setCursorPos(
                (discFocus.x() + discFocus.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (discFocus.y() + discFocus.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
            context.waitTicks(4);
            context.runOnClient(mc -> {
                if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                    mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
                }
            });
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(6);
            LOGGER.info("Focused Batch 1 Built-In Screens Vulkan 1.4 verification passed!");
            return;
        }
        if ("batch2".equals(focus)) {
            context.runOnClient(mc -> {
                RodelUiConfig.get().setStylizedBackdrop(true);
                screen.setThemeMode(ThemeMode.DARK, true);
                screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            });
            waitUntilSettled(context);
            verifyBatch2FrontendScreens(context, scaleX, scaleY);

            // Create a live 3D world to verify StatsScreen and AdvancementsScreen on Vulkan 1.4!
            Rect spBoundsB2 = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
            context.getInput().setCursorPos(
                (spBoundsB2.x() + spBoundsB2.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (spBoundsB2.y() + spBoundsB2.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelSelectWorldScreen.class);
            context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
            context.waitTicks(6);
            Rect createB2 = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
            context.getInput().setCursorPos(
                (createB2.x() + createB2.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (createB2.y() + createB2.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelCreateWorldScreen.class);
            context.waitTicks(10);
            Rect submitB2 = context.computeOnClient(mc ->
                ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
            );
            context.getInput().setCursorPos(
                (submitB2.x() + submitB2.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (submitB2.y() + submitB2.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
            context.waitTicks(20);

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(RodelPauseScreen.class);
            context.waitTicks(8);
            verifyBatch2InWorldScreens(context, scaleX, scaleY);

            Rect discB2 = context.computeOnClient(mc ->
                ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
            );
            context.getInput().setCursorPos(
                (discB2.x() + discB2.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (discB2.y() + discB2.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
            context.waitTicks(4);
            context.runOnClient(mc -> {
                if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                    mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
                }
            });
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(6);
            LOGGER.info("Focused Batch 2 Built-In Screens Vulkan 1.4 verification passed!");
            return;
        }
        if ("batch3".equals(focus)) {
            context.runOnClient(mc -> {
                RodelUiConfig.get().setStylizedBackdrop(true);
                screen.setThemeMode(ThemeMode.DARK, true);
                screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            });
            waitUntilSettled(context);
            verifyBatch3FrontendScreens(context, scaleX, scaleY);

            // Create a live 3D world to verify SocialInteractionsScreen and In-World Server Dialog on Vulkan 1.4!
            Rect spBoundsB3 = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
            context.getInput().setCursorPos(
                (spBoundsB3.x() + spBoundsB3.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (spBoundsB3.y() + spBoundsB3.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelSelectWorldScreen.class);
            context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
            context.waitTicks(6);
            Rect createB3 = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
            context.getInput().setCursorPos(
                (createB3.x() + createB3.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (createB3.y() + createB3.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelCreateWorldScreen.class);
            context.waitTicks(10);
            Rect submitB3 = context.computeOnClient(mc ->
                ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
            );
            context.getInput().setCursorPos(
                (submitB3.x() + submitB3.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (submitB3.y() + submitB3.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
            context.waitTicks(20);

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(RodelPauseScreen.class);
            context.waitTicks(8);
            verifyBatch3InWorldScreens(context, scaleX, scaleY);

            Rect discB3 = context.computeOnClient(mc ->
                ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
            );
            context.getInput().setCursorPos(
                (discB3.x() + discB3.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (discB3.y() + discB3.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
            context.waitTicks(4);
            context.runOnClient(mc -> {
                if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                    mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
                }
            });
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(6);
            LOGGER.info("Focused Batch 3 Social & Server Dialogs Vulkan 1.4 verification passed!");
            return;
        }
        if ("batch4".equals(focus)) {
            context.runOnClient(mc -> {
                RodelUiConfig.get().setStylizedBackdrop(true);
                screen.setThemeMode(ThemeMode.DARK, true);
                screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            });
            waitUntilSettled(context);
            verifyBatch4FrontendScreens(context, scaleX, scaleY);

            // Create a live 3D world to verify the 6 Abuse Reporting screens (including PlayerEntry + live 3D skin preview) in-world!
            Rect spBoundsB4 = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
            context.getInput().setCursorPos(
                (spBoundsB4.x() + spBoundsB4.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (spBoundsB4.y() + spBoundsB4.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelSelectWorldScreen.class);
            context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
            context.waitTicks(6);
            Rect createB4 = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
            context.getInput().setCursorPos(
                (createB4.x() + createB4.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (createB4.y() + createB4.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(RodelCreateWorldScreen.class);
            context.waitTicks(10);
            Rect submitB4 = context.computeOnClient(mc ->
                ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
            );
            context.getInput().setCursorPos(
                (submitB4.x() + submitB4.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (submitB4.y() + submitB4.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
            context.waitTicks(20);

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(RodelPauseScreen.class);
            context.waitTicks(8);
            verifyBatch4InWorldScreens(context, scaleX, scaleY);

            Rect discB4 = context.computeOnClient(mc ->
                ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
            );
            context.getInput().setCursorPos(
                (discB4.x() + discB4.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (discB4.y() + discB4.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
            context.waitTicks(4);
            context.runOnClient(mc -> {
                if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                    mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
                }
            });
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(6);
            LOGGER.info("Focused Batch 4 Recovery, Onboarding, Credits & Abuse Reporting Vulkan 1.4 verification passed!");
            return;
        }
        if ("hud_foundation".equals(focus)) {
            verifyHudFoundationSmoke(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("hud".equals(focus)) {
            verifyIngameHudScenicE2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("containers".equals(focus)) {
            verifyIngameContainersPrototypeE2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("containers_all".equals(focus)) {
            RodelContainersE2eSuite.runAllContainersE2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("remaining_ingame".equals(focus)) {
            RodelRemainingInGameE2eSuite.runRemainingInGameE2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("realms_and_routes".equals(focus)) {
            RodelRealmsAndRoutesE2eSuite.runRealmsAndRoutesE2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("pregame_ornaments".equals(focus)) {
            verifyPregameOrnamentsE2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("popup_and_death_confirm".equals(focus)) {
            verifyPopupAndDeathConfirmE2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("hud_batch1".equals(focus)) {
            verifyHudBatch1E2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("hud_batch2".equals(focus)) {
            verifyHudBatch2E2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("hud_batch3".equals(focus)) {
            verifyHudBatch3E2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("hud_batch4".equals(focus)) {
            verifyHudBatch4E2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("hud_b123".equals(focus)) {
            verifyHudBatch1E2e(context, scaleX, scaleY, expectedBackend);
            verifyHudBatch2E2e(context, scaleX, scaleY, expectedBackend);
            verifyHudBatch3E2e(context, scaleX, scaleY, expectedBackend);
            return;
        }
        if ("hud_all".equals(focus)) {
            verifyHudBatch1E2e(context, scaleX, scaleY, expectedBackend);
            verifyHudBatch2E2e(context, scaleX, scaleY, expectedBackend);
            verifyHudBatch3E2e(context, scaleX, scaleY, expectedBackend);
            verifyHudBatch4E2e(context, scaleX, scaleY, expectedBackend);
            return;
        }

        // 2. Capture SIDEBAR (Dark + Hover + Light) with centered clean version line (no tagline).
        context.runOnClient(mc -> {
            RodelUiConfig.get().setStylizedBackdrop(true);
            screen.setThemeMode(ThemeMode.DARK, true);
            screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        context.getInput().setCursorPos(960, 360);
        waitUntilSettled(context);
        Path s1 = context.takeScreenshot("01_sidebar_dark_clean");
        LOGGER.info("Captured: {}", s1);

        // Hover Multiplayer (smooth per-item hover background & text animation, NO selection indicator!).
        Rect mpBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("multiplayer").bounds());
        context.getInput().setCursorPos(
            (mpBounds.x() + mpBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (mpBounds.y() + mpBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(8);
        Path s2 = context.takeScreenshot("02_sidebar_dark_hover");
        LOGGER.info("Captured: {}", s2);

        // 3. Hover Layout Toggle icon to visually audit the rounded frosted Acrylic Fluent tooltip, then click via SDL3!
        Rect layoutBtn = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("layout-toggle").bounds());
        context.getInput().setCursorPos(
            (layoutBtn.x() + layoutBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (layoutBtn.y() + layoutBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(10);
        Path sTip = context.takeScreenshot("02b_sidebar_tooltip_and_critical_quit");
        LOGGER.info("Captured: {}", sTip);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitUntilSettled(context);
        TitleLayoutVariant afterClick = context.computeOnClient(mc -> requireScreen(context).layoutVariant());
        if (afterClick != TitleLayoutVariant.CENTERED) {
            throw new AssertionError("Expected SDL3 left click on layout-toggle to switch to CENTERED, got: " + afterClick);
        }
        Path s3 = context.takeScreenshot("03_centered_after_real_click");
        LOGGER.info("Captured: {}", s3);

        // 4. Test REAL SDL3 F8 shortcut (KEY_F8 == 65) toggling back to SIDEBAR!
        context.getInput().pressKey(InputConstants.KEY_F8);
        waitUntilSettled(context);
        TitleLayoutVariant afterF8 = context.computeOnClient(mc -> requireScreen(context).layoutVariant());
        if (afterF8 != TitleLayoutVariant.SIDEBAR) {
            throw new AssertionError("Expected SDL3 KEY_F8 to toggle back to SIDEBAR, got: " + afterF8);
        }

        // 4b. Test Title Screen independent anchored Language Flyout via REAL SDL3 left click!
        Rect langBtnBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("language").bounds());
        context.getInput().setCursorPos(
            (langBtnBounds.x() + langBtnBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (langBtnBounds.y() + langBtnBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(18);

        boolean flyoutOk = context.computeOnClient(mc -> {
            RodelTitleScreen ts = requireScreen(context);
            if (!ts.uiRoot().overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID)) {
                throw new AssertionError("Expected clicking Title Screen language icon to open independent Flyout");
            }
            UiNode<?> flyout = ts.uiRoot().overlays().top().content();
            UiNode<?> zhRow = flyout.findById("title-language-row-zh_cn");
            ScrollArea sc = (ScrollArea) flyout.findById("title-language-scroll");
            if (zhRow == null || sc == null) {
                throw new AssertionError("Missing zh_cn row or scroll area in Title Language Flyout");
            }
            if (zhRow.bounds().y() < sc.bounds().y() - 2f || zhRow.bounds().bottom() > sc.bounds().bottom() + 2f) {
                throw new AssertionError("Expected Title Language Flyout to auto-scroll active zh_cn into view: "
                    + zhRow.bounds() + " vs " + sc.bounds());
            }
            return true;
        });
        if (!flyoutOk) {
            throw new AssertionError("Language Flyout verification failed");
        }
        // Hover zh_cn row so Fluent Reveal + flag + active Selection Indicator are captured clearly
        Rect zhFlyoutRow = context.computeOnClient(mc ->
            requireScreen(context).uiRoot().overlays().top().content().findById("title-language-row-zh_cn").transformedBounds()
        );
        context.getInput().setCursorPos(
            (zhFlyoutRow.x() + zhFlyoutRow.width() * 0.45) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (zhFlyoutRow.y() + zhFlyoutRow.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("04_title_language_flyout_dark"));

        // Filter to showcase standard + special badges (en_pt Pirate, en_ud Upside-down, en_gb, en_us, etc.)
        context.runOnClient(mc -> {
            RodelTitleScreen ts = requireScreen(context);
            UiNode<?> flyout = ts.uiRoot().overlays().top().content();
            if (flyout.findById("title-language-filter") instanceof TextInput filter) {
                if (ts.uiRoot().focusedNode() != filter) {
                    throw new AssertionError("Expected title-language-filter to be auto-focused on open");
                }
                for (char c : "en_".toCharArray()) {
                    ts.uiRoot().charTyped(c);
                }
            }
        });
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("04b_title_language_flyout_special_dark"));

        // Click Locate Current Language button via REAL SDL3 click -> clears filter and scrolls back to zh_cn!
        Rect locateBtnBounds = context.computeOnClient(mc ->
            requireScreen(context).uiRoot().overlays().top().content().findById("title-language-locate").transformedBounds()
        );
        context.getInput().setCursorPos(
            (locateBtnBounds.x() + locateBtnBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (locateBtnBounds.y() + locateBtnBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(20);
        context.runOnClient(mc -> {
            UiNode<?> flyout = requireScreen(context).uiRoot().overlays().top().content();
            TextInput filter = (TextInput) flyout.findById("title-language-filter");
            UiNode<?> zhRow = flyout.findById("title-language-row-zh_cn");
            ScrollArea sc = (ScrollArea) flyout.findById("title-language-scroll");
            if (!filter.text().isEmpty() || !zhRow.isVisible()
                || zhRow.bounds().y() < sc.bounds().y() - 2f || zhRow.bounds().bottom() > sc.bounds().bottom() + 2f) {
                throw new AssertionError("Expected Locate Current Language to clear filter and re-center zh_cn");
            }
        });

        // Capture Light theme Language Flyout, then ESC light-dismisses cleanly!
        context.runOnClient(mc -> requireScreen(context).setThemeMode(ThemeMode.LIGHT, false));
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("04c_title_language_flyout_light"));

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(6);
        boolean closedByEsc = context.computeOnClient(mc ->
            !requireScreen(context).uiRoot().overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID)
        );
        if (!closedByEsc) {
            throw new AssertionError("Expected ESC to light-dismiss Title Screen Language Flyout");
        }
        context.runOnClient(mc -> requireScreen(context).setThemeMode(ThemeMode.DARK, false));
        waitUntilSettled(context);

        // 5. Test REAL SDL3 left mouse click on Options -> Unified Settings Workbench (RodelSettingsScreen)!
        Rect optionsBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("options").bounds());
        context.getInput().setCursorPos(
            (optionsBounds.x() + optionsBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (optionsBounds.y() + optionsBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(6);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSettingsScreen.class);
        context.waitTicks(8);

        // 5a. Video category (Dark)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
        });
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_01_video_dark"));

        // 5b. Audio category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.AUDIO));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_02_audio_dark"));

        // 5c. Controls -> General & Mouse sub-tab (Dark)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.selectCategory(SettingsCategory.CONTROLS);
            s.selectControlsSubTab(SettingsWorkbenchState.CONTROLS_TAB_GENERAL);
        });
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_03_controls_general_dark"));

        // 5d. Controls -> Key Binds sub-tab (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectControlsSubTab(SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_04_controls_keybinds_dark"));

        // 5e. Language & Font category (Dark) — flags + Locate Current Language button verification
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.LANGUAGE));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05_language_dark"));

        Rect settingsLocateBtn = context.computeOnClient(mc ->
            requireSettings(mc).uiRoot().findById("settings-language-locate").transformedBounds()
        );
        context.getInput().setCursorPos(
            (settingsLocateBtn.x() + settingsLocateBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (settingsLocateBtn.y() + settingsLocateBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(20);
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            UiNode<?> zhRow = s.uiRoot().findById("language-row-zh_cn");
            ScrollArea sc = (ScrollArea) s.uiRoot().findById("settings-scroll");
            if (zhRow == null || sc == null
                || zhRow.bounds().y() < sc.bounds().y() - 2f || zhRow.bounds().bottom() > sc.bounds().bottom() + 2f) {
                throw new AssertionError("Expected Settings Locate Current Language button to scroll zh_cn into view");
            }
        });
        context.getInput().setCursorPos(640, 8);
        context.waitTicks(6);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05b_language_located_dark"));

        context.runOnClient(mc -> requireSettings(mc).setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05c_language_located_light"));

        // Verify previously missing Indic/Thai/Gothic glyphs render cleanly (0 '?' tofu) with Plan 1 plates
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            UiNode<?> taRow = s.uiRoot().findById("language-row-ta_in");
            ScrollArea sc = (ScrollArea) s.uiRoot().findById("settings-scroll");
            if (taRow != null && sc != null) {
                sc.scrollIntoViewCentered(taRow, false, 0f);
            }
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05d_language_tamil_thai_fixed_dark"));

        // 5f. Accessibility category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.ACCESSIBILITY));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_06_accessibility_dark"));

        // 5g. Chat & Social category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.CHAT));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_07_chat_dark"));

        // 5h. Skin & Online category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.ONLINE_SKIN));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_08_online_skin_dark"));

        // 5i. Rodel UI & Resources category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.APPEARANCE));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_09_appearance_dark"));

        // 5j. Global real-time cross-category search active (Dark)
        context.runOnClient(mc -> requireSettings(mc).setSearchQuery("音量"));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_10_global_search_dark"));

        // 5k. Video category (Light)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setSearchQuery("");
            s.selectCategory(SettingsCategory.VIDEO);
            s.setThemeMode(ThemeMode.LIGHT);
        });
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_11_video_light"));

        // 5l. Overflow-only tooltip verification (Dark):
        //     (1) Hovering a short non-overflowing title must produce ZERO tooltip.
        //     (2) Hovering a genuinely truncated Video description must display its full multi-line tooltip.
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
        });
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);

        Rect shortTitleRect = context.computeOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            if (!(s.uiRoot().findById("setting-row-video_fullscreen") instanceof SettingRow row)) {
                throw new AssertionError("Missing setting-row-video_fullscreen");
            }
            if (row.titleLabel().isTruncated()) {
                throw new AssertionError("Expected video_fullscreen title to fit without truncation");
            }
            return row.titleLabel().transformedBounds();
        });
        context.getInput().setCursorPos(
            (shortTitleRect.x() + shortTitleRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (shortTitleRect.y() + shortTitleRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(6);
        TooltipRequest shortTip = context.computeOnClient(mc -> requireSettings(mc).uiRoot().activeTooltip());
        if (shortTip != null) {
            throw new AssertionError("Non-overflowing setting title must NOT emit a tooltip, got: " + shortTip.text());
        }

        String truncatedRowId = context.computeOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            SettingRow truncatedRow = findFirstTruncatedDescriptionRow(s.uiRoot().findById("settings-items-container"));
            if (truncatedRow == null) {
                throw new AssertionError("Expected at least one truncated Video setting description in zh_cn");
            }
            if (s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc) {
                Rect descR = truncatedRow.descriptionLabel().transformedBounds();
                if (descR.y() < sc.bounds().y() + 88f || descR.bottom() > sc.bounds().bottom() - 20f) {
                    sc.scrollIntoView(truncatedRow);
                }
            }
            return truncatedRow.id();
        });
        waitSettingsSettled(context);
        Rect truncatedDescRect = context.computeOnClient(mc -> {
            SettingRow row = (SettingRow) requireSettings(mc).uiRoot().findById(truncatedRowId);
            return row.descriptionLabel().transformedBounds();
        });
        String expectedDescText = context.computeOnClient(mc -> {
            SettingRow row = (SettingRow) requireSettings(mc).uiRoot().findById(truncatedRowId);
            return row.descriptionLabel().text();
        });
        context.getInput().setCursorPos(
            (truncatedDescRect.x() + Math.min(truncatedDescRect.width() * 0.5, 140.0)) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (truncatedDescRect.y() + truncatedDescRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(10);
        TooltipRequest overflowTip = context.computeOnClient(mc -> requireSettings(mc).uiRoot().activeTooltip());
        if (overflowTip == null || !expectedDescText.equals(overflowTip.text())) {
            throw new AssertionError(
                "Expected overflowing Video description to emit full tooltip \"" + expectedDescText
                    + "\", got: " + (overflowTip != null ? overflowTip.text() : "null")
            );
        }
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_12_overflow_tooltip_dark"));

        // 5l-2. Win10 Fluent Reveal Highlight & edge-flush scrollbar verification (Dark):
        //       Position cursor directly over the 3rd Video Setting Card so both the interior radial
        //       spotlight AND adjacent neighbor proximity edge glow + right-edge-flush scrollbar are visible.
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
            if (s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc) {
                sc.setScrollY(0f);
            }
        });
        waitSettingsSettled(context);
        Rect thirdVideoCard = context.computeOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            if (!(s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc)) {
                throw new AssertionError("Missing settings-scroll ScrollArea");
            }
            float logicalW = mc.getWindow().getGuiScaledWidth() / RodelTitleScreen.DESIGN_SCALE;
            if (Math.abs(sc.bounds().right() - logicalW) > 1.5f) {
                throw new AssertionError(
                    "Expected settings-scroll flush with right window edge (" + logicalW + "), got " + sc.bounds().right()
                );
            }
            List<SettingRow> visibleRows = new ArrayList<>();
            collectVisibleSettingRows(s.uiRoot().findById("settings-items-container"), visibleRows);
            if (visibleRows.size() < 4) {
                throw new AssertionError("Expected at least 4 visible Video SettingRows, found " + visibleRows.size());
            }
            return visibleRows.get(2).transformedBounds();
        });
        context.getInput().setCursorPos(
            (thirdVideoCard.x() + thirdVideoCard.width() * 0.45) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (thirdVideoCard.y() + 14.0) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_13_reveal_hover_dark"));

        // 5m. Toggle a real MC OptionInstance (entityShadows) via real SDL3 click, verify mutation, and restore!
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
            UiNode<?> toggle = s.uiRoot().findById("setting-ctrl-video_entity_shadows");
            if (s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc && toggle != null) {
                sc.scrollIntoView(toggle);
            }
        });
        waitSettingsSettled(context);
        boolean initialShadows = context.computeOnClient(mc -> mc.options.entityShadows().get());
        Rect shadowToggleRect = context.computeOnClient(mc ->
            requireSettings(mc).uiRoot().findById("setting-ctrl-video_entity_shadows").bounds()
        );
        context.getInput().setCursorPos(
            (shadowToggleRect.x() + 26.0) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (shadowToggleRect.y() + shadowToggleRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        boolean toggledShadows = context.computeOnClient(mc -> mc.options.entityShadows().get());
        if (toggledShadows == initialShadows) {
            throw new AssertionError("Expected clicking Entity Shadows ToggleSwitch to mutate mc.options.entityShadows()");
        }
        // Restore original entityShadows value cleanly.
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        boolean restoredShadows = context.computeOnClient(mc -> mc.options.entityShadows().get());
        if (restoredShadows != initialShadows) {
            throw new AssertionError("Expected second click on Entity Shadows ToggleSwitch to restore original value");
        }

        // Press Escape to return cleanly to RodelTitleScreen!
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        if (!Files.exists(RodelUiConfig.configPath())) {
            throw new AssertionError("Expected persisted config at " + RodelUiConfig.configPath());
        }

        // 6. Open Desktop Widget Gallery via Shift+F9 shortcut (use SDL KEY_LSHIFT, NOT Fabric's GLFW holdShift!) and verify DARK, LIGHT, ComboBox popup, and ModalDialog!
        context.getInput().holdKey(InputConstants.KEY_LSHIFT);
        context.getInput().pressKey(InputConstants.KEY_F9);
        context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
        context.waitForScreen(RodelWidgetGalleryScreen.class);
        context.waitTicks(8);

        context.runOnClient(mc -> requireGallery(mc).setThemeMode(ThemeMode.DARK));
        context.getInput().setCursorPos(960, 360);
        waitGallerySettled(context);
        Path sGalleryDark = context.takeScreenshot("04_widget_gallery_dark");
        LOGGER.info("Captured: {}", sGalleryDark);

        context.runOnClient(mc -> requireGallery(mc).setThemeMode(ThemeMode.LIGHT));
        waitGallerySettled(context);
        Path sGalleryLight = context.takeScreenshot("05_widget_gallery_light");
        LOGGER.info("Captured: {}", sGalleryLight);

        // Switch back to Dark, scroll ComboBox into view, click to open dropdown popup, capture, and pick another language.
        context.runOnClient(mc -> {
            RodelWidgetGalleryScreen g = requireGallery(mc);
            g.setThemeMode(ThemeMode.DARK);
            UiNode<?> combo = g.uiRoot().findById("gallery-combobox");
            if (g.uiRoot().findById("gallery-scroll") instanceof ScrollArea sc && combo != null) {
                sc.scrollIntoView(combo);
            }
        });
        waitGallerySettled(context);
        Rect comboRect = context.computeOnClient(mc -> requireGallery(mc).uiRoot().findById("gallery-combobox").bounds());
        context.getInput().setCursorPos(
            (comboRect.x() + comboRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (comboRect.y() + comboRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        boolean comboOpened = context.computeOnClient(mc -> requireGallery(mc).uiRoot().overlays().hasOverlays());
        if (!comboOpened) {
            throw new AssertionError("Expected clicking gallery ComboBox to open anchored dropdown popup");
        }
        Path sCombo = context.takeScreenshot("06_widget_gallery_combobox_open");
        LOGGER.info("Captured: {}", sCombo);

        Rect secondOption = context.computeOnClient(mc ->
            requireGallery(mc).uiRoot().findById("combobox-popup-gallery-combobox-item-1").bounds()
        );
        context.getInput().setCursorPos(
            (secondOption.x() + secondOption.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (secondOption.y() + secondOption.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        String selectedLang = context.computeOnClient(mc -> requireGallery(mc).state().selectedLanguage().get());
        if (!"zh_cn".equals(selectedLang)) {
            throw new AssertionError("Expected ComboBox selection to update language to zh_cn, got: " + selectedLang);
        }

        // Scroll Modal Dialog button into view, click to open modal with scrim, capture, and confirm.
        context.runOnClient(mc -> {
            RodelWidgetGalleryScreen g = requireGallery(mc);
            UiNode<?> modalBtn = g.uiRoot().findById("gallery-open-modal");
            if (g.uiRoot().findById("gallery-scroll") instanceof ScrollArea sc && modalBtn != null) {
                sc.scrollIntoView(modalBtn);
            }
        });
        context.waitTicks(6);
        Rect modalBtnRect = context.computeOnClient(mc -> requireGallery(mc).uiRoot().findById("gallery-open-modal").bounds());
        context.getInput().setCursorPos(
            (modalBtnRect.x() + modalBtnRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (modalBtnRect.y() + modalBtnRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        boolean modalOpen = context.computeOnClient(mc -> requireGallery(mc).uiRoot().overlays().hasModal());
        if (!modalOpen) {
            throw new AssertionError("Expected clicking Open Modal Dialog to mount centered modal overlay");
        }
        Path sModal = context.takeScreenshot("07_widget_gallery_modal_open");
        LOGGER.info("Captured: {}", sModal);

        // Dismiss modal with Escape, then close gallery back to RodelTitleScreen with Escape.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(6);
        boolean modalClosed = context.computeOnClient(mc -> !requireGallery(mc).uiRoot().overlays().hasModal());
        if (!modalClosed) {
            throw new AssertionError("Expected Escape to dismiss light-dismiss modal dialog");
        }
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 7. Multiplayer Hub (intercepted via GuiMixin from JoinMultiplayerScreen) + Direct Connect Modal!
        context.runOnClient(mc -> mc.gui.setScreen(new JoinMultiplayerScreen(mc.gui.screen())));
        context.waitForScreen(RodelMultiplayerScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelMultiplayerScreen.class);
        Path sMultiplayer = context.takeScreenshot("08_multiplayer_hub_dark");
        LOGGER.info("Captured: {}", sMultiplayer);

        Rect directBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("mp-direct-connect").bounds());
        context.getInput().setCursorPos(
            (directBtn.x() + directBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (directBtn.y() + directBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        Path sDirectModal = context.takeScreenshot("09_multiplayer_direct_connect_modal");
        LOGGER.info("Captured: {}", sDirectModal);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 8. Resource Pack Manager (intercepted via GuiMixin from PackSelectionScreen)!
        context.runOnClient(mc -> {
            net.minecraft.client.gui.screens.Screen cur = mc.gui.screen();
            mc.gui.setScreen(new PackSelectionScreen(
                mc.getResourcePackRepository(),
                repo -> mc.gui.setScreen(cur),
                mc.getResourcePackDirectory(),
                Component.translatable("resourcePack.title")
            ));
        });
        context.waitForScreen(RodelPackSelectionScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelPackSelectionScreen.class);
        Path sPacks = context.takeScreenshot("10_resource_packs_dark");
        LOGGER.info("Captured: {}", sPacks);
        context.runOnClient(mc -> ((RodelPackSelectionScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelPackSelectionScreen.class);
        Path sPacksLight = context.takeScreenshot("10b_resource_packs_light");
        LOGGER.info("Captured: {}", sPacksLight);
        context.runOnClient(mc -> ((RodelPackSelectionScreen) mc.gui.screen()).setThemeMode(ThemeMode.DARK));
        waitRodelScreenSettled(context, RodelPackSelectionScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 8b. Batch 1 System Dialogs, External Links, Restrictions, and Loading / Progress Screens!
        verifyBatch1FrontendScreens(context, scaleX, scaleY);

        // 8c. Batch 2 Info Screens & World Customizers (Credits, Telemetry, Online, Superflat, Presets, Single Biome)!
        verifyBatch2FrontendScreens(context, scaleX, scaleY);

        // 8d. Batch 3 Social & MC 26.3 Server Dialogs (Code of Conduct, Friends, Simple/Multi/List/Links Dialogs, Warning, Waiting)!
        verifyBatch3FrontendScreens(context, scaleX, scaleY);

        // 8e. Batch 4 Recovery, Onboarding, End Poem / Credits & Abuse Reporting (15 screens + discard modal)!
        verifyBatch4FrontendScreens(context, scaleX, scaleY);

        // 9. Singleplayer Hub -> Create World Workbench -> Enter Live 3D World -> Pause Drawer -> World Options -> Save & Quit -> Populated World Hub!
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(6);

        // Open Create New World Workbench from World Hub!
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
        context.getInput().setCursorPos(
            (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(14);
        // Hover Hardcore mode card to inspect Fluent Reveal & 3-card layout on Basics & Mode (Dark)
        Rect hcCard = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-mode-hardcore").transformedBounds()
        );
        context.getInput().setCursorPos(
            (hcCard.x() + hcCard.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (hcCard.y() + hcCard.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(8);
        Path sCreateDark = context.takeScreenshot("11_create_world_dark");
        LOGGER.info("Captured: {}", sCreateDark);

        // World Generation section (Dark): randomize seed via real SDL3 click
        context.runOnClient(mc -> ((RodelCreateWorldScreen) mc.gui.screen()).selectSection(CreateWorldSection.WORLD));
        context.waitTicks(10);
        Rect randSeedBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-seed-random").transformedBounds()
        );
        context.getInput().setCursorPos(
            (randSeedBtn.x() + randSeedBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (randSeedBtn.y() + randSeedBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        String generatedSeed = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).state().seed().get()
        );
        if (generatedSeed == null || generatedSeed.isBlank()) {
            throw new AssertionError("Expected Randomize Seed button to generate a non-empty seed");
        }
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(4);
        LOGGER.info("Captured: {}", context.takeScreenshot("11b_create_world_worldgen_dark"));

        // Embedded Game Rules section (Dark): verify 50+ real MC 26.3 rules projected & live toggle + badge
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            if (cw.state().gameRules().size() < 40) {
                throw new AssertionError("Expected 40+ projected MC 26.3 game rules, found " + cw.state().gameRules().size());
            }
            if (!cw.state().featuredGameRules().isEmpty()) {
                cw.state().featuredGameRules().getFirst().booleanSetter().accept(true);
            }
            cw.selectSection(CreateWorldSection.RULES);
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("11c_create_world_rules_dark"));

        // Packs & Experiments section (Dark) + Light theme Basics & Mode
        context.runOnClient(mc -> ((RodelCreateWorldScreen) mc.gui.screen()).selectSection(CreateWorldSection.MORE));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("11d_create_world_more_dark"));

        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            cw.selectSection(CreateWorldSection.GENERAL);
            cw.setThemeMode(ThemeMode.LIGHT);
        });
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("11e_create_world_general_light"));

        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            cw.setThemeMode(ThemeMode.DARK);
            cw.state().invokeResetAllGameRules();
            cw.state().updateSeedFromUser("");
        });
        context.waitTicks(12);

        // Click Create World CTA to enter a REAL live 3D Minecraft 26.3 world on Vulkan 1.4!
        Rect submitCreate = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
        );
        context.getInput().setCursorPos(
            (submitCreate.x() + submitCreate.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (submitCreate.y() + submitCreate.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        // Press Escape inside the live 3D world -> RodelPauseScreen (left progressive blur over live world)!
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.getInput().setCursorPos(960, 360);
        context.waitTicks(10);
        Path sPauseDark = context.takeScreenshot("12_pause_drawer_live_world_dark");
        LOGGER.info("Captured: {}", sPauseDark);

        // Open World Options from Pause Drawer!
        Rect worldOptsBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-world-options").bounds()
        );
        context.getInput().setCursorPos(
            (worldOptsBtn.x() + worldOptsBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (worldOptsBtn.y() + worldOptsBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelWorldOptionsScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelWorldOptionsScreen.class);
        Path sWorldOpts = context.takeScreenshot("13_world_options_dark");
        LOGGER.info("Captured: {}", sWorldOpts);
        context.runOnClient(mc -> ((RodelWorldOptionsScreen) mc.gui.screen()).toggleTheme());
        waitRodelScreenSettled(context, RodelWorldOptionsScreen.class);
        Path sWorldOptsLight = context.takeScreenshot("13b_world_options_light");
        LOGGER.info("Captured: {}", sWorldOptsLight);
        context.runOnClient(mc -> ((RodelWorldOptionsScreen) mc.gui.screen()).toggleTheme());
        waitRodelScreenSettled(context, RodelWorldOptionsScreen.class);

        // Esc back to Pause Drawer, then Save & Quit to Title!
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 9b. Batch 1 In-World Screens: Live Game Rules Editor + Living-World Death Screen!
        verifyBatch1InWorldScreens(context, scaleX, scaleY);

        // 9c. Batch 2 In-World Progression Screens: World Statistics + Interactive Advancements Graph!
        verifyBatch2InWorldScreens(context, scaleX, scaleY);

        // 9d. Batch 3 In-World Social Interactions & Live-World Server Dialog!
        verifyBatch3InWorldScreens(context, scaleX, scaleY);

        // 9e. Batch 4 In-World Abuse Reporting Suite (ReportPlayer, Chat/Skin/Name, ChatSelection, ReportReason)!
        verifyBatch4InWorldScreens(context, scaleX, scaleY);

        Rect disconnectBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
        );
        context.getInput().setCursorPos(
            (disconnectBtn.x() + disconnectBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (disconnectBtn.y() + disconnectBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        // Wait for singleplayer server shutdown & level teardown. Note: Fabric ClientGameTest's
        // MinecraftMixin.deferDisconnect defers disconnect(GenericMessageScreen) past disconnectFromWorld()'s
        // TitleScreen call, so mirror TestSingleplayerContextImpl.close() if GenericMessageScreen remains active.
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(8);

        // Re-open Singleplayer Hub — now populated with our real saved world + FaviconTexture!
        verifySingleplayerWorldHub(context, scaleX, scaleY);

        LOGGER.info("ALL v0.2 Built-In MC Screens + Desktop Widget Library + Live 3D World + SDL 3.4 + Vulkan 1.4 checks passed!");
    }

    private static void verifySingleplayerWorldHub(ClientGameTestContext context, double scaleX, double scaleY) {
        Rect spBounds2 = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds2.x() + spBounds2.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds2.y() + spBounds2.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        context.waitFor(mc -> !WorldDioramaRenderer.get().isAnyPendingWork(), 600);
        context.waitTicks(6);
        boolean dioramaReady = context.computeOnClient(mc -> DioramaPipelines.available() && DioramaPipelines.resolveAvailable());
        if (!dioramaReady) {
            throw new AssertionError("Expected 3D world diorama Vulkan 1.4 pipelines to compile cleanly");
        }
        Path sWorldsPopulated = context.takeScreenshot("14_singleplayer_hub_populated_dark");
        LOGGER.info("Captured: {}", sWorldsPopulated);

        // Hover the second world card's thumbnail (or first if only one world) to verify 74px Fluent Reveal + hover-only 1-click Play overlay
        Rect hoverRow = context.computeOnClient(mc -> {
            RodelSelectWorldScreen worldScreen = (RodelSelectWorldScreen) mc.gui.screen();
            UiNode<?> rows = worldScreen.uiRoot().findById("world-hub-rows");
            if (rows != null && !rows.children().isEmpty() && !rows.children().getFirst().children().isEmpty()) {
                return rows.children().getFirst().children().getFirst().transformedBounds();
            }
            UiNode<?> hero = worldScreen.uiRoot().findById("world-hub-hero-slot");
            if (hero != null && !hero.children().isEmpty()) {
                return hero.children().getFirst().transformedBounds();
            }
            return null;
        });
        if (hoverRow != null) {
            context.getInput().setCursorPos(
                (hoverRow.x() + 44.0) * RodelTitleScreen.DESIGN_SCALE * scaleX,
                (hoverRow.y() + hoverRow.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
            );
            context.waitTicks(8);
            Path sWorldsHover = context.takeScreenshot("14b_singleplayer_hub_hover_reveal_dark");
            LOGGER.info("Captured: {}", sWorldsHover);
        }

        // Verify overflow [...] button was removed and open contextual frosted Acrylic management Flyout via right-click on Hero card
        Rect heroCardRect = context.computeOnClient(mc -> {
            var root = ((RodelSelectWorldScreen) mc.gui.screen()).uiRoot();
            if (root.findById("world-hero-more") != null) {
                throw new AssertionError("world-hero-more overflow button must be removed");
            }
            UiNode<?> heroSlot = root.findById("world-hub-hero-slot");
            if (heroSlot != null && !heroSlot.children().isEmpty()) {
                return heroSlot.children().getFirst().transformedBounds();
            }
            throw new AssertionError("Expected populated Hero world card");
        });
        double rightClickX = (heroCardRect.x() + heroCardRect.width() * 0.45) * RodelTitleScreen.DESIGN_SCALE * scaleX;
        double rightClickY = (heroCardRect.y() + heroCardRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY;
        context.getInput().setCursorPos(rightClickX, rightClickY);
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(8);
        Path sWorldsFlyout = context.takeScreenshot("14b2_singleplayer_hub_manage_flyout_dark");
        LOGGER.info("Captured: {}", sWorldsFlyout);

        // Open Rename Modal via real SDL click on Flyout Rename item and inspect
        Rect renameBtn = context.computeOnClient(mc -> {
            var overlay = ((RodelSelectWorldScreen) mc.gui.screen()).uiRoot().overlays().top();
            return overlay.content().findById("world-menu-rename").transformedBounds();
        });
        context.getInput().setCursorPos(
            (renameBtn.x() + renameBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (renameBtn.y() + renameBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            var modal = ((RodelSelectWorldScreen) mc.gui.screen()).uiRoot().overlays().topModal();
            if (modal == null || modal.content().findById("modal-close") != null) {
                throw new AssertionError("Rename ModalDialog must be open and must NOT have a top-right close button");
            }
        });
        Path sWorldsRename = context.takeScreenshot("14c_singleplayer_hub_rename_modal_dark");
        LOGGER.info("Captured: {}", sWorldsRename);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(6);

        // Re-open management Flyout via right-click and click Delete to open Delete Modal
        context.getInput().setCursorPos(rightClickX, rightClickY);
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
        Rect deleteBtn = context.computeOnClient(mc -> {
            var overlay = ((RodelSelectWorldScreen) mc.gui.screen()).uiRoot().overlays().top();
            return overlay.content().findById("world-menu-delete").transformedBounds();
        });
        context.getInput().setCursorPos(
            (deleteBtn.x() + deleteBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (deleteBtn.y() + deleteBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            var modal = ((RodelSelectWorldScreen) mc.gui.screen()).uiRoot().overlays().topModal();
            if (modal == null || modal.content().findById("modal-close") != null) {
                throw new AssertionError("Delete ModalDialog must be open and must NOT have a top-right close button");
            }
        });
        Path sWorldsDelete = context.takeScreenshot("14d_singleplayer_hub_delete_modal_dark");
        LOGGER.info("Captured: {}", sWorldsDelete);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(6);

        // Re-open management Flyout via right-click and click More Edit Options -> MUST open RodelEditWorldScreen (NO vanilla EditWorldScreen!)
        context.getInput().setCursorPos(rightClickX, rightClickY);
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
        Rect moreEditBtn = context.computeOnClient(mc -> {
            var overlay = ((RodelSelectWorldScreen) mc.gui.screen()).uiRoot().overlays().top();
            return overlay.content().findById("world-menu-more-edit").transformedBounds();
        });
        context.getInput().setCursorPos(
            (moreEditBtn.x() + moreEditBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (moreEditBtn.y() + moreEditBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelEditWorldScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelEditWorldScreen.class);
        Path sEditWorldDark = context.takeScreenshot("14h_edit_world_dark");
        LOGGER.info("Captured: {}", sEditWorldDark);

        // Click Optimize World inside RodelEditWorldScreen -> MUST open in-place Rodel Optimize confirmation modal (NO vanilla BackupConfirmScreen!)
        Rect optimizeBtnRect = context.computeOnClient(mc ->
            ((RodelEditWorldScreen) mc.gui.screen()).uiRoot().findById("edit-world-optimize").transformedBounds()
        );
        context.getInput().setCursorPos(
            (optimizeBtnRect.x() + optimizeBtnRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (optimizeBtnRect.y() + optimizeBtnRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            var modal = ((RodelEditWorldScreen) mc.gui.screen()).uiRoot().overlays().topModal();
            if (modal == null || modal.content().findById("modal-close") != null
                || modal.content().findById("edit-world-erase-cache") == null) {
                throw new AssertionError("Optimize modal must be open with erase-cache checkbox and NO top-right close button");
            }
        });
        Path sEditOptimizeModal = context.takeScreenshot("14i_edit_world_optimize_modal_dark");
        LOGGER.info("Captured: {}", sEditOptimizeModal);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(6);

        // Light theme check on RodelEditWorldScreen, then Esc cleanly back to RodelSelectWorldScreen
        context.runOnClient(mc -> ((RodelEditWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelEditWorldScreen.class);
        Path sEditWorldLight = context.takeScreenshot("14j_edit_world_light");
        LOGGER.info("Captured: {}", sEditWorldLight);
        context.runOnClient(mc -> ((RodelEditWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        context.waitFor(mc -> !WorldDioramaRenderer.get().isAnyPendingWork(), 200);

        // Re-open management Flyout via right-click and click Recreate -> MUST open RodelCreateWorldScreen (NO vanilla CreateWorldScreen!)
        context.getInput().setCursorPos(rightClickX, rightClickY);
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
        Rect recreateBtn = context.computeOnClient(mc -> {
            var overlay = ((RodelSelectWorldScreen) mc.gui.screen()).uiRoot().overlays().top();
            return overlay.content().findById("world-menu-recreate").transformedBounds();
        });
        context.getInput().setCursorPos(
            (recreateBtn.x() + recreateBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (recreateBtn.y() + recreateBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(6);

        // Live SDL 3.4 / MC 26.3 Chinese IME verification on RodelCreateWorldScreen (focus, isInputCaptured,
        // preedit key isolation, CJK commit, cached-screen return recovery, and external stopTextInput self-heal).
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            TextInput nameInput = (TextInput) cw.uiRoot().findById("create-world-name-input");
            if (nameInput == null) {
                throw new AssertionError("Missing create-world-name-input on RodelCreateWorldScreen");
            }
            cw.uiRoot().focus(nameInput);
            if (!cw.isInputCaptured() || !cw.capturesInput()) {
                throw new AssertionError("Expected isInputCaptured() and capturesInput() to be true when TextInput is focused");
            }
            long handle = mc.getWindow().handle();
            if (!SDLKeyboard.SDL_TextInputActive(handle)) {
                throw new AssertionError("Expected SDL_TextInputActive == true after focusing TextInput");
            }
            String beforeText = nameInput.text();
            PreeditEvent preedit = PreeditEvent.fromSdlTextEditing("nihao", 0, 5);
            if (!cw.preeditUpdated(preedit) || !nameInput.isComposingText()) {
                throw new AssertionError("Expected RodelCreateWorldScreen to accept active IME preedit");
            }
            // Keys during composition must not blur, corrupt committed text, or trigger world creation.
            cw.keyPressed(new KeyEvent(InputConstants.KEY_BACKSPACE, 0, 0, false));
            cw.keyPressed(new KeyEvent(InputConstants.KEY_TAB, 0, 0, false));
            cw.keyPressed(new KeyEvent(InputConstants.KEY_DOWN, 0, 0, false));
            cw.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0, false));
            if (mc.gui.screen() != cw || cw.uiRoot().focusedNode() != nameInput || !beforeText.equals(nameInput.text())) {
                throw new AssertionError("Key during active IME preedit corrupted state or stole focus");
            }
            if (!"nihao".equals(nameInput.preedit().text())) {
                throw new AssertionError("Key during active IME preedit unexpectedly wiped preedit");
            }
            // Commit Chinese characters and verify preedit clears cleanly.
            cw.preeditUpdated(null);
            cw.charTyped(new CharacterEvent('你'));
            cw.charTyped(new CharacterEvent('好'));
            if (!nameInput.preedit().isEmpty() || !nameInput.text().equals(beforeText + "你好")) {
                throw new AssertionError("Expected Chinese IME commit to append '你好', got: " + nameInput.text());
            }
            // Restore original world name while keeping focus active across sub-screen navigation.
            nameInput.text(beforeText);
            cw.getUiState().setName(beforeText);
        });

        // Inside Recreated RodelCreateWorldScreen -> click Experiments -> MUST open RodelExperimentsScreen (NO vanilla ExperimentsScreen!)
        context.runOnClient(mc -> ((RodelCreateWorldScreen) mc.gui.screen()).selectSection(CreateWorldSection.MORE));
        context.waitTicks(6);
        Rect experimentsBtnRect = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-experiments-btn").transformedBounds()
        );
        context.getInput().setCursorPos(
            (experimentsBtnRect.x() + experimentsBtnRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (experimentsBtnRect.y() + experimentsBtnRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelExperimentsScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelExperimentsScreen.class);
        Path sExperimentsDark = context.takeScreenshot("14k_experiments_dark");
        LOGGER.info("Captured: {}", sExperimentsDark);

        // Esc back to Create World -> Esc back to Singleplayer World Hub
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(4);

        // Inside Recreated RodelCreateWorldScreen -> click Data Packs -> verify Data Pack mode in Dark & Light!
        Rect dataPacksBtnRect = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-datapacks-btn").transformedBounds()
        );
        context.getInput().setCursorPos(
            (dataPacksBtnRect.x() + dataPacksBtnRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (dataPacksBtnRect.y() + dataPacksBtnRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelPackSelectionScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelPackSelectionScreen.class);
        context.runOnClient(mc -> {
            RodelPackSelectionScreen dps = (RodelPackSelectionScreen) mc.gui.screen();
            String sub = dps.state().subtitle();
            if (sub.toLowerCase(java.util.Locale.ROOT).startsWith("mcworld-")) {
                throw new AssertionError("Data Packs subtitle leaked temp folder name: " + sub);
            }
            if (!"datapacks".equals(sub)) {
                throw new AssertionError("Expected Data Packs subtitle 'datapacks', got: " + sub);
            }
            String eb = dps.state().eyebrow();
            if (eb.isBlank() || "RESOURCES".equalsIgnoreCase(eb)) {
                throw new AssertionError("Expected Data Packs eyebrow instead of RESOURCES, got: " + eb);
            }
        });
        Path sDataPacksDark = context.takeScreenshot("14l_create_world_datapacks_dark");
        LOGGER.info("Captured: {}", sDataPacksDark);

        context.runOnClient(mc -> ((RodelPackSelectionScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelPackSelectionScreen.class);
        Path sDataPacksLight = context.takeScreenshot("14m_create_world_datapacks_light");
        LOGGER.info("Captured: {}", sDataPacksLight);

        context.runOnClient(mc -> ((RodelPackSelectionScreen) mc.gui.screen()).setThemeMode(ThemeMode.DARK));
        waitRodelScreenSettled(context, RodelPackSelectionScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(4);

        // Returning to cached RodelCreateWorldScreen must have cleared stale focus on leave and must
        // cleanly re-enable SDL text input + self-heal if TextInputManager.stopTextInput() runs externally.
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            if (cw.uiRoot().focusedNode() != null) {
                throw new AssertionError("Expected focus cleared when leaving RodelCreateWorldScreen");
            }
            cw.selectSection(CreateWorldSection.GENERAL);
        });
        context.waitTicks(2);
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            TextInput nameInput = (TextInput) cw.uiRoot().findById("create-world-name-input");
            cw.uiRoot().focus(nameInput);
            long handle = mc.getWindow().handle();
            if (!SDLKeyboard.SDL_TextInputActive(handle)) {
                throw new AssertionError("Expected SDL_TextInputActive == true after returning to cached screen and refocusing");
            }
            // Simulate an external stopTextInput() call and verify next render frame self-heals SDL IME.
            mc.textInputManager().stopTextInput();
            if (SDLKeyboard.SDL_TextInputActive(handle)) {
                throw new AssertionError("Expected external stopTextInput() to disable SDL text input");
            }
        });
        context.waitTicks(2);
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            long handle = mc.getWindow().handle();
            if (!SDLKeyboard.SDL_TextInputActive(handle)) {
                throw new AssertionError("Expected RodelScreenHost.render() to self-heal SDL_TextInputActive");
            }
            cw.clearFocus();
            if (SDLKeyboard.SDL_TextInputActive(handle)) {
                throw new AssertionError("Expected clearFocus() to deactivate SDL text input");
            }
        });

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        context.waitFor(mc -> !WorldDioramaRenderer.get().isAnyPendingWork(), 200);

        // Inspect empty-filter / no-matches state cleanly, then restore ALL
        context.runOnClient(mc -> {
            RodelSelectWorldScreen worldScreen = (RodelSelectWorldScreen) mc.gui.screen();
            worldScreen.state().filterMode().set(WorldFilterMode.HARDCORE);
            worldScreen.state().searchQuery().set("__no_matching_world__");
            worldScreen.state().syncView();
        });
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(6);
        Path sWorldsEmptyFilter = context.takeScreenshot("14e_singleplayer_hub_empty_filter_dark");
        LOGGER.info("Captured: {}", sWorldsEmptyFilter);

        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        Path sWorldsEmptyFilterLight = context.takeScreenshot("14f_singleplayer_hub_empty_filter_light");
        LOGGER.info("Captured: {}", sWorldsEmptyFilterLight);

        // Temporarily preview zero-worlds empty state cleanly in Dark mode, then restore real worlds
        var savedWorlds = context.computeOnClient(mc ->
            ((RodelSelectWorldScreen) mc.gui.screen()).state().worlds().get()
        );
        context.runOnClient(mc -> {
            RodelSelectWorldScreen worldScreen = (RodelSelectWorldScreen) mc.gui.screen();
            worldScreen.setThemeMode(ThemeMode.DARK);
            worldScreen.state().filterMode().set(WorldFilterMode.ALL);
            worldScreen.state().searchQuery().set("");
            worldScreen.state().worlds().set(java.util.List.of());
            worldScreen.state().syncView();
        });
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        Path sWorldsZeroEmpty = context.takeScreenshot("14g_singleplayer_hub_empty_worlds_dark");
        LOGGER.info("Captured: {}", sWorldsZeroEmpty);

        context.runOnClient(mc -> {
            RodelSelectWorldScreen worldScreen = (RodelSelectWorldScreen) mc.gui.screen();
            worldScreen.state().worlds().set(savedWorlds);
            worldScreen.state().filterMode().set(WorldFilterMode.ALL);
            worldScreen.state().searchQuery().set("");
            worldScreen.state().syncView();
        });
        context.waitTicks(4);

        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        context.waitFor(mc -> !WorldDioramaRenderer.get().isAnyPendingWork(), 200);
        context.waitTicks(6);
        Path sWorldsLight = context.takeScreenshot("15_singleplayer_hub_populated_light");
        LOGGER.info("Captured: {}", sWorldsLight);

        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);
    }

    private static void verifyBatch1FrontendScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        // 1. ChatOptionsScreen -> RodelSettingsScreen(SettingsCategory.CHAT)
        context.runOnClient(mc -> mc.gui.setScreen(new ChatOptionsScreen(mc.gui.screen(), mc.options)));
        context.waitForScreen(RodelSettingsScreen.class);
        context.waitTicks(6);
        SettingsCategory chatCat = context.computeOnClient(mc -> requireSettings(mc).state().activeCategory().get());
        if (chatCat != SettingsCategory.CHAT) {
            throw new AssertionError("Expected ChatOptionsScreen to route to SettingsCategory.CHAT, got: " + chatCat);
        }
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 2. SafetyScreen -> RodelConfirmScreen (with opt-in checkbox) in Dark & Light
        context.runOnClient(mc -> mc.gui.setScreen(new SafetyScreen(mc.gui.screen())));
        context.waitForScreen(RodelConfirmScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelConfirmScreen.class);
        boolean hasCheckbox = context.computeOnClient(mc ->
            ((RodelConfirmScreen) mc.gui.screen()).uiRoot().findById("confirm-checkbox") != null
        );
        if (!hasCheckbox) {
            throw new AssertionError("Expected SafetyScreen replacement to mount confirm-checkbox");
        }
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_01_safety_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelConfirmScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_01b_safety_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        waitRodelScreenSettled(context, RodelConfirmScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 3. ConfirmLinkScreen (untrusted) -> RodelExternalLinkScreen + real SDL3 Copy stays open!
        final URI untrustedUri = URI.create("https://example.invalid/rodel-ui/docs?ref=batch1&verify=true");
        context.runOnClient(mc -> {
            Screen cur = mc.gui.screen();
            mc.gui.setScreen(new ConfirmLinkScreen(accepted -> mc.gui.setScreen(cur), untrustedUri, false));
        });
        context.waitForScreen(RodelExternalLinkScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelExternalLinkScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_02_external_link_untrusted_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelExternalLinkScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_02b_external_link_untrusted_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        waitRodelScreenSettled(context, RodelExternalLinkScreen.class);

        Rect copyBounds = context.computeOnClient(mc ->
            ((RodelExternalLinkScreen) mc.gui.screen()).uiRoot().findById("external-link-copy").transformedBounds()
        );
        context.getInput().setCursorPos(
            (copyBounds.x() + copyBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (copyBounds.y() + copyBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelExternalLinkScreen linkScreen)) {
                throw new AssertionError("Clicking Copy on ExternalLinkScreen must keep the dialog open!");
            }
            String clip = mc.keyboardHandler.getClipboard();
            if (!untrustedUri.toString().equals(clip)) {
                throw new AssertionError("Expected clipboard to hold URL, got: " + clip);
            }
            if (!(linkScreen.uiRoot().findById("external-link-copy") instanceof BevelButton copyBtn)
                || !linkScreen.state().copied().get()) {
                throw new AssertionError("Expected Copy button to reflect Copied state");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_02c_external_link_copied_dark"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 4. PrivacyConfirmLinkScreen & NoticeWithLinkScreen -> RodelExternalLinkScreen
        context.runOnClient(mc -> {
            Screen cur = mc.gui.screen();
            mc.gui.setScreen(new PrivacyConfirmLinkScreen(accepted -> mc.gui.setScreen(cur), URI.create("https://aka.ms/mcjavamoderation")));
        });
        context.waitForScreen(RodelExternalLinkScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelExternalLinkScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_03_privacy_link_dark"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        context.runOnClient(mc -> {
            Screen cur = mc.gui.screen();
            mc.gui.setScreen(NoticeWithLinkScreen.createWorldSymlinkWarningScreen(() -> mc.gui.setScreen(cur)));
        });
        context.waitForScreen(RodelExternalLinkScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelExternalLinkScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_03b_notice_with_link_dark"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 5. RestrictionsScreen -> RodelRestrictionsScreen (Dark & Light)
        context.runOnClient(mc -> {
            Screen cur = mc.gui.screen();
            ChatAbilities restricted = new ChatAbilities.Builder()
                .addRestriction(ChatRestriction.CHAT_DISABLED_BY_OPTIONS)
                .addRestriction(ChatRestriction.DISABLED_BY_PROFILE)
                .build();
            mc.gui.setScreen(new RestrictionsScreen(cur, restricted));
        });
        context.waitForScreen(RodelRestrictionsScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelRestrictionsScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_04_restrictions_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelRestrictionsScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_04b_restrictions_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        waitRodelScreenSettled(context, RodelRestrictionsScreen.class);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 6. GenericMessageScreen, ProgressScreen, GenericWaitingScreen
        context.runOnClient(mc -> mc.gui.setScreen(new GenericMessageScreen(Component.translatable("menu.savingLevel"))));
        context.waitForScreen(RodelGenericMessageScreen.class);
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_05_generic_message_dark"));

        context.runOnClient(mc -> {
            ProgressScreen ps = new ProgressScreen(false);
            mc.gui.setScreen(ps);
            ps.progressStart(Component.translatable("optimizeWorld.title", "Alpine Valley"));
            ps.progressStage(Component.translatable("optimizeWorld.stage.upgrading"));
            ps.progressStagePercentage(64);
        });
        context.waitForScreen(RodelProgressScreen.class);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_06_progress_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_06b_progress_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(8);

        context.runOnClient(mc -> {
            Screen title = new RodelTitleScreen();
            mc.gui.setScreen(GenericWaitingScreen.createWaiting(
                Component.translatable("connect.connecting"),
                Component.translatable("gui.cancel"),
                () -> mc.gui.setScreen(title)
            ));
        });
        context.waitForScreen(RodelGenericWaitingScreen.class);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_07_generic_waiting_dark"));

        context.runOnClient(mc -> {
            Screen title = new RodelTitleScreen();
            mc.gui.setScreen(GenericWaitingScreen.createCompleted(
                Component.literal("Realm Backup Complete"),
                Component.literal("All world region snapshots were archived safely and verified."),
                Component.translatable("gui.done"),
                () -> mc.gui.setScreen(title)
            ));
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
        });
        context.waitForScreen(RodelGenericWaitingScreen.class);
        context.waitTicks(24);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_07b_generic_completed_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(8);

        // 7. LevelLoadingScreen with radial 17x17 ChunkLoadStatusView (Dark & Light)
        context.runOnClient(mc -> {
            LevelLoadTracker tracker = new LevelLoadTracker();
            tracker.start(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS, 100);
            tracker.update(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS, 68, 100);
            final int radius = 8;
            final int size = radius * 2 + 1;
            tracker.setServerChunkStatusView(new ChunkLoadStatusView() {
                @Override
                public void moveTo(ResourceKey<Level> dimension, ChunkPos center) {}

                @Override
                public ChunkStatus get(int x, int z) {
                    double dx = x - radius;
                    double dz = z - radius;
                    double dist = Math.hypot(dx, dz) / radius;
                    if (dist < 0.28) return ChunkStatus.FULL;
                    if (dist < 0.42) return ChunkStatus.SPAWN;
                    if (dist < 0.54) return ChunkStatus.LIGHT;
                    if (dist < 0.65) return ChunkStatus.FEATURES;
                    if (dist < 0.76) return ChunkStatus.TERRAIN;
                    if (dist < 0.87) return ChunkStatus.BIOMES;
                    if (dist < 0.96) return ChunkStatus.STRUCTURE_STARTS;
                    return null;
                }

                @Override
                public int radius() {
                    return radius;
                }
            });
            mc.gui.setScreen(new LevelLoadingScreen(tracker, LevelLoadingScreen.Reason.OTHER));
        });
        context.waitForScreen(RodelLevelLoadingScreen.class);
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_08_level_loading_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_08b_level_loading_light"));
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitForScreen(RodelTitleScreen.class);
        waitUntilSettled(context);
    }

    private static void verifyBatch1InWorldScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        // 1. InWorldGameRulesScreen -> RodelInWorldGameRulesScreen (live 3D world behind frosted backdrop!)
        context.runOnClient(mc -> {
            Screen pause = mc.gui.screen();
            mc.gui.setScreen(new InWorldGameRulesScreen(mc.getConnection(), opt -> mc.gui.setScreen(pause), pause));
        });
        context.waitForScreen(RodelInWorldGameRulesScreen.class);
        context.waitTicks(16);
        // If Survival world has cheats off so server didn't reply to REQUEST_GAMERULE_VALUES,
        // project the live integrated server's real GameRules directly through onGameRuleValuesUpdated.
        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelInWorldGameRulesScreen grScreen && grScreen.state().loading().get()) {
                Map<ResourceKey<GameRule<?>>, String> snapshot = new LinkedHashMap<>();
                GameRules serverRules = mc.getSingleplayerServer() != null
                    ? mc.getSingleplayerServer().overworld().getGameRules()
                    : null;
                if (serverRules != null) {
                    serverRules.availableRules().forEach(rule ->
                        BuiltInRegistries.GAME_RULE.getResourceKey(rule).ifPresent(key ->
                            snapshot.put(key, serverRules.getAsString(rule))
                        )
                    );
                } else {
                    for (GameRule<?> rule : BuiltInRegistries.GAME_RULE) {
                        BuiltInRegistries.GAME_RULE.getResourceKey(rule).ifPresent(key ->
                            snapshot.put(key, serializeRuleValue(rule, null))
                        );
                    }
                }
                grScreen.onGameRuleValuesUpdated(snapshot);
            }
        });
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(12);
        int loadedCount = context.computeOnClient(mc -> ((RodelInWorldGameRulesScreen) mc.gui.screen()).state().rules().size());
        if (loadedCount < 40) {
            throw new AssertionError("Expected 40+ live MC 26.3 game rules in RodelInWorldGameRulesScreen, got: " + loadedCount);
        }
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_09_in_world_gamerules_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_09b_in_world_gamerules_light"));

        // Toggle first boolean rule to dirty state, press Esc to verify discard ModalDialog!
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            RodelInWorldGameRulesScreen grScreen = (RodelInWorldGameRulesScreen) mc.gui.screen();
            for (var r : grScreen.state().rules()) {
                if (r.valueKind() == io.github.richasy.rodel.ui.screens.worlds.GameRuleEntryModel.ValueKind.BOOLEAN) {
                    r.booleanSetter().accept(!r.booleanGetter().getAsBoolean());
                    grScreen.state().syncView();
                    break;
                }
            }
        });
        context.waitTicks(12);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(8);
        boolean discardModalOpen = context.computeOnClient(mc ->
            ((RodelInWorldGameRulesScreen) mc.gui.screen()).uiRoot().overlays().hasModal()
        );
        if (!discardModalOpen) {
            throw new AssertionError("Expected Escape with unsaved game rule edits to open discard confirmation ModalDialog");
        }
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_09c_in_world_gamerules_discard_dark"));
        context.runOnClient(mc -> ((RodelInWorldGameRulesScreen) mc.gui.screen()).state().invokeDiscardAndClose());
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 2. DeathScreen -> RodelDeathScreen (live 3D world + crimson atmospheric veil + lockout + inline confirm modal)
        context.runOnClient(mc -> mc.gui.setScreen(new DeathScreen(
            Component.literal("Player fell from a high place"),
            false,
            mc.player
        )));
        context.waitForScreen(RodelDeathScreen.class);
        boolean lockedInitially = context.computeOnClient(mc ->
            !((RodelDeathScreen) mc.gui.screen()).state().areActionsEnabled()
        );
        if (!lockedInitially) {
            throw new AssertionError("Expected DeathScreen buttons to be locked during initial 1-second anti-misclick window");
        }
        // Wait 24 ticks for lockout to clear cleanly.
        context.waitTicks(24);
        boolean unlockedAfterDelay = context.computeOnClient(mc ->
            ((RodelDeathScreen) mc.gui.screen()).state().areActionsEnabled()
        );
        if (!unlockedAfterDelay) {
            throw new AssertionError("Expected DeathScreen buttons to unlock after 20 ticks");
        }
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(6);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_10_death_screen_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_10b_death_screen_light"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(12);

        // Click Title Screen button via REAL SDL3 left click -> inline confirm modal keeping instanceof DeathScreen == true!
        Rect titleBtnBounds = context.computeOnClient(mc ->
            ((RodelDeathScreen) mc.gui.screen()).uiRoot().findById("death-title-btn").transformedBounds()
        );
        context.getInput().setCursorPos(
            (titleBtnBounds.x() + titleBtnBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (titleBtnBounds.y() + titleBtnBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof DeathScreen)) {
                throw new AssertionError("Inline DeathScreen confirm modal must preserve screen instanceof DeathScreen!");
            }
            RodelDeathScreen ds = (RodelDeathScreen) mc.gui.screen();
            if (!ds.uiRoot().overlays().hasModal() || ds.uiRoot().findById("death-confirm-card") == null) {
                throw new AssertionError("Expected inline DeathScreen confirm modal overlay to mount");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b1_10c_death_confirm_modal_dark"));

        // Restore PauseScreen cleanly for subsequent teardown.
        context.runOnClient(mc -> mc.gui.setScreen(new PauseScreen(true)));
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);
    }

    private static void verifyBatch2FrontendScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        context.getInput().setCursorPos(640, 20);

        // 1. Credits & Attribution (Dark + Light)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new CreditsAndAttributionScreen(mc.gui.screen()));
        });
        context.waitForScreen(RodelCreditsAndAttributionScreen.class);
        waitRodelScreenSettled(context, RodelCreditsAndAttributionScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_01_credits_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelCreditsAndAttributionScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_01_credits_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 2. Telemetry Info Screen (Dark + Light)
        context.runOnClient(mc -> mc.gui.setScreen(new TelemetryInfoScreen(mc.gui.screen(), mc.options)));
        context.waitForScreen(RodelTelemetryInfoScreen.class);
        waitRodelScreenSettled(context, RodelTelemetryInfoScreen.class);
        context.runOnClient(mc -> {
            RodelTelemetryInfoScreen s = (RodelTelemetryInfoScreen) mc.gui.screen();
            if (s.state() == null || s.state().events().isEmpty()) {
                throw new AssertionError("RodelTelemetryInfoScreen must populate TelemetryEventType entries");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_02_telemetry_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelTelemetryInfoScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_02_telemetry_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 3. Online Options Screen (Dark + Light)
        context.runOnClient(mc -> mc.gui.setScreen(new OnlineOptionsScreen(mc.gui.screen(), mc.options)));
        context.waitForScreen(RodelOnlineOptionsScreen.class);
        waitRodelScreenSettled(context, RodelOnlineOptionsScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_03_online_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelOnlineOptionsScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_03_online_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 4–6. Create World Customizers: Superflat, Superflat Presets, and Single Biome!
        Rect spRect = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spRect.x() + spRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spRect.y() + spRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(6);

        Rect createRect = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
        context.getInput().setCursorPos(
            (createRect.x() + createRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (createRect.y() + createRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(8);
        context.getInput().setCursorPos(640, 20);

        // 4. Superflat Generator Customizer (Dark + Light)
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            WorldCreationUiState uiState = cw.getUiState();
            for (WorldCreationUiState.WorldTypeEntry entry : uiState.getNormalPresetList()) {
                if (entry.preset() != null && entry.preset().is(WorldPresets.FLAT)) {
                    uiState.setWorldType(entry);
                    break;
                }
            }
            PresetEditor editor = uiState.getPresetEditor();
            if (editor == null) {
                throw new AssertionError("Expected Superflat PresetEditor to be available");
            }
            mc.gui.setScreen(editor.createEditScreen(cw, uiState.getSettings()));
        });
        context.waitForScreen(RodelCreateFlatWorldScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            RodelCreateFlatWorldScreen s = (RodelCreateFlatWorldScreen) mc.gui.screen();
            if (s.state() == null || s.state().layers().isEmpty()) {
                throw new AssertionError("RodelCreateFlatWorldScreen must display terrain layers");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_04_create_flat_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_04_create_flat_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(6);

        // 5. Superflat Presets Browser (Dark + Light)
        context.runOnClient(mc -> {
            RodelCreateFlatWorldScreen flat = (RodelCreateFlatWorldScreen) mc.gui.screen();
            mc.gui.setScreen(new PresetFlatWorldScreen(flat));
        });
        context.waitForScreen(RodelPresetFlatWorldScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            RodelPresetFlatWorldScreen s = (RodelPresetFlatWorldScreen) mc.gui.screen();
            if (s.state() == null || s.state().presets().size() < 5) {
                throw new AssertionError("RodelPresetFlatWorldScreen must populate MC 26.3 Superflat presets");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_05_preset_flat_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_05_preset_flat_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelCreateFlatWorldScreen.class);
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(6);

        // 6. Single Biome Customizer (Dark + Light)
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            WorldCreationUiState uiState = cw.getUiState();
            for (WorldCreationUiState.WorldTypeEntry entry : uiState.getNormalPresetList()) {
                if (entry.preset() != null && entry.preset().is(WorldPresets.SINGLE_BIOME_SURFACE)) {
                    uiState.setWorldType(entry);
                    break;
                }
            }
            PresetEditor editor = uiState.getPresetEditor();
            if (editor == null) {
                throw new AssertionError("Expected Single Biome PresetEditor to be available");
            }
            mc.gui.setScreen(editor.createEditScreen(cw, uiState.getSettings()));
        });
        context.waitForScreen(RodelCreateBuffetWorldScreen.class);
        waitRodelScreenSettled(context, RodelCreateBuffetWorldScreen.class);
        context.runOnClient(mc -> {
            RodelCreateBuffetWorldScreen s = (RodelCreateBuffetWorldScreen) mc.gui.screen();
            if (s.state() == null || s.state().biomes().size() < 30) {
                throw new AssertionError("RodelCreateBuffetWorldScreen must populate MC 26.3 biomes");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_06_create_buffet_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelCreateBuffetWorldScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_06_create_buffet_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
    }

    private static void verifyBatch2InWorldScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        context.getInput().setCursorPos(640, 20);

        // Seed realistic live stats & real story advancements on the integrated server so both
        // StatsScreen (KPIs, General, Items with 3D icons, Mobs) and AdvancementsScreen (tree graph)
        // showcase live synced server data on Vulkan 1.4!
        context.runOnClient(mc -> {
            if (mc.getSingleplayerServer() != null) {
                mc.getSingleplayerServer().execute(() -> {
                    var players = mc.getSingleplayerServer().getPlayerList().getPlayers();
                    if (players.isEmpty()) {
                        return;
                    }
                    var sp = players.getFirst();
                    sp.awardStat(Stats.CUSTOM.get(Stats.PLAY_TIME), 72000);
                    sp.awardStat(Stats.CUSTOM.get(Stats.WALK_ONE_CM), 485000);
                    sp.awardStat(Stats.CUSTOM.get(Stats.SPRINT_ONE_CM), 210000);
                    sp.awardStat(Stats.CUSTOM.get(Stats.JUMP), 342);
                    sp.awardStat(Stats.CUSTOM.get(Stats.MOB_KILLS), 27);
                    sp.awardStat(Stats.CUSTOM.get(Stats.DEATHS), 1);
                    sp.awardStat(Stats.BLOCK_MINED.get(Blocks.STONE), 184);
                    sp.awardStat(Stats.BLOCK_MINED.get(Blocks.OAK_LOG), 42);
                    sp.awardStat(Stats.ITEM_CRAFTED.get(Items.DIAMOND_PICKAXE), 2);
                    sp.awardStat(Stats.ITEM_USED.get(Items.DIAMOND_PICKAXE), 184);
                    sp.awardStat(Stats.ITEM_CRAFTED.get(Items.TORCH), 64);
                    sp.awardStat(Stats.ITEM_USED.get(Items.TORCH), 38);
                    sp.awardStat(Stats.ITEM_PICKED_UP.get(Items.DIAMOND), 14);
                    BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace("zombie"))
                        .ifPresent(et -> sp.awardStat(Stats.ENTITY_KILLED.get(et), 15));
                    BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace("skeleton"))
                        .ifPresent(et -> sp.awardStat(Stats.ENTITY_KILLED.get(et), 8));
                    BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace("creeper"))
                        .ifPresent(et -> {
                            sp.awardStat(Stats.ENTITY_KILLED.get(et), 4);
                            sp.awardStat(Stats.ENTITY_KILLED_BY.get(et), 1);
                        });

                    var advMgr = mc.getSingleplayerServer().getAdvancements();
                    String[] grantIds = {
                        "minecraft:story/root",
                        "minecraft:story/mine_stone",
                        "minecraft:story/upgrade_tools",
                        "minecraft:story/smelt_iron",
                        "minecraft:story/obtain_armor",
                        "minecraft:story/iron_tools",
                        "minecraft:adventure/root",
                        "minecraft:adventure/kill_a_mob",
                        "minecraft:husbandry/root",
                        "minecraft:husbandry/plant_seed"
                    };
                    for (String idStr : grantIds) {
                        var holder = advMgr.get(Identifier.parse(idStr));
                        if (holder != null) {
                            var prog = sp.getAdvancements().getOrStartProgress(holder);
                            for (String criterion : prog.getRemainingCriteria()) {
                                sp.getAdvancements().award(holder, criterion);
                            }
                        }
                    }
                    // Flush advancement packet immediately even while singleplayer server is paused on PauseScreen!
                    sp.getAdvancements().flushDirty(sp, false);
                });
            }
        });
        context.waitTicks(12);

        // 7. World Statistics (General Dark/Light + Items 3D icons + Mobs badges)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new StatsScreen(mc.gui.screen(), mc.player.getStats()));
        });
        context.waitForScreen(RodelStatsScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelStatsScreen s && s.state() != null && !s.state().isLoading(), 200);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_07_stats_general_dark"));

        context.runOnClient(mc -> ((RodelStatsScreen) mc.gui.screen()).state().selectTab(StatsState.Tab.ITEMS));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_07_stats_items_dark"));

        context.runOnClient(mc -> ((RodelStatsScreen) mc.gui.screen()).state().selectTab(StatsState.Tab.MOBS));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_07_stats_mobs_dark"));

        context.runOnClient(mc -> {
            ((RodelStatsScreen) mc.gui.screen()).state().selectTab(StatsState.Tab.GENERAL);
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
        });
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_07_stats_general_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 8. Interactive Advancements Graph (Dark + Light)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements(), mc.gui.screen()));
        });
        context.waitForScreen(RodelAdvancementsScreen.class);
        context.waitTicks(14);
        context.runOnClient(mc -> {
            RodelAdvancementsScreen s = (RodelAdvancementsScreen) mc.gui.screen();
            if (s.state() == null || s.state().tabs().isEmpty()) {
                throw new AssertionError("RodelAdvancementsScreen must display synced advancement tabs");
            }
            s.state().selectNode("minecraft:story/smelt_iron");
        });
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_08_advancements_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b2_08_advancements_light"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);
    }

    private static void verifyPregameOrnamentsE2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String expectedBackend
    ) {
        String tag = expectedBackend.toLowerCase(java.util.Locale.ROOT);
        context.runOnClient(mc -> {
            RodelUiConfig.get().setStylizedBackdrop(true);
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            if (mc.gui.screen() instanceof RodelTitleScreen ts) {
                ts.setThemeMode(ThemeMode.DARK, true);
                ts.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            }
        });
        waitUntilSettled(context);

        // 1. MultiplayerHub with populated servers (Dark, Light, High-Contrast) -> MOTIF_NETWORK_SIGNAL
        context.runOnClient(mc -> mc.gui.setScreen(new JoinMultiplayerScreen(mc.gui.screen())));
        context.waitForScreen(RodelMultiplayerScreen.class);
        context.runOnClient(mc -> {
            RodelMultiplayerScreen mp = (RodelMultiplayerScreen) mc.gui.screen();
            mp.state().servers().set(List.of(
                new io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel(
                    "srv-alpine",
                    "Nordic Fjord SMP",
                    "play.nordicfjord.invalid",
                    "Architectural Survival · Season 4\nCustom copper & deepslate builds",
                    "Online",
                    "26.3",
                    false,
                    io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PingState.SUCCESSFUL,
                    24L,
                    18,
                    64,
                    List.of("Richasy", "Alex", "Steve"),
                    io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PACK_POLICY_ENABLED,
                    0,
                    null,
                    "nordic alpine"
                ),
                new io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel(
                    "srv-lan",
                    "Studio Redstone Lab (LAN)",
                    "192.168.1.42:54321",
                    "Local testing realm",
                    "LAN",
                    "26.3",
                    true,
                    io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PingState.SUCCESSFUL,
                    4L,
                    2,
                    8,
                    List.of("Mina"),
                    io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PACK_POLICY_PROMPT,
                    -1,
                    null,
                    "lan studio"
                ),
                new io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel(
                    "srv-offline",
                    "Legacy Archive",
                    "archive.example.invalid",
                    "Maintenance window",
                    "Offline",
                    "26.2",
                    false,
                    io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PingState.UNREACHABLE,
                    -1L,
                    -1,
                    -1,
                    List.of(),
                    io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PACK_POLICY_DISABLED,
                    1,
                    null,
                    "archive"
                )
            ));
            mp.state().selectedServerId().set("srv-alpine");
            mp.state().syncView();
        });
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelMultiplayerScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_01_multiplayer_dark"));

        context.runOnClient(mc -> ((RodelMultiplayerScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelMultiplayerScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_02_multiplayer_light"));

        context.runOnClient(mc -> {
            mc.options.highContrast().set(true);
            ((RodelMultiplayerScreen) mc.gui.screen()).setThemeMode(ThemeMode.HIGH_CONTRAST);
        });
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.overlay() == null, 400);
        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelMultiplayerScreen mp) {
                mp.state().servers().set(List.of(
                    new io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel(
                        "srv-alpine",
                        "Nordic Fjord SMP",
                        "play.nordicfjord.invalid",
                        "Architectural Survival · Season 4",
                        "Online",
                        "26.3",
                        false,
                        io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PingState.SUCCESSFUL,
                        24L,
                        18,
                        64,
                        List.of("Richasy", "Alex"),
                        io.github.richasy.rodel.ui.screens.multiplayer.ServerEntryModel.PACK_POLICY_ENABLED,
                        0,
                        null,
                        "nordic alpine"
                    )
                ));
                mp.state().selectedServerId().set("srv-alpine");
                mp.state().syncView();
            }
        });
        waitRodelScreenSettled(context, RodelMultiplayerScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_03_multiplayer_hc"));

        context.runOnClient(mc -> {
            mc.options.highContrast().set(false);
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.overlay() == null, 400);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 2. WorldHub Continue Spotlight hero card (Hardcore crimson crown + subtle corner ticks)
        context.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(mc.gui.screen())));
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.runOnClient(mc -> {
            RodelSelectWorldScreen ws = (RodelSelectWorldScreen) mc.gui.screen();
            ws.state().worlds().set(List.of(
                new io.github.richasy.rodel.ui.screens.worlds.WorldEntryModel(
                    "fjord-hardcore",
                    "Fjord Citadel · Hardcore",
                    1_750_000_000_000L,
                    "Just now",
                    "26.3",
                    "hardcore",
                    "Hardcore",
                    true,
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
                    null,
                    "fjord hardcore"
                ),
                new io.github.richasy.rodel.ui.screens.worlds.WorldEntryModel(
                    "redstone-creative",
                    "Redstone Sandbox",
                    1_749_900_000_000L,
                    "Yesterday",
                    "26.3",
                    "creative",
                    "Creative",
                    false,
                    true,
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
                    null,
                    "redstone creative"
                )
            ));
            ws.state().syncView();
        });
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_04_worldhub_hardcore_dark"));

        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_05_worldhub_hardcore_light"));

        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitFor(mc -> mc.gui.overlay() == null, 200);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 3. Create quick live world to capture DeathScreen (MOTIF_DEATH_OBELISK), Stats (KPI cards), & Advancements (MOTIF_ADVANCEMENT_STAR)
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(6);
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
        context.getInput().setCursorPos(
            (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(16);

        // Seed starter advancements so AdvancementsScreen renders populated graph + MOTIF_ADVANCEMENT_STAR inspector!
        context.runOnClient(mc -> {
            if (mc.getSingleplayerServer() != null && mc.player != null) {
                mc.getSingleplayerServer().execute(() -> {
                    var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                    if (sp == null) {
                        return;
                    }
                    var advMgr = mc.getSingleplayerServer().getAdvancements();
                    String[] grantIds = {
                        "minecraft:story/root",
                        "minecraft:story/mine_stone",
                        "minecraft:story/upgrade_tools",
                        "minecraft:story/smelt_iron",
                        "minecraft:story/obtain_armor",
                        "minecraft:story/iron_tools",
                        "minecraft:story/cure_zombie_villager",
                        "minecraft:adventure/root",
                        "minecraft:husbandry/root"
                    };
                    for (String idStr : grantIds) {
                        var holder = advMgr.get(Identifier.parse(idStr));
                        if (holder != null) {
                            var prog = sp.getAdvancements().getOrStartProgress(holder);
                            for (String criterion : prog.getRemainingCriteria()) {
                                sp.getAdvancements().award(holder, criterion);
                            }
                        }
                    }
                    sp.getAdvancements().flushDirty(sp, false);
                });
            }
        });
        context.waitTicks(12);

        // 3a. DeathScreen (Dark + Light) -> MOTIF_DEATH_OBELISK
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new DeathScreen(Component.literal("Player fell from a high place"), false, mc.player));
        });
        context.waitForScreen(RodelDeathScreen.class);
        context.waitTicks(24);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_06_death_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_07_death_light"));

        // 3b. StatsScreen General KPI Cards (Dark) -> MOTIF_ADVANCEMENT_STAR (ROLE_SUPPORT)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new StatsScreen(new PauseScreen(true), mc.player.getStats()));
        });
        context.waitForScreen(RodelStatsScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelStatsScreen s && s.state() != null && !s.state().isLoading(), 200);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_08_stats_dark"));

        // 3c. AdvancementsScreen (Dark + Light) -> MOTIF_ADVANCEMENT_STAR
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements(), new PauseScreen(true)));
        });
        context.waitForScreen(RodelAdvancementsScreen.class);
        context.waitTicks(14);
        context.runOnClient(mc -> {
            RodelAdvancementsScreen s = (RodelAdvancementsScreen) mc.gui.screen();
            if (s.state() != null && !s.state().tabs().isEmpty()) {
                s.state().selectNode("minecraft:story/cure_zombie_villager");
            }
        });
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_09_advancements_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("orn_" + tag + "_10_advancements_light"));

        // Clean disconnect back to TitleScreen for 0 shutdown leaks
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
        );
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Focused pregame_ornaments E2E passed cleanly on {}!", tag);
    }

    /**
     * Dual-backend (Vulkan 1.4 &amp; OpenGL 3.3) E2E verification for the final 2 concrete MC 26.3
     * screens achieving full 119 / 119 coverage: {@link RodelPopupScreen} (covering
     * {@code RealmsPopups} warnings, {@code setImage} banner popups, multi-button layouts,
     * {@code PopupScreen::onClose} return flow, and Esc dismissal) and
     * {@link RodelDeathTitleConfirmScreen} (covering standalone {@code DeathScreen.TitleConfirmScreen},
     * post-{@code setScreen} {@code setDelay(20)} forwarding without NPE, 20-tick lockout, crimson
     * veil + {@code MOTIF_DEATH_OBELISK}, and live 3D world backing).
     */
    private static void verifyPopupAndDeathConfirmE2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        String tag = backendTag.toLowerCase();
        var warningContinueClicks = new java.util.concurrent.atomic.AtomicInteger();
        var bannerCloseCalls = new java.util.concurrent.atomic.AtomicInteger();
        var deathConfirmChoice = new java.util.concurrent.atomic.AtomicReference<Boolean>();

        // 1. RealmsPopups.warningPopupScreen -> intercepted as RodelPopupScreen (instanceof PopupScreen)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            Screen bg = mc.gui.screen();
            mc.gui.setScreen(com.mojang.realmsclient.gui.screens.RealmsPopups.warningPopupScreen(
                bg,
                Component.literal("Closing this Realm temporarily disconnects all online players until you reopen it."),
                popup -> {
                    warningContinueClicks.incrementAndGet();
                    popup.onClose();
                }
            ));
        });
        context.waitForScreen(RodelPopupScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof PopupScreen)) {
                throw new AssertionError("RodelPopupScreen must extend PopupScreen for caller compatibility");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_01_popup_warning_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_02_popup_warning_light"));

        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(true);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_03_popup_warning_hc"));

        context.runOnClient(mc -> mc.options.highContrast().set(false));
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(6);

        // Click Cancel button (action = PopupScreen::onClose) via real SDL mouse click -> returns to RodelTitleScreen
        Rect cancelBounds = context.computeOnClient(mc ->
            ((RodelPopupScreen) mc.gui.screen()).uiRoot().findById("popup-action-1").bounds()
        );
        context.getInput().setCursorPos(
            (cancelBounds.x() + cancelBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (cancelBounds.y() + cancelBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        if (warningContinueClicks.get() != 0) {
            throw new AssertionError("Cancel button must not invoke Continue callback");
        }

        // 2. PopupScreen.Builder with genuine 130x64 Realms texture (setImage), 2 messages, 3 buttons, & onClose
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            Screen bg = mc.gui.screen();
            mc.gui.setScreen(new PopupScreen.Builder(bg, Component.literal("New Realms Season"))
                .setImage(Identifier.withDefaultNamespace("textures/gui/realms/survival_spawn.png"))
                .addMessage(Component.literal("Curated survival spawn templates are now available for every Realm slot."))
                .addMessage(Component.literal("Switch worlds anytime from Configure Realm without losing your existing backups."))
                .addButton(Component.literal("Explore"), PopupScreen::onClose)
                .addButton(Component.literal("Later"), PopupScreen::onClose)
                .addButton(CommonComponents.GUI_CANCEL, PopupScreen::onClose)
                .onClose(bannerCloseCalls::incrementAndGet)
                .build());
        });
        context.waitForScreen(RodelPopupScreen.class);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_04_popup_banner_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_05_popup_banner_light"));

        // Esc dismisses cleanly, invokes onClose Runnable, and returns to RodelTitleScreen
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        if (bannerCloseCalls.get() != 1) {
            throw new AssertionError("Expected PopupScreen onClose callback to fire once on Escape, got: " + bannerCloseCalls.get());
        }

        // 2b. BackupConfirmScreen -> RodelBackupConfirmScreen (multi-line CJK prose + 3 equal buttons enclosed inside panel)
        var backupCancelCalls = new java.util.concurrent.atomic.AtomicInteger();
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            Screen bg = mc.gui.screen();
            mc.gui.setScreen(new BackupConfirmScreen(
                () -> {
                    backupCancelCalls.incrementAndGet();
                    mc.gui.setScreen(bg);
                },
                (backup, eraseCache) -> mc.gui.setScreen(bg),
                Component.literal("你确定要加载此世界吗？"),
                Component.literal("此世界使用了实验性设置，这些设置可能会在未来停止运作。我们无法保证此世界能正常加载或运作。务必谨慎！"),
                Component.literal("创建备份并加载"),
                false
            ));
        });
        context.waitForScreen(RodelBackupConfirmScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            RodelBackupConfirmScreen bs = (RodelBackupConfirmScreen) mc.gui.screen();
            Rect panel = bs.uiRoot().findById("backup-confirm-panel").bounds();
            Rect footer = bs.uiRoot().findById("backup-confirm-footer").bounds();
            Rect backupBtn = bs.uiRoot().findById("backup-confirm-backup").bounds();
            Rect skipBtn = bs.uiRoot().findById("backup-confirm-skip").bounds();
            Rect cancelBtn = bs.uiRoot().findById("backup-confirm-cancel").bounds();
            if (footer.bottom() > panel.bottom() + 0.5f) {
                throw new AssertionError("BackupConfirm footer overflowed panel: footer=" + footer + " panel=" + panel);
            }
            if (panel.bottom() - backupBtn.bottom() < 13.5f
                || panel.bottom() - skipBtn.bottom() < 13.5f
                || panel.bottom() - cancelBtn.bottom() < 13.5f) {
                throw new AssertionError("BackupConfirm buttons lacked bottom padding inside panel: panel=" + panel + " btn=" + backupBtn);
            }
            if (Math.abs(backupBtn.y() - cancelBtn.y()) > 0.5f) {
                throw new AssertionError("Expected 3 desktop buttons on a single row: backup=" + backupBtn + " cancel=" + cancelBtn);
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_05b_backup_confirm_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_05c_backup_confirm_light"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        Rect backupCancelBounds = context.computeOnClient(mc ->
            ((RodelBackupConfirmScreen) mc.gui.screen()).uiRoot().findById("backup-confirm-cancel").bounds()
        );
        context.getInput().setCursorPos(
            (backupCancelBounds.x() + backupCancelBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (backupCancelBounds.y() + backupCancelBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        if (backupCancelCalls.get() != 1) {
            throw new AssertionError("Expected BackupConfirmScreen Cancel click to fire once, got: " + backupCancelCalls.get());
        }

        // 3. Create live world to verify standalone DeathScreen.TitleConfirmScreen + post-setScreen setDelay(20)
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(6);
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
        context.getInput().setCursorPos(
            (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(16);

        // Open DeathScreen.TitleConfirmScreen and call vanilla.setDelay(20) AFTER setScreen() (exact vanilla DeathScreen order!)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            DeathScreen.TitleConfirmScreen vanillaConfirm = new DeathScreen.TitleConfirmScreen(
                mc.gui.screen(),
                accepted -> {
                    deathConfirmChoice.set(accepted);
                    mc.gui.setScreen(null);
                },
                Component.translatable("deathScreen.quit.confirm"),
                CommonComponents.EMPTY,
                Component.translatable("deathScreen.titleScreen"),
                Component.translatable("deathScreen.respawn")
            );
            mc.gui.setScreen(vanillaConfirm);
            vanillaConfirm.setDelay(20);
        });
        context.waitForScreen(RodelDeathTitleConfirmScreen.class);
        context.runOnClient(mc -> {
            Screen active = mc.gui.screen();
            if (!(active instanceof DeathScreen.TitleConfirmScreen)) {
                throw new AssertionError("RodelDeathTitleConfirmScreen must extend DeathScreen.TitleConfirmScreen");
            }
            RodelDeathTitleConfirmScreen scr = (RodelDeathTitleConfirmScreen) active;
            if (scr.state() == null || scr.state().actionsEnabled().get() || scr.state().remainingDelayTicks().get() <= 0) {
                throw new AssertionError("Expected post-setScreen vanilla.setDelay(20) to lock actions cleanly");
            }
        });
        // Wait out 20-tick lockout so buttons illuminate cleanly for screenshots
        context.waitTicks(24);
        context.runOnClient(mc -> {
            RodelDeathTitleConfirmScreen scr = (RodelDeathTitleConfirmScreen) mc.gui.screen();
            if (scr.state() == null || !scr.state().actionsEnabled().get()) {
                throw new AssertionError("Expected 20-tick lockout to finish cleanly");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_06_death_confirm_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_07_death_confirm_light"));

        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(true);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("pdc_" + tag + "_08_death_confirm_hc"));

        context.runOnClient(mc -> mc.options.highContrast().set(false));
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(6);

        // Click Cancel (Respawn) button via real SDL click -> callback(false) closes screen back into live world
        Rect deathCancelBounds = context.computeOnClient(mc ->
            ((RodelDeathTitleConfirmScreen) mc.gui.screen()).uiRoot().findById("death-title-confirm-cancel").bounds()
        );
        context.getInput().setCursorPos(
            (deathCancelBounds.x() + deathCancelBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (deathCancelBounds.y() + deathCancelBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.gui.screen() == null, 200);
        if (!Boolean.FALSE.equals(deathConfirmChoice.get())) {
            throw new AssertionError("Expected Cancel click to pass false to BooleanConsumer, got: " + deathConfirmChoice.get());
        }

        // Clean disconnect back to TitleScreen for 0 shutdown leaks
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
        );
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Focused popup_and_death_confirm E2E passed cleanly on {}!", tag);
    }

    private static DialogConnectionAccess createStubDialogAccess() {
        ServerLinks links = new ServerLinks(List.of(
            ServerLinks.Entry.knownType(ServerLinks.KnownLinkType.WEBSITE, URI.create("https://minecraft.net")),
            ServerLinks.Entry.knownType(ServerLinks.KnownLinkType.COMMUNITY_GUIDELINES, URI.create("https://minecraft.net/community")),
            ServerLinks.Entry.knownType(ServerLinks.KnownLinkType.SUPPORT, URI.create("https://help.minecraft.net")),
            ServerLinks.Entry.knownType(ServerLinks.KnownLinkType.BUG_REPORT, URI.create("https://bugs.mojang.com"))
        ));
        return new DialogConnectionAccess() {
            @Override
            public void disconnect(Component reason) {}

            @Override
            public void runCommand(String command, Screen nextScreen) {}

            @Override
            public void openDialog(Holder<Dialog> dialog, Screen nextScreen) {}

            @Override
            public void sendCustomAction(Identifier id, Optional<Tag> payload) {}

            @Override
            public ServerLinks serverLinks() {
                return links;
            }
        };
    }

    private static void verifyBatch3FrontendScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        context.getInput().setCursorPos(640, 20);
        DialogConnectionAccess stubAccess = createStubDialogAccess();

        // 1. CodeOfConductScreen (Dark + Light)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            Screen parent = mc.gui.screen();
            ServerData server = new ServerData("Alpine SMP", "play.alpine-smp.example", ServerData.Type.OTHER);
            String rules = "Welcome to Alpine SMP!\n\n"
                + "1. Respect every builder and keep public chat welcoming.\n"
                + "2. No griefing, stealing, or unauthorized client modifications.\n"
                + "3. Keep redstone farms lag-friendly near spawn chunks.\n"
                + "4. Report issues using /helpop or our community portal.";
            mc.gui.setScreen(new CodeOfConductScreen(server, parent, rules, accepted -> mc.gui.setScreen(parent)));
        });
        context.waitForScreen(RodelCodeOfConductScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelCodeOfConductScreen s = (RodelCodeOfConductScreen) mc.gui.screen();
            if (s.shouldCloseOnEsc()) {
                throw new AssertionError("RodelCodeOfConductScreen must keep shouldCloseOnEsc() == false");
            }
            s.state().setStopShowing(true);
        });
        context.waitTicks(4);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_01_code_of_conduct_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_01_code_of_conduct_light"));
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            ((RodelCodeOfConductScreen) mc.gui.screen()).state().invokeAcknowledge();
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 2. FriendsListConfirmScreen (Dark + Light, clickable privacy link extracted)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            Screen parent = mc.gui.screen();
            Component link = Component.translatable("options.friendsList.confirm.message.link")
                .withStyle(st -> st.withUnderlined(true).withClickEvent(new ClickEvent.OpenUrl(CommonLinks.PRIVACY_AND_ONLINE_SETTINGS)));
            Component body = Component.translatable("options.friendsList.confirm.message", link);
            mc.gui.setScreen(new FriendsListConfirmScreen(
                accepted -> mc.gui.setScreen(parent),
                Component.translatable("options.friendsList.confirm.title"),
                body,
                Component.translatable("options.friendsList.confirm.turnOn"),
                Component.translatable("options.friendsList.confirm.turnOff")
            ));
        });
        context.waitForScreen(RodelConfirmScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelConfirmScreen s = (RodelConfirmScreen) mc.gui.screen();
            if (s.state().links().isEmpty()) {
                throw new AssertionError("FriendsListConfirmScreen adapter must extract clickable OpenUrl links");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_02_friends_confirm_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_02_friends_confirm_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 3. FriendsOverlayScreen (Friends Dark + Pending Dark + Friends Light)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new FriendsOverlayScreen(mc, mc.gui.screen()));
        });
        context.waitForScreen(RodelFriendsOverlayScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            Screen s = mc.gui.screen();
            if (!(s instanceof FriendsOverlayScreen)) {
                throw new AssertionError("RodelFriendsOverlayScreen must preserve instanceof FriendsOverlayScreen");
            }
            RodelFriendsOverlayScreen rf = (RodelFriendsOverlayScreen) s;
            rf.state().updateSnapshot(
                FriendsOverlayState.LoadState.READY,
                null,
                List.of(
                    new FriendsOverlayState.FriendEntryModel("f1", "NordicSteve", true, Component.translatable("gui.friends.presence.status.playing_server").getString(), 1, false),
                    new FriendsOverlayState.FriendEntryModel("f2", "EmeraldAri", true, Component.translatable("gui.friends.presence.status.online").getString(), 4, false),
                    new FriendsOverlayState.FriendEntryModel("f3", "CraftyKai", false, Component.translatable("gui.friends.presence.status.offline").getString(), 5, false)
                ),
                List.of(
                    new FriendsOverlayState.RequestEntryModel("in1", "RedstoneNoor", false),
                    new FriendsOverlayState.RequestEntryModel("in2", "AlpineZuri", false)
                ),
                List.of(
                    new FriendsOverlayState.RequestEntryModel("out1", "SkyblockMakena", false)
                )
            );
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_03_friends_list_dark"));
        context.runOnClient(mc -> ((RodelFriendsOverlayScreen) mc.gui.screen()).state().setTab(FriendsOverlayState.Tab.PENDING));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_03_friends_pending_dark"));
        context.runOnClient(mc -> {
            ((RodelFriendsOverlayScreen) mc.gui.screen()).state().setTab(FriendsOverlayState.Tab.FRIENDS);
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
        });
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_03_friends_list_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 4. SimpleDialogScreen (ConfirmationDialog with PlainMessage + 3D ItemBody + all 4 InputControls)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            Screen parent = mc.gui.screen();
            CommonDialogData common = new CommonDialogData(
                Component.literal("Configure Skyblock Island"),
                Optional.empty(),
                true,
                false,
                DialogAction.CLOSE,
                List.of(
                    new PlainMessage(Component.literal("Customize your starter kit and island settings before teleporting to the world."), 280),
                    new ItemBody(
                        new ItemStackTemplate(Items.DIAMOND_PICKAXE, 1),
                        Optional.of(new PlainMessage(Component.literal("Starter Pickaxe Pack — includes Efficiency II for your first cobblestone generator."), 220)),
                        true,
                        true,
                        16,
                        16
                    )
                ),
                List.of(
                    new Input("pvp", new BooleanInput(Component.literal("Allow Visitors PvP"), false, "true", "false")),
                    new Input("radius", new NumberRangeInput(200, Component.literal("Island Border"), "options.generic_value", new NumberRangeInput.RangeInfo(16f, 256f, Optional.of(128f), Optional.of(16f)))),
                    new Input("biome", new SingleOptionInput(200, List.of(
                        new SingleOptionInput.Entry("plains", Optional.of(Component.literal("Plains")), false),
                        new SingleOptionInput.Entry("taiga", Optional.of(Component.literal("Taiga")), true),
                        new SingleOptionInput.Entry("cherry", Optional.of(Component.literal("Cherry")), false)
                    ), Component.literal("Starting Biome"), true)),
                    new Input("motd", new net.minecraft.server.dialog.input.TextInput(200, Component.literal("Welcome Message"), true, "Welcome to Alpine Skyblock!", 64, Optional.empty()))
                )
            );
            ConfirmationDialog dialog = new ConfirmationDialog(
                common,
                new ActionButton(new CommonButtonData(Component.literal("Create Island"), Optional.of(Component.literal("Confirm & teleport")), 150), Optional.empty()),
                new ActionButton(new CommonButtonData(CommonComponents.GUI_CANCEL, Optional.empty(), 150), Optional.empty())
            );
            mc.gui.setScreen(DialogScreens.createFromData(dialog, parent, stubAccess));
        });
        context.waitForScreen(RodelServerDialogScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof DialogScreen<?>)) {
                throw new AssertionError("RodelServerDialogScreen must preserve instanceof DialogScreen");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_04_dialog_simple_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_04_dialog_simple_light"));

        // 5. DialogScreen.WarningScreen opened via top-right warning button (Dark + Light)
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(6);
        Rect warnBounds = context.computeOnClient(mc ->
            ((RodelServerDialogScreen) mc.gui.screen()).uiRoot().findById("server-dialog-warning").bounds()
        );
        context.getInput().setCursorPos(
            (warnBounds.x() + warnBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (warnBounds.y() + warnBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelDialogWarningScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            Screen s = mc.gui.screen();
            if (!(s instanceof DialogScreen.WarningScreen ws) || !(ws.returnScreen() instanceof RodelServerDialogScreen)) {
                throw new AssertionError("RodelDialogWarningScreen must preserve DialogScreen.WarningScreen & returnScreen()");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_07_dialog_warning_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_07_dialog_warning_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        // Esc returns from WarningScreen -> RodelServerDialogScreen -> RodelTitleScreen
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelServerDialogScreen.class);
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 6. MultiButtonDialogScreen (2-column action menu, Dark + Light)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            Screen parent = mc.gui.screen();
            CommonDialogData common = new CommonDialogData(
                Component.literal("Realm Teleport Hub"),
                Optional.empty(),
                true,
                false,
                DialogAction.CLOSE,
                List.of(new PlainMessage(Component.literal("Choose a destination warp across the server network."), 280)),
                List.of()
            );
            MultiActionDialog multi = new MultiActionDialog(
                common,
                List.of(
                    new ActionButton(new CommonButtonData(Component.literal("Alpine Spawn"), Optional.of(Component.literal("Main trading plaza")), 150), Optional.empty()),
                    new ActionButton(new CommonButtonData(Component.literal("Resource Overworld"), Optional.of(Component.literal("Resets monthly")), 150), Optional.empty()),
                    new ActionButton(new CommonButtonData(Component.literal("Player Market"), Optional.of(Component.literal("124 active shops")), 150), Optional.empty()),
                    new ActionButton(new CommonButtonData(Component.literal("PvP Arena"), Optional.of(Component.literal("Keep-inventory duels")), 150), Optional.empty()),
                    new ActionButton(new CommonButtonData(Component.literal("Event Coliseum"), Optional.empty(), 150), Optional.empty())
                ),
                Optional.of(new ActionButton(new CommonButtonData(CommonComponents.GUI_BACK, Optional.empty(), 150), Optional.empty())),
                2
            );
            mc.gui.setScreen(DialogScreens.createFromData(multi, parent, stubAccess));
        });
        context.waitForScreen(RodelServerDialogScreen.class);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_05_dialog_multi_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_05_dialog_multi_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 7. DialogListDialogScreen & ServerLinksDialogScreen
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            NoticeDialog subNotice = new NoticeDialog(
                new CommonDialogData(Component.literal("Server Rules"), Optional.of(Component.literal("Server Rules")), true, false, DialogAction.CLOSE, List.of(), List.of()),
                NoticeDialog.DEFAULT_ACTION
            );
            DialogListDialog listDialog = new DialogListDialog(
                new CommonDialogData(Component.literal("Help Center"), Optional.empty(), true, false, DialogAction.CLOSE, List.of(), List.of()),
                HolderSet.direct(Holder.direct(subNotice)),
                Optional.of(new ActionButton(new CommonButtonData(CommonComponents.GUI_BACK, Optional.empty(), 150), Optional.empty())),
                2,
                150
            );
            mc.gui.setScreen(DialogScreens.createFromData(listDialog, parent, stubAccess));
        });
        context.waitForScreen(RodelServerDialogScreen.class);
        context.waitTicks(6);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            ServerLinksDialog linksDialog = new ServerLinksDialog(
                new CommonDialogData(
                    Component.literal("Community & Support Links"),
                    Optional.empty(),
                    true,
                    false,
                    DialogAction.CLOSE,
                    List.of(new PlainMessage(Component.literal("Official portals and support resources published by this server."), 280)),
                    List.of()
                ),
                Optional.of(new ActionButton(new CommonButtonData(CommonComponents.GUI_BACK, Optional.empty(), 150), Optional.empty())),
                2,
                150
            );
            mc.gui.setScreen(DialogScreens.createFromData(linksDialog, parent, stubAccess));
        });
        context.waitForScreen(RodelServerDialogScreen.class);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_06_dialog_links_dark"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 8. WaitingForResponseScreen (Countdown reveal Dark + Unlocked Light)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new WaitingForResponseScreen(mc.gui.screen()));
        });
        context.waitForScreen(RodelWaitingForResponseScreen.class);
        context.waitTicks(28);
        context.runOnClient(mc -> {
            Screen s = mc.gui.screen();
            if (!(s instanceof WaitingForResponseScreen) || s.shouldCloseOnEsc()) {
                throw new AssertionError("WaitingForResponseScreen must extend WaitingForResponseScreen and stay locked before 5s");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_08_waiting_response_dark"));
        context.waitTicks(80);
        context.runOnClient(mc -> {
            if (!mc.gui.screen().shouldCloseOnEsc()) {
                throw new AssertionError("WaitingForResponseScreen must unlock after 5s countdown");
            }
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
        });
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_08_waiting_response_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
    }

    private static void verifyBatch3InWorldScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        context.getInput().setCursorPos(640, 20);

        // 9. SocialInteractionsScreen over live 3D world (Dark + Light)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new SocialInteractionsScreen(mc.gui.screen()));
        });
        context.waitForScreen(RodelSocialInteractionsScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            Screen s = mc.gui.screen();
            if (!(s instanceof SocialInteractionsScreen) || s.isPauseScreen()) {
                throw new AssertionError("RodelSocialInteractionsScreen must extend SocialInteractionsScreen and return isPauseScreen() == false");
            }
            RodelSocialInteractionsScreen rs = (RodelSocialInteractionsScreen) s;
            rs.state().updatePlayers(
                Component.translatable("gui.socialInteractions.server_label.multiple", "Alpine Valley", 4).getString(),
                List.of(
                    new SocialInteractionsState.PlayerModel("self", "BuilderAlex", true, false, false, true, false, false, Component.translatable("gui.socialInteractions.tooltip.report.self").getString(), Component.translatable("gui.friends.presence.status.online").getString()),
                    new SocialInteractionsState.PlayerModel("p2", "NordicSteve", true, false, false, false, true, true, null, Component.translatable("gui.friends.presence.status.online").getString()),
                    new SocialInteractionsState.PlayerModel("p3", "HiddenKai", true, true, false, false, false, true, null, Component.translatable("gui.socialInteractions.status_hidden").getString()),
                    new SocialInteractionsState.PlayerModel("p4", "BlockedNoor", false, false, true, false, false, true, null, Component.translatable("gui.socialInteractions.status_blocked_offline").getString())
                )
            );
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_09_social_interactions_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_09_social_interactions_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 10. Server Dialog rendered directly over live 3D Minecraft world
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            CommonDialogData common = new CommonDialogData(
                Component.literal("Claim Daily Reward"),
                Optional.empty(),
                true,
                false,
                DialogAction.CLOSE,
                List.of(
                    new ItemBody(
                        new ItemStackTemplate(Items.ENCHANTED_GOLDEN_APPLE, 2),
                        Optional.of(new PlainMessage(Component.literal("Thank you for playing today! Select your bonus pack below."), 220)),
                        true,
                        true,
                        16,
                        16
                    ),
                    new ItemBody(
                        new ItemStackTemplate(Items.DIAMOND_PICKAXE, 1),
                        Optional.of(new PlainMessage(Component.literal("Builder's Pickaxe — ready for deep slate mining."), 220)),
                        true,
                        true,
                        16,
                        16
                    )
                ),
                List.of()
            );
            NoticeDialog notice = new NoticeDialog(
                common,
                new ActionButton(new CommonButtonData(Component.literal("Claim Reward"), Optional.empty(), 150), Optional.empty())
            );
            mc.gui.setScreen(DialogScreens.createFromData(notice, parent, createStubDialogAccess()));
        });
        context.waitForScreen(RodelServerDialogScreen.class);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_10_dialog_inworld_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b3_10_dialog_inworld_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);
    }

    private static void verifyBatch4FrontendScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        context.getInput().setCursorPos(640, 20);

        // 1. ErrorScreen -> RodelConfirmScreen (single right-half-width WinUI action)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new ErrorScreen(
                Component.translatable("selectWorld.load_folder_access"),
                Component.translatable("datapackFailure.safeMode.failed.description")
            ));
        });
        context.waitForScreen(RodelConfirmScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelConfirmScreen cs = (RodelConfirmScreen) mc.gui.screen();
            if (cs.state().cancelLabel() != null) {
                throw new AssertionError("ErrorScreen should expose a single cancel-less WinUI action");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_01_error_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_01_error_light"));
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 2. OutOfMemoryScreen -> RodelConfirmScreen (critical dual action)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new OutOfMemoryScreen());
        });
        context.waitForScreen(RodelConfirmScreen.class);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_02_oom_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_02_oom_light"));
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 3. DatapackLoadFailureScreen -> RodelConfirmScreen (Safe Mode recovery)
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new DatapackLoadFailureScreen(
                () -> mc.gui.setScreen(parent),
                () -> mc.gui.setScreen(parent)
            ));
        });
        context.waitForScreen(RodelConfirmScreen.class);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_03_datapack_failure_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_03_datapack_failure_light"));
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 4. FileFixerProgressScreen -> RodelFileFixerProgressScreen (live UpgradeProgress telemetry + WinUI half-width Cancel)
        UpgradeProgress[] fixerProgress = new UpgradeProgress[1];
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            UpgradeProgress up = new UpgradeProgress();
            up.setApplicableFixerAmount(3);
            up.incrementRunningFileFixer();
            up.incrementRunningFileFixer();
            up.setType(UpgradeProgress.Type.REGIONS);
            up.addTotalFileFixOperations(420);
            up.incrementFinishedOperationsBy(268);
            fixerProgress[0] = up;
            mc.gui.setScreen(new FileFixerProgressScreen(up));
        });
        context.waitForScreen(RodelFileFixerProgressScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelFileFixerProgressScreen fs = (RodelFileFixerProgressScreen) mc.gui.screen();
            if (fs.state() == null || fs.state().scanning().get() || fs.state().totalFinished().get() != 268) {
                throw new AssertionError("Expected FileFixerProgressScreen to project live 268/420 UpgradeProgress counters");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_04_file_fixer_progress_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_04_file_fixer_progress_light"));
        // Click Cancel button to verify real UpgradeProgress cancellation wiring
        Rect fixerCancel = context.computeOnClient(mc ->
            ((RodelFileFixerProgressScreen) mc.gui.screen()).uiRoot().findById("file-fixer-cancel").transformedBounds()
        );
        context.getInput().setCursorPos(
            (fixerCancel.x() + fixerCancel.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (fixerCancel.y() + fixerCancel.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!fixerProgress[0].isCanceled()) {
                throw new AssertionError("Clicking Cancel on RodelFileFixerProgressScreen must cancel UpgradeProgress");
            }
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.getInput().setCursorPos(640, 20);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 5. FileFixerAbortedScreen -> RodelConfirmScreen (with inline bug-tracker link row)
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new FileFixerAbortedScreen(
                () -> mc.gui.setScreen(parent),
                Component.translatable("upgradeWorld.aborted.file_already_exists")
            ));
        });
        context.waitForScreen(RodelConfirmScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelConfirmScreen cs = (RodelConfirmScreen) mc.gui.screen();
            if (cs.state().links().size() != 1) {
                throw new AssertionError("Expected FileFixerAbortedScreen to show 1 inline bug-tracker link row");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_05_file_fixer_aborted_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_05_file_fixer_aborted_light"));
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 6. RecoverWorldDataScreen -> RodelRecoverWorldDataScreen (corrupted level.dat + healthy level.dat_old)
        LevelStorageSource.LevelStorageAccess[] recoverAccessHolder = new LevelStorageSource.LevelStorageAccess[1];
        Path[] recoverTempDirHolder = new Path[1];
        try {
            context.runOnClient(mc -> {
                try {
                    Path tempSaves = Files.createTempDirectory("rodel-b4-recover-");
                    recoverTempDirHolder[0] = tempSaves;
                    LevelStorageSource source = LevelStorageSource.createDefault(tempSaves);
                    LevelStorageSource.LevelStorageAccess access = source.createAccess("AlpineValley");
                    recoverAccessHolder[0] = access;
                    Files.write(
                        access.getLevelDirectory().dataFile(),
                        "CORRUPTED_NBT_HEADER_BYTES".getBytes(StandardCharsets.UTF_8)
                    );
                    CompoundTag data = new CompoundTag();
                    data.putInt("version", 19133);
                    data.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
                    data.putString("LevelName", "Alpine Valley");
                    data.putInt("GameType", 0);
                    data.putLong("LastPlayed", System.currentTimeMillis() - 600_000L);
                    CompoundTag ver = new CompoundTag();
                    ver.putInt("Id", SharedConstants.getCurrentVersion().dataVersion().version());
                    ver.putString("Name", SharedConstants.getCurrentVersion().name());
                    ver.putString("Series", "main");
                    ver.putBoolean("Snapshot", !SharedConstants.getCurrentVersion().stable());
                    data.put("Version", ver);
                    CompoundTag rootTag = new CompoundTag();
                    rootTag.put("Data", data);
                    NbtIo.writeCompressed(rootTag, access.getLevelDirectory().oldDataFile());

                    Screen parent = mc.gui.screen();
                    RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
                    mc.gui.setScreen(new RecoverWorldDataScreen(mc, ignored -> mc.gui.setScreen(parent), access));
                } catch (Exception e) {
                    throw new RuntimeException("Failed to create RecoverWorldDataScreen fixture", e);
                }
            });
            context.waitForScreen(RodelRecoverWorldDataScreen.class);
            context.waitTicks(12);
            context.runOnClient(mc -> {
                RodelRecoverWorldDataScreen rs = (RodelRecoverWorldDataScreen) mc.gui.screen();
                if (rs.state() == null || rs.state().files().size() != 2 || !rs.state().canRestore()) {
                    throw new AssertionError("Expected RecoverWorldDataScreen with corrupted level.dat + healthy level.dat_old (canRestore=true)");
                }
            });
            LOGGER.info("Captured: {}", context.takeScreenshot("b4_06_recover_world_dark"));
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(10);
            LOGGER.info("Captured: {}", context.takeScreenshot("b4_06_recover_world_light"));
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
            context.waitTicks(4);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(RodelTitleScreen.class);
            context.waitTicks(6);
        } finally {
            context.runOnClient(mc -> {
                if (recoverAccessHolder[0] != null) {
                    recoverAccessHolder[0].safeClose();
                }
            });
        }

        // 7. UnsupportedGraphicsWarningScreen -> RodelUnsupportedGraphicsScreen (canonical options.graphics.warning.* keys)
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            List<Component> warningParts = List.of(
                Component.translatable(
                    "options.graphics.warning.message",
                    Component.translatable("options.graphics.fabulous"),
                    Component.translatable("options.graphics.fabulous")
                ),
                Component.translatable("options.graphics.warning.renderer", "Vulkan 1.4 / RenderPearl"),
                Component.translatable("options.graphics.warning.vendor", "NVIDIA Corporation"),
                Component.translatable("options.graphics.warning.version", "4.6.0 NVIDIA 572.00")
            );
            ImmutableList<UnsupportedGraphicsWarningScreen.ButtonOption> opts = ImmutableList.of(
                new UnsupportedGraphicsWarningScreen.ButtonOption(
                    Component.translatable("options.graphics.warning.cancel"),
                    b -> mc.gui.setScreen(parent)
                ),
                new UnsupportedGraphicsWarningScreen.ButtonOption(
                    Component.translatable("options.graphics.warning.accept"),
                    b -> mc.gui.setScreen(parent)
                )
            );
            mc.gui.setScreen(new UnsupportedGraphicsWarningScreen(
                Component.translatable("options.graphics.warning.title"),
                warningParts,
                opts
            ));
        });
        context.waitForScreen(RodelUnsupportedGraphicsScreen.class);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_07_graphics_warning_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_07_graphics_warning_light"));
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 8. AccessibilityOnboardingScreen -> RodelAccessibilityOnboardingScreen (3D TitlePosterNode + Narrator ComboBox + 3 shortcuts)
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new AccessibilityOnboardingScreen(mc.options, () -> mc.gui.setScreen(parent)));
        });
        context.waitForScreen(RodelAccessibilityOnboardingScreen.class);
        context.waitTicks(16);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_08_onboarding_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_08_onboarding_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 9a. WinScreen (End Poem cosmic portal mode) -> RodelWinScreen extends WinScreen
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new WinScreen(true, () -> mc.gui.setScreen(parent)));
        });
        context.waitForScreen(RodelWinScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            Screen s = mc.gui.screen();
            if (!(s instanceof WinScreen) || s.isPauseScreen()) {
                throw new AssertionError("End Poem RodelWinScreen must extend WinScreen and return isPauseScreen() == false");
            }
            RodelWinScreen ws = (RodelWinScreen) s;
            if (ws.state() != null) {
                ws.state().setScrollPixels(0f);
            }
        });
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_09_win_end_poem_dark"));
        context.runOnClient(mc -> {
            RodelWinScreen ws = (RodelWinScreen) mc.gui.screen();
            if (ws.state() == null) {
                throw new AssertionError("End Poem RodelWinScreen state must be initialized");
            }
            Float chorusY = ws.state().firstYOffsetOf(WinCreditsState.LineKind.POEM_CHORUS_A);
            Float finaleY = ws.state().firstYOffsetOf(WinCreditsState.LineKind.POEM_FINALE);
            if (chorusY == null || finaleY == null) {
                throw new AssertionError("End Poem layout must classify both cosmic chorus and finale (chorusY="
                    + chorusY + ", finaleY=" + finaleY + ")");
            }
            ws.state().setScrollPixels(Math.max(0f, finaleY - 285f));
        });
        context.waitTicks(6);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_09b_win_end_poem_chorus_dark"));
        // Mid-transition awakening morph (Overworld bricks actively assembling in golden dawn!)
        context.runOnClient(mc -> {
            RodelWinScreen ws = (RodelWinScreen) mc.gui.screen();
            float t0 = ws.state().creditsTransitionStartY();
            float t1 = ws.state().creditsTransitionEndY();
            if (t1 <= t0 + 100f) {
                throw new AssertionError("Expected valid End -> Credits transition window, got [" + t0 + ", " + t1 + "]");
            }
            if (!ws.state().paused().get()) {
                ws.state().togglePaused();
            }
            ws.state().setScrollPixels(t0 + (t1 - t0) * 0.72f);
        });
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_09c_win_end_poem_transition_dark"));
        // Awakened Overworld Credits phase (t = 1.0)
        context.runOnClient(mc -> {
            RodelWinScreen ws = (RodelWinScreen) mc.gui.screen();
            ws.state().setScrollPixels(ws.state().creditsTransitionEndY() + 36f);
        });
        context.waitTicks(14);
        context.runOnClient(mc -> {
            RodelWinScreen ws = (RodelWinScreen) mc.gui.screen();
            if (ws.state().creditsTransitionProgress() < 0.90f) {
                throw new AssertionError("Expected awakened Overworld transition >= 0.90, got "
                    + ws.state().creditsTransitionProgress());
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_09d_win_end_poem_credits_dark"));
        // Verify interruptible reverse scrubbing back to End Poem
        context.runOnClient(mc -> {
            RodelWinScreen ws = (RodelWinScreen) mc.gui.screen();
            ws.state().setScrollPixels(0f);
        });
        context.waitTicks(14);
        context.runOnClient(mc -> {
            RodelWinScreen ws = (RodelWinScreen) mc.gui.screen();
            if (ws.state().creditsTransitionProgress() > 0.08f) {
                throw new AssertionError("Expected reverse scrub back to End Poem <= 0.08, got "
                    + ws.state().creditsTransitionProgress());
            }
        });
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);

        // 9b. WinScreen (Menu Credits roll, Dark & Light) -> RodelWinScreen
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new WinScreen(false, () -> mc.gui.setScreen(parent)));
        });
        context.waitForScreen(RodelWinScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            Screen s = mc.gui.screen();
            if (!(s instanceof WinScreen) || !s.isPauseScreen()) {
                throw new AssertionError("Menu Credits RodelWinScreen must extend WinScreen and return isPauseScreen() == true");
            }
            RodelWinScreen ws = (RodelWinScreen) s;
            if (ws.state() != null) {
                ws.state().setScrollPixels(110f);
            }
        });
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_10_win_credits_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_10_win_credits_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
    }

    private static void verifyBatch4InWorldScreens(ClientGameTestContext context, double scaleX, double scaleY) {
        context.getInput().setCursorPos(640, 20);
        // 10. Abuse Reporting Suite (shared populated ReportingContext + signed ChatLog)
        UUID targetUuid = UUID.fromString("3e5b9a24-7c1d-4d62-9f44-2c194f02b8e1");
        UUID allyUuid = UUID.fromString("92f04d18-2c7b-4a51-81a3-6d41c2e790ab");
        ReportingContext[] reportingHolder = new ReportingContext[1];
        context.runOnClient(mc -> {
            ChatLog log = new ChatLog(64);
            UUID sessionId = UUID.randomUUID();
            GameProfile targetProfile = new GameProfile(targetUuid, "NordicSteve");
            GameProfile allyProfile = new GameProfile(allyUuid, "BuilderAlex");
            byte[] sigBytes1 = new byte[256];
            Arrays.fill(sigBytes1, (byte) 0x3A);
            byte[] sigBytes2 = new byte[256];
            Arrays.fill(sigBytes2, (byte) 0x5C);
            byte[] sigBytes3 = new byte[256];
            Arrays.fill(sigBytes3, (byte) 0x7E);

            SignedMessageLink allyLink = SignedMessageLink.root(allyUuid, sessionId);
            SignedMessageLink targetLink = SignedMessageLink.root(targetUuid, sessionId);
            Instant now = Instant.now();
            MessageSignature sigAlly1 = new MessageSignature(sigBytes1);
            MessageSignature sigTarget1 = new MessageSignature(sigBytes2);
            MessageSignature sigTarget2 = new MessageSignature(sigBytes3);
            byte[] sigBytes4 = new byte[256];
            Arrays.fill(sigBytes4, (byte) 0x91);
            MessageSignature sigAlly2 = new MessageSignature(sigBytes4);

            log.push(LoggedChatMessage.player(
                allyProfile,
                new PlayerChatMessage(
                    allyLink,
                    sigAlly1,
                    new SignedMessageBody("请大家遵守服务器建筑规范，不要在主城广场破坏公共设施。", now.minusSeconds(90), 101L, LastSeenMessages.EMPTY),
                    null,
                    FilterMask.PASS_THROUGH
                ),
                ChatTrustLevel.SECURE
            ));
            log.push(LoggedChatMessage.player(
                targetProfile,
                new PlayerChatMessage(
                    targetLink,
                    sigTarget1,
                    new SignedMessageBody("我就喜欢把广场的灯全部拆掉，你们管不着！", now.minusSeconds(60), 102L, new LastSeenMessages(List.of(sigAlly1))),
                    null,
                    FilterMask.PASS_THROUGH
                ),
                ChatTrustLevel.SECURE
            ));
            targetLink = targetLink.advance();
            log.push(LoggedChatMessage.player(
                targetProfile,
                new PlayerChatMessage(
                    targetLink,
                    sigTarget2,
                    new SignedMessageBody("待会儿还要往出生点倒岩浆，谁来拦都没用。", now.minusSeconds(35), 103L, new LastSeenMessages(List.of(sigAlly1, sigTarget1))),
                    null,
                    FilterMask.PASS_THROUGH
                ),
                ChatTrustLevel.SECURE
            ));
            allyLink = allyLink.advance();
            log.push(LoggedChatMessage.player(
                allyProfile,
                new PlayerChatMessage(
                    allyLink,
                    sigAlly2,
                    new SignedMessageBody("已记录聊天记录并通知管理员处理。", now.minusSeconds(15), 104L, LastSeenMessages.EMPTY),
                    null,
                    FilterMask.PASS_THROUGH
                ),
                ChatTrustLevel.SECURE
            ));

            AbuseReportSender sender = AbuseReportSender.create(
                ReportEnvironment.thirdParty("mc.alpinevalley.example"),
                UserApiService.OFFLINE
            );
            reportingHolder[0] = new ReportingContext(
                sender,
                ReportEnvironment.thirdParty("mc.alpinevalley.example"),
                log
            );
        });

        // 10a. ReportPlayerScreen -> RodelReportPlayerScreen
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new ReportPlayerScreen(
                parent,
                reportingHolder[0],
                targetUuid,
                "NordicSteve",
                () -> DefaultPlayerSkin.get(targetUuid),
                true,
                false,
                true,
                true
            ));
        });
        context.waitForScreen(RodelReportPlayerScreen.class);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_11_report_player_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_11_report_player_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 10b. ChatReportScreen -> RodelAbuseReportScreen (+ inline Discard Draft ModalDialog!)
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new ChatReportScreen(parent, reportingHolder[0], targetUuid));
        });
        context.waitForScreen(RodelAbuseReportScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelAbuseReportScreen rs = (RodelAbuseReportScreen) mc.gui.screen();
            if (rs.state() == null || rs.state().kind() != AbuseReportComposerState.ReportKind.CHAT) {
                throw new AssertionError("Expected ChatReportScreen to map to AbuseReportComposerState.ReportKind.CHAT");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_12_chat_report_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_12_chat_report_light"));
        // Enter draft comment and request close to verify inline 3-action Discard Draft ModalDialog
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            RodelAbuseReportScreen rs = (RodelAbuseReportScreen) mc.gui.screen();
            rs.state().setCommentsFromUi("多次威胁破坏公共建筑并向出生点倾倒岩浆");
            rs.state().requestClose();
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_12b_report_discard_modal_dark"));
        context.runOnClient(mc -> {
            RodelAbuseReportScreen rs = (RodelAbuseReportScreen) mc.gui.screen();
            rs.state().invokeDiscardAndClose();
        });
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 10c. ChatSelectionScreen -> RodelChatSelectionScreen (populated signed transcript + selected message)
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            ChatReport.Builder builder = new ChatReport.Builder(
                targetUuid,
                reportingHolder[0].sender().reportLimits()
            );
            builder.toggleReported(1);
            mc.gui.setScreen(new ChatSelectionScreen(parent, reportingHolder[0], builder, ignored -> {}));
        });
        context.waitForScreen(RodelChatSelectionScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelChatSelectionScreen cs = (RodelChatSelectionScreen) mc.gui.screen();
            if (cs.state() == null || cs.state().entries().get().size() < 3) {
                throw new AssertionError("Expected ChatSelectionScreen to load at least 3 signed transcript entries, got "
                    + (cs.state() == null ? "null" : cs.state().entries().get().size()));
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_13_chat_selection_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_13_chat_selection_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 10d. SkinReportScreen -> RodelAbuseReportScreen (live 3D interactive skin pedestal!)
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new SkinReportScreen(
                parent,
                reportingHolder[0],
                targetUuid,
                () -> DefaultPlayerSkin.get(targetUuid)
            ));
        });
        context.waitForScreen(RodelAbuseReportScreen.class);
        context.waitTicks(14);
        context.runOnClient(mc -> {
            RodelAbuseReportScreen rs = (RodelAbuseReportScreen) mc.gui.screen();
            if (rs.state() == null
                || rs.state().kind() != AbuseReportComposerState.ReportKind.SKIN
                || rs.state().skinPreviewKey() == null) {
                throw new AssertionError("Expected SkinReportScreen with live 3D skin preview key");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_14_skin_report_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_14_skin_report_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 10e. NameReportScreen -> RodelAbuseReportScreen
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new NameReportScreen(parent, reportingHolder[0], targetUuid, "NordicSteve"));
        });
        context.waitForScreen(RodelAbuseReportScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelAbuseReportScreen rs = (RodelAbuseReportScreen) mc.gui.screen();
            if (rs.state() == null || rs.state().kind() != AbuseReportComposerState.ReportKind.NAME) {
                throw new AssertionError("Expected NameReportScreen to map to AbuseReportComposerState.ReportKind.NAME");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_15_name_report_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_15_name_report_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);

        // 10f. ReportReasonSelectionScreen -> RodelReportReasonScreen
        context.runOnClient(mc -> {
            Screen parent = mc.gui.screen();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(new ReportReasonSelectionScreen(
                parent,
                ReportReason.HATE_SPEECH,
                ReportType.CHAT,
                ignored -> {}
            ));
        });
        context.waitForScreen(RodelReportReasonScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelReportReasonScreen rrs = (RodelReportReasonScreen) mc.gui.screen();
            if (rrs.state() == null
                || rrs.state().reasons().size() < 5
                || !ReportReason.HATE_SPEECH.name().equals(rrs.state().selectedReasonId().get())) {
                throw new AssertionError("Expected ReportReasonSelectionScreen with initial HATE_SPEECH selected");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_16_report_reason_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("b4_16_report_reason_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);
    }

    private static void captureLoadingProgressSequence(
        ClientGameTestContext context,
        ThemeMode mode,
        String prefix
    ) {
        final float[] progressHolder = {0f};
        final LevelLoadTracker[] trackerHolder = {null};
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(mode);
            LevelLoadTracker tracker = new LevelLoadTracker();
            tracker.start(LevelLoadListener.Stage.START_SERVER, 1);
            tracker.update(LevelLoadListener.Stage.START_SERVER, 0, 1);
            final int radius = 8;
            tracker.setServerChunkStatusView(new ChunkLoadStatusView() {
                @Override
                public void moveTo(ResourceKey<Level> dimension, ChunkPos center) {}

                @Override
                public ChunkStatus get(int x, int z) {
                    double dx = x - radius;
                    double dz = z - radius;
                    double dist = Math.hypot(dx, dz) / radius;
                    double p = progressHolder[0];
                    double local = (p * 1.35) - dist * 0.55;
                    if (local >= 0.72) return ChunkStatus.FULL;
                    if (local >= 0.58) return ChunkStatus.SPAWN;
                    if (local >= 0.44) return ChunkStatus.LIGHT;
                    if (local >= 0.30) return ChunkStatus.FEATURES;
                    if (local >= 0.18) return ChunkStatus.TERRAIN;
                    if (local >= 0.08) return ChunkStatus.BIOMES;
                    if (local >= 0.01) return ChunkStatus.STRUCTURE_STARTS;
                    return null;
                }

                @Override
                public int radius() {
                    return radius;
                }
            });
            trackerHolder[0] = tracker;
            mc.gui.setScreen(new LevelLoadingScreen(tracker, LevelLoadingScreen.Reason.OTHER));
        });
        context.waitForScreen(RodelLevelLoadingScreen.class);
        context.waitTicks(6);

        final int steps = 40;
        for (int i = 0; i <= steps; i++) {
            final int step = i;
            final float frac = (float) i / (float) steps;
            context.runOnClient(mc -> {
                progressHolder[0] = frac;
                LevelLoadTracker t = trackerHolder[0];
                if (step == 0) {
                    t.update(LevelLoadListener.Stage.START_SERVER, 0, 1);
                } else if (step == 1) {
                    t.finish(LevelLoadListener.Stage.START_SERVER);
                    t.start(LevelLoadListener.Stage.PREPARE_GLOBAL_SPAWN, 1);
                } else if (step == 2) {
                    t.finish(LevelLoadListener.Stage.PREPARE_GLOBAL_SPAWN);
                    t.start(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS, 100);
                    t.update(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS, 0, 100);
                } else if (step < 30) {
                    int done = Math.min(100, Math.round(((step - 2) / 28.0f) * 100f));
                    t.update(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS, done, 100);
                } else if (step == 30) {
                    t.update(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS, 100, 100);
                    t.finish(LevelLoadListener.Stage.LOAD_INITIAL_CHUNKS);
                    t.start(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, 100);
                    t.update(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, 0, 100);
                } else if (step < steps) {
                    int done = Math.min(100, Math.round(((step - 30) / (float) (steps - 30)) * 100f));
                    t.update(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, done, 100);
                } else {
                    t.update(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS, 100, 100);
                    t.finish(LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS);
                }
            });
            context.waitTicks(3);
            String name = String.format(java.util.Locale.ROOT, "%s_%02d", prefix, i);
            context.takeScreenshot(name);
        }
        // Capture 8 hold frames at 100% showing finished sunlit diorama shimmer & turntable.
        for (int h = 1; h <= 8; h++) {
            context.waitTicks(2);
            String name = String.format(java.util.Locale.ROOT, "%s_%02d", prefix, steps + h);
            context.takeScreenshot(name);
        }
    }

    private static <T> String serializeRuleValue(GameRule<T> rule, GameRules serverRules) {
        T val = serverRules != null ? serverRules.get(rule) : rule.defaultValue();
        return rule.serialize(val);
    }

    private static void waitRodelScreenSettled(ClientGameTestContext context, Class<? extends RodelScreen> cls) {
        context.waitTicks(4);
        context.waitFor(mc -> cls.isInstance(mc.gui.screen()) && !((RodelScreen) mc.gui.screen()).uiRoot().isAnimating());
        context.waitTicks(5);
    }

    private static void waitUntilSettled(ClientGameTestContext context) {
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelTitleScreen s && !s.uiRoot().isAnimating());
        context.waitTicks(5);
    }

    private static void waitGallerySettled(ClientGameTestContext context) {
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelWidgetGalleryScreen s && !s.uiRoot().isAnimating());
        context.waitTicks(5);
    }

    private static void waitSettingsSettled(ClientGameTestContext context) {
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSettingsScreen s && !s.uiRoot().isAnimating());
        context.waitTicks(5);
    }

    private static RodelTitleScreen requireScreen(ClientGameTestContext context) {
        RodelTitleScreen screen = context.computeOnClient(mc ->
            mc.gui.screen() instanceof RodelTitleScreen s ? s : null
        );
        if (screen == null) {
            throw new AssertionError("Expected standalone RodelTitleScreen to be active");
        }
        return screen;
    }

    private static void collectVisibleSettingRows(UiNode<?> node, List<SettingRow> out) {
        if (node == null || !node.isVisible()) {
            return;
        }
        if (node instanceof SettingRow row) {
            out.add(row);
            return;
        }
        for (UiNode<?> child : node.children()) {
            collectVisibleSettingRows(child, out);
        }
    }

    private static SettingRow findFirstTruncatedDescriptionRow(UiNode<?> node) {
        if (node == null || !node.isVisible()) {
            return null;
        }
        if (node instanceof SettingRow row) {
            Label desc = row.descriptionLabel();
            if (desc.isVisible() && desc.isTruncated()) {
                return row;
            }
            return null;
        }
        for (UiNode<?> child : node.children()) {
            SettingRow found = findFirstTruncatedDescriptionRow(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static RodelSettingsScreen requireSettings(net.minecraft.client.Minecraft mc) {
        if (mc.gui.screen() instanceof RodelSettingsScreen s) {
            return s;
        }
        throw new AssertionError("Expected RodelSettingsScreen to be active");
    }

    private static RodelWidgetGalleryScreen requireGallery(net.minecraft.client.Minecraft mc) {
        if (mc.gui.screen() instanceof RodelWidgetGalleryScreen s) {
            return s;
        }
        throw new AssertionError("Expected RodelWidgetGalleryScreen to be active");
    }

    /**
     * Batch 1 Foundation Smoke Test verifying GUI-grade HUD authoring via {@link RodelHudHost}:
     * - Two-phase target reservation on Frame 0 and window/GUI-scale resize
     * - Real-time Tier 1 Dual-Kawase localized feathered blur (HUD_LOCAL_BLUR)
     * - Premultiplied offscreen foreground caching (SURFACE_SDF bevel + top-left glint, SHADOW_SDF,
     *   MiSans DynamicLabel, Fluent icons, nested scissor) with 0 Taffy layout recomputes across dynamic updates
     * - Atomic PublishedHudFrame anchor synchronization with native 3D ItemStack rendering
     * - Dark, Light (zero yellow grass stain), High-Contrast parity & 0 Vulkan validation leaks.
     */
    private static void verifyHudFoundationSmoke(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        RodelHudHost host = new RodelHudHost("foundation_smoke");
        java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(false);
        java.util.concurrent.atomic.AtomicReference<String> coordsText =
            new java.util.concurrent.atomic.AtomicReference<>("X 1783  Y 152  Z -624");
        java.util.concurrent.atomic.AtomicReference<String> clockText =
            new java.util.concurrent.atomic.AtomicReference<>("09:30");

        Box root = Ui.box().fillSize();

        // Top-left localized feathered blur telemetry preview
        LocalBlurPanel topLeft = Ui.localBlurPanel()
            .feather(20f)
            .blurStrength(1.0f)
            .absolute()
            .left(28f)
            .top(24f)
            .padding(12f, 8f, 14f, 8f)
            .gap(5f);
        DynamicLabel coordsLabel = Ui.dynamicLabel(coordsText::get)
            .sampleText("X -9999  Y 256  Z -9999")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(14f)
            .textShadow(true);
        DynamicLabel biomeLabel = Ui.dynamicLabel("积雪山坡")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .color(t -> t.muted())
            .textShadow(true);
        topLeft.add(
                Ui.row().alignItems(FlexAlign.CENTER).gap(8f)
                    .add(Ui.icon(IconId.COMPASS).iconSize(15f))
                    .add(coordsLabel)
            )
            .add(Ui.divider())
            .add(
                Ui.row().alignItems(FlexAlign.CENTER).gap(8f)
                    .add(Ui.icon(IconId.MOUNTAIN).iconSize(14f).color(t -> t.muted()))
                    .add(biomeLabel)
            );

        // Top-right localized feathered blur clock & weather preview
        LocalBlurPanel topRight = Ui.localBlurPanel()
            .feather(20f)
            .blurStrength(1.0f)
            .absolute()
            .right(28f)
            .top(24f)
            .padding(14f, 8f, 12f, 8f)
            .gap(4f)
            .alignItems(FlexAlign.END);
        DynamicLabel clockLabel = Ui.dynamicLabel(clockText::get)
            .sampleText("23:59")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(15f)
            .textShadow(true);
        topRight.add(
                Ui.row().alignItems(FlexAlign.CENTER).gap(8f)
                    .add(Ui.icon(IconId.THEME_LIGHT).iconSize(15f))
                    .add(clockLabel)
            )
            .add(
                Ui.dynamicLabel("晴天 · 第 1 天")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(12f)
                    .color(t -> t.muted())
                    .textShadow(true)
            );

        // Bottom-center GUI-grade hotbar micro-strip with menu-grade active bevel + glint + shadow + 3D item anchors
        LocalBlurPanel bottomStrip = Ui.localBlurPanel()
            .feather(22f)
            .blurStrength(1.0f)
            .row()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(4f)
            .padding(10f, 8f, 10f, 8f);

        bottomStrip
            .add(createFoundationSlot("foundation_sword", true))
            .add(createFoundationSlot("foundation_pick", false))
            .add(createFoundationSlot("foundation_torch", false));
        Box bottomWrap = Ui.box()
            .absolute()
            .left(0f)
            .right(0f)
            .bottom(86f)
            .alignItems(FlexAlign.CENTER)
            .add(bottomStrip);

        root.add(topLeft).add(topRight).add(bottomWrap);
        host.setRoot(root);

        ItemStack[] stacks = new ItemStack[3];
        java.util.concurrent.atomic.AtomicReference<PublishedHudFrame> frameRef =
            new java.util.concurrent.atomic.AtomicReference<>(PublishedHudFrame.EMPTY);

        // Layer 1 (Real-Time Localized Progressive Blur) runs BEFORE MISC_OVERLAYS so vanilla corner
        // vignette applies uniformly over both the 3D world and localized HUD blur pads (zero halo).
        Identifier smokeBackdropId = Identifier.fromNamespaceAndPath("rodel_ui_test", "hud_foundation_backdrop");
        HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, smokeBackdropId, graphics -> {
            if (!active.get()) {
                frameRef.set(PublishedHudFrame.EMPTY);
                return;
            }
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level == null || mc.gui.screen() != null) {
                frameRef.set(PublishedHudFrame.EMPTY);
                return;
            }
            frameRef.set(host.prepareAndEmitBackdropBlur(mc, graphics));
        });

        // Layer 2A (Cached Foreground) + Layer 3 (Native 3D Items) run at normal HUD strata.
        Identifier smokeFgId = Identifier.fromNamespaceAndPath("rodel_ui_test", "hud_foundation_foreground");
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, smokeFgId, graphics -> {
            if (!active.get()) {
                return;
            }
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level == null || mc.gui.screen() != null) {
                return;
            }
            if (stacks[0] == null) {
                stacks[0] = new ItemStack(Items.DIAMOND_SWORD);
                stacks[1] = new ItemStack(Items.DIAMOND_PICKAXE);
                stacks[2] = new ItemStack(Items.TORCH, 64);
            }
            PublishedHudFrame frame = frameRef.get();
            host.emitForeground(graphics, frame, 1f);
            graphics.nextStratum();
            drawAnchoredTestItem(graphics, frame.anchor("foundation_sword"), stacks[0]);
            drawAnchoredTestItem(graphics, frame.anchor("foundation_pick"), stacks[1]);
            drawAnchoredTestItem(graphics, frame.anchor("foundation_torch"), stacks[2]);
        });

        // Enter a real live 3D Minecraft world via TitleScreen -> SelectWorld -> CreateWorld!
        context.runOnClient(mc -> {
            RodelUiConfig.get().setIngameHudEnabled(false);
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            RodelUiConfig.get().setStylizedBackdrop(true);
            requireScreen(context).setThemeMode(ThemeMode.DARK, true);
            requireScreen(context).setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        double curScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double curScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds());
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            // Empty saves directory hides the header Create button in favor of the empty-state CTA.
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.runOnClient(mc -> active.set(true));
        context.waitTicks(12);

        // 1. Verify pipeline capability & Frame-0 / atomic PublishedHudFrame invariants.
        context.runOnClient(mc -> {
            if (!RodelPipelines.hudLocalBlurAvailable()) {
                throw new AssertionError("Expected RodelPipelines.hudLocalBlurAvailable() == true");
            }
            PublishedHudFrame frame = host.publishedFrame();
            if (!frame.hasForeground()) {
                throw new AssertionError("Expected PublishedHudFrame.hasForeground() == true");
            }
            if (frame.blurPads().size() != 3) {
                throw new AssertionError("Expected 3 localized blur pads, got " + frame.blurPads().size());
            }
            if (frame.anchor("foundation_sword") == null || frame.anchor("foundation_pick") == null) {
                throw new AssertionError("Expected atomic 3D item anchors in PublishedHudFrame");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_f1_" + backendTag + "_dark"));

        // 2. Verify zero Taffy layout recomputes across dynamic value updates + cache hits on static ticks.
        long layoutsBefore = context.computeOnClient(mc -> host.layoutCount());
        long hitsBefore = context.computeOnClient(mc -> host.cacheHitCount());
        for (int i = 0; i < 30; i++) {
            final int tick = i;
            context.runOnClient(mc -> {
                if (tick % 3 == 0) {
                    coordsText.set("X " + (1783 + tick) + "  Y 152  Z -624");
                    clockText.set(String.format(java.util.Locale.ROOT, "09:%02d", 30 + tick));
                    host.markVisualDirty();
                }
            });
            context.waitTicks(1);
        }
        context.runOnClient(mc -> {
            long layoutDelta = host.layoutCount() - layoutsBefore;
            long hitDelta = host.cacheHitCount() - hitsBefore;
            LOGGER.info(
                "Foundation dynamic metrics ({}): layoutDelta={}, rebuilds={}, cacheHitsDelta={}",
                backendTag, layoutDelta, host.rebuildCount(), hitDelta
            );
            if (layoutDelta != 0L) {
                throw new AssertionError("Expected 0 Taffy layout recomputes during dynamic updates, got " + layoutDelta);
            }
            if (hitDelta <= 0L) {
                throw new AssertionError("Expected positive foreground cache hits between 60Hz/dirty frames");
            }
        });

        // 3. Light theme visual verification (neutral-cool porcelain blur over sunlit grass/sky).
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
            host.markImmediateDirty();
        });
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_f2_" + backendTag + "_light"));

        // 4. High-Contrast accessibility verification (blur disabled, solid crisp plate).
        context.runOnClient(mc -> {
            mc.options.highContrast().set(true);
            host.markImmediateDirty();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_f3_" + backendTag + "_hc"));

        // 5. Continuous window resize + GUI scale stress test (must never leave stale views or leaks).
        long genBeforeResize = context.computeOnClient(mc -> host.publishedFrame().generation());
        context.runOnClient(mc -> {
            mc.options.highContrast().set(false);
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.guiScale().set(3);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        // Non-divisible resolution (1366x768 @ guiScale=3) verifies exact 1:1 physical-pixel ortho projection.
        context.getInput().resizeWindow(1366, 768);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            PublishedHudFrame nonDiv = host.publishedFrame();
            if (!nonDiv.hasForeground()) {
                throw new AssertionError("Expected valid foreground after 1366x768 + guiScale=3 resize");
            }
            float expectedExactW = (float) nonDiv.physicalWidth() / (float) nonDiv.guiScale();
            if (Math.abs(nonDiv.exactGuiWidth() - expectedExactW) > 0.01f) {
                throw new AssertionError("Expected exact float ortho width " + expectedExactW + ", got " + nonDiv.exactGuiWidth());
            }
        });
        context.runOnClient(mc -> mc.options.guiScale().set(2));
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            PublishedHudFrame after = host.publishedFrame();
            if (!after.hasForeground() || after.generation() <= genBeforeResize) {
                throw new AssertionError("Expected fresh PublishedHudFrame generation after resize");
            }
        });

        // 6. Verify setRoot(null) immediately clears publishedFrame, then clean disconnect & deferred resource close.
        context.runOnClient(mc -> {
            host.setRoot(null);
            if (host.publishedFrame().hasForeground()) {
                throw new AssertionError("Expected setRoot(null) to clear publishedFrame immediately");
            }
            host.setRoot(root);
        });
        context.waitTicks(3);
        context.runOnClient(mc -> {
            active.set(false);
            host.close();
            RodelUiConfig.get().setIngameHudEnabled(true);
        });
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(12);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        double pauseScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double pauseScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Focused HUD Foundation Smoke Test ({}) PASSED!", backendTag);
    }

    /**
     * Full scenic dual-backend E2E verification for the redesigned In-Game Survival HUD:
     * - Scenic elevated morning overlook over open terrain (zero buried leaves / flat test walls)
     * - 3D micro-relief bold-ink-outlined voxel vitals & telemetry emblems baked once per theme
     * - Dark, Light, High-Contrast visual parity + zero LocalBlur in HC + 0 extra Taffy layouts
     * - Full stress state (Boss Bars, Scoreboard, Status Effects with warning, Absorption, Air,
     *   Rain 3D cloud emblem, Held Item tooltip, Action Bar, hotbar slot switch, durability & counts)
     * - F3 telemetry auto-hide, Pause Drawer handoff, and zero Vulkan shutdown leaks.
     */
    private static void verifyIngameHudScenicE2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        // Enter a live 3D Survival world via Rodel TitleScreen -> World Hub -> Create World.
        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setHudTelemetryEnabled(true);
            cfg.setHudVitals3dEnabled(true);
            requireScreen(context).setThemeMode(ThemeMode.DARK, true);
            requireScreen(context).setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        double curScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double curScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds());
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        // Stage an elevated golden-morning scenic overlook + realistic Survival loadout on the integrated server.
        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "time set 2200");
                server.getCommands().performPrefixedCommand(src, "weather clear 12000");
                server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
                server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
                server.getCommands().performPrefixedCommand(src, "gamerule announceAdvancements false");
                var players = server.getPlayerList().getPlayers();
                if (players.isEmpty()) {
                    return;
                }
                net.minecraft.server.level.ServerPlayer sp = players.getFirst();
                net.minecraft.server.level.ServerLevel lvl = sp.level();
                int baseX = sp.getBlockX();
                int baseZ = sp.getBlockZ();
                int bestScore = Integer.MIN_VALUE;
                int bestY = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, baseX, baseZ);
                int bestX = baseX;
                int bestZ = baseZ;
                // Pick an open scenic hillside below the Y~190 cloud layer (preferring Y 76..118).
                for (int dx = -36; dx <= 36; dx += 6) {
                    for (int dz = -36; dz <= 36; dz += 6) {
                        int h = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, baseX + dx, baseZ + dz);
                        int score = -Math.abs(h - 94) * 3 + (h <= 122 ? 60 : -120);
                        if (score > bestScore) {
                            bestScore = score;
                            bestY = h;
                            bestX = baseX + dx;
                            bestZ = baseZ + dz;
                        }
                    }
                }
                // Find the most open downward horizon direction from the peak.
                float bestYaw = 0f;
                int lowestAhead = Integer.MAX_VALUE;
                int[][] dirs = {{0, 1, 0}, {-1, 0, 90}, {0, -1, 180}, {1, 0, -90}};
                for (int[] d : dirs) {
                    int sum = 0;
                    for (int step = 8; step <= 32; step += 8) {
                        sum += lvl.getHeight(
                            net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                            bestX + d[0] * step,
                            bestZ + d[1] * step
                        );
                    }
                    if (sum < lowestAhead) {
                        lowestAhead = sum;
                        bestYaw = d[2];
                    }
                }
                int deckY = bestY + 5;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        lvl.setBlockAndUpdate(
                            new net.minecraft.core.BlockPos(bestX + dx, deckY, bestZ + dz),
                            net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()
                        );
                        for (int dy = 1; dy <= 5; dy++) {
                            lvl.setBlockAndUpdate(
                                new net.minecraft.core.BlockPos(bestX + dx, deckY + dy, bestZ + dz),
                                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                            );
                        }
                    }
                }
                sp.teleportTo(lvl, bestX + 0.5, deckY + 1.0, bestZ + 0.5, java.util.Set.of(), bestYaw, 18.0f, true);

                // Equip survival armor (11 armor = 5 full + 1 half + 4 empty 3D armor plates)
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH, 32));

                // Populate 9 hotbar slots with glint, damaged durability bar, and stack counts.
                var inv = sp.getInventory();
                ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                sword.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
                pick.setDamageValue(520);
                inv.setItem(0, sword);
                inv.setItem(1, pick);
                inv.setItem(2, new ItemStack(Items.TORCH, 64));
                inv.setItem(3, new ItemStack(Items.GOLDEN_APPLE, 12));
                inv.setItem(4, new ItemStack(Items.BOW));
                inv.setItem(5, new ItemStack(Items.COOKED_BEEF, 28));
                inv.setItem(6, new ItemStack(Items.WATER_BUCKET));
                inv.setItem(7, new ItemStack(Items.OAK_PLANKS, 48));
                inv.setItem(8, new ItemStack(Items.COMPASS));
                inv.setSelectedSlot(0);

                // Set realistic survival vitals & experience (7.5 hearts, 8.5 food, Lv.27 @ 68%).
                sp.setHealth(15.0f);
                sp.getFoodData().setFoodLevel(17);
                sp.getFoodData().setSaturation(5.0f);
                sp.setExperienceLevels(27);
                sp.setExperiencePoints(0);
                sp.experienceProgress = 0.68f;
                sp.inventoryMenu.broadcastChanges();
            });
        });
        // Let terrain chunks around the elevated overlook finish meshing and rendering.
        context.waitTicks(35);
        context.runOnClient(mc -> {
            if (mc.player != null) {
                mc.player.experienceProgress = 0.68f;
                mc.player.experienceLevel = 27;
            }
            mc.gui.toastManager().clear();
            mc.gui.hud.getChat().clearMessages(true);
        });
        context.waitTicks(8);

        // 1. Capture Survival Dark + verify 3D Voxel Atlas bake, anchors, zero extra layouts, and cache hits.
        context.runOnClient(mc -> {
            RodelHudController ctrl = RodelHudController.get();
            PublishedHudFrame frame = ctrl.currentFrame();
            if (!frame.hasForeground()) {
                throw new AssertionError("Expected RodelHudController foreground to be published");
            }
            if (!HudVitalsAtlasRenderer.get().isAtlasBaked(ThemeMode.DARK)) {
                throw new AssertionError("Expected 3D micro-relief vitals atlas to be baked for DARK");
            }
            for (int i = 0; i < 9; i++) {
                Rect slot = frame.anchor(HudView.hotbarAnchorId(i));
                if (slot == null || slot.isEmpty()) {
                    throw new AssertionError("Missing hotbar anchor " + i);
                }
            }
            Rect offhand = frame.anchor(HudView.ANCHOR_OFFHAND);
            if (offhand == null || offhand.isEmpty()) {
                throw new AssertionError("Missing offhand anchor when shield is equipped");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_01_" + backendTag + "_survival_dark"));

        // Verify 0 extra Taffy layouts & positive foreground cache hits across steady gameplay ticks.
        long layoutsBefore = context.computeOnClient(mc -> RodelHudController.get().host().layoutCount());
        long hitsBefore = context.computeOnClient(mc -> RodelHudController.get().host().cacheHitCount());
        context.waitTicks(24);
        context.runOnClient(mc -> {
            RodelHudHost host = RodelHudController.get().host();
            long layoutDelta = host.layoutCount() - layoutsBefore;
            long hitDelta = host.cacheHitCount() - hitsBefore;
            LOGGER.info(
                "Live HUD steady-state metrics ({}): layoutDelta={}, rebuilds={}, cacheHitsDelta={}, atlasBakes={}",
                backendTag, layoutDelta, host.rebuildCount(), hitDelta, HudVitalsAtlasRenderer.get().bakeCount()
            );
            if (layoutDelta != 0L) {
                throw new AssertionError("Expected 0 extra Taffy layouts during steady gameplay, got " + layoutDelta);
            }
            if (hitDelta <= 0L) {
                throw new AssertionError("Expected positive foreground cache hits during steady gameplay");
            }
        });

        // 2. Capture Survival Light (neutral-cool porcelain blur + Light 3D atlas bake).
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
            RodelHudController.get().host().markImmediateDirty();
        });
        context.waitTicks(14);
        context.runOnClient(mc -> {
            if (!HudVitalsAtlasRenderer.get().isAtlasBaked(ThemeMode.LIGHT)) {
                throw new AssertionError("Expected 3D micro-relief vitals atlas to be baked for LIGHT");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_02_" + backendTag + "_survival_light"));

        // 3. Capture Survival High-Contrast (0 LocalBlur pads + solid HC borders + HC 3D atlas).
        context.runOnClient(mc -> {
            mc.options.highContrast().set(true);
            RodelHudController.get().host().markImmediateDirty();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            PublishedHudFrame hcFrame = RodelHudController.get().currentFrame();
            if (!hcFrame.blurPads().isEmpty()) {
                throw new AssertionError("Expected 0 LocalBlur pads in High Contrast, got " + hcFrame.blurPads().size());
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_03_" + backendTag + "_survival_hc"));

        // 4. Active Stress Test in Dark Mode: Boss Bars + Scoreboard + Status Effects (incl <10s warning)
        //    + Absorption gold hearts + Air bubbles + Rain 3D emblem + Action Bar + Held Item + Slot switch!
        context.runOnClient(mc -> {
            mc.options.highContrast().set(false);
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> {
                    var src = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(src, "weather rain 12000");
                    server.getCommands().performPrefixedCommand(src, "scoreboard objectives add alpine dummy \"Alpine SMP\"");
                    server.getCommands().performPrefixedCommand(src, "scoreboard objectives setdisplay sidebar alpine");
                    server.getCommands().performPrefixedCommand(src, "scoreboard players set Alex alpine 1420");
                    server.getCommands().performPrefixedCommand(src, "scoreboard players set Steve alpine 1185");
                    server.getCommands().performPrefixedCommand(src, "scoreboard players set Kai alpine 890");
                    server.getCommands().performPrefixedCommand(src, "scoreboard players set Noor alpine 640");

                    var players = server.getPlayerList().getPlayers();
                    if (!players.isEmpty()) {
                        var sp = players.getFirst();
                        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.ABSORPTION, 6000, 1, false, false, false
                        ));
                        sp.setAbsorptionAmount(6.0f);
                        sp.setAirSupply(210);
                        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.SPEED, 3200, 1
                        ));
                        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.REGENERATION, 170, 0
                        ));
                        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.WEAKNESS, 1500, 0
                        ));
                        net.minecraft.server.level.ServerBossEvent dragon = new net.minecraft.server.level.ServerBossEvent(
                            java.util.UUID.randomUUID(),
                            net.minecraft.network.chat.Component.literal("Ender Dragon"),
                            net.minecraft.world.BossEvent.BossBarColor.PURPLE,
                            net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10
                        );
                        dragon.setProgress(0.72f);
                        dragon.addPlayer(sp);
                        net.minecraft.server.level.ServerBossEvent wither = new net.minecraft.server.level.ServerBossEvent(
                            java.util.UUID.randomUUID(),
                            net.minecraft.network.chat.Component.literal("Wither"),
                            net.minecraft.world.BossEvent.BossBarColor.RED,
                            net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_6
                        );
                        wither.setProgress(0.44f);
                        wither.addPlayer(sp);
                    }
                });
            }
        });
        context.waitTicks(12);
        // Switch hotbar selection to slot 1 (damaged Diamond Pickaxe) via real key press + show action bar!
        context.getInput().pressKey(InputConstants.KEY_2);
        context.runOnClient(mc -> {
            if (mc.player != null) {
                mc.player.setAirSupply(210);
            }
            mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal("Respawn point set"), false);
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_04_" + backendTag + "_stress_dark"));

        // 4b. Select slot 5 (Cooked Beef) to showcase live held-food hunger + saturation restoration preview!
        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> {
                    var src = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(src, "weather thunder 12000");
                });
            }
        });
        context.getInput().pressKey(InputConstants.KEY_6);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            if (mc.level != null) {
                mc.level.setRainLevel(1.0f);
                mc.level.setThunderLevel(1.0f);
            }
            RodelHudController.get().host().markImmediateDirty();
        });
        context.waitTicks(2);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_04b_" + backendTag + "_food_preview"));

        // 4c. Capture Light Mode full peripheral stress state (Weather, Coords, Status Effects,
        //     Scoreboard, Action Bar, and Held Item all active over bright frosted glass).
        context.getInput().pressKey(InputConstants.KEY_2);
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
            mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal("Respawn point set"), false);
            RodelHudController.get().host().markImmediateDirty();
        });
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_04c_" + backendTag + "_stress_light"));

        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            RodelHudController.get().host().markImmediateDirty();
        });
        context.waitTicks(4);

        // 5. Pause Drawer clean handoff (ESC opens RodelPauseScreen and suppresses HUD blur/chrome cleanly).
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(14);
        context.runOnClient(mc -> {
            if (RodelHudController.get().currentFrame().hasForeground()) {
                throw new AssertionError("Expected HUD to suppress cleanly while RodelPauseScreen is open");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_05_" + backendTag + "_pause_handoff"));

        // Disconnect cleanly back to TitleScreen so GuiRenderer.close() proves 0 Vulkan leaks.
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        double pauseScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double pauseScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Scenic In-Game HUD E2E ({}) PASSED!", backendTag);
    }

    /**
     * Batch 1 Remaining HUD E2E:
     * Verifies Spectator HUD (live 9-slot SpectatorGui + icons + prompt), deferred Accessibility
     * Subtitles (directional chevrons + intensity fade + top-stratum ordering), post-screen
     * Autosave Indicator pill, and Demo Countdown pill across Dark, Light, and High Contrast on
     * both Vulkan 1.4 and OpenGL 3.3.
     */
    private static void verifyHudBatch1E2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        context.runOnClient(mc -> {
            mc.debugEntries.setOverlayVisible(false);
            mc.debugEntries.loadProfile(net.minecraft.client.gui.components.debug.DebugScreenProfile.DEFAULT);
            mc.debugEntries.save();
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setHudTelemetryEnabled(true);
            requireScreen(context).setThemeMode(ThemeMode.DARK, true);
            requireScreen(context).setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        double curScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double curScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds());
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "time set 2200");
                server.getCommands().performPrefixedCommand(src, "weather clear 12000");
                server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
                server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
                server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            });
        });
        context.waitFor(mc -> mc.gameMode != null && mc.gameMode.isSpectator(), 200);
        context.waitTicks(10);

        // Stage live Spectator menu + directional Subtitles + Saving Indicator + Demo Timer (Dark).
        context.runOnClient(mc -> {
            mc.gui.hud.getChat().clearMessages(true);
            mc.gui.hud.getSpectatorGui().onHotbarSelected(0);
            RodelHudBatch1Controller b1 = RodelHudBatch1Controller.get();
            b1.setTestSubtitlesOverride(new SubtitlesHudState(
                List.of(
                    new SubtitlesHudState.SubtitleEntry("Footsteps", 1.0f, SubtitlesHudState.Direction.LEFT),
                    new SubtitlesHudState.SubtitleEntry("Water splashes", 0.84f, SubtitlesHudState.Direction.CENTER),
                    new SubtitlesHudState.SubtitleEntry("Sheep baas", 0.62f, SubtitlesHudState.Direction.RIGHT)
                ),
                SubtitlesHudState.DEFAULT_BOTTOM_OFFSET
            ));
            b1.setTestSavingOverride(new SavingIndicatorView.State(true, 1.0f, "Saving level"));
            b1.setTestDemoOverride(new DemoTimerView.State(true, "Remaining time: 42:18", false));
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b1_01_" + backendTag + "_dark"));

        // Switch to Light theme + select slot 1 + expired Demo warning state.
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
            mc.gui.hud.getSpectatorGui().onHotbarSelected(1);
            RodelHudBatch1Controller b1 = RodelHudBatch1Controller.get();
            b1.setTestDemoOverride(new DemoTimerView.State(true, "Demo time expired!", true));
        });
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b1_02_" + backendTag + "_light"));

        // Switch to High-Contrast theme (await resource reload overlay per Pitfall #17).
        context.runOnClient(mc -> mc.options.highContrast().set(true));
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);
        context.runOnClient(mc -> mc.gui.hud.getSpectatorGui().onHotbarSelected(0));
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b1_03_" + backendTag + "_hc"));

        // Restore High-Contrast & verify clean exit (0 Vulkan leaks).
        context.runOnClient(mc -> {
            RodelHudBatch1Controller.get().clearTestOverrides();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(false);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(8);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(10);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        double pauseScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double pauseScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Batch 1 Remaining HUD E2E ({}) PASSED!", backendTag);
    }

    /**
     * Batch 2 Remaining HUD E2E:
     * Verifies the multi-column Player Tab List (header/footer, player heads, rich colored team
     * names, spectator dimming, integer &amp; heart objectives, 5-bar latency indicators) and all 6
     * built-in Toast families (Advancement, Recipe, System, Tutorial + progress rail, Friend + avatar,
     * Now Playing pill) across Dark, Light, and High Contrast on both Vulkan 1.4 and OpenGL 3.3.
     */
    private static void verifyHudBatch2E2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        context.runOnClient(mc -> {
            mc.debugEntries.setOverlayVisible(false);
            mc.debugEntries.loadProfile(net.minecraft.client.gui.components.debug.DebugScreenProfile.DEFAULT);
            mc.debugEntries.save();
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setHudTelemetryEnabled(true);
            requireScreen(context).setThemeMode(ThemeMode.DARK, true);
            requireScreen(context).setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        double curScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double curScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds());
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "time set 2200");
                server.getCommands().performPrefixedCommand(src, "weather clear 12000");
                server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
                server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
            });
        });
        context.waitTicks(10);

        // Stage Tab List (multi-column, header/footer, colored team tags, hearts + latency) & all 6 Toasts.
        context.runOnClient(mc -> {
            mc.gui.hud.getChat().clearMessages(true);
            net.minecraft.resources.Identifier playerSkin = mc.player.getSkin().body().texturePath();
            Map<String, RodelHudBatch2Controller.PlayerFaceBind> faces = new java.util.HashMap<>();
            List<TabListHudState.PlayerEntry> players = new java.util.ArrayList<>();
            String[] names = {
                "Alex", "Steve", "Ari", "Noor", "Sunny", "Kai", "Makena", "Efe", "Zuri", "BuilderOne",
                "RedstonePro", "Cartographer", "Alchemist", "Blacksmith", "Librarian", "Mason",
                "Navigator", "Surveyor", "Archivist", "WardenScout", "ObservingGuest", "SpectatorTwo"
            };
            int[] pings = {24, 42, 88, 130, 190, 260, 340, 480, 720, 1120, -1, 35, 64, 118, 210, 410, 58, 92, 145, 290, 62, 115};
            for (int i = 0; i < names.length; i++) {
                String aid = TabListHudView.faceAnchorId(i);
                boolean spec = i >= 20;
                faces.put(aid, new RodelHudBatch2Controller.PlayerFaceBind(playerSkin, true, false, spec));
                List<HudRichText.Run> runs = new java.util.ArrayList<>();
                if (i == 0) {
                    runs.add(new HudRichText.Run("[Admin] ", true, 0xFFAA00, true, false, false, false));
                } else if (i % 4 == 1) {
                    runs.add(new HudRichText.Run("[Builder] ", true, 0x55FFFF, false, false, false, false));
                } else if (i % 4 == 2) {
                    runs.add(new HudRichText.Run("[Tech] ", true, 0xFFFF55, false, false, false, false));
                }
                runs.add(HudRichText.Run.plain(names[i]));
                players.add(new TabListHudState.PlayerEntry(
                    aid,
                    new HudRichText.Line(runs),
                    true,
                    spec,
                    pings[i],
                    HudRichText.Line.plain(Integer.toString(20 - (i % 9))),
                    20 - (i % 9),
                    20 - (i % 9),
                    i == 1
                ));
            }
            TabListHudState tabState = new TabListHudState(
                true,
                List.of(new HudRichText.Line(List.of(
                    new HudRichText.Run("ALPINE FJORD SMP", true, 0xFFFF55, true, false, false, false),
                    HudRichText.Run.plain(" · Season IV")
                ))),
                List.of(HudRichText.Line.plain("22 Players Online · 20.0 TPS · RenderPearl " + backendTag.toUpperCase(java.util.Locale.ROOT))),
                players,
                true,
                true
            );

            Map<String, net.minecraft.world.item.ItemStack> toastItems = new java.util.HashMap<>();
            Map<String, net.minecraft.world.item.ItemStack> toastSubItems = new java.util.HashMap<>();
            String a0 = ToastHudView.itemAnchorId(0);
            String a1 = ToastHudView.itemAnchorId(1);
            String a2 = ToastHudView.itemAnchorId(2);
            String a3 = ToastHudView.itemAnchorId(3);
            String a4 = ToastHudView.itemAnchorId(4);
            toastItems.put(a0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
            toastItems.put(a1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CRAFTING_TABLE));
            toastSubItems.put(ToastHudView.subItemAnchorId(a1), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS));
            ToastHudState toastState = new ToastHudState(
                List.of(
                    new ToastHudState.ToastCard(a0, ToastHudState.ToastKind.ADVANCEMENT_CHALLENGE, 0, 1, 1.0f, "Challenge Complete!", List.of("Cover Me in Debris"), true, false, false, io.github.richasy.rodel.ui.core.scene.IconId.TROPHY, false, 0f),
                    new ToastHudState.ToastCard(a1, ToastHudState.ToastKind.RECIPE, 1, 1, 1.0f, "New Recipes Unlocked!", List.of("Check your recipe book"), true, true, false, io.github.richasy.rodel.ui.core.scene.IconId.BOOK_OPEN, false, 0f),
                    new ToastHudState.ToastCard(a2, ToastHudState.ToastKind.SYSTEM_WARNING, 2, 1, 1.0f, "Unsecured Server", List.of("Chat messages cannot be verified"), false, false, false, io.github.richasy.rodel.ui.core.scene.IconId.WARNING, false, 0f),
                    new ToastHudState.ToastCard(a3, ToastHudState.ToastKind.TUTORIAL, 3, 1, 1.0f, "Punch a Tree", List.of("Hold left click to gather wood"), false, false, false, io.github.richasy.rodel.ui.core.scene.IconId.MOUNTAIN, true, 0.68f),
                    new ToastHudState.ToastCard(a4, ToastHudState.ToastKind.FRIEND, 4, 1, 1.0f, "Friend Online", List.of("Alex joined your realm"), false, false, false, io.github.richasy.rodel.ui.core.scene.IconId.PEOPLE, false, 0f)
                ),
                new ToastHudState.NowPlayingCard(1.0f, "Now Playing: C418 - Aria Math", 78f, false)
            );

            RodelHudBatch2Controller.get().setTestTabOverride(tabState, faces);
            RodelHudBatch2Controller.get().setTestToastOverride(toastState, toastItems, toastSubItems, null);
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b2_01_" + backendTag + "_dark"));

        // Light Theme (verify WCAG contrast-adapted bright team/header colors on porcelain glass).
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b2_02_" + backendTag + "_light"));

        // High-Contrast Theme (await resource reload overlay per Pitfall #17).
        context.runOnClient(mc -> mc.options.highContrast().set(true));
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b2_03_" + backendTag + "_hc"));

        // Restore & exit cleanly.
        context.runOnClient(mc -> {
            RodelHudBatch2Controller.get().clearTestOverrides();
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(false);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(8);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(10);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        double pauseScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double pauseScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Batch 2 Remaining HUD E2E ({}) PASSED!", backendTag);
    }

    /**
     * Batch 3 Remaining HUD E2E:
     * Verifies unfocused HUD Chat feed, focused RodelChatScreen (message signature trust strips,
     * rich colored chat runs, Brigadier CommandSuggestions popup, Chinese IME preedit overlay, and
     * smooth scroll), and RodelInBedChatScreen (Leave Bed action bar) across Dark, Light, and High
     * Contrast on both Vulkan 1.4 and OpenGL 3.3.
     */
    private static void verifyHudBatch3E2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        context.runOnClient(mc -> {
            mc.debugEntries.setOverlayVisible(false);
            mc.debugEntries.loadProfile(net.minecraft.client.gui.components.debug.DebugScreenProfile.DEFAULT);
            mc.debugEntries.save();
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setHudTelemetryEnabled(true);
            requireScreen(context).setThemeMode(ThemeMode.DARK, true);
            requireScreen(context).setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        double curScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double curScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds());
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "time set 2200");
                server.getCommands().performPrefixedCommand(src, "weather clear 12000");
                server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
                server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
            });
        });
        context.waitTicks(10);

        // Populate realistic rich-text chat and console messages for visual verification.
        context.runOnClient(mc -> {
            var chat = mc.gui.hud.getChat();
            chat.clearMessages(true);
            chat.addClientSystemMessage(net.minecraft.network.chat.Component.literal("Welcome to ")
                .append(net.minecraft.network.chat.Component.literal("Alpine Fjord SMP")
                    .withStyle(net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.BOLD)));
            chat.addPlayerMessage(
                net.minecraft.network.chat.Component.literal("<Alex> ")
                    .withStyle(net.minecraft.ChatFormatting.AQUA)
                    .append(net.minecraft.network.chat.Component.literal("Anyone up for an Ancient City expedition?")
                        .withStyle(net.minecraft.ChatFormatting.WHITE)),
                null,
                net.minecraft.client.multiplayer.chat.GuiMessageTag.chatNotSecure()
            );
            chat.addPlayerMessage(
                net.minecraft.network.chat.Component.literal("<Steve> ")
                    .withStyle(net.minecraft.ChatFormatting.YELLOW)
                    .append(net.minecraft.network.chat.Component.literal("Bringing wool and night vision potions.")
                        .withStyle(net.minecraft.ChatFormatting.WHITE)),
                null,
                net.minecraft.client.multiplayer.chat.GuiMessageTag.chatModified("Original text")
            );
            chat.addClientSystemMessage(
                net.minecraft.network.chat.Component.literal("[Server] ")
                    .withStyle(net.minecraft.ChatFormatting.GRAY)
                    .append(net.minecraft.network.chat.Component.literal("Spawn protection radius set to 16 blocks.")
                        .withStyle(net.minecraft.ChatFormatting.WHITE))
            );
            chat.addClientSystemMessage(
                net.minecraft.network.chat.Component.literal("Coords shared · ")
                    .append(net.minecraft.network.chat.Component.literal("[Click to inspect]")
                        .withStyle(s -> s.withColor(net.minecraft.ChatFormatting.GREEN)
                            .withUnderlined(true)
                            .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(
                                net.minecraft.network.chat.Component.literal("Verified interactive MiSans chat tooltip")
                            ))))
            );
        });
        context.waitTicks(8);
        // 1. Unfocused HUD chat feed (Dark).
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b3_01_" + backendTag + "_unfocused_dark"));

        // 2. Open focused RodelChatScreen with command suggestions ("/gamem").
        context.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("/", false)));
        context.waitForScreen(RodelChatScreen.class);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelChatScreen cs && cs.commandSuggestions != null) {
                cs.commandSuggestions.showSuggestions(true);
            }
        });
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b3_02_" + backendTag + "_focused_suggestions_dark"));

        // 3. Light theme focused chat + Chinese IME preedit overlay check.
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT);
            if (mc.gui.screen() instanceof RodelChatScreen cs) {
                cs.chatView().input().text("准备出发 ");
                cs.preeditUpdated(net.minecraft.client.input.PreeditEvent.fromSdlTextEditing("tanxian", 7, 0));
            }
        });
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b3_03_" + backendTag + "_focused_ime_light"));

        // 4. RodelInBedChatScreen (Dark) showing centered Leave Bed action bar above input.
        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelChatScreen cs) {
                cs.chatView().input().text("");
            }
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.gui.setScreen(null);
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> {
                    var src = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(src, "time set 14000");
                    var players = server.getPlayerList().getPlayers();
                    if (!players.isEmpty()) {
                        var sp = players.getFirst();
                        var bedPos = sp.blockPosition();
                        var headState = net.minecraft.world.level.block.Blocks.BED.red().defaultBlockState()
                            .setValue(net.minecraft.world.level.block.AbstractBedBlock.FACING, net.minecraft.core.Direction.NORTH)
                            .setValue(net.minecraft.world.level.block.AbstractBedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD);
                        var footState = net.minecraft.world.level.block.Blocks.BED.red().defaultBlockState()
                            .setValue(net.minecraft.world.level.block.AbstractBedBlock.FACING, net.minecraft.core.Direction.NORTH)
                            .setValue(net.minecraft.world.level.block.AbstractBedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
                        sp.level().setBlock(bedPos.south(), footState, 2);
                        sp.level().setBlock(bedPos, headState, 2);
                        sp.startSleeping(bedPos);
                    }
                });
            }
        });
        context.waitFor(mc -> mc.gui.screen() instanceof RodelInBedChatScreen, 200);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b3_04_" + backendTag + "_inbed_dark"));
        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> {
                    var players = server.getPlayerList().getPlayers();
                    if (!players.isEmpty()) {
                        players.getFirst().stopSleeping();
                    }
                });
            }
        });
        context.waitTicks(6);

        // 5. High-Contrast focused chat (await resource reload overlay per Pitfall #17).
        context.runOnClient(mc -> {
            mc.options.highContrast().set(true);
            mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("/help ", false));
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b3_05_" + backendTag + "_hc"));

        // Restore & exit cleanly.
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(false);
            mc.gui.setScreen(null);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(8);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(10);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        double pauseScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double pauseScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Batch 3 Remaining HUD E2E ({}) PASSED!", backendTag);
    }

    /**
     * Batch 4 Remaining HUD E2E:
     * Verifies the redesigned F3 Debug Overlay (7 semantic telemetry cards, 3-up XYZ axis strip,
     * long target tag +N overflow badge, top-center hotkey chips, Full F3 collision avoidance with
     * Weather/Coords/BossBars/Scoreboard), real-time F3+2 FPS &amp; stacked TPS charts, F3+1 flat 2D
     * architectural Profiler Donut, F3+3 Network Bandwidth &amp; Ping charts, F3+4 live 16x16 Lightmap
     * GPU texture &amp; reticle, and compact ALWAYS_ON MiniHUD strip across Dark, Light, and High Contrast.
     */
    private static void verifyHudBatch4E2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setHudTelemetryEnabled(true);
            requireScreen(context).setThemeMode(ThemeMode.DARK, true);
            requireScreen(context).setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        double curScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double curScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds());
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        // Daylight scenic view + aim slightly down at terrain so TARGET block state & tags populate,
        // plus seed a Boss Bar + Scoreboard to verify Full F3 hides them and MiniHUD restores them.
        context.runOnClient(mc -> {
            if (mc.player != null) {
                mc.player.setXRot(32.0f);
            }
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "time set 2400");
                server.getCommands().performPrefixedCommand(src, "weather clear 12000");
                server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
                server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
                server.getCommands().performPrefixedCommand(src, "bossbar add rodel:f3_test \"Warden Telemetry Guard\"");
                server.getCommands().performPrefixedCommand(src, "bossbar set rodel:f3_test players @a");
                server.getCommands().performPrefixedCommand(src, "bossbar set rodel:f3_test value 68");
                server.getCommands().performPrefixedCommand(src, "scoreboard objectives add f3_board dummy \"Alpine Metrics\"");
                server.getCommands().performPrefixedCommand(src, "scoreboard objectives setdisplay sidebar f3_board");
                server.getCommands().performPrefixedCommand(src, "scoreboard players set Alex f3_board 1420");
                server.getCommands().performPrefixedCommand(src, "scoreboard players set Steve f3_board 980");
            });
        });
        context.waitTicks(12);

        // 1. Full F3 + F3+2 (FPS + stacked TPS) + F3+1 (Profiler Donut) in Dark mode.
        context.runOnClient(mc -> {
            mc.debugEntries.loadProfile(net.minecraft.client.gui.components.debug.DebugScreenProfile.DEFAULT);
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.BIOME,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.IN_OVERLAY
            );
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.LIGHT_LEVELS,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.IN_OVERLAY
            );
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.DAY_COUNT,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.IN_OVERLAY
            );
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.LOOKING_AT_BLOCK_STATE,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.IN_OVERLAY
            );
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.LOOKING_AT_BLOCK_TAGS,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.IN_OVERLAY
            );
            mc.debugEntries.setOverlayVisible(true);
            var dbg = mc.gui.hud.getDebugOverlay();
            dbg.reset();
            dbg.toggleFpsCharts();
            dbg.toggleProfilerChart();
            // Seed rich TPS stacked samples so the 4-layer stacked histogram is dense immediately.
            var tpsLog = dbg.getTickTimeLogger();
            for (int i = 0; i < 64; i++) {
                long tickNs = 9_000_000L + (i % 9) * 1_800_000L;
                long tasksNs = 3_200_000L + (i % 5) * 900_000L;
                long otherNs = 2_400_000L + (i % 4) * 600_000L;
                long idleNs = Math.max(2_000_000L, 50_000_000L - tickNs - tasksNs - otherNs);
                long fullNs = tickNs + tasksNs + otherNs + idleNs;
                tpsLog.logFullSample(new long[] { fullNs, tickNs, tasksNs, idleNs });
            }
        });
        context.waitFor(mc -> {
            var st = io.github.richasy.rodel.ui.mc.hud.RodelDebugHudController.get().view().state();
            return st.fullOverlay()
                && !st.leftCards().isEmpty()
                && !st.rightCards().isEmpty()
                && st.bottomLeftChart() != null
                && st.bottomRightChart() != null
                && st.profilerPie() != null;
        }, 120);
        context.waitTicks(12);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_01_" + backendTag + "_f3_fps_tps_pie_dark"));

        // 2. Full F3 + FPS/TPS + Profiler Donut in Light mode.
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_02_" + backendTag + "_f3_fps_tps_pie_light"));

        // 3. Full F3 + FPS/TPS + Profiler Donut in High-Contrast mode.
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(true);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_03_" + backendTag + "_f3_fps_tps_pie_hc"));

        // Leave High Contrast cleanly before Network + Lightmap captures.
        context.runOnClient(mc -> mc.options.highContrast().set(false));
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(8);

        // 4. Full F3 + F3+3 (Network Bandwidth + Ping) in Dark & Light modes.
        // Note: vanilla DebugScreenOverlay keeps F3+2, F3+3, and F3+4 mutually exclusive, so
        // toggle Profiler & FPS off cleanly before enabling Network charts.
        context.runOnClient(mc -> {
            var dbg = mc.gui.hud.getDebugOverlay();
            dbg.reset();
            if (dbg.showProfilerChart()) {
                dbg.toggleProfilerChart();
            }
            if (dbg.showFpsCharts()) {
                dbg.toggleFpsCharts();
            }
            if (dbg.showLightmapTexture()) {
                dbg.toggleLightmapTexture();
            }
            if (!dbg.showNetworkCharts()) {
                dbg.toggleNetworkCharts();
            }
            var bwLog = dbg.getBandwidthLogger();
            var pingLog = dbg.getPingLogger();
            for (int i = 0; i < 64; i++) {
                long bytesPerTick = 480L + (i % 13) * 1_650L + (i % 17 == 0 ? 18_000L : 0L);
                bwLog.logSample(bytesPerTick);
                long pingMs = 24L + (i % 8) * 11L + (i % 19 == 0 ? 185L : (i % 11 == 0 ? 75L : 0L));
                pingLog.logSample(pingMs);
            }
        });
        context.waitFor(mc -> {
            var st = io.github.richasy.rodel.ui.mc.hud.RodelDebugHudController.get().view().state();
            return st.bottomLeftChart() != null
                && "Bandwidth".equals(st.bottomLeftChart().title())
                && st.bottomRightChart() != null
                && "Ping".equals(st.bottomRightChart().title());
        }, 60);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_04_" + backendTag + "_f3_net_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_05_" + backendTag + "_f3_net_light"));

        // 5. Full F3 + F3+4 (live 16x16 Lightmap GPU texture & live B/S reticle) in Dark & Light modes.
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            var dbg = mc.gui.hud.getDebugOverlay();
            if (!dbg.showLightmapTexture()) {
                dbg.toggleLightmapTexture();
            }
        });
        context.waitFor(mc -> io.github.richasy.rodel.ui.mc.hud.RodelDebugHudController.get().view().state().lightmapCard() != null, 60);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_06_" + backendTag + "_f3_lightmap_dark"));

        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_07_" + backendTag + "_f3_lightmap_light"));

        // 6. ALWAYS_ON compact MiniHUD mode (Dark) — Full F3 closed so Weather/Coords, Boss Bar & Scoreboard restore!
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            var dbg = mc.gui.hud.getDebugOverlay();
            dbg.reset();
            if (dbg.showLightmapTexture()) {
                dbg.toggleLightmapTexture();
            }
            if (dbg.showNetworkCharts()) {
                dbg.toggleNetworkCharts();
            }
            if (dbg.showFpsCharts()) {
                dbg.toggleFpsCharts();
            }
            if (dbg.showProfilerChart()) {
                dbg.toggleProfilerChart();
            }
            mc.debugEntries.setOverlayVisible(false);
            mc.debugEntries.loadProfile(net.minecraft.client.gui.components.debug.DebugScreenProfile.DEFAULT);
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.FPS,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.ALWAYS_ON
            );
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.PLAYER_POSITION,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.ALWAYS_ON
            );
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.BIOME,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.ALWAYS_ON
            );
            mc.debugEntries.setStatus(
                net.minecraft.client.gui.components.debug.DebugScreenEntries.LIGHT_LEVELS,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.ALWAYS_ON
            );
        });
        context.waitFor(mc -> {
            var st = io.github.richasy.rodel.ui.mc.hud.RodelDebugHudController.get().view().state();
            return !st.fullOverlay() && !st.compactLines().isEmpty();
        }, 60);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("hud_b4_08_" + backendTag + "_minihud_always_on_dark"));

        // Restore default F3 profile, clear bossbar/scoreboard, and exit cleanly to TitleScreen.
        context.runOnClient(mc -> {
            mc.gui.hud.getDebugOverlay().reset();
            mc.debugEntries.setOverlayVisible(false);
            mc.debugEntries.loadProfile(net.minecraft.client.gui.components.debug.DebugScreenProfile.DEFAULT);
            mc.debugEntries.save();
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> {
                    var src = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(src, "bossbar remove rodel:f3_test");
                    server.getCommands().performPrefixedCommand(src, "scoreboard objectives remove f3_board");
                });
            }
        });
        context.waitTicks(6);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(10);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        double pauseScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double pauseScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * pauseScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("Batch 4 Remaining HUD E2E ({}) PASSED!", backendTag);
    }

    /**
     * Batch 1 In-Game Containers Prototype E2E:
     * Verifies RodelInventoryScreen (Survival Inventory + 3D player alcove + docked Status Effects +
     * smoked-glass Tooltips + shared Recipe Book drawer + CJK search capture) and RodelCraftingScreen
     * (3x3 crafting grid + lit flow arrow + 52x52 illuminated Output Pedestal + real Shift+Click crafting)
     * across Dark, Light, and High Contrast modes on both Vulkan 1.4 and OpenGL 3.3.
     */
    private static void verifyIngameContainersPrototypeE2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        // Enter a live 3D Survival world via Rodel TitleScreen -> World Hub -> Create World.
        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            RodelOverhaulConfig.get().setContainerScreensEnabled(true);
            mc.options.highContrast().set(false);
            requireScreen(context).setThemeMode(ThemeMode.DARK, true);
            requireScreen(context).setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        double curScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double curScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds());
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(10);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        // Stage a scenic morning overlook, rich survival gear, unlocked recipes, active status effects,
        // and a nearby Crafting Table block on the integrated server.
        final net.minecraft.core.BlockPos[] craftingTablePosHolder = new net.minecraft.core.BlockPos[1];
        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "time set 2200");
                server.getCommands().performPrefixedCommand(src, "weather clear 12000");
                server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
                server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
                server.getCommands().performPrefixedCommand(src, "gamerule announceAdvancements false");
                var players = server.getPlayerList().getPlayers();
                if (players.isEmpty()) {
                    return;
                }
                net.minecraft.server.level.ServerPlayer sp = players.getFirst();
                net.minecraft.server.level.ServerLevel lvl = sp.level();
                int baseX = sp.getBlockX();
                int baseZ = sp.getBlockZ();
                int deckY = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, baseX, baseZ) + 4;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        lvl.setBlockAndUpdate(
                            new net.minecraft.core.BlockPos(baseX + dx, deckY, baseZ + dz),
                            Blocks.STONE_BRICKS.defaultBlockState()
                        );
                        for (int dy = 1; dy <= 5; dy++) {
                            lvl.setBlockAndUpdate(
                                new net.minecraft.core.BlockPos(baseX + dx, deckY + dy, baseZ + dz),
                                Blocks.AIR.defaultBlockState()
                            );
                        }
                    }
                }
                net.minecraft.core.BlockPos tablePos = new net.minecraft.core.BlockPos(baseX + 1, deckY + 1, baseZ + 1);
                lvl.setBlockAndUpdate(tablePos, Blocks.CRAFTING_TABLE.defaultBlockState());
                craftingTablePosHolder[0] = tablePos;
                sp.teleportTo(lvl, baseX + 0.5, deckY + 1.0, baseZ + 0.5, java.util.Set.of(), 0f, 16.0f, true);

                // Unlock all vanilla recipes so the Recipe Book drawer has a full craftable & total catalog.
                server.getCommands().performPrefixedCommand(src, "recipe give @a *");

                var inv = sp.getInventory();
                inv.clearContent();

                // Equip full armor + offhand shield for the 3D recessed studio entity alcove.
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                ItemStack shield = new ItemStack(Items.SHIELD);
                shield.setDamageValue(85);
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, shield);

                // Populate hotbar (0..8) and main inventory (9..35) with varied stack counts, durability, and rarities.
                ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                sword.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                sword.setDamageValue(220);
                ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
                pick.setDamageValue(540);
                inv.setItem(0, sword);
                inv.setItem(1, pick);
                inv.setItem(2, new ItemStack(Items.TORCH, 64));
                inv.setItem(3, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
                inv.setItem(4, new ItemStack(Items.BOW));
                inv.setItem(5, new ItemStack(Items.COOKED_BEEF, 28));
                inv.setItem(6, new ItemStack(Items.WATER_BUCKET));
                inv.setItem(7, new ItemStack(Items.OAK_PLANKS, 48));
                inv.setItem(8, new ItemStack(Items.COMPASS));

                // Main bag items (indices 9..35) including Diamonds & Sticks for 3x3 crafting.
                inv.setItem(9, new ItemStack(Items.DIAMOND, 12));
                inv.setItem(10, new ItemStack(Items.STICK, 16));
                inv.setItem(11, new ItemStack(Items.IRON_INGOT, 32));
                inv.setItem(12, new ItemStack(Items.GOLD_INGOT, 16));
                inv.setItem(13, new ItemStack(Items.REDSTONE, 64));
                inv.setItem(14, new ItemStack(Items.LAPIS_LAZULI, 24));
                inv.setItem(15, new ItemStack(Items.COAL, 40));
                inv.setItem(16, new ItemStack(Items.OAK_LOG, 24));
                inv.setItem(17, new ItemStack(Items.COBBLESTONE, 64));
                inv.setItem(18, new ItemStack(Items.NETHER_STAR, 1));
                inv.setItem(19, new ItemStack(Items.HEART_OF_THE_SEA, 1));
                inv.setItem(20, new ItemStack(Items.EMERALD, 18));
                inv.setItem(21, new ItemStack(Items.BREAD, 14));
                inv.setItem(22, new ItemStack(Items.SPYGLASS));
                inv.setItem(23, new ItemStack(Items.CLOCK));
                inv.setSelectedSlot(0);
                sp.giveExperienceLevels(27);

                // Add beneficial + harmful status effects to verify docked Status Effects card.
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SPEED, 6400, 1
                ));
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.REGENERATION, 3600, 0
                ));
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.NIGHT_VISION, 9200, 0
                ));
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.WEAKNESS, 1800, 0
                ));
                sp.inventoryMenu.broadcastChanges();
            });
        });
        context.waitTicks(32);
        context.runOnClient(mc -> {
            mc.gui.toastManager().clear();
            mc.gui.hud.getChat().clearMessages(true);
        });
        context.waitTicks(6);

        // =========================================================================
        // PART A: Survival Inventory (RodelInventoryScreen) via real E key press
        // =========================================================================
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitForScreen(RodelInventoryScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            if (RodelHudController.get().currentFrame().hasForeground()) {
                throw new AssertionError("Expected in-game HUD to suppress cleanly while RodelInventoryScreen is open");
            }
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            if (invScr.catalogProvider() == null
                || !io.github.richasy.rodel.ui.mc.container.VanillaRecipeBookCatalogProvider.PROVIDER_ID.equals(
                    invScr.catalogProvider().id()
                )
            ) {
                throw new AssertionError("Expected default ContainerCatalogRegistry provider 'vanilla_recipe_book'");
            }
            if (!invScr.activeLayout().hasStatusEffects()) {
                throw new AssertionError("Expected staged status effects to activate the docked Status Effects bay");
            }
        });

        double liveScaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double liveScaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());

        // Hover Enchanted Golden Apple (hotbar slot index 3 -> InventoryMenu slot 39) to showcase
        // smoked-glass tooltip + rarity color contrast + HUD-twin quickbar hover + Fluent Reveal.
        double[] invHoverPt = context.computeOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            Rect slotGui = invScr.spatialSlotRectGui(39);
            if (slotGui == null || slotGui.isEmpty()) {
                throw new AssertionError("Expected spatial rect for hotbar slot 39");
            }
            return new double[] {
                (slotGui.x() + slotGui.width() * 0.5) * liveScaleX,
                (slotGui.y() + slotGui.height() * 0.5) * liveScaleY
            };
        });
        context.getInput().setCursorPos(invHoverPt[0], invHoverPt[1]);
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_01_" + backendTag + "_inventory_dark"));

        // Light Mode Survival Inventory (porcelain slab + deep obsidian smoked-glass tooltip)
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_02_" + backendTag + "_inventory_light"));

        // High Contrast Mode Survival Inventory (0 blur, 0 Reveal, crisp 2px borders)
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(true);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_03_" + backendTag + "_inventory_hc"));

        context.runOnClient(mc -> mc.options.highContrast().set(false));
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);

        // Record Right Wing Backpack bounds before toggling Recipe Book to assert 0px layout jump!
        Rect bagCardBefore = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).activeLayout().backpackCardRect()
        );

        // Click the Rodel header Recipe Book toggle via real SDL mouse click.
        Rect invToggleRect = context.computeOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            return invScr.activeLayout().headerCatalogToggleRect();
        });
        context.getInput().setCursorPos(
            (invToggleRect.x() + invToggleRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
            (invToggleRect.y() + invToggleRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            if (!invScr.containerHost().view().state().catalog().visible()) {
                throw new AssertionError("Expected header toggle click to open Rodel Recipe Book Atelier");
            }
            Rect bagCardAfter = invScr.activeLayout().backpackCardRect();
            if (!bagCardBefore.equals(bagCardAfter)) {
                throw new AssertionError("Expected 0px Right Wing jump on Recipe Book swap: before="
                    + bagCardBefore + " after=" + bagCardAfter);
            }
        });

        // Move cursor to neutral studio title plate so Recipe Book Atelier renders cleanly in Dark mode.
        double[] invNeutralPt = context.computeOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            Rect hdr = invScr.activeLayout().headerRect();
            return new double[] {
                (hdr.x() + 24.0) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
                (hdr.y() + hdr.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
            };
        });
        context.getInput().setCursorPos(invNeutralPt[0], invNeutralPt[1]);
        context.waitTicks(6);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_04_" + backendTag + "_inventory_recipe_dark"));

        // Click Recipe Book native Rodel TextInput search box, assert isInputCaptured(), test CJK search filter!
        Rect searchRect = context.computeOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            return invScr.activeLayout().catalogSearchRect();
        });
        context.getInput().setCursorPos(
            (searchRect.x() + searchRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
            (searchRect.y() + searchRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            if (!invScr.isInputCaptured()) {
                throw new AssertionError("Expected clicking Recipe Book search box to capture text input");
            }
            invScr.charTyped(new CharacterEvent('木'));
        });
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            String query = invScr.containerHost().view().catalogSearchInput().text();
            if (!"木".equals(query)) {
                throw new AssertionError("Expected CJK Recipe Book search query '木', got: " + query);
            }
            if (invScr.containerHost().view().state().catalog().entries().isEmpty()) {
                throw new AssertionError("Expected CJK Recipe Book search '木' to return matching recipes");
            }
            invScr.clearFocus();
        });
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_05_" + backendTag + "_inventory_recipe_light"));

        // Verify clicking the TextInput clear button ('x') clears both the search field and MC Recipe Book filter.
        Rect clearSearchRect = context.computeOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            return invScr.containerHost().view().catalogSearchInput().transformedBounds();
        });
        context.getInput().setCursorPos(
            (clearSearchRect.right() - 14.0) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
            (clearSearchRect.y() + clearSearchRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            if (!invScr.containerHost().view().catalogSearchInput().text().isEmpty()) {
                throw new AssertionError("Expected clicking Recipe Book search clear button to clear query");
            }
        });

        // Close Recipe Book & return to Dark mode before closing Survival Inventory via ESC.
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);
        // First ESC blurs the focused (now empty) Recipe Book search box without closing the screen.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelInventoryScreen invScr) || invScr.isInputCaptured()) {
                throw new AssertionError("Expected first ESC on empty focused search box to blur input only");
            }
        });

        // Close Side Catalog and clear all status effects to verify the full-width Quick Workbench Studio
        // (0 status effects layout + architectural keycap chips) in both Dark and Light themes.
        context.getInput().setCursorPos(
            (invToggleRect.x() + invToggleRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
            (invToggleRect.y() + invToggleRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var players = server.getPlayerList().getPlayers();
                if (!players.isEmpty()) {
                    players.getFirst().removeAllEffects();
                }
            });
        });
        context.waitFor(mc ->
            mc.gui.screen() instanceof RodelInventoryScreen invScr
                && !invScr.containerHost().view().state().catalog().visible()
                && !invScr.activeLayout().hasStatusEffects(),
            120
        );
        context.getInput().setCursorPos(invNeutralPt[0], invNeutralPt[1]);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            RodelInventoryScreen invScr = (RodelInventoryScreen) mc.gui.screen();
            if (invScr.activeLayout().craftResultInfoRect().isEmpty()) {
                throw new AssertionError("Expected full-width Quick Workbench readout rect when 0 status effects are active");
            }
        });
        LOGGER.info("Captured: {}", context.takeScreenshot("container_01b_" + backendTag + "_inventory_no_effects_dark"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_02b_" + backendTag + "_inventory_no_effects_light"));
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
        context.waitTicks(6);

        // Second ESC closes RodelInventoryScreen cleanly.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitFor(mc -> mc.gui.screen() == null, 200);
        context.waitTicks(6);

        // =========================================================================
        // PART B: Crafting Table (RodelCraftingScreen) via real server openMenu
        // =========================================================================
        context.runOnClient(mc -> {
            net.minecraft.client.server.IntegratedServer server = mc.getSingleplayerServer();
            net.minecraft.core.BlockPos tablePos = craftingTablePosHolder[0];
            if (server == null || tablePos == null) {
                return;
            }
            server.execute(() -> {
                var players = server.getPlayerList().getPlayers();
                if (players.isEmpty()) {
                    return;
                }
                net.minecraft.server.level.ServerPlayer sp = players.getFirst();
                net.minecraft.server.level.ServerLevel lvl = sp.level();
                sp.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (syncId, playerInv, p) -> new net.minecraft.world.inventory.CraftingMenu(
                        syncId,
                        playerInv,
                        net.minecraft.world.inventory.ContainerLevelAccess.create(lvl, tablePos)
                    ),
                    Component.translatable("container.crafting")
                ));
            });
        });
        context.waitForScreen(RodelCraftingScreen.class);
        context.waitTicks(10);

        // Ensure Recipe Book starts closed for clean Crafting Table Dark/Light/HC captures.
        boolean craftRecipeInitiallyOpen = context.computeOnClient(mc ->
            ((RodelCraftingScreen) mc.gui.screen()).containerHost().view().state().catalog().visible()
        );
        context.runOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            if (craftScr.catalogProvider() == null
                || !io.github.richasy.rodel.ui.mc.container.VanillaRecipeBookCatalogProvider.PROVIDER_ID.equals(
                    craftScr.catalogProvider().id()
                )
            ) {
                throw new AssertionError("Expected RodelCraftingScreen to resolve default catalog provider");
            }
        });
        if (craftRecipeInitiallyOpen) {
            Rect craftToggle = context.computeOnClient(mc -> {
                RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
                return craftScr.activeLayout().headerCatalogToggleRect();
            });
            context.getInput().setCursorPos(
                (craftToggle.x() + craftToggle.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
                (craftToggle.y() + craftToggle.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
            );
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(8);
        }

        // Assemble a genuine 3x3 Diamond Pickaxe recipe via authentic ContainerInput netcode:
        // Diamonds (menu slot 10) -> crafting slots 1, 2, 3; Sticks (menu slot 11) -> crafting slots 5, 8.
        context.runOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            var menu = craftScr.getMenu();
            int cid = menu.containerId;
            var gm = mc.gameMode;
            var p = mc.player;
            if (gm == null || p == null) {
                return;
            }
            // Pick up Diamonds from slot 10 (main inv index 9), place 1 each in slots 1, 2, 3, return rest to slot 10.
            gm.handleContainerInput(cid, 10, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            gm.handleContainerInput(cid, 1, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            gm.handleContainerInput(cid, 2, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            gm.handleContainerInput(cid, 3, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            gm.handleContainerInput(cid, 10, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            // Pick up Sticks from slot 11 (main inv index 10), place 1 each in slots 5, 8, return rest to slot 11.
            gm.handleContainerInput(cid, 11, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            gm.handleContainerInput(cid, 5, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            gm.handleContainerInput(cid, 8, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            gm.handleContainerInput(cid, 11, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
        });
        context.waitFor(mc ->
            mc.gui.screen() instanceof RodelCraftingScreen cs
                && cs.getMenu().slots.get(0).getItem().is(Items.DIAMOND_PICKAXE),
            100
        );
        context.waitTicks(6);

        // Hover the 68x68 illuminated Output Pedestal (slot 0) to capture lit arrow + pedestal + readout + tooltip.
        double[] resultSlotPt = context.computeOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            Rect slot0Gui = craftScr.spatialSlotRectGui(0);
            if (slot0Gui == null || slot0Gui.isEmpty()) {
                throw new AssertionError("Expected spatial rect for Crafting Table output slot 0");
            }
            return new double[] {
                (slot0Gui.x() + slot0Gui.width() * 0.5) * liveScaleX,
                (slot0Gui.y() + slot0Gui.height() * 0.5) * liveScaleY
            };
        });
        context.getInput().setCursorPos(resultSlotPt[0], resultSlotPt[1]);
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_06_" + backendTag + "_crafting_dark"));

        // Move pointer to neutral header in Light mode so the entire warm oak workbench plate,
        // ruler ticks, 3x3 watermark, and live crafted item readout stay unobstructed.
        double[] craftNeutralBeforeOpen = context.computeOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            Rect hdr = craftScr.activeLayout().headerRect();
            return new double[] {
                (hdr.x() + 24.0) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
                (hdr.y() + hdr.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
            };
        });
        context.getInput().setCursorPos(craftNeutralBeforeOpen[0], craftNeutralBeforeOpen[1]);
        context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_07_" + backendTag + "_crafting_light"));

        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(ThemeMode.DARK);
            mc.options.highContrast().set(true);
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_08_" + backendTag + "_crafting_hc"));

        context.runOnClient(mc -> mc.options.highContrast().set(false));
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null, 600);
        context.waitTicks(10);

        // Open Recipe Book inside RodelCraftingScreen via real SDL click on the header toggle.
        Rect craftToggleRect = context.computeOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            return craftScr.activeLayout().headerCatalogToggleRect();
        });
        context.getInput().setCursorPos(
            (craftToggleRect.x() + craftToggleRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
            (craftToggleRect.y() + craftToggleRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            if (!craftScr.containerHost().view().state().catalog().visible()) {
                throw new AssertionError("Expected header toggle click to open Recipe Book on RodelCraftingScreen");
            }
        });

        // Capture unobscured Crafting Studio + Output Pedestal + live "可合成 / 钻石镐" readout
        // alongside the open Recipe Book Atelier before clicking slot 0 to craft.
        double[] neutralCraftPt = context.computeOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            Rect hdr = craftScr.activeLayout().headerRect();
            return new double[] {
                (hdr.x() + 24.0) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
                (hdr.y() + hdr.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
            };
        });
        context.getInput().setCursorPos(neutralCraftPt[0], neutralCraftPt[1]);
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("container_09_" + backendTag + "_crafting_recipe_dark"));

        // Re-center pointer on shifted 68x68 Output Pedestal (Right Wing shifted right when Left Wing opened!)
        double[] shiftedResultPt = context.computeOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            Rect slot0Gui = craftScr.spatialSlotRectGui(0);
            if (slot0Gui == null || slot0Gui.isEmpty()) {
                throw new AssertionError("Expected spatial rect for Crafting Table output slot 0");
            }
            return new double[] {
                (slot0Gui.x() + slot0Gui.width() * 0.5) * liveScaleX,
                (slot0Gui.y() + slot0Gui.height() * 0.5) * liveScaleY
            };
        });
        context.getInput().setCursorPos(shiftedResultPt[0], shiftedResultPt[1]);
        context.waitTicks(4);

        // Perform real SDL Left-Click on the 68x68 Output Pedestal to craft the Diamond Pickaxe onto
        // cursor, verify ingredients are consumed, then place it into an empty main inventory slot.
        int pickaxesBefore = context.computeOnClient(mc -> countItemInPlayerInventory(mc.player, Items.DIAMOND_PICKAXE));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc ->
            mc.gui.screen() instanceof RodelCraftingScreen cs
                && cs.getMenu().getCarried().is(Items.DIAMOND_PICKAXE),
            100
        );
        context.runOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            if (craftScr.getMenu().slots.get(1).hasItem() || craftScr.getMenu().slots.get(5).hasItem()) {
                throw new AssertionError("Expected crafting output pickup to consume 3x3 ingredients cleanly");
            }
        });
        // Drop the crafted Diamond Pickaxe from cursor into empty inventory slot 26 via real SDL Left-Click.
        double[] emptyBagSlotPt = context.computeOnClient(mc -> {
            RodelCraftingScreen craftScr = (RodelCraftingScreen) mc.gui.screen();
            Rect emptySlotGui = craftScr.spatialSlotRectGui(26);
            if (emptySlotGui == null || emptySlotGui.isEmpty()) {
                throw new AssertionError("Expected spatial rect for Crafting Table bag slot 26");
            }
            return new double[] {
                (emptySlotGui.x() + emptySlotGui.width() * 0.5) * liveScaleX,
                (emptySlotGui.y() + emptySlotGui.height() * 0.5) * liveScaleY
            };
        });
        context.getInput().setCursorPos(emptyBagSlotPt[0], emptyBagSlotPt[1]);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> countItemInPlayerInventory(mc.player, Items.DIAMOND_PICKAXE) == pickaxesBefore + 1, 100);
        context.waitTicks(4);

        // Close Crafting Table -> Pause -> Disconnect cleanly back to TitleScreen for 0-leak Vulkan verification.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitFor(mc -> mc.gui.screen() == null, 200);
        context.waitTicks(6);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(8);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * liveScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("In-Game Containers Batch 1 Prototype E2E ({}) PASSED!", backendTag);
    }

    private static int countItemInPlayerInventory(
        net.minecraft.client.player.@org.jspecify.annotations.Nullable LocalPlayer player,
        net.minecraft.world.item.Item item
    ) {
        if (player == null) {
            return 0;
        }
        int count = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static AnchorSlot createFoundationSlot(String anchorId, boolean selected) {
        AnchorSlot slot = new AnchorSlot(anchorId) {
            @Override
            protected void render(SceneCanvas canvas, UiContext ctx) {
                super.render(canvas, ctx);
                Rect b = bounds();
                if (b.isEmpty()) {
                    return;
                }
                UiTheme theme = ctx.theme();
                var hud = theme.hud();
                if (selected) {
                    if (!theme.isHighContrast()) {
                        canvas.emit(new DrawCommand.Shadow(
                            b,
                            theme.cornerRadius(),
                            6f,
                            0f,
                            0f,
                            2f,
                            theme.shadow(),
                            false,
                            false
                        ));
                    }
                    canvas.emit(new DrawCommand.Surface(
                        b,
                        theme.cornerRadius(),
                        hud.slotActiveFill(),
                        ColorUtil.withAlpha(hud.slotActiveFill(), 0.86f),
                        2f,
                        hud.slotActiveBorder(),
                        theme.isHighContrast() ? BevelStyle.FLAT : BevelStyle.ACCENT_RAISED,
                        hud.slotActiveHighlight(),
                        hud.slotActiveShadow(),
                        hud.slotActiveGlint()
                    ));
                } else {
                    canvas.emit(new DrawCommand.Surface(
                        b,
                        theme.cornerRadius(),
                        hud.slotFill(),
                        hud.slotFill(),
                        1f,
                        hud.slotBorder(),
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    ));
                }
            }
        };
        slot.width(44f).height(44f);
        return slot;
    }

    private static void drawAnchoredTestItem(
        net.minecraft.client.gui.GuiGraphicsExtractor graphics,
        Rect guiAnchor,
        ItemStack stack
    ) {
        if (guiAnchor == null || guiAnchor.isEmpty() || stack.isEmpty()) {
            return;
        }
        int ix = Math.round(guiAnchor.x() + (guiAnchor.width() - 16f) * 0.5f);
        int iy = Math.round(guiAnchor.y() + (guiAnchor.height() - 16f) * 0.5f);
        graphics.item(stack, ix, iy);
    }
}
