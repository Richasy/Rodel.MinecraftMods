package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.ActionItem;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.BodyBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.BooleanField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.DialogKind;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.InlineLink;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.InputField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.ItemBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.NumberRangeField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.OptionChoice;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.PlainMessageBlock;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.SingleOptionField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogState.TextField;
import io.github.richasy.rodel.ui.screens.system.ServerDialogView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.ServerLinks;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.ButtonListDialog;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.DialogListDialog;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.ServerLinksDialog;
import net.minecraft.server.dialog.SimpleDialog;
import net.minecraft.server.dialog.action.Action;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.ItemBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.BooleanInput;
import net.minecraft.server.dialog.input.InputControl;
import net.minecraft.server.dialog.input.NumberRangeInput;
import net.minecraft.server.dialog.input.SingleOptionInput;
import net.minecraft.server.dialog.input.TextInput;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified architectural MC 26.3 Server Dialog screen extending {@link DialogScreen} so
 * {@code ClientCommonPacketListenerImpl.showDialog} and {@code handleClearDialog} recognize
 * {@code screen instanceof DialogScreen} and read {@link #previousScreen()} natively.
 * Supports {@link SimpleDialog} ({@link NoticeDialog}, {@link ConfirmationDialog}),
 * {@link MultiActionDialog}, {@link DialogListDialog}, and {@link ServerLinksDialog},
 * along with every {@link DialogBody} and {@link InputControl} type.
 */
public final class RodelServerDialogScreen extends DialogScreen<Dialog> implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final Dialog dialogData;
    private final @Nullable Screen prevScreen;
    private final DialogConnectionAccess access;
    private final Map<String, Action.ValueGetter> valueGetters = new LinkedHashMap<>();

    private @Nullable ServerDialogState state;
    private boolean shortcutsRegistered;
    private boolean playedEntrance;

    public RodelServerDialogScreen(
        @Nullable Screen previousScreen,
        Dialog dialog,
        DialogConnectionAccess connectionAccess
    ) {
        super(previousScreen, dialog, connectionAccess);
        this.dialogData = dialog;
        this.prevScreen = previousScreen;
        this.access = connectionAccess;
    }

    public static RodelServerDialogScreen fromVanilla(DialogScreen<?> vanilla) {
        return new RodelServerDialogScreen(
            vanilla.previousScreen,
            vanilla.dialog,
            vanilla.connectionAccess
        );
    }

    public @Nullable ServerDialogState state() {
        return state;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildState();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = ServerDialogView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            ServerDialogView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            ServerDialogView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(prevScreen)
            );
        }
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    public boolean isPauseScreen() {
        return dialogData.common().pause();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void onClose() {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), prevScreen, "server-dialog-backdrop");
        Optional<ClickEvent> cancelEvent = dialogData.onCancel()
            .flatMap(action -> action.createAction(valueGetters));
        runAction(cancelEvent, DialogAction.CLOSE);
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

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                RodelBackdropScreen.requestLivingStylizedBackdrop(
                    host,
                    mouseX,
                    mouseY,
                    width,
                    height,
                    preferredThemeMode() == ThemeMode.LIGHT
                );
            } else {
                extractPanorama(graphics);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelServerDialogScreen",
            (w, h) -> ServerDialogView.compose(state, w, h)
        );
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
    public boolean keyPressed(KeyEvent event) {
        return host.keyPressed(event);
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
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private ServerDialogState buildState() {
        DialogKind kind = resolveKind(dialogData);
        IconId icon = resolveIcon(kind);
        String eyebrow = resolveEyebrow(kind);

        List<BodyBlock> bodyBlocks = buildBodyBlocks(dialogData.common().body());
        List<InputField> inputFields = buildInputFields(dialogData.common().inputs());

        List<ActionItem> bodyActions = new ArrayList<>();
        List<ActionItem> footerActions = new ArrayList<>();
        int columns = 1;

        if (dialogData instanceof SimpleDialog simple) {
            List<ActionButton> mains = simple.mainActions();
            for (int i = 0; i < mains.size(); i++) {
                ActionButton ab = mains.get(i);
                footerActions.add(toActionItem("main-" + i, ab, i == 0));
            }
        } else if (dialogData instanceof ButtonListDialog buttonList) {
            columns = Math.max(1, buttonList.columns());
            if (buttonList instanceof MultiActionDialog multi) {
                List<ActionButton> actions = multi.actions();
                for (int i = 0; i < actions.size(); i++) {
                    bodyActions.add(toActionItem("action-" + i, actions.get(i), false));
                }
            } else if (buttonList instanceof DialogListDialog dialogList) {
                int idx = 0;
                for (Holder<Dialog> holder : dialogList.dialogs()) {
                    Component label = holder.value().common().computeExternalTitle();
                    Action clickAction = new StaticAction(new ClickEvent.ShowDialog(holder));
                    int current = idx++;
                    bodyActions.add(new ActionItem(
                        "subdialog-" + current,
                        label.getString(),
                        null,
                        false,
                        () -> executeDialogAction(Optional.of(clickAction))
                    ));
                }
            } else if (buttonList instanceof ServerLinksDialog) {
                List<ServerLinks.Entry> entries = access.serverLinks().entries();
                for (int i = 0; i < entries.size(); i++) {
                    ServerLinks.Entry entry = entries.get(i);
                    Action openUrl = new StaticAction(new ClickEvent.OpenUrl(entry.link()));
                    bodyActions.add(new ActionItem(
                        "link-" + i,
                        entry.displayName().getString(),
                        entry.link().toString(),
                        false,
                        () -> executeDialogAction(Optional.of(openUrl))
                    ));
                }
            }
            buttonList.exitAction().ifPresent(exit ->
                footerActions.add(toActionItem("exit", exit, false))
            );
        }

        ServerDialogState built = new ServerDialogState(
            kind,
            icon,
            eyebrow,
            dialogData.common().title().getString(),
            Component.translatable("rodel_ui.dialog.warning_tooltip").getString(),
            dialogData.common().canCloseWithEscape(),
            bodyBlocks,
            inputFields,
            bodyActions,
            columns,
            footerActions,
            this::openWarningScreen,
            this::onClose
        );
        bindValueGetters(built, dialogData.common().inputs());
        return built;
    }

    private List<BodyBlock> buildBodyBlocks(List<DialogBody> bodies) {
        List<BodyBlock> result = new ArrayList<>();
        int idx = 0;
        for (DialogBody body : bodies) {
            String blockId = "b" + (idx++);
            if (body instanceof PlainMessage plain) {
                List<InlineLink> links = extractComponentLinks(plain.contents(), blockId);
                result.add(new PlainMessageBlock(blockId, plain.contents().getString(), links));
            } else if (body instanceof ItemBody itemBody) {
                Item item = itemBody.item().item().value();
                String itemId = BuiltInRegistries.ITEM.getKey(item).toString();
                int count = itemBody.item().count();
                String hoverName = resolveItemName(itemBody, item);
                String descText = itemBody.description().map(pm -> pm.contents().getString()).orElse(null);
                List<InlineLink> descLinks = itemBody.description()
                    .map(pm -> extractComponentLinks(pm.contents(), blockId + "-desc"))
                    .orElse(List.of());
                result.add(new ItemBlock(
                    blockId,
                    itemId,
                    hoverName,
                    count,
                    itemBody.showDecorations(),
                    itemBody.showTooltip() ? hoverName : null,
                    descText,
                    descLinks
                ));
            }
        }
        return result;
    }

    private static String resolveItemName(ItemBody itemBody, Item item) {
        try {
            ItemStack stack = itemBody.item().create();
            if (!stack.isEmpty()) {
                return stack.getHoverName().getString();
            }
        } catch (RuntimeException ignored) {
            // Fall back to the item's translated description ID below.
        }
        return Component.translatable(item.getDescriptionId()).getString();
    }

    private List<InlineLink> extractComponentLinks(Component component, String prefix) {
        List<InlineLink> links = new ArrayList<>();
        int[] idx = {0};
        component.visitWithoutResult((style, text) -> {
            ClickEvent clickEvent = style.getClickEvent();
            if (clickEvent != null) {
                String label = text != null ? text.strip() : "";
                if (!label.isEmpty()) {
                    links.add(new InlineLink(
                        prefix + "-" + (idx[0]++),
                        label,
                        () -> {
                            playClickSound();
                            runAction(Optional.of(clickEvent));
                        }
                    ));
                }
            }
            return Optional.empty();
        }, Style.EMPTY);
        return links;
    }

    private List<InputField> buildInputFields(List<Input> inputs) {
        List<InputField> fields = new ArrayList<>();
        for (Input input : inputs) {
            String key = input.key();
            InputControl control = input.control();
            if (control instanceof BooleanInput boolInput) {
                fields.add(new BooleanField(key, boolInput.label().getString(), boolInput.initial()));
            } else if (control instanceof NumberRangeInput rangeInput) {
                NumberRangeInput.RangeInfo info = rangeInput.rangeInfo();
                double initialNorm = info.initialSliderValue();
                double stepNorm = info.step()
                    .map(step -> {
                        float span = Math.abs(info.end() - info.start());
                        return span > 1e-6f ? (double) (step / span) : 0.0;
                    })
                    .orElse(0.0);
                fields.add(new NumberRangeField(
                    key,
                    rangeInput.label().getString(),
                    initialNorm,
                    stepNorm,
                    sliderVal -> rangeInput.computeLabel(
                        formatRangeValue(info.computeScaledValue((float) sliderVal))
                    ).getString()
                ));
            } else if (control instanceof SingleOptionInput optionInput) {
                List<OptionChoice> choices = new ArrayList<>();
                for (SingleOptionInput.Entry entry : optionInput.entries()) {
                    choices.add(new OptionChoice(entry.id(), entry.displayOrDefault().getString()));
                }
                String initialId = optionInput.initial()
                    .map(SingleOptionInput.Entry::id)
                    .orElseGet(() -> optionInput.entries().isEmpty() ? "" : optionInput.entries().getFirst().id());
                fields.add(new SingleOptionField(
                    key,
                    optionInput.label().getString(),
                    optionInput.labelVisible(),
                    choices,
                    initialId
                ));
            } else if (control instanceof TextInput textInput) {
                fields.add(new TextField(
                    key,
                    textInput.label().getString(),
                    textInput.labelVisible(),
                    textInput.initial(),
                    textInput.maxLength(),
                    textInput.multiline().isPresent()
                ));
            }
        }
        return fields;
    }

    private void bindValueGetters(ServerDialogState dialogState, List<Input> inputs) {
        valueGetters.clear();
        for (Input input : inputs) {
            String key = input.key();
            InputControl control = input.control();
            if (control instanceof BooleanInput boolInput) {
                valueGetters.put(key, new Action.ValueGetter() {
                    @Override
                    public String asTemplateSubstitution() {
                        return dialogState.booleanValue(key) ? boolInput.onTrue() : boolInput.onFalse();
                    }

                    @Override
                    public Tag asTag() {
                        return ByteTag.valueOf(dialogState.booleanValue(key));
                    }
                });
            } else if (control instanceof NumberRangeInput rangeInput) {
                NumberRangeInput.RangeInfo info = rangeInput.rangeInfo();
                valueGetters.put(key, new Action.ValueGetter() {
                    @Override
                    public String asTemplateSubstitution() {
                        float scaled = info.computeScaledValue((float) dialogState.rangeValue(key));
                        return formatRangeValue(scaled);
                    }

                    @Override
                    public Tag asTag() {
                        float scaled = info.computeScaledValue((float) dialogState.rangeValue(key));
                        return FloatTag.valueOf(scaled);
                    }
                });
            } else if (control instanceof SingleOptionInput) {
                valueGetters.put(key, Action.ValueGetter.of(() -> dialogState.optionValue(key)));
            } else if (control instanceof TextInput) {
                valueGetters.put(key, new Action.ValueGetter() {
                    @Override
                    public String asTemplateSubstitution() {
                        return StringTag.escapeWithoutQuotes(dialogState.textValue(key));
                    }

                    @Override
                    public Tag asTag() {
                        return StringTag.valueOf(dialogState.textValue(key));
                    }
                });
            }
        }
    }

    private ActionItem toActionItem(String id, ActionButton ab, boolean primary) {
        String label = ab.button().label().getString();
        String tooltip = ab.button().tooltip().map(Component::getString).orElse(null);
        return new ActionItem(
            id,
            label,
            tooltip,
            primary,
            () -> executeDialogAction(ab.action())
        );
    }

    private void executeDialogAction(Optional<Action> actionOpt) {
        playClickSound();
        Optional<ClickEvent> clickEvent = actionOpt.flatMap(action -> action.createAction(valueGetters));
        runAction(clickEvent);
    }

    private void openWarningScreen() {
        playClickSound();
        if (minecraft != null) {
            minecraft.gui.setScreen(DialogScreen.WarningScreen.create(minecraft, access, this));
        }
    }

    private static DialogKind resolveKind(Dialog dialog) {
        if (dialog instanceof NoticeDialog) {
            return DialogKind.NOTICE;
        }
        if (dialog instanceof ConfirmationDialog) {
            return DialogKind.CONFIRMATION;
        }
        if (dialog instanceof DialogListDialog) {
            return DialogKind.DIALOG_LIST;
        }
        if (dialog instanceof ServerLinksDialog) {
            return DialogKind.SERVER_LINKS;
        }
        return DialogKind.MULTI_ACTION;
    }

    private static IconId resolveIcon(DialogKind kind) {
        return switch (kind) {
            case NOTICE -> IconId.INFO;
            case CONFIRMATION -> IconId.SHIELD;
            case MULTI_ACTION, DIALOG_LIST -> IconId.SERVER;
            case SERVER_LINKS -> IconId.LINK;
        };
    }

    private static String resolveEyebrow(DialogKind kind) {
        String key = switch (kind) {
            case NOTICE -> "rodel_ui.dialog.eyebrow.notice";
            case CONFIRMATION -> "rodel_ui.dialog.eyebrow.confirm";
            case MULTI_ACTION, DIALOG_LIST -> "rodel_ui.dialog.eyebrow.actions";
            case SERVER_LINKS -> "rodel_ui.dialog.eyebrow.links";
        };
        return Component.translatable(key).getString();
    }

    private static String formatRangeValue(float value) {
        int asInt = (int) value;
        return (float) asInt == value ? Integer.toString(asInt) : Float.toString(value);
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }
}
