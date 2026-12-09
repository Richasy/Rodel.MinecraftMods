package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.pause.InWorldGameRulesState;
import io.github.richasy.rodel.ui.screens.pause.InWorldGameRulesStrings;
import io.github.richasy.rodel.ui.screens.pause.InWorldGameRulesView;
import io.github.richasy.rodel.ui.screens.worlds.GameRuleEntryModel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.HasGamemasterPermissionReaction;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetGameRulePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Living Game UI In-World Live Game Rules Editor extending vanilla {@link InWorldGameRulesScreen}
 * so {@code ClientPacketListener.handleGameRuleValues} ({@code instanceof InWorldGameRulesScreen})
 * and {@link HasGamemasterPermissionReaction} work 100% natively without extra packet mixins.
 */
public final class RodelInWorldGameRulesScreen extends InWorldGameRulesScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final ClientPacketListener packetListener;
    private final Screen parentScreen;
    private final GameRuleMap initialServerValues = GameRuleMap.of();
    private final List<GameRule<?>> serverRules = new ArrayList<>();

    private InWorldGameRulesState state;
    private boolean requestSent;
    private boolean receivedServerValues;
    private boolean playedEntrance;

    public RodelInWorldGameRulesScreen(
        ClientPacketListener connection,
        Consumer<Optional<GameRules>> exitCallback,
        Screen lastScreen
    ) {
        super(connection, exitCallback, lastScreen);
        this.packetListener = connection;
        this.parentScreen = lastScreen;
    }

    public static RodelInWorldGameRulesScreen fromVanilla(InWorldGameRulesScreen vanilla) {
        return new RodelInWorldGameRulesScreen(vanilla.connection, vanilla.exitCallback, vanilla.lastScreen);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public InWorldGameRulesState state() {
        return state;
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
            state = new InWorldGameRulesState(
                !receivedServerValues,
                receivedServerValues ? buildRuleModels() : List.of(),
                this::countPendingChanges,
                () -> countPendingChanges() > 0,
                this::applyAndClose,
                this::discardAndClose,
                this::revertAllPendingChanges,
                buildStrings()
            );
            state.setRulesLoadedCallback(this::rebuildTreeInPlace);
        }

        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = InWorldGameRulesView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            InWorldGameRulesView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parentScreen)
            );
        }

        if (!requestSent && packetListener != null) {
            requestSent = true;
            packetListener.send(
                new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.REQUEST_GAMERULE_VALUES)
            );
        }
    }

    @Override
    public void onGameRuleValuesUpdated(Map<ResourceKey<GameRule<?>>, String> values) {
        if (receivedServerValues) {
            return;
        }
        receivedServerValues = true;
        serverRules.clear();
        if (values != null) {
            values.forEach((key, serialized) -> {
                GameRule<?> rule = BuiltInRegistries.GAME_RULE.getValue(key);
                if (rule != null) {
                    serverRules.add(rule);
                    initializeRuleValue(rule, serialized);
                }
            });
        }
        if (state != null) {
            state.setRulesLoaded(buildRuleModels());
        }
    }

    @Override
    public void onGamemasterPermissionChanged(boolean hasPermission) {
        if (!hasPermission && minecraft != null) {
            RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "gamerules-backdrop");
            minecraft.gui.setScreen(parentScreen);
            if (minecraft.gui.screen() instanceof HasGamemasterPermissionReaction reaction) {
                reaction.onGamemasterPermissionChanged(false);
            }
        }
    }

    @Override
    public void onClose() {
        if (state != null) {
            state.invokeCancelOrBack();
        } else {
            discardAndClose();
        }
    }

    @Override
    public void repositionElements() {
        // Resize recalculation is handled automatically inside RodelScreenHost.render(...).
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
            () -> "RodelInWorldGameRulesScreen · rules=" + serverRules.size() + " · pending=" + countPendingChanges(),
            (w, h) -> InWorldGameRulesView.compose(state, w, h)
        );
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
        if (state == null) {
            return;
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box rebuilt = InWorldGameRulesView.compose(state, w, h);
        host.setTree(rebuilt);
    }

    private <T> void initializeRuleValue(GameRule<T> rule, String serialized) {
        rule.deserialize(serialized).result().ifPresent(val -> {
            initialServerValues.set(rule, val);
            gameRules.set(rule, val, null);
        });
    }

    private int countPendingChanges() {
        int count = 0;
        for (GameRule<?> rule : initialServerValues.keySet()) {
            if (hasRuleChanged(rule)) {
                count++;
            }
        }
        return count;
    }

    private <T> boolean hasRuleChanged(GameRule<T> rule) {
        T current = gameRules.get(rule);
        T initial = initialServerValues.get(rule);
        return !Objects.equals(current, initial);
    }

    private void revertAllPendingChanges() {
        playClickSound();
        for (GameRule<?> rule : initialServerValues.keySet()) {
            revertSingleRule(rule);
        }
    }

    private <T> void revertSingleRule(GameRule<T> rule) {
        T initial = initialServerValues.get(rule);
        if (initial != null) {
            gameRules.set(rule, initial, null);
        }
    }

    private void applyAndClose() {
        playClickSound();
        List<ServerboundSetGameRulePacket.Entry> entries = new ArrayList<>();
        for (GameRule<?> rule : initialServerValues.keySet()) {
            collectChangedEntry(rule, entries);
        }
        if (!entries.isEmpty() && packetListener != null) {
            packetListener.send(new ServerboundSetGameRulePacket(entries));
        }
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "gamerules-backdrop");
        closeAndApplyChanges();
    }

    private <T> void collectChangedEntry(GameRule<T> rule, List<ServerboundSetGameRulePacket.Entry> out) {
        if (!hasRuleChanged(rule)) {
            return;
        }
        T current = gameRules.get(rule);
        BuiltInRegistries.GAME_RULE.getResourceKey(rule).ifPresent(key ->
            out.add(new ServerboundSetGameRulePacket.Entry(key, rule.serialize(current)))
        );
    }

    private void discardAndClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "gamerules-backdrop");
        closeAndDiscardChanges();
    }

    private List<GameRuleEntryModel> buildRuleModels() {
        String invalidIntMessage = tr("rodel_ui.create_world.rules.invalid_integer");
        List<GameRuleCategory> categoryOrder = List.of(
            GameRuleCategory.PLAYER,
            GameRuleCategory.MOBS,
            GameRuleCategory.SPAWNING,
            GameRuleCategory.DROPS,
            GameRuleCategory.UPDATES,
            GameRuleCategory.CHAT,
            GameRuleCategory.MISC
        );
        List<GameRule<?>> sorted = new ArrayList<>(serverRules);
        sorted.sort(
            Comparator.comparingInt((GameRule<?> r) -> {
                int idx = categoryOrder.indexOf(r.category());
                return idx >= 0 ? idx : categoryOrder.size();
            })
                .thenComparing(GameRule::id)
        );

        List<GameRuleEntryModel> entries = new ArrayList<>(sorted.size());
        for (GameRule<?> raw : sorted) {
            String id = raw.id();
            String catId = raw.category().id().toString();
            String catLabel = raw.category().label().getString();
            String descKey = raw.getDescriptionId();
            String title = tr(descKey);
            String descTextKey = descKey + ".description";
            String desc = Language.getInstance().has(descTextKey) ? tr(descTextKey) : null;
            String keywords = id + " " + descKey + " " + catLabel + " " + title + (desc != null ? (" " + desc) : "");

            if (raw.gameRuleType() == GameRuleType.BOOL) {
                @SuppressWarnings("unchecked")
                GameRule<Boolean> boolRule = (GameRule<Boolean>) raw;
                boolean defVal = Boolean.TRUE.equals(boolRule.defaultValue());
                entries.add(GameRuleEntryModel.boolRule(
                    id,
                    catId,
                    catLabel,
                    title,
                    desc,
                    false,
                    defVal,
                    () -> Boolean.TRUE.equals(gameRules.get(boolRule)),
                    val -> gameRules.set(boolRule, val, null),
                    () -> Objects.equals(gameRules.get(boolRule), initialServerValues.get(boolRule)),
                    () -> revertSingleRule(boolRule),
                    keywords
                ));
            } else if (raw.gameRuleType() == GameRuleType.INT) {
                @SuppressWarnings("unchecked")
                GameRule<Integer> intRule = (GameRule<Integer>) raw;
                int defVal = intRule.defaultValue() != null ? intRule.defaultValue() : 0;
                entries.add(GameRuleEntryModel.intRule(
                    id,
                    catId,
                    catLabel,
                    title,
                    desc,
                    false,
                    defVal,
                    () -> String.valueOf(gameRules.get(intRule)),
                    text -> {
                        if (text == null || text.isBlank()) {
                            return invalidIntMessage;
                        }
                        return intRule.deserialize(text.trim()).isSuccess() ? null : invalidIntMessage;
                    },
                    text -> intRule.deserialize(text.trim()).result().ifPresent(parsed ->
                        gameRules.set(intRule, parsed, null)
                    ),
                    () -> Objects.equals(gameRules.get(intRule), initialServerValues.get(intRule)),
                    () -> revertSingleRule(intRule),
                    keywords
                ));
            }
        }
        return List.copyOf(entries);
    }

    private static InWorldGameRulesStrings buildStrings() {
        return new InWorldGameRulesStrings(
            tr("rodel_ui.gamerules.eyebrow"),
            tr("editGamerule.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_CANCEL.getString(),
            CommonComponents.GUI_DONE.getString(),
            CommonComponents.OPTION_ON.getString(),
            CommonComponents.OPTION_OFF.getString(),
            tr("rodel_ui.create_world.rules.all_categories"),
            tr("rodel_ui.settings.combo.filter_placeholder"),
            tr("rodel_ui.create_world.rules.filter_placeholder"),
            tr("rodel_ui.gamerules.revert_pending"),
            tr("rodel_ui.gamerules.revert_tooltip"),
            tr("rodel_ui.create_world.rules.modified"),
            tr("rodel_ui.create_world.rules.default_format"),
            tr("rodel_ui.create_world.rules.invalid_integer"),
            tr("rodel_ui.gamerules.status.loading"),
            tr("rodel_ui.gamerules.status.clean"),
            tr("rodel_ui.gamerules.status.pending"),
            tr("rodel_ui.gamerules.status.invalid"),
            tr("rodel_ui.create_world.rules.no_results.title"),
            tr("rodel_ui.create_world.rules.no_results.desc"),
            tr("rodel_ui.create_world.rules.clear_filter"),
            tr("editGamerule.inGame.discardChanges.title"),
            tr("editGamerule.inGame.discardChanges.message"),
            tr("rodel_ui.gamerules.discard.confirm"),
            tr("rodel_ui.gamerules.discard.cancel")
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
