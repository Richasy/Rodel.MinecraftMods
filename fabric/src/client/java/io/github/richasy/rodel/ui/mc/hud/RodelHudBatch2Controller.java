package io.github.richasy.rodel.ui.mc.hud;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.hud.HudRichText;
import io.github.richasy.rodel.ui.screens.hud.TabListHudState;
import io.github.richasy.rodel.ui.screens.hud.TabListHudView;
import io.github.richasy.rodel.ui.screens.hud.ToastHudState;
import io.github.richasy.rodel.ui.screens.hud.ToastHudView;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.FriendToast;
import net.minecraft.client.gui.components.toasts.NowPlayingToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Live Minecraft 26.3 gameplay controller for Batch 2 HUD overlays:
 * the multiplayer Player Tab List ({@code VanillaHudElements.PLAYER_LIST}) and all 6 built-in
 * {@link ToastManager} notification toasts ({@link AdvancementToast}, {@link RecipeToast},
 * {@link SystemToast}, {@link TutorialToast}, {@link NowPlayingToast}, and {@link FriendToast}).
 */
public final class RodelHudBatch2Controller {
    private static final int SPECTATOR_FACE_TINT = 0x90FFFFFF;
    private static final RodelHudBatch2Controller INSTANCE = new RodelHudBatch2Controller();

    private final RodelHudHost tabHost = new RodelHudHost("hud_tablist");
    private final TabListHudView tabView = new TabListHudView();
    private boolean tabMounted;
    private TabListHudState lastTabState = TabListHudState.EMPTY;

    private final RodelHudHost toastHost = new RodelHudHost("hud_toasts");
    private final ToastHudView toastView = new ToastHudView();
    private boolean toastMounted;
    private ToastHudState lastToastState = ToastHudState.EMPTY;

    private final RodelHudHost pauseNowPlayingHost = new RodelHudHost("hud_pause_now_playing");
    private final ToastHudView pauseNowPlayingView = new ToastHudView();
    private boolean pauseNowPlayingMounted;
    private ToastHudState lastPauseNowPlayingState = ToastHudState.EMPTY;

    // Deterministic E2E test state overrides (always null during normal gameplay).
    private @Nullable TabListHudState testTabOverride;
    private @Nullable Map<String, PlayerFaceBind> testTabFaces;
    private @Nullable ToastHudState testToastOverride;
    private @Nullable Map<String, ItemStack> testToastItems;
    private @Nullable Map<String, ItemStack> testToastSubItems;
    private @Nullable Map<String, ResolvableProfile> testToastFaces;

    public record PlayerFaceBind(Identifier skinTexture, boolean showHat, boolean upsideDown, boolean spectator) {}

    private RodelHudBatch2Controller() {}

    public static RodelHudBatch2Controller get() {
        return INSTANCE;
    }

    public boolean isEnabled() {
        return RodelUiConfig.get().ingameHudEnabled();
    }

    public void setTestTabOverride(
        @Nullable TabListHudState override,
        @Nullable Map<String, PlayerFaceBind> faces
    ) {
        this.testTabOverride = override;
        this.testTabFaces = faces;
    }

    public void setTestToastOverride(
        @Nullable ToastHudState override,
        @Nullable Map<String, ItemStack> items,
        @Nullable Map<String, ItemStack> subItems,
        @Nullable Map<String, ResolvableProfile> faces
    ) {
        this.testToastOverride = override;
        this.testToastItems = items;
        this.testToastSubItems = subItems;
        this.testToastFaces = faces;
    }

    public void clearTestOverrides() {
        this.testTabOverride = null;
        this.testTabFaces = null;
        this.testToastOverride = null;
        this.testToastItems = null;
        this.testToastSubItems = null;
        this.testToastFaces = null;
    }

