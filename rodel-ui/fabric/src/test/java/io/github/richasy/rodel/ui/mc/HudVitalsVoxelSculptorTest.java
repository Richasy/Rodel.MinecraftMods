package io.github.richasy.rodel.ui.mc;

import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.hud.vitals.HudVitalsVoxelSculptor;
import io.github.richasy.rodel.ui.mc.render.diorama.DioramaMeshBuilder;
import io.github.richasy.rodel.ui.screens.hud.HudVitalSprite;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class HudVitalsVoxelSculptorTest {
    @Test
    void allSpritesAndThemesProduceValid3dMicroReliefMeshes() {
        for (ThemeMode mode : ThemeMode.values()) {
            for (HudVitalSprite sprite : HudVitalSprite.values()) {
                HudVitalsVoxelSculptor.BuiltVitalMesh mesh = HudVitalsVoxelSculptor.build(sprite, mode);
                int totalVerts = mesh.opaqueVertexCount() + mesh.translucentVertexCount();
                assertTrue(totalVerts > 0, "Expected non-empty mesh for " + sprite + " (" + mode + ")");
                assertEquals(0, mesh.opaqueVertexCount() % 6, "Opaque vertices must form quads/triangles for " + sprite);
                assertEquals(0, mesh.translucentVertexCount() % 6, "Translucent vertices must form quads/triangles for " + sprite);
                if (mesh.opaqueVertexCount() > 0) {
                    assertEquals(
                        mesh.opaqueVertexCount() * DioramaMeshBuilder.BYTES_PER_VERTEX,
                        mesh.opaqueData().remaining(),
                        "Opaque vertex byte size mismatch for " + sprite
                    );
                }
                if (mesh.translucentVertexCount() > 0) {
                    assertEquals(
                        mesh.translucentVertexCount() * DioramaMeshBuilder.BYTES_PER_VERTEX,
                        mesh.translucentData().remaining(),
                        "Translucent vertex byte size mismatch for " + sprite
                    );
                }
            }
        }
    }
}
