package io.github.richasy.rodel.ui.screens.ingame;

import java.util.function.Predicate;

/**
 * Pure-Java presentation model for {@code JigsawBlockEditScreen}.
 */
public final class JigsawBlockState {
    public enum JointMode {
        ROLLABLE,
        ALIGNED
    }

    public record Strings(
        String eyebrow,
        String title,
        String poolLabel,
        String nameLabel,
        String targetLabel,
        String finalStateLabel,
        String selectionPriorityLabel,
        String selectionPriorityTooltip,
        String placementPriorityLabel,
        String placementPriorityTooltip,
        String jointLabel,
        String jointRollable,
        String jointAligned,
        String levelsLabel,
        String keepJigsawsLabel,
        String generateLabel,
        String invalidIdHint,
        String doneLabel,
        String cancelLabel
    ) {}

    private final Strings strings;
    private final boolean verticalOrientation;
    private final Predicate<String> identifierValidator;
    private final Runnable onGenerate;
    private final Runnable onDone;
    private final Runnable onCancel;

    private String pool;
    private String name;
    private String target;
    private String finalState;
    private String selectionPriority;
    private String placementPriority;
    private JointMode joint;
    private int levels;
    private boolean keepJigsaws;

    public JigsawBlockState(
        Strings strings,
        boolean verticalOrientation,
        String pool,
        String name,
        String target,
        String finalState,
        String selectionPriority,
        String placementPriority,
        JointMode joint,
        int levels,
        boolean keepJigsaws,
        Predicate<String> identifierValidator,
        Runnable onGenerate,
        Runnable onDone,
        Runnable onCancel
    ) {
        this.strings = strings;
        this.verticalOrientation = verticalOrientation;
        this.pool = pool;
        this.name = name;
        this.target = target;
        this.finalState = finalState;
        this.selectionPriority = selectionPriority;
        this.placementPriority = placementPriority;
        this.joint = joint;
        this.levels = Math.max(0, Math.min(20, levels));
        this.keepJigsaws = keepJigsaws;
        this.identifierValidator = identifierValidator;
        this.onGenerate = onGenerate;
        this.onDone = onDone;
        this.onCancel = onCancel;
    }

    public Strings strings() { return strings; }
    public boolean isVerticalOrientation() { return verticalOrientation; }
    public String pool() { return pool; }
    public void setPool(String v) { this.pool = v; }
    public String name() { return name; }
    public void setName(String v) { this.name = v; }
    public String target() { return target; }
    public void setTarget(String v) { this.target = v; }
    public String finalState() { return finalState; }
    public void setFinalState(String v) { this.finalState = v; }
    public String selectionPriority() { return selectionPriority; }
    public void setSelectionPriority(String v) { this.selectionPriority = v; }
    public String placementPriority() { return placementPriority; }
    public void setPlacementPriority(String v) { this.placementPriority = v; }
    public JointMode joint() { return joint; }
    public void setJoint(JointMode j) { this.joint = j; }
    public int levels() { return levels; }
    public void setLevels(int l) { this.levels = Math.max(0, Math.min(20, l)); }
    public boolean keepJigsaws() { return keepJigsaws; }
    public void setKeepJigsaws(boolean k) { this.keepJigsaws = k; }

    public boolean isIdentifierValid(String raw) {
        return raw != null && identifierValidator.test(raw);
    }

    public boolean allIdentifiersValid() {
        return isIdentifierValid(pool) && isIdentifierValid(name) && isIdentifierValid(target);
    }

    public void generate() {
        if (allIdentifiersValid()) {
            onGenerate.run();
        }
    }

    public void done() {
        if (allIdentifiersValid()) {
            onDone.run();
        }
    }

    public void cancel() {
        onCancel.run();
    }
}