    /**
     * Replaces {@code VanillaHudElements.PLAYER_LIST} with Rodel's multi-column architectural
     * frosted Tab List panel + anchored native {@link PlayerFaceExtractor} player heads.
     */
    public boolean renderTabList(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || mc.gui == null || mc.gui.hud == null) {
            return true;
        }
        PlayerTabOverlay overlay = mc.gui.hud.getTabList();
        TabListHudState nextState;
        Map<String, PlayerFaceBind> faceBinds = new HashMap<>();

        TabListHudState testOverride = this.testTabOverride;
        if (testOverride != null) {
            nextState = testOverride;
            if (testTabFaces != null) {
                faceBinds.putAll(testTabFaces);
            }
        } else {
            Scoreboard scoreboard = mc.level.getScoreboard();
            Objective objective = scoreboard != null ? scoreboard.getDisplayObjective(DisplaySlot.LIST) : null;
            boolean keyDown = mc.options != null && mc.options.keyPlayerList.isDown();
            boolean showTab = keyDown
                && (!mc.isLocalServer()
                    || mc.player.connection.getListedOnlinePlayers().size() > 1
                    || objective != null);
            if (!showTab) {
                overlay.setVisible(false);
                lastTabState = TabListHudState.EMPTY;
                return true;
            }
            overlay.setVisible(true);
            nextState = captureLiveTabListState(mc, overlay, scoreboard, objective, faceBinds);
        }

        if (!nextState.hasVisibleContent()) {
            lastTabState = TabListHudState.EMPTY;
            return true;
        }

        if (!tabMounted) {
            tabHost.setRoot(tabView.root());
            tabMounted = true;
        }
        boolean structural = tabView.update(nextState);
        if (structural) {
            tabHost.markStructuralDirty();
        } else if (!nextState.equals(lastTabState)) {
            tabHost.markVisualDirty();
        }
        lastTabState = nextState;

