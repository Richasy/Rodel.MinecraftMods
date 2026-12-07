package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.screens.ingame.CommandBlockState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.MinecartCommandBlockEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCommandMinecartPacket;
import net.minecraft.world.entity.vehicle.minecart.MinecartCommandBlock;
import net.minecraft.world.level.BaseCommandBlock;
import org.jspecify.annotations.Nullable;

/**
 * Rodel frosted architectural command console extending {@link MinecartCommandBlockEditScreen}.
 */
public final class RodelMinecartCommandBlockEditScreen extends MinecartCommandBlockEditScreen {
    private final MinecartCommandBlock localMinecart;
    private final RodelCommandBlockSupport support;

    private String draftCommand;
    private boolean draftTrackOutput;

    public RodelMinecartCommandBlockEditScreen(MinecartCommandBlock minecart) {
        super(minecart);
        this.localMinecart = minecart;
        this.support = new RodelCommandBlockSupport(this);
        BaseCommandBlock base = minecart.getCommandBlock();
        this.draftCommand = base.getCommand();
        this.draftTrackOutput = base.isTrackOutput();
    }

    public static RodelMinecartCommandBlockEditScreen fromVanilla(MinecartCommandBlockEditScreen vanilla) {
        return new RodelMinecartCommandBlockEditScreen(vanilla.minecart);
    }

    public UiRoot uiRoot() {
        return support.uiRoot();
    }

    public @Nullable CommandBlockState state() {
        return support.state();
    }

    @Override
    protected void init() {
        if (minecraft == null) {
            return;
        }
        BaseCommandBlock base = localMinecart.getCommandBlock();
        String prevOutput = formatPreviousOutput(base, draftTrackOutput);
        CommandBlockState.Strings strings = new CommandBlockState.Strings(
            trOrFallback("rodel_ui.command_block.eyebrow.minecart", "Command Minecart"),
            tr("advMode.setCommand"),
            tr("advMode.command"),
            trOrFallback("rodel_ui.command_block.placeholder", "Enter a command…"),
            tr("advMode.previousOutput"),
            trOrFallback("rodel_ui.command_block.no_output", "No previous output"),
            trOrFallback("rodel_ui.command_block.track_output", "Track Output"),
            tr("advMode.mode"),
            tr("advMode.mode.redstone"),
            tr("advMode.mode.sequence"),
            tr("advMode.mode.auto"),
            tr("advMode.type"),
            tr("advMode.mode.unconditional"),
            tr("advMode.mode.conditional"),
            tr("advMode.triggering"),
            tr("advMode.mode.redstoneTriggered"),
            tr("advMode.mode.autoexec.bat"),
            CommonComponents.GUI_DONE.getString(),
            CommonComponents.GUI_CANCEL.getString()
        );

        CommandBlockState nextState = new CommandBlockState(
            strings,
            true,
            draftCommand,
            prevOutput,
            draftTrackOutput,
            CommandBlockState.BlockMode.IMPULSE,
            false,
            false,
            cmd -> {
                this.draftCommand = cmd;
                support.onCommandEditedFromUi(cmd);
            },
            track -> {
                this.draftTrackOutput = track;
                localMinecart.getCommandBlock().setTrackOutput(track);
                CommandBlockState st = support.state();
                if (st != null) {
                    st.setPreviousOutput(formatPreviousOutput(localMinecart.getCommandBlock(), track));
                }
            },
            mode -> {},
            cond -> {},
            auto -> {},
            support::onSuggestionClicked,
            this::commitAndClose,
            this::cancelAndClose
        );
        support.attach(minecraft, font, width, height, nextState);
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's CommandBlockView TextInput.
    }

    @Override
    protected void repositionElements() {
        init();
    }

    @Override
    public void resize(int nextWidth, int nextHeight) {
        this.width = nextWidth;
        this.height = nextHeight;
        init();
    }

    @Override
    public void tick() {
        if (!localMinecart.getCommandBlock().isValid()) {
            cancelAndClose();
        }
    }

    @Override
    protected void populateAndSendPacket() {
        if (minecraft == null || minecraft.getConnection() == null) {
            return;
        }
        minecraft.getConnection().send(new ServerboundSetCommandMinecartPacket(
            localMinecart.getId(),
            draftCommand,
            draftTrackOutput
        ));
    }

    private void commitAndClose() {
        BaseCommandBlock base = localMinecart.getCommandBlock();
        base.setTrackOutput(draftTrackOutput);
        if (!draftTrackOutput) {
            base.setLastOutput(null);
        }
        populateAndSendPacket();
        if (minecraft != null) {
            minecraft.gui.setScreen(null);
        }
    }

    private void cancelAndClose() {
        if (minecraft != null) {
            minecraft.gui.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        cancelAndClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered via InGameFocusVeil + InGameOrnamentSlab.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft != null) {
            support.render(
                minecraft,
                font,
                graphics,
                width,
                height,
                mouseX,
                mouseY,
                "RodelMinecartCommandBlockEditScreen"
            );
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return support.keyPressed(event, this::commitAndClose, this::cancelAndClose);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return support.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return support.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return support.preeditUpdated(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return support.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return support.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return support.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return support.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean capturesInput() {
        return support.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return support.capturesTextInput();
    }

    @Override
    public void clearFocus() {
        support.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        support.onRemoved(minecraft);
        super.removed();
    }

    private static String formatPreviousOutput(BaseCommandBlock base, boolean trackOutput) {
        if (!trackOutput) {
            return "";
        }
        Component last = base.getLastOutput();
        return last != null ? last.getString() : "";
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
