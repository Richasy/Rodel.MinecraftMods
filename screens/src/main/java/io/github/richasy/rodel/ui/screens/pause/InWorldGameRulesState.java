package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.screens.worlds.GameRuleEntryModel;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/**
 * Pure-Java presentation model for the In-World Live Game Rules Editor
 * ({@code InWorldGameRulesScreen}). Reuses {@link GameRuleEntryModel} from the Create World
 * workbench while supporting async server-rule loading, diff-based dirty tracking against initial
 * server values, integer validation, and discard confirmation.
 */
public final class InWorldGameRulesState {
    public static final String CATEGORY_ALL = "__all__";

    private final Signal<Boolean> loading;
    private final Signal<String> categoryFilter = new Signal<>(CATEGORY_ALL);
    private final Signal<String> filterQuery = new Signal<>("");
    private final Set<String> invalidRuleIds = new LinkedHashSet<>();

    private List<GameRuleEntryModel> rules;
    private final IntSupplier pendingChangeCounter;
    private final BooleanSupplier hasPendingSupplier;
    private final Runnable onApply;
    private final Runnable onDiscardAndClose;
    private final Runnable onRevertPending;
    private final InWorldGameRulesStrings strings;

    private @Nullable Runnable viewSyncCallback;
    private @Nullable Runnable rulesLoadedCallback;
    private @Nullable Runnable discardPromptCallback;

    public InWorldGameRulesState(
        boolean initiallyLoading,
        List<GameRuleEntryModel> initialRules,
        IntSupplier pendingChangeCounter,
        BooleanSupplier hasPendingSupplier,
        Runnable onApply,
        Runnable onDiscardAndClose,
        Runnable onRevertPending,
        InWorldGameRulesStrings strings
    ) {
        this.loading = new Signal<>(initiallyLoading);
        this.rules = initialRules != null ? List.copyOf(initialRules) : List.of();
        this.pendingChangeCounter = pendingChangeCounter != null ? pendingChangeCounter : () -> 0;
        this.hasPendingSupplier = hasPendingSupplier != null ? hasPendingSupplier : () -> pendingChanges() > 0;
        this.onApply = onApply != null ? onApply : () -> {};
        this.onDiscardAndClose = onDiscardAndClose != null ? onDiscardAndClose : () -> {};
        this.onRevertPending = onRevertPending != null ? onRevertPending : () -> {};
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public Signal<Boolean> loading() {
        return loading;
    }

    public Signal<String> categoryFilter() {
        return categoryFilter;
    }

    public Signal<String> filterQuery() {
        return filterQuery;
    }

    public List<GameRuleEntryModel> rules() {
        return rules;
    }

    public InWorldGameRulesStrings strings() {
        return strings;
    }

    public void setRulesLoaded(List<GameRuleEntryModel> loadedRules) {
        this.rules = loadedRules != null ? List.copyOf(loadedRules) : List.of();
        this.invalidRuleIds.clear();
        this.loading.set(false);
        Runnable cb = rulesLoadedCallback;
        if (cb != null) {
            cb.run();
        } else {
            syncView();
        }
    }

    public void setRuleInvalid(String ruleId, boolean invalid) {
        if (invalid) {
            invalidRuleIds.add(ruleId);
        } else {
            invalidRuleIds.remove(ruleId);
        }
        syncView();
    }

    public boolean hasInvalidRules() {
        return !invalidRuleIds.isEmpty();
    }

    public int pendingChanges() {
        return Math.max(0, pendingChangeCounter.getAsInt());
    }

    public boolean hasPendingChanges() {
        return hasPendingSupplier.getAsBoolean();
    }

    public boolean canApply() {
        return !loading.get() && !hasInvalidRules();
    }

    public void invokeApply() {
        if (canApply()) {
            onApply.run();
        }
    }

    public void invokeCancelOrBack() {
        if (!loading.get() && hasPendingChanges()) {
            Runnable prompt = discardPromptCallback;
            if (prompt != null) {
                prompt.run();
                return;
            }
        }
        onDiscardAndClose.run();
    }

    public void invokeDiscardAndClose() {
        onDiscardAndClose.run();
    }

    public void invokeRevertPending() {
        invalidRuleIds.clear();
        onRevertPending.run();
        syncView();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void setRulesLoadedCallback(@Nullable Runnable callback) {
        this.rulesLoadedCallback = callback;
    }

    public void setDiscardPromptCallback(@Nullable Runnable callback) {
        this.discardPromptCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }
}
