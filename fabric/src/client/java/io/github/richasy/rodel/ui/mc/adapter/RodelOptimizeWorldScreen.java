package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.datafixers.DataFixer;
import com.mojang.serialization.Dynamic;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.worlds.OptimizeWorldState;
import io.github.richasy.rodel.ui.screens.worlds.OptimizeWorldStrings;
import io.github.richasy.rodel.ui.screens.worlds.OptimizeWorldView;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.worldupdate.WorldUpgrader;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.WorldData;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link OptimizeWorldScreen} with the
 * frosted Rodel UI World Optimization progress screen backed directly by {@link WorldUpgrader}.
 */
public final class RodelOptimizeWorldScreen extends RodelBackdropScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private final BooleanConsumer callback;
    private final WorldUpgrader upgrader;
    private final boolean preserveBackdropCurtain;

    private OptimizeWorldState state;
    private boolean finishedSignaled;
    private boolean upgraderClosed;

    private RodelOptimizeWorldScreen(
        Component title,
        BooleanConsumer callback,
        WorldUpgrader upgrader,
        boolean preserveBackdropCurtain
    ) {
        super(title);
        this.callback = callback != null ? callback : ok -> {};
        this.upgrader = upgrader;
        this.preserveBackdropCurtain = preserveBackdropCurtain;
    }

    public static @Nullable RodelOptimizeWorldScreen create(
        Minecraft minecraft,
        BooleanConsumer callback,
        DataFixer dataFixer,
        LevelStorageSource.LevelStorageAccess levelAccess,
        boolean eraseCache,
        boolean preserveBackdropCurtain
    ) {
        try {
            WorldOpenFlows flows = minecraft.createWorldOpenFlows();
            PackRepository packRepository = ServerPacksSource.createPackRepository(levelAccess);
            Dynamic<?> rawTag = levelAccess.getUnfixedDataTagWithFallback();
            int dataVersion = NbtUtils.getDataVersion(rawTag);
            if (DataFixers.getFileFixer().requiresFileFixing(dataVersion)) {
                throw new IllegalStateException("Cannot optimize world before file fixing");
            }
            Dynamic<?> updatedTag = DataFixTypes.LEVEL.updateToCurrentVersion(
                DataFixers.getDataFixer(),
                rawTag,
                dataVersion
            );
            try (WorldStem stem = flows.loadWorldStem(levelAccess, updatedTag, false, packRepository)) {
                WorldData worldData = stem.worldDataAndGenSettings().data();
                RegistryAccess.Frozen registries = stem.registries().compositeAccess();
                levelAccess.saveDataTag(worldData);
                Component screenTitle = Component.translatable(
                    "optimizeWorld.title",
                    worldData.getLevelSettings().levelName()
                );
                WorldUpgrader upgrader = new WorldUpgrader(levelAccess, dataFixer, registries, eraseCache, false);
                return new RodelOptimizeWorldScreen(screenTitle, callback, upgrader, preserveBackdropCurtain);
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to load datapacks, cannot optimize world", e);
            return null;
        }
    }

    public static RodelOptimizeWorldScreen fromVanilla(OptimizeWorldScreen vanilla) {
        return new RodelOptimizeWorldScreen(
            vanilla.getTitle(),
            vanilla.callback,
            vanilla.upgrader,
            true
        );
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        if (state == null) {
            state = new OptimizeWorldState(
                upgrader.getStatus().getString(),
                this::cancelOptimization,
                buildStrings(getTitle().getString())
            );
        }
        super.init();
        syncUpgraderState();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = new OptimizeWorldState(
                upgrader.getStatus().getString(),
                this::cancelOptimization,
                buildStrings(getTitle().getString())
            );
        }
        return OptimizeWorldView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        OptimizeWorldView.playEntrance(root, uiRoot().motion(), isHighContrast(), preserveBackdropCurtain);
    }

    @Override
    public void tick() {
        super.tick();
        syncUpgraderState();
        if (!finishedSignaled && upgrader.isFinished()) {
            finishedSignaled = true;
            closeUpgraderOnce();
            callback.accept(true);
        }
    }

    @Override
    public void onClose() {
        cancelOptimization();
    }

    @Override
    public void removed() {
        closeUpgraderOnce();
        super.removed();
    }

    private void cancelOptimization() {
        if (finishedSignaled) {
            return;
        }
        finishedSignaled = true;
        playClickSound();
        closeUpgraderOnce();
        callback.accept(false);
    }

    private void closeUpgraderOnce() {
        if (upgraderClosed) {
            return;
        }
        upgraderClosed = true;
        upgrader.cancel();
        upgrader.close();
    }

    private void syncUpgraderState() {
        if (state == null) {
            return;
        }
        state.updateProgress(
            upgrader.getStatus().getString(),
            upgrader.getTotalProgress(),
            upgrader.getConverted(),
            upgrader.getSkipped(),
            upgrader.getTotalChunks(),
            upgrader.isFinished()
        );
    }

    private static OptimizeWorldStrings buildStrings(String title) {
        return new OptimizeWorldStrings(
            title,
            tr("rodel_ui.worlds.optimize.converted"),
            tr("rodel_ui.worlds.optimize.skipped"),
            tr("rodel_ui.worlds.optimize.total"),
            "%d / %d",
            "%d%%",
            CommonComponents.GUI_CANCEL.getString()
        );
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
