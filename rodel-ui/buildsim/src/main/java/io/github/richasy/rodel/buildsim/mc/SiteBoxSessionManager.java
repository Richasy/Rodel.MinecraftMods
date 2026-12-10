package io.github.richasy.rodel.buildsim.mc;

import io.github.richasy.rodel.buildsim.core.format.AbpProjectCodec;
import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridGenerator;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.grammar.GrammarPreview;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BuildProjectDocument;
import io.github.richasy.rodel.buildsim.core.model.FloorSpec;
import io.github.richasy.rodel.buildsim.core.model.GrammarOpRecord;
import io.github.richasy.rodel.buildsim.core.model.MaterialRole;
import io.github.richasy.rodel.buildsim.core.model.MaterialRoleBinding;
import io.github.richasy.rodel.buildsim.core.model.PlacedCell;
import io.github.richasy.rodel.buildsim.core.model.SceneComponent;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.TerrainContract;
import io.github.richasy.rodel.buildsim.core.model.UndoRedoHistory;
import io.github.richasy.rodel.buildsim.core.model.WorldBlockChange;
import io.github.richasy.rodel.buildsim.core.model.WorldTransaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative manager owning active Site Box workspaces, lossless original terrain
 * snapshots, authorized vanilla block commits across all architectural tools, selection snapshots,
 * and exact before/after Undo/Redo history.
 */
public final class SiteBoxSessionManager {
    private static final int MAX_SITE_SPAN = SiteBox.MAX_WORKSPACE_SPAN;
    private static final long MAX_SITE_VOLUME = SiteBox.MAX_WORKSPACE_VOLUME;
    private static final int MAX_UNDO_DEPTH = 64;
    private static final int MAX_WORLD_COORD = 29_999_900;
    private static final double MAX_SITE_DISTANCE_SQ = 192.0 * 192.0;
    private static final SiteBoxSessionManager INSTANCE = new SiteBoxSessionManager();

    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    private SiteBoxSessionManager() {}

    public static SiteBoxSessionManager get() {
        return INSTANCE;
    }

    public record OpenResult(@Nullable Session session, String statusMessage) {}

    private record ValidationResult(@Nullable SiteBox box, String errorMessage) {}

    public record ExportResult(boolean ok, String projectId, String message, byte[] abpBytes) {}

    public record SnapshotResult(
        boolean ok,
        SiteBox bounds,
        List<BuildSimNetworking.CellEdit> cells,
        String message
    ) {}

    public static final class Session {
        private final String projectId = UUID.randomUUID().toString();
        private final ResourceKey<Level> dimension;
        private SiteBox siteBox;
        private final Map<BlockPos3i, BlockState> originalNonAir;
        private final List<SiteBox> capturedRegions = new ArrayList<>();
        private final UndoRedoHistory history = new UndoRedoHistory(MAX_UNDO_DEPTH);
        private final Map<BlockPos3i, PlacedCell> committedCells = new LinkedHashMap<>();
        private final List<GrammarOpRecord> grammarOps = new ArrayList<>();
        private int opSequence;
        private int cellSequence;
        private int lastStrokeId;
        private String lastStrokeTxId = "";

        private Session(ResourceKey<Level> dimension, SiteBox siteBox, Map<BlockPos3i, BlockState> originalNonAir) {
            this.dimension = dimension;
            this.siteBox = siteBox;
            this.originalNonAir = originalNonAir;
            this.capturedRegions.add(siteBox);
        }

        public SiteBox siteBox() {
            return siteBox;
        }

        private void resizeTo(ServerLevel level, SiteBox nextBox) {
            captureIncremental(level, nextBox, capturedRegions, originalNonAir);
            capturedRegions.add(nextBox);
            this.siteBox = nextBox;
        }

        public String projectId() {
            return projectId;
        }

        public int committedCount() {
            return committedCells.size();
        }

        public int undoCount() {
            return history.undoCount();
        }

        public int redoCount() {
            return history.redoCount();
        }

        public int[] domainCounts() {
            SceneDomain[] domains = SceneDomain.values();
            int[] counts = new int[domains.length];
            for (PlacedCell cell : committedCells.values()) {
                SceneDomain d = domainForComponentId(cell.componentId());
                counts[d.ordinal()]++;
            }
            return counts;
        }

