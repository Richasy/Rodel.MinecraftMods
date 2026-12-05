package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsState;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsState.PermissionEntry;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsState.RestrictionEntry;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsStrings;
import io.github.richasy.rodel.ui.screens.pause.RestrictionsView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.RestrictionsScreen;
import net.minecraft.client.multiplayer.chat.ChatAbilities;
import net.minecraft.client.multiplayer.chat.ChatRestriction;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Thin Minecraft 26.3 Fabric client adapter replacing vanilla {@link RestrictionsScreen}
 * with the split-centered Living Game UI Restrictions Inspector.
 */
public final class RodelRestrictionsScreen extends RodelBackdropScreen {
    private final Screen previousScreen;
    private final ChatAbilities chatAbilities;
    private RestrictionsState state;

    public RodelRestrictionsScreen(Screen previousScreen, ChatAbilities chatAbilities) {
        super(Component.translatable("restrictions_screen.title"), previousScreen);
        this.previousScreen = previousScreen;
        this.chatAbilities = chatAbilities != null ? chatAbilities : ChatAbilities.NO_RESTRICTIONS;
    }

    public static RodelRestrictionsScreen fromVanilla(RestrictionsScreen vanilla) {
        return new RodelRestrictionsScreen(vanilla.previousScreen, vanilla.chatAbilities);
    }

    public RestrictionsState state() {
        return state;
    }

    @Override
    protected void init() {
        state = buildState();
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState();
        }
        return RestrictionsView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        RestrictionsView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(previousScreen)
        );
    }

    @Override
    public void onClose() {
        playClickSound();
        handoffFullscreenBlurReturn(previousScreen, "restrictions-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(previousScreen);
        }
    }

    private RestrictionsState buildState() {
        List<RestrictionEntry> restrictionEntries = new ArrayList<>();
        chatAbilities.restrictions().forEach(restriction -> {
            String id = restriction.name().toLowerCase(Locale.ROOT).replace('_', '-');
            String desc = restriction.display().getString();
            ChatRestriction.Action action = restriction.action().orElse(null);
            if (action != null) {
                restrictionEntries.add(new RestrictionEntry(
                    id,
                    desc,
                    action.title().getString(),
                    () -> {
                        playClickSound();
                        if (minecraft != null) {
                            action.runnable().accept(minecraft, previousScreen);
                        }
                    }
                ));
            } else {
                restrictionEntries.add(new RestrictionEntry(id, desc, null, null));
            }
        });

        List<PermissionEntry> permissionEntries = List.of(
            permissionEntry(Permissions.CHAT_SEND_MESSAGES, "send_messages"),
            permissionEntry(Permissions.CHAT_SEND_COMMANDS, "send_commands"),
            permissionEntry(Permissions.CHAT_RECEIVE_SYSTEM_MESSAGES, "receive_system_messages"),
            permissionEntry(Permissions.CHAT_RECEIVE_PLAYER_MESSAGES, "receive_player_messages")
        );

        return new RestrictionsState(
            restrictionEntries,
            permissionEntries,
            this::onClose,
            buildStrings()
        );
    }

    private PermissionEntry permissionEntry(Permission permission, String key) {
        boolean allowed = chatAbilities.permissions().hasPermission(permission);
        String trKey = "restrictions_screen.permission." + key + (allowed ? ".allowed" : ".denied");
        return new PermissionEntry(key.replace('_', '-'), tr(trKey), allowed);
    }

    private static RestrictionsStrings buildStrings() {
        return new RestrictionsStrings(
            tr("rodel_ui.restrictions.eyebrow"),
            tr("restrictions_screen.title"),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_DONE.getString(),
            tr("rodel_ui.restrictions.section.active"),
            tr("rodel_ui.restrictions.section.active.subtitle"),
            tr("rodel_ui.restrictions.section.permissions"),
            tr("rodel_ui.restrictions.section.permissions.subtitle"),
            tr("rodel_ui.restrictions.clear.title"),
            tr("rodel_ui.restrictions.clear.desc"),
            tr("rodel_ui.restrictions.badge.allowed"),
            tr("rodel_ui.restrictions.badge.denied"),
            tr("rodel_ui.restrictions.status.all_clear"),
            tr("rodel_ui.restrictions.status.restricted")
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
