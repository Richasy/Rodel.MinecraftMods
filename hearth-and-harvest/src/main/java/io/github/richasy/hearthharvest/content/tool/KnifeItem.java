package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Culinary knife tool capable of carving on Cutting Boards, harvesting straw/ham, and slicing cakes. */
public final class KnifeItem extends Item {
    public static final ToolMaterial FLINT_MATERIAL = new ToolMaterial(
        BlockTags.INCORRECT_FOR_WOODEN_TOOL,
        131,
        4.0F,
        1.0F,
        5,
        HearthTags.Items.FLINT_REPAIR
    );

    public KnifeItem(ToolMaterial material, float attackDamage, float attackSpeed, Properties properties) {
        super(material.applyToolProperties(properties, HearthTags.Blocks.MINEABLE_WITH_KNIFE, attackDamage, attackSpeed, 0.0F));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(HearthTags.Blocks.DROPS_CAKE_SLICE) && state.hasProperty(CakeBlock.BITES)) {
            if (!level.isClientSide()) {
                int bites = state.getValue(CakeBlock.BITES);
                if (bites < 6) {
                    level.setBlock(pos, state.setValue(CakeBlock.BITES, bites + 1), Block.UPDATE_ALL);
                } else {
                    level.removeBlock(pos, false);
                }
                Block.popResource(level, pos, new ItemStack(HearthItems.CAKE_SLICE));
                level.playSound(null, pos, SoundEvents.WOOL.breakSound().orElseThrow(), SoundSource.PLAYERS, 0.8F, 0.8F);
                Player player = context.getPlayer();
                if (player != null) {
                    context.getItemInHand().hurtAndBreak(1, player, context.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }
}
