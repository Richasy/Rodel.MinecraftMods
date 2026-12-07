package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.gui.screens.RealmsCreateRealmScreen;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsFormDialogState;
import io.github.richasy.rodel.ui.screens.realms.RealmsFormDialogView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Rodel adapter for {@link RealmsCreateRealmScreen}.
 */
public final class RodelRealmsCreateRealmScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsCreateRealmScreen vanilla;
    private final RealmsMainScreen parentScreen;
    private @Nullable RealmsFormDialogState state;
    private boolean shortcutsRegistered;

    public RodelRealmsCreateRealmScreen(RealmsCreateRealmScreen vanilla) {
        super(Component.translatable("mco.selectServer.create"), vanilla.lastScreen);
        this.vanilla = vanilla;
        this.parentScreen = vanilla.lastScreen;
    }

    public static RodelRealmsCreateRealmScreen fromVanilla(RealmsCreateRealmScreen vanilla) {
        return new RodelRealmsCreateRealmScreen(vanilla);
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new RealmsFormDialogState(
                IconId.CROWN,
                RodelRealmsHostHelper.tr("rodel_ui.realms.eyebrow"),
                RodelRealmsHostHelper.tr("mco.selectServer.create"),
                RodelRealmsHostHelper.tr("mco.selectServer.create.subtitle"),
                List.of(
                    new RealmsModels.FormField(
                        "name",
                        RodelRealmsHostHelper.tr("mco.configure.world.name"),
                        RodelRealmsHostHelper.tr("mco.configure.world.name"),
                        "",
                        true,
                        32
                    ),
                    new RealmsModels.FormField(
                        "description",
                        RodelRealmsHostHelper.tr("mco.configure.world.description"),
                        RodelRealmsHostHelper.tr("mco.configure.world.description"),
                        "",
                        false,
                        32
                    )
                ),
                RodelRealmsHostHelper.tr("mco.selectServer.create"),
                CommonComponents.GUI_CANCEL.getString()
            );
            state.setOnCancel(this::onClose);
            state.setOnSubmit(values -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (minecraft != null) {
                    EditBox nameBox = new EditBox(font, 0, 0, 200, 20, Component.empty());
                    nameBox.setValue(values.getOrDefault("name", "").trim());
                    EditBox descBox = new EditBox(font, 0, 0, 200, 20, Component.empty());
                    descBox.setValue(values.getOrDefault("description", "").trim());
                    vanilla.nameBox = nameBox;
                    vanilla.descriptionBox = descBox;
                }
                if (vanilla.createWorldRunnable != null) {
                    vanilla.createWorldRunnable.run();
                }
            });
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsFormDialogView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsFormDialogView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsFormDialogView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-form-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }
}
