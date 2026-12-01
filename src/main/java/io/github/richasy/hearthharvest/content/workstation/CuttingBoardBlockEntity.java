package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.content.advancement.HearthAdvancements;
import io.github.richasy.hearthharvest.content.recipe.CuttingBoardRecipe;
import io.github.richasy.hearthharvest.content.recipe.CuttingBoardRecipeInput;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Block entity storing a single item on a {@link CuttingBoardBlock} and executing data-driven cutting recipes. */
public final class CuttingBoardBlockEntity extends BlockEntity {
    private ItemStack storedItem = ItemStack.EMPTY;
    private boolean itemCarved;

    public CuttingBoardBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.CUTTING_BOARD, pos, state);
    }

    public ItemStack getStoredItem() {
        return storedItem;
    }

    public boolean isItemCarved() {
        return itemCarved;
    }

    public boolean isEmpty() {
        return storedItem.isEmpty();
    }

    public void placeItem(ItemStack stack, boolean carved) {
        storedItem = stack;
        itemCarved = carved;
        syncChanged();
    }

    public ItemStack removeItem() {
        ItemStack out = storedItem;
        storedItem = ItemStack.EMPTY;
        itemCarved = false;
        syncChanged();
        return out;
    }

    public boolean processItemUsingTool(ItemStack tool, @Nullable Player player, InteractionHand hand) {
        if (level == null || storedItem.isEmpty() || tool.isEmpty()) {
            return false;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        CuttingBoardRecipeInput input = new CuttingBoardRecipeInput(storedItem, tool);
        Optional<RecipeHolder<CuttingBoardRecipe>> match = serverLevel.recipeAccess().getRecipeFor(HearthRecipes.CUTTING_TYPE, input, serverLevel);
        if (match.isEmpty()) {
            return false;
        }
        CuttingBoardRecipe recipe = match.get().value();
        int fortune = serverLevel.registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .get(Enchantments.FORTUNE)
            .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, tool))
            .orElse(0);

        ItemStack consumedInput = storedItem.copy();
        List<ItemStack> outputs = recipe.rollResults(serverLevel.getRandom(), fortune);
        for (ItemStack out : outputs) {
            Containers.dropItemStack(serverLevel, worldPosition.getX() + 0.5, worldPosition.getY() + 0.2, worldPosition.getZ() + 0.5, out.copy());
        }

        SoundEvent sound = recipe.sound()
            .flatMap(id -> BuiltInRegistries.SOUND_EVENT.getOptional(id))
            .orElse(HearthSounds.BLOCK_CUTTING_BOARD_KNIFE);
        serverLevel.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.9F, 0.95F + serverLevel.getRandom().nextFloat() * 0.1F);

        if (player != null) {
            tool.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            if (player instanceof ServerPlayer serverPlayer && HearthAdvancements.USE_CUTTING_BOARD != null) {
                HearthAdvancements.USE_CUTTING_BOARD.trigger(serverPlayer);
            }
        } else {
            tool.hurtAndBreak(1, serverLevel, null, ignored -> {});
        }

        storedItem = ItemStack.EMPTY;
        itemCarved = false;
        syncChanged();
        CulinaryEvents.ITEM_CUT.invoker().onItemCut(serverLevel, worldPosition, consumedInput, tool, outputs, player);
        return true;
    }

    private void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !storedItem.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, storedItem);
            storedItem = ItemStack.EMPTY;
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        storedItem = input.read("StoredItem", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        itemCarved = input.getBooleanOr("Carved", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!storedItem.isEmpty()) {
            output.store("StoredItem", ItemStack.CODEC, storedItem);
        }
        output.putBoolean("Carved", itemCarved);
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
