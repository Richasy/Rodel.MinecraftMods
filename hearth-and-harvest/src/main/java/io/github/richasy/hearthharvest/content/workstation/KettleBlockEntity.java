package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.recipe.KettleRecipe;
import io.github.richasy.hearthharvest.content.recipe.KettleRecipeInput;
import io.github.richasy.hearthharvest.core.TeaBushCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Block entity powering the Tea &amp; Coffee Kettle atop {@link AbstractProcessingWorkstationBlockEntity}:
 * manages a 3-dose water reservoir, heated brewing via the 5-tier thermal model, lockable steeping
 * slots, and vessel pouring via {@link ServingContainerRegistry}.
 */
public final class KettleBlockEntity extends AbstractProcessingWorkstationBlockEntity {
    public static final int INPUT_SLOTS = 2;
    public static final int BREW_SLOT = 2;
    public static final int CONTAINER_SLOT = 3;
    public static final int OUTPUT_SLOT = 4;
    public static final int INVENTORY_SIZE = 5;

    public static final int DATA_BREW_TIME = 0;
    public static final int DATA_BREW_TOTAL = 1;
    public static final int DATA_THERMAL_TIER = 2;
    public static final int DATA_WATER_LEVEL = 3;
    public static final int DATA_LOCK_MASK = 4;
    public static final int DATA_FILTER_START = 5;
    public static final int DATA_COUNT = DATA_FILTER_START + INPUT_SLOTS;

    public static final int MOTION_POUR = 1;

    private static final int[] SLOTS_TOP = new int[] { 0, 1 };
    private static final int[] SLOTS_SIDE = new int[] { 0, 1, CONTAINER_SLOT };
    private static final int[] SLOTS_BOTTOM = new int[] { OUTPUT_SLOT };

