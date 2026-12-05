package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.system.StatusProgressState;
import io.github.richasy.rodel.ui.screens.system.StatusProgressView;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.network.chat.Component;

/**
 * Architectural status card replacing vanilla {@link GenericMessageScreen} (used for
 * "Saving world", "Reading world data", "Preparing Resources", etc.).
 */
public final class RodelGenericMessageScreen extends RodelBackdropScreen {
    private StatusProgressState state;

    public RodelGenericMessageScreen(Component title) {
        super(title);
    }

    public static RodelGenericMessageScreen fromVanilla(GenericMessageScreen vanilla) {
        return new RodelGenericMessageScreen(vanilla.getTitle());
    }

    public StatusProgressState state() {
        return state;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected boolean shouldNarrateNavigation() {
        return false;
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new StatusProgressState(
                IconId.SYNC,
                Component.translatable("rodel_ui.status.eyebrow.working").getString(),
                cleanCaption(getTitle().getString()),
                null,
                null,
                StatusProgressState.Mode.INDETERMINATE,
                0f,
                false,
                null,
                false,
                null,
                false,
                null
            );
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = new StatusProgressState(
                IconId.SYNC,
                Component.translatable("rodel_ui.status.eyebrow.working").getString(),
                cleanCaption(getTitle().getString()),
                null,
                null,
                StatusProgressState.Mode.INDETERMINATE,
                0f,
                false,
                null,
                false,
                null,
                false,
                null
            );
        }
        return StatusProgressView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        StatusProgressView.playEntrance(root, uiRoot().motion(), isHighContrast(), true);
    }
}
