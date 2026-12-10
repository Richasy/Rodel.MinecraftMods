package io.github.richasy.rodel.buildsim.mc;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Typed C2S / S2C Minecraft 26.3 Fabric networking payloads synchronizing Site Box workspace
 * sessions, server-authoritative batch &amp; grammar commits, selection snapshots, and lossless
 * Undo/Redo state.
 */
public final class BuildSimNetworking {
    public static final String MOD_ID = "rodel_buildsim";
    public static final int MAX_BATCH_EDITS = 32_768;
    private static final int MAX_PROPS_PER_CELL = 32;

    private BuildSimNetworking() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public record CellEdit(
        int x,
        int y,
        int z,
        String blockId,
        Map<String, String> properties
    ) {
        public CellEdit {
            properties = properties != null ? Map.copyOf(properties) : Map.of();
        }

        public static CellEdit fromProposal(CellProposal proposal) {
            return new CellEdit(
                proposal.pos().x(),
                proposal.pos().y(),
                proposal.pos().z(),
                proposal.state().blockId(),
                proposal.state().properties()
            );
        }

        public CellProposal toProposal(String tag) {
            return new CellProposal(
                new BlockPos3i(x, y, z),
                new BlockStateSpec(blockId, properties),
                tag
            );
        }

        public BlockPos3i pos() {
            return new BlockPos3i(x, y, z);
        }

        public BlockStateSpec state() {
            return new BlockStateSpec(blockId, properties);
        }
    }

    private static void writeCellEdit(RegistryFriendlyByteBuf buf, CellEdit edit) {
        buf.writeVarInt(edit.x);
        buf.writeVarInt(edit.y);
        buf.writeVarInt(edit.z);
        buf.writeUtf(edit.blockId, 128);
        int propCount = Math.min(MAX_PROPS_PER_CELL, edit.properties.size());
        buf.writeVarInt(propCount);
        int written = 0;
        for (Map.Entry<String, String> e : edit.properties.entrySet()) {
            if (written >= propCount) {
                break;
            }
            buf.writeUtf(e.getKey(), 64);
            buf.writeUtf(e.getValue(), 64);
            written++;
        }
    }

    private static CellEdit readCellEdit(RegistryFriendlyByteBuf buf) {
        int x = buf.readVarInt();
        int y = buf.readVarInt();
        int z = buf.readVarInt();
        String blockId = buf.readUtf(128);
        int propCount = buf.readVarInt();
        if (propCount < 0 || propCount > MAX_PROPS_PER_CELL) {
            throw new IllegalArgumentException("Invalid BuildSim property count: " + propCount);
        }
        Map<String, String> props = new TreeMap<>();
        for (int i = 0; i < propCount; i++) {
            props.put(buf.readUtf(64), buf.readUtf(64));
        }
        return new CellEdit(x, y, z, blockId, props);
    }

    public enum SiteRequestMode {
        OPEN_OR_RESUME,
        RESIZE_EXISTING,
        RESET_NEW
    }

    public record OpenSitePayload(
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ,
        SiteRequestMode mode
    ) implements CustomPacketPayload {
        public static final Type<OpenSitePayload> TYPE = new Type<>(id("open_site"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenSitePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.minX);
                buf.writeVarInt(p.minY);
                buf.writeVarInt(p.minZ);
                buf.writeVarInt(p.maxX);
                buf.writeVarInt(p.maxY);
                buf.writeVarInt(p.maxZ);
                buf.writeVarInt(p.mode.ordinal());
            },
            buf -> {
                int minX = buf.readVarInt();
                int minY = buf.readVarInt();
                int minZ = buf.readVarInt();
                int maxX = buf.readVarInt();
                int maxY = buf.readVarInt();
                int maxZ = buf.readVarInt();
                int ord = buf.readVarInt();
                SiteRequestMode[] vals = SiteRequestMode.values();
                if (ord < 0 || ord >= vals.length) {
                    throw new IllegalArgumentException("Unknown BuildSim SiteRequestMode ordinal: " + ord);
                }
                return new OpenSitePayload(minX, minY, minZ, maxX, maxY, maxZ, vals[ord]);
            }
        );

        public OpenSitePayload {
            mode = mode != null ? mode : SiteRequestMode.OPEN_OR_RESUME;
        }

