package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.api.thermal.HeatLevel;
import io.github.richasy.hearthharvest.api.thermal.HeatSourceRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.recipe.CookingPotRecipe;
import io.github.richasy.hearthharvest.content.recipe.CookingPotRecipeInput;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Block entity powering the Cooking Pot: resolves thermal state via {@link HeatSourceRegistry},
 * matches shapeless 6-slot {@link CookingPotRecipe} entries, manages serving containers and XP,
 * and emits {@link CulinaryEvents#MEAL_COOKED}.
 */
public final class CookingPotBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    public static final int INPUT_SLOTS = 6;
    public static final int MEAL_SLOT = 6;
    public static final int CONTAINER_SLOT = 7;
    public static final int OUTPUT_SLOT = 8;
    public static final int INVENTORY_SIZE = 9;

    public static final int DATA_COOK_TIME = 0;
    public static final int DATA_COOK_TIME_TOTAL = 1;
    public static final int DATA_HEATED = 2;
    public static final int DATA_COUNT = 3;

    private static final int[] SLOTS_TOP = new int[] { 0, 1, 2, 3, 4, 5 };
    private static final int[] SLOTS_SIDE = new int[] { 0, 1, 2, 3, 4, 5, CONTAINER_SLOT };
    private static final int[] SLOTS_BOTTOM = new int[] { OUTPUT_SLOT };

    private final NonNullList<ItemStack> items = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);
    private int cookTime;
    private int cookTimeTotal = CookingPotRecipe.DEFAULT_COOKING_TIME;
    private float storedExperience;
    private ItemStack requiredContainer = ItemStack.EMPTY;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_COOK_TIME -> cookTime;
                case DATA_COOK_TIME_TOTAL -> cookTimeTotal;
                case DATA_HEATED -> isHeated() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case DATA_COOK_TIME -> cookTime = value;
                case DATA_COOK_TIME_TOTAL -> cookTimeTotal = value;
                default -> {}
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public CookingPotBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.COOKING_POT, pos, state);
    }

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    public boolean isHeated() {
        return level != null && HeatSourceRegistry.isHeated(level, worldPosition);
    }

    public ItemStack getRequiredContainer() {
        return requiredContainer;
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
        HeatLevel heatLevel = HeatSourceRegistry.resolveForAppliance(serverLevel, pos);
        boolean heated = heatLevel.isHeated();

        if (heated && pot.hasAnyInput()) {
            Optional<RecipeHolder<CookingPotRecipe>> matched = pot.findMatchingRecipe(serverLevel);
            if (matched.isPresent() && pot.canAcceptMeal(matched.get().value())) {
                CookingPotRecipe recipe = matched.get().value();
                float effectiveSpeed = HearthConfigLoader.current().cookingSpeedMultiplier() * heatLevel.speedMultiplier();
                int targetTime = Math.max(1, Math.round(recipe.cookingTime() / Math.max(0.1F, effectiveSpeed)));
                pot.cookTimeTotal = targetTime;
                pot.cookTime++;
                if (pot.cookTime >= pot.cookTimeTotal) {
                    pot.finishCooking(serverLevel, recipe);
                    pot.cookTime = 0;
                }
                dirty = true;
            } else if (pot.cookTime > 0) {
                pot.cookTime = 0;
                dirty = true;
            }
        } else if (pot.cookTime > 0) {
            pot.cookTime = Math.max(0, pot.cookTime - 2);
            dirty = true;
        }

        if (pot.tryPlateMealToOutputSlot()) {
            dirty = true;
        }

        if (dirty) {
            pot.setChanged();
        }
    }

    private boolean hasAnyInput() {
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (!items.get(i).isEmpty()) {
                return true;
            }
        }
        return false;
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

        for (int i = 0; i < INPUT_SLOTS; i++) {
            ItemStack slot = items.get(i);
            if (!slot.isEmpty()) {
                ItemStackTemplate remainder = slot.getItem().getCraftingRemainder();
                slot.shrink(1);
                if (remainder != null) {
                    ItemStack remStack = remainder.create();
                    if (!remStack.isEmpty()) {
                        if (slot.isEmpty()) {
                            items.set(i, remStack);
                        } else {
                            Containers.dropItemStack(serverLevel, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, remStack);
                        }
                    }
                }
            }
        }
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
        if (containerInput.isEmpty() || !ItemStack.isSameItemSameComponents(containerInput, requiredContainer)) {
            return false;
        }

        containerInput.shrink(1);
        ItemStack singleMeal = meal.split(1);
        if (output.isEmpty()) {
            items.set(OUTPUT_SLOT, singleMeal);
        } else {
            output.grow(1);
        }
        if (meal.isEmpty()) {
            requiredContainer = ItemStack.EMPTY;
        }
        return true;
    }

    /** Allows a player holding the matching bowl/bottle to scoop a ready meal directly from the pot. */
    public ItemStack tryServeDirectly(ItemStack heldContainer, boolean consumeContainer) {
        ItemStack meal = items.get(MEAL_SLOT);
        if (meal.isEmpty() || requiredContainer.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (!ItemStack.isSameItemSameComponents(heldContainer, requiredContainer)) {
            return ItemStack.EMPTY;
        }
        if (consumeContainer) {
            heldContainer.shrink(1);
        }
        ItemStack served = meal.split(1);
        if (meal.isEmpty()) {
            requiredContainer = ItemStack.EMPTY;
        }
        setChanged();
        return served;
    }

    public void awardStoredExperience(Player player) {
        if (storedExperience <= 0.0F || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int orbs = (int) Math.floor(storedExperience);
        if (serverLevel.getRandom().nextFloat() < (storedExperience - orbs)) {
            orbs++;
        }
        storedExperience = 0.0F;
        if (orbs > 0) {
            ExperienceOrb.award(serverLevel, Vec3.atCenterOf(worldPosition), orbs);
        }
        setChanged();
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
    public int getContainerSize() {
        return INVENTORY_SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty()) {
            setChanged();
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this && player.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
        requiredContainer = ItemStack.EMPTY;
        setChanged();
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
        return slot < INPUT_SLOTS || slot == CONTAINER_SLOT;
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
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        cookTime = input.getIntOr("CookTime", 0);
        cookTimeTotal = input.getIntOr("CookTimeTotal", CookingPotRecipe.DEFAULT_COOKING_TIME);
        storedExperience = input.getFloatOr("StoredXp", 0.0F);
        requiredContainer = input.read("Container", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, true);
        output.putInt("CookTime", cookTime);
        output.putInt("CookTimeTotal", cookTimeTotal);
        output.putFloat("StoredXp", storedExperience);
        if (!requiredContainer.isEmpty()) {
            output.store("Container", ItemStack.CODEC, requiredContainer);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
