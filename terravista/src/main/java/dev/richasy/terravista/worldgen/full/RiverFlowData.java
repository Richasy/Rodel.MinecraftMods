package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.FlowSettings;
import java.nio.ByteBuffer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

public final class RiverFlowData {
    private static final int SIZE = 257;
    public static final Codec<RiverFlowData> CODEC = Codec.BYTE_BUFFER.comapFlatMap(buffer -> {
        if (buffer.remaining() != SIZE) return DataResult.error(() -> "A river flow field must contain 257 bytes");
        byte[] bytes = new byte[SIZE];
        buffer.duplicate().get(bytes);
        return DataResult.success(new RiverFlowData(bytes));
    }, data -> ByteBuffer.wrap(data.bytes.clone()));
    public static final StreamCodec<RegistryFriendlyByteBuf, RiverFlowData> STREAM_CODEC = StreamCodec.of(
            (buffer, data) -> buffer.writeBytes(data.bytes), buffer -> {
                byte[] bytes = new byte[SIZE];
                buffer.readBytes(bytes);
                return new RiverFlowData(bytes);
            });
    public static final AttachmentType<RiverFlowData> TYPE = AttachmentRegistry.<RiverFlowData>builder()
            .persistent(CODEC).syncWith(STREAM_CODEC, (target, player) ->
                    target instanceof LevelChunk chunk && chunk.getLevel() instanceof ServerLevel level
                            && level.getChunkSource().getChunkNow(chunk.getPos().x(), chunk.getPos().z()) == chunk)
            .buildAndRegister(TerraVista.id("river_flow"));
    private final byte[] bytes;

    private RiverFlowData(byte[] bytes) {
        this.bytes = bytes;
    }

    public RiverFlowData(byte[] grid, FlowSettings settings) {
        if (grid.length != 256) throw new IllegalArgumentException("Expected one 16x16 flow field");
        bytes = new byte[SIZE];
        bytes[0] = (byte)((settings.flowParticles ? 1 : 0) | (settings.boatFlowDynamics ? 2 : 0)
                | (settings.navigableWaterfalls ? 4 : 0));
        System.arraycopy(grid, 0, bytes, 1, grid.length);
    }

    public static void bootstrap() {
    }

    @Nullable
    public static RiverFlowData get(ChunkAccess chunk) {
        return ((AttachmentTarget) chunk).getAttached(TYPE);
    }

    public boolean particles() { return (bytes[0] & 1) != 0; }
    public boolean boats() { return (bytes[0] & 2) != 0; }
    public boolean waterfalls() { return (bytes[0] & 4) != 0; }
    public float strength(int x, int z) { return ((bytes[1 + (z << 4) + x] & 255) >> 5) / 7.0f; }
    public double radians(int x, int z) { return (bytes[1 + (z << 4) + x] & 31) * Math.PI / 16.0; }
}
