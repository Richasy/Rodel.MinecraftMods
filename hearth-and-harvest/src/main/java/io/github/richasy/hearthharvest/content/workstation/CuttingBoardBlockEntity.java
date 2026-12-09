package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
import io.github.richasy.hearthharvest.api.workstation.WorkstationMotionState;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.advancement.HearthAdvancements;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.content.fishing.FishingNetworking;
import io.github.richasy.hearthharvest.content.recipe.CuttingBoardRecipe;
import io.github.richasy.hearthharvest.content.recipe.CuttingBoardRecipeInput;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import io.github.richasy.hearthharvest.core.FishFilletCalculator;
import io.github.richasy.hearthharvest.core.FishingLootCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.item.ItemStackTemplate;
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

/**
 * Block entity storing a single item on a {@link CuttingBoardBlock}, tracking tactile multi-chop
 * progress and chopping animation pulses, and executing data-driven cutting recipes.
 */
public final class CuttingBoardBlockEntity extends BlockEntity {
    public static final int MOTION_CHOP = 1;
    public static final int CHOP_ANIMATION_TICKS = 8;

    private ItemStack storedItem = ItemStack.EMPTY;
    private boolean itemCarved;
    private int chopProgress;
    private ItemStack lastChopTool = ItemStack.EMPTY;
    private final WorkstationMotionState motionState = new WorkstationMotionState();

