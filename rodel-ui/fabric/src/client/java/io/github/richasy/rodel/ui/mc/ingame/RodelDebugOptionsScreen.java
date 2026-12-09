package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.DebugOptionsState;
import io.github.richasy.rodel.ui.screens.ingame.DebugOptionsState.DebugEntryItem;
import io.github.richasy.rodel.ui.screens.ingame.DebugOptionsState.EntryStatus;
import io.github.richasy.rodel.ui.screens.ingame.DebugOptionsState.ProfileOption;
import io.github.richasy.rodel.ui.screens.ingame.DebugOptionsView;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Rodel frosted architectural workbench extending MC 26.3's {@link DebugOptionsScreen} so
 * {@code KeyboardHandler} F3+F6 toggle-close and {@code RodelDebugHudController} suppression work
 * seamlessly while exposing searchable, categorized debug entry toggles and instant profiles.
 */
public final class RodelDebugOptionsScreen extends DebugOptionsScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final Comparator<Map.Entry<ResourceKey<DebugScreenEntry>, DebugScreenEntry>> ENTRY_ORDER =
        Comparator.<Map.Entry<ResourceKey<DebugScreenEntry>, DebugScreenEntry>>comparingDouble(
            e -> e.getValue().category().sortKey()
        ).thenComparing(e -> e.getKey().identifier());

    private final RodelScreenHost host = new RodelScreenHost();
    private @Nullable DebugOptionsState state;
    private @Nullable DebugOptionsView view;
    private long lastSyncedVersion = -1L;

    public RodelDebugOptionsScreen() {
        super();
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable DebugOptionsState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        DebugOptionsState.Strings strings = new DebugOptionsState.Strings(
            "F3 + F6",
            tr("debug.options.title"),
            tr("debug.options.warning"),
            tr("debug.options.search"),
            trOrFallback("rodel_ui.debug_options.filter.all", "All"),
            tr("debug.entry.always"),
            tr("debug.entry.overlay"),
            tr("options.off"),
            tr("debug.options.notAllowed.tooltip"),
            CommonComponents.GUI_DONE.getString(),
            trOrFallback("rodel_ui.debug_options.active_summary", "%d / %d active"),
            trOrFallback("rodel_ui.debug_options.empty.title", "No Matching Debug Entries"),
            trOrFallback("rodel_ui.debug_options.empty.desc", "Try a different search keyword or status filter.")
        );

        this.state = new DebugOptionsState(
            strings,
            captureProfiles(),
            captureEntries(),
            this::handleSelectProfile,
            this::handleEntryStatusChange,
            this::onClose
        );
        this.view = new DebugOptionsView(state);
        if (minecraft != null && minecraft.debugEntries != null) {
            this.lastSyncedVersion = minecraft.debugEntries.getCurrentlyEnabledVersion();
        }
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's UiRoot rather than vanilla's detached EditBox.
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically by RodelScreenHost.
    }

    @Override
    public void tick() {
        if (minecraft != null && minecraft.debugEntries != null && state != null && view != null) {
            long version = minecraft.debugEntries.getCurrentlyEnabledVersion();
            if (version != lastSyncedVersion) {
                lastSyncedVersion = version;
                state.updateSnapshot(captureProfiles(), captureEntries());
                view.refreshFromState();
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // World remains alive behind InGameFocusVeil + sealed frosted glass workbench.
    }

    @Override
    public void extractBlurredBackground(GuiGraphicsExtractor graphics) {
        // Rodel's own LocalBlur renders cleanly inside InGameOrnamentSlab.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelDebugOptionsScreen",
            null
        );
    }

    @Override
    public void onClose() {
        if (minecraft != null && minecraft.debugEntries != null) {
            minecraft.debugEntries.save();
        }
        playClick();
        super.onClose();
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
        return host.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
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

    private void handleSelectProfile(String profileId) {
        if (minecraft == null || minecraft.debugEntries == null) {
            return;
        }
        for (DebugScreenProfile profile : DebugScreenProfile.values()) {
            if (profile.getSerializedName().equals(profileId)) {
                playClick();
                minecraft.debugEntries.loadProfile(profile);
                minecraft.debugEntries.save();
                lastSyncedVersion = minecraft.debugEntries.getCurrentlyEnabledVersion();
                if (state != null && view != null) {
                    state.updateSnapshot(captureProfiles(), captureEntries());
                    view.refreshFromState();
                }
                return;
            }
        }
    }

    private void handleEntryStatusChange(String entryId, EntryStatus status) {
        if (minecraft == null || minecraft.debugEntries == null) {
            return;
        }
        Identifier id = Identifier.tryParse(entryId);
        if (id == null) {
            return;
        }
        ResourceKey<DebugScreenEntry> key = ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, id);
        playClick();
        minecraft.debugEntries.setStatus(key, toVanillaStatus(status));
        minecraft.debugEntries.save();
        lastSyncedVersion = minecraft.debugEntries.getCurrentlyEnabledVersion();
        if (state != null && view != null) {
            state.updateSnapshot(captureProfiles(), captureEntries());
            view.refreshFromState();
        }
    }

    private List<ProfileOption> captureProfiles() {
        List<ProfileOption> out = new ArrayList<>();
        for (DebugScreenProfile profile : DebugScreenProfile.values()) {
            boolean active = minecraft != null
                && minecraft.debugEntries != null
                && minecraft.debugEntries.isUsingProfile(profile);
            out.add(new ProfileOption(
                profile.getSerializedName(),
                Component.translatable(profile.translationKey()).getString(),
                active
            ));
        }
        return out;
    }

    private List<DebugEntryItem> captureEntries() {
        List<Map.Entry<ResourceKey<DebugScreenEntry>, DebugScreenEntry>> sorted = new ArrayList<>(
            BuiltInClientRegistries.DEBUG_SCREEN_ENTRY.entrySet()
        );
        sorted.sort(ENTRY_ORDER);
        boolean reduced = minecraft != null && minecraft.showOnlyReducedInfo();

        List<DebugEntryItem> out = new ArrayList<>(sorted.size());
        for (Map.Entry<ResourceKey<DebugScreenEntry>, DebugScreenEntry> entry : sorted) {
            ResourceKey<DebugScreenEntry> key = entry.getKey();
            Identifier id = key.identifier();
            DebugScreenEntry def = entry.getValue();
            DebugScreenEntryStatus st = minecraft != null && minecraft.debugEntries != null
                ? minecraft.debugEntries.getStatus(key)
                : DebugScreenEntryStatus.NEVER;
            out.add(new DebugEntryItem(
                id.toString(),
                id.getPath(),
                id.getNamespace(),
                def.category().label().getString(),
                def.category().label().getString(),
                fromVanillaStatus(st),
                def.isAllowed(reduced)
            ));
        }
        return out;
    }

    private static EntryStatus fromVanillaStatus(@Nullable DebugScreenEntryStatus status) {
        if (status == DebugScreenEntryStatus.ALWAYS_ON) {
            return EntryStatus.ALWAYS_ON;
        }
        if (status == DebugScreenEntryStatus.IN_OVERLAY) {
            return EntryStatus.IN_OVERLAY;
        }
        return EntryStatus.NEVER;
    }

    private static DebugScreenEntryStatus toVanillaStatus(EntryStatus status) {
        return switch (status) {
            case ALWAYS_ON -> DebugScreenEntryStatus.ALWAYS_ON;
            case IN_OVERLAY -> DebugScreenEntryStatus.IN_OVERLAY;
            case NEVER -> DebugScreenEntryStatus.NEVER;
        };
    }

    private void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
