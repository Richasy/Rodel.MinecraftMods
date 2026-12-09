package io.github.richasy.rodel.ui.mc.render.diorama;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Captures a high-fidelity live 11x9x11 diorama directly from {@link ClientLevel} around the
 * singleplayer {@link LocalPlayer} when opening the Pause Drawer or disconnecting, persisting to
 * {@code saves/<levelId>/rodel_diorama.bin} so returning to the World Hub immediately reflects
 * recent builds and exploration.
 */
public final class WorldDioramaLiveCapture {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-Diorama");

    private WorldDioramaLiveCapture() {}

    public static void captureCurrentWorld(Minecraft minecraft) {
        if (minecraft == null || !minecraft.hasSingleplayerServer()) {
            return;
        }
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (level == null || player == null || server == null) {
            return;
        }

        try {
            Path worldDir = server.getWorldPath(LevelResource.ROOT).normalize();
            String levelId = worldDir.getFileName() != null ? worldDir.getFileName().toString() : "";
            int centerX = player.getBlockX();
            int centerZ = player.getBlockZ();
            int playerBlockY = player.getBlockY();
            int halfX = WorldDioramaData.SIZE_X / 2;
            int halfZ = WorldDioramaData.SIZE_Z / 2;

            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            int groundY = playerBlockY;
            if (level.getBlockState(cursor.set(centerX, playerBlockY - 1, centerZ)).isAir()) {
                for (int dy = 1; dy <= 24; dy++) {
                    BlockState probe = level.getBlockState(cursor.set(centerX, playerBlockY - dy, centerZ));
                    if (!probe.isAir()) {
                        groundY = playerBlockY - dy + 1;
                        break;
                    }
                }
            }

            int originX = centerX - halfX;
            int originY = groundY - 3;
            int originZ = centerZ - halfZ;

            WorldDioramaData diorama = new WorldDioramaData();
            String dimPath = level.dimension().identifier().toString().toLowerCase(Locale.ROOT);
            if (dimPath.contains("nether")) {
                diorama.setDimensionKind(WorldDioramaData.DIM_NETHER);
            } else if (dimPath.contains("end")) {
                diorama.setDimensionKind(WorldDioramaData.DIM_END);
            } else {
                diorama.setDimensionKind(WorldDioramaData.DIM_OVERWORLD);
            }
            diorama.setFromRealWorld(true);
            diorama.setSourceTimestampMs(System.currentTimeMillis());

            String biomeId = level.getBiome(player.blockPosition())
                .unwrapKey()
                .map(k -> k.identifier().toString())
                .orElse("minecraft:plains");

            for (int ly = 0; ly < WorldDioramaData.SIZE_Y; ly++) {
                int wy = originY + ly;
                for (int lz = 0; lz < WorldDioramaData.SIZE_Z; lz++) {
                    int wz = originZ + lz;
                    for (int lx = 0; lx < WorldDioramaData.SIZE_X; lx++) {
                        int wx = originX + lx;
                        BlockState state = level.getBlockState(cursor.set(wx, wy, wz));
                        if (state.isAir()) {
                            continue;
                        }
                        Identifier blockKey = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                        String halfOrType = "";
                        if (state.hasProperty(BlockStateProperties.SLAB_TYPE)) {
                            halfOrType = state.getValue(BlockStateProperties.SLAB_TYPE).getSerializedName();
                        } else if (state.hasProperty(BlockStateProperties.HALF)) {
                            halfOrType = state.getValue(BlockStateProperties.HALF).getSerializedName();
                        }
                        DioramaBlockPalette.VoxelSpec spec = DioramaBlockPalette.resolve(
                            blockKey.toString(),
                            halfOrType,
                            biomeId
                        );
                        if (spec.shape() != WorldDioramaData.SHAPE_AIR) {
                            diorama.setVoxel(lx, ly, lz, spec.rgb(), spec.shape(), spec.material());
                        }
                    }
                }
            }

            float px = Math.max(1.0f, Math.min(WorldDioramaData.SIZE_X - 1.0f, (float) (player.getX() - originX)));
            float pz = Math.max(1.0f, Math.min(WorldDioramaData.SIZE_Z - 1.0f, (float) (player.getZ() - originZ)));
            float py = (player.getY() - originY > WorldDioramaData.SIZE_Y - 2.0)
                ? 3.0f
                : Math.max(0.5f, Math.min(WorldDioramaData.SIZE_Y - 2.2f, (float) (player.getY() - originY)));
            diorama.setPlayer(px, py, pz, player.getYRot(), true);
            diorama.applySmartCutawayIfEnclosed();
            diorama.sculptLegoSilhouette();

            if (diorama.nonAirCount() >= 6) {
                diorama.writeCache(worldDir);
                if (!levelId.isEmpty()) {
                    WorldDioramaRenderer.get().invalidateWorld(levelId);
                }
            }
        } catch (Exception e) {
            LOGGER.debug("Skipping live world diorama capture: {}", e.getMessage());
        }
    }
}
