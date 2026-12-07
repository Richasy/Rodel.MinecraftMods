package io.github.richasy.rodel.worldmap.mc;


import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Compact immutable multi-stratum 16x16 terrain column snapshot for one Minecraft chunk.
 *
 * <p>Stores ground terrain (with underwater riverbed below liquids), translucent water surface,
 * raised 3D canopies/roofs/bridges, and emissive/decorative accents in ~6 KB per chunk so
 * thousands of explored chunks fit comfortably in memory and persist cleanly to disk.
 */
public final class WorldMapChunkSnapshot {
    public static final int COLUMNS = 256;
    public static final short NO_HEIGHT = Short.MIN_VALUE;
    public static final byte MAT_CUTAWAY_CAP = 11;
    public static final byte MAT_WAYPOINT_BEACON = 12;

    private final int chunkX;
    private final int chunkZ;
    private final byte dimensionKind;
    private final boolean cutaway;
    private final int sliceY;
    private final long contentHash;
    private final short minY;
    private final short maxY;

    private final short[] groundY;
    private final int[] groundRgb;
    private final byte[] groundShape;
    private final byte[] groundMat;

    private final short[] waterY;
    private final int[] waterRgb;

    private final short[] canopyY;
    private final int[] canopyRgb;
    private final byte[] canopyMat;
    private final byte[] canopyThickness;

    private final short[] accentY;
    private final int[] accentRgb;
    private final byte[] accentShape;
    private final byte[] accentMat;

    public WorldMapChunkSnapshot(
        int chunkX,
        int chunkZ,
        byte dimensionKind,
        boolean cutaway,
        int sliceY,
        short[] groundY,
        int[] groundRgb,
        byte[] groundShape,
        byte[] groundMat,
        short[] waterY,
        int[] waterRgb,
        short[] canopyY,
        int[] canopyRgb,
        byte[] canopyMat,
        byte[] canopyThickness,
        short[] accentY,
        int[] accentRgb,
        byte[] accentShape,
        byte[] accentMat
    ) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.dimensionKind = dimensionKind;
        this.cutaway = cutaway;
        this.sliceY = sliceY;
        this.groundY = groundY;
        this.groundRgb = groundRgb;
        this.groundShape = groundShape;
        this.groundMat = groundMat;
        this.waterY = waterY;
        this.waterRgb = waterRgb;
        this.canopyY = canopyY;
        this.canopyRgb = canopyRgb;
        this.canopyMat = canopyMat;
        this.canopyThickness = canopyThickness;
        this.accentY = accentY;
        this.accentRgb = accentRgb;
        this.accentShape = accentShape;
        this.accentMat = accentMat;

