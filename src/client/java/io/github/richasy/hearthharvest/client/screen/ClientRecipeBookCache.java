package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.content.recipe.KitchenRecipeSync.KitchenRecipeBookSyncPayload;
import io.github.richasy.hearthharvest.content.recipe.KitchenRecipeSync.KitchenRecipeEntry;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Client-side cache of live server-synced kitchen recipes powering the built-in Recipe Book drawer
 * on Cooking Pot, Fermentation Keg, and Copper Kettle screens.
 */
public final class ClientRecipeBookCache {
    private static final Map<WorkstationRecipeStation, List<KitchenRecipeEntry>> BY_STATION =
        new EnumMap<>(WorkstationRecipeStation.class);
    private static boolean registered;

    private ClientRecipeBookCache() {}

    /** Registers client packet receiver and disconnect cleanup hook. */
    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        ClientPlayNetworking.registerGlobalReceiver(KitchenRecipeBookSyncPayload.TYPE, (payload, context) ->
            context.client().execute(() -> update(payload.entries()))
        );
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    /** Replaces cached recipes with a fresh snapshot from the server. */
    public static void update(List<KitchenRecipeEntry> entries) {
        Map<WorkstationRecipeStation, List<KitchenRecipeEntry>> grouped = new EnumMap<>(WorkstationRecipeStation.class);
        for (WorkstationRecipeStation station : WorkstationRecipeStation.values()) {
            grouped.put(station, new ArrayList<>());
        }
        for (KitchenRecipeEntry entry : entries) {
            grouped.get(entry.station()).add(entry);
        }
        BY_STATION.clear();
        for (var e : grouped.entrySet()) {
            BY_STATION.put(e.getKey(), List.copyOf(e.getValue()));
        }
    }

    /** Clears cached recipes on world disconnect. */
    public static void clear() {
        BY_STATION.clear();
    }

    /** Returns the synced recipe list for {@code station}. */
    public static List<KitchenRecipeEntry> entriesFor(WorkstationRecipeStation station) {
        return BY_STATION.getOrDefault(station, List.of());
    }

    /** Returns total synced recipes across all four kitchen stations. */
    public static int totalCount() {
        int sum = 0;
        for (List<KitchenRecipeEntry> list : BY_STATION.values()) {
            sum += list.size();
        }
        return sum;
    }
}
