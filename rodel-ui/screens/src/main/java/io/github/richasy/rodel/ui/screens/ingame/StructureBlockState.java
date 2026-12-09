package io.github.richasy.rodel.ui.screens.ingame;

import java.util.function.Consumer;

/**
 * Pure-Java presentation model for {@code StructureBlockEditScreen}.
 */
public final class StructureBlockState {
    public enum Mode {
        SAVE,
        LOAD,
        CORNER,
        DATA
    }

    public enum MirrorMode {
        NONE,
        LEFT_RIGHT,
        FRONT_BACK
    }

    public enum RotationMode {
        DEG_0,
        DEG_90,
        DEG_180,
        DEG_270
    }

    public record Strings(
        String eyebrow,
        String title,
        String modeSave,
        String modeLoad,
        String modeCorner,
        String modeData,
        String nameLabel,
        String customDataLabel,
        String positionLabel,
        String sizeLabel,
        String detectSizeLabel,
        String rotationLabel,
        String mirrorLabel,
        String integrityLabel,
        String seedLabel,
        String includeEntitiesLabel,
        String strictLabel,
        String showAirLabel,
        String showBoundingBoxLabel,
        String saveActionLabel,
        String loadActionLabel,
        String doneLabel,
        String cancelLabel
    ) {}

    private final Strings strings;
    private final Consumer<Mode> onModeChanged;
    private final Runnable onDetectSize;
    private final Runnable onSaveStructure;
    private final Runnable onLoadStructure;
    private final Runnable onDone;
    private final Runnable onCancel;

    private Mode mode;
    private String name;
    private String customData;
    private String posX;
    private String posY;
    private String posZ;
    private String sizeX;
    private String sizeY;
    private String sizeZ;
    private RotationMode rotation;
    private MirrorMode mirror;
    private String integrity;
    private String seed;
    private boolean includeEntities;
    private boolean strict;
    private boolean showAir;
    private boolean showBoundingBox;

    public StructureBlockState(
        Strings strings,
        Mode mode,
        String name,
        String customData,
        String posX,
        String posY,
        String posZ,
        String sizeX,
        String sizeY,
        String sizeZ,
        RotationMode rotation,
        MirrorMode mirror,
        String integrity,
        String seed,
        boolean includeEntities,
        boolean strict,
        boolean showAir,
        boolean showBoundingBox,
        Consumer<Mode> onModeChanged,
        Runnable onDetectSize,
        Runnable onSaveStructure,
        Runnable onLoadStructure,
        Runnable onDone,
        Runnable onCancel
    ) {
        this.strings = strings;
        this.mode = mode;
        this.name = name;
        this.customData = customData;
        this.posX = posX;
        this.posY = posY;
        this.posZ = posZ;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.rotation = rotation;
        this.mirror = mirror;
        this.integrity = integrity;
        this.seed = seed;
        this.includeEntities = includeEntities;
        this.strict = strict;
        this.showAir = showAir;
        this.showBoundingBox = showBoundingBox;
        this.onModeChanged = onModeChanged;
        this.onDetectSize = onDetectSize;
        this.onSaveStructure = onSaveStructure;
        this.onLoadStructure = onLoadStructure;
        this.onDone = onDone;
        this.onCancel = onCancel;
    }

    public Strings strings() { return strings; }
    public Mode mode() { return mode; }
    public void setMode(Mode next) { this.mode = next; onModeChanged.accept(next); }
    public String name() { return name; }
    public void setName(String v) { this.name = v; }
    public String customData() { return customData; }
    public void setCustomData(String v) { this.customData = v; }
    public String posX() { return posX; }
    public void setPosX(String v) { this.posX = v; }
    public String posY() { return posY; }
    public void setPosY(String v) { this.posY = v; }
    public String posZ() { return posZ; }
    public void setPosZ(String v) { this.posZ = v; }
    public String sizeX() { return sizeX; }
    public void setSizeX(String v) { this.sizeX = v; }
    public String sizeY() { return sizeY; }
    public void setSizeY(String v) { this.sizeY = v; }
    public String sizeZ() { return sizeZ; }
    public void setSizeZ(String v) { this.sizeZ = v; }
    public RotationMode rotation() { return rotation; }
    public void setRotation(RotationMode r) { this.rotation = r; }
    public MirrorMode mirror() { return mirror; }
    public void setMirror(MirrorMode m) { this.mirror = m; }
    public String integrity() { return integrity; }
    public void setIntegrity(String v) { this.integrity = v; }
    public String seed() { return seed; }
    public void setSeed(String v) { this.seed = v; }
    public boolean includeEntities() { return includeEntities; }
    public void setIncludeEntities(boolean v) { this.includeEntities = v; }
    public boolean strict() { return strict; }
    public void setStrict(boolean v) { this.strict = v; }
    public boolean showAir() { return showAir; }
    public void setShowAir(boolean v) { this.showAir = v; }
    public boolean showBoundingBox() { return showBoundingBox; }
    public void setShowBoundingBox(boolean v) { this.showBoundingBox = v; }
    public void detectSize() { onDetectSize.run(); }
    public void saveStructure() { onSaveStructure.run(); }
    public void loadStructure() { onLoadStructure.run(); }
    public void done() { onDone.run(); }
    public void cancel() { onCancel.run(); }
}
