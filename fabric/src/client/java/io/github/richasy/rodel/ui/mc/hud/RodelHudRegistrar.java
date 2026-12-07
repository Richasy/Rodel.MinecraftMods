package io.github.richasy.rodel.ui.mc.hud;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Registers Rodel's redesigned Survival HUD cleanly through Fabric API's official
 * {@link HudElementRegistry} and {@link HudStatusBarHeightRegistry} with zero vanilla HUD
 * bytecode mixins.
 *
 * <p>When {@code ingameHudEnabled} is toggled off at runtime, every wrapped vanilla element
 * delegates transparently back to its original vanilla implementation without requiring a restart.
 */
public final class RodelHudRegistrar {
    public static final Identifier BACKDROP_BLUR_ID =
        Identifier.fromNamespaceAndPath("rodel_ui", "hud_backdrop_blur");
    public static final Identifier FOREGROUND_ID =
        Identifier.fromNamespaceAndPath("rodel_ui", "hud_foreground");
    private static final Identifier STATUS_HEIGHT_LEFT_ID =
        Identifier.fromNamespaceAndPath("rodel_ui", "hud_vitals_left");
    private static final Identifier STATUS_HEIGHT_RIGHT_ID =
        Identifier.fromNamespaceAndPath("rodel_ui", "hud_vitals_right");

    private static final List<Identifier> REPLACED_VANILLA_ELEMENTS = List.of(
        VanillaHudElements.CROSSHAIR,
        VanillaHudElements.HOTBAR,
        VanillaHudElements.ARMOR_BAR,
        VanillaHudElements.HEALTH_BAR,
        VanillaHudElements.FOOD_BAR,
        VanillaHudElements.AIR_BAR,
        VanillaHudElements.MOUNT_HEALTH,
        VanillaHudElements.INFO_BAR,
        VanillaHudElements.EXPERIENCE_LEVEL,
        VanillaHudElements.HELD_ITEM_TOOLTIP,
        VanillaHudElements.MOB_EFFECTS,
        VanillaHudElements.BOSS_BAR,
        VanillaHudElements.SCOREBOARD,
        VanillaHudElements.OVERLAY_MESSAGE,
        VanillaHudElements.TITLE_AND_SUBTITLE
    );

    private static volatile boolean registered;

    private RodelHudRegistrar() {}

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        RodelHudController controller = RodelHudController.get();

        HudElementRegistry.attachElementBefore(
            VanillaHudElements.MISC_OVERLAYS,
            BACKDROP_BLUR_ID,
            controller::renderBackdropBlur
        );

        HudElementRegistry.attachElementAfter(
            VanillaHudElements.BOSS_BAR,
            FOREGROUND_ID,
            controller::renderForegroundAndItems
        );

        // Lightweight status-bar height markers required by Fabric's HudStatusBarHeightRegistry.
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.ARMOR_BAR,
            STATUS_HEIGHT_LEFT_ID,
            (graphics, deltaTracker) -> {}
        );
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.AIR_BAR,
            STATUS_HEIGHT_RIGHT_ID,
            (graphics, deltaTracker) -> {}
        );

        for (Identifier vanillaId : REPLACED_VANILLA_ELEMENTS) {
            HudElementRegistry.replaceElement(vanillaId, original -> (graphics, deltaTracker) -> {
                if (!controller.shouldSuppressVanilla(vanillaId)) {
                    original.extractRenderState(graphics, deltaTracker);
                }
            });
        }

        RodelHudBatch1Controller batch1 = RodelHudBatch1Controller.get();
        HudElementRegistry.replaceElement(VanillaHudElements.SPECTATOR_MENU, original -> (graphics, deltaTracker) -> {
            if (!batch1.renderSpectatorMenu(graphics, deltaTracker)) {
                original.extractRenderState(graphics, deltaTracker);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.SPECTATOR_TOOLTIP, original -> (graphics, deltaTracker) -> {
            if (!batch1.renderSpectatorTooltip(graphics, deltaTracker)) {
                original.extractRenderState(graphics, deltaTracker);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.SUBTITLES, original -> (graphics, deltaTracker) -> {
            if (!batch1.renderSubtitles(graphics, deltaTracker)) {
                original.extractRenderState(graphics, deltaTracker);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.DEMO_TIMER, original -> (graphics, deltaTracker) -> {
            if (!batch1.renderDemoTimer(graphics, deltaTracker)) {
                original.extractRenderState(graphics, deltaTracker);
            }
        });

        RodelHudBatch2Controller batch2 = RodelHudBatch2Controller.get();
        HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, original -> (graphics, deltaTracker) -> {
            if (!batch2.renderTabList(graphics, deltaTracker)) {
                original.extractRenderState(graphics, deltaTracker);
            }
        });

        RodelChatHudController chatController = RodelChatHudController.get();
        HudElementRegistry.replaceElement(VanillaHudElements.CHAT, original -> (graphics, deltaTracker) -> {
            if (!chatController.renderUnfocusedChat(graphics, deltaTracker)) {
                original.extractRenderState(graphics, deltaTracker);
            }
        });

        HudStatusBarHeightRegistry.addLeft(STATUS_HEIGHT_LEFT_ID, controller::leftStatusBarHeightGuiPx);
        HudStatusBarHeightRegistry.addRight(STATUS_HEIGHT_RIGHT_ID, controller::rightStatusBarHeightGuiPx);
    }
}
