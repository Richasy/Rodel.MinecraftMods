package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.api.thermal.ThermalSample;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.recipe.CookingPotRecipe;
import io.github.richasy.hearthharvest.content.recipe.CookingPotRecipeInput;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import io.github.richasy.hearthharvest.core.BrothColorCalculator;
import io.github.richasy.hearthharvest.core.ThermalCalculator;
import io.github.richasy.hearthharvest.core.WorkstationInteractionMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Block entity powering the Cooking Pot atop {@link AbstractProcessingWorkstationBlockEntity}:
 * resolves bidirectional thermal state, enforces per-slot locks for hopper-safe automation,
 * delegates container serving to {@link ServingContainerRegistry}, supports in-world stirring
 * acceleration, and syncs live simmering contents for 3D rendering.
 */
public final class CookingPotBlockEntity extends AbstractProcessingWorkstationBlockEntity {
    public static final int INPUT_SLOTS = 6;
    public static final int MEAL_SLOT = 6;
    public static final int CONTAINER_SLOT = 7;
    public static final int OUTPUT_SLOT = 8;
    public static final int INVENTORY_SIZE = 9;

    public static final int DATA_COOK_TIME = 0;
    public static final int DATA_COOK_TIME_TOTAL = 1;
    public static final int DATA_THERMAL_TIER = 2;
    public static final int DATA_LOCK_MASK = 3;
    public static final int DATA_FILTER_START = 4;
    public static final int DATA_COUNT = DATA_FILTER_START + INPUT_SLOTS;

    public static final int MOTION_STIR = 1;
    public static final int STIR_ANIMATION_TICKS = 24;

    private static final int[] SLOTS_TOP = new int[] { 0, 1, 2, 3, 4, 5 };
    private static final int[] SLOTS_SIDE = new int[] { 0, 1, 2, 3, 4, 5, CONTAINER_SLOT };
    private static final int[] SLOTS_BOTTOM = new int[] { OUTPUT_SLOT };

