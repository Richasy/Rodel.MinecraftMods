package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.core.ThermalCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Block entity managing the 6 sizzling grill slots atop a {@link StoveBlock}. */
public final class StoveBlockEntity extends BlockEntity {
    public static final int SLOT_COUNT = 6;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final int[] cookingProgress = new int[SLOT_COUNT];
    private final int[] cookingTime = new int[SLOT_COUNT];

    public StoveBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.STOVE, pos, state);
    }

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    public boolean tryAddIngredient(ItemStack stack, boolean consume) {
        if (level == null || stack.isEmpty() || !level.getBlockState(worldPosition.above()).isAir()) {
            return false;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        Optional<RecipeHolder<CampfireCookingRecipe>> recipe = findRecipe(serverLevel, stack);
        if (recipe.isEmpty()) {
            return false;
        }
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (items.get(i).isEmpty()) {
                ThermalTier tier = getBlockState().getBlock() instanceof StoveBlock sb && sb.isScorching()
                    ? ThermalTier.SCORCHING
                    : ThermalTier.WARM;
                int cookTicks = ThermalCalculator.computeCookTicks(
                    recipe.get().value().cookingTime(),
                    tier,
                    HearthConfigLoader.current().cooking().cookingSpeedMultiplier(),
                    1.0F
                );
                items.set(i, consume ? stack.split(1) : stack.copyWithCount(1));
                cookingProgress[i] = 0;
                cookingTime[i] = cookTicks;
                level.playSound(null, worldPosition, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.6F, 1.2F);
                syncChanged();
                return true;
            }
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StoveBlockEntity stove) {
        if (!(level instanceof ServerLevel serverLevel) || !state.getValue(StoveBlock.LIT)) {
            return;
        }
        if (!level.getBlockState(pos.above()).isAir()) {
            stove.dropAllItems();
            return;
        }
        boolean changed = false;
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack ingredient = stove.items.get(i);
            if (ingredient.isEmpty()) {
                continue;
            }
            stove.cookingProgress[i]++;
            if (stove.cookingProgress[i] >= Math.max(1, stove.cookingTime[i])) {
                SingleRecipeInput input = new SingleRecipeInput(ingredient);
                ItemStack result = findRecipe(serverLevel, ingredient)
                    .map(holder -> holder.value().assemble(input))
                    .orElse(ingredient.copy());
                stove.items.set(i, ItemStack.EMPTY);
                stove.cookingProgress[i] = 0;
                stove.cookingTime[i] = 0;
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, result);
                changed = true;
            }
        }
        if (changed) {
            stove.syncChanged();
        }
    }

    private static Optional<RecipeHolder<CampfireCookingRecipe>> findRecipe(ServerLevel level, ItemStack stack) {
        return level.recipeAccess().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), level);
    }

    private void dropAllItems() {
        if (level == null) {
            return;
        }
        boolean hadAny = false;
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5, stack);
                items.set(i, ItemStack.EMPTY);
                cookingProgress[i] = 0;
                cookingTime[i] = 0;
                hadAny = true;
            }
        }
        if (hadAny) {
            syncChanged();
        }
    }

    private void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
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
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        input.getIntArray("CookingProgress").ifPresent(arr -> System.arraycopy(arr, 0, cookingProgress, 0, Math.min(arr.length, SLOT_COUNT)));
        input.getIntArray("CookingTime").ifPresent(arr -> System.arraycopy(arr, 0, cookingTime, 0, Math.min(arr.length, SLOT_COUNT)));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, true);
        output.putIntArray("CookingProgress", cookingProgress);
        output.putIntArray("CookingTime", cookingTime);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
