package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsState;
import io.github.richasy.rodel.ui.screens.pause.AdvancementsView;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Thin Minecraft 26.3 Fabric client adapter extending {@link AdvancementsScreen} so
 * {@link ClientAdvancements.Listener} notifications update the interactive progression graph live.
 */
public final class RodelAdvancementsScreen extends AdvancementsScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final ClientAdvancements clientAdvancements;
    private final @Nullable Screen parentScreen;
    private final Map<String, AdvancementHolder> rootHoldersById = new LinkedHashMap<>();
    private @Nullable AdvancementsState state;
    private boolean attachedTree;
    private boolean playedEntrance;

    public RodelAdvancementsScreen(ClientAdvancements advancements, @Nullable Screen lastScreen) {
        super(advancements, lastScreen);
        this.clientAdvancements = advancements;
        this.parentScreen = lastScreen;
    }

    public static RodelAdvancementsScreen fromVanilla(AdvancementsScreen vanilla) {
        return new RodelAdvancementsScreen(vanilla.advancements, vanilla.lastScreen);
    }

    public @Nullable AdvancementsState state() {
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
        if (state == null) {
            state = new AdvancementsState(
                List.of(),
                null,
                buildStrings(),
                this::notifyServerTabChanged,
                this::onClose
            );
            state.setRebuildHook(this::rebuildTreeInPlace);
        }
        clientAdvancements.setListener(this);
        if (state.tabs().isEmpty()) {
            refreshFromAdvancements(null);
        }

        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = AdvancementsView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        attachedTree = true;
        if (!playedEntrance) {
            playedEntrance = true;
            AdvancementsView.playEntrance(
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
    public void onAdvancementsUpdated() {
        refreshFromAdvancements(null);
    }

    @Override
    public void onSelectedTabChanged(@Nullable AdvancementHolder holder) {
        if (state == null) {
            return;
        }
        if (holder != null) {
            state.selectTab(holder.id().toString(), false);
        }
    }

    @Override
    public void onAdvancementsCleared() {
        rootHoldersById.clear();
        if (state != null) {
            state.updateTree(List.of(), null);
        }
    }

    @Override
    public void onClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "advancements-backdrop");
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
        attachedTree = false;
        clientAdvancements.setListener(null);
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public void tick() {
        // Live animations advance smoothly inside RodelScreenHost.render(...).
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
            () -> "RodelAdvancementsScreen · tabs=" + (state != null ? state.tabs().size() : 0),
            (w, h) -> AdvancementsView.compose(state, w, h)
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
        if (!host.capturesTextInput() && minecraft != null && minecraft.options.keyAdvancements.matches(event)) {
            onClose();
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
        host.setTree(AdvancementsView.compose(state, w, h));
    }

    private void notifyServerTabChanged(String rootId) {
        playClickSound();
        AdvancementHolder holder = rootHoldersById.get(rootId);
        if (holder != null) {
            clientAdvancements.setSelectedTab(holder, true);
        }
    }

    private void refreshFromAdvancements(@Nullable String preferredTabId) {
        if (state == null) {
            return;
        }
        rootHoldersById.clear();
        Map<AdvancementHolder, AdvancementProgress> progressMap = clientAdvancements.progress();
        List<AdvancementsState.TabEntry> tabs = new ArrayList<>();

        for (AdvancementNode root : clientAdvancements.tree().roots()) {
            DisplayInfo rootDisplay = root.advancement().display().orElse(null);
            if (rootDisplay == null) {
                continue;
            }
            String rootId = root.holder().id().toString();
            rootHoldersById.put(rootId, root.holder());

            List<AdvancementsState.NodeEntry> nodes = new ArrayList<>();
            int completed = 0;
            int total = 0;

            Deque<AdvancementNode> queue = new ArrayDeque<>();
            queue.add(root);
            while (!queue.isEmpty()) {
                AdvancementNode current = queue.poll();
                DisplayInfo display = current.advancement().display().orElse(null);
                if (display != null) {
                    AdvancementProgress prog = progressMap.get(current.holder());
                    boolean done = prog != null && prog.isDone();
                    boolean hasProgress = prog != null && prog.hasProgress();
                    float pct = prog != null ? prog.getPercent() : 0f;
                    Component progComp = prog != null ? prog.getProgressText() : null;
                    String progText = progComp != null ? progComp.getString() : null;

                    String parentId = current.parent() != null ? current.parent().holder().id().toString() : null;
                    String iconItemId = BuiltInRegistries.ITEM.getKey(display.icon().item().value()).toString();
                    AdvancementsState.NodeEntry entry = new AdvancementsState.NodeEntry(
                        current.holder().id().toString(),
                        parentId,
                        display.title().getString(),
                        display.description().getString(),
                        iconItemId,
                        mapType(display.type()),
                        current.x(),
                        current.y(),
                        done,
                        hasProgress,
                        pct,
                        progText,
                        display.hidden()
                    );
                    nodes.add(entry);
                    if (entry.isVisibleInGraph()) {
                        total++;
                        if (done) {
                            completed++;
                        }
                    }
                }
                for (AdvancementNode child : current.children()) {
                    queue.add(child);
                }
            }

            String rootIconId = BuiltInRegistries.ITEM.getKey(rootDisplay.icon().item().value()).toString();
            tabs.add(new AdvancementsState.TabEntry(
                rootId,
                rootDisplay.title().getString(),
                rootIconId,
                completed,
                total,
                nodes
            ));
        }

        tabs.sort(Comparator
            .comparingInt((AdvancementsState.TabEntry tab) -> canonicalTabOrder(tab.rootId()))
            .thenComparing(tab -> tab.title().toLowerCase(Locale.ROOT))
            .thenComparing(AdvancementsState.TabEntry::rootId));

        state.updateTree(tabs, preferredTabId);
    }

    private static int canonicalTabOrder(String rootId) {
        return switch (rootId) {
            case "minecraft:story/root" -> 0;
            case "minecraft:nether/root" -> 1;
            case "minecraft:end/root" -> 2;
            case "minecraft:adventure/root" -> 3;
            case "minecraft:husbandry/root" -> 4;
            default -> 100;
        };
    }

    private static AdvancementsState.NodeType mapType(AdvancementType type) {
        return switch (type) {
            case CHALLENGE -> AdvancementsState.NodeType.CHALLENGE;
            case GOAL -> AdvancementsState.NodeType.GOAL;
            case TASK -> AdvancementsState.NodeType.TASK;
        };
    }

    private static AdvancementsState.Strings buildStrings() {
        return new AdvancementsState.Strings(
            tr("rodel_ui.advancements.eyebrow"),
            tr("gui.advancements"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_DONE.getString(),
            tr("rodel_ui.advancements.search_placeholder"),
            tr("rodel_ui.advancements.filter.all"),
            tr("rodel_ui.advancements.filter.done"),
            tr("rodel_ui.advancements.filter.locked"),
            tr("rodel_ui.advancements.reset_view"),
            tr("rodel_ui.advancements.badge.done"),
            tr("rodel_ui.advancements.badge.progress"),
            tr("rodel_ui.advancements.badge.locked"),
            tr("rodel_ui.advancements.type.task"),
            tr("rodel_ui.advancements.type.goal"),
            tr("rodel_ui.advancements.type.challenge"),
            tr("rodel_ui.advancements.hint"),
            tr("advancements.sad_label"),
            tr("advancements.empty")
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
