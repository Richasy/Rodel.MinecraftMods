package io.github.richasy.rodel.buildsim.mc;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.tools.BuildTool;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Server- and client-safe conversion between pure-Java {@link BlockStateSpec} and live Minecraft
 * 26.3 {@link BlockState} instances across both vanilla and modded block registries, including
 * vanilla-exact camera-based {@link Block#getStateForPlacement(BlockPlaceContext)} resolution and
 * explicit direction/half/open-state overrides.
 */
public final class BlockStateCodec {
    public record PlacementResult(
        BlockPos3i targetPos,
        BlockStateSpec state,
        boolean replacingClicked
    ) {}

    private static final Map<Item, Block> WALL_BLOCK_CACHE = new IdentityHashMap<>();
    private static volatile boolean wallBlockCachePopulated;

    private BlockStateCodec() {}

    public static BlockStateSpec toSpec(BlockState state) {
        Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        Map<String, String> props = new TreeMap<>();
        for (Property<?> property : state.getProperties()) {
            props.put(property.getName(), propertyValueName(state, property));
        }
        return new BlockStateSpec(key.toString(), props);
    }

    public static Optional<BlockState> toMcState(BlockStateSpec spec) {
        Identifier id = Identifier.tryParse(spec.blockId());
        if (id == null) {
            return Optional.empty();
        }
        Optional<Block> optBlock = BuiltInRegistries.BLOCK.getOptional(id);
        if (optBlock.isEmpty()) {
            return Optional.empty();
        }
        Block block = optBlock.get();
        BlockState state = block.defaultBlockState();
        StateDefinition<Block, BlockState> definition = block.getStateDefinition();
        for (Map.Entry<String, String> entry : spec.properties().entrySet()) {
            Property<?> prop = definition.getProperty(entry.getKey());
            if (prop == null) {
                continue;
            }
            state = applyProperty(state, prop, entry.getValue());
        }
        return Optional.of(state);
    }

    /**
     * Resolves placement target cell and exact {@link BlockStateSpec} using Minecraft's real
     * {@link Block#getStateForPlacement(BlockPlaceContext)} driven by the modeling camera's
     * {@code (yawDeg, pitchDeg)} and sub-voxel ray hit coordinates, then layers explicit user
     * overrides for direction, top/bottom half, and open/closed state (trapdoors, doors, fence
     * gates, and modded shutters).
     */
    public static PlacementResult resolvePlacement(
        @Nullable Level level,
        BlockStateSpec base,
        BlockPos3i hitPos,
        BlockPos3i adjacentPos,
        Direction clickedFace,
        @Nullable Vec3 clickLocation,
        boolean inside,
        boolean groundPlaneFallback,
        float cameraYawDeg,
        float cameraPitchDeg,
        BuildTool.PlaceFacing facingMode,
        BuildTool.PlaceHalf halfMode,
        BuildTool.PlaceOpen openMode
    ) {
        Direction safeFace = clickedFace != null ? clickedFace : Direction.UP;
        BuildTool.PlaceFacing safeFacing = facingMode != null ? facingMode : BuildTool.PlaceFacing.AUTO;
        BuildTool.PlaceHalf safeHalf = halfMode != null ? halfMode : BuildTool.PlaceHalf.AUTO;
        BuildTool.PlaceOpen safeOpen = openMode != null ? openMode : BuildTool.PlaceOpen.CLOSED;
        if (base == null || base.isAir()) {
            return new PlacementResult(adjacentPos, BlockStateSpec.AIR, false);
        }
        Identifier id = Identifier.tryParse(base.blockId());
        if (id == null) {
            return new PlacementResult(adjacentPos, base, false);
        }
        Optional<Block> optBlock = BuiltInRegistries.BLOCK.getOptional(id);
        if (optBlock.isEmpty()) {
            return new PlacementResult(adjacentPos, base, false);
        }
        Block block = optBlock.get();
        Vec3 safeClickLoc = clickLocation != null
            ? clickLocation
            : defaultFaceClickLocation(hitPos, safeFace);

        BlockPos3i resolvedPos = adjacentPos;
        boolean replacing = false;
        BlockState vanillaState = null;

        if (level != null) {
            BlockPos mcHitPos = new BlockPos(hitPos.x(), hitPos.y(), hitPos.z());
            BlockHitResult hitResult = new BlockHitResult(safeClickLoc, safeFace, mcHitPos, inside);
            Item blockItem = block.asItem();
            ItemStack stack = blockItem != Items.AIR ? new ItemStack(blockItem) : ItemStack.EMPTY;
            boolean suppressSameSlabMerge = block instanceof SlabBlock
                && safeHalf != BuildTool.PlaceHalf.AUTO
                && !groundPlaneFallback
                && level.getBlockState(mcHitPos).is(block);
            boolean forceNoReplace = groundPlaneFallback || suppressSameSlabMerge;

            CameraBlockPlaceContext ctx = new CameraBlockPlaceContext(
                level,
                stack,
                hitResult,
                cameraYawDeg,
                cameraPitchDeg,
                false,
                forceNoReplace
            );

            Block candidateBlock = resolveWallSiblingIfApplicable(block, blockItem, safeFace);
            try {
                vanillaState = candidateBlock.getStateForPlacement(ctx);
                if (vanillaState == null && candidateBlock != block) {
                    vanillaState = block.getStateForPlacement(ctx);
                }
            } catch (RuntimeException ignored) {
                vanillaState = null;
            }

            if (vanillaState != null) {
                BlockPos placedMcPos = ctx.getClickedPos();
                resolvedPos = new BlockPos3i(placedMcPos.getX(), placedMcPos.getY(), placedMcPos.getZ());
                replacing = ctx.replacingClickedOnBlock();
            }
        }

        BlockStateSpec spec;
        if (vanillaState != null) {
            spec = applyExplicitOverrides(
                level,
                resolvedPos,
                toSpec(vanillaState),
                vanillaState.getBlock(),
                safeFacing,
                safeHalf,
                safeOpen
            );
        } else {
            spec = applyPlacementOrientation(
                base,
                safeFace,
                Direction.fromYRot(cameraYawDeg),
                orderedDirectionsForYawPitch(cameraYawDeg, cameraPitchDeg)[0],
                safeClickLoc.y - hitPos.y(),
                safeFacing,
                safeHalf,
                safeOpen
            );
        }
        return new PlacementResult(resolvedPos, spec, replacing);
    }

    /**
     * Toggles the boolean {@code open} property on an already-placed block (trapdoors, doors, fence
     * gates, and modded shutters/windows), returning empty if the block does not define one.
     */
    public static Optional<BlockStateSpec> toggleOpenState(BlockState existing) {
        if (existing == null || existing.isAir()) {
            return Optional.empty();
        }
        Property<?> openProp = existing.getBlock().getStateDefinition().getProperty("open");
        if (openProp instanceof BooleanProperty boolProp && existing.hasProperty(boolProp)) {
            boolean current = existing.getValue(boolProp);
            return Optional.of(toSpec(existing.setValue(boolProp, !current)));
        }
        return Optional.empty();
    }

    /**
     * Computes the exact Minecraft 3D look-direction priority order matching
     * {@link Direction#orderedByNearest(net.minecraft.world.entity.Entity)} for a detached modeling
     * camera's {@code (yawDeg, pitchDeg)}.
     */
    public static Direction[] orderedDirectionsForYawPitch(float yawDeg, float pitchDeg) {
        float pitchRad = pitchDeg * ((float) Math.PI / 180.0f);
        float negYawRad = -yawDeg * ((float) Math.PI / 180.0f);
        float sinPitch = Mth.sin(pitchRad);
        float cosPitch = Mth.cos(pitchRad);
        float sinNegYaw = Mth.sin(negYawRad);
        float cosNegYaw = Mth.cos(negYawRad);
        boolean east = sinNegYaw > 0.0f;
        boolean up = sinPitch < 0.0f;
        boolean south = cosNegYaw > 0.0f;
        float xMag = (east ? sinNegYaw : -sinNegYaw) * cosPitch;
        float yMag = up ? -sinPitch : sinPitch;
        float zMag = (south ? cosNegYaw : -cosNegYaw) * cosPitch;
        Direction dirX = east ? Direction.EAST : Direction.WEST;
        Direction dirY = up ? Direction.UP : Direction.DOWN;
        Direction dirZ = south ? Direction.SOUTH : Direction.NORTH;

        if (xMag > zMag) {
            if (yMag > xMag) {
                return makeOrder(dirY, dirX, dirZ);
            }
            return zMag > yMag ? makeOrder(dirX, dirZ, dirY) : makeOrder(dirX, dirY, dirZ);
        }
        if (yMag > zMag) {
            return makeOrder(dirY, dirZ, dirX);
        }
        return xMag > yMag ? makeOrder(dirZ, dirX, dirY) : makeOrder(dirZ, dirY, dirX);
    }

    private static Direction[] makeOrder(Direction first, Direction second, Direction third) {
        return new Direction[]{
            first,
            second,
            third,
            third.getOpposite(),
            second.getOpposite(),
            first.getOpposite()
        };
    }

    /**
     * Resolves directional, vertical, and open/closed placement properties for shape tools (Line,
     * Wall, Box, Brush) and fallback placement when no live block context is available.
     */
    public static BlockStateSpec applyPlacementOrientation(
        BlockStateSpec base,
        Direction clickedFace,
        Direction cameraHorizontalFacing,
        BuildTool.PlaceFacing facingMode,
        BuildTool.PlaceHalf halfMode
    ) {
        return applyPlacementOrientation(
            base,
            clickedFace,
            cameraHorizontalFacing,
            cameraHorizontalFacing,
            0.25,
            facingMode,
            halfMode,
            BuildTool.PlaceOpen.CLOSED
        );
    }

    public static BlockStateSpec applyPlacementOrientation(
        BlockStateSpec base,
        Direction clickedFace,
        Direction cameraHorizontalFacing,
        Direction cameraNearestLooking,
        double localClickY,
        BuildTool.PlaceFacing facingMode,
        BuildTool.PlaceHalf halfMode,
        BuildTool.PlaceOpen openMode
    ) {
        if (base == null || base.isAir()) {
            return BlockStateSpec.AIR;
        }
        Identifier id = Identifier.tryParse(base.blockId());
        if (id == null) {
            return base;
        }
        Optional<Block> optBlock = BuiltInRegistries.BLOCK.getOptional(id);
        if (optBlock.isEmpty()) {
            return base;
        }
        StateDefinition<Block, BlockState> def = optBlock.get().getStateDefinition();
        Map<String, String> props = new TreeMap<>(base.properties());
        Direction safeFace = clickedFace != null ? clickedFace : Direction.UP;
        Direction safeCam = (cameraHorizontalFacing != null && cameraHorizontalFacing.getAxis().isHorizontal())
            ? cameraHorizontalFacing
            : Direction.NORTH;
        Direction safeLook3d = cameraNearestLooking != null ? cameraNearestLooking : safeCam;
        BuildTool.PlaceFacing safeFacingMode = facingMode != null ? facingMode : BuildTool.PlaceFacing.AUTO;
        BuildTool.PlaceHalf safeHalfMode = halfMode != null ? halfMode : BuildTool.PlaceHalf.AUTO;
        BuildTool.PlaceOpen safeOpenMode = openMode != null ? openMode : BuildTool.PlaceOpen.CLOSED;

        Direction horiz = switch (safeFacingMode) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
            default -> safeCam;
        };

        Property<?> facingProp = def.getProperty("facing");
        if (facingProp != null && (safeFacingMode != BuildTool.PlaceFacing.AUTO || !props.containsKey("facing"))) {
            boolean allowsVertical = facingProp.getValue("up").isPresent() || facingProp.getValue("down").isPresent();
            Direction desired = switch (safeFacingMode) {
                case UP -> allowsVertical ? Direction.UP : horiz;
                case DOWN -> allowsVertical ? Direction.DOWN : horiz;
                case NORTH -> Direction.NORTH;
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
                case AUTO -> allowsVertical ? safeLook3d.getOpposite() : horiz;
            };
            if (facingProp.getValue(desired.getSerializedName()).isPresent()) {
                props.put("facing", desired.getSerializedName());
            } else if (facingProp.getValue(horiz.getSerializedName()).isPresent()) {
                props.put("facing", horiz.getSerializedName());
            }
        }

        Property<?> axisProp = def.getProperty("axis");
        if (axisProp != null && (safeFacingMode != BuildTool.PlaceFacing.AUTO || !props.containsKey("axis"))) {
            Direction.Axis axis = switch (safeFacingMode) {
                case UP, DOWN -> Direction.Axis.Y;
                case EAST, WEST -> Direction.Axis.X;
                case NORTH, SOUTH -> Direction.Axis.Z;
                case AUTO -> safeFace.getAxis();
            };
            if (axisProp.getValue(axis.getName()).isPresent()) {
                props.put("axis", axis.getName());
            }
        }

        Property<?> halfProp = def.getProperty("half");
        if (halfProp != null
            && halfProp.getValue("bottom").isPresent()
            && halfProp.getValue("top").isPresent()
            && (safeHalfMode != BuildTool.PlaceHalf.AUTO || !props.containsKey("half"))) {
            boolean upperFromClick = safeFace == Direction.DOWN
                || (safeFace != Direction.UP && localClickY > 0.5);
            String halfVal = switch (safeHalfMode) {
                case BOTTOM -> "bottom";
                case TOP -> "top";
                case AUTO -> upperFromClick ? "top" : "bottom";
            };
            props.put("half", halfVal);
        }

        Property<?> typeProp = def.getProperty("type");
        if (typeProp != null
            && typeProp.getValue("bottom").isPresent()
            && typeProp.getValue("top").isPresent()
            && (safeHalfMode != BuildTool.PlaceHalf.AUTO || !props.containsKey("type"))) {
            boolean upperFromClick = safeFace == Direction.DOWN
                || (safeFace != Direction.UP && localClickY > 0.5);
            String typeVal = switch (safeHalfMode) {
                case BOTTOM -> "bottom";
                case TOP -> "top";
                case AUTO -> upperFromClick ? "top" : "bottom";
            };
            props.put("type", typeVal);
        }

        Property<?> rotProp = def.getProperty("rotation");
        if (rotProp != null
            && rotProp.getValue("0").isPresent()
            && rotProp.getValue("12").isPresent()
            && (safeFacingMode != BuildTool.PlaceFacing.AUTO || !props.containsKey("rotation"))) {
            String rot = switch (horiz) {
                case SOUTH -> "0";
                case WEST -> "4";
                case NORTH -> "8";
                case EAST -> "12";
                default -> "0";
            };
            props.put("rotation", rot);
        }

        Property<?> attachProp = def.getProperty("face");
        if (attachProp != null
            && attachProp.getValue("floor").isPresent()
            && attachProp.getValue("wall").isPresent()
            && (safeFacingMode != BuildTool.PlaceFacing.AUTO || !props.containsKey("face"))) {
            String attach;
            if (safeFacingMode == BuildTool.PlaceFacing.UP
                || (safeFacingMode == BuildTool.PlaceFacing.AUTO && safeFace == Direction.UP)) {
                attach = "floor";
            } else if (safeFacingMode == BuildTool.PlaceFacing.DOWN
                || (safeFacingMode == BuildTool.PlaceFacing.AUTO && safeFace == Direction.DOWN)) {
                attach = "ceiling";
            } else {
                attach = "wall";
            }
            if (attachProp.getValue(attach).isPresent()) {
                props.put("face", attach);
            }
        }

        applyOpenProperty(def, props, safeOpenMode);

        return new BlockStateSpec(base.blockId(), props);
    }

    private static BlockStateSpec applyExplicitOverrides(
        @Nullable Level level,
        BlockPos3i resolvedPos,
        BlockStateSpec vanillaSpec,
        Block block,
        BuildTool.PlaceFacing facingMode,
        BuildTool.PlaceHalf halfMode,
        BuildTool.PlaceOpen openMode
    ) {
        StateDefinition<Block, BlockState> def = block.getStateDefinition();
        Map<String, String> props = new TreeMap<>(vanillaSpec.properties());
        boolean mutatedGeometry = false;

        if (facingMode != BuildTool.PlaceFacing.AUTO) {
            Property<?> facingProp = def.getProperty("facing");
            if (facingProp != null) {
                Direction desired = switch (facingMode) {
                    case NORTH -> Direction.NORTH;
                    case EAST -> Direction.EAST;
                    case SOUTH -> Direction.SOUTH;
                    case WEST -> Direction.WEST;
                    case UP -> Direction.UP;
                    case DOWN -> Direction.DOWN;
                    default -> Direction.NORTH;
                };
                if (facingProp.getValue(desired.getSerializedName()).isPresent()) {
                    props.put("facing", desired.getSerializedName());
                    mutatedGeometry = true;
                }
            }
            Property<?> axisProp = def.getProperty("axis");
            if (axisProp != null) {
                Direction.Axis axis = switch (facingMode) {
                    case UP, DOWN -> Direction.Axis.Y;
                    case EAST, WEST -> Direction.Axis.X;
                    default -> Direction.Axis.Z;
                };
                if (axisProp.getValue(axis.getName()).isPresent()) {
                    props.put("axis", axis.getName());
                    mutatedGeometry = true;
                }
            }
            Property<?> rotProp = def.getProperty("rotation");
            if (rotProp != null
                && rotProp.getValue("0").isPresent()
                && rotProp.getValue("12").isPresent()) {
                String rot = switch (facingMode) {
                    case SOUTH -> "0";
                    case WEST -> "4";
                    case NORTH -> "8";
                    case EAST -> "12";
                    default -> null;
                };
                if (rot != null) {
                    props.put("rotation", rot);
                    mutatedGeometry = true;
                }
            }
            Property<?> attachProp = def.getProperty("face");
            if (attachProp != null
                && attachProp.getValue("floor").isPresent()
                && attachProp.getValue("wall").isPresent()) {
                String attach = switch (facingMode) {
                    case UP -> "floor";
                    case DOWN -> "ceiling";
                    default -> "wall";
                };
                if (attachProp.getValue(attach).isPresent()) {
                    props.put("face", attach);
                    mutatedGeometry = true;
                }
            }
        }

        if (halfMode != BuildTool.PlaceHalf.AUTO) {
            String halfVal = halfMode == BuildTool.PlaceHalf.TOP ? "top" : "bottom";
            Property<?> halfProp = def.getProperty("half");
            if (halfProp != null
                && halfProp.getValue("bottom").isPresent()
                && halfProp.getValue("top").isPresent()) {
                props.put("half", halfVal);
                mutatedGeometry = true;
            }
            Property<?> typeProp = def.getProperty("type");
            if (typeProp != null
                && typeProp.getValue("bottom").isPresent()
                && typeProp.getValue("top").isPresent()) {
                props.put("type", halfVal);
                mutatedGeometry = true;
            }
        }

        applyOpenProperty(def, props, openMode);

        BlockStateSpec updated = new BlockStateSpec(vanillaSpec.blockId(), props);
        if (mutatedGeometry && level != null && block instanceof StairBlock) {
            Optional<BlockState> rebuilt = toMcState(updated);
            if (rebuilt.isPresent()) {
                BlockPos mcPos = new BlockPos(resolvedPos.x(), resolvedPos.y(), resolvedPos.z());
                try {
                    BlockState shaped = Block.updateFromNeighbourShapes(rebuilt.get(), level, mcPos);
                    return toSpec(shaped);
                } catch (RuntimeException ignored) {
                    return updated;
                }
            }
        }
        return updated;
    }

    private static void applyOpenProperty(
        StateDefinition<Block, BlockState> def,
        Map<String, String> props,
        BuildTool.PlaceOpen openMode
    ) {
        Property<?> openProp = def.getProperty("open");
        if (openProp != null
            && openProp.getValue("true").isPresent()
            && openProp.getValue("false").isPresent()) {
            props.put("open", openMode == BuildTool.PlaceOpen.OPEN ? "true" : "false");
        }
    }

    private static Vec3 defaultFaceClickLocation(BlockPos3i hitPos, Direction face) {
        return new Vec3(
            hitPos.x() + 0.5 + face.getStepX() * 0.5,
            hitPos.y() + 0.5 + face.getStepY() * 0.5,
            hitPos.z() + 0.5 + face.getStepZ() * 0.5
        );
    }

    private static Block resolveWallSiblingIfApplicable(Block standingBlock, Item blockItem, Direction clickedFace) {
        if (!(blockItem instanceof StandingAndWallBlockItem) || !clickedFace.getAxis().isHorizontal()) {
            return standingBlock;
        }
        if (!wallBlockCachePopulated) {
            synchronized (WALL_BLOCK_CACHE) {
                if (!wallBlockCachePopulated) {
                    for (Map.Entry<Block, Item> entry : Item.BY_BLOCK.entrySet()) {
                        if (entry.getValue() instanceof StandingAndWallBlockItem wallItem
                            && entry.getKey() != wallItem.getBlock()) {
                            WALL_BLOCK_CACHE.putIfAbsent(wallItem, entry.getKey());
                        }
                    }
                    wallBlockCachePopulated = true;
                }
            }
        }
        Block wall = WALL_BLOCK_CACHE.get(blockItem);
        return wall != null ? wall : standingBlock;
    }

    private static final class CameraBlockPlaceContext extends BlockPlaceContext {
        private final float cameraYawDeg;
        private final float cameraPitchDeg;
        private final boolean secondaryUse;

        private CameraBlockPlaceContext(
            Level level,
            ItemStack stack,
            BlockHitResult hitResult,
            float cameraYawDeg,
            float cameraPitchDeg,
            boolean secondaryUse,
            boolean forceNoReplace
        ) {
            super(level, null, InteractionHand.MAIN_HAND, stack, hitResult);
            this.cameraYawDeg = cameraYawDeg;
            this.cameraPitchDeg = cameraPitchDeg;
            this.secondaryUse = secondaryUse;
            if (forceNoReplace) {
                this.replaceClicked = false;
            }
        }

        @Override
        public Direction getHorizontalDirection() {
            return Direction.fromYRot(cameraYawDeg);
        }

        @Override
        public float getRotation() {
            return cameraYawDeg;
        }

        @Override
        public Direction getNearestLookingDirection() {
            return orderedDirectionsForYawPitch(cameraYawDeg, cameraPitchDeg)[0];
        }

        @Override
        public Direction getNearestLookingVerticalDirection() {
            return cameraPitchDeg < 0.0f ? Direction.UP : Direction.DOWN;
        }

        @Override
        public Direction[] getNearestLookingDirections() {
            Direction[] ordered = orderedDirectionsForYawPitch(cameraYawDeg, cameraPitchDeg);
            if (replacingClickedOnBlock()) {
                return ordered;
            }
            Direction oppositeFace = getClickedFace().getOpposite();
            int idx = 0;
            while (idx < ordered.length && ordered[idx] != oppositeFace) {
                idx++;
            }
            if (idx > 0 && idx < ordered.length) {
                System.arraycopy(ordered, 0, ordered, 1, idx);
                ordered[0] = oppositeFace;
            }
            return ordered;
        }

        @Override
        public boolean isSecondaryUseActive() {
            return secondaryUse;
        }
    }

    /**
     * Protects unbreakable world-anchor and server-command blocks from accidental overwrites while
     * allowing all vanilla and modded building blocks (including gravity blocks, fluids, and block
     * entities such as chests, barrels, signs, campfires, and modded furniture/machines).
     */
    public static boolean isProtectedTarget(BlockState existing) {
        Block b = existing.getBlock();
        return b == Blocks.BEDROCK
            || b == Blocks.COMMAND_BLOCK
            || b == Blocks.CHAIN_COMMAND_BLOCK
            || b == Blocks.REPEATING_COMMAND_BLOCK
            || b == Blocks.STRUCTURE_BLOCK
            || b == Blocks.JIGSAW
            || b == Blocks.END_PORTAL_FRAME
            || b == Blocks.END_PORTAL
            || b == Blocks.END_GATEWAY;
    }

    public static boolean isSupportedPhase1Placement(BlockState candidate) {
        return !isProtectedTarget(candidate);
    }

    private static <T extends Comparable<T>> String propertyValueName(BlockState state, Property<T> prop) {
        return prop.getName(state.getValue(prop));
    }

    private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, Property<T> prop, String rawValue) {
        Optional<T> parsed = prop.getValue(rawValue);
        return parsed.map(v -> state.setValue(prop, v)).orElse(state);
    }
}
