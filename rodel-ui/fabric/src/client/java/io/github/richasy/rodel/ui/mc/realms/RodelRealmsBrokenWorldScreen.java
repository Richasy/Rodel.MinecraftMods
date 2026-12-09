package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.dto.RealmsSlot;
import com.mojang.realmsclient.gui.screens.RealmsBrokenWorldScreen;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.screens.realms.RealmsBrokenWorldState;
import io.github.richasy.rodel.ui.screens.realms.RealmsBrokenWorldView;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Rodel adapter for {@link RealmsBrokenWorldScreen}.
 */
public final class RodelRealmsBrokenWorldScreen extends RodelBackdropScreen implements RodelRealmsScreenMarker {
    private final RealmsBrokenWorldScreen vanilla;
    private @Nullable RealmsBrokenWorldState state;
    private boolean shortcutsRegistered;
    private boolean fixtureOverride;

    public RodelRealmsBrokenWorldScreen(RealmsBrokenWorldScreen vanilla) {
        super(Component.translatable("mco.brokenworld.title"), vanilla.lastScreen);
        this.vanilla = vanilla;
    }

    public static RodelRealmsBrokenWorldScreen fromVanilla(RealmsBrokenWorldScreen vanilla) {
        return new RodelRealmsBrokenWorldScreen(vanilla);
    }

    public @Nullable RealmsBrokenWorldState state() { return state; }

    public void injectFixtureServer(RealmsServer server, List<Integer> downloadedSlots) {
        this.fixtureOverride = true;
        vanilla.serverData = server;
        vanilla.slotsThatHasBeenDownloaded.clear();
        vanilla.slotsThatHasBeenDownloaded.addAll(downloadedSlots);
        pushSlots();
    }

    @Override
    protected void init() {
        if (state == null) {
            String msg = vanilla.message != null
                ? Arrays.stream(vanilla.message).map(Component::getString).collect(Collectors.joining(" "))
                : RodelRealmsHostHelper.tr("mco.brokenworld.message.line1");
            state = new RealmsBrokenWorldState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.broken.eyebrow"),
                RodelRealmsHostHelper.tr("mco.brokenworld.title"),
                msg,
                CommonComponents.GUI_BACK.getString(),
                RodelRealmsHostHelper.tr("mco.brokenworld.download"),
                RodelRealmsHostHelper.tr("mco.brokenworld.play"),
                RodelRealmsHostHelper.tr("mco.brokenworld.downloaded"),
                RodelRealmsHostHelper.tr("mco.configure.world.slot.empty")
            );
            state.setOnBack(this::onClose);
            state.setOnDownloadSlot(slotId -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (!fixtureOverride) {
                    vanilla.downloadWorld(slotId);
                }
            });
            state.setOnPlaySlot(slotId -> {
                RodelRealmsHostHelper.playClickSound(minecraft);
                if (!fixtureOverride) {
                    vanilla.doSwitchOrReset();
                }
            });
            pushSlots();
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        return RealmsBrokenWorldView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered && state != null) {
            shortcutsRegistered = true;
            RealmsBrokenWorldView.registerShortcuts(uiRoot(), state);
        }
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RealmsBrokenWorldView.playEntrance(root, uiRoot().motion(), isHighContrast(), shouldPreserveBackdropCurtain(vanilla.lastScreen));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        handoffFullscreenBlurReturn(vanilla.lastScreen, "realms-broken-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(vanilla.lastScreen);
        }
    }

    private void pushSlots() {
        if (state == null || vanilla.serverData == null || vanilla.serverData.slots == null) return;
        List<RealmsModels.BrokenSlotItem> items = new ArrayList<>();
        for (Map.Entry<Integer, RealmsSlot> e : vanilla.serverData.slots.entrySet()) {
            int id = e.getKey();
            if (id > 3) continue;
            RealmsSlot s = e.getValue();
            items.add(new RealmsModels.BrokenSlotItem(
                id,
                s.options.getSlotName(id),
                s.options.empty,
                vanilla.slotsThatHasBeenDownloaded.contains(id),
                vanilla.serverData.activeSlot == id
            ));
        }
        state.updateSlots(items);
    }
}
