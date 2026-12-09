package io.github.richasy.hearthharvest.content.workstation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** 27-slot directional collector basket block entity pulling dropped items from its open face. */
public final class BasketBlockEntity extends RandomizableContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private int cooldown;

    public BasketBlockEntity(BlockPos pos, BlockState state) {
        super(HearthBlockEntities.BASKET, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BasketBlockEntity basket) {
        if (!state.getValue(BasketBlock.ENABLED)) {
            return;
        }
        if (basket.cooldown > 0) {
            basket.cooldown--;
            return;
        }
        basket.cooldown = 4;
        Direction facing = state.getValue(BasketBlock.FACING);
        AABB captureBox = new AABB(pos).minmax(new AABB(pos.relative(facing)));
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, captureBox, EntitySelector.ENTITY_STILL_ALIVE);
        for (ItemEntity itemEntity : dropped) {
            if (HopperBlockEntity.addItem(basket, itemEntity)) {
                basket.setChanged();
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!trySaveLootTable(output)) {
            ContainerHelper.saveAllItems(output, items);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(input)) {
            ContainerHelper.loadAllItems(input, items);
        }
    }

    @Override
    public int getContainerSize() {
        return 27;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> newItems) {
        this.items = newItems;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("hearthharvest.container.basket");
    }

    @Override
    protected AbstractContainerMenu createMenu(int syncId, Inventory playerInventory) {
        return ChestMenu.threeRows(syncId, playerInventory, this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, items);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