        public BuildProjectDocument exportDocument(String projectName) {
            String safeName = projectName != null && !projectName.isBlank() ? projectName : "BuildSim Workspace";
            int groundY = siteBox.min().y() + 1;
            EnumSet<SceneDomain> activeDomains = EnumSet.of(SceneDomain.STRUCTURES);
            for (PlacedCell cell : committedCells.values()) {
                activeDomains.add(domainForComponentId(cell.componentId()));
            }
            List<SceneComponent> components = new ArrayList<>(activeDomains.size());
            for (SceneDomain domain : activeDomains) {
                components.add(new SceneComponent(
                    componentIdFor(domain),
                    domain.id(),
                    domain,
                    "1F",
                    siteBox.min(),
                    true,
                    null
                ));
            }
            List<MaterialRoleBinding> roles = List.of(
                new MaterialRoleBinding(
                    MaterialRole.FOUNDATION,
                    BlockStateSpec.of("minecraft:stone_bricks"),
                    List.of(BlockStateSpec.of("minecraft:cobblestone"), BlockStateSpec.of("minecraft:deepslate_bricks"))
                ),
                new MaterialRoleBinding(
                    MaterialRole.PRIMARY_FRAME,
                    BlockStateSpec.of("minecraft:stripped_spruce_log", "axis", "y"),
                    List.of(BlockStateSpec.of("minecraft:stripped_oak_log", "axis", "y"))
                )
            );
            return new BuildProjectDocument(
                projectId,
                safeName,
                "Authored in Rodel BuildSim (MC 26.3)",
                "26.3",
                5023,
                siteBox,
                components,
                new ArrayList<>(committedCells.values()),
                FloorSpec.defaultFloors(groundY, siteBox.min().y(), siteBox.max().y()),
                roles,
                TerrainContract.defaultFor(siteBox, groundY),
                List.of(),
                List.of(),
                List.of(),
                List.copyOf(grammarOps),
                List.of(),
                Map.of()
            );
        }
    }

    public boolean isAuthorized(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        MinecraftServer server = player.level().getServer();
        if (player.isCreative() || player.canUseGameMasterBlocks()) {
            return true;
        }
        // Only grant singleplayer exemption to the local integrated host, never to LAN guests.
        return server != null && server.isSingleplayerOwner(player.nameAndId());
    }

    public OpenResult openOrKeepSite(ServerPlayer player, SiteBox requested, boolean forceReset) {
        return openOrKeepSite(
            player,
            requested,
            forceReset ? BuildSimNetworking.SiteRequestMode.RESET_NEW : BuildSimNetworking.SiteRequestMode.OPEN_OR_RESUME
        );
    }

    public OpenResult openOrKeepSite(
        ServerPlayer player,
        SiteBox requested,
        BuildSimNetworking.SiteRequestMode mode
    ) {
        if (!isAuthorized(player)) {
            return new OpenResult(null, "Permission denied: Creative or Operator privileges required");
        }
        BuildSimNetworking.SiteRequestMode safeMode = mode != null ? mode : BuildSimNetworking.SiteRequestMode.OPEN_OR_RESUME;
        ResourceKey<Level> dim = player.level().dimension();
        ServerLevel level = player.level();
        Session existing = sessions.get(player.getUUID());
        boolean autoRelocated = false;

        if (safeMode == BuildSimNetworking.SiteRequestMode.OPEN_OR_RESUME
            && existing != null
            && existing.dimension.equals(dim)) {
            if (isSiteReachableAndLoaded(level, player, existing.siteBox)) {
                return new OpenResult(
                    existing,
                    "Resumed Site Box (" + existing.siteBox.sizeX() + "x" + existing.siteBox.sizeY() + "x" + existing.siteBox.sizeZ() + ")"
                );
            }
            autoRelocated = true;
        }

        ValidationResult validation = validateAndClampSiteBox(level, player, requested);
        SiteBox clamped = validation.box();
        if (clamped == null) {
            return new OpenResult(existing, validation.errorMessage());
        }
        for (Map.Entry<UUID, Session> entry : sessions.entrySet()) {
            if (!entry.getKey().equals(player.getUUID())
                && entry.getValue().dimension.equals(dim)
                && boxesOverlap(entry.getValue().siteBox, clamped)) {
                return new OpenResult(existing, "Site Box overlaps another player's active workspace");
            }
        }

        if (safeMode == BuildSimNetworking.SiteRequestMode.RESIZE_EXISTING
            && existing != null
            && existing.dimension.equals(dim)) {
            existing.resizeTo(level, clamped);
            return new OpenResult(
                existing,
                "Resized Site Box (" + clamped.sizeX() + "x" + clamped.sizeY() + "x" + clamped.sizeZ() + ")"
            );
        }

        Map<BlockPos3i, BlockState> snapshot = new HashMap<>();
        captureIncremental(level, clamped, List.of(), snapshot);
        Session created = new Session(dim, clamped, snapshot);
        sessions.put(player.getUUID(), created);
        String prefix = autoRelocated
            ? "Relocated Site Box to current area ("
            : (safeMode == BuildSimNetworking.SiteRequestMode.RESET_NEW ? "Relocated Site Box (" : "Site Box locked (");
        return new OpenResult(
            created,
            prefix + clamped.sizeX() + "x" + clamped.sizeY() + "x" + clamped.sizeZ() + ")"
        );
    }

