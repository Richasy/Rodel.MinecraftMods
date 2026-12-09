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
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Standalone Rodel architectural route for {@link WorldCreationGameRulesScreen} extending the
 * vanilla screen to preserve {@code instanceof} contracts while reusing {@link InWorldGameRulesView}.
 */
public final class RodelWorldCreationGameRulesScreen extends WorldCreationGameRulesScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen parentScreen;
    private final Map<GameRule<?>, Object> initialSnapshot = new LinkedHashMap<>();

    private InWorldGameRulesState state;
    private boolean playedEntrance;

    public RodelWorldCreationGameRulesScreen(
        GameRules rules,
        Consumer<Optional<GameRules>> exitCallback,
        @Nullable Screen parentScreen
    ) {
        super(rules, exitCallback);
        this.parentScreen = parentScreen;
        captureInitialSnapshot(rules);
    }

    public static RodelWorldCreationGameRulesScreen fromVanilla(
        WorldCreationGameRulesScreen vanilla,
        @Nullable Screen currentScreen
    ) {
        return new RodelWorldCreationGameRulesScreen(vanilla.gameRules, vanilla.exitCallback, currentScreen);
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
                false,
                buildRuleModels(),
                this::countPendingChanges,
                () -> countPendingChanges() > 0,
                this::applyAndClose,
                this::discardAndClose,
                this::revertAllChanges,
                buildStrings()
            );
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
    }

    @Override
    protected void initContent() {
        // Bypass vanilla widget creation completely.
    }

    @Override
    protected void setInitialFocus() {
        // Focus is managed by RodelScreenHost.
    }

    @Override
    protected void repositionElements() {
        // Resize recalculation is handled by RodelScreenHost.render(...).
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
        if (state == null) {
            init();
        }
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelWorldCreationGameRulesScreen · rules=" + initialSnapshot.size() + " · pending=" + countPendingChanges(),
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
        return host.keyReleased(event) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event) || super.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event) || super.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput() || super.capturesInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private void captureInitialSnapshot(GameRules rules) {
        if (rules == null) {
            return;
        }
        for (GameRule<?> rule : rules.availableRules().toList()) {
            Object val = rules.get(rule);
            if (val != null) {
                initialSnapshot.put(rule, val);
            }
        }
    }

    private int countPendingChanges() {
        int count = 0;
        for (Map.Entry<GameRule<?>, Object> entry : initialSnapshot.entrySet()) {
            if (!Objects.equals(gameRules.get(entry.getKey()), entry.getValue())) {
                count++;
            }
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private <T> void restoreRule(GameRule<T> rule) {
        Object original = initialSnapshot.get(rule);
        if (original != null) {
            gameRules.set(rule, (T) original, null);
        } else if (rule.defaultValue() != null) {
            gameRules.set(rule, rule.defaultValue(), null);
        }
    }

    private void revertAllChanges() {
        playClickSound();
        for (GameRule<?> rule : initialSnapshot.keySet()) {
            restoreRule(rule);
        }
        if (state != null) {
            for (GameRule<?> rule : initialSnapshot.keySet()) {
                state.setRuleInvalid(rule.id(), false);
            }
            state.syncView();
        }
    }

    private void applyAndClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "gamerules-backdrop");
        closeAndApplyChanges();
    }

    private void discardAndClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), parentScreen, "gamerules-backdrop");
        closeAndDiscardChanges();
    }

    private List<GameRuleEntryModel> buildRuleModels() {
        List<GameRule<?>> rawRules = gameRules != null ? gameRules.availableRules().toList() : List.of();
        List<GameRuleCategory> categoryOrder = List.of(
            GameRuleCategory.PLAYER,
            GameRuleCategory.MOBS,
            GameRuleCategory.SPAWNING,
            GameRuleCategory.DROPS,
            GameRuleCategory.UPDATES,
            GameRuleCategory.CHAT,
            GameRuleCategory.MISC
        );

        List<GameRule<?>> sorted = new ArrayList<>(rawRules);
        sorted.sort(Comparator
            .<GameRule<?>>comparingInt(r -> {
                int idx = categoryOrder.indexOf(r.category());
                return idx >= 0 ? idx : categoryOrder.size();
            })
            .thenComparing(r -> r.category().id().toString())
            .thenComparing(r -> tr(r.getDescriptionId()))
        );

        String invalidIntMessage = tr("rodel_ui.create_world.rules.invalid_integer");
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
                    () -> Objects.equals(gameRules.get(boolRule), initialSnapshot.get(boolRule)),
                    () -> restoreRule(boolRule),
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
                    () -> Objects.equals(gameRules.get(intRule), initialSnapshot.get(intRule)),
                    () -> restoreRule(intRule),
                    keywords
                ));
            }
        }
        return List.copyOf(entries);
    }

    private static InWorldGameRulesStrings buildStrings() {
        return new InWorldGameRulesStrings(
            tr("rodel_ui.gamerules.create.eyebrow"),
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
