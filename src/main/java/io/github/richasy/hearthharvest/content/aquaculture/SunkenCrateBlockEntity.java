package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
import io.github.richasy.hearthharvest.api.workstation.WorkstationMotionState;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.content.fishing.FishingNetworking;
import io.github.richasy.hearthharvest.core.FishingLootCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Drives the 24-tick physical blind-box unboxing ritual for Sunken Crates, Magma Lockboxes,
 * and Void Coffers, launching rewards in a celebratory fountain.
 */
public final class SunkenCrateBlockEntity extends BlockEntity {
    public static final int UNBOXING_DURATION_TICKS = 24;

    private final WorkstationMotionState motionState = new WorkstationMotionState();
    private boolean opening;
    private int openingTicks;
    private @Nullable UUID openerUuid;
    private String crateId;

    public SunkenCrateBlockEntity(BlockPos pos, BlockState state) {
        super(AquacultureRegistries.SUNKEN_CRATE, pos, state);
        this.crateId = state.getBlock() instanceof SunkenCrateBlock scb
            ? scb.crateId()
            : "hearthharvest:sunken_crate";
    }

    public WorkstationMotionState motionState() {
        return motionState;
    }

    public int getOpeningTicks() {
        return openingTicks;
    }

    public boolean isOpening() {
        return opening;
    }

    public String getCrateId() {
        return crateId;
    }

    /** Starts the 24-tick lid-rattle unboxing ritual. */
    public void beginOpening(ServerLevel level, @Nullable ServerPlayer opener) {
        if (opening) {
            return;
        }
        opening = true;
        openingTicks = 0;
        openerUuid = opener != null ? opener.getUUID() : null;
        motionState.trigger(level.getGameTime(), UNBOXING_DURATION_TICKS, 1, 0);
        BlockState state = getBlockState();
        if (state.hasProperty(SunkenCrateBlock.OPENING) && !state.getValue(SunkenCrateBlock.OPENING)) {
            level.setBlock(worldPosition, state.setValue(SunkenCrateBlock.OPENING, true), Block.UPDATE_ALL);
        }
        syncChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SunkenCrateBlockEntity crate) {
        if (!(level instanceof ServerLevel serverLevel) || !crate.opening) {
            return;
        }
        crate.openingTicks++;
        if (crate.openingTicks % 4 == 0) {
            float pitch = 0.75F + 0.03F * crate.openingTicks;
            serverLevel.playSound(null, pos, crate.rattleSound(), SoundSource.BLOCKS, 0.7F, pitch);
            serverLevel.sendParticles(
                crate.suspenseParticle(),
                pos.getX() + 0.5,
                pos.getY() + 0.9,
                pos.getZ() + 0.5,
                6,
                0.28,
                0.15,
                0.28,
                0.04
            );
            serverLevel.sendParticles(
                ParticleTypes.WAX_ON,
                pos.getX() + 0.5,
                pos.getY() + 0.85,
                pos.getZ() + 0.5,
                4,
                0.25,
                0.12,
                0.25,
                0.02
            );
        }
        if (crate.openingTicks >= UNBOXING_DURATION_TICKS) {
            ServerPlayer opener = crate.openerUuid != null
                ? serverLevel.getServer().getPlayerList().getPlayer(crate.openerUuid)
                : null;
            crate.finishUnboxing(serverLevel, pos, opener);
        }
    }

