package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.scene.IconId;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.DoubleFunction;

/**
 * Pure-Java presentation model unifying all Minecraft 26.3 server-driven dialog screens
 * ({@code NoticeDialog}, {@code ConfirmationDialog}, {@code MultiActionDialog},
 * {@code DialogListDialog}, and {@code ServerLinksDialog}) along with every {@code DialogBody}
 * and {@code InputControl} type.
 */
public final class ServerDialogState {
    public enum DialogKind {
        NOTICE,
        CONFIRMATION,
        MULTI_ACTION,
        DIALOG_LIST,
        SERVER_LINKS
    }

    public record InlineLink(String id, String label, Runnable onClick) {
        public InlineLink {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
            onClick = onClick != null ? onClick : () -> {};
        }
    }

    public sealed interface BodyBlock permits PlainMessageBlock, ItemBlock {
        String id();
    }

    public record PlainMessageBlock(String id, String text, List<InlineLink> links) implements BodyBlock {
        public PlainMessageBlock {
            Objects.requireNonNull(id, "id");
            text = text != null ? text : "";
            links = links != null ? List.copyOf(links) : List.of();
        }
    }

    public record ItemBlock(
        String id,
        String itemId,
        String itemName,
        int count,
        boolean showDecorations,
        @Nullable String tooltip,
        @Nullable String description,
        List<InlineLink> descriptionLinks
    ) implements BodyBlock {
        public ItemBlock {
            Objects.requireNonNull(id, "id");
            itemId = itemId != null ? itemId : "";
            itemName = itemName != null ? itemName : "";
            count = Math.max(1, count);
            descriptionLinks = descriptionLinks != null ? List.copyOf(descriptionLinks) : List.of();
        }
    }

    public record OptionChoice(String id, String label) {
        public OptionChoice {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : id;
        }
    }

    public sealed interface InputField permits BooleanField, NumberRangeField, SingleOptionField, TextField {
        String key();
        String label();
    }

    public record BooleanField(String key, String label, boolean initial) implements InputField {
        public BooleanField {
            Objects.requireNonNull(key, "key");
            label = label != null ? label : "";
        }
    }

    public record NumberRangeField(
        String key,
        String label,
        double initialNormalized,
        double normalizedStep,
        DoubleFunction<String> displayFormatter
    ) implements InputField {
        public NumberRangeField {
            Objects.requireNonNull(key, "key");
            label = label != null ? label : "";
            initialNormalized = Math.max(0.0, Math.min(1.0, initialNormalized));
            normalizedStep = Math.max(0.0, normalizedStep);
            Objects.requireNonNull(displayFormatter, "displayFormatter");
        }
    }

    public record SingleOptionField(
        String key,
        String label,
        boolean labelVisible,
        List<OptionChoice> options,
        String initialOptionId
    ) implements InputField {
        public SingleOptionField {
            Objects.requireNonNull(key, "key");
            label = label != null ? label : "";
            options = options != null ? List.copyOf(options) : List.of();
            initialOptionId = initialOptionId != null ? initialOptionId : "";
        }
    }

    public record TextField(
        String key,
        String label,
        boolean labelVisible,
        String initialValue,
        int maxLength,
        boolean multiline
    ) implements InputField {
        public TextField {
            Objects.requireNonNull(key, "key");
            label = label != null ? label : "";
            initialValue = initialValue != null ? initialValue : "";
            maxLength = Math.max(1, maxLength);
        }
    }

    public record ActionItem(
        String id,
        String label,
        @Nullable String tooltip,
        boolean primary,
        Runnable onClick
    ) {
        public ActionItem {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
            onClick = onClick != null ? onClick : () -> {};
        }
    }

    private final DialogKind kind;
    private final IconId icon;
    private final String eyebrow;
    private final String title;
    private final String warningTooltip;
    private final boolean canCloseWithEscape;
    private final List<BodyBlock> bodyBlocks;
    private final List<InputField> inputs;
    private final List<ActionItem> bodyActions;
    private final int bodyActionColumns;
    private final List<ActionItem> footerActions;
    private final Runnable onWarningClick;
    private final Runnable onEscape;

