package io.github.richasy.rodel.buildsim.core.model;

import java.util.List;
import java.util.Objects;

/**
 * Named floor elevation band inside a Site Box ({@code B1}, {@code 1F}, {@code 2F}, {@code ROOF}).
 */
public record FloorSpec(String id, String label, int floorY, int minY, int maxY) {
    public FloorSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(label, "label");
        if (id.isBlank()) {
            throw new IllegalArgumentException("FloorSpec id must not be blank");
        }
        if (maxY < minY) {
            int swap = minY;
            minY = maxY;
            maxY = swap;
        }
    }

    public static List<FloorSpec> defaultFloors(int groundY, int siteMinY, int siteMaxY) {
        return List.of(
            new FloorSpec("B1", "B1", Math.max(siteMinY, groundY - 4), siteMinY, Math.max(siteMinY, groundY - 1)),
            new FloorSpec("1F", "1F", groundY, groundY, Math.min(siteMaxY, groundY + 4)),
            new FloorSpec("2F", "2F", groundY + 5, groundY + 5, Math.min(siteMaxY, groundY + 9)),
            new FloorSpec("ROOF", "Roof", groundY + 10, groundY + 10, Math.max(groundY + 10, siteMaxY))
        );
    }
}
