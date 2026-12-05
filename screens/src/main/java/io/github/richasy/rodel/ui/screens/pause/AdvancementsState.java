package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the World Progression workbench replacing vanilla
 * {@code AdvancementsScreen}.
 */
public final class AdvancementsState {
    public enum NodeType {
        TASK,
        GOAL,
        CHALLENGE
    }

    public enum FilterMode {
        ALL,
        DONE,
        LOCKED
    }

    public record NodeEntry(
        String id,
        @Nullable String parentId,
        String title,
        String description,
        String iconItemId,
        NodeType type,
        float gridX,
        float gridY,
        boolean done,
        boolean hasProgress,
        float progressPercent,
        @Nullable String progressText,
        boolean hidden
    ) {
        public NodeEntry {
            id = id != null ? id : "";
            title = title != null ? title : "";
            description = description != null ? description : "";
            iconItemId = iconItemId != null ? iconItemId : "";
            type = type != null ? type : NodeType.TASK;
            progressPercent = Math.max(0f, Math.min(1f, progressPercent));
        }

        public boolean isVisibleInGraph() {
            return !hidden || done;
        }

        public boolean matchesFilter(FilterMode filter, String query) {
            if (filter == FilterMode.DONE && !done) {
                return false;
            }
            if (filter == FilterMode.LOCKED && done) {
                return false;
            }
            if (query == null || query.isBlank()) {
                return true;
            }
            String q = query.trim().toLowerCase(Locale.ROOT);
            return title.toLowerCase(Locale.ROOT).contains(q)
                || description.toLowerCase(Locale.ROOT).contains(q)
                || id.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public record TabEntry(
        String rootId,
        String title,
        String iconItemId,
        int completedCount,
        int totalCount,
        List<NodeEntry> nodes
    ) {
        public TabEntry {
            rootId = rootId != null ? rootId : "";
            title = title != null ? title : "";
            iconItemId = iconItemId != null ? iconItemId : "";
            nodes = nodes != null ? List.copyOf(nodes) : List.of();
        }

        public String progressBadge() {
            return completedCount + "/" + totalCount;
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String doneLabel,
        String searchPlaceholder,
        String filterAll,
        String filterDone,
        String filterLocked,
        String resetViewLabel,
        String badgeDone,
        String badgeProgress,
        String badgeLocked,
        String typeTask,
        String typeGoal,
        String typeChallenge,
        String hintText,
        String emptyTitle,
        String emptyDesc
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "World Progression",
                "Advancements",
                "Back",
                "Done",
                "Search advancements…",
                "All",
                "Done",
                "Remaining",
                "Center",
                "Completed",
                "In Progress",
                "Locked",
                "Task",
                "Goal",
                "Challenge",
                "Drag to pan · Scroll to zoom · Click a node for details",
                "There doesn't seem to be anything here...",
                "Explore the world to unlock advancement categories."
            );
        }
    }

    private List<TabEntry> tabs;
    private final Signal<String> selectedTabId;
    private final Signal<String> selectedNodeId = new Signal<>("");
    private final Signal<String> hoveredNodeId = new Signal<>("");
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<FilterMode> filterMode = new Signal<>(FilterMode.ALL);
    private final Strings strings;
    private final @Nullable Consumer<String> onTabChanged;
    private final @Nullable Runnable onClose;
    private @Nullable Runnable inspectorSyncHook;
    private @Nullable Runnable rebuildHook;
    private @Nullable Runnable centerViewHook;

    public AdvancementsState(
        List<TabEntry> tabs,
        @Nullable String initialTabId,
        Strings strings,
        @Nullable Consumer<String> onTabChanged,
        @Nullable Runnable onClose
    ) {
        this.tabs = tabs != null ? List.copyOf(tabs) : List.of();
        String resolvedTab = resolveTabId(this.tabs, initialTabId);
        this.selectedTabId = new Signal<>(resolvedTab);
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onTabChanged = onTabChanged;
        this.onClose = onClose;
        selectDefaultNodeForActiveTab();
    }

    public List<TabEntry> tabs() {
        return tabs;
    }

    public Signal<String> selectedTabId() {
        return selectedTabId;
    }

    public Signal<String> selectedNodeId() {
        return selectedNodeId;
    }

    public Signal<String> hoveredNodeId() {
        return hoveredNodeId;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<FilterMode> filterMode() {
        return filterMode;
    }

    public Strings strings() {
        return strings;
    }

    public @Nullable TabEntry activeTab() {
        String id = selectedTabId.get();
        if (!id.isEmpty()) {
            for (TabEntry tab : tabs) {
                if (tab.rootId().equals(id)) {
                    return tab;
                }
            }
        }
        return tabs.isEmpty() ? null : tabs.getFirst();
    }

    public @Nullable NodeEntry inspectedNode() {
        TabEntry tab = activeTab();
        if (tab == null) {
            return null;
        }
        String hov = hoveredNodeId.get();
        if (!hov.isEmpty()) {
            NodeEntry found = findVisibleNode(tab, hov);
            if (found != null) {
                return found;
            }
        }
        String sel = selectedNodeId.get();
        if (!sel.isEmpty()) {
            NodeEntry found = findVisibleNode(tab, sel);
            if (found != null) {
                return found;
            }
        }
        for (NodeEntry n : tab.nodes()) {
            if (n.isVisibleInGraph()) {
                return n;
            }
        }
        return null;
    }

    public void setInspectorSyncHook(@Nullable Runnable hook) {
        this.inspectorSyncHook = hook;
    }

    public void setRebuildHook(@Nullable Runnable hook) {
        this.rebuildHook = hook;
    }

    public void setCenterViewHook(@Nullable Runnable hook) {
        this.centerViewHook = hook;
    }

    public void updateTree(List<TabEntry> newTabs, @Nullable String preferredTabId) {
        this.tabs = newTabs != null ? List.copyOf(newTabs) : List.of();
        String current = preferredTabId != null ? preferredTabId : selectedTabId.get();
        selectedTabId.set(resolveTabId(this.tabs, current));
        hoveredNodeId.set("");
        if (inspectedNode() == null) {
            selectDefaultNodeForActiveTab();
        }
        if (rebuildHook != null) {
            rebuildHook.run();
        } else if (inspectorSyncHook != null) {
            inspectorSyncHook.run();
        }
    }

    public void selectTab(String rootId, boolean notifyHost) {
        if (Objects.equals(selectedTabId.get(), rootId)) {
            return;
        }
        selectedTabId.set(rootId);
        hoveredNodeId.set("");
        selectDefaultNodeForActiveTab();
        if (notifyHost && onTabChanged != null) {
            onTabChanged.accept(rootId);
        }
        if (centerViewHook != null) {
            centerViewHook.run();
        }
        if (inspectorSyncHook != null) {
            inspectorSyncHook.run();
        }
    }

    public void selectNode(@Nullable String nodeId) {
        String next = nodeId != null ? nodeId : "";
        if (!Objects.equals(selectedNodeId.get(), next)) {
            selectedNodeId.set(next);
            if (inspectorSyncHook != null) {
                inspectorSyncHook.run();
            }
        }
    }

    public void hoverNode(@Nullable String nodeId) {
        String next = nodeId != null ? nodeId : "";
        if (!Objects.equals(hoveredNodeId.get(), next)) {
            hoveredNodeId.set(next);
            if (inspectorSyncHook != null) {
                inspectorSyncHook.run();
            }
        }
    }

    public void updateSearchQuery(String query) {
        searchQuery.set(query != null ? query : "");
        if (inspectorSyncHook != null) {
            inspectorSyncHook.run();
        }
    }

    public void updateFilterMode(FilterMode mode) {
        filterMode.set(Objects.requireNonNull(mode, "mode"));
        if (inspectorSyncHook != null) {
            inspectorSyncHook.run();
        }
    }

    public void requestCenterView() {
        if (centerViewHook != null) {
            centerViewHook.run();
        }
    }

    public void invokeClose() {
        if (onClose != null) {
            onClose.run();
        }
    }

    private void selectDefaultNodeForActiveTab() {
        TabEntry tab = activeTab();
        if (tab == null) {
            selectedNodeId.set("");
            return;
        }
        for (NodeEntry node : tab.nodes()) {
            if (node.isVisibleInGraph()) {
                selectedNodeId.set(node.id());
                return;
            }
        }
        selectedNodeId.set("");
    }

    private static String resolveTabId(List<TabEntry> tabs, @Nullable String preferred) {
        if (preferred != null && !preferred.isEmpty()) {
            for (TabEntry tab : tabs) {
                if (tab.rootId().equals(preferred)) {
                    return preferred;
                }
            }
        }
        return tabs.isEmpty() ? "" : tabs.getFirst().rootId();
    }

    private static @Nullable NodeEntry findVisibleNode(TabEntry tab, String id) {
        for (NodeEntry n : tab.nodes()) {
            if (n.isVisibleInGraph() && n.id().equals(id)) {
                return n;
            }
        }
        return null;
    }
}
