package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Pure-Java presentation model for standalone {@code ManageServerScreen} routes.
 */
public final class ManageServerState {
    @FunctionalInterface
    public interface SubmitCallback {
        void onSubmit(String serverName, String serverAddress, String packPolicy);
    }

    private final String eyebrow;
    private final String title;
    private final String subtitle;
    private final String nameLabel;
    private final String namePlaceholder;
    private final String addressLabel;
    private final String addressPlaceholder;
    private final String packPolicyLabel;
    private final String packPromptLabel;
    private final String packEnabledLabel;
    private final String packDisabledLabel;
    private final String invalidAddressMessage;
    private final String doneLabel;
    private final String cancelLabel;
    private final Signal<String> serverName;
    private final Signal<String> serverAddress;
    private final Signal<String> packPolicy;
    private final Signal<Boolean> validAddress;
    private final Predicate<String> addressValidator;
    private final SubmitCallback onSubmit;
    private final Runnable onCancel;
    private final Runnable onEscape;

    private @Nullable Runnable viewSyncCallback;

    public ManageServerState(
        String eyebrow,
        String title,
        String subtitle,
        String nameLabel,
        String namePlaceholder,
        String addressLabel,
        String addressPlaceholder,
        String packPolicyLabel,
        String packPromptLabel,
        String packEnabledLabel,
        String packDisabledLabel,
        String invalidAddressMessage,
        String doneLabel,
        String cancelLabel,
        String initialName,
        String initialAddress,
        String initialPackPolicy,
        Predicate<String> addressValidator,
        SubmitCallback onSubmit,
        Runnable onCancel,
        Runnable onEscape
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.subtitle = subtitle != null ? subtitle : "";
        this.nameLabel = nameLabel != null ? nameLabel : "";
        this.namePlaceholder = namePlaceholder != null ? namePlaceholder : "";
        this.addressLabel = addressLabel != null ? addressLabel : "";
        this.addressPlaceholder = addressPlaceholder != null ? addressPlaceholder : "";
        this.packPolicyLabel = packPolicyLabel != null ? packPolicyLabel : "";
        this.packPromptLabel = packPromptLabel != null ? packPromptLabel : "";
        this.packEnabledLabel = packEnabledLabel != null ? packEnabledLabel : "";
        this.packDisabledLabel = packDisabledLabel != null ? packDisabledLabel : "";
        this.invalidAddressMessage = invalidAddressMessage != null ? invalidAddressMessage : "";
        this.doneLabel = doneLabel != null ? doneLabel : "";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "";
        this.addressValidator = Objects.requireNonNull(addressValidator, "addressValidator");
        this.onSubmit = onSubmit != null ? onSubmit : (n, a, p) -> {};
        this.onCancel = onCancel != null ? onCancel : () -> {};
        this.onEscape = onEscape != null ? onEscape : this.onCancel;

        String nameInit = initialName != null ? initialName : "";
        String addrInit = initialAddress != null ? initialAddress : "";
        String policyInit = initialPackPolicy != null && !initialPackPolicy.isBlank()
            ? initialPackPolicy
            : ServerEntryModel.PACK_POLICY_PROMPT;
        this.serverName = new Signal<>(nameInit);
        this.serverAddress = new Signal<>(addrInit);
        this.packPolicy = new Signal<>(policyInit);
        this.validAddress = new Signal<>(validate(addrInit));
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String subtitle() {
        return subtitle;
    }

    public String nameLabel() {
        return nameLabel;
    }

    public String namePlaceholder() {
        return namePlaceholder;
    }

    public String addressLabel() {
        return addressLabel;
    }

    public String addressPlaceholder() {
        return addressPlaceholder;
    }

    public String packPolicyLabel() {
        return packPolicyLabel;
    }

    public String packPromptLabel() {
        return packPromptLabel;
    }

    public String packEnabledLabel() {
        return packEnabledLabel;
    }

    public String packDisabledLabel() {
        return packDisabledLabel;
    }

    public String invalidAddressMessage() {
        return invalidAddressMessage;
    }

    public String doneLabel() {
        return doneLabel;
    }

    public String cancelLabel() {
        return cancelLabel;
    }

    public Signal<String> serverName() {
        return serverName;
    }

    public Signal<String> serverAddress() {
        return serverAddress;
    }

    public Signal<String> packPolicy() {
        return packPolicy;
    }

    public Signal<Boolean> validAddress() {
        return validAddress;
    }

    public void updateName(String next) {
        serverName.set(next != null ? next : "");
    }

    public void updateAddress(String next) {
        String value = next != null ? next : "";
        serverAddress.set(value);
        validAddress.set(validate(value));
        syncView();
    }

    public void updatePackPolicy(String next) {
        if (next != null && !next.isBlank()) {
            packPolicy.set(next);
            syncView();
        }
    }

    public void submit() {
        String addr = serverAddress.get().trim();
        if (!validate(addr)) {
            validAddress.set(false);
            syncView();
            return;
        }
        onSubmit.onSubmit(serverName.get().trim(), addr, packPolicy.get());
    }

    public void cancel() {
        onCancel.run();
    }

    public void escape() {
        onEscape.run();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }

    private boolean validate(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        return addressValidator.test(raw.trim());
    }
}