    public CuttingBoardBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.CUTTING_BOARD, pos, state);
    }

    public ItemStack getStoredItem() {
        return storedItem;
    }

    public boolean isItemCarved() {
        return itemCarved;
    }

    public int getChopProgress() {
        return chopProgress;
    }

    public ItemStack getLastChopTool() {
        return lastChopTool;
    }

    public WorkstationMotionState motionState() {
        return motionState;
    }

    public boolean isEmpty() {
        return storedItem.isEmpty();
    }

    public void placeItem(ItemStack stack, boolean carved) {
        storedItem = stack;
        itemCarved = carved;
        chopProgress = 0;
        lastChopTool = ItemStack.EMPTY;
        motionState.resetProgressStep();
        syncChanged();
    }

    public ItemStack removeItem() {
        ItemStack out = storedItem;
        storedItem = ItemStack.EMPTY;
        itemCarved = false;
        chopProgress = 0;
        lastChopTool = ItemStack.EMPTY;
        motionState.clear();
        syncChanged();
        return out;
    }

    /**
     * Executes one chop (or immediate cut for automated Dispensers / single-chop config)
     * using {@code tool} against the stored board item.
     */
    public boolean processItemUsingTool(ItemStack tool, @Nullable Player player, InteractionHand hand) {
        return processItemUsingTool(tool, player, hand, player == null);
    }

    /**
     * Executes a cutting interaction on the stored item. When {@code immediate} is false and
     * hands-on interactions are enabled, advances tactile chop progress with crumb particles and
     * animated tool strikes before completing the recipe on the final chop.
     */
    public boolean processItemUsingTool(ItemStack tool, @Nullable Player player, InteractionHand hand, boolean immediate) {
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
        var cookingCfg = HearthConfigLoader.current().cooking();
        int requiredChops = (!immediate && cookingCfg.enableInWorldWorkstationInteractions())
            ? cookingCfg.cuttingBoardChopsRequired()
            : 1;

        SoundEvent sound = recipe.sound()
            .flatMap(id -> BuiltInRegistries.SOUND_EVENT.getOptional(id))
            .orElse(HearthSounds.BLOCK_CUTTING_BOARD_KNIFE);

        chopProgress++;
        lastChopTool = tool.copyWithCount(1);
        motionState.trigger(serverLevel.getGameTime(), CHOP_ANIMATION_TICKS, MOTION_CHOP, chopProgress);
        spawnChopParticles(serverLevel, storedItem, chopProgress >= requiredChops ? 8 : 4);

        if (chopProgress < requiredChops) {
            float pitch = 0.88F + (chopProgress / (float) requiredChops) * 0.22F;
            serverLevel.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.72F, pitch);
            syncChanged();
            CulinaryEvents.WORKSTATION_INTERACTED.invoker().onWorkstationInteracted(
                serverLevel,
                worldPosition,
                player,
                CulinaryEvents.WorkstationAction.BOARD_CHOP
            );
            return true;
        }

        int fortune = serverLevel.registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .get(Enchantments.FORTUNE)
            .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, tool))
            .orElse(0);

        ItemStack consumedInput = storedItem.copy();
        List<ItemStack> outputs = new java.util.ArrayList<>(recipe.rollResults(serverLevel.getRandom(), fortune));
        applyFishingCuttingBonuses(serverLevel, consumedInput, fortune, player, outputs);
        for (ItemStack out : outputs) {
            Containers.dropItemStack(serverLevel, worldPosition.getX() + 0.5, worldPosition.getY() + 0.2, worldPosition.getZ() + 0.5, out.copy());
        }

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
        chopProgress = 0;
        syncChanged();
        CulinaryEvents.WORKSTATION_INTERACTED.invoker().onWorkstationInteracted(
            serverLevel,
            worldPosition,
            player,
            CulinaryEvents.WorkstationAction.BOARD_CHOP
        );
        CulinaryEvents.ITEM_CUT.invoker().onItemCut(serverLevel, worldPosition, consumedInput, tool, outputs, player);
        return true;
    }

    private void spawnChopParticles(ServerLevel serverLevel, ItemStack ingredient, int count) {
        if (ingredient.isEmpty()) {
            return;
        }
        ItemParticleOption option = new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(ingredient));
        serverLevel.sendParticles(
            option,
            worldPosition.getX() + 0.5,
            worldPosition.getY() + 0.16,
            worldPosition.getZ() + 0.5,
            count,
            0.14,
            0.08,
            0.14,
            0.06
        );
    }

    /**
     * Enhances Cutting Board fish filleting by {@link FishGrade}, awards bonus pearls from clams,
     * and runs the 4-tier blind-box reveal when shucking a {@code hearthharvest:pearl_oyster} on the board.
     */
    private void applyFishingCuttingBonuses(
        ServerLevel serverLevel,
        ItemStack consumedInput,
        int fortune,
        @Nullable Player player,
        List<ItemStack> outputs
    ) {
        String inputId = FishingItemHelper.itemId(consumedInput);
        if ("hearthharvest:pearl_oyster".equals(inputId)) {
            outputs.clear();
            ServerPlayer sp = player instanceof ServerPlayer s ? s : null;
            FishingLootCalculator.PearlShuckOutcome shuck = AnglerJournalService.rollPearlOysterForPlayer(sp, serverLevel.getRandom().nextFloat(), fortune);
            ItemStack reward = FishingItemHelper.itemStack(shuck.itemId(), shuck.count());
            if (!reward.isEmpty()) {
                outputs.add(reward);
            }
            serverLevel.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, shuck.rarity().chimePitch());
            serverLevel.sendParticles(ParticleTypes.WAX_ON, worldPosition.getX() + 0.5, worldPosition.getY() + 0.3, worldPosition.getZ() + 0.5, shuck.rarity().particleBurstCount(), 0.2, 0.15, 0.2, 0.04);
            if (sp != null) {
                AnglerJournalService.recordCurio(sp, shuck.itemId());
                if (shuck.rarity() != BlindBoxRarity.COMMON) {
                    FishingNetworking.sendRevealToast(sp, "hearthharvest.fishing.reveal.pearl_oyster", shuck.itemId(), 0, FishGrade.STANDARD, FishVariant.NORMAL, shuck.rarity(), false);
                }
            }
            FishingEvents.BLIND_BOX_OPENED.invoker().onBlindBoxOpened(serverLevel, worldPosition, sp, "hearthharvest:pearl_oyster", shuck.rarity(), List.copyOf(outputs));
            return;
        }
        if ("hearthharvest:clam".equals(inputId) && FishFilletCalculator.shouldClamDropPearl(serverLevel.getRandom().nextFloat(), fortune)) {
            ItemStack pearl = new ItemStack(HearthItems.WHITE_PEARL);
            outputs.add(pearl);
            serverLevel.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.75F, 1.25F);
            serverLevel.sendParticles(ParticleTypes.END_ROD, worldPosition.getX() + 0.5, worldPosition.getY() + 0.3, worldPosition.getZ() + 0.5, 10, 0.18, 0.12, 0.18, 0.03);
            if (player instanceof ServerPlayer sp) {
                AnglerJournalService.recordCurio(sp, "hearthharvest:white_pearl");
            }
            return;
        }
        FishSpeciesDef species = FishSpeciesCatalog.byItemId(inputId).orElse(null);
        if (species != null) {
            FishGrade grade = FishingItemHelper.getFishGrade(consumedInput);
            FishFilletCalculator.FilletResult bonus = FishFilletCalculator.computeFillet(species, grade, fortune, serverLevel.getRandom().nextFloat());
            int extraFillets = Math.max(0, bonus.filletCount() - 2);
            if (extraFillets > 0 && !bonus.filletItemId().isBlank()) {
                ItemStack extra = FishingItemHelper.itemStack(bonus.filletItemId(), extraFillets);
                if (!extra.isEmpty()) {
                    outputs.add(extra);
                }
            }
            if (bonus.roeCount() > 0 && !bonus.roeItemId().isBlank()) {
                ItemStack roe = FishingItemHelper.itemStack(bonus.roeItemId(), bonus.roeCount());
                if (!roe.isEmpty()) {
                    outputs.add(roe);
                    serverLevel.sendParticles(ParticleTypes.WAX_ON, worldPosition.getX() + 0.5, worldPosition.getY() + 0.28, worldPosition.getZ() + 0.5, 8, 0.15, 0.1, 0.15, 0.02);
                }
            }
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
        chopProgress = input.getIntOr("ChopProgress", 0);
        lastChopTool = input.read("LastChopTool", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        motionState.load(input);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!storedItem.isEmpty()) {
            output.store("StoredItem", ItemStack.CODEC, storedItem);
        }
        output.putBoolean("Carved", itemCarved);
        output.putInt("ChopProgress", chopProgress);
        if (!lastChopTool.isEmpty()) {
            output.store("LastChopTool", ItemStack.CODEC, lastChopTool);
        }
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