    private int waterLevel;
    private ItemStack requiredContainer = ItemStack.EMPTY;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == DATA_BREW_TIME) {
                return processTime;
            }
            if (index == DATA_BREW_TOTAL) {
                return processTimeTotal;
            }
            if (index == DATA_THERMAL_TIER) {
                return sampleThermal().effectiveTier().level() + 2;
            }
            if (index == DATA_WATER_LEVEL) {
                return waterLevel;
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
            if (index == DATA_BREW_TIME) {
                processTime = value;
            } else if (index == DATA_BREW_TOTAL) {
                processTimeTotal = Math.max(1, value);
            } else if (index == DATA_WATER_LEVEL) {
                waterLevel = Math.max(0, Math.min(TeaBushCalculator.MAX_KETTLE_WATER_LEVEL, value));
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public KettleBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.KETTLE, pos, state, INVENTORY_SIZE, INPUT_SLOTS, KettleRecipe.DEFAULT_BREWING_TIME);
    }

    public boolean isHeated() {
        return sampleThermal().isHeated();
    }

    public int getWaterLevel() {
        return waterLevel;
    }

    /** Adds water doses up to {@link TeaBushCalculator#MAX_KETTLE_WATER_LEVEL}. */
    public boolean tryAddWater(int doses) {
        if (doses <= 0 || waterLevel >= TeaBushCalculator.MAX_KETTLE_WATER_LEVEL) {
            return false;
        }
        waterLevel = Math.min(TeaBushCalculator.MAX_KETTLE_WATER_LEVEL, waterLevel + doses);
        syncChanged();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, KettleBlockEntity kettle) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean dirty = false;
        ThermalTier tier = kettle.sampleThermal().effectiveTier();
        if (tier.isHeated()) {
            Optional<RecipeHolder<KettleRecipe>> match = kettle.findMatchingRecipe(serverLevel);
            if (match.isPresent() && kettle.canAcceptRecipeResult(match.get().value())) {
                KettleRecipe recipe = match.get().value();
                int targetTicks = TeaBushCalculator.computeKettleTicks(
                    recipe.brewingTime(),
                    tier,
                    HearthConfigLoader.current().brewing().kettleBrewSpeedMultiplier()
                );
                kettle.processTimeTotal = Math.max(1, targetTicks);
                kettle.processTime++;
                if (kettle.processTime >= kettle.processTimeTotal) {
                    kettle.finishBrewing(serverLevel, recipe);
                    kettle.processTime = 0;
                    dirty = true;
                }
            } else if (kettle.processTime > 0) {
                kettle.processTime = Math.max(0, kettle.processTime - 2);
                dirty = true;
            }
        } else if (kettle.processTime > 0) {
            kettle.processTime = Math.max(0, kettle.processTime - 2);
            dirty = true;
        }

        if (kettle.tryServeAutomatically()) {
            dirty = true;
        }

        if (dirty) {
            kettle.syncChanged();
        }
    }

    private Optional<RecipeHolder<KettleRecipe>> findMatchingRecipe(ServerLevel level) {
        if (!hasAnyInput()) {
            return Optional.empty();
        }
        KettleRecipeInput input = new KettleRecipeInput(List.of(items.get(0), items.get(1)), waterLevel > 0);
        return level.recipeAccess().getRecipeFor(HearthRecipes.KETTLE_TYPE, input, level);
    }

    private boolean canAcceptRecipeResult(KettleRecipe recipe) {
        if (recipe.needWater() && waterLevel <= 0) {
            return false;
        }
        ItemStack result = recipe.resultTemplate().create();
        if (result.isEmpty()) {
            return false;
        }
        ItemStack current = items.get(BREW_SLOT);
        if (current.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(current, result)) {
            return false;
        }
        return current.getCount() + result.getCount() <= current.getMaxStackSize();
    }

    private void finishBrewing(ServerLevel serverLevel, KettleRecipe recipe) {
        ItemStack result = recipe.resultTemplate().create();
        ItemStack current = items.get(BREW_SLOT);
        if (current.isEmpty()) {
            items.set(BREW_SLOT, result);
        } else {
            current.grow(result.getCount());
        }
        requiredContainer = recipe.outputContainer();
        storedExperience += recipe.experience();
        if (recipe.needWater() && waterLevel > 0) {
            waterLevel--;
        }
        consumeOneFromEachInput(serverLevel);
    }

    private boolean tryServeAutomatically() {
        ItemStack brew = items.get(BREW_SLOT);
        if (brew.isEmpty()) {
            requiredContainer = ItemStack.EMPTY;
            return false;
        }
        ItemStack output = items.get(OUTPUT_SLOT);
        if (requiredContainer.isEmpty()) {
            if (output.isEmpty()) {
                items.set(OUTPUT_SLOT, brew.copy());
                items.set(BREW_SLOT, ItemStack.EMPTY);
                return true;
            }
            if (ItemStack.isSameItemSameComponents(output, brew) && output.getCount() < output.getMaxStackSize()) {
                int transfer = Math.min(output.getMaxStackSize() - output.getCount(), brew.getCount());
                output.grow(transfer);
                brew.shrink(transfer);
                return true;
            }
            return false;
        }
        ItemStack container = items.get(CONTAINER_SLOT);
        if (container.isEmpty() || !ServingContainerRegistry.matchesRequired(container, requiredContainer)) {
            return false;
        }
        ItemStack served = ServingContainerRegistry.resolveServedOutput(brew, container, requiredContainer);
        if (served.isEmpty()) {
            return false;
        }
        if (output.isEmpty()) {
            items.set(OUTPUT_SLOT, served);
            brew.shrink(1);
            container.shrink(1);
            return true;
        }
        if (ItemStack.isSameItemSameComponents(output, served) && output.getCount() < output.getMaxStackSize()) {
            output.grow(1);
            brew.shrink(1);
            container.shrink(1);
            return true;
        }
        return false;
    }

    /** Pours one steeped tea/coffee serving directly into the player's held bottle/vessel in-world. */
    public ItemStack tryPourDirectly(ItemStack heldContainer, boolean consume) {
        ItemStack brew = items.get(BREW_SLOT);
        if (brew.isEmpty() || requiredContainer.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (heldContainer.isEmpty() || !ServingContainerRegistry.matchesRequired(heldContainer, requiredContainer)) {
            return ItemStack.EMPTY;
        }
        ItemStack served = ServingContainerRegistry.resolveServedOutput(brew, heldContainer, requiredContainer);
        if (served.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (level != null && !level.isClientSide()) {
            brew.shrink(1);
            if (consume) {
                heldContainer.shrink(1);
            }
            if (brew.isEmpty()) {
                requiredContainer = ItemStack.EMPTY;
            }
            motionState.trigger(level.getGameTime(), 12, MOTION_POUR, 0);
            syncChanged();
        }
        return served;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.UP) {
            return SLOTS_TOP;
        }
        return side == Direction.DOWN ? SLOTS_BOTTOM : SLOTS_SIDE;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        if (index >= 0 && index < INPUT_SLOTS) {
            return acceptsInInputSlot(index, stack);
        }
        return index == CONTAINER_SLOT && ServingContainerRegistry.isServingVessel(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index == OUTPUT_SLOT;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.hearthharvest.kettle");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new KettleMenu(syncId, playerInventory, this, dataAccess);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, items);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        loadWorkstationBase(input, KettleRecipe.DEFAULT_BREWING_TIME);
        waterLevel = Math.max(0, Math.min(TeaBushCalculator.MAX_KETTLE_WATER_LEVEL, input.getIntOr("WaterLevel", 0)));
        requiredContainer = input.read("Container", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveWorkstationBase(output);
        output.putInt("WaterLevel", waterLevel);
        if (!requiredContainer.isEmpty()) {
            output.store("Container", ItemStack.CODEC, requiredContainer);
        }
    }
}
