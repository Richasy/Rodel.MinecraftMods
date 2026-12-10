package io.github.richasy.rodel.buildsim.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.grammar.GrammarPreview;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.SymmetryMode;
import io.github.richasy.rodel.buildsim.mc.BlockStateCodec;
import io.github.richasy.rodel.buildsim.mc.BuildSimNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RenderPearl 3D world-overlay extractor and submitter for BuildSim: renders the active Site Box
 * frame, ground bay grid, 3D origin axis Gizmo, cyan Selection Box + Pos1/Pos2 corners, hovered
 * voxel target outline, symmetry mirror plane guides, and OIT translucent resource-pack ghost
 * previews for all building tools.
 */
public final class BuildSimWorldRenderer {
    private static final Identifier WHITE_TEXTURE = BuildSimNetworking.id("textures/guide/white.png");
    private static final RenderStateDataKey<ExtractedOverlay> FRAME_KEY = RenderStateDataKey.create(() -> "Rodel BuildSim 3D overlay");

    public record OverlayConfig(
        boolean enabled,
        @Nullable SiteBox siteBox,
        @Nullable GrammarPreview preview,
        BlockPos3i origin,
        @Nullable SiteBox selectionBox,
        @Nullable BlockPos3i pos1,
        @Nullable BlockPos3i pos2,
        @Nullable BlockPos3i hoveredPos,
        @Nullable BlockPos3i hoveredAdjacentPos,
        @Nullable BlockPos3i shapeAnchor,
        SymmetryMode symmetryMode,
        int symAxisDoubledX,
        int symAxisDoubledZ
    ) {
        public static OverlayConfig disabled() {
            return new OverlayConfig(false, null, null, BlockPos3i.ZERO, null, null, null, null, null, null, SymmetryMode.OFF, 0, 0);
        }
    }

    private record GhostQuad(BakedQuad geometry, Identifier atlas, int argb) {}

    private record GhostCell(
        BlockPos pos,
        VoxelShape shape,
        List<GhostQuad> quads,
        boolean conflict,
        boolean carve,
        boolean shapeFallback
    ) {}

    private record GridLine(
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        int argb,
        float width
    ) {}

    private record ExtractedOverlay(
        SiteBox siteBox,
        BlockPos3i origin,
        int groundY,
        @Nullable SiteBox selectionBox,
        @Nullable BlockPos3i pos1,
        @Nullable BlockPos3i pos2,
        @Nullable BlockPos3i hoveredPos,
        @Nullable VoxelShape hoveredShape,
        @Nullable BlockPos3i hoveredAdjacentPos,
        @Nullable BlockPos3i shapeAnchor,
        SymmetryMode symmetryMode,
        int symAxisDoubledX,
        int symAxisDoubledZ,
        List<GridLine> gridLines,
        List<GhostCell> ghosts
    ) {}

    private static volatile OverlayConfig config = OverlayConfig.disabled();
    private static volatile int lastConflictCount;
    private static volatile int lastRenderedGhostCells;

    private BuildSimWorldRenderer() {}

    public static void install() {
        BuildSimGhostRenderType.install();
        LevelExtractionEvents.END_EXTRACTION.register(BuildSimWorldRenderer::extract);
        LevelRenderEvents.COLLECT_SUBMITS.register(BuildSimWorldRenderer::submit);
    }

    public static void updateOverlay(OverlayConfig next) {
        config = next != null ? next : OverlayConfig.disabled();
        if (!config.enabled()) {
            lastConflictCount = 0;
            lastRenderedGhostCells = 0;
        }
    }

    public static void updateOverlay(boolean enabled, @Nullable SiteBox siteBox, @Nullable GrammarPreview preview, BlockPos3i origin) {
        updateOverlay(new OverlayConfig(
            enabled,
            siteBox,
            preview,
            origin != null ? origin : BlockPos3i.ZERO,
            null,
            null,
            null,
            null,
            null,
            null,
            SymmetryMode.OFF,
            0,
            0
        ));
    }

    public static int lastConflictCount() {
        return lastConflictCount;
    }

    public static int lastRenderedGhostCells() {
        return lastRenderedGhostCells;
    }