    public Optional<Session> sessionFor(UUID playerId) {
        return Optional.ofNullable(sessions.get(playerId));
    }

    public ExportResult exportSessionAbp(ServerPlayer player, String projectName) {
        if (!isAuthorized(player)) {
            return new ExportResult(false, "", "Permission denied", new byte[0]);
        }
        Session session = sessions.get(player.getUUID());
        if (session == null || !session.dimension.equals(player.level().dimension())) {
            return new ExportResult(false, "", "No active Site Box in this dimension", new byte[0]);
        }
        try {
            BuildProjectDocument doc = session.exportDocument(projectName);
            byte[] bytes = AbpProjectCodec.write(doc);
            return new ExportResult(true, doc.projectId(), "Exported " + doc.cells().size() + " cells", bytes);
        } catch (IOException ex) {
            return new ExportResult(false, session.projectId(), "Export failed: " + ex.getMessage(), new byte[0]);
        }
    }

    public SnapshotResult captureSelection(ServerPlayer player, SiteBox requested) {
        if (!isAuthorized(player)) {
            return new SnapshotResult(false, requested, List.of(), "Permission denied");
        }
        Session session = sessions.get(player.getUUID());
        if (session == null || !session.dimension.equals(player.level().dimension())) {
            return new SnapshotResult(false, requested, List.of(), "No active Site Box in this dimension");
        }
        SiteBox clamped = intersectBoxes(session.siteBox, requested);
        if (clamped == null) {
            return new SnapshotResult(false, requested, List.of(), "Selection outside active Site Box");
        }
        if (clamped.volume() > BuildSimNetworking.MAX_BATCH_EDITS) {
            return new SnapshotResult(
                false,
                clamped,
                List.of(),
                "Selection exceeds max capture limit (" + BuildSimNetworking.MAX_BATCH_EDITS + " blocks)"
            );
        }
        ServerLevel level = player.level();
        int sx = Math.max(1, clamped.sizeX());
        int sy = Math.max(1, clamped.sizeY());
        int sz = Math.max(1, clamped.sizeZ());
        int minX = clamped.min().x();
        int minY = clamped.min().y();
        int minZ = clamped.min().z();
        List<BuildSimNetworking.CellEdit> cells = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy < sy && cells.size() < BuildSimNetworking.MAX_BATCH_EDITS; dy++) {
            for (int dz = 0; dz < sz && cells.size() < BuildSimNetworking.MAX_BATCH_EDITS; dz++) {
                for (int dx = 0; dx < sx && cells.size() < BuildSimNetworking.MAX_BATCH_EDITS; dx++) {
                    cursor.set(minX + dx, minY + dy, minZ + dz);
                    if (!level.isInWorldBounds(cursor) || !level.hasChunk(cursor.getX() >> 4, cursor.getZ() >> 4)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir() || BlockStateCodec.isProtectedTarget(state)) {
                        continue;
                    }
                    BlockStateSpec spec = BlockStateCodec.toSpec(state);
                    cells.add(new BuildSimNetworking.CellEdit(cursor.getX(), cursor.getY(), cursor.getZ(), spec.blockId(), spec.properties()));
                }
            }
        }
        return new SnapshotResult(true, clamped, cells, "Captured " + cells.size() + " blocks");
    }

    public String commitColumnGrid(ServerPlayer player, ColumnGridParams params) {
        if (!isAuthorized(player)) {
            return "Permission denied: Creative or Operator privileges required";
        }
        Session session = sessions.get(player.getUUID());
        if (session == null || !session.dimension.equals(player.level().dimension())) {
            return "No active Site Box in this dimension";
        }
        ServerLevel level = player.level();
        if (!isParamsWithinWorldAndNearSite(params, session.siteBox, level)) {
            return "Column grid origin is outside safe Site Box bounds";
        }
        GrammarPreview preview = ColumnGridGenerator.generate(params);
        return applyProposals(
            player,
            session,
            "Column Grid",
            SceneDomain.STRUCTURES,
            ColumnGridGenerator.GENERATOR_KIND,
            preview.parameterMap(),
            preview.proposals(),
            0
        );
    }

    public String commitBatch(
        ServerPlayer player,
        String summary,
        SceneDomain domain,
        List<CellProposal> proposals
    ) {
        return commitBatch(player, summary, domain, proposals, 0);
    }

    public String commitBatch(
        ServerPlayer player,
        String summary,
        SceneDomain domain,
        List<CellProposal> proposals,
        int strokeId
    ) {
        if (!isAuthorized(player)) {
            return "Permission denied: Creative or Operator privileges required";
        }
        Session session = sessions.get(player.getUUID());
        if (session == null || !session.dimension.equals(player.level().dimension())) {
            return "No active Site Box in this dimension";
        }
        if (proposals == null || proposals.isEmpty()) {
            return "No block edits submitted";
        }
        if (proposals.size() > BuildSimNetworking.MAX_BATCH_EDITS) {
            return "Batch exceeds max edit budget (" + BuildSimNetworking.MAX_BATCH_EDITS + ")";
        }
        String safeSummary = summary != null && !summary.isBlank() ? summary : "Build Edit";
        SceneDomain safeDomain = domain != null ? domain : SceneDomain.STRUCTURES;
        return applyProposals(player, session, safeSummary, safeDomain, null, Map.of(), proposals, strokeId);
    }

    private String applyProposals(
        ServerPlayer player,
        Session session,
        String summary,
        SceneDomain domain,
        @Nullable String generatorKind,
        Map<String, String> generatorParams,
        List<CellProposal> rawProposals,
        int strokeId
    ) {
        ServerLevel level = player.level();
        // Deduplicate by coordinate (last edit wins) before validation.
        Map<BlockPos3i, CellProposal> unique = new LinkedHashMap<>(rawProposals.size());
        for (CellProposal p : rawProposals) {
            unique.put(p.pos(), p);
        }

        List<CellProposal> validProposals = new ArrayList<>(unique.size());
        Map<BlockPos3i, BlockState> resolvedStates = new HashMap<>(unique.size());
        int skippedProtected = 0;
        int skippedOutOfBounds = 0;
        for (CellProposal proposal : unique.values()) {
            if (!session.siteBox.contains(proposal.pos())) {
                skippedOutOfBounds++;
                continue;
            }
            BlockPos mcPos = toMcPos(proposal.pos());
            if (!level.isInWorldBounds(mcPos)
                || !level.hasChunk(mcPos.getX() >> 4, mcPos.getZ() >> 4)
                || !level.getWorldBorder().isWithinBounds(mcPos)
                || !player.mayInteract(level, mcPos)) {
                skippedOutOfBounds++;
                continue;
            }
            BlockState current = level.getBlockState(mcPos);
            if (BlockStateCodec.isProtectedTarget(current)) {
                skippedProtected++;
                continue;
            }
            Optional<BlockState> targetOpt = BlockStateCodec.toMcState(proposal.state());
            if (targetOpt.isEmpty() || !BlockStateCodec.isSupportedPhase1Placement(targetOpt.get())) {
                continue;
            }
            validProposals.add(proposal);
            resolvedStates.put(proposal.pos(), targetOpt.get());
        }

        if (validProposals.isEmpty()) {
            return "No placeable blocks inside Site Box";
        }

        // Capture pre-commit state across target cells AND their immediate 6-neighbors so shape
        // updates (stairs, fences, walls, panes) undo and redo cleanly.
        Set<BlockPos3i> trackedPositions = new HashSet<>(validProposals.size() * 2);
        for (CellProposal p : validProposals) {
            trackedPositions.add(p.pos());
            for (Direction dir : Direction.values()) {
                BlockPos3i n = p.pos().offset(dir.getStepX(), dir.getStepY(), dir.getStepZ());
                BlockPos nMc = toMcPos(n);
                if (level.isInWorldBounds(nMc)
                    && level.hasChunk(n.chunkX(), n.chunkZ())
                    && level.getWorldBorder().isWithinBounds(nMc)
                    && player.mayInteract(level, nMc)
                    && !BlockStateCodec.isProtectedTarget(level.getBlockState(nMc))) {
                    trackedPositions.add(n);
                }
            }
        }
        Map<BlockPos3i, BlockStateSpec> beforeMap = new LinkedHashMap<>(trackedPositions.size());
        for (BlockPos3i pos : trackedPositions) {
            beforeMap.put(pos, BlockStateCodec.toSpec(level.getBlockState(toMcPos(pos))));
        }

        for (CellProposal p : validProposals) {
            BlockPos mcPos = toMcPos(p.pos());
            BlockState target = resolvedStates.get(p.pos());
            if (target != null) {
                level.setBlock(mcPos, target, Block.UPDATE_ALL);
            }
        }

        List<WorldBlockChange> diff = new ArrayList<>();
        for (Map.Entry<BlockPos3i, BlockStateSpec> entry : beforeMap.entrySet()) {
            BlockPos3i pos = entry.getKey();
            BlockStateSpec before = entry.getValue();
            BlockStateSpec after = BlockStateCodec.toSpec(level.getBlockState(toMcPos(pos)));
            if (!before.equals(after)) {
                diff.add(new WorldBlockChange(pos, before, after));
            }
        }

        if (diff.isEmpty()) {
            return "No block changes to commit";
        }

        ensurePlayersNotBuried(level, session.siteBox);

        String compId = componentIdFor(domain);
        List<PlacedCell> addedCells = new ArrayList<>();
        List<String> producedIds = new ArrayList<>();
        List<PlacedCell> replacedCells = new ArrayList<>();

        for (CellProposal p : validProposals) {
            BlockStateSpec actualAfter = BlockStateCodec.toSpec(level.getBlockState(toMcPos(p.pos())));
            PlacedCell existingCell = session.committedCells.get(p.pos());
            if (actualAfter.isAir()) {
                if (existingCell != null) {
                    replacedCells.add(existingCell);
                    session.committedCells.remove(p.pos());
                }
                continue;
            }
            if (existingCell != null && existingCell.state().equals(actualAfter) && existingCell.componentId().equals(compId)) {
                continue;
            }
            if (existingCell != null) {
                replacedCells.add(existingCell);
            }
            session.cellSequence++;
            String cid = "cell-" + session.cellSequence;
            PlacedCell placed = new PlacedCell(cid, p.pos(), compId, actualAfter);
            session.committedCells.put(p.pos(), placed);
            addedCells.add(placed);
            producedIds.add(cid);
        }

        session.opSequence++;
        @Nullable GrammarOpRecord op = null;
        if (generatorKind != null) {
            op = new GrammarOpRecord(
                "op-" + session.opSequence,
                generatorKind,
                compId,
                generatorParams,
                producedIds
            );
            session.grammarOps.add(op);
        }
        WorldTransaction freshTx = new WorldTransaction(
            "tx-" + session.opSequence,
            summary + " (" + diff.size() + ")",
            op,
            diff,
            addedCells,
            replacedCells
        );
        WorldTransaction topUndo = session.history.peekUndo();
        if (strokeId > 0
            && op == null
            && strokeId == session.lastStrokeId
            && topUndo != null
            && topUndo.id().equals(session.lastStrokeTxId)) {
            WorldTransaction merged = topUndo.mergeWith(freshTx, summary);
            session.history.replaceTopUndo(merged);
            session.lastStrokeTxId = merged.id();
        } else {
            session.history.record(freshTx);
            if (strokeId > 0 && op == null) {
                session.lastStrokeId = strokeId;
                session.lastStrokeTxId = freshTx.id();
            } else {
                session.lastStrokeId = 0;
                session.lastStrokeTxId = "";
            }
        }

        String suffix = (skippedOutOfBounds > 0 || skippedProtected > 0)
            ? (" (skipped oob=" + skippedOutOfBounds + ", protected=" + skippedProtected + ")")
            : "";
        return summary + " (" + diff.size() + " blocks)" + suffix;
    }

    public String undo(ServerPlayer player) {
        if (!isAuthorized(player)) {
            return "Permission denied";
        }
        Session session = sessions.get(player.getUUID());
        if (session == null || !session.dimension.equals(player.level().dimension())) {
            return "No active Site Box";
        }
        WorldTransaction tx = session.history.popUndo();
        if (tx == null) {
            return "Nothing to undo";
        }
        session.lastStrokeId = 0;
        session.lastStrokeTxId = "";
        ServerLevel level = player.level();
        for (int i = tx.changes().size() - 1; i >= 0; i--) {
            WorldBlockChange change = tx.changes().get(i);
            BlockPos mcPos = toMcPos(change.pos());
            if (!canSafelyMutate(level, player, mcPos)) {
                continue;
            }
            BlockStateCodec.toMcState(change.before())
                .filter(BlockStateCodec::isSupportedPhase1Placement)
                .ifPresent(state -> level.setBlock(mcPos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
        for (PlacedCell added : tx.addedCells()) {
            session.committedCells.remove(added.pos());
        }
        for (PlacedCell replaced : tx.replacedCells()) {
            session.committedCells.put(replaced.pos(), replaced);
        }
        if (tx.grammarOp() != null && !session.grammarOps.isEmpty()) {
            session.grammarOps.remove(session.grammarOps.size() - 1);
        }
        ensurePlayersNotBuried(level, session.siteBox);
        return "Undid " + tx.summary();
    }

    public String redo(ServerPlayer player) {
        if (!isAuthorized(player)) {
            return "Permission denied";
        }
        Session session = sessions.get(player.getUUID());
        if (session == null || !session.dimension.equals(player.level().dimension())) {
            return "No active Site Box";
        }
        WorldTransaction tx = session.history.popRedo();
        if (tx == null) {
            return "Nothing to redo";
        }
        session.lastStrokeId = 0;
        session.lastStrokeTxId = "";
        ServerLevel level = player.level();
        for (WorldBlockChange change : tx.changes()) {
            BlockPos mcPos = toMcPos(change.pos());
            if (!canSafelyMutate(level, player, mcPos)) {
                continue;
            }
            BlockStateCodec.toMcState(change.after())
                .filter(BlockStateCodec::isSupportedPhase1Placement)
                .ifPresent(state -> level.setBlock(mcPos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
        for (PlacedCell replaced : tx.replacedCells()) {
            session.committedCells.remove(replaced.pos());
        }
        for (PlacedCell added : tx.addedCells()) {
            session.committedCells.put(added.pos(), added);
        }
        if (tx.grammarOp() != null) {
            session.grammarOps.add(tx.grammarOp());
        }
        ensurePlayersNotBuried(level, session.siteBox);
        return "Redid " + tx.summary();
    }

    public String restoreOriginalTerrain(ServerPlayer player) {
        if (!isAuthorized(player)) {
            return "Permission denied";
        }
        Session session = sessions.get(player.getUUID());
        if (session == null || !session.dimension.equals(player.level().dimension())) {
            return "No active Site Box";
        }
        session.lastStrokeId = 0;
        session.lastStrokeTxId = "";
        ServerLevel level = player.level();
        BlockState air = Blocks.AIR.defaultBlockState();
        SiteBox box = session.siteBox;
        int minX = box.min().x();
        int minY = box.min().y();
        int minZ = box.min().z();
        int sx = box.sizeX();
        int sy = box.sizeY();
        int sz = box.sizeZ();
        BlockPos.MutableBlockPos mcPos = new BlockPos.MutableBlockPos();
        int restored = 0;
        for (int dy = 0; dy < sy; dy++) {
            int y = minY + dy;
            for (int dz = 0; dz < sz; dz++) {
                int z = minZ + dz;
                for (int dx = 0; dx < sx; dx++) {
                    int x = minX + dx;
                    mcPos.set(x, y, z);
                    if (!canSafelyMutate(level, player, mcPos)) {
                        continue;
                    }
                    BlockState current = level.getBlockState(mcPos);
                    BlockState target = session.originalNonAir.getOrDefault(new BlockPos3i(x, y, z), air);
                    if (!BlockStateCodec.isProtectedTarget(target) && !current.equals(target)) {
                        level.setBlock(mcPos, target, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        restored++;
                    }
                }
            }
        }
        // Also restore any committed cells that moved outside the active Site Box after a shrink.
        for (BlockPos3i committedPos : session.committedCells.keySet()) {
            if (box.contains(committedPos)) {
                continue;
            }
            mcPos.set(committedPos.x(), committedPos.y(), committedPos.z());
            if (!canSafelyMutate(level, player, mcPos)) {
                continue;
            }
            BlockState target = session.originalNonAir.getOrDefault(committedPos, air);
            if (!BlockStateCodec.isProtectedTarget(target) && !level.getBlockState(mcPos).equals(target)) {
                level.setBlock(mcPos, target, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                restored++;
            }
        }
        session.committedCells.clear();
        session.grammarOps.clear();
        session.history.clear();
        ensurePlayersNotBuried(level, box);
        return "Restored original terrain (" + restored + " blocks)";
    }

    public void clearPlayer(UUID playerId) {
        sessions.remove(playerId);
    }

    public void clearAll() {
        sessions.clear();
    }

    private static String componentIdFor(SceneDomain domain) {
        return "domain-" + domain.id();
    }

    private static SceneDomain domainForComponentId(String compId) {
        if (compId != null && compId.startsWith("domain-")) {
            String suffix = compId.substring("domain-".length());
            for (SceneDomain d : SceneDomain.values()) {
                if (d.id().equals(suffix)) {
                    return d;
                }
            }
        }
        return SceneDomain.STRUCTURES;
    }

    private static @Nullable SiteBox intersectBoxes(SiteBox a, SiteBox b) {
        int minX = Math.max(a.min().x(), b.min().x());
        int minY = Math.max(a.min().y(), b.min().y());
        int minZ = Math.max(a.min().z(), b.min().z());
        int maxX = Math.min(a.max().x(), b.max().x());
        int maxY = Math.min(a.max().y(), b.max().y());
        int maxZ = Math.min(a.max().z(), b.max().z());
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            return null;
        }
        return new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
    }

    private static void captureIncremental(
        ServerLevel level,
        SiteBox box,
        List<SiteBox> alreadyCaptured,
        Map<BlockPos3i, BlockState> originalNonAir
    ) {
        int sizeX = Math.max(1, Math.min(MAX_SITE_SPAN, box.sizeX()));
        int sizeY = Math.max(1, Math.min(MAX_SITE_SPAN, box.sizeY()));
        int sizeZ = Math.max(1, Math.min(MAX_SITE_SPAN, box.sizeZ()));
        int minX = box.min().x();
        int minY = box.min().y();
        int minZ = box.min().z();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy < sizeY; dy++) {
            int y = minY + dy;
            for (int dz = 0; dz < sizeZ; dz++) {
                int z = minZ + dz;
                for (int dx = 0; dx < sizeX; dx++) {
                    int x = minX + dx;
                    if (isCoveredByAny(alreadyCaptured, x, y, z)) {
                        continue;
                    }
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (!state.isAir()) {
                        originalNonAir.put(new BlockPos3i(x, y, z), state);
                    }
                }
            }
        }
    }

    private static boolean isCoveredByAny(List<SiteBox> regions, int x, int y, int z) {
        for (SiteBox r : regions) {
            if (x >= r.min().x() && x <= r.max().x()
                && y >= r.min().y() && y <= r.max().y()
                && z >= r.min().z() && z <= r.max().z()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSiteReachableAndLoaded(ServerLevel level, ServerPlayer player, SiteBox box) {
        double dx = box.centerX() - player.getX();
        double dz = box.centerZ() - player.getZ();
        if (dx * dx + dz * dz > MAX_SITE_DISTANCE_SQ) {
            return false;
        }
        return areChunksLoaded(level, box);
    }

    private static boolean areChunksLoaded(ServerLevel level, SiteBox box) {
        int minChunkX = box.min().chunkX();
        int maxChunkX = box.max().chunkX();
        int minChunkZ = box.min().chunkZ();
        int maxChunkZ = box.max().chunkZ();
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static ValidationResult validateAndClampSiteBox(ServerLevel level, ServerPlayer player, SiteBox requested) {
        int minX = requested.min().x();
        int minY = requested.min().y();
        int minZ = requested.min().z();
        int maxX = requested.max().x();
        int maxZ = requested.max().z();
        if (Math.abs((long) minX) > MAX_WORLD_COORD || Math.abs((long) maxX) > MAX_WORLD_COORD
            || Math.abs((long) minZ) > MAX_WORLD_COORD || Math.abs((long) maxZ) > MAX_WORLD_COORD) {
            return new ValidationResult(null, "Site Box coordinates exceed world border limits");
        }
        int clampedX = Math.max(1, Math.min(MAX_SITE_SPAN, requested.sizeX()));
        int clampedY = Math.max(1, Math.min(MAX_SITE_SPAN, requested.sizeY()));
        int clampedZ = Math.max(1, Math.min(MAX_SITE_SPAN, requested.sizeZ()));
        SiteBox clamped = new SiteBox(
            new BlockPos3i(minX, minY, minZ),
            new BlockPos3i(minX + clampedX - 1, minY + clampedY - 1, minZ + clampedZ - 1)
        ).clampToWorldHeight(level.getMinY(), level.getMaxY());
        if (clamped.volume() > MAX_SITE_VOLUME) {
            return new ValidationResult(null, "Site Box exceeds max volume (" + MAX_SITE_VOLUME + " blocks)");
        }
        double dx = clamped.centerX() - player.getX();
        double dz = clamped.centerZ() - player.getZ();
        if (dx * dx + dz * dz > MAX_SITE_DISTANCE_SQ) {
            return new ValidationResult(null, "Site Box is too far from player");
        }
        if (!areChunksLoaded(level, clamped)) {
            return new ValidationResult(null, "Requested Site Box extends into unloaded chunks");
        }
        return new ValidationResult(clamped, "");
    }

    private static boolean boxesOverlap(SiteBox a, SiteBox b) {
        return a.min().x() <= b.max().x() && a.max().x() >= b.min().x()
            && a.min().y() <= b.max().y() && a.max().y() >= b.min().y()
            && a.min().z() <= b.max().z() && a.max().z() >= b.min().z();
    }

    private static boolean isParamsWithinWorldAndNearSite(ColumnGridParams params, SiteBox site, ServerLevel level) {
        int ox = params.origin().x();
        int oy = params.origin().y();
        int oz = params.origin().z();
        if (Math.abs((long) ox) > MAX_WORLD_COORD || Math.abs((long) oz) > MAX_WORLD_COORD) {
            return false;
        }
        long maxX = (long) ox + params.totalWidthX() - 1L;
        long maxZ = (long) oz + params.totalDepthZ() - 1L;
        long minY = (long) oy - params.foundationDepth();
        long maxY = (long) oy + params.wallHeight() - 1L;
        if (minY < level.getMinY() || maxY > level.getMaxY()) {
            return false;
        }
        return ox <= site.max().x() && maxX >= site.min().x()
            && oz <= site.max().z() && maxZ >= site.min().z()
            && minY <= site.max().y() && maxY >= site.min().y();
    }

    private static boolean canSafelyMutate(ServerLevel level, ServerPlayer player, BlockPos mcPos) {
        return level.isInWorldBounds(mcPos)
            && level.hasChunk(mcPos.getX() >> 4, mcPos.getZ() >> 4)
            && level.getWorldBorder().isWithinBounds(mcPos)
            && player.mayInteract(level, mcPos)
            && !BlockStateCodec.isProtectedTarget(level.getBlockState(mcPos));
    }

    /**
     * Lifts any non-spectator player whose bounding box became embedded inside solid blocks after a
     * commit, undo, redo, or terrain restore onto the lowest collision-free surface directly above.
     */
    private static void ensurePlayersNotBuried(ServerLevel level, SiteBox affectedBox) {
        double minX = affectedBox.min().x() - 1.0;
        double maxX = affectedBox.max().x() + 2.0;
        double minZ = affectedBox.min().z() - 1.0;
        double maxZ = affectedBox.max().z() + 2.0;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            double px = player.getX();
            double pz = player.getZ();
            if (px < minX || px > maxX || pz < minZ || pz > maxZ) {
                continue;
            }
            AABB current = player.getBoundingBox();
            if (level.noCollision(player, current.deflate(1.0e-4))) {
                continue;
            }
            double baseY = player.getY();
            int startY = Math.max(level.getMinY(), (int) Math.floor(baseY));
            int maxSearchY = Math.min(level.getMaxY() - 1, Math.max(affectedBox.max().y() + 2, startY + 64));
            Double safeY = null;
            for (int y = startY; y <= maxSearchY; y++) {
                double halfStep = y + 0.5;
                if (halfStep > baseY + 1.0e-3
                    && level.noCollision(player, current.move(0.0, halfStep - baseY, 0.0).deflate(1.0e-4))) {
                    safeY = halfStep;
                    break;
                }
                double fullStep = y + 1.0;
                if (level.noCollision(player, current.move(0.0, fullStep - baseY, 0.0).deflate(1.0e-4))) {
                    safeY = fullStep;
                    break;
                }
            }
            if (safeY == null) {
                safeY = Math.min((double) level.getMaxY(), (double) (affectedBox.max().y() + 1));
            }
            player.resetFallDistance();
            var vel = player.getDeltaMovement();
            if (vel.y < 0.0) {
                player.setDeltaMovement(vel.x, 0.0, vel.z);
            }
            player.teleportTo(px, safeY, pz);
        }
    }

    private static BlockPos toMcPos(BlockPos3i pos) {
        return new BlockPos(pos.x(), pos.y(), pos.z());
    }
}