        public SiteBox toSiteBox() {
            return new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CommitColumnGridPayload(
        int originX, int originY, int originZ,
        int baysX, int baysZ,
        int baySpanX, int baySpanZ,
        int wallHeight, int foundationDepth,
        String pillarBlockId, String beamBlockId, String plinthBlockId,
        boolean includePerimeterBeams, boolean includeCrossBeams, boolean includePlinth
    ) implements CustomPacketPayload {
        public static final Type<CommitColumnGridPayload> TYPE = new Type<>(id("commit_column_grid"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CommitColumnGridPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.originX);
                buf.writeVarInt(p.originY);
                buf.writeVarInt(p.originZ);
                buf.writeVarInt(p.baysX);
                buf.writeVarInt(p.baysZ);
                buf.writeVarInt(p.baySpanX);
                buf.writeVarInt(p.baySpanZ);
                buf.writeVarInt(p.wallHeight);
                buf.writeVarInt(p.foundationDepth);
                buf.writeUtf(p.pillarBlockId, 128);
                buf.writeUtf(p.beamBlockId, 128);
                buf.writeUtf(p.plinthBlockId, 128);
                buf.writeBoolean(p.includePerimeterBeams);
                buf.writeBoolean(p.includeCrossBeams);
                buf.writeBoolean(p.includePlinth);
            },
            buf -> new CommitColumnGridPayload(
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(128), buf.readUtf(128), buf.readUtf(128),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean()
            )
        );

        public static CommitColumnGridPayload from(ColumnGridParams params) {
            return new CommitColumnGridPayload(
                params.origin().x(), params.origin().y(), params.origin().z(),
                params.baysX(), params.baysZ(),
                params.baySpanX(), params.baySpanZ(),
                params.wallHeight(), params.foundationDepth(),
                params.pillarBlockId(), params.beamBlockId(), params.plinthBlockId(),
                params.includePerimeterBeams(), params.includeCrossBeams(), params.includePlinth()
            );
        }

        public ColumnGridParams toParams() {
            return new ColumnGridParams(
                new BlockPos3i(originX, originY, originZ),
                baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
                pillarBlockId, beamBlockId, plinthBlockId,
                includePerimeterBeams, includeCrossBeams, includePlinth
            );
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CommitBatchPayload(
        String summary,
        String domainId,
        List<CellEdit> edits,
        int strokeId
    ) implements CustomPacketPayload {
        public static final Type<CommitBatchPayload> TYPE = new Type<>(id("commit_batch"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CommitBatchPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.summary, 128);
                buf.writeUtf(p.domainId, 32);
                int count = Math.min(MAX_BATCH_EDITS, p.edits.size());
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    writeCellEdit(buf, p.edits.get(i));
                }
                buf.writeVarInt(p.strokeId);
            },
            buf -> {
                String summary = buf.readUtf(128);
                String domainId = buf.readUtf(32);
                int count = buf.readVarInt();
                if (count < 0 || count > MAX_BATCH_EDITS) {
                    throw new IllegalArgumentException("Invalid BuildSim batch edit count: " + count);
                }
                List<CellEdit> edits = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    edits.add(readCellEdit(buf));
                }
                int strokeId = buf.readVarInt();
                return new CommitBatchPayload(summary, domainId, edits, strokeId);
            }
        );

        public CommitBatchPayload {
            edits = List.copyOf(edits);
        }

