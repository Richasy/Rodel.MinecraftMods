package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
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

/** Stores a single mounted {@link FishRecord} specimen for the Fish Trophy Plaque. */
public final class FishTrophyPlaqueBlockEntity extends BlockEntity {
    private @Nullable FishRecord mountedFish;

    public FishTrophyPlaqueBlockEntity(BlockPos pos, BlockState state) {
        super(AquacultureRegistries.FISH_TROPHY_PLAQUE, pos, state);
    }

    public boolean hasFish() {
        return mountedFish != null;
    }

    public @Nullable FishRecord getMountedFish() {
        return mountedFish;
    }

    public void mountFish(FishRecord record) {
        this.mountedFish = record;
        syncChanged();
    }

    public ItemStack takeMountedFish() {
        if (mountedFish == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = FishingItemHelper.createCulinaryFish(mountedFish);
        mountedFish = null;
        syncChanged();
        return stack;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && mountedFish != null) {
            ItemStack drop = FishingItemHelper.createCulinaryFish(mountedFish);
            if (!drop.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
            }
            mountedFish = null;
        }
        super.preRemoveSideEffects(pos, state);
    }

    private void syncChanged() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (input.getBooleanOr("HasFish", false)) {
            String sp = input.getStringOr("Species", "minecraft:cod");
            int len = input.getIntOr("LengthCm", 30);
            FishGrade gr = FishGrade.fromName(input.getStringOr("Grade", "standard"));
            FishVariant va = FishVariant.fromName(input.getStringOr("Variant", "normal"));
            String dim = input.getStringOr("Dimension", "minecraft:overworld");
            long day = input.getLongOr("CaughtDay", 0L);
            String catcher = input.getStringOr("Catcher", "");
            mountedFish = new FishRecord(sp, len, gr, va, dim, day, catcher);
        } else {
            mountedFish = null;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("HasFish", mountedFish != null);
        if (mountedFish != null) {
            output.putString("Species", mountedFish.speciesId());
            output.putInt("LengthCm", mountedFish.lengthCm());
            output.putString("Grade", mountedFish.grade().serializedName());
            output.putString("Variant", mountedFish.variant().serializedName());
            output.putString("Dimension", mountedFish.dimensionId());
            output.putLong("CaughtDay", mountedFish.caughtDay());
            output.putString("Catcher", mountedFish.catcherName());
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
