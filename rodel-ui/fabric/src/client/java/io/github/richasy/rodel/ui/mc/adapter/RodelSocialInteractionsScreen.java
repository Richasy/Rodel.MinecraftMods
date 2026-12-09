package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.authlib.GameProfile;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsState.PlayerModel;
import io.github.richasy.rodel.ui.screens.social.SocialInteractionsView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.chat.ChatLog;
import net.minecraft.client.multiplayer.chat.LoggedChatEvent;
import net.minecraft.client.multiplayer.chat.LoggedChatMessage;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.CommonLinks;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Thin Minecraft 26.3 Fabric client adapter extending {@link SocialInteractionsScreen} so
 * {@code ClientPacketListener} invokes {@link #onAddPlayer(PlayerInfo)} and
 * {@link #onRemovePlayer(UUID)} live as players join or leave the session.
 */
public final class RodelSocialInteractionsScreen extends SocialInteractionsScreen implements FullscreenFrostedScreen {
    private record LivePlayerRecord(
        UUID id,
        String name,
        Supplier<PlayerSkin> skinGetter,
        boolean online,
        boolean chatReportable,
        boolean hasRecentMessages
    ) {}

    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen parentScreen;
    private final Map<UUID, LivePlayerRecord> liveIndex = new HashMap<>();

    private @Nullable SocialInteractionsState state;
    private boolean playedEntrance;

    public RodelSocialInteractionsScreen(@Nullable Screen lastScreen) {
        super(lastScreen);
        this.parentScreen = lastScreen;
    }

    public static RodelSocialInteractionsScreen fromVanilla(SocialInteractionsScreen vanilla) {
        return new RodelSocialInteractionsScreen(vanilla.backgroundScreen);
    }

    public @Nullable SocialInteractionsState state() {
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
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = new SocialInteractionsState(
                buildStrings(),
                computeServerSummary(),
                List.of(),
                this::handleToggleHide,
                this::handleReportPlayer,
                this::handleManageBlocked,
                this::onClose
            );
        }
        rebuildPlayerSnapshot();
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = SocialInteractionsView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            SocialInteractionsView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parentScreen)
            );
        }
    }

    @Override
    public void added() {
        if (minecraft != null) {
            minecraft.getPlayerSocialManager().startOnlineMode();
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
        if (minecraft != null) {
            minecraft.getPlayerSocialManager().stopOnlineMode();
        }
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    protected void setInitialFocus() {
        // Focus is managed by Rodel UI's UiRoot rather than vanilla EditBox searchBox.
    }

    @Override
    public void onAddPlayer(PlayerInfo playerInfo) {
        rebuildPlayerSnapshot();
    }

    @Override
    public void onRemovePlayer(UUID id) {
        rebuildPlayerSnapshot();
    }

    @Override
    public void onClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "social-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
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
            () -> "RodelSocialInteractionsScreen",
            (w, h) -> SocialInteractionsView.compose(state, w, h)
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

    private void rebuildPlayerSnapshot() {
        if (state == null || minecraft == null) {
            return;
        }
        PlayerSocialManager social = minecraft.getPlayerSocialManager();
        ReportingContext reporting = minecraft.getReportingContext();
        boolean reportingAllowed = reporting != null && reporting.sender().isEnabled();
        UUID selfId = minecraft.player != null ? minecraft.player.getUUID() : null;

        Map<UUID, LivePlayerRecord> merged = new LinkedHashMap<>();
        ClientPacketListener conn = minecraft.getConnection();
        if (conn != null) {
            for (PlayerInfo info : conn.getOnlinePlayers()) {
                GameProfile profile = info.getProfile();
                UUID id = profile.id();
                merged.put(id, new LivePlayerRecord(
                    id,
                    profile.name(),
                    info::getSkin,
                    true,
                    info.hasVerifiableChat(),
                    false
                ));
            }
            for (Map.Entry<UUID, PlayerInfo> entry : conn.getSeenPlayers().entrySet()) {
                UUID id = entry.getKey();
                PlayerInfo info = entry.getValue();
                merged.putIfAbsent(id, new LivePlayerRecord(
                    id,
                    info.getProfile().name(),
                    info::getSkin,
                    false,
                    info.hasVerifiableChat(),
                    false
                ));
            }
        }

        if (reporting != null) {
            ChatLog log = reporting.chatLog();
            for (int i = log.end(); i >= log.start(); i--) {
                LoggedChatEvent event = log.lookup(i);
                if (event instanceof LoggedChatMessage.Player playerMsg && playerMsg.message().hasSignature()) {
                    GameProfile profile = playerMsg.profile();
                    UUID id = playerMsg.profileId();
                    LivePlayerRecord existing = merged.get(id);
                    if (existing != null) {
                        merged.put(id, new LivePlayerRecord(
                            existing.id(),
                            existing.name(),
                            existing.skinGetter(),
                            existing.online(),
                            true,
                            true
                        ));
                    } else {
                        merged.put(id, new LivePlayerRecord(
                            id,
                            profile.name(),
                            () -> DefaultPlayerSkin.get(id),
                            false,
                            true,
                            true
                        ));
                    }
                }
            }
        }

        liveIndex.clear();
        liveIndex.putAll(merged);

        String reportDisabledTooltip = tr("gui.socialInteractions.tooltip.report.disabled");
        List<PlayerModel> models = new ArrayList<>(merged.size());
        for (LivePlayerRecord rec : merged.values()) {
            boolean isSelf = selfId != null && selfId.equals(rec.id());
            boolean hidden = social.isHidden(rec.id());
            boolean blocked = social.isBlocked(rec.id());
            boolean hasDraft = reporting != null && reporting.hasDraftReportFor(rec.id());
            boolean canReport = !isSelf && reportingAllowed;
            String statusLabel = computeStatusLabel(rec.online(), hidden, blocked);
            models.add(new PlayerModel(
                rec.id().toString(),
                rec.name(),
                rec.online(),
                hidden,
                blocked,
                isSelf,
                hasDraft,
                canReport,
                canReport ? null : reportDisabledTooltip,
                statusLabel
            ));
        }

        models.sort(Comparator
            .<PlayerModel>comparingInt(m -> m.self() ? 0 : (m.hasDraftReport() ? 1 : (m.online() ? 2 : 3)))
            .thenComparing(PlayerModel::name, String.CASE_INSENSITIVE_ORDER));

        state.updatePlayers(computeServerSummary(), models);
    }

    private void handleToggleHide(String idStr) {
        playClickSound();
        if (minecraft == null || state == null) {
            return;
        }
        UUID id = tryParseUuid(idStr);
        if (id == null) {
            return;
        }
        PlayerSocialManager social = minecraft.getPlayerSocialManager();
        LivePlayerRecord rec = liveIndex.get(id);
        String name = rec != null ? rec.name() : idStr;
        if (social.isHidden(id)) {
            social.showPlayer(id);
            state.setStatusNotice(Component.translatable("gui.socialInteractions.shown_in_chat", name).getString());
        } else {
            social.hidePlayer(id);
            state.setStatusNotice(Component.translatable("gui.socialInteractions.hidden_in_chat", name).getString());
        }
        rebuildPlayerSnapshot();
    }

    private void handleReportPlayer(String idStr) {
        playClickSound();
        if (minecraft == null) {
            return;
        }
        UUID id = tryParseUuid(idStr);
        LivePlayerRecord rec = id != null ? liveIndex.get(id) : null;
        if (id == null || rec == null) {
            return;
        }
        ReportingContext reporting = minecraft.getReportingContext();
        if (reporting == null) {
            return;
        }
        boolean chatDisabledOrBlocked = !minecraft.computeChatAbilities().canReceivePlayerMessages();
        reporting.draftReportHandled(
            minecraft,
            this,
            () -> minecraft.gui.setScreen(
                RodelReportPlayerScreen.forPlayer(
                    this,
                    reporting,
                    rec.id(),
                    rec.name(),
                    rec.skinGetter(),
                    true,
                    chatDisabledOrBlocked,
                    rec.chatReportable(),
                    rec.hasRecentMessages()
                )
            ),
            false
        );
    }

    private void handleManageBlocked() {
        playClickSound();
        ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.BLOCKING_HELP);
    }

    private String computeServerSummary() {
        if (minecraft == null || minecraft.getConnection() == null) {
            return "";
        }
        int count = minecraft.getConnection().getOnlinePlayers().size();
        String serverName = "";
        ServerData serverData = minecraft.getCurrentServer();
        if (minecraft.isLocalServer() && minecraft.getSingleplayerServer() != null) {
            serverName = minecraft.getSingleplayerServer().getMotd();
        } else if (serverData != null) {
            serverName = serverData.name;
        }
        String key = count > 1
            ? "gui.socialInteractions.server_label.multiple"
            : "gui.socialInteractions.server_label.single";
        return Component.translatable(key, serverName, count).getString();
    }

    private static String computeStatusLabel(boolean online, boolean hidden, boolean blocked) {
        if (blocked) {
            return tr(online ? "gui.socialInteractions.status_blocked" : "gui.socialInteractions.status_blocked_offline");
        }
        if (hidden) {
            return tr(online ? "gui.socialInteractions.status_hidden" : "gui.socialInteractions.status_hidden_offline");
        }
        return online ? tr("rodel_ui.social.status.online") : tr("gui.socialInteractions.status_offline");
    }

    private static @Nullable UUID tryParseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static SocialInteractionsState.Strings buildStrings() {
        return new SocialInteractionsState.Strings(
            tr("rodel_ui.social.eyebrow"),
            tr("gui.socialInteractions.title"),
            CommonComponents.GUI_BACK.getString(),
            tr("rodel_ui.social.manage_blocked"),
            tr("gui.socialInteractions.tab_all"),
            tr("gui.socialInteractions.tab_hidden"),
            tr("gui.socialInteractions.tab_blocked"),
            tr("gui.socialInteractions.search_hint"),
            tr("rodel_ui.social.status.draft_report"),
            tr("rodel_ui.social.action.hide"),
            tr("gui.socialInteractions.tooltip.hide"),
            tr("rodel_ui.social.action.show"),
            tr("gui.socialInteractions.tooltip.show"),
            tr("rodel_ui.social.action.report"),
            tr("gui.socialInteractions.tooltip.report"),
            tr("rodel_ui.social.empty.title"),
            tr("gui.socialInteractions.search_empty"),
            tr("gui.socialInteractions.empty_hidden"),
            tr("gui.socialInteractions.empty_blocked")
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
}