        long h = 0xCBF29CE484222325L;
        short lo = Short.MAX_VALUE;
        short hi = Short.MIN_VALUE;
        for (int i = 0; i < COLUMNS; i++) {
            short gy = groundY[i];
            if (gy != NO_HEIGHT) {
                if (gy < lo) lo = gy;
                if (gy > hi) hi = gy;
            }
            short wy = waterY[i];
            if (wy != NO_HEIGHT && wy > hi) hi = wy;
            short cy = canopyY[i];
            if (cy != NO_HEIGHT) {
                short top = (short) (cy + Math.max(1, canopyThickness[i]));
                if (top > hi) hi = top;
            }
            h = (h ^ gy) * 0x100000001B3L;
            h = (h ^ groundRgb[i]) * 0x100000001B3L;
            h = (h ^ wy) * 0x100000001B3L;
            h = (h ^ cy) * 0x100000001B3L;
            h = (h ^ canopyRgb[i]) * 0x100000001B3L;
            h = (h ^ accentY[i]) * 0x100000001B3L;
            h = (h ^ accentRgb[i]) * 0x100000001B3L;
        }
        this.contentHash = h;
        this.minY = lo == Short.MAX_VALUE ? 0 : lo;
        this.maxY = hi == Short.MIN_VALUE ? 64 : hi;
    }

    public static int colIndex(int lx, int lz) {
        return (lz << 4) | lx;
    }

    public static long chunkKey(int cx, int cz) {
        return (((long) cx) << 32) | (cz & 0xFFFFFFFFL);
    }

    public int chunkX() {
        return chunkX;
    }

    public int chunkZ() {
        return chunkZ;
    }

    public byte dimensionKind() {
        return dimensionKind;
    }

    public boolean cutaway() {
        return cutaway;
    }

    public int sliceY() {
        return sliceY;
    }

    public long contentHash() {
        return contentHash;
    }

    public short minY() {
        return minY;
    }

    public short maxY() {
        return maxY;
    }

    public short groundY(int lx, int lz) {
        return groundY[colIndex(lx, lz)];
    }

    public int groundRgb(int lx, int lz) {
        return groundRgb[colIndex(lx, lz)];
    }

    public byte groundShape(int lx, int lz) {
        return groundShape[colIndex(lx, lz)];
    }

    public byte groundMat(int lx, int lz) {
        return groundMat[colIndex(lx, lz)];
    }

    public short waterY(int lx, int lz) {
        return waterY[colIndex(lx, lz)];
    }

    public int waterRgb(int lx, int lz) {
        return waterRgb[colIndex(lx, lz)];
    }

    public short canopyY(int lx, int lz) {
        return canopyY[colIndex(lx, lz)];
    }

    public int canopyRgb(int lx, int lz) {
        return canopyRgb[colIndex(lx, lz)];
    }

    public byte canopyMat(int lx, int lz) {
        return canopyMat[colIndex(lx, lz)];
    }

    public byte canopyThickness(int lx, int lz) {
        return canopyThickness[colIndex(lx, lz)];
    }

    public short accentY(int lx, int lz) {
        return accentY[colIndex(lx, lz)];
    }

    public int accentRgb(int lx, int lz) {
        return accentRgb[colIndex(lx, lz)];
    }

    public byte accentShape(int lx, int lz) {
        return accentShape[colIndex(lx, lz)];
    }

    public byte accentMat(int lx, int lz) {
        return accentMat[colIndex(lx, lz)];
    }

    public int highestVisualY(int lx, int lz) {
        int idx = colIndex(lx, lz);
        int top = groundY[idx];
        if (waterY[idx] != NO_HEIGHT && waterY[idx] > top) {
            top = waterY[idx];
        }
        if (canopyY[idx] != NO_HEIGHT) {
            int ct = canopyY[idx] + Math.max(1, canopyThickness[idx]) - 1;
            if (ct > top) {
                top = ct;
            }
        }
        return top;
    }

    public boolean isEmpty() {
        for (int i = 0; i < COLUMNS; i++) {
            if (groundY[i] != NO_HEIGHT || waterY[i] != NO_HEIGHT || canopyY[i] != NO_HEIGHT) {
                return false;
            }
        }
        return true;
    }

    public void writeTo(DataOutputStream out) throws IOException {
        out.writeInt(chunkX);
        out.writeInt(chunkZ);
        out.writeByte(dimensionKind);
        for (int i = 0; i < COLUMNS; i++) {
            out.writeShort(groundY[i]);
            if (groundY[i] != NO_HEIGHT) {
                writeRgb(out, groundRgb[i]);
                out.writeByte(groundShape[i]);
                out.writeByte(groundMat[i]);
            }
            out.writeShort(waterY[i]);
            if (waterY[i] != NO_HEIGHT) {
                writeRgb(out, waterRgb[i]);
            }
            out.writeShort(canopyY[i]);
            if (canopyY[i] != NO_HEIGHT) {
                writeRgb(out, canopyRgb[i]);
                out.writeByte(canopyMat[i]);
                out.writeByte(canopyThickness[i]);
            }
            out.writeShort(accentY[i]);
            if (accentY[i] != NO_HEIGHT) {
                writeRgb(out, accentRgb[i]);
                out.writeByte(accentShape[i]);
                out.writeByte(accentMat[i]);
            }
        }
    }

    public static WorldMapChunkSnapshot readFrom(DataInputStream in) throws IOException {
        int cx = in.readInt();
        int cz = in.readInt();
        byte dim = in.readByte();
        short[] gy = new short[COLUMNS];
        int[] grgb = new int[COLUMNS];
        byte[] gsh = new byte[COLUMNS];
        byte[] gmat = new byte[COLUMNS];
        short[] wy = new short[COLUMNS];
        int[] wrgb = new int[COLUMNS];
        short[] cy = new short[COLUMNS];
        int[] crgb = new int[COLUMNS];
        byte[] cmat = new byte[COLUMNS];
        byte[] cth = new byte[COLUMNS];
        short[] ay = new short[COLUMNS];
        int[] argb = new int[COLUMNS];
        byte[] ash = new byte[COLUMNS];
        byte[] amat = new byte[COLUMNS];

        for (int i = 0; i < COLUMNS; i++) {
            gy[i] = in.readShort();
            if (gy[i] != NO_HEIGHT) {
                grgb[i] = readRgb(in);
                gsh[i] = in.readByte();
                gmat[i] = in.readByte();
            } else {
                gsh[i] = WorldMapMaterials.SHAPE_AIR;
            }
            wy[i] = in.readShort();
            if (wy[i] != NO_HEIGHT) {
                wrgb[i] = readRgb(in);
            }
            cy[i] = in.readShort();
            if (cy[i] != NO_HEIGHT) {
                crgb[i] = readRgb(in);
                cmat[i] = in.readByte();
                cth[i] = in.readByte();
            }
            ay[i] = in.readShort();
            if (ay[i] != NO_HEIGHT) {
                argb[i] = readRgb(in);
                ash[i] = in.readByte();
                amat[i] = in.readByte();
            }
        }
        return new WorldMapChunkSnapshot(
            cx, cz, dim, false, 0,
            gy, grgb, gsh, gmat,
            wy, wrgb,
            cy, crgb, cmat, cth,
            ay, argb, ash, amat
        );
    }

    private static void writeRgb(DataOutputStream out, int rgb) throws IOException {
        out.writeByte((rgb >>> 16) & 0xFF);
        out.writeByte((rgb >>> 8) & 0xFF);
        out.writeByte(rgb & 0xFF);
    }

    private static int readRgb(DataInputStream in) throws IOException {
        int r = in.readUnsignedByte();
        int g = in.readUnsignedByte();
        int b = in.readUnsignedByte();
        return (r << 16) | (g << 8) | b;
    }
}
