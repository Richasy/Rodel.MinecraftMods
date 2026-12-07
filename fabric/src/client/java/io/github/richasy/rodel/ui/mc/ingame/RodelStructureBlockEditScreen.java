package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.StructureBlockState;
import io.github.richasy.rodel.ui.screens.ingame.StructureBlockView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;
import org.jspecify.annotations.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Rodel frosted architectural studio extending {@link StructureBlockEditScreen} with mode-aware
 * form panels (Save, Load, Corner, Data) and full vanilla cancel rollback semantics.
 */
public final class RodelStructureBlockEditScreen extends StructureBlockEditScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private final StructureBlockEntity localStructure;
    private final DecimalFormat integrityFormat;

    private final Mirror snapshotMirror;
    private final Rotation snapshotRotation;
    private final StructureMode snapshotMode;
    private final boolean snapshotIgnoreEntities;
    private final boolean snapshotStrict;
    private final boolean snapshotShowAir;
    private final boolean snapshotShowBoundingBox;

    private @Nullable StructureBlockState state;
    private @Nullable StructureBlockView view;

    public RodelStructureBlockEditScreen(StructureBlockEntity structure) {
        super(structure);
        this.localStructure = structure;
        this.integrityFormat = new DecimalFormat("0.0###", DecimalFormatSymbols.getInstance(Locale.ROOT));
        this.snapshotMirror = structure.getMirror();
        this.snapshotRotation = structure.getRotation();
        this.snapshotMode = structure.getMode();
        this.snapshotIgnoreEntities = structure.isIgnoreEntities();
        this.snapshotStrict = structure.isStrict();
        this.snapshotShowAir = structure.getShowAir();
        this.snapshotShowBoundingBox = structure.getShowBoundingBox();
    }

    public static RodelStructureBlockEditScreen fromVanilla(StructureBlockEditScreen vanilla) {
        return new RodelStructureBlockEditScreen(vanilla.structure);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable StructureBlockState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        StructureBlockState.Strings strings = new StructureBlockState.Strings(
            trOrFallback("rodel_ui.structure_block.eyebrow", "Structure Block"),
            tr("block.minecraft.structure_block"),
            tr("structure_block.mode.save"),
            tr("structure_block.mode.load"),
            tr("structure_block.mode.corner"),
            tr("structure_block.mode.data"),
            tr("structure_block.structure_name"),
            tr("structure_block.custom_data"),
            tr("structure_block.position"),
            tr("structure_block.size"),
            tr("structure_block.button.detect_size"),
            trOrFallback("rodel_ui.structure_block.rotation", "Rotation"),
            trOrFallback("rodel_ui.structure_block.mirror", "Mirror"),
            tr("structure_block.integrity"),
            trOrFallback("rodel_ui.structure_block.seed", "Seed"),
            tr("structure_block.include_entities"),
            tr("structure_block.strict"),
            tr("structure_block.show_air"),
            tr("structure_block.show_boundingbox"),
            tr("structure_block.button.save"),
            tr("structure_block.button.load"),
            CommonComponents.GUI_DONE.getString(),
            CommonComponents.GUI_CANCEL.getString()
        );

        if (this.state == null) {
            BlockPos offset = localStructure.getStructurePos();
            Vec3i size = localStructure.getStructureSize();
            this.state = new StructureBlockState(
                strings,
                toUiMode(localStructure.getMode()),
                localStructure.getStructureName(),
                localStructure.getMetaData(),
                Integer.toString(offset.getX()),
                Integer.toString(offset.getY()),
                Integer.toString(offset.getZ()),
                Integer.toString(size.getX()),
                Integer.toString(size.getY()),
                Integer.toString(size.getZ()),
                toUiRotation(localStructure.getRotation()),
                toUiMirror(localStructure.getMirror()),
                integrityFormat.format(localStructure.getIntegrity()),
                Long.toString(localStructure.getSeed()),
                !localStructure.isIgnoreEntities(),
                localStructure.isStrict(),
                localStructure.getShowAir(),
                localStructure.getShowBoundingBox(),
                mode -> localStructure.setMode(toVanillaMode(mode)),
                this::handleDetectSize,
                this::handleSaveStructure,
                this::handleLoadStructure,
                this::handleDone,
                this::handleCancel
            );
        }

        this.view = new StructureBlockView(this.state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        host.uiRoot().focus(view.nameInput());
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's StructureBlockView TextInput.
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

    private void handleDetectSize() {
        if (state == null || state.mode() != StructureBlockState.Mode.SAVE) {
            return;
        }
        sendStructurePacket(StructureBlockEntity.UpdateType.SCAN_AREA);
        closeScreen();
    }

    private void handleSaveStructure() {
        if (state == null || state.mode() != StructureBlockState.Mode.SAVE) {
            return;
        }
        sendStructurePacket(StructureBlockEntity.UpdateType.SAVE_AREA);
        closeScreen();
    }

    private void handleLoadStructure() {
        if (state == null || state.mode() != StructureBlockState.Mode.LOAD) {
            return;
        }
        sendStructurePacket(StructureBlockEntity.UpdateType.LOAD_AREA);
        closeScreen();
    }

    private void handleDone() {
        sendStructurePacket(StructureBlockEntity.UpdateType.UPDATE_DATA);
        closeScreen();
    }

    private void handleCancel() {
        localStructure.setMirror(snapshotMirror);
        localStructure.setRotation(snapshotRotation);
        localStructure.setMode(snapshotMode);
        localStructure.setIgnoreEntities(snapshotIgnoreEntities);
        localStructure.setStrict(snapshotStrict);
        localStructure.setShowAir(snapshotShowAir);
        localStructure.setShowBoundingBox(snapshotShowBoundingBox);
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

    private void sendStructurePacket(StructureBlockEntity.UpdateType updateType) {
        if (state == null) {
            return;
        }
        StructureMode mode = toVanillaMode(state.mode());
        Mirror mirror = toVanillaMirror(state.mirror());
        Rotation rotation = toVanillaRotation(state.rotation());
        boolean ignoreEntities = !state.includeEntities();
        boolean strict = state.strict();
        boolean showAir = state.showAir();
        boolean showBoundingBox = state.showBoundingBox();

        localStructure.setMode(mode);
        localStructure.setMirror(mirror);
        localStructure.setRotation(rotation);
        localStructure.setIgnoreEntities(ignoreEntities);
        localStructure.setStrict(strict);
        localStructure.setShowAir(showAir);
        localStructure.setShowBoundingBox(showBoundingBox);

        BlockPos offset = new BlockPos(
            parseCoordinate(state.posX()),
            parseCoordinate(state.posY()),
            parseCoordinate(state.posZ())
        );
        Vec3i size = new Vec3i(
            parseCoordinate(state.sizeX()),
            parseCoordinate(state.sizeY()),
            parseCoordinate(state.sizeZ())
        );
        float integrity = parseIntegrity(state.integrity());
        long seed = parseSeed(state.seed());

        if (minecraft != null && minecraft.getConnection() != null) {
            minecraft.getConnection().send(new ServerboundSetStructureBlockPacket(
                localStructure.getBlockPos(),
                updateType,
                mode,
                state.name(),
                offset,
                size,
                mirror,
                rotation,
                state.customData(),
                ignoreEntities,
                strict,
                showAir,
                showBoundingBox,
                integrity,
                seed
            ));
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
            () -> "RodelStructureBlockEditScreen · mode=" + (state != null ? state.mode() : "NONE"),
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

    private static int parseCoordinate(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static float parseIntegrity(String raw) {
        try {
            return Float.parseFloat(raw.trim());
        } catch (NumberFormatException ignored) {
            return 1.0f;
        }
    }

    private static long parseSeed(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static StructureBlockState.Mode toUiMode(StructureMode mode) {
        return switch (mode) {
            case SAVE -> StructureBlockState.Mode.SAVE;
            case LOAD -> StructureBlockState.Mode.LOAD;
            case CORNER -> StructureBlockState.Mode.CORNER;
            case DATA -> StructureBlockState.Mode.DATA;
        };
    }

    private static StructureMode toVanillaMode(StructureBlockState.Mode mode) {
        return switch (mode) {
            case SAVE -> StructureMode.SAVE;
            case LOAD -> StructureMode.LOAD;
            case CORNER -> StructureMode.CORNER;
            case DATA -> StructureMode.DATA;
        };
    }

    private static StructureBlockState.RotationMode toUiRotation(Rotation rotation) {
        return switch (rotation) {
            case NONE -> StructureBlockState.RotationMode.DEG_0;
            case CLOCKWISE_90 -> StructureBlockState.RotationMode.DEG_90;
            case CLOCKWISE_180 -> StructureBlockState.RotationMode.DEG_180;
            case COUNTERCLOCKWISE_90 -> StructureBlockState.RotationMode.DEG_270;
        };
    }

    private static Rotation toVanillaRotation(StructureBlockState.RotationMode rotation) {
        return switch (rotation) {
            case DEG_0 -> Rotation.NONE;
            case DEG_90 -> Rotation.CLOCKWISE_90;
            case DEG_180 -> Rotation.CLOCKWISE_180;
            case DEG_270 -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    private static StructureBlockState.MirrorMode toUiMirror(Mirror mirror) {
        return switch (mirror) {
            case NONE -> StructureBlockState.MirrorMode.NONE;
            case LEFT_RIGHT -> StructureBlockState.MirrorMode.LEFT_RIGHT;
            case FRONT_BACK -> StructureBlockState.MirrorMode.FRONT_BACK;
        };
    }

    private static Mirror toVanillaMirror(StructureBlockState.MirrorMode mirror) {
        return switch (mirror) {
            case NONE -> Mirror.NONE;
            case LEFT_RIGHT -> Mirror.LEFT_RIGHT;
            case FRONT_BACK -> Mirror.FRONT_BACK;
        };
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
