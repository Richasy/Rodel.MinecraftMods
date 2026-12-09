package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.pause.StatsState;
import io.github.richasy.rodel.ui.screens.pause.StatsView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin Minecraft 26.3 Fabric client adapter extending {@link StatsScreen} so
 * {@code ClientPacketListener.handleAwardStats} invokes {@link #onStatsUpdated()} natively.
 */
public final class RodelStatsScreen extends StatsScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen parentScreen;
    private final StatsCounter statsCounter;
    private @Nullable StatsState state;
    private boolean requestedStats;
    private boolean attachedTree;
    private boolean playedEntrance;

    public RodelStatsScreen(@Nullable Screen lastScreen, StatsCounter stats) {
        super(lastScreen, stats);
        this.parentScreen = lastScreen;
        this.statsCounter = stats;
    }

    public static RodelStatsScreen fromVanilla(StatsScreen vanilla) {
        return new RodelStatsScreen(vanilla.lastScreen, vanilla.stats);
    }

    public @Nullable StatsState state() {
        return state;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        boolean online = minecraft != null && minecraft.getConnection() != null;
        if (state == null) {
            state = new StatsState(
                online,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                buildStrings(),
                this::onClose
            );
            state.setRebuildHook(this::rebuildTreeInPlace);
        }
        if (online && !requestedStats) {
            requestedStats = true;
            minecraft.getConnection().send(
                new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.REQUEST_STATS)
            );
        } else if (!online) {
            populateFromStatsCounter();
        }

        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = StatsView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        attachedTree = true;
        if (!playedEntrance) {
            playedEntrance = true;
            StatsView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parentScreen)
            );
        }
    }

    @Override
    public void onStatsUpdated() {
        populateFromStatsCounter();
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    public void onClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "stats-backdrop");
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
            () -> "RodelStatsScreen · tab=" + (state != null ? state.activeTab().get() : "none"),
            (w, h) -> StatsView.compose(state, w, h)
        );
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        attachedTree = false;
        host.onRemoved(minecraft);
        super.removed();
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

    private void rebuildTreeInPlace() {
        if (!attachedTree || state == null) {
            return;
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        host.setTree(StatsView.compose(state, w, h));
    }

    private void populateFromStatsCounter() {
        if (state == null) {
            return;
        }
        // 1. KPI Summary Cards
        Stat<Identifier> playTimeStat = Stats.CUSTOM.get(Stats.PLAY_TIME);
        int playTimeRaw = statsCounter.getValue(playTimeStat);
        int totalDistanceCm = sumDistanceCm();
        Stat<Identifier> mobKillsStat = Stats.CUSTOM.get(Stats.MOB_KILLS);
        int mobKills = statsCounter.getValue(mobKillsStat);
        Stat<Identifier> deathsStat = Stats.CUSTOM.get(Stats.DEATHS);
        int deaths = statsCounter.getValue(deathsStat);

        List<StatsState.KpiCard> kpis = List.of(
            new StatsState.KpiCard(
                "play-time",
                IconId.CLOCK,
                tr(StatsScreen.getTranslationKey(playTimeStat)),
                playTimeStat.format(playTimeRaw)
            ),
            new StatsState.KpiCard(
                "distance",
                IconId.LOCATE,
                tr("rodel_ui.stats.kpi.distance"),
                StatFormatter.DISTANCE.format(totalDistanceCm)
            ),
            new StatsState.KpiCard(
                "mob-kills",
                IconId.FLASH,
                tr(StatsScreen.getTranslationKey(mobKillsStat)),
                mobKillsStat.format(mobKills)
            ),
            new StatsState.KpiCard(
                "deaths",
                IconId.WARNING,
                tr(StatsScreen.getTranslationKey(deathsStat)),
                deathsStat.format(deaths)
            )
        );

        // 2. General Statistics
        List<StatsState.GeneralStatEntry> generalEntries = new ArrayList<>();
        for (Stat<Identifier> stat : Stats.CUSTOM) {
            int value = statsCounter.getValue(stat);
            if (value <= 0) {
                continue;
            }
            String key = StatsScreen.getTranslationKey(stat);
            generalEntries.add(new StatsState.GeneralStatEntry(
                stat.getValue().toString(),
                tr(key),
                stat.format(value),
                value
            ));
        }

        // 3. Item Statistics
        List<StatsState.ItemStatEntry> itemEntries = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            int mined = (item instanceof BlockItem bi) ? statsCounter.getValue(Stats.BLOCK_MINED.get(bi.getBlock())) : 0;
            int broken = statsCounter.getValue(Stats.ITEM_BROKEN.get(item));
            int crafted = statsCounter.getValue(Stats.ITEM_CRAFTED.get(item));
            int used = statsCounter.getValue(Stats.ITEM_USED.get(item));
            int picked = statsCounter.getValue(Stats.ITEM_PICKED_UP.get(item));
            int dropped = statsCounter.getValue(Stats.ITEM_DROPPED.get(item));
            if (mined + broken + crafted + used + picked + dropped <= 0) {
                continue;
            }
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            itemEntries.add(new StatsState.ItemStatEntry(
                id,
                item.getName(item.getDefaultInstance()).getString(),
                mined,
                broken,
                crafted,
                used,
                picked,
                dropped
            ));
        }

        // 4. Mob Statistics
        List<StatsState.MobStatEntry> mobEntries = new ArrayList<>();
        for (EntityType<?> entityType : BuiltInRegistries.ENTITY_TYPE) {
            int killed = statsCounter.getValue(Stats.ENTITY_KILLED.get(entityType));
            int killedBy = statsCounter.getValue(Stats.ENTITY_KILLED_BY.get(entityType));
            if (killed <= 0 && killedBy <= 0) {
                continue;
            }
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(entityType).toString();
            mobEntries.add(new StatsState.MobStatEntry(
                id,
                entityType.getDescription().getString(),
                killed,
                killedBy
            ));
        }

        state.setStatsLoaded(kpis, generalEntries, itemEntries, mobEntries);
    }

    private int sumDistanceCm() {
        Identifier[] distanceKeys = {
            Stats.WALK_ONE_CM,
            Stats.CROUCH_ONE_CM,
            Stats.SPRINT_ONE_CM,
            Stats.WALK_ON_WATER_ONE_CM,
            Stats.WALK_UNDER_WATER_ONE_CM,
            Stats.SWIM_ONE_CM,
            Stats.FLY_ONE_CM,
            Stats.CLIMB_ONE_CM,
            Stats.MINECART_ONE_CM,
            Stats.BOAT_ONE_CM,
            Stats.PIG_ONE_CM,
            Stats.HORSE_ONE_CM,
            Stats.AVIATE_ONE_CM,
            Stats.STRIDER_ONE_CM
        };
        long sum = 0L;
        for (Identifier key : distanceKeys) {
            sum += Math.max(0, statsCounter.getValue(Stats.CUSTOM.get(key)));
        }
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    private static StatsState.Strings buildStrings() {
        return new StatsState.Strings(
            tr("rodel_ui.stats.eyebrow"),
            tr("gui.stats"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_DONE.getString(),
            tr("rodel_ui.stats.loading"),
            tr("stat.generalButton"),
            tr("stat.itemsButton"),
            tr("stat.mobsButton"),
            tr("rodel_ui.stats.search_placeholder"),
            tr("rodel_ui.stats.sort.value"),
            tr("rodel_ui.stats.sort.name"),
            tr("rodel_ui.stats.col.mined"),
            tr("rodel_ui.stats.col.broken"),
            tr("rodel_ui.stats.col.crafted"),
            tr("rodel_ui.stats.col.used"),
            tr("rodel_ui.stats.col.picked"),
            tr("rodel_ui.stats.col.dropped"),
            tr("rodel_ui.stats.col.killed"),
            tr("rodel_ui.stats.col.killed_by"),
            tr("rodel_ui.stats.empty.title"),
            tr("rodel_ui.stats.empty.desc"),
            tr("rodel_ui.stats.status.entries")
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