        public CommitBatchPayload(String summary, String domainId, List<CellEdit> edits) {
            this(summary, domainId, edits, 0);
        }
        public SceneDomain resolveDomain() {
            for (SceneDomain d : SceneDomain.values()) {
                if (d.id().equals(domainId)) {
                    return d;
                }
            }
            return SceneDomain.STRUCTURES;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RequestSelectionSnapshotPayload(
        int requestId,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ
    ) implements CustomPacketPayload {
        public static final Type<RequestSelectionSnapshotPayload> TYPE = new Type<>(id("request_selection_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestSelectionSnapshotPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.requestId);
                buf.writeVarInt(p.minX);
                buf.writeVarInt(p.minY);
                buf.writeVarInt(p.minZ);
                buf.writeVarInt(p.maxX);
                buf.writeVarInt(p.maxY);
                buf.writeVarInt(p.maxZ);
            },
            buf -> new RequestSelectionSnapshotPayload(
                buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt()
            )
        );

        public SiteBox toSelectionBox() {
            return new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SelectionSnapshotResponsePayload(
        int requestId,
        boolean ok,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ,
        List<CellEdit> cells,
        String message
    ) implements CustomPacketPayload {
        public static final Type<SelectionSnapshotResponsePayload> TYPE = new Type<>(id("selection_snapshot_response"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SelectionSnapshotResponsePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.requestId);
                buf.writeBoolean(p.ok);
                buf.writeVarInt(p.minX);
                buf.writeVarInt(p.minY);
                buf.writeVarInt(p.minZ);
                buf.writeVarInt(p.maxX);
                buf.writeVarInt(p.maxY);
                buf.writeVarInt(p.maxZ);
                int count = Math.min(MAX_BATCH_EDITS, p.cells.size());
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    writeCellEdit(buf, p.cells.get(i));
                }
                buf.writeUtf(p.message, 256);
            },
            buf -> {
                int reqId = buf.readVarInt();
                boolean ok = buf.readBoolean();
                int minX = buf.readVarInt();
                int minY = buf.readVarInt();
                int minZ = buf.readVarInt();
                int maxX = buf.readVarInt();
                int maxY = buf.readVarInt();
                int maxZ = buf.readVarInt();
                int count = buf.readVarInt();
                if (count < 0 || count > MAX_BATCH_EDITS) {
                    throw new IllegalArgumentException("Invalid BuildSim snapshot cell count: " + count);
                }
                List<CellEdit> cells = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    cells.add(readCellEdit(buf));
                }
                String msg = buf.readUtf(256);
                return new SelectionSnapshotResponsePayload(reqId, ok, minX, minY, minZ, maxX, maxY, maxZ, cells, msg);
            }
        );

        public SelectionSnapshotResponsePayload {
            cells = List.copyOf(cells);
        }

        public SiteBox toSelectionBox() {
            return new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public enum HistoryAction {
        UNDO,
        REDO,
        RESTORE_ORIGINAL
    }

    public record HistoryActionPayload(HistoryAction action) implements CustomPacketPayload {
        public static final Type<HistoryActionPayload> TYPE = new Type<>(id("history_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HistoryActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeVarInt(p.action.ordinal()),
            buf -> {
                int ord = buf.readVarInt();
                HistoryAction[] vals = HistoryAction.values();
                if (ord < 0 || ord >= vals.length) {
                    throw new IllegalArgumentException("Unknown BuildSim HistoryAction ordinal: " + ord);
                }
                return new HistoryActionPayload(vals[ord]);
            }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RequestExportAbpPayload(String projectName) implements CustomPacketPayload {
        public static final Type<RequestExportAbpPayload> TYPE = new Type<>(id("request_export_abp"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestExportAbpPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeUtf(p.projectName, 128),
            buf -> new RequestExportAbpPayload(buf.readUtf(128))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ExportAbpResponsePayload(
        boolean ok,
        String projectId,
        String message,
        byte[] abpBytes
    ) implements CustomPacketPayload {
        private static final int MAX_EXPORT_BYTES = 4 * 1024 * 1024;
        public static final Type<ExportAbpResponsePayload> TYPE = new Type<>(id("export_abp_response"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ExportAbpResponsePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBoolean(p.ok);
                buf.writeUtf(p.projectId, 128);
                buf.writeUtf(p.message, 256);
                buf.writeByteArray(p.abpBytes);
            },
            buf -> new ExportAbpResponsePayload(
                buf.readBoolean(),
                buf.readUtf(128),
                buf.readUtf(256),
                buf.readByteArray(MAX_EXPORT_BYTES)
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SessionSyncPayload(
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ,
        int committedCellCount,
        int undoCount,
        int redoCount,
        int[] domainCounts,
        String statusMessage
    ) implements CustomPacketPayload {
        public static final Type<SessionSyncPayload> TYPE = new Type<>(id("session_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SessionSyncPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.minX);
                buf.writeVarInt(p.minY);
                buf.writeVarInt(p.minZ);
                buf.writeVarInt(p.maxX);
                buf.writeVarInt(p.maxY);
                buf.writeVarInt(p.maxZ);
                buf.writeVarInt(p.committedCellCount);
                buf.writeVarInt(p.undoCount);
                buf.writeVarInt(p.redoCount);
                int domains = SceneDomain.values().length;
                for (int i = 0; i < domains; i++) {
                    buf.writeVarInt(i < p.domainCounts.length ? p.domainCounts[i] : 0);
                }
                buf.writeUtf(p.statusMessage, 256);
            },
            buf -> {
                int minX = buf.readVarInt();
                int minY = buf.readVarInt();
                int minZ = buf.readVarInt();
                int maxX = buf.readVarInt();
                int maxY = buf.readVarInt();
                int maxZ = buf.readVarInt();
                int committed = buf.readVarInt();
                int undos = buf.readVarInt();
                int redos = buf.readVarInt();
                int domains = SceneDomain.values().length;
                int[] counts = new int[domains];
                for (int i = 0; i < domains; i++) {
                    counts[i] = buf.readVarInt();
                }
                String status = buf.readUtf(256);
                return new SessionSyncPayload(minX, minY, minZ, maxX, maxY, maxZ, committed, undos, redos, counts, status);
            }
        );

        public SessionSyncPayload {
            int expected = SceneDomain.values().length;
            int[] normalized = new int[expected];
            if (domainCounts != null) {
                System.arraycopy(domainCounts, 0, normalized, 0, Math.min(expected, domainCounts.length));
            }
            domainCounts = normalized;
        }

        public SiteBox toSiteBox() {
            return new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static boolean registered;

    public static void registerPayloadTypes() {
        if (registered) {
            return;
        }
        registered = true;
        PayloadTypeRegistry.serverboundPlay().register(OpenSitePayload.TYPE, OpenSitePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CommitColumnGridPayload.TYPE, CommitColumnGridPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CommitBatchPayload.TYPE, CommitBatchPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RequestSelectionSnapshotPayload.TYPE, RequestSelectionSnapshotPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(HistoryActionPayload.TYPE, HistoryActionPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RequestExportAbpPayload.TYPE, RequestExportAbpPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SessionSyncPayload.TYPE, SessionSyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SelectionSnapshotResponsePayload.TYPE, SelectionSnapshotResponsePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ExportAbpResponsePayload.TYPE, ExportAbpResponsePayload.CODEC);
    }
}
