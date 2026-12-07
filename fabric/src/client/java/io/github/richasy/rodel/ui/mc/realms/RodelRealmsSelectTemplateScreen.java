package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.WorldTemplate;
import com.mojang.realmsclient.gui.screens.RealmsSelectWorldTemplateScreen;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import io.github.richasy.rodel.ui.screens.realms.RealmsTemplatesState;
import io.github.richasy.rodel.ui.screens.realms.RealmsTemplatesView;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Rodel adapter for {@link RealmsSelectWorldTemplateScreen}, polling the vanilla
 * {@code worldTemplateList} populated by its constructor without triggering duplicate pagination.
 */
public final class RodelRealmsSelectTemplateScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsSelectWorldTemplateScreen vanilla;
    private final @Nullable Screen parentScreen;
    private final Map<String, WorldTemplate> templateMap = new LinkedHashMap<>();
    private @Nullable RealmsTemplatesState state;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;
    private int lastKnownCount = -1;

    public RodelRealmsSelectTemplateScreen(RealmsSelectWorldTemplateScreen vanilla, @Nullable Screen previous) {
        super(vanilla.getTitle(), previous);
        this.vanilla = vanilla;
        this.parentScreen = previous;
    }

    public static RodelRealmsSelectTemplateScreen fromVanilla(RealmsSelectWorldTemplateScreen vanilla, @Nullable Screen previous) {
        return new RodelRealmsSelectTemplateScreen(vanilla, previous);
    }

    public @Nullable RealmsTemplatesState state() { return state; }

    public void injectFixtureTemplates(List<WorldTemplate> items) {
        this.fixtureOverride = true;
        pushTemplates(items);
    }

    @Override
    protected void init() {
        if (state == null) {
            String sub = vanilla.subtitle != null
                ? vanilla.subtitle.stream().map(Component::getString).collect(Collectors.joining(" "))
                : "";
            state = new RealmsTemplatesState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.templates.eyebrow"),
                getTitle().getString(),
                sub,
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("rodel_ui.realms.templates.search_placeholder"),
                RodelRealmsHostHelper.tr("mco.template.button.select"),
                CommonComponents.GUI_CANCEL.getString(),
                RodelRealmsHostHelper.tr("rodel_ui.realms.templates.load_more"),
                RodelRealmsHostHelper.tr("mco.template.button.publisher"),
                RodelRealmsHostHelper.tr("mco.template.button.trailer"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.no_matches.title")
            );
            state.setOnCancel(this::onClose);
            state.setOnSelectConfirm(id -> {
                WorldTemplate chosen = templateMap.get(id);
                if (chosen != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    vanilla.callback.accept(chosen);
                }
            });
            state.setOnOpenUrl(url -> {
                if (minecraft != null) {
                    try {
                        ConfirmLinkScreen.confirmLinkNow(this, java.net.URI.create(url));
                    } catch (IllegalArgumentException ignored) {}
                }
            });
            if (!fixtureOverride && vanilla.worldTemplateList != null) {
                pushTemplates(vanilla.worldTemplateList.getTemplates());
            }
        }
        super.init();
    }

    @Override
    public void tick() {
        super.tick();
        if (!fixtureOverride && vanilla.worldTemplateList != null) {
            List<WorldTemplate> list = vanilla.worldTemplateList.getTemplates();
            if (list.size() != lastKnownCount) {
                lastKnownCount = list.size();
                pushTemplates(list);
            }
        }
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsTemplatesView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsTemplatesView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsTemplatesView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        vanilla.callback.accept(null);
    }

    private void pushTemplates(List<WorldTemplate> items) {
        if (state == null) return;
        templateMap.clear();
        List<RealmsModels.TemplateItem> out = new ArrayList<>(items.size());
        for (WorldTemplate t : items) {
            templateMap.put(t.id(), t);
            out.add(new RealmsModels.TemplateItem(
                t.id(),
                t.name(),
                t.author(),
                t.version(),
                t.recommendedPlayers(),
                t.link() != null ? t.link().toString() : null,
                t.trailer() != null ? t.trailer().toString() : null
            ));
        }
        state.updateTemplates(out, false);
    }
}