    private ItemStack requiredContainer = ItemStack.EMPTY;
    private long lastStirGameTime = -100L;
    private int syncedBrothColorRgb = -1;
    private int syncedProgressDecile = 0;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == DATA_COOK_TIME) {
                return processTime;
            }
            if (index == DATA_COOK_TIME_TOTAL) {
                return processTimeTotal;
            }
            if (index == DATA_THERMAL_TIER) {
                return encodeThermalTier(sampleThermal().effectiveTier());
            }
            if (index == DATA_LOCK_MASK) {
                return slotLocks.lockMask();
            }
            if (index >= DATA_FILTER_START && index < DATA_FILTER_START + INPUT_SLOTS) {
                return getInputSlotFilterRawId(index - DATA_FILTER_START);
            }
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index == DATA_COOK_TIME) {
                processTime = value;
            } else if (index == DATA_COOK_TIME_TOTAL) {
                processTimeTotal = Math.max(1, value);
            } else if (index == DATA_LOCK_MASK) {
                slotLocks.applyLockMask(value);
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public CookingPotBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.COOKING_POT, pos, state, INVENTORY_SIZE, INPUT_SLOTS, CookingPotRecipe.DEFAULT_COOKING_TIME);
    }

    public static int encodeThermalTier(ThermalTier tier) {
        return tier.level() + 2;
    }

    public static ThermalTier decodeThermalTier(int encoded) {
        return switch (encoded) {
            case 0 -> ThermalTier.FRIGID;
            case 1 -> ThermalTier.CHILLY;
            case 3 -> ThermalTier.WARM;
            case 4 -> ThermalTier.SCORCHING;
            default -> ThermalTier.AMBIENT;
        };
    }

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    public boolean isHeated() {
        return sampleThermal().isHeated();
    }

    public ItemStack getRequiredContainer() {
        return requiredContainer;
    }

    public int getCookTime() {
        return processTime;
    }

    public int getCookTimeTotal() {
        return processTimeTotal;
    }

    public boolean isActivelyCooking() {
        return processTime > 0 && isHeated();
    }

    /** Returns true when either raw ingredients or finished meal portions occupy the pot. */
    public boolean hasBrothContents() {
        return !activeMealStack().isEmpty() || hasAnyInput();
    }

    /** Returns the visible cooked meal stack occupying either the simmering meal slot or ready output slot. */
    public ItemStack activeMealStack() {
        ItemStack meal = items.get(MEAL_SLOT);
        return !meal.isEmpty() ? meal : items.get(OUTPUT_SLOT);
    }

    /** Returns normalized cooking progress in {@code [0, 1]} (synced cleanly to clients in 10% bands). */
    public float getCookProgressRatio() {
        if (processTimeTotal > 0 && processTime > 0) {
            return Math.max(0.0F, Math.min(1.0F, processTime / (float) processTimeTotal));
        }
        return Math.max(0.0F, Math.min(1.0F, syncedProgressDecile / 10.0F));
    }

    /** Resolves the live broth tint & alpha for the 26.3 BER and aromatic steam particles. */
    public BrothColorCalculator.BrothVisual resolveBrothVisual() {
        ItemStack meal = activeMealStack();
        boolean hasMeal = !meal.isEmpty();
        int targetRgb = syncedBrothColorRgb;
        if (hasMeal) {
            targetRgb = CulinaryRegistry.resolve(meal)
                .map(CulinaryFoodMetadata::accentColorRgb)
                .orElse(targetRgb >= 0 ? targetRgb : BrothColorCalculator.SAVORY_STOCK_RGB);
        }
        return BrothColorCalculator.resolveLiveBroth(
            targetRgb,
            hasMeal,
            isActivelyCooking(),
            getCookProgressRatio(),
            hasAnyInput()
        );
    }

    public static ItemStack getMealFromItem(ItemStack potStack) {
        ItemContainerContents contents = potStack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> temp = NonNullList.withSize(2, ItemStack.EMPTY);
        contents.copyInto(temp);
        return temp.get(0);
    }

    public static ItemStack getContainerFromItem(ItemStack potStack) {
        ItemContainerContents contents = potStack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> temp = NonNullList.withSize(2, ItemStack.EMPTY);
        contents.copyInto(temp);
        return temp.get(1);
    }

    public static ItemStack decrementMealInItem(ItemStack potStack) {
        ItemStack copy = potStack.copyWithCount(1);
        ItemContainerContents contents = copy.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> temp = NonNullList.withSize(2, ItemStack.EMPTY);
        contents.copyInto(temp);
        ItemStack meal = temp.get(0);
        if (meal.isEmpty()) {
            return copy;
        }
        meal.shrink(1);
        if (meal.isEmpty()) {
            copy.remove(DataComponents.CONTAINER);
        } else {
            copy.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(meal, temp.get(1))));
        }
        return copy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CookingPotBlockEntity pot) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean dirty = false;
        boolean visualSync = false;
        ThermalSample thermal = pot.sampleThermal();
        boolean heated = thermal.isHeated();
        int nextBrothRgb = pot.resolveServerBrothTargetRgb(null);

        if (heated && pot.hasAnyInput()) {
            Optional<RecipeHolder<CookingPotRecipe>> matched = pot.findMatchingRecipe(serverLevel);
            if (matched.isPresent() && pot.canAcceptMeal(matched.get().value())) {
                CookingPotRecipe recipe = matched.get().value();
                nextBrothRgb = pot.resolveServerBrothTargetRgb(recipe);
                int targetTime = ThermalCalculator.computeCookTicks(
                    recipe.cookingTime(),
                    thermal.effectiveTier(),
                    HearthConfigLoader.current().cooking().cookingSpeedMultiplier(),
                    1.0F
                );
                pot.processTimeTotal = targetTime;
                pot.processTime++;
                if (pot.processTime >= pot.processTimeTotal) {
                    pot.finishCooking(serverLevel, recipe);
                    pot.processTime = 0;
                    nextBrothRgb = pot.resolveServerBrothTargetRgb(null);
                    visualSync = true;
                }
                dirty = true;
            } else if (pot.processTime > 0) {
                pot.processTime = 0;
                dirty = true;
            }
        } else if (pot.processTime > 0) {
            pot.processTime = Math.max(0, pot.processTime - 2);
            dirty = true;
        }

        if (pot.tryPlateMealToOutputSlot()) {
            dirty = true;
            visualSync = true;
            nextBrothRgb = pot.resolveServerBrothTargetRgb(null);
        }

        int nextDecile = pot.processTime > 0 && pot.processTimeTotal > 0
            ? Math.min(10, (pot.processTime * 10) / pot.processTimeTotal)
            : 0;
        if (nextBrothRgb != pot.syncedBrothColorRgb || nextDecile != pot.syncedProgressDecile) {
            pot.syncedBrothColorRgb = nextBrothRgb;
            pot.syncedProgressDecile = nextDecile;
            visualSync = true;
        }

        if (visualSync) {
            pot.syncChanged();
        } else if (dirty) {
            pot.setChanged();
        }
    }

    private int resolveServerBrothTargetRgb(@Nullable CookingPotRecipe matchedRecipe) {
        ItemStack meal = activeMealStack();
        if (!meal.isEmpty()) {
            return CulinaryRegistry.resolve(meal)
                .map(CulinaryFoodMetadata::accentColorRgb)
                .orElse(BrothColorCalculator.SAVORY_STOCK_RGB);
        }
        if (matchedRecipe != null) {
            ItemStack preview = matchedRecipe.resultTemplate().create();
            if (!preview.isEmpty()) {
                return CulinaryRegistry.resolve(preview)
                    .map(CulinaryFoodMetadata::accentColorRgb)
                    .orElse(BrothColorCalculator.SAVORY_STOCK_RGB);
            }
        }
        return hasAnyInput() ? BrothColorCalculator.SAVORY_STOCK_RGB : -1;
    }

    /**
     * Hands-on in-world stirring action: accelerates active simmering progress within cooldown limits,
     * emits steam/broth particles and boiling sound, and triggers the client swirl animation.
     */
    public boolean tryStir(@Nullable Player player) {
        var cookingCfg = HearthConfigLoader.current().cooking();
        if (level == null || !cookingCfg.enableInWorldWorkstationInteractions()) {
            return false;
        }
        if (!isHeated() || !hasAnyInput()) {
            return false;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        long now = serverLevel.getGameTime();
        if (!WorkstationInteractionMath.canTrigger(now, lastStirGameTime, cookingCfg.potStirCooldownTicks())) {
            return false;
        }
        Optional<RecipeHolder<CookingPotRecipe>> matched = findMatchingRecipe(serverLevel);
        if (matched.isEmpty() || !canAcceptMeal(matched.get().value())) {
            return false;
        }
        CookingPotRecipe recipe = matched.get().value();
        ThermalSample thermal = sampleThermal();
        processTimeTotal = ThermalCalculator.computeCookTicks(
            recipe.cookingTime(),
            thermal.effectiveTier(),
            cookingCfg.cookingSpeedMultiplier(),
            1.0F
        );
        int boost = WorkstationInteractionMath.computeStirBoostTicks(processTimeTotal, cookingCfg.potStirProgressBoostRatio());
        processTime = Math.min(processTimeTotal, processTime + boost);
        lastStirGameTime = now;
        motionState.trigger(now, STIR_ANIMATION_TICKS, MOTION_STIR, 0);

        if (processTime >= processTimeTotal) {
            finishCooking(serverLevel, recipe);
            processTime = 0;
            tryPlateMealToOutputSlot();
        }

        serverLevel.playSound(
            null,
            worldPosition,
            HearthSounds.BLOCK_COOKING_POT_BOIL_SOUP,
            SoundSource.BLOCKS,
            0.75F,
            0.95F + serverLevel.getRandom().nextFloat() * 0.15F
        );
        double cx = worldPosition.getX() + 0.5;
        double cy = worldPosition.getY() + 0.72;
        double cz = worldPosition.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, cx, cy, cz, 7, 0.22, 0.08, 0.22, 0.03);
        serverLevel.sendParticles(ParticleTypes.SMOKE, cx, cy + 0.08, cz, 4, 0.18, 0.08, 0.18, 0.015);

        syncChanged();
        CulinaryEvents.WORKSTATION_INTERACTED.invoker().onWorkstationInteracted(
            serverLevel,
            worldPosition,
            player,
            CulinaryEvents.WorkstationAction.POT_STIR
        );
        return true;
    }

    private Optional<RecipeHolder<CookingPotRecipe>> findMatchingRecipe(ServerLevel serverLevel) {
        List<ItemStack> inputs = new ArrayList<>(INPUT_SLOTS);
        for (int i = 0; i < INPUT_SLOTS; i++) {
            inputs.add(items.get(i));
        }
        return serverLevel.recipeAccess().getRecipeFor(HearthRecipes.COOKING_TYPE, new CookingPotRecipeInput(inputs, items.get(CONTAINER_SLOT)), serverLevel);
    }

    private boolean canAcceptMeal(CookingPotRecipe recipe) {
        ItemStack produced = recipe.resultTemplate().create();
        if (produced.isEmpty()) {
            return false;
        }
        ItemStack existing = items.get(MEAL_SLOT);
        if (existing.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(existing, produced)) {
            return false;
        }
        return existing.getCount() + produced.getCount() <= existing.getMaxStackSize();
    }

    private void finishCooking(ServerLevel serverLevel, CookingPotRecipe recipe) {
        ItemStack produced = recipe.resultTemplate().create();
        ItemStack mealSlot = items.get(MEAL_SLOT);
        if (mealSlot.isEmpty()) {
            items.set(MEAL_SLOT, produced.copy());
        } else {
            mealSlot.grow(produced.getCount());
        }
        requiredContainer = recipe.outputContainer();
        storedExperience += recipe.experience();
        consumeOneFromEachInput(serverLevel);
        CulinaryEvents.MEAL_COOKED.invoker().onMealCooked(serverLevel, worldPosition, produced.copy());
    }

    private boolean tryPlateMealToOutputSlot() {
        ItemStack meal = items.get(MEAL_SLOT);
        if (meal.isEmpty()) {
            if (!requiredContainer.isEmpty()) {
                requiredContainer = ItemStack.EMPTY;
                return true;
            }
            return false;
        }

        ItemStack output = items.get(OUTPUT_SLOT);
        if (!output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, meal) || output.getCount() >= output.getMaxStackSize())) {
            return false;
        }

        if (requiredContainer.isEmpty()) {
            if (output.isEmpty()) {
                items.set(OUTPUT_SLOT, meal.copy());
                items.set(MEAL_SLOT, ItemStack.EMPTY);
            } else {
                int space = output.getMaxStackSize() - output.getCount();
                int move = Math.min(space, meal.getCount());
                output.grow(move);
                meal.shrink(move);
            }
            return true;
        }

        ItemStack containerInput = items.get(CONTAINER_SLOT);
        if (!ServingContainerRegistry.matchesRequired(containerInput, requiredContainer)) {
            return false;
        }

        ItemStack served = ServingContainerRegistry.resolveServedOutput(meal, containerInput, requiredContainer);
        if (served.isEmpty()) {
            return false;
        }
        if (!output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, served) || output.getCount() + served.getCount() > output.getMaxStackSize())) {
            return false;
        }

        containerInput.shrink(1);
        meal.shrink(1);
        if (output.isEmpty()) {
            items.set(OUTPUT_SLOT, served);
        } else {
            output.grow(served.getCount());
        }
        if (meal.isEmpty()) {
            requiredContainer = ItemStack.EMPTY;
        }
        return true;
    }

    /** Allows a player holding any contract-matched serving vessel to scoop a ready meal directly from the pot. */
    public ItemStack tryServeDirectly(ItemStack heldContainer, boolean consumeContainer) {
        ItemStack meal = items.get(MEAL_SLOT);
        if (meal.isEmpty() || requiredContainer.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (!ServingContainerRegistry.matchesRequired(heldContainer, requiredContainer)) {
            return ItemStack.EMPTY;
        }
        ItemStack served = ServingContainerRegistry.resolveServedOutput(meal, heldContainer, requiredContainer);
        if (served.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (consumeContainer) {
            heldContainer.shrink(1);
        }
        meal.shrink(1);
        if (meal.isEmpty()) {
            requiredContainer = ItemStack.EMPTY;
        }
        syncChanged();
        return served;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("hearthharvest.container.cooking_pot");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new CookingPotMenu(syncId, playerInventory, this, dataAccess);
    }

    @Override
    public void clearContent() {
        requiredContainer = ItemStack.EMPTY;
        syncedBrothColorRgb = -1;
        syncedProgressDecile = 0;
        super.clearContent();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.UP) {
            return SLOTS_TOP;
        }
        return side == Direction.DOWN ? SLOTS_BOTTOM : SLOTS_SIDE;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot >= 0 && slot < INPUT_SLOTS) {
            return acceptsInInputSlot(slot, stack);
        }
        if (slot == CONTAINER_SLOT) {
            if (!requiredContainer.isEmpty()) {
                return ServingContainerRegistry.matchesRequired(stack, requiredContainer);
            }
            return ServingContainerRegistry.isServingVessel(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT_SLOT;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            for (int i = 0; i < INVENTORY_SIZE; i++) {
                if (i == MEAL_SLOT) {
                    continue;
                }
                ItemStack stack = items.get(i);
                if (!stack.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
                    items.set(i, ItemStack.EMPTY);
                }
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        ItemStack meal = items.get(MEAL_SLOT);
        if (!meal.isEmpty()) {
            components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(meal.copy(), requiredContainer.copy())));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        ItemContainerContents contents = components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> temp = NonNullList.withSize(2, ItemStack.EMPTY);
        contents.copyInto(temp);
        if (!temp.get(0).isEmpty()) {
            items.set(MEAL_SLOT, temp.get(0));
            requiredContainer = temp.get(1);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        loadWorkstationBase(input, CookingPotRecipe.DEFAULT_COOKING_TIME);
        requiredContainer = input.read("Container", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        syncedBrothColorRgb = input.getIntOr("BrothColor", -1);
        syncedProgressDecile = input.getIntOr("BrothDecile", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveWorkstationBase(output);
        if (!requiredContainer.isEmpty()) {
            output.store("Container", ItemStack.CODEC, requiredContainer);
        }
        if (syncedBrothColorRgb >= 0) {
            output.putInt("BrothColor", syncedBrothColorRgb);
        }
        if (syncedProgressDecile > 0) {
            output.putInt("BrothDecile", syncedProgressDecile);
        }
    }
}
