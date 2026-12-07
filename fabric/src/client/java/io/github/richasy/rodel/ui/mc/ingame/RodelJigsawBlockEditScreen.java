package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.JigsawBlockState;
import io.github.richasy.rodel.ui.screens.ingame.JigsawBlockView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.JigsawBlockEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundJigsawGeneratePacket;
import net.minecraft.network.protocol.game.ServerboundSetJigsawBlockPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * Rodel frosted architectural editor extending {@link JigsawBlockEditScreen} with live
 * {@link Identifier#tryParse} validation, vertical joint orientation support, and generation depth
 * controls.
 */
public final class RodelJigsawBlockEditScreen extends JigsawBlockEditScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private final JigsawBlockEntity localJigsaw;
    private @Nullable JigsawBlockState state;
    private @Nullable JigsawBlockView view;

    public RodelJigsawBlockEditScreen(JigsawBlockEntity jigsawEntity) {
        super(jigsawEntity);
        this.localJigsaw = jigsawEntity;
    }

    public static RodelJigsawBlockEditScreen fromVanilla(JigsawBlockEditScreen vanilla) {
        return new RodelJigsawBlockEditScreen(vanilla.jigsawEntity);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable JigsawBlockState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        boolean vertical = JigsawBlock.getFrontFacing(localJigsaw.getBlockState()).getAxis().isVertical();
        JigsawBlockState.Strings strings = new JigsawBlockState.Strings(
            trOrFallback("rodel_ui.jigsaw_block.eyebrow", "Jigsaw Block"),
            tr("block.minecraft.jigsaw"),
            tr("jigsaw_block.pool"),
            tr("jigsaw_block.name"),
            tr("jigsaw_block.target"),
            tr("jigsaw_block.final_state"),
            tr("jigsaw_block.selection_priority"),
            tr("jigsaw_block.selection_priority.tooltip"),
            tr("jigsaw_block.placement_priority"),
            tr("jigsaw_block.placement_priority.tooltip"),
            tr("jigsaw_block.joint_label"),
            tr("jigsaw_block.joint.rollable"),
            tr("jigsaw_block.joint.aligned"),
            tr("jigsaw_block.levels", 0).replace(": 0", "").replace("0", "").trim(),
            tr("jigsaw_block.keep_jigsaws"),
            tr("jigsaw_block.generate"),
            trOrFallback("rodel_ui.jigsaw_block.invalid_id", "Pool, Name, and Target must be valid resource identifiers."),
            CommonComponents.GUI_DONE.getString(),
            CommonComponents.GUI_CANCEL.getString()
        );

        if (this.state == null) {
            this.state = new JigsawBlockState(
                strings,
                vertical,
                localJigsaw.getPool().identifier().toString(),
                localJigsaw.getName().toString(),
                localJigsaw.getTarget().toString(),
                localJigsaw.getFinalState(),
                Integer.toString(localJigsaw.getSelectionPriority()),
                Integer.toString(localJigsaw.getPlacementPriority()),
                localJigsaw.getJoint() == JigsawBlockEntity.JointType.ALIGNED
                    ? JigsawBlockState.JointMode.ALIGNED
                    : JigsawBlockState.JointMode.ROLLABLE,
                0,
                true,
                raw -> Identifier.tryParse(raw) != null,
                this::handleGenerate,
                this::handleDone,
                this::handleCancel
            );
        }

        this.view = new JigsawBlockView(this.state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        host.uiRoot().focus(view.poolInput());
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's JigsawBlockView TextInput.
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

    private void handleGenerate() {
        if (state == null || !state.allIdentifiersValid()) {
            return;
        }
        sendUpdatePacket();
        if (minecraft != null && minecraft.getConnection() != null) {
            minecraft.getConnection().send(new ServerboundJigsawGeneratePacket(
                localJigsaw.getBlockPos(),
                state.levels(),
                state.keepJigsaws()
            ));
        }
        closeScreen();
    }

    private void handleDone() {
        if (state == null || !state.allIdentifiersValid()) {
            return;
        }
        sendUpdatePacket();
        closeScreen();
    }

    private void handleCancel() {
        closeScreen();
    }

    @Override
    public void onClose() {
        handleCancel();
    }

    private void closeScreen() {
        if (minecraft != null) {
            minecraft.gui.setScreen(null);
        }
    }

    private void sendUpdatePacket() {
        if (state == null || minecraft == null || minecraft.getConnection() == null) {
            return;
        }
        Identifier name = Identifier.tryParse(state.name());
        Identifier target = Identifier.tryParse(state.target());
        Identifier pool = Identifier.tryParse(state.pool());
        if (name == null || target == null || pool == null) {
            return;
        }
        JigsawBlockEntity.JointType joint = state.joint() == JigsawBlockState.JointMode.ALIGNED
            ? JigsawBlockEntity.JointType.ALIGNED
            : JigsawBlockEntity.JointType.ROLLABLE;
        minecraft.getConnection().send(new ServerboundSetJigsawBlockPacket(
            localJigsaw.getBlockPos(),
            name,
            target,
            pool,
            state.finalState(),
            joint,
            parseInt(state.selectionPriority()),
            parseInt(state.placementPriority())
        ));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered via InGameFocusVeil + InGameOrnamentSlab.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelJigsawBlockEditScreen",
            null
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.isComposingText()) {
            return host.keyPressed(event);
        }
        if (event.isEscape()) {
            handleCancel();
            return true;
        }
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isConfirmation() && state != null && state.allIdentifiersValid()) {
            handleDone();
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

    private static int parseInt(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
