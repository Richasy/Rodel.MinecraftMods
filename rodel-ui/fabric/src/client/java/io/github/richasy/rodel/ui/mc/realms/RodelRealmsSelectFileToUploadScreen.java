package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.gui.screens.RealmsResetWorldScreen;
import com.mojang.realmsclient.gui.screens.RealmsSelectFileToUploadScreen;
import com.mojang.realmsclient.gui.screens.RealmsUploadScreen;
import com.mojang.realmsclient.util.task.RealmCreationTask;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import io.github.richasy.rodel.ui.screens.realms.RealmsUploadSelectState;
import io.github.richasy.rodel.ui.screens.realms.RealmsUploadSelectView;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.level.storage.LevelSummary;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel adapter for {@link RealmsSelectFileToUploadScreen}.
 */
public final class RodelRealmsSelectFileToUploadScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final @Nullable RealmCreationTask realmCreationTask;
    private final RealmsResetWorldScreen parentScreen;
    private final long realmId;
    private final int slotId;
    private final Map<String, LevelSummary> summaryMap = new LinkedHashMap<>();
    private @Nullable RealmsUploadSelectState state;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;

    public RodelRealmsSelectFileToUploadScreen(
        @Nullable RealmCreationTask realmCreationTask,
        long realmId,
        int slotId,
        RealmsResetWorldScreen lastScreen
    ) {
        super(RealmsSelectFileToUploadScreen.TITLE, lastScreen);
        this.realmCreationTask = realmCreationTask;
        this.realmId = realmId;
        this.slotId = slotId;
        this.parentScreen = lastScreen;
    }

    public static RodelRealmsSelectFileToUploadScreen fromVanilla(RealmsSelectFileToUploadScreen vanilla) {
        return new RodelRealmsSelectFileToUploadScreen(
            vanilla.realmCreationTask,
            vanilla.realmId,
            vanilla.slotId,
            vanilla.lastScreen
        );
    }

    public @Nullable RealmsUploadSelectState state() { return state; }

    public void injectFixtureWorlds(List<RealmsModels.UploadWorldItem> items) {
        this.fixtureOverride = true;
        if (state != null) {
            state.updateWorlds(items);
        }
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new RealmsUploadSelectState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.upload.eyebrow"),
                RealmsSelectFileToUploadScreen.TITLE.getString(),
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("rodel_ui.realms.upload.search_placeholder"),
                RodelRealmsHostHelper.tr("mco.upload.button.name"),
                CommonComponents.GUI_CANCEL.getString(),
                RodelRealmsHostHelper.tr("rodel_ui.realms.badge.hardcore"),
                RodelRealmsHostHelper.tr("mco.compatibility.incompatible.popup.title"),
                RodelRealmsHostHelper.tr("rodel_ui.realms.no_matches.title")
            );
            state.setOnCancel(this::onClose);
            state.setOnUpload(levelId -> {
                LevelSummary summary = summaryMap.get(levelId);
                if (summary != null && minecraft != null) {
                    RodelRealmsHostHelper.playClickSound(minecraft);
                    minecraft.gui.setScreen(new RealmsUploadScreen(realmCreationTask, realmId, slotId, parentScreen, summary));
                }
            });
            if (!fixtureOverride) {
                loadLocalWorlds();
            }
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsUploadSelectView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsUploadSelectView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsUploadSelectView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(parentScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(parentScreen, "realms-upload-select-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void loadLocalWorlds() {
        if (minecraft == null || state == null) return;
        try {
            var levelSource = minecraft.getLevelSource();
            var candidates = levelSource.findLevelCandidates();
            levelSource.loadLevelSummaries(candidates).thenAcceptAsync(list -> {
                summaryMap.clear();
                List<RealmsModels.UploadWorldItem> out = new ArrayList<>();
                for (LevelSummary ls : list) {
                    summaryMap.put(ls.getLevelId(), ls);
                    boolean incompat = !ls.canUpload();
                    out.add(new RealmsModels.UploadWorldItem(
                        ls.getLevelId(),
                        ls.getLevelName(),
                        ls.getInfo().getString(),
                        ls.isHardcore(),
                        incompat
                    ));
                }
                if (state != null) {
                    state.updateWorlds(out);
                }
            }, runnable -> minecraft.execute(runnable));
        } catch (Exception ignored) {
        }
    }
}
