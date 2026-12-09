package io.github.richasy.hearthharvest.content.recipe;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CookingPotMenu;
import io.github.richasy.hearthharvest.content.workstation.KegBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KegMenu;
import io.github.richasy.hearthharvest.content.workstation.KettleBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KettleMenu;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Native Minecraft 26.3 networking bridge synchronizing live data-driven Cooking Pot, Fermentation
 * Keg, Copper Kettle, and Cutting Board recipes to clients for the built-in Workstation Recipe Book,
 * and handling server-authoritative inventory quick-fill requests.
 */
public final class KitchenRecipeSync {
    private static final int MAX_DISPLAY_ITEMS_PER_INGREDIENT = 12;
    private static final int MAX_SHIFT_FILL_BATCHES = 16;
    private static boolean registered;

    private KitchenRecipeSync() {}

    /** Serialized recipe projection displayed inside the client Workstation Recipe Book drawer. */
    public record KitchenRecipeEntry(
        int stationId,
        Identifier recipeId,
        ItemStack result,
        List<List<ItemStack>> ingredients,
        ItemStack extraSlot,
        ItemStack container,
        int minTierLevel,
        int maxTierLevel,
        boolean needWater,
        int processTicks
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, KitchenRecipeEntry> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public KitchenRecipeEntry decode(RegistryFriendlyByteBuf buf) {
                int stationId = buf.readVarInt();
                Identifier recipeId = Identifier.STREAM_CODEC.decode(buf);
                ItemStack result = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                int ingCount = buf.readVarInt();
                List<List<ItemStack>> ingredients = new ArrayList<>(ingCount);
                for (int i = 0; i < ingCount; i++) {
                    int choiceCount = buf.readVarInt();
                    List<ItemStack> choices = new ArrayList<>(choiceCount);
                    for (int j = 0; j < choiceCount; j++) {
                        choices.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                    }
                    ingredients.add(List.copyOf(choices));
                }
                ItemStack extraSlot = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                ItemStack container = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                int minTier = buf.readByte();
                int maxTier = buf.readByte();
                boolean needWater = buf.readBoolean();
                int processTicks = buf.readVarInt();
                return new KitchenRecipeEntry(
                    stationId,
                    recipeId,
                    result,
                    List.copyOf(ingredients),
                    extraSlot,
                    container,
                    minTier,
                    maxTier,
                    needWater,
                    processTicks
                );
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, KitchenRecipeEntry entry) {
                buf.writeVarInt(entry.stationId);
                Identifier.STREAM_CODEC.encode(buf, entry.recipeId);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, entry.result);
                buf.writeVarInt(entry.ingredients.size());
                for (List<ItemStack> choices : entry.ingredients) {
                    buf.writeVarInt(choices.size());
                    for (ItemStack choice : choices) {
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, choice);
                    }
                }
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, entry.extraSlot);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, entry.container);
                buf.writeByte(entry.minTierLevel);
                buf.writeByte(entry.maxTierLevel);
                buf.writeBoolean(entry.needWater);
                buf.writeVarInt(entry.processTicks);
            }
        };

        /** Returns the typed workstation category for this entry. */
        public WorkstationRecipeStation station() {
            return WorkstationRecipeStation.fromId(stationId);
        }
    }

    /** S2C payload pushing the complete live kitchen recipe catalog on join and data pack reload. */
    public record KitchenRecipeBookSyncPayload(List<KitchenRecipeEntry> entries) implements CustomPacketPayload {
        public static final Type<KitchenRecipeBookSyncPayload> TYPE = new Type<>(HearthHarvestApi.id("kitchen_recipe_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, KitchenRecipeBookSyncPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public KitchenRecipeBookSyncPayload decode(RegistryFriendlyByteBuf buf) {
                int count = buf.readVarInt();
                List<KitchenRecipeEntry> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    list.add(KitchenRecipeEntry.STREAM_CODEC.decode(buf));
                }
                return new KitchenRecipeBookSyncPayload(List.copyOf(list));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, KitchenRecipeBookSyncPayload payload) {
                buf.writeVarInt(payload.entries.size());
                for (KitchenRecipeEntry entry : payload.entries) {
                    KitchenRecipeEntry.STREAM_CODEC.encode(buf, entry);
                }
            }
        };

        @Override
        public Type<KitchenRecipeBookSyncPayload> type() {
            return TYPE;
        }
    }

    /** C2S payload requesting server-authoritative ingredient transfer from inventory into an open workstation. */
    public record KitchenRecipeFillPayload(
        int containerId,
        int stationId,
        Identifier recipeId,
        boolean fillMax
    ) implements CustomPacketPayload {
        public static final Type<KitchenRecipeFillPayload> TYPE = new Type<>(HearthHarvestApi.id("kitchen_recipe_fill"));
        public static final StreamCodec<RegistryFriendlyByteBuf, KitchenRecipeFillPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public KitchenRecipeFillPayload decode(RegistryFriendlyByteBuf buf) {
                int containerId = buf.readVarInt();
                int stationId = buf.readVarInt();
                Identifier recipeId = Identifier.STREAM_CODEC.decode(buf);
                boolean fillMax = buf.readBoolean();
                return new KitchenRecipeFillPayload(containerId, stationId, recipeId, fillMax);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, KitchenRecipeFillPayload payload) {
                buf.writeVarInt(payload.containerId);
                buf.writeVarInt(payload.stationId);
                Identifier.STREAM_CODEC.encode(buf, payload.recipeId);
                buf.writeBoolean(payload.fillMax);
            }
        };

        @Override
        public Type<KitchenRecipeFillPayload> type() {
            return TYPE;
        }
    }

    /** Registers S2C/C2S payload codecs, data-pack sync hook, and server quick-fill handler. */
    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        PayloadTypeRegistry.clientboundPlay().registerLarge(
            KitchenRecipeBookSyncPayload.TYPE,
            KitchenRecipeBookSyncPayload.STREAM_CODEC,
            512 * 1024
        );
        PayloadTypeRegistry.serverboundPlay().register(
            KitchenRecipeFillPayload.TYPE,
            KitchenRecipeFillPayload.STREAM_CODEC
        );

        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> syncToPlayer(player));
        ServerPlayNetworking.registerGlobalReceiver(KitchenRecipeFillPayload.TYPE, (payload, context) ->
            handleFillRequest(context.server(), context.player(), payload)
        );
    }

    /** Collects all live kitchen recipes from the server's RecipeManager and sends them to {@code player}. */
    public static void syncToPlayer(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        List<KitchenRecipeEntry> entries = collectEntries(server);
        ServerPlayNetworking.send(player, new KitchenRecipeBookSyncPayload(entries));
    }

    /** Builds a deterministic snapshot of all workstation recipes currently loaded on {@code server}. */
    public static List<KitchenRecipeEntry> collectEntries(MinecraftServer server) {
        List<KitchenRecipeEntry> entries = new ArrayList<>();
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Identifier id = holder.id().identifier();
            Recipe<?> recipe = holder.value();
            if (recipe instanceof CookingPotRecipe pot) {
                entries.add(new KitchenRecipeEntry(
                    WorkstationRecipeStation.COOKING_POT.id(),
                    id,
                    pot.resultTemplate().create(),
                    resolveIngredientChoices(pot.ingredients()),
                    ItemStack.EMPTY,
                    pot.outputContainer(),
                    ThermalTier.WARM.level(),
                    ThermalTier.SCORCHING.level(),
                    false,
                    pot.cookingTime()
                ));
            } else if (recipe instanceof FermentingRecipe keg) {
                entries.add(new KitchenRecipeEntry(
                    WorkstationRecipeStation.FERMENTING_KEG.id(),
                    id,
                    keg.resultTemplate().create(),
                    resolveIngredientChoices(keg.ingredients()),
                    keg.fluidBase().map(KitchenRecipeSync::firstDisplayStack).orElse(ItemStack.EMPTY),
                    keg.outputContainer(),
                    keg.minThermalTier().level(),
                    keg.maxThermalTier().level(),
                    false,
                    keg.fermentingTime()
                ));
            } else if (recipe instanceof KettleRecipe kettle) {
                entries.add(new KitchenRecipeEntry(
                    WorkstationRecipeStation.COPPER_KETTLE.id(),
                    id,
                    kettle.resultTemplate().create(),
                    resolveIngredientChoices(kettle.ingredients()),
                    ItemStack.EMPTY,
                    kettle.outputContainer(),
                    ThermalTier.WARM.level(),
                    ThermalTier.SCORCHING.level(),
                    kettle.needWater(),
                    kettle.brewingTime()
                ));
            } else if (recipe instanceof CuttingBoardRecipe cut && !cut.results().isEmpty()) {
                entries.add(new KitchenRecipeEntry(
                    WorkstationRecipeStation.CUTTING_BOARD.id(),
                    id,
                    cut.results().getFirst().item().create(),
                    resolveIngredientChoices(List.of(cut.ingredient())),
                    firstDisplayStack(cut.tool()),
                    ItemStack.EMPTY,
                    ThermalTier.AMBIENT.level(),
                    ThermalTier.AMBIENT.level(),
                    false,
                    0
                ));
            }
        }
        entries.sort(Comparator.comparingInt(KitchenRecipeEntry::stationId).thenComparing(e -> e.recipeId().toString()));
        return entries;
    }

    /**
     * Server-side handler transferring matching ingredients from {@code player}'s inventory into
     * the currently open Cooking Pot, Keg, or Kettle menu while respecting locked input slots.
     *
     * @return number of individual items moved into workstation slots
     */
    public static int handleFillRequest(MinecraftServer server, ServerPlayer player, KitchenRecipeFillPayload payload) {
        AbstractContainerMenu open = player.containerMenu;
        if (open == null || open.containerId != payload.containerId()) {
            return 0;
        }
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, payload.recipeId());
        Optional<RecipeHolder<?>> holderOpt = server.getRecipeManager().byKey(key);
        if (holderOpt.isEmpty()) {
            return 0;
        }
        Recipe<?> recipe = holderOpt.get().value();
        int batches = payload.fillMax() ? MAX_SHIFT_FILL_BATCHES : 1;
        int moved = 0;
        if (open instanceof CookingPotMenu menu && recipe instanceof CookingPotRecipe pot) {
            moved = fillWorkstation(
                player, menu, CookingPotBlockEntity.INPUT_SLOTS, menu::isInputSlotAccepting,
                pot.ingredients(), Optional.empty(), -1, pot.outputContainer(), CookingPotBlockEntity.CONTAINER_SLOT, batches
            );
        } else if (open instanceof KegMenu menu && recipe instanceof FermentingRecipe keg) {
            moved = fillWorkstation(
                player, menu, KegBlockEntity.INPUT_SLOTS, menu::isInputSlotAccepting,
                keg.ingredients(), keg.fluidBase(), KegBlockEntity.FLUID_SLOT, keg.outputContainer(), KegBlockEntity.CONTAINER_SLOT, batches
            );
        } else if (open instanceof KettleMenu menu && recipe instanceof KettleRecipe kettle) {
            moved = fillWorkstation(
                player, menu, KettleBlockEntity.INPUT_SLOTS, menu::isInputSlotAccepting,
                kettle.ingredients(), Optional.empty(), -1, kettle.outputContainer(), KettleBlockEntity.CONTAINER_SLOT, batches
            );
        }
        if (moved > 0) {
            player.getInventory().setChanged();
            open.broadcastChanges();
        }
        return moved;
    }

    private static int fillWorkstation(
        ServerPlayer player,
        AbstractContainerMenu menu,
        int inputSlotCount,
        BiPredicate<Integer, ItemStack> acceptsInput,
        List<Ingredient> ingredients,
        Optional<Ingredient> fluidBase,
        int fluidSlotIndex,
        ItemStack expectedContainer,
        int containerSlotIndex,
        int maxBatches
    ) {
        Inventory inv = player.getInventory();
        int totalMoved = 0;
        for (int batch = 0; batch < maxBatches; batch++) {
            int batchMoved = 0;
            boolean[] claimedInputSlot = new boolean[inputSlotCount];
            for (Ingredient ingredient : ingredients) {
                int invSlot = findMatchingInventorySlot(inv, ingredient, inputSlotCount, menu, acceptsInput, claimedInputSlot);
                if (invSlot < 0) {
                    continue;
                }
                ItemStack source = inv.getItem(invSlot);
                int targetSlot = findTargetInputSlot(menu, inputSlotCount, acceptsInput, source, claimedInputSlot);
                if (targetSlot < 0) {
                    continue;
                }
                if (transferOne(inv, invSlot, menu.slots.get(targetSlot))) {
                    claimedInputSlot[targetSlot] = true;
                    batchMoved++;
                }
            }
            if (fluidBase.isPresent() && fluidSlotIndex >= 0) {
                Slot fluidSlot = menu.slots.get(fluidSlotIndex);
                int invSlot = findMatchingForSingleSlot(inv, fluidBase.get(), fluidSlot);
                if (invSlot >= 0 && transferOne(inv, invSlot, fluidSlot)) {
                    batchMoved++;
                }
            }
            if (!expectedContainer.isEmpty() && containerSlotIndex >= 0) {
                Slot containerSlot = menu.slots.get(containerSlotIndex);
                int invSlot = findExactItemForSlot(inv, expectedContainer.getItem(), containerSlot);
                if (invSlot >= 0 && transferOne(inv, invSlot, containerSlot)) {
                    batchMoved++;
                }
            }
            totalMoved += batchMoved;
            if (batchMoved == 0) {
                break;
            }
        }
        return totalMoved;
    }

    private static int findMatchingInventorySlot(
        Inventory inv,
        Ingredient ingredient,
        int inputSlotCount,
        AbstractContainerMenu menu,
        BiPredicate<Integer, ItemStack> acceptsInput,
        boolean[] claimedInputSlot
    ) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && ingredient.test(stack)
                && findTargetInputSlot(menu, inputSlotCount, acceptsInput, stack, claimedInputSlot) >= 0) {
                return i;
            }
        }
        return -1;
    }

    private static int findTargetInputSlot(
        AbstractContainerMenu menu,
        int inputSlotCount,
        BiPredicate<Integer, ItemStack> acceptsInput,
        ItemStack candidate,
        boolean[] claimed
    ) {
        // Pass 1: stack onto an existing identical item in an unclaimed input slot
        for (int i = 0; i < inputSlotCount; i++) {
            if (claimed[i] || !acceptsInput.test(i, candidate)) {
                continue;
            }
            ItemStack existing = menu.slots.get(i).getItem();
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, candidate)
                && existing.getCount() < existing.getMaxStackSize()) {
                return i;
            }
        }
        // Pass 2: empty input slot that accepts this candidate (locked matching or unlocked)
        for (int i = 0; i < inputSlotCount; i++) {
            if (claimed[i] || !acceptsInput.test(i, candidate)) {
                continue;
            }
            if (menu.slots.get(i).getItem().isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private static int findMatchingForSingleSlot(Inventory inv, Ingredient ingredient, Slot targetSlot) {
        ItemStack existing = targetSlot.getItem();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty() || !ingredient.test(stack) || !targetSlot.mayPlace(stack)) {
                continue;
            }
            if (existing.isEmpty() || (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize())) {
                return i;
            }
        }
        return -1;
    }

    private static int findExactItemForSlot(Inventory inv, Item expectedItem, Slot targetSlot) {
        ItemStack existing = targetSlot.getItem();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty() || !stack.is(expectedItem) || !targetSlot.mayPlace(stack)) {
                continue;
            }
            if (existing.isEmpty() || (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize())) {
                return i;
            }
        }
        return -1;
    }

    private static boolean transferOne(Inventory inv, int invSlot, Slot targetSlot) {
        ItemStack source = inv.getItem(invSlot);
        if (source.isEmpty()) {
            return false;
        }
        ItemStack existing = targetSlot.getItem();
        if (existing.isEmpty()) {
            ItemStack moved = source.split(1);
            targetSlot.set(moved);
            targetSlot.setChanged();
            return true;
        }
        if (ItemStack.isSameItemSameComponents(existing, source) && existing.getCount() < existing.getMaxStackSize()) {
            source.shrink(1);
            existing.grow(1);
            targetSlot.setChanged();
            return true;
        }
        return false;
    }

    private static List<List<ItemStack>> resolveIngredientChoices(List<Ingredient> ingredients) {
        List<List<ItemStack>> resolved = new ArrayList<>(ingredients.size());
        for (Ingredient ingredient : ingredients) {
            Set<Item> unique = new LinkedHashSet<>();
            ingredient.items().map(Holder::value).limit(MAX_DISPLAY_ITEMS_PER_INGREDIENT).forEach(unique::add);
            List<ItemStack> stacks = new ArrayList<>(unique.size());
            for (Item item : unique) {
                stacks.add(new ItemStack(item));
            }
            resolved.add(List.copyOf(stacks));
        }
        return List.copyOf(resolved);
    }

    private static ItemStack firstDisplayStack(Ingredient ingredient) {
        return ingredient.items()
            .map(Holder::value)
            .findFirst()
            .map(ItemStack::new)
            .orElse(ItemStack.EMPTY);
    }
}
