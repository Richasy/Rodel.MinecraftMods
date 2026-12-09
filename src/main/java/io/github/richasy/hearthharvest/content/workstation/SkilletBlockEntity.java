package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalSample;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.api.workstation.WorkstationMotionState;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import io.github.richasy.hearthharvest.core.ThermalCalculator;
import io.github.richasy.hearthharvest.core.WorkstationInteractionMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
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

/**
 * Block entity managing frying progress, double-sided sear flipping, and parabolic toss animation
 * for stacked ingredients inside a {@link SkilletBlock}.
 */
public final class SkilletBlockEntity extends BlockEntity {
    public static final int MOTION_FLIP = 1;
    public static final int FLIP_ANIMATION_TICKS = 12;
    private static final int FLIP_COOLDOWN_TICKS = 10;

    private ItemStack storedStack = ItemStack.EMPTY;
    private int cookingTime;
    private int cookingTimeTotal;
    private boolean flipped;
    private long lastFlipGameTime = -100L;
    private final WorkstationMotionState motionState = new WorkstationMotionState();

    public SkilletBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.SKILLET, pos, state);
    }

    public ItemStack getStoredStack() {
        return storedStack;
    }

    public boolean isFlipped() {
        return flipped;
    }

    public int getCookingTime() {
        return cookingTime;
    }

    public int getCookingTimeTotal() {
        return cookingTimeTotal;
    }

    public WorkstationMotionState motionState() {
        return motionState;
    }

    public boolean isHeated() {
        return level != null && ThermalRegistry.sampleForAppliance(level, worldPosition).isHeated();
    }

    /** Returns true when frying food is in the ideal mid-cook window for a double-sided sear flip. */
    public boolean isReadyToFlip() {
        return !storedStack.isEmpty() && !flipped && cookingTimeTotal > 0 && cookingTime >= cookingTimeTotal / 3;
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
            flipped = false;
            ThermalTier tier = ThermalRegistry.sampleForAppliance(serverLevel, worldPosition).effectiveTier();
            cookingTimeTotal = scaledCookTime(recipe.get().value().cookingTime(), tier, false);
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
        flipped = false;
        motionState.clear();
        syncChanged();
        return out;
    }

    /**
     * Flips/tosses frying food in-world for a double-sided sear speed bonus and parabolic flip animation.
     */
    public boolean tryFlip(@Nullable Player player) {
        var cookingCfg = HearthConfigLoader.current().cooking();
        if (level == null || !cookingCfg.enableInWorldWorkstationInteractions() || storedStack.isEmpty()) {
            return false;
        }
        if (!isHeated()) {
            return false;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        long now = serverLevel.getGameTime();
        if (!WorkstationInteractionMath.canTrigger(now, lastFlipGameTime, FLIP_COOLDOWN_TICKS)) {
            return false;
        }
        Optional<RecipeHolder<CampfireCookingRecipe>> recipe = findRecipe(serverLevel, storedStack);
        if (recipe.isEmpty()) {
            return false;
        }
        lastFlipGameTime = now;
        boolean newlyFlipped = !flipped;
        flipped = true;
        ThermalTier tier = ThermalRegistry.sampleForAppliance(serverLevel, worldPosition).effectiveTier();
        int newTotal = scaledCookTime(recipe.get().value().cookingTime(), tier, true);
        if (newlyFlipped && cookingTimeTotal > 0) {
            float progressRatio = Math.min(0.95F, cookingTime / (float) cookingTimeTotal);
            cookingTimeTotal = newTotal;
            cookingTime = Math.min(newTotal, Math.max(cookingTime, Math.round(progressRatio * newTotal) + 2));
        } else {
            cookingTimeTotal = newTotal;
        }
        motionState.trigger(now, FLIP_ANIMATION_TICKS, MOTION_FLIP, 1);

        serverLevel.playSound(
            null,
            worldPosition,
            HearthSounds.BLOCK_SKILLET_SIZZLE,
            SoundSource.BLOCKS,
            0.85F,
            1.22F + serverLevel.getRandom().nextFloat() * 0.14F
        );
        double cx = worldPosition.getX() + 0.5;
        double cy = worldPosition.getY() + 0.25;
        double cz = worldPosition.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.SMOKE, cx, cy, cz, 5, 0.16, 0.08, 0.16, 0.025);
        serverLevel.sendParticles(ParticleTypes.FLAME, cx, cy - 0.05, cz, 2, 0.12, 0.04, 0.12, 0.01);
        serverLevel.sendParticles(
            new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(storedStack)),
            cx, cy + 0.06, cz, 4, 0.12, 0.10, 0.12, 0.05
        );

        syncChanged();
        CulinaryEvents.WORKSTATION_INTERACTED.invoker().onWorkstationInteracted(
            serverLevel,
            worldPosition,
            player,
            CulinaryEvents.WorkstationAction.SKILLET_FLIP
        );
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SkilletBlockEntity skillet) {
        if (!(level instanceof ServerLevel serverLevel) || skillet.storedStack.isEmpty()) {
            return;
        }
        ThermalSample thermal = ThermalRegistry.sampleForAppliance(serverLevel, pos);
        if (!thermal.isHeated()) {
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
            skillet.cookingTimeTotal = scaledCookTime(recipe.get().value().cookingTime(), thermal.effectiveTier(), skillet.flipped);
        }
        skillet.cookingTime++;
        if (skillet.cookingTime >= skillet.cookingTimeTotal) {
            ItemStack single = skillet.storedStack.split(1);
            ItemStack cooked = recipe.get().value().assemble(new SingleRecipeInput(single));
            Containers.dropItemStack(serverLevel, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, cooked);
            skillet.cookingTime = 0;
            skillet.flipped = false;
            skillet.cookingTimeTotal = skillet.storedStack.isEmpty()
                ? 0
                : scaledCookTime(recipe.get().value().cookingTime(), thermal.effectiveTier(), false);
            skillet.syncChanged();
        }
    }

    private static int scaledCookTime(int baseTicks, ThermalTier tier, boolean flipped) {
        var cookingCfg = HearthConfigLoader.current().cooking();
        float flipBonus = flipped ? cookingCfg.skilletFlipSpeedBonusMultiplier() : 1.0F;
        return ThermalCalculator.computeCookTicks(baseTicks, tier, cookingCfg.cookingSpeedMultiplier(), flipBonus);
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
        flipped = input.getBooleanOr("Flipped", false);
        motionState.load(input);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!storedStack.isEmpty()) {
            output.store("StoredStack", ItemStack.CODEC, storedStack);
        }
        output.putInt("CookingTime", cookingTime);
        output.putInt("CookingTimeTotal", cookingTimeTotal);
        output.putBoolean("Flipped", flipped);
        motionState.save(output);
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
