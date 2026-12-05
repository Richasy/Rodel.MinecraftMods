package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.authlib.services.FriendsService;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.settings.OnlineOptionsState;
import io.github.richasy.rodel.ui.screens.settings.OnlineOptionsView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.PresenceSharing;
import net.minecraft.client.gui.screens.PrivacyConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.friends.FriendsListConfirmScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link OnlineOptionsScreen}.
 */
public final class RodelOnlineOptionsScreen extends RodelBackdropScreen {
    private final @Nullable Screen lastScreen;
    private final Options options;
    private @Nullable OnlineOptionsState state;

    public RodelOnlineOptionsScreen(@Nullable Screen lastScreen, Options options) {
        super(Component.translatable("options.online.title"), lastScreen);
        this.lastScreen = lastScreen;
        this.options = options;
    }

    public static RodelOnlineOptionsScreen fromVanilla(OnlineOptionsScreen vanilla, Options options) {
        return new RodelOnlineOptionsScreen(vanilla.lastScreen, options);
    }

    public @Nullable OnlineOptionsState state() {
        return state;
    }

    @Override
    protected void init() {
        state = buildState();
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return OnlineOptionsView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        OnlineOptionsView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(lastScreen)
        );
    }

    @Override
    public void removed() {
        options.save();
        super.removed();
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(lastScreen, "online-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    private OnlineOptionsState buildState() {
        Minecraft mc = minecraft != null ? minecraft : Minecraft.getInstance();
        PlayerSocialManager social = mc.getPlayerSocialManager();
        boolean offlineRestricted = mc.isDemo() || mc.isOfflineDeveloperMode();

        List<OnlineOptionsState.PresenceOption> presenceOptions = new ArrayList<>();
        for (PresenceSharing ps : PresenceSharing.values()) {
            presenceOptions.add(new OnlineOptionsState.PresenceOption(
                ps.getSerializedName(),
                ps.getTranslation().getString(),
                ps.getTooltip().getString()
            ));
        }
        PresenceSharing currentPresence = options.sharePresence().get();
        String currentPresenceId = currentPresence != null ? currentPresence.getSerializedName() : PresenceSharing.NONE.getSerializedName();

        return new OnlineOptionsState(
            offlineRestricted,
            social.isFriendListEnabled(),
            social.isAllowFriendRequests(),
            Boolean.TRUE.equals(options.inGameNotification().get()),
            currentPresenceId,
            presenceOptions,
            Boolean.TRUE.equals(options.allowServerListing().get()),
            Boolean.TRUE.equals(options.realmsNotifications().get()),
            buildStrings(),
            this::handleFriendsListToggle,
            this::handleAllowFriendRequestsToggle,
            this::handleInGameNotificationsToggle,
            this::handlePresenceSharingChanged,
            this::openXboxPrivacy,
            this::handleAllowServerListingToggle,
            this::handleRealmsNotificationsToggle,
            this::onClose
        );
    }

    private void handleFriendsListToggle(boolean enabled) {
        playClickSound();
        if (minecraft == null) {
            return;
        }
        PlayerSocialManager social = minecraft.getPlayerSocialManager();
        if (enabled) {
            // Revert optimistic toggle until confirmation succeeds, matching vanilla OnlineOptionsScreen.
            if (state != null) {
                state.syncFriendsState(
                    social.isFriendListEnabled(),
                    social.isAllowFriendRequests(),
                    Boolean.TRUE.equals(options.inGameNotification().get())
                );
            }
            Component accountLink = Component.translatable("options.friendsList.confirm.message.link")
                .withStyle(style -> style
                    .withUnderlined(true)
                    .withColor(ChatFormatting.BLUE)
                    .withClickEvent(new ClickEvent.OpenUrl(CommonLinks.PRIVACY_AND_ONLINE_SETTINGS)));
            Component confirmMsg = Component.translatable("options.friendsList.confirm.message", accountLink);
            minecraft.gui.setScreen(new FriendsListConfirmScreen(
                confirmed -> {
                    minecraft.gui.setScreen(this);
                    if (confirmed && !minecraft.isOfflineDeveloperMode()) {
                        boolean prevList = social.isFriendListEnabled();
                        boolean prevReq = social.isAllowFriendRequests();
                        social.setFriendListEnabled(true);
                        social.setAllowFriendRequests(true);
                        syncFriendsToUi(social);
                        applyFriendSettingsRpc(social, true, true, prevList, prevReq);
                    } else {
                        syncFriendsToUi(social);
                    }
                },
                Component.translatable("options.friendsList.confirm.title"),
                confirmMsg,
                Component.translatable("options.friendsList.confirm.turnOn"),
                Component.translatable("options.friendsList.confirm.turnOff")
            ));
            return;
        }

        boolean prevList = social.isFriendListEnabled();
        boolean prevReq = social.isAllowFriendRequests();
        social.setFriendListEnabled(false);
        social.setAllowFriendRequests(false);
        options.inGameNotification().set(false);
        syncFriendsToUi(social);
        applyFriendSettingsRpc(social, false, false, prevList, prevReq);
    }

    private void handleAllowFriendRequestsToggle(boolean enabled) {
        playClickSound();
        if (minecraft == null) {
            return;
        }
        PlayerSocialManager social = minecraft.getPlayerSocialManager();
        boolean prevList = social.isFriendListEnabled();
        boolean prevReq = social.isAllowFriendRequests();
        social.setAllowFriendRequests(enabled);
        syncFriendsToUi(social);
        applyFriendSettingsRpc(social, prevList, enabled, prevList, prevReq);
    }

    private void applyFriendSettingsRpc(
        PlayerSocialManager social,
        boolean targetList,
        boolean targetRequests,
        boolean rollbackList,
        boolean rollbackRequests
    ) {
        if (minecraft == null) {
            return;
        }
        social.updateFriendSettings(targetList, targetRequests).whenCompleteAsync((result, throwable) -> {
            boolean ok = throwable == null && result == FriendsService.ResultCode.SUCCESS;
            if (!ok) {
                social.setFriendListEnabled(rollbackList);
                social.setAllowFriendRequests(rollbackRequests);
            } else {
                social.setFriendListEnabled(targetList);
                social.setAllowFriendRequests(targetRequests);
            }
            syncFriendsToUi(social);
        }, minecraft);
    }

    private void syncFriendsToUi(PlayerSocialManager social) {
        if (state != null) {
            state.syncFriendsState(
                social.isFriendListEnabled(),
                social.isAllowFriendRequests(),
                Boolean.TRUE.equals(options.inGameNotification().get())
            );
        }
    }

    private void handleInGameNotificationsToggle(boolean enabled) {
        playClickSound();
        options.inGameNotification().set(enabled);
    }

    private void handlePresenceSharingChanged(String serializedName) {
        playClickSound();
        for (PresenceSharing ps : PresenceSharing.values()) {
            if (ps.getSerializedName().equals(serializedName)) {
                options.sharePresence().set(ps);
                break;
            }
        }
    }

    private void openXboxPrivacy() {
        playClickSound();
        PrivacyConfirmLinkScreen.confirmLinkNow(this, CommonLinks.PRIVACY_AND_ONLINE_SETTINGS);
    }

    private void handleAllowServerListingToggle(boolean enabled) {
        playClickSound();
        options.allowServerListing().set(enabled);
    }

    private void handleRealmsNotificationsToggle(boolean enabled) {
        playClickSound();
        options.realmsNotifications().set(enabled);
    }

    private OnlineOptionsState.Strings buildStrings() {
        String sharePresenceCaption = options.sharePresence().caption != null
            ? options.sharePresence().caption.getString()
            : tr("options.presenceSharing");
        String allowServerListingCaption = options.allowServerListing().caption != null
            ? options.allowServerListing().caption.getString()
            : tr("options.allowServerListing");
        String allowServerListingDesc = trOrFallback(
            "options.allowServerListing.tooltip",
            tr("rodel_ui.online.section.servers.subtitle")
        );
        String realmsCaption = options.realmsNotifications().caption != null
            ? options.realmsNotifications().caption.getString()
            : tr("options.realmsNotifications");
        String realmsDesc = trOrFallback(
            "options.realmsNotifications.tooltip",
            tr("rodel_ui.online.section.realms.subtitle")
        );
        return new OnlineOptionsState.Strings(
            tr("rodel_ui.online.eyebrow"),
            tr("options.online.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_DONE.getString(),
            tr("rodel_ui.online.offline_note"),
            cleanCaption(tr("options.online.friends.header")),
            tr("rodel_ui.online.section.friends.subtitle"),
            cleanCaption(tr("options.friendsList")),
            cleanCaption(tr("options.allowFriendRequests")),
            tr("options.allowFriendRequests.tooltip"),
            cleanCaption(tr("options.inGameNotification")),
            tr("options.inGameNotification.tooltip"),
            cleanCaption(sharePresenceCaption),
            cleanCaption(tr("options.online.xboxSettings")),
            tr("rodel_ui.online.xbox.desc"),
            tr("rodel_ui.online.xbox.open"),
            cleanCaption(tr("options.online.servers.header")),
            tr("rodel_ui.online.section.servers.subtitle"),
            cleanCaption(allowServerListingCaption),
            allowServerListingDesc,
            cleanCaption(tr("options.online.realms.header")),
            tr("rodel_ui.online.section.realms.subtitle"),
            cleanCaption(realmsCaption),
            realmsDesc
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
