package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.TestBlockState;
import io.github.richasy.rodel.ui.screens.ingame.TestBlockView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.TestBlockEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetTestBlockPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TestBlockEntity;
import net.minecraft.world.level.block.state.properties.TestBlockMode;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Rodel frosted architectural editor extending MC 26.3's {@link TestBlockEditScreen}.
 */
public final class RodelTestBlockEditScreen extends TestBlockEditScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private final BlockPos localPos;
    private TestBlockMode localMode;
    private String localMessage;

    private @Nullable TestBlockState state;
    private @Nullable TestBlockView view;

    public RodelTestBlockEditScreen(TestBlockEntity blockEntity) {
        super(blockEntity);
        this.localPos = blockEntity.getBlockPos();
        this.localMode = blockEntity.getMode();
        this.localMessage = blockEntity.getMessage();
    }

    public static RodelTestBlockEditScreen fromVanilla(TestBlockEditScreen vanilla, @Nullable Minecraft mc) {
        TestBlockEntity entity = null;
        if (mc != null && mc.level != null) {
            BlockEntity be = mc.level.getBlockEntity(vanilla.position);
            if (be instanceof TestBlockEntity tbe) {
                entity = tbe;
            }
        }
        if (entity == null) {
            entity = new TestBlockEntity(vanilla.position, Blocks.TEST_BLOCK.defaultBlockState());
            entity.setMode(vanilla.mode);
            entity.setMessage(vanilla.message != null ? vanilla.message : "");
        }
        return new RodelTestBlockEditScreen(entity);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable TestBlockState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    public void init() {
        host.bindMinecraft(minecraft);
        List<TestBlockState.ModeOption> options = new ArrayList<>(4);
        for (TestBlockMode m : TestBlockMode.values()) {
            options.add(new TestBlockState.ModeOption(
                toUiMode(m),
                m.getDisplayName().getString(),
                m.getDetailedMessage().getString()
            ));
        }

        TestBlockState.Strings strings = new TestBlockState.Strings(
            trOrFallback("rodel_ui.test_block.eyebrow", "GameTest Trigger"),
            tr(Blocks.TEST_BLOCK.getDescriptionId()),
            trOrFallback("rodel_ui.test_block.mode", "Mode"),
            tr("test_block.message"),
            trOrFallback("rodel_ui.test_block.message_placeholder", "Log or failure message…"),
            CommonComponents.GUI_DONE.getString(),
            CommonComponents.GUI_CANCEL.getString()
        );

        if (this.state == null) {
            this.state = new TestBlockState(
                strings,
                options,
                toUiMode(localMode),
                localMessage,
                next -> this.localMode = toVanillaMode(next),
                this::handleDone,
                this::handleCancel
            );
        }

        this.view = new TestBlockView(this.state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (this.state.showsMessageField()) {
            host.uiRoot().focus(view.messageInput());
        }
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's TestBlockView TextInput.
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

    private void handleDone() {
        if (state != null) {
            this.localMode = toVanillaMode(state.mode());
            this.localMessage = state.message();
        }
        if (minecraft != null && minecraft.getConnection() != null) {
            minecraft.getConnection().send(new ServerboundSetTestBlockPacket(localPos, localMode, localMessage));
        }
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
            () -> "RodelTestBlockEditScreen · mode=" + localMode,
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
        if (event.isConfirmation()) {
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

    private static TestBlockState.Mode toUiMode(TestBlockMode mode) {
        return switch (mode) {
            case START -> TestBlockState.Mode.START;
            case LOG -> TestBlockState.Mode.LOG;
            case FAIL -> TestBlockState.Mode.FAIL;
            case ACCEPT -> TestBlockState.Mode.ACCEPT;
        };
    }

    private static TestBlockMode toVanillaMode(TestBlockState.Mode mode) {
        return switch (mode) {
            case START -> TestBlockMode.START;
            case LOG -> TestBlockMode.LOG;
            case FAIL -> TestBlockMode.FAIL;
            case ACCEPT -> TestBlockMode.ACCEPT;
        };
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
