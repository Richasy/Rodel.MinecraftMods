package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.thermal.HeatLevel;
import io.github.richasy.hearthharvest.api.thermal.HeatSourceRegistry;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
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

/** Block entity managing frying progress for stacked ingredients inside a {@link SkilletBlock}. */
public final class SkilletBlockEntity extends BlockEntity {
    private ItemStack storedStack = ItemStack.EMPTY;
    private int cookingTime;
    private int cookingTimeTotal;

    public SkilletBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.SKILLET, pos, state);
    }

    public ItemStack getStoredStack() {
        return storedStack;
    }

    public boolean isHeated() {
        return level != null && HeatSourceRegistry.isHeated(level, worldPosition);
    }

    public boolean tryAddFood(ItemStack held, boolean consume) {
        if (level == null || held.isEmpty()) {
            return false;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        Optional<RecipeHolder<CampfireCookingRecipe>> recipe = findRecipe(serverLevel, held);
        if (recipe.isEmpty()) {
            return false;
        }
        if (storedStack.isEmpty()) {
            storedStack = consume ? held.split(held.getCount()) : held.copy();
            cookingTime = 0;
            cookingTimeTotal = scaledCookTime(recipe.get().value().cookingTime());
            level.playSound(null, worldPosition, HearthSounds.BLOCK_SKILLET_ADD_FOOD, SoundSource.BLOCKS, 0.8F, 1.0F);
            syncChanged();
            return true;
        }
        if (ItemStack.isSameItemSameComponents(storedStack, held) && storedStack.getCount() < storedStack.getMaxStackSize()) {
            int space = storedStack.getMaxStackSize() - storedStack.getCount();
            int add = Math.min(space, held.getCount());
            storedStack.grow(add);
            if (consume) {
                held.shrink(add);
            }
            level.playSound(null, worldPosition, HearthSounds.BLOCK_SKILLET_ADD_FOOD, SoundSource.BLOCKS, 0.8F, 1.0F);
            syncChanged();
            return true;
        }
        return false;
    }

    public ItemStack removeStoredStack() {
        ItemStack out = storedStack;
        storedStack = ItemStack.EMPTY;
        cookingTime = 0;
        cookingTimeTotal = 0;
        syncChanged();
        return out;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SkilletBlockEntity skillet) {
        if (!(level instanceof ServerLevel serverLevel) || skillet.storedStack.isEmpty()) {
            return;
        }
        HeatLevel heatLevel = HeatSourceRegistry.resolveForAppliance(serverLevel, pos);
        if (!heatLevel.isHeated()) {
            if (skillet.cookingTime > 0) {
                skillet.cookingTime = Math.max(0, skillet.cookingTime - 2);
                skillet.setChanged();
            }
            return;
        }
        Optional<RecipeHolder<CampfireCookingRecipe>> recipe = findRecipe(serverLevel, skillet.storedStack);
        if (recipe.isEmpty()) {
            return;
        }
        if (skillet.cookingTimeTotal <= 0) {
            skillet.cookingTimeTotal = scaledCookTime(recipe.get().value().cookingTime(), heatLevel);
        }
        skillet.cookingTime++;
        if (skillet.cookingTime >= skillet.cookingTimeTotal) {
            ItemStack single = skillet.storedStack.split(1);
            ItemStack cooked = recipe.get().value().assemble(new SingleRecipeInput(single));
            Containers.dropItemStack(serverLevel, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, cooked);
            skillet.cookingTime = 0;
            skillet.cookingTimeTotal = skillet.storedStack.isEmpty() ? 0 : scaledCookTime(recipe.get().value().cookingTime(), heatLevel);
            skillet.syncChanged();
        }
    }

    private static int scaledCookTime(int baseTicks) {
        return scaledCookTime(baseTicks, HeatLevel.HEATED);
    }

    private static int scaledCookTime(int baseTicks, HeatLevel heatLevel) {
        float speed = Math.max(0.1F, HearthConfigLoader.current().cookingSpeedMultiplier() * Math.max(1.0F, heatLevel.speedMultiplier()));
        return Math.max(1, Math.round(baseTicks / speed));
    }

    private static Optional<RecipeHolder<CampfireCookingRecipe>> findRecipe(ServerLevel level, ItemStack stack) {
        return level.recipeAccess().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), level);
    }

    private void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !storedStack.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, storedStack);
            storedStack = ItemStack.EMPTY;
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        storedStack = input.read("StoredStack", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        cookingTime = input.getIntOr("CookingTime", 0);
        cookingTimeTotal = input.getIntOr("CookingTimeTotal", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!storedStack.isEmpty()) {
            output.store("StoredStack", ItemStack.CODEC, storedStack);
        }
        output.putInt("CookingTime", cookingTime);
        output.putInt("CookingTimeTotal", cookingTimeTotal);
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
