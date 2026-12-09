package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.gui.screens.RealmsJoinRealmWithCodeScreen;
import com.mojang.realmsclient.gui.screens.RealmsPdpScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import io.github.richasy.rodel.ui.screens.realms.RealmsPdpState;
import io.github.richasy.rodel.ui.screens.realms.RealmsPdpView;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Rodel sovereign showcase adapter for {@link RealmsPdpScreen}.
 */
public final class RodelRealmsPdpScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final @Nullable Screen parentScreen;
    private final boolean trialAvailable;
    private @Nullable RealmsPdpState state;
    private boolean shortcutsRegistered;

    public RodelRealmsPdpScreen(@Nullable Screen lastScreen, boolean trialAvailable) {
        super(Component.translatable("menu.online"), lastScreen);
        this.parentScreen = lastScreen;
        this.trialAvailable = trialAvailable;
    }

    public static RodelRealmsPdpScreen fromVanilla(RealmsPdpScreen vanilla) {
        return new RodelRealmsPdpScreen(vanilla.lastScreen, vanilla.trialAvailable);
    }

    @Override
    protected void init() {
        if (state == null) {
            List<RealmsModels.FeatureItem> features = List.of(
                new RealmsModels.FeatureItem(IconId.PEOPLE, RodelRealmsHostHelper.tr("mco.pdp.friends.title"), RodelRealmsHostHelper.tr("mco.pdp.friends.description")),
                new RealmsModels.FeatureItem(IconId.GAMEPAD, RodelRealmsHostHelper.tr("mco.pdp.minigames.title"), RodelRealmsHostHelper.tr("mco.pdp.minigames.description")),
                new RealmsModels.FeatureItem(IconId.BACKUP, RodelRealmsHostHelper.tr("mco.pdp.private.title"), RodelRealmsHostHelper.tr("mco.pdp.private.backups") + "   " + RodelRealmsHostHelper.tr("mco.pdp.private.easyToManage")),
                new RealmsModels.FeatureItem(IconId.SHIELD, RodelRealmsHostHelper.tr("rodel_ui.realms.pdp.private_slots.title"), RodelRealmsHostHelper.tr("mco.pdp.private.secure") + "   " + RodelRealmsHostHelper.tr("mco.pdp.private.worldSlots"))
            );
            state = new RealmsPdpState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.pdp.eyebrow"),
                RodelRealmsHostHelper.tr("menu.online"),
                RodelRealmsHostHelper.tr("mco.pdp.trial.title") + " — " + RodelRealmsHostHelper.tr("mco.pdp.trial.description"),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("rodel_ui.realms.pdp.features_heading"),
                trialAvailable ? RodelRealmsHostHelper.tr("mco.pdp.tryForFree") : RodelRealmsHostHelper.tr("mco.selectServer.purchase"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.learn_more"),
                RodelRealmsHostHelper.tr("mco.selectServer.joinCode"),
                trialAvailable,
                features
            );
            state.setOnBack(this::onClose);
            state.setOnPrimaryCta(() -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (minecraft != null) {
                    ConfirmLinkScreen.confirmLinkNow(this, trialAvailable ? CommonLinks.START_REALMS_TRIAL : CommonLinks.BUY_REALMS);
                }
            });
            state.setOnLearnMore(() -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (minecraft != null) {
                    ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.BUY_REALMS);
                }
            });
            state.setOnJoinCode(() -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (minecraft != null) {
                    minecraft.gui.setScreen(new RealmsJoinRealmWithCodeScreen(this, RealmsMainScreen::refreshServerList));
                }
            });
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsPdpView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsPdpView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsPdpView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-pdp-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }
}
