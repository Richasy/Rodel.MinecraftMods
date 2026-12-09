package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.client.HearthAndHarvestClient;
import io.github.richasy.hearthharvest.client.hud.FishingReelHudOverlay;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureRegistries;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalItem;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalItem;
import io.github.richasy.hearthharvest.content.fishing.FishingNetworking;
import io.github.richasy.hearthharvest.content.workstation.HearthMenus;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Isolated Rodel UI integration bridge for Hearth &amp; Harvest, loaded strictly when
 * {@code rodel_ui_runtime} is present at runtime.
 */
public final class RodelHearthBridge {
    private static final String REVEAL_RESERVATION_ID = "hearthharvest_fishing_reveal";
    private static boolean registered;

    private RodelHearthBridge() {}

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        HearthAndHarvestClient.registerMenuScreen(HearthMenus.COOKING_POT, RodelCookingPotScreen::new);
        HearthAndHarvestClient.registerMenuScreen(HearthMenus.KEG, RodelKegScreen::new);
        HearthAndHarvestClient.registerMenuScreen(HearthMenus.KETTLE, RodelKettleScreen::new);
        HearthAndHarvestClient.registerMenuScreen(HearthMenus.CRAB_TRAP, RodelCrabTrapScreen::new);
        HearthAndHarvestClient.registerMenuScreen(AquacultureRegistries.TACKLE_BOX_MENU, RodelTackleBoxScreen::new);
        HearthAndHarvestClient.registerMenuScreen(AquacultureRegistries.POND_CORE_MENU, RodelPondCoreScreen::new);
        HearthAndHarvestClient.registerMenuScreen(AquacultureRegistries.AQUACULTURE_CAGE_MENU, RodelAquacultureCageScreen::new);

        TasteJournalItem.setClientScreenOpener(player ->
            Minecraft.getInstance().gui.setScreen(new RodelTasteJournalScreen(player))
        );
        AnglerJournalItem.setClientScreenOpener(player ->
            Minecraft.getInstance().gui.setScreen(new RodelAnglerJournalScreen(player))
        );

        RodelUiExtensions.registerHudReservation(
            RodelUiExtensions.HudReservation.of(
                REVEAL_RESERVATION_ID,
                RodelUiExtensions.HudZone.TOP_CENTER_BANNER,
                mc -> FishingReelHudOverlay.isRevealBannerVisible(),
                46
            )
        );

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> RodelFishingHudOverlay.close());
    }

    public static void renderFishingHud(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        FishingNetworking.@Nullable ReelStatePayload activeReel,
        FishingNetworking.@Nullable RevealToastPayload activeToast,
        ItemStack toastIcon,
        int revealToastTicks,
        int revealDurationTicks,
        float partialTick
    ) {
        RodelFishingHudOverlay.render(
            graphics,
            mc,
            activeReel,
            activeToast,
            toastIcon,
            revealToastTicks,
            revealDurationTicks,
            partialTick
        );
    }

    public static void onDisconnect() {
        RodelFishingHudOverlay.onDisconnect();
    }
}
