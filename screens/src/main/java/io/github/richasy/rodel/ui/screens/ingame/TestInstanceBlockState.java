package io.github.richasy.rodel.ui.screens.ingame;

import java.util.function.Consumer;

/**
 * Pure-Java presentation model for MC 26.3's {@code TestInstanceBlockEditScreen}.
 */
public final class TestInstanceBlockState {
    public enum RotationMode {
        DEG_0,
        DEG_90,
        DEG_180,
        DEG_270
    }

    public record Strings(
        String eyebrow,
        String title,
        String testIdLabel,
        String testIdPlaceholder,
        String statusLabel,
        String waitingStatus,
        String sizeLabel,
        String rotationLabel,
        String includeEntitiesLabel,
        String resetLabel,
        String saveLabel,
        String exportLabel,
        String runLabel,
        String doneLabel,
        String cancelLabel
    ) {}

    private final Strings strings;
    private final boolean showExportAction;
    private final Consumer<String> onTestIdChanged;
    private final Runnable onReset;
    private final Runnable onSave;
    private final Runnable onExport;
    private final Runnable onRun;
    private final Runnable onDone;
    private final Runnable onCancel;

    private String testId;
    private boolean testIdValid;
    private String statusText;
    private boolean statusIsError;
    private String sizeX;
    private String sizeY;
    private String sizeZ;
    private RotationMode rotation;
    private boolean includeEntities;

    public TestInstanceBlockState(
        Strings strings,
        boolean showExportAction,
        String testId,
        boolean testIdValid,
        String initialStatus,
        String sizeX,
        String sizeY,
        String sizeZ,
        RotationMode rotation,
        boolean includeEntities,
        Consumer<String> onTestIdChanged,
        Runnable onReset,
        Runnable onSave,
        Runnable onExport,
        Runnable onRun,
        Runnable onDone,
        Runnable onCancel
    ) {
        this.strings = strings;
        this.showExportAction = showExportAction;
        this.testId = testId;
        this.testIdValid = testIdValid;
        this.statusText = initialStatus;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.rotation = rotation;
        this.includeEntities = includeEntities;
        this.onTestIdChanged = onTestIdChanged;
        this.onReset = onReset;
        this.onSave = onSave;
        this.onExport = onExport;
        this.onRun = onRun;
        this.onDone = onDone;
        this.onCancel = onCancel;
    }

    public Strings strings() { return strings; }
    public boolean showExportAction() { return showExportAction; }
    public String testId() { return testId; }
    public void setTestId(String id, boolean valid) {
        this.testId = id != null ? id : "";
        this.testIdValid = valid;
        onTestIdChanged.accept(this.testId);
    }
    public void setTestIdValid(boolean valid) { this.testIdValid = valid; }
    public boolean canSaveOrExport() { return rotation == RotationMode.DEG_0 && testIdValid; }
    public String statusText() { return statusText; }
    public boolean statusIsError() { return statusIsError; }
    public void updateStatus(String text, boolean isError) {
        this.statusText = text != null ? text : "";
        this.statusIsError = isError;
    }
    public String sizeX() { return sizeX; }
    public void setSizeX(String v) { this.sizeX = v; }
    public String sizeY() { return sizeY; }
    public void setSizeY(String v) { this.sizeY = v; }
    public String sizeZ() { return sizeZ; }
    public void setSizeZ(String v) { this.sizeZ = v; }
    public RotationMode rotation() { return rotation; }
    public void setRotation(RotationMode r) { this.rotation = r; }
    public boolean includeEntities() { return includeEntities; }
    public void setIncludeEntities(boolean v) { this.includeEntities = v; }
    public void reset() { onReset.run(); }
    public void save() { if (canSaveOrExport()) onSave.run(); }
    public void exportStructure() { if (canSaveOrExport()) onExport.run(); }
    public void run() { onRun.run(); }
    public void done() { onDone.run(); }
    public void cancel() { onCancel.run(); }
}
