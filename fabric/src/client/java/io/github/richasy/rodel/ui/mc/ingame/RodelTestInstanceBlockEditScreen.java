package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.TestInstanceBlockState;
import io.github.richasy.rodel.ui.screens.ingame.TestInstanceBlockView;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.TestInstanceBlockEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundTestInstanceBlockActionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Rodel frosted architectural harness extending MC 26.3's {@link TestInstanceBlockEditScreen} so
 * {@code ClientPacketListener.handleTestInstanceBlockStatus} continues invoking
 * {@link #setStatus(Component, Optional)}.
 */
public final class RodelTestInstanceBlockEditScreen extends TestInstanceBlockEditScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private final TestInstanceBlockEntity localEntity;

    private @Nullable TestInstanceBlockState state;
    private @Nullable TestInstanceBlockView view;
    private boolean queriedInitial;

    public RodelTestInstanceBlockEditScreen(TestInstanceBlockEntity blockEntity) {
        super(blockEntity);
        this.localEntity = blockEntity;
    }

    public static RodelTestInstanceBlockEditScreen fromVanilla(TestInstanceBlockEditScreen vanilla) {
        return new RodelTestInstanceBlockEditScreen(vanilla.blockEntity);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable TestInstanceBlockState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        TestInstanceBlockState.Strings strings = new TestInstanceBlockState.Strings(
            trOrFallback("rodel_ui.test_instance.eyebrow", "GameTest Instance"),
            tr("block.minecraft.test_instance_block"),
            tr("test_instance_block.test_id"),
            "minecraft:always_pass",
            trOrFallback("rodel_ui.test_instance.status", "Instance Status"),
            trOrFallback("rodel_ui.test_instance.waiting", "Waiting for server status…"),
            tr("test_instance_block.size"),
            tr("test_instance_block.rotation"),
            tr("test_instance_block.entities"),
            tr("test_instance.action.reset"),
            tr("test_instance.action.save"),
            trOrFallback("rodel_ui.test_instance.export", "Export Structure"),
            tr("test_instance.action.run"),
            CommonComponents.GUI_DONE.getString(),
            CommonComponents.GUI_CANCEL.getString()
        );

        if (this.state == null) {
            String initialId = localEntity.test().map(k -> k.identifier().toString()).orElse("");
            Vec3i size = localEntity.getSize();
            String initialStatus = localEntity.errorMessage()
                .map(err -> Component.translatable("test_instance.description.failed", err).getString())
                .orElse("");
            this.state = new TestInstanceBlockState(
                strings,
                SharedConstants.IS_RUNNING_IN_IDE,
                initialId,
                Identifier.tryParse(initialId) != null,
                initialStatus,
                Integer.toString(size.getX()),
                Integer.toString(size.getY()),
                Integer.toString(size.getZ()),
                toUiRotation(localEntity.getRotation()),
                !localEntity.ignoreEntities(),
                this::handleTestIdChanged,
                () -> sendActionAndClose(ServerboundTestInstanceBlockActionPacket.Action.RESET),
                () -> sendActionAndClose(ServerboundTestInstanceBlockActionPacket.Action.SAVE),
                () -> sendActionAndClose(ServerboundTestInstanceBlockActionPacket.Action.EXPORT),
                () -> sendActionAndClose(ServerboundTestInstanceBlockActionPacket.Action.RUN),
                this::handleDone,
                this::handleCancel
            );
            if (!initialStatus.isBlank()) {
                this.state.updateStatus(initialStatus, true);
            }
        }

        this.view = new TestInstanceBlockView(this.state, raw -> Identifier.tryParse(raw) != null);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        host.uiRoot().focus(view.idInput());

        if (!queriedInitial) {
            queriedInitial = true;
            updateTestInfo(true);
        }
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's TestInstanceBlockView TextInput.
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
    public void setStatus(Component description, Optional<Vec3i> size) {
        if (state == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        boolean hasError = localEntity.errorMessage().isPresent();
        localEntity.errorMessage().ifPresent(err -> {
            sb.append(Component.translatable("test_instance.description.failed", err).getString());
            sb.append("\n\n");
        });
        sb.append(description.getString());
        state.updateStatus(sb.toString(), hasError);
        size.ifPresent(v -> {
            state.setSizeX(Integer.toString(v.getX()));
            state.setSizeY(Integer.toString(v.getY()));
            state.setSizeZ(Integer.toString(v.getZ()));
        });
        if (view != null) {
            view.syncStatusAndSize();
        }
    }

    private void handleTestIdChanged(String nextId) {
        updateTestInfo(false);
    }

    private void updateTestInfo(boolean initAction) {
        if (state == null) {
            return;
        }
        boolean valid = sendAction(initAction
            ? ServerboundTestInstanceBlockActionPacket.Action.INIT
            : ServerboundTestInstanceBlockActionPacket.Action.QUERY);
        if (!valid && !state.testId().isBlank()) {
            state.updateStatus(tr("test_instance.description.invalid_id"), true);
            if (view != null) {
                view.syncStatusAndSize();
            }
        }
    }

    private void sendActionAndClose(ServerboundTestInstanceBlockActionPacket.Action action) {
        sendAction(action);
        closeScreen();
    }

    private void handleDone() {
        sendAction(ServerboundTestInstanceBlockActionPacket.Action.SET);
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

    private boolean sendAction(ServerboundTestInstanceBlockActionPacket.Action action) {
        if (state == null) {
            return false;
        }
        Optional<Identifier> parsed = Optional.ofNullable(Identifier.tryParse(state.testId()));
        Optional<ResourceKey<GameTestInstance>> key = parsed.map(id -> ResourceKey.create(Registries.TEST_INSTANCE, id));
        Vec3i size = new Vec3i(
            parseSize(state.sizeX()),
            parseSize(state.sizeY()),
            parseSize(state.sizeZ())
        );
        boolean ignoreEntities = !state.includeEntities();
        Rotation rotation = toVanillaRotation(state.rotation());
        if (minecraft != null && minecraft.getConnection() != null) {
            minecraft.getConnection().send(new ServerboundTestInstanceBlockActionPacket(
                localEntity.getBlockPos(),
                action,
                key,
                size,
                rotation,
                ignoreEntities
            ));
        }
        return parsed.isPresent();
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
            () -> "RodelTestInstanceBlockEditScreen",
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

    private static int parseSize(String raw) {
        try {
            return Mth.clamp(Integer.parseInt(raw.trim()), 1, 48);
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private static TestInstanceBlockState.RotationMode toUiRotation(Rotation rotation) {
        return switch (rotation) {
            case NONE -> TestInstanceBlockState.RotationMode.DEG_0;
            case CLOCKWISE_90 -> TestInstanceBlockState.RotationMode.DEG_90;
            case CLOCKWISE_180 -> TestInstanceBlockState.RotationMode.DEG_180;
            case COUNTERCLOCKWISE_90 -> TestInstanceBlockState.RotationMode.DEG_270;
        };
    }

    private static Rotation toVanillaRotation(TestInstanceBlockState.RotationMode rotation) {
        return switch (rotation) {
            case DEG_0 -> Rotation.NONE;
            case DEG_90 -> Rotation.CLOCKWISE_90;
            case DEG_180 -> Rotation.CLOCKWISE_180;
            case DEG_270 -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
