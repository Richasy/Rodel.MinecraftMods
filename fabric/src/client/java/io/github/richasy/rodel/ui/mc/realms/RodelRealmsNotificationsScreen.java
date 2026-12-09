package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.FullscreenFrostedScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.realms.RealmsNotificationsState;
import io.github.richasy.rodel.ui.screens.realms.RealmsNotificationsView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import org.jspecify.annotations.Nullable;

/**
 * Standalone Rodel route for {@link RealmsNotificationsScreen}.
 */
public final class RodelRealmsNotificationsScreen extends RealmsNotificationsScreen implements FullscreenFrostedScreen, RodelRealmsScreenMarker {
    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen parentScreen;
    private @Nullable RealmsNotificationsState state;
    private boolean playedEntrance;
    private boolean shortcutsRegistered;

    public RodelRealmsNotificationsScreen(@Nullable Screen parentScreen) {
        super();
        this.parentScreen = parentScreen;
    }

    public static RodelRealmsNotificationsScreen fromVanilla(RealmsNotificationsScreen vanilla, @Nullable Screen currentScreen) {
        RodelRealmsNotificationsScreen screen = new RodelRealmsNotificationsScreen(currentScreen);
        screen.numberOfPendingInvites = vanilla.numberOfPendingInvites;
        return screen;
    }

    public UiRoot uiRoot() { return host.uiRoot(); }
    public @Nullable RealmsNotificationsState state() { return state; }

    public void injectFixtureData(int invites, boolean news, boolean unseen, boolean trial) {
        if (state != null) {
            state.update(invites, news, unseen, trial);
        }
    }

    @Override
    public void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = new RealmsNotificationsState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.eyebrow"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.title"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.unseen"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.news"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.invites"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.trial"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.notifications.none"),
                RodelRealmsHostHelper.tr("menu.online"),
                CommonComponents.GUI_BACK.getString()
            );
            state.setOnBack(this::onClose);
            state.setOnOpenRealms(() -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (minecraft != null) {
                    minecraft.gui.setScreen(new RealmsMainScreen(parentScreen));
                }
            });
            state.update(numberOfPendingInvites, hasUnreadNews, hasUnseenNotifications, trialAvailable);
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = RealmsNotificationsView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, RodelRealmsHostHelper.preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            RealmsNotificationsView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            RealmsNotificationsView.playEntrance(
                tree,
                host.uiRoot().motion(),
                RodelRealmsHostHelper.isHighContrast(minecraft),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(parentScreen)
            );
        }
    }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        RodelRealmsHostHelper.extractLivingBackdrop(
            minecraft, host, graphics, width, height, mouseX, mouseY, () -> extractPanorama(graphics)
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (state == null) init();
        RealmsNotificationsState cur = state;
        host.render(minecraft, font, graphics, width, height, mouseX, mouseY,
            RodelRealmsHostHelper.preferredThemeMode(),
            () -> "RodelRealmsNotificationsScreen",
            (w, h) -> RealmsNotificationsView.compose(cur, w, h));
    }

    @Override
    public void clearFocus() { host.clearFocus(); super.clearFocus(); }
    @Override
    public void removed() { host.onRemoved(minecraft); super.removed(); }
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return host.mouseClicked(event); }
    @Override
    public boolean mouseReleased(MouseButtonEvent event) { return host.mouseReleased(event); }
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return host.mouseDragged(event); }
    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) { return host.mouseScrolled(mx, my, sx, sy); }
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) return true;
        if (event.isEscape()) { onClose(); return true; }
        return false;
    }
    @Override
    public boolean keyReleased(KeyEvent event) { return host.keyReleased(event) || super.keyReleased(event); }
    @Override
    public boolean charTyped(CharacterEvent event) { return host.charTyped(event) || super.charTyped(event); }
    @Override
    public boolean preeditUpdated(PreeditEvent event) { return host.preeditUpdated(event) || super.preeditUpdated(event); }
}
