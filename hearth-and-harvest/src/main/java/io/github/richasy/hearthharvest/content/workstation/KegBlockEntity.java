package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.FoodSpecialEffect;
import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalSample;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.api.workstation.ServingContainerRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import io.github.richasy.hearthharvest.content.recipe.FermentingRecipe;
import io.github.richasy.hearthharvest.content.recipe.FermentingRecipeInput;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.core.FermentationCalculator;
import io.github.richasy.hearthharvest.core.VintageAgingCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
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
 * Block entity powering the Fermentation Keg atop {@link AbstractProcessingWorkstationBlockEntity}:
 * samples full 3x3 bidirectional 5-tier temperatures, enforces input slot locks, ferments beverages
 * and unripe cheese wheels, and serves finished drinks through {@link ServingContainerRegistry}.
 */
public final class KegBlockEntity extends AbstractProcessingWorkstationBlockEntity {
    public static final int INPUT_SLOTS = 4;
    public static final int FLUID_SLOT = 4;
    public static final int BREW_SLOT = 5;
    public static final int CONTAINER_SLOT = 6;
    public static final int OUTPUT_SLOT = 7;
    public static final int INVENTORY_SIZE = 8;

    public static final int DATA_FERMENT_TIME = 0;
    public static final int DATA_FERMENT_TOTAL = 1;
    public static final int DATA_THERMAL_TIER = 2;
    public static final int DATA_STATUS = 3; // 0=idle, 1=fermenting, 2=wrong temperature
    public static final int DATA_LOCK_MASK = 4;
    public static final int DATA_FILTER_START = 5;
    public static final int DATA_TEMP_RANGE = DATA_FILTER_START + INPUT_SLOTS; // (min+2)*10 + (max+2), or -1
    public static final int DATA_VINTAGE_TIER = DATA_TEMP_RANGE + 1; // 0=fresh, 1=aged, 2=reserve
    public static final int DATA_AGING_PERCENT = DATA_VINTAGE_TIER + 1; // 0..100 toward next tier
    public static final int DATA_COUNT = DATA_AGING_PERCENT + 1;

    public static final int MOTION_POUR = 1;

    private static final int[] SLOTS_TOP = new int[] { 0, 1, 2, 3, FLUID_SLOT };
    private static final int[] SLOTS_SIDE = new int[] { 0, 1, 2, 3, FLUID_SLOT, CONTAINER_SLOT };
    private static final int[] SLOTS_BOTTOM = new int[] { OUTPUT_SLOT };