    private static void extract(LevelExtractionContext context) {
        OverlayConfig cfg = config;
        SiteBox siteBox = cfg.siteBox();
        if (!cfg.enabled() || siteBox == null) {
            context.levelState().setData(FRAME_KEY, null);
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        GrammarPreview preview = cfg.preview();
        List<GhostCell> ghosts = new ArrayList<>();
        int conflicts = 0;
        int quadBudget = 0;

        if (preview != null && !preview.proposals().isEmpty()) {
            Map<BlockPos, BlockState> proposalMap = new HashMap<>(preview.proposals().size());
            for (CellProposal proposal : preview.proposals()) {
                BlockStateCodec.toMcState(proposal.state()).ifPresent(st ->
                    proposalMap.put(new BlockPos(proposal.pos().x(), proposal.pos().y(), proposal.pos().z()), st)
                );
            }

            var modelSet = mc.getModelManager().getBlockStateModelSet();
            for (CellProposal proposal : preview.proposals()) {
                BlockPos pos = new BlockPos(proposal.pos().x(), proposal.pos().y(), proposal.pos().z());
                BlockState desired = proposalMap.get(pos);
                if (desired == null) {
                    continue;
                }
                BlockState actual = context.level().getBlockState(pos);
                if (actual.equals(desired)) {
                    continue;
                }
                boolean isCarve = desired.isAir();
                if (isCarve && actual.isAir()) {
                    continue;
                }
                boolean outOfSite = !siteBox.contains(proposal.pos());
                boolean isIntentionalOverwrite = isCarve
                    || "replace".equals(proposal.structuralTag())
                    || "brush_paint".equals(proposal.structuralTag())
                    || "brush_carve".equals(proposal.structuralTag())
                    || "brush_flatten".equals(proposal.structuralTag())
                    || "flatten_fill".equals(proposal.structuralTag())
                    || "flatten_clear".equals(proposal.structuralTag())
                    || "break".equals(proposal.structuralTag());
                boolean occupiedObstacle = !isIntentionalOverwrite
                    && !actual.isAir()
                    && !actual.canBeReplaced()
                    && !isFoundationGroundExcavation(proposal, actual);
                boolean conflict = outOfSite || BlockStateCodec.isProtectedTarget(actual) || occupiedObstacle;
                if (conflict) {
                    conflicts++;
                }

                if (isCarve) {
                    ghosts.add(new GhostCell(pos, Shapes.block(), List.of(), conflict, true, true));
                    continue;
                }

                VoxelShape shape = desired.getShape(context.level(), pos);
                if (shape.isEmpty() || conflict) {
                    shape = Shapes.block();
                }

                List<GhostQuad> cellQuads = new ArrayList<>();
                boolean modeled = false;
                if (quadBudget < 24000) {
                    var model = modelSet.get(desired);
                    if (model != modelSet.missingModel()) {
                        List<BlockStateModelPart> parts = new ArrayList<>();
                        model.collectParts(RandomSource.create(desired.getSeed(pos)), parts);
                        for (BlockStateModelPart part : parts) {
                            List<BakedQuad> faces = new ArrayList<>(part.getQuads(null));
                            modeled |= !faces.isEmpty();
                            for (Direction dir : Direction.values()) {
                                modeled |= !part.getQuads(dir).isEmpty();
                                BlockPos adj = pos.relative(dir);
                                BlockState neighbor = proposalMap.getOrDefault(adj, context.level().getBlockState(adj));
                                if (Block.shouldRenderFace(desired, neighbor, dir)) {
                                    faces.addAll(part.getQuads(dir));
                                }
                            }
                            for (BakedQuad quad : faces) {
                                if (quadBudget >= 24000) {
                                    break;
                                }
                                int baseTint = quad.materialInfo().isTinted()
                                    ? tintColor(mc.getBlockColors().getTintSource(desired, quad.materialInfo().tintIndex()), desired, context.level(), pos)
                                    : 0xFFFFFF;
                                int tintedRgb = conflict
                                    ? blendTint(baseTint, 0xFF4D4D, 0.65f)
                                    : blendTint(baseTint, 0xCFE8FF, 0.28f);
                                int argb = (conflict ? 0xC8000000 : 0xA8000000) | (tintedRgb & 0xFFFFFF);
                                cellQuads.add(new GhostQuad(quad, quad.materialInfo().sprite().atlasLocation(), argb));
                                quadBudget++;
                            }
                        }
                    }
                }
                ghosts.add(new GhostCell(pos, shape, List.copyOf(cellQuads), conflict, false, conflict || !modeled));
            }
        }

        lastConflictCount = conflicts;
        lastRenderedGhostCells = ghosts.size();
        int groundY = Math.min(siteBox.max().y(), siteBox.min().y() + 1);
        List<GridLine> gridLines = extractSurfaceGrid(context.level(), siteBox, groundY, cfg.hoveredAdjacentPos());
        VoxelShape hoveredShape = null;
        if (cfg.hoveredPos() != null) {
            BlockPos mcHover = new BlockPos(cfg.hoveredPos().x(), cfg.hoveredPos().y(), cfg.hoveredPos().z());
            BlockState hoverState = context.level().getBlockState(mcHover);
            if (!hoverState.isAir()) {
                VoxelShape rawShape = hoverState.getShape(context.level(), mcHover);
                hoveredShape = rawShape.isEmpty() ? Shapes.block() : rawShape;
            } else {
                hoveredShape = Shapes.block();
            }
        }
        context.levelState().setData(
            FRAME_KEY,
            new ExtractedOverlay(
                siteBox,
                cfg.origin(),
                groundY,
                cfg.selectionBox(),
                cfg.pos1(),
                cfg.pos2(),
                cfg.hoveredPos(),
                hoveredShape,
                cfg.hoveredAdjacentPos(),
                cfg.shapeAnchor(),
                cfg.symmetryMode(),
                cfg.symAxisDoubledX(),
                cfg.symAxisDoubledZ(),
                gridLines,
                List.copyOf(ghosts)
            )
        );
    }

    /**
     * Builds strictly non-overlapping, surface-conforming 1x1 block grid lines:
     * 1) Ground datum grid renders only across open cells at {@code groundY} (never buried under
     *    solid platforms or walls).
     * 2) Elevated working-surface grid renders only on real solid block tops at {@code adjPlane.y()}
     *    with soft radial fade and zero midair overhang above lower layers.
     */
    private static List<GridLine> extractSurfaceGrid(
        BlockAndTintGetter level,
        SiteBox box,
        int groundY,
        @Nullable BlockPos3i adjPlane
    ) {
        List<GridLine> out = new ArrayList<>();
        int spanX = Math.max(1, Math.min(128, box.sizeX()));
        int spanZ = Math.max(1, Math.min(128, box.sizeZ()));
        int minX = box.min().x();
        int minZ = box.min().z();
        BlockPos.MutableBlockPos mcPos = new BlockPos.MutableBlockPos();

        boolean[][] openGround = new boolean[spanX][spanZ];
        for (int dx = 0; dx < spanX; dx++) {
            int wx = minX + dx;
            for (int dz = 0; dz < spanZ; dz++) {
                int wz = minZ + dz;
                BlockState at = level.getBlockState(mcPos.set(wx, groundY, wz));
                openGround[dx][dz] = at.isAir() || at.canBeReplaced();
            }
        }

        float gy = groundY + 0.012f;
        int minorGridColor = 0x26D6E8F5;
        int majorGridColor = 0x52B8D4E6;
        for (int ix = 0; ix <= spanX; ix++) {
            float gx = minX + ix;
            boolean major = (ix % 4 == 0) || ix == spanX;
            int color = major ? majorGridColor : minorGridColor;
            float width = major ? 1.3f : 1.0f;
            int runStart = -1;
            for (int dz = 0; dz <= spanZ; dz++) {
                boolean needed = dz < spanZ && ((ix > 0 && openGround[ix - 1][dz]) || (ix < spanX && openGround[ix][dz]));
                if (needed && runStart < 0) {
                    runStart = dz;
                } else if (!needed && runStart >= 0) {
                    out.add(new GridLine(gx, gy, minZ + runStart, gx, gy, minZ + dz, color, width));
                    runStart = -1;
                }
            }
        }
        for (int iz = 0; iz <= spanZ; iz++) {
            float gz = minZ + iz;
            boolean major = (iz % 4 == 0) || iz == spanZ;
            int color = major ? majorGridColor : minorGridColor;
            float width = major ? 1.3f : 1.0f;
            int runStart = -1;
            for (int dx = 0; dx <= spanX; dx++) {
                boolean needed = dx < spanX && ((iz > 0 && openGround[dx][iz - 1]) || (iz < spanZ && openGround[dx][iz]));
                if (needed && runStart < 0) {
                    runStart = dx;
                } else if (!needed && runStart >= 0) {
                    out.add(new GridLine(minX + runStart, gy, gz, minX + dx, gy, gz, color, width));
                    runStart = -1;
                }
            }
        }

        if (adjPlane != null && adjPlane.y() != groundY && box.contains(adjPlane)) {
            int py = adjPlane.y();
            float fy = py + 0.014f;
            int radius = 5;
            int px0 = Math.max(box.min().x(), adjPlane.x() - radius);
            int px1 = Math.min(box.max().x(), adjPlane.x() + radius);
            int pz0 = Math.max(box.min().z(), adjPlane.z() - radius);
            int pz1 = Math.min(box.max().z(), adjPlane.z() + radius);
            int w = px1 - px0 + 1;
            int d = pz1 - pz0 + 1;
            boolean[][] surf = new boolean[w][d];
            for (int ix = 0; ix < w; ix++) {
                int wx = px0 + ix;
                for (int iz = 0; iz < d; iz++) {
                    int wz = pz0 + iz;
                    BlockState below = level.getBlockState(mcPos.set(wx, py - 1, wz));
                    BlockState at = level.getBlockState(mcPos.set(wx, py, wz));
                    surf[ix][iz] = !below.isAir()
                        && below.getFluidState().isEmpty()
                        && (at.isAir() || at.canBeReplaced());
                }
            }
            float cx = adjPlane.x() + 0.5f;
            float cz = adjPlane.z() + 0.5f;
            float maxDist = radius + 0.75f;
            for (int ix = 0; ix <= w; ix++) {
                float wx = px0 + ix;
                for (int iz = 0; iz < d; iz++) {
                    if ((ix > 0 && surf[ix - 1][iz]) || (ix < w && surf[ix][iz])) {
                        float wz = pz0 + iz;
                        float dist = (float) Math.hypot(wx - cx, (wz + 0.5f) - cz);
                        float fade = Math.max(0f, 1f - dist / maxDist);
                        int alpha = Math.round(fade * fade * 0x56);
                        if (alpha >= 6) {
                            out.add(new GridLine(wx, fy, wz, wx, fy, wz + 1f, (alpha << 24) | 0xE2F1FF, 1.05f));
                        }
                    }
                }
            }
            for (int iz = 0; iz <= d; iz++) {
                float wz = pz0 + iz;
                for (int ix = 0; ix < w; ix++) {
                    if ((iz > 0 && surf[ix][iz - 1]) || (iz < d && surf[ix][iz])) {
                        float wx = px0 + ix;
                        float dist = (float) Math.hypot((wx + 0.5f) - cx, wz - cz);
                        float fade = Math.max(0f, 1f - dist / maxDist);
                        int alpha = Math.round(fade * fade * 0x56);
                        if (alpha >= 6) {
                            out.add(new GridLine(wx, fy, wz, wx + 1f, fy, wz, (alpha << 24) | 0xE2F1FF, 1.05f));
                        }
                    }
                }
            }
        }
        return out;
    }

    private static void submit(LevelSubmitContext context) {
        ExtractedOverlay overlay = context.levelState().getData(FRAME_KEY);
        if (overlay == null) {
            return;
        }
        Vec3 cam = context.levelState().cameraRenderState.pos;
        PoseStack poses = context.poseStack();

        // 1a. True OIT alpha-blended surface-conforming grid, site frame, symmetry walls, and hover outlines.
        poses.pushPose();
        poses.translate(-cam.x, -cam.y, -cam.z);
        context.submitNodeCollector().submitCustomGeometry(poses, RenderTypes.linesTranslucentNoDepthWrite(), (pose, vc) -> {
            SiteBox box = overlay.siteBox();
            float x0 = box.min().x();
            float y0 = box.min().y();
            float z0 = box.min().z();
            float x1 = box.max().x() + 1f;
            float y1 = box.max().y() + 1f;
            float z1 = box.max().z() + 1f;

            // Subtle Warm Ivory architectural bounding frame.
            drawBoxWireframe(pose, vc, x0, y0, z0, x1, y1, z1, 0xB8EDE4D3, 1.8f);

            // Strictly non-overlapping, surface-conforming 1x1 block grid lines.
            for (GridLine line : overlay.gridLines()) {
                drawLine(pose, vc, line.x0(), line.y0(), line.z0(), line.x1(), line.y1(), line.z1(), line.argb(), line.width());
            }

            // 3D Symmetry Mirror Plane Guides (magenta-violet).
            float gy = overlay.groundY() + 0.025f;
            SymmetryMode sym = overlay.symmetryMode();
            if (sym.mirrorsX()) {
                float sx = (overlay.symAxisDoubledX() + 1f) * 0.5f;
                drawLine(pose, vc, sx, gy, z0, sx, gy, z1, 0xD8E879F9, 2.4f);
                drawLine(pose, vc, sx, y0, z0, sx, y1, z0, 0x7AE879F9, 1.4f);
                drawLine(pose, vc, sx, y0, z1, sx, y1, z1, 0x7AE879F9, 1.4f);
                drawLine(pose, vc, sx, y1, z0, sx, y1, z1, 0x7AE879F9, 1.4f);
            }
            if (sym.mirrorsZ()) {
                float sz = (overlay.symAxisDoubledZ() + 1f) * 0.5f;
                drawLine(pose, vc, x0, gy, sz, x1, gy, sz, 0xD8C084FC, 2.4f);
                drawLine(pose, vc, x0, y0, sz, x0, y1, sz, 0x7AC084FC, 1.4f);
                drawLine(pose, vc, x1, y0, sz, x1, y1, sz, 0x7AC084FC, 1.4f);
                drawLine(pose, vc, x0, y1, sz, x1, y1, sz, 0x7AC084FC, 1.4f);
            }

            // Exact VoxelShape outline on hovered block (matching vanilla MC so half-slabs, stairs,
            // and trapdoors never obscure open gaps behind them).
            BlockPos3i hovered = overlay.hoveredPos();
            if (hovered != null) {
                VoxelShape shape = overlay.hoveredShape();
                if (shape != null && !shape.isEmpty()) {
                    drawVoxelShapeWireframe(pose, vc, hovered.x(), hovered.y(), hovered.z(), shape, 0xCCFFF4D6, 1.8f);
                } else {
                    drawBoxWireframe(pose, vc, hovered.x() - 0.004f, hovered.y() - 0.004f, hovered.z() - 0.004f, hovered.x() + 1.004f, hovered.y() + 1.004f, hovered.z() + 1.004f, 0xCCFFF4D6, 1.8f);
                }
            }
            // Only draw secondary adjacent wireframe when no resource-pack ghost preview is active
            // so tight recessed placements (such as half-slabs inside small cavities) stay crisp.
            BlockPos3i adj = overlay.hoveredAdjacentPos();
            if (adj != null && !adj.equals(hovered) && overlay.ghosts().isEmpty()) {
                drawBoxWireframe(pose, vc, adj.x() + 0.02f, adj.y() + 0.02f, adj.z() + 0.02f, adj.x() + 0.98f, adj.y() + 0.98f, adj.z() + 0.98f, 0x9438BDF8, 1.5f);
            }
        });

        // 1b. Crisp opaque CAD overlays: 3D origin axis triad, Selection Box, Pos1/Pos2, and shape anchor.
        context.submitNodeCollector().submitCustomGeometry(poses, RenderTypes.lines(), (pose, vc) -> {
            // 3D Origin Axis Triad Gizmo (+X crimson, +Y emerald, +Z sapphire).
            float ox = overlay.origin().x() + 0.04f;
            float oy = overlay.origin().y() + 0.04f;
            float oz = overlay.origin().z() + 0.04f;
            float axisLen = 4.5f;
            drawLine(pose, vc, ox, oy, oz, ox + axisLen, oy, oz, 0xFFE5534B, 3.0f);
            drawLine(pose, vc, ox, oy, oz, ox, oy + axisLen, oz, 0xFF4CC38A, 3.0f);
            drawLine(pose, vc, ox, oy, oz, ox, oy, oz + axisLen, 0xFF4DA3FF, 3.0f);

            // Cyan-Blue 3D Selection Volume + Pos1/Pos2 corners.
            SiteBox sel = overlay.selectionBox();
            if (sel != null) {
                drawBoxWireframe(
                    pose,
                    vc,
                    sel.min().x() - 0.015f, sel.min().y() - 0.015f, sel.min().z() - 0.015f,
                    sel.max().x() + 1.015f, sel.max().y() + 1.015f, sel.max().z() + 1.015f,
                    0xF538BDF8,
                    3.0f
                );
            }
            BlockPos3i p1 = overlay.pos1();
            if (p1 != null) {
                drawBoxWireframe(pose, vc, p1.x() - 0.025f, p1.y() - 0.025f, p1.z() - 0.025f, p1.x() + 1.025f, p1.y() + 1.025f, p1.z() + 1.025f, 0xFF34D399, 3.2f);
            }
            BlockPos3i p2 = overlay.pos2();
            if (p2 != null) {
                drawBoxWireframe(pose, vc, p2.x() - 0.025f, p2.y() - 0.025f, p2.z() - 0.025f, p2.x() + 1.025f, p2.y() + 1.025f, p2.z() + 1.025f, 0xFFFBBF24, 3.2f);
            }

            // Active shape anchor highlight (Line/Wall/Box start point).
            BlockPos3i anchor = overlay.shapeAnchor();
            if (anchor != null) {
                drawBoxWireframe(pose, vc, anchor.x() - 0.02f, anchor.y() - 0.02f, anchor.z() - 0.02f, anchor.x() + 1.02f, anchor.y() + 1.02f, anchor.z() + 1.02f, 0xFFF59E0B, 3.0f);
            }
        });
        poses.popPose();

        // 2. OIT translucent resource-pack ghost preview blocks.
        for (GhostCell ghost : overlay.ghosts()) {
            BlockPos pos = ghost.pos();
            poses.pushPose();
            poses.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            if (!ghost.quads().isEmpty()) {
                Map<Identifier, List<GhostQuad>> byAtlas = new LinkedHashMap<>();
                for (GhostQuad q : ghost.quads()) {
                    byAtlas.computeIfAbsent(q.atlas(), ignored -> new ArrayList<>()).add(q);
                }
                byAtlas.forEach((atlas, quads) -> context.submitNodeCollector().submitCustomGeometry(
                    poses,
                    BuildSimGhostRenderType.textured(atlas),
                    (pose, vc) -> {
                        QuadInstance instance = new QuadInstance();
                        instance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
                        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
                        for (GhostQuad q : quads) {
                            instance.setColor(q.argb());
                            vc.putBakedQuad(pose, q.geometry(), instance);
                        }
                    }
                ));
            }
            if (ghost.shapeFallback()) {
                int fill = ghost.conflict()
                    ? 0x99E5534B
                    : (ghost.carve() ? 0x68F87171 : 0x70CFE8FF);
                context.submitNodeCollector().submitCustomGeometry(
                    poses,
                    BuildSimGhostRenderType.textured(WHITE_TEXTURE),
                    (pose, vc) -> {
                        for (AABB box : ghost.shape().toAabbs()) {
                            filledBox(pose, vc, (ghost.conflict() || ghost.carve()) ? box.inflate(0.02) : box, fill);
                        }
                    }
                );
            }
            poses.popPose();
        }
    }

    private static int tintColor(@Nullable BlockTintSource source, BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return source == null ? 0xFFFFFF : source.colorInWorld(state, level, pos);
    }

    private static boolean isFoundationGroundExcavation(CellProposal proposal, BlockState actual) {
        if (!"foundation".equals(proposal.structuralTag())) {
            return false;
        }
        return actual.is(BlockTags.DIRT)
            || actual.is(BlockTags.SAND)
            || actual.is(BlockTags.BASE_STONE_OVERWORLD)
            || actual.is(Blocks.GRASS_BLOCK)
            || actual.is(Blocks.PODZOL)
            || actual.is(Blocks.MYCELIUM)
            || actual.is(Blocks.MUD)
            || actual.is(Blocks.DIRT_PATH)
            || actual.is(Blocks.MOSS_BLOCK)
            || actual.is(Blocks.SANDSTONE)
            || actual.is(Blocks.RED_SANDSTONE)
            || actual.is(Blocks.GRAVEL)
            || actual.is(Blocks.CLAY);
    }

    private static int blendTint(int baseRgb, int targetRgb, float t) {
        int r1 = (baseRgb >> 16) & 0xFF;
        int g1 = (baseRgb >> 8) & 0xFF;
        int b1 = baseRgb & 0xFF;
        int r2 = (targetRgb >> 16) & 0xFF;
        int g2 = (targetRgb >> 8) & 0xFF;
        int b2 = targetRgb & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * t);
        int g = Math.round(g1 + (g2 - g1) * t);
        int b = Math.round(b1 + (b2 - b1) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static void drawVoxelShapeWireframe(
        PoseStack.Pose pose,
        VertexConsumer vc,
        int bx,
        int by,
        int bz,
        VoxelShape shape,
        int argb,
        float width
    ) {
        final float eps = 0.003f;
        shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
            float ox0 = (float) (bx + x0 + (x0 <= 0.001 ? -eps : (x0 >= 0.999 ? eps : 0.0)));
            float oy0 = (float) (by + y0 + (y0 <= 0.001 ? -eps : (y0 >= 0.999 ? eps : 0.0)));
            float oz0 = (float) (bz + z0 + (z0 <= 0.001 ? -eps : (z0 >= 0.999 ? eps : 0.0)));
            float ox1 = (float) (bx + x1 + (x1 <= 0.001 ? -eps : (x1 >= 0.999 ? eps : 0.0)));
            float oy1 = (float) (by + y1 + (y1 <= 0.001 ? -eps : (y1 >= 0.999 ? eps : 0.0)));
            float oz1 = (float) (bz + z1 + (z1 <= 0.001 ? -eps : (z1 >= 0.999 ? eps : 0.0)));
            drawLine(pose, vc, ox0, oy0, oz0, ox1, oy1, oz1, argb, width);
        });
    }

