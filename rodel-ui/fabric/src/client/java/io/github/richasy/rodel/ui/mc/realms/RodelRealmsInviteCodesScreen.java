package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.dto.InviteCode;
import com.mojang.realmsclient.dto.InviteCodeList;
import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.gui.screens.configuration.RealmsConfigureWorldScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsEditInviteCodeScreen;
import com.mojang.realmsclient.gui.screens.configuration.RealmsInviteCodesScreen;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.FullscreenFrostedScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.realms.RealmsInviteCodesState;
import io.github.richasy.rodel.ui.screens.realms.RealmsInviteCodesView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Rodel adapter for {@link RealmsInviteCodesScreen}, extending the vanilla class so
 * {@code RealmsEditInviteCodeScreen} receives a valid typed parent instance.
 */
public final class RodelRealmsInviteCodesScreen extends RealmsInviteCodesScreen implements FullscreenFrostedScreen, RodelRealmsScreenMarker {
    private static final DateTimeFormatter EXP_FMT = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT);

    private final RodelScreenHost host = new RodelScreenHost();
    private final Map<String, InviteCode> codeMap = new LinkedHashMap<>();
    private @Nullable RealmsInviteCodesState state;
    private boolean playedEntrance;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;

    public RodelRealmsInviteCodesScreen(RealmsConfigureWorldScreen configureScreen, RealmsServer serverData) {
        super(configureScreen, serverData);
    }

    public static RodelRealmsInviteCodesScreen fromVanilla(RealmsInviteCodesScreen vanilla) {
        RealmsServer dummy = new RealmsServer();
        dummy.id = vanilla.realmId;
        RodelRealmsInviteCodesScreen screen = new RodelRealmsInviteCodesScreen(vanilla.configureScreen, dummy);
        if (vanilla.inviteCodes != null && !vanilla.inviteCodes.isEmpty()) {
            screen.inviteCodes = new ArrayList<>(vanilla.inviteCodes);
            screen.fetchedInviteCodes = vanilla.fetchedInviteCodes;
        }
        return screen;
    }

    public UiRoot uiRoot() { return host.uiRoot(); }
    public @Nullable RealmsInviteCodesState state() { return state; }

    public void injectFixtureCodes(List<InviteCode> items) {
        this.fixtureOverride = true;
        this.inviteCodes = new ArrayList<>(items);
        this.fetchedInviteCodes = true;
        pushCodes(false);
    }

    @Override
    public void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = new RealmsInviteCodesState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite.eyebrow"),
                RodelRealmsHostHelper.tr("mco.configure.world.buttons.invite_codes"),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("mco.configure.world.invite_codes.create"),
                RodelRealmsHostHelper.tr("mco.configure.world.invite_codes.copy"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite_codes.copied"),
                RodelRealmsHostHelper.tr("mco.configure.world.invite_codes.edit"),
                RodelRealmsHostHelper.tr("mco.configure.world.invite_codes.delete"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite_codes.active"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite_codes.inactive"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.invite_codes.empty"),
                RodelRealmsHostHelper.tr("mco.selectServer.loading")
            );
            state.setOnBack(this::onClose);
            state.setOnCreate(() -> {
                if (minecraft != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    minecraft.gui.setScreen(new RealmsEditInviteCodeScreen(this, realmId, null));
                }
            });
            state.setOnCopy(code -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (minecraft != null && minecraft.keyboardHandler != null) {
                    minecraft.keyboardHandler.setClipboard(code);
                }
            });
            state.setOnEdit(code -> {
                InviteCode item = codeMap.get(code);
                if (item != null && minecraft != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    minecraft.gui.setScreen(new RealmsEditInviteCodeScreen(this, realmId, item));
                }
            });
            state.setOnDelete(code -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                codeMap.remove(code);
                if (inviteCodes != null) {
                    inviteCodes.removeIf(c -> code.equals(c.code()));
                }
                pushCodes(false);
                if (!fixtureOverride) {
                    CompletableFuture.runAsync(() -> {
                        try {
                            RealmsClient.getOrCreate().deleteInviteCode(code);
                        } catch (Exception ignored) {}
                    }, Util.ioPool());
                }
            });
            if (fixtureOverride || fetchedInviteCodes) {
                pushCodes(false);
            } else {
                loadAsync();
            }
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = RealmsInviteCodesView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, RodelRealmsHostHelper.preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            RealmsInviteCodesView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            RealmsInviteCodesView.playEntrance(
                tree,
                host.uiRoot().motion(),
                RodelRealmsHostHelper.isHighContrast(minecraft),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(configureScreen)
            );
        }
    }

    @Override
    protected void repositionElements() {}
    @Override
    protected void setInitialFocus() {}

    @Override
    protected boolean shouldRenderListBackgroundAndSeparators() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return getTitle();
    }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), configureScreen, "realms-codes-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(configureScreen);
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
        RealmsInviteCodesState cur = state;
        host.render(minecraft, font, graphics, width, height, mouseX, mouseY,
            RodelRealmsHostHelper.preferredThemeMode(),
            () -> "RodelRealmsInviteCodesScreen · count=" + codeMap.size(),
            (w, h) -> RealmsInviteCodesView.compose(cur, w, h));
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

    private void loadAsync() {
        CompletableFuture.supplyAsync(() -> {
            try {
                InviteCodeList list = RealmsClient.getOrCreate().inviteCodes(realmId);
                return list != null && list.inviteCodes() != null ? list.inviteCodes() : List.<InviteCode>of();
            } catch (Exception e) {
                return List.<InviteCode>of();
            }
        }, Util.ioPool()).thenAcceptAsync(items -> {
            this.inviteCodes = new ArrayList<>(items);
            this.fetchedInviteCodes = true;
            pushCodes(false);
        }, runnable -> {
            if (minecraft != null) minecraft.execute(runnable);
        });
    }

    private void pushCodes(boolean isLoading) {
        if (state == null) return;
        codeMap.clear();
        List<RealmsModels.InviteCodeItem> out = new ArrayList<>();
        if (inviteCodes != null) {
            for (InviteCode c : inviteCodes) {
                codeMap.put(c.code(), c);
                String exp = c.expirationDate() != null
                    ? EXP_FMT.format(c.expirationDate().atZone(ZoneId.systemDefault()))
                    : RodelRealmsHostHelper.tr("mco.configure.world.invite_codes.expiration.never");
                out.add(new RealmsModels.InviteCodeItem(c.code(), c.enabled(), exp));
            }
        }
        state.updateCodes(out, isLoading);
    }
}