    private ItemStack requiredContainer = ItemStack.EMPTY;
    private int lastStatusFlag;
    private int lastEncodedTempRange = -1;
    private float cellarAgingProgress;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == DATA_FERMENT_TIME) {
                return processTime;
            }
            if (index == DATA_FERMENT_TOTAL) {
                return processTimeTotal;
            }
            if (index == DATA_THERMAL_TIER) {
                return sampleThermal().effectiveTier().level() + 2;
            }
            if (index == DATA_STATUS) {
                return lastStatusFlag;
            }
            if (index == DATA_LOCK_MASK) {
                return slotLocks.lockMask();
            }
            if (index >= DATA_FILTER_START && index < DATA_FILTER_START + INPUT_SLOTS) {
                return getInputSlotFilterRawId(index - DATA_FILTER_START);
            }
            if (index == DATA_TEMP_RANGE) {
                return lastEncodedTempRange;
            }
            if (index == DATA_VINTAGE_TIER) {
                return getCurrentBrewVintage().level();
            }
            if (index == DATA_AGING_PERCENT) {
                return isAgeableBrew(items.get(BREW_SLOT))
                    ? VintageAgingCalculator.progressPercentToNextTier(cellarAgingProgress)
                    : 0;
            }
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index == DATA_FERMENT_TIME) {
                processTime = value;
            } else if (index == DATA_FERMENT_TOTAL) {
                processTimeTotal = Math.max(1, value);
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public KegBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.KEG, pos, state, INVENTORY_SIZE, INPUT_SLOTS, FermentingRecipe.DEFAULT_FERMENTING_TIME);
    }

    @Override
    public ThermalSample sampleThermal() {
        if (level == null) {
            return ThermalSample.AMBIENT;
        }
        return ThermalRegistry.sampleNeighborhood(level, worldPosition);
    }

    public boolean isActivelyFermenting() {
        return processTime > 0 && lastStatusFlag == 1;
    }

    public ItemStack getRequiredContainer() {
        return requiredContainer;
    }

    /** Returns the cellar vintage maturity tier of the brew currently resting in {@link #BREW_SLOT}. */
    public VintageTier getCurrentBrewVintage() {
        ItemStack brew = items.get(BREW_SLOT);
        if (brew.isEmpty() || HearthComponents.VINTAGE_TIER == null) {
            return VintageTier.FRESH;
        }
        return VintageTier.fromName(brew.get(HearthComponents.VINTAGE_TIER));
    }

    /** Returns true if {@code brew} is a fermented alcoholic beverage eligible for cellar vintage maturation. */
    public static boolean isAgeableBrew(ItemStack brew) {
        if (brew == null || brew.isEmpty()) {
            return false;
        }
        if (brew.is(HearthTags.Conventional.WINES)) {
            return true;
        }
        return CulinaryRegistry.resolve(brew)
            .map(CulinaryFoodMetadata::specialEffect)
            .map(e -> e == FoodSpecialEffect.TIPSY_MILD || e == FoodSpecialEffect.TIPSY_STRONG)
            .orElse(false);
    }

    /** Deterministic helper advancing cellar aging immediately by {@code effectiveTicks} for tests. */
    public VintageTier advanceCellarAgingForTest(ServerLevel serverLevel, float effectiveTicks) {
        ItemStack brew = items.get(BREW_SLOT);
        if (!isAgeableBrew(brew)) {
            return VintageTier.FRESH;
        }
        cellarAgingProgress = Math.min(VintageAgingCalculator.TICKS_TO_RESERVE, Math.max(0.0F, cellarAgingProgress + effectiveTicks));
        applyVintageMilestoneIfReached(serverLevel, brew);
        syncChanged();
        return getCurrentBrewVintage();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, KegBlockEntity keg) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean dirty = false;
        ThermalTier envTier = keg.sampleThermal().effectiveTier();
        Optional<RecipeHolder<FermentingRecipe>> match = keg.findMatchingRecipe(serverLevel, envTier);

        if (match.isPresent() && keg.canAcceptRecipeResult(match.get().value())) {
            FermentingRecipe recipe = match.get().value();
            keg.lastEncodedTempRange = encodeTempRange(recipe.minThermalTier(), recipe.maxThermalTier());
            int targetTicks = FermentationCalculator.computeFermentTicks(
                recipe.fermentingTime(),
                envTier,
                recipe.minThermalTier(),
                recipe.maxThermalTier(),
                HearthConfigLoader.current().brewing().kegFermentSpeedMultiplier()
            );
            if (targetTicks > 0) {
                keg.lastStatusFlag = 1;
                keg.processTimeTotal = targetTicks;
                keg.processTime++;
                if (keg.processTime >= keg.processTimeTotal) {
                    keg.finishFermenting(serverLevel, recipe);
                    keg.processTime = 0;
                    dirty = true;
                }
            } else {
                keg.lastStatusFlag = 2; // Recipe matched, temperature outside range
                if (keg.processTime > 0) {
                    keg.processTime = Math.max(0, keg.processTime - 1);
                }
            }
        } else {
            keg.lastStatusFlag = 0;
            keg.lastEncodedTempRange = -1;
            if (keg.processTime > 0) {
                keg.processTime = Math.max(0, keg.processTime - 2);
                dirty = true;
            }
        }

        if (keg.tryServeAutomatically()) {
            dirty = true;
        }

        if (keg.tickCellarAging(serverLevel, envTier)) {
            dirty = true;
        }

        if (dirty) {
            keg.syncChanged();
        }
    }

    private boolean tickCellarAging(ServerLevel serverLevel, ThermalTier envTier) {
        ItemStack brew = items.get(BREW_SLOT);
        if (brew.isEmpty() || !isAgeableBrew(brew)) {
            if (cellarAgingProgress > 0.0F) {
                cellarAgingProgress = 0.0F;
                return true;
            }
            return false;
        }
        var brewingCfg = HearthConfigLoader.current().brewing();
        if (!brewingCfg.enableCellarVintageAging()) {
            return false;
        }
        float next = VintageAgingCalculator.advanceAgingProgress(
            cellarAgingProgress,
            envTier,
            brewingCfg.cellarAgingSpeedMultiplier()
        );
        if (next <= cellarAgingProgress) {
            return false;
        }
        cellarAgingProgress = next;
        return applyVintageMilestoneIfReached(serverLevel, brew);
    }

    private boolean applyVintageMilestoneIfReached(ServerLevel serverLevel, ItemStack brew) {
        if (HearthComponents.VINTAGE_TIER == null) {
            return false;
        }
        VintageTier target = VintageAgingCalculator.tierForProgress(cellarAgingProgress);
        VintageTier current = VintageTier.fromName(brew.get(HearthComponents.VINTAGE_TIER));
        if (target.level() > current.level()) {
            brew.set(HearthComponents.VINTAGE_TIER, target.serializedName());
            serverLevel.sendParticles(
                ParticleTypes.WAX_ON,
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.85,
                worldPosition.getZ() + 0.5,
                target == VintageTier.RESERVE ? 10 : 6,
                0.25,
                0.15,
                0.25,
                0.02
            );
            serverLevel.playSound(
                null,
                worldPosition,
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.BLOCKS,
                0.55F,
                target == VintageTier.RESERVE ? 1.35F : 1.1F
            );
            return true;
        }
        return false;
    }

    private Optional<RecipeHolder<FermentingRecipe>> findMatchingRecipe(ServerLevel level, ThermalTier tier) {
        if (!hasAnyInput()) {
            return Optional.empty();
        }
        List<ItemStack> inputs = new ArrayList<>(INPUT_SLOTS);
        for (int i = 0; i < INPUT_SLOTS; i++) {
            inputs.add(items.get(i));
        }
        FermentingRecipeInput recipeInput = new FermentingRecipeInput(inputs, items.get(FLUID_SLOT), tier);
        return level.recipeAccess().getRecipeFor(HearthRecipes.FERMENTING_TYPE, recipeInput, level);
    }

    private boolean canAcceptRecipeResult(FermentingRecipe recipe) {
        ItemStack result = recipe.resultTemplate().create();
        if (result.isEmpty()) {
            return false;
        }
        ItemStack currentBrew = items.get(BREW_SLOT);
        if (currentBrew.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(currentBrew, result)) {
            return false;
        }
        return currentBrew.getCount() + result.getCount() <= currentBrew.getMaxStackSize();
    }

    private void finishFermenting(ServerLevel serverLevel, FermentingRecipe recipe) {
        ItemStack result = recipe.resultTemplate().create();
        ItemStack currentBrew = items.get(BREW_SLOT);
        if (currentBrew.isEmpty()) {
            items.set(BREW_SLOT, result);
        } else {
            currentBrew.grow(result.getCount());
        }
        requiredContainer = recipe.outputContainer();
        storedExperience += recipe.experience();

        consumeOneFromEachInput(serverLevel);
        ItemStack fluid = items.get(FLUID_SLOT);
        if (!fluid.isEmpty()) {
            ItemStackTemplate remainder = fluid.getItem().getCraftingRemainder();
            fluid.shrink(1);
            if (remainder != null) {
                ItemStack rem = remainder.create();
                if (!rem.isEmpty()) {
                    if (fluid.isEmpty()) {
                        items.set(FLUID_SLOT, rem);
                    } else {
                        Containers.dropItemStack(serverLevel, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, rem);
                    }
                }
            }
        }
    }

    private boolean tryServeAutomatically() {
        ItemStack brew = items.get(BREW_SLOT);
        if (brew.isEmpty()) {
            if (!requiredContainer.isEmpty()) {
                requiredContainer = ItemStack.EMPTY;
            }
            cellarAgingProgress = 0.0F;
            return false;
        }
        ItemStack output = items.get(OUTPUT_SLOT);
        if (requiredContainer.isEmpty()) {
            if (output.isEmpty()) {
                items.set(OUTPUT_SLOT, brew.copy());
                items.set(BREW_SLOT, ItemStack.EMPTY);
                return true;
            }
            if (ItemStack.isSameItemSameComponents(output, brew)) {
                int space = output.getMaxStackSize() - output.getCount();
                if (space > 0) {
                    int transfer = Math.min(space, brew.getCount());
                    output.grow(transfer);
                    brew.shrink(transfer);
                    return true;
                }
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

    /** Attempts to pour one finished drink directly into the player's held vessel in-world. */
    public ItemStack tryPourDirectly(ItemStack heldContainer, boolean consume) {
        ItemStack brew = items.get(BREW_SLOT);
        if (brew.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (requiredContainer.isEmpty()) {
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
                cellarAgingProgress = 0.0F;
            }
            motionState.trigger(level.getGameTime(), 12, MOTION_POUR, 0);
            syncChanged();
        }
        return served;
    }

    public static int encodeTempRange(ThermalTier min, ThermalTier max) {
        return (min.level() + 2) * 10 + (max.level() + 2);
    }

    public static ThermalTier decodeMinTier(int encoded) {
        return ThermalTier.fromLevel((encoded / 10) - 2);
    }

    public static ThermalTier decodeMaxTier(int encoded) {
        return ThermalTier.fromLevel((encoded % 10) - 2);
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
        if (index == FLUID_SLOT) {
            return true;
        }
        return index == CONTAINER_SLOT && ServingContainerRegistry.isServingVessel(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index == OUTPUT_SLOT;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.hearthharvest.keg");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new KegMenu(syncId, playerInventory, this, dataAccess);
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
        loadWorkstationBase(input, FermentingRecipe.DEFAULT_FERMENTING_TIME);
        requiredContainer = input.read("Container", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        cellarAgingProgress = input.getFloatOr("CellarAging", 0.0F);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveWorkstationBase(output);
        if (!requiredContainer.isEmpty()) {
            output.store("Container", ItemStack.CODEC, requiredContainer);
        }
        if (cellarAgingProgress > 0.0F) {
            output.putFloat("CellarAging", cellarAgingProgress);
        }
    }
}