    private static void drawBoxWireframe(
        PoseStack.Pose pose,
        VertexConsumer vc,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        int argb,
        float width
    ) {
        drawLine(pose, vc, x0, y0, z0, x1, y0, z0, argb, width);
        drawLine(pose, vc, x1, y0, z0, x1, y0, z1, argb, width);
        drawLine(pose, vc, x1, y0, z1, x0, y0, z1, argb, width);
        drawLine(pose, vc, x0, y0, z1, x0, y0, z0, argb, width);

        drawLine(pose, vc, x0, y1, z0, x1, y1, z0, argb, width);
        drawLine(pose, vc, x1, y1, z0, x1, y1, z1, argb, width);
        drawLine(pose, vc, x1, y1, z1, x0, y1, z1, argb, width);
        drawLine(pose, vc, x0, y1, z1, x0, y1, z0, argb, width);

        drawLine(pose, vc, x0, y0, z0, x0, y1, z0, argb, width);
        drawLine(pose, vc, x1, y0, z0, x1, y1, z0, argb, width);
        drawLine(pose, vc, x1, y0, z1, x1, y1, z1, argb, width);
        drawLine(pose, vc, x0, y0, z1, x0, y1, z1, argb, width);
    }

    private static void drawLine(
        PoseStack.Pose pose,
        VertexConsumer vc,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        int argb,
        float width
    ) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5f ? dx / len : 0f;
        float ny = len > 1e-5f ? dy / len : 1f;
        float nz = len > 1e-5f ? dz / len : 0f;
        vc.addVertex(pose, x0, y0, z0).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
        vc.addVertex(pose, x1, y1, z1).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
    }

    private static void filledBox(PoseStack.Pose pose, VertexConsumer vc, AABB box, int argb) {
        double[] low = {box.minX, box.minY, box.minZ};
        double[] high = {box.maxX, box.maxY, box.maxZ};
        for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3;
            int v = (axis + 2) % 3;
            for (int side = 0; side < 2; side++) {
                float nx = axis == 0 ? (side == 0 ? -1f : 1f) : 0f;
                float ny = axis == 1 ? (side == 0 ? -1f : 1f) : 0f;
                float nz = axis == 2 ? (side == 0 ? -1f : 1f) : 0f;
                for (int corner = 0; corner < 4; corner++) {
                    int order = side == 0 ? 3 - corner : corner;
                    double[] pt = low.clone();
                    pt[axis] = side == 0 ? low[axis] : high[axis];
                    pt[u] = (order == 1 || order == 2) ? high[u] : low[u];
                    pt[v] = order >= 2 ? high[v] : low[v];
                    vc.addVertex(pose, (float) pt[0], (float) pt[1], (float) pt[2])
                        .setColor(argb)
                        .setUv((order == 1 || order == 2) ? 1f : 0f, order >= 2 ? 1f : 0f)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightCoordsUtil.FULL_BRIGHT)
                        .setNormal(pose, nx, ny, nz);
                }
            }
        }
    }
}
