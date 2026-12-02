package io.github.richasy.hearthharvest.core;

import java.util.Set;

/**
 * Pure 3D connected-tank topology, deterministic controller selection, face-culling,
 * and luminous light-level math for modular Aquariums.
 */
public final class AquariumTopology {
    /** Immutable 3D integer coordinate of a single modular Aquarium block. */
    public record Cell(int x, int y, int z) implements Comparable<Cell> {
        @Override
        public int compareTo(Cell other) {
            int cx = Integer.compare(this.x, other.x);
            if (cx != 0) {
                return cx;
            }
            int cy = Integer.compare(this.y, other.y);
            if (cy != 0) {
                return cy;
            }
            return Integer.compare(this.z, other.z);
        }
    }

    /** Bounding box, deterministic controller cell, and visual fish capacity of a connected Aquarium cluster. */
    public record TankBounds(
        int minX,
        int minY,
        int minZ,
        int maxX,
        int maxY,
        int maxZ,
        int cellCount,
        Cell controllerCell,
        int maxFishCapacity
    ) {}

    private AquariumTopology() {}

    /**
     * Analyzes a connected set of Aquarium cells, picking the lexicographically smallest
     * {@code (x, y, z)} cell as the deterministic master controller.
     */
    public static TankBounds analyzeConnectedCluster(Set<Cell> connectedCells, int maxVisualCap) {
        if (connectedCells == null || connectedCells.isEmpty()) {
            return new TankBounds(0, 0, 0, 0, 0, 0, 0, new Cell(0, 0, 0), 0);
        }

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        Cell controller = null;

        for (Cell cell : connectedCells) {
            if (cell == null) {
                continue;
            }
            minX = Math.min(minX, cell.x());
            minY = Math.min(minY, cell.y());
            minZ = Math.min(minZ, cell.z());
            maxX = Math.max(maxX, cell.x());
            maxY = Math.max(maxY, cell.y());
            maxZ = Math.max(maxZ, cell.z());
            if (controller == null || cell.compareTo(controller) < 0) {
                controller = cell;
            }
        }

        if (controller == null) {
            return new TankBounds(0, 0, 0, 0, 0, 0, 0, new Cell(0, 0, 0), 0);
        }

        int cellCount = connectedCells.size();
        int safeCap = Math.max(0, maxVisualCap);
        int maxFishCapacity = Math.min(safeCap, Math.max(2, (cellCount + 1) / 2 + 1));

        return new TankBounds(minX, minY, minZ, maxX, maxY, maxZ, cellCount, controller, maxFishCapacity);
    }

    /** Returns emitted Aquarium light level ({@code 12} when glowing fish are housed, else {@code 0}). */
    public static int computeLightLevel(boolean hasLuminousSpecies, boolean hasLuminousVariant) {
        return (hasLuminousSpecies || hasLuminousVariant) ? 12 : 0;
    }

    /** Returns true when the internal glass face toward {@code (dx, dy, dz)} connects to another tank cell. */
    public static boolean shouldHideFace(Set<Cell> connectedCells, Cell cell, int dx, int dy, int dz) {
        if (connectedCells == null || cell == null) {
            return false;
        }
        return connectedCells.contains(new Cell(cell.x() + dx, cell.y() + dy, cell.z() + dz));
    }
}