    /** Completes unboxing immediately, launching reward items in a fountain and removing the crate block. */
    public List<ItemStack> finishUnboxing(ServerLevel serverLevel, BlockPos pos, @Nullable ServerPlayer opener) {
        RandomSource random = serverLevel.getRandom();
        List<FishingLootCalculator.BlindBoxDrop> drops = AnglerJournalService.rollCrateLootForPlayer(
            opener,
            crateId,
            random.nextFloat(),
            random.nextFloat(),
            random.nextFloat()
        );

        List<ItemStack> spawned = new ArrayList<>(drops.size());
        BlindBoxRarity highestRarity = BlindBoxRarity.COMMON;
        String highlightItemId = crateId;

        for (FishingLootCalculator.BlindBoxDrop drop : drops) {
            ItemStack stack = FishingItemHelper.itemStack(drop.itemId(), drop.count());
            if (stack.isEmpty()) {
                continue;
            }
            spawned.add(stack.copy());
            if (drop.rarity().ordinal() >= highestRarity.ordinal()) {
                highestRarity = drop.rarity();
                highlightItemId = drop.itemId();
            }
            if (opener != null && FishingItemHelper.isTrackedCurio(drop.itemId())) {
                AnglerJournalService.recordCurio(opener, drop.itemId());
            }

            ItemEntity entity = new ItemEntity(
                serverLevel,
                pos.getX() + 0.5,
                pos.getY() + 0.85,
                pos.getZ() + 0.5,
                stack
            );
            double vx = (random.nextDouble() - 0.5) * 0.22;
            double vy = 0.28 + random.nextDouble() * 0.14;
            double vz = (random.nextDouble() - 0.5) * 0.22;
            entity.setDeltaMovement(vx, vy, vz);
            entity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(entity);
        }

        serverLevel.playSound(
            null,
            pos,
            SoundEvents.PLAYER_LEVELUP,
            SoundSource.BLOCKS,
            0.75F,
            highestRarity.chimePitch()
        );
        serverLevel.sendParticles(
            celebrationParticle(highestRarity),
            pos.getX() + 0.5,
            pos.getY() + 0.9,
            pos.getZ() + 0.5,
            highestRarity.particleBurstCount(),
            0.35,
            0.25,
            0.35,
            0.08
        );

        if (opener != null) {
            FishingNetworking.sendRevealToast(
                opener,
                "hearthharvest.reveal.crate_unboxed",
                highlightItemId,
                0,
                FishGrade.STANDARD,
                FishVariant.NORMAL,
                highestRarity,
                false
            );
        }
        FishingEvents.BLIND_BOX_OPENED.invoker().onBlindBoxOpened(
            serverLevel,
            pos,
            opener,
            crateId,
            highestRarity,
            List.copyOf(spawned)
        );

        BlockState state = getBlockState();
        boolean waterlogged = state.hasProperty(SunkenCrateBlock.WATERLOGGED) && state.getValue(SunkenCrateBlock.WATERLOGGED);
        serverLevel.setBlock(pos, waterlogged ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        return spawned;
    }

    private SoundEvent rattleSound() {
        if ("hearthharvest:magma_lockbox".equals(crateId)) {
            return SoundEvents.IRON_TRAPDOOR_OPEN;
        }
        if ("hearthharvest:void_coffer".equals(crateId)) {
            return SoundEvents.AMETHYST_BLOCK_CHIME;
        }
        return SoundEvents.WOODEN_TRAPDOOR_OPEN;
    }

    private ParticleOptions suspenseParticle() {
        if ("hearthharvest:magma_lockbox".equals(crateId)) {
            return ParticleTypes.FLAME;
        }
        if ("hearthharvest:void_coffer".equals(crateId)) {
            return ParticleTypes.REVERSE_PORTAL;
        }
        return ParticleTypes.BUBBLE_POP;
    }

    private static ParticleOptions celebrationParticle(BlindBoxRarity rarity) {
        return switch (rarity) {
            case LEGENDARY -> ParticleTypes.END_ROD;
            case RARE -> ParticleTypes.SOUL_FIRE_FLAME;
            case UNCOMMON, COMMON -> ParticleTypes.HAPPY_VILLAGER;
        };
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
        motionState.load(input);
        opening = input.getBooleanOr("Opening", false);
        openingTicks = input.getIntOr("OpeningTicks", 0);
        String savedId = input.getStringOr("CrateId", "");
        if (!savedId.isBlank()) {
            crateId = savedId;
        }
        String rawUuid = input.getStringOr("OpenerUuid", "");
        if (!rawUuid.isBlank()) {
            try {
                openerUuid = UUID.fromString(rawUuid);
            } catch (IllegalArgumentException ignored) {
                openerUuid = null;
            }
        } else {
            openerUuid = null;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        motionState.save(output);
        output.putBoolean("Opening", opening);
        output.putInt("OpeningTicks", openingTicks);
        output.putString("CrateId", crateId);
        if (openerUuid != null) {
            output.putString("OpenerUuid", openerUuid.toString());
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
