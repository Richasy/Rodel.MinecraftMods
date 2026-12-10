package io.github.richasy.rodel.buildsim.mc;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Universal common/server entrypoint for {@code rodel_buildsim}, strictly free of client UI or
 * {@code rodel_ui_runtime} imports so dedicated servers load cleanly.
 */
public final class RodelBuildSimMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelBuildSim");

    @Override
    public void onInitialize() {
        BuildSimNetworking.registerPayloadTypes();

        ServerPlayNetworking.registerGlobalReceiver(BuildSimNetworking.OpenSitePayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                SiteBoxSessionManager.OpenResult result = SiteBoxSessionManager.get().openOrKeepSite(
                    player,
                    payload.toSiteBox(),
                    payload.mode()
                );
                if (result.session() != null) {
                    sendSync(player, result.session(), result.statusMessage());
                } else {
                    var box = payload.toSiteBox();
                    ServerPlayNetworking.send(player, new BuildSimNetworking.SessionSyncPayload(
                        box.min().x(), box.min().y(), box.min().z(),
                        box.max().x(), box.max().y(), box.max().z(),
                        0, 0, 0,
                        new int[SceneDomain.values().length],
                        result.statusMessage()
                    ));
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(BuildSimNetworking.CommitColumnGridPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                String msg = SiteBoxSessionManager.get().commitColumnGrid(player, payload.toParams());
                SiteBoxSessionManager.get().sessionFor(player.getUUID()).ifPresent(session -> sendSync(player, session, msg));
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(BuildSimNetworking.CommitBatchPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                List<CellProposal> proposals = new ArrayList<>(payload.edits().size());
                for (BuildSimNetworking.CellEdit edit : payload.edits()) {
                    proposals.add(edit.toProposal("batch"));
                }
                String msg = SiteBoxSessionManager.get().commitBatch(
                    player,
                    payload.summary(),
                    payload.resolveDomain(),
                    proposals,
                    payload.strokeId()
                );
                SiteBoxSessionManager.get().sessionFor(player.getUUID()).ifPresent(session -> sendSync(player, session, msg));
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(BuildSimNetworking.RequestSelectionSnapshotPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                SiteBoxSessionManager.SnapshotResult snap = SiteBoxSessionManager.get().captureSelection(
                    player,
                    payload.toSelectionBox()
                );
                var b = snap.bounds();
                ServerPlayNetworking.send(player, new BuildSimNetworking.SelectionSnapshotResponsePayload(
                    payload.requestId(),
                    snap.ok(),
                    b.min().x(), b.min().y(), b.min().z(),
                    b.max().x(), b.max().y(), b.max().z(),
                    snap.cells(),
                    snap.message()
                ));
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(BuildSimNetworking.HistoryActionPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                String msg = switch (payload.action()) {
                    case UNDO -> SiteBoxSessionManager.get().undo(player);
                    case REDO -> SiteBoxSessionManager.get().redo(player);
                    case RESTORE_ORIGINAL -> SiteBoxSessionManager.get().restoreOriginalTerrain(player);
                };
                SiteBoxSessionManager.get().sessionFor(player.getUUID()).ifPresent(session -> sendSync(player, session, msg));
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(BuildSimNetworking.RequestExportAbpPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                SiteBoxSessionManager.ExportResult result = SiteBoxSessionManager.get().exportSessionAbp(
                    player,
                    payload.projectName()
                );
                ServerPlayNetworking.send(player, new BuildSimNetworking.ExportAbpResponsePayload(
                    result.ok(),
                    result.projectId(),
                    result.message(),
                    result.abpBytes()
                ));
            });
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            SiteBoxSessionManager.get().clearPlayer(handler.player.getUUID())
        );
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> SiteBoxSessionManager.get().clearAll());
        LOGGER.info("Rodel BuildSim common/server initialized");
    }

    private static void sendSync(ServerPlayer player, SiteBoxSessionManager.Session session, String status) {
        var box = session.siteBox();
        ServerPlayNetworking.send(player, new BuildSimNetworking.SessionSyncPayload(
            box.min().x(), box.min().y(), box.min().z(),
            box.max().x(), box.max().y(), box.max().z(),
            session.committedCount(),
            session.undoCount(),
            session.redoCount(),
            session.domainCounts(),
            status
        ));
    }
}
