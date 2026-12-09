package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.api.culinary.TabletopSeasoning;
import io.github.richasy.hearthharvest.content.recipe.FoodSeasoningRecipe;
import io.github.richasy.hearthharvest.content.workstation.HearthBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity backing the universal data-driven {@link PlatedDishBlock}, holding the plated food
 * or beverage {@link ItemStack} (1..3 portions depending on {@link PlatingForm}) with full
 * DataComponent fidelity.
 */
public final class PlatedDishBlockEntity extends BlockEntity {
    private ItemStack storedFood = ItemStack.EMPTY;

    public PlatedDishBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.PLATED_DISH, pos, state);
    }

    public ItemStack getStoredFood() {
        return storedFood;
    }

    public int getPortionCount() {
        return storedFood.isEmpty() ? 0 : storedFood.getCount();
    }

    public boolean isEmpty() {
        return storedFood.isEmpty();
    }

    /** Initializes this plated dish with one portion of {@code singlePortion}. */
    public void setInitialFood(ItemStack singlePortion) {
        storedFood = singlePortion.copyWithCount(1);
        syncChanged();
    }

    /**
     * Attempts to stack one more identical portion onto this table dish when permitted by
     * {@link PlatingForm#maxDisplayCount()}.
     */
    public boolean tryAddMatchingPortion(ItemStack held, boolean consume) {
        if (storedFood.isEmpty() || held.isEmpty() || !ItemStack.isSameItemSameComponents(storedFood, held)) {
            return false;
        }
        PlatingForm form = getBlockState().getValue(PlatedDishBlock.FORM);
        int cap = Math.min(form.maxDisplayCount(), storedFood.getMaxStackSize());
        if (storedFood.getCount() >= cap) {
            return false;
        }
        if (consume) {
            held.shrink(1);
        }
        storedFood.grow(1);
        syncChanged();
        return true;
    }

    /** Applies a {@link TabletopSeasoning} drizzle to all plated portions on this dish. */
    public boolean tryApplySeasoning(TabletopSeasoning seasoning) {
        if (seasoning == null || storedFood.isEmpty() || HearthComponents.SEASONING == null) {
            return false;
        }
        if (!FoodSeasoningRecipe.canSeasonFood(storedFood)) {
            return false;
        }
        storedFood.set(HearthComponents.SEASONING, seasoning.serializedName());
        syncChanged();
        return true;
    }

    /** Removes and returns one plated portion; caller removes the block if empty afterward. */
    public ItemStack takeOnePortion() {
        if (storedFood.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = storedFood.split(1);
        syncChanged();
        return taken;
    }

    /** Resolves declarative culinary metadata for the stored food stack. */
    public CulinaryFoodMetadata resolveMetadata() {
        return CulinaryRegistry.resolve(storedFood)
            .orElseGet(() -> CulinaryFoodMetadata.builder(
                getBlockState().getValue(PlatedDishBlock.FORM),
                io.github.richasy.hearthharvest.api.culinary.ConsumeMotionStyle.STANDARD_EAT,
                io.github.richasy.hearthharvest.api.culinary.CulinaryCategory.OTHER
            ).build());
    }

    private void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !storedFood.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, storedFood);
            storedFood = ItemStack.EMPTY;
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        storedFood = input.read("StoredFood", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!storedFood.isEmpty()) {
            output.store("StoredFood", ItemStack.CODEC, storedFood);
        }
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
