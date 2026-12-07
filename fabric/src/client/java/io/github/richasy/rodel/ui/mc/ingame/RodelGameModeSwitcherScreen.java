package io.github.richasy.rodel.ui.mc.ingame;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.GameModeSwitcherState;
import io.github.richasy.rodel.ui.screens.ingame.GameModeSwitcherState.ModeId;
import io.github.richasy.rodel.ui.screens.ingame.GameModeSwitcherView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundChangeGameModePacket;
import net.minecraft.server.commands.GameModeCommand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel floating frosted HUD replacement for MC 26.3's {@code F3+F4}
 * {@link GameModeSwitcherScreen}, extending it directly so {@code KeyboardHandler} and mod
 * {@code instanceof GameModeSwitcherScreen} checks work natively.
 */
public final class RodelGameModeSwitcherScreen extends GameModeSwitcherScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final ModeId[] ORDER = {
        ModeId.CREATIVE,
        ModeId.SURVIVAL,
        ModeId.ADVENTURE,
        ModeId.SPECTATOR
    };

    private final RodelScreenHost host = new RodelScreenHost();
    private final Map<ModeId, ItemStack> iconStacks = new EnumMap<>(ModeId.class);
    private @Nullable GameModeSwitcherState state;
    private @Nullable GameModeSwitcherView view;
    private boolean mouseMovedSinceOpen;
    private int initialMouseX = Integer.MIN_VALUE;
    private int initialMouseY = Integer.MIN_VALUE;

    public RodelGameModeSwitcherScreen() {
        super();
        iconStacks.put(ModeId.CREATIVE, new ItemStack(Items.GRASS_BLOCK));
        iconStacks.put(ModeId.SURVIVAL, new ItemStack(Items.IRON_SWORD));
        iconStacks.put(ModeId.ADVENTURE, new ItemStack(Items.MAP));
        iconStacks.put(ModeId.SPECTATOR, new ItemStack(Items.ENDER_EYE));
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable GameModeSwitcherState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        ModeId currentMode = resolveCurrentPlayerMode();
        ModeId initialSelected = resolveDefaultSelectedMode(currentMode);

        List<GameModeSwitcherState.ModeOption> options = List.of(
            new GameModeSwitcherState.ModeOption(ModeId.CREATIVE, tr("gameMode.creative"), "1", currentMode == ModeId.CREATIVE),
            new GameModeSwitcherState.ModeOption(ModeId.SURVIVAL, tr("gameMode.survival"), "2", currentMode == ModeId.SURVIVAL),
            new GameModeSwitcherState.ModeOption(ModeId.ADVENTURE, tr("gameMode.adventure"), "3", currentMode == ModeId.ADVENTURE),
            new GameModeSwitcherState.ModeOption(ModeId.SPECTATOR, tr("gameMode.spectator"), "4", currentMode == ModeId.SPECTATOR)
        );
        String keyName = minecraft != null && minecraft.options != null
            ? minecraft.options.keyDebugSwitchGameMode.getTranslatedKeyMessage().getString()
            : "F4";
        String modName = minecraft != null && minecraft.options != null
            ? minecraft.options.keyDebugModifier.getTranslatedKeyMessage().getString()
            : "F3";
        GameModeSwitcherState.Strings strings = new GameModeSwitcherState.Strings(
            modName + " + " + keyName,
            trOrFallback("rodel_ui.gamemode.current", "Current"),
            keyName,
            trOrFallback("rodel_ui.gamemode.cycle_hint", "Cycle mode"),
            String.format(java.util.Locale.ROOT, trOrFallback("rodel_ui.gamemode.release_hint", "Release %s to switch"), modName)
        );

        this.state = new GameModeSwitcherState(
            options,
            initialSelected,
            strings,
            hovered -> {
                if (mouseMovedSinceOpen && view != null) {
                    view.markDirty();
                }
            },
            this::commitAndClose
        );
        this.view = new GameModeSwitcherView(state);
        this.mouseMovedSinceOpen = false;
        this.initialMouseX = Integer.MIN_VALUE;
        this.initialMouseY = Integer.MIN_VALUE;

        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the live 3D Minecraft world crisp and unobstructed behind the floating HUD dock.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (initialMouseX == Integer.MIN_VALUE) {
            initialMouseX = mouseX;
            initialMouseY = mouseY;
        } else if (mouseX != initialMouseX || mouseY != initialMouseY) {
            mouseMovedSinceOpen = true;
        }

        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseMovedSinceOpen ? mouseX : -1000,
            mouseMovedSinceOpen ? mouseY : -1000,
            preferredThemeMode(),
            () -> "RodelGameModeSwitcherScreen",
            null
        );

        // Render authentic 3D Minecraft ItemStack emblems centered inside each tile's recessed socket.
        if (view != null) {
            graphics.nextStratum();
            for (ModeId mode : ORDER) {
                Rect logicalSlot = view.iconSlotBounds(mode);
                if (logicalSlot.isEmpty()) {
                    continue;
                }
                ItemStack stack = iconStacks.get(mode);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                int guiX = Math.round((logicalSlot.x() + logicalSlot.width() * 0.5f) * DESIGN_SCALE) - 8;
                int guiY = Math.round((logicalSlot.y() + logicalSlot.height() * 0.5f) * DESIGN_SCALE) - 8;
                graphics.item(stack, guiX, guiY);
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (minecraft != null && minecraft.options.keyDebugSwitchGameMode.matches(event)) {
            cycleNext(1);
            return true;
        }
        int key = event.key();
        if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_TAB) {
            cycleNext(1);
            return true;
        }
        if (key == InputConstants.KEY_LEFT) {
            cycleNext(-1);
            return true;
        }
        if (key == InputConstants.KEY_1) {
            selectMode(ModeId.CREATIVE);
            return true;
        }
        if (key == InputConstants.KEY_2) {
            selectMode(ModeId.SURVIVAL);
            return true;
        }
        if (key == InputConstants.KEY_3) {
            selectMode(ModeId.ADVENTURE);
            return true;
        }
        if (key == InputConstants.KEY_4) {
            selectMode(ModeId.SPECTATOR);
            return true;
        }
        if (event.isConfirmation() && state != null) {
            commitAndClose(state.selectedMode());
            return true;
        }
        if (event.isEscape()) {
            if (minecraft != null) {
                minecraft.gui.setScreen(null);
            }
            return true;
        }
        return host.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (minecraft != null && minecraft.options.keyDebugModifier.matches(event) && state != null) {
            commitAndClose(state.selectedMode());
            return true;
        }
        return host.keyReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        mouseMovedSinceOpen = true;
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (minecraft != null && minecraft.options.keyDebugModifier.matchesMouse(event) && state != null) {
            commitAndClose(state.selectedMode());
            return true;
        }
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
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
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput();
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

    private void cycleNext(int delta) {
        if (state == null) {
            return;
        }
        mouseMovedSinceOpen = false;
        initialMouseX = Integer.MIN_VALUE;
        initialMouseY = Integer.MIN_VALUE;
        ModeId current = state.selectedMode();
        int idx = 0;
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] == current) {
                idx = i;
                break;
            }
        }
        int next = (idx + delta + ORDER.length) % ORDER.length;
        selectMode(ORDER[next]);
    }

    private void selectMode(ModeId id) {
        if (state != null) {
            state.setSelectedMode(id);
        }
        if (view != null) {
            view.markDirty();
        }
    }

    private void commitAndClose(ModeId target) {
        if (minecraft == null) {
            return;
        }
        if (minecraft.canSwitchGameMode() && minecraft.gameMode != null && minecraft.player != null) {
            GameType targetType = toGameType(target);
            GameType currentType = minecraft.gameMode.getPlayerMode();
            if (targetType != currentType
                && GameModeCommand.PERMISSION_CHECK.check(minecraft.player.permissions())
                && minecraft.player.connection != null
            ) {
                minecraft.player.connection.send(new ServerboundChangeGameModePacket(targetType));
            }
        }
        minecraft.gui.setScreen(null);
    }

    private ModeId resolveCurrentPlayerMode() {
        Minecraft mc = minecraft != null ? minecraft : Minecraft.getInstance();
        if (mc != null && mc.gameMode != null && mc.gameMode.getPlayerMode() != null) {
            return fromGameType(mc.gameMode.getPlayerMode());
        }
        return ModeId.SURVIVAL;
    }

    private ModeId resolveDefaultSelectedMode(ModeId current) {
        Minecraft mc = minecraft != null ? minecraft : Minecraft.getInstance();
        if (mc != null && mc.gameMode != null) {
            GameType prev = mc.gameMode.getPreviousPlayerMode();
            if (prev != null) {
                return fromGameType(prev);
            }
        }
        return current == ModeId.CREATIVE ? ModeId.SURVIVAL : ModeId.CREATIVE;
    }

    private static ModeId fromGameType(GameType type) {
        return switch (type) {
            case CREATIVE -> ModeId.CREATIVE;
            case SURVIVAL -> ModeId.SURVIVAL;
            case ADVENTURE -> ModeId.ADVENTURE;
            case SPECTATOR -> ModeId.SPECTATOR;
        };
    }

    private static GameType toGameType(ModeId id) {
        return switch (id) {
            case CREATIVE -> GameType.CREATIVE;
            case SURVIVAL -> GameType.SURVIVAL;
            case ADVENTURE -> GameType.ADVENTURE;
            case SPECTATOR -> GameType.SPECTATOR;
        };
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
