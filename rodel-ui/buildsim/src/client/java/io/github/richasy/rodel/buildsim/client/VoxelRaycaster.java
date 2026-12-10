package io.github.richasy.rodel.buildsim.client;

import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.Ray3d;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath.Vec3d;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Exact Minecraft {@link net.minecraft.world.phys.shapes.VoxelShape} outline raycaster shared by
 * Perspective and Centered Orthographic modeling cameras (both Free Cursor and Crosshair Precision
 * Aim modes). Rays pass cleanly through the open halves of slabs, stair notches, open trapdoors,
 * and fence/pane gaps—matching vanilla Minecraft crosshair precision—and return exact sub-voxel
 * 3D click coordinates for vanilla upper/lower half placement and double-slab merging.
 */
public final class VoxelRaycaster {
    private static final double MAX_RAY_DISTANCE = 288.0;

    public record Hit(
        BlockPos3i hitPos,
        BlockPos3i adjacentPos,
        Direction face,
        Vec3 clickLocation,
        BlockState hitState,
        boolean inside,
        boolean groundPlaneFallback
    ) {}

    private VoxelRaycaster() {}

    public static Optional<Hit> pick(
        Level level,
        Ray3d ray,
        @Nullable SiteBox siteBox,
        int groundDatumY
    ) {
        if (level == null || ray == null) {
            return Optional.empty();
        }
        Vec3d dir = ray.direction().normalized();
        if (dir.length() < 1e-6) {
            return Optional.empty();
        }
        Vec3d origin = ray.origin();
        Vec3 start = new Vec3(origin.x(), origin.y(), origin.z());
        Vec3 end = new Vec3(
            origin.x() + dir.x() * MAX_RAY_DISTANCE,
            origin.y() + dir.y() * MAX_RAY_DISTANCE,
            origin.z() + dir.z() * MAX_RAY_DISTANCE
        );
        BlockHitResult mcHit = level.clip(new ClipContext(
            start,
            end,
            ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE,
            CollisionContext.empty()
        ));
        if (mcHit.getType() == HitResult.Type.BLOCK) {
            BlockPos bp = mcHit.getBlockPos();
            if (bp.getY() >= level.getMinY()
                && bp.getY() <= level.getMaxY()
                && level.hasChunk(bp.getX() >> 4, bp.getZ() >> 4)) {
                BlockState state = level.getBlockState(bp);
                if (!state.isAir() && state.getFluidState().isEmpty()) {
                    Direction face = mcHit.getDirection();
                    BlockPos3i hit = new BlockPos3i(bp.getX(), bp.getY(), bp.getZ());
                    BlockPos3i adj = hit.offset(face.getStepX(), face.getStepY(), face.getStepZ());
                    return Optional.of(new Hit(hit, adj, face, mcHit.getLocation(), state, mcHit.isInside(), false));
                }
            }
        }

        // Fallback: intersect datum plane inside Site Box so builders can click empty build floor.
        if (siteBox != null) {
            Optional<Vec3d> planeHit = ViewportProjectionMath.intersectPlaneY(ray, groundDatumY);
            if (planeHit.isPresent()) {
                Vec3d p = planeHit.get();
                BlockPos3i cell = new BlockPos3i((int) Math.floor(p.x()), groundDatumY, (int) Math.floor(p.z()));
                if (siteBox.contains(cell)) {
                    return Optional.of(new Hit(
                        cell.offset(0, -1, 0),
                        cell,
                        Direction.UP,
                        new Vec3(p.x(), groundDatumY, p.z()),
                        Blocks.AIR.defaultBlockState(),
                        false,
                        true
                    ));
                }
            }
        }
        return Optional.empty();
    }
}