    private final Map<String, Boolean> booleanValues = new LinkedHashMap<>();
    private final Map<String, Double> rangeValues = new LinkedHashMap<>();
    private final Map<String, String> optionValues = new LinkedHashMap<>();
    private final Map<String, String> textValues = new LinkedHashMap<>();

    public ServerDialogState(
        DialogKind kind,
        IconId icon,
        String eyebrow,
        String title,
        String warningTooltip,
        boolean canCloseWithEscape,
        List<BodyBlock> bodyBlocks,
        List<InputField> inputs,
        List<ActionItem> bodyActions,
        int bodyActionColumns,
        List<ActionItem> footerActions,
        Runnable onWarningClick,
        Runnable onEscape
    ) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.icon = Objects.requireNonNull(icon, "icon");
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.warningTooltip = warningTooltip != null ? warningTooltip : "";
        this.canCloseWithEscape = canCloseWithEscape;
        this.bodyBlocks = bodyBlocks != null ? List.copyOf(bodyBlocks) : List.of();
        this.inputs = inputs != null ? List.copyOf(inputs) : List.of();
        this.bodyActions = bodyActions != null ? List.copyOf(bodyActions) : List.of();
        this.bodyActionColumns = Math.max(1, bodyActionColumns);
        this.footerActions = footerActions != null ? List.copyOf(footerActions) : List.of();
        this.onWarningClick = onWarningClick != null ? onWarningClick : () -> {};
        this.onEscape = onEscape != null ? onEscape : () -> {};

        for (InputField field : this.inputs) {
            if (field instanceof BooleanField bf) {
                booleanValues.put(bf.key(), bf.initial());
            } else if (field instanceof NumberRangeField nf) {
                rangeValues.put(nf.key(), nf.initialNormalized());
            } else if (field instanceof SingleOptionField sf) {
                String init = sf.initialOptionId();
                if (init.isEmpty() && !sf.options().isEmpty()) {
                    init = sf.options().getFirst().id();
                }
                optionValues.put(sf.key(), init);
            } else if (field instanceof TextField tf) {
                textValues.put(tf.key(), tf.initialValue());
            }
        }
    }

    public DialogKind kind() {
        return kind;
    }

    public IconId icon() {
        return icon;
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String warningTooltip() {
        return warningTooltip;
    }

    public boolean canCloseWithEscape() {
        return canCloseWithEscape;
    }

    public List<BodyBlock> bodyBlocks() {
        return bodyBlocks;
    }

    public List<InputField> inputs() {
        return inputs;
    }

    public List<ActionItem> bodyActions() {
        return bodyActions;
    }

    public int bodyActionColumns() {
        return bodyActionColumns;
    }

    public List<ActionItem> footerActions() {
        return footerActions;
    }

    public boolean booleanValue(String key) {
        return Boolean.TRUE.equals(booleanValues.get(key));
    }

    public void setBooleanValue(String key, boolean value) {
        booleanValues.put(key, value);
    }

    public double rangeValue(String key) {
        return rangeValues.getOrDefault(key, 0.0);
    }

    public void setRangeValue(String key, double value) {
        rangeValues.put(key, Math.max(0.0, Math.min(1.0, value)));
    }

    public String optionValue(String key) {
        return optionValues.getOrDefault(key, "");
    }

    public void setOptionValue(String key, String optionId) {
        optionValues.put(key, optionId != null ? optionId : "");
    }

    public String textValue(String key) {
        return textValues.getOrDefault(key, "");
    }

    public void setTextValue(String key, String text) {
        textValues.put(key, text != null ? text : "");
    }

    public void invokeWarning() {
        onWarningClick.run();
    }

    public void invokeEscape() {
        if (canCloseWithEscape) {
            onEscape.run();
        }
    }
}