        graphics.nextStratum();
        PublishedHudFrame frame = tabHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            tabHost.emitForeground(graphics, frame, 1.0f);
            if (!faceBinds.isEmpty()) {
                graphics.nextStratum();
                for (Map.Entry<String, PlayerFaceBind> entry : faceBinds.entrySet()) {
                    Rect anchor = frame.anchor(entry.getKey());
                    if (anchor == null || anchor.isEmpty()) {
                        continue;
                    }
                    PlayerFaceBind bind = entry.getValue();
                    int size = Math.max(8, Math.round(Math.min(anchor.width(), anchor.height())));
                    int x = Math.round(anchor.x() + (anchor.width() - size) * 0.5f);
                    int y = Math.round(anchor.y() + (anchor.height() - size) * 0.5f);
                    PlayerFaceExtractor.extractRenderState(
                        graphics,
                        bind.skinTexture(),
                        x,
                        y,
                        size,
                        bind.showHat(),
                        bind.upsideDown(),
                        bind.spectator() ? SPECTATOR_FACE_TINT : -1
                    );
                }
            }
        }
        return true;
    }

    /**
     * Replaces {@link ToastManager#extractRenderState} for all 6 built-in toast classes while
     * forwarding any third-party modded {@link Toast} classes to their own renderer.
     */
    public boolean renderToasts(ToastManager manager, GuiGraphicsExtractor graphics) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || mc.gui.hud == null || mc.gui.hud.isHidden()) {
            return true;
        }

        Map<String, ItemStack> itemAnchors = new HashMap<>();
        Map<String, ItemStack> subItemAnchors = new HashMap<>();
        Map<String, ResolvableProfile> faceAnchors = new HashMap<>();
        List<ToastManager.ToastInstance<?>> modFallbacks = new ArrayList<>();

        ToastHudState nextState;
        ToastHudState testOverride = this.testToastOverride;
        if (testOverride != null) {
            nextState = testOverride;
            if (testToastItems != null) {
                itemAnchors.putAll(testToastItems);
            }
            if (testToastSubItems != null) {
                subItemAnchors.putAll(testToastSubItems);
            }
            if (testToastFaces != null) {
                faceAnchors.putAll(testToastFaces);
            }
        } else {
            nextState = captureLiveToasts(mc, manager, itemAnchors, subItemAnchors, faceAnchors, modFallbacks);
        }

        if (nextState.hasVisibleContent()) {
            if (!toastMounted) {
                toastHost.setRoot(toastView.root());
                toastMounted = true;
            }
            boolean structural = toastView.update(nextState);
            if (structural) {
                toastHost.markStructuralDirty();
            } else if (!nextState.equals(lastToastState)) {
                toastHost.markVisualDirty();
            }
            lastToastState = nextState;

            graphics.nextStratum();
            PublishedHudFrame frame = toastHost.prepareAndEmitBackdropBlur(mc, graphics);
            if (frame.hasForeground()) {
                graphics.nextStratum();
                toastHost.emitForeground(graphics, frame, 1.0f);
                renderAnchoredToastOverlays(graphics, frame, itemAnchors, subItemAnchors, faceAnchors);
            }
        } else {
            lastToastState = ToastHudState.EMPTY;
        }

        if (!modFallbacks.isEmpty()) {
            graphics.nextStratum();
            int guiW = graphics.guiWidth();
            for (ToastManager.ToastInstance<?> fallback : modFallbacks) {
                fallback.extractRenderState(graphics, guiW);
            }
        }
        return true;
    }

    /**
     * Replaces static {@link NowPlayingToast#extractToast} on PauseScreen so music pills share
     * Rodel's exact frosted glass architectural chrome.
     */
    public boolean renderPauseNowPlayingToast(GuiGraphicsExtractor graphics) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return true;
        }
        String song = NowPlayingToast.getCurrentSongName();
        if (song == null || song.isBlank()) {
            lastPauseNowPlayingState = ToastHudState.EMPTY;
            return true;
        }
        String display = Component.translatable("record.nowPlaying", song).getString();
        ToastHudState nextState = new ToastHudState(
            List.of(),
            new ToastHudState.NowPlayingCard(1.0f, display, 18f, true)
        );
        if (!pauseNowPlayingMounted) {
            pauseNowPlayingHost.setRoot(pauseNowPlayingView.root());
            pauseNowPlayingMounted = true;
        }
        boolean structural = pauseNowPlayingView.update(nextState);
        if (structural) {
            pauseNowPlayingHost.markStructuralDirty();
        } else if (!nextState.equals(lastPauseNowPlayingState)) {
            pauseNowPlayingHost.markVisualDirty();
        }
        lastPauseNowPlayingState = nextState;

        graphics.nextStratum();
        PublishedHudFrame frame = pauseNowPlayingHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            pauseNowPlayingHost.emitForeground(graphics, frame, 1.0f);
        }
        return true;
    }

    public void onDisconnect() {
        clearTestOverrides();
        lastTabState = TabListHudState.EMPTY;
        lastToastState = ToastHudState.EMPTY;
        lastPauseNowPlayingState = ToastHudState.EMPTY;
        tabView.update(TabListHudState.EMPTY);
        toastView.update(ToastHudState.EMPTY);
        pauseNowPlayingView.update(ToastHudState.EMPTY);
    }

    private static TabListHudState captureLiveTabListState(
        Minecraft mc,
        PlayerTabOverlay overlay,
        @Nullable Scoreboard scoreboard,
        @Nullable Objective objective,
        Map<String, PlayerFaceBind> faceBinds
    ) {
        List<PlayerInfo> infos = overlay.getPlayerInfos();
        Set<UUID> activeIds = new HashSet<>(infos.size());
        for (PlayerInfo info : infos) {
            activeIds.add(info.getProfile().id());
        }
        overlay.healthStates.keySet().retainAll(activeIds);

        boolean hasObjective = objective != null && scoreboard != null;
        boolean heartsObjective = hasObjective && objective.getRenderType() == ObjectiveCriteria.RenderType.HEARTS;
        NumberFormat numberFormat = hasObjective ? objective.numberFormatOrDefault(StyledFormat.PLAYER_LIST_DEFAULT) : null;
        long guiTicks = mc.gui.hud.getGuiTicks();

        List<TabListHudState.PlayerEntry> entries = new ArrayList<>(Math.min(TabListHudState.MAX_PLAYERS, infos.size()));
        int limit = Math.min(TabListHudState.MAX_PLAYERS, infos.size());
        for (int i = 0; i < limit; i++) {
            PlayerInfo info = infos.get(i);
            UUID id = info.getProfile().id();
            String anchorId = TabListHudView.faceAnchorId(i);
            boolean spectator = info.getGameMode() == GameType.SPECTATOR;
            HudRichText.Line nameLine = RodelRichTextConverter.fromComponent(overlay.getNameForDisplay(info));

            Player worldPlayer = mc.level != null ? mc.level.getPlayerByUUID(id) : null;
            boolean upsideDown = worldPlayer != null && AvatarRenderer.isPlayerUpsideDown(worldPlayer);
            Identifier skinTex = info.getSkin().body().texturePath();
            faceBinds.put(anchorId, new PlayerFaceBind(skinTex, info.showHat(), upsideDown, spectator));

            HudRichText.Line scoreLine = HudRichText.Line.EMPTY;
            int healthVal = 0;
            int displayedHealth = 0;
            boolean healthBlink = false;
            if (hasObjective && !spectator) {
                ReadOnlyScoreInfo scoreInfo = scoreboard.getPlayerScoreInfo(
                    ScoreHolder.forNameOnly(info.getProfile().name()),
                    objective
                );
                if (scoreInfo != null) {
                    healthVal = Math.max(0, scoreInfo.value());
                    if (heartsObjective) {
                        int initialHealth = healthVal;
                        PlayerTabOverlay.HealthState hs = overlay.healthStates.computeIfAbsent(
                            id,
                            k -> new PlayerTabOverlay.HealthState(initialHealth)
                        );
                        hs.update(healthVal, guiTicks);
                        displayedHealth = Math.max(0, hs.displayedValue());
                        healthBlink = hs.isBlinking(guiTicks);
                    } else if (numberFormat != null) {
                        scoreLine = RodelRichTextConverter.fromComponent(scoreInfo.formatValue(numberFormat));
                    }
                }
            }

            entries.add(new TabListHudState.PlayerEntry(
                anchorId,
                nameLine,
                true,
                spectator,
                info.getLatency(),
                scoreLine,
                healthVal,
                displayedHealth,
                healthBlink
            ));
        }

        int wrapWidthGui = Math.max(180, mc.getWindow().getGuiScaledWidth() - 50);
        List<HudRichText.Line> headerLines = RodelRichTextConverter.splitComponent(overlay.header, mc.font, wrapWidthGui);
        List<HudRichText.Line> footerLines = RodelRichTextConverter.splitComponent(overlay.footer, mc.font, wrapWidthGui);
        return new TabListHudState(true, headerLines, footerLines, entries, hasObjective, heartsObjective);
    }

    private static ToastHudState captureLiveToasts(
        Minecraft mc,
        ToastManager manager,
        Map<String, ItemStack> itemAnchors,
        Map<String, ItemStack> subItemAnchors,
        Map<String, ResolvableProfile> faceAnchors,
        List<ToastManager.ToastInstance<?>> modFallbacks
    ) {
        List<ToastHudState.ToastCard> cards = new ArrayList<>();
        int index = 0;
        for (ToastManager.ToastInstance<?> inst : manager.visibleToasts) {
            Toast toast = inst.toast;
            float portion = inst.visiblePortion;
            if (portion <= 0.001f) {
                index++;
                continue;
            }
            String anchorId = ToastHudView.itemAnchorId(index++);
            ToastHudState.ToastCard converted = convertBuiltInToast(
                toast,
                anchorId,
                inst.firstSlotIndex,
                inst.occupiedSlotCount,
                portion,
                itemAnchors,
                subItemAnchors,
                faceAnchors
            );
            if (converted != null) {
                cards.add(converted);
            } else {
                modFallbacks.add(inst);
            }
        }

        ToastHudState.NowPlayingCard nowPlayingCard = null;
        ToastManager.ToastInstance<NowPlayingToast> npInst = manager.nowPlayingToast;
        if (npInst != null
            && npInst.visiblePortion > 0.001f
            && mc.options != null
            && mc.options.musicToast().get().renderToast()
            && !(mc.gui.screen() instanceof PauseScreen)
        ) {
            String song = NowPlayingToast.getCurrentSongName();
            if (song != null && !song.isBlank()) {
                String display = Component.translatable("record.nowPlaying", song).getString();
                boolean telemetryVisible = RodelUiConfig.get().hudTelemetryEnabled()
                    && mc.level != null
                    && !mc.gui.hud.getDebugOverlay().showDebugScreen();
                float topOffset = telemetryVisible ? 78f : 18f;
                nowPlayingCard = new ToastHudState.NowPlayingCard(npInst.visiblePortion, display, topOffset, false);
            }
        }

        int topRightReservedGui = RodelUiExtensions.reservedHudHeightGuiPx(
            RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP,
            mc
        );
        float topRightOffsetLogical = topRightReservedGui > 0
            ? (topRightReservedGui / RodelHudHost.DESIGN_SCALE + 6f)
            : 0f;
        return new ToastHudState(cards, nowPlayingCard, topRightOffsetLogical);
    }

    private static ToastHudState.@Nullable ToastCard convertBuiltInToast(
        Toast toast,
        String anchorId,
        int slotIndex,
        int occupiedSlots,
        float visiblePortion,
        Map<String, ItemStack> itemAnchors,
        Map<String, ItemStack> subItemAnchors,
        Map<String, ResolvableProfile> faceAnchors
    ) {
        if (toast instanceof AdvancementToast adv) {
            DisplayInfo info = adv.advancement.value().display().orElse(null);
            ToastHudState.ToastKind kind = ToastHudState.ToastKind.ADVANCEMENT_TASK;
            String title = Component.translatable("advancements.toast.task").getString();
            String body = "";
            if (info != null) {
                AdvancementType type = info.type();
                kind = switch (type) {
                    case CHALLENGE -> ToastHudState.ToastKind.ADVANCEMENT_CHALLENGE;
                    case GOAL -> ToastHudState.ToastKind.ADVANCEMENT_GOAL;
                    case TASK -> ToastHudState.ToastKind.ADVANCEMENT_TASK;
                };
                title = type.getDisplayName().getString();
                body = info.title().getString();
            }
            boolean hasItem = adv.iconItem != null && !adv.iconItem.isEmpty();
            if (hasItem) {
                itemAnchors.put(anchorId, adv.iconItem);
            }
            return new ToastHudState.ToastCard(
                anchorId,
                kind,
                slotIndex,
                occupiedSlots,
                visiblePortion,
                title,
                body.isBlank() ? List.of() : List.of(body),
                hasItem,
                false,
                false,
                IconId.TROPHY,
                false,
                0f
            );
        }

        if (toast instanceof RecipeToast recipe) {
            boolean hasItem = false;
            boolean hasSubItem = false;
            if (!recipe.recipeItems.isEmpty()) {
                int idx = Math.floorMod(recipe.displayedRecipeIndex, recipe.recipeItems.size());
                RecipeToast.Entry entry = recipe.recipeItems.get(idx);
                if (!entry.unlockedItem().isEmpty()) {
                    itemAnchors.put(anchorId, entry.unlockedItem());
                    hasItem = true;
                }
                if (!entry.categoryItem().isEmpty()) {
                    subItemAnchors.put(ToastHudView.subItemAnchorId(anchorId), entry.categoryItem());
                    hasSubItem = true;
                }
            }
            return new ToastHudState.ToastCard(
                anchorId,
                ToastHudState.ToastKind.RECIPE,
                slotIndex,
                occupiedSlots,
                visiblePortion,
                Component.translatable("recipe.toast.title").getString(),
                List.of(Component.translatable("recipe.toast.description").getString()),
                hasItem,
                hasSubItem,
                false,
                IconId.BOOK_OPEN,
                false,
                0f
            );
        }

        if (toast instanceof SystemToast sys) {
            ToastHudState.ToastKind kind = classifySystemToast(sys.id);
            IconId icon = switch (kind) {
                case SYSTEM_CRITICAL -> IconId.ERROR;
                case SYSTEM_WARNING -> IconId.WARNING;
                default -> IconId.INFO;
            };
            String title = joinPlainLines(sys.titleLines);
            List<String> body = toPlainLines(sys.messageLines);
            return new ToastHudState.ToastCard(
                anchorId,
                kind,
                slotIndex,
                occupiedSlots,
                visiblePortion,
                title,
                body,
                false,
                false,
                false,
                icon,
                false,
                0f
            );
        }

        if (toast instanceof TutorialToast tut) {
            List<String> lines = toPlainLines(tut.lines);
            String title = lines.isEmpty() ? "" : lines.getFirst();
            List<String> body = lines.size() > 1 ? lines.subList(1, lines.size()) : List.of();
            IconId icon = mapTutorialIcon(tut.icon);
            return new ToastHudState.ToastCard(
                anchorId,
                ToastHudState.ToastKind.TUTORIAL,
                slotIndex,
                occupiedSlots,
                visiblePortion,
                title,
                body,
                false,
                false,
                false,
                icon,
                tut.progressable,
                tut.smoothedProgress
            );
        }

        if (toast instanceof FriendToast friend) {
            List<String> lines = toPlainLines(friend.messageLines);
            String title = lines.isEmpty() ? "" : lines.getFirst();
            List<String> body = lines.size() > 1 ? lines.subList(1, lines.size()) : List.of();
            boolean hasFace = friend.skinProfile != null;
            if (hasFace) {
                faceAnchors.put(anchorId, friend.skinProfile);
            }
            return new ToastHudState.ToastCard(
                anchorId,
                ToastHudState.ToastKind.FRIEND,
                slotIndex,
                occupiedSlots,
                visiblePortion,
                title,
                body,
                false,
                false,
                hasFace,
                IconId.PEOPLE,
                false,
                0f
            );
        }

        return null;
    }

    private static void renderAnchoredToastOverlays(
        GuiGraphicsExtractor graphics,
        PublishedHudFrame frame,
        Map<String, ItemStack> itemAnchors,
        Map<String, ItemStack> subItemAnchors,
        Map<String, ResolvableProfile> faceAnchors
    ) {
        if (itemAnchors.isEmpty() && subItemAnchors.isEmpty() && faceAnchors.isEmpty()) {
            return;
        }
        graphics.nextStratum();
        for (Map.Entry<String, ItemStack> entry : itemAnchors.entrySet()) {
            Rect anchor = frame.anchor(entry.getKey());
            if (anchor == null || anchor.isEmpty() || entry.getValue().isEmpty()) {
                continue;
            }
            float targetSize = Math.max(16f, Math.min(anchor.width(), anchor.height()));
            float scale = targetSize / 16f;
            float drawX = Math.round(anchor.x() + (anchor.width() - targetSize) * 0.5f);
            float drawY = Math.round(anchor.y() + (anchor.height() - targetSize) * 0.5f);
            graphics.pose().pushMatrix();
            graphics.pose().translate(drawX, drawY);
            graphics.pose().scale(scale, scale);
            graphics.fakeItem(entry.getValue(), 0, 0);
            graphics.pose().popMatrix();
        }
        for (Map.Entry<String, ResolvableProfile> entry : faceAnchors.entrySet()) {
            Rect anchor = frame.anchor(entry.getKey());
            if (anchor == null || anchor.isEmpty()) {
                continue;
            }
            int size = Math.max(12, Math.round(Math.min(anchor.width(), anchor.height())));
            int x = Math.round(anchor.x() + (anchor.width() - size) * 0.5f);
            int y = Math.round(anchor.y() + (anchor.height() - size) * 0.5f);
            PlayerFaceExtractor.extractRenderState(graphics, entry.getValue(), x, y, size);
        }
        if (!subItemAnchors.isEmpty()) {
            graphics.nextStratum();
            for (Map.Entry<String, ItemStack> entry : subItemAnchors.entrySet()) {
                Rect anchor = frame.anchor(entry.getKey());
                if (anchor == null || anchor.isEmpty() || entry.getValue().isEmpty()) {
                    continue;
                }
                float targetSize = Math.max(8f, Math.min(anchor.width(), anchor.height()));
                float scale = targetSize / 16f;
                float drawX = Math.round(anchor.x() + (anchor.width() - targetSize) * 0.5f);
                float drawY = Math.round(anchor.y() + (anchor.height() - targetSize) * 0.5f);
                graphics.pose().pushMatrix();
                graphics.pose().translate(drawX, drawY);
                graphics.pose().scale(scale, scale);
                graphics.fakeItem(entry.getValue(), 0, 0);
                graphics.pose().popMatrix();
            }
        }
    }

    private static ToastHudState.ToastKind classifySystemToast(SystemToast.@Nullable SystemToastId id) {
        if (id == SystemToast.SystemToastId.PACK_LOAD_FAILURE
            || id == SystemToast.SystemToastId.WORLD_ACCESS_FAILURE
            || id == SystemToast.SystemToastId.PACK_COPY_FAILURE
            || id == SystemToast.SystemToastId.FILE_DROP_FAILURE
            || id == SystemToast.SystemToastId.CHUNK_LOAD_FAILURE
            || id == SystemToast.SystemToastId.CHUNK_SAVE_FAILURE
        ) {
            return ToastHudState.ToastKind.SYSTEM_CRITICAL;
        }
        if (id == SystemToast.SystemToastId.LOW_DISK_SPACE
            || id == SystemToast.SystemToastId.UNSECURE_SERVER_WARNING
        ) {
            return ToastHudState.ToastKind.SYSTEM_WARNING;
        }
        return ToastHudState.ToastKind.SYSTEM_INFO;
    }

    private static IconId mapTutorialIcon(TutorialToast.@Nullable Icons icon) {
        if (icon == null) {
            return IconId.INFO;
        }
        return switch (icon) {
            case MOVEMENT_KEYS -> IconId.KEYBOARD;
            case MOUSE, RIGHT_CLICK -> IconId.TARGET;
            case TREE -> IconId.MOUNTAIN;
            case RECIPE_BOOK -> IconId.BOOK_OPEN;
            case WOODEN_PLANKS -> IconId.BOX;
            case SOCIAL_INTERACTIONS -> IconId.PEOPLE;
        };
    }

    private static List<String> toPlainLines(@Nullable List<FormattedCharSequence> sequences) {
        if (sequences == null || sequences.isEmpty()) {
            return List.of();
        }
        List<String> lines = new ArrayList<>(sequences.size());
        for (FormattedCharSequence seq : sequences) {
            String text = RodelRichTextConverter.plainText(seq);
            if (!text.isBlank()) {
                lines.add(text);
            }
        }
        return lines;
    }

    private static String joinPlainLines(@Nullable List<FormattedCharSequence> sequences) {
        List<String> lines = toPlainLines(sequences);
        return lines.isEmpty() ? "" : String.join(" ", lines);
    }
}
