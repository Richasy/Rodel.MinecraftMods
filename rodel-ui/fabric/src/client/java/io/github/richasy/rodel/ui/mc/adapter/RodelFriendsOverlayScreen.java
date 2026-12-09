package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.authlib.services.FriendsService;
import com.mojang.authlib.services.response.PresenceResponse;
import com.mojang.authlib.services.response.PresenceStatus;
import com.mojang.authlib.services.response.PresenceStatusDto;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.FriendEntryModel;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.LoadState;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayState.RequestEntryModel;
import io.github.richasy.rodel.ui.screens.social.FriendsOverlayView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PrivacyConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Thin Minecraft 26.3 Fabric client adapter extending {@link FriendsOverlayScreen} so
 * {@code PresenceHandler} invokes {@link #applyPresenceUpdate()} natively and
 * {@code PlayerSocialManager} invokes {@link #refreshLists()} live on remote updates.
 */
public final class RodelFriendsOverlayScreen extends FriendsOverlayScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen parentScreen;
    private final Set<UUID> pendingRemovals = new HashSet<>();
    private final Set<UUID> busyRequests = new HashSet<>();

    private @Nullable FriendsOverlayState state;
    private boolean playedEntrance;
    private int copiedResetTicks;

    public RodelFriendsOverlayScreen(@Nullable Screen backgroundScreen) {
        super(net.minecraft.client.Minecraft.getInstance(), backgroundScreen);
        this.parentScreen = backgroundScreen;
    }

    public static RodelFriendsOverlayScreen fromVanilla(FriendsOverlayScreen vanilla) {
        return new RodelFriendsOverlayScreen(vanilla.backgroundScreen);
    }

    public @Nullable FriendsOverlayState state() {
        return state;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildInitialState();
        }
        refreshLists();
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = FriendsOverlayView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            FriendsOverlayView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parentScreen)
            );
        }
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    public void tick() {
        if (minecraft != null) {
            minecraft.getPlayerSocialManager().getPresenceHandler().tick();
        }
        if (copiedResetTicks > 0) {
            copiedResetTicks--;
            if (copiedResetTicks == 0 && state != null) {
                state.setCopiedFeedback(false);
            }
        }
    }

    @Override
    public void refreshLists() {
        if (state == null || minecraft == null) {
            return;
        }
        PlayerSocialManager social = minecraft.getPlayerSocialManager();
        RemoteFriendListUpdateHandler.State remoteState = social.getFriendListState();
        if (remoteState == RemoteFriendListUpdateHandler.State.LOADING) {
            state.updateSnapshot(LoadState.LOADING, null, List.of(), List.of(), List.of());
            return;
        }
        if (remoteState != RemoteFriendListUpdateHandler.State.SUCCESS) {
            state.updateSnapshot(LoadState.ERROR, resolveErrorText(remoteState), List.of(), List.of(), List.of());
            return;
        }

        Map<UUID, PresenceStatusDto> presenceMap = buildPresenceMap(social);
        List<FriendEntryModel> friendModels = new ArrayList<>();
        for (PlayerSocialManager.PlayerData p : social.getFriends()) {
            PresenceStatusDto dto = presenceMap.get(p.id());
            PresenceStatus status = dto != null && dto.status() != null ? dto.status() : PresenceStatus.OFFLINE;
            boolean online = status != PresenceStatus.OFFLINE;
            String label = presenceStatusLabel(status);
            int order = presenceSortOrder(status);
            friendModels.add(new FriendEntryModel(
                p.id().toString(),
                p.name(),
                online,
                label,
                order,
                pendingRemovals.contains(p.id())
            ));
        }
        friendModels.sort(
            Comparator.comparingInt(FriendEntryModel::sortOrder)
                .thenComparing(FriendEntryModel::name, String.CASE_INSENSITIVE_ORDER)
        );

        List<RequestEntryModel> incoming = new ArrayList<>();
        for (PlayerSocialManager.PlayerData p : social.getIncomingRequests()) {
            incoming.add(new RequestEntryModel(p.id().toString(), p.name(), busyRequests.contains(p.id())));
        }
        incoming.sort(Comparator.comparing(RequestEntryModel::name, String.CASE_INSENSITIVE_ORDER));

        List<RequestEntryModel> outgoing = new ArrayList<>();
        for (PlayerSocialManager.PlayerData p : social.getOutgoingRequests()) {
            outgoing.add(new RequestEntryModel(p.id().toString(), p.name(), busyRequests.contains(p.id())));
        }
        outgoing.sort(Comparator.comparing(RequestEntryModel::name, String.CASE_INSENSITIVE_ORDER));

        state.updateSnapshot(LoadState.READY, null, friendModels, incoming, outgoing);
    }

    @Override
    public void applyPresenceUpdate(PresenceResponse response) {
        refreshLists();
    }

    @Override
    public void onClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "friends-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                RodelBackdropScreen.requestLivingStylizedBackdrop(
                    host,
                    mouseX,
                    mouseY,
                    width,
                    height,
                    preferredThemeMode() == ThemeMode.LIGHT
                );
            } else {
                extractPanorama(graphics);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelFriendsOverlayScreen",
            (w, h) -> FriendsOverlayView.compose(state, w, h)
        );
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private FriendsOverlayState buildInitialState() {
        String selfName = minecraft != null && minecraft.getUser() != null
            ? minecraft.getUser().getName()
            : "";
        return new FriendsOverlayState(
            buildStrings(),
            selfName,
            LoadState.LOADING,
            null,
            List.of(),
            List.of(),
            List.of(),
            this::handleSendRequest,
            this::handleCopySelfName,
            this::handleRemoveFriend,
            this::handleAcceptRequest,
            this::handleDeclineRequest,
            this::handleRevokeRequest,
            this::handleManageAccount,
            this::onClose
        );
    }

    private void handleSendRequest(String rawName) {
        playClickSound();
        if (state == null || minecraft == null) {
            return;
        }
        String trimmed = rawName.strip();
        if (trimmed.isEmpty()) {
            state.setAddFriendFeedback(tr("gui.friends.empty_nickname"));
            return;
        }
        PlayerSocialManager social = minecraft.getPlayerSocialManager();
        String selfName = minecraft.getUser() != null ? minecraft.getUser().getName() : "";
        if (!selfName.isEmpty() && selfName.equalsIgnoreCase(trimmed)) {
            state.setAddFriendFeedback(tr("gui.friends.validation.cannot_add_self"));
            return;
        }
        if (containsName(social.getFriends(), trimmed)) {
            state.setAddFriendFeedback(Component.translatable("gui.friends.validation.already_friend", trimmed).getString());
            return;
        }
        if (containsName(social.getOutgoingRequests(), trimmed)) {
            state.setAddFriendFeedback(Component.translatable("gui.friends.validation.already_outgoing", trimmed).getString());
            return;
        }
        if (containsName(social.getIncomingRequests(), trimmed)) {
            state.setAddFriendFeedback(Component.translatable("gui.friends.validation.already_incoming", trimmed).getString());
            return;
        }
        state.setAddFriendBusy(true);
        social.sendFriendRequest(trimmed).whenCompleteAsync((code, err) -> {
            if (state == null) {
                return;
            }
            if (err == null && code == FriendsService.ResultCode.SUCCESS) {
                state.clearAddFriendInput();
            } else {
                state.setAddFriendBusy(false);
                state.setAddFriendFeedback(tr("gui.friends.toast.generic_error"));
            }
            refreshLists();
        }, minecraft);
    }

    private void handleCopySelfName() {
        playClickSound();
        if (minecraft == null || state == null || state.selfUsername().isBlank()) {
            return;
        }
        minecraft.keyboardHandler.setClipboard(state.selfUsername());
        state.setCopiedFeedback(true);
        copiedResetTicks = 40;
    }

    private void handleRemoveFriend(String idStr) {
        playClickSound();
        if (minecraft == null) {
            return;
        }
        UUID uuid = tryParseUuid(idStr);
        if (uuid == null) {
            return;
        }
        minecraft.gui.setScreen(new RodelConfirmScreen(
            confirmed -> {
                minecraft.gui.setScreen(this);
                if (!confirmed) {
                    return;
                }
                pendingRemovals.add(uuid);
                refreshLists();
                minecraft.getPlayerSocialManager().removeFriend(uuid).whenCompleteAsync((code, err) -> {
                    pendingRemovals.remove(uuid);
                    refreshLists();
                }, minecraft);
            },
            Component.translatable("gui.friends.confirm_title"),
            Component.translatable("gui.friends.confirm_unfriend"),
            CommonComponents.GUI_REMOVE,
            CommonComponents.GUI_CANCEL,
            true,
            true,
            true,
            null,
            null,
            IconId.WARNING
        ));
    }

    private void handleAcceptRequest(String idStr) {
        playClickSound();
        UUID uuid = tryParseUuid(idStr);
        if (minecraft == null || uuid == null) {
            return;
        }
        busyRequests.add(uuid);
        refreshLists();
        minecraft.getPlayerSocialManager().acceptIncomingFriendRequest(uuid).whenCompleteAsync((code, err) -> {
            busyRequests.remove(uuid);
            refreshLists();
        }, minecraft);
    }

    private void handleDeclineRequest(String idStr) {
        playClickSound();
        UUID uuid = tryParseUuid(idStr);
        if (minecraft == null || uuid == null) {
            return;
        }
        busyRequests.add(uuid);
        refreshLists();
        minecraft.getPlayerSocialManager().declineIncomingFriendRequest(uuid).whenCompleteAsync((code, err) -> {
            busyRequests.remove(uuid);
            refreshLists();
        }, minecraft);
    }

    private void handleRevokeRequest(String idStr) {
        playClickSound();
        UUID uuid = tryParseUuid(idStr);
        if (minecraft == null || uuid == null) {
            return;
        }
        busyRequests.add(uuid);
        refreshLists();
        minecraft.getPlayerSocialManager().revokeOutgoingFriendRequest(uuid).whenCompleteAsync((code, err) -> {
            busyRequests.remove(uuid);
            refreshLists();
        }, minecraft);
    }

    private void handleManageAccount() {
        playClickSound();
        PrivacyConfirmLinkScreen.confirmLinkNow(this, CommonLinks.PRIVACY_AND_ONLINE_SETTINGS);
    }

    private static Map<UUID, PresenceStatusDto> buildPresenceMap(PlayerSocialManager social) {
        Map<UUID, PresenceStatusDto> map = new HashMap<>();
        PresenceResponse response = social.getPresenceHandler().getLatestPresence();
        if (response != null && response.presence() != null) {
            for (PresenceStatusDto dto : response.presence()) {
                if (dto != null && dto.profileId() != null) {
                    map.put(dto.profileId(), dto);
                }
            }
        }
        return map;
    }

    private static boolean containsName(List<PlayerSocialManager.PlayerData> list, String target) {
        for (PlayerSocialManager.PlayerData entry : list) {
            if (entry.name().equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }

    private static String presenceStatusLabel(PresenceStatus status) {
        if (status == null || status == PresenceStatus.OFFLINE) {
            return tr("gui.friends.presence.status.offline");
        }
        String key = "gui.friends.presence.status." + status.name().toLowerCase(Locale.ROOT);
        return tr(key);
    }

    private static int presenceSortOrder(PresenceStatus status) {
        if (status == null) {
            return 5;
        }
        return switch (status) {
            case PLAYING_REALMS -> 0;
            case PLAYING_SERVER -> 1;
            case PLAYING_HOSTED_SERVER -> 2;
            case PLAYING_OFFLINE -> 3;
            case ONLINE -> 4;
            case OFFLINE -> 5;
        };
    }

    private static String resolveErrorText(RemoteFriendListUpdateHandler.State remoteState) {
        return switch (remoteState) {
            case UPGRADE_NEEDED -> tr("gui.friends.error.upgrade_needed");
            case CONNECTION_ISSUE -> tr("gui.friends.error.connection_issue");
            case TEMPORARY_UNAVAILABLE -> tr("gui.friends.error.temporary_unavailable");
            case USER_MAY_LACK_ACTIVE_PROFILE -> tr("gui.friends.error.user_may_lack_active_profile");
            case UNAUTHORIZED -> tr("gui.friends.error.unauthorized");
            default -> tr("gui.friends.error.generic");
        };
    }

    private static @Nullable UUID tryParseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static FriendsOverlayState.Strings buildStrings() {
        return new FriendsOverlayState.Strings(
            tr("rodel_ui.friends.eyebrow"),
            tr("gui.friends.open"),
            CommonComponents.GUI_BACK.getString(),
            tr("rodel_ui.friends.manage_account"),
            trOrFallback("gui.friends.tab_friends", tr("rodel_ui.friends.section.friends")),
            tr("rodel_ui.friends.tab.pending"),
            tr("rodel_ui.friends.count_badge"),
            tr("rodel_ui.friends.pending_badge"),
            tr("gui.friends.loading_friends"),
            tr("gui.friends.loading_requests"),
            tr("rodel_ui.friends.add.title"),
            tr("rodel_ui.friends.add.subtitle"),
            tr("gui.friends.enter_nickname"),
            tr("gui.friends.send_request"),
            tr("gui.friends.my_profile_name"),
            tr("gui.friends.copy_to_clipboard"),
            tr("rodel_ui.friends.add.copied"),
            tr("rodel_ui.friends.section.online"),
            tr("rodel_ui.friends.section.offline"),
            trOrFallback("gui.friends.pending.received", "Incoming Requests"),
            trOrFallback("gui.friends.pending.sent", "Sent Requests"),
            tr("rodel_ui.friends.action.accept"),
            tr("rodel_ui.friends.action.decline"),
            tr("rodel_ui.friends.action.cancel"),
            tr("gui.friends.unfriend"),
            tr("rodel_ui.friends.empty.title"),
            tr("rodel_ui.friends.empty.desc"),
            tr("rodel_ui.friends.pending.empty.title"),
            tr("rodel_ui.friends.pending.empty.desc")
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
